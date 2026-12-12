import type { AppState, DocItem } from '../types'

/** Folders that have a PIN and are not opened in this session. */
export function lockedFolderIds(state: AppState, opened: Record<string, boolean>): Set<string> {
  const ids = new Set<string>()
  for (const folder of state.folders) {
    if (folder.pinHash && !opened[folder.id]) ids.add(folder.id)
  }
  return ids
}

/** True when a document sits in a locked, unopened folder. */
export function isLockedDoc(doc: DocItem, locked: Set<string>): boolean {
  return locked.has(doc.folderId)
}

/** Documents the user may see: everything except files in locked folders. */
export function visibleDocs(state: AppState, opened: Record<string, boolean>): DocItem[] {
  const locked = lockedFolderIds(state, opened)
  return state.docs.filter((doc) => !isLockedDoc(doc, locked))
}
