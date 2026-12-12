import { useState } from 'react'
import { Icon } from '../Icon'
import { Sheet } from '../ui'
import { askConfirm } from '../Confirm'
import { useStore } from '../../lib/store'
import { deleteFile, listFileIds } from '../../lib/db'

export interface Health {
  orphans: string[]
  missing: number
  duplicate: number
  empty: number
  oldTrash: number
  checkedAt: number
}

const EXPORT_KEYS = [
  'tasks',
  'notes',
  'events',
  'habits',
  'work',
  'khata',
  'expenses',
  'docs',
  'expiry',
  'rescue',
  'letters',
  'goals',
] as const

export function SpacesCard() {
  const { spaces, activeSpace, addSpace, switchSpace, deleteSpace, toast } = useStore()
  const [name, setName] = useState('')
  const [busy, setBusy] = useState(false)

  const create = () => {
    const clean = name.trim()
    if (!clean) {
      toast('Write a space name')
      return
    }
    setBusy(true)
    try {
      addSpace(clean)
      setName('')
      toast('Space created. Open it below when ready.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="card" style={{ display: 'grid', gap: 10 }}>
      <p className="section-title">Spaces on this device</p>
      <p className="tiny">
        Separate piles of data on this phone, for example one for you and one for the family.
        Switching reloads the app into that space. Main space is the original data; nothing is
        uploaded.
      </p>
      <div className="list">
        {spaces.map((space) => {
          const active = space.id === activeSpace
          return (
            <div className="row static" key={space.id || 'main'}>
              <span className="tile">
                <Icon name="folder" size={17} />
              </span>
              <div className="row-main">
                <p className="row-title">
                  {space.name}
                  {active ? ' · in use' : ''}
                </p>
                <p className="row-sub">
                  {space.id ? 'Separate data on this device' : 'Your original data'}
                </p>
              </div>
              {active ? null : (
                <>
                  <button
                    className="btn btn-soft btn-sm"
                    onClick={() => switchSpace(space.id)}
                    type="button"
                  >
                    Open
                  </button>
                  {space.id ? (
                    <button
                      className="icon-btn"
                      style={{ width: 34, height: 34, color: 'var(--danger)' }}
                      aria-label={`Delete space ${space.name}`}
                      onClick={async () => {
                        const ok = await askConfirm({
                          title: `Delete “${space.name}”?`,
                          body: 'All data in this space is removed from this device. This cannot be undone.',
                          confirmLabel: 'Delete space',
                          danger: true,
                        })
                        if (ok) {
                          deleteSpace(space.id)
                          toast('Space deleted')
                        }
                      }}
                      type="button"
                    >
                      <Icon name="trash" size={16} />
                    </button>
                  ) : null}
                </>
              )}
            </div>
          )
        })}
      </div>
      <div className="form-grid two">
        <div className="field">
          <label htmlFor="space-name">New space name</label>
          <input
            id="space-name"
            className="input"
            placeholder="e.g. Family"
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
        </div>
        <button className="btn btn-accent btn-sm" onClick={create} disabled={busy} type="button">
          <Icon name="plus" size={16} /> Add space
        </button>
      </div>
    </div>
  )
}

export function ToolsCard() {
  const { state, toast } = useStore()
  const [exportKey, setExportKey] = useState<string>('tasks')
  const [busy, setBusy] = useState('')
  const [health, setHealth] = useState<Health | null>(null)
  const [healthOpen, setHealthOpen] = useState(false)

  const exportCollection = (key: string) => {
    const items = (state as unknown as Record<string, unknown>)[key]
    const blob = new Blob(
      [JSON.stringify({ collection: key, exportedAt: new Date().toISOString(), items }, null, 2)],
      { type: 'application/json' },
    )
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `cbl-${key}-${new Date().toISOString().slice(0, 10)}.json`
    link.click()
    URL.revokeObjectURL(url)
    toast(`${key} exported as a file`)
  }

  const runHealthCheck = async () => {
    setBusy('health')
    try {
      const used = new Set<string>()
      for (const doc of state.docs) used.add(doc.fileId)
      for (const event of state.events) for (const item of event.attachments) used.add(item.fileId)
      for (const item of state.trash) if (item.fileId) used.add(item.fileId)
      const stored = new Set(await listFileIds())
      let duplicate = 0
      for (const key of EXPORT_KEYS) {
        const ids = (state[key] as { id: string }[]).map((item) => item.id)
        duplicate += ids.length - new Set(ids).size
      }
      setHealth({
        orphans: [...stored].filter((id) => !used.has(id)),
        missing: [...used].filter((id) => !stored.has(id)).length,
        duplicate,
        empty:
          state.tasks.filter((task) => !task.text.trim()).length +
          state.notes.filter((note) => !note.text.trim()).length,
        oldTrash: state.trash.filter((item) => Date.now() - item.deletedAt > 30 * 86400000).length,
        checkedAt: Date.now(),
      })
      setHealthOpen(true)
    } finally {
      setBusy('')
    }
  }

  const cleanOrphans = async () => {
    if (!health?.orphans.length) return
    const ok = await askConfirm({
      title: 'Remove unused files?',
      body: `${health.orphans.length} file(s) are not used by any document or event. They are copies with no owner, so removing them frees space.`,
      confirmLabel: 'Remove files',
      danger: true,
    })
    if (!ok) return
    for (const id of health.orphans) await deleteFile(id)
    toast(`${health.orphans.length} unused file(s) removed`)
    await runHealthCheck()
  }

  return (
    <>
      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">Tools</p>
        <p className="tiny">
          Export one list on its own, check the data for problems, or see the short tour again.
        </p>
        <div className="form-grid two">
          <div className="field">
            <label htmlFor="settings-export-key">Export one list</label>
            <select
              id="settings-export-key"
              className="select"
              value={exportKey}
              onChange={(event) => setExportKey(event.target.value)}
            >
              {EXPORT_KEYS.map((key) => (
                <option key={key} value={key}>
                  {key}
                </option>
              ))}
            </select>
          </div>
          <button className="btn btn-soft btn-sm" onClick={() => exportCollection(exportKey)}>
            <Icon name="download" size={16} /> Export list
          </button>
        </div>
        <div className="form-grid two">
          <button className="btn btn-soft btn-sm" onClick={() => void runHealthCheck()} disabled={busy === 'health'}>
            <Icon name="shield" size={16} /> {busy === 'health' ? 'Checking…' : 'Check the data'}
          </button>
          <button
            className="btn btn-soft btn-sm"
            onClick={() => window.dispatchEvent(new CustomEvent('cbl:tour'))}
          >
            <Icon name="goal" size={16} /> Show the tour
          </button>
        </div>
      </div>

      <HealthSheet
        health={health}
        open={healthOpen}
        onClose={() => setHealthOpen(false)}
        onClean={() => void cleanOrphans()}
      />
    </>
  )
}

function HealthSheet({
  health,
  open,
  onClose,
  onClean,
}: {
  health: Health | null
  open: boolean
  onClose: () => void
  onClean: () => void
}) {
  const rows: { icon: 'folder' | 'file' | 'sync' | 'note' | 'trash'; title: string; bad: boolean; text: string; ok: string }[] = health
    ? [
        {
          icon: 'folder',
          title: 'Unused files',
          bad: health.orphans.length > 0,
          text: `${health.orphans.length} file(s) have no document or event.`,
          ok: 'Every stored file belongs to an item.',
        },
        {
          icon: 'file',
          title: 'Missing files',
          bad: health.missing > 0,
          text: `${health.missing} item(s) point to a file that is not on this device.`,
          ok: 'Every item finds its file.',
        },
        {
          icon: 'sync',
          title: 'Repeated rows',
          bad: health.duplicate > 0,
          text: `${health.duplicate} row(s) share the same id.`,
          ok: 'No two rows share an id.',
        },
        {
          icon: 'note',
          title: 'Empty rows',
          bad: health.empty > 0,
          text: `${health.empty} task(s) or note(s) have no text.`,
          ok: 'Nothing is empty.',
        },
        {
          icon: 'trash',
          title: 'Old recycle bin items',
          bad: health.oldTrash > 0,
          text: `${health.oldTrash} item(s) are older than 30 days and can go.`,
          ok: 'The bin is clean.',
        },
      ]
    : []

  return (
    <Sheet
      open={open}
      title="Data check"
      onClose={onClose}
      footer={
        <button className="btn btn-primary btn-block" onClick={onClose}>
          Close
        </button>
      }
    >
      {health ? (
        <div style={{ display: 'grid', gap: 10 }}>
          <p className="tiny">Checked {new Date(health.checkedAt).toLocaleString()}</p>
          <div className="list">
            {rows.map((row) => (
              <div className="row static" key={row.title}>
                <span className={`tile ${row.bad ? 'amber' : 'lime'}`}>
                  <Icon name={row.icon} size={17} />
                </span>
                <div className="row-main">
                  <p className="row-title">{row.title}</p>
                  <p className="row-sub">{row.bad ? row.text : row.ok}</p>
                </div>
              </div>
            ))}
          </div>
          {health.orphans.length ? (
            <button className="btn btn-danger btn-block btn-sm" onClick={onClean}>
              <Icon name="trash" size={16} /> Remove {health.orphans.length} unused file(s)
            </button>
          ) : null}
        </div>
      ) : null}
    </Sheet>
  )
}
