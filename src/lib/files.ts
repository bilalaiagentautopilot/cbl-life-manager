import { getFile } from './db'

/** Downloads one blob as a file. */
export function downloadBlob(blob: Blob, name: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  document.body.appendChild(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 4000)
}

const crcTable = (() => {
  const table = new Uint32Array(256)
  for (let n = 0; n < 256; n++) {
    let c = n
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1
    table[n] = c >>> 0
  }
  return table
})()

function crc32(data: Uint8Array): number {
  let crc = 0xffffffff
  for (let i = 0; i < data.length; i++) crc = crcTable[(crc ^ data[i]) & 0xff] ^ (crc >>> 8)
  return (crc ^ 0xffffffff) >>> 0
}

function utf8(value: string): Uint8Array {
  return new TextEncoder().encode(value)
}

export interface ZipEntry {
  name: string
  data: Uint8Array
}

/** Builds a simple ZIP file (no compression). Good for a folder of papers. */
export function buildZip(entries: ZipEntry[]): Blob {
  const chunks: Uint8Array[] = []
  const central: Uint8Array[] = []
  let offset = 0
  const view = new DataView(new ArrayBuffer(4))
  const u16 = (value: number) => {
    view.setUint16(0, value, true)
    return new Uint8Array(view.buffer.slice(0))
  }
  const u32 = (value: number) => {
    view.setUint32(0, value, true)
    return new Uint8Array(view.buffer.slice(0))
  }
  for (const entry of entries) {
    const name = utf8(entry.name)
    const crc = crc32(entry.data)
    const local = [
      u32(0x04034b50), u16(20), u16(0x800), u16(0), u16(0), u16(0),
      u32(crc), u32(entry.data.length), u32(entry.data.length),
      u16(name.length), u16(0), name, entry.data,
    ]
    const localBytes = concat(local)
    chunks.push(localBytes)
    central.push(concat([
      u32(0x02014b50), u16(20), u16(20), u16(0x800), u16(0), u16(0), u16(0),
      u32(crc), u32(entry.data.length), u32(entry.data.length),
      u16(name.length), u16(0), u16(0), u16(0), u16(0), u32(0), u32(offset), name,
    ]))
    offset += localBytes.length
  }
  const centralBytes = concat(central)
  const end = concat([
    u32(0x06054b50), u16(0), u16(0), u16(entries.length), u16(entries.length),
    u32(centralBytes.length), u32(offset), u16(0),
  ])
  return new Blob([concat([...chunks, centralBytes, end]) as BlobPart], { type: 'application/zip' })
}

function concat(parts: Uint8Array[]): Uint8Array {
  const total = parts.reduce((sum, part) => sum + part.length, 0)
  const out = new Uint8Array(total)
  let at = 0
  for (const part of parts) {
    out.set(part, at)
    at += part.length
  }
  return out
}

/** Downloads a folder's files as one ZIP. Missing files are skipped. */
export async function downloadFolderZip(
  items: { name: string; fileId: string }[],
  folderName: string,
): Promise<number> {
  const entries: ZipEntry[] = []
  for (const item of items) {
    const blob = await getFile(item.fileId)
    if (!blob) continue
    entries.push({ name: item.name || 'file', data: new Uint8Array(await blob.arrayBuffer()) })
  }
  if (!entries.length) return 0
  downloadBlob(buildZip(entries), `${folderName || 'folder'}.zip`)
  return entries.length
}

export interface OcrOutcome {
  text: string
  error?: string
}

/** Reads text from a photo. Works only when VITE_OCR_KEY is set in .env. */
export async function ocrImage(blob: Blob): Promise<OcrOutcome> {
  const key = (import.meta.env.VITE_OCR_KEY as string | undefined) ?? ''
  if (!key) return { text: '', error: 'Add VITE_OCR_KEY in .env to read photos.' }
  try {
    const body = new FormData()
    body.append('file', blob, 'photo.jpg')
    body.append('language', 'eng')
    const response = await fetch('https://api.ocr.space/parse/image', {
      method: 'POST',
      headers: { apikey: key },
      body,
    })
    const result = (await response.json()) as {
      ParsedResults?: { ParsedText?: string }[]
      ErrorMessage?: string
    }
    const text = result.ParsedResults?.map((row) => row.ParsedText ?? '').join('\n').trim()
    if (!text) return { text: '', error: result.ErrorMessage || 'No text found in that photo.' }
    return { text }
  } catch {
    return { text: '', error: 'Text could not be read. Check the connection.' }
  }
}

export function ocrReady(): boolean {
  return Boolean(((import.meta.env.VITE_OCR_KEY as string | undefined) ?? '').trim())
}
