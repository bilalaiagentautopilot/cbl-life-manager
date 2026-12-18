import { useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Icon, type IconName } from '../components/Icon'
import { Check, Empty, Segmented } from '../components/ui'
import { useStore } from '../lib/store'
import {
  dayKey,
  fullDate,
  monthLabel,
  monthMatrix,
  nextRepeatDate,
  occursOn,
  parseDay,
  timeLabel,
  todayKey,
} from '../lib/dates'
import { setMark } from '../lib/marks'
import type { AppState, Task, WorkItem } from '../types'

/** Everything a day holds: events, tasks and the routines scheduled on it. */
export function dayLoad(state: AppState, key: string) {
  const events = state.events.filter((event) => occursOn(event.date, event.repeat, key))
  const tasks = state.tasks.filter((task) => task.date === key)
  const weekday = (parseDay(key).getDay() + 6) % 7
  const routines = state.work.filter(
    (item) => item.type === 'daily' && (item.days & (1 << weekday)) !== 0,
  )
  return { events, tasks, routines }
}

export function dayActivity(state: AppState, key: string): number {
  const weekday = (parseDay(key).getDay() + 6) % 7
  let count = state.habits.reduce((sum, habit) => sum + (habit.checks[key] ? 1 : 0), 0)
  count += state.work.reduce((sum, item) => {
    const scheduled = item.type !== 'daily' || (item.days & (1 << weekday)) !== 0
    return sum + (scheduled && item.checks[key] ? 1 : 0)
  }, 0)
  count += state.tasks.filter((task) => task.done && task.date === key).length
  count += state.events.filter((event) => occursOn(event.date, event.repeat, key)).length
  return count
}

type HistoryItem = { id: string; icon: IconName; title: string; sub: string }

export default function Calendar() {
  const { state, update, toast } = useStore()
  const navigate = useNavigate()
  const today = todayKey()
  const [tab, setTab] = useState<'events' | 'past'>('events')
  const [cursor, setCursor] = useState(() => {
    const now = new Date()
    return { year: now.getFullYear(), month: now.getMonth() }
  })
  const [selected, setSelected] = useState(today)
  const [multi, setMulti] = useState(false)
  const [query, setQuery] = useState('')

  const weeks = useMemo(() => monthMatrix(cursor.year, cursor.month), [cursor])
  const load = useMemo(() => dayLoad(state, selected), [state, selected])
  const isBlack = Boolean(state.blackDays[selected])
  const blackCount = Object.keys(state.blackDays).length

  const move = (delta: number) => {
    setCursor((current) => {
      const date = new Date(current.year, current.month + delta, 1)
      return { year: date.getFullYear(), month: date.getMonth() }
    })
  }

  const moveYear = (delta: number) => {
    setCursor((current) => ({ ...current, year: current.year + delta }))
  }

  const markFor = (key: string) => {
    const day = dayLoad(state, key)
    return {
      events: day.events.length,
      tasks: day.tasks.filter((task) => !task.done).length,
      done: day.tasks.filter((task) => task.done).length,
    }
  }

  const toggleTask = (task: Task) => {
    const before = { done: task.done, date: task.date }
    update((draft) => {
      const target = draft.tasks.find((item) => item.id === task.id)
      if (!target) return
      if (target.done) target.done = false
      else if (target.repeat) {
        target.date = nextRepeatDate(target.date, target.repeat)
        target.done = false
      } else target.done = true
      target.updatedAt = Date.now()
    })
    toast(before.done ? 'Task reopened' : 'Task done', {
      label: 'Undo',
      run: () =>
        update((draft) => {
          const target = draft.tasks.find((item) => item.id === task.id)
          if (!target) return
          target.done = before.done
          target.date = before.date
          target.updatedAt = Date.now()
        }),
    })
  }

  const toggleRoutine = (item: WorkItem, key: string) => {
    const before = Boolean(item.checks[key])
    update((draft) => {
      const target = draft.work.find((entry) => entry.id === item.id)
      if (!target) return
      if (target.checks[key]) delete target.checks[key]
      else target.checks[key] = true
      target.updatedAt = Date.now()
    })
    toast(before ? 'Routine reopened' : 'Routine done', {
      label: 'Undo',
      run: () =>
        update((draft) => {
          const target = draft.work.find((entry) => entry.id === item.id)
          if (!target) return
          setMark(target, key, before ? 'done' : 'none')
          target.updatedAt = Date.now()
        }),
    })
  }

  const toggleBlackOn = (key: string) => {
    const marked = Boolean(state.blackDays[key])
    update((draft) => {
      if (draft.blackDays[key]) delete draft.blackDays[key]
      else draft.blackDays[key] = true
    })
    if (key === selected) toast(marked ? 'Black day mark removed' : 'Marked as a black day')
  }

  const toggleBlack = () => toggleBlackOn(selected)

  const year = cursor.year
  const matrixDays = useMemo(() => {
    const rows: { month: number; days: string[] }[] = []
    for (let month = 0; month < 12; month += 1) {
      const total = new Date(year, month + 1, 0).getDate()
      rows.push({
        month,
        days: Array.from(
          { length: total },
          (_, index) => `${year}-${String(month + 1).padStart(2, '0')}-${String(index + 1).padStart(2, '0')}`,
        ),
      })
    }
    return rows
  }, [year])

  const history = useMemo(() => {
    const items: HistoryItem[] = []
    load.events.forEach((event) => {
      items.push({
        id: `event-${event.id}`,
        icon: 'events',
        title: event.title,
        sub: event.time ? `Event · ${timeLabel(event.time)}` : 'Event · All day',
      })
    })
    state.tasks
      .filter((task) => task.date === selected)
      .forEach((task) => {
        items.push({
          id: `task-${task.id}`,
          icon: 'tasks',
          title: task.text,
          sub: `Task · ${task.done ? 'done' : 'pending'}${task.category ? ` · ${task.category}` : ''}`,
        })
      })
    state.habits.forEach((habit) => {
      if (habit.checks[selected]) {
        items.push({ id: `habit-${habit.id}`, icon: 'tracker', title: habit.name, sub: 'Habit · done' })
      } else if (habit.missed[selected]) {
        items.push({ id: `habit-${habit.id}`, icon: 'tracker', title: habit.name, sub: 'Habit · missed' })
      }
    })
    load.routines.forEach((routine) => {
      if (!routine.checks[selected]) return
      items.push({
        id: `routine-${routine.id}`,
        icon: 'repeat',
        title: routine.text,
        sub: 'Routine · done',
      })
    })
    state.notes
      .filter((note) => dayKey(new Date(note.createdAt)) === selected)
      .forEach((note) => {
        items.push({
          id: `note-${note.id}`,
          icon: 'note',
          title: note.text.slice(0, 48) || 'Note',
          sub: 'Note · written this day',
        })
      })
    state.expiry
      .filter((item) => item.date === selected)
      .forEach((item) => {
        items.push({ id: `expiry-${item.id}`, icon: 'alert', title: item.name, sub: 'Expiry · due this day' })
      })
    return items
  }, [state, load, selected])

  const upcoming = useMemo(() => {
    const search = query.trim().toLowerCase()
    return state.events
      .filter((event) => event.date >= today)
      .filter((event) => !search || event.title.toLowerCase().includes(search))
      .sort((a, b) => a.date.localeCompare(b.date))
  }, [state.events, query, today])

  return (
    <div className={`screen calendar-page${tab === 'events' ? ' calendar-events' : ' calendar-past'}`}>
      <Segmented
        value={tab}
        onChange={setTab}
        options={[
          { value: 'events', label: 'Events' },
          { value: 'past', label: 'My Past Life' },
        ]}
      />

      {tab === 'events' ? (
        <>
          <div className="cal-left">
          <div className="card">
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 10 }}>
              <button className="icon-btn" onClick={() => move(-1)} aria-label="Previous month">
                <Icon name="chevron-left" size={18} />
              </button>
              <div style={{ flex: 1, textAlign: 'center', fontWeight: 700 }}>
                {monthLabel(cursor.year, cursor.month)}
              </div>
              <button className="icon-btn" onClick={() => move(1)} aria-label="Next month">
                <Icon name="chevron-right" size={18} />
              </button>
            </div>

            <div className="cal-grid">
              {['M', 'T', 'W', 'T', 'F', 'S', 'S'].map((day, index) => (
                <div className="cal-head" key={`${day}-${index}`}>
                  {day}
                </div>
              ))}
              {weeks.flat().map((day, index) => {
                if (!day) return <div key={`empty-${index}`} />
                const marks = markFor(day)
                const activity = marks.events + marks.tasks + marks.done
                return (
                  <button
                    key={day}
                    className={`cal-day ${day === today ? 'today' : ''} ${
                      day === selected ? 'sel' : ''
                    } ${state.blackDays[day] ? 'blackday' : ''}`}
                    onClick={() => setSelected(day)}
                    type="button"
                  >
                    {Number(day.slice(8))}
                    {activity > 0 ? <span className="cal-dot" /> : null}
                  </button>
                )
              })}
            </div>

            <div className="form-grid two" style={{ marginTop: 10 }}>
              <button
                className="btn btn-soft btn-sm"
                onClick={() => {
                  const now = new Date()
                  setCursor({ year: now.getFullYear(), month: now.getMonth() })
                  setSelected(today)
                }}
              >
                Today
              </button>
              <button
                className={`btn btn-sm ${isBlack ? 'btn-danger' : 'btn-soft'}`}
                onClick={toggleBlack}
              >
                🖤 {isBlack ? 'Unmark Black Day' : 'Mark Black Day'}
              </button>
            </div>
          </div>
          {!state.events.length && !state.tasks.length ? (
            <div className="card">
              <Empty
                icon="calendar"
                title="Nothing planned yet"
                hint="Add an event or a task and it shows up here, day by day."
              />
            </div>
          ) : null}
          </div>

          <div className="cal-side">
          <section>
            <div className="section-head">
              <h2 className="section-title">
                {selected === today ? "Today's Schedule" : fullDate(selected)}
              </h2>
              <span className="tiny">
                {load.events.length + load.tasks.length + load.routines.length}
              </span>
            </div>

            <div className="list" style={{ marginTop: 8 }}>
              {load.events.length === 0 && load.tasks.length === 0 ? (
                <p className="tiny" style={{ padding: '2px 2px 6px' }}>
                  {selected === today
                    ? 'No events scheduled for today — You\u2019re free! ✨'
                    : load.routines.length
                      ? 'No events on this date.'
                      : 'No events on this date.'}
                </p>
              ) : null}

              {load.events.map((event) => (
                <button
                  className="row"
                  key={event.id}
                  onClick={() => navigate('/events')}
                  type="button"
                >
                  <span className="tile">
                    <Icon name="events" size={17} />
                  </span>
                  <div className="row-main">
                    <p className="row-title">{event.title}</p>
                    <p className="row-sub">
                      {event.time ? timeLabel(event.time) : 'All day'}
                      {event.repeat ? ' · repeats' : ''}
                    </p>
                  </div>
                  <Icon name="chevron" size={16} />
                </button>
              ))}

              {load.tasks.map((task) => (
                <div className="row" key={task.id}>
                  <Check
                    on={task.done}
                    onClick={() => toggleTask(task)}
                    label={`Complete ${task.text}`}
                  />
                  <div className="row-main">
                    <p className={`row-title ${task.done ? 'done' : ''}`}>{task.text}</p>
                    <p className="row-sub">
                      {task.time ? timeLabel(task.time) : 'Task'}
                      {task.category ? ` · ${task.category}` : ''}
                    </p>
                  </div>
                </div>
              ))}
            </div>

            {load.routines.length ? (
              <div className="card" style={{ marginTop: 10 }}>
                <div className="section-head" style={{ marginTop: 0 }}>
                  <h2 className="accenthead">ROUTINE</h2>
                  <button
                    className="section-link"
                    onClick={() => navigate('/routines/settings')}
                    type="button"
                  >
                    Routine settings ›
                  </button>
                </div>
                <div className="chip-row" style={{ marginTop: 8 }}>
                  {load.routines.map((item) => (
                    <button
                      key={item.id}
                      className={`habitpill ${item.checks[selected] ? 'on' : ''}`}
                      onClick={() => toggleRoutine(item, selected)}
                      type="button"
                    >
                      <Icon name={item.checks[selected] ? 'check' : 'repeat'} size={13} />
                      {item.text}
                    </button>
                  ))}
                </div>
              </div>
            ) : null}

            <div className="form-grid two" style={{ marginTop: 10 }}>
              <Link className="btn btn-accent" to="/events">
                <Icon name="plus" size={16} /> Add event
              </Link>
              <Link className="btn btn-soft" to="/tasks">
                <Icon name="plus" size={16} /> Add task
              </Link>
            </div>
          </section>

          <section>
            <div className="section-head">
              <h2 className="section-title">All events</h2>
              <span className="tiny">{upcoming.length}</span>
            </div>
            <div className="field" style={{ marginTop: 8 }}>
              <input
                className="input"
                placeholder="Search current or upcoming events"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
              />
            </div>
            <div className="list" style={{ marginTop: 8 }}>
              {upcoming.length === 0 ? (
                <p className="tiny">No current or upcoming events.</p>
              ) : (
                upcoming.slice(0, 12).map((event) => (
                  <button
                    className="row"
                    key={event.id}
                    onClick={() => {
                      setSelected(event.date)
                      setCursor({
                        year: Number(event.date.slice(0, 4)),
                        month: Number(event.date.slice(5, 7)) - 1,
                      })
                    }}
                    type="button"
                  >
                    <span className="tile">
                      <Icon name="events" size={17} />
                    </span>
                    <div className="row-main">
                      <p className="row-title">{event.title}</p>
                      <p className="row-sub">
                        {fullDate(event.date)}
                        {event.time ? ` · ${timeLabel(event.time)}` : ''}
                      </p>
                    </div>
                    <Icon name="chevron" size={16} />
                  </button>
                ))
              )}
            </div>
          </section>

          <button
            className="btn btn-soft btn-block btn-sm"
            onClick={() => navigate('/events/alerts')}
            type="button"
          >
            <Icon name="bell" size={16} /> Alerts &amp; notifications
          </button>
          </div>
        </>
      ) : (
        <>
          <div className="card">
            <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <span className="badge">🖤 {blackCount} Black Days Recorded</span>
              <span style={{ flex: 1 }} />
              <button
                className={`btn btn-sm ${multi ? 'btn-primary' : 'btn-soft'}`}
                onClick={() => setMulti(!multi)}
                type="button"
              >
                🖤 {multi ? 'Done' : 'Multi-Select'}
              </button>
            </div>
            <p className="tiny" style={{ marginTop: 8 }}>
              {multi
                ? 'Tap any date to mark or unmark it as a black day.'
                : 'Tap any date in the year matrix below to view details or toggle Black Day'}
            </p>
            <div className="form-grid two" style={{ marginTop: 10 }}>
              <button
                className="btn btn-soft btn-sm"
                onClick={() => {
                  const now = new Date()
                  setCursor({ year: now.getFullYear(), month: now.getMonth() })
                  setSelected(today)
                }}
              >
                Today
              </button>
              <button
                className={`btn btn-sm ${isBlack ? 'btn-danger' : 'btn-soft'}`}
                onClick={toggleBlack}
              >
                🖤 {isBlack ? 'Unmark Black Day' : 'Mark Black Day'}
              </button>
            </div>
          </div>

          <section className="card">
            <div className="section-head" style={{ marginTop: 0 }}>
              <h2 className="accenthead">Unified Activity History</h2>
              <span className="tiny">{history.length}</span>
            </div>
            <p className="tiny">All events, habits, routines, tasks, notes and expiries for this day</p>
            <b style={{ display: 'block', marginTop: 10, fontSize: 13 }}>{fullDate(selected)}</b>
            <div className="list" style={{ marginTop: 8 }}>
              {history.length === 0 ? (
                <p className="tiny">No activities recorded for this date.</p>
              ) : (
                history.map((item) => (
                  <div className="row" key={item.id}>
                    <span className="tile">
                      <Icon name={item.icon} size={16} />
                    </span>
                    <div className="row-main">
                      <p className="row-title">{item.title}</p>
                      <p className="row-sub">{item.sub}</p>
                    </div>
                  </div>
                ))
              )}
            </div>
          </section>

          <section className="card">
            <div className="section-head" style={{ marginTop: 0 }}>
              <button className="icon-btn" onClick={() => moveYear(-1)} aria-label="Previous year">
                <Icon name="chevron-left" size={18} />
              </button>
              <h2 className="accenthead">{year}</h2>
              <button className="icon-btn" onClick={() => moveYear(1)} aria-label="Next year">
                <Icon name="chevron-right" size={18} />
              </button>
            </div>
            <p className="tiny">Year Activity Matrix</p>
            <div style={{ display: 'grid', gap: 6, marginTop: 8 }}>
              {matrixDays.map((row) => (
                <div key={row.month} style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                  <span className="tiny" style={{ width: 28 }}>
                    {monthLabel(year, row.month).slice(0, 3)}
                  </span>
                  <div style={{ display: 'flex', gap: 2, flex: 1 }}>
                    {row.days.map((day) => {
                      const activity = dayActivity(state, day)
                      const tone =
                        day > today
                          ? 0
                          : activity === 0
                            ? 0.08
                            : activity < 3
                              ? 0.28
                              : activity < 6
                                ? 0.55
                                : 0.95
                      return (
                        <button
                          key={day}
                          onClick={() => {
                            setSelected(day)
                            setCursor({ year, month: row.month })
                            if (multi) toggleBlackOn(day)
                          }}
                          title={day}
                          style={{
                            flex: 1,
                            height: 10,
                            borderRadius: 3,
                            border: state.blackDays[day]
                              ? '1px solid var(--danger)'
                              : 'none',
                            padding: 0,
                            background:
                              tone === 0
                                ? 'var(--surface-2)'
                                : `color-mix(in srgb, var(--teal) ${tone * 100}%, var(--surface-2))`,
                            cursor: 'pointer',
                          }}
                        />
                      )
                    })}
                  </div>
                </div>
              ))}
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginTop: 8 }}>
              <span className="tiny">Less</span>
              {[0.08, 0.28, 0.55, 0.95].map((tone) => (
                <span
                  key={tone}
                  style={{
                    width: 14,
                    height: 10,
                    borderRadius: 3,
                    background: `color-mix(in srgb, var(--teal) ${tone * 100}%, var(--surface-2))`,
                  }}
                />
              ))}
              <span className="tiny">More</span>
            </div>
          </section>
        </>
      )}
    </div>
  )
}
