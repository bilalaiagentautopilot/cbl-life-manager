import { newId } from '../../lib/util'
import type { ExpiryItem, ExpiryKind, Letter, RescueItem, RescueKind } from '../../types'

export const EXPIRY_KINDS: { value: ExpiryKind; label: string }[] = [
  { value: 'document', label: 'Document' },
  { value: 'medicine', label: 'Medicine' },
  { value: 'card', label: 'Card' },
  { value: 'subscription', label: 'Subscription' },
]

/** APK `family_kind_*` names for the editor, `family_group_*` headings on the list. */
export const RESCUE_KINDS: { value: RescueKind; label: string; group: string; hint: string }[] = [
  {
    value: 'contact',
    label: 'Emergency contact',
    group: 'Emergency contacts',
    hint: 'Who to call, e.g. Abbu / Nani',
  },
  {
    value: 'account',
    label: 'Bank / JazzCash / Easypaisa',
    group: 'Accounts',
    hint: 'Meezan Bank · last 4 · branch',
  },
  {
    value: 'papers',
    label: 'Document location',
    group: 'Where the papers are',
    hint: 'CNIC file · blue almirah top drawer',
  },
  {
    value: 'wish',
    label: 'Note for after me',
    group: 'Do this after me',
    hint: 'Close the Netflix account',
  },
]

export function blankExpiry(): ExpiryItem {
  return {
    id: newId(),
    name: '',
    kind: 'document',
    date: '',
    note: '',
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

export function blankRescue(kind: RescueKind): RescueItem {
  return {
    id: newId(),
    kind,
    name: '',
    detail: '',
    phone: '',
    link: '',
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

export function blankLetter(): Letter {
  return { id: newId(), body: '', writtenAt: Date.now(), openAt: 0 }
}

export function dayOf(ms: number): string {
  const date = new Date(ms)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(
    date.getDate(),
  ).padStart(2, '0')}`
}


export function atNine(key: string): number {
  const [y, m, d] = key.split('-').map(Number)
  return new Date(y, m - 1, d, 9, 0, 0, 0).getTime()
}
