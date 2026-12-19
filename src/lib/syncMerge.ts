/**
 * Cloud sync deletion records ("tombstones").
 *
 * A tombstone says "item X was deleted at time T". Without it, a merge sees the
 * copy on the other phone and brings a deleted item back. Deletion wins over any
 * copy that was last changed before T; a later edit (or an Undo) wins over it.
 */
export type Tombstones = Record<string, number>

interface Item {
  id: string
  updatedAt?: number
}

/** Keeps the newest delete time per id from both sides. */
export function mergeTombstones(local: Tombstones = {}, remote: Tombstones = {}): Tombstones {
  const out: Tombstones = {}
  for (const [id, at] of Object.entries(remote)) {
    if (typeof at === 'number' && Number.isFinite(at)) out[id] = at
  }
  for (const [id, at] of Object.entries(local)) {
    if (typeof at !== 'number' || !Number.isFinite(at)) continue
    if ((out[id] ?? 0) < at) out[id] = at
  }
  return out
}

/** Drops items that were deleted after their last change. */
export function aliveItems<T extends Item>(items: T[], tombstones: Tombstones = {}): T[] {
  return items.filter((item) => {
    const deletedAt = tombstones[item.id]
    if (!deletedAt) return true
    return (item.updatedAt ?? 0) > deletedAt
  })
}

/**
 * Removes tombstones for items that are alive again (edited after the delete),
 * and forgets delete records older than `maxAgeDays` so the map stays small.
 */
export function tidyTombstones(
  tombstones: Tombstones,
  aliveIds: Iterable<string>,
  now: number,
  maxAgeDays = 365,
): Tombstones {
  const alive = new Set(aliveIds)
  const oldest = now - maxAgeDays * 86400000
  const out: Tombstones = {}
  for (const [id, at] of Object.entries(tombstones)) {
    if (alive.has(id)) continue
    if (at < oldest) continue
    out[id] = at
  }
  return out
}

/** Every id the items still carry (alive or deleted), used to clear revived tombstones. */
export function tombstoneIdsFromItems(
  items: Item[],
  tombstones: Tombstones,
): string[] {
  return items.filter((item) => (item.updatedAt ?? 0) > (tombstones[item.id] ?? 0)).map((i) => i.id)
}
