import type { AppState } from '../types'

/**
 * APK "Snapshots on this phone": the newest five copies of everything, kept in
 * local storage only. File blobs stay in IndexedDB; a snapshot carries metadata.
 */
const KEY = 'cbl_snapshots_v1'
const MAX = 5

export interface Snapshot {
  id: string
  at: number
  reason: string
  bytes: number
  state: AppState
}

function readAll(): Snapshot[] {
  try {
    const raw = localStorage.getItem(KEY)
    if (!raw) return []
    const parsed = JSON.parse(raw) as Snapshot[]
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

function writeAll(list: Snapshot[]): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(list.slice(0, MAX)))
  } catch {
    // Quota reached: drop the oldest and try once more.
    try {
      localStorage.setItem(KEY, JSON.stringify(list.slice(0, 2)))
    } catch {
      // Storage is full or blocked; the current data is still safe in IndexedDB.
    }
  }
}

export function listSnapshots(): Snapshot[] {
  return readAll().sort((a, b) => b.at - a.at)
}

export function takeSnapshot(state: AppState, reason = 'Automatic'): Snapshot {
  const copy: Snapshot = {
    id: `snap-${Date.now().toString(36)}`,
    at: Date.now(),
    reason,
    bytes: new Blob([JSON.stringify(state)]).size,
    state: JSON.parse(JSON.stringify(state)) as AppState,
  }
  writeAll([copy, ...readAll()])
  return copy
}

/** Once a day, the way the APK saves one automatically. */
export function maybeDailySnapshot(state: AppState): void {
  const latest = listSnapshots()[0]
  if (latest && new Date(latest.at).toDateString() === new Date().toDateString()) return
  takeSnapshot(state, 'Daily')
}

export function restoreSnapshot(id: string): AppState | null {
  return readAll().find((snapshot) => snapshot.id === id)?.state ?? null
}

export function snapshotLabel(snapshot: Snapshot): string {
  const date = new Date(snapshot.at)
  return `${date.toLocaleDateString()} · ${date.toLocaleTimeString([], {
    hour: '2-digit',
    minute: '2-digit',
  })}`
}

export function snapshotKb(snapshot: Snapshot): string {
  return (snapshot.bytes / 1024).toFixed(snapshot.bytes > 1024 * 100 ? 0 : 1)
}

export function snapshotFile(snapshot: Snapshot): string {
  return JSON.stringify(
    {
      app: 'CBL Life Manager',
      kind: 'snapshot',
      savedAt: new Date(snapshot.at).toISOString(),
      data: snapshot.state,
    },
    null,
    2,
  )
}
