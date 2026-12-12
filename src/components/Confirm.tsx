import { useEffect, useState } from 'react'
import { Sheet } from './ui'

export interface AskOptions {
  title: string
  body?: string
  confirmLabel?: string
  cancelLabel?: string
  /** Paints the confirm button red. Use it for a step that deletes data. */
  danger?: boolean
}

type Pending = AskOptions & { resolve: (ok: boolean) => void }

let openConfirm: ((pending: Pending) => void) | null = null

/**
 * Asks before a step that cannot be undone. It shows the app's own sheet, not
 * the browser's grey box, so the question looks the same on a phone and on a
 * laptop. `await` the answer: true means the user agreed.
 */
export function askConfirm(options: AskOptions): Promise<boolean> {
  return new Promise((resolve) => {
    // Without the host mounted, fall back to the browser box instead of hanging.
    if (openConfirm) openConfirm({ ...options, resolve })
    else resolve(window.confirm(options.title))
  })
}

export function ConfirmHost() {
  const [pending, setPending] = useState<Pending | null>(null)

  useEffect(() => {
    openConfirm = (next) =>
      setPending((previous) => {
        // A second question replaces the first, and the first answers "no".
        previous?.resolve(false)
        return next
      })
    return () => {
      openConfirm = null
    }
  }, [])

  const close = (ok: boolean) => {
    pending?.resolve(ok)
    setPending(null)
  }

  return (
    <Sheet
      open={Boolean(pending)}
      title={pending?.title ?? ''}
      onClose={() => close(false)}
      footer={
        <>
          <button className="btn btn-soft btn-block" type="button" onClick={() => close(false)}>
            {pending?.cancelLabel ?? 'Cancel'}
          </button>
          <button
            className={`btn btn-block ${pending?.danger ? 'btn-danger' : 'btn-primary'}`}
            type="button"
            onClick={() => close(true)}
          >
            {pending?.confirmLabel ?? 'Delete'}
          </button>
        </>
      }
    >
      {pending?.body ? <p className="muted">{pending.body}</p> : null}
    </Sheet>
  )
}
