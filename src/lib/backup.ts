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
import { stateFileRefs } from './fileRefs'
import { newId } from './util'

export interface BackupShape {
  app: 'CBL Life Manager'
  format: 'web'
  version: 1
  exportedAt: number
  state: AppState
  files?: Record<string, string>
}

export interface EncryptedBackup {
  app: 'CBL Life Manager'
  format: 'web-encrypted'
  version: 1
  exportedAt: number
  cipher: 'AES-GCM'
  kdf: 'PBKDF2-SHA256'
  iterations: number
  salt: string
  iv: string
  data: string
}

const ENCRYPT_ITERATIONS = 210000

export class BackupLockedError extends Error {
  constructor() {
    super('This backup is locked with a password.')
    this.name = 'BackupLockedError'
  }
}

function bytesToBase64(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer)
  let binary = ''
  for (const byte of bytes) binary += String.fromCharCode(byte)
  return btoa(binary)
}

function base64ToBytes(value: string): Uint8Array {
  const binary = atob(value)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
  return bytes
}

function toArrayBuffer(bytes: Uint8Array): ArrayBuffer {
  const copy = new Uint8Array(bytes.length)
  copy.set(bytes)
  return copy.buffer
}

function subtleCrypto(): SubtleCrypto {
  if (typeof crypto === 'undefined' || !crypto.subtle) {
    throw new Error('This browser cannot encrypt a backup.')
  }
  return crypto.subtle
}

async function deriveBackupKey(
  password: string,
  salt: Uint8Array,
  iterations: number,
): Promise<CryptoKey> {
  const subtle = subtleCrypto()
  const material = await subtle.importKey(
    'raw',
    new TextEncoder().encode(password),
    'PBKDF2',
    false,
    ['deriveKey'],
  )
  return subtle.deriveKey(
    { name: 'PBKDF2', salt: toArrayBuffer(salt), iterations, hash: 'SHA-256' },
    material,
    { name: 'AES-GCM', length: 256 },
    false,
    ['encrypt', 'decrypt'],
  )
}

/** Locks the whole backup (data and files) behind one password. */
export async function encryptBackup(backup: BackupShape, password: string): Promise<EncryptedBackup> {
  const subtle = subtleCrypto()
  const salt = crypto.getRandomValues(new Uint8Array(16))
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const key = await deriveBackupKey(password, salt, ENCRYPT_ITERATIONS)
  const plain = new TextEncoder().encode(JSON.stringify(backup))
  const locked = await subtle.encrypt(
    { name: 'AES-GCM', iv: toArrayBuffer(iv) },
    key,
    toArrayBuffer(plain),
  )
  return {
    app: 'CBL Life Manager',
    format: 'web-encrypted',
    version: 1,
    exportedAt: backup.exportedAt,
    cipher: 'AES-GCM',
    kdf: 'PBKDF2-SHA256',
    iterations: ENCRYPT_ITERATIONS,
    salt: bytesToBase64(salt.buffer as ArrayBuffer),
    iv: bytesToBase64(iv.buffer as ArrayBuffer),
    data: bytesToBase64(locked),
  }
}

export async function decryptBackup(raw: Record<string, unknown>, password: string): Promise<BackupShape> {
  if (raw.format !== 'web-encrypted' || raw.cipher !== 'AES-GCM' || raw.kdf !== 'PBKDF2-SHA256') {
    throw new Error('This backup has an unknown format.')
  }
  const iterations = raw.iterations
  if (
    typeof raw.salt !== 'string' ||
    typeof raw.iv !== 'string' ||
    typeof raw.data !== 'string' ||
    typeof iterations !== 'number' ||
    iterations < 10000 ||
    iterations > 2000000
  ) {
    throw new Error('This backup is damaged.')
  }
  let plain: ArrayBuffer
  try {
    const subtle = subtleCrypto()
    const key = await deriveBackupKey(password, base64ToBytes(raw.salt), iterations)
    plain = await subtle.decrypt(
      { name: 'AES-GCM', iv: toArrayBuffer(base64ToBytes(raw.iv)) },
      key,
      toArrayBuffer(base64ToBytes(raw.data)),
    )
  } catch {
    throw new Error('Wrong password, or the backup file is damaged.')
  }
  let opened: unknown
  try {
    opened = JSON.parse(new TextDecoder().decode(plain))
  } catch {
    throw new Error('This backup is damaged.')
  }
  if (
    !opened ||
    typeof opened !== 'object' ||
    (opened as Record<string, unknown>).format !== 'web' ||
    !(opened as Record<string, unknown>).state
  ) {
    throw new Error('This backup is damaged.')
  }
  return opened as BackupShape
}

/** Cheap check so the import screen can ask for the password first. */
export function isEncryptedBackupText(text: string): boolean {
  try {
    const raw = JSON.parse(text) as Record<string, unknown>
    return raw?.format === 'web-encrypted'
  } catch {
    return false
  }
}

export async function buildBackup(state: AppState, includeFiles: boolean): Promise<BackupShape> {
  const backup: BackupShape = {
    app: 'CBL Life Manager',
    format: 'web',
    version: 1,
    exportedAt: Date.now(),
    state,
  }
  // Every stored file the data points to: documents, receipts, attachments,
  // person photos and meet images.
  const refs = stateFileRefs(state)
  if (includeFiles && refs.length) {
    const files: Record<string, string> = {}
    for (const ref of refs) {
      const blob = await getFile(ref.fileId)
      if (!blob || blob.size > 8 * 1024 * 1024) continue
      files[ref.fileId] = await blobToBase64(blob)
    }
    backup.files = files
  }
  return backup
}

/** Rough size of the next backup file, so the user sees it before exporting. */
export async function estimateBackupSize(
  state: AppState,
  includeFiles: boolean,
): Promise<{ bytes: number; files: number }> {
  const json = new Blob([JSON.stringify({ app: 'CBL Life Manager', format: 'web', version: 1, exportedAt: 0, state })]).size
  let fileBytes = 0
  let files = 0
  if (includeFiles) {
    for (const ref of stateFileRefs(state)) {
      const blob = await getFile(ref.fileId)
      if (!blob || blob.size > 8 * 1024 * 1024) continue
      files++
      // Base64 adds about a third on top of the raw bytes.
      fileBytes += Math.ceil(blob.size / 3) * 4
    }
  }
  return { bytes: json + fileBytes, files }
}

/** Password is optional. With it, the file is encrypted before it is saved. */
export async function downloadBackup(
  state: AppState,
  includeFiles: boolean,
  password = '',
): Promise<number> {
  const backup = await buildBackup(state, includeFiles)
  const day = new Date().toISOString().slice(0, 10)
  let payload: string
  let name: string
  if (password) {
    payload = JSON.stringify(await encryptBackup(backup, password), null, 2)
    name = `cbl-life-backup-${day}.encrypted.json`
  } else {
    payload = JSON.stringify(backup, null, 2)
    name = `cbl-life-backup-${day}.json`
  }
  const blob = new Blob([payload], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = name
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

export interface BackupPreviewRow {
  label: string
  count: number
}

/** What an import will bring, shown before the device data is replaced. */
export interface BackupPreview {
  source: 'web' | 'android'
  exportedAt: number
  total: number
  rows: BackupPreviewRow[]
  fileCount: number
  fileBytes: number
}

const LIST_LABELS: Record<(typeof LIST_FIELDS)[number], string> = {
  tasks: 'Tasks',
  notes: 'Notes',
  events: 'Events',
  work: 'Routines',
  habits: 'Habits',
  khata: 'Khata entries',
  expenses: 'Expenses',
  folders: 'Folders',
  docs: 'Documents',
  expiry: 'Expiry dates',
  rescue: 'Family & rescue items',
  letters: 'Letters',
  goals: 'Lifetime goals',
  people: 'Last Meet people',
}

/**
 * Reads a backup file the same way import does, but changes nothing. The import
 * sheet uses it to show counts, files and the backup date first.
 */
export async function previewBackupText(text: string, password = ''): Promise<BackupPreview> {
  let raw: Record<string, unknown>
  try {
    raw = JSON.parse(text) as Record<string, unknown>
  } catch {
    throw new Error('That file is not valid JSON.')
  }

  let source: 'web' | 'android' = 'web'
  if (raw.format === 'web-encrypted') {
    if (!password) throw new BackupLockedError()
    const opened = await decryptBackup(raw, password)
    raw = opened as unknown as Record<string, unknown>
  }

  let state: AppState
  let files: Record<string, string> = {}
  let exportedAt = 0
  if (raw.format === 'web' && raw.state) {
    state = normalizeImported(raw.state as AppState)
    files = (raw.files ?? {}) as Record<string, string>
    exportedAt = typeof raw.exportedAt === 'number' ? raw.exportedAt : state.updatedAt ?? 0
  } else if (raw.app === 'CBL Life Manager') {
    state = fromAndroidBackup(raw)
    source = 'android'
    exportedAt = typeof raw.exportedAt === 'number' ? raw.exportedAt : 0
  } else {
    throw new Error('This backup was not written by CBL Life Manager.')
  }

  const known = new Set(stateFileRefs(state).map((ref) => ref.fileId))
  const rows: BackupPreviewRow[] = []
  let total = 0
  for (const key of LIST_FIELDS) {
    const count = (state[key] ?? []).length
    if (count) rows.push({ label: LIST_LABELS[key], count })
    total += count
  }
  const meetCount = state.people.reduce((sum, person) => sum + (person.meets ?? []).length, 0)
  if (meetCount) {
    rows.push({ label: 'Last Meet history', count: meetCount })
    total += meetCount
  }
  const fileEntries = Object.entries(files).filter(([fileId, value]) =>
    known.has(fileId) && typeof value === 'string',
  )
  const fileBytes = fileEntries.reduce((sum, [, value]) => sum + Math.floor((value.length * 3) / 4), 0)
  return {
    source,
    exportedAt,
    total,
    rows,
    fileCount: fileEntries.length,
    fileBytes,
  }
}

export async function importBackupText(text: string, password = ''): Promise<ImportResult> {
  let raw: Record<string, unknown>
  try {
    raw = JSON.parse(text) as Record<string, unknown>
  } catch {
    throw new Error('That file is not valid JSON.')
  }

  if (raw.format === 'web-encrypted') {
    if (!password) throw new BackupLockedError()
    raw = (await decryptBackup(raw, password)) as unknown as Record<string, unknown>
  }

  if (raw.format === 'web' && raw.state) {
    const state = normalizeImported(raw.state as AppState)
    const files = (raw.files ?? {}) as Record<string, string>
    let fileCount = 0
    const known = new Map(stateFileRefs(state).map((ref) => [ref.fileId, ref]))
    for (const [fileId, base64] of Object.entries(files)) {
      // Files the restored data does not point to would only be junk on disk.
      const ref = known.get(fileId)
      if (!ref) continue
      const blob = base64ToBlob(base64)
      if (!blob) continue
      await putFile(fileId, blob, ref.name, ref.mime)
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
  'people',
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
