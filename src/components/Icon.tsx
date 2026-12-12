import { androidIcons, type AndroidPath } from './androidIcons'

export type IconName =
  | 'home'
  | 'tracker'
  | 'events'
  | 'calendar'
  | 'tasks'
  | 'repeat'
  | 'profile'
  | 'user'
  | 'plus'
  | 'search'
  | 'settings'
  | 'note'
  | 'wallet'
  | 'currency'
  | 'folder'
  | 'bell'
  | 'notification'
  | 'chevron'
  | 'chevron-left'
  | 'chevron-right'
  | 'chevron-down'
  | 'back'
  | 'close'
  | 'trash'
  | 'edit'
  | 'pin'
  | 'star'
  | 'goal'
  | 'target'
  | 'download'
  | 'upload'
  | 'share'
  | 'cloud'
  | 'sync'
  | 'sun'
  | 'moon'
  | 'lock'
  | 'shield'
  | 'clock'
  | 'check'
  | 'alert'
  | 'sos'
  | 'file'
  | 'attachment'
  | 'image'
  | 'camera'
  | 'heart'
  | 'call'
  | 'phone'
  | 'qr'
  | 'cake'
  | 'email'
  | 'wifi-off'

/** Semantic name → the APK's own drawable, so glyphs match the phone app. */
const ALIAS: Partial<Record<IconName, keyof typeof androidIcons>> = {
  home: 'home',
  tracker: 'tracker',
  events: 'events',
  calendar: 'events',
  tasks: 'tasks',
  repeat: 'repeat',
  profile: 'profile',
  user: 'profile',
  plus: 'add',
  search: 'search',
  settings: 'settings',
  note: 'notes',
  wallet: 'currency',
  currency: 'currency',
  bell: 'notification',
  notification: 'notification',
  back: 'back',
  star: 'cat_star',
  goal: 'goals',
  target: 'goals',
  share: 'share',
  cloud: 'sync',
  sync: 'sync',
  lock: 'lock',
  file: 'attachment_file',
  attachment: 'attachment_file',
  image: 'attachment_image',
  camera: 'camera',
  call: 'call',
  phone: 'call',
  qr: 'qr_code',
  cake: 'cake',
  email: 'email',
  sos: 'sos',
  alert: 'sos',
  'chevron-left': 'chevron_left',
  'chevron-right': 'chevron_right',
  'chevron-down': 'chevron_down',
}

/** Stroke glyphs for the few actions Android renders with text, not an icon. */
const STROKE: Partial<Record<IconName, string>> = {
  chevron: 'M9 6l6 6-6 6',
  close: 'M6 6l12 12M18 6L6 18',
  trash: 'M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6',
  edit: 'M4 20h4L19 9a2.5 2.5 0 0 0-3.5-3.5L4 16.5z',
  pin: 'M9 3h6l-1 7 4 4H6l4-4zM12 14v7',
  download: 'M12 3v12M7 10l5 5 5-5M4 21h16',
  upload: 'M12 21V9M7 14l5-5 5 5M4 3h16',
  sun: 'M12 17a5 5 0 1 0 0-10 5 5 0 0 0 0 10zM12 1v2M12 21v2M4.2 4.2l1.4 1.4M18.4 18.4l1.4 1.4M1 12h2M21 12h2M4.2 19.8l1.4-1.4M18.4 5.6l1.4-1.4',
  moon: 'M21 13A9 9 0 1 1 11 3a7 7 0 0 0 10 10z',
  shield: 'M12 3l8 3v6c0 5-3.4 8.2-8 9-4.6-.8-8-4-8-9V6z',
  clock: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2',
  check: 'M5 13l4 4L19 7',
  folder: 'M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z',
  heart: 'M12 20s-7-4.6-7-9.5A4.5 4.5 0 0 1 12 7a4.5 4.5 0 0 1 7 3.5C19 15.4 12 20 12 20z',
  'wifi-off':
    'M2 2l20 20M8.5 15.5a5 5 0 0 1 7 0M5 12a11 11 0 0 1 4-2.5M2 8.5a16 16 0 0 1 4-2.2M15 5.7a16 16 0 0 1 7 2.8M12 19h.01',
}

function fillProps(path: AndroidPath) {
  return {
    d: path.d,
    fillRule: path.evenOdd ? ('evenodd' as const) : ('nonzero' as const),
    clipRule: path.evenOdd ? ('evenodd' as const) : ('nonzero' as const),
  }
}

export function Icon({
  name,
  size = 22,
  strokeWidth = 2,
  className,
  title,
  fill: _fill,
}: {
  name: IconName
  size?: number
  strokeWidth?: number
  className?: string
  title?: string
  /** Kept for callers that ask for a filled glyph; drawables are already filled. */
  fill?: boolean
}) {
  const android = ALIAS[name]
  const paths = android ? androidIcons[android] : undefined

  if (paths) {
    return (
      <svg
        className={className}
        width={size}
        height={size}
        viewBox="0 0 24 24"
        fill="currentColor"
        aria-hidden={title ? undefined : true}
        role={title ? 'img' : undefined}
        focusable="false"
      >
        {title ? <title>{title}</title> : null}
        {paths.map((path, index) => (
          <path key={index} {...fillProps(path)} />
        ))}
      </svg>
    )
  }

  return (
    <svg
      className={className}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden={title ? undefined : true}
      role={title ? 'img' : undefined}
      focusable="false"
    >
      {title ? <title>{title}</title> : null}
      <path d={STROKE[name] ?? STROKE.chevron!} />
    </svg>
  )
}
