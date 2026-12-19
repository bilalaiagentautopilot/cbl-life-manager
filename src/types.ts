export type Priority = '' | 'high' | 'medium' | 'low'
export type Repeat = '' | 'daily' | 'weekly' | 'monthly' | 'yearly'
export type RoutineType = 'daily' | 'weekly' | 'monthly'
export type KhataKind = 'gave' | 'took' | 'got' | 'paid'
export type ExpiryKind = 'document' | 'medicine' | 'card' | 'subscription'
export type RescueKind = 'contact' | 'account' | 'papers' | 'wish'
export type TrashKind = 'task' | 'note' | 'khata' | 'doc' | 'expense'
export type ExpenseKind = 'out' | 'in'

export interface Subtask {
  id: string
  text: string
  done: boolean
}

export interface Task {
  id: string
  text: string
  done: boolean
  category: string
  date: string
  time: string
  priority: Priority
  repeat: Repeat
  /** Minutes before the task time to remind, or -1 for none. */
  reminderMinutes: number
  /** Small steps inside the task. Older saves have none. */
  subtasks?: Subtask[]
  createdAt: number
  updatedAt: number
}

export interface Note {
  id: string
  /** Markdown-lite: headings, bold, italic, code, links and bullet lists. */
  text: string
  tags: string[]
  createdAt: number
  updatedAt: number
  pinned: boolean
}

export type AttachmentKind = 'photo' | 'voice' | 'file'

export interface EventAttachment {
  id: string
  kind: AttachmentKind
  name: string
  mime: string
  size: number
  fileId: string
}

/** APK `event_rule_*`: per-event alert rules. */
export interface AlertRule {
  enabled: boolean
  popup: boolean
  sound: boolean
  sticky: boolean
  /** Bitmask Mon..Sun for repeated alerts. */
  repeatDays: number
  /** Only alert on the event's own date. */
  onlyDate: boolean
  rate: '20' | '50' | 'every15' | 'custom'
  customCount: number
  customInterval: number
  windowStart: string
  windowEnd: string
  quiet: boolean
  quietStart: string
  quietEnd: string
  snooze: 0 | 5 | 10 | 30
  customTitle: string
  customMessage: string
}

export interface CalEvent {
  id: string
  title: string
  date: string
  time: string
  /** Last day of a multi-day event. Empty means a single day. */
  endDate?: string
  location?: string
  /** Free text, e.g. "Ali, Sara". */
  attendees?: string
  notes: string
  repeat: Repeat
  reminderMinutes: number
  attachments: EventAttachment[]
  alert: AlertRule | null
  createdAt: number
  updatedAt: number
}

export interface WorkItem {
  id: string
  text: string
  type: RoutineType
  /** Bitmask Mon..Sun; 0x7f is every day. */
  days: number
  checks: Record<string, true>
  missed: Record<string, true>
  createdAt: number
  updatedAt: number
}

export interface Habit {
  id: string
  name: string
  /** Optional group, e.g. "Health". Empty means no group. */
  group?: string
  /** Day key → true, one entry per ticked day. */
  checks: Record<string, true>
  missed: Record<string, true>
  createdAt: number
  updatedAt: number
}

export interface KhataEntry {
  id: string
  person: string
  kind: KhataKind
  amount: number
  date: string
  note: string
  due: string
  /** Phone with country code, used for a WhatsApp or SMS reminder. Older saves have none. */
  phone?: string
  createdAt: number
  updatedAt: number
}

export interface Expense {
  id: string
  /** What you paid for, e.g. "Groceries". */
  label: string
  category: string
  /** out = money spent, in = money received. */
  kind: ExpenseKind
  amount: number
  date: string
  note: string
  /** Photo of the receipt, kept in the file store. Older saves have none. */
  receiptId?: string
  receiptName?: string
  receiptMime?: string
  createdAt: number
  updatedAt: number
}

export interface Folder {
  id: string
  name: string
  /** Salted PIN hash for a locked folder. Empty means open. */
  pinSalt?: string
  pinHash?: string
  createdAt: number
}

export interface DocItem {
  id: string
  name: string
  mime: string
  size: number
  folderId: string
  fileId: string
  starred: boolean
  /** Text read from a photo or scan. Empty means not read yet. */
  ocrText?: string
  createdAt: number
  updatedAt: number
}

export interface Profile {
  name: string
  dob: string
  bloodGroup: string
  phone: string
  email: string
  address: string
  profession: string
  education: string
  allergies: string
  medicines: string
  doctorName: string
  doctorPhone: string
  emergencyName: string
  emergencyPhone: string
}

export interface ExpiryItem {
  id: string
  name: string
  kind: ExpiryKind
  date: string
  note: string
  createdAt: number
  updatedAt: number
}

export interface RescueItem {
  id: string
  kind: RescueKind
  name: string
  detail: string
  phone: string
  link: string
  createdAt: number
  updatedAt: number
}

export interface Letter {
  id: string
  body: string
  writtenAt: number
  openAt: number
}

export interface MeetImage {
  id: string
  name: string
  mime: string
  size: number
  fileId: string
}

/** One meeting or talk with a person. */
export interface MeetEntry {
  id: string
  /** yyyy-MM-dd */
  date: string
  /** HH:mm, empty when not set. */
  time: string
  topic: string
  notes: string
  images: MeetImage[]
  createdAt: number
  updatedAt: number
}

/** A person you meet or talk to, with every meet in a timeline. */
export interface Person {
  id: string
  name: string
  bio: string
  /** Short tags like "cricket", "food". */
  interests: string[]
  photoId?: string
  photoMime?: string
  /** Optional next follow-up day, yyyy-MM-dd. Empty means none. */
  followUp: string
  meets: MeetEntry[]
  createdAt: number
  updatedAt: number
}

export interface Goal {
  id: string
  text: string
  done: boolean
  createdAt: number
}

export interface TrashItem {
  id: string
  kind: TrashKind
  /** What the row said, so the bin reads well after a rename. */
  label: string
  /** Full copy of the deleted item, ready to restore. */
  data: unknown
  deletedAt: number
  /** A document keeps its stored file until it is removed for good. */
  fileId?: string
}

export interface Settings {
  displayName: string
  currency: string
  currencyPosition: 'suffix' | 'prefix'
  theme: 'light' | 'dark' | 'system'
  /** Money you plan to give or pay each month. 0 means no budget. */
  monthlyBudget: number
  /** When the user last saved a backup file out of the app. 0 means never. */
  lastExportAt?: number
  /** When the app last saved a backup into the Google Drive app folder. */
  lastDriveBackupAt?: number
}

export type CollectionKey =
  | 'trash'
  | 'tasks'
  | 'notes'
  | 'events'
  | 'work'
  | 'habits'
  | 'khata'
  | 'expenses'
  | 'folders'
  | 'docs'
  | 'expiry'
  | 'rescue'
  | 'letters'
  | 'goals'
  | 'people'

export interface AppState {
  version: 1
  tasks: Task[]
  notes: Note[]
  events: CalEvent[]
  work: WorkItem[]
  habits: Habit[]
  khata: KhataEntry[]
  expenses: Expense[]
  folders: Folder[]
  docs: DocItem[]
  profile: Profile
  expiry: ExpiryItem[]
  rescue: RescueItem[]
  letters: Letter[]
  goals: Goal[]
  people: Person[]
  /** Deleted items, kept for 30 days. */
  trash: TrashItem[]
  categories: string[]
  /** Calendar "black day" marks, keyed by yyyy-MM-dd. */
  blackDays: Record<string, true>
  settings: Settings
  updatedAt: number
  /** Last local change time per syncable collection. */
  syncMeta: Record<string, number>
  /** Delete records per collection: item id → deleted at (ms). Keeps sync from reviving deletes. */
  tombstones: Record<string, Record<string, number>>
}

export const emptyProfile: Profile = {
  name: '',
  dob: '',
  bloodGroup: '',
  phone: '',
  email: '',
  address: '',
  profession: '',
  education: '',
  allergies: '',
  medicines: '',
  doctorName: '',
  doctorPhone: '',
  emergencyName: '',
  emergencyPhone: '',
}

export const defaultCategories = ['Personal', 'Work', 'Home', 'Health', 'Errands']

/** The folders the APK ships with (`documents_default_folders`). */
export const defaultFolders: Folder[] = [
  { id: 'folder-identity', name: 'Identity Documents', createdAt: 0 },
  { id: 'folder-education', name: 'Education', createdAt: 0 },
  { id: 'folder-medical', name: 'Medical', createdAt: 0 },
  { id: 'folder-financial', name: 'Financial', createdAt: 0 },
  { id: 'folder-personal', name: 'Personal', createdAt: 0 },
]

export function initialState(): AppState {
  return {
    version: 1,
    tasks: [],
    notes: [],
    events: [],
    work: [],
    habits: [],
    khata: [],
    expenses: [],
    folders: [...defaultFolders],
    docs: [],
    profile: { ...emptyProfile },
    expiry: [],
    rescue: [],
    letters: [],
    goals: [],
    people: [],
    trash: [],
    categories: [...defaultCategories],
    blackDays: {},
    settings: {
      displayName: '',
      currency: 'PKR',
      currencyPosition: 'suffix',
      theme: 'system',
      monthlyBudget: 0,
      lastExportAt: 0,
      lastDriveBackupAt: 0,
    },
    updatedAt: Date.now(),
    syncMeta: {},
    tombstones: {},
  }
}
