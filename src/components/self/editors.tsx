import { useState } from 'react'
import { Icon } from '../Icon'
import { Sheet } from '../ui'
import { addMonths, fullDate, todayKey } from '../../lib/dates'
import type { ExpiryItem, ExpiryKind, Letter, Profile, RescueItem, RescueKind } from '../../types'
import { EXPIRY_KINDS, RESCUE_KINDS, atNine, dayOf } from './helpers'

export function ProfileForm({
  draft,
  onChange,
  onSave,
}: {
  draft: Profile
  onChange: (profile: Profile) => void
  onSave: () => void
}) {
  const set = (patch: Partial<Profile>) => onChange({ ...draft, ...patch })
  const text = (key: keyof Profile, label: string, placeholder = '', type = 'text') => (
    <div className="field">
      <label htmlFor={`profile-${key}`}>{label}</label>
      <input
        id={`profile-${key}`}
        className="input"
        type={type}
        placeholder={placeholder}
        value={draft[key]}
        onChange={(event) => set({ [key]: event.target.value } as Partial<Profile>)}
      />
    </div>
  )

  return (
    <div style={{ display: 'grid', gap: 14 }}>
      <div className="card" style={{ display: 'grid', gap: 12 }}>
        <p className="section-title">PERSONAL</p>
        {text('name', 'Full Name', 'Enter your full name')}
        <div className="form-grid two">
          {text('dob', 'Date of Birth', '', 'date')}
          <div className="field">
            <label htmlFor="profile-blood">Blood Group</label>
            <select
              id="profile-blood"
              className="select"
              value={draft.bloodGroup}
              onChange={(event) => set({ bloodGroup: event.target.value })}
            >
              <option value="">Not set</option>
              {['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'].map((group) => (
                <option key={group} value={group}>
                  {group}
                </option>
              ))}
            </select>
          </div>
        </div>
        <div className="form-grid two">
          {text('phone', 'Mobile Number', '+92 300 1234567', 'tel')}
          {text('email', 'Email Address', 'your.email@example.com', 'email')}
        </div>
        {text('address', 'Address')}
        <div className="form-grid two">
          {text('profession', 'Profession')}
          {text('education', 'Education')}
        </div>
      </div>

      <div className="card" style={{ display: 'grid', gap: 12 }}>
        <p className="section-title">HEALTH</p>
        {text('allergies', 'Allergies', 'e.g. penicillin')}
        {text('medicines', 'Ongoing Medicines', 'e.g. 5mg daily')}
        <div className="form-grid two">
          {text('doctorName', 'Doctor Name')}
          {text('doctorPhone', 'Doctor Phone', '', 'tel')}
        </div>
      </div>

      <div className="card" style={{ display: 'grid', gap: 12 }}>
        <p className="section-title">EMERGENCY</p>
        <div className="form-grid two">
          {text('emergencyName', 'Emergency Contact')}
          {text('emergencyPhone', 'Emergency Phone', '+92 321 ...', 'tel')}
        </div>
      </div>

      <button className="btn btn-primary btn-block" onClick={onSave}>
        Save profile
      </button>
    </div>
  )
}

export function ExpiryEditor({
  item,
  onClose,
  onSave,
  onDelete,
}: {
  item: ExpiryItem | null
  onClose: () => void
  onSave: (item: ExpiryItem) => void
  onDelete: (id: string) => void
}) {
  const [draft, setDraft] = useState<ExpiryItem | null>(item)
  if (!item || !draft) return null
  const set = (patch: Partial<ExpiryItem>) => setDraft({ ...draft, ...patch })
  return (
    <Sheet
      open
      title={item.name ? 'Edit expiry' : 'Add expiry'}
      onClose={onClose}
      footer={
        <>
          {item.name ? (
            <button className="btn btn-danger btn-sm" onClick={() => onDelete(draft.id)}>
              <Icon name="trash" size={17} />
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
            Save
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="expiry-name">What expires</label>
        <input
          id="expiry-name"
          className="input"
          placeholder="e.g. Passport"
          value={draft.name}
          onChange={(event) => set({ name: event.target.value })}
          autoFocus
        />
      </div>
      <div className="field">
        <label htmlFor="expiry-kind">Type</label>
        <select
          id="expiry-kind"
          className="select"
          value={draft.kind}
          onChange={(event) => set({ kind: event.target.value as ExpiryKind })}
        >
          {EXPIRY_KINDS.map((kind) => (
            <option key={kind.value} value={kind.value}>
              {kind.label}
            </option>
          ))}
        </select>
      </div>
      <div className="field">
        <label htmlFor="expiry-date">Expiry date</label>
        <input
          id="expiry-date"
          type="date"
          className="input"
          value={draft.date}
          onChange={(event) => set({ date: event.target.value })}
        />
      </div>
      <div className="field">
        <label htmlFor="expiry-note">Note (optional)</label>
        <input
          id="expiry-note"
          className="input"
          value={draft.note}
          onChange={(event) => set({ note: event.target.value })}
        />
      </div>
    </Sheet>
  )
}

export function RescueEditor({
  item,
  onClose,
  onSave,
  onDelete,
}: {
  item: RescueItem | null
  onClose: () => void
  onSave: (item: RescueItem) => void
  onDelete: (id: string) => void
}) {
  const [draft, setDraft] = useState<RescueItem | null>(item)
  if (!item || !draft) return null
  const set = (patch: Partial<RescueItem>) => setDraft({ ...draft, ...patch })
  return (
    <Sheet
      open
      title={item.name ? 'Edit' : 'Family rescue info'}
      onClose={onClose}
      footer={
        <>
          {item.name ? (
            <button className="btn btn-danger btn-sm" onClick={() => onDelete(draft.id)}>
              <Icon name="trash" size={17} /> Remove
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
            Save
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="rescue-kind">What kind</label>
        <select
          id="rescue-kind"
          className="select"
          value={draft.kind}
          onChange={(event) => set({ kind: event.target.value as RescueKind })}
        >
          {RESCUE_KINDS.map((kind) => (
            <option key={kind.value} value={kind.value}>
              {kind.label}
            </option>
          ))}
        </select>
      </div>
      <div className="field">
        <label htmlFor="rescue-name">Name</label>
        <input
          id="rescue-name"
          className="input"
          placeholder={RESCUE_KINDS.find((kind) => kind.value === draft.kind)?.hint}
          value={draft.name}
          onChange={(event) => set({ name: event.target.value })}
          autoFocus
        />
      </div>
      <div className="field">
        <label htmlFor="rescue-detail">Detail</label>
        <textarea
          id="rescue-detail"
          className="textarea"
          style={{ minHeight: 90 }}
          placeholder="Relation, branch, place — whatever tells the story"
          value={draft.detail}
          onChange={(event) => set({ detail: event.target.value })}
        />
      </div>
      <div className="form-grid two">
        <div className="field">
                      <label htmlFor="rescue-phone">Phone</label>
          <input
            id="rescue-phone"
            type="tel"
            className="input"
            placeholder="03xx xxxxxxx"
            value={draft.phone}
            onChange={(event) => set({ phone: event.target.value })}
          />
        </div>
        <div className="field">
          <label htmlFor="rescue-link">Folder link (optional)</label>
          <input
            id="rescue-link"
            className="input"
            placeholder="https://drive.google.com/…"
            value={draft.link}
            onChange={(event) => set({ link: event.target.value })}
          />
        </div>
      </div>
    </Sheet>
  )
}

export function LetterEditor({
  letter,
  onClose,
  onSave,
}: {
  letter: Letter | null
  onClose: () => void
  onSave: (letter: Letter) => void
}) {
  const [draft, setDraft] = useState<Letter | null>(letter)
  const [custom, setCustom] = useState('')
  if (!letter || !draft) return null

  const setMonths = (months: number) => {
    const key = addMonths(dayOf(draft.writtenAt), months)
    setDraft({ ...draft, openAt: atNine(key) })
    setCustom('')
  }

  const openLabel = draft.openAt ? fullDate(dayOf(draft.openAt)) : 'Pick when it opens'

  return (
    <Sheet
      open
      title="Write a letter"
      onClose={onClose}
      footer={
        <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
          Seal letter
        </button>
      }
    >
      <div className="field">
        <label htmlFor="letter-body">Letter to your future self</label>
        <textarea
          id="letter-body"
          className="textarea"
          style={{ minHeight: 190 }}
          placeholder="What do you want past-you to remember?"
          value={draft.body}
          onChange={(event) => setDraft({ ...draft, body: event.target.value })}
          autoFocus
        />
      </div>
      <div className="field">
        <span className="field-label">Open in</span>
        <div className="chip-row">
          {[3, 6, 12].map((months) => (
            <button
              key={months}
              type="button"
              className="chip"
              onClick={() => setMonths(months)}
            >
              {months === 12 ? '1 year' : `${months} months`}
            </button>
          ))}
        </div>
      </div>
      <div className="field">
        <label htmlFor="letter-date">Choose a date</label>
        <input
          id="letter-date"
          type="date"
          className="input"
          value={custom}
          min={todayKey()}
          onChange={(event) => {
            setCustom(event.target.value)
            if (event.target.value) setDraft({ ...draft, openAt: atNine(event.target.value) })
          }}
        />
      </div>
      <p className="tiny">Opens on {openLabel} at 9:00 AM.</p>
    </Sheet>
  )
}

