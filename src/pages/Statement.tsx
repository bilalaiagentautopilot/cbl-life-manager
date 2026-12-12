import { useMemo, useState } from 'react'
import { Icon } from '../components/Icon'
import { Empty } from '../components/ui'
import { useStore } from '../lib/store'
import { addMonths, monthLabel, relDay } from '../lib/dates'
import { formatMoney } from '../lib/util'
import type { KhataEntry } from '../types'

const KIND_LABEL: Record<string, string> = {
  gave: 'You gave',
  took: 'You took',
  got: 'You got',
  paid: 'You paid',
}

function money(entry: KhataEntry): number {
  return entry.kind === 'took' || entry.kind === 'got' ? entry.amount : -entry.amount
}

export default function Statement() {
  const { state, toast } = useStore()
  const [cursor, setCursor] = useState(() => new Date().toISOString().slice(0, 7))
  const [year, month] = cursor.split('-').map(Number)
  const currency = state.settings.currency
  const position = state.settings.currencyPosition

  const entries = useMemo(
    () =>
      state.khata
        .filter((entry) => entry.date.startsWith(cursor))
        .slice()
        .sort((a, b) => a.date.localeCompare(b.date) || a.createdAt - b.createdAt),
    [state.khata, cursor],
  )

  const moneyIn = entries
    .filter((entry) => entry.kind === 'took' || entry.kind === 'got')
    .reduce((sum, entry) => sum + entry.amount, 0)
  const moneyOut = entries
    .filter((entry) => entry.kind === 'gave' || entry.kind === 'paid')
    .reduce((sum, entry) => sum + entry.amount, 0)
  const net = moneyIn - moneyOut

  const exportCsv = () => {
    const header = ['Date', 'Person', 'Type', 'Amount', 'Currency', 'Due', 'Note']
    const rows = entries.map((entry) => [
      entry.date,
      entry.person,
      KIND_LABEL[entry.kind] ?? entry.kind,
      String(entry.amount),
      currency,
      entry.due,
      entry.note,
    ])
    const csv = [header, ...rows]
      .map((row) => row.map((cell) => `"${String(cell).replace(/"/g, '""')}"`).join(','))
      .join('\r\n')
    const blob = new Blob([`\ufeff${csv}`], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `cbl-khata-${cursor}.csv`
    link.click()
    URL.revokeObjectURL(url)
    toast('Statement ready — pick where to send it')
  }

  return (
    <div className="screen">
      <div className="print-only">
        <p className="print-title">Khata statement — {monthLabel(year, month - 1)}</p>
        <p className="print-meta">
          CBL Life Manager · {entries.length} entries · money in {formatMoney(moneyIn, currency, position)} · money out {formatMoney(moneyOut, currency, position)}
        </p>
      </div>

      <div className="card no-print" style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
        <button
          className="icon-btn"
          onClick={() => setCursor(addMonths(`${cursor}-01`, -1).slice(0, 7))}
          aria-label="Previous month"
        >
          <Icon name="chevron-left" size={18} />
        </button>
        <div style={{ flex: 1, textAlign: 'center' }}>
          <b style={{ fontSize: 13 }}>{monthLabel(year, month - 1)}</b>
          <p className="tiny">
            {entries.length} {entries.length === 1 ? 'entry' : 'entries'}
          </p>
        </div>
        <button
          className="icon-btn"
          onClick={() => setCursor(addMonths(`${cursor}-01`, 1).slice(0, 7))}
          aria-label="Next month"
        >
          <Icon name="chevron-right" size={18} />
        </button>
      </div>

      <div className="stats">
        <div className="stat">
          <b style={{ color: 'var(--ok)' }}>{formatMoney(moneyIn, currency, position)}</b>
          <span>Money in</span>
        </div>
        <div className="stat">
          <b style={{ color: 'var(--danger)' }}>{formatMoney(moneyOut, currency, position)}</b>
          <span>Money out</span>
        </div>
      </div>

      <div className="card">
        <p className="section-title">
          {net > 0 ? `Net in ${formatMoney(net, currency, position)}` : net < 0 ? `Net out ${formatMoney(-net, currency, position)}` : 'Even this month'}
        </p>
      </div>

      {entries.length === 0 ? (
        <div className="card">
          <Empty icon="wallet" title="No entries in this month." hint="Add a khata entry and it lands in the statement." />
        </div>
      ) : (
                <>
        <div className="list statement-mobile">
          {entries.map((entry) => (
            <div className="row" key={entry.id}>
              <span className={`tile ${money(entry) >= 0 ? 'lime' : 'red'}`}>
                <Icon name={money(entry) >= 0 ? 'download' : 'upload'} size={17} />
              </span>
              <div className="row-main">
                <p className="row-title">{entry.person}</p>
                <p className="row-sub">
                  {KIND_LABEL[entry.kind]} · {relDay(entry.date)}
                  {entry.due ? ` · due ${relDay(entry.due)}` : ''}
                  {entry.note ? ` · ${entry.note}` : ''}
                </p>
              </div>
              <b style={{ fontSize: 13, color: money(entry) >= 0 ? 'var(--ok)' : 'var(--danger)' }}>
                {formatMoney(entry.amount, currency, position)}
              </b>
            </div>
          ))}
        </div>

        <div className="card desktop-table-card" style={{ padding: 0, overflow: 'hidden' }}>
          <div style={{ overflowX: 'auto' }}>
          <table className="data-table">
            <thead>
              <tr>
                <th>Date</th>
                <th>Person</th>
                <th>Type</th>
                <th>Due</th>
                <th>Note</th>
                <th className="num">Amount</th>
              </tr>
            </thead>
            <tbody>
              {entries.map((entry) => (
                <tr key={entry.id}>
                  <td style={{ whiteSpace: 'nowrap' }}>{relDay(entry.date)}</td>
                  <td style={{ fontWeight: 600 }}>{entry.person}</td>
                  <td>
                    <span className={`tile ${money(entry) >= 0 ? 'lime' : 'red'}`} style={{ marginRight: 8, verticalAlign: 'middle' }}>
                      <Icon name={money(entry) >= 0 ? 'download' : 'upload'} size={15} />
                    </span>
                    {KIND_LABEL[entry.kind]}
                  </td>
                  <td style={{ whiteSpace: 'nowrap' }}>{entry.due ? relDay(entry.due) : '—'}</td>
                  <td className="cell-note">{entry.note || '—'}</td>
                  <td
                    className="num"
                    style={{ fontWeight: 700, color: money(entry) >= 0 ? 'var(--ok)' : 'var(--danger)' }}
                  >
                    {formatMoney(entry.amount, currency, position)}
                  </td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr>
                <td colSpan={5} style={{ textAlign: 'right', fontWeight: 700 }}>
                  Net {net >= 0 ? 'in' : 'out'}
                </td>
                <td
                  className="num"
                  style={{ fontWeight: 800, color: net >= 0 ? 'var(--ok)' : 'var(--danger)' }}
                >
                  {formatMoney(Math.abs(net), currency, position)}
                </td>
              </tr>
            </tfoot>
          </table>
          </div>
        </div>
        </>
      )}

      <div className="form-grid two no-print">
        <button className="btn btn-soft" onClick={() => window.print()}>
          <Icon name="download" size={17} /> Save as PDF
        </button>
        <button className="btn btn-accent" onClick={exportCsv} disabled={!entries.length}>
          <Icon name="share" size={17} /> Share CSV
        </button>
      </div>
      <p className="tiny no-print">
        Save as PDF opens the print window — pick “Save as PDF” there. The CSV opens in Excel, Numbers
        or Google Sheets.
      </p>
    </div>
  )
}
