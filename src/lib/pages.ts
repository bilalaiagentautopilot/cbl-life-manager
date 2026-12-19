/** One list of pages: the menu, the top bar and the shortcut palette all read it. */
export interface PageInfo {
  path: string
  title: string
  subtitle?: string
  group: string
}

export const PAGES: PageInfo[] = [
  { path: '/', title: 'Home', subtitle: 'Today at a glance', group: 'Daily' },
  { path: '/tracker', title: 'Daily Tracker', subtitle: 'Habits and routines, day by day', group: 'Daily' },
  { path: '/tracker/insights', title: 'Habit Insights', subtitle: 'Done days, missed days and streaks', group: 'Daily' },
  { path: '/tasks', title: 'Tasks & Routine', subtitle: 'Your tasks and routines, side by side', group: 'Daily' },
  { path: '/routines', title: 'Routine', subtitle: 'Daily, weekly and monthly routines', group: 'Daily' },
  { path: '/routines/settings', title: 'Routine Settings', subtitle: 'Day-wise daily routines', group: 'Daily' },
  { path: '/events', title: 'Events', subtitle: 'Your calendar at a glance', group: 'Plan' },
  { path: '/events/alerts', title: 'Alerts & Notifications', subtitle: 'Each event has its own alert rule', group: 'Plan' },
  { path: '/calendar', title: 'Calendar', subtitle: 'Events, tasks and routines, day by day', group: 'Plan' },
  { path: '/notes', title: 'Notes', subtitle: 'Quick thoughts and longer writing', group: 'Plan' },
  { path: '/documents', title: 'Documents', subtitle: 'Papers, scans and photos on this phone', group: 'Plan' },
  { path: '/khata', title: 'Khata', subtitle: 'Who owes what', group: 'Money' },
  { path: '/expenses', title: 'Expenses', subtitle: 'What you spend and receive', group: 'Money' },  { path: '/khata/statement', title: 'Statement', subtitle: 'Month by month', group: 'Money' },
  { path: '/report', title: 'Monthly Report', subtitle: 'One month of habits, routines, tasks, events and khata', group: 'Money' },
  { path: '/self', title: 'My Self', subtitle: 'Your details and your khata', group: 'You' },
  { path: '/last-meet', title: 'Last Meet', subtitle: 'People, last topic and meet history', group: 'You' },
  { path: '/search', title: 'Search', subtitle: 'Find anything, anywhere', group: 'You' },
  { path: '/trash', title: 'Recycle bin', subtitle: 'Deleted items, kept for 30 days', group: 'You' },
  { path: '/settings', title: 'Profile & Settings', subtitle: 'Account, backup and app tools', group: 'You' },
  { path: '/share', title: 'Shared to you', subtitle: 'Save a shared item as a note, task or event', group: 'You' },
  { path: '/privacy', title: 'Privacy & your data', subtitle: 'What stays on this device', group: 'You' },
]

export const PAGE_BY_PATH: Record<string, PageInfo> = Object.fromEntries(
  PAGES.map((page) => [page.path, page]),
)

/** `Home · CBL Life Manager` for the browser tab. */
export function tabTitle(path: string): string {
  const page = PAGE_BY_PATH[path]
  return page ? `${page.title} · CBL Life Manager` : 'CBL Life Manager'
}

/** Opens the shortcut palette from anywhere, e.g. the side menu button. */
export function openPalette(): void {
  window.dispatchEvent(new CustomEvent('cbl:palette'))
}
