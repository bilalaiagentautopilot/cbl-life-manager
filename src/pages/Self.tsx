import { useEffect, useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { Icon, type IconName } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import { useStore } from '../lib/store'
import { readVault } from '../lib/vault'
import { daysBetween, fullDate, relDay, todayKey } from '../lib/dates'
import { newId, upsert } from '../lib/util'
import type { ExpiryItem, Letter, Profile, RescueItem } from '../types'
import { ProfileForm, ExpiryEditor, RescueEditor, LetterEditor } from '../components/self/editors'
import { VoiceMemoSheet, QrSheet, OcrSheet } from '../components/self/sheets'
import { EXPIRY_KINDS, RESCUE_KINDS, blankExpiry, blankLetter, blankRescue, dayOf } from '../components/self/helpers'
import { FileManager } from '../components/FileManager'
import { visibleDocCount } from '../lib/folderLock'
import { usePageAction } from '../lib/pageAction'


type Tab =
  | 'profile'
  | 'second'
  | 'notes'
  | 'khata'
  | 'expiry'
  | 'family'
  | 'letters'
  | 'files'
  | 'goals'
  | 'meets'

/** The APK's visible My Self segments: Profile, My Second Life, File Manager. */
const HUB_TABS: { value: 'profile' | 'second' | 'files'; label: string }[] = [
  { value: 'profile', label: 'Profile' },
  { value: 'second', label: 'My Second Life' },
  { value: 'files', label: 'File Manager' },
]

/**
 * The Quick Access Hub cards. Each one opens its own full page: real routes for
 * the big modules, and a full-page view under My Self for the smaller ones.
 */
const MODULES: {
  value: Tab
  to?: string
  label: string
  sub: string
  icon: IconName
  count: string
}[] = [
  {
    value: 'files',
    to: '/documents',
    label: 'Documents',
    sub: 'CNIC, Tax Returns & Passports',
    icon: 'folder',
    count: 'docs',
  },
  {
    value: 'notes',
    to: '/notes',
    label: 'Notes',
    sub: 'Personal journal & briefs',
    icon: 'note',
    count: 'notes',
  },
  {
    value: 'khata',
    to: '/khata',
    label: 'Khata',
    sub: 'Active balance & receivables',
    icon: 'wallet',
    count: 'entries',
  },
  {
    value: 'expiry',
    label: 'Expiry Tracker',
    sub: 'Renewals & due deadlines',
    icon: 'clock',
    count: 'alerts',
  },
  {
    value: 'family',
    label: 'Family',
    sub: 'Emergency contacts & tree',
    icon: 'user',
    count: 'members',
  },
  {
    value: 'letters',
    label: 'Letters',
    sub: 'Future notes to loved ones',
    icon: 'email',
    count: 'sealed',
  },
  {
    value: 'meets',
    to: '/last-meet',
    label: 'Last Meet',
    sub: 'People, last topic & meet history',
    icon: 'heart',
    count: 'people',
  },
]

/** Tabs that draw as their own full page, with a Back button and no profile card. */
const FULL_PAGE_TABS: Tab[] = ['expiry', 'family', 'letters', 'goals']

const SECOND_LIFE_CARDS = [
  {
    title: '🔐 Digital Vault & Recovery Keys',
    body: 'Instructions on device unlock PINs, primary emails, password managers, and two-factor cloud recovery.',
  },
  {
    title: '📜 Personal Legacy & Moral Will',
    body: 'Private letters, advice for children, ethical guidelines, and personal values for the next generation.',
  },
  {
    title: '🏦 Emergency Asset Map',
    body: 'Where to find bank accounts, mutual funds, insurance policies, property deeds, and safe lockers.',
  },
  {
    title: '👨‍👩‍👧 Family Support & Healthcare Directives',
    body: 'Designated emergency guardians, preferred hospitals, living will notes, and trusted mentors.',
  },
]


export default function Self() {
  const { state, update, toast, openedFolders } = useStore()
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const [tab, setTab] = useState<Tab>('profile')
  const paramTab = searchParams.get('tab')
  const fullPage = FULL_PAGE_TABS.includes(tab)
  const [profileDraft, setProfileDraft] = useState<Profile>(state.profile)
  const [expiryEditing, setExpiryEditing] = useState<ExpiryItem | null>(null)
  const [rescueEditing, setRescueEditing] = useState<RescueItem | null>(null)
  const [letterEditing, setLetterEditing] = useState<Letter | null>(null)
  const [reading, setReading] = useState<Letter | null>(null)
  const [goalText, setGoalText] = useState('')
  const [quickNote, setQuickNote] = useState<string | null>(null)
  const [voiceOpen, setVoiceOpen] = useState(false)
  const [qrOpen, setQrOpen] = useState(false)
  const [ocrOpen, setOcrOpen] = useState(false)
  const formRef = useRef<HTMLDivElement | null>(null)

  usePageAction(
    tab === 'expiry'
      ? { label: 'Add date', icon: 'plus', onClick: () => setExpiryEditing(blankExpiry()) }
      : tab === 'family'
        ? { label: 'Add family info', icon: 'plus', onClick: () => setRescueEditing(blankRescue('contact')) }
        : tab === 'letters'
          ? { label: 'Write a letter', icon: 'plus', onClick: () => setLetterEditing(blankLetter()) }
          : null,
  )

  const profile = state.profile
  const name = profile.name || state.settings.displayName || 'Guest User'
  const filled = PROFILE_FIELDS.filter((key) => Boolean(profile[key])).length
  const vaultOn = Boolean(readVault())
  const nextExpiry = [...state.expiry]
    .filter((item) => item.date >= todayKey())
    .sort((a, b) => a.date.localeCompare(b.date))[0]
  const medicalBody = [
    profile.bloodGroup ? `Blood group: ${profile.bloodGroup}` : '',
    profile.allergies ? `Allergies: ${profile.allergies}` : '',
    profile.medicines ? `Medicine: ${profile.medicines}` : '',
    profile.emergencyName || profile.emergencyPhone
      ? `Emergency: ${[profile.emergencyName, profile.emergencyPhone].filter(Boolean).join(' · ')}`
      : '',
  ]
    .filter(Boolean)
    .join(' · ')
  const moduleCount = (key: string) => {
    if (key === 'docs') return `${visibleDocCount(state, openedFolders)} Docs`
    if (key === 'notes') return `${state.notes.length} Notes`
    if (key === 'entries') return `${state.khata.length} Entries`
    if (key === 'alerts') return `${state.expiry.length} Alerts`
    if (key === 'members') return `${state.rescue.length} Members`
    if (key === 'people') return `${state.people.length} People`
    return `${state.letters.length} Sealed`
  }

  useEffect(() => {
    setProfileDraft(state.profile)
  }, [state.profile])

  // Links like /self?tab=expiry open that module straight away.
  useEffect(() => {
    if (paramTab && ['expiry', 'family', 'letters', 'goals'].includes(paramTab)) {
      setTab(paramTab as Tab)
    }
  }, [paramTab])

  const backToProfile = () => {
    setTab('profile')
    if (searchParams.get('tab')) {
      const next = new URLSearchParams(searchParams)
      next.delete('tab')
      setSearchParams(next, { replace: true })
    }
  }

  const saveProfile = () => {
    update((draft) => {
      draft.profile = profileDraft
      if (!draft.settings.displayName) draft.settings.displayName = profileDraft.name
    })
    toast('Profile saved')
  }

  const saveExpiry = (item: ExpiryItem) => {
    if (!item.name.trim() || !item.date) return
    update((draft) => {
      draft.expiry = upsert(draft.expiry, { ...item, name: item.name.trim(), updatedAt: Date.now() })
    })
    setExpiryEditing(null)
    toast('Saved')
  }

  const saveRescue = (item: RescueItem) => {
    if (!item.name.trim()) return
    update((draft) => {
      draft.rescue = upsert(draft.rescue, { ...item, name: item.name.trim(), updatedAt: Date.now() })
    })
    setRescueEditing(null)
    toast('Saved')
  }

  const saveLetter = (letter: Letter) => {
    if (!letter.body.trim() || letter.openAt <= Date.now()) {
      toast('Pick a future date for the letter to open')
      return
    }
    update((draft) => {
      draft.letters = upsert(draft.letters, { ...letter, body: letter.body.trim() })
    })
    setLetterEditing(null)
    toast('Letter sealed')
  }

  const addGoal = () => {
    const text = goalText.trim()
    if (!text) return
    update((draft) => {
      draft.goals = [
        { id: newId(), text, done: false, createdAt: Date.now() },
        ...draft.goals,
      ]
    })
    setGoalText('')
  }

  return (
    <div className="screen">
      {fullPage ? (
        <button className="btn btn-soft btn-sm meet-back" onClick={backToProfile} type="button">
          <Icon name="back" size={16} /> Back to My Self
        </button>
      ) : null}

      {!fullPage ? (
      <>
      <section className="hero" style={{ padding: 18 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
          <div
            style={{
              width: 54,
              height: 54,
              borderRadius: 18,
              background: 'rgba(255,255,255,0.14)',
              display: 'grid',
              placeItems: 'center',
              fontSize: 20,
              fontWeight: 700,
              color: 'var(--accent)',
            }}
          >
            {(name[0] ?? 'Y').toUpperCase()}
          </div>
          <div style={{ flex: 1, minWidth: 0 }}>
            <p
              className="hero-date"
              style={{ letterSpacing: 0.6, fontWeight: 700 }}
              title={
                profile.name
                  ? 'Local badge — the details are filled in on this phone, nothing is verified online.'
                  : 'No name saved yet. Add your details to fill this card.'
              }
            >
              {profile.name ? 'Profile on this device' : 'Guest'}
            </p>
            <p className="hero-name" style={{ fontSize: 19 }}>
              {profile.name || 'Add your name'}
            </p>
            <p className="hero-date" style={{ marginTop: 2 }}>
              CBL MEMBER • LOCAL VAULT
            </p>
            <p className="hero-date" style={{ marginTop: 2 }}>
              {[profile.profession, profile.bloodGroup ? `Blood ${profile.bloodGroup}` : '']
                .filter(Boolean)
                .join(' · ') || 'Add your details to fill this card'}
            </p>
          </div>
          {profile.emergencyPhone ? (
            <a
              href={`tel:${profile.emergencyPhone}`}
              className="icon-btn"
              style={{ background: 'rgba(255,255,255,0.13)', color: '#fff' }}
              aria-label="Call emergency contact"
            >
              <Icon name="phone" size={19} />
            </a>
          ) : null}
        </div>
        {profile.allergies || profile.medicines ? (
          <div style={{ marginTop: 14, display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            {profile.allergies ? (
              <span className="badge glass">Allergies: {profile.allergies}</span>
            ) : null}
            {profile.medicines ? (
              <span className="badge glass">Medicine: {profile.medicines}</span>
            ) : null}
          </div>
        ) : null}
        <div className="form-grid two" style={{ marginTop: 14 }}>
          <button
            className="btn btn-soft btn-sm"
            style={{ background: 'rgba(255,255,255,0.16)', color: '#fff' }}
            onClick={() => setQrOpen(true)}
            type="button"
          >
            <Icon name="qr" size={16} /> Open QR Pass
          </button>
          <button
            className="btn btn-soft btn-sm"
            style={{ background: 'rgba(255,255,255,0.16)', color: '#fff' }}
            onClick={() => {
              setTab('profile')
              formRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
            }}
            type="button"
          >
            Manage Profile Details
          </button>
        </div>
        <p className="hero-date" style={{ marginTop: 10 }}>
          {vaultOn ? 'Local Vault • PIN lock' : 'Local Vault • On this device'} ·{' '}
          <b>{vaultOn ? 'PIN ON' : 'NO PIN'}</b>
        </p>
      </section>

      <div className="chip-row">
        {HUB_TABS.map((option) => (
          <button
            key={option.value}
            className={`chip ${tab === option.value ? 'on' : ''}`}
            onClick={() => setTab(option.value)}
            type="button"
          >
            {option.label}
            {option.value === 'profile' &&
            state.letters.some((letter) => letter.openAt <= Date.now()) ? (
              <span className="badge lime" style={{ padding: '0 5px' }}>
                !
              </span>
            ) : null}
          </button>
        ))}
      </div>

      </>
      ) : null}

      {tab === 'profile' ? (
        <>
          <div className="card" style={{ display: 'grid', gap: 10 }}>
            <div className="section-head" style={{ marginTop: 0 }}>
              <p className="section-title">Personal Information</p>
              <span className="tiny">All Personal Details</span>
            </div>
            <p className="tiny">{Math.round((filled / PROFILE_FIELDS.length) * 100)}% Completed</p>
            <div className="progress">
              <span style={{ width: `${Math.max(2, (filled / PROFILE_FIELDS.length) * 100)}%` }} />
            </div>
            <p className="tiny">
              {filled} of {PROFILE_FIELDS.length} fields
              {filled === PROFILE_FIELDS.length ? ' · All set' : ' · Basic, Medical, Emergency & Professional'}
            </p>
            <div className="form-grid two">
              <button className="btn btn-soft btn-sm" onClick={() => navigate('/report')}>
                📊 Dashboard
              </button>
              <button className="btn btn-accent btn-sm" onClick={() => setQuickNote('')}>
                <Icon name="plus" size={15} /> Quick Note
              </button>
            </div>
          </div>

          <div className="quick-grid">
            <button className="quickrow" onClick={() => setOcrOpen(true)} type="button">
              <span className="caticon">
                <Icon name="camera" size={16} />
              </span>
              Scan OCR
            </button>
            <button className="quickrow" onClick={() => setVoiceOpen(true)} type="button">
              <span className="caticon">
                <Icon name="attachment" size={16} />
              </span>
              Voice Memo
            </button>
            <button className="quickrow" onClick={() => navigate('/documents')} type="button">
              <span className="caticon">
                <Icon name="file" size={16} />
              </span>
              Quick File
            </button>
            <button
              className="quickrow"
              onClick={() => {
                if (profile.emergencyPhone) window.location.href = `tel:${profile.emergencyPhone}`
                else toast('Add an emergency contact in your profile first')
              }}
              type="button"
            >
              <span className="caticon">
                <Icon name="sos" size={16} />
              </span>
              Emergency SOS
            </button>
            <button className="quickrow" onClick={() => setQrOpen(true)} type="button">
              <span className="caticon">
                <Icon name="qr" size={16} />
              </span>
              QR Code
            </button>
          </div>

          <section>
            <div className="section-head">
              <h2 className="accenthead">Quick Access Hub</h2>
              <span className="tiny">{MODULES.length} MODULES</span>
            </div>
            <div className="quick-grid">
              {MODULES.map((module) => (
                <button
                  className="quickrow"
                  key={module.label}
                  onClick={() => (module.to ? navigate(module.to) : setTab(module.value))}
                  type="button"
                  style={{ display: 'grid', gap: 2 }}
                >
                  <span className="caticon" style={{ marginBottom: 2 }}>
                    <Icon name={module.icon} size={16} />
                  </span>
                  <b style={{ fontSize: 12.5 }}>{module.label}</b>
                  <span className="tiny">{module.sub}</span>
                  <span className="tiny">{moduleCount(module.count)}</span>
                </button>
              ))}
            </div>
          </section>

          <section className="card" style={{ display: 'grid', gap: 8 }}>
            <h2 className="accenthead">Preferences &amp; Security</h2>
            <button className="row" onClick={() => navigate('/settings')} type="button">
              <span className="tile">
                <Icon name="lock" size={16} />
              </span>
              <div className="row-main">
                <p className="row-title">Security &amp; PIN Lock</p>
                <p className="row-sub">
                  {vaultOn ? 'PIN protection is on' : 'PIN protection on app open'}
                </p>
              </div>
              <Icon name="chevron" size={16} />
            </button>
            <button className="row" onClick={() => navigate('/settings')} type="button">
              <span className="tile">
                <Icon name="sync" size={16} />
              </span>
              <div className="row-main">
                <p className="row-title">Backup &amp; Cloud Sync</p>
                <p className="row-sub">Local snapshots active</p>
              </div>
              <span className="badge low">SYNC NOW</span>
            </button>
            <button className="row" onClick={() => navigate('/events/alerts')} type="button">
              <span className="tile">
                <Icon name="bell" size={16} />
              </span>
              <div className="row-main">
                <p className="row-title">Alerts &amp; Notifications</p>
                <p className="row-sub">Event alerts &amp; reminders</p>
              </div>
              <Icon name="chevron" size={16} />
            </button>
            <button
              className="row"
              onClick={() =>
                update((draft) => {
                  draft.settings.theme = draft.settings.theme === 'dark' ? 'light' : 'dark'
                })
              }
              type="button"
            >
              <span className="tile">
                <Icon name={state.settings.theme === 'dark' ? 'moon' : 'sun'} size={16} />
              </span>
              <div className="row-main">
                <p className="row-title">Dark Mode Preference</p>
                <p className="row-sub">
                  {state.settings.theme === 'dark' ? 'Dark' : 'Light porcelain'}
                </p>
              </div>
              <Icon name="chevron" size={16} />
            </button>
          </section>

          {nextExpiry ? (
            <section className="card">
              <h2 className="accenthead">Important Reminder</h2>
              <p className="row-title" style={{ marginTop: 6 }}>
                {nextExpiry.name} expiry coming up
              </p>
              <p className="tiny">
                {daysBetween(todayKey(), nextExpiry.date)} days remaining · {fullDate(nextExpiry.date)}
              </p>
              <button
                className="btn btn-soft btn-sm btn-block"
                style={{ marginTop: 8 }}
                onClick={() => setTab('expiry')}
                type="button"
              >
                Open expiry tracker
              </button>
            </section>
          ) : null}

          <section className="card" style={{ display: 'grid', gap: 8 }}>
            <h2 className="accenthead">Lock screen medical card</h2>
            <p className="tiny">
              Stays in the notification shade, visible with the phone still locked, so whoever helps
              you can read it before unlocking anything. A browser cannot pin it to the lock screen,
              so copy it into your phone&apos;s medical ID instead.
            </p>
            <p className="tiny" style={{ color: 'var(--text)' }}>
              {medicalBody || 'Blood group, allergies, current medicine, emergency contact'}
            </p>
            <div className="form-grid two">
              <span className="badge">{vaultOn ? 'PIN ON' : 'OFF'}</span>
              <button
                className="btn btn-soft btn-sm"
                onClick={() => {
                  if (!medicalBody) {
                    toast('Add blood group, allergies or an emergency contact first')
                    return
                  }
                  void navigator.clipboard?.writeText(medicalBody)
                  toast('Medical card copied')
                }}
                type="button"
              >
                Copy
              </button>
            </div>
            <p className="tiny">
              Phone&apos;s own medical ID: Android keeps its own copy under Settings → Safety &amp;
              emergency → Medical info.
            </p>
          </section>

          <div ref={formRef}>
            <ProfileForm draft={profileDraft} onChange={setProfileDraft} onSave={saveProfile} />
          </div>
        </>
      ) : null}

      {tab === 'second' ? (
        <>
          <section className="card">
            <h2 style={{ fontSize: 18 }}>My Second Life</h2>
            <p className="tiny" style={{ marginTop: 4 }}>
              Preserve future instructions, asset locations, and family guidance in one secure
              private sanctuary.
            </p>
            <button
              className="btn btn-primary btn-block"
              style={{ marginTop: 12 }}
              onClick={() => setRescueEditing(blankRescue('wish'))}
              type="button"
            >
              + Add Life Directive / Instruction
            </button>
          </section>

          {SECOND_LIFE_CARDS.map((card) => (
            <section className="card" key={card.title}>
              <b style={{ fontSize: 14 }}>{card.title}</b>
              <p className="tiny" style={{ marginTop: 2 }}>
                {card.body}
              </p>
            </section>
          ))}

          {state.rescue.filter((item) => item.kind === 'wish').length ? (
            <section>
              <div className="section-head">
                <h2 className="accenthead">Life directives</h2>
              </div>
              <div className="list">
                {state.rescue
                  .filter((item) => item.kind === 'wish')
                  .map((item) => (
                    <button
                      className="row"
                      key={item.id}
                      onClick={() => setRescueEditing(item)}
                      type="button"
                    >
                      <span className="tile">
                        <Icon name="note" size={16} />
                      </span>
                      <div className="row-main">
                        <p className="row-title">{item.name}</p>
                        <p className="row-sub">{item.detail || 'No details'}</p>
                      </div>
                      <Icon name="chevron" size={16} />
                    </button>
                  ))}
              </div>
            </section>
          ) : null}
        </>
      ) : null}

      {tab === 'files' ? (
        <div className="embed" style={{ display: 'grid', gap: 12 }}>
          <FileManager />
          <button className="btn btn-soft btn-block" onClick={() => navigate('/documents')}>
            <Icon name="folder" size={17} /> Folders &amp; storage
          </button>
        </div>
      ) : null}

      {tab === 'expiry' ? (
        <>
          <p className="tiny">
            One list for papers, medicine, cards and subscriptions — with a 30, 7 and 1 day warning.
          </p>
          <div className="list">
            {state.expiry.length === 0 ? (
              <div className="card">
                <Empty
                  icon="clock"
                  title="Nothing tracked"
                  hint="Add a passport, licence, medicine course or subscription expiry."
                  action={
                    <button className="btn btn-accent btn-sm" onClick={() => setExpiryEditing(blankExpiry())}>
                      <Icon name="plus" size={16} /> Add date
                    </button>
                  }
                />
              </div>
            ) : (
              [...state.expiry]
                .sort((a, b) => a.date.localeCompare(b.date))
                .map((item) => {
                  const away = daysBetween(todayKey(), item.date)
                  const tone = away < 0 ? 'high' : away <= 7 ? 'medium' : 'low'
                  return (
                    <button className="row" key={item.id} onClick={() => setExpiryEditing(item)}>
                      <span className={`tile ${away < 0 ? 'red' : away <= 30 ? 'amber' : ''}`}>
                        <Icon name="clock" size={18} />
                      </span>
                      <div className="row-main">
                        <p className="row-title">{item.name}</p>
                        <p className="row-sub">
                          {EXPIRY_KINDS.find((kind) => kind.value === item.kind)?.label} ·{' '}
                          {fullDate(item.date)}
                        </p>
                      </div>
                      <span className={`badge ${tone}`}>
                        {away < 0 ? `${-away}d ago` : away === 0 ? 'Today' : `${away}d`}
                      </span>
                    </button>
                  )
                })
            )}
          </div>
          <button className="fab" onClick={() => setExpiryEditing(blankExpiry())} aria-label="Add expiry">
            <Icon name="plus" size={24} />
          </button>
        </>
      ) : null}

      {tab === 'family' ? (
        <>
          <p className="tiny">
            What the people around you would need if something happened to you. Only what is on
            this phone, nothing online.
          </p>
          {RESCUE_KINDS.map((kind) => {
            const items = state.rescue.filter((item) => item.kind === kind.value)
            return (
              <section key={kind.value}>
                <div className="section-head">
                  <h2 className="section-title">{kind.group}</h2>
                  <button
                    className="section-link"
                    onClick={() => setRescueEditing(blankRescue(kind.value))}
                  >
                    Add
                  </button>
                </div>
                <div className="list" style={{ marginTop: 8 }}>
                  {items.length === 0 ? (
                    <p className="tiny" style={{ padding: '4px 2px' }}>
                      Nothing added yet.
                    </p>
                  ) : (
                    items.map((item) => (
                      <button className="row" key={item.id} onClick={() => setRescueEditing(item)}>
                        <span className="tile">
                          <Icon
                            name={item.kind === 'contact' ? 'phone' : item.kind === 'account' ? 'wallet' : 'folder'}
                            size={17}
                          />
                        </span>
                        <div className="row-main">
                          <p className="row-title">{item.name}</p>
                          <p className="row-sub">
                            {[item.detail, item.phone].filter(Boolean).join(' · ') || 'No details'}
                          </p>
                        </div>
                        <Icon name="chevron" size={16} />
                      </button>
                    ))
                  )}
                </div>
              </section>
            )
          })}
          <button className="fab" onClick={() => setRescueEditing(blankRescue('contact'))} aria-label="Add family info">
            <Icon name="plus" size={24} />
          </button>
        </>
      ) : null}

      {tab === 'letters' ? (
        <>
          <p className="tiny">
            Write to yourself now, read it months later. The app keeps the date and tells you the
            day it opens.
          </p>
          <div className="list">
            {state.letters.length === 0 ? (
              <div className="card">
                <Empty
                  icon="note"
                  title="No letters yet"
                  hint="Write one and pick when future-you gets to open it."
                  action={
                    <button className="btn btn-accent btn-sm" onClick={() => setLetterEditing(blankLetter())}>
                      <Icon name="plus" size={16} /> Write a letter
                    </button>
                  }
                />
              </div>
            ) : (
              [...state.letters]
                .sort((a, b) => a.openAt - b.openAt)
                .map((letter) => {
                  const open = letter.openAt <= Date.now()
                  const away = daysBetween(todayKey(), dayOf(letter.openAt))
                  return (
                    <button
                      className="row"
                      key={letter.id}
                      onClick={() => {
                        if (open) setReading(letter)
                        else
                          toast(
                            `This letter opens on ${fullDate(dayOf(letter.openAt))}. Until then it stays shut — that is the whole point.`,
                          )
                      }}
                    >
                      <span className={`tile ${open ? 'lime' : ''}`}>
                        <Icon name={open ? 'note' : 'lock'} size={18} />
                      </span>
                      <div className="row-main">
                        <p className="row-title">{open ? 'Ready to read' : 'Still sealed'}</p>
                        <p className="row-sub">
                          {open
                            ? `You wrote this on ${fullDate(dayOf(letter.writtenAt))}`
                            : away === 1
                              ? 'Opens tomorrow'
                              : away > 1
                                ? `Opens in ${away} days`
                                : 'Opens today'}
                        </p>
                      </div>
                      <Icon name="chevron" size={16} />
                    </button>
                  )
                })
            )}
          </div>
          <button className="fab" onClick={() => setLetterEditing(blankLetter())} aria-label="Write a letter">
            <Icon name="plus" size={24} />
          </button>
        </>
      ) : null}

      {tab === 'goals' ? (
        <>
          <p className="tiny">One-time life goals</p>
          <div className="card">
            <div style={{ display: 'flex', gap: 8 }}>
              <input
                className="input"
                placeholder="Driving, swimming, new skills — anything you want in life"
                value={goalText}
                onChange={(event) => setGoalText(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === 'Enter') addGoal()
                }}
              />
              <button className="btn btn-accent" onClick={addGoal}>
                <Icon name="plus" size={17} /> + Add lifetime goal
              </button>
            </div>
          </div>
          {state.goals.length > 0 ? (
            <p className="tiny">
              {state.goals.filter((goal) => goal.done).length} of {state.goals.length} done
            </p>
          ) : null}
          <div className="list">
            {state.goals.length === 0 ? (
              <div className="card">
                <Empty
                  icon="target"
                  title="No lifetime goals yet"
                  hint="Add driving, swimming, skills — anything."
                />
              </div>
            ) : (
              state.goals.map((goal) => (
                <div className="row" key={goal.id}>
                  <button
                    className={`check ${goal.done ? 'on' : ''}`}
                    aria-label={`Toggle ${goal.text}`}
                    onClick={() =>
                      update((draft) => {
                        const target = draft.goals.find((item) => item.id === goal.id)
                        if (target) target.done = !target.done
                      })
                    }
                  >
                    <Icon name="check" size={15} strokeWidth={3} />
                  </button>
                  <p className={`row-title row-main ${goal.done ? 'done' : ''}`}>{goal.text}</p>
                  <button
                    className="icon-btn"
                    style={{ width: 32, height: 32 }}
                    aria-label="Delete goal"
                    onClick={() =>
                      update((draft) => {
                        draft.goals = draft.goals.filter((item) => item.id !== goal.id)
                      })
                    }
                  >
                    <Icon name="close" size={15} />
                  </button>
                </div>
              ))
            )}
          </div>
        </>
      ) : null}

      <VoiceMemoSheet open={voiceOpen} onClose={() => setVoiceOpen(false)} />
      <QrSheet open={qrOpen} onClose={() => setQrOpen(false)} />
      <OcrSheet open={ocrOpen} onClose={() => setOcrOpen(false)} />

      <Sheet
        open={quickNote !== null}
        title="Quick Note"
        onClose={() => setQuickNote(null)}
        footer={
          <button
            className="btn btn-primary btn-block"
            onClick={() => {
              const text = (quickNote ?? '').trim()
              if (!text) {
                toast('Write something first')
                return
              }
              update((draft) => {
                draft.notes = [
                  { id: newId(), text, tags: [], pinned: false, createdAt: Date.now(), updatedAt: Date.now() },
                  ...draft.notes,
                ]
              })
              setQuickNote(null)
              toast('Note saved')
            }}
          >
            Save note
          </button>
        }
      >
        <textarea
          className="textarea"
          style={{ minHeight: 160 }}
          placeholder="Write your note…"
          value={quickNote ?? ''}
          onChange={(event) => setQuickNote(event.target.value)}
          autoFocus
        />
      </Sheet>

      <ExpiryEditor
        key={`expiry-${expiryEditing?.id ?? 'new'}`}
        item={expiryEditing}
        onClose={() => setExpiryEditing(null)}
        onSave={saveExpiry}
        onDelete={(id) => {
          update((draft) => {
            draft.expiry = draft.expiry.filter((item) => item.id !== id)
          })
          setExpiryEditing(null)
          toast('Deleted')
        }}
      />

      <RescueEditor
        key={`rescue-${rescueEditing?.id ?? 'new'}`}
        item={rescueEditing}
        onClose={() => setRescueEditing(null)}
        onSave={saveRescue}
        onDelete={(id) => {
          update((draft) => {
            draft.rescue = draft.rescue.filter((item) => item.id !== id)
          })
          setRescueEditing(null)
          toast('Deleted')
        }}
      />

      <LetterEditor
        key={`letter-${letterEditing?.id ?? 'new'}`}
        letter={letterEditing}
        onClose={() => setLetterEditing(null)}
        onSave={saveLetter}
      />

      <Sheet
        open={Boolean(reading)}
        title="A letter from past-you"
        onClose={() => setReading(null)}
        footer={
          <button
            className="btn btn-danger btn-sm"
            onClick={async () => {
              if (!reading) return
              const ok = await askConfirm({
                title: 'Remove this letter?',
                body: 'It is deleted for good.',
                confirmLabel: 'Remove letter',
                danger: true,
              })
              if (!ok) return
              update((draft) => {
                draft.letters = draft.letters.filter((item) => item.id !== reading.id)
              })
              setReading(null)
              toast('Letter removed')
            }}
          >
            <Icon name="trash" size={16} /> Remove
          </button>
        }
      >
        {reading ? (
          <>
            <p className="tiny">
              Written {relDay(dayOf(reading.writtenAt))} · opened {fullDate(dayOf(reading.openAt))}
            </p>
            <p style={{ whiteSpace: 'pre-wrap', fontSize: 15, lineHeight: 1.65 }}>{reading.body}</p>
          </>
        ) : null}
      </Sheet>
    </div>
  )
}

const PROFILE_FIELDS: (keyof Profile)[] = [
  'name',
  'dob',
  'bloodGroup',
  'phone',
  'email',
  'address',
  'profession',
  'education',
  'allergies',
  'medicines',
  'doctorName',
  'doctorPhone',
  'emergencyName',
  'emergencyPhone',
]

