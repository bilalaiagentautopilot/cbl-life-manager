import type { AppState, TrashItem, TrashKind } from '../types'
import { newId, upsert } from './util'

/** How long a deleted item stays in the bin. */
export const TRASH_DAYS = 30

export const TRASH_LABEL: Record<TrashKind, string> = {
  task: 'Task',
  note: 'Note',
  khata: 'Khata entry',
  expense: 'Expense',
  doc: 'Document',
}

/** Copies a deleted item into the bin. The caller removes the item itself. */
export function pushTrash(
  draft: AppState,
  kind: TrashKind,
  label: string,
  data: unknown,
  fileId?: string,
): void {
  const item: TrashItem = {
    id: newId(),
    kind,
    label: label.trim() || TRASH_LABEL[kind],
    data,
    deletedAt: Date.now(),
  }
  if (fileId) item.fileId = fileId
  draft.trash = [item, ...draft.trash]
}

/** Drops anything older than 30 days. Called on load. */
export function purgeTrash(list: TrashItem[]): TrashItem[] {
  const limit = Date.now() - TRASH_DAYS * 86400000
  return list.filter((item) => item.deletedAt > limit)
}

export function trashDaysLeft(item: TrashItem): number {
  const gone = item.deletedAt + TRASH_DAYS * 86400000
  return Math.max(0, Math.ceil((gone - Date.now()) / 86400000))
}

/** Puts the item back where it came from. The bin row is removed by the caller. */
export function restoreItem(draft: AppState, item: TrashItem): void {
  if (item.kind === 'task') {
    draft.tasks = upsert(draft.tasks, item.data as AppState['tasks'][number])
  } else if (item.kind === 'note') {
    draft.notes = upsert(draft.notes, item.data as AppState['notes'][number])
  } else if (item.kind === 'khata') {
    draft.khata = upsert(draft.khata, item.data as AppState['khata'][number])
  } else if (item.kind === 'expense') {
    draft.expenses = upsert(draft.expenses, item.data as AppState['expenses'][number])
  } else if (item.kind === 'doc') {
    draft.docs = upsert(draft.docs, item.data as AppState['docs'][number])
  }
}
