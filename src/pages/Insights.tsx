import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Empty, Segmented } from '../components/ui'
import { useStore } from '../lib/store'
import { addDays, parseDay, todayKey } from '../lib/dates'
import type { Habit } from '../types'

type Period = 'week' | 'month'

function rangeDays(period: Period): string[] {
  const today = todayKey()
  if (period === 'week') {
    const start = addDays(today, -((parseDay(today).getDay() + 6) % 7))
    return Array.from({ length: 7 }, (_, index) => addDays(start, index)).filter((day) => day <= today)
  }
  const total = parseDay(today).getDate()
  return Array.from(
    { length: total },
    (_, index) => `${today.slice(0, 7)}-${String(index + 1).padStart(2, '0')}`,
  ).filter((day) => day <= today)
}

function currentStreak(habit: Habit, today: string): number {
  let count = 0
  let key = today
  while (habit.checks[key]) {
    count += 1
    key = addDays(key, -1)
  }
  return count
}

function longestStreak(habit: Habit): number {
  const days = Object.keys(habit.checks).sort()
  let best = 0
  let run = 0
  let previous = ''
  for (const day of days) {
    run = previous && addDays(previous, 1) === day ? run + 1 : 1
    previous = day
    if (run > best) best = run
  }
  return best
}

/** Last 12 weeks of all habits in one grid: darker means more habits done that day. */
function HeatMap({ habits }: { habits: Habit[] }) {
  const today = todayKey()
  const days = Array.from({ length: 84 }, (_, index) => addDays(today, index - 83))
  const total = habits.length
  return (
    <section className="card" style={{ display: 'grid', gap: 8 }}>
      <div className="section-head" style={{ marginTop: 0 }}>
        <p className="section-title">Last 12 weeks</p>
        <span className="tiny">{total} habit{total === 1 ? '' : 's'}</span>
      </div>
      <div
        className="heatmap"
        role="img"
        aria-label={`Habit heat map for the last 12 weeks, ${total} habits`}
      >
        {days.map((day) => {
          const done = habits.filter((habit) => habit.checks[day]).length
          const level = total === 0 || done === 0 ? 0 : Math.max(1, Math.ceil((done / total) * 4))
          return (
            <span
              key={day}
              className={`heat-cell l${level}`}
              title={`${day}: ${done} of ${total} done`}
            />
          )
        })}
      </div>
      <div className="heat-legend">
        <span className="tiny">Less</span>
        <span className="heat-cell l0" />
        <span className="heat-cell l1" />
        <span className="heat-cell l2" />
        <span className="heat-cell l3" />
        <span className="heat-cell l4" />
        <span className="tiny">More</span>
      </div>
    </section>
  )
}

/** One habit on its own: 12 weeks, darker means done. */
function HabitHeat({ habit }: { habit: Habit }) {
  const today = todayKey()
  const days = Array.from({ length: 84 }, (_, index) => addDays(today, index - 83))
  return (
    <div
      className="heatmap mini"
      role="img"
      aria-label={`${habit.name} for the last 12 weeks`}
    >
      {days.map((day) => (
        <span
          key={day}
          className={`heat-cell ${habit.checks[day] ? 'l4' : habit.missed[day] ? 'l1' : 'l0'}`}
          title={`${day}: ${habit.checks[day] ? 'done' : habit.missed[day] ? 'not done' : 'not marked'}`}
        />
      ))}
    </div>
  )
}

export default function Insights() {
  const { state } = useStore()
  const navigate = useNavigate()
  const [period, setPeriod] = useState<Period>('week')
  const days = useMemo(() => rangeDays(period), [period])

  const rows = state.habits.map((habit) => {
    const done = days.filter((day) => habit.checks[day]).length
    const missed = days.filter((day) => habit.missed[day]).length
    const total = done + missed
    return {
      habit,
      done,
      missed,
      rate: total ? Math.round((done / total) * 100) : 0,
      current: currentStreak(habit, todayKey()),
      longest: longestStreak(habit),
    }
  })

  const totalDone = rows.reduce((sum, row) => sum + row.done, 0)
  const totalMissed = rows.reduce((sum, row) => sum + row.missed, 0)
  const totalRate = totalDone + totalMissed ? Math.round((totalDone / (totalDone + totalMissed)) * 100) : 0
  const bestCurrent = rows.reduce((max, row) => Math.max(max, row.current), 0)
  const bestLongest = rows.reduce((max, row) => Math.max(max, row.longest), 0)

  return (
    <div className="screen">
      <Segmented
        value={period}
        onChange={setPeriod}
        options={[
          { value: 'week', label: 'This week' },
          { value: 'month', label: 'This month' },
        ]}
      />

      {state.habits.length === 0 ? (
        <div className="card">
          <Empty
            icon="tracker"
            title="Habit Insights"
            hint="Add a habit first to see insights."
            action={
              <button className="btn btn-accent btn-sm" onClick={() => navigate('/tracker')}>
                <Icon name="plus" size={16} /> Add habit
              </button>
            }
          />
        </div>
      ) : (
        <>
          <section className="hero" style={{ padding: 18 }}>
            <p className="hero-eyebrow">HABIT INSIGHTS</p>
            <div style={{ display: 'flex', alignItems: 'flex-end', gap: 12, marginTop: 6 }}>
              <div style={{ flex: 1 }}>
                <p className="hero-name" style={{ fontSize: 30, lineHeight: 1 }}>
                  {totalRate}%
                </p>
                <p className="hero-date" style={{ marginTop: 4 }}>
                  All habits · {totalDone} done · {totalMissed} not done
                </p>
              </div>
              <span className="badge glass">
                {period === 'week' ? 'This week' : 'This month'}
              </span>
            </div>
          </section>

          <div className="stats">
            <div className="stat">
              <b style={{ color: 'var(--ok)' }}>{totalDone}</b>
              <span>Done</span>
            </div>
            <div className="stat">
              <b style={{ color: 'var(--danger)' }}>{totalMissed}</b>
              <span>Not done</span>
            </div>
            <div className="stat">
              <b>{bestCurrent}</b>
              <span>Current streak</span>
            </div>
            <div className="stat">
              <b>{bestLongest}</b>
              <span>Longest streak</span>
            </div>
          </div>

          <HeatMap habits={state.habits} />

          <div className="list">
            {rows.map((row) => (
              <div className="card" key={row.habit.id} style={{ display: 'grid', gap: 8 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                  <span className="tile lime">
                    <Icon name="tracker" size={17} />
                  </span>
                  <div className="row-main">
                    <p className="row-title">{row.habit.name}</p>
                    <p className="row-sub">
                      {row.done} done · {row.missed} not done · {row.rate}%
                    </p>
                  </div>
                  <span className={`badge ${row.rate >= 70 ? 'low' : row.rate >= 40 ? 'medium' : 'high'}`}>
                    {row.rate}%
                  </span>
                </div>
                <div className="progress">
                  <span style={{ width: `${Math.max(2, row.rate)}%` }} />
                </div>
                <HabitHeat habit={row.habit} />
                <div style={{ display: 'flex', gap: 14 }}>
                  <span className="tiny">Current streak · {row.current} day{row.current === 1 ? '' : 's'}</span>
                  <span className="tiny">Longest · {row.longest} day{row.longest === 1 ? '' : 's'}</span>
                </div>
              </div>
            ))}
          </div>
          <p className="tiny">Only days up to today are counted.</p>
        </>
      )}

      <button className="btn btn-soft btn-block btn-sm" onClick={() => navigate('/tracker')}>
        <Icon name="tracker" size={16} /> Back to the tracker
      </button>
    </div>
  )
}
