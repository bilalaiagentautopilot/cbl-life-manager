import { describe, expect, it } from 'vitest'
import { initialState } from '../types'
import type { DocItem, Folder, KhataEntry } from '../types'
import { formatMoney } from './util'
import { decryptBackup, encryptBackup, importBackupText } from './backup'
import { nextRepeatDate, occursOn } from './dates'
import { visibleDocCount, visibleFolderCount } from './folderLock'
import {
  dueReminders,
  khataText,
  normalizePhone,
  personTotals,
  smsUrl,
  whatsappUrl,
} from './khata'

const entry = (over: Partial<KhataEntry>): KhataEntry => ({
  id: over.id ?? 'e1',
  person: 'Ali',
  kind: 'gave',
  amount: 1000,
  date: '2026-01-01',
  note: '',
  due: '',
  phone: '',
  createdAt: 0,
  updatedAt: 0,
  ...over,
})

describe('money text', () => {
  it('keeps the currency where the user chose it', () => {
    expect(formatMoney(1500, 'PKR', 'suffix')).toBe('1,500 PKR')
    expect(formatMoney(1500, 'PKR', 'prefix')).toBe('PKR 1,500')
    expect(formatMoney(-250, 'PKR', 'suffix')).toBe('-250 PKR')
  })
})

describe('repeat dates', () => {
  it('moves a monthly repeat to the last day of a short month', () => {
    expect(nextRepeatDate('2027-01-31', 'monthly')).toBe('2027-02-28')
    expect(nextRepeatDate('2027-01-10', 'daily')).toBe('2027-01-11')
  })

  it('matches a weekly repeat on the same weekday', () => {
    expect(occursOn('2026-12-07', 'weekly', '2026-12-14')).toBe(true)
    expect(occursOn('2026-12-07', 'weekly', '2026-12-15')).toBe(false)
  })
})

describe('khata balances', () => {
  const list = [
    entry({ id: 'a', person: 'Ali', kind: 'gave', amount: 5000, due: '2026-12-10' }),
    entry({ id: 'b', person: 'ali ', kind: 'got', amount: 2000 }),
    entry({ id: 'c', person: 'Sara', kind: 'took', amount: 700 }),
  ]

  it('groups names without case and adds both sides', () => {
    const people = personTotals(list)
    expect(people).toHaveLength(2)
    const ali = people.find((person) => person.name.toLowerCase() === 'ali')
    expect(ali?.balance).toBe(3000)
    const sara = people.find((person) => person.name === 'Sara')
    expect(sara?.balance).toBe(-700)
  })

  it('finds people whose promise date has arrived', () => {
    expect(dueReminders(list, '2026-12-12').map((person) => person.name)).toEqual(['Ali'])
  })

  it('writes a clear message and clean links', () => {
    const ali = personTotals(list).find((person) => person.name.toLowerCase() === 'ali')!
    const text = khataText(ali, 'PKR', 'suffix')
    expect(text).toContain('3,000 PKR')
    expect(text).toContain('Ali')
    expect(normalizePhone('+92 (300) 123-4567')).toBe('923001234567')
    expect(whatsappUrl('0300-1234567', 'Hi there')).toContain('https://wa.me/03001234567')
    expect(smsUrl('03001234567', 'Hi there')).toContain('sms:03001234567?&body=Hi%20there')
  })
})

describe('locked folders', () => {
  const folders: Folder[] = [
    { id: 'open', name: 'Open', createdAt: 0 },
    { id: 'shut', name: 'Shut', pinHash: 'abc', pinSalt: 's', createdAt: 0 },
  ]
  const docs = [
    { id: '1', name: 'a.txt', mime: 'text/plain', size: 1, folderId: 'open', fileId: 'f1', starred: false, createdAt: 0, updatedAt: 0 },
    { id: '2', name: 'b.txt', mime: 'text/plain', size: 1, folderId: 'shut', fileId: 'f2', starred: false, createdAt: 0, updatedAt: 0 },
  ] as DocItem[]
  const state = { ...initialState(), folders, docs }

  it('counts only the files the user may see', () => {
    expect(visibleDocCount(state, {})).toBe(1)
    expect(visibleDocCount(state, { shut: true })).toBe(2)
  })

  it('hides the count of a locked folder', () => {
    expect(visibleFolderCount(state, {}, 'shut')).toBeNull()
    expect(visibleFolderCount(state, {}, 'open')).toBe(1)
  })
})

describe('encrypted backups', () => {
  const backup = {
    app: 'CBL Life Manager' as const,
    format: 'web' as const,
    version: 1 as const,
    exportedAt: 1,
    state: {
      ...initialState(),
      notes: [
        {
          id: 'n1',
          text: 'private note',
          tags: [],
          createdAt: 0,
          updatedAt: 0,
          pinned: false,
        },
      ],
    },
  }

  it('hides the data until the right password opens it', async () => {
    const locked = await encryptBackup(backup, 'secret123')
    const file = JSON.stringify(locked)
    expect(locked.format).toBe('web-encrypted')
    expect(file).not.toContain('private note')
    const opened = await decryptBackup(locked as unknown as Record<string, unknown>, 'secret123')
    expect(opened.state.notes[0].text).toBe('private note')
    await expect(decryptBackup(locked as unknown as Record<string, unknown>, 'wrong-pass')).rejects.toThrow()
  })

  it('imports an encrypted backup with the same password', async () => {
    const locked = await encryptBackup(backup, 'secret123')
    const result = await importBackupText(JSON.stringify(locked), 'secret123')
    expect(result.state.notes[0].text).toBe('private note')
    await expect(importBackupText(JSON.stringify(locked))).rejects.toThrow('password')
    await expect(importBackupText(JSON.stringify(locked), 'wrong-pass')).rejects.toThrow()
  })
})
