import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Check, Empty, Segmented, Sheet } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import Routines from './Routines'
import { useStore } from '../lib/store'
import {
  addDays,
  clockNow,
  daysBetween,
  nextRepeatDate,
  relDay,
  repeatLabel,
  timeLabel,
  todayKey,
} from '../lib/dates'
import { newId, remove, upsert } from '../lib/util'
import { pushTrash } from '../lib/trash'
import { usePageAction } from '../lib/pageAction'
import type { Repeat, Task } from '../types'

type Filter = 'all' | 'today' | 'upcoming' | 'done'
type ViewMode = 'tasks' | 'board' | 'routine'

/** Board columns. The key is also the drop target. */
const BUCKETS = [
  { key: 'late', label: 'Overdue' },
  { key: 'today', label: 'Today' },
  { key: 'week', label: 'Next 7 days' },
  { key: 'later', label: 'Later' },
  { key: 'done', label: 'Done' },
]

function bucketOf(task: Task, today: string): string {
  if (task.done) return 'done'
  if (!task.date) return 'later'
  if (task.date < today) return 'late'
  if (task.date === today) return 'today'
  if (task.date <= addDays(today, 7)) return 'week'
  return 'later'
}

const REMINDERS = [
  { value: -1, label: 'No reminder' },
  { value: 0, label: 'At the time' },
  { value: 10, label: '10 minutes before' },
  { value: 30, label: '30 minutes before' },
  { value: 60, label: '1 hour before' },
  { value: 1440, label: '1 day before' },
]

function blank(): Task {
  return {
    id: newId(),
    text: '',
    done: false,
    category: 'Personal',
    date: todayKey(),
    time: '',
    priority: '',
    repeat: '',
    reminderMinutes: -1,
    subtasks: [],
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

export default function Tasks() {
  const { state, update, toast } = useStore()
  const [filter, setFilter] = useState<Filter>('today')
  const [category, setCategory] = useState('All')
  const [editing, setEditing] = useState<Task | null>(null)
  const [mode, setMode] = useState<ViewMode>('tasks')
  const [selectMode, setSelectMode] = useState(false)
  const [selected, setSelected] = useState<Set<string>>(() => new Set())
  const [catOpen, setCatOpen] = useState(false)
  const [catEdit, setCatEdit] = useState<{ from: string; to: string } | null>(null)
  const [newCat, setNewCat] = useState('')
  const [shown, setShown] = useState(20)

  const today = todayKey()

  // The routine view has its own add button inside Routines.
  usePageAction(mode === 'routine' ? null : { label: 'New task', icon: 'plus', onClick: () => setEditing(blank()) })

  const filtered = useMemo(() => {
    const list = state.tasks.filter((task) => {
      if (category !== 'All' && task.category !== category) return false
      if (filter === 'done') return task.done
      if (task.done) return false
      if (filter === 'today') return !task.date || task.date <= today
      if (filter === 'upcoming') return Boolean(task.date) && task.date > today
      return true
    })
    return list.sort((a, b) => {
      const dateA = a.date || '9999-99-99'
      const dateB = b.date || '9999-99-99'
      if (dateA !== dateB) return dateA.localeCompare(dateB)
      return (a.time || '99:99').localeCompare(b.time || '99:99')
    })
  }, [state.tasks, filter, category, today])

  const groups = useMemo(() => {
    const output: { label: string; items: Task[] }[] = []
    for (const task of filtered) {
      let label = 'No date'
      if (task.done) label = 'Completed'
      else if (task.date && task.date < today) label = 'Overdue'
      else if (task.date) label = relDay(task.date)
      const group = output.find((entry) => entry.label === label)
      if (group) group.items.push(task)
      else output.push({ label, items: [task] })
    }
    return output
  }, [filtered, today])

  const toggle = (task: Task) => {
    const before = { done: task.done, date: task.date }
    update((draft) => {
      const target = draft.tasks.find((item) => item.id === task.id)
      if (!target) return
      if (target.done) {
        target.done = false
      } else if (target.repeat) {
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

  /** Board drop: change the date, so the card lands in that column. */
  const moveTask = (id: string, target: string) => {
    update((draft) => {
      const task = draft.tasks.find((item) => item.id === id)
      if (!task) return
      const dates: Record<string, string> = {
        today,
        tomorrow: addDays(today, 1),
        week: addDays(today, 7),
        later: addDays(today, 14),
        late: addDays(today, -1),
      }
      if (target === 'done') task.done = true
      else if (dates[target]) {
        task.date = dates[target]
        task.done = false
      }
      task.updatedAt = Date.now()
    })
    toast(`Moved to ${BUCKETS.find((bucket) => bucket.key === target)?.label ?? target}`)
  }

  const toggleSelect = (id: string) => {
    setSelected((list) => {
      const next = new Set(list)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  const bulkComplete = () => {
    const ids = [...selected]
    if (!ids.length) return
    update((draft) => {
      for (const id of ids) {
        const task = draft.tasks.find((item) => item.id === id)
        if (!task) continue
        task.done = true
        task.updatedAt = Date.now()
      }
    })
    setSelected(new Set())
    setSelectMode(false)
    toast(`${ids.length} task${ids.length === 1 ? '' : 's'} marked done`)
  }

  const bulkDelete = () => {
    const ids = [...selected]
    if (!ids.length) return
    const removed = state.tasks.filter((task) => ids.includes(task.id))
    update((draft) => {
      for (const task of removed) pushTrash(draft, 'task', task.text, task)
      draft.tasks = draft.tasks.filter((task) => !ids.includes(task.id))
    })
    setSelected(new Set())
    setSelectMode(false)
    toast(`${removed.length} moved to the recycle bin`, {
      label: 'Undo',
      run: () =>
        update((draft) => {
          for (const task of removed) draft.tasks = upsert(draft.tasks, task)
        }),
    })
  }

  const save = (task: Task) => {
    if (!task.text.trim()) return
    update((draft) => {
      draft.tasks = upsert(draft.tasks, { ...task, text: task.text.trim(), updatedAt: Date.now() })
    })
    setEditing(null)
    toast('Task saved')
  }

  const removeTask = (id: string) => {
    const task = state.tasks.find((item) => item.id === id)
    update((draft) => {
      if (task) pushTrash(draft, 'task', task.text, task)
      draft.tasks = remove(draft.tasks, id)
    })
    setEditing(null)
    toast(
      'Task deleted',
      task
        ? {
            label: 'Undo',
            run: () =>
              update((draft) => {
                draft.tasks = upsert(draft.tasks, task)
              }),
          }
        : undefined,
    )
  }

  const addCategory = () => {
    const name = newCat.trim()
    if (!name) {
      toast('Enter a category name')
      return
    }
    if (state.categories.some((entry) => entry.toLowerCase() === name.toLowerCase())) {
      toast('That category already exists')
      return
    }
    update((draft) => {
      draft.categories = [...draft.categories, name]
    })
    setNewCat('')
    toast('Category added')
  }

  const renameCategory = (from: string, to: string) => {
    const name = to.trim()
    if (!name || name === from) {
      setCatEdit(null)
      return
    }
    if (state.categories.some((entry) => entry.toLowerCase() === name.toLowerCase())) {
      toast('That category already exists')
      return
    }
    update((draft) => {
      draft.categories = draft.categories.map((entry) => (entry === from ? name : entry))
      draft.tasks = draft.tasks.map((task) =>
        task.category === from ? { ...task, category: name } : task,
      )
    })
    if (category === from) setCategory(name)
    setCatEdit(null)
    toast('Category renamed')
  }

  const moveCategory = (index: number, direction: -1 | 1) => {
    update((draft) => {
      const next = index + direction
      if (next < 0 || next >= draft.categories.length) return
      const [row] = draft.categories.splice(index, 1)
      draft.categories.splice(next, 0, row)
    })
  }

  const deleteCategory = async (name: string) => {
    if (state.categories.length <= 1) {
      toast('At least one category must stay')
      return
    }
    const fallback = state.categories.find((entry) => entry !== name) ?? 'Personal'
    const ok = await askConfirm({
      title: `Delete the “${name}” category?`,
      body: `Its tasks move to ${fallback}. No task is deleted.`,
      confirmLabel: 'Delete category',
      danger: true,
    })
    if (!ok) return
    update((draft) => {
      draft.categories = draft.categories.filter((entry) => entry !== name)
      draft.tasks = draft.tasks.map((task) =>
        task.category === name ? { ...task, category: fallback } : task,
      )
    })
    if (category === name) setCategory('All')
    toast('Category deleted')
  }

  // Long lists draw 20 rows at a time.
  const totalShown = groups.reduce((sum, group) => sum + group.items.length, 0)
  let budget = shown
  const shownGroups = groups.map((group) => {
    const items = group.items.slice(0, Math.max(0, budget))
    budget -= items.length
    return { label: group.label, items }
  })
  const hidden = totalShown - shownGroups.reduce((sum, group) => sum + group.items.length, 0)

  if (mode === 'routine') {
    return (
      <div className="screen tasks-page">
        <Segmented
          value={mode}
          onChange={setMode}
          options={[
            { value: 'tasks', label: 'Tasks' },
            { value: 'board', label: 'Board' },
            { value: 'routine', label: 'Routine' },
          ]}
        />
        <div className="section-head" style={{ marginTop: 0 }}>
          <h2 className="accenthead">ROUTINES</h2>
          <Link className="section-link" to="/routines/settings">
            Routine settings
          </Link>
        </div>
        <Routines embedded />
      </div>
    )
  }

  if (mode === 'board') {
    const columns = BUCKETS.map((bucket) => ({
      ...bucket,
      items: state.tasks
        .filter((task) => bucketOf(task, today) === bucket.key)
        .filter((task) => category === 'All' || task.category === category)
        .sort((a, b) => (a.time || '99:99').localeCompare(b.time || '99:99')),
    }))
    return (
      <div className="screen tasks-page">
        <Segmented
          value={mode}
          onChange={setMode}
          options={[
            { value: 'tasks', label: 'Tasks' },
            { value: 'board', label: 'Board' },
            { value: 'routine', label: 'Routine' },
          ]}
        />
        <p className="tiny">
          Drag a card to another column, or use the arrow on the card. Tap a card to edit it.
        </p>
        <div className="board">
          {columns.map((column) => (
            <section
              key={column.key}
              className="board-col"
              onDragOver={(event) => event.preventDefault()}
              onDrop={(event) => {
                const id = event.dataTransfer.getData('text/plain')
                if (id) moveTask(id, column.key)
              }}
            >
              <div className="section-head" style={{ marginTop: 0 }}>
                <h2 className="section-title">{column.label}</h2>
                <span className="tiny">{column.items.length}</span>
              </div>
              <div className="board-list">
                {column.items.map((task) => (
                  <article
                    className="board-card"
                    key={task.id}
                    draggable
                    onDragStart={(event) => event.dataTransfer.setData('text/plain', task.id)}
                  >
                    <button
                      className="row-main"
                      style={{ textAlign: 'left' }}
                      onClick={() => setEditing(task)}
                      type="button"
                    >
                      <p className={`row-title ${task.done ? 'done' : ''}`}>{task.text}</p>
                      <p className="row-sub">
                        {task.category || 'Personal'}
                        {task.date ? ` · ${relDay(task.date)}` : ''}
                        {task.time ? ` · ${timeLabel(task.time)}` : ''}
                      </p>
                      {task.subtasks?.length ? (
                        <p className="tiny">
                          {task.subtasks.filter((sub) => sub.done).length}/{task.subtasks.length}{' '}
                          steps
                        </p>
                      ) : null}
                    </button>
                    <div className="board-foot">
                      <button
                        className="icon-btn sm"
                        aria-label={`Complete ${task.text}`}
                        onClick={() => toggle(task)}
                        type="button"
                      >
                        <Icon name={task.done ? 'close' : 'check'} size={14} />
                      </button>
                      <button
                        className="icon-btn sm"
                        aria-label={`Move ${task.text} to the next column`}
                        onClick={() => {
                          const idx = BUCKETS.findIndex((bucket) => bucket.key === column.key)
                          const next = BUCKETS[Math.min(idx + 1, BUCKETS.length - 1)]
                          moveTask(task.id, next.key)
                        }}
                        type="button"
                      >
                        <Icon name="chevron-right" size={14} />
                      </button>
                    </div>
                  </article>
                ))}
                {column.items.length === 0 ? <p className="tiny">Nothing here.</p> : null}
              </div>
            </section>
          ))}
        </div>
        <button className="fab" onClick={() => setEditing(blank())} aria-label="Add task">
          <Icon name="plus" size={24} />
        </button>
        <TaskEditor
          key={editing?.id ?? 'none'}
          task={editing}
          categories={state.categories}
          onClose={() => setEditing(null)}
          onSave={save}
          onDelete={removeTask}
        />
      </div>
    )
  }

  return (
    <div className="screen tasks-page">
      <Segmented
        value={mode}
        onChange={setMode}
        options={[
          { value: 'tasks', label: 'Tasks' },
          { value: 'board', label: 'Board' },
          { value: 'routine', label: 'Routine' },
        ]}
      />
      <Segmented
        value={filter}
        onChange={setFilter}
        options={[
          { value: 'today', label: 'Today' },
          { value: 'upcoming', label: 'Upcoming' },
          { value: 'all', label: 'All' },
          { value: 'done', label: 'Done' },
        ]}
      />

      <div className="chip-row">
        {['All', ...state.categories].map((name) => (
          <button
            key={name}
            className={`chip ${category === name ? 'on' : ''}`}
            onClick={() => setCategory(name)}
            type="button"
          >
            {name}
          </button>
        ))}
        <button className="chip ghost" onClick={() => setEditing(blank())} type="button">
          <Icon name="plus" size={13} /> + Add task
        </button>
        <button
          className={`chip ${selectMode ? 'on' : ''}`}
          onClick={() => {
            setSelectMode(!selectMode)
            setSelected(new Set())
          }}
          type="button"
        >
          <Icon name="check" size={13} /> {selectMode ? 'Done' : 'Select'}
        </button>
        <button className="chip ghost" onClick={() => setCatOpen(true)} type="button">
          <Icon name="edit" size={13} /> Manage
        </button>
      </div>

      {groups.length === 0 ? (
        <div className="card">
          <Empty
            icon="tasks"
            title={filter === 'done' ? 'Nothing completed yet' : 'No tasks here'}
            hint={
              category === 'All'
                ? 'No tasks in this list yet. Tap + Add task to create one.'
                : `Nothing in ${category} for this view.`
            }
            action={
              <button className="btn btn-accent btn-sm" onClick={() => setEditing(blank())}>
                <Icon name="plus" size={16} /> Add task
              </button>
            }
          />
        </div>
      ) : (
        shownGroups.filter((group) => group.items.length > 0).map((group) => (
          <section key={group.label}>
            <div className="section-head">
              <h2 className="section-title">{group.label}</h2>
              <span className="tiny">{group.items.length}</span>
            </div>
            <div className="list" style={{ marginTop: 8 }}>
              {group.items.map((task) => (
                <div
                  className={`row ${selected.has(task.id) ? 'sel' : ''}`}
                  key={task.id}
                  onClick={() => (selectMode ? toggleSelect(task.id) : undefined)}
                >
                  <span className="tiny" style={{ width: 16, textAlign: 'center' }}>
                    {selectMode ? (selected.has(task.id) ? '✓' : '○') : group.items.indexOf(task) + 1}
                  </span>
                  <Check
                    on={task.done}
                    onClick={() => toggle(task)}
                    label={`Complete ${task.text}`}
                  />
                  <button
                    className="row-main"
                    onClick={() => (selectMode ? toggleSelect(task.id) : setEditing(task))}
                    style={{ textAlign: 'left' }}
                  >
                    <p className={`row-title ${task.done ? 'done' : ''}`}>{task.text}</p>
                    <div className="row-sub">
                      <span>{task.category || 'Personal'}</span>
                      {task.time ? <span>· {timeLabel(task.time)}</span> : null}
                      {task.repeat ? <span>· {repeatLabel(task.repeat)}</span> : null}
                      {task.subtasks?.length ? (
                        <span>
                          · {task.subtasks.filter((sub) => sub.done).length}/{task.subtasks.length}{' '}
                          steps
                        </span>
                      ) : null}
                      {task.reminderMinutes >= 0 ? (
                        <span>
                          · <Icon name="bell" size={11} />
                        </span>
                      ) : null}
                      {!task.done && task.date && task.date < today ? (
                        <span className="badge medium">
                          {daysBetween(task.date, today)}d late
                        </span>
                      ) : null}
                      {task.priority ? (
                        <span className={`badge ${task.priority}`}>
                          {task.priority[0].toUpperCase() + task.priority.slice(1)}
                        </span>
                      ) : null}
                    </div>
                  </button>
                  <Icon name="chevron" size={17} />
                </div>
              ))}
            </div>
          </section>
        ))
      )}

      {hidden > 0 ? (
        <button
          className="btn btn-soft btn-sm"
          onClick={() => setShown((count) => count + 20)}
          type="button"
        >
          Show 20 more ({hidden} left)
        </button>
      ) : null}

      {groups.length ? (
        <p className="tiny">Numbers are automatic — delete a task and the list renumbers.</p>
      ) : null}

      <Link className="bannerrow" to="/self">
        <Icon name="goal" size={16} />
        <span style={{ flex: 1, display: 'grid', gap: 2 }}>
          <b style={{ fontSize: 12.5 }}>Lifetime Goals</b>
          <span>One-time life goals</span>
        </span>
        <span>›</span>
      </Link>

      {selectMode ? (
        <div className="bulkbar" role="status">
          <span style={{ flex: 1, fontSize: 13, fontWeight: 600 }}>
            {selected.size} selected
          </span>
          <button className="btn btn-soft btn-sm" onClick={bulkComplete} disabled={!selected.size}>
            Complete
          </button>
          <button className="btn btn-danger btn-sm" onClick={bulkDelete} disabled={!selected.size}>
            Delete
          </button>
        </div>
      ) : null}

      <button className="fab" onClick={() => setEditing(blank())} aria-label="Add task">
        <Icon name="plus" size={24} />
      </button>

      <TaskEditor
        key={editing?.id ?? 'none'}
        task={editing}
        categories={state.categories}
        onClose={() => setEditing(null)}
        onSave={save}
        onDelete={removeTask}
      />

      <Sheet
        open={catOpen}
        title="Categories"
        onClose={() => setCatOpen(false)}
        footer={
          <button className="btn btn-primary btn-block" onClick={() => setCatOpen(false)}>
            Done
          </button>
        }
      >
        <div className="list">
          {state.categories.map((name, index) => {
            const count = state.tasks.filter((task) => task.category === name).length
            return (
              <div className="row" key={name}>
                {catEdit?.from === name ? (
                  <>
                    <input
                      className="input"
                      value={catEdit.to}
                      onChange={(event) => setCatEdit({ from: name, to: event.target.value })}
                      onKeyDown={(event) => {
                        if (event.key === 'Enter') renameCategory(name, catEdit.to)
                      }}
                      autoFocus
                    />
                    <button className="btn btn-accent btn-sm" onClick={() => renameCategory(name, catEdit.to)}>
                      Save
                    </button>
                  </>
                ) : (
                  <>
                    <div className="row-main">
                      <p className="row-title">{name}</p>
                      <p className="row-sub">
                        {count} {count === 1 ? 'task' : 'tasks'}
                      </p>
                    </div>
                    <button
                      className="icon-btn"
                      style={{ width: 30, height: 30 }}
                      aria-label="Move up"
                      onClick={() => moveCategory(index, -1)}
                    >
                      <Icon name="chevron" size={14} />
                    </button>
                    <button
                      className="icon-btn"
                      style={{ width: 30, height: 30 }}
                      aria-label="Rename"
                      onClick={() => setCatEdit({ from: name, to: name })}
                    >
                      <Icon name="edit" size={14} />
                    </button>
                    <button
                      className="icon-btn"
                      style={{ width: 30, height: 30, color: 'var(--danger)' }}
                      aria-label="Delete category"
                      onClick={() => deleteCategory(name)}
                    >
                      <Icon name="close" size={14} />
                    </button>
                  </>
                )}
              </div>
            )
          })}
        </div>
        <div style={{ display: 'flex', gap: 8, marginTop: 12 }}>
          <input
            className="input"
            placeholder="Category name"
            value={newCat}
            onChange={(event) => setNewCat(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') addCategory()
            }}
          />
          <button className="btn btn-accent" onClick={addCategory} aria-label="Add category">
            <Icon name="plus" size={18} />
          </button>
        </div>
        <p className="tiny">Rename or delete a category and its tasks follow it.</p>
      </Sheet>
    </div>
  )
}

function TaskEditor({
  task,
  categories,
  onClose,
  onSave,
  onDelete,
}: {
  task: Task | null
  categories: string[]
  onClose: () => void
  onSave: (task: Task) => void
  onDelete: (id: string) => void
}) {
  const [draft, setDraft] = useState<Task | null>(task)
  const [stepText, setStepText] = useState('')
  if (!task || !draft) return null

  const set = (patch: Partial<Task>) => setDraft({ ...draft, ...patch })
  const existing = Boolean(task.text)
  const steps = draft.subtasks ?? []

  const addStep = () => {
    const text = stepText.trim()
    if (!text) return
    set({ subtasks: [...steps, { id: newId(), text, done: false }] })
    setStepText('')
  }

  return (
    <Sheet
      open
      title={existing ? 'Edit task' : 'New task'}
      onClose={onClose}
      footer={
        <>
          {existing ? (
            <button
              className="btn btn-danger btn-sm"
              onClick={() => onDelete(draft.id)}
              aria-label="Delete task"
            >
              <Icon name="trash" size={17} />
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
            {existing ? 'Save changes' : 'Add task'}
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="task-text">Task</label>
        <textarea
          id="task-text"
          className="textarea"
          placeholder="What needs to be done?"
          value={draft.text}
          onChange={(event) => set({ text: event.target.value })}
          autoFocus
        />
      </div>

      <div className="form-grid two">
        <div className="field">
          <label htmlFor="task-category">Category</label>
          <select
            id="task-category"
            className="select"
            value={draft.category}
            onChange={(event) => set({ category: event.target.value })}
          >
            {categories.map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="task-priority">Priority</label>
          <select
            id="task-priority"
            className="select"
            value={draft.priority}
            onChange={(event) => set({ priority: event.target.value as Task['priority'] })}
          >
            <option value="">None</option>
            <option value="high">High</option>
            <option value="medium">Medium</option>
            <option value="low">Low</option>
          </select>
        </div>
      </div>

      <div className="form-grid two">
        <div className="field">
          <label htmlFor="task-date">Date</label>
          <input
            id="task-date"
            type="date"
            className="input"
            value={draft.date}
            onChange={(event) => set({ date: event.target.value })}
          />
        </div>
        <div className="field">
          <label htmlFor="task-time">Time</label>
          <div style={{ display: 'flex', gap: 6 }}>
            <input
              id="task-time"
              type="time"
              className="input"
              value={draft.time}
              onChange={(event) => set({ time: event.target.value })}
            />
            <button
              type="button"
              className="btn btn-soft btn-sm"
              onClick={() => set({ time: clockNow() })}
              aria-label="Use current time"
            >
              <Icon name="clock" size={16} />
            </button>
          </div>
        </div>
      </div>

      <div className="form-grid two">
        <div className="field">
          <label htmlFor="task-repeat">Repeat</label>
          <select
            id="task-repeat"
            className="select"
            value={draft.repeat}
            onChange={(event) => set({ repeat: event.target.value as Repeat })}
          >
            <option value="">None</option>
            <option value="daily">Daily</option>
            <option value="weekly">Weekly</option>
            <option value="monthly">Monthly</option>
            <option value="yearly">Yearly</option>
          </select>
        </div>
        <div className="field">
          <label htmlFor="task-reminder">Reminder</label>
          <select
            id="task-reminder"
            className="select"
            value={draft.reminderMinutes}
            onChange={(event) => set({ reminderMinutes: Number(event.target.value) })}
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
        <span className="field-label">STEPS</span>
        {steps.length === 0 ? (
          <p className="tiny">No steps yet. Break a big task into small parts if it helps.</p>
        ) : (
          <div className="list" style={{ marginTop: 6 }}>
            {steps.map((sub) => (
              <div className="row" key={sub.id} style={{ boxShadow: 'none' }}>
                <Check
                  on={sub.done}
                  onClick={() =>
                    set({
                      subtasks: steps.map((item) =>
                        item.id === sub.id ? { ...item, done: !item.done } : item,
                      ),
                    })
                  }
                  label={`Step: ${sub.text}`}
                />
                <p
                  className={`row-main ${sub.done ? 'done' : ''}`}
                  style={{ fontSize: 13.5 }}
                >
                  {sub.text}
                </p>
                <button
                  className="icon-btn"
                  style={{ width: 30, height: 30, color: 'var(--danger)' }}
                  aria-label="Remove step"
                  type="button"
                  onClick={() => set({ subtasks: steps.filter((item) => item.id !== sub.id) })}
                >
                  <Icon name="close" size={14} />
                </button>
              </div>
            ))}
          </div>
        )}
        <div style={{ display: 'flex', gap: 8, marginTop: 8 }}>
          <input
            className="input"
            placeholder="Add a step"
            value={stepText}
            onChange={(event) => setStepText(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') {
                event.preventDefault()
                addStep()
              }
            }}
          />
          <button className="btn btn-accent" type="button" onClick={addStep} aria-label="Add step">
            <Icon name="plus" size={18} />
          </button>
        </div>
      </div>

      <p className="tiny">
        Reminders ring while the app is open. A repeating task moves to its next date when ticked.
      </p>
    </Sheet>
  )
}
