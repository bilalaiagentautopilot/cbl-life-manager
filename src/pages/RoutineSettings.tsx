import { useMemo, useState } from 'react'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import { useStore } from '../lib/store'
import { parseDay, todayKey } from '../lib/dates'
import { newId } from '../lib/util'
import { usePageAction } from '../lib/pageAction'
import type { WorkItem } from '../types'

const DAY_NAMES = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

function todayIndex(): number {
  return (parseDay(todayKey()).getDay() + 6) % 7
}

function scheduledOn(item: WorkItem, index: number): boolean {
  return (item.days & (1 << index)) !== 0 || item.days === 0
}

export default function RoutineSettings() {
  const { state, update, toast } = useStore()
  const [day, setDay] = useState(todayIndex())
  const [editing, setEditing] = useState<WorkItem | null>(null)
  const [copying, setCopying] = useState(false)
  const [targets, setTargets] = useState<number[]>([])

  const routines = useMemo(
    () => state.work.filter((item) => item.type === 'daily'),
    [state.work],
  )
  const dayItems = routines.filter((item) => scheduledOn(item, day))
  const dayLabel = DAY_NAMES[day]

  const move = (item: WorkItem, direction: -1 | 1) => {
    update((draft) => {
      const index = draft.work.findIndex((entry) => entry.id === item.id)
      const target = index + direction
      if (index < 0 || target < 0 || target >= draft.work.length) return
      const [row] = draft.work.splice(index, 1)
      draft.work.splice(target, 0, row)
    })
  }

  const removeItem = async (item: WorkItem) => {
    const ok = await askConfirm({
      title: 'Delete this routine?',
      body: 'Its ticks and missed days go with it.',
      confirmLabel: 'Delete routine',
      danger: true,
    })
    if (!ok) return
    update((draft) => {
      draft.work = draft.work.filter((entry) => entry.id !== item.id)
    })
    setEditing(null)
    toast('Routine deleted')
  }

  const copyDay = () => {
    if (!dayItems.length) {
      toast('Nothing to copy for this day')
      return
    }
    if (!targets.length) {
      toast('Choose at least one day')
      return
    }
    update((draft) => {
      for (const item of dayItems) {
        const target = draft.work.find((entry) => entry.id === item.id)
        if (!target) continue
        for (const index of targets) target.days = target.days | (1 << index)
        target.updatedAt = Date.now()
      }
    })
    setCopying(false)
    setTargets([])
    toast(`${dayItems.length} routines copied to ${targets.map((index) => DAY_NAMES[index]).join(', ')}`)
  }

  usePageAction({ label: 'New routine', icon: 'plus', onClick: () => setEditing(blank(day)) })

  return (
    <div className="screen">
      <div className="chip-row">
        {DAY_NAMES.map((name, index) => (
          <button
            key={name}
            className={`chip ${day === index ? 'on' : ''}`}
            onClick={() => setDay(index)}
            type="button"
          >
            {name}
            {index === todayIndex() ? ' · Today' : ''}
          </button>
        ))}
      </div>

      <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        <div style={{ flex: 1 }}>
          <p className="section-title">{dayLabel} routines</p>
          <p className="tiny">
            {dayItems.length} {dayItems.length === 1 ? 'routine' : 'routines'} · {day === todayIndex() ? 'today' : 'day-wise'}
          </p>
        </div>
        <button className="btn btn-soft btn-sm" onClick={() => setCopying(true)}>
          <Icon name="share" size={15} /> Copy day
        </button>
      </div>

      {dayItems.length === 0 ? (
        <div className="card">
          <Empty
            icon="repeat"
            title={`No daily routine for ${dayLabel} yet.`}
            hint="Tap + Add routine to create one."
            action={
              <button
                className="btn btn-accent btn-sm"
                onClick={() => setEditing(blank(day))}
              >
                <Icon name="plus" size={16} /> Add routine
              </button>
            }
          />
        </div>
      ) : (
        <div className="list">
          {dayItems.map((item) => (
            <div className="row" key={item.id}>
              <button
                className="row-main"
                style={{ textAlign: 'left' }}
                onClick={() => setEditing(item)}
              >
                <p className="row-title">{item.text}</p>
                <p className="row-sub">
                  {DAY_NAMES.filter((_, index) => scheduledOn(item, index)).join(' · ')}
                </p>
              </button>
              <button
                className="icon-btn"
                style={{ width: 32, height: 32 }}
                aria-label="Move up"
                onClick={() => move(item, -1)}
              >
                <Icon name="chevron" size={15} />
                <span className="tiny" style={{ position: 'absolute', marginTop: -14 }}>↑</span>
              </button>
              <button
                className="icon-btn"
                style={{ width: 32, height: 32 }}
                aria-label="Move down"
                onClick={() => move(item, 1)}
              >
                <Icon name="chevron" size={15} />
                <span className="tiny" style={{ position: 'absolute', marginTop: 14 }}>↓</span>
              </button>
              <button
                className="icon-btn"
                style={{ width: 32, height: 32, color: 'var(--danger)' }}
                aria-label="Delete routine"
                onClick={() => removeItem(item)}
              >
                <Icon name="close" size={15} />
              </button>
            </div>
          ))}
        </div>
      )}

      <p className="tiny">Tap a routine to edit it. Use ↑ ↓ to reorder and × to delete.</p>

      <button className="fab" onClick={() => setEditing(blank(day))} aria-label="Add routine">
        <Icon name="plus" size={24} />
      </button>

      <Sheet
        open={Boolean(editing)}
        title={editing && state.work.some((item) => item.id === editing.id) ? 'Edit routine' : 'New routine'}
        onClose={() => setEditing(null)}
        footer={
          <>
            {editing && state.work.some((item) => item.id === editing.id) ? (
              <button className="btn btn-danger btn-sm" onClick={() => editing && removeItem(editing)}>
                <Icon name="trash" size={16} />
              </button>
            ) : null}
            <button
              className="btn btn-primary btn-block"
              onClick={() => {
                if (!editing) return
                if (!editing.text.trim()) {
                  toast('Enter a routine')
                  return
                }
                update((draft) => {
                  const existing = draft.work.find((item) => item.id === editing.id)
                  if (existing) {
                    existing.text = editing.text.trim()
                    existing.days = editing.days
                    existing.updatedAt = Date.now()
                  } else {
                    draft.work = [{ ...editing, text: editing.text.trim() }, ...draft.work]
                  }
                })
                setEditing(null)
                toast('Routine saved')
              }}
            >
              Save
            </button>
          </>
        }
      >
        {editing ? (
          <>
            <div className="field">
              <label htmlFor="routine-edit-name">Routine</label>
              <input
                id="routine-edit-name"
                className="input"
                placeholder="e.g. Morning walk"
                value={editing.text}
                onChange={(event) => setEditing({ ...editing, text: event.target.value })}
                autoFocus
              />
            </div>
            <div className="field">
              <span className="field-label">REPEAT ON</span>
              <div className="chip-row">
                {DAY_NAMES.map((name, index) => (
                  <button
                    key={name}
                    type="button"
                    className={`chip ${scheduledOn(editing, index) ? 'on' : ''}`}
                    onClick={() =>
                      setEditing({ ...editing, days: editing.days ^ (1 << index) })
                    }
                  >
                    {name}
                  </button>
                ))}
              </div>
              <p className="tiny">Choose at least one day.</p>
            </div>
          </>
        ) : null}
      </Sheet>

      <Sheet
        open={copying}
        title={`Copy ${dayLabel} routines to`}
        onClose={() => setCopying(false)}
        footer={
          <button className="btn btn-primary btn-block" onClick={copyDay}>
            Copy day
          </button>
        }
      >
        <div className="chip-row">
          {DAY_NAMES.map((name, index) => (
            <button
              key={name}
              type="button"
              className={`chip ${targets.includes(index) ? 'on' : ''}`}
              onClick={() =>
                setTargets((current) =>
                  current.includes(index)
                    ? current.filter((value) => value !== index)
                    : [...current, index],
                )
              }
              disabled={index === day}
            >
              {name}
            </button>
          ))}
        </div>
        <p className="tiny">
          {dayItems.length} routines from {dayLabel} will also repeat on the chosen days.
        </p>
      </Sheet>
    </div>
  )
}

function blank(dayIndex: number): WorkItem {
  return {
    id: newId(),
    text: '',
    type: 'daily',
    days: 1 << dayIndex,
    checks: {},
    missed: {},
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}
