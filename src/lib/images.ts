import { getFile } from './db'

/** Longest side of a stored photo. Keeps phone photos small and backups light. */
export const IMAGE_MAX_EDGE = 1600
const JPEG_QUALITY = 0.82
/** A small file that already fits is kept as it is. */
const SMALL_FILE = 500 * 1024

async function loadBitmap(file: File): Promise<{ source: CanvasImageSource; width: number; height: number }> {
  if (typeof createImageBitmap === 'function') {
    const bitmap = await createImageBitmap(file)
    return { source: bitmap, width: bitmap.width, height: bitmap.height }
  }
  const url = URL.createObjectURL(file)
  try {
    const image = await new Promise<HTMLImageElement>((resolve, reject) => {
      const element = new Image()
      element.onload = () => resolve(element)
      element.onerror = () => reject(new Error('Image could not be read'))
      element.src = url
    })
    return { source: image, width: image.naturalWidth, height: image.naturalHeight }
  } finally {
    URL.revokeObjectURL(url)
  }
}

/**
 * Resizes a picked photo to at most `maxEdge` on its longest side and saves it
 * as JPEG. Returns the original file when the browser cannot decode it.
 */
export async function compressImage(
  file: File,
  maxEdge = IMAGE_MAX_EDGE,
  quality = JPEG_QUALITY,
): Promise<File> {
  if (!file.type.startsWith('image/')) return file
  if (file.type === 'image/gif' || file.type === 'image/svg+xml') return file
  try {
    const loaded = await loadBitmap(file)
    const longest = Math.max(loaded.width, loaded.height)
    if (!longest) return file
    const scale = Math.min(1, maxEdge / longest)
    if (scale === 1 && file.size <= SMALL_FILE) return file
    const width = Math.max(1, Math.round(loaded.width * scale))
    const height = Math.max(1, Math.round(loaded.height * scale))
    const canvas = document.createElement('canvas')
    canvas.width = width
    canvas.height = height
    const context = canvas.getContext('2d')
    if (!context) return file
    context.drawImage(loaded.source, 0, 0, width, height)
    if ('close' in loaded.source && typeof (loaded.source as ImageBitmap).close === 'function') {
      ;(loaded.source as ImageBitmap).close()
    }
    const blob = await new Promise<Blob | null>((resolve) =>
      canvas.toBlob(resolve, 'image/jpeg', quality),
    )
    if (!blob) return file
    if (scale === 1 && blob.size >= file.size) return file
    const name = `${(file.name || 'photo').replace(/\.[^.]+$/, '')}.jpg`
    return new File([blob], name, { type: 'image/jpeg', lastModified: Date.now() })
  } catch {
    return file
  }
}

const urlCache = new Map<string, Promise<string | null>>()

/**
 * One object URL per stored file, shared by every card and thumbnail on screen.
 * Many images no longer read IndexedDB again for each render.
 */
export function imageUrl(fileId: string): Promise<string | null> {
  const hit = urlCache.get(fileId)
  if (hit) return hit
  const pending = getFile(fileId)
    .then((blob) => (blob ? URL.createObjectURL(blob) : null))
    .catch(() => null)
  urlCache.set(fileId, pending)
  return pending
}

/** Frees the cached URL when the file itself is removed. */
export function forgetImageUrl(fileId: string): void {
  const pending = urlCache.get(fileId)
  if (!pending) return
  urlCache.delete(fileId)
  void pending.then((url) => {
    if (url) URL.revokeObjectURL(url)
  })
}
