import { useMemo, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import { useStore } from '../lib/store'
import { daysBetween, relDay, todayKey } from '../lib/dates'
import { formatMoney, newId, remove, upsert } from '../lib/util'
import { pushTrash } from '../lib/trash'
import { khataText, normalizePhone, personTotals, signed, smsUrl, whatsappUrl } from '../lib/khata'
import { usePageAction } from '../lib/pageAction'
import type { KhataEntry, KhataKind } from '../types'

const KINDS: { value: KhataKind; label: string; hint: string }[] = [
  { value: 'gave', label: 'You gave', hint: 'They owe you' },
  { value: 'took', label: 'You took', hint: 'You owe them' },
  { value: 'got', label: 'You got', hint: 'They paid you back' },
  { value: 'paid', label: 'You paid', hint: 'You paid them back' },
]

function blank(): KhataEntry {
  return {
    id: newId(),
    person: '',
    kind: 'gave',
    amount: 0,
    date: todayKey(),
    note: '',
    due: '',
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

export default function Khata() {
  const { state, update, toast } = useStore()
  const navigate = useNavigate()
  const currency = state.settings.currency
  const position = state.settings.currencyPosition
  const [query, setQuery] = useState('')
  const [openPerson, setOpenPerson] = useState<string | null>(null)
  const [editing, setEditing] = useState<KhataEntry | null>(null)
  const [shown, setShown] = useState(20)

  usePageAction({ label: 'Add entry', icon: 'plus', onClick: () => setEditing(blank()) })

  const people = useMemo(() => personTotals(state.khata), [state.khata])
  const [attachment, setAttachment] = useState<File | null>(null)
  const attachmentInput = useRef<HTMLInputElement>(null)
  const openPersonTotal = people.find((person) => person.name === openPerson) ?? null

  const filtered = people.filter(
    (person) => !query || person.name.toLowerCase().includes(query.toLowerCase()),
  )
  const visible = filtered.slice(0, shown)
  const receivable = people.reduce((sum, person) => sum + Math.max(0, person.balance), 0)
  const payable = people.reduce((sum, person) => sum + Math.max(0, -person.balance), 0)

  // Budget: money given or paid in this month, against what Settings says is planned.
  const budget = state.settings.monthlyBudget ?? 0
  const monthKey = todayKey().slice(0, 7)
  const spent = state.khata
    .filter(
      (entry) =>
        entry.date.startsWith(monthKey) && (entry.kind === 'gave' || entry.kind === 'paid'),
    )
    .reduce((sum, entry) => sum + entry.amount, 0)
  const used = budget > 0 ? Math.min(100, Math.round((spent / budget) * 100)) : 0

  const personEntries = openPerson
    ? state.khata
        .filter((entry) => entry.person.trim().toLowerCase() === openPerson.toLowerCase())
        .sort((a, b) => b.date.localeCompare(a.date) || b.createdAt - a.createdAt)
    : []
  const personBalance = personEntries.reduce((sum, entry) => sum + signed(entry), 0)

  const save = (entry: KhataEntry) => {
    if (!entry.person.trim() || entry.amount <= 0) {
      toast('Add a name and an amount')
      return
    }
    const before = state.khata.find((item) => item.id === entry.id) ?? null
    update((draft) => {
      draft.khata = upsert(draft.khata, {
        ...entry,
        person: entry.person.trim(),
        phone: normalizePhone(entry.phone ?? ''),
        updatedAt: Date.now(),
      })
    })
    setEditing(null)
    toast(before ? 'Entry updated' : 'Entry added', {
      label: 'Undo',
      run: () =>
        update((draft) => {
          if (before) draft.khata = upsert(draft.khata, before)
          else draft.khata = remove(draft.khata, entry.id)
        }),
    })
  }

  const removeEntry = (id: string) => {
    const entry = state.khata.find((item) => item.id === id)
    update((draft) => {
      if (entry) pushTrash(draft, 'khata', `${entry.person} · ${entry.amount}`, entry)
      draft.khata = remove(draft.khata, id)
    })
    setEditing(null)
    toast(
      'Entry deleted',
      entry
        ? {
            label: 'Undo',
            run: () =>
              update((draft) => {
                draft.khata = upsert(draft.khata, entry)
              }),
          }
        : undefined,
    )
  }

  const shareText = () =>
    openPersonTotal ? khataText(openPersonTotal, currency, position) : ''

  const remindWhatsApp = async () => {
    if (!openPersonTotal) return
    const text = shareText()
    // A file can go with the message when the phone can share files.
    if (attachment && navigator.canShare?.({ files: [attachment] })) {
      try {
        await navigator.share({ text, files: [attachment] })
        return
      } catch {
        // The user closed the share sheet; fall through to plain WhatsApp.
      }
    }
    window.open(whatsappUrl(openPersonTotal.phone, text), '_blank', 'noopener')
    if (attachment) toast('Text sent. Attach your file in the WhatsApp chat.')
  }

  const remindSms = () => {
    if (!openPersonTotal) return
    window.location.href = smsUrl(openPersonTotal.phone, shareText())
  }

  return (
    <div className="screen khata">
      <div className="card khata-side" style={{ display: 'grid', gap: 14 }}>
        <div>
          <p className="section-title">Net balance</p>
          <p
            style={{
              fontSize: 26,
              fontWeight: 700,
              letterSpacing: '-0.6px',
              color: personBalanceColor(receivable - payable),
            }}
          >
            {formatMoney(receivable - payable, currency, position)}
          </p>
          <p className="tiny">
            {receivable >= payable ? 'In your favour overall' : 'You owe more than you are owed'}
          </p>
        </div>
        <div className="stats">
          <div className="stat">
            <b style={{ color: moneyColor(receivable) }}>{formatMoney(receivable, currency, position)}</b>
            <span>You will get</span>
          </div>
          <div className="stat">
            <b style={{ color: moneyColor(payable) }}>{formatMoney(payable, currency, position)}</b>
            <span>You will give</span>
          </div>
          <div className="stat">
            <b>{people.length}</b>
            <span>People</span>
          </div>
        </div>
        {budget > 0 ? (
          <div style={{ display: 'grid', gap: 6 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
              <span className="tiny">
                This month · {formatMoney(spent, currency, position)} of{' '}
                {formatMoney(budget, currency, position)}
              </span>
              <span className="tiny" style={{ color: spent > budget ? 'var(--danger)' : undefined }}>
                {spent > budget
                  ? `Over by ${formatMoney(spent - budget, currency, position)}`
                  : `${formatMoney(budget - spent, currency, position)} left`}
              </span>
            </div>
            <div className={`progress ${spent > budget ? 'over' : ''}`}>
              <span style={{ width: `${Math.max(2, used)}%` }} />
            </div>
          </div>
        ) : (
          <button className="btn btn-soft btn-sm btn-block" onClick={() => navigate('/settings')}>
            <Icon name="goal" size={16} /> Set a monthly budget
          </button>
        )}
        <button className="btn btn-soft btn-sm btn-block" onClick={() => navigate('/khata/statement')}>
          <Icon name="file" size={16} /> Monthly statement
        </button>
      </div>

      <div className="khata-search" style={{ position: 'relative' }}>
        <span style={{ position: 'absolute', left: 14, top: 14, color: 'var(--ink-3)' }}>
          <Icon name="search" size={18} />
        </span>
        <input
          className="input"
          style={{ paddingLeft: 42 }}
          placeholder="Search people"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          aria-label="Search people"
        />
      </div>

      {filtered.length === 0 ? (
        <div className="card khata-list-col">
          <Empty
            icon="wallet"
            title={query ? 'No person found' : 'Khata is empty'}
            hint={
              query
                ? 'Try another name.'
                : 'Record money you gave or took, and see exactly where each person stands.'
            }
            action={
              <button className="btn btn-accent btn-sm" onClick={() => setEditing(blank())}>
                <Icon name="plus" size={16} /> Add entry
              </button>
            }
          />
        </div>
      ) : (
        <>
        <div className="list khata-people-mobile khata-list-col">
          {visible.map((person) => {
            const overdue = person.due && person.due <= todayKey() && person.balance !== 0
            return (
              <button className="row" key={person.name} onClick={() => setOpenPerson(person.name)}>
                <PersonAvatar name={person.name} positive={person.balance >= 0} />
                <div className="row-main">
                  <p className="row-title">{person.name}</p>
                  <p className="row-sub">
                    {person.balance >= 0 ? 'Owes you' : 'You owe'}
                    {person.due ? ` · due ${relDay(person.due)}` : ''}
                    {overdue ? <span className="badge high">Due</span> : null}
                  </p>
                </div>
                <div className="row-trail" style={{ flexDirection: 'column', alignItems: 'flex-end' }}>
                  <b
                    style={{
                      fontSize: 13.5,
                      color: person.balance >= 0 ? 'var(--ok)' : 'var(--danger)',
                    }}
                  >
                    {formatMoney(Math.abs(person.balance), currency, position)}
                  </b>
                  <Icon name="chevron" size={15} />
                </div>
              </button>
            )
          })}
          <ShowMoreButton left={filtered.length - visible.length} onMore={() => setShown((count) => count + 20)} />
        </div>

        <div className="card desktop-table-card khata-list-col" style={{ padding: 0, overflow: 'hidden' }}>
          <div style={{ overflowX: 'auto' }}>
          <table className="data-table data-table-clickable">
            <thead>
              <tr>
                <th>Person</th>
                <th>Status</th>
                <th>Due</th>
                <th className="num">Balance</th>
              </tr>
            </thead>
            <tbody>
              {visible.map((person) => {
                const overdue = person.due && person.due <= todayKey() && person.balance !== 0
                return (
                  <tr key={person.name} onClick={() => setOpenPerson(person.name)}>
                    <td>
                      <span className="cell-person">
                        <PersonAvatar name={person.name} positive={person.balance >= 0} />
                        {person.name}
                      </span>
                    </td>
                    <td>{person.balance >= 0 ? 'Owes you' : 'You owe'}</td>
                    <td>
                      {person.due ? relDay(person.due) : '—'}
                      {overdue ? <span className="badge high" style={{ marginLeft: 8 }}>Due</span> : null}
                    </td>
                    <td
                      className="num"
                      style={{
                        fontWeight: 700,
                        color: person.balance >= 0 ? 'var(--ok)' : 'var(--danger)',
                      }}
                    >
                      {formatMoney(Math.abs(person.balance), currency, position)}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
          </div>
          {filtered.length > visible.length ? (
            <div style={{ padding: 12 }}>
              <ShowMoreButton left={filtered.length - visible.length} onMore={() => setShown((count) => count + 20)} />
            </div>
          ) : null}
        </div>
        </>
      )}

      <button className="fab" onClick={() => setEditing(blank())} aria-label="Add khata entry">
        <Icon name="plus" size={24} />
      </button>

      <Sheet
        open={Boolean(openPerson)}
        title={openPerson ? `${openPerson} · history` : 'Person'}
        onClose={() => setOpenPerson(null)}
        footer={
          <>
            <button
              className="btn btn-soft btn-sm"
              onClick={() => {
                const entry = blank()
                entry.person = openPerson ?? ''
                setOpenPerson(null)
                setEditing(entry)
              }}
            >
              <Icon name="plus" size={16} /> Entry
            </button>
            <button className="btn btn-primary btn-block" onClick={() => setOpenPerson(null)}>
              Close
            </button>
          </>
        }
      >
        <div className="card" style={{ display: 'flex', justifyContent: 'space-between' }}>
          <div>
            <p className="section-title">Balance</p>
            <p
              style={{
                fontSize: 22,
                fontWeight: 700,
                color: personBalance >= 0 ? 'var(--ok)' : 'var(--danger)',
              }}
            >
              {formatMoney(Math.abs(personBalance), currency, position)}
            </p>
          </div>
          <span className={`badge ${personBalance >= 0 ? 'low' : 'high'}`}>
            {personBalance === 0
              ? 'Settled'
              : personBalance > 0
                ? `Gets ${formatMoney(personBalance, currency, position)}`
                : `Gives ${formatMoney(-personBalance, currency, position)}`}
          </span>
        </div>

        {personBalance !== 0 ? (
          <button
            className="btn btn-accent btn-block btn-sm"
            onClick={async () => {
              const name = openPerson ?? ''
              const ok = await askConfirm({
                title: `Settle with ${name}?`,
                body:
                  personBalance > 0
                    ? `You got ${formatMoney(personBalance, currency, position)} back. One entry is added so the balance becomes zero.`
                    : `You paid ${formatMoney(-personBalance, currency, position)}. One entry is added so the balance becomes zero.`,
                confirmLabel: 'Settle',
              })
              if (!ok) return
              update((draft) => {
                draft.khata = [
                  {
                    id: newId(),
                    person: name,
                    kind: personBalance > 0 ? 'got' : 'paid',
                    amount: Math.abs(personBalance),
                    date: todayKey(),
                    note: 'Settled up',
                    due: '',
                    createdAt: Date.now(),
                    updatedAt: Date.now(),
                  },
                  ...draft.khata,
                ]
              })
              setOpenPerson(null)
              toast('Settled — balance is zero')
            }}
          >
            <Icon name="check" size={16} /> Settle with {openPerson}
          </button>
        ) : null}

        <div className="card" style={{ display: 'grid', gap: 8 }}>
          <p className="section-title">Remind {openPerson}</p>
          {openPersonTotal?.phone ? (
            <>
              <p className="tiny">
                {openPersonTotal.phone} · the khata text goes as written. You can add an image or a
                PDF for WhatsApp.
              </p>
              <div className="form-grid two">
                <button className="btn btn-soft btn-sm" onClick={() => void remindWhatsApp()} type="button">
                  <Icon name="share" size={16} /> WhatsApp
                </button>
                <button className="btn btn-soft btn-sm" onClick={remindSms} type="button">
                  <Icon name="phone" size={16} /> SMS
                </button>
              </div>
            </>
          ) : (
            <p className="tiny">
              Add a phone number to an entry for this person. The WhatsApp and SMS buttons then
              appear here. Use the country code, like 923001234567.
            </p>
          )}
          <button
            className="btn btn-soft btn-sm btn-block"
            onClick={() => attachmentInput.current?.click()}
            type="button"
          >
            <Icon name="attachment" size={16} />{' '}
            {attachment ? attachment.name : 'Add image or PDF (optional)'}
          </button>
          {attachment ? (
            <button
              className="btn btn-soft btn-sm btn-block"
              onClick={() => setAttachment(null)}
              type="button"
            >
              Remove the file
            </button>
          ) : null}
          <input
            ref={attachmentInput}
            type="file"
            accept="image/*,application/pdf"
            hidden
            onChange={(event) => {
              const file = event.target.files?.[0]
              if (!file) return
              if (file.size > 10 * 1024 * 1024) {
                toast('Pick a file under 10 MB')
                return
              }
              setAttachment(file)
              event.target.value = ''
            }}
          />
        </div>

        {personEntries.length === 0 ? (
          <Empty icon="wallet" title="No entries" hint="Add the first entry for this person." />
        ) : (
          <div className="list">
            {personEntries.map((entry) => (
              <button className="row" key={entry.id} onClick={() => setEditing(entry)}>
                <span className={`tile ${signed(entry) >= 0 ? 'lime' : 'red'}`}>
                  <Icon name={signed(entry) >= 0 ? 'download' : 'upload'} size={17} />
                </span>
                <div className="row-main">
                  <p className="row-title">
                    {KINDS.find((kind) => kind.value === entry.kind)?.label}
                    {entry.note ? ` · ${entry.note}` : ''}
                  </p>
                  <p className="row-sub">
                    <span>{relDay(entry.date)}</span>
                    {entry.due ? <span>· due {relDay(entry.due)}</span> : null}
                  </p>
                </div>
                <b style={{ fontSize: 13.5 }}>{formatMoney(entry.amount, currency, position)}</b>
              </button>
            ))}
          </div>
        )}
      </Sheet>

      <KhataEditor
        key={editing?.id ?? 'none'}
        entry={editing}
        people={people.map((person) => person.name)}
        currency={currency}
        position={position}
        onClose={() => setEditing(null)}
        onSave={save}
        onDelete={removeEntry}
      />
    </div>
  )
}

/** A zero amount is not a warning, so it stays neutral grey. */
function moneyColor(amount: number): string {
  if (amount <= 0) return 'var(--ink-2)'
  return 'var(--ok)'
}

function personBalanceColor(balance: number): string {
  if (balance > 0) return 'var(--ok)'
  if (balance < 0) return 'var(--danger)'
  return 'var(--ink)'
}

function PersonAvatar({ name, positive }: { name: string; positive: boolean }) {
  return (
    <span
      className="tile"
      style={{
        background: positive ? 'color-mix(in srgb, var(--accent) 30%, var(--surface))' : 'var(--danger-soft)',
        color: positive ? 'var(--accent-ink)' : 'var(--danger)',
        fontWeight: 700,
        fontSize: 14,
      }}
    >
      {name.slice(0, 1).toUpperCase()}
    </span>
  )
}

function ShowMoreButton({ left, onMore }: { left: number; onMore: () => void }) {
  if (left <= 0) return null
  return (
    <button className="btn btn-soft btn-sm" onClick={onMore} type="button">
      Show 20 more ({left} left)
    </button>
  )
}

function KhataEditor({
  entry,
  people,
  currency,
  position,
  onClose,
  onSave,
  onDelete,
}: {
  entry: KhataEntry | null
  people: string[]
  currency: string
  position: 'suffix' | 'prefix'
  onClose: () => void
  onSave: (entry: KhataEntry) => void
  onDelete: (id: string) => void
}) {
  const [draft, setDraft] = useState<KhataEntry | null>(entry)
  if (!entry || !draft) return null
  const set = (patch: Partial<KhataEntry>) => setDraft({ ...draft, ...patch })
  const existing = entry.amount > 0
  const kind = KINDS.find((option) => option.value === draft.kind)

  return (
    <Sheet
      open
      title={existing ? 'Edit khata entry' : 'Add khata entry'}
      onClose={onClose}
      footer={
        <>
          {existing ? (
            <button
              className="btn btn-danger btn-sm"
              onClick={async () => {
                const ok = await askConfirm({
                  title: 'Delete this entry?',
                  body: 'The person’s balance changes back.',
                  confirmLabel: 'Delete entry',
                  danger: true,
                })
                if (ok) onDelete(draft.id)
              }}
            >
              <Icon name="trash" size={17} />
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
            {existing ? 'Save entry' : 'Add entry'}
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="khata-person">Person</label>
        <input
          id="khata-person"
          className="input"
          list="khata-people"
          placeholder="Name"
          value={draft.person}
          onChange={(event) => set({ person: event.target.value })}
          autoFocus
        />
        <datalist id="khata-people">
          {people.map((name) => (
            <option key={name} value={name} />
          ))}
        </datalist>
      </div>

      <div className="field">
        <span className="field-label">Type</span>
        <div className="chip-row">
          {KINDS.map((option) => (
            <button
              key={option.value}
              type="button"
              className={`chip ${draft.kind === option.value ? 'on' : ''}`}
              onClick={() => set({ kind: option.value })}
            >
              {option.label}
            </button>
          ))}
        </div>
        <p className="tiny">{kind?.hint}</p>
      </div>

      <div className="field">
        <label htmlFor="khata-amount">Amount</label>
        <div style={{ position: 'relative' }}>
          <input
            id="khata-amount"
            className="input"
            type="number"
            inputMode="decimal"
            min={0}
            step="0.01"
            placeholder="0"
            value={draft.amount || ''}
            onChange={(event) => set({ amount: Number(event.target.value) })}
          />
          <span
            style={{
              position: 'absolute',
              right: 14,
              top: 14,
              fontSize: 12,
              color: 'var(--ink-3)',
            }}
          >
            {currency}
          </span>
        </div>
        <p className="tiny">{formatMoney(draft.amount || 0, currency, position)}</p>
      </div>

      <div className="form-grid two">
        <div className="field">
          <label htmlFor="khata-date">Date</label>
          <input
            id="khata-date"
            type="date"
            className="input"
            value={draft.date}
            onChange={(event) => set({ date: event.target.value })}
          />
        </div>
        <div className="field">
          <label htmlFor="khata-due">Promise date</label>
          <input
            id="khata-due"
            type="date"
            className="input"
            value={draft.due}
            onChange={(event) => set({ due: event.target.value })}
          />
        </div>
      </div>

      <div className="field">
        <label htmlFor="khata-phone">Phone for a reminder (optional)</label>
        <input
          id="khata-phone"
          className="input"
          type="tel"
          inputMode="tel"
          placeholder="e.g. 923001234567"
          value={draft.phone ?? ''}
          onChange={(event) => set({ phone: event.target.value })}
        />
        <p className="tiny">With the country code. This turns on WhatsApp and SMS in the person sheet.</p>
      </div>

      <div className="field">
        <label htmlFor="khata-note">Note</label>
        <input
          id="khata-note"
          className="input"
          placeholder="Optional"
          value={draft.note}
          onChange={(event) => set({ note: event.target.value })}
        />
      </div>

      {draft.due ? (
        <p className="tiny">
          {daysBetween(todayKey(), draft.due) >= 0
            ? `Due in ${daysBetween(todayKey(), draft.due)} days — you'll see a dot on My Self when it arrives.`
            : 'That promise date has already passed.'}
        </p>
      ) : null}
    </Sheet>
  )
}
