import { useEffect, useRef, type ReactNode } from 'react'
import { Icon, type IconName } from './Icon'

export function Sheet({
  open,
  title,
  onClose,
  children,
  footer,
}: {
  open: boolean
  title: string
  onClose: () => void
  children: ReactNode
  footer?: ReactNode
}) {
  const panel = useRef<HTMLDivElement>(null)
  const returnTo = useRef<HTMLElement | null>(null)

  // During render the opening button still holds focus, so save it here.
  if (open && !returnTo.current) {
    returnTo.current = document.activeElement as HTMLElement | null
  }

  useEffect(() => {
    if (!open) return
    const opener = returnTo.current
    const node = panel.current
    document.body.classList.add('sheet-open')
    const previous = document.body.style.overflow
    document.body.style.overflow = 'hidden'

    const focusables = () => {
      if (!node) return [] as HTMLElement[]
      return Array.from(
        node.querySelectorAll<HTMLElement>(
          'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
        ),
      ).filter((element) => element.offsetParent !== null)
    }

    // Move focus into the sheet: the first field if there is one, else the panel.
    const timer = window.setTimeout(() => {
      const field = node?.querySelector<HTMLElement>('input, textarea, select')
      if (field) field.focus()
      else (focusables()[0] ?? node)?.focus()
    }, 40)

    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose()
        return
      }
      if (event.key !== 'Tab') return
      const list = focusables()
      if (!list.length) return
      const first = list[0]
      const last = list[list.length - 1]
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first.focus()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => {
      window.clearTimeout(timer)
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = previous
      document.body.classList.remove('sheet-open')
      // Hand focus back to the button that opened the sheet.
      if (opener && document.contains(opener)) opener.focus()
      returnTo.current = null
    }
  }, [open, onClose])

  if (!open) return null
  return (
    <>
      <div className="backdrop" onClick={onClose} />
      <div className="sheet" role="dialog" aria-modal="true" aria-label={title} ref={panel} tabIndex={-1}>
        <div className="sheet-grip" />
        <div className="sheet-head">
          <h2>{title}</h2>
          <button className="icon-btn" onClick={onClose} aria-label="Close">
            <Icon name="close" size={20} />
          </button>
        </div>
        <div className="sheet-body">{children}</div>
        {footer ? <div className="sheet-foot">{footer}</div> : null}
      </div>
    </>
  )
}

export function Empty({
  icon,
  title,
  hint,
  action,
}: {
  icon: IconName
  title: string
  hint: string
  action?: ReactNode
}) {
  return (
    <div className="empty">
      <span className="empty-icon">
        <Icon name={icon} size={24} />
      </span>
      <b>{title}</b>
      <span>{hint}</span>
      {action}
    </div>
  )
}

export function Segmented<T extends string>({
  value,
  options,
  onChange,
}: {
  value: T
  options: { value: T; label: string }[]
  onChange: (value: T) => void
}) {
  return (
    <div className="segmented">
      {options.map((option) => (
        <button
          key={option.value}
          className={option.value === value ? 'on' : ''}
          onClick={() => onChange(option.value)}
          type="button"
        >
          {option.label}
        </button>
      ))}
    </div>
  )
}

export function Check({
  on,
  onClick,
  label,
}: {
  on: boolean
  onClick: () => void
  label: string
}) {
  return (
    <button
      className={`check ${on ? 'on' : ''}`}
      onClick={onClick}
      aria-pressed={on}
      aria-label={label}
      type="button"
    >
      <Icon name="check" size={15} strokeWidth={3} />
    </button>
  )
}

export function Ring({ value, size = 76 }: { value: number; size?: number }) {
  const radius = (size - 9) / 2
  const circumference = 2 * Math.PI * radius
  const clamped = Math.max(0, Math.min(1, value))
  return (
    <div className="ring" style={{ width: size, height: size }}>
      <svg width={size} height={size}>
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          fill="none"
          stroke="rgba(255,255,255,0.18)"
          strokeWidth={7}
        />
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          fill="none"
          stroke="var(--accent)"
          strokeWidth={7}
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={circumference * (1 - clamped)}
        />
      </svg>
      <span className="ring-label">{Math.round(clamped * 100)}%</span>
    </div>
  )
}

export function Switch({ on, onChange, label }: { on: boolean; onChange: () => void; label: string }) {
  return (
    <button
      type="button"
      className={`switch ${on ? 'on' : ''}`}
      role="switch"
      aria-checked={on}
      aria-label={label}
      onClick={onChange}
    />
  )
}
