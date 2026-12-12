import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { useStore } from '../lib/store'
import { todayKey } from '../lib/dates'
import { newId, upsert } from '../lib/util'
import type { CalEvent, Note } from '../types'

function firstLineOf(value: string): string {
  return value.split('\n').find((line) => line.trim())?.trim() ?? ''
}

/**
 * The page the phone's "Share to CBL" lands on. The manifest sends the shared
 * title, text and link as query parameters; here the user picks where it goes.
 */
export default function Share() {
  const { update, toast } = useStore()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  // The manifest sends parameters before the hash (/?title=…) and after it
  // (#/share?title=…) depending on the phone, so read both places.
  const plain = new URLSearchParams(window.location.search)
  const read = (key: string) => (params.get(key) ?? plain.get(key) ?? '').trim()
  const title = read('title')
  const text = read('text')
  const url = read('url')
  const body = [title, text, url].filter(Boolean).join('\n')

  const [saved, setSaved] = useState(false)

  const saveNote = () => {
    if (!body) return
    const note: Note = {
      id: newId(),
      text: body,
      tags: ['shared'],
      createdAt: Date.now(),
      updatedAt: Date.now(),
      pinned: false,
    }
    update((draft) => {
      draft.notes = upsert(draft.notes, note)
    })
    setSaved(true)
    toast('Saved as a note')
  }

  const saveTask = () => {
    const firstLine = title || text.split('\n').find(Boolean) || 'Shared item'
    update((draft) => {
      draft.tasks = upsert(draft.tasks, {
        id: newId(),
        text: firstLine,
        date: todayKey(),
        time: '',
        category: 'Personal',
        done: false,
        priority: '',
        repeat: '',
        subtasks: [],
        reminderMinutes: -1,
        createdAt: Date.now(),
        updatedAt: Date.now(),
      })
    })
    setSaved(true)
    toast('Saved as a task for today')
  }

  const saveEvent = () => {
    const event: CalEvent = {
      id: newId(),
      title: title || firstLineOf(text) || 'Shared event',
      date: todayKey(),
      time: '',
      notes: text,
      repeat: '',
      reminderMinutes: -1,
      attachments: [],
      alert: null,
      createdAt: Date.now(),
      updatedAt: Date.now(),
    }
    update((draft) => {
      draft.events = upsert(draft.events, event)
    })
    setSaved(true)
    toast('Saved as an event for today')
  }

  const go = (path: string) => {
    setSaved(false)
    navigate(path)
  }

  return (
    <div className="screen">
      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">Shared to CBL</p>
        {body ? (
          <>
            <pre className="plain-pre" style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>{body}</pre>
            {saved ? (
              <p className="tiny">Saved. You can share the next item or leave this page.</p>
            ) : (
              <div style={{ display: 'grid', gap: 8 }}>
                <button className="btn btn-primary btn-block" onClick={saveNote} type="button">
                  <Icon name="note" size={16} /> Save as a note
                </button>
                <button className="btn btn-soft btn-block" onClick={saveTask} type="button">
                  <Icon name="tasks" size={16} /> Save as a task for today
                </button>
                <button className="btn btn-soft btn-block" onClick={saveEvent} type="button">
                  <Icon name="calendar" size={16} /> Save as an event for today
                </button>
                <button className="btn btn-soft btn-block" onClick={() => navigate('/')} type="button">
                  Decide later
                </button>
              </div>
            )}
            {saved ? (
              <div style={{ display: 'flex', gap: 8 }}>
                <button className="btn btn-accent btn-sm" onClick={() => go('/notes')} type="button">
                  Open notes
                </button>
                <button className="btn btn-soft btn-sm" onClick={() => go('/')} type="button">
                  Home
                </button>
              </div>
            ) : null}
          </>
        ) : (
          <>
            <p className="tiny">
              Nothing was shared into the app just now. Use the phone's share menu and choose
              CBL Life Manager — the title, text and link arrive here, then you pick a note, task
              or event for it.
            </p>
            <button className="btn btn-soft btn-sm" onClick={() => navigate('/notes')} type="button">
              <Icon name="note" size={15} /> Open notes
            </button>
          </>
        )}
      </div>

    </div>
  )
}
