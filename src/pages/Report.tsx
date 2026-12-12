import { useMemo, useState } from 'react'
import { Icon } from '../components/Icon'
import { Empty } from '../components/ui'
import { useStore } from '../lib/store'
import { addMonths, monthLabel, occursOn, parseDay, todayKey } from '../lib/dates'
import { formatMoney } from '../lib/util'
import type { AppState } from '../types'

/** Days of a month, capped at today when it is the current month. */
function monthDays(monthKey: string): string[] {
  const [year, month] = monthKey.split('-').map(Number)
  const total = new Date(year, month, 0).getDate()
  const all = Array.from(
    { length: total },
    (_, index) => `${monthKey}-${String(index + 1).padStart(2, '0')}`,
  )
  const today = todayKey()
  return all.filter((day) => day <= today)
}

function monthCompletion(state: AppState, monthKey: string): { done: number; total: number; rate: number } {
  const days = monthDays(monthKey)
  let done = 0
  let total = 0
  for (const day of days) {
    const weekday = (parseDay(day).getDay() + 6) % 7
    for (const habit of state.habits) {
      total += 1
      if (habit.checks[day]) done += 1
    }
    for (const item of state.work) {
      if (item.type !== 'daily') continue
      if ((item.days & (1 << weekday)) === 0) continue
      total += 1
      if (item.checks[day]) done += 1
    }
  }
  return { done, total, rate: total ? Math.round((done / total) * 100) : 0 }
}

export default function Report() {
  const { state, toast } = useStore()
  const today = todayKey()
  const [cursor, setCursor] = useState(() => today.slice(0, 7))
  const [year, month] = cursor.split('-').map(Number)
  const monthName = monthLabel(year, month - 1)
  const days = useMemo(() => monthDays(cursor), [cursor])
  const started = `${cursor}-01` <= today
  const completion = useMemo(() => monthCompletion(state, cursor), [state, cursor])
  const previous = addMonths(`${cursor}-01`, -1).slice(0, 7)
  const lastCompletion = useMemo(() => monthCompletion(state, previous), [state, previous])

  const trend = (() => {
    if (!started || !lastCompletion.total) return 'Nothing was tracked last month.'
    const diff = completion.rate - lastCompletion.rate
    if (diff === 0) return 'Same as last month'
    return diff > 0 ? `${Math.abs(diff)}% better than last month` : `${Math.abs(diff)}% below last month`
  })()

  const habitRows = state.habits.map((habit) => {
    const done = days.filter((day) => habit.checks[day]).length
    return { name: habit.name, done, total: days.length }
  })
  const routineRows = state.work
    .filter((item) => item.type === 'daily')
    .map((item) => {
      const scheduled = days.filter((day) => {
        const weekday = (parseDay(day).getDay() + 6) % 7
        return (item.days & (1 << weekday)) !== 0
      })
      const done = scheduled.filter((day) => item.checks[day]).length
      return { name: item.text, done, total: scheduled.length }
    })

  const monthTasks = state.tasks.filter((task) => task.date.startsWith(cursor))
  const tasksDone = monthTasks.filter((task) => task.done).length
  const tasksOverdue = monthTasks.filter((task) => !task.done && task.date < today).length
  const tasksOpen = monthTasks.length - tasksDone

  const monthEvents = days.reduce(
    (count, day) =>
      count + state.events.filter((event) => occursOn(event.date, event.repeat, day)).length,
    0,
  )

  const monthKhata = state.khata.filter((entry) => entry.date.startsWith(cursor))
  const khataIn = monthKhata
    .filter((entry) => entry.kind === 'took' || entry.kind === 'got')
    .reduce((sum, entry) => sum + entry.amount, 0)
  const khataOut = monthKhata
    .filter((entry) => entry.kind === 'gave' || entry.kind === 'paid')
    .reduce((sum, entry) => sum + entry.amount, 0)
  const money = (amount: number) =>
    formatMoney(amount, state.settings.currency, state.settings.currencyPosition)

  const share = async () => {
    const lines = [
      `CBL Life Manager — Monthly Report`,
      monthName,
      '',
      `Completion: ${completion.done} done of ${completion.total} checks (${completion.rate}%)`,
      trend,
      '',
      'HABITS',
      ...(habitRows.length
        ? habitRows.map((row) => `${row.name}: ${row.done} of ${row.total} days (${row.total ? Math.round((row.done / row.total) * 100) : 0}%)`)
        : ['No habits yet — add them in the Tracker.']),
      '',
      'ROUTINES',
      ...(routineRows.length
        ? routineRows.map((row) => `${row.name}: ${row.done} of ${row.total} days`)
        : ['No routines yet — add them on Home.']),
      '',
      'TASKS',
      monthTasks.length
        ? `${tasksDone} done · ${tasksOpen} open · ${tasksOverdue} overdue`
        : 'No task was due in this month.',
      '',
      'EVENTS',
      monthEvents ? `${monthEvents} events` : 'No events in this month.',
      '',
      'KHATA',
      monthKhata.length
        ? `${monthKhata.length} entries · in ${money(khataIn)} · out ${money(khataOut)}`
        : 'No khata entries in this month.',
    ]
    const text = lines.join('\n')
    try {
      await navigator.clipboard.writeText(text)
      toast('Report copied — paste it anywhere')
    } catch {
      const blob = new Blob([text], { type: 'text/plain' })
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `cbl-report-${cursor}.txt`
      link.click()
      URL.revokeObjectURL(url)
      toast('Report ready — pick where to send it')
    }
  }

  const nothing =
    !habitRows.length && !routineRows.length && !monthTasks.length && !monthEvents && !monthKhata.length

  return (
    <div className="screen">
      <div className="print-only">
        <p className="print-title">Monthly report — {monthName}</p>
        <p className="print-meta">
          CBL Life Manager · {completion.rate}% completion · {completion.done} of {completion.total} checks
        </p>
      </div>

      <div className="card no-print" style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
        <button
          className="icon-btn"
          onClick={() => setCursor(addMonths(`${cursor}-01`, -1).slice(0, 7))}
          aria-label="Previous month"
        >
          <Icon name="chevron-left" size={18} />
        </button>
        <div style={{ flex: 1, textAlign: 'center' }}>
          <b style={{ fontSize: 13 }}>{monthName}</b>
          <p className="tiny">{days.length} of {new Date(year, month, 0).getDate()} days counted</p>
        </div>
        <button
          className="icon-btn"
          onClick={() => setCursor(addMonths(`${cursor}-01`, 1).slice(0, 7))}
          aria-label="Next month"
        >
          <Icon name="chevron-right" size={18} />
        </button>
      </div>

      {!started ? (
        <div className="card">
          <Empty icon="calendar" title="This month has not started yet." hint="Go back a month to see it filled in." />
        </div>
      ) : (
        <>
          <section className="card" style={{ display: 'grid', gap: 10 }}>
            <p className="accenthead">COMPLETION</p>
            <div style={{ display: 'flex', alignItems: 'flex-end', gap: 12 }}>
              <div style={{ flex: 1 }}>
                <p style={{ fontSize: 34, fontWeight: 800, letterSpacing: '-1px' }}>{completion.rate}%</p>
                <p className="tiny">
                  {completion.done} done of {completion.total} checks
                </p>
              </div>
              <span className={`badge ${completion.rate >= 70 ? 'low' : completion.rate >= 40 ? 'medium' : 'high'}`}>
                {completion.rate}%
              </span>
            </div>
            <div className="progress">
              <span style={{ width: `${Math.max(2, completion.rate)}%` }} />
            </div>
            <p className="tiny">{trend}</p>
          </section>

          <section className="card" style={{ display: 'grid', gap: 8 }}>
            <p className="accenthead">HABITS</p>
            {habitRows.length === 0 ? (
              <p className="tiny">No habits yet — add them in the Tracker.</p>
            ) : (
              habitRows.map((row) => {
                const rate = row.total ? Math.round((row.done / row.total) * 100) : 0
                return (
                  <div key={row.name} className="report-mobile-habits">
                    <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                      <span style={{ fontSize: 13 }}>{row.name}</span>
                      <span className="tiny">
                        {row.done} of {row.total} days · {rate}%
                      </span>
                    </div>
                    <div className="progress">
                      <span style={{ width: `${Math.max(2, rate)}%` }} />
                    </div>
                  </div>
                )
              })
            )}
            {habitRows.length > 0 ? (
              <table className="data-table report-habits-table">
                <thead>
                  <tr>
                    <th>Habit</th>
                    <th className="num">Done</th>
                    <th className="num">Total days</th>
                    <th style={{ width: '38%' }}>Progress</th>
                    <th className="num">Rate</th>
                  </tr>
                </thead>
                <tbody>
                  {habitRows.map((row) => {
                    const rate = row.total ? Math.round((row.done / row.total) * 100) : 0
                    return (
                      <tr key={row.name}>
                        <td style={{ fontWeight: 600 }}>{row.name}</td>
                        <td className="num">{row.done}</td>
                        <td className="num">{row.total}</td>
                        <td>
                          <div className="progress">
                            <span style={{ width: `${Math.max(2, rate)}%` }} />
                          </div>
                        </td>
                        <td className="num" style={{ fontWeight: 700 }}>{rate}%</td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            ) : null}
          </section>

          <section className="card" style={{ display: 'grid', gap: 8 }}>
            <p className="accenthead">ROUTINES</p>
            {routineRows.length === 0 ? (
              <p className="tiny">No routines yet — add them on Home.</p>
            ) : (
              routineRows.map((row) => (
                <div key={row.name} className="report-mobile-routines">
                  <span style={{ fontSize: 13 }}>{row.name}</span>
                  <span className="tiny">
                    {row.done} of {row.total} days
                  </span>
                </div>
              ))
            )}
            {routineRows.length > 0 ? (
              <table className="data-table report-routines-table">
                <thead>
                  <tr>
                    <th>Routine</th>
                    <th className="num">Done</th>
                    <th className="num">Total days</th>
                    <th style={{ width: '38%' }}>Progress</th>
                    <th className="num">Rate</th>
                  </tr>
                </thead>
                <tbody>
                  {routineRows.map((row) => {
                    const rate = row.total ? Math.round((row.done / row.total) * 100) : 0
                    return (
                      <tr key={row.name}>
                        <td style={{ fontWeight: 600 }}>{row.name}</td>
                        <td className="num">{row.done}</td>
                        <td className="num">{row.total}</td>
                        <td>
                          <div className="progress">
                            <span style={{ width: `${Math.max(2, rate)}%` }} />
                          </div>
                        </td>
                        <td className="num" style={{ fontWeight: 700 }}>{rate}%</td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            ) : null}
          </section>

          <section className="card" style={{ display: 'grid', gap: 8 }}>
            <p className="accenthead">TASKS</p>
            {monthTasks.length === 0 ? (
              <p className="tiny">No task was due in this month.</p>
            ) : (
              <>
                <div className="stats">
                  <div className="stat">
                    <b>{tasksDone}</b>
                    <span>Done</span>
                  </div>
                  <div className="stat">
                    <b>{tasksOpen}</b>
                    <span>Open</span>
                  </div>
                  <div className="stat">
                    <b style={{ color: 'var(--danger)' }}>{tasksOverdue}</b>
                    <span>Overdue</span>
                  </div>
                </div>
                <p className="tiny">{monthTasks.length} due in this month</p>
              </>
            )}
          </section>

          <section className="card" style={{ display: 'grid', gap: 8 }}>
            <p className="accenthead">EVENTS</p>
            <p className="tiny">{monthEvents ? `${monthEvents} events this month` : 'No events in this month.'}</p>
          </section>

          <section className="card" style={{ display: 'grid', gap: 8 }}>
            <p className="accenthead">KHATA</p>
            {monthKhata.length === 0 ? (
              <p className="tiny">No khata entries in this month.</p>
            ) : (
              <>
                <div className="stats">
                  <div className="stat">
                    <b style={{ color: 'var(--ok)' }}>{money(khataIn)}</b>
                    <span>Money in</span>
                  </div>
                  <div className="stat">
                    <b style={{ color: 'var(--danger)' }}>{money(khataOut)}</b>
                    <span>Money out</span>
                  </div>
                  <div className="stat">
                    <b>{monthKhata.length}</b>
                    <span>Entries</span>
                  </div>
                </div>
                <p className="tiny">
                  Net {khataIn - khataOut >= 0 ? 'in' : 'out'} {money(Math.abs(khataIn - khataOut))}
                </p>
              </>
            )}
          </section>

          {nothing ? <p className="tiny">Nothing tracked in this month yet.</p> : null}
        </>
      )}

      <div className="form-grid two no-print">
        <button className="btn btn-soft" onClick={() => window.print()}>
          <Icon name="download" size={17} /> Save as PDF
        </button>
        <button className="btn btn-accent" onClick={() => void share()}>
          <Icon name="share" size={17} /> Share report
        </button>
      </div>
      <p className="tiny no-print">Save as PDF opens the print window — pick “Save as PDF” there.</p>
    </div>
  )
}
