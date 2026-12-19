import type { MeetEntry, Person } from '../types'
import { daysBetween } from './dates'
import { newId } from './util'

export function blankPerson(): Person {
  return {
    id: newId(),
    name: '',
    bio: '',
    interests: [],
    followUp: '',
    meets: [],
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

export function blankMeet(date: string): MeetEntry {
  return {
    id: newId(),
    date,
    time: '',
    topic: '',
    notes: '',
    images: [],
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

/** "cricket, food" → ["cricket", "food"], without blanks or repeats. */
export function parseInterests(value: string): string[] {
  const seen = new Set<string>()
  for (const part of value.split(',')) {
    const tag = part.trim().toLowerCase()
    if (tag) seen.add(tag)
  }
  return Array.from(seen).slice(0, 12)
}

/** Newest meet first; ties fall back to the creation time. */
export function sortMeets(meets: MeetEntry[]): MeetEntry[] {
  return meets
    .slice()
    .sort((a, b) => {
      if (a.date !== b.date) return b.date.localeCompare(a.date)
      const timeA = a.time || '00:00'
      const timeB = b.time || '00:00'
      if (timeA !== timeB) return timeB.localeCompare(timeA)
      return b.createdAt - a.createdAt
    })
}

export function lastMeet(person: Person): MeetEntry | null {
  return sortMeets(person.meets)[0] ?? null
}

/** Whole days since the last meet; null when there is no meet yet. */
export function daysSinceMeet(person: Person, today: string): number | null {
  const last = lastMeet(person)
  if (!last) return null
  const days = daysBetween(last.date, today)
  return Number.isFinite(days) ? days : null
}

export function followUpDue(person: Person, today: string): boolean {
  return Boolean(person.followUp) && person.followUp <= today
}

/** A person who has not been met for 30 days or more. Never met is not "30+ days". */
export function needsReconnect(person: Person, today: string): boolean {
  const days = daysSinceMeet(person, today)
  return days !== null && days >= 30
}

export type MeetSort = 'recent' | 'oldest' | 'name' | 'followup'

export function sortPeople(people: Person[], sort: MeetSort): Person[] {
  const stamp = (person: Person): string => lastMeet(person)?.date ?? ''
  return people.slice().sort((a, b) => {
    if (sort === 'name') return a.name.localeCompare(b.name)
    if (sort === 'followup') {
      const dueA = a.followUp || '9999-99-99'
      const dueB = b.followUp || '9999-99-99'
      if (dueA !== dueB) return dueA.localeCompare(dueB)
      return stamp(b).localeCompare(stamp(a))
    }
    if (sort === 'oldest') {
      const sa = stamp(a) || '9999-99-99'
      const sb = stamp(b) || '9999-99-99'
      if (sa !== sb) return sa.localeCompare(sb)
      return a.name.localeCompare(b.name)
    }
    if (stamp(a) !== stamp(b)) return stamp(b).localeCompare(stamp(a))
    return a.name.localeCompare(b.name)
  })
}

export function personText(person: Person): string {
  return [
    person.name,
    person.bio,
    person.interests.join(' '),
    person.meets.map((meet) => `${meet.topic} ${meet.notes}`).join(' '),
  ]
    .join(' ')
    .toLowerCase()
}

/** File ids of one meet's images. */
export function meetFileIds(meet: MeetEntry): string[] {
  return meet.images.map((image) => image.fileId)
}

/** Every file id that belongs to a person (photo and meet images). */
export function personFileIds(person: Person): string[] {
  const ids: string[] = []
  if (person.photoId) ids.push(person.photoId)
  for (const meet of person.meets) ids.push(...meetFileIds(meet))
  return ids
}
