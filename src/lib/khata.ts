import type { KhataEntry } from '../types'
import { daysBetween, relDay, todayKey } from './dates'
import { formatMoney } from './util'

/** Money that moves the balance: money out of your pocket is a plus. */
export function signed(entry: KhataEntry): number {
  return entry.kind === 'gave' || entry.kind === 'paid' ? entry.amount : -entry.amount
}

export interface PersonTotal {
  /** Name exactly as typed the first time. */
  name: string
  balance: number
  /** Earliest promise date that still has no entry, or empty. */
  due: string
  /** Last phone number given for this person, digits only. */
  phone: string
}

/** One row per person, grouped by name without case. */
export function personTotals(entries: KhataEntry[]): PersonTotal[] {
  const map = new Map<string, PersonTotal>()
  for (const entry of entries) {
    const key = entry.person.trim().toLowerCase()
    if (!key) continue
    const current = map.get(key)
    const balance = (current?.balance ?? 0) + signed(entry)
    const due =
      entry.due && (!current?.due || entry.due < current.due) ? entry.due : (current?.due ?? '')
    const phone = entry.phone ? normalizePhone(entry.phone) : (current?.phone ?? '')
    map.set(key, { name: current?.name ?? entry.person.trim(), balance, due, phone })
  }
  return Array.from(map.values()).sort(
    (a, b) => Math.abs(b.balance) - Math.abs(a.balance) || a.name.localeCompare(b.name),
  )
}

/** Digits only, no plus and no spaces. WhatsApp and SMS both want this. */
export function normalizePhone(raw: string): string {
  const digits = raw.replace(/[^\d]/g, '')
  if (digits.startsWith('00')) return digits.slice(2)
  return digits
}

/** A short message the user can send from WhatsApp or SMS. */
export function khataText(
  person: PersonTotal,
  currency: string,
  position: 'suffix' | 'prefix',
): string {
  const amount = formatMoney(Math.abs(person.balance), currency, position)
  const lines = [`Assalam-o-Alaikum ${person.name},`]
  if (person.balance > 0) {
    lines.push(`A small reminder about our khata: ${amount} is still with you.`)
  } else {
    lines.push(`A small reminder about our khata: ${amount} is still with me to return.`)
  }
  if (person.due) lines.push(`The promise date was ${relDay(person.due)}.`)
  lines.push('JazakAllah.')
  return lines.join('\n')
}

export function whatsappUrl(phone: string, text: string): string {
  const digits = normalizePhone(phone)
  return `https://wa.me/${digits}?text=${encodeURIComponent(text)}`
}

export function smsUrl(phone: string, text: string): string {
  const digits = normalizePhone(phone)
  return `sms:${digits}?&body=${encodeURIComponent(text)}`
}

/** People whose promise date is today or already gone, and who still owe or are owed. */
export function dueReminders(entries: KhataEntry[], today = todayKey()): PersonTotal[] {
  return personTotals(entries).filter(
    (person) => person.balance !== 0 && person.due !== '' && daysBetween(today, person.due) <= 0,
  )
}
