import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { useStore } from '../lib/store'
import { addMonths, monthLabel, todayKey } from '../lib/dates'
import { newId, remove, upsert } from '../lib/util'
import { cycleMark, markOf, setMark, type Mark } from '../lib/marks'
import Routines from './Routines'
import type { Habit } from '../types'

function blank(): Habit {
  return { id: newId(), name: '', checks: {}, missed: {}, createdAt: Date.now(), updatedAt: Date.now() }
}

export default function Tracker() {
  const { state, update, toast } = useStore()
  const navigate = useNavigate()
  const today = todayKey()
  const [cursor, setCursor] = useState(() => today.slice(0, 7))
  const [editing, setEditing] = useState<Habit | null>(null)

  const days = useMemo(() => {
    const [year, month] = cursor.split('-').map(Number)
    const total = new Date(year, month, 0).getDate()
    return Array.from({ length: total }, (_, index) => `${cursor}-${String(index + 1).padStart(2, '0')}`)
  }, [cursor])

  // Habits sit together by group, so a long list stays readable.
  const ordered = useMemo(
    () =>
      [...state.habits].sort((a, b) =>
        (a.group ?? '').localeCompare(b.group ?? '') || a.name.localeCompare(b.name),
      ),
    [state.habits],
  )
  const groups = [...new Set(state.habits.map((habit) => (habit.group ?? '').trim()).filter(Boolean))]

  const doneThisMonth = state.habits.reduce(
    (sum, habit) => sum + days.filter((day) => habit.checks[day]).length,
    0,
  )
  const marked = Math.max(1, state.habits.length * days.length)

  const cycle = (habit: Habit, day: string) => {
    if (day > today) return
    const before = markOf(habit, day)
    const next: Mark = before === 'none' ? 'done' : before === 'done' ? 'missed' : 'none'
    update((draft) => {
      const target = draft.habits.find((item) => item.id === habit.id)
      if (!target) return
      cycleMark(target, day)
      target.updatedAt = Date.now()
    })
    toast(
      `${habit.name} ${next === 'done' ? 'done' : next === 'missed' ? 'marked missed' : 'mark cleared'}`,
      {
        label: 'Undo',
        run: () =>
          update((draft) => {
            const target = draft.habits.find((item) => item.id === habit.id)
            if (!target) return
            setMark(target, day, before)
            target.updatedAt = Date.now()
          }),
      },
    )
  }

  const save = (habit: Habit) => {
    const name = habit.name.trim()
    if (!name) {
      toast('Enter a habit name')
      return
    }
    update((draft) => {
      draft.habits = upsert(draft.habits, { ...habit, name, updatedAt: Date.now() })
    })
    setEditing(null)
    toast('Habit saved')
  }

  const removeHabit = (id: string) => {
    const habit = state.habits.find((item) => item.id === id)
    update((draft) => {
      draft.habits = remove(draft.habits, id)
    })
    setEditing(null)
    toast(
      'Habit deleted',
      habit
        ? {
            label: 'Undo',
            run: () =>
              update((draft) => {
                draft.habits = upsert(draft.habits, habit)
              }),
          }
        : undefined,
    )
  }

  return (
    <div className="screen">
      <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
        <button className="icon-btn" onClick={() => setCursor(addMonths(`${cursor}-01`, -1).slice(0, 7))} aria-label="Previous month">
          <Icon name="chevron-left" size={18} />
        </button>
        <div style={{ flex: 1, textAlign: 'center' }}>
          <b style={{ fontSize: 13 }}>{monthLabel(Number(cursor.slice(0, 4)), Number(cursor.slice(5)) - 1)}</b>
          <p className="tiny">
            {state.habits.length
              ? `${doneThisMonth} of ${marked} boxes ticked`
              : 'No habits yet'}
          </p>
        </div>
        <button className="icon-btn" onClick={() => setCursor(addMonths(`${cursor}-01`, 1).slice(0, 7))} aria-label="Next month">
          <Icon name="chevron-right" size={18} />
        </button>
      </div>

      <div className="form-grid two">
        <button className="btn btn-accent" onClick={() => setEditing(blank())}>
          <Icon name="plus" size={17} /> + Habit
        </button>
        <button className="btn btn-soft" onClick={() => navigate('/tracker/insights')}>
          <Icon name="goal" size={17} /> Insights
        </button>
      </div>

      {state.habits.length === 0 ? (
        <div className="card">
          <Empty
            icon="tracker"
            title="No habits yet"
            hint="Tap + Habit to start your first one."
          />
        </div>
      ) : (
        <div className="card">
          <h2 className="accenthead">HABITS THIS MONTH</h2>
          <div className="tracker-scroll" style={{ marginTop: 8 }}>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              <div className="trackrow">
                <span className="hname tiny" style={{ fontWeight: 700 }}>
                  HABIT
                </span>
                {days.map((day) => (
                  <button
                    className="dnum"
                    key={day}
                    type="button"
                    style={{ background: 'none', border: 'none', padding: 0, cursor: 'pointer' }}
                    onClick={() => navigate('/routines/settings')}
                    title="Open this day's routines"
                  >
                    {Number(day.slice(8))}
                  </button>
                ))}
              </div>
              {ordered.map((habit) => (
                <div className="trackrow" key={habit.id}>
                  <button className="hname" onClick={() => setEditing(habit)} type="button">
                    {habit.name}
                    {habit.group ? <span className="tiny habit-group">{habit.group}</span> : null}
                  </button>
                  {days.map((day) => {
                    const done = Boolean(habit.checks[day])
                    const missed = Boolean(habit.missed[day])
                    return (
                      <button
                        key={day}
                        className={`habitcell ${done ? 'done' : missed ? 'missed' : ''} ${
                          day === today ? 'today' : ''
                        } ${day > today ? 'future' : ''}`}
                        onClick={() => cycle(habit, day)}
                        type="button"
                        aria-label={`${habit.name} on ${day}: ${done ? 'done' : missed ? 'missed' : 'not marked'}`}
                      >
                        {done ? '✓' : missed ? '✕' : ''}
                      </button>
                    )
                  })}
                </div>
              ))}
            </div>
          </div>
          <p className="tiny" style={{ marginTop: 8 }}>
            Tap a box: ✓ done → ✕ missed → blank · Swipe the days sideways · Tap a date to open
            its routines
          </p>
        </div>
      )}

      <div className="section-head">
        <h2 className="accenthead">ROUTINES</h2>
        <button className="section-link" type="button" onClick={() => navigate('/routines/settings')}>
          Routine settings
        </button>
      </div>
      <Routines embedded />

      <Sheet
        open={Boolean(editing)}
        title={editing && state.habits.some((item) => item.id === editing.id) ? 'Edit habit' : 'New habit'}
        onClose={() => setEditing(null)}
        footer={
          <>
            {editing && state.habits.some((item) => item.id === editing.id) ? (
              <button className="btn btn-danger btn-sm" onClick={() => removeHabit(editing.id)}>
                <Icon name="trash" size={16} />
              </button>
            ) : null}
            <button className="btn btn-primary btn-block" onClick={() => editing && save(editing)}>
              Save
            </button>
          </>
        }
      >
        {editing ? (
          <div className="field">
            <label htmlFor="habit-name">Habit name</label>
            <input
              id="habit-name"
              className="input"
              placeholder="Habit name, e.g. Water, Walk, Quran"
              value={editing.name}
              onChange={(event) => setEditing({ ...editing, name: event.target.value })}
              autoFocus
            />
            <div className="field" style={{ marginTop: 10 }}>
              <label htmlFor="habit-group">Group (optional)</label>
              <input
                id="habit-group"
                className="input"
                list="habit-groups"
                placeholder="e.g. Health"
                value={editing.group ?? ''}
                onChange={(event) => setEditing({ ...editing, group: event.target.value })}
              />
              <datalist id="habit-groups">
                {groups.map((group) => (
                  <option key={group} value={group} />
                ))}
              </datalist>
              <p className="tiny">
                Habits with the same group sit together in the tracker.
              </p>
            </div>
            <p className="tiny">Ticks are kept per day, so a missed day never removes the habit.</p>
          </div>
        ) : null}
      </Sheet>
    </div>
  )
}
