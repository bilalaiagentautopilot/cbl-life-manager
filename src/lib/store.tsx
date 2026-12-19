import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import type { AppState, CollectionKey } from '../types'
import { initialState } from '../types'
import { loadState, saveState } from './db'
import { newId } from './util'
import { purgeTrash } from './trash'

export interface SpaceInfo {
  id: string
  name: string
}

const COLLECTIONS: CollectionKey[] = [
  'trash',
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

export interface ToastAction {
  label: string
  run: () => void
}

interface Toast {
  id: string
  message: string
  action?: ToastAction
}

interface StoreValue {
  state: AppState
  ready: boolean
  /** Bumped every minute and when the tab comes back, so "today" can move. */
  now: number
  update: (mutator: (draft: AppState) => void) => void
  replace: (state: AppState) => void
  reset: () => void
  toast: (message: string, action?: ToastAction) => void
  toasts: Toast[]
  dismissToast: (id: string) => void
  /** Local spaces: separate piles of data on this device. The first one is the original data. */
  spaces: SpaceInfo[]
  activeSpace: string
  addSpace: (name: string) => void
  switchSpace: (id: string) => void
  deleteSpace: (id: string) => void
  /** Locked folders opened with the right PIN on this page load only. A reload locks them again. */
  openedFolders: Record<string, boolean>
  setFolderOpened: (id: string, opened: boolean) => void
}

const StoreContext = createContext<StoreValue | null>(null)

const SPACES_KEY = 'cbl:spaces'
const ACTIVE_SPACE_KEY = 'cbl:space'

function readSpaces(): SpaceInfo[] {
  try {
    const raw = localStorage.getItem(SPACES_KEY)
    const parsed = raw ? (JSON.parse(raw) as SpaceInfo[]) : []
    const list = Array.isArray(parsed)
      ? parsed.filter((s) => s && typeof s.id === 'string' && typeof s.name === 'string')
      : []
    if (!list.length) return [{ id: '', name: 'Main space' }]
    if (!list.some((s) => s.id === '')) list.unshift({ id: '', name: 'Main space' })
    return list
  } catch {
    return [{ id: '', name: 'Main space' }]
  }
}

function savedSpaceId(): string {
  try {
    return localStorage.getItem(ACTIVE_SPACE_KEY) ?? ''
  } catch {
    return ''
  }
}

function writeSpaces(list: SpaceInfo[], active: string): void {
  try {
    localStorage.setItem(SPACES_KEY, JSON.stringify(list))
    localStorage.setItem(ACTIVE_SPACE_KEY, active)
  } catch {
    // Private mode: spaces just do not survive a reload.
  }
}

export function StoreProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AppState>(() => initialState())
  const [ready, setReady] = useState(false)
  const [now, setNow] = useState(() => Date.now())
  const [toasts, setToasts] = useState<Toast[]>([])
  const timers = useRef<Map<string, number>>(new Map())
  const [spaces, setSpaces] = useState<SpaceInfo[]>(() => readSpaces())
  const [activeSpace] = useState<string>(() => savedSpaceId())
  const activeSpaceRef = useRef(activeSpace)
  activeSpaceRef.current = activeSpace
  // Memory only, on purpose: a reload starts with every locked folder shut again.
  const [openedFolders, setOpenedFolders] = useState<Record<string, boolean>>({})

  const setFolderOpened = useCallback((id: string, opened: boolean) => {
    setOpenedFolders((current) => ({ ...current, [id]: opened }))
  }, [])

  useEffect(() => {
    let alive = true
    loadState().then((stored) => {
      if (!alive) return
      if (stored && stored.version === 1) {
        setState(normalize(stored))
      }
      setReady(true)
    })
    return () => {
      alive = false
    }
  }, [])

  useEffect(() => {
    if (!ready) return
    const timer = window.setTimeout(() => void saveState(state), 200)
    return () => window.clearTimeout(timer)
  }, [state, ready])

  // A day can start, or a time zone can change, while the app stays open.
  useEffect(() => {
    const bump = () => setNow(Date.now())
    const timer = window.setInterval(bump, 60000)
    const onVisible = () => {
      if (document.visibilityState === 'visible') bump()
    }
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [])

  const dismissToast = useCallback((id: string) => {
    setToasts((list) => list.filter((item) => item.id !== id))
    const timer = timers.current.get(id)
    if (timer) {
      window.clearTimeout(timer)
      timers.current.delete(id)
    }
  }, [])

  const toast = useCallback(
    (message: string, action?: ToastAction) => {
      const id = newId()
      setToasts((list) => {
        // A plain toast drops the oldest plain one, never an Undo. Two quick
        // actions in a row then both keep their Undo button.
        const keep = action
          ? list.slice(-2)
          : list.filter((item) => item.action).slice(-2)
        return [...keep, { id, message, action }]
      })
      // A toast with an Undo button stays a little longer so it can be tapped.
      const timer = window.setTimeout(() => dismissToast(id), action ? 6000 : 2800)
      timers.current.set(id, timer)
    },
    [dismissToast],
  )

  const update = useCallback((mutator: (draft: AppState) => void) => {
    setState((previous) => {
      const draft = cloneState(previous)
      mutator(draft)
      draft.updatedAt = Date.now()
      for (const key of COLLECTIONS) {
        if (draft[key] !== previous[key]) {
          draft.syncMeta[key] = draft.updatedAt
          // Remember removed ids so a sync with another phone does not bring
          // a deleted item back. Re-adding (Undo) clears the record again.
          if (key !== 'trash') {
            const before = previous[key] as { id: string }[]
            const after = draft[key] as { id: string }[]
            const kept = new Set(after.map((item) => item.id))
            const removed = before.filter((item) => !kept.has(item.id))
            if (removed.length) {
              const list = { ...(draft.tombstones[key] ?? {}) }
              for (const item of removed) list[item.id] = draft.updatedAt
              draft.tombstones[key] = list
            }
            const stamps = draft.tombstones[key]
            if (stamps) {
              const present = after.filter((item) => item.id in stamps)
              if (present.length) {
                const list = { ...stamps }
                for (const item of present) delete list[item.id]
                draft.tombstones[key] = list
              }
            }
          }
        }
      }
      if (
        draft.profile !== previous.profile ||
        draft.settings !== previous.settings ||
        draft.categories !== previous.categories
      ) {
        draft.syncMeta.profile = draft.updatedAt
      }
      return draft
    })
  }, [])

  const replace = useCallback((next: AppState) => {
    setState(normalize(next))
    setReady(true)
  }, [])

  const reset = useCallback(() => {
    setState(initialState())
  }, [])

  const addSpace = useCallback((name: string) => {
    const clean = name.trim()
    if (!clean) return
    const id = newId()
    setSpaces((list) => {
      const next = [...list, { id, name: clean }]
      writeSpaces(next, activeSpaceRef.current)
      return next
    })
  }, [])

  const switchSpace = useCallback((id: string) => {
    // A space switch reloads the app, so the store re-reads the other database.
    try {
      localStorage.setItem(ACTIVE_SPACE_KEY, id)
    } catch {
      // Ignore.
    }
    window.location.reload()
  }, [])

  const deleteSpace = useCallback(
    (id: string) => {
      setSpaces((list) => {
        const next = list.filter((s) => s.id !== id || s.id === '')
        writeSpaces(next, activeSpaceRef.current)
        return next
      })
      if (id) {
        try {
          const req = indexedDB.deleteDatabase(`cbl-life-manager--${id}`)
          req.onerror = () => undefined
        } catch {
          // Ignore.
        }
      }
    },
    [],
  )

  const value = useMemo(
    () => ({
      state,
      ready,
      now,
      update,
      replace,
      reset,
      toast,
      toasts,
      dismissToast,
      spaces,
      activeSpace,
      addSpace,
      switchSpace,
      deleteSpace,
      openedFolders,
      setFolderOpened,
    }),
    [state, ready, now, update, replace, reset, toast, toasts, dismissToast, spaces, activeSpace, addSpace, switchSpace, deleteSpace, openedFolders, setFolderOpened],
  )

  return <StoreContext.Provider value={value}>{children}</StoreContext.Provider>
}

export function useStore(): StoreValue {
  const value = useContext(StoreContext)
  if (!value) throw new Error('useStore must be used inside StoreProvider')
  return value
}

/**
 * React may run a state updater twice (StrictMode does), so every item an updater
 * can mutate has to be a fresh object — a shallow array copy still shares items,
 * and `draft.goals[0].done = x` would then be applied to the same object twice
 * and cancel out.
 */
function copyItems<T>(list: T[]): T[] {
  return list.map((item) => ({ ...item }))
}

function cloneState(state: AppState): AppState {
  return {
    ...state,
    // Subtasks are objects too, so each one needs its own copy.
    tasks: state.tasks.map((task) => ({
      ...task,
      subtasks: (task.subtasks ?? []).map((sub) => ({ ...sub })),
    })),
    notes: copyItems(state.notes),
    events: copyItems(state.events),
    // Tick maps must be copied too: a shallow array copy still shares them, and
    // mutating one would silently rewrite the previous state as well.
    work: state.work.map((item) => ({
      ...item,
      checks: { ...item.checks },
      missed: { ...item.missed },
    })),
    habits: state.habits.map((habit) => ({
      ...habit,
      checks: { ...habit.checks },
      missed: { ...habit.missed },
    })),
    khata: copyItems(state.khata),
    expenses: copyItems(state.expenses),
    folders: copyItems(state.folders),
    docs: copyItems(state.docs),
    profile: { ...state.profile },
    expiry: copyItems(state.expiry),
    rescue: copyItems(state.rescue),
    letters: copyItems(state.letters),
    goals: copyItems(state.goals),
    people: (state.people ?? []).map((person) => ({
      ...person,
      interests: [...(person.interests ?? [])],
      meets: (person.meets ?? []).map((meet) => ({
        ...meet,
        images: (meet.images ?? []).map((image) => ({ ...image })),
      })),
    })),
    trash: copyItems(state.trash),
    // Categories are plain strings — spreading them would turn each one into
    // {0:'W',1:'o',…} and React would then refuse to render it.
    categories: [...state.categories],
    blackDays: { ...state.blackDays },
    settings: { ...state.settings },
    syncMeta: { ...state.syncMeta },
    tombstones: Object.fromEntries(
      Object.entries(state.tombstones ?? {}).map(([key, list]) => [key, { ...list }]),
    ),
  }
}

/** Fills in anything an older or imported backup is missing. */
function normalize(state: AppState): AppState {
  const base = initialState()
  return {
    ...base,
    ...state,
    version: 1,
    profile: { ...base.profile, ...(state.profile ?? {}) },
    settings: { ...base.settings, ...(state.settings ?? {}) },
    categories:
      Array.isArray(state.categories) && state.categories.length
        ? state.categories
            .map((entry: unknown) => {
              if (typeof entry === 'string') return entry
              // Repair an older save where a deep copy spread each string into an object.
              if (entry && typeof entry === 'object') {
                return Object.values(entry as Record<string, unknown>).join('')
              }
              return ''
            })
            .filter(Boolean)
        : base.categories,
    syncMeta: state.syncMeta ?? {},
    tombstones: state.tombstones ?? {},
    tasks: (state.tasks ?? []).map((task) => ({
      ...task,
      priority: task.priority ?? '',
      repeat: task.repeat ?? '',
      reminderMinutes: task.reminderMinutes ?? -1,
      subtasks: Array.isArray(task.subtasks) ? task.subtasks : [],
      createdAt: task.createdAt ?? Date.now(),
      updatedAt: task.updatedAt ?? Date.now(),
    })),
    notes: (state.notes ?? []).map((note) => ({ ...note, tags: Array.isArray(note.tags) ? note.tags : [] })),
    events: (state.events ?? []).map((event) => ({
      ...event,
      repeat: event.repeat ?? '',
      reminderMinutes: event.reminderMinutes ?? -1,
      endDate: event.endDate ?? '',
      location: event.location ?? '',
      attendees: event.attendees ?? '',
      notes: event.notes ?? '',
      attachments: event.attachments ?? [],
      alert: event.alert ?? null,
      createdAt: event.createdAt ?? Date.now(),
      updatedAt: event.updatedAt ?? Date.now(),
    })),
    work: state.work ?? [],
    habits: (state.habits ?? []).map((habit) => ({ ...habit, group: habit.group ?? '' })),
    khata: (state.khata ?? []).map((entry) => ({ ...entry, phone: entry.phone ?? '' })),
    expenses: (state.expenses ?? []).map((item) => ({
      ...item,
      kind: item.kind === 'in' ? 'in' : 'out',
      category: item.category ?? '',
      amount: Number(item.amount) || 0,
      date: item.date ?? '',
      note: item.note ?? '',
    })),
    folders: state.folders ?? [],
    docs: state.docs ?? [],
    expiry: state.expiry ?? [],
    rescue: state.rescue ?? [],
    letters: state.letters ?? [],
    goals: state.goals ?? [],
    people: (state.people ?? []).map((person) => ({
      ...person,
      bio: person.bio ?? '',
      interests: Array.isArray(person.interests) ? person.interests : [],
      followUp: person.followUp ?? '',
      meets: (person.meets ?? []).map((meet) => ({
        ...meet,
        time: meet.time ?? '',
        topic: meet.topic ?? '',
        notes: meet.notes ?? '',
        images: Array.isArray(meet.images) ? meet.images : [],
      })),
      createdAt: person.createdAt ?? Date.now(),
      updatedAt: person.updatedAt ?? Date.now(),
    })),
    trash: purgeTrash(state.trash ?? []),
    blackDays: state.blackDays ?? {},
  }
}
