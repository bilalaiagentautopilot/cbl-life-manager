import { useEffect, useState } from 'react'
import { Icon, type IconName } from './Icon'
import { Sheet } from './ui'

const KEY = 'cbl:tour-done'

interface Step {
  title: string
  body: string
  icon: IconName
}

const STEPS: Step[] = [
  {
    title: 'Your private space',
    body: 'Tasks, notes, money, routines and papers all live on this device. Nothing is sent anywhere unless you sign in and choose to sync.',
    icon: 'shield',
  },
  {
    title: 'Home shows today',
    body: 'Home lists what is due today, your habits, and one-tap buttons to add a task or a note.',
    icon: 'home',
  },
  {
    title: 'Five tabs at the bottom',
    body: 'Home, Tracker, Events, Tasks and My Self. On a laptop the same list sits in the side menu.',
    icon: 'tasks',
  },
  {
    title: 'Go anywhere fast',
    body: 'Press Ctrl + K (or Cmd + K) to open the shortcut list and jump to any screen by typing its name.',
    icon: 'search',
  },
  {
    title: 'The recycle bin',
    body: 'A deleted task, note or document waits in Recycle bin for 30 days, so a mistake is easy to undo.',
    icon: 'trash',
  },
  {
    title: 'Keep a copy',
    body: 'Settings → Backup saves everything as one file. A daily copy is also kept on this device, and Settings → Vault adds a PIN.',
    icon: 'download',
  },
]

/** A short first-run tour. It opens once, and again from Settings. */
export function Tour() {
  const [step, setStep] = useState(0)
  const [open, setOpen] = useState(false)

  useEffect(() => {
    if (localStorage.getItem(KEY)) return undefined
    const timer = window.setTimeout(() => setOpen(true), 800)
    return () => window.clearTimeout(timer)
  }, [])

  useEffect(() => {
    const show = () => {
      setStep(0)
      setOpen(true)
    }
    window.addEventListener('cbl:tour', show)
    return () => window.removeEventListener('cbl:tour', show)
  }, [])

  const finish = () => {
    try {
      localStorage.setItem(KEY, '1')
    } catch {
      // Private mode can block storage; the tour just shows again next time.
    }
    setOpen(false)
  }

  const current = STEPS[step]
  const last = step === STEPS.length - 1

  return (
    <Sheet
      open={open}
      title={`Tour · ${step + 1} of ${STEPS.length}`}
      onClose={finish}
      footer={
        <div style={{ display: 'flex', gap: 8, width: '100%' }}>
          <button className="btn btn-soft btn-sm" onClick={finish} type="button">
            Skip
          </button>
          {step > 0 ? (
            <button
              className="btn btn-soft btn-sm"
              onClick={() => setStep(step - 1)}
              type="button"
            >
              Back
            </button>
          ) : null}
          <button
            className="btn btn-primary btn-block"
            onClick={() => (last ? finish() : setStep(step + 1))}
            type="button"
          >
            {last ? 'Start' : 'Next'}
          </button>
        </div>
      }
    >
      <span className="empty-icon" style={{ margin: '0 auto 10px' }}>
        <Icon name={current.icon} size={26} />
      </span>
      <p style={{ fontSize: 17, fontWeight: 700, textAlign: 'center' }}>{current.title}</p>
      <p style={{ fontSize: 14, lineHeight: 1.6, marginTop: 6, textAlign: 'center' }}>
        {current.body}
      </p>
      <div style={{ display: 'flex', justifyContent: 'center', gap: 5, marginTop: 14 }}>
        {STEPS.map((item, index) => (
          <span
            key={item.title}
            style={{
              width: index === step ? 18 : 6,
              height: 6,
              borderRadius: 3,
              background: index === step ? 'var(--teal)' : 'var(--line-strong)',
            }}
          />
        ))}
      </div>
    </Sheet>
  )
}
