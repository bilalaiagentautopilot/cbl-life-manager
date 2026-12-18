import { useEffect, useMemo, useRef, useState } from 'react'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import { useStore } from '../lib/store'
import { getFile, putFile, requestPersistence, storageInfo } from '../lib/db'
import { lockedFolderIds, visibleDocs, visibleFolderCount } from '../lib/folderLock'
import { formatBytes, newId, searchMatch } from '../lib/util'
import { pushTrash } from '../lib/trash'
import { downloadFolderZip, ocrImage, ocrReady } from '../lib/files'
import { hashSecret } from '../lib/vault'
import type { DocItem, Folder } from '../types'

type Filter = 'all' | 'fav' | 'pdf' | 'image' | 'voice' | 'text'
type Sort = 'newest' | 'oldest' | 'name' | 'size'

const SORTS: { value: Sort; label: string }[] = [
  { value: 'newest', label: 'Newest first' },
  { value: 'oldest', label: 'Oldest first' },
  { value: 'name', label: 'Name A–Z' },
  { value: 'size', label: 'Largest first' },
]

function compareDocs(a: DocItem, b: DocItem, sort: Sort): number {
  if (a.starred !== b.starred) return a.starred ? -1 : 1
  if (sort === 'oldest') return a.createdAt - b.createdAt
  if (sort === 'name') return a.name.localeCompare(b.name)
  if (sort === 'size') return b.size - a.size
  return b.createdAt - a.createdAt
}

export default function Documents() {
  const { state, update, toast, openedFolders, setFolderOpened } = useStore()
  const [folder, setFolder] = useState('all')
  const [filter, setFilter] = useState<Filter>('all')
  const [sort, setSort] = useState<Sort>('newest')
  const [query, setQuery] = useState('')
  const [preview, setPreview] = useState<DocItem | null>(null)
  const [newFolder, setNewFolder] = useState<string | null>(null)
  const [foldersOpen, setFoldersOpen] = useState(false)
  const [folderEdit, setFolderEdit] = useState<{ id: string; name: string } | null>(null)
  const [rename, setRename] = useState('')
  const [moveTo, setMoveTo] = useState<DocItem | null>(null)
  const [shown, setShown] = useState(20)
  const [unlockId, setUnlockId] = useState<string | null>(null)
  const [unlockPin, setUnlockPin] = useState('')
  const [pinSetting, setPinSetting] = useState(false)
  const locked = useMemo(() => lockedFolderIds(state, openedFolders), [state, openedFolders])
  const [zipBusy, setZipBusy] = useState(false)
  const [usage, setUsage] = useState({ usage: 0, quota: 0, persisted: false })
  const input = useRef<HTMLInputElement>(null)

  useEffect(() => {
    void storageInfo().then(setUsage)
  }, [state.docs.length])

  const activeFolder = folder === 'all' ? null : (state.folders.find((e) => e.id === folder) ?? null)
  const folderLocked = Boolean(activeFolder?.pinHash)

  const docs = visibleDocs(state, openedFolders)
    .filter((doc) => (folder === 'all' ? true : doc.folderId === folder))
    .filter((doc) => {
      if (filter === 'fav') return doc.starred
      if (filter === 'pdf') return doc.mime.includes('pdf')
      if (filter === 'image') return doc.mime.startsWith('image/')
      if (filter === 'voice') return doc.mime.startsWith('audio/')
      if (filter === 'text') return Boolean(doc.ocrText)
      return true
    })
    .filter(
      (doc) =>
        !query ||
        searchMatch(doc.name, query) ||
        searchMatch(doc.ocrText ?? '', query),
    )
    .sort((a, b) => compareDocs(a, b, sort))

  // Locked folders show no number anywhere. Only visible files are counted.
  const countIn = (id: string) => visibleFolderCount(state, openedFolders, id)
  const hasLockedFolder = locked.size > 0

  const handleFiles = async (files: FileList | null) => {
    if (!files?.length) return
    for (const file of Array.from(files)) {
      const fileId = newId()
      await putFile(fileId, file, file.name, file.type)
      update((draft) => {
        draft.docs = [
          {
            id: newId(),
            name: file.name,
            mime: file.type || 'application/octet-stream',
            size: file.size,
            folderId: folder === 'all' ? '' : folder,
            fileId,
            starred: false,
            createdAt: Date.now(),
            updatedAt: Date.now(),
          },
          ...draft.docs,
        ]
      })
    }
    toast(`${files.length} file${files.length === 1 ? '' : 's'} added`)
    if (input.current) input.current.value = ''
  }

  const addFolder = () => {
    const name = newFolder?.trim()
    if (!name) {
      toast('Enter a name')
      return
    }
    if (state.folders.some((entry) => entry.name.toLowerCase() === name.toLowerCase())) {
      toast('That folder already exists')
      return
    }
    update((draft) => {
      draft.folders = [...draft.folders, { id: newId(), name, createdAt: Date.now() } as Folder]
    })
    setNewFolder(null)
    toast('Folder created')
  }

  const setFolderPin = async (id: string) => {
    const entry = state.folders.find((item) => item.id === id)
    if (!entry) return
    if (entry.pinHash) {
      const ok = await askConfirm({
        title: `Unlock “${entry.name}”?`,
        body: 'The folder PIN is removed. Anyone with this phone can open the folder.',
        confirmLabel: 'Remove PIN',
        danger: true,
      })
      if (!ok) return
      update((draft) => {
        draft.folders = draft.folders.map((row) =>
          row.id === id ? { ...row, pinHash: undefined, pinSalt: undefined } : row,
        )
      })
      setFolderOpened(id, false)
      toast('Folder unlocked')
      return
    }
    const ok = await askConfirm({
      title: `Lock “${entry.name}” with a PIN?`,
      body: 'You will type a PIN next. Files stay hidden until the PIN is entered. Forgetting the PIN means the files stay locked.',
      confirmLabel: 'Continue',
    })
    if (!ok) return
    setPinSetting(true)
    setUnlockId(id)
    setUnlockPin('')
    toast('Type the new PIN, then Save PIN below')
  }

  const unlockFolder = async (targetId?: string) => {
    const id = targetId ?? unlockId
    if (!id) return
    const entry = state.folders.find((item) => item.id === id)
    if (!entry) return
    const pin = unlockPin.trim()
    if (pin.length < 4) {
      toast('PIN must be at least 4 characters')
      return
    }
    if (entry.pinHash) {
      const hash = await hashSecret(pin, entry.pinSalt ?? '')
      if (hash !== entry.pinHash) {
        toast('Wrong PIN')
        return
      }
      setFolderOpened(id, true)
      setFolder(id)
      setUnlockId(null)
      setUnlockPin('')
      setPinSetting(false)
      toast('Folder opened')
      return
    }
    const salt = newId()
    const hash = await hashSecret(pin, salt)
    update((draft) => {
      draft.folders = draft.folders.map((row) =>
        row.id === id ? { ...row, pinSalt: salt, pinHash: hash } : row,
      )
    })
    setFolderOpened(id, true)
    setFolder(id)
    setUnlockId(null)
    setUnlockPin('')
    setPinSetting(false)
    toast('Folder locked with a PIN')
  }

  const zipFolder = async () => {
    if (folder === 'all') {
      toast('Open a folder first, then download it as ZIP')
      return
    }
    const entry = state.folders.find((item) => item.id === folder)
    setZipBusy(true)
    const count = await downloadFolderZip(
      visibleDocs(state, openedFolders).filter((doc) => doc.folderId === folder),
      entry?.name ?? 'folder',
    )
    setZipBusy(false)
    toast(count ? `ZIP with ${count} file${count === 1 ? '' : 's'} downloaded` : 'No files to download')
  }

  const runOcr = async (doc: DocItem) => {
    if (!ocrReady()) {
      toast('Add VITE_OCR_KEY in .env to read photos')
      return
    }
    const blob = await getFile(doc.fileId)
    if (!blob) {
      toast('Photo not found on this device')
      return
    }
    toast('Reading the photo…')
    const outcome = await ocrImage(blob)
    if (outcome.error) {
      toast(outcome.error)
      return
    }
    update((draft) => {
      const row = draft.docs.find((item) => item.id === doc.id)
      if (row) {
        row.ocrText = outcome.text
        row.updatedAt = Date.now()
      }
    })
    setPreview((current) => (current && current.id === doc.id ? { ...current, ocrText: outcome.text } : current))
    toast('Text saved with the file')
  }

  const renameFolder = (id: string, name: string) => {
    const value = name.trim()
    if (!value) return
    update((draft) => {
      draft.folders = draft.folders.map((entry) => (entry.id === id ? { ...entry, name: value } : entry))
    })
    setFolderEdit(null)
    toast('Folder renamed')
  }

  const removeFolder = async (entry: Folder) => {
    const files = state.docs.filter((doc) => doc.folderId === entry.id)
    const ok = await askConfirm({
      title: `Delete the “${entry.name}” folder?`,
      body:
        files.length === 1
          ? 'The folder and its 1 file are deleted from this device.'
          : `The folder and its ${files.length} files are deleted from this device.`,
      confirmLabel: 'Delete folder',
      danger: true,
    })
    if (!ok) return
    update((draft) => {
      // The files stay on disk for 30 days so a restore brings them back.
      for (const doc of files) pushTrash(draft, 'doc', doc.name, doc, doc.fileId)
      draft.folders = draft.folders.filter((item) => item.id !== entry.id)
      draft.docs = draft.docs.filter((doc) => doc.folderId !== entry.id)
    })
    if (folder === entry.id) setFolder('all')
    toast('Deleted')
  }

  const removeDoc = async (doc: DocItem) => {
    update((draft) => {
      pushTrash(draft, 'doc', doc.name, doc, doc.fileId)
      draft.docs = draft.docs.filter((item) => item.id !== doc.id)
    })
    setPreview(null)
    toast('Moved to the recycle bin', {
      label: 'Undo',
      run: () =>
        update((draft) => {
          draft.docs = [doc, ...draft.docs]
          draft.trash = draft.trash.filter((row) => row.fileId !== doc.fileId)
        }),
    })
  }

  const lockedEntry = unlockId ? (state.folders.find((e) => e.id === unlockId) ?? null) : null

  const toggleStar = (doc: DocItem) => {
    update((draft) => {
      const target = draft.docs.find((item) => item.id === doc.id)
      if (target) {
        target.starred = !target.starred
        target.updatedAt = Date.now()
      }
    })
    setPreview((current) => (current ? { ...current, starred: !current.starred } : current))
  }

  const renameDoc = () => {
    if (!preview || !rename.trim()) return
    const target = preview
    update((draft) => {
      const row = draft.docs.find((item) => item.id === target.id)
      if (row) {
        row.name = rename.trim()
        row.updatedAt = Date.now()
      }
    })
    setPreview({ ...preview, name: rename.trim() })
    setRename('')
    toast('Renamed')
  }

  const moveDoc = (doc: DocItem, folderId: string) => {
    update((draft) => {
      const row = draft.docs.find((item) => item.id === doc.id)
      if (row) {
        row.folderId = folderId
        row.updatedAt = Date.now()
      }
    })
    setMoveTo(null)
    setPreview(null)
    toast(folderId ? 'Moved' : 'Unfiled')
  }

  return (
    <div className="screen docs-page">
      <div style={{ display: 'flex', gap: 8 }}>
        <div style={{ position: 'relative', flex: 1 }}>
          <span style={{ position: 'absolute', left: 14, top: 14, color: 'var(--ink-3)' }}>
            <Icon name="search" size={18} />
          </span>
          <input
            className="input"
            style={{ paddingLeft: 42 }}
            placeholder="Search files and folders…"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            aria-label="Search files"
          />
        </div>
        <button className="btn btn-soft" onClick={() => input.current?.click()} aria-label="Add file">
          <Icon name="upload" size={17} /> + Add file
        </button>
      </div>

      <div className="chip-row">
        <button className={`chip ${folder === 'all' ? 'on' : ''}`} onClick={() => setFolder('all')}>
          All folders
        </button>
        {state.folders.map((entry) => (
          <button
            key={entry.id}
            className={`chip ${folder === entry.id ? 'on' : ''}`}
            onClick={() => {
              if (entry.pinHash && !openedFolders[entry.id]) {
                setUnlockId(entry.id)
                setUnlockPin('')
              } else {
                setFolder(entry.id)
              }
            }}
          >
            {entry.name}{locked.has(entry.id) ? '' : ` · ${countIn(entry.id)}`}
            {entry.pinHash ? ' 🔒' : ''}
          </button>
        ))}
        <button className="chip ghost" onClick={() => setNewFolder('')}>
          <Icon name="plus" size={13} /> Folder
        </button>
        <button className="chip ghost" onClick={() => setFoldersOpen(true)}>
          <Icon name="edit" size={13} /> Manage
        </button>
      </div>

      <div className="chip-row">
        {(
          [
            { value: 'all', label: 'All files' },
            { value: 'fav', label: 'Favourites' },
            { value: 'pdf', label: 'PDFs' },
            { value: 'image', label: 'Images' },
            { value: 'voice', label: 'Voice' },
            { value: 'text', label: 'Text read' },
          ] as { value: Filter; label: string }[]
        ).map((option) => (
          <button
            key={option.value}
            className={`chip ${filter === option.value ? 'on' : ''}`}
            onClick={() => setFilter(option.value)}
          >
            {option.label}
          </button>
        ))}
      </div>

      <div className="chip-row" style={{ alignItems: 'center' }}>
        <label className="tiny" htmlFor="doc-sort">Sort</label>
        <select
          id="doc-sort"
          className="select"
          style={{ width: 'auto' }}
          value={sort}
          onChange={(event) => setSort(event.target.value as Sort)}
        >
          {SORTS.map((option) => (
            <option key={option.value} value={option.value}>{option.label}</option>
          ))}
        </select>
        {folder !== 'all' ? (
          <button className="btn btn-soft btn-sm" onClick={() => void zipFolder()} disabled={zipBusy} type="button">
            <Icon name="download" size={15} /> {zipBusy ? 'Preparing…' : 'Download ZIP'}
          </button>
        ) : null}
        {folderLocked ? (
          <span className="tiny" style={{ color: 'var(--warning, var(--ink-3))' }}>Locked — PIN needed once a session</span>
        ) : null}
      </div>

      {folder === 'all' && hasLockedFolder ? (
        <p className="tiny">Files in locked folders are hidden. Open a locked folder with its PIN to see them.</p>
      ) : null}

      <input
        ref={input}
        type="file"
        multiple
        hidden
        onChange={(event) => void handleFiles(event.target.files)}
      />

      {docs.length === 0 ? (
        <div className="card">
          <Empty
            icon="folder"
            title={
              query
                ? `No file or folder matches “${query}”.`
                : filter !== 'all'
                  ? 'Nothing matches here.'
                  : folder !== 'all'
                    ? 'This folder is empty.'
                    : 'No documents yet.'
            }
            hint={
              folder === 'all'
                ? 'Tap + Add file to bring one in. Files stay on this device — nothing is uploaded.'
                : 'Add a file to this folder, or move an existing one in.'
            }
            action={
              <button className="btn btn-accent btn-sm" onClick={() => input.current?.click()}>
                <Icon name="upload" size={16} /> Add file
              </button>
            }
          />
        </div>
      ) : (
        <div className="doc-grid">
          {docs.slice(0, shown).map((doc) => {
            const inFolder = state.folders.find((entry) => entry.id === doc.folderId)
            return (
              <button
                className="doc-card"
                key={doc.id}
                onClick={() => {
                  setPreview(doc)
                  setRename(doc.name)
                }}
              >
                <div className="doc-thumb">
                  {doc.mime.startsWith('image/') ? (
                    <Thumb fileId={doc.fileId} alt={doc.name} />
                  ) : (
                    <Icon name="file" size={24} />
                  )}
                </div>
                <div>
                  <p className="row-title" style={{ fontSize: 12.5 }}>
                    {doc.name}
                  </p>
                  <p className="tiny">
                    {formatBytes(doc.size)}
                    {inFolder ? ` · in ${inFolder.name}` : ''}
                  </p>
                </div>
                {doc.starred ? (
                  <span style={{ color: 'var(--teal)' }}>
                    <Icon name="star" size={13} fill />
                  </span>
                ) : null}
              </button>
            )
          })}
          {docs.length > shown ? (
            <button
              className="btn btn-soft btn-sm"
              style={{ gridColumn: '1 / -1' }}
              onClick={() => setShown((count) => count + 20)}
              type="button"
            >
              Show 20 more ({docs.length - shown} left)
            </button>
          ) : null}
        </div>
      )}

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
          <span className="section-title">On this device</span>
          <span className="tiny">
            {formatBytes(usage.usage)}
            {usage.quota ? ` of ${formatBytes(usage.quota)}` : ''}
          </span>
        </div>
        <div className="progress">
          <span
            style={{
              width: `${usage.quota ? Math.min(100, (usage.usage / usage.quota) * 100) : 2}%`,
            }}
          />
        </div>
        <div className="switch-row" style={{ paddingBottom: 0 }}>
          <div>
            <p style={{ fontSize: 13, fontWeight: 600 }}>Keep storage permanent</p>
            <p className="tiny">Stops the browser clearing files when space is low.</p>
          </div>
          <button
            className={`btn btn-sm ${usage.persisted ? 'btn-soft' : 'btn-accent'}`}
            onClick={async () => {
              const granted = await requestPersistence()
              setUsage(await storageInfo())
              toast(granted ? 'Storage is now persistent' : 'The browser kept the default setting')
            }}
          >
            {usage.persisted ? 'On' : 'Enable'}
          </button>
        </div>
      </div>

      <Sheet open={newFolder !== null} title="New folder" onClose={() => setNewFolder(null)} footer={
        <button className="btn btn-primary btn-block" onClick={addFolder}>
          Create folder
        </button>
      }>
        <div className="field">
          <label htmlFor="folder-name">Folder name</label>
          <input
            id="folder-name"
            className="input"
            placeholder="e.g. ID cards"
            value={newFolder ?? ''}
            onChange={(event) => setNewFolder(event.target.value)}
            autoFocus
          />
        </div>
      </Sheet>

      <Sheet
        open={foldersOpen}
        title="Folders"
        onClose={() => setFoldersOpen(false)}
        footer={
          <button className="btn btn-primary btn-block" onClick={() => setFoldersOpen(false)}>
            Done
          </button>
        }
      >
        <div className="list">
          {state.folders.map((entry) => (
            <div className="row" key={entry.id}>
              {folderEdit?.id === entry.id ? (
                <>
                  <input
                    className="input"
                    value={folderEdit.name}
                    onChange={(event) => setFolderEdit({ id: entry.id, name: event.target.value })}
                    onKeyDown={(event) => {
                      if (event.key === 'Enter') renameFolder(entry.id, folderEdit.name)
                    }}
                    autoFocus
                  />
                  <button className="btn btn-accent btn-sm" onClick={() => renameFolder(entry.id, folderEdit.name)}>
                    Save
                  </button>
                </>
              ) : (
                <>
                  <span className="tile">
                    <Icon name="folder" size={17} />
                  </span>
                  <div className="row-main">
                    <p className="row-title">{entry.name}</p>
                    <p className="row-sub">
                      {locked.has(entry.id)
                        ? 'Locked — files hidden'
                        : `${countIn(entry.id)} ${countIn(entry.id) === 1 ? 'file' : 'files'}`}
                    </p>
                  </div>
                  <button
                    className="icon-btn"
                    style={{ width: 30, height: 30 }}
                    aria-label="Rename folder"
                    onClick={() => setFolderEdit({ id: entry.id, name: entry.name })}
                  >
                    <Icon name="edit" size={14} />
                  </button>
                  <button
                    className="icon-btn"
                    style={{ width: 30, height: 30, color: entry.pinHash ? 'var(--teal)' : undefined }}
                    aria-label={entry.pinHash ? 'Remove folder PIN' : 'Lock folder with a PIN'}
                    title={entry.pinHash ? 'Remove PIN' : 'Lock with PIN'}
                    onClick={() => void setFolderPin(entry.id)}
                  >
                    <Icon name="lock" size={14} />
                  </button>
                  <button
                    className="icon-btn"
                    style={{ width: 30, height: 30, color: 'var(--danger)' }}
                    aria-label="Delete folder"
                    onClick={() => void removeFolder(entry)}
                  >
                    <Icon name="close" size={14} />
                  </button>
                </>
              )}
            </div>
          ))}
        </div>
        <p className="tiny">Deleting a folder also deletes the files inside it.</p>
      </Sheet>

      <Sheet
        open={Boolean(moveTo)}
        title={`Move “${moveTo?.name ?? ''}”`}
        onClose={() => setMoveTo(null)}
        footer={
          <button className="btn btn-soft btn-block" onClick={() => moveTo && moveDoc(moveTo, '')}>
            No folder
          </button>
        }
      >
        <div className="list">
          {state.folders.map((entry) => (
            <button className="row" key={entry.id} onClick={() => moveTo && moveDoc(moveTo, entry.id)}>
              <span className="tile">
                <Icon name="folder" size={17} />
              </span>
              <div className="row-main">
                <p className="row-title">{entry.name}</p>
                <p className="row-sub">
                  {locked.has(entry.id)
                    ? 'Locked folder'
                    : `${countIn(entry.id)} ${countIn(entry.id) === 1 ? 'file' : 'files'}`}
                </p>
              </div>
              <Icon name="chevron" size={16} />
            </button>
          ))}
        </div>
      </Sheet>

      <Sheet
        open={Boolean(unlockId)}
        title={lockedEntry ? `“${lockedEntry.name}” is locked` : 'Folder PIN'}
        onClose={() => {
          setUnlockId(null)
          setPinSetting(false)
        }}
        footer={
          <button className="btn btn-primary btn-block" onClick={() => void unlockFolder()}>
            {pinSetting ? 'Save PIN' : 'Open folder'}
          </button>
        }
      >
        <p className="tiny">
          {pinSetting
            ? 'Choose a PIN of at least 4 characters. Forgetting it locks the folder for good, so write it down somewhere safe.'
            : 'Type the PIN. The folder stays open until you reload the page.'}
        </p>
        <div className="field">
          <label htmlFor="folder-pin">PIN</label>
          <input
            id="folder-pin"
            className="input"
            type="password"
            inputMode="numeric"
            autoComplete="off"
            value={unlockPin}
            onChange={(event) => setUnlockPin(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') void unlockFolder()
            }}
            autoFocus
          />
        </div>
      </Sheet>

      <DocPreview
        doc={preview}
        rename={rename}
        onRename={setRename}
        onRenameSave={renameDoc}
        onClose={() => setPreview(null)}
        onDelete={removeDoc}
        onStar={toggleStar}
        onMove={(doc) => setMoveTo(doc)}
        onOcr={(doc) => void runOcr(doc)}
      />
    </div>
  )
}

function Thumb({ fileId, alt }: { fileId: string; alt: string }) {
  const [url, setUrl] = useState('')
  useEffect(() => {
    let objectUrl = ''
    let alive = true
    void getFile(fileId).then((blob) => {
      if (!blob || !alive) return
      objectUrl = URL.createObjectURL(blob)
      setUrl(objectUrl)
    })
    return () => {
      alive = false
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [fileId])
  if (!url) {
    return <Icon name="image" size={22} />
  }
  return <img src={url} alt={alt} />
}

function DocPreview({
  doc,
  rename,
  onRename,
  onRenameSave,
  onClose,
  onDelete,
  onStar,
  onMove,
  onOcr,
}: {
  doc: DocItem | null
  rename: string
  onRename: (value: string) => void
  onRenameSave: () => void
  onClose: () => void
  onDelete: (doc: DocItem) => void
  onStar: (doc: DocItem) => void
  onMove: (doc: DocItem) => void
  onOcr: (doc: DocItem) => void
}) {
  const [url, setUrl] = useState('')
  const [blob, setBlob] = useState<Blob | null>(null)

  useEffect(() => {
    let objectUrl = ''
    let alive = true
    setUrl('')
    setBlob(null)
    if (!doc) return
    void getFile(doc.fileId).then((file) => {
      if (!file || !alive) return
      objectUrl = URL.createObjectURL(file)
      setBlob(file)
      setUrl(objectUrl)
    })
    return () => {
      alive = false
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [doc])

  if (!doc) return null

  const openExternal = () => {
    if (!url) return
    window.open(url, '_blank', 'noopener')
  }

  return (
    <Sheet
      open
      title={doc.name}
      onClose={onClose}
      footer={
        <>
          <button className="btn btn-danger btn-sm" onClick={() => onDelete(doc)} aria-label="Delete">
            <Icon name="trash" size={17} />
          </button>
          <button className="btn btn-soft btn-sm" onClick={() => onStar(doc)}>
            <Icon name="star" size={16} fill={doc.starred} /> {doc.starred ? 'Favourite' : 'Favourite'}
          </button>
          <button className="btn btn-soft btn-sm" onClick={() => onMove(doc)}>
            <Icon name="folder" size={16} /> Move
          </button>
          <button className="btn btn-primary btn-block" onClick={openExternal} disabled={!url}>
            <Icon name="upload" size={16} /> Open
          </button>
        </>
      }
    >
      <div
        style={{
          borderRadius: 16,
          overflow: 'hidden',
          background: 'var(--surface-2)',
          minHeight: 180,
          display: 'grid',
          placeItems: 'center',
        }}
      >
        {doc.mime.startsWith('image/') && url ? (
          <img src={url} alt={doc.name} style={{ width: '100%', maxHeight: 380, objectFit: 'contain' }} />
        ) : (
          <div className="empty" style={{ padding: 24 }}>
            <span className="empty-icon">
              <Icon name="file" size={24} />
            </span>
            <b>{doc.mime || 'File'}</b>
            <span>
              {formatBytes(doc.size)} · {blob ? 'ready to open' : 'loading…'}
            </span>
          </div>
        )}
      </div>

      <div className="field">
        <label htmlFor="doc-rename">Rename</label>
        <div style={{ display: 'flex', gap: 8 }}>
          <input
            id="doc-rename"
            className="input"
            value={rename}
            onChange={(event) => onRename(event.target.value)}
          />
          <button className="btn btn-soft btn-sm" onClick={onRenameSave}>
            Save
          </button>
        </div>
      </div>

      {doc.mime.startsWith('image/') ? (
        <div className="field">
          <label>Text in this photo</label>
          {doc.ocrText ? (
            <pre className="plain-pre" style={{ maxHeight: 200, overflowY: 'auto' }}>{doc.ocrText}</pre>
          ) : (
            <p className="tiny">No text read yet.{ocrReady() ? ' The photo can be read word by word; the text is saved with the file and becomes searchable.' : ' Add VITE_OCR_KEY in .env to read photos.'}</p>
          )}
          <button className="btn btn-soft btn-sm" style={{ marginTop: 6 }} onClick={() => onOcr(doc)}>
            <Icon name="camera" size={15} /> {doc.ocrText ? 'Read again' : 'Read text from photo'}
          </button>
        </div>
      ) : null}

      <p className="tiny">Stored privately on this device. Use Settings → Backup to copy it elsewhere.</p>
    </Sheet>
  )
}
