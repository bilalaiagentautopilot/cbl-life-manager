import { useEffect } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { Icon, type IconName } from './Icon'
import { CommandPalette } from './CommandPalette'
import { useStore } from '../lib/store'
import { daysBetween, todayKey } from '../lib/dates'
import { PAGE_BY_PATH, openPalette, tabTitle } from '../lib/pages'
import { firebaseConfigured } from '../lib/firebase'

/** The APK's bottom bar: Home · Tracker · Events · Tasks · My Self. */
const TABS: { to: string; label: string; icon: IconName }[] = [
  { to: '/', label: 'Home', icon: 'home' },
  { to: '/tracker', label: 'Tracker', icon: 'tracker' },
  { to: '/events', label: 'Events', icon: 'events' },
  { to: '/tasks', label: 'Tasks', icon: 'tasks' },
  { to: '/self', label: 'My Self', icon: 'profile' },
]

/** Wide screens (laptop, desktop) get this side menu instead of the bottom bar. */
const MENU: { label: string; items: { to: string; label: string; icon: IconName }[] }[] = [
  {
    label: 'Daily',
    items: [
      { to: '/', label: 'Home', icon: 'home' },
      { to: '/tracker', label: 'Daily Tracker', icon: 'tracker' },
      { to: '/tasks', label: 'Tasks & Routine', icon: 'tasks' },
      { to: '/routines', label: 'Routines', icon: 'repeat' },
    ],
  },
  {
    label: 'Plan',
    items: [
      { to: '/events', label: 'Events', icon: 'events' },
      { to: '/calendar', label: 'Calendar', icon: 'calendar' },
      { to: '/notes', label: 'Notes', icon: 'note' },
      { to: '/documents', label: 'Documents', icon: 'folder' },
    ],
  },
  {
    label: 'Money',
    items: [
      { to: '/khata', label: 'Khata', icon: 'wallet' },
      { to: '/expenses', label: 'Expenses', icon: 'currency' },      { to: '/khata/statement', label: 'Statement', icon: 'currency' },
      { to: '/report', label: 'Monthly Report', icon: 'goal' },
    ],
  },
  {
    label: 'You',
    items: [
      { to: '/self', label: 'My Self', icon: 'profile' },
      { to: '/search', label: 'Search', icon: 'search' },
      { to: '/trash', label: 'Recycle bin', icon: 'trash' },
      { to: '/settings', label: 'Settings', icon: 'settings' },
    ],
  },
]

export function Layout() {
  const location = useLocation()
  const navigate = useNavigate()
  const { state } = useStore()
  const path = location.pathname
  const home = path === '/'
  const header = PAGE_BY_PATH[path]

  // The tab title comes from the same list as the top bar, so the two cannot drift.
  useEffect(() => {
    document.title = tabTitle(path)
  }, [path])

  // Changes made after the last sync wait on this device. Read here, so the
  // number is fresh each time the page draws.
  let pending = 0
  if (firebaseConfigured) {
    try {
      const lastSync = Number(localStorage.getItem('cbl:lastSync') ?? 0)
      pending = Object.values(state.syncMeta).filter((at) => at > lastSync).length
    } catch {
      pending = 0
    }
  }

  const khataDue = state.khata.some((entry) => entry.due && entry.due <= todayKey())
  const soonExpiry = state.expiry.some((item) => {
    const away = daysBetween(todayKey(), item.date)
    return away >= 0 && away <= 7
  })

  return (
    <>
      <a className="skip-link" href="#main">
        Skip to content
      </a>
      <aside className="sidebar" aria-label="Main menu">
        <Link className="brand" to="/">
          <span className="brand-mark">CBL</span>
          <span className="brand-text">
            <b>CBL Life Manager</b>
            <span>Private · offline-first</span>
          </span>
        </Link>
        <button className="side-search" type="button" onClick={openPalette}>
          <Icon name="search" size={17} />
          <span>Go to a screen…</span>
          <kbd className="side-kbd">Ctrl K</kbd>
        </button>
        <div className="side-scroll">
          {MENU.map((group) => (
            <div key={group.label} className="side-group">
              <div className="side-label">{group.label}</div>
              {group.items.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.to === '/'}
                  className={({ isActive }) => `sideitem ${isActive ? 'on' : ''}`}
                >
                  <Icon name={item.icon} size={18} />
                  {item.label}
                  {item.to === '/self' && (khataDue || soonExpiry) ? (
                    <span
                      className="nav-dot"
                      role="img"
                      aria-label="Khata due or a document is expiring soon"
                      title="Khata due or a document is expiring soon"
                    />
                  ) : null}
                </NavLink>
              ))}
            </div>
          ))}
        </div>
        <div className="side-foot">
          CBL Life Manager · v1.0.0 · data stays on this device
          {pending ? (
            <span className="sync-chip" title="Changes made after the last sync">
              {pending} change{pending === 1 ? '' : 's'} waiting to sync
            </span>
          ) : null}
        </div>
      </aside>

      <header className={`topbar ${home ? 'topbar-home' : ''}`}>
        {!header ? (
          <button className="icon-btn" onClick={() => navigate(-1)} aria-label="Back">
            <Icon name="back" size={21} />
          </button>
        ) : null}
        <h1 className="topbar-title">
          {header?.title ?? 'CBL Life Manager'}
          {header?.subtitle ? <span className="topbar-sub">{header.subtitle}</span> : null}
        </h1>
        <Link className="icon-btn" to="/search" aria-label="Search">
          <Icon name="search" size={20} />
        </Link>
        <Link className="icon-btn" to="/self" aria-label="My Self">
          <Icon name="profile" size={20} />
        </Link>
      </header>

      <main id="main" tabIndex={-1}>
        <Outlet />
      </main>

      <nav className="bottomnav">
        {TABS.map((tab) => (
          <NavLink
            key={tab.to}
            to={tab.to}
            className={({ isActive }) => `navitem ${isActive ? 'on' : ''}`}
            end={tab.to === '/'}
          >
            <Icon name={tab.icon} size={22} />
            {tab.label}
            {tab.to === '/self' && (khataDue || soonExpiry) ? (
              <span
                className="nav-dot"
                role="img"
                aria-label="Khata due or a document is expiring soon"
                title="Khata due or a document is expiring soon"
              />
            ) : null}
          </NavLink>
        ))}
      </nav>
      <CommandPalette />
    </>
  )
}
