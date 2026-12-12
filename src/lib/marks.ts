/** The one place that decides what a tick means, shared by Home, Routines and Tracker. */
export interface Marked {
  checks: Record<string, true>
  missed: Record<string, true>
}

/** Blank → done → missed → blank, the order the app's tracker uses. */
export function cycleMark(target: Marked, key: string): void {
  const done = Boolean(target.checks[key])
  const missed = Boolean(target.missed[key])
  if (!done && !missed) {
    target.checks[key] = true
  } else if (done) {
    delete target.checks[key]
    target.missed[key] = true
  } else {
    delete target.missed[key]
  }
}

export type Mark = 'done' | 'missed' | 'none'

export function markOf(target: Marked, key: string): Mark {
  if (target.checks[key]) return 'done'
  if (target.missed[key]) return 'missed'
  return 'none'
}

/** Puts a day back to a known mark, which Undo uses. */
export function setMark(target: Marked, key: string, mark: Mark): void {
  delete target.checks[key]
  delete target.missed[key]
  if (mark === 'done') target.checks[key] = true
  if (mark === 'missed') target.missed[key] = true
}

/** A plain checkbox: tick and untick, never "missed". */
export function toggleDone(target: Marked, key: string): void {
  if (target.checks[key]) delete target.checks[key]
  else target.checks[key] = true
}
