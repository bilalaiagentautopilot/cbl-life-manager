import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { Icon } from './Icon'
import { Sheet } from './ui'
import {
  TIMEOUT_LABELS,
  VAULT_QUESTIONS,
  hasBiometric,
  isUnlocked,
  lockWaitSeconds,
  markLocked,
  markUnlocked,
  readVault,
  registerFail,
  registerSuccess,
  resetPin,
  verifyAnswer,
  verifyBiometric,
  verifyPin,
  type VaultConfig,
} from '../lib/vault'

/**
 * The APK's whole-app PIN gate. Renders its children once unlocked, and the
 * lock screen (with PIN, recovery answer and auto-lock) while locked.
 */
export function VaultGate({ children }: { children: ReactNode }) {
  const [config, setConfig] = useState<VaultConfig | null>(() => readVault())
  const [locked, setLocked] = useState(() => Boolean(readVault()) && !isUnlocked())
  const hiddenAt = useRef(0)

  useEffect(() => {
    const onChange = () => setConfig(readVault())
    window.addEventListener('cbl-vault-change', onChange)
    return () => window.removeEventListener('cbl-vault-change', onChange)
  }, [])

  useEffect(() => {
    // The guard runs while the app is open. Locking an unlocked app is the whole
    // job; if it is already locked there is nothing to watch.
    if (!config || locked) return
    const awayLimit =
      config.timeout === 'immediately'
        ? 0
        : config.timeout === '1'
          ? 60000
          : config.timeout === '5'
            ? 5 * 60000
            : Infinity
    const onVisibility = () => {
      if (document.visibilityState === 'hidden') {
        hiddenAt.current = Date.now()
        // "Immediately" locks at once. A duration locks when the app comes back.
        if (awayLimit === 0) window.setTimeout(lock, 300)
        return
      }
      if (hiddenAt.current && Date.now() - hiddenAt.current >= awayLimit) lock()
      hiddenAt.current = 0
    }
    document.addEventListener('visibilitychange', onVisibility)
    // A hidden tab throttles timers, so check the away time again on each tick.
    const timer = window.setInterval(() => {
      if (document.visibilityState !== 'visible' || !hiddenAt.current) return
      if (Date.now() - hiddenAt.current >= awayLimit) lock()
      hiddenAt.current = 0
    }, 5000)
    return () => {
      document.removeEventListener('visibilitychange', onVisibility)
      window.clearInterval(timer)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [config, locked])

  const lock = () => {
    markLocked()
    setLocked(true)
  }

  if (!config) return <>{children}</>
  if (!locked) return <>{children}</>

  return (
    <LockScreen
      config={config}
      onUnlock={() => {
        markUnlocked()
        setLocked(false)
      }}
    />
  )
}

function LockScreen({ config, onUnlock }: { config: VaultConfig; onUnlock: () => void }) {
  const [pin, setPin] = useState('')
  const [error, setError] = useState('')
  const [wait, setWait] = useState(lockWaitSeconds())
  const [forgot, setForgot] = useState(false)

  useEffect(() => {
    if (!wait) return
    const timer = window.setInterval(() => setWait(lockWaitSeconds()), 1000)
    return () => window.clearInterval(timer)
  }, [wait])

  const submit = async () => {
    if (wait > 0) return
    if (!/^\d{4,8}$/.test(pin)) {
      setError('Enter your PIN')
      return
    }
    if (await verifyPin(pin)) {
      registerSuccess()
      onUnlock()
      return
    }
    const seconds = registerFail()
    setWait(seconds)
    setError(seconds ? `Too many tries. Wait ${seconds} seconds.` : 'Wrong PIN')
    setPin('')
  }

  return (
    <div className="screen vault-screen">
      <div className="hero" style={{ padding: 22, textAlign: 'center' }}>
        <span
          style={{
            width: 62,
            height: 62,
            borderRadius: 22,
            background: 'rgba(255,255,255,0.14)',
            display: 'inline-grid',
            placeItems: 'center',
            color: 'var(--accent)',
            marginBottom: 12,
          }}
        >
          <Icon name="lock" size={28} />
        </span>
        <p className="hero-name" style={{ fontSize: 21 }}>
          Vault locked
        </p>
        <p className="hero-date" style={{ marginTop: 4 }}>
          Enter your PIN to open CBL Life Manager
        </p>
      </div>

      <div className="card" style={{ display: 'grid', gap: 12 }}>
        <div className="field">
          <label htmlFor="vault-pin">PIN</label>
          <input
            id="vault-pin"
            className="input"
            type="password"
            inputMode="numeric"
            autoComplete="off"
            maxLength={8}
            placeholder="4 to 8 digit PIN"
            value={pin}
            onChange={(event) => {
              setPin(event.target.value.replace(/\D/g, ''))
              setError('')
            }}
            onKeyDown={(event) => {
              if (event.key === 'Enter') void submit()
            }}
            autoFocus
          />
        </div>
        {error ? <p className="tiny" style={{ color: 'var(--danger)' }}>{error}</p> : null}
        <button className="btn btn-primary btn-block" onClick={() => void submit()} disabled={wait > 0}>
          <Icon name="lock" size={17} /> {wait > 0 ? `Wait ${wait}s` : 'Unlock'}
        </button>
        {hasBiometric() ? (
          <button
            className="btn btn-soft btn-sm btn-block"
            onClick={async () => {
              if (await verifyBiometric()) {
                registerSuccess()
                onUnlock()
              } else {
                setError('Device unlock did not work. Use your PIN.')
              }
            }}
          >
            <Icon name="shield" size={16} /> Use fingerprint or face
          </button>
        ) : null}
        <button className="btn btn-soft btn-sm btn-block" onClick={() => setForgot(true)}>
          Forgot PIN?
        </button>
      </div>

      <ForgotSheet
        open={forgot}
        config={config}
        onClose={() => setForgot(false)}
        onReset={() => {
          setForgot(false)
          setError('')
          setPin('')
        }}
      />
    </div>
  )
}

function ForgotSheet({
  open,
  config,
  onClose,
  onReset,
}: {
  open: boolean
  config: VaultConfig
  onClose: () => void
  onReset: () => void
}) {
  const [step, setStep] = useState<'question' | 'pin'>('question')
  const [answer, setAnswer] = useState('')
  const [next, setNext] = useState('')
  const [error, setError] = useState('')
  const question = config.question || VAULT_QUESTIONS[0]

  useEffect(() => {
    if (!open) {
      setStep('question')
      setAnswer('')
      setNext('')
      setError('')
    }
  }, [open])

  const submit = async () => {
    if (step === 'question') {
      if (await verifyAnswer(answer)) {
        setStep('pin')
        setError('')
      } else {
        setError('That is not the recovery answer')
      }
      return
    }
    if (!/^\d{4,8}$/.test(next)) {
      setError('Use at least 4 digits')
      return
    }
    if (await resetPin(answer, next)) {
      registerSuccess()
      onReset()
    } else {
      setError('That is not the recovery answer')
    }
  }

  return (
    <Sheet
      open={open}
      title={step === 'question' ? 'Reset the PIN' : 'Choose a new PIN'}
      onClose={onClose}
      footer={
        <button className="btn btn-primary btn-block" onClick={() => void submit()}>
          {step === 'question' ? 'Next' : 'Save'}
        </button>
      }
    >
      {step === 'question' ? (
        <div className="field">
          <label htmlFor="vault-answer">{question}</label>
          <input
            id="vault-answer"
            className="input"
            placeholder="Recovery answer"
            value={answer}
            onChange={(event) => {
              setAnswer(event.target.value)
              setError('')
            }}
            autoFocus
          />
        </div>
      ) : (
        <div className="field">
          <label htmlFor="vault-new-pin">New 4 to 8 digit PIN</label>
          <input
            id="vault-new-pin"
            className="input"
            type="password"
            inputMode="numeric"
            maxLength={8}
            placeholder="New 4 to 8 digit PIN"
            value={next}
            onChange={(event) => {
              setNext(event.target.value.replace(/\D/g, ''))
              setError('')
            }}
            autoFocus
          />
        </div>
      )}
      {error ? <p className="tiny" style={{ color: 'var(--danger)' }}>{error}</p> : null}
      <p className="tiny">
        {step === 'question'
          ? 'The old PIN stops working right away once you set a new one.'
          : `Auto-lock: ${TIMEOUT_LABELS[config.timeout]}.`}
      </p>
    </Sheet>
  )
}

/** Small helper so Settings can flip the gate without a page reload. */
export function announceVaultChange(): void {
  window.dispatchEvent(new Event('cbl-vault-change'))
}

export function useVaultConfig(): VaultConfig | null {
  const [config, setConfig] = useState<VaultConfig | null>(() => readVault())
  useEffect(() => {
    const onChange = () => setConfig(readVault())
    window.addEventListener('cbl-vault-change', onChange)
    return () => window.removeEventListener('cbl-vault-change', onChange)
  }, [])
  return config
}

export function useUnlockedStatus(): boolean {
  const [unlocked, setUnlocked] = useState(() => !readVault() || isUnlocked())
  useEffect(() => {
    const onChange = () => setUnlocked(!readVault() || isUnlocked())
    window.addEventListener('cbl-vault-change', onChange)
    return () => window.removeEventListener('cbl-vault-change', onChange)
  }, [])
  const value = useMemo(() => unlocked, [unlocked])
  return value
}
