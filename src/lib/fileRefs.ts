import type { AppState } from '../types'

export interface FileRef {
  fileId: string
  name: string
  mime: string
}

/** Every stored file the current data points to, with a name and type for restore. */
export function stateFileRefs(state: AppState): FileRef[] {
  const refs: FileRef[] = []
  const add = (fileId: string | undefined, name: string, mime: string) => {
    if (fileId) refs.push({ fileId, name: name || 'file', mime: mime || 'application/octet-stream' })
  }
  for (const doc of state.docs) add(doc.fileId, doc.name, doc.mime)
  for (const event of state.events) {
    for (const item of event.attachments ?? []) add(item.fileId, item.name, item.mime)
  }
  for (const expense of state.expenses ?? []) {
    add(expense.receiptId, expense.receiptName ?? 'receipt.jpg', expense.receiptMime ?? 'image/jpeg')
  }
  for (const item of state.trash ?? []) add(item.fileId, item.label || 'file', 'application/octet-stream')
  for (const person of state.people ?? []) {
    add(person.photoId, `${person.name || 'person'}-photo.jpg`, person.photoMime ?? 'image/jpeg')
    for (const meet of person.meets ?? []) {
      for (const image of meet.images ?? []) add(image.fileId, image.name, image.mime)
    }
  }
  return refs
}
