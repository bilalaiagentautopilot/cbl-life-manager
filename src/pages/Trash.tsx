import { useState } from 'react'
import { Icon } from '../components/Icon'
import { Empty } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import { useStore } from '../lib/store'
import { deleteFile } from '../lib/db'
import { relativeTime } from '../lib/dates'
import { TRASH_DAYS, TRASH_LABEL, restoreItem, trashDaysLeft } from '../lib/trash'
import type { TrashItem } from '../types'

export default function Trash() {
  const { state, update, toast } = useStore()
  const [filter, setFilter] = useState<'all' | TrashItem['kind']>('all')

  const items = state.trash
    .slice()
    .sort((a, b) => b.deletedAt - a.deletedAt)
    .filter((item) => filter === 'all' || item.kind === filter)

  const restore = (item: TrashItem) => {
    update((draft) => {
      restoreItem(draft, item)
      draft.trash = draft.trash.filter((row) => row.id !== item.id)
    })
    toast(`${TRASH_LABEL[item.kind]} restored`, {
      label: 'Undo',
      run: () =>
        update((draft) => {
          const back =
            item.kind === 'task'
              ? draft.tasks.find((row) => row.id === (item.data as { id: string }).id)
              : item.kind === 'note'
                ? draft.notes.find((row) => row.id === (item.data as { id: string }).id)
                : item.kind === 'khata'
                  ? draft.khata.find((row) => row.id === (item.data as { id: string }).id)
                  : item.kind === 'expense'
                    ? draft.expenses.find((row) => row.id === (item.data as { id: string }).id)
                    : draft.docs.find((row) => row.id === (item.data as { id: string }).id)
          if (!back) return
          if (item.kind === 'task') draft.tasks = draft.tasks.filter((row) => row.id !== back.id)
          else if (item.kind === 'note') draft.notes = draft.notes.filter((row) => row.id !== back.id)
          else if (item.kind === 'khata')
            draft.khata = draft.khata.filter((row) => row.id !== back.id)
          else if (item.kind === 'expense')
            draft.expenses = draft.expenses.filter((row) => row.id !== back.id)
          else draft.docs = draft.docs.filter((row) => row.id !== back.id)
          draft.trash = [item, ...draft.trash]
        }),
    })
  }

  const destroy = async (item: TrashItem) => {
    const ok = await askConfirm({
      title: 'Delete for good?',
      body: 'This cannot be undone. The item leaves the recycle bin now.',
      confirmLabel: 'Delete for good',
      danger: true,
    })
    if (!ok) return
    if (item.fileId) await deleteFile(item.fileId)
    update((draft) => {
      draft.trash = draft.trash.filter((row) => row.id !== item.id)
    })
    toast('Deleted for good')
  }

  const emptyBin = async () => {
    const ok = await askConfirm({
      title: 'Empty the recycle bin?',
      body: `${state.trash.length} item${state.trash.length === 1 ? '' : 's'} will be deleted for good.`,
      confirmLabel: 'Empty bin',
      danger: true,
    })
    if (!ok) return
    for (const item of state.trash) {
      if (item.fileId) await deleteFile(item.fileId)
    }
    update((draft) => {
      draft.trash = []
    })
    toast('Recycle bin is empty')
  }

  const counts = {
    all: state.trash.length,
    task: state.trash.filter((item) => item.kind === 'task').length,
    note: state.trash.filter((item) => item.kind === 'note').length,
    khata: state.trash.filter((item) => item.kind === 'khata').length,
    expense: state.trash.filter((item) => item.kind === 'expense').length,
    doc: state.trash.filter((item) => item.kind === 'doc').length,
  }

  return (
    <div className="screen trash-page">
      <div className="card" style={{ display: 'grid', gap: 6 }}>
        <p className="section-title">Recycle bin</p>
        <p className="tiny">
          Deleted tasks, notes, khata entries, expenses and documents rest here for {TRASH_DAYS} days. After
          that they are removed on the next app start.
        </p>
        {state.trash.length ? (
          <button className="btn btn-danger btn-sm" style={{ justifySelf: 'start' }} onClick={emptyBin}>
            <Icon name="trash" size={16} /> Empty bin
          </button>
        ) : null}
      </div>

      <div className="chip-row">
        {(['all', 'task', 'note', 'khata', 'expense', 'doc'] as const).map((key) => (
          <button
            key={key}
            className={`chip ${filter === key ? 'on' : ''}`}
            onClick={() => setFilter(key)}
            type="button"
          >
            {key === 'all' ? 'All' : TRASH_LABEL[key]}
            <span className="tiny" style={{ marginLeft: 6 }}>
              {counts[key]}
            </span>
          </button>
        ))}
      </div>

      {items.length === 0 ? (
        <div className="card">
          <Empty
            icon="trash"
            title="The bin is empty"
            hint="When you delete a task, note, khata entry, expense or document, it waits here for 30 days."
          />
        </div>
      ) : (
        <div className="list">
          {items.map((item) => (
            <div className="row" key={item.id} style={{ alignItems: 'flex-start' }}>
              <span className="tile">
                <Icon
                  name={item.kind === 'note' ? 'note' : item.kind === 'doc' ? 'folder' : item.kind === 'khata' || item.kind === 'expense' ? 'wallet' : 'tasks'}
                  size={17}
                />
              </span>
              <div className="row-main">
                <p className="row-title" style={{ whiteSpace: 'normal' }}>
                  {item.label.length > 90 ? `${item.label.slice(0, 90)}…` : item.label}
                </p>
                <p className="row-sub">
                  <span>{TRASH_LABEL[item.kind]}</span>
                  <span>· deleted {relativeTime(item.deletedAt)}</span>
                  <span>· {trashDaysLeft(item)}d left</span>
                </p>
              </div>
              <div style={{ display: 'flex', gap: 4 }}>
                <button
                  className="icon-btn"
                  style={{ width: 34, height: 34, color: 'var(--teal)' }}
                  onClick={() => restore(item)}
                  aria-label={`Restore ${item.label}`}
                  title="Restore"
                >
                  <Icon name="upload" size={17} />
                </button>
                <button
                  className="icon-btn"
                  style={{ width: 34, height: 34, color: 'var(--danger)' }}
                  onClick={() => destroy(item)}
                  aria-label={`Delete ${item.label} for good`}
                  title="Delete for good"
                >
                  <Icon name="close" size={16} />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
