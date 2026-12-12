import type { CalEvent, Repeat } from '../types'
import { pad, parseDay } from './dates'

const FREQ: Record<string, string> = {
  daily: 'DAILY',
  weekly: 'WEEKLY',
  monthly: 'MONTHLY',
  yearly: 'YEARLY',
}

function stamp(date: string, time: string): string {
  const compact = date.replace(/-/g, '')
  if (!time) return compact
  return `${compact}T${time.replace(':', '')}00`
}

function escapeText(value: string): string {
  return value.replace(/\\/g, '\\\\').replace(/\n/g, '\\n').replace(/,/g, '\\,').replace(/;/g, '\\;')
}

/** Calendar file with one VEVENT per event, repeats included as RRULE. */
export function toIcs(events: CalEvent[]): string {
  const lines = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//CBL Life Manager//EN',
    'CALSCALE:GREGORIAN',
  ]
  for (const event of events) {
    if (!event.date) continue
    lines.push('BEGIN:VEVENT')
    lines.push(`UID:${event.id}@cbl-life-manager`)
    lines.push(`DTSTAMP:${new Date().toISOString().replace(/[-:]/g, '').split('.')[0]}Z`)
    if (event.time) {
      lines.push(`DTSTART:${stamp(event.date, event.time)}`)
      lines.push(`DTEND:${stamp(event.date, event.time)}`)
    } else {
      lines.push(`DTSTART;VALUE=DATE:${event.date.replace(/-/g, '')}`)
    }
    lines.push(`SUMMARY:${escapeText(event.title)}`)
    if (event.notes) lines.push(`DESCRIPTION:${escapeText(event.notes)}`)
    if (event.repeat && FREQ[event.repeat]) lines.push(`RRULE:FREQ=${FREQ[event.repeat]}`)
    lines.push('END:VEVENT')
  }
  lines.push('END:VCALENDAR')
  return lines.join('\r\n')
}

export interface IcsEvent {
  title: string
  date: string
  time: string
  notes: string
  repeat: Repeat
}

function parseLineDate(value: string): { date: string; time: string } {
  const clean = value.trim()
  const match = clean.match(/^(\d{4})(\d{2})(\d{2})(?:T(\d{2})(\d{2})(\d{2})?Z?)?$/)
  if (!match) {
    const fallback = clean.match(/^(\d{4})-(\d{2})-(\d{2})/)
    if (!fallback) return { date: '', time: '' }
    return { date: `${fallback[1]}-${fallback[2]}-${fallback[3]}`, time: '' }
  }
  return {
    date: `${match[1]}-${match[2]}-${match[3]}`,
    time: match[4] ? `${match[4]}:${match[5]}` : '',
  }
}

function unescapeText(value: string): string {
  return value.replace(/\\n/gi, '\n').replace(/\\,/g, ',').replace(/\\;/g, ';').replace(/\\\\/g, '\\')
}

/** Reads as much of an .ics file as the app understands. */
export function parseIcs(text: string): IcsEvent[] {
  const unfolded = text.replace(/\r\n[ \t]/g, '').replace(/\n[ \t]/g, '')
  const lines = unfolded.split(/\r?\n/)
  const out: IcsEvent[] = []
  let current: Partial<IcsEvent> | null = null

  for (const line of lines) {
    const upper = line.toUpperCase()
    if (upper.startsWith('BEGIN:VEVENT')) {
      current = { title: '', date: '', time: '', notes: '', repeat: '' }
      continue
    }
    if (upper.startsWith('END:VEVENT')) {
      if (current?.title && current.date) out.push(current as IcsEvent)
      current = null
      continue
    }
    if (!current) continue
    const colon = line.indexOf(':')
    if (colon < 0) continue
    const key = line.slice(0, colon).split(';')[0].toUpperCase()
    const value = line.slice(colon + 1)
    if (key === 'SUMMARY') current.title = unescapeText(value)
    else if (key === 'DESCRIPTION') current.notes = unescapeText(value)
    else if (key === 'DTSTART') {
      const parsed = parseLineDate(value)
      current.date = parsed.date
      current.time = parsed.time
    } else if (key === 'RRULE') {
      const freq = value.match(/FREQ=([A-Z]+)/i)?.[1]?.toLowerCase()
      if (freq === 'daily' || freq === 'weekly' || freq === 'monthly' || freq === 'yearly') {
        current.repeat = freq
      }
    }
  }
  return out
}

export function icsFileName(): string {
  const now = new Date()
  return `cbl-events-${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}.ics`
}

export function icsDateLabel(event: IcsEvent): string {
  return parseDay(event.date).toLocaleDateString()
}
