export function newId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `id-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`
}

export function upsert<T extends { id: string }>(list: T[], item: T): T[] {
  const index = list.findIndex((entry) => entry.id === item.id)
  if (index < 0) return [item, ...list]
  const next = list.slice()
  next[index] = item
  return next
}

export function remove<T extends { id: string }>(list: T[], id: string): T[] {
  return list.filter((entry) => entry.id !== id)
}

export function sortByDateThenTime<T extends { date: string; time?: string }>(list: T[]): T[] {
  return list.slice().sort((a, b) => {
    if (a.date !== b.date) return a.date.localeCompare(b.date)
    return (a.time || '99:99').localeCompare(b.time || '99:99')
  })
}

export function formatMoney(amount: number, currency: string, position: 'suffix' | 'prefix'): string {
  const value = Math.abs(Math.round(amount)).toLocaleString('en-US')
  const sign = amount < 0 ? '-' : ''
  return position === 'prefix' ? `${sign}${currency} ${value}` : `${sign}${value} ${currency}`
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / 1024 / 1024).toFixed(1)} MB`
  return `${(bytes / 1024 / 1024 / 1024).toFixed(2)} GB`
}

export function clamp(value: number, min: number, max: number): number {
  return Math.max(min, Math.min(max, value))
}

export function searchMatch(haystack: string, query: string): boolean {
  return haystack.toLowerCase().includes(query.trim().toLowerCase())
}
