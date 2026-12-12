import type { AppState } from '../types'
import { buildBackup, importBackupText } from './backup'

const DRIVE = 'https://www.googleapis.com/drive/v3'
const UPLOAD = 'https://www.googleapis.com/upload/drive/v3'
const BACKUP_NAME = 'cbl-life-backup.json'

export interface DriveResult {
  state: AppState
  fileCount: number
}

async function findBackupFile(token: string): Promise<{ id: string; modifiedTime: string } | null> {
  const params = new URLSearchParams({
    spaces: 'appDataFolder',
    q: `name = '${BACKUP_NAME}' and trashed = false`,
    fields: 'files(id,name,modifiedTime,size)',
    pageSize: '1',
  })
  const response = await fetch(`${DRIVE}/files?${params}`, {
    headers: { Authorization: `Bearer ${token}` },
  })
  if (!response.ok) throw new Error(await readError(response))
  const data = (await response.json()) as { files?: { id: string; modifiedTime: string }[] }
  return data.files?.[0] ?? null
}

async function readError(response: Response): Promise<string> {
  try {
    const body = (await response.json()) as { error?: { message?: string } }
    return body.error?.message ?? `Google Drive returned ${response.status}`
  } catch {
    return `Google Drive returned ${response.status}`
  }
}

export async function saveToDrive(token: string, state: AppState): Promise<string> {
  const backup = await buildBackup(state, true)
  const content = JSON.stringify(backup)
  const existing = await findBackupFile(token)

  if (existing) {
    const response = await fetch(`${UPLOAD}/files/${existing.id}?uploadType=media`, {
      method: 'PATCH',
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
      body: content,
    })
    if (!response.ok) throw new Error(await readError(response))
    return existing.modifiedTime
  }

  const boundary = `cbl-${Date.now()}`
  const metadata = JSON.stringify({ name: BACKUP_NAME, parents: ['appDataFolder'] })
  const body = `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${metadata}\r\n--${boundary}\r\nContent-Type: application/json\r\n\r\n${content}\r\n--${boundary}--`
  const response = await fetch(`${UPLOAD}/files?uploadType=multipart`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': `multipart/related; boundary=${boundary}`,
    },
    body,
  })
  if (!response.ok) throw new Error(await readError(response))
  return new Date().toISOString()
}

export async function restoreFromDrive(token: string): Promise<DriveResult> {
  const file = await findBackupFile(token)
  if (!file) throw new Error('No CBL backup was found in this Google account.')
  const response = await fetch(`${DRIVE}/files/${file.id}?alt=media`, {
    headers: { Authorization: `Bearer ${token}` },
  })
  if (!response.ok) throw new Error(await readError(response))
  const text = await response.text()
  const result = await importBackupText(text)
  return { state: result.state, fileCount: result.fileCount }
}
