import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Icon, type IconName } from './Icon'
import { Empty, Sheet } from './ui'
import { useStore } from '../lib/store'
import { lockedFolderIds, isLockedDoc } from '../lib/folderLock'
import { getFile } from '../lib/db'
import { relativeTime } from '../lib/dates'
import { formatBytes } from '../lib/util'

/** The APK's File Manager: notes, voice, media and documents in one list. */
type Kind = 'note' | 'voice' | 'media' | 'file'
type Filter = 'all' | Kind

const FILTERS: { value: Filter; label: string }[] = [
  { value: 'all', label: 'All' },
  { value: 'note', label: 'Notes' },
  { value: 'voice', label: 'Voice' },
  { value: 'media', label: 'Media' },
  { value: 'file', label: 'Files' },
]

const KIND_LABEL: Record<Kind, string> = {
  note: 'Note',
  voice: 'Voice',
  media: 'Media',
  file: 'File',
}

const KIND_ICON: Record<Kind, IconName> = {
  note: 'note',
  voice: 'call',
  media: 'image',
  file: 'file',
}

interface Entry {
  key: string
  kind: Kind
  title: string
  sub: string
  when: number
  fileId?: string
  size: number
  to?: string
}

function kindForMime(mime: string): Kind {
  if (mime.startsWith('audio/')) return 'voice'
  if (mime.startsWith('image/')) return 'media'
  return 'file'
}

export function FileManager() {
  const { state, openedFolders } = useStore()
  const navigate = useNavigate()
  const [filter, setFilter] = useState<Filter>('all')
  const [query, setQuery] = useState('')
  const [preview, setPreview] = useState<Entry | null>(null)
  const [url, setUrl] = useState('')
  const [loading, setLoading] = useState(false)

  const entries = useMemo<Entry[]>(() => {
    const list: Entry[] = []

    for (const note of state.notes) {
      const text = note.text.trim()
      list.push({
        key: `note-${note.id}`,
        kind: 'note',
        title: text.length > 76 ? `${text.slice(0, 76)}…` : text,
        sub: `Note · ${relativeTime(Math.max(note.updatedAt, note.createdAt))}`,
        when: Math.max(note.updatedAt, note.createdAt),
        size: text.length,
        to: '/notes',
      })
    }

    const locked = lockedFolderIds(state, openedFolders)
    for (const doc of state.docs) {
      if (isLockedDoc(doc, locked)) continue
      const folder = state.folders.find((item) => item.id === doc.folderId)
      list.push({
        key: `doc-${doc.id}`,
        kind: kindForMime(doc.mime),
        title: doc.name,
        sub: [folder?.name, formatBytes(doc.size)].filter(Boolean).join(' · '),
        when: doc.createdAt,
        fileId: doc.fileId,
        size: doc.size,
      })
    }

    for (const event of state.events) {
      for (const attachment of event.attachments ?? []) {
        const kind: Kind =
          attachment.kind === 'voice' ? 'voice' : attachment.kind === 'photo' ? 'media' : 'file'
        const label = KIND_LABEL[kind]
        list.push({
          key: `att-${attachment.id}`,
          kind,
          title: attachment.name || `${label} · ${event.title}`,
          sub: `${label} · ${event.title} · ${formatBytes(attachment.size)}`,
          when: event.updatedAt,
          fileId: attachment.fileId,
          size: attachment.size,
        })
      }
    }

    return list.sort((a, b) => b.when - a.when)
  }, [state.notes, state.docs, state.folders, state.events, openedFolders])

  const counts = useMemo(() => {
    const base: Record<Filter, number> = {
      all: entries.length,
      note: 0,
      voice: 0,
      media: 0,
      file: 0,
    }
    for (const entry of entries) base[entry.kind] += 1
    return base
  }, [entries])

  const shown = useMemo(() => {
    const q = query.trim().toLowerCase()
    return entries
      .filter((entry) => filter === 'all' || entry.kind === filter)
      .filter(
        (entry) =>
          !q || entry.title.toLowerCase().includes(q) || entry.sub.toLowerCase().includes(q),
      )
  }, [entries, filter, query])

  useEffect(() => {
    if (!preview?.fileId) {
      setUrl('')
      return
    }
    let alive = true
    let created = ''
    setLoading(true)
    void getFile(preview.fileId).then((blob) => {
      if (!alive) return
      setLoading(false)
      if (!blob) return
      created = URL.createObjectURL(blob)
      setUrl(created)
    })
    return () => {
      alive = false
      if (created) URL.revokeObjectURL(created)
    }
  }, [preview])

  const open = (entry: Entry) => {
    if (entry.to) {
      navigate(entry.to)
      return
    }
    setPreview(entry)
  }

  return (
    <div style={{ display: 'grid', gap: 12 }}>
      <div className="section-head" style={{ marginTop: 0 }}>
        <h2 className="accenthead">File Manager</h2>
        <span className="tiny">
          {counts.all} {counts.all === 1 ? 'item' : 'items'}
        </span>
      </div>

      <div style={{ position: 'relative' }}>
        <span style={{ position: 'absolute', left: 14, top: 14, color: 'var(--ink-3)' }}>
          <Icon name="search" size={18} />
        </span>
        <input
          className="input"
          style={{ paddingLeft: 42 }}
          placeholder="Search notes, voice, photos and files"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          aria-label="Search notes, voice, photos and files"
        />
      </div>

      <div className="chip-row">
        {FILTERS.map((option) => (
          <button
            key={option.value}
            type="button"
            className={`chip ${filter === option.value ? 'on' : ''}`}
            onClick={() => setFilter(option.value)}
          >
            {option.label}
            <span className="tiny" style={{ marginLeft: 6 }}>
              {counts[option.value]}
            </span>
          </button>
        ))}
      </div>

      {shown.length === 0 ? (
        <div className="card">
          <Empty
            icon="folder"
            title={query ? 'Nothing matches' : 'Nothing stored yet'}
            hint={
              query
                ? 'Try another word or switch the filter.'
                : 'Notes, voice notes, photos and documents all show up here in one list.'
            }
          />
        </div>
      ) : (
        <div className="list">
          {shown.map((entry) => (
            <button className="row" key={entry.key} onClick={() => open(entry)} type="button">
              <span className="tile">
                <Icon name={KIND_ICON[entry.kind]} size={17} />
              </span>
              <div className="row-main">
                <p className="row-title">{entry.title}</p>
                <p className="row-sub">{entry.sub}</p>
              </div>
              <span className="badge">{KIND_LABEL[entry.kind]}</span>
            </button>
          ))}
        </div>
      )}

      <Sheet
        open={Boolean(preview)}
        title={preview?.title ?? 'Preview'}
        onClose={() => setPreview(null)}
        footer={
          <button className="btn btn-soft btn-block" onClick={() => setPreview(null)}>
            Close
          </button>
        }
      >
        {loading ? <p className="tiny">Opening…</p> : null}
        {!loading && !url ? <p className="tiny">This file is no longer on this phone.</p> : null}
        {url && preview?.kind === 'media' ? (
          <img src={url} alt={preview.title} style={{ width: '100%', borderRadius: 14 }} />
        ) : null}
        {url && preview?.kind === 'voice' ? (
          <audio src={url} controls style={{ width: '100%' }} />
        ) : null}
        {url && preview?.kind === 'file' ? (
          <a className="btn btn-primary btn-block" href={url} target="_blank" rel="noreferrer">
            <Icon name="download" size={17} /> Open file
          </a>
        ) : null}
      </Sheet>
    </div>
  )
}

export default FileManager
