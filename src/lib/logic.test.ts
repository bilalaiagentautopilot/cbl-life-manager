import { describe, expect, it } from 'vitest'
import { initialState } from '../types'
import type { DocItem, Folder, KhataEntry, Person } from '../types'
import { formatMoney } from './util'
import { decryptBackup, encryptBackup, importBackupText, previewBackupText } from './backup'
import { stateFileRefs } from './fileRefs'
import { nextRepeatDate, occursOn } from './dates'
import { lastMeet, needsReconnect, parseInterests, personFileIds, sortMeets } from './meets'
import { aliveItems, mergeTombstones, tidyTombstones } from './syncMerge'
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

  it('keeps Last Meet people and meet history in the backup', async () => {
    const withPerson = {
      ...backup,
      state: {
        ...backup.state,
        people: [
          {
            id: 'p1',
            name: 'Ali',
            bio: 'Friend',
            interests: ['cricket'],
            followUp: '',
            meets: [
              {
                id: 'm1',
                date: '2026-12-01',
                time: '18:30',
                topic: 'New job',
                notes: '',
                images: [],
                createdAt: 0,
                updatedAt: 0,
              },
            ],
            createdAt: 0,
            updatedAt: 0,
          },
        ],
      },
    }
    const locked = await encryptBackup(withPerson, 'secret123')
    const result = await importBackupText(JSON.stringify(locked), 'secret123')
    expect(result.state.people?.[0]?.name).toBe('Ali')
    expect(result.state.people?.[0]?.interests).toEqual(['cricket'])
    expect(result.state.people?.[0]?.meets[0]?.topic).toBe('New job')
  })
})

describe('Last Meet helpers', () => {
  const meet = (id: string, date: string, time = '') => ({
    id,
    date,
    time,
    topic: '',
    notes: '',
    images: [],
    createdAt: 0,
    updatedAt: 0,
  })
  const person = (over: Partial<Person> = {}): Person => ({
    id: 'p1',
    name: 'Ali',
    bio: '',
    interests: [],
    followUp: '',
    meets: [],
    createdAt: 0,
    updatedAt: 0,
    ...over,
  })

  it('sorts meets newest first and picks the last one', () => {
    const list = [meet('a', '2026-11-01'), meet('b', '2026-12-10'), meet('c', '2026-12-10', '18:00')]
    expect(sortMeets(list).map((item) => item.id)).toEqual(['c', 'b', 'a'])
    expect(lastMeet(person({ meets: list }))?.id).toBe('c')
    expect(lastMeet(person())).toBeNull()
  })

  it('marks 30+ days only for people who were met before', () => {
    expect(needsReconnect(person(), '2026-12-19')).toBe(false)
    expect(needsReconnect(person({ meets: [meet('a', '2026-11-19')] }), '2026-12-19')).toBe(true)
    expect(needsReconnect(person({ meets: [meet('a', '2026-12-01')] }), '2026-12-19')).toBe(false)
  })

  it('cleans interest text and lists every person file', () => {
    expect(parseInterests('Cricket, food, cricket , ')).toEqual(['cricket', 'food'])
    const withFiles = person({
      photoId: 'photo',
      meets: [{ ...meet('a', '2026-12-01'), images: [{ id: 'i1', name: 'a.jpg', mime: 'image/jpeg', size: 1, fileId: 'img1' }] }],
    })
    expect(personFileIds(withFiles)).toEqual(['photo', 'img1'])
  })

  it('knows every file the data still points to', () => {
    const state = {
      ...initialState(),
      docs: [{ id: 'd1', name: 'a.pdf', mime: 'application/pdf', size: 1, folderId: '', fileId: 'doc1', starred: false, createdAt: 0, updatedAt: 0 }],
      expenses: [{ id: 'e1', label: 'Food', category: 'Food', kind: 'out' as const, amount: 10, date: '2026-12-01', note: '', receiptId: 'r1', createdAt: 0, updatedAt: 0 }],
      people: [person({ photoId: 'photo', meets: [{ ...meet('a', '2026-12-01'), images: [{ id: 'i1', name: 'a.jpg', mime: 'image/jpeg', size: 1, fileId: 'img1' }] }] })],
    }
    const ids = stateFileRefs(state).map((ref) => ref.fileId)
    expect(ids).toEqual(expect.arrayContaining(['doc1', 'r1', 'photo', 'img1']))
  })
})

describe('sync tombstones', () => {
  const item = (id: string, updatedAt: number) => ({ id, updatedAt })

  it('keeps a deleted item deleted after merging with an older copy', () => {
    // Phone A deleted Ali at t=200. Phone B still has Ali from t=100.
    const merged = mergeTombstones({ p1: 200 }, {})
    const fromA = aliveItems([item('p1', 100), item('p2', 150)], merged)
    const fromB = aliveItems([item('p1', 100), item('p2', 150)], merged)
    expect(fromA.map((x) => x.id)).toEqual(['p2'])
    expect(fromB.map((x) => x.id)).toEqual(['p2'])
  })

  it('keeps the newest delete time from both phones', () => {
    expect(mergeTombstones({ a: 100, b: 300 }, { b: 250, c: 200 })).toEqual({
      a: 100,
      b: 300,
      c: 200,
    })
  })

  it('treats an edit after the delete as alive and clears the record', () => {
    const merged = mergeTombstones({ p1: 200 }, {})
    expect(aliveItems([item('p1', 300)], merged).map((x) => x.id)).toEqual(['p1'])
    expect(tidyTombstones(merged, ['p1'], 400)).toEqual({})
  })

  it('drops very old delete records and keeps recent ones', () => {
    const now = 400 * 86400000
    const kept = tidyTombstones({ old: 1, fresh: now - 1000 }, [], now)
    expect(kept).toEqual({ fresh: now - 1000 })
  })
})

describe('import preview', () => {
  it('shows counts, files and the backup date before replacing data', async () => {
    const state = {
      ...initialState(),
      tasks: [
        {
          id: 't1',
          text: 'Call Ali',
          done: false,
          category: 'Personal',
          date: '2026-12-19',
          time: '',
          priority: '' as const,
          repeat: '' as const,
          reminderMinutes: -1,
          createdAt: 0,
          updatedAt: 0,
        },
      ],
      people: [
        {
          id: 'p1',
          name: 'Ali',
          bio: '',
          interests: [],
          followUp: '',
          meets: [
            {
              id: 'm1',
              date: '2026-12-01',
              time: '',
              topic: 'Work',
              notes: '',
              images: [],
              createdAt: 0,
              updatedAt: 0,
            },
          ],
          createdAt: 0,
          updatedAt: 0,
        },
      ],
    }
    const backup = {
      app: 'CBL Life Manager',
      format: 'web',
      version: 1,
      exportedAt: 1700000000000,
      state,
      files: {},
    }
    const preview = await previewBackupText(JSON.stringify(backup))
    expect(preview.source).toBe('web')
    expect(preview.exportedAt).toBe(1700000000000)
    expect(preview.rows).toEqual(
      expect.arrayContaining([
        { label: 'Tasks', count: 1 },
        { label: 'Last Meet people', count: 1 },
        { label: 'Last Meet history', count: 1 },
      ]),
    )
    // 5 default folders + 1 task + 1 person + 1 meet
    expect(preview.total).toBe(8)
    expect(preview.fileCount).toBe(0)
  })
})
