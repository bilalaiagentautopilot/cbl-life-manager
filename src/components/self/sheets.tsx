import { useEffect, useRef, useState } from 'react'
import { Icon } from '../Icon'
import { Sheet } from '../ui'
import { useStore } from '../../lib/store'
import { visibleDocs } from '../../lib/folderLock'
import { deleteFile, getFile, putFile } from '../../lib/db'
import { formatBytes, newId } from '../../lib/util'
import { ocrImage, ocrReady } from '../../lib/files'

// The QR library is loaded only when the QR sheet needs it, so the first screen stays small.
async function qrDataUrl(value: string): Promise<string> {
  const { default: QRCode } = await import('qrcode')
  return QRCode.toDataURL(value, { width: 240, margin: 1 })
}

export function VoiceMemoSheet({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { state, openedFolders, update, toast } = useStore()
  const recorder = useRef<MediaRecorder | null>(null)
  const chunks = useRef<Blob[]>([])
  const [recording, setRecording] = useState(false)
  const audioDocs = visibleDocs(state, openedFolders).filter((doc) => doc.mime.startsWith('audio/'))

  useEffect(() => {
    if (!open && recording) {
      recorder.current?.stop()
      setRecording(false)
    }
  }, [open, recording])

  const start = async () => {
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      const media = new MediaRecorder(stream)
      chunks.current = []
      media.ondataavailable = (event) => {
        if (event.data.size) chunks.current.push(event.data)
      }
      media.onstop = async () => {
        stream.getTracks().forEach((track) => track.stop())
        const blob = new Blob(chunks.current, { type: media.mimeType || 'audio/webm' })
        if (!blob.size) return
        const fileId = newId()
        const name = `Voice memo ${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`
        await putFile(fileId, blob, name, blob.type)
        update((draft) => {
          draft.docs = [
            {
              id: newId(),
              name,
              mime: blob.type,
              size: blob.size,
              folderId: '',
              fileId,
              starred: false,
              createdAt: Date.now(),
              updatedAt: Date.now(),
            },
            ...draft.docs,
          ]
        })
        toast('Voice memo saved')
      }
      media.start()
      recorder.current = media
      setRecording(true)
      window.setTimeout(() => {
        if (media.state === 'recording') {
          media.stop()
          setRecording(false)
          toast('Voice memo stopped on its own after 2 minutes')
        }
      }, 120000)
    } catch {
      toast('Microphone permission is needed for voice memos')
    }
  }

  return (
    <Sheet
      open={open}
      title="Voice Memo"
      onClose={onClose}
      footer={
        <button className={`btn btn-block ${recording ? 'btn-danger' : 'btn-primary'}`} onClick={() => (recording ? recorder.current?.stop() : void start())}>
          <Icon name="attachment" size={17} /> {recording ? 'Stop recording' : 'Start recording'}
        </button>
      }
    >
      <p className="tiny">Recorded memos stay on this phone and also appear in Documents.</p>
      {audioDocs.length === 0 ? (
        <p className="tiny">No voice memos yet.</p>
      ) : (
        <div className="list">
          {audioDocs.map((doc) => (
            <AudioRow
              key={doc.id}
              name={doc.name}
              size={doc.size}
              fileId={doc.fileId}
              onDelete={async () => {
                await deleteFile(doc.fileId)
                update((draft) => {
                  draft.docs = draft.docs.filter((item) => item.id !== doc.id)
                })
                toast('Voice memo deleted')
              }}
            />
          ))}
        </div>
      )}
    </Sheet>
  )
}

function AudioRow({
  name,
  size,
  fileId,
  onDelete,
}: {
  name: string
  size: number
  fileId: string
  onDelete: () => Promise<void>
}) {
  const [url, setUrl] = useState('')
  useEffect(() => {
    let objectUrl = ''
    let alive = true
    void getFile(fileId).then((blob) => {
      if (!blob || !alive) return
      objectUrl = URL.createObjectURL(blob)
      setUrl(objectUrl)
    })
    return () => {
      alive = false
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [fileId])
  return (
    <div className="row" style={{ display: 'grid', gap: 8 }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
        <span className="tile lime">
          <Icon name="attachment" size={16} />
        </span>
        <div className="row-main">
          <p className="row-title">{name}</p>
          <p className="row-sub">{formatBytes(size)}</p>
        </div>
        <button className="icon-btn" style={{ width: 30, height: 30, color: 'var(--danger)' }} onClick={() => void onDelete()} aria-label="Delete memo">
          <Icon name="close" size={14} />
        </button>
      </div>
      {url ? <audio controls src={url} style={{ width: '100%' }} /> : null}
    </div>
  )
}

export function QrSheet({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { toast } = useStore()
  const [text, setText] = useState('https://cbl.app')
  const [image, setImage] = useState('')

  const generate = async () => {
    const value = text.trim()
    if (!value) {
      toast('Please enter a URL or text')
      return
    }
    try {
      setImage(await qrDataUrl(value))
    } catch {
      toast('Unable to generate QR Code')
    }
  }

  return (
    <Sheet
      open={open}
      title="QR Code Center"
      onClose={onClose}
      footer={
        <button className="btn btn-primary btn-block" onClick={() => void generate()}>
          <Icon name="qr" size={17} /> Generate
        </button>
      }
    >
      <div className="form-grid two">
        <button
          className="btn btn-soft btn-sm"
          onClick={() => {
            setText('https://cbl.app/download')
            void qrDataUrl('https://cbl.app/download')
              .then(setImage)
              .catch(() => toast('Unable to generate QR Code'))
          }}
          type="button"
        >
          Default App QR
        </button>
        <button className="btn btn-soft btn-sm" onClick={() => setText('')} type="button">
          Custom Link QR
        </button>
      </div>
      <div className="field">
        <label htmlFor="qr-input">Paste website, portfolio, or profile link...</label>
        <input
          id="qr-input"
          className="input"
          value={text}
          onChange={(event) => setText(event.target.value)}
          placeholder="https://your-link.com"
        />
        {text === 'https://cbl.app/download' ? (
          <p className="tiny">Tap link above to test in browser, or scan with any mobile camera.</p>
        ) : null}
      </div>
      {image ? (
        <div style={{ display: 'grid', justifyItems: 'center', gap: 10 }}>
          <b style={{ fontSize: 13 }}>Generated QR Code</b>
          <img src={image} alt="QR code" style={{ width: 220, height: 220, background: '#fff', borderRadius: 12, padding: 8 }} />
          <p className="tiny">{text}</p>
          <p className="tiny">Anyone can scan this code with their phone camera to open the link</p>
          <div className="form-grid two" style={{ width: '100%' }}>
            <button
              className="btn btn-soft btn-sm"
              onClick={async () => {
                try {
                  await navigator.clipboard.writeText(text)
                  toast('Link copied')
                } catch {
                  toast('Could not copy the link')
                }
              }}
            >
              Copy Link
            </button>
            <button
              className="btn btn-soft btn-sm"
              onClick={async () => {
                if (navigator.share) {
                  try {
                    await navigator.share({ title: 'QR Code', text, url: text })
                    return
                  } catch {
                    // Fall through to saving the image.
                  }
                }
                const link = document.createElement('a')
                link.href = image
                link.download = 'cbl-qr.png'
                link.click()
              }}
            >
              Share QR
            </button>
          </div>
        </div>
      ) : (
        <p className="tiny">Type a link or text, then tap Generate QR.</p>
      )}
    </Sheet>
  )
}

export function OcrSheet({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { toast } = useStore()
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const ready = ocrReady()

  const scan = async (file: File) => {
    if (!ready) {
      toast('Add VITE_OCR_KEY to .env to enable text scanning')
      return
    }
    setBusy(true)
    const outcome = await ocrImage(file)
    setBusy(false)
    if (!outcome.text) {
      toast(outcome.error || 'No text found in that image')
      return
    }
    setText(outcome.text)
  }

  return (
    <Sheet
      open={open}
      title="Scan text (OCR)"
      onClose={onClose}
      footer={
        <button
          className="btn btn-soft btn-block"
          disabled={!text}
          onClick={async () => {
            try {
              await navigator.clipboard.writeText(text)
              toast('Text copied')
            } catch {
              toast('Could not copy the text')
            }
          }}
        >
          Copy text
        </button>
      }
    >
      <p className="tiny">Pick a photo of a paper and the text comes back here, ready to copy.</p>
      {!ready ? <p className="tiny">Add VITE_OCR_KEY to .env to enable this tool.</p> : null}
      <label className="btn btn-accent btn-block btn-sm">
        <Icon name="camera" size={16} /> {busy ? 'Scanning…' : 'Choose a photo'}
        <input
          type="file"
          accept="image/*"
          hidden
          onChange={(event) => {
            const file = event.target.files?.[0]
            if (file) void scan(file)
          }}
        />
      </label>
      {text ? (
        <textarea className="textarea" style={{ minHeight: 170 }} value={text} onChange={(event) => setText(event.target.value)} />
      ) : null}
    </Sheet>
  )
}

