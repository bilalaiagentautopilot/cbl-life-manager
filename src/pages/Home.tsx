import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Icon, type IconName } from '../components/Icon'
import { Check, Ring, Sheet } from '../components/ui'
import { useStore } from '../lib/store'
import {
  addDays,
  daysBetween,
  fullDate,
  hijriDate,
  minutesOf,
  monthLabel,
  nextRepeatDate,
  occursOn,
  parseDay,
  relDay,
  relativeTime,
  timeLabel,
  todayKey,
} from '../lib/dates'
import { activeStreak, bestDay, dayScores, habitStreak } from '../lib/streaks'
import { permissionState, requestNotificationPermission } from '../lib/notifications'
import { newId, remove, upsert } from '../lib/util'
import { cycleMark, markOf, setMark, toggleDone, type Mark } from '../lib/marks'
import { formatMoney } from '../lib/util'
import { listSnapshots, snapshotLabel } from '../lib/snapshots'
import { addCall, callLabel, listCalls, removeCall, type ScheduledCall } from '../lib/calls'
import { followUpDue, lastMeet, sortPeople } from '../lib/meets'
import { usePageAction } from '../lib/pageAction'
import { PAGES } from '../lib/pages'
import type { Habit, KhataEntry, Note, Task, WorkItem } from '../types'

interface TodayRow {
  key: string
  mins: number
  title: string
  sub: string
  icon: IconName
  done: boolean
  onToggle?: () => void
  to?: string
}

type PanelKey =
  | 'task'
  | 'habit'
  | 'routine'
  | 'event'
  | 'expiry'
  | 'khata'
  | 'note'
  | 'call'
  | 'meet'

const CARD_ROUTES: Record<PanelKey, string> = {
  task: '/tasks',
  habit: '/tracker',
  routine: '/routines',
  event: '/events',
  expiry: '/self?tab=expiry',
  khata: '/khata',
  note: '/notes',
  call: '/settings',
  meet: '/last-meet',
}

function scheduled(item: WorkItem, key: string): boolean {
  if (item.type !== 'daily') return true
  return (item.days & (1 << ((parseDay(key).getDay() + 6) % 7))) !== 0
}

export default function Home() {
  const { state, update, toast } = useStore()
  const navigate = useNavigate()
  const today = todayKey()

  const [selected, setSelected] = useState(today)
  const [panel, setPanel] = useState<PanelKey | null>(null)
  const [adding, setAdding] = useState(false)
  const [allTools, setAllTools] = useState(false)
  const [workMode, setWorkMode] = useState<'daily' | 'weekly' | 'monthly'>('daily')
  const [calls, setCalls] = useState<ScheduledCall[]>(() => listCalls())
  const [callOpen, setCallOpen] = useState(false)
  const [callName, setCallName] = useState('')
  const [callSub, setCallSub] = useState('CBL Life Manager reminder')
  const [callWhen, setCallWhen] = useState(() => {
    const date = new Date(Date.now() + 10 * 60000)
    return {
      date: `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(
        date.getDate(),
      ).padStart(2, '0')}`,
      time: `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`,
    }
  })

  useEffect(() => {
    const refresh = () => setCalls(listCalls())
    window.addEventListener('cbl-calls-change', refresh)
    return () => window.removeEventListener('cbl-calls-change', refresh)
  }, [])

  const dueToday = state.tasks.filter((task) => task.date === today)
  const doneToday = dueToday.filter((task) => task.done).length
  const habits = state.habits
  const habitDone = habits.filter((habit) => habit.checks[today]).length
  const routinesToday = state.work.filter((item) => scheduled(item, today))
  const routinesDone = routinesToday.filter((item) => item.checks[today]).length
  const eventsToday = state.events.filter((event) => occursOn(event.date, event.repeat, today))

  const [capture, setCapture] = useState('')
  const [perm, setPerm] = useState(() => permissionState())
  const [firstRunHidden, setFirstRunHidden] = useState(() => {
    try {
      return localStorage.getItem('cbl_first_run_done') === '1'
    } catch {
      return false
    }
  })

  const hijri = hijriDate()
  const dayOfMonth = parseDay(today).getDate()
  const daysInMonth = new Date(parseDay(today).getFullYear(), parseDay(today).getMonth() + 1, 0).getDate()
  const openTasks = dueToday.filter((task) => !task.done).length
  const scores = dayScores(state)
  const topDay = bestDay(scores)
  const bestHabitStreak = habits.reduce((best, habit) => Math.max(best, habitStreak(habit.checks)), 0)
  const streakDays = activeStreak(state)
  const firstRun =
    !firstRunHidden && state.tasks.length === 0 && state.habits.length === 0 && state.work.length === 0
  const ringLabel = dueToday.length
    ? 'tasks'
    : routinesToday.length
      ? 'routines'
      : habits.length
        ? 'habits'
        : 'today'

  const progress = dueToday.length
    ? doneToday / dueToday.length
    : routinesToday.length
      ? routinesDone / routinesToday.length
      : habits.length
        ? habitDone / habits.length
        : 0

  const weekStart = addDays(today, -((parseDay(today).getDay() + 6) % 7))
  const weekDays = useMemo(
    () => Array.from({ length: 7 }, (_, index) => addDays(weekStart, index)),
    [weekStart],
  )
  const dayEvents = state.events
    .filter((event) => occursOn(event.date, event.repeat, selected))
    .sort((a, b) => (a.time || '99:99').localeCompare(b.time || '99:99'))
  const dayTasks = state.tasks.filter((task) => task.date === selected)

  const expiring = state.expiry
    .filter((item) => {
      const away = daysBetween(today, item.date)
      return away >= 0 && away <= 30
    })
    .sort((a, b) => a.date.localeCompare(b.date))

  const khataBalance = state.khata.reduce(
    (sum, entry) => sum + (entry.kind === 'gave' || entry.kind === 'paid' ? entry.amount : -entry.amount),
    0,
  )
  const khataDue = state.khata.filter((entry) => entry.due && entry.due <= today).length
  const openLetter = state.letters.some((letter) => letter.openAt <= Date.now())
  const lastSnapshot = listSnapshots()[0]

  // Today digest: what is on, what is late, and what is left of the budget.
  const openDue = dueToday.filter((task) => !task.done).length
  const nextEvent = [...eventsToday].sort((a, b) =>
    (a.time || '99:99').localeCompare(b.time || '99:99'),
  )[0]
  const budget = state.settings.monthlyBudget
  const monthSpent = state.expenses
    .filter((item) => item.kind === 'out' && item.date.startsWith(today.slice(0, 7)))
    .reduce((sum, item) => sum + item.amount, 0)
  const budgetLeft = budget - monthSpent
  const lastExport = state.settings.lastExportAt ?? 0
  const lastDrive = state.settings.lastDriveBackupAt ?? 0
  const lastBackup = Math.max(lastExport, lastDrive)
  const backupOld = !lastBackup || Date.now() - lastBackup > 14 * 86400000
  // First-run screens should not nag about backups before anything is saved.
  const hasData =
    state.tasks.length +
      state.notes.length +
      state.events.length +
      state.habits.length +
      state.work.length +
      state.khata.length +
      state.expenses.length +
      state.docs.length +
      state.people.length +
      state.expiry.length +
      state.letters.length > 0
  const duePeople = sortPeople(state.people, 'followup').filter(
    (person) => followUpDue(person, today) || person.followUp,
  ).slice(0, 4)

  const cards: { key: PanelKey; label: string; value: string; icon: IconName }[] = [
    { key: 'task', label: 'Task', value: `${doneToday}/${dueToday.length}`, icon: 'tasks' },
    {
      key: 'habit',
      label: 'Habit',
      value: `${habitDone}/${habits.length}`,
      icon: 'tracker',
    },
    {
      key: 'routine',
      label: 'Routine',
      value: `${routinesDone}/${routinesToday.length}`,
      icon: 'repeat',
    },
    { key: 'event', label: 'Event', value: String(eventsToday.length), icon: 'events' },
    { key: 'expiry', label: 'Expiry', value: String(expiring.length), icon: 'notification' },
    {
      key: 'khata',
      label: 'Khata',
      value: formatMoney(khataBalance, state.settings.currency, state.settings.currencyPosition),
      icon: 'currency',
    },
    { key: 'note', label: 'Note', value: String(state.notes.length), icon: 'note' },
    { key: 'call', label: 'Call Me', value: String(calls.length), icon: 'call' },
    { key: 'meet', label: 'Last Meet', value: String(state.people.length), icon: 'heart' },
  ]

  const workItems = state.work.filter((item) => item.type === workMode)

  const toggleTask = (task: Task) => {
    const before = { done: task.done, date: task.date }
    update((draft) => {
      const target = draft.tasks.find((item) => item.id === task.id)
      if (!target) return
      if (target.done) {
        target.done = false
      } else if (target.repeat) {
        // Same rule as the Tasks screen: a repeat moves on instead of closing.
        target.date = nextRepeatDate(target.date, target.repeat)
        target.done = false
      } else {
        target.done = true
      }
      target.updatedAt = Date.now()
    })
    toast(
      before.done ? 'Task reopened' : task.repeat ? 'Done — moved to the next one' : 'Task done',
      {
        label: 'Undo',
        run: () =>
          update((draft) => {
            const target = draft.tasks.find((item) => item.id === task.id)
            if (!target) return
            target.done = before.done
            target.date = before.date
            target.updatedAt = Date.now()
          }),
      },
    )
  }

  const cycleHabit = (habit: Habit) => {
    const before = markOf(habit, today)
    const next: Mark = before === 'none' ? 'done' : before === 'done' ? 'missed' : 'none'
    update((draft) => {
      const target = draft.habits.find((item) => item.id === habit.id)
      if (!target) return
      cycleMark(target, today)
      target.updatedAt = Date.now()
    })
    toast(`${habit.name} ${next === 'done' ? 'done' : next === 'missed' ? 'marked missed' : 'mark cleared'}`, {
      label: 'Undo',
      run: () =>
        update((draft) => {
          const target = draft.habits.find((item) => item.id === habit.id)
          if (!target) return
          setMark(target, today, before)
          target.updatedAt = Date.now()
        }),
    })
  }

  const toggleRoutine = (item: WorkItem, key: string) => {
    const before = Boolean(item.checks[key])
    update((draft) => {
      const target = draft.work.find((entry) => entry.id === item.id)
      if (!target) return
      toggleDone(target, key)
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

  const submitCapture = () => {
    const raw = capture.trim()
    if (!raw) return
    const sign = raw[0]
    const body = raw.slice(1).trim()
    if (!'#!$'.includes(sign)) {
      toast('Start with # for a task, ! for a note, $ for khata')
      return
    }
    if (!body) {
      toast('Add some words after the sign')
      return
    }
    if (sign === '#') {
      const task: Task = {
        id: newId(),
        text: body,
        done: false,
        category: state.categories[0] ?? 'Personal',
        date: today,
        time: '',
        priority: '',
        repeat: '',
        reminderMinutes: -1,
        createdAt: Date.now(),
        updatedAt: Date.now(),
      }
      update((draft) => {
        draft.tasks = upsert(draft.tasks, task)
      })
      toast('Task added', {
        label: 'Undo',
        run: () =>
          update((draft) => {
            draft.tasks = remove(draft.tasks, task.id)
          }),
      })
    } else if (sign === '!') {
      const note: Note = {
        id: newId(),
        text: body,
        tags: [],
        pinned: false,
        createdAt: Date.now(),
        updatedAt: Date.now(),
      }
      update((draft) => {
        draft.notes = upsert(draft.notes, note)
      })
      toast('Note saved', {
        label: 'Undo',
        run: () =>
          update((draft) => {
            draft.notes = remove(draft.notes, note.id)
          }),
      })
    } else {
      const match = body.match(/^(.*\D)\s+(\d+(?:\.\d+)?)$/)
      if (!match) {
        toast('Write a name and an amount, like $ Ali 500')
        return
      }
      const entry: KhataEntry = {
        id: newId(),
        person: match[1].trim(),
        kind: 'gave',
        amount: Number(match[2]),
        date: today,
        note: '',
        due: '',
        createdAt: Date.now(),
        updatedAt: Date.now(),
      }
      update((draft) => {
        draft.khata = upsert(draft.khata, entry)
      })
      toast(`${entry.person} added to khata`, {
        label: 'Undo',
        run: () =>
          update((draft) => {
            draft.khata = remove(draft.khata, entry.id)
          }),
      })
    }
    setCapture('')
  }

  // One list for the day: tasks, routines, habits and events, in time order.
  const timeline: TodayRow[] = [
    ...dueToday.map((task) => ({
      key: `task-${task.id}`,
      mins: minutesOf(task.time),
      title: task.text,
      sub: [task.time ? timeLabel(task.time) : 'Any time', task.category].filter(Boolean).join(' · '),
      icon: 'tasks' as IconName,
      done: task.done,
      onToggle: () => toggleTask(task),
    })),
    ...routinesToday.map((item) => ({
      key: `work-${item.id}`,
      mins: -1,
      title: item.text,
      sub: 'Routine',
      icon: 'repeat' as IconName,
      done: Boolean(item.checks[today]),
      onToggle: () => toggleRoutine(item, today),
    })),
    ...habits.map((habit) => ({
      key: `habit-${habit.id}`,
      mins: -1,
      title: habit.name,
      sub: 'Habit',
      icon: 'tracker' as IconName,
      done: Boolean(habit.checks[today]),
      onToggle: () => cycleHabit(habit),
    })),
    ...eventsToday.map((event) => ({
      key: `event-${event.id}`,
      mins: minutesOf(event.time),
      title: event.title,
      sub: event.time ? timeLabel(event.time) : 'All day',
      icon: 'events' as IconName,
      done: false,
      to: '/events',
    })),
  ].sort((a, b) => (a.mins < 0 ? 9999 : a.mins) - (b.mins < 0 ? 9999 : b.mins) || a.title.localeCompare(b.title))

  const name = state.profile.name || state.settings.displayName
  const display = name ? `Assalam-o-Alaikum, ${name.split(' ')[0]}` : 'Assalam-o-Alaikum'
  const month = monthLabel(parseDay(today).getFullYear(), parseDay(today).getMonth())

  const panelCount: Record<PanelKey, number> = {
    task: dueToday.length,
    habit: habits.length,
    routine: routinesToday.length,
    event: eventsToday.length,
    expiry: expiring.length,
    khata: state.khata.length,
    note: state.notes.length,
    call: calls.length,
    meet: state.people.length,
  }

  usePageAction({ label: 'Quick add', icon: 'plus', onClick: () => setAdding(true) })

  return (
    <div className="screen home">
      <section className="hero">
        <div className="hero-top">
          <span className="hero-eyebrow">CBL LIFE MANAGER</span>
          <div className="hero-actions">
            <Link className="hero-icon" to="/search" aria-label="Search">
              <Icon name="search" size={18} />
            </Link>
            <Link className="hero-icon" to="/settings" aria-label="Settings">
              <Icon name="settings" size={18} />
            </Link>
          </div>
        </div>

        <div className="hero-top hero-main">
          <div className="hero-greet">
            <p className="hero-date">{fullDate(today).replace(/^\w+, /, '')}</p>
            <p className="hero-name">{display}</p>
            {hijri ? <p className="hero-eyebrow hero-hijri">{hijri}</p> : null}
          </div>
          <div className="hero-ring">
            <Ring value={progress} size={82} />
            <span className="hero-eyebrow hero-ring-label">{ringLabel}</span>
          </div>
        </div>

        <div className="hero-stats">
          <div className="hero-stat">
            <b>
              {doneToday}/{dueToday.length}
            </b>
            <span>tasks</span>
          </div>
          <div className="hero-stat">
            <b>{eventsToday.length}</b>
            <span>events</span>
          </div>
          <div className="hero-stat">
            <b>
              {habitDone}/{habits.length}
            </b>
            <span>habits</span>
          </div>
        </div>

        <div className="hero-day">
          <div className="hero-day-row">
            <span>
              Day {dayOfMonth} of {daysInMonth}
            </span>
            <span>
              {openTasks} task{openTasks === 1 ? '' : 's'} open
            </span>
          </div>
          <div
            className="progress hero-progress"
            role="progressbar"
            aria-valuemin={0}
            aria-valuemax={daysInMonth}
            aria-valuenow={dayOfMonth}
            aria-label={`Day ${dayOfMonth} of ${daysInMonth}`}
          >
            <span style={{ width: `${Math.round((dayOfMonth / daysInMonth) * 100)}%` }} />
          </div>
        </div>
      </section>

      <div className="home-col-main">
      {backupOld && hasData ? (
        <section className="card notice-card">
          <span className="tile amber">
            <Icon name="download" size={18} />
          </span>
          <div className="notice-body">
            <p className="row-title">Back up your data</p>
            <p className="row-sub">
              {lastBackup
                ? `Last backup was ${relativeTime(lastBackup)}. A cleared browser loses everything.`
                : 'No backup yet. A cleared browser loses everything on this phone.'}
            </p>
          </div>
          <button className="btn btn-accent btn-sm" onClick={() => navigate('/settings')} type="button">
            Back up
          </button>
        </section>
      ) : null}

      {perm === 'default' && !firstRun && hasData ? (
        <section className="card notice-card">
          <span className="tile amber">
            <Icon name="notification" size={18} />
          </span>
          <div className="notice-body">
            <p className="row-title">Reminders need permission</p>
            <p className="row-sub">
              Allow notifications for tasks and events. Reminders work while the app is open.
            </p>
          </div>
          <button
            className="btn btn-accent btn-sm"
            onClick={async () => {
              const result = await requestNotificationPermission()
              setPerm(result)
              toast(result === 'granted' ? 'Reminders are on' : 'You can turn this on in Settings')
            }}
            type="button"
          >
            Allow
          </button>
        </section>
      ) : null}

      {firstRun ? (
        <section className="card start-card home-more">
          <div className="section-head">
            <h2 className="accenthead">Start here</h2>
            <button
              className="section-link"
              onClick={() => {
                setFirstRunHidden(true)
                try {
                  localStorage.setItem('cbl_first_run_done', '1')
                } catch {
                  // Private mode: hide it for this session only.
                }
              }}
              type="button"
            >
              Hide
            </button>
          </div>
          <p className="tiny">
            Your data stays on this phone. The app lock is a PIN screen, not encryption. Reminders
            work while the app is open.
          </p>
          {[
            { n: 1, label: 'Add one task', hint: 'Something for today', to: '/tasks' },
            { n: 2, label: 'Add one habit', hint: 'A thing you repeat', to: '/tracker' },
            { n: 3, label: 'Set a backup reminder', hint: 'Snapshots keep your data safe', to: '/settings' },
          ].map((step) => (
            <button
              key={step.n}
              className="quickrow"
              onClick={() => navigate(step.to)}
              type="button"
            >
              <span className="tile lime">{step.n}</span>
              <span className="start-step">
                <b style={{ fontSize: 13.5 }}>{step.label}</b>
                <span className="tiny" style={{ fontWeight: 400 }}>
                  {step.hint}
                </span>
              </span>
              <Icon name="chevron" size={16} />
            </button>
          ))}
          <button className="section-link" onClick={() => navigate('/privacy')} type="button">
            Privacy &amp; your data
          </button>
        </section>
      ) : null}

      <section className="card quick-capture">
        <div className="section-head">
          <h2 className="accenthead">Quick capture</h2>
          <span className="tiny"># task · ! note · $ khata</span>
        </div>
        <div className="quick-capture-row">
          <input
            className="input"
            placeholder="# Call Ali, ! idea, $ Ali 500"
            value={capture}
            onChange={(event) => setCapture(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') submitCapture()
            }}
            aria-label="Quick capture: hash for a task, exclamation for a note, dollar for khata"
          />
          <button className="btn btn-accent" onClick={submitCapture} aria-label="Add from quick capture">
            <Icon name="plus" size={18} />
          </button>
        </div>
      </section>

      <section className="card today-card">
        <div className="section-head">
          <h2 className="accenthead">Today</h2>
          <span className="tiny">
            {timeline.length} {timeline.length === 1 ? 'item' : 'items'}
          </span>
        </div>
        <div className={`list today-list${timeline.length === 0 ? ' is-empty' : ''}`}>
          {timeline.map((row) =>
            row.onToggle ? (
              <div className="row" key={row.key}>
                <Check on={row.done} onClick={row.onToggle} label={`Toggle ${row.title}`} />
                <div className="row-main">
                  <p className={`row-title ${row.done ? 'done' : ''}`}>{row.title}</p>
                  <p className="row-sub">{row.sub}</p>
                </div>
              </div>
            ) : (
              <button
                className="row"
                key={row.key}
                onClick={() => navigate(row.to ?? '/events')}
                type="button"
              >
                <span className="tile">
                  <Icon name={row.icon} size={17} />
                </span>
                <div className="row-main">
                  <p className="row-title">{row.title}</p>
                  <p className="row-sub">{row.sub}</p>
                </div>
              </button>
            ),
          )}
          {timeline.length === 0 ? (
            <>
              <p className="tiny">Nothing for today yet.</p>
              <button
                className="btn btn-accent btn-sm"
                onClick={() => navigate('/tasks')}
                type="button"
              >
                <Icon name="plus" size={16} /> Add a task for today
              </button>
            </>
          ) : null}
        </div>
      </section>

      <section className="card home-more">
        <div className="section-head">
          <h2 className="accenthead">Events &amp; tasks</h2>
          <Link className="section-link" to="/calendar">
            Calendar
          </Link>
        </div>
        <div className="list" style={{ marginTop: 8 }}>
          {dayEvents.map((event) => (
            <button className="row" key={event.id} onClick={() => navigate('/events')} type="button">
              <span className="tile">
                <Icon name="events" size={17} />
              </span>
              <div className="row-main">
                <p className="row-title">{event.title}</p>
                <p className="row-sub">{event.time ? timeLabel(event.time) : 'All day'}</p>
              </div>
            </button>
          ))}
          {dayTasks.map((task) => (
            <div className="row" key={task.id}>
              <Check on={task.done} onClick={() => toggleTask(task)} label={`Complete ${task.text}`} />
              <div className="row-main">
                <p className={`row-title ${task.done ? 'done' : ''}`}>{task.text}</p>
                <p className="row-sub">{task.time ? timeLabel(task.time) : 'Task'}</p>
              </div>
            </div>
          ))}
          {dayEvents.length === 0 && dayTasks.length === 0 ? (
            <p className="tiny" style={{ padding: '6px 0' }}>
              No events or tasks for this date.
            </p>
          ) : null}
        </div>
      </section>

      <button className="bannerrow home-more" onClick={() => navigate('/self?tab=expiry')} type="button">
        <Icon name="notification" size={20} />
        <span style={{ flex: 1 }}>
          <b>Expiry brain</b>
          <span>
            {expiring.length
              ? `${expiring.length} thing${expiring.length === 1 ? '' : 's'} expiring${
                  expiring[0] ? ` · next ${relDay(expiring[0].date)}` : ''
                }`
              : 'Nothing expiring in the next 30 days · add a date'}
          </span>
        </span>
        <span className="chev">›</span>
      </button>

      </div>

      <div className="home-col-side">
      <section className="card glance-card">
        <div className="section-head">
          <h2 className="accenthead">Today at a glance</h2>
          <span className="tiny">
            {nextEvent ? `Next: ${nextEvent.time ? timeLabel(nextEvent.time) : 'all day'}` : 'No event left'}
          </span>
        </div>
        <div className="stats">
          <button className="stat" onClick={() => navigate('/events')} type="button">
            <b>{eventsToday.length}</b>
            <span>events today</span>
          </button>
          <button className="stat" onClick={() => navigate('/tasks')} type="button">
            <b>{openDue}</b>
            <span>tasks due</span>
          </button>
          <button className="stat" onClick={() => navigate('/expenses')} type="button">
            <b style={{ color: budget > 0 && budgetLeft < 0 ? 'var(--danger)' : undefined }}>
              {budget > 0 ? formatMoney(budgetLeft, state.settings.currency, state.settings.currencyPosition) : '—'}
            </b>
            <span>{budget > 0 ? 'budget left' : 'no budget'}</span>
          </button>
          <button className="stat glance-extra" onClick={() => navigate('/tracker')} type="button">
            <b>{habits.length ? `${habitDone}/${habits.length}` : '—'}</b>
            <span>{habits.length ? 'habits done' : 'no habits'}</span>
          </button>
        </div>
        <p className="tiny">
          {nextEvent ? `${nextEvent.title}${nextEvent.location ? ` · ${nextEvent.location}` : ''}` : 'Nothing else on the calendar today.'}
          {budget > 0
            ? budgetLeft < 0
              ? ` · You are ${formatMoney(-budgetLeft, state.settings.currency, state.settings.currencyPosition)} over the monthly budget.`
              : ` · You spent ${formatMoney(monthSpent, state.settings.currency, state.settings.currencyPosition)} of ${formatMoney(budget, state.settings.currency, state.settings.currencyPosition)} this month.`
            : ''}
        </p>
      </section>

      {duePeople.length ? (
        <section className="card home-more">
          <div className="section-head">
            <h2 className="accenthead">People to follow up</h2>
            <Link className="section-link" to="/last-meet">
              Last Meet
            </Link>
          </div>
          <div className="list" style={{ marginTop: 8 }}>
            {duePeople.map((person) => (
              <button
                className="row"
                key={person.id}
                onClick={() => navigate(`/last-meet?person=${person.id}`)}
                type="button"
              >
                <span className="tile">
                  <Icon name="heart" size={17} />
                </span>
                <div className="row-main">
                  <p className="row-title">{person.name || 'Unnamed'}</p>
                  <p className="row-sub">
                    {person.followUp
                      ? followUpDue(person, today)
                        ? `Follow up ${relDay(person.followUp)}`
                        : `Follow up ${relDay(person.followUp)}`
                      : 'No follow-up date'}
                  </p>
                </div>
                {followUpDue(person, today) ? <span className="badge medium">Due</span> : null}
              </button>
            ))}
          </div>
        </section>
      ) : null}

      <section className="card home-habits">
        <div className="section-head">
          <h2 className="accenthead">Habits</h2>
          <Link className="section-link" to="/tracker/insights">
            Insights ›
          </Link>
        </div>
        <p className="tiny" style={{ marginTop: 2 }}>
          {habits.length
            ? `${habitDone} of ${habits.length} done today`
            : 'No habits yet. Tap to add your first one.'}
        </p>
        {habits.length ? (
          <div className="habitpills">
            {habits.map((habit) => {
              const done = Boolean(habit.checks[today])
              const missed = Boolean(habit.missed[today])
              return (
                <button
                  key={habit.id}
                  className={`habitpill ${done ? 'on' : missed ? 'missed' : ''}`}
                  onClick={() => cycleHabit(habit)}
                  type="button"
                >
                  <Icon name={done ? 'check' : missed ? 'close' : 'tracker'} size={13} />
                  {habit.name}
                </button>
              )
            })}
          </div>
        ) : (
          <button className="btn btn-soft btn-sm habit-add-btn" onClick={() => navigate('/tracker')}>
            Add your first habit
          </button>
        )}
      </section>

      <div className="segmented home-more" style={{ marginTop: 0 }}>
        {(['daily', 'weekly', 'monthly'] as const).map((mode) => (
          <button
            key={mode}
            className={mode === workMode ? 'on' : ''}
            onClick={() => setWorkMode(mode)}
            type="button"
          >
            {mode[0].toUpperCase() + mode.slice(1)}
          </button>
        ))}
      </div>

      <div className="catgrid">
        {cards.map((card) => (
          <button
            key={card.key}
            className={`catcard ${panel === card.key ? 'on' : ''}`}
            onClick={() => setPanel(panel === card.key ? null : card.key)}
            type="button"
          >
            <span className="caticon">
              <Icon name={card.icon} size={16} />
            </span>
            <b>{card.label}</b>
            <i>{card.value}</i>
          </button>
        ))}
        <button className="catcard" onClick={() => setAllTools(true)} type="button">
          <span className="caticon">
            <Icon name="folder" size={16} />
          </span>
          <b>All tools</b>
          <i>Every screen</i>
        </button>
      </div>

      {panel ? (
        <section className="panel">
          <div className="panel-head">
            <h2 className="accenthead">{cards.find((card) => card.key === panel)?.label}</h2>
            <button
              className="panel-action"
              onClick={() => {
                if (panel === 'call') setCallOpen(true)
                else navigate(CARD_ROUTES[panel])
              }}
              type="button"
            >
              + Add
            </button>
          </div>

          <div className="list" style={{ marginTop: 8 }}>
            {panel === 'task'
              ? dueToday.slice(0, 5).map((task) => (
                  <div className="row" key={task.id}>
                    <Check
                      on={task.done}
                      onClick={() => toggleTask(task)}
                      label={`Complete ${task.text}`}
                    />
                    <div className="row-main">
                      <p className={`row-title ${task.done ? 'done' : ''}`}>{task.text}</p>
                      <p className="row-sub">
                        {task.time ? timeLabel(task.time) : 'Any time'}
                        {task.category ? ` · ${task.category}` : ''}
                      </p>
                    </div>
                  </div>
                ))
              : null}

            {panel === 'habit'
              ? habits.map((habit) => {
                  const done = Boolean(habit.checks[today])
                  const missed = Boolean(habit.missed[today])
                  return (
                    <button
                      className="row"
                      key={habit.id}
                      onClick={() => cycleHabit(habit)}
                      type="button"
                    >
                      <span className={`check ${done ? 'on' : ''}`}>
                        <Icon name={done ? 'check' : missed ? 'close' : 'check'} size={13} />
                      </span>
                      <div className="row-main">
                        <p className="row-title">{habit.name}</p>
                        <p className="row-sub">{done ? 'Done today' : missed ? 'Missed today' : 'Not marked'}</p>
                      </div>
                    </button>
                  )
                })
              : null}

            {panel === 'routine'
              ? routinesToday.map((item) => (
                  <div className="row" key={item.id}>
                    <Check
                      on={Boolean(item.checks[today])}
                      onClick={() => toggleRoutine(item, today)}
                      label={`Complete ${item.text}`}
                    />
                    <div className="row-main">
                      <p className={`row-title ${item.checks[today] ? 'done' : ''}`}>{item.text}</p>
                      <p className="row-sub">{item.type} routine</p>
                    </div>
                  </div>
                ))
              : null}

            {panel === 'event'
              ? eventsToday.map((event) => (
                  <button className="row" key={event.id} onClick={() => navigate('/events')} type="button">
                    <span className="tile">
                      <Icon name="events" size={17} />
                    </span>
                    <div className="row-main">
                      <p className="row-title">{event.title}</p>
                      <p className="row-sub">{event.time ? timeLabel(event.time) : 'All day'}</p>
                    </div>
                  </button>
                ))
              : null}

            {panel === 'expiry'
              ? expiring.slice(0, 5).map((item) => (
                  <button
                    className="row"
                    key={item.id}
                    onClick={() => navigate('/self?tab=expiry')}
                    type="button"
                  >
                    <span className="tile amber">
                      <Icon name="notification" size={17} />
                    </span>
                    <div className="row-main">
                      <p className="row-title">{item.name}</p>
                      <p className="row-sub">
                        {relDay(item.date)} · {item.kind}
                      </p>
                    </div>
                  </button>
                ))
              : null}

            {panel === 'khata'
              ? state.khata
                  .slice()
                  .sort((a, b) => b.date.localeCompare(a.date))
                  .slice(0, 5)
                  .map((entry) => (
                    <button className="row" key={entry.id} onClick={() => navigate('/khata')} type="button">
                      <span className="tile">
                        <Icon name="currency" size={17} />
                      </span>
                      <div className="row-main">
                        <p className="row-title">{entry.person}</p>
                        <p className="row-sub">
                          {entry.kind} · {relDay(entry.date)}
                        </p>
                      </div>
                      <b style={{ fontSize: 13 }}>
                        {formatMoney(
                          entry.kind === 'gave' || entry.kind === 'paid' ? entry.amount : -entry.amount,
                          state.settings.currency,
                          state.settings.currencyPosition,
                        )}
                      </b>
                    </button>
                  ))
              : null}

            {panel === 'note'
              ? state.notes.slice(0, 4).map((note) => (
                  <button className="row" key={note.id} onClick={() => navigate('/notes')} type="button">
                    <span className="tile lime">
                      <Icon name="note" size={17} />
                    </span>
                    <div className="row-main">
                      <p className="row-title">{note.text.slice(0, 60)}</p>
                      <p className="row-sub">{relDay(new Date(note.updatedAt).toISOString().slice(0, 10))}</p>
                    </div>
                  </button>
                ))
              : null}

            {panel === 'meet'
              ? sortPeople(state.people, 'recent')
                  .slice(0, 5)
                  .map((person) => {
                    const last = lastMeet(person)
                    const due = followUpDue(person, today)
                    return (
                      <button
                        className="row"
                        key={person.id}
                        onClick={() => navigate(`/last-meet?person=${person.id}`)}
                        type="button"
                      >
                        <span className="tile">
                          <Icon name="heart" size={17} />
                        </span>
                        <div className="row-main">
                          <p className="row-title">{person.name || 'Unnamed'}</p>
                          <p className="row-sub">
                            {last
                              ? `Last: ${relDay(last.date)}${last.topic ? ` · ${last.topic}` : ''}`
                              : 'No meet yet'}
                          </p>
                        </div>
                        {due ? <span className="badge medium">Follow up</span> : null}
                      </button>
                    )
                  })
              : null}

            {panel === 'call'
              ? calls.map((call) => (
                  <div className="row" key={call.id}>
                    <span className="tile lime">
                      <Icon name="call" size={17} />
                    </span>
                    <div className="row-main">
                      <p className="row-title">{call.callerName}</p>
                      <p className="row-sub">
                        {call.callerSubtitle || 'Call Me'} · {callLabel(call)}
                      </p>
                    </div>
                    <button
                      className="icon-btn"
                      style={{ width: 30, height: 30, color: 'var(--danger)' }}
                      aria-label="Remove call"
                      onClick={() => removeCall(call.id)}
                    >
                      <Icon name="close" size={14} />
                    </button>
                  </div>
                ))
              : null}
          </div>

          {panel && panelCount[panel] === 0 ? (
            <p className="tiny" style={{ marginTop: 10, textAlign: 'center' }}>
              No items found.
            </p>
          ) : null}
        </section>
      ) : null}

      <section className="card week-card">
        <div className="section-head">
          <h2 className="section-title">{month}</h2>
          <button className="panel-action" onClick={() => navigate('/calendar')} type="button">
            Month
          </button>
        </div>
        <div className="weekstrip">
          {weekDays.map((day) => {
            const date = parseDay(day)
            const hasEvent = state.events.some((event) => occursOn(event.date, event.repeat, day))
            return (
              <button
                key={day}
                className={`daycell ${day === selected ? 'on' : ''} ${day === today ? 'today' : ''}`}
                onClick={() => setSelected(day)}
                type="button"
              >
                <span className="dow">{['M', 'T', 'W', 'T', 'F', 'S', 'S'][(date.getDay() + 6) % 7]}</span>
                <span className="num">{date.getDate()}</span>
                {hasEvent ? <span className="dot" /> : null}
              </button>
            )
          })}
        </div>
        <div className="week-day-list">
          <p className="tiny week-day-title">{selected === today ? 'Today' : relDay(selected)}</p>
          {dayEvents.length === 0 && dayTasks.length === 0 ? (
            <p className="tiny">Nothing on this day.</p>
          ) : (
            <>
              {dayEvents.slice(0, 3).map((event) => (
                <button
                  className="week-day-row"
                  key={event.id}
                  onClick={() => navigate('/events')}
                  type="button"
                >
                  <span className="week-day-tag event">Event</span>
                  <span className="week-day-text">{event.title}</span>
                  <span className="tiny">{event.time ? timeLabel(event.time) : 'All day'}</span>
                </button>
              ))}
              {dayTasks.slice(0, 3).map((task) => (
                <div className="week-day-row" key={task.id}>
                  <span className="week-day-tag task">Task</span>
                  <span className="week-day-text">{task.text}</span>
                </div>
              ))}
            </>
          )}
        </div>
      </section>

      <section className="card home-more">
        <div className="section-head">
          <h2 className="accenthead">Streaks</h2>
          <Link className="section-link" to="/tracker/insights">
            Insights ›
          </Link>
        </div>
        <div className="stats" style={{ marginTop: 8 }}>
          <div className="stat">
            <b>{streakDays}</b>
            <span>day streak</span>
          </div>
          <div className="stat">
            <b>{bestHabitStreak}</b>
            <span>best habit run</span>
          </div>
          <div className="stat">
            <b>{topDay ? topDay.done : 0}</b>
            <span>best day</span>
          </div>
        </div>
        <p className="tiny" style={{ marginTop: 8 }}>
          {topDay
            ? `Your best day was ${topDay.label} with ${topDay.done} ticks.`
            : 'Tick a habit or routine and these numbers start.'}
        </p>
      </section>

      <section className="card home-more">
        <div className="section-head">
          <h2 className="accenthead">Routine</h2>
          <button className="panel-action" onClick={() => navigate('/routines/settings')} type="button">
            Routine settings
          </button>
        </div>
        <p className="tiny" style={{ marginTop: 2 }}>
          {routinesDone} of {routinesToday.length} done today
        </p>
        <div className="chip-row" style={{ marginTop: 8 }}>
          {(['daily', 'weekly', 'monthly'] as const).map((mode) => (
            <button
              key={mode}
              className={`chip ${mode === workMode ? 'on' : ''}`}
              onClick={() => setWorkMode(mode)}
              type="button"
            >
              {mode[0].toUpperCase() + mode.slice(1)}
            </button>
          ))}
        </div>
        <div className="list" style={{ marginTop: 8 }}>
          {workItems.slice(0, 4).map((item) => (
            <div className="row" key={item.id}>
              <Check
                on={Boolean(item.checks[today])}
                onClick={() => toggleRoutine(item, today)}
                label={`Complete ${item.text}`}
              />
              <div className="row-main">
                <p className={`row-title ${item.checks[today] ? 'done' : ''}`}>{item.text}</p>
              </div>
            </div>
          ))}
          {workItems.length === 0 ? (
            <p className="tiny">No {workMode} routine yet.</p>
          ) : null}
        </div>
        <Link className="section-link" to="/routines" style={{ display: 'block', marginTop: 10 }}>
          View all routines ›
        </Link>
      </section>

      <button className="bannerrow home-more" onClick={() => navigate('/self?tab=goals')} type="button">
        <Icon name="goal" size={20} />
        <span style={{ flex: 1 }}>
          <b>Lifetime Goals</b>
          <span>One-time life goals</span>
        </span>
        <span className="chev">›</span>
      </button>

      {openLetter ? (
        <button className="bannerrow home-alert" onClick={() => navigate('/self?tab=letters')} type="button">
          <Icon name="note" size={20} />
          <span style={{ flex: 1 }}>
            <b>A letter from past-you is open</b>
            <span>Open My Self → Letter and read what you wrote.</span>
          </span>
          <span className="chev">›</span>
        </button>
      ) : null}

      <button className="bannerrow home-more" onClick={() => navigate('/report')} type="button">
        <Icon name="goal" size={20} />
        <span style={{ flex: 1 }}>
          <b>Monthly report</b>
          <span>Everything you tracked, month by month</span>
        </span>
        <span className="chev">›</span>
      </button>

      <button className="backuprow home-more" onClick={() => navigate('/settings')} type="button">
        <Icon name="sync" size={16} />
        <span style={{ flex: 1, display: 'grid', gap: 2, textAlign: 'left' }}>
          <b style={{ fontSize: 12.5 }}>Snapshots on this phone</b>
          <span>
            {lastSnapshot
              ? `Last backup on this phone: ${snapshotLabel(lastSnapshot)}`
              : 'No backup kept on this phone yet'}
          </span>
        </span>
        <span>›</span>
      </button>

      {khataDue > 0 ? (
        <button className="bannerrow home-alert" onClick={() => navigate('/khata')} type="button">
          <Icon name="currency" size={20} />
          <span style={{ flex: 1 }}>
            <b>Khata — who owes when</b>
            <span>{khataDue} due today or overdue</span>
          </span>
          <span className="chev">›</span>
        </button>
      ) : null}

      </div>

      <button className="fab" onClick={() => setAdding(true)} aria-label="Quick add">
        <Icon name="plus" size={24} />
      </button>

      <Sheet
        open={callOpen}
        title="Schedule a call"
        onClose={() => setCallOpen(false)}
        footer={
          <button
            className="btn btn-primary btn-block"
            onClick={() => {
              const name = callName.trim() || state.profile.name || 'Me'
              const [year, month, day] = callWhen.date.split('-').map(Number)
              const [hour, minute] = callWhen.time.split(':').map(Number)
              const at = new Date(year, month - 1, day, hour, minute, 0, 0).getTime()
              if (!Number.isFinite(at) || at <= Date.now()) {
                toast('Pick a time in the future')
                return
              }
              addCall(name, callSub.trim(), at)
              setCalls(listCalls())
              setCallOpen(false)
              setCallName('')
            }}
          >
            Schedule
          </button>
        }
      >
        <div className="field">
          <label htmlFor="call-name">Caller name</label>
          <input
            id="call-name"
            className="input"
            placeholder={state.profile.name || 'Who should call you?'}
            value={callName}
            onChange={(event) => setCallName(event.target.value)}
            autoFocus
          />
        </div>
        <div className="field">
          <label htmlFor="call-sub">Subtitle</label>
          <input
            id="call-sub"
            className="input"
            placeholder="CBL Life Manager reminder"
            value={callSub}
            onChange={(event) => setCallSub(event.target.value)}
          />
        </div>
        <div className="form-grid two">
          <div className="field">
            <label htmlFor="call-date">Date</label>
            <input
              id="call-date"
              type="date"
              className="input"
              value={callWhen.date}
              onChange={(event) => setCallWhen({ ...callWhen, date: event.target.value })}
            />
          </div>
          <div className="field">
            <label htmlFor="call-time">Time</label>
            <input
              id="call-time"
              type="time"
              className="input"
              value={callWhen.time}
              onChange={(event) => setCallWhen({ ...callWhen, time: event.target.value })}
            />
          </div>
        </div>
        <p className="tiny">
          While this app is open, the call screen appears at that minute. Keep the tab open for it
          to ring.
        </p>
      </Sheet>

      <Sheet open={allTools} title="All tools" onClose={() => setAllTools(false)}>
        <div style={{ display: 'grid', gap: 14 }}>
          {['Daily', 'Plan', 'Money', 'You'].map((group) => (
            <div key={group}>
              <p className="section-title" style={{ marginBottom: 6 }}>
                {group}
              </p>
              <div className="list">
                {PAGES.filter((page) => page.group === group && page.path !== '/' && !page.path.includes('/settings')).map(
                  (page) => (
                    <button
                      key={page.path}
                      className="row"
                      onClick={() => {
                        setAllTools(false)
                        navigate(page.path)
                      }}
                      type="button"
                    >
                      <div className="row-main">
                        <p className="row-title">{page.title}</p>
                        {page.subtitle ? <p className="row-sub">{page.subtitle}</p> : null}
                      </div>
                      <Icon name="chevron" size={16} />
                    </button>
                  ),
                )}
              </div>
            </div>
          ))}
        </div>
      </Sheet>

      <Sheet open={adding} title="Quick add" onClose={() => setAdding(false)}>
        <div className="list">
          {[
            { label: 'Add task', icon: 'tasks' as IconName, to: '/tasks' },
            { label: 'Add event', icon: 'events' as IconName, to: '/events' },
            { label: 'Add note', icon: 'note' as IconName, to: '/notes' },
            { label: 'Add daily routine', icon: 'repeat' as IconName, to: '/routines' },
            { label: 'Add habit', icon: 'tracker' as IconName, to: '/tracker' },
            { label: 'Add document', icon: 'file' as IconName, to: '/documents' },
          ].map((item) => (
            <button
              key={item.to}
              className="quickrow"
              onClick={() => {
                setAdding(false)
                navigate(item.to)
              }}
              type="button"
            >
              <span className="caticon">
                <Icon name={item.icon} size={16} />
              </span>
              {item.label}
            </button>
          ))}
        </div>
      </Sheet>
    </div>
  )
}
