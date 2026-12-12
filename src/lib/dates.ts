const MONTHS = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
]
const SHORT_MONTHS = MONTHS.map((m) => m.slice(0, 3))
const WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday']
const SHORT_WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

export const pad = (n: number) => String(n).padStart(2, '0')

/** Local yyyy-MM-dd, never UTC — a day is a day where the user is. */
export function dayKey(date: Date = new Date()): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function todayKey(): string {
  return dayKey()
}

export function parseDay(key: string): Date {
  const [y, m, d] = key.split('-').map(Number)
  const date = new Date(y || 1970, (m || 1) - 1, d || 1, 12, 0, 0, 0)
  return date
}

export function isValidDay(key: string): boolean {
  return /^\d{4}-\d{2}-\d{2}$/.test(key) && !Number.isNaN(parseDay(key).getTime())
}

export function addDays(key: string, days: number): string {
  const date = parseDay(key)
  date.setDate(date.getDate() + days)
  return dayKey(date)
}

export function addMonths(key: string, months: number): string {
  const date = parseDay(key)
  const wanted = date.getDate()
  date.setDate(1)
  date.setMonth(date.getMonth() + months)
  const last = new Date(date.getFullYear(), date.getMonth() + 1, 0).getDate()
  date.setDate(Math.min(wanted, last))
  return dayKey(date)
}

export function daysBetween(from: string, to: string): number {
  const a = parseDay(from)
  const b = parseDay(to)
  a.setHours(12, 0, 0, 0)
  b.setHours(12, 0, 0, 0)
  return Math.round((b.getTime() - a.getTime()) / 86400000)
}

/** "Today", "Tomorrow", "Yesterday" or "Mon, 7 Dec". */
export function relDay(key: string): string {
  if (!key) return 'No date'
  const diff = daysBetween(todayKey(), key)
  if (diff === 0) return 'Today'
  if (diff === 1) return 'Tomorrow'
  if (diff === -1) return 'Yesterday'
  const date = parseDay(key)
  const sameYear = date.getFullYear() === new Date().getFullYear()
  return `${SHORT_WEEKDAYS[date.getDay()]}, ${date.getDate()} ${SHORT_MONTHS[date.getMonth()]}${sameYear ? '' : ` ${date.getFullYear()}`}`
}

export function fullDate(key: string): string {
  if (!key) return ''
  const date = parseDay(key)
  return `${WEEKDAYS[date.getDay()]}, ${date.getDate()} ${MONTHS[date.getMonth()]} ${date.getFullYear()}`
}

export function shortDate(key: string): string {
  if (!key) return ''
  const date = parseDay(key)
  return `${date.getDate()} ${SHORT_MONTHS[date.getMonth()]}`
}

export function monthLabel(year: number, month: number): string {
  return `${MONTHS[month]} ${year}`
}

/** Monday-first matrix of day keys for a month, padded with nulls. */
export function monthMatrix(year: number, month: number): (string | null)[][] {
  const first = new Date(year, month, 1, 12)
  const offset = (first.getDay() + 6) % 7
  const total = new Date(year, month + 1, 0).getDate()
  const cells: (string | null)[] = Array(offset).fill(null)
  for (let d = 1; d <= total; d++) cells.push(`${year}-${pad(month + 1)}-${pad(d)}`)
  while (cells.length % 7 !== 0) cells.push(null)
  const weeks: (string | null)[][] = []
  for (let i = 0; i < cells.length; i += 7) weeks.push(cells.slice(i, i + 7))
  return weeks
}

export function weekdayShort(index: number): string {
  return SHORT_WEEKDAYS[(index + 1) % 7]
}

/** Minutes from midnight for "HH:mm". */
export function minutesOf(time: string): number {
  if (!time) return -1
  const [h, m] = time.split(':').map(Number)
  if (Number.isNaN(h) || Number.isNaN(m)) return -1
  return h * 60 + m
}

export function timeLabel(time: string): string {
  const mins = minutesOf(time)
  if (mins < 0) return ''
  const h24 = Math.floor(mins / 60)
  const m = mins % 60
  const h = h24 % 12 === 0 ? 12 : h24 % 12
  return `${h}:${pad(m)} ${h24 < 12 ? 'AM' : 'PM'}`
}

export function clockNow(): string {
  const now = new Date()
  return `${pad(now.getHours())}:${pad(now.getMinutes())}`
}

export function relativeTime(ms: number): string {
  const diff = Date.now() - ms
  if (diff < 60000) return 'just now'
  const mins = Math.round(diff / 60000)
  if (mins < 60) return `${mins}m ago`
  const hours = Math.round(mins / 60)
  if (hours < 24) return `${hours}h ago`
  const days = Math.round(hours / 24)
  if (days === 1) return 'yesterday'
  if (days < 30) return `${days}d ago`
  return shortDate(dayKey(new Date(ms)))
}

/** Islamic (Umm al-Qura) date, e.g. "27 Jumada II 1448". Empty if the browser cannot say. */
export function hijriDate(date: Date = new Date()): string {
  try {
    const text = new Intl.DateTimeFormat('en-u-ca-islamic-umalqura', {
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    }).format(date)
    return text.replace(/ AH$/, '')
  } catch {
    return ''
  }
}

export function greeting(): string {
  const h = new Date().getHours()
  if (h < 5) return 'Still up'
  if (h < 12) return 'Good morning'
  if (h < 17) return 'Good afternoon'
  if (h < 21) return 'Good evening'
  return 'Good night'
}

/** Next date a repeating task lands on, anchored so a missed week does not pile up. */
export function nextRepeatDate(date: string, repeat: string): string {
  if (!repeat) return date
  const base = !date || date < todayKey() ? todayKey() : date
  const d = parseDay(base)
  const wantedDay = d.getDate()
  if (repeat === 'daily') d.setDate(d.getDate() + 1)
  else if (repeat === 'weekly') d.setDate(d.getDate() + 7)
  else if (repeat === 'monthly') {
    d.setDate(1)
    d.setMonth(d.getMonth() + 1)
    const last = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(wantedDay, last))
  } else if (repeat === 'yearly') d.setFullYear(d.getFullYear() + 1)
  return dayKey(d)
}

/** Whether a repeating date lands on a given day. */
export function occursOn(anchor: string, repeat: string, key: string): boolean {
  if (!anchor || !key) return false
  if (anchor === key) return true
  if (!repeat || key < anchor) return false
  const a = parseDay(anchor)
  const d = parseDay(key)
  if (repeat === 'daily') return true
  if (repeat === 'weekly') return a.getDay() === d.getDay()
  const wanted = a.getDate()
  const last = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
  const on = Math.min(wanted, last)
  if (repeat === 'monthly') return d.getDate() === on
  return repeat === 'yearly' && d.getMonth() === a.getMonth() && d.getDate() === on
}

export function repeatLabel(repeat: string): string {
  if (repeat === 'daily') return 'Daily'
  if (repeat === 'weekly') return 'Weekly'
  if (repeat === 'monthly') return 'Monthly'
  if (repeat === 'yearly') return 'Yearly'
  return ''
}
