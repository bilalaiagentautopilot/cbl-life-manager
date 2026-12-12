import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Icon, type IconName } from '../components/Icon'
import { Empty } from '../components/ui'
import { useStore } from '../lib/store'
import { visibleDocs } from '../lib/folderLock'
import { dayKey, relDay, timeLabel } from '../lib/dates'
import { formatMoney, searchMatch } from '../lib/util'
import type { Profile } from '../types'

const RECENT_KEY = 'cbl_recent_searches_v1'

interface Hit {
  id: string
  title: string
  sub: string
  icon: IconName
  to: string
}

interface Group {
  label: string
  hits: Hit[]
}

const PROFILE_LABELS: { key: keyof Profile; label: string }[] = [
  { key: 'name', label: 'Full Name' },
  { key: 'dob', label: 'Date of Birth' },
  { key: 'bloodGroup', label: 'Blood Group' },
  { key: 'phone', label: 'Mobile Number' },
  { key: 'email', label: 'Email' },
  { key: 'address', label: 'Address' },
  { key: 'profession', label: 'Profession' },
  { key: 'education', label: 'Education' },
  { key: 'allergies', label: 'Allergies' },
  { key: 'medicines', label: 'Ongoing Medicines' },
  { key: 'doctorName', label: 'Doctor Name' },
  { key: 'doctorPhone', label: 'Doctor Phone' },
  { key: 'emergencyName', label: 'Emergency Contact' },
  { key: 'emergencyPhone', label: 'Emergency Phone' },
]

function readRecent(): string[] {
  try {
    const raw = localStorage.getItem(RECENT_KEY)
    return raw ? (JSON.parse(raw) as string[]) : []
  } catch {
    return []
  }
}

export default function Search() {
  const { state, openedFolders } = useStore()
  const [query, setQuery] = useState('')
  const [recent, setRecent] = useState<string[]>(() => readRecent())

  useEffect(() => {
    try {
      localStorage.setItem(RECENT_KEY, JSON.stringify(recent.slice(0, 6)))
    } catch {
      // Ignore.
    }
  }, [recent])

  const remember = () => {
    const value = query.trim()
    if (value.length < 2) return
    setRecent((current) => [value, ...current.filter((item) => item !== value)].slice(0, 6))
  }

  const groups = useMemo<Group[]>(() => {
    const q = query.trim()
    if (q.length < 1) return []
    const list: Group[] = []
    const push = (label: string, hits: Hit[]) => {
      if (hits.length) list.push({ label, hits })
    }

    push(
      'TASKS',
      state.tasks
        .filter((task) => searchMatch(task.text, q) || searchMatch(task.category, q))
        .map((task) => ({
          id: `task-${task.id}`,
          title: task.text,
          sub: `${task.category || 'Task'} · ${task.done ? 'Done' : relDay(task.date)}`,
          icon: 'tasks',
          to: '/tasks',
        })),
    )

    push(
      'ROUTINES',
      state.work
        .filter((item) => searchMatch(item.text, q))
        .map((item) => ({
          id: `work-${item.id}`,
          title: item.text,
          sub: `${item.type[0].toUpperCase()}${item.type.slice(1)} routine`,
          icon: 'repeat',
          to: '/routines',
        })),
    )

    push(
      'EVENTS',
      state.events
        .filter((event) => searchMatch(event.title, q) || searchMatch(event.notes, q))
        .map((event) => ({
          id: `event-${event.id}`,
          title: event.title,
          sub: [relDay(event.date), timeLabel(event.time)].filter(Boolean).join(' · '),
          icon: 'calendar',
          to: '/events',
        })),
    )

    push(
      'NOTES',
      state.notes
        .filter((note) => searchMatch(note.text, q))
        .map((note) => ({
          id: `note-${note.id}`,
          title: note.text.slice(0, 70),
          sub: 'Note',
          icon: 'note',
          to: '/notes',
        })),
    )

    push(
      'DOCUMENTS',
      visibleDocs(state, openedFolders)
        .filter((doc) =>
          searchMatch(doc.name, q) ||
          searchMatch(doc.ocrText ?? '', q) ||
          searchMatch(doc.folderId, q),
        )
        .map((doc) => ({
          id: `doc-${doc.id}`,
          title: doc.name,
          sub: doc.ocrText ? 'Document · text read' : 'Document',
          icon: 'folder',
          to: '/documents',
        })),
    )

    push(
      'KHATA',
      state.khata
        .filter((entry) => searchMatch(entry.person, q) || searchMatch(entry.note, q))
        .map((entry) => ({
          id: `khata-${entry.id}`,
          title: entry.person,
          sub: `${entry.kind} · ${formatMoney(
            entry.amount,
            state.settings.currency,
            state.settings.currencyPosition,
          )}`,
          icon: 'wallet',
          to: '/khata',
        })),
    )

    push(
      'EXPENSES',
      state.expenses
        .filter((item) =>
          searchMatch(item.label, q) ||
          searchMatch(item.category, q) ||
          searchMatch(item.note, q),
        )
        .map((item) => ({
          id: `expense-${item.id}`,
          title: item.label,
          sub: `${item.category || 'Other'} · ${item.kind === 'in' ? '+' : '−'}${formatMoney(item.amount, state.settings.currency, state.settings.currencyPosition)}`,
          icon: 'wallet',
          to: '/expenses',
        })),
    )

    push(
      'HABITS',
      state.habits
        .filter((habit) => searchMatch(habit.name, q))
        .map((habit) => ({
          id: `habit-${habit.id}`,
          title: habit.name,
          sub: 'Habit',
          icon: 'tracker',
          to: '/tracker',
        })),
    )

    push(
      'LIFETIME GOALS',
      state.goals
        .filter((goal) => searchMatch(goal.text, q))
        .map((goal) => ({
          id: `goal-${goal.id}`,
          title: goal.text,
          sub: goal.done ? 'Done' : 'Goal',
          icon: 'target',
          to: '/self',
        })),
    )

    push(
      'CATEGORIES',
      state.categories
        .filter((name) => searchMatch(name, q))
        .map((name) => ({
          id: `category-${name}`,
          title: name,
          sub: `${state.tasks.filter((task) => task.category === name).length} tasks`,
          icon: 'tasks',
          to: '/tasks',
        })),
    )

    push(
      'EXPIRY',
      state.expiry
        .filter(
          (item) =>
            searchMatch(item.name, q) || searchMatch(item.note, q) || searchMatch(item.kind, q),
        )
        .map((item) => ({
          id: `expiry-${item.id}`,
          title: item.name,
          sub: `${item.kind || 'Expiry'} · ${relDay(item.date)}`,
          icon: 'clock',
          to: '/self',
        })),
    )

    push(
      'FAMILY & RESCUE',
      state.rescue
        .filter(
          (item) =>
            searchMatch(item.name, q) || searchMatch(item.detail, q) || searchMatch(item.phone, q),
        )
        .map((item) => ({
          id: `rescue-${item.id}`,
          title: item.name,
          sub: [item.kind, item.phone || item.detail].filter(Boolean).join(' · '),
          icon: 'profile',
          to: '/self',
        })),
    )

    push(
      'LETTERS',
      state.letters
        .filter((letter) => searchMatch(letter.body, q))
        .map((letter) => ({
          id: `letter-${letter.id}`,
          title: letter.body.slice(0, 70),
          sub: `Letter · opens ${relDay(dayKey(new Date(letter.openAt)))}`,
          icon: 'note',
          to: '/self',
        })),
    )

    push(
      'MY SELF',
      PROFILE_LABELS.filter(
        (field) => state.profile[field.key] && searchMatch(state.profile[field.key], q),
      ).map((field) => ({
        id: `profile-${field.key}`,
        title: state.profile[field.key],
        sub: field.label,
        icon: 'profile',
        to: '/self',
      })),
    )

    return list
  }, [query, state, openedFolders])

  const total = groups.reduce((sum, group) => sum + group.hits.length, 0)

  return (
    <div className="screen">
      <div style={{ position: 'relative' }}>
        <span style={{ position: 'absolute', left: 14, top: 14, color: 'var(--ink-3)' }}>
          <Icon name="search" size={18} />
        </span>
        <input
          className="input"
          style={{ paddingLeft: 42 }}
          placeholder="Search everything…"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === 'Enter') remember()
          }}
          autoFocus
          aria-label="Search everything"
        />
      </div>

      {query.trim().length === 0 ? (
        <>
          {recent.length ? (
            <div className="card" style={{ display: 'grid', gap: 8 }}>
              <div className="section-head" style={{ marginTop: 0 }}>
                <p className="section-title">Recent</p>
                <button className="section-link" onClick={() => setRecent([])}>
                  Clear
                </button>
              </div>
              <div className="chip-row">
                {recent.map((item) => (
                  <button key={item} className="chip" onClick={() => setQuery(item)}>
                    {item}
                  </button>
                ))}
              </div>
            </div>
          ) : null}
          <div className="card">
            <Empty
              icon="search"
              title="Find anything"
              hint="Search tasks, routines, events, notes, documents, khata, habits, goals, expiry items, family details, letters and your own details — all from here."
            />
          </div>
        </>
      ) : total === 0 ? (
        <div className="card">
          <Empty icon="search" title={`No results for “${query.trim()}”`} hint="Try another word." />
        </div>
      ) : (
        <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
          <b style={{ fontSize: 13 }}>
            {total} result{total === 1 ? '' : 's'}
          </b>
          <span className="tiny">
            {groups
              .map(
                (group) =>
                  `${group.label[0]}${group.label.slice(1).toLowerCase()} ${group.hits.length}`,
              )
              .join(' · ')}
          </span>
        </div>
      )}

      {total > 0
        ? groups.map((group) => (
          <section key={group.label}>
            <div className="section-head">
              <h2 className="accenthead">{group.label}</h2>
              <span className="tiny">{group.hits.length}</span>
            </div>
            <div className="list" style={{ marginTop: 8 }}>
              {group.hits.map((hit) => (
                <Link className="row" to={hit.to} key={hit.id} onClick={remember}>
                  <span className="tile">
                    <Icon name={hit.icon} size={17} />
                  </span>
                  <div className="row-main">
                    <p className="row-title">
                      <Highlight text={hit.title} query={query} />
                    </p>
                    <p className="row-sub">{hit.sub}</p>
                  </div>
                  <Icon name="chevron" size={16} />
                </Link>
              ))}
            </div>
          </section>
        ))
        : null}
    </div>
  )
}

/** Marks the part of the text the user typed. */
function Highlight({ text, query }: { text: string; query: string }) {
  const needle = query.trim()
  if (!needle) return <>{text}</>
  const lower = text.toLowerCase()
  const index = lower.indexOf(needle.toLowerCase())
  if (index < 0) return <>{text}</>
  return (
    <>
      {text.slice(0, index)}
      <mark className="hit">{text.slice(index, index + needle.length)}</mark>
      {text.slice(index + needle.length)}
    </>
  )
}
