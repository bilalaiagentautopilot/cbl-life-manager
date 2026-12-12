import { useEffect, useState } from 'react'
import { Route, Routes } from 'react-router-dom'
import { Layout } from './components/Layout'
import { Icon } from './components/Icon'
import { VaultGate } from './components/VaultGate'
import { CallMeOverlay } from './components/CallMeOverlay'
import { Tour } from './components/Tour'
import { ConfirmHost } from './components/Confirm'
import { useStore } from './lib/store'
import { useAlertRules, useReminders } from './lib/notifications'
import { maybeDailySnapshot } from './lib/snapshots'
import Home from './pages/Home'
import Tasks from './pages/Tasks'
import Tracker from './pages/Tracker'
import Events from './pages/Events'
import Calendar from './pages/Calendar'
import Routines from './pages/Routines'
import RoutineSettings from './pages/RoutineSettings'
import Notes from './pages/Notes'
import Khata from './pages/Khata'
import Expenses from './pages/Expenses'
import Share from './pages/Share'
import Statement from './pages/Statement'
import Documents from './pages/Documents'
import Self from './pages/Self'
import Settings from './pages/Settings'
import Search from './pages/Search'
import Insights from './pages/Insights'
import Report from './pages/Report'
import Trash from './pages/Trash'
import AlertHub from './pages/AlertHub'
import NotFound from './pages/NotFound'

function OfflineBanner() {
  const [online, setOnline] = useState(() => navigator.onLine)

  useEffect(() => {
    const up = () => setOnline(true)
    const down = () => setOnline(false)
    window.addEventListener('online', up)
    window.addEventListener('offline', down)
    return () => {
      window.removeEventListener('online', up)
      window.removeEventListener('offline', down)
    }
  }, [])

  if (online) return null
  // Fixed, so the page does not jump down when the bar appears.
  return (
    <div className="offline-bar" role="status">
      Offline — everything still works, your data stays on this device.
    </div>
  )
}

export default function App() {
  const { state, ready, toasts, dismissToast } = useStore()
  const theme = state.settings.theme

  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: dark)')
    const apply = () => {
      const dark = theme === 'dark' || (theme === 'system' && media.matches)
      document.documentElement.dataset.theme = dark ? 'dark' : 'light'
      const meta = document.querySelector('meta[name="theme-color"]')
      if (meta) meta.setAttribute('content', dark ? '#041C1B' : '#063231')
    }
    apply()
    if (theme === 'system') {
      media.addEventListener('change', apply)
      return () => media.removeEventListener('change', apply)
    }
    return undefined
  }, [theme])

  useEffect(() => {
    if (ready) maybeDailySnapshot(state)
    // Only once per session load; the helper itself keeps one per day.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready])

  useReminders(state, ready)
  useAlertRules(state, ready)

  if (!ready) {
    return (
      <div className="app" style={{ display: 'grid', placeItems: 'center', minHeight: '100dvh' }}>
        <div className="empty">
          <span className="empty-icon" style={{ width: 64, height: 64, borderRadius: 22 }}>
            <Icon name="lock" size={30} />
          </span>
          <b>CBL Life Manager</b>
          <span>Opening your private space…</span>
        </div>
      </div>
    )
  }

  return (
    <VaultGate>
      <CallMeOverlay />
      <Tour />
      <ConfirmHost />
      <div className="app">
        <OfflineBanner />
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Home />} />
            <Route path="tracker" element={<Tracker />} />
            <Route path="tracker/insights" element={<Insights />} />
            <Route path="events" element={<Events />} />
            <Route path="events/alerts" element={<AlertHub />} />
            <Route path="tasks" element={<Tasks />} />
            <Route path="routines" element={<Routines />} />
            <Route path="routines/settings" element={<RoutineSettings />} />
            <Route path="notes" element={<Notes />} />
            <Route path="khata" element={<Khata />} />
            <Route path="khata/statement" element={<Statement />} />
            <Route path="expenses" element={<Expenses />} />
            <Route path="share" element={<Share />} />
            <Route path="documents" element={<Documents />} />
            <Route path="self" element={<Self />} />
            <Route path="settings" element={<Settings />} />
            <Route path="search" element={<Search />} />
            <Route path="calendar" element={<Calendar />} />
            <Route path="report" element={<Report />} />
            <Route path="trash" element={<Trash />} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Routes>
        <div className="toasts" role="status" aria-live="polite">
          {toasts.map((toast) => (
            <div key={toast.id} className="toast" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
              <span style={{ flex: 1, textAlign: 'left' }}>{toast.message}</span>
              {toast.action ? (
                <button
                  onClick={() => {
                    toast.action?.run()
                    dismissToast(toast.id)
                  }}
                  style={{
                    border: 0,
                    background: 'transparent',
                    color: 'inherit',
                    font: 'inherit',
                    fontWeight: 700,
                    padding: 0,
                    cursor: 'pointer',
                    textDecoration: 'underline',
                  }}
                >
                  {toast.action.label}
                </button>
              ) : (
                <button
                  onClick={() => dismissToast(toast.id)}
                  aria-label="Dismiss"
                  style={{
                    border: 0,
                    background: 'transparent',
                    color: 'inherit',
                    font: 'inherit',
                    padding: 0,
                    cursor: 'pointer',
                    opacity: 0.8,
                  }}
                >
                  ×
                </button>
              )}
            </div>
          ))}
        </div>
      </div>
    </VaultGate>
  )
}
