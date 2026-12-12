/**
 * The APK's PIN gate. The PIN and the recovery answer live on this device only,
 * stored as salted SHA-256 hashes — the plain values are never written anywhere.
 */
const KEY = 'cbl_vault_v1'
const GUARD_KEY = 'cbl_vault_guard_v1'

export type VaultTimeout = 'immediately' | '1' | '5' | 'restart'

export interface VaultConfig {
  salt: string
  pinHash: string
  question: string
  answerHash: string
  timeout: VaultTimeout
  /** Credential id for device biometrics (fingerprint or face), when the user turned it on. */
  credId?: string
}

export const VAULT_QUESTIONS = [
  'What was your childhood nickname?',
  'What is the name of your first school?',
  'What city were you born in?',
  'What is your favourite teacher\u2019s name?',
  'What was the name of your first pet?',
  'What is your mother\u2019s maiden name?',
]

export const TIMEOUT_LABELS: Record<VaultTimeout, string> = {
  immediately: 'leaving the app',
  '1': '1 minute away',
  '5': '5 minutes away',
  restart: 'only restarting the app',
}

function hex(buffer: ArrayBuffer): string {
  return Array.from(new Uint8Array(buffer))
    .map((byte) => byte.toString(16).padStart(2, '0'))
    .join('')
}

function randomSalt(): string {
  const bytes = new Uint8Array(16)
  crypto.getRandomValues(bytes)
  return Array.from(bytes)
    .map((byte) => byte.toString(16).padStart(2, '0'))
    .join('')
}

export async function hashSecret(secret: string, salt: string): Promise<string> {
  const data = new TextEncoder().encode(`${salt}:${secret}`)
  if (crypto.subtle) {
    const digest = await crypto.subtle.digest('SHA-256', data)
    return hex(digest)
  }
  // Very old browsers: a weak fallback keeps the vault usable rather than broken.
  let hash = 0
  for (const byte of data) hash = (hash * 31 + byte) | 0
  return String(hash)
}

export function readVault(): VaultConfig | null {
  try {
    const raw = localStorage.getItem(KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as VaultConfig
    if (!parsed?.pinHash || !parsed?.salt) return null
    return parsed
  } catch {
    return null
  }
}

function writeVault(config: VaultConfig | null): void {
  try {
    if (config) localStorage.setItem(KEY, JSON.stringify(config))
    else localStorage.removeItem(KEY)
  } catch {
    // Private mode with storage disabled — the gate simply stays off.
  }
}

export async function setupVault(
  pin: string,
  question: string,
  answer: string,
  timeout: VaultTimeout,
): Promise<VaultConfig> {
  const salt = randomSalt()
  const config: VaultConfig = {
    salt,
    pinHash: await hashSecret(pin, salt),
    question,
    answerHash: await hashSecret(answer.trim().toLowerCase(), salt),
    timeout,
  }
  writeVault(config)
  return config
}

export async function verifyPin(pin: string): Promise<boolean> {
  const config = readVault()
  if (!config) return false
  return (await hashSecret(pin, config.salt)) === config.pinHash
}

export async function verifyAnswer(answer: string): Promise<boolean> {
  const config = readVault()
  if (!config) return false
  return (await hashSecret(answer.trim().toLowerCase(), config.salt)) === config.answerHash
}

export async function changePin(current: string, next: string): Promise<'ok' | 'wrong' | 'none'> {
  const config = readVault()
  if (!config) return 'none'
  if ((await hashSecret(current, config.salt)) !== config.pinHash) return 'wrong'
  const pinHash = await hashSecret(next, config.salt)
  writeVault({ ...config, pinHash })
  return 'ok'
}

export async function resetPin(answer: string, next: string): Promise<boolean> {
  const config = readVault()
  if (!config) return false
  if ((await hashSecret(answer.trim().toLowerCase(), config.salt)) !== config.answerHash) return false
  const pinHash = await hashSecret(next, config.salt)
  writeVault({ ...config, pinHash })
  return true
}

export function setVaultTimeout(timeout: VaultTimeout): void {
  const config = readVault()
  if (config) writeVault({ ...config, timeout })
}

function toBase64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer)
  let binary = ''
  for (const byte of bytes) binary += String.fromCharCode(byte)
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

function fromBase64Url(value: string): ArrayBuffer {
  const padded = value.replace(/-/g, '+').replace(/_/g, '/')
  const binary = atob(padded + '='.repeat((4 - (padded.length % 4)) % 4))
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
  return bytes.buffer
}

/** Whether this browser and device can ask for a fingerprint or a face. */
export function biometricSupported(): boolean {
  return (
    typeof window !== 'undefined' &&
    window.isSecureContext &&
    typeof PublicKeyCredential !== 'undefined' &&
    typeof navigator.credentials !== 'undefined'
  )
}

export function hasBiometric(): boolean {
  return Boolean(readVault()?.credId)
}

/**
 * Adds device unlock to the vault. The device keeps the biometric data; the app
 * only keeps the credential id it needs to ask for it.
 */
export async function registerBiometric(): Promise<boolean> {
  const config = readVault()
  if (!config || !biometricSupported()) return false
  try {
    const challenge = new Uint8Array(32)
    crypto.getRandomValues(challenge)
    const credential = (await navigator.credentials.create({
      publicKey: {
        challenge,
        rp: { name: 'CBL Life Manager' },
        user: {
          id: new TextEncoder().encode('cbl-life-manager-user'),
          name: 'CBL Life Manager',
          displayName: 'CBL Life Manager',
        },
        pubKeyCredParams: [
          { type: 'public-key', alg: -7 },
          { type: 'public-key', alg: -257 },
        ],
        authenticatorSelection: {
          authenticatorAttachment: 'platform',
          userVerification: 'required',
          residentKey: 'preferred',
        },
        timeout: 60000,
        attestation: 'none',
      },
    })) as PublicKeyCredential | null
    if (!credential) return false
    writeVault({ ...config, credId: toBase64Url(credential.rawId) })
    return true
  } catch {
    return false
  }
}

/** Asks the device for a fingerprint or a face. True only when it said yes. */
export async function verifyBiometric(): Promise<boolean> {
  const config = readVault()
  if (!config?.credId || !biometricSupported()) return false
  try {
    const challenge = new Uint8Array(32)
    crypto.getRandomValues(challenge)
    const assertion = await navigator.credentials.get({
      publicKey: {
        challenge,
        timeout: 60000,
        userVerification: 'required',
        allowCredentials: [{ type: 'public-key', id: fromBase64Url(config.credId) }],
      },
    })
    return Boolean(assertion)
  } catch {
    return false
  }
}

/** Stops using device unlock. The PIN still works. */
export function clearBiometric(): void {
  const config = readVault()
  if (config) writeVault({ ...config, credId: '' })
}

export function clearVault(): void {
  writeVault(null)
  clearGuard()
}

interface Guard {
  fails: number
  until: number
}

function readGuard(): Guard {
  try {
    const raw = localStorage.getItem(GUARD_KEY)
    return raw ? (JSON.parse(raw) as Guard) : { fails: 0, until: 0 }
  } catch {
    return { fails: 0, until: 0 }
  }
}

function writeGuard(guard: Guard): void {
  try {
    localStorage.setItem(GUARD_KEY, JSON.stringify(guard))
  } catch {
    // Ignore.
  }
}

export function lockWaitSeconds(): number {
  const guard = readGuard()
  return Math.max(0, Math.ceil((guard.until - Date.now()) / 1000))
}

export function registerFail(): number {
  const guard = readGuard()
  const fails = guard.fails + 1
  const until = fails >= 5 ? Date.now() + Math.min(300, 30 * (fails - 4)) * 1000 : guard.until
  writeGuard({ fails, until })
  return Math.max(0, Math.ceil((until - Date.now()) / 1000))
}

export function registerSuccess(): void {
  clearGuard()
}

export function clearGuard(): void {
  try {
    localStorage.removeItem(GUARD_KEY)
  } catch {
    // Ignore.
  }
}

const UNLOCKED_KEY = 'cbl_vault_session_v1'

export function markUnlocked(): void {
  try {
    sessionStorage.setItem(UNLOCKED_KEY, String(Date.now()))
  } catch {
    // Ignore.
  }
}

export function isUnlocked(): boolean {
  try {
    return sessionStorage.getItem(UNLOCKED_KEY) !== null
  } catch {
    return true
  }
}

export function markLocked(): void {
  try {
    sessionStorage.removeItem(UNLOCKED_KEY)
  } catch {
    // Ignore.
  }
}
