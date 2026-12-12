import type { AppState } from '../types'

const DB_NAME = 'cbl-life-manager'
const DB_VERSION = 1
const STATE_STORE = 'state'
const FILE_STORE = 'files'
const FALLBACK_KEY = 'cbl_state_fallback_v1'

let dbPromise: Promise<IDBDatabase> | null = null

export function spaceStorageId(): string {
  try {
    return localStorage.getItem('cbl:space') ?? ''
  } catch {
    return ''
  }
}

function dbName(): string {
  const id = spaceStorageId()
  return id ? `${DB_NAME}--${id}` : DB_NAME
}

let spaceId = ''

/** Call before the first load: switch the database to a space. Safe to call again. */
export function selectSpace(id: string): void {
  if (spaceId === id) return
  spaceId = id
  dbPromise = null
  try {
    localStorage.setItem('cbl:space', id)
  } catch {
    // Ignore.
  }
}

function openDb(): Promise<IDBDatabase> {
  if (dbPromise) return dbPromise
  dbPromise = new Promise((resolve, reject) => {
    if (typeof indexedDB === 'undefined') {
      reject(new Error('IndexedDB unavailable'))
      return
    }
    const request = indexedDB.open(dbName(), DB_VERSION)
    request.onupgradeneeded = () => {
      const db = request.result
      if (!db.objectStoreNames.contains(STATE_STORE)) db.createObjectStore(STATE_STORE)
      if (!db.objectStoreNames.contains(FILE_STORE)) db.createObjectStore(FILE_STORE)
    }
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error ?? new Error('IndexedDB open failed'))
  })
  return dbPromise
}

function tx<T>(
  store: string,
  mode: IDBTransactionMode,
  run: (objectStore: IDBObjectStore) => IDBRequest<T>,
): Promise<T> {
  return openDb().then(
    (db) =>
      new Promise<T>((resolve, reject) => {
        const transaction = db.transaction(store, mode)
        const request = run(transaction.objectStore(store))
        request.onsuccess = () => resolve(request.result)
        request.onerror = () => reject(request.error ?? new Error('IndexedDB request failed'))
      }),
  )
}

export async function loadState(): Promise<AppState | null> {
  try {
    const value = await tx<AppState | undefined>(STATE_STORE, 'readonly', (store) =>
      store.get('app'),
    )
    if (value) return value
  } catch {
    // Fall through to the localStorage mirror below.
  }
  try {
    const raw = localStorage.getItem(FALLBACK_KEY)
    return raw ? (JSON.parse(raw) as AppState) : null
  } catch {
    return null
  }
}

export async function saveState(state: AppState): Promise<void> {
  try {
    await tx(STATE_STORE, 'readwrite', (store) => store.put(state, 'app'))
  } catch {
    try {
      localStorage.setItem(FALLBACK_KEY, JSON.stringify(state))
    } catch {
      // Storage is full or blocked; the in-memory state is still correct for this session.
    }
  }
}

export async function putFile(id: string, blob: Blob, name: string, mime: string): Promise<void> {
  await tx(FILE_STORE, 'readwrite', (store) => store.put({ id, blob, name, mime }, id))
}

export async function getFile(id: string): Promise<Blob | null> {
  try {
    const record = await tx<{ blob: Blob } | undefined>(FILE_STORE, 'readonly', (store) =>
      store.get(id),
    )
    return record?.blob ?? null
  } catch {
    return null
  }
}

export async function deleteFile(id: string): Promise<void> {
  try {
    await tx(FILE_STORE, 'readwrite', (store) => store.delete(id))
  } catch {
    // Nothing to clean up.
  }
}

export async function listFileIds(): Promise<string[]> {
  try {
    const keys = await tx<IDBValidKey[]>(FILE_STORE, 'readonly', (store) => store.getAllKeys())
    return keys.map((key) => String(key))
  } catch {
    return []
  }
}

export async function clearDatabase(): Promise<void> {
  try {
    const db = await openDb()
    await Promise.all(
      [STATE_STORE, FILE_STORE].map(
        (name) =>
          new Promise<void>((resolve) => {
            const transaction = db.transaction(name, 'readwrite')
            transaction.objectStore(name).clear()
            transaction.oncomplete = () => resolve()
            transaction.onerror = () => resolve()
          }),
      ),
    )
  } catch {
    // Ignore: the caller resets in-memory state as well.
  }
  try {
    localStorage.removeItem(FALLBACK_KEY)
  } catch {
    // Ignore.
  }
}

export interface StorageInfo {
  usage: number
  quota: number
  persisted: boolean
}

export async function storageInfo(): Promise<StorageInfo> {
  let usage = 0
  let quota = 0
  let persisted = false
  try {
    if (navigator.storage?.estimate) {
      const estimate = await navigator.storage.estimate()
      usage = estimate.usage ?? 0
      quota = estimate.quota ?? 0
    }
    if (navigator.storage?.persisted) persisted = await navigator.storage.persisted()
  } catch {
    // Estimates are best effort.
  }
  return { usage, quota, persisted }
}

export async function requestPersistence(): Promise<boolean> {
  try {
    if (navigator.storage?.persist) return await navigator.storage.persist()
  } catch {
    // Denied or unsupported.
  }
  return false
}
