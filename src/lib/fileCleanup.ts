import { deleteFile } from './db'
import { forgetImageUrl } from './images'

/** Longer than an Undo toast (6 s), so Undo can still cancel the cleanup. */
export const FILE_CLEANUP_MS = 8000

const pending = new Map<string, number>()

/**
 * Deletes files after the Undo window. Returns a cancel function to call when
 * the user taps Undo, so the restored item still finds its files.
 */
export function scheduleFileCleanup(ids: string[]): () => void {
  for (const id of ids) {
    const old = pending.get(id)
    if (old !== undefined) window.clearTimeout(old)
    const timer = window.setTimeout(() => {
      pending.delete(id)
      forgetImageUrl(id)
      void deleteFile(id)
    }, FILE_CLEANUP_MS)
    pending.set(id, timer)
  }
  return () => {
    for (const id of ids) {
      const timer = pending.get(id)
      if (timer !== undefined) {
        window.clearTimeout(timer)
        pending.delete(id)
      }
    }
  }
}
