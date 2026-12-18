# CBL Life Manager — web app (PWA)

A mobile-first, offline-first web version of the CBL Life Manager Android app. React + TypeScript +
Vite, installable to the home screen, with all data stored locally first.

## Run

```bash
npm install
npm run dev        # http://127.0.0.1:5173
npm run build      # production build in dist/
npm run preview    # serve the built app
```

The launcher art and the glyphs come from the APK itself. The generated files are committed:
`public/icons/*` and `src/components/androidIcons.ts`. The one-time scripts that made them were
removed, because the output is in the repository and Git history keeps the scripts.

Run the tests with `npm test` (Vitest). They cover the money text, repeat dates, khata balances and
the locked-folder counts.

## What is inside

The five tabs are the same ones the APK shows: **Home · Tracker · Events · Tasks · My Self**, with the
APK's own titles, subtitles and icons.

### One app, two shells

The layout follows the screen, not the device name:

- **Phone (under 900px):** the APK shell. Header on top, fixed bottom bar with the five tabs, safe-area
  padding for notches, full-width cards, sheets that slide up from the bottom, floating add button.
- **Laptop and desktop (900px and up):** a website shell. A full-height floating side panel in the
  corner holds the four sections (Daily, Plan, Money, You), Settings and the account card. The pages
  inside the open section sit in the top bar as tabs — in Money these are Khata, Expenses, Statement
  and Monthly Report. The page title bar also holds the screen's main action; dialogs open in the
  middle, and there is no bottom bar and no floating button. Pages use the full width beside the
  panel. From 1100px and up, Home is a dashboard that fits one screen (the page does not scroll; the
  Today list scrolls inside its card), Khata keeps the balance beside the people list, and Settings
  shows its cards in two columns.

Both shells share the same pages, data and colours. Only `src/desktop.css` changes the shell on wide
screens; the phone styles stay in `src/styles.css` and `src/android.css`.

| Screen | What it does |
| --- | --- |
| Home | Hero (date, Islamic date, greeting, ring, month progress), reminder permission banner, first-run card, quick capture (`#` task, `!` note, `$` khata), one Today list in time order, Daily/Weekly/Monthly strip, the eight cards (Task, Habit, Routine, Event, Expiry, Khata, Note, Call Me) with an inline list, week strip, selected-day card, streaks, habit pills, routine card, banners, quick-add button |
| Anywhere | **Ctrl+K** (or the side menu button) opens a jump list of every screen — type to filter, arrows to move, Enter to open |
| Tracker | Daily Tracker habit grid, one box per day, tap for done → missed → blank, per-month ticks |
| Events | Month grid with event dots, per-day events, repeating events, reminder offsets |
| Tasks | Tasks and Routine side by side: categories, dates, times, priorities, repeats, plus the daily/weekly/monthly routine board |
| My Self | The APK's three segments: **Profile · My Second Life · File Manager**. My Second Life holds expiry, family rescue, letters and lifetime goals; File Manager is one list of notes, voice memos, media and files (with folders and storage under **Folders & storage**) |
| Notes | Markdown-lite writing (headings, bold, italic, code, links, lists) with a preview, tags with a tag filter, pin to top, download as `.md`, search |
| Khata | People, gave/took/got/paid entries, promise dates, receivable/payable totals, monthly budget bar, multi-currency formatting |
| Documents | Folders, local file storage (IndexedDB), image previews, stars, storage meter |
| Recycle bin | Deleted tasks, notes, khata entries and documents rest here for 30 days, then leave for good |
| Settings | Name, theme, currency, monthly budget, notifications, backup/import (plain or password-encrypted, including Android exports), cloud sync, Drive, storage |
| Statement / Report | Month view plus **Save as PDF** (the print stylesheet makes a clean page) and CSV / share |
| Search | One query across tasks, routines, events, notes, documents, khata, habits, goals, expiry items, family rescue details, letters and your own details |

`REVIEW.md` holds the open issues, the improvement list and a 100-idea backlog.

Data lives in IndexedDB (with a localStorage mirror for structured data). Document blobs live in
IndexedDB only. The service worker precaches the app shell, so the whole app opens without a network.

## Migrating from the Android app

1. In the APK: **Settings → Export backup (JSON)**. Use the *plain* JSON export, not the encrypted
   one — the encrypted file is tied to that phone's keystore.
2. In the web app: **Settings → Import** and pick the file.

Tasks, notes, events, routines (including old habit ticks), lifetime goals, profile, khata, family
info and letters are mapped across.

**Encrypted backup:** In Settings → Export Backup, add a password to encrypt the file
(PBKDF2-SHA256 and AES-GCM). Import asks for the same password before restoring. A backup exported
without a password stays a readable JSON file. The app PIN (Vault) is a screen lock only; it does
not encrypt data stored on this device.

## Pushing without `git push`

If `git push` hangs on the credential manager, use the REST API script:

```bash
GITHUB_TOKEN=<token with repo rights> node scripts/push-api.mjs "Your commit message"
```

It reads the owner, repo and branch from the repository, sends every tracked file, and moves the
branch to the new commit. It does not use Git credentials or SSH keys.

## Deploying on GitHub Pages

The build output is a plain static site in `dist/`, and the app uses a hash router (`#/tasks`), so it
opens on any static host with no redirect rules. A refresh never shows a 404. Asset paths are
relative (`base: './'`), so the site works at `https://USER.github.io/REPO/` whatever the repo is
called.

A ready workflow is in `.github/workflows/deploy.yml`. It builds on every push to `main` and
publishes `dist`.

1. Push this folder to a new GitHub repository (branch `main`).
2. In the repo open **Settings → Pages** and set **Source** to **GitHub Actions**.
3. Push a commit, or open **Actions → Deploy to GitHub Pages → Run workflow**.
4. When the job turns green, the live URL is `https://USER.github.io/REPO/`.

Optional: to keep cloud sync, add the six `VITE_FIREBASE_*` values in **Settings → Secrets and
variables → Actions → New repository secret**. Without them the app builds fully local. GitHub
Pages for a **private** repository needs a paid GitHub plan; a public repository is free.

The service worker, the manifest and the install prompt all work on GitHub Pages over HTTPS.

**Local check of the same build:**

```bash
npm run build      # writes dist/
npm run preview    # serves dist/ at http://127.0.0.1:4173
```

Other free hosts (Cloudflare Pages, Vercel) still work with build `npm run build` and output `dist`.

To move your data to the hosted app, open **Settings → Export** on the old copy and
**Settings → Import** on the new one, or use **Save to Drive** / **Restore** with the same Gmail account.

## Firebase (optional)

Without configuration the app is fully local. To add Google sign-in and sync between devices:

1. Create a Firebase project, add a **Web** app, enable **Authentication → Google** and create a
   **Firestore** database.
2. `cp .env.example .env` and fill in the six `VITE_FIREBASE_*` values.
3. Add the deployed origin (and `http://localhost:5173`) to the Google provider's authorised domains.
4. Firestore rules — each user may only touch their own tree:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
  }
}
```

Sync merges one item at a time, so two devices that each add or edit a row keep both; the newer copy of the same row wins (`users/{uid}/data/{tasks|notes|events|work|khata|expenses|folders|docs|expiry|rescue|letters|goals|profile}`).
Document metadata syncs; the file blobs themselves stay on the device and travel only through a
Drive/JSON backup. Firestore free tier (Spark): 1 GiB stored, 50k reads, 20k writes and 20k deletes
per day — far above what one person's daily use needs.

## Google Drive backup

Settings → **Save to Drive** writes a single `cbl-life-backup.json` into the private
`appDataFolder` of the signed-in Gmail account, including document files under 8 MB each. **Restore**
reads it back on any device with the same account. After the first sign-in, a backup is also saved
automatically when the last one is a day old or older. The access token is kept in memory only, so
the browser asks again after a reload or when the token expires. If the browser blocks the sign-in
popup, the app falls back to a full-page redirect.

## Honest limits of the web version

- **Reminders while the app is closed** need a push server (Firebase Cloud Functions + FCM, which
  requires the Blaze plan). Today reminders fire while the app is open or in a background tab.
- **No home-screen widget, lock-screen medical card or full-screen incoming call** — the web has no
  equivalent. The medical card is the My Self hero instead.
- **Notifications on iOS** require the PWA to be installed to the home screen (iOS 16.4+).
- Document previews open PDFs in a browser tab; there is no native viewer.
- The app asks for persistent storage; if the browser refuses, a device under heavy pressure can
  still evict data, so keep a JSON/Drive backup.
