import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Empty, Sheet, Switch } from '../components/ui'
import { useStore } from '../lib/store'
import { addDays, occursOn, parseDay, timeLabel, todayKey } from '../lib/dates'
import { sendTestNotification } from '../lib/notifications'
import type { AlertRule, CalEvent } from '../types'

const DAY_NAMES = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

export function blankRule(): AlertRule {
  return {
    enabled: true,
    popup: true,
    sound: true,
    sticky: false,
    repeatDays: 0x7f,
    onlyDate: true,
    rate: '20',
    customCount: 20,
    customInterval: 60,
    windowStart: '09:00',
    windowEnd: '18:00',
    quiet: false,
    quietStart: '22:00',
    quietEnd: '07:00',
    snooze: 0,
    customTitle: '',
    customMessage: '',
  }
}

/** Next alert inside the next year, as a friendly label. */
export function nextAlert(event: CalEvent): { at: Date; label: string } | null {
  const rule = event.alert
  if (!rule?.enabled || !event.date) return null
  const today = parseDay(todayKey())
  const [startHour, startMinute] = rule.windowStart.split(':').map(Number)
  let candidate: Date | null = null

  for (let offset = 0; offset <= 370; offset += 1) {
    const day = addDays(todayKey(), offset)
    const date = parseDay(day)
    if (rule.onlyDate) {
      if (!occursOn(event.date, event.repeat, day)) continue
    } else {
      const index = (date.getDay() + 6) % 7
      if ((rule.repeatDays & (1 << index)) === 0) continue
    }
    const dateAt = new Date(date)
    if (rule.onlyDate && event.time) {
      const [hour, minute] = event.time.split(':').map(Number)
      dateAt.setHours(hour, minute, 0, 0)
      if (dateAt.getTime() < today.getTime()) continue
      candidate = dateAt
      break
    }
    dateAt.setHours(startHour || 9, startMinute || 0, 0, 0)
    if (offset === 0 && dateAt.getTime() < Date.now()) continue
    candidate = dateAt
    break
  }

  if (!candidate) return null
  const when =
    candidate.toDateString() === new Date().toDateString()
      ? `today ${timeLabel(`${String(candidate.getHours()).padStart(2, '0')}:${String(candidate.getMinutes()).padStart(2, '0')}`)}`
      : `${candidate.toLocaleDateString([], { day: 'numeric', month: 'short' })}, ${timeLabel(
          `${String(candidate.getHours()).padStart(2, '0')}:${String(candidate.getMinutes()).padStart(2, '0')}`,
        )}`
  return { at: candidate, label: when }
}

export default function AlertHub() {
  const { state, update, toast } = useStore()
  const navigate = useNavigate()
  const [editing, setEditing] = useState<CalEvent | null>(null)

  const events = useMemo(
    () =>
      state.events
        .slice()
        .sort((a, b) => a.date.localeCompare(b.date) || (a.time || '').localeCompare(b.time || '')),
    [state.events],
  )
  const active = state.events.filter((event) => event.alert?.enabled).length

  const saveRule = (event: CalEvent, rule: AlertRule) => {
    update((draft) => {
      const target = draft.events.find((item) => item.id === event.id)
      if (!target) return
      target.alert = rule
      target.updatedAt = Date.now()
    })
    setEditing(null)
    toast('Alert rule saved')
  }

  return (
    <div className="screen">
      <p className="tiny">
        Set popups, alarms or a sticky alert per event. Turn a rule off whenever you want — the
        event stays.
      </p>

      <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        <div style={{ flex: 1 }}>
          <p className="section-title">
            {state.events.length} events · {active} active rules
          </p>
          <p className="tiny">
            Notifications{' '}
            {typeof Notification !== 'undefined' && Notification.permission === 'granted'
              ? 'allowed'
              : 'not allowed'}
          </p>
        </div>
        <button className="btn btn-soft btn-sm" onClick={() => navigate('/events')}>
          Events
        </button>
      </div>

      {events.length === 0 ? (
        <div className="card">
          <Empty
            icon="bell"
            title="No events yet."
            hint="Add an event first, then set its alert rule."
            action={
              <button className="btn btn-accent btn-sm" onClick={() => navigate('/events')}>
                <Icon name="plus" size={16} /> Add event
              </button>
            }
          />
        </div>
      ) : (
        <div className="list">
          {events.map((event) => {
            const rule = event.alert
            const next = nextAlert(event)
            const status = !rule ? 'No alert rule' : !rule.enabled ? 'Alert rule off' : 'Active'
            return (
              <div className="row" key={event.id}>
                <span className={`tile ${rule?.enabled ? 'lime' : ''}`}>
                  <Icon name={rule?.enabled ? 'bell' : 'notification'} size={17} />
                </span>
                <button
                  className="row-main"
                  style={{ textAlign: 'left' }}
                  onClick={() => setEditing(event)}
                >
                  <p className="row-title">{event.title}</p>
                  <p className="row-sub">
                    {status}
                    {next ? ` · Next: ${next.label}` : ''}
                  </p>
                </button>
                <button
                  className="icon-btn"
                  style={{ width: 34, height: 34 }}
                  aria-label="Edit rule"
                  onClick={() => setEditing(event)}
                >
                  <Icon name="edit" size={16} />
                </button>
              </div>
            )
          })}
        </div>
      )}

      <p className="tiny">
        Alerts fire while this app is open or in a background tab. A sticky alert stays visible
        until you dismiss it.
      </p>

      <RuleEditor
        key={editing?.id ?? 'none'}
        event={editing}
        onClose={() => setEditing(null)}
        onSave={saveRule}
        onOpenEvent={() => {
          setEditing(null)
          navigate('/events')
        }}
      />
    </div>
  )
}

function RuleEditor({
  event,
  onClose,
  onSave,
  onOpenEvent,
}: {
  event: CalEvent | null
  onClose: () => void
  onSave: (event: CalEvent, rule: AlertRule) => void
  onOpenEvent: () => void
}) {
  const { toast } = useStore()
  const [draft, setDraft] = useState<AlertRule>(() => event?.alert ?? blankRule())
  if (!event) return null
  const set = (patch: Partial<AlertRule>) => setDraft({ ...draft, ...patch })

  return (
    <Sheet
      open
      title="Alert rule"
      onClose={onClose}
      footer={
        <>
          <button className="btn btn-soft btn-sm" onClick={onOpenEvent}>
            Open event
          </button>
          <button
            className="btn btn-primary btn-block"
            onClick={() => {
              const [sh, sm] = draft.windowStart.split(':').map(Number)
              const [eh, em] = draft.windowEnd.split(':').map(Number)
              if (eh * 60 + em <= sh * 60 + sm) {
                toast('The active window must end after it starts')
                return
              }
              if (!draft.popup && !draft.sound && !draft.sticky) {
                toast('Select at least one alert type')
                return
              }
              onSave(event, draft)
            }}
          >
            Save alert rule
          </button>
        </>
      }
    >
      <p className="tiny">{event.title}</p>

      <div className="switch-row">
        <div>
          <p style={{ fontSize: 13, fontWeight: 600 }}>Turn on alert rule</p>
          <p className="tiny">Repeats, alert types and active hours for this event only.</p>
        </div>
        <Switch on={draft.enabled} onChange={() => set({ enabled: !draft.enabled })} label="Turn on alert rule" />
      </div>

      <div className="field">
        <span className="field-label">ALERT TYPES</span>
        <div className="switch-row">
          <span style={{ fontSize: 13 }}>Popup / heads-up</span>
          <Switch on={draft.popup} onChange={() => set({ popup: !draft.popup })} label="Popup" />
        </div>
        <div className="switch-row">
          <span style={{ fontSize: 13 }}>Alarm sound</span>
          <Switch on={draft.sound} onChange={() => set({ sound: !draft.sound })} label="Sound" />
        </div>
        <div className="switch-row">
          <div>
            <p style={{ fontSize: 13 }}>Sticky until dismissed</p>
            <p className="tiny">One ongoing notification per event with a Dismiss button.</p>
          </div>
          <Switch on={draft.sticky} onChange={() => set({ sticky: !draft.sticky })} label="Sticky" />
        </div>
      </div>

      <div className="field">
        <span className="field-label">SCHEDULE</span>
        <div className="chip-row">
          <button
            type="button"
            className={`chip ${draft.onlyDate ? 'on' : ''}`}
            onClick={() => set({ onlyDate: true })}
          >
            Only event date
          </button>
          <button
            type="button"
            className={`chip ${!draft.onlyDate ? 'on' : ''}`}
            onClick={() => set({ onlyDate: false })}
          >
            Repeat on selected days
          </button>
        </div>
        <p className="tiny">
          {draft.onlyDate
            ? 'Only event date alerts once.'
            : 'Repeat keeps alerting on the selected weekdays until you turn the rule off.'}
        </p>
      </div>

      {!draft.onlyDate ? (
        <div className="field">
          <span className="field-label">REPEAT DAYS</span>
          <div className="chip-row">
            {DAY_NAMES.map((name, index) => (
              <button
                key={name}
                type="button"
                className={`chip ${(draft.repeatDays & (1 << index)) !== 0 ? 'on' : ''}`}
                onClick={() => set({ repeatDays: draft.repeatDays ^ (1 << index) })}
              >
                {name}
              </button>
            ))}
          </div>
        </div>
      ) : null}

      <div className="field">
        <span className="field-label">ACTIVE WINDOW</span>
        <div className="form-grid two">
          <div className="field">
            <label htmlFor="rule-start">Start</label>
            <input
              id="rule-start"
              type="time"
              className="input"
              value={draft.windowStart}
              onChange={(change) => set({ windowStart: change.target.value })}
            />
          </div>
          <div className="field">
            <label htmlFor="rule-end">End</label>
            <input
              id="rule-end"
              type="time"
              className="input"
              value={draft.windowEnd}
              onChange={(change) => set({ windowEnd: change.target.value })}
            />
          </div>
        </div>
      </div>

      <div className="field">
        <label htmlFor="rule-rate">HOW OFTEN</label>
        <select
          id="rule-rate"
          className="select"
          value={draft.rate}
          onChange={(change) => set({ rate: change.target.value as AlertRule['rate'] })}
        >
          <option value="20">20 / day</option>
          <option value="50">50 / day</option>
          <option value="every15">Every 15 min</option>
          <option value="custom">Custom count</option>
        </select>
        {draft.rate === 'custom' ? (
          <div className="form-grid two" style={{ marginTop: 8 }}>
            <div className="field">
              <label htmlFor="rule-count">Alerts per day (1–200)</label>
              <input
                id="rule-count"
                className="input"
                type="number"
                min={1}
                max={200}
                value={draft.customCount}
                onChange={(change) => set({ customCount: Number(change.target.value) })}
              />
            </div>
            <div className="field">
              <label htmlFor="rule-interval">Minutes between alerts (5–1440)</label>
              <input
                id="rule-interval"
                className="input"
                type="number"
                min={5}
                max={1440}
                value={draft.customInterval}
                onChange={(change) => set({ customInterval: Number(change.target.value) })}
              />
            </div>
          </div>
        ) : null}
      </div>

      <span className="field-label">EXTRAS</span>
      <div className="field">
        <span className="field-label">SNOOZE BUTTON</span>
        <div className="chip-row">
          {[0, 5, 10, 30].map((minutes) => (
            <button
              key={minutes}
              type="button"
              className={`chip ${draft.snooze === minutes ? 'on' : ''}`}
              onClick={() => set({ snooze: minutes as AlertRule['snooze'] })}
            >
              {minutes === 0 ? 'Off' : `${minutes} min`}
            </button>
          ))}
        </div>
      </div>

      <div className="switch-row">
        <div>
          <p style={{ fontSize: 13 }}>Quiet hours</p>
          <p className="tiny">Pause alerts inside this window.</p>
        </div>
        <Switch on={draft.quiet} onChange={() => set({ quiet: !draft.quiet })} label="Quiet hours" />
      </div>
      {draft.quiet ? (
        <div className="form-grid two">
          <div className="field">
            <label htmlFor="quiet-from">Quiet from</label>
            <input
              id="quiet-from"
              type="time"
              className="input"
              value={draft.quietStart}
              onChange={(change) => set({ quietStart: change.target.value })}
            />
          </div>
          <div className="field">
            <label htmlFor="quiet-until">Quiet until</label>
            <input
              id="quiet-until"
              type="time"
              className="input"
              value={draft.quietEnd}
              onChange={(change) => set({ quietEnd: change.target.value })}
            />
          </div>
        </div>
      ) : null}

      <div className="field">
        <span className="field-label">CUSTOM TEXT</span>
        <input
          className="input"
          placeholder="Custom title (optional)"
          value={draft.customTitle}
          onChange={(change) => set({ customTitle: change.target.value })}
        />
        <input
          className="input"
          style={{ marginTop: 8 }}
          placeholder="Custom message (optional)"
          value={draft.customMessage}
          onChange={(change) => set({ customMessage: change.target.value })}
        />
      </div>

      <p className="tiny">
        Android limits: Doze and battery saving can delay or stop alerts. Exact alarms need system
        permission on Android 12+. In this web app, alerts fire while the app is open or in a
        background tab.
      </p>

      <button
        className="btn btn-soft btn-block btn-sm"
        onClick={async () => {
          const ok = await sendTestNotification(
            draft.customTitle || 'Event reminder',
            draft.customMessage || event.title,
          )
          toast(ok ? 'Test notification sent' : 'Test not delivered — check the notification permission')
        }}
      >
        <Icon name="bell" size={16} /> Send test notification
      </button>
    </Sheet>
  )
}
