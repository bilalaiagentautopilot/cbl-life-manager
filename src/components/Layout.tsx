import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { Icon, type IconName } from './Icon'
import { CommandPalette } from './CommandPalette'
import { useStore } from '../lib/store'
import { daysBetween, todayKey } from '../lib/dates'
import { PAGE_BY_PATH, openPalette, tabTitle } from '../lib/pages'
import { firebaseConfigured, watchCloudUser, type CloudUser } from '../lib/firebase'
import { subscribePageAction, type PageAction } from '../lib/pageAction'

/** The APK's bottom bar: Home · Tracker · Events · Tasks · My Self. */
const TABS: { to: string; label: string; icon: IconName }[] = [
  { to: '/', label: 'Home', icon: 'home' },
  { to: '/tracker', label: 'Tracker', icon: 'tracker' },
  { to: '/events', label: 'Events', icon: 'events' },
  { to: '/tasks', label: 'Tasks', icon: 'tasks' },
  { to: '/self', label: 'My Self', icon: 'profile' },
]

interface MenuItem {
  to: string
  label: string
  icon: IconName
}

interface MenuSection {
  key: string
  label: string
  icon: IconName
  items: MenuItem[]
}

/**
 * Wide screens get four sections in the side menu. The pages inside the open
 * section sit in the top bar as tabs, so the side menu stays short and calm.
 */
const SECTIONS: MenuSection[] = [
  {
    key: 'Daily',
    label: 'Daily',
    icon: 'home',
    items: [
      { to: '/', label: 'Home', icon: 'home' },
      { to: '/tracker', label: 'Daily Tracker', icon: 'tracker' },
      { to: '/tasks', label: 'Tasks & Routine', icon: 'tasks' },
      { to: '/routines', label: 'Routines', icon: 'repeat' },
    ],
  },
  {
    key: 'Plan',
    label: 'Plan',
    icon: 'calendar',
    items: [
      { to: '/events', label: 'Events', icon: 'events' },
      { to: '/calendar', label: 'Calendar', icon: 'calendar' },
      { to: '/notes', label: 'Notes', icon: 'note' },
      { to: '/documents', label: 'Documents', icon: 'folder' },
    ],
  },
  {
    key: 'Money',
    label: 'Money',
    icon: 'wallet',
    items: [
      { to: '/khata', label: 'Khata', icon: 'wallet' },
      { to: '/expenses', label: 'Expenses', icon: 'currency' },
      { to: '/khata/statement', label: 'Statement', icon: 'currency' },
      { to: '/report', label: 'Monthly Report', icon: 'goal' },
    ],
  },
  {
    key: 'You',
    label: 'You',
    icon: 'profile',
    items: [
      { to: '/self', label: 'My Self', icon: 'profile' },
      { to: '/last-meet', label: 'Last Meet', icon: 'heart' },
      { to: '/search', label: 'Search', icon: 'search' },
      { to: '/trash', label: 'Recycle bin', icon: 'trash' },
    ],
  },
]

/** The section that owns this path. Exact pages win over prefix matches. */
function sectionOf(path: string): MenuSection | undefined {
  for (const section of SECTIONS) {
    if (section.items.some((item) => item.to === path)) return section
  }
  return SECTIONS.find((section) =>
    section.items.some((item) => path.startsWith(`${item.to}/`)),
  )
}

/** One tab is on: the exact page if it has a tab, else the closest parent. */
function tabOn(item: MenuItem, path: string, items: MenuItem[]): boolean {
  if (items.some((other) => other.to === path)) return item.to === path
  return path === item.to || path.startsWith(`${item.to}/`)
}

export function Layout() {
  const location = useLocation()
  const navigate = useNavigate()
  const { state } = useStore()
  const path = location.pathname
  const home = path === '/'
  const header = PAGE_BY_PATH[path]
  // Bottom-bar tabs are roots. Every other screen gets a Back button on top.
  const rootTab = !header || ['/', '/tracker', '/events', '/tasks', '/self'].includes(path)
  const section = sectionOf(path)
  const tabs = section?.items ?? []
  const [action, setAction] = useState<PageAction | null>(null)
  const [account, setAccount] = useState<CloudUser | null>(null)

  // The tab title comes from the same list as the top bar, so the two cannot drift.
  useEffect(() => {
    document.title = tabTitle(path)
  }, [path])

  // The desktop Home fills one screen; this class lets the shell lock its height.
  useEffect(() => {
    document.body.classList.toggle('is-home', path === '/')
  }, [path])

  // The open screen sets its main action for the wide-screen title bar.
  useEffect(() => subscribePageAction(setAction), [])

  useEffect(() => {
    if (!firebaseConfigured) return
    let stop = () => {}
    void watchCloudUser(setAccount).then((fn) => {
      stop = fn
    })
    return () => stop()
  }, [])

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
          <div className="side-label">Sections</div>
          {SECTIONS.map((item) => {
            const on = section?.key === item.key
            const dot =
              (item.key === 'Money' && khataDue) || (item.key === 'You' && soonExpiry)
            return (
              <Link
                key={item.key}
                to={item.items[0].to}
                className={`sideitem ${on ? 'on' : ''}`}
                aria-current={on ? 'page' : undefined}
              >
                <Icon name={item.icon} size={18} />
                {item.label}
                {dot ? (
                  <span
                    className="nav-dot"
                    role="img"
                    aria-label="Khata due or a document is expiring soon"
                    title="Khata due or a document is expiring soon"
                  />
                ) : null}
              </Link>
            )
          })}
        </div>
        <div className="side-foot">
          <NavLink
            to="/settings"
            className={({ isActive }) => `sideitem side-settings ${isActive ? 'on' : ''}`}
          >
            <Icon name="settings" size={18} />
            Settings
          </NavLink>
          <Link className="side-account" to="/settings">
            <span className="side-avatar">
              {account ? (
                (account.name || account.email || 'G').slice(0, 1).toUpperCase()
              ) : (
                <Icon name={firebaseConfigured ? 'user' : 'lock'} size={15} />
              )}
            </span>
            <span className="side-account-text">
              <b>
                {account
                  ? account.name || account.email
                  : firebaseConfigured
                    ? 'Sign in with Google'
                    : 'Local only'}
              </b>
              <span>
                {account
                  ? 'Sync and Drive backup'
                  : firebaseConfigured
                    ? 'One tap · no password'
                    : 'Data stays on this device'}
              </span>
            </span>
          </Link>
          <span className="side-ver">CBL Life Manager · v1.0.0</span>
          {pending ? (
            <span className="sync-chip" title="Changes made after the last sync">
              {pending} change{pending === 1 ? '' : 's'} waiting to sync
            </span>
          ) : null}
        </div>
      </aside>

      <header className={`topbar ${home ? 'topbar-home' : ''}`}>
        <div className="topbar-row">
          {!rootTab ? (
            <button
              className="icon-btn"
              onClick={() => (window.history.length > 1 ? navigate(-1) : navigate('/'))}
              aria-label="Back"
            >
              <Icon name="back" size={21} />
            </button>
          ) : null}
          <h1 className="topbar-title">
            {header?.title ?? 'CBL Life Manager'}
            {header?.subtitle ? <span className="topbar-sub">{header.subtitle}</span> : null}
          </h1>
          {action ? (
            <button className="btn btn-accent btn-sm topbar-action" onClick={action.onClick} type="button">
              <Icon name={action.icon} size={17} />
              {action.label}
            </button>
          ) : null}
          <Link className="icon-btn" to="/search" aria-label="Search">
            <Icon name="search" size={20} />
          </Link>
          <Link className="icon-btn" to="/self" aria-label="My Self">
            <Icon name="profile" size={20} />
          </Link>
        </div>
        {tabs.length ? (
          <nav className="sectabs" aria-label={`${section?.label} pages`}>
            {tabs.map((item) => {
              const on = tabOn(item, path, tabs)
              return (
                <Link
                  key={item.to}
                  to={item.to}
                  className={`sectab ${on ? 'on' : ''}`}
                  aria-current={on ? 'page' : undefined}
                >
                  <Icon name={item.icon} size={15} />
                  {item.label}
                </Link>
              )
            })}
          </nav>
        ) : null}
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
