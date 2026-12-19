import { Link } from 'react-router-dom'
import { Icon } from '../components/Icon'

/** Plain-language privacy page for public users. */
export default function Privacy() {
  return (
    <div className="screen">
      <section className="card" style={{ display: 'grid', gap: 8 }}>
        <h2 className="accenthead">Your data stays on this device</h2>
        <p className="tiny" style={{ color: 'var(--ink-2)' }}>
          Tasks, notes, documents, photos and Last Meet details are saved in this browser on this
          phone or computer. They are not sent to us. There is no account and no tracking.
        </p>
      </section>

      <section className="card" style={{ display: 'grid', gap: 8 }}>
        <h2 className="accenthead">When data leaves the device</h2>
        <p className="tiny" style={{ color: 'var(--ink-2)' }}>
          Only when you choose it:
        </p>
        <ul style={{ margin: 0, paddingLeft: 18, display: 'grid', gap: 6, fontSize: 13 }}>
          <li>You export a backup file and save or share it yourself.</li>
          <li>
            You sign in with Google and use cloud sync. Your lists are stored in your own Google
            account (Firebase Firestore).
          </li>
          <li>
            You use Save to Drive. The backup goes into your own private Google Drive app folder.
          </li>
          <li>
            You turn on device notifications. Reminders are made on this device while the app is
            open. No reminder data is sent to a server.
          </li>
        </ul>
      </section>

      <section className="card" style={{ display: 'grid', gap: 8 }}>
        <h2 className="accenthead">Lock and encryption</h2>
        <p className="tiny" style={{ color: 'var(--ink-2)' }}>
          The Vault PIN and fingerprint lock hide the app screen. They do not encrypt the data
          stored on the device, so anyone with the unlocked phone or browser tools can read it. A
          backup file can be encrypted with its own password. Use a phone screen lock too.
        </p>
      </section>

      <section className="card" style={{ display: 'grid', gap: 8 }}>
        <h2 className="accenthead">Delete your data</h2>
        <p className="tiny" style={{ color: 'var(--ink-2)' }}>
          Open Settings → Delete all local data to remove everything stored in this app on this
          device. You can also clear this site&apos;s data in your browser settings. To remove a
          cloud copy, delete the CBL Life Manager data in your Google account or sign out and clear
          the app data in Firebase. Exported backup files are yours to delete.
        </p>
        <Link className="btn btn-soft btn-sm" to="/settings">
          <Icon name="settings" size={16} /> Open Settings
        </Link>
      </section>

      <section className="card" style={{ display: 'grid', gap: 8 }}>
        <h2 className="accenthead">Help and contact</h2>
        <p className="tiny" style={{ color: 'var(--ink-2)' }}>
          Questions, problems or feature ideas? Open an issue on GitHub and we will reply there.
        </p>
        <a
          className="btn btn-soft btn-sm"
          href="https://github.com/bilalaiagentautopilot/cbl-life-manager/issues"
          target="_blank"
          rel="noreferrer"
        >
          <Icon name="email" size={16} /> Help &amp; feedback
        </a>
      </section>
    </div>
  )
}
