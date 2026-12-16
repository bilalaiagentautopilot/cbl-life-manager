import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Empty, Segmented, Sheet } from '../components/ui'
import { useStore } from '../lib/store'
import { addDays, parseDay, todayKey } from '../lib/dates'
import { newId, remove, upsert } from '../lib/util'
import { cycleMark, markOf, setMark as applyMark, type Mark } from '../lib/marks'
import { usePageAction } from '../lib/pageAction'
import type { RoutineType, WorkItem } from '../types'

const DAY_NAMES = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

function weekStart(key: string): string {
  const date = parseDay(key)
  const offset = (date.getDay() + 6) % 7
  return addDays(key, -offset)
}

function monthStart(key: string): string {
  return `${key.slice(0, 7)}-01`
}

function periodKey(type: RoutineType, key: string): string {
  if (type === 'daily') return key
  if (type === 'weekly') return weekStart(key)
  return monthStart(key)
}

function blank(type: RoutineType): WorkItem {
  return {
    id: newId(),
    text: '',
    type,
    days: 0x7f,
    checks: {},
    missed: {},
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

export default function Routines({ embedded = false }: { embedded?: boolean }) {
  const { state, update, toast } = useStore()
  const navigate = useNavigate()
  const today = todayKey()
  const [type, setType] = useState<RoutineType>('daily')
  const [editing, setEditing] = useState<WorkItem | null>(null)

  const start = weekStart(today)
  const weekDays = useMemo(() => Array.from({ length: 7 }, (_, index) => addDays(start, index)), [start])
  const todayIndex = (parseDay(today).getDay() + 6) % 7
  const items = state.work.filter((item) => item.type === type)

  const markLabel = (mark: Mark) =>
    mark === 'done' ? 'done' : mark === 'missed' ? 'marked missed' : 'mark cleared'

  const cycle = (item: WorkItem, key: string) => {
    const before = markOf(item, key)
    const next: Mark = before === 'none' ? 'done' : before === 'done' ? 'missed' : 'none'
    update((draft) => {
      const target = draft.work.find((entry) => entry.id === item.id)
      if (!target) return
      cycleMark(target, key)
      target.updatedAt = Date.now()
    })
    toast(`${item.text} ${markLabel(next)}`, {
      label: 'Undo',
      run: () =>
        update((draft) => {
          const target = draft.work.find((entry) => entry.id === item.id)
          if (!target) return
          applyMark(target, key, before)
          target.updatedAt = Date.now()
        }),
    })
  }

  const setMark = (item: WorkItem, key: string, mark: Mark) => {
    const before = markOf(item, key)
    if (before === mark) return
    update((draft) => {
      const target = draft.work.find((entry) => entry.id === item.id)
      if (!target) return
      applyMark(target, key, mark)
      target.updatedAt = Date.now()
    })
    toast(`${item.text} ${markLabel(mark)}`, {
      label: 'Undo',
      run: () =>
        update((draft) => {
          const target = draft.work.find((entry) => entry.id === item.id)
          if (!target) return
          applyMark(target, key, before)
          target.updatedAt = Date.now()
        }),
    })
  }

  const save = (item: WorkItem) => {
    if (!item.text.trim()) return
    update((draft) => {
      draft.work = upsert(draft.work, {
        ...item,
        text: item.text.trim(),
        days: item.days || 0x7f,
        updatedAt: Date.now(),
      })
    })
    setEditing(null)
    toast('Routine saved')
  }

  const removeItem = (id: string) => {
    update((draft) => {
      draft.work = remove(draft.work, id)
    })
    setEditing(null)
    toast('Routine deleted')
  }

  const TEMPLATES: Record<'morning' | 'office' | 'travel', string[]> = {
    morning: ['Fajr', 'Drink water', 'Stretch 5 min', 'Plan the day'],
    office: ['Inbox to zero', 'Stand-up call', 'Review today tasks', 'Clear the desk'],
    travel: ['Pack the bag', 'Charge devices', 'Check tickets', 'Lock the house'],
  }

  const addTemplate = (name: 'morning' | 'office' | 'travel') => {
    const created = TEMPLATES[name].map((text) => ({ ...blank(type), text }))
    update((draft) => {
      draft.work = [...created, ...draft.work]
    })
    toast(`${created.length} ${name} routines added`, {
      label: 'Undo',
      run: () =>
        update((draft) => {
          draft.work = draft.work.filter((item) => !created.some((row) => row.id === item.id))
        }),
    })
  }

  const period = periodKey(type, today)
  const periodDone =
    type === 'daily'
      ? items.filter((item) => weekDays.some((key) => item.checks[key])).length
      : items.filter((item) => item.checks[period]).length
  const periodMissed =
    type === 'daily'
      ? items.filter((item) => weekDays.some((key) => item.missed[key])).length
      : items.filter((item) => item.missed[period]).length

  usePageAction({ label: 'New routine', icon: 'plus', onClick: () => setEditing(blank(type)) })

  return (
    <div className={embedded ? 'embed-body' : 'screen'}>
      <Segmented
        value={type}
        onChange={setType}
        options={[
          { value: 'daily', label: 'Daily' },
          { value: 'weekly', label: 'Weekly' },
          { value: 'monthly', label: 'Monthly' },
        ]}
      />

      <button className="bannerrow" onClick={() => navigate('/routines/settings')} type="button">
        <Icon name="repeat" size={19} />
        <span style={{ flex: 1 }}>
          <b>Routine settings</b>
          <span>Day-wise daily routines, copy a day, reorder</span>
        </span>
        <span className="chev">›</span>
      </button>

      {items.length === 0 ? (
        <div className="card">
          <Empty
            icon="repeat"
            title="No routines yet"
            hint="Routines are the things you repeat — prayers, gym, water, a weekly review."
            action={
              <div style={{ display: 'grid', gap: 10, justifyItems: 'center' }}>
                <button className="btn btn-accent btn-sm" onClick={() => setEditing(blank(type))}>
                  <Icon name="plus" size={16} /> Add routine
                </button>
                <p className="tiny">Or start from a template:</p>
                <div className="chip-row" style={{ justifyContent: 'center' }}>
                  {(['morning', 'office', 'travel'] as const).map((name) => (
                    <button
                      key={name}
                      className="chip"
                      onClick={() => addTemplate(name)}
                      type="button"
                    >
                      {name[0].toUpperCase() + name.slice(1)}
                    </button>
                  ))}
                </div>
              </div>
            }
          />
        </div>
      ) : (
        <div className="card">
          {type === 'daily' ? (
            <>
              <div className="routine-grid" style={{ marginBottom: 8 }}>
                <span />
                {weekDays.map((key, index) => (
                  <span
                    className="cal-head"
                    key={key}
                    style={index === todayIndex ? { color: 'var(--teal)', fontWeight: 800 } : undefined}
                  >
                    {DAY_NAMES[index][0]}
                  </span>
                ))}
              </div>
              <div style={{ display: 'grid', gap: 10 }}>
                {items.map((item) => {
                  const done = weekDays.filter((key) => item.checks[key]).length
                  return (
                    <div className="routine-grid" key={item.id}>
                      <button
                        className="routine-name"
                        style={{ textAlign: 'left' }}
                        onClick={() => setEditing(item)}
                      >
                        {item.text}
                        <span className="tiny" style={{ display: 'block', fontWeight: 400 }}>
                          {done}/7
                        </span>
                      </button>
                      {weekDays.map((key) => {
                        const index = (parseDay(key).getDay() + 6) % 7
                        const scheduled = (item.days & (1 << index)) !== 0
                        const isDone = Boolean(item.checks[key])
                        const isMissed = Boolean(item.missed[key])
                        return (
                          <button
                            key={key}
                            className={`mark ${isDone ? 'done' : ''} ${isMissed ? 'missed' : ''}`}
                            onClick={() => cycle(item, key)}
                            disabled={!scheduled}
                            style={scheduled ? undefined : { opacity: 0.25 }}
                            aria-label={`${item.text} on ${key}`}
                          >
                            {isDone ? '✓' : isMissed ? '✕' : ''}
                          </button>
                        )
                      })}
                    </div>
                  )
                })}
              </div>
              <p className="tiny" style={{ marginTop: 12 }}>
                Tap a square once for done, twice for missed, a third time to clear it.
              </p>
            </>
          ) : (
            <div style={{ display: 'grid', gap: 14 }}>
              {items.map((item) => {
                const done = Boolean(item.checks[period])
                const missed = Boolean(item.missed[period])
                const total = Object.keys(item.checks).filter((key) =>
                  key.startsWith(type === 'monthly' ? period.slice(0, 7) : period),
                ).length
                return (
                  <div key={item.id}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                      <button
                        className="row-main"
                        style={{ textAlign: 'left' }}
                        onClick={() => setEditing(item)}
                      >
                        <p className="row-title">{item.text}</p>
                        <p className="row-sub">
                          {type === 'weekly' ? 'This week' : 'This month'} · {total} done
                        </p>
                      </button>
                      <span className={`badge ${done ? 'low' : missed ? 'high' : ''}`}>
                        {done ? 'Done' : missed ? 'Missed' : 'Open'}
                      </span>
                    </div>
                    <div style={{ display: 'flex', gap: 8, marginTop: 8 }}>
                      <button
                        className="btn btn-soft btn-sm"
                        style={{ flex: 1 }}
                        onClick={() => setMark(item, period, 'none')}
                      >
                        Clear
                      </button>
                      <button
                        className="btn btn-soft btn-sm"
                        style={{ flex: 1, color: 'var(--danger)' }}
                        onClick={() => setMark(item, period, 'missed')}
                      >
                        Missed
                      </button>
                      <button
                        className="btn btn-accent btn-sm"
                        style={{ flex: 1 }}
                        onClick={() => setMark(item, period, 'done')}
                      >
                        Done
                      </button>
                    </div>
                  </div>
                )
              })}
            </div>
          )}
        </div>
      )}

      {items.length > 0 ? (
        <div className="card">
          <p className="section-title" style={{ marginBottom: 10 }}>
            This {type === 'daily' ? 'week' : type === 'weekly' ? 'week' : 'month'}
          </p>
          <div className="stats">
            <div className="stat">
              <b>{periodDone}</b>
              <span>Done</span>
            </div>
            <div className="stat">
              <b>{periodMissed}</b>
              <span>Missed</span>
            </div>
            <div className="stat">
              <b>{items.length ? Math.round((periodDone / items.length) * 100) : 0}%</b>
              <span>Rate</span>
            </div>
          </div>
        </div>
      ) : null}

      <button className="fab" onClick={() => setEditing(blank(type))} aria-label="Add routine">
        <Icon name="plus" size={24} />
      </button>

      <RoutineEditor
        key={editing?.id ?? 'none'}
        item={editing}
        onClose={() => setEditing(null)}
        onSave={save}
        onDelete={removeItem}
      />
    </div>
  )
}

function RoutineEditor({
  item,
  onClose,
  onSave,
  onDelete,
}: {
  item: WorkItem | null
  onClose: () => void
  onSave: (item: WorkItem) => void
  onDelete: (id: string) => void
}) {
  const [draft, setDraft] = useState<WorkItem | null>(item)
  if (!item || !draft) return null
  const set = (patch: Partial<WorkItem>) => setDraft({ ...draft, ...patch })
  const existing = Boolean(item.text)
  const toggleDay = (index: number) => {
    const next = draft.days ^ (1 << index)
    set({ days: next === 0 ? 0x7f : next })
  }

  return (
    <Sheet
      open
      title={existing ? 'Edit routine' : 'New routine'}
      onClose={onClose}
      footer={
        <>
          {existing ? (
            <button className="btn btn-danger btn-sm" onClick={() => onDelete(draft.id)}>
              <Icon name="trash" size={17} />
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
            {existing ? 'Save changes' : 'Add routine'}
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="routine-name">Routine</label>
        <input
          id="routine-name"
          className="input"
          placeholder="e.g. Read 10 pages"
          value={draft.text}
          onChange={(change) => set({ text: change.target.value })}
          autoFocus
        />
      </div>

      <div className="field">
        <span className="field-label">Frequency</span>
        <Segmented
          value={draft.type}
          onChange={(value) => set({ type: value })}
          options={[
            { value: 'daily', label: 'Daily' },
            { value: 'weekly', label: 'Weekly' },
            { value: 'monthly', label: 'Monthly' },
          ]}
        />
      </div>

      {draft.type === 'daily' ? (
        <div className="field">
          <span className="field-label">Days</span>
          <div className="chip-row">
            {DAY_NAMES.map((name, index) => (
              <button
                key={name}
                type="button"
                className={`chip ${(draft.days & (1 << index)) !== 0 ? 'on' : ''}`}
                onClick={() => toggleDay(index)}
              >
                {name}
              </button>
            ))}
          </div>
        </div>
      ) : null}

      <p className="tiny">
        Weekly routines are marked once per week, monthly once per month. Past marks stay in the
        record.
      </p>
    </Sheet>
  )
}
