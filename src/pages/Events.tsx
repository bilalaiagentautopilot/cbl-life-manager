import { useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { useStore } from '../lib/store'
import { deleteFile, getFile, putFile } from '../lib/db'
import { formatBytes, newId, remove, upsert } from '../lib/util'
import { nextAlert } from './AlertHub'
import {
  clockNow,
  fullDate,
  monthLabel,
  monthMatrix,
  occursOn,
  relDay,
  repeatLabel,
  timeLabel,
  todayKey,
} from '../lib/dates'
import { usePageAction } from '../lib/pageAction'
import type { CalEvent, EventAttachment, Repeat } from '../types'

const REMINDERS = [
  { value: -1, label: 'Off' },
  { value: 0, label: 'At time' },
  { value: 10, label: '10 min before' },
  { value: 60, label: '1 hour before' },
  { value: 1440, label: '1 day before' },
]

function blank(date: string): CalEvent {
  return {
    id: newId(),
    title: '',
    date,
    time: '',
    endDate: '',
    location: '',
    attendees: '',
    notes: '',
    repeat: '',
    reminderMinutes: -1,
    attachments: [],
    alert: null,
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

export default function Events() {
  const { state, update, toast } = useStore()
  const today = todayKey()
  const [cursor, setCursor] = useState(() => {
    const now = new Date()
    return { year: now.getFullYear(), month: now.getMonth() }
  })
  const [selected, setSelected] = useState(today)
  const [editing, setEditing] = useState<CalEvent | null>(null)
  const [allOpen, setAllOpen] = useState(false)
  const [query, setQuery] = useState('')

  const weeks = useMemo(() => monthMatrix(cursor.year, cursor.month), [cursor])

  const dayEvents = useMemo(
    () =>
      state.events
        .filter(
          (event) =>
            occursOn(event.date, event.repeat, selected) ||
            (!event.repeat && Boolean(event.endDate) && event.date <= selected && selected <= event.endDate!),
        )
        .sort((a, b) => (a.time || '99:99').localeCompare(b.time || '99:99')),
    [state.events, selected],
  )

  const upcoming = useMemo(() => {
    const list = state.events
      .filter(
        (event) =>
          event.repeat ||
          event.date >= today ||
          (event.endDate ? event.endDate >= today : false),
      )
      .filter((event) => !query || event.title.toLowerCase().includes(query.toLowerCase()))
      .slice()
      .sort((a, b) => a.date.localeCompare(b.date) || (a.time || '').localeCompare(b.time || ''))
    return list.slice(0, 60)
  }, [state.events, today, query])

  const markedDays = useMemo(() => {
    const set = new Set<string>()
    for (const row of weeks) {
      for (const day of row) {
        if (!day) continue
        if (
          state.events.some(
            (event) =>
              occursOn(event.date, event.repeat, day) ||
              (!event.repeat && Boolean(event.endDate) && event.date <= day && day <= event.endDate!),
          )
        )
          set.add(day)
      }
    }
    return set
  }, [weeks, state.events])

  const move = (delta: number) => {
    setCursor((current) => {
      const date = new Date(current.year, current.month + delta, 1)
      return { year: date.getFullYear(), month: date.getMonth() }
    })
  }

  const save = (event: CalEvent) => {
    if (!event.title.trim() || !event.date) {
      toast('Enter a title for the event')
      return
    }
    update((draft) => {
      draft.events = upsert(draft.events, {
        ...event,
        title: event.title.trim(),
        updatedAt: Date.now(),
      })
    })
    setEditing(null)
    toast('Event saved')
  }

  const removeEvent = async (id: string) => {
    const event = state.events.find((item) => item.id === id)
    for (const attachment of event?.attachments ?? []) await deleteFile(attachment.fileId)
    update((draft) => {
      draft.events = remove(draft.events, id)
    })
    setEditing(null)
    toast('Event deleted')
  }

  usePageAction({ label: 'New event', icon: 'plus', onClick: () => setEditing(blank(selected)) })

  return (
    <div className={`screen events-page${allOpen ? ' events-all' : ''}`}>
      <div className="form-grid two">
        <Link className="btn btn-soft btn-sm" to="/calendar">
          <Icon name="calendar" size={16} /> Calendar
        </Link>
        <Link className="btn btn-soft btn-sm" to="/events/alerts">
          <Icon name="bell" size={16} /> Alerts &amp; notifications
        </Link>
      </div>

      {!allOpen ? (
        <>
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
                    {markedDays.has(day) ? <span className="cal-dot" /> : null}
                  </button>
                )
              })}
            </div>

            <p className="tiny" style={{ marginTop: 8 }}>
              Dot = that date has an event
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
                Jump to today
              </button>
              <button
                className="btn btn-soft btn-sm"
                onClick={() => setEditing(blank(selected))}
              >
                <Icon name="plus" size={16} /> Add event
              </button>
            </div>
          </div>

          <section>
            <div className="section-head">
              <h2 className="section-title">{fullDate(selected)}</h2>
              <span className="tiny">
                {dayEvents.length ? `${dayEvents.length} event${dayEvents.length === 1 ? '' : 's'}` : 'Nothing planned'}
              </span>
            </div>
            <div className="list" style={{ marginTop: 10 }}>
              {dayEvents.length === 0 ? (
                <div className="card">
                  <Empty
                    icon="calendar"
                    title="No events on this date."
                    hint="Add an event for this date — it can repeat daily, weekly, monthly or yearly."
                    action={
                      <button className="btn btn-accent btn-sm" onClick={() => setEditing(blank(selected))}>
                        <Icon name="plus" size={16} /> Add event
                      </button>
                    }
                  />
                </div>
              ) : (
                dayEvents.map((event) => (
                  <button className="row" key={event.id} onClick={() => setEditing(event)}>
                    <span className={`tile ${event.alert?.enabled ? 'lime' : ''}`}>
                      <Icon name="calendar" size={18} />
                    </span>
                    <div className="row-main">
                      <p className="row-title">{event.title}</p>
                      <div className="row-sub">
                        {event.time ? <span>{timeLabel(event.time)}</span> : <span>All day</span>}
                        {event.repeat ? <span>· {repeatLabel(event.repeat)}</span> : null}
                        {event.endDate && event.endDate !== event.date ? (
                          <span>· until {fullDate(event.endDate)}</span>
                        ) : null}
                        {event.location ? <span>· {event.location}</span> : null}
                        {event.attendees ? <span>· with {event.attendees}</span> : null}
                        {event.alert?.enabled ? <span>· alert on</span> : null}
                        {event.attachments?.length ? (
                          <span>· {event.attachments.length} attachment{event.attachments.length === 1 ? '' : 's'}</span>
                        ) : null}
                      </div>
                    </div>
                    <Icon name="chevron" size={17} />
                  </button>
                ))
              )}
            </div>
          </section>
        </>
      ) : (
        <>
          <div style={{ position: 'relative' }}>
            <span style={{ position: 'absolute', left: 14, top: 14, color: 'var(--ink-3)' }}>
              <Icon name="search" size={18} />
            </span>
            <input
              className="input"
              style={{ paddingLeft: 42 }}
              placeholder="Search current or upcoming events"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              aria-label="Search events"
            />
          </div>
          <div className="list">
            {upcoming.length === 0 ? (
              <div className="card">
                <Empty icon="calendar" title="No current or upcoming events." hint="Add one from the month view." />
              </div>
            ) : (
              upcoming.map((event) => (
                <button className="row" key={event.id} onClick={() => setEditing(event)}>
                  <span className="tile">
                    <Icon name="calendar" size={17} />
                  </span>
                  <div className="row-main">
                    <p className="row-title">{event.title}</p>
                    <p className="row-sub">
                      {relDay(event.date)}
                      {event.time ? ` · ${timeLabel(event.time)}` : ''}
                      {event.repeat ? ` · ${repeatLabel(event.repeat)}` : ''}
                    </p>
                  </div>
                  <Icon name="chevron" size={16} />
                </button>
              ))
            )}
          </div>
        </>
      )}

      <button
        className={`btn ${allOpen ? 'btn-soft' : 'btn-soft'} btn-block btn-sm`}
        onClick={() => setAllOpen(!allOpen)}
        type="button"
      >
        <Icon name="tasks" size={16} /> {allOpen ? 'This date only' : 'All events'}
      </button>

      <button className="fab" onClick={() => setEditing(blank(selected))} aria-label="Add event">
        <Icon name="plus" size={24} />
      </button>

      <EventEditor
        key={editing?.id ?? 'none'}
        event={editing}
        onClose={() => setEditing(null)}
        onSave={save}
        onDelete={removeEvent}
      />
    </div>
  )
}

function EventEditor({
  event,
  onClose,
  onSave,
  onDelete,
}: {
  event: CalEvent | null
  onClose: () => void
  onSave: (event: CalEvent) => void
  onDelete: (id: string) => void
}) {
  const { state, toast } = useStore()
  const [draft, setDraft] = useState<CalEvent | null>(event)
  const photoInput = useRef<HTMLInputElement>(null)
  const fileInput = useRef<HTMLInputElement>(null)
  const recorder = useRef<MediaRecorder | null>(null)
  const chunks = useRef<Blob[]>([])
  const [recording, setRecording] = useState(false)
  if (!event || !draft) return null
  const set = (patch: Partial<CalEvent>) => setDraft({ ...draft, ...patch })
  const existing = Boolean(event.title)

  const addAttachment = async (
    blob: Blob,
    name: string,
    kind: EventAttachment['kind'],
    mime: string,
  ) => {
    const fileId = newId()
    await putFile(fileId, blob, name, mime)
    setDraft((current) =>
      current
        ? {
            ...current,
            attachments: [
              ...current.attachments,
              { id: newId(), kind, name, mime, size: blob.size, fileId },
            ],
          }
        : current,
    )
  }

  const pickFile = async (files: FileList | null, kind: EventAttachment['kind']) => {
    if (!files?.length) return
    const file = files[0]
    const limit = kind === 'photo' ? 2 * 1024 * 1024 : 10 * 1024 * 1024
    if (file.size > limit) {
      toast(kind === 'photo' ? 'Image is larger than 2 MB' : 'File is larger than 10 MB')
      return
    }
    await addAttachment(file, file.name, kind, file.type || 'application/octet-stream')
  }

  const toggleRecording = async () => {
    if (recording) {
      recorder.current?.stop()
      setRecording(false)
      return
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      const media = new MediaRecorder(stream)
      chunks.current = []
      media.ondataavailable = (change) => {
        if (change.data.size) chunks.current.push(change.data)
      }
      media.onstop = async () => {
        stream.getTracks().forEach((track) => track.stop())
        const blob = new Blob(chunks.current, { type: media.mimeType || 'audio/webm' })
        if (blob.size) {
          await addAttachment(blob, `Voice note ${new Date().toLocaleTimeString()}`, 'voice', blob.type)
          toast('Voice note added')
        }
      }
      media.start()
      recorder.current = media
      setRecording(true)
      window.setTimeout(() => {
        if (media.state === 'recording') {
          media.stop()
          setRecording(false)
          toast('Voice note stopped on its own after 2 minutes')
        }
      }, 120000)
    } catch {
      toast('Microphone permission is needed for voice notes')
    }
  }

  const openAttachment = async (attachment: EventAttachment) => {
    // Open the tab inside the tap. Browsers block window.open once an await
    // has run, and the file has to be read from the database first.
    const tab = window.open('', '_blank')
    const blob = await getFile(attachment.fileId)
    if (!blob) {
      tab?.close()
      toast('That file is missing on this device')
      return
    }
    const url = URL.createObjectURL(blob)
    if (tab) tab.location.href = url
    else window.open(url, '_blank', 'noopener')
  }

  const removeAttachment = async (attachment: EventAttachment) => {
    await deleteFile(attachment.fileId)
    setDraft({ ...draft, attachments: draft.attachments.filter((item) => item.id !== attachment.id) })
  }

  const alertInfo = nextAlert({ ...draft, alert: draft.alert })

  return (
    <Sheet
      open
      title={existing ? 'Edit event' : 'New event'}
      onClose={onClose}
      footer={
        <>
          {existing ? (
            <button className="btn btn-danger btn-sm" onClick={() => onDelete(draft.id)}>
              <Icon name="trash" size={17} /> Delete event
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
            {existing ? 'Save event' : 'Add event'}
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="event-title">Title</label>
        <input
          id="event-title"
          className="input"
          placeholder="Event title"
          value={draft.title}
          onChange={(change) => set({ title: change.target.value })}
          autoFocus
        />
      </div>

      <span className="field-label">DATE &amp; TIME</span>
      <div className="form-grid two">
        <div className="field">
          <label htmlFor="event-date">Date</label>
          <input
            id="event-date"
            type="date"
            className="input"
            value={draft.date}
            onChange={(change) => set({ date: change.target.value })}
          />
        </div>
        <div className="field">
          <label htmlFor="event-time">Time</label>
          <div style={{ display: 'flex', gap: 6 }}>
            <input
              id="event-time"
              type="time"
              className="input"
              value={draft.time}
              onChange={(change) => set({ time: change.target.value })}
            />
            <button
              type="button"
              className="btn btn-soft btn-sm"
              onClick={() => set({ time: clockNow() })}
              aria-label="Use current time"
            >
              <Icon name="clock" size={16} />
            </button>
            <button
              type="button"
              className="btn btn-soft btn-sm"
              onClick={() => set({ time: '' })}
              aria-label="Clear the time"
            >
              Clear
            </button>
          </div>
        </div>
      </div>

      <div className="form-grid two">
        <div className="field">
          <label htmlFor="event-end">Ends on</label>
          <input
            id="event-end"
            type="date"
            className="input"
            min={draft.date}
            value={draft.endDate ?? ''}
            onChange={(change) => set({ endDate: change.target.value })}
          />
        </div>
        <div className="field">
          <label htmlFor="event-location">Place</label>
          <input
            id="event-location"
            className="input"
            placeholder="Where?"
            value={draft.location ?? ''}
            onChange={(change) => set({ location: change.target.value })}
          />
        </div>
      </div>
      <p className="tiny">Leave “Ends on” empty for a single-day event.</p>

      <div className="field">
        <label htmlFor="event-attendees">People</label>
        <input
          id="event-attendees"
          className="input"
          placeholder="Ali, Sara"
          value={draft.attendees ?? ''}
          onChange={(change) => set({ attendees: change.target.value })}
        />
      </div>

      <span className="field-label">REPEAT</span>
      <div className="form-grid two">
        <div className="field">
          <label htmlFor="event-repeat">Repeat</label>
          <select
            id="event-repeat"
            className="select"
            value={draft.repeat}
            onChange={(change) => set({ repeat: change.target.value as Repeat })}
          >
            <option value="">None</option>
            <option value="daily">Daily</option>
            <option value="weekly">Weekly</option>
            <option value="monthly">Monthly</option>
            <option value="yearly">Yearly</option>
          </select>
        </div>
        <div className="field">
          <label htmlFor="event-reminder">REMINDER</label>
          <select
            id="event-reminder"
            className="select"
            value={draft.reminderMinutes}
            onChange={(change) => set({ reminderMinutes: Number(change.target.value) })}
          >
            {REMINDERS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="field">
        <span className="field-label">NOTES</span>
        <textarea
          id="event-notes"
          className="textarea"
          placeholder="Details, phone numbers, directions…"
          value={draft.notes}
          onChange={(change) => set({ notes: change.target.value })}
        />
      </div>

      <div className="field">
        <span className="field-label">ATTACHMENTS</span>
        <div className="chip-row">
          <button type="button" className="chip" onClick={() => photoInput.current?.click()}>
            <Icon name="camera" size={13} /> + Photo
          </button>
          <button type="button" className={`chip ${recording ? 'on' : ''}`} onClick={() => void toggleRecording()}>
            <Icon name="attachment" size={13} /> {recording ? 'Stop' : '+ Voice'}
          </button>
          <button type="button" className="chip" onClick={() => fileInput.current?.click()}>
            <Icon name="file" size={13} /> + File
          </button>
        </div>
        <input
          ref={photoInput}
          type="file"
          accept="image/*"
          hidden
          onChange={(change) => void pickFile(change.target.files, 'photo')}
        />
        <input
          ref={fileInput}
          type="file"
          hidden
          onChange={(change) => void pickFile(change.target.files, 'file')}
        />
        {draft.attachments.length === 0 ? (
          <p className="tiny">No attachments yet. Photos, voice notes and files will show on the event card.</p>
        ) : (
          <div className="list" style={{ marginTop: 8 }}>
            {draft.attachments.map((attachment) => (
              <div className="row" key={attachment.id}>
                <button
                  className="row-main"
                  style={{ textAlign: 'left' }}
                  onClick={() => void openAttachment(attachment)}
                >
                  <p className="row-title">{attachment.name}</p>
                  <p className="row-sub">
                    {attachment.kind === 'photo' ? 'Photo' : attachment.kind === 'voice' ? 'Voice note' : 'File'} ·{' '}
                    {formatBytes(attachment.size)}
                  </p>
                </button>
                <button
                  className="icon-btn"
                  style={{ width: 32, height: 32, color: 'var(--danger)' }}
                  aria-label="Remove attachment"
                  onClick={() => void removeAttachment(attachment)}
                >
                  <Icon name="close" size={15} />
                </button>
              </div>
            ))}
          </div>
        )}
        <p className="tiny">Photos max 2 MB · voice max 2 min · files max 10 MB</p>
      </div>

      <div className="field">
        <span className="field-label">ALERT RULE</span>
        <div className="row" style={{ boxShadow: 'none' }}>
          <span className={`tile ${draft.alert?.enabled ? 'lime' : ''}`}>
            <Icon name="bell" size={17} />
          </span>
          <div className="row-main">
            <p className="row-title">
              {!draft.alert ? 'No alert rule' : draft.alert.enabled ? 'Active' : 'Alert rule off'}
            </p>
            <p className="row-sub">
              {alertInfo ? `Next: ${alertInfo.label}` : 'No repeated alerts'}
            </p>
          </div>
          <Link className="btn btn-soft btn-sm" to="/events/alerts" onClick={onClose}>
            Edit rule
          </Link>
        </div>
      </div>
      <p className="tiny">{state.events.length} events · alerts fire while the app is open.</p>
    </Sheet>
  )
}
