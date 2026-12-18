import { useMemo, useState } from 'react'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { useStore } from '../lib/store'
import { relativeTime } from '../lib/dates'
import { markdownToHtml, notePreview } from '../lib/markdown'
import { newId, remove, searchMatch, upsert } from '../lib/util'
import { pushTrash } from '../lib/trash'
import { usePageAction } from '../lib/pageAction'
import type { Note } from '../types'

function blank(): Note {
  return {
    id: newId(),
    text: '',
    tags: [],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    pinned: false,
  }
}

/** "a, b, c" → ["a","b","c"], without blanks or repeats. */
function parseTags(value: string): string[] {
  const seen = new Set<string>()
  for (const part of value.split(',')) {
    const tag = part.trim().replace(/^#/, '').toLowerCase()
    if (tag) seen.add(tag)
  }
  return Array.from(seen).slice(0, 8)
}

export default function Notes() {
  const { state, update, toast } = useStore()
  const [query, setQuery] = useState('')
  const [tag, setTag] = useState('')
  const [editing, setEditing] = useState<Note | null>(null)
  const [shown, setShown] = useState(20)

  usePageAction({ label: 'New note', icon: 'plus', onClick: () => setEditing(blank()) })

  const allTags = useMemo(() => {
    const seen = new Set<string>()
    for (const note of state.notes) for (const item of note.tags ?? []) seen.add(item)
    return Array.from(seen).sort()
  }, [state.notes])

  const notes = useMemo(() => {
    const list = state.notes.filter((note) => {
      if (tag && !(note.tags ?? []).includes(tag)) return false
      if (!query) return true
      return searchMatch(note.text, query) || (note.tags ?? []).some((item) => searchMatch(item, query))
    })
    return list.sort((a, b) => {
      if (a.pinned !== b.pinned) return a.pinned ? -1 : 1
      return Math.max(b.updatedAt, b.createdAt) - Math.max(a.updatedAt, a.createdAt)
    })
  }, [state.notes, query, tag])

  const save = (note: Note) => {
    if (!note.text.trim()) return
    update((draft) => {
      draft.notes = upsert(draft.notes, {
        ...note,
        text: note.text.trim(),
        updatedAt: Date.now(),
      })
    })
    setEditing(null)
    toast('Note saved')
  }

  const removeNote = (id: string) => {
    const note = state.notes.find((item) => item.id === id)
    update((draft) => {
      if (note) pushTrash(draft, 'note', note.text, note)
      draft.notes = remove(draft.notes, id)
    })
    setEditing(null)
    toast(
      'Note deleted',
      note
        ? {
            label: 'Undo',
            run: () =>
              update((draft) => {
                draft.notes = upsert(draft.notes, note)
              }),
          }
        : undefined,
    )
  }

  const togglePin = (note: Note) => {
    update((draft) => {
      const target = draft.notes.find((item) => item.id === note.id)
      if (!target) return
      target.pinned = !target.pinned
      target.updatedAt = Date.now()
    })
  }

  return (
    <div className="screen notes-page">
      <div style={{ position: 'relative' }}>
        <span style={{ position: 'absolute', left: 14, top: 14, color: 'var(--ink-3)' }}>
          <Icon name="search" size={18} />
        </span>
        <input
          className="input"
          style={{ paddingLeft: 42 }}
          placeholder="Search notes and tags"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          aria-label="Search notes"
        />
      </div>

      {allTags.length > 0 ? (
        <div className="chip-row">
          <button
            type="button"
            className={`chip ${tag === '' ? 'on' : ''}`}
            onClick={() => setTag('')}
          >
            All
          </button>
          {allTags.map((item) => (
            <button
              key={item}
              type="button"
              className={`chip ${tag === item ? 'on' : ''}`}
              onClick={() => setTag(tag === item ? '' : item)}
            >
              #{item}
            </button>
          ))}
        </div>
      ) : null}

      {notes.length === 0 ? (
        <div className="card">
          <Empty
            icon="note"
            title={query || tag ? 'No matching notes' : 'No notes yet'}
            hint={
              query || tag
                ? 'Try a different word or tag.'
                : 'A quick thought, a number, an address — keep it here.'
            }
            action={
              <button className="btn btn-accent btn-sm" onClick={() => setEditing(blank())}>
                <Icon name="plus" size={16} /> New note
              </button>
            }
          />
        </div>
      ) : (
        <div className="list">
          {notes.slice(0, shown).map((note) => (
            <div className="row" key={note.id} style={{ alignItems: 'flex-start' }}>
              <button
                className="row-main"
                style={{ textAlign: 'left' }}
                onClick={() => setEditing(note)}
              >
                <p
                  className="row-title"
                  style={{ whiteSpace: 'normal', display: 'block', lineHeight: 1.4 }}
                >
                  {notePreview(note.text)}
                </p>
                <p className="row-sub">
                  <span>{relativeTime(Math.max(note.updatedAt, note.createdAt))}</span>
                  {note.pinned ? (
                    <span className="badge lime">
                      <Icon name="pin" size={10} /> Pinned
                    </span>
                  ) : null}
                  {(note.tags ?? []).map((item) => (
                    <span className="badge tagbadge" key={item}>
                      #{item}
                    </span>
                  ))}
                </p>
              </button>
              <button
                className="icon-btn"
                onClick={() => togglePin(note)}
                aria-label={note.pinned ? 'Unpin note' : 'Pin note'}
                style={{ color: note.pinned ? 'var(--teal)' : undefined, width: 34, height: 34 }}
              >
                <Icon name="pin" size={17} fill={note.pinned} />
              </button>
            </div>
          ))}
          {notes.length > shown ? (
            <button
              className="btn btn-soft btn-sm"
              onClick={() => setShown((count) => count + 20)}
              type="button"
            >
              Show 20 more ({notes.length - shown} left)
            </button>
          ) : null}
        </div>
      )}

      <button className="fab" onClick={() => setEditing(blank())} aria-label="Add note">
        <Icon name="plus" size={24} />
      </button>

      <NoteEditor
        key={editing?.id ?? 'none'}
        note={editing}
        onClose={() => setEditing(null)}
        onSave={save}
        onDelete={removeNote}
      />
    </div>
  )
}

function NoteEditor({
  note,
  onClose,
  onSave,
  onDelete,
}: {
  note: Note | null
  onClose: () => void
  onSave: (note: Note) => void
  onDelete: (id: string) => void
}) {
  const [draft, setDraft] = useState<Note | null>(note)
  const [tagText, setTagText] = useState((note?.tags ?? []).join(', '))
  const [preview, setPreview] = useState(false)
  if (!note || !draft) return null
  const existing = Boolean(note.text)
  const withTags = { ...draft, tags: parseTags(tagText) }

  const download = () => {
    const first = notePreview(draft.text, 40).replace(/[^a-z0-9 ]/gi, '').trim() || 'note'
    const blob = new Blob([draft.text], { type: 'text/markdown;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `${first.toLowerCase().replace(/\s+/g, '-')}.md`
    link.click()
    URL.revokeObjectURL(url)
  }

  return (
    <Sheet
      open
      title={existing ? 'Edit note' : 'New note'}
      onClose={onClose}
      footer={
        <>
          {existing ? (
            <button className="btn btn-danger btn-sm" onClick={() => onDelete(draft.id)}>
              <Icon name="trash" size={17} />
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(withTags)}>
            {existing ? 'Save changes' : 'Save note'}
          </button>
        </>
      }
    >
      <div className="chip-row" style={{ marginBottom: 8 }}>
        <button
          type="button"
          className={`chip ${preview ? '' : 'on'}`}
          onClick={() => setPreview(false)}
        >
          Write
        </button>
        <button
          type="button"
          className={`chip ${preview ? 'on' : ''}`}
          onClick={() => setPreview(true)}
        >
          Preview
        </button>
      </div>

      {preview ? (
        <div
          className="md-preview"
          dangerouslySetInnerHTML={{ __html: markdownToHtml(draft.text) || '<p class="tiny">Nothing to preview yet.</p>' }}
        />
      ) : (
        <div className="field">
          <label htmlFor="note-text">Note</label>
          <textarea
            id="note-text"
            className="textarea"
            style={{ minHeight: 190 }}
            placeholder={'Write anything…\n\n# Heading  **bold**  *italic*  - list item'}
            value={draft.text}
            onChange={(event) => setDraft({ ...draft, text: event.target.value })}
            autoFocus
          />
        </div>
      )}

      <div className="field">
        <label htmlFor="note-tags">Tags</label>
        <input
          id="note-tags"
          className="input"
          placeholder="work, ideas, bills"
          value={tagText}
          onChange={(event) => setTagText(event.target.value)}
        />
        <p className="tiny">Comma between tags. Up to 8 tags.</p>
      </div>

      <div className="form-grid two">
        <button
          type="button"
          className={`chip ${draft.pinned ? 'on' : ''}`}
          style={{ justifyContent: 'center' }}
          onClick={() => setDraft({ ...draft, pinned: !draft.pinned })}
        >
          <Icon name="pin" size={13} /> {draft.pinned ? 'Pinned' : 'Pin to top'}
        </button>
        <button type="button" className="btn btn-soft btn-sm" onClick={download}>
          <Icon name="download" size={16} /> Save .md
        </button>
      </div>
    </Sheet>
  )
}
