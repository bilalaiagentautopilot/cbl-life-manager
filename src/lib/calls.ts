/**
 * APK "Call Me": schedule a pretend incoming call so a reminder feels like one.
 * Stored on this device only, like the app's own prefs.
 */
const KEY = 'cbl_scheduled_calls_v1'

export interface ScheduledCall {
  id: string
  callerName: string
  callerSubtitle: string
  triggerAt: number
  createdAt: number
}

function read(): ScheduledCall[] {
  try {
    const raw = localStorage.getItem(KEY)
    const parsed = raw ? (JSON.parse(raw) as ScheduledCall[]) : []
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

function write(list: ScheduledCall[]): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(list))
  } catch {
    // Storage blocked; nothing else to do.
  }
}

export function listCalls(): ScheduledCall[] {
  return read().sort((a, b) => a.triggerAt - b.triggerAt)
}

export function addCall(callerName: string, callerSubtitle: string, triggerAt: number): ScheduledCall {
  const call: ScheduledCall = {
    id: `call-${Date.now().toString(36)}`,
    callerName,
    callerSubtitle,
    triggerAt,
    createdAt: Date.now(),
  }
  write([...read(), call])
  window.dispatchEvent(new Event('cbl-calls-change'))
  return call
}

export function removeCall(id: string): void {
  write(read().filter((call) => call.id !== id))
  window.dispatchEvent(new Event('cbl-calls-change'))
}

export function callLabel(call: ScheduledCall): string {
  const date = new Date(call.triggerAt)
  return `${date.toLocaleDateString([], { day: 'numeric', month: 'short' })} · ${date.toLocaleTimeString(
    [],
    { hour: '2-digit', minute: '2-digit' },
  )}`
}

const FIRED_KEY = 'cbl_calls_fired_v1'

export function callDue(list: ScheduledCall[]): ScheduledCall | null {
  let fired: string[] = []
  try {
    fired = JSON.parse(localStorage.getItem(FIRED_KEY) ?? '[]') as string[]
  } catch {
    fired = []
  }
  const now = Date.now()
  const due = list.find(
    (call) => call.triggerAt <= now && now - call.triggerAt < 10 * 60000 && !fired.includes(call.id),
  )
  if (!due) return null
  try {
    localStorage.setItem(FIRED_KEY, JSON.stringify([...fired, due.id].slice(-50)))
  } catch {
    // Ignore.
  }
  return due
}
