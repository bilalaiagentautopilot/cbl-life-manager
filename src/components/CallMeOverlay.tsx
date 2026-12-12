import { useEffect, useState } from 'react'
import { Icon } from './Icon'
import { callDue, listCalls, type ScheduledCall } from '../lib/calls'

/**
 * APK IncomingCallActivity: a scheduled "Call Me" shows a full-screen call
 * screen with the caller's name, a decline and an answer button.
 */
export function CallMeOverlay() {
  const [call, setCall] = useState<ScheduledCall | null>(null)
  const [answered, setAnswered] = useState(false)
  const [seconds, setSeconds] = useState(0)
  const [muted, setMuted] = useState(false)
  const [speaker, setSpeaker] = useState(false)

  useEffect(() => {
    if (!call) return
    setSeconds(0)
    const timer = window.setInterval(() => setSeconds((value) => value + 1), 1000)
    return () => window.clearInterval(timer)
  }, [call])

  useEffect(() => {
    const tick = () => {
      if (call) return
      const due = callDue(listCalls())
      if (due) {
        setCall(due)
        setAnswered(false)
        try {
          navigator.vibrate?.([400, 200, 400])
        } catch {
          // Ignore.
        }
      }
    }
    tick()
    // Check every second so the call rings at the minute the user picked.
    const timer = window.setInterval(tick, 1000)
    return () => window.clearInterval(timer)
  }, [call])

  if (!call) return null

  return (
    <div className="callme">
      <p className="hero-eyebrow">INCOMING CALL</p>
      <div className="callme-avatar">{(call.callerName[0] ?? 'C').toUpperCase()}</div>
      <p className="callme-name">{call.callerName}</p>
      <p className="callme-sub">{call.callerSubtitle || 'Mobile · Scheduled Reminder'}</p>
      <p className="callme-timer">
        {String(Math.floor(seconds / 60)).padStart(2, '0')}:{String(seconds % 60).padStart(2, '0')}
      </p>
      {answered ? (
        <>
          <div className="callme-actions">
            <button
              className={`callme-btn soft ${muted ? 'on' : ''}`}
              onClick={() => setMuted(!muted)}
              aria-label="Mute"
            >
              🎤 {muted ? 'Unmute' : 'Mute'}
            </button>
            <button
              className={`callme-btn soft ${speaker ? 'on' : ''}`}
              onClick={() => setSpeaker(!speaker)}
              aria-label="Speaker"
            >
              🔊 {speaker ? 'Speaker on' : 'Speaker'}
            </button>
          </div>
          <button
            className="callme-btn decline"
            onClick={() => {
              setCall(null)
              setAnswered(false)
            }}
          >
            <Icon name="call" size={26} />
            End Call
          </button>
        </>
      ) : (
        <div className="callme-actions">
          <button
            className="callme-btn decline"
            onClick={() => {
              setCall(null)
              setAnswered(false)
            }}
            aria-label="Decline"
          >
            <Icon name="call" size={26} />
            Decline
          </button>
          <button className="callme-btn answer" onClick={() => setAnswered(true)} aria-label="Answer">
            <Icon name="phone" size={26} />
            Answer
          </button>
        </div>
      )}
    </div>
  )
}
