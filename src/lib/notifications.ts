import { useEffect, useRef } from 'react'
import type { AppState } from '../types'
import { daysBetween, minutesOf, occursOn, parseDay, todayKey } from './dates'
import { personTotals } from './khata'

const FIRED_KEY = 'cbl_notified_v1'
const LETTERS_SEEN_KEY = 'cbl_letters_seen_v1'
const EXPIRY_KEY = 'cbl_expiry_fired_v1'
const KHATA_KEY = 'cbl_khata_fired_v1'

export function notificationsSupported(): boolean {
  return typeof window !== 'undefined' && 'Notification' in window
}

export function permissionState(): NotificationPermission | 'unsupported' {
  if (!notificationsSupported()) return 'unsupported'
  return Notification.permission
}

export async function requestNotificationPermission(): Promise<NotificationPermission | 'unsupported'> {
  if (!notificationsSupported()) return 'unsupported'
  if (Notification.permission !== 'default') return Notification.permission
  try {
    return await Notification.requestPermission()
  } catch {
    return 'denied'
  }
}

async function show(title: string, body: string, tag: string): Promise<void> {
  if (!notificationsSupported() || Notification.permission !== 'granted') return
  try {
    const registration = await navigator.serviceWorker?.getRegistration()
    if (registration) {
      await registration.showNotification(title, {
        body,
        tag,
        icon: './icons/icon-192.png',
        badge: './icons/icon-192.png',
        data: { url: './' },
      })
      return
    }
  } catch {
    // Fall back to a page notification below.
  }
  try {
    new Notification(title, { body, tag })
  } catch {
    // Some browsers only allow notifications through the service worker.
  }
}

export async function sendTestNotification(title: string, body: string): Promise<boolean> {
  if (!notificationsSupported() || Notification.permission !== 'granted') return false
  await show(title, body, `test:${Date.now()}`)
  return true
}

function readSet(key: string): Set<string> {
  try {
    const raw = localStorage.getItem(key)
    return new Set<string>(raw ? (JSON.parse(raw) as string[]) : [])
  } catch {
    return new Set()
  }
}

function writeSet(key: string, set: Set<string>): void {
  try {
    const values = Array.from(set).slice(-300)
    localStorage.setItem(key, JSON.stringify(values))
  } catch {
    // Ignore quota failures.
  }
}

function dueAt(date: string, time: string, reminderMinutes: number): number {
  if (!date || reminderMinutes < 0) return 0
  const [y, m, d] = date.split('-').map(Number)
  const mins = minutesOf(time)
  const at = new Date(y, m - 1, d, mins >= 0 ? Math.floor(mins / 60) : 9, mins >= 0 ? mins % 60 : 0)
  return at.getTime() - reminderMinutes * 60000
}

/**
 * Fires reminders while the app is open or in a background tab. True scheduled push
 * (app closed) needs a server — see README.
 */
export function useReminders(state: AppState, ready: boolean): void {
  const stateRef = useRef(state)
  stateRef.current = state

  useEffect(() => {
    if (!ready) return
    const tick = () => {
      if (!notificationsSupported() || Notification.permission !== 'granted') return
      const now = Date.now()
      const fired = readSet(FIRED_KEY)
      const current = stateRef.current
      let changed = false

      for (const task of current.tasks) {
        if (task.done) continue
        const at = dueAt(task.date, task.time, task.reminderMinutes)
        if (!at) continue
        const key = `task:${task.id}:${at}`
        if (now >= at && now - at < 5 * 60000 && !fired.has(key)) {
          fired.add(key)
          changed = true
          void show('Task reminder', task.text, key)
        }
      }

      for (const event of current.events) {
        const at = dueAt(event.date, event.time, event.reminderMinutes)
        if (!at) continue
        const key = `event:${event.id}:${at}`
        if (now >= at && now - at < 5 * 60000 && !fired.has(key)) {
          fired.add(key)
          changed = true
          void show('Event reminder', `${event.title}${event.time ? ` at ${event.time}` : ''}`, key)
        }
      }

      const seenLetters = readSet(LETTERS_SEEN_KEY)
      for (const letter of current.letters) {
        if (letter.openAt <= now && !seenLetters.has(letter.id)) {
          seenLetters.add(letter.id)
          void show('A letter from past-you is open', 'You wrote it a while ago. Open it when you are ready.', `letter:${letter.id}`)
        }
      }
      writeSet(LETTERS_SEEN_KEY, seenLetters)

      const expiryFired = readSet(EXPIRY_KEY)
      for (const item of current.expiry) {
        const away = daysBetween(todayKey(), item.date)
        if ([30, 15, 7, 1, 0].includes(away)) {
          const key = `expiry:${item.id}:${item.date}:${away}`
          if (!expiryFired.has(key)) {
            expiryFired.add(key)
            changed = true
            const when = away === 0 ? 'today' : away === 1 ? 'tomorrow' : `in ${away} days`
            void show('Expiring ' + when, item.name, key)
          }
        }
      }
      writeSet(EXPIRY_KEY, expiryFired)

      // Khata: remind one day before the promise date, on the day, and after it.
      const khataFired = readSet(KHATA_KEY)
      for (const person of personTotals(current.khata)) {
        if (!person.due || person.balance === 0) continue
        const away = daysBetween(todayKey(), person.due)
        if (![1, 0, -1, -7].includes(away)) continue
        const key = `khata:${person.name.toLowerCase()}:${person.due}:${away}`
        if (khataFired.has(key)) continue
        khataFired.add(key)
        changed = true
        const when =
          away === 1 ? 'tomorrow' : away === 0 ? 'today' : away === -1 ? 'was yesterday' : 'is a week late'
        void show(
          `Khata: ${person.name}`,
          person.balance > 0
            ? `The promise date ${when}. They still owe you.`
            : `The promise date ${when}. You still owe them.`,
          key,
        )
      }
      writeSet(KHATA_KEY, khataFired)
      if (changed) writeSet(FIRED_KEY, fired)
    }

    tick()
    const timer = window.setInterval(tick, 30000)
    const onVisible = () => {
      if (document.visibilityState === 'visible') tick()
    }
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [ready])
}

const RULE_KEY = 'cbl_alert_rules_fired_v1'

function minuteOfDay(date: Date): number {
  return date.getHours() * 60 + date.getMinutes()
}

function inWindow(now: number, start: string, end: string): boolean {
  const from = minutesOf(start)
  const to = minutesOf(end)
  if (from < 0 || to < 0) return false
  return from <= to ? now >= from && now < to : now >= from || now < to
}

/**
 * The APK's per-event alert rules: repeat days, an active window, quiet hours
 * and one alert per day per event while the app is open.
 */
export function useAlertRules(state: AppState, ready: boolean): void {
  const stateRef = useRef(state)
  stateRef.current = state

  useEffect(() => {
    if (!ready) return
    const tick = () => {
      if (!notificationsSupported() || Notification.permission !== 'granted') return
      const now = new Date()
      const today = todayKey()
      const fired = readSet(RULE_KEY)
      let changed = false

      for (const event of stateRef.current.events) {
        const rule = event.alert
        if (!rule?.enabled || !rule.popup) continue
        const index = (parseDay(today).getDay() + 6) % 7
        const scheduled = rule.onlyDate
          ? occursOn(event.date, event.repeat, today)
          : (rule.repeatDays & (1 << index)) !== 0
        if (!scheduled) continue
        if (!inWindow(minuteOfDay(now), rule.windowStart, rule.windowEnd)) continue
        if (rule.quiet && inWindow(minuteOfDay(now), rule.quietStart, rule.quietEnd)) continue

        // One alert per event per day, at the event time or the window start.
        const slot = rule.onlyDate && event.time ? event.time : rule.windowStart
        const [hour, minute] = slot.split(':').map(Number)
        const due = hour * 60 + minute
        if (minuteOfDay(now) < due || minuteOfDay(now) - due > 2) continue

        const key = `rule:${event.id}:${today}`
        if (fired.has(key)) continue
        fired.add(key)
        changed = true
        void show(
          rule.customTitle || 'Event reminder',
          rule.customMessage || `${event.title}${event.time ? ` at ${event.time}` : ''}`,
          key,
        )
      }

      if (changed) writeSet(RULE_KEY, fired)
    }

    tick()
    const timer = window.setInterval(tick, 30000)
    const onVisible = () => {
      if (document.visibilityState === 'visible') tick()
    }
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [ready])
}
