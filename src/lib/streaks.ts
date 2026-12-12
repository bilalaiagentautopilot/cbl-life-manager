import type { AppState } from '../types'
import { addDays, relDay, todayKey } from './dates'

/** Days in a row this habit was ticked, counting back from today (or yesterday). */
export function habitStreak(checks: Record<string, true>, today = todayKey()): number {
  let key = checks[today] ? today : addDays(today, -1)
  let streak = 0
  while (checks[key]) {
    streak += 1
    key = addDays(key, -1)
  }
  return streak
}

/** The longest run of ticked days this habit ever had. */
export function habitBestStreak(checks: Record<string, true>): number {
  const keys = Object.keys(checks).sort()
  let best = 0
  let run = 0
  let previous = ''
  for (const key of keys) {
    run = previous && addDays(previous, 1) === key ? run + 1 : 1
    if (run > best) best = run
    previous = key
  }
  return best
}

export interface DayScore {
  key: string
  label: string
  done: number
}

/** Done marks per day across habits and routines, newest first. */
export function dayScores(state: AppState, days = 120): DayScore[] {
  const scores = new Map<string, number>()
  const bump = (key: string) => scores.set(key, (scores.get(key) ?? 0) + 1)

  for (const habit of state.habits) for (const key of Object.keys(habit.checks)) bump(key)
  for (const item of state.work) for (const key of Object.keys(item.checks)) bump(key)

  const today = todayKey()
  const list: DayScore[] = []
  for (let i = 0; i < days; i++) {
    const key = addDays(today, -i)
    const done = scores.get(key) ?? 0
    if (done > 0) list.push({ key, label: relDay(key), done })
  }
  return list
}

export function bestDay(scores: DayScore[]): DayScore | null {
  return scores.reduce<DayScore | null>(
    (best, row) => (!best || row.done > best.done ? row : best),
    null,
  )
}

/** How many days in a row any habit or routine was ticked at all. */
export function activeStreak(state: AppState, today = todayKey()): number {
  const has = (key: string) =>
    state.habits.some((habit) => habit.checks[key]) || state.work.some((item) => item.checks[key])
  let key = has(today) ? today : addDays(today, -1)
  let streak = 0
  while (has(key)) {
    streak += 1
    key = addDays(key, -1)
  }
  return streak
}
