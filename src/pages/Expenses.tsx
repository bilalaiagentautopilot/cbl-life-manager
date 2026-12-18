import { useEffect, useMemo, useRef, useState } from 'react'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { useStore } from '../lib/store'
import { fullDate, monthLabel, todayKey } from '../lib/dates'
import { formatMoney, newId, remove, upsert } from '../lib/util'
import { pushTrash } from '../lib/trash'
import { getFile, putFile } from '../lib/db'
import { ocrImage, ocrReady } from '../lib/files'
import { usePageAction } from '../lib/pageAction'
import type { Expense, ExpenseKind } from '../types'

const CATEGORIES = ['Food', 'Travel', 'Bills', 'Shopping', 'Health', 'Home', 'Other']
const MONTHS = [
  'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun',
  'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec',
]

function blank(): Expense {
  return {
    id: newId(),
    label: '',
    category: 'Food',
    kind: 'out',
    amount: 0,
    date: todayKey(),
    note: '',
    receiptId: '',
    createdAt: Date.now(),
    updatedAt: Date.now(),
  }
}

function monthOf(date: string): string {
  return date ? date.slice(0, 7) : ''
}

export default function Expenses() {
  const { state, update, toast } = useStore()
  const currency = state.settings.currency
  const position = state.settings.currencyPosition
  const [month, setMonth] = useState(() => todayKey().slice(0, 7))
  const [category, setCategory] = useState('All')
  const [editing, setEditing] = useState<Expense | null>(null)
  const [shown, setShown] = useState(20)

  const monthItems = useMemo(
    () => state.expenses.filter((item) => monthOf(item.date) === month),
    [state.expenses, month],
  )
  const spent = monthItems.filter((i) => i.kind === 'out').reduce((sum, i) => sum + i.amount, 0)
  const received = monthItems.filter((i) => i.kind === 'in').reduce((sum, i) => sum + i.amount, 0)
  const budget = state.settings.monthlyBudget

  const byCategory = useMemo(() => {
    const map = new Map<string, number>()
    for (const item of monthItems) {
      if (item.kind !== 'out') continue
      const key = item.category || 'Other'
      map.set(key, (map.get(key) ?? 0) + item.amount)
    }
    return Array.from(map.entries()).sort((a, b) => b[1] - a[1])
  }, [monthItems])

  const cats = useMemo(() => {
    const seen = new Set<string>(CATEGORIES)
    for (const item of state.expenses) if (item.category) seen.add(item.category)
    return Array.from(seen)
  }, [state.expenses])

  const list = useMemo(() => {
    const items =
      category === 'All'
        ? monthItems
        : monthItems.filter((item) => (item.category || 'Other') === category)
    return [...items].sort((a, b) => b.date.localeCompare(a.date) || b.createdAt - a.createdAt)
  }, [monthItems, category])

  const moveMonth = (delta: number) => {
    const [y, m] = month.split('-').map(Number)
    const date = new Date(y, m - 1 + delta, 1)
    setMonth(
      `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`,
    )
    setShown(20)
  }

  const save = (item: Expense) => {
    if (!item.label.trim()) {
      toast('Write what it was for')
      return
    }
    if (!(item.amount > 0)) {
      toast('Enter an amount above zero')
      return
    }
    update((draft) => {
      draft.expenses = upsert(draft.expenses, {
        ...item,
        label: item.label.trim(),
        amount: Math.round(item.amount),
        updatedAt: Date.now(),
      })
    })
    setEditing(null)
    toast('Expense saved')
  }

  const removeItem = (id: string) => {
    const item = state.expenses.find((entry) => entry.id === id)
    update((draft) => {
      if (item) pushTrash(draft, 'expense', item.label, item)
      draft.expenses = remove(draft.expenses, id)
    })
    setEditing(null)
    toast('Moved to the recycle bin', {
      label: 'Undo',
      run: () =>
        update((draft) => {
          if (item) draft.expenses = upsert(draft.expenses, item)
        }),
    })
  }

  const [y, m] = month.split('-').map(Number)

  usePageAction({ label: 'New expense', icon: 'plus', onClick: () => setEditing(blank()) })

  return (
    <div className="screen expenses-page">
      <div className="card" style={{ display: 'grid', gap: 10 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          <button className="icon-btn" onClick={() => moveMonth(-1)} aria-label="Previous month" type="button">
            <Icon name="chevron-left" size={18} />
          </button>
          <div style={{ flex: 1, textAlign: 'center', fontWeight: 700 }}>
            {monthLabel(y, m - 1)}
          </div>
          <button className="icon-btn" onClick={() => moveMonth(1)} aria-label="Next month" type="button">
            <Icon name="chevron-right" size={18} />
          </button>
        </div>
        <div className="stats">
          <div className="stat">
            <b>{formatMoney(spent, currency, position)}</b>
            <span>Spent</span>
          </div>
          <div className="stat">
            <b>{formatMoney(received, currency, position)}</b>
            <span>Received</span>
          </div>
          <div className="stat">
            <b>{formatMoney(received - spent, currency, position)}</b>
            <span>Left</span>
          </div>
        </div>
        {budget > 0 ? (
          <div className={`progress ${spent > budget ? 'over' : ''}`}>
            <span style={{ width: `${Math.max(2, Math.min(100, (spent / budget) * 100))}%` }} />
          </div>
        ) : null}
        <p className="tiny">
          {budget > 0
            ? spent > budget
              ? `Over the monthly budget by ${formatMoney(spent - budget, currency, position)}.`
              : `${formatMoney(budget - spent, currency, position)} left of the monthly budget.`
            : 'Set a monthly budget in Settings to see a limit here.'}
        </p>
      </div>

      {byCategory.length ? (
        <section>
          <div className="section-head">
            <h2 className="section-title">Where the money went</h2>
          </div>
          <div className="list" style={{ marginTop: 8 }}>
            {byCategory.slice(0, 6).map(([name, total]) => (
              <div className="row static" key={name}>
                <span className="tile">
                  <Icon name="wallet" size={16} />
                </span>
                <div className="row-main">
                  <p className="row-title">{name}</p>
                  <p className="row-sub">
                    {spent ? `${Math.round((total / spent) * 100)}% of spending` : ''}
                  </p>
                </div>
                <span style={{ fontWeight: 700 }}>{formatMoney(total, currency, position)}</span>
              </div>
            ))}
          </div>
        </section>
      ) : null}

      <div className="chip-row">
        {['All', ...cats].map((name) => (
          <button
            key={name}
            className={`chip ${category === name ? 'on' : ''}`}
            onClick={() => {
              setCategory(name)
              setShown(20)
            }}
            type="button"
          >
            {name}
          </button>
        ))}
      </div>

      {list.length === 0 ? (
        <div className="card">
          <Empty
            icon="wallet"
            title="No money moves this month"
            hint="Add what you spent or received. Khata is for who owes you; this page is for your own spending."
            action={
              <button className="btn btn-accent btn-sm" onClick={() => setEditing(blank())}>
                <Icon name="plus" size={16} /> Add expense
              </button>
            }
          />
        </div>
      ) : (
        <div className="list">
          {list.slice(0, shown).map((item) => (
            <button className="row" key={item.id} onClick={() => setEditing(item)} type="button">
              <span className={`tile ${item.kind === 'in' ? 'lime' : ''}`}>
                <Icon name="wallet" size={17} />
              </span>
              <div className="row-main">
                <p className="row-title">{item.label}</p>
                <p className="row-sub">
                  <span>{item.category || 'Other'}</span>
                  <span>· {fullDate(item.date)}</span>
                  {item.note ? <span>· {item.note}</span> : null}
                  {item.receiptId ? <span>· receipt</span> : null}
                </p>
              </div>
              <span
                style={{
                  fontWeight: 700,
                  color: item.kind === 'in' ? 'var(--teal)' : undefined,
                }}
              >
                {item.kind === 'in' ? '+' : '−'}
                {formatMoney(item.amount, currency, position)}
              </span>
            </button>
          ))}
          {list.length > shown ? (
            <button className="btn btn-soft btn-sm" onClick={() => setShown((n) => n + 20)} type="button">
              Show 20 more ({list.length - shown} left)
            </button>
          ) : null}
        </div>
      )}

      <button className="fab" onClick={() => setEditing(blank())} aria-label="Add expense">
        <Icon name="plus" size={24} />
      </button>

      <ExpenseEditor
        key={editing?.id ?? 'none'}
        item={editing}
        categories={cats}
        onClose={() => setEditing(null)}
        onSave={save}
        onDelete={removeItem}
        onToast={toast}
      />
      <p className="tiny" style={{ textAlign: 'center' }}>
        {MONTHS[m - 1]} {y} · {monthItems.length} entries
      </p>
    </div>
  )
}

function ExpenseEditor({
  item,
  categories,
  onClose,
  onSave,
  onDelete,
  onToast,
}: {
  item: Expense | null
  categories: string[]
  onClose: () => void
  onSave: (item: Expense) => void
  onDelete: (id: string) => void
  onToast: (message: string) => void
}) {
  const [draft, setDraft] = useState<Expense | null>(item)
  const [photo, setPhoto] = useState<Blob | null>(null)
  const [photoUrl, setPhotoUrl] = useState('')
  const [busy, setBusy] = useState('')
  const photoInput = useRef<HTMLInputElement>(null)
  const receiptId = draft?.receiptId ?? ''

  useEffect(() => {
    if (!receiptId) return undefined
    let alive = true
    let url = ''
    void getFile(receiptId).then((file) => {
      if (!alive || !file) return
      url = URL.createObjectURL(file)
      setPhoto(file)
      setPhotoUrl(url)
    })
    return () => {
      alive = false
      if (url) URL.revokeObjectURL(url)
    }
  }, [receiptId])

  if (!item || !draft) return null
  const set = (patch: Partial<Expense>) => setDraft({ ...draft, ...patch })
  const existing = Boolean(item.label)

  const attachPhoto = async (file: File) => {
    if (file.size > 6 * 1024 * 1024) {
      onToast('Pick a photo under 6 MB')
      return
    }
    setBusy('photo')
    const id = newId()
    await putFile(id, file, file.name, file.type)
    set({ receiptId: id, receiptName: file.name, receiptMime: file.type })
    setBusy('')
    onToast('Receipt photo added')
  }

  const readAmount = async () => {
    if (!photo) return
    setBusy('ocr')
    const result = await ocrImage(photo)
    setBusy('')
    if (!result.text) {
      onToast(result.error ?? 'No text found in that photo')
      return
    }
    const found = result.text.match(/\d[\d,]*(?:\.\d{1,2})?/g) ?? []
    const values = found
      .map((value) => Number(value.replace(/,/g, '')))
      .filter((value) => Number.isFinite(value) && value > 0)
    if (!values.length) {
      onToast('No amount found in that photo')
      return
    }
    // A receipt usually shows the total as the largest number.
    set({ amount: Math.round(Math.max(...values)) })
    onToast('Amount read. Check it before you save.')
  }

  return (
    <Sheet
      open
      title={existing ? 'Edit expense' : 'Add expense'}
      onClose={onClose}
      footer={
        <>
          {existing ? (
            <button className="btn btn-danger btn-sm" onClick={() => onDelete(draft.id)} aria-label="Delete expense">
              <Icon name="trash" size={17} />
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => onSave(draft)}>
            {existing ? 'Save changes' : 'Add expense'}
          </button>
        </>
      }
    >
      <div className="field">
        <label htmlFor="expense-kind">Money</label>
        <select
          id="expense-kind"
          className="select"
          value={draft.kind}
          onChange={(event) => set({ kind: event.target.value as ExpenseKind })}
        >
          <option value="out">Spent</option>
          <option value="in">Received</option>
        </select>
      </div>
      <div className="field">
        <label htmlFor="expense-label">What for</label>
        <input
          id="expense-label"
          className="input"
          placeholder="e.g. Groceries, petrol, school fees"
          value={draft.label}
          onChange={(event) => set({ label: event.target.value })}
          autoFocus
        />
      </div>
      <div className="form-grid two">
        <div className="field">
          <label htmlFor="expense-amount">Amount</label>
          <input
            id="expense-amount"
            className="input"
            type="number"
            inputMode="decimal"
            min={0}
            placeholder="0"
            value={draft.amount || ''}
            onChange={(event) => set({ amount: Number(event.target.value) || 0 })}
          />
        </div>
        <div className="field">
          <label htmlFor="expense-date">Date</label>
          <input
            id="expense-date"
            type="date"
            className="input"
            value={draft.date}
            onChange={(event) => set({ date: event.target.value })}
          />
        </div>
      </div>
      <div className="field">
        <label htmlFor="expense-category">Category</label>
        <input
          id="expense-category"
          className="input"
          list="expense-cats"
          value={draft.category}
          onChange={(event) => set({ category: event.target.value })}
        />
        <datalist id="expense-cats">
          {categories.map((name) => (
            <option key={name} value={name} />
          ))}
        </datalist>
      </div>
      <div className="field">
        <span className="field-label">Receipt photo (optional)</span>
        {photoUrl ? (
          <img
            src={photoUrl}
            alt="Receipt"
            style={{ width: '100%', borderRadius: 12, maxHeight: 190, objectFit: 'cover' }}
          />
        ) : null}
        <div className="form-grid two">
          <button
            className="btn btn-soft btn-sm"
            onClick={() => photoInput.current?.click()}
            disabled={busy === 'photo'}
            type="button"
          >
            <Icon name="camera" size={16} /> {draft.receiptId ? 'Replace' : 'Add photo'}
          </button>
          <button
            className="btn btn-soft btn-sm"
            onClick={() => void readAmount()}
            disabled={!photo || busy === 'ocr'}
            type="button"
          >
            <Icon name="file" size={16} /> {busy === 'ocr' ? 'Reading…' : 'Read amount'}
          </button>
        </div>
        {draft.receiptId ? (
          <button
            className="btn btn-soft btn-sm btn-block"
            onClick={() => set({ receiptId: '', receiptName: '', receiptMime: '' })}
            type="button"
          >
            Remove the photo
          </button>
        ) : null}
        {!ocrReady() ? (
          <p className="tiny">Add VITE_OCR_KEY in .env to read the amount from a photo.</p>
        ) : null}
        <input
          ref={photoInput}
          type="file"
          accept="image/*"
          capture="environment"
          hidden
          onChange={(event) => {
            const file = event.target.files?.[0]
            if (file) void attachPhoto(file)
            event.target.value = ''
          }}
        />
      </div>

      <div className="field">
        <label htmlFor="expense-note">Note (optional)</label>
        <input
          id="expense-note"
          className="input"
          value={draft.note}
          onChange={(event) => set({ note: event.target.value })}
        />
      </div>
    </Sheet>
  )
}
