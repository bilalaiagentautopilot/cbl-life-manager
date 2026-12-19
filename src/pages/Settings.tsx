import { useEffect, useRef, useState } from 'react'
import { Icon } from '../components/Icon'
import { Segmented, Sheet, Switch } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import { useStore } from '../lib/store'
import { visibleDocCount } from '../lib/folderLock'
import { clearDatabase, requestPersistence, storageInfo } from '../lib/db'
import {
  downloadBackup,
  estimateBackupSize,
  importBackupText,
  isEncryptedBackupText,
  previewBackupText,
  type BackupPreview,
} from '../lib/backup'
import {
  completeGoogleRedirect,
  firebaseConfigured,
  signInMessage,
  signInWithGoogle,
  signOutCloud,
  syncNow,
  watchCloudUser,
  type CloudUser,
} from '../lib/firebase'
import { restoreFromDrive, saveToDrive } from '../lib/drive'
import {
  notificationsSupported,
  permissionState,
  requestNotificationPermission,
} from '../lib/notifications'
import { formatBytes, newId } from '../lib/util'
import { initialState, type AppState } from '../types'
import { announceVaultChange, useVaultConfig } from '../components/VaultGate'
import {
  TIMEOUT_LABELS,
  VAULT_QUESTIONS,
  biometricSupported,
  changePin,
  clearBiometric,
  clearVault,
  hasBiometric,
  markLocked,
  markUnlocked,
  registerBiometric,
  setVaultTimeout,
  setupVault,
  type VaultTimeout,
} from '../lib/vault'
import { Link, useNavigate } from 'react-router-dom'
import {
  listSnapshots,
  restoreSnapshot,
  snapshotFile,
  snapshotKb,
  snapshotLabel,
  takeSnapshot,
  type Snapshot,
} from '../lib/snapshots'
import { icsFileName, parseIcs, toIcs } from '../lib/ics'
import { ToolsCard, SpacesCard } from '../components/settings/tools'

interface InstallPrompt extends Event {
  prompt: () => Promise<void>
}


const CURRENCIES = ['PKR', 'USD', 'EUR', 'GBP', 'INR', 'AED', 'SAR', 'TRY', 'CAD', 'AUD']

export default function Settings() {
  const { state, update, replace, toast, openedFolders } = useStore()
  const navigate = useNavigate()
  const [user, setUser] = useState<CloudUser | null>(null)
  const [token, setToken] = useState('')
  const [busy, setBusy] = useState('')
  const [permission, setPermission] = useState(permissionState())
  const [storage, setStorage] = useState({ usage: 0, quota: 0, persisted: false })
  const [includeFiles, setIncludeFiles] = useState(true)
  const [about, setAbout] = useState(false)
  const [installPrompt, setInstallPrompt] = useState<InstallPrompt | null>(null)
  const importInput = useRef<HTMLInputElement>(null)
  const icsInput = useRef<HTMLInputElement>(null)
  const vault = useVaultConfig()
  const [vaultSetup, setVaultSetup] = useState(false)
  const [vaultMenu, setVaultMenu] = useState(false)
  const [vaultChange, setVaultChange] = useState(false)
  const [snapshots, setSnapshots] = useState<Snapshot[]>(() => listSnapshots())
  const [backupSheet, setBackupSheet] = useState<'export' | 'import' | 'preview' | null>(null)
  const [backupPassword, setBackupPassword] = useState('')
  const [backupError, setBackupError] = useState('')
  const [pendingImportText, setPendingImportText] = useState('')
  const [pendingImportPassword, setPendingImportPassword] = useState('')
  const [importPreview, setImportPreview] = useState<BackupPreview | null>(null)
  const [exportEstimate, setExportEstimate] = useState<{ bytes: number; files: number } | null>(null)
  const [vaultPin, setVaultPin] = useState('')
  const [vaultPin2, setVaultPin2] = useState('')
  const [vaultQuestion, setVaultQuestion] = useState(VAULT_QUESTIONS[0])
  const [vaultCustomQuestion, setVaultCustomQuestion] = useState('')
  const [vaultAnswer, setVaultAnswer] = useState('')
  const [vaultTimeout, setVaultTimeoutValue] = useState<VaultTimeout>('immediately')
  const [oldPin, setOldPin] = useState('')
  const [newPin, setNewPin] = useState('')
  const stateRef = useRef(state)
  stateRef.current = state

  /** Saves a Drive backup when the last one is a day old or older. */
  async function backupIfDue(accessToken: string, current: AppState): Promise<boolean> {
    const last = current.settings.lastDriveBackupAt ?? 0
    if (last && Date.now() - last < 24 * 60 * 60 * 1000) return false
    try {
      await saveToDrive(accessToken, current)
      update((draft) => {
        draft.settings = { ...draft.settings, lastDriveBackupAt: Date.now() }
      })
      return true
    } catch (error) {
      toast(error instanceof Error ? error.message : 'Drive backup failed')
      return false
    }
  }

  useEffect(() => {
    let unsubscribe: () => void = () => {}
    void watchCloudUser(setUser).then((fn) => {
      unsubscribe = fn
    })
    // Coming back from a redirect sign-in (browsers and apps that block popups).
    void completeGoogleRedirect().then(async (result) => {
      if (!result) return
      setUser(result.user)
      setToken(result.accessToken)
      if (!result.accessToken) return
      const saved = await backupIfDue(result.accessToken, stateRef.current)
      toast(
        saved
          ? `Signed in as ${result.user.email || result.user.name} · backed up to Drive`
          : `Signed in as ${result.user.email || result.user.name}`,
      )
    })
    void storageInfo().then(setStorage)
    const onInstall = (event: Event) => {
      event.preventDefault()
      setInstallPrompt(event as InstallPrompt)
    }
    window.addEventListener('beforeinstallprompt', onInstall)
    return () => {
      unsubscribe()
      window.removeEventListener('beforeinstallprompt', onInstall)
    }
  }, [])

  // Shows the backup size while the export sheet is open, before any file is made.
  useEffect(() => {
    if (backupSheet !== 'export') return
    let alive = true
    setExportEstimate(null)
    void estimateBackupSize(stateRef.current, includeFiles).then((value) => {
      if (alive) setExportEstimate(value)
    })
    return () => {
      alive = false
    }
  }, [backupSheet, includeFiles])

  const setSettings = (patch: Partial<typeof state.settings>) => {
    update((draft) => {
      draft.settings = { ...draft.settings, ...patch }
    })
  }

  const connectGoogle = async () => {
    if (!firebaseConfigured) return
    setBusy('signin')
    try {
      const result = await signInWithGoogle()
      if (result.status === 'redirecting') return
      setUser(result.user)
      setToken(result.accessToken)
      const saved = result.accessToken ? await backupIfDue(result.accessToken, state) : false
      toast(
        saved
          ? `Signed in as ${result.user.email || result.user.name} · backed up to Drive`
          : `Signed in as ${result.user.email || result.user.name}`,
      )
    } catch (error) {
      toast(signInMessage(error))
    } finally {
      setBusy('')
    }
  }

  const runSync = async () => {
    if (!user) return
    setBusy('sync')
    try {
      const outcome = await syncNow(user.uid, state)
      replace(outcome.state)
      toast(`Synced — ${outcome.pulled} collections pulled`)
    } catch (error) {
      toast(error instanceof Error ? error.message : 'Sync failed')
    } finally {
      setBusy('')
    }
  }

  const backupToDrive = async () => {
    if (!firebaseConfigured) {
      toast('Cloud backup is not set up yet')
      return
    }
    let accessToken = token
    if (!accessToken) {
      try {
        const result = await signInWithGoogle()
        if (result.status === 'redirecting') return
        accessToken = result.accessToken
        setUser(result.user)
        setToken(accessToken)
      } catch (error) {
        toast(signInMessage(error))
        return
      }
    }
    setBusy('drive')
    try {
      await saveToDrive(accessToken, state)
      setSettings({ lastDriveBackupAt: Date.now() })
      toast('Backup saved to your Google Drive')
    } catch (error) {
      setToken('')
      toast(error instanceof Error ? error.message : 'Drive backup failed')
    } finally {
      setBusy('')
    }
  }

  const restoreDrive = async () => {
    if (!firebaseConfigured) {
      toast('Cloud backup is not set up yet')
      return
    }
    let accessToken = token
    if (!accessToken) {
      try {
        const result = await signInWithGoogle()
        if (result.status === 'redirecting') return
        accessToken = result.accessToken
        setUser(result.user)
        setToken(accessToken)
      } catch (error) {
        toast(signInMessage(error))
        return
      }
    }
    const ok = await askConfirm({
      title: 'Replace this device with the Drive backup?',
      body: 'Everything now on this device is replaced by the copy in your Drive.',
      confirmLabel: 'Restore backup',
      danger: true,
    })
    if (!ok) return
    setBusy('drive')
    try {
      const result = await restoreFromDrive(accessToken)
      replace(result.state)
      toast(`Restored from Drive (${result.fileCount} files)`)
    } catch (error) {
      toast(error instanceof Error ? error.message : 'Restore failed')
    } finally {
      setBusy('')
    }
  }

  const exportData = async (password: string) => {
    setBusy('export')
    try {
      const size = await downloadBackup(state, includeFiles, password)
      setSettings({ lastExportAt: Date.now() })
      setBackupSheet(null)
      setBackupPassword('')
      setBackupError('')
      toast(
        password
          ? `Encrypted backup ready · ${formatBytes(size)}`
          : `Backup ready · ${formatBytes(size)}`,
      )
    } catch (error) {
      setBackupError(error instanceof Error ? error.message : 'Backup could not be saved')
    } finally {
      setBusy('')
    }
  }

  const runImport = async (text: string, password = '', fromSheet = false) => {
    setBusy('import')
    try {
      const result = await importBackupText(text, password)
      replace(result.state)
      setBackupSheet(null)
      setBackupPassword('')
      setBackupError('')
      setPendingImportText('')
      setPendingImportPassword('')
      setImportPreview(null)
      toast(
        result.source === 'android'
          ? 'Android backup imported'
          : `Backup restored with ${result.fileCount} files`,
      )
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Import failed'
      if (fromSheet) setBackupError(message)
      else toast(message)
    } finally {
      setBusy('')
    }
  }

  const importData = async (file: File) => {
    let text: string
    try {
      text = await file.text()
    } catch {
      toast('That file could not be read')
      return
    } finally {
      if (importInput.current) importInput.current.value = ''
    }
    setPendingImportText(text)
    setPendingImportPassword('')
    setBackupPassword('')
    setBackupError('')
    if (isEncryptedBackupText(text)) {
      setImportPreview(null)
      setBackupSheet('import')
      return
    }
    await showImportPreview(text, '')
  }

  /** Reads the backup (unlocking it first when needed) and shows the summary sheet. */
  const showImportPreview = async (text: string, password: string) => {
    setBusy('preview')
    try {
      const preview = await previewBackupText(text, password)
      setImportPreview(preview)
      setPendingImportPassword(password)
      setBackupError('')
      setBackupSheet('preview')
      if (password) setBackupPassword('')
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Import failed'
      if (backupSheet === 'import') setBackupError(message)
      else toast(message)
    } finally {
      setBusy('')
    }
  }

  const clearAll = async () => {
    const ok = await askConfirm({
      title: 'Delete all local data?',
      body: 'This cannot be undone unless you exported a backup.',
      confirmLabel: 'Delete everything',
      danger: true,
    })
    if (!ok) return
    await clearDatabase()
    replace(initialState())
    toast('All local data cleared')
  }

  const enableNotifications = async () => {
    const result = await requestNotificationPermission()
    setPermission(result)
    if (result === 'granted') {
      const registration = await navigator.serviceWorker?.getRegistration()
      await registration?.showNotification('CBL Life reminders are on', {
        body: 'You will hear from tasks, events and expiring documents.',
        icon: './icons/icon-192.png',
      })
      toast('Reminders enabled')
    } else if (result === 'denied') {
      toast('Notifications were blocked in the browser')
    }
  }

  const exportIcs = () => {
    const blob = new Blob([toIcs(state.events)], { type: 'text/calendar;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = icsFileName()
    link.click()
    URL.revokeObjectURL(url)
    toast('Calendar file saved')
  }

  const importIcs = async (file: File) => {
    try {
      const items = parseIcs(await file.text())
      const existing = new Set(state.events.map((event) => `${event.title}|${event.date}`))
      const fresh = items.filter((item) => !existing.has(`${item.title}|${item.date}`))
      if (!fresh.length) {
        toast('No new events found')
        return
      }
      takeSnapshot(state, 'Before calendar import')
      update((draft) => {
        for (const item of fresh) {
          draft.events.push({
            id: newId(),
            title: item.title,
            date: item.date,
            time: item.time,
            notes: item.notes,
            repeat: item.repeat,
            reminderMinutes: -1,
            attachments: [],
            alert: null,
            createdAt: Date.now(),
            updatedAt: Date.now(),
          })
        }
      })
      setSnapshots(listSnapshots())
      toast(`${fresh.length} events imported`)
    } catch {
      toast('Calendar file could not be read')
    } finally {
      if (icsInput.current) icsInput.current.value = ''
    }
  }

  const turnOnVault = async () => {
    if (vaultPin.length < 4) {
      toast('Use at least 4 digits')
      return
    }
    if (vaultPin !== vaultPin2) {
      toast('The two PINs did not match')
      return
    }
    const question = vaultQuestion === 'custom' ? vaultCustomQuestion.trim() : vaultQuestion
    if (!question || !vaultAnswer.trim()) {
      toast('Write a recovery question and answer')
      return
    }
    await setupVault(vaultPin, question, vaultAnswer, vaultTimeout)
    markUnlocked()
    announceVaultChange()
    setVaultSetup(false)
    setVaultPin('')
    setVaultPin2('')
    setVaultAnswer('')
    toast('Vault is on')
  }

  const counts = [
    state.tasks.length,
    state.notes.length,
    state.events.length,
    state.work.length,
    state.khata.length,
    visibleDocCount(state, openedFolders),
  ].reduce((sum, value) => sum + value, 0)

  return (
    <div className="screen settings">
      <div className="card" style={{ display: 'grid', gap: 12 }}>
        <p className="section-title">You</p>
        <div className="field">
          <label htmlFor="settings-name">Your name</label>
          <input
            id="settings-name"
            className="input"
            placeholder="e.g. Bilal"
            value={state.settings.displayName}
            onChange={(event) => setSettings({ displayName: event.target.value })}
          />
        </div>
        <button className="btn btn-soft btn-sm" onClick={() => toast('Name saved')} type="button">
          Save name
        </button>
        <div className="field">
          <span className="field-label">Appearance</span>
          <Segmented
            value={state.settings.theme}
            onChange={(value) => setSettings({ theme: value })}
            options={[
              { value: 'system', label: 'System' },
              { value: 'light', label: 'Light' },
              { value: 'dark', label: 'Dark' },
            ]}
          />
        </div>
      </div>

      <div className="card" style={{ display: 'grid', gap: 12 }}>
        <p className="section-title">Money</p>
        <div className="form-grid two">
          <div className="field">
            <label htmlFor="settings-currency">Currency</label>
            <select
              id="settings-currency"
              className="select"
              value={state.settings.currency}
              onChange={(event) => setSettings({ currency: event.target.value })}
            >
              {CURRENCIES.map((currency) => (
                <option key={currency} value={currency}>
                  {currency}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="settings-position">Format</label>
            <select
              id="settings-position"
              className="select"
              value={state.settings.currencyPosition}
              onChange={(event) =>
                setSettings({ currencyPosition: event.target.value as 'suffix' | 'prefix' })
              }
            >
              <option value="suffix">15,000 PKR</option>
              <option value="prefix">PKR 15,000</option>
            </select>
          </div>
        </div>
        <div className="field">
          <label htmlFor="settings-budget">Monthly budget (optional)</label>
          <input
            id="settings-budget"
            className="input"
            type="number"
            inputMode="decimal"
            min={0}
            placeholder="0"
            value={state.settings.monthlyBudget || ''}
            onChange={(event) => setSettings({ monthlyBudget: Number(event.target.value) || 0 })}
          />
          <p className="tiny">
            Money you plan to give or pay this month. Khata shows how much is left. Leave it empty
            for no budget.
          </p>
        </div>
      </div>

      <div className="card">
        <p className="section-title">Reminders</p>
        <p className="tiny" style={{ marginTop: 6 }}>
          {notificationsSupported()
            ? permission === 'granted'
              ? 'Browser notifications are allowed. Reminders fire while the app is open or in a background tab.'
              : 'Allow notifications so due tasks, events and expiring documents can reach you.'
            : 'This browser does not support notifications.'}
        </p>
        {permission !== 'granted' && notificationsSupported() ? (
          <button
            className="btn btn-accent btn-block btn-sm"
            style={{ marginTop: 10 }}
            onClick={enableNotifications}
          >
            <Icon name="bell" size={16} /> Enable reminders
          </button>
        ) : (
          <div className="switch-row" style={{ paddingBottom: 0 }}>
            <span className="tiny">
              Reminders work while the app is open or in a background tab.
            </span>
            <Icon name="check" size={18} />
          </div>
        )}
      </div>

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">SECURITY</p>
        <button
          className="row"
          style={{ boxShadow: 'none', padding: '4px 0' }}
          onClick={() => (vault ? setVaultMenu(true) : setVaultSetup(true))}
          type="button"
        >
          <span className="tile">
            <Icon name={vault ? 'lock' : 'shield'} size={17} />
          </span>
          <div className="row-main">
            <p className="row-title">Vault</p>
            <p className="row-sub">
              {vault
                ? `Locked by PIN · re-locks after ${TIMEOUT_LABELS[vault.timeout]}`
                : 'Ask for a PIN when the app opens'}
            </p>
          </div>
          <span className={`badge ${vault ? 'low' : ''}`}>{vault ? 'ON' : 'OFF'}</span>
        </button>
        <p className="tiny">
          The PIN locks the app screen. Data on this device is not encrypted. A backup file can be
          encrypted with its own password.
        </p>
      </div>

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">Alerts</p>
        <button className="row" style={{ boxShadow: 'none' }} onClick={() => navigate('/events/alerts')}>
          <span className="tile amber">
            <Icon name="bell" size={17} />
          </span>
          <div className="row-main">
            <p className="row-title">Notifications</p>
            <p className="row-sub">Event reminders and the daily khata digest</p>
          </div>
          <span className={`badge ${permission === 'granted' ? 'low' : 'high'}`}>
            {permission === 'granted' ? 'ON' : 'OFF'}
          </span>
        </button>
      </div>

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <div className="section-head" style={{ marginTop: 0 }}>
          <p className="section-title">Snapshots on this phone</p>
          <span className="tiny">{snapshots.length}/5</span>
        </div>
        <p className="tiny">
          Copies of everything are kept on this phone only. One is saved automatically each day and
          before a restore or clear-all, so a mistake can be undone. The newest five are kept.
        </p>
        {snapshots.length === 0 ? (
          <p className="tiny">No snapshot yet. One is taken automatically the first time the app saves something.</p>
        ) : (
          <div className="list">
            {snapshots.map((snapshot) => (
              <div className="row" key={snapshot.id}>
                <span className="tile">
                  <Icon name="sync" size={17} />
                </span>
                <div className="row-main">
                  <p className="row-title">{snapshotLabel(snapshot)}</p>
                  <p className="row-sub">
                    {snapshot.reason} · {snapshotKb(snapshot)} KB
                  </p>
                </div>
                <button
                  className="btn btn-soft btn-sm"
                  onClick={async () => {
                    const ok = await askConfirm({
                      title: `Restore ${snapshotLabel(snapshot)}?`,
                      body: 'This replaces everything on this device. The current data is snapshotted first.',
                      confirmLabel: 'Restore snapshot',
                      danger: true,
                    })
                    if (!ok) return
                    // Read the copy first: a new "Before restore" snapshot can
                    // push the oldest of the five kept slots out of storage.
                    const restored = restoreSnapshot(snapshot.id)
                    takeSnapshot(state, 'Before restore')
                    if (restored) {
                      replace(restored)
                      setSnapshots(listSnapshots())
                      toast('Snapshot restored')
                    } else {
                      toast('Snapshot could not be restored')
                    }
                  }}
                >
                  Restore
                </button>
                <button
                  className="icon-btn"
                  style={{ width: 32, height: 32 }}
                  aria-label="Share snapshot"
                  onClick={() => {
                    const blob = new Blob([snapshotFile(snapshot)], { type: 'application/json' })
                    const url = URL.createObjectURL(blob)
                    const link = document.createElement('a')
                    link.href = url
                    link.download = `cbl-snapshot-${snapshot.id}.json`
                    link.click()
                    URL.revokeObjectURL(url)
                    toast('Snapshot saved as a file')
                  }}
                >
                  <Icon name="share" size={15} />
                </button>
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">Calendar file</p>
        <p className="tiny">Use your events in any calendar app, or bring events in from an .ics file.</p>
        <div className="form-grid two">
          <button className="btn btn-soft btn-sm" onClick={exportIcs}>
            <Icon name="download" size={16} /> Export .ics
          </button>
          <button className="btn btn-soft btn-sm" onClick={() => icsInput.current?.click()}>
            <Icon name="upload" size={16} /> Import .ics
          </button>
        </div>
        <input
          ref={icsInput}
          type="file"
          accept=".ics,text/calendar"
          hidden
          onChange={(event) => {
            const file = event.target.files?.[0]
            if (file) void importIcs(file)
          }}
        />
      </div>

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">Backup</p>
        <p className="tiny">
          Everything lives on this device. Export a backup to move it to another phone or keep it
          safe. Add a password to encrypt the backup file; the same password opens it on import.
        </p>
        <div className="switch-row" style={{ padding: '2px 0' }}>
          <div>
            <p style={{ fontSize: 13, fontWeight: 600 }}>Include document files</p>
            <p className="tiny">Makes the backup larger, but carries your scans and photos.</p>
          </div>
          <Switch
            on={includeFiles}
            onChange={() => setIncludeFiles(!includeFiles)}
            label="Include files in backup"
          />
        </div>
        <p className="tiny">
          {state.settings.lastExportAt
            ? `Last file backup: ${new Date(state.settings.lastExportAt).toLocaleString([], {
                dateStyle: 'medium',
                timeStyle: 'short',
              })}`
            : 'No file backup yet. A cleared browser loses everything on this phone.'}
          {state.settings.lastDriveBackupAt
            ? ` · Last Drive backup: ${new Date(state.settings.lastDriveBackupAt).toLocaleString([], {
                dateStyle: 'medium',
                timeStyle: 'short',
              })}`
            : ''}
          {snapshots[0] ? ` · Latest snapshot on this phone: ${snapshotLabel(snapshots[0])}` : ''}
        </p>
        <div className="form-grid two">
          <button
            className="btn btn-soft"
            onClick={() => {
              setBackupPassword('')
              setBackupError('')
              setBackupSheet('export')
            }}
            disabled={busy === 'export'}
          >
            <Icon name="download" size={17} /> Export Backup
          </button>
          <button className="btn btn-soft" onClick={() => importInput.current?.click()}>
            <Icon name="upload" size={17} /> Import Backup
          </button>
        </div>
        <input
          ref={importInput}
          type="file"
          accept="application/json,.json"
          hidden
          onChange={(event) => {
            const file = event.target.files?.[0]
            if (file) void importData(file)
          }}
        />
        <p className="tiny">
          Imports the website backup (plain or password-encrypted) and the Android app&apos;s
          Settings → Export backup (JSON).
        </p>
      </div>

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <p className="section-title" style={{ flex: 1 }}>
            Cloud sync
          </p>
          <span className={`badge ${firebaseConfigured ? 'low' : 'medium'}`}>
            {firebaseConfigured ? 'Ready' : 'Not set up'}
          </span>
        </div>

        {!firebaseConfigured ? (
          <p className="tiny">
            Sign-in and cloud sync are not available on this copy yet. The app still works on this
            device, and you can export a backup file below.
          </p>
        ) : user ? (
          <>
            <div className="row static" style={{ boxShadow: 'none' }}>
              <span className="tile lime">
                <Icon name="user" size={17} />
              </span>
              <div className="row-main">
                <p className="row-title">{user.name || 'Google account'}</p>
                <p className="row-sub">{user.email}</p>
              </div>
            </div>
            <div className="form-grid two">
              <button className="btn btn-soft btn-sm" onClick={runSync} disabled={busy === 'sync'}>
                <Icon name="cloud" size={16} /> {busy === 'sync' ? 'Syncing…' : 'Sync now'}
              </button>
              <button
                className="btn btn-soft btn-sm"
                onClick={async () => {
                  await signOutCloud()
                  setUser(null)
                  setToken('')
                  toast('Signed out')
                }}
              >
                Sign out
              </button>
            </div>
          </>
        ) : (
          <button className="btn btn-primary btn-block" onClick={connectGoogle} disabled={busy === 'signin'}>
            <Icon name="user" size={17} /> {busy === 'signin' ? 'Opening Google…' : 'Continue with Google'}
          </button>
        )}

                {firebaseConfigured ? (
          <>
            <div className="divider" />

            <p className="section-title">Google Drive</p>
            <p className="tiny">
              Save a full backup into your own Google Drive (private app folder) and restore it on
              any device signed in with the same Gmail. A backup is also saved once a day when you
              sign in. The Drive copy is protected by your Google account, not by a backup password.
            </p>
            <div className="form-grid two">
              <button className="btn btn-soft btn-sm" onClick={backupToDrive} disabled={busy === 'drive'}>
                <Icon name="cloud" size={16} /> Save to Drive
              </button>
              <button className="btn btn-soft btn-sm" onClick={restoreDrive} disabled={busy === 'drive'}>
                <Icon name="download" size={16} /> Restore
              </button>
            </div>
            {!token ? (
              <p className="tiny">
                Drive asks for permission the first time; reconnect when the token expires.
              </p>
            ) : null}
          </>
        ) : null}
      </div>

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">Storage</p>
        <div style={{ display: 'flex', justifyContent: 'space-between' }}>
          <span className="tiny">Used on this device</span>
          <span className="tiny">
            {formatBytes(storage.usage)}
            {storage.quota ? ` of ${formatBytes(storage.quota)}` : ''}
          </span>
        </div>
        <div className="progress">
          <span
            style={{
              width: `${storage.quota ? Math.min(100, (storage.usage / storage.quota) * 100) : 2}%`,
            }}
          />
        </div>
        <p className="tiny">
          {counts} items · {visibleDocCount(state, openedFolders)} files on this device
        </p>
        <div className="switch-row" style={{ paddingBottom: 0 }}>
          <div>
            <p style={{ fontSize: 13, fontWeight: 600 }}>Persistent storage</p>
            <p className="tiny">{storage.persisted ? 'Enabled' : 'Let the browser keep your data'}</p>
          </div>
          <button
            className={`btn btn-sm ${storage.persisted ? 'btn-soft' : 'btn-accent'}`}
            onClick={async () => {
              const granted = await requestPersistence()
              setStorage(await storageInfo())
              toast(granted ? 'Storage is now persistent' : 'The browser kept the default setting')
            }}
          >
            {storage.persisted ? 'On' : 'Enable'}
          </button>
        </div>
      </div>

      <ToolsCard />
      <SpacesCard />

      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <p className="section-title">App</p>
        <div className="row static" style={{ boxShadow: 'none' }}>
          <span className="tile">
            <Icon name="wifi-off" size={17} />
          </span>
          <div className="row-main">
            <p className="row-title">Works offline</p>
            <p className="row-sub">Tasks, notes and documents open without a connection.</p>
          </div>
        </div>
        {installPrompt ? (
          <button
            className="btn btn-accent btn-block btn-sm"
            onClick={async () => {
              await installPrompt.prompt()
              setInstallPrompt(null)
            }}
          >
            <Icon name="download" size={16} /> Install on this device
          </button>
        ) : (
          <div style={{ display: 'grid', gap: 8 }}>
            <p style={{ fontSize: 13, fontWeight: 600 }}>Install on Android</p>
            <p className="tiny">
              Open the site in Chrome. Tap the ⋮ menu, then “Add to Home screen”, then “Install”.
            </p>
            <p style={{ fontSize: 13, fontWeight: 600 }}>Install on iPhone or iPad</p>
            <p className="tiny">
              Open the site in Safari. Tap the Share button (a square with an arrow), scroll down and
              tap “Add to Home Screen”, then “Add”. The app then opens without the browser bars.
            </p>
            <p style={{ fontSize: 13, fontWeight: 600 }}>Install on a computer</p>
            <p className="tiny">
              In Chrome or Edge look for the install icon in the address bar, or open the browser menu
              and choose “Install CBL Life Manager”.
            </p>
          </div>
        )}
        <button className="btn btn-soft btn-block btn-sm" onClick={() => setAbout(true)}>
          About CBL Life Manager
        </button>
        <button className="btn btn-danger btn-block btn-sm" onClick={clearAll}>
          Clear all local data
        </button>
      </div>

      <Sheet
        open={vaultSetup}
        title="Set up the vault"
        onClose={() => setVaultSetup(false)}
        footer={
          <button className="btn btn-primary btn-block" onClick={() => void turnOnVault()}>
            Turn on
          </button>
        }
      >
        <p className="tiny">
          The PIN stays on this phone. If you forget it, only the recovery answer can reset it, so
          keep both somewhere safe.
        </p>
        <div className="form-grid two">
          <div className="field">
            <label htmlFor="vault-pin-new">PIN</label>
            <input
              id="vault-pin-new"
              className="input"
              type="password"
              inputMode="numeric"
              maxLength={8}
              placeholder="4 to 8 digit PIN"
              value={vaultPin}
              onChange={(event) => setVaultPin(event.target.value.replace(/\D/g, ''))}
            />
          </div>
          <div className="field">
            <label htmlFor="vault-pin-confirm">Confirm</label>
            <input
              id="vault-pin-confirm"
              className="input"
              type="password"
              inputMode="numeric"
              maxLength={8}
              placeholder="Re-enter the same PIN"
              value={vaultPin2}
              onChange={(event) => setVaultPin2(event.target.value.replace(/\D/g, ''))}
            />
          </div>
        </div>
        <div className="field">
          <label htmlFor="vault-question">Recovery question</label>
          <select
            id="vault-question"
            className="select"
            value={vaultQuestion}
            onChange={(event) => setVaultQuestion(event.target.value)}
          >
            {VAULT_QUESTIONS.map((question) => (
              <option key={question} value={question}>
                {question}
              </option>
            ))}
            <option value="custom">Write my own question</option>
          </select>
        </div>
        {vaultQuestion === 'custom' ? (
          <div className="field">
            <label htmlFor="vault-question-custom">Your own question</label>
            <input
              id="vault-question-custom"
              className="input"
              value={vaultCustomQuestion}
              onChange={(event) => setVaultCustomQuestion(event.target.value)}
            />
          </div>
        ) : null}
        <div className="field">
          <label htmlFor="vault-answer-new">Recovery answer</label>
          <input
            id="vault-answer-new"
            className="input"
            value={vaultAnswer}
            onChange={(event) => setVaultAnswer(event.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="vault-timeout">Lock the app after</label>
          <select
            id="vault-timeout"
            className="select"
            value={vaultTimeout}
            onChange={(event) => setVaultTimeoutValue(event.target.value as VaultTimeout)}
          >
            {(Object.keys(TIMEOUT_LABELS) as VaultTimeout[]).map((value) => (
              <option key={value} value={value}>
                {TIMEOUT_LABELS[value]}
              </option>
            ))}
          </select>
        </div>
      </Sheet>

      <Sheet
        open={vaultMenu}
        title="Vault is on"
        onClose={() => setVaultMenu(false)}
        footer={
          <button className="btn btn-soft btn-block" onClick={() => setVaultMenu(false)}>
            Close
          </button>
        }
      >
        <div className="list">
          <button className="row" onClick={() => { setVaultMenu(false); markLocked(); window.location.reload() }}>
            <span className="tile">
              <Icon name="lock" size={17} />
            </span>
            <div className="row-main">
              <p className="row-title">Lock now</p>
              <p className="row-sub">Ask for the PIN again straight away</p>
            </div>
          </button>
          <button className="row" onClick={() => { setVaultMenu(false); setVaultChange(true) }}>
            <span className="tile">
              <Icon name="edit" size={17} />
            </span>
            <div className="row-main">
              <p className="row-title">Change PIN</p>
            </div>
          </button>
          <button
            className="row"
            onClick={async () => {
              if (!biometricSupported()) {
                toast('This browser cannot use device unlock')
                return
              }
              if (hasBiometric()) {
                clearBiometric()
                announceVaultChange()
                toast('Device unlock is off')
                return
              }
              const done = await registerBiometric()
              announceVaultChange()
              toast(done ? 'Fingerprint or face unlock is on' : 'Device unlock was not set up')
            }}
            type="button"
          >
            <span className="tile">
              <Icon name="shield" size={17} />
            </span>
            <div className="row-main">
              <p className="row-title">Fingerprint or face</p>
              <p className="row-sub">
                {hasBiometric()
                  ? 'On · tap to turn it off'
                  : biometricSupported()
                    ? 'Unlock the vault without the PIN'
                    : 'Not supported in this browser'}
              </p>
            </div>
            <span className={`badge ${hasBiometric() ? 'low' : ''}`}>
              {hasBiometric() ? 'ON' : 'OFF'}
            </span>
          </button>
        </div>
        <div className="field" style={{ marginTop: 12 }}>
          <label htmlFor="vault-timeout-edit">Auto-lock: {vault ? TIMEOUT_LABELS[vault.timeout] : ''}</label>
          <select
            id="vault-timeout-edit"
            className="select"
            value={vault?.timeout ?? 'immediately'}
            onChange={(event) => {
              setVaultTimeoutValue(event.target.value as VaultTimeout)
              setVaultTimeout(event.target.value as VaultTimeout)
              announceVaultChange()
              toast('Auto-lock updated')
            }}
          >
            {(Object.keys(TIMEOUT_LABELS) as VaultTimeout[]).map((value) => (
              <option key={value} value={value}>
                {TIMEOUT_LABELS[value]}
              </option>
            ))}
          </select>
        </div>
        <button
          className="btn btn-danger btn-block btn-sm"
          style={{ marginTop: 12 }}
          onClick={async () => {
            const ok = await askConfirm({
              title: 'Turn the vault off?',
              body: 'The PIN is removed. Your data stays on this device either way.',
              confirmLabel: 'Turn off',
            })
            if (!ok) return
            clearVault()
            announceVaultChange()
            setVaultMenu(false)
            toast('Vault is off')
          }}
        >
          Turn vault off
        </button>
      </Sheet>

      <Sheet
        open={vaultChange}
        title="Change the PIN"
        onClose={() => setVaultChange(false)}
        footer={
          <button
            className="btn btn-primary btn-block"
            onClick={async () => {
              if (newPin.length < 4) {
                toast('Use at least 4 digits')
                return
              }
              const result = await changePin(oldPin, newPin)
              if (result === 'ok') {
                setVaultChange(false)
                setOldPin('')
                setNewPin('')
                toast('PIN changed')
              } else {
                toast('That is not your current PIN')
              }
            }}
          >
            Save
          </button>
        }
      >
        <div className="field">
          <label htmlFor="vault-current">Current PIN</label>
          <input
            id="vault-current"
            className="input"
            type="password"
            inputMode="numeric"
            maxLength={8}
            value={oldPin}
            onChange={(event) => setOldPin(event.target.value.replace(/\D/g, ''))}
          />
        </div>
        <div className="field">
          <label htmlFor="vault-next">New 4 to 8 digit PIN</label>
          <input
            id="vault-next"
            className="input"
            type="password"
            inputMode="numeric"
            maxLength={8}
            value={newPin}
            onChange={(event) => setNewPin(event.target.value.replace(/\D/g, ''))}
          />
        </div>
      </Sheet>

      <Sheet
        open={backupSheet === 'export'}
        title="Export backup"
        onClose={() => {
          setBackupSheet(null)
          setBackupPassword('')
          setBackupError('')
        }}
      >
        <p className="tiny">
          Add a password to encrypt the backup file. You need the same password to import it. Leave
          it empty to export a plain file that anyone can read.
        </p>
        <div className="card" style={{ padding: 12, boxShadow: 'none', background: 'var(--surface-2)' }}>
          <p className="tiny" style={{ color: 'var(--ink)' }}>
            {exportEstimate
              ? `Estimated size: about ${formatBytes(exportEstimate.bytes)} · ${
                  exportEstimate.files
                } file${exportEstimate.files === 1 ? '' : 's'}${
                  includeFiles ? '' : ' (files not included)'
                }`
              : 'Working out the backup size…'}
          </p>
          <p className="tiny" style={{ marginTop: 4 }}>
            Large backups with many photos can take a few seconds to pack.
          </p>
        </div>
        <div className="field">
          <label htmlFor="backup-export-pass">Backup password (optional)</label>
          <input
            id="backup-export-pass"
            className="input"
            type="password"
            autoComplete="new-password"
            placeholder="At least 6 characters"
            value={backupPassword}
            onChange={(event) => {
              setBackupPassword(event.target.value)
              setBackupError('')
            }}
          />
        </div>
        {backupError ? (
          <p className="tiny" style={{ color: 'var(--danger)' }}>
            {backupError}
          </p>
        ) : null}
        <div style={{ display: 'grid', gap: 8, marginTop: 12 }}>
          <button
            className="btn btn-accent btn-block"
            disabled={busy === 'export'}
            onClick={() => {
              if (backupPassword.length < 6) {
                setBackupError('Use at least 6 characters for the password.')
                return
              }
              void exportData(backupPassword)
            }}
          >
            <Icon name="lock" size={17} />{' '}
            {busy === 'export' ? 'Encrypting…' : 'Encrypt & Export'}
          </button>
          <button
            className="btn btn-soft btn-block"
            disabled={busy === 'export'}
            onClick={() => void exportData('')}
          >
            {busy === 'export' ? 'Exporting…' : 'Export without a password'}
          </button>
        </div>
      </Sheet>

      <Sheet
        open={backupSheet === 'import'}
        title="Unlock backup"
        onClose={() => {
          setBackupSheet(null)
          setBackupPassword('')
          setBackupError('')
          setPendingImportText('')
        }}
      >
        <p className="tiny">This backup file is encrypted. Enter the password you used when you exported it.</p>
        <div className="field">
          <label htmlFor="backup-import-pass">Backup password</label>
          <input
            id="backup-import-pass"
            className="input"
            type="password"
            autoComplete="off"
            value={backupPassword}
            onChange={(event) => {
              setBackupPassword(event.target.value)
              setBackupError('')
            }}
          />
        </div>
        {backupError ? (
          <p className="tiny" style={{ color: 'var(--danger)' }}>
            {backupError}
          </p>
        ) : null}
        <button
          className="btn btn-primary btn-block"
          style={{ marginTop: 12 }}
          disabled={busy === 'preview' || !backupPassword}
          onClick={() => void showImportPreview(pendingImportText, backupPassword)}
        >
          {busy === 'preview' ? 'Unlocking…' : 'Unlock & Preview'}
        </button>
      </Sheet>

      <Sheet
        open={backupSheet === 'preview'}
        title="Import backup"
        onClose={() => {
          setBackupSheet(null)
          setImportPreview(null)
          setPendingImportText('')
          setPendingImportPassword('')
        }}
        footer={
          <>
            <button
              className="btn btn-soft btn-block"
              type="button"
              onClick={() => {
                setBackupSheet(null)
                setImportPreview(null)
                setPendingImportText('')
                setPendingImportPassword('')
              }}
            >
              Cancel
            </button>
            <button
              className="btn btn-danger btn-block"
              type="button"
              disabled={busy === 'import'}
              onClick={() => void runImport(pendingImportText, pendingImportPassword, true)}
            >
              {busy === 'import' ? 'Importing…' : 'Replace device data'}
            </button>
          </>
        }
      >
        {importPreview ? (
          <div style={{ display: 'grid', gap: 10 }}>
            <p className="tiny">
              {importPreview.source === 'android' ? 'Android app backup' : 'Website backup'}
              {importPreview.exportedAt
                ? ` · ${new Date(importPreview.exportedAt).toLocaleString([], {
                    dateStyle: 'medium',
                    timeStyle: 'short',
                  })}`
                : ''}
            </p>
            <div className="card" style={{ padding: 12, boxShadow: 'none', background: 'var(--surface-2)' }}>
              <p style={{ fontSize: 13, fontWeight: 700 }}>
                {importPreview.total} item{importPreview.total === 1 ? '' : 's'} ·{' '}
                {importPreview.fileCount} file{importPreview.fileCount === 1 ? '' : 's'}
                {importPreview.fileCount ? ` (${formatBytes(importPreview.fileBytes)})` : ''}
              </p>
              {importPreview.rows.length ? (
                <div style={{ display: 'grid', gap: 3, marginTop: 8 }}>
                  {importPreview.rows.map((row) => (
                    <div
                      key={row.label}
                      style={{ display: 'flex', justifyContent: 'space-between', gap: 10 }}
                    >
                      <span className="tiny" style={{ color: 'var(--ink-2)' }}>
                        {row.label}
                      </span>
                      <b style={{ fontSize: 12.5 }}>{row.count}</b>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="tiny" style={{ marginTop: 6 }}>
                  This backup has no items in it.
                </p>
              )}
            </div>
            <p className="tiny" style={{ color: 'var(--danger)' }}>
              Importing replaces everything now on this device with this backup. Export a backup
              first if you are not sure.
            </p>
          </div>
        ) : null}
      </Sheet>

      <Sheet open={about} title="About" onClose={() => setAbout(false)}>
        <p className="tiny">CBL Life Manager · web version 1.0</p>
        <p style={{ fontSize: 14, lineHeight: 1.6 }}>
          A private life manager for tasks, notes, calendar, routines, khata, documents and the
          personal things you should not have to hunt for. Your data is stored on your device first;
          nothing is sent anywhere unless you sign in and choose to sync.
        </p>
        <p className="tiny">
          {counts} items on this device · {visibleDocCount(state, openedFolders)} files
        </p>
        <Link className="btn btn-soft btn-block btn-sm" to="/privacy" onClick={() => setAbout(false)}>
          <Icon name="shield" size={16} /> Privacy &amp; your data
        </Link>
        <a
          className="btn btn-soft btn-block btn-sm"
          href="https://github.com/bilalaiagentautopilot/cbl-life-manager/issues"
          target="_blank"
          rel="noreferrer"
        >
          Help &amp; feedback
        </a>
        <a
          className="btn btn-soft btn-block btn-sm"
          href="https://firebase.google.com/docs/firestore/quotas"
          target="_blank"
          rel="noreferrer"
        >
          Firebase free-tier limits
        </a>
      </Sheet>
    </div>
  )
}
