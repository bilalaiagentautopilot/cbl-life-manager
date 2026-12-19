import type { AppState, CollectionKey } from '../types'
import { aliveItems, mergeTombstones, tidyTombstones } from './syncMerge'

const env = import.meta.env as unknown as Record<string, string | undefined>

export const firebaseConfig = {
  apiKey: env.VITE_FIREBASE_API_KEY ?? '',
  authDomain: env.VITE_FIREBASE_AUTH_DOMAIN ?? '',
  projectId: env.VITE_FIREBASE_PROJECT_ID ?? '',
  storageBucket: env.VITE_FIREBASE_STORAGE_BUCKET ?? '',
  messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID ?? '',
  appId: env.VITE_FIREBASE_APP_ID ?? '',
}

export const firebaseConfigured = Boolean(
  firebaseConfig.apiKey && firebaseConfig.projectId && firebaseConfig.appId,
)

export const SYNC_COLLECTIONS: CollectionKey[] = [
  'tasks',
  'notes',
  'events',
  'work',
  'habits',
  'khata',
  'expenses',
  'folders',
  'docs',
  'expiry',
  'rescue',
  'letters',
  'goals',
  'people',
]

export interface CloudUser {
  uid: string
  name: string
  email: string
  photo: string
}

interface FirebaseBundle {
  app: unknown
  auth: any
  db: any
}

let bundle: FirebaseBundle | null = null

async function firebase(): Promise<FirebaseBundle> {
  if (!firebaseConfigured) throw new Error('Firebase is not configured yet.')
  if (bundle) return bundle
  const { initializeApp, getApp, getApps } = await import('firebase/app')
  const { getAuth, setPersistence, browserLocalPersistence } = await import('firebase/auth')
  const { getFirestore } = await import('firebase/firestore')
  const app = getApps().length ? getApp() : initializeApp(firebaseConfig)
  const auth = getAuth(app)
  try {
    await setPersistence(auth, browserLocalPersistence)
  } catch {
    // Private mode can refuse persistence; the session still works.
  }
  bundle = { app, auth, db: getFirestore(app) }
  return bundle
}

function toCloudUser(user: any): CloudUser {
  return {
    uid: user.uid,
    name: user.displayName ?? '',
    email: user.email ?? '',
    photo: user.photoURL ?? '',
  }
}

export type SignInResult =
  | { status: 'done'; user: CloudUser; accessToken: string }
  | { status: 'redirecting' }

export async function signInWithGoogle(): Promise<SignInResult> {
  const { auth } = await firebase()
  const { GoogleAuthProvider, signInWithPopup, signInWithRedirect } = await import('firebase/auth')
  const provider = new GoogleAuthProvider()
  provider.setCustomParameters({ prompt: 'select_account' })
  provider.addScope('https://www.googleapis.com/auth/drive.appdata')
  try {
    const result = await signInWithPopup(auth, provider)
    const credential = GoogleAuthProvider.credentialFromResult(result)
    return {
      status: 'done',
      user: toCloudUser(result.user),
      accessToken: credential?.accessToken ?? '',
    }
  } catch (error) {
    const code = (error as { code?: string })?.code ?? ''
    // Some browsers and installed apps block popups. A full-page redirect still works.
    if (
      code === 'auth/popup-blocked' ||
      code === 'auth/operation-not-supported-in-this-environment' ||
      code === 'auth/web-storage-unsupported'
    ) {
      await signInWithRedirect(auth, provider)
      return { status: 'redirecting' }
    }
    throw error
  }
}

/** Reads the answer when Google sends the user back from a redirect sign-in. */
export async function completeGoogleRedirect(): Promise<{
  user: CloudUser
  accessToken: string
} | null> {
  if (!firebaseConfigured) return null
  const { auth } = await firebase()
  const { GoogleAuthProvider, getRedirectResult } = await import('firebase/auth')
  const result = await getRedirectResult(auth)
  if (!result) return null
  const credential = GoogleAuthProvider.credentialFromResult(result)
  return { user: toCloudUser(result.user), accessToken: credential?.accessToken ?? '' }
}

/** One short line for the toast, instead of the long Firebase error text. */
export function signInMessage(error: unknown): string {
  const code = (error as { code?: string })?.code ?? ''
  if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
    return 'Sign-in was closed'
  }
  if (code === 'auth/network-request-failed') return 'No internet connection'
  if (code === 'auth/unauthorized-domain') return 'This site is not allowed for sign-in yet'
  if (error instanceof Error && error.message.includes('not configured')) return 'Cloud is not set up yet'
  return error instanceof Error ? error.message : 'Sign-in failed'
}

export async function signOutCloud(): Promise<void> {
  const { auth } = await firebase()
  const { signOut } = await import('firebase/auth')
  await signOut(auth)
}

export async function watchCloudUser(callback: (user: CloudUser | null) => void): Promise<() => void> {
  if (!firebaseConfigured) return () => undefined
  const { auth } = await firebase()
  const { onAuthStateChanged } = await import('firebase/auth')
  return onAuthStateChanged(auth, (user: any) => callback(user ? toCloudUser(user) : null))
}

export interface RemoteCollection {
  items: unknown[]
  updatedAt: number
  tombstones?: Record<string, number>
}

export async function pullRemote(uid: string): Promise<Record<string, RemoteCollection>> {
  const { db } = await firebase()
  const { collection, getDocs } = await import('firebase/firestore')
  const snapshot = await getDocs(collection(db, 'users', uid, 'data'))
  const out: Record<string, RemoteCollection> = {}
  snapshot.forEach((doc: any) => {
    const data = doc.data() as RemoteCollection
    if (Array.isArray(data?.items)) {
      out[doc.id] = {
        items: data.items,
        updatedAt: data.updatedAt ?? 0,
        tombstones: data.tombstones && typeof data.tombstones === 'object' ? data.tombstones : {},
      }
    }
  })
  return out
}

export async function pushRemote(uid: string, state: AppState): Promise<void> {
  const { db } = await firebase()
  const { doc, writeBatch } = await import('firebase/firestore')
  const batch = writeBatch(db)
  for (const key of SYNC_COLLECTIONS) {
    const updatedAt = state.syncMeta[key] ?? 0
    batch.set(doc(db, 'users', uid, 'data', key), {
      items: state[key] ?? [],
      updatedAt,
      tombstones: state.tombstones?.[key] ?? {},
    })
  }
  batch.set(doc(db, 'users', uid, 'data', 'profile'), {
    items: [state.profile, state.settings, state.categories],
    updatedAt: state.syncMeta.profile ?? 0,
  })
  await batch.commit()
}

export interface MergeOutcome {
  state: AppState
  pulled: number
  pushed: number
}

type Item = { id: string; updatedAt?: number }

/**
 * One row at a time: an item from either side is kept, and the newer copy of the
 * same item wins. Two phones that each added a task then keep both tasks.
 */
function mergeItems<T extends Item>(local: T[], remote: T[]): T[] {
  const map = new Map<string, T>()
  for (const item of local) map.set(item.id, item)
  for (const item of remote) {
    const mine = map.get(item.id)
    if (!mine || (item.updatedAt ?? 0) >= (mine.updatedAt ?? 0)) map.set(item.id, item)
  }
  return Array.from(map.values())
}

/** Habits and routines also carry two tick maps, so those are joined. */
function mergeMarked<
  T extends Item & { checks: Record<string, true>; missed: Record<string, true> },
>(local: T[], remote: T[]): T[] {
  const localMap = new Map(local.map((item) => [item.id, item]))
  const remoteMap = new Map(remote.map((item) => [item.id, item]))
  return mergeItems(local, remote).map((item) => {
    const mine = localMap.get(item.id)
    const theirs = remoteMap.get(item.id)
    if (!mine || !theirs) return item
    return {
      ...item,
      checks: { ...mine.checks, ...theirs.checks },
      missed: { ...mine.missed, ...theirs.missed },
    }
  })
}

/**
 * Per-item last-write-wins merge. Documents and files stay local (the Drive
 * backup carries them).
 */
export async function syncNow(uid: string, state: AppState): Promise<MergeOutcome> {
  const remote = await pullRemote(uid)
  const now = Date.now()
  const next: AppState = { ...state, tombstones: { ...(state.tombstones ?? {}) } }
  let pulled = 0
  let pushed = 0

  for (const key of SYNC_COLLECTIONS) {
    const inbound = remote[key]
    const localTime = state.syncMeta[key] ?? 0
    if (!inbound) {
      if (localTime) pushed++
      continue
    }
    const localItems = (state[key] ?? []) as Item[]
    const remoteItems = inbound.items as Item[]
    // 1. Join both tombstone maps. 2. Drop every item deleted after its last
    // change. 3. Merge what is left, newest copy wins per item.
    const tombstones = mergeTombstones(state.tombstones?.[key], inbound.tombstones)
    const localAlive = aliveItems(localItems, tombstones)
    const remoteAlive = aliveItems(remoteItems, tombstones)
    const merged =
      key === 'habits' || key === 'work'
        ? mergeMarked(localAlive as any, remoteAlive as any)
        : mergeItems(localAlive, remoteAlive)
    ;(next as any)[key] = merged
    const aliveIds = merged.map((item) => item.id)
    const kept = tidyTombstones(tombstones, aliveIds, now)
    next.tombstones = { ...next.tombstones, [key]: kept }

    const localById = new Map(localAlive.map((item) => [item.id, item]))
    const remoteById = new Map(remoteAlive.map((item) => [item.id, item]))
    const remoteWins = remoteAlive.filter((item) => {
      const mine = localById.get(item.id)
      return !mine || (item.updatedAt ?? 0) > (mine.updatedAt ?? 0)
    }).length
    const localWins = localAlive.filter((item) => {
      const theirs = remoteById.get(item.id)
      return !theirs || (item.updatedAt ?? 0) > (theirs.updatedAt ?? 0)
    }).length
    const deleted = localAlive.length + remoteAlive.length - merged.length
    if (remoteWins || deleted) pulled++
    if (localWins || deleted) pushed++
    next.syncMeta = {
      ...next.syncMeta,
      [key]: Math.max(localTime, inbound.updatedAt),
    }
  }

  const profileDoc = remote.profile
  if (profileDoc) {
    const [profile, settings, categories] = profileDoc.items as any[]
    if (profileDoc.updatedAt > (state.syncMeta.profile ?? 0)) {
      if (profile) next.profile = { ...next.profile, ...profile }
      if (settings) next.settings = { ...next.settings, ...settings }
      if (Array.isArray(categories) && categories.length) next.categories = categories
      next.syncMeta = { ...next.syncMeta, profile: profileDoc.updatedAt }
      pulled++
    } else if ((state.syncMeta.profile ?? 0) > profileDoc.updatedAt) {
      pushed++
    }
  } else {
    pushed++
  }

  next.updatedAt = Date.now()
  await pushRemote(uid, next)
  try {
    // Settings shows how many collections still wait to be sent.
    localStorage.setItem('cbl:lastSync', String(Date.now()))
  } catch {
    // Storage can be blocked in private mode.
  }
  return { state: next, pulled, pushed }
}
