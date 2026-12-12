import type {
  AppState,
  CalEvent,
  Goal,
  Habit,
  KhataEntry,
  Letter,
  Note,
  Profile,
  RescueItem,
  Task,
  WorkItem,
} from '../types'
import { defaultCategories, emptyProfile, initialState } from '../types'
import { getFile, putFile } from './db'
import { newId } from './util'

interface BackupShape {
  app: 'CBL Life Manager'
  format: 'web'
  version: 1
  exportedAt: number
  state: AppState
  files?: Record<string, string>
}

export async function buildBackup(state: AppState, includeFiles: boolean): Promise<BackupShape> {
  const backup: BackupShape = {
    app: 'CBL Life Manager',
    format: 'web',
    version: 1,
    exportedAt: Date.now(),
    state,
  }
  if (includeFiles && state.docs.length) {
    const files: Record<string, string> = {}
    for (const doc of state.docs) {
      const blob = await getFile(doc.fileId)
      if (!blob) continue
      if (blob.size > 8 * 1024 * 1024) continue
      files[doc.fileId] = await blobToBase64(blob)
    }
    backup.files = files
  }
  return backup
}

export async function downloadBackup(state: AppState, includeFiles: boolean): Promise<number> {
  const backup = await buildBackup(state, includeFiles)
  const blob = new Blob([JSON.stringify(backup, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `cbl-life-backup-${new Date().toISOString().slice(0, 10)}.json`
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 4000)
  return blob.size
}

export interface ImportResult {
  state: AppState
  source: 'web' | 'android'
  fileCount: number
}

export async function importBackupText(text: string): Promise<ImportResult> {
  let raw: Record<string, unknown>
  try {
    raw = JSON.parse(text) as Record<string, unknown>
  } catch {
    throw new Error('That file is not valid JSON.')
  }

  if (raw.format === 'web' && raw.state) {
    const state = normalizeImported(raw.state as AppState)
    const files = (raw.files ?? {}) as Record<string, string>
    let fileCount = 0
    for (const [fileId, base64] of Object.entries(files)) {
      const blob = base64ToBlob(base64)
      if (!blob) continue
      const doc = state.docs.find((item) => item.fileId === fileId)
      await putFile(fileId, blob, doc?.name ?? 'file', doc?.mime ?? blob.type)
      fileCount++
    }
    return { state, source: 'web', fileCount }
  }

  if (raw.app === 'CBL Life Manager') {
    return { state: fromAndroidBackup(raw), source: 'android', fileCount: 0 }
  }

  throw new Error('This backup was not written by CBL Life Manager.')
}

const LIST_FIELDS = [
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
] as const

function normalizeImported(state: AppState): AppState {
  if (!state || typeof state !== 'object') {
    throw new Error('This backup has no data inside it.')
  }
  const raw = state as unknown as Record<string, unknown>
  for (const key of LIST_FIELDS) {
    const value = raw[key]
    if (value !== undefined && value !== null && !Array.isArray(value)) {
      throw new Error(`This backup is damaged: “${key}” is not a list.`)
    }
    if (Array.isArray(value) && value.some((item) => !item || typeof item !== 'object')) {
      throw new Error(`This backup is damaged: “${key}” has a broken entry.`)
    }
  }
  if (raw.profile !== undefined && raw.profile !== null && typeof raw.profile !== 'object') {
    throw new Error('This backup is damaged: the profile is not a record.')
  }
  const base = initialState()
  return {
    ...base,
    ...state,
    version: 1,
    profile: { ...base.profile, ...(state.profile ?? {}) },
    settings: { ...base.settings, ...(state.settings ?? {}) },
    habits: state.habits ?? [],
    categories: state.categories?.length ? state.categories : base.categories,
    syncMeta: state.syncMeta ?? {},
    updatedAt: Date.now(),
  }
}

function fromAndroidBackup(raw: Record<string, unknown>): AppState {
  const now = Date.now()
  const state = initialState()
  const array = (key: string): Record<string, unknown>[] =>
    Array.isArray(raw[key]) ? (raw[key] as Record<string, unknown>[]) : []
  const str = (value: unknown, fallback = ''): string =>
    typeof value === 'string' ? value : fallback
  const num = (value: unknown, fallback = 0): number =>
    typeof value === 'number' && Number.isFinite(value) ? value : fallback
  const bool = (value: unknown): boolean => value === true

  state.tasks = array('tasks').map<Task>((item) => ({
    id: str(item.id, newId()),
    text: str(item.text),
    done: bool(item.done),
    category: str(item.category, 'Personal'),
    date: str(item.date),
    time: str(item.time),
    priority: (['high', 'medium', 'low'].includes(str(item.priority))
      ? str(item.priority)
      : '') as Task['priority'],
    repeat: (['daily', 'weekly', 'monthly', 'yearly'].includes(str(item.repeat))
      ? str(item.repeat)
      : '') as Task['repeat'],
    reminderMinutes: num(item.reminderMinutes, -1),
    createdAt: now,
    updatedAt: now,
  }))

  state.notes = array('notes').map<Note>((item) => ({
    id: str(item.id, newId()),
    text: str(item.text),
    tags: Array.isArray(item.tags) ? item.tags.map((tag) => str(tag)).filter(Boolean) : [],
    createdAt: num(item.createdAt, now),
    updatedAt: num(item.updatedAt ?? item.createdAt, now),
    pinned: bool(item.pinned),
  }))

  state.events = array('events').map<CalEvent>((item) => ({
    id: str(item.id, newId()),
    title: str(item.title, 'Untitled'),
    date: str(item.date),
    time: str(item.time),
    notes: str(item.notes),
    repeat: (['daily', 'weekly', 'monthly', 'yearly'].includes(str(item.repeat))
      ? str(item.repeat)
      : '') as CalEvent['repeat'],
    reminderMinutes: num(item.reminderMinutes, -1),
    attachments: [],
    alert: null,
    createdAt: now,
    updatedAt: now,
  }))

  const checks = (raw.habitChecks ?? {}) as Record<string, Record<string, boolean>>
  const missed = (raw.habitMissed ?? {}) as Record<string, Record<string, boolean>>
  const routines: WorkItem[] = array('workItems').map((item) => ({
    id: str(item.id, newId()),
    text: str(item.text),
    type: (['daily', 'weekly', 'monthly'].includes(str(item.type))
      ? str(item.type)
      : 'daily') as WorkItem['type'],
    days: num(item.days, 0x7f) || 0x7f,
    checks: toTrueMap(item.checks ?? checks[str(item.id)]),
    missed: toTrueMap(missed[str(item.id)]),
    createdAt: now,
    updatedAt: now,
  }))
  state.work = routines
  // The APK keeps habits in their own tracker store, with one tick map per habit.
  state.habits = array('habits').map<Habit>((item) => {
    const id = str(item.id, newId())
    return {
      id,
      name: str(item.name, 'Habit'),
      checks: toTrueMap(item.checks ?? checks[id]),
      missed: toTrueMap(missed[id]),
      createdAt: now,
      updatedAt: now,
    }
  })

  state.goals = array('lifetimeGoals').map<Goal>((item) => ({
    id: str(item.id, newId()),
    text: str(item.text),
    done: bool(item.done),
    createdAt: now,
  }))

  const profile = (raw.myProfile ?? {}) as Record<string, unknown>
  state.profile = {
    ...emptyProfile,
    name: str(profile.name),
    dob: str(profile.dob),
    bloodGroup: str(profile.bloodGroup),
    phone: str(profile.phone),
    email: str(profile.email),
    address: str(profile.address),
    profession: str(profile.profession),
    education: str(profile.education),
    allergies: str(profile.allergies),
    medicines: str(profile.medicines),
    doctorName: str(profile.doctorName),
    doctorPhone: str(profile.doctorPhone),
    emergencyName: str(profile.emergencyName),
    emergencyPhone: str(profile.emergencyPhone),
  } satisfies Profile

  state.khata = array('khata').map<KhataEntry>((item) => ({
    id: str(item.id, newId()),
    person: str(item.person),
    kind: (['gave', 'took', 'got', 'paid'].includes(str(item.kind))
      ? str(item.kind)
      : 'gave') as KhataEntry['kind'],
    amount: num(item.amount),
    date: str(item.date),
    note: str(item.note),
    due: str(item.due),
    createdAt: num(item.createdAt, now),
    updatedAt: now,
  }))

  state.rescue = array('rescue').map<RescueItem>((item) => ({
    id: str(item.id, newId()),
    kind: (['contact', 'account', 'papers', 'wish'].includes(str(item.kind))
      ? str(item.kind)
      : 'contact') as RescueItem['kind'],
    name: str(item.name),
    detail: str(item.detail),
    phone: str(item.phone),
    link: str(item.link),
    createdAt: now,
    updatedAt: now,
  }))

  state.letters = array('letters').map<Letter>((item) => ({
    id: str(item.id, newId()),
    body: str(item.body),
    writtenAt: num(item.written, now),
    openAt: num(item.openAt, now),
  }))

  const categories = array('categories')
    .map((item) => str(item.name))
    .filter(Boolean)
  state.categories = categories.length ? Array.from(new Set(categories)) : [...defaultCategories]
  state.settings.displayName = str(raw.profileName, '')
  state.updatedAt = now
  return state
}

function toTrueMap(value: unknown): Record<string, true> {
  const out: Record<string, true> = {}
  if (value && typeof value === 'object') {
    for (const [key, flag] of Object.entries(value as Record<string, unknown>)) {
      if (flag === true || flag === 'true') out[key] = true
    }
  }
  return out
}

export function blobToBase64(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => {
      const result = String(reader.result ?? '')
      resolve(result.slice(result.indexOf(',') + 1))
    }
    reader.onerror = () => reject(reader.error ?? new Error('Could not read file'))
    reader.readAsDataURL(blob)
  })
}

export function base64ToBlob(base64: string): Blob | null {
  try {
    const binary = atob(base64)
    const bytes = new Uint8Array(binary.length)
    for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
    return new Blob([bytes])
  } catch {
    return null
  }
}
