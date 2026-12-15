# Changelog

Version numbers live in `version.properties` (`versionCode` / `versionName`).
`node build_apk.js --bump` raises `versionCode` on every build.

## 6.8 — build 64 (2026-12-14)

A locked Drive backup, locked stores on the phone, bigger tap areas, and a lighter home refresh.

- **Drive backup is locked.** The cloud file is now written through `EncryptedBackup` with a
  password. The first sync asks for it and keeps it on this phone in masked form
  (`DrivePassword`), so later syncs need no typing. A locked cloud file with no working
  password is never overwritten by local data. An old plain cloud file still opens.
- **Stores locked at rest.** Tasks, events, habits and their checks, categories, routines,
  expiries, goals, scheduled calls and the per-account backup copy now save with
  `VaultCrypto` (`ENC_V1:`). `migrateV7EncryptedAtRest` runs once and locks existing plain
  data. Loads accept plain or locked text, so old data and old backups keep working.
- **Bigger tap areas.** Controls under 48dp in height or width now use 48dp.
- **Lighter home refresh.** Ticking a task, habit or routine rebuilds only the home body
  (`refreshLight`); the week strip and header reload on date change or return to the screen.
- **Removed junk files.** `build_apk.ps1`, `screen_main.png`, `vibe_images/` and
  `Features Will Add.txt` are deleted.

## 6.7 — build 63 (2026-12-13)

Back-dated expenses, an encrypted backup file, a guarded wipe, and a wider search.

- **Expense date.** The add dialog now has a Date row, defaulting to today. A tank of fuel
  logged at night, or a bill paid last week, lands on the day it was spent, and the screen jumps
  to that month so the entry is never invisible.
- **Backup is a locked file, not clipboard text.** Export asks for a password and writes a
  `.cbl` file through the system file picker (`EncryptedBackup`, the same lock as before).
  Import opens the file, asks for the password, and restores; an older plain JSON backup still
  imports.
- **Clear all data asks for the word.** The wipe now needs `DELETE` typed in, not one tap. A
  snapshot is still taken first, so the wipe stays recoverable from Settings.
- **Search covers expiries and expenses.** Both used to be skipped. Khata balances and the home
  khata card now print through `Money.format`, so the chosen currency is respected.

## 6.6 — build 62 (2026-12-13)

Spending tracker, fingerprint unlock, PDF reports, and deletes that survive a sync.

- **Expense tracker.** New `ExpensesActivity`: amount, category, note and date for daily
  spending, one month on screen at a time, a category split, and an optional monthly limit with
  a warning when the month passes it. The list is encrypted with `VaultCrypto` and rides along
  in every backup (backup version 7). Open it from Settings → Expenses.
- **Fingerprint / face unlock.** `Biometrics` uses the platform `BiometricPrompt` (Android 10+),
  so no extra library. The vault screen shows an "Unlock with fingerprint" button only when the
  phone has an enrolled finger, and the PIN stays the fallback.
- **PDF reports.** `PdfExport` draws an A4 PDF with the platform `PdfDocument` API: a branded
  table, page breaks and a totals line. Khata statements and the expense report each get a
  Share PDF button next to the CSV one.
- **Deleted records stay deleted.** `Trash` now writes a tombstone for every deleted id, and
  `mergeBackupJson` skips those ids, so a Drive restore can no longer bring back a record the
  owner deleted on purpose. Restoring from the bin clears the tombstone. Tombstones expire
  after 180 days.

## 6.5 — build 61 (2026-12-12)

A recycle bin, and a cloud restore that keeps every record.

- **Recycle bin.** Deleting a task, note, khata entry or expiry now moves it to `Trash` instead
  of destroying it. Settings → Recycle bin lists the item, how many of its 30 days are left, and
  two buttons: Restore or Delete for good. Restoring puts the record back and re-arms its
  reminder. The bin is encrypted with `VaultCrypto` and drops rows after 30 days.
- **Cloud restore no longer loses data.** `mergeBackupJson` merged tasks, notes, events, khata,
  expiries and the profile, but skipped document favourites, the medical-card switch, the avatar
  path and scheduled reminders, so a Drive restore quietly dropped them. It now merges all four.

## 6.4 — build 60 (2026-12-12)

Honest labels, a real encrypted backup, and safer data at rest.

- **Encrypted backup is now encrypted.** The offline backup used to say "AES-256 encrypted"
  while it copied plain JSON. It now asks for a password and locks the text with AES-GCM
  (`EncryptedBackup`, PBKDF2-SHA256, 120000 rounds). The password is the user's, so the backup
  still opens on a new phone, which a keystore key would not.
- **No more false Drive claim.** The Drive card said "AES-256 Encrypted" over a plain upload.
  It now says what happens: the backup goes to the private Google Drive app folder.
- **Google account blob encrypted.** `google_account_v1` holds a long-lived refresh token and
  was stored as plain JSON. It now goes through `VaultCrypto`, and `KEY_ACCOUNT` counts as
  sensitive for backup writes.
- **Backup covers everything.** `exportJson`/`importJson` now carry expiries, document
  favourites, the medical-card switch, the avatar path and scheduled reminders, so a restore
  no longer deletes the Expiry Brain. `BACKUP_VERSION` is 6.
- **The fake incoming call is gone.** Android 10 blocks activity starts from a receiver and
  Android 14 limits full-screen intents to calling and alarm apps. The feature is now a normal
  high-importance reminder notification (`CallMeReceiver`); `IncomingCallActivity` and the
  `USE_FULL_SCREEN_INTENT` permission are removed, and the card reads "Reminders".
- **Sign-in is one honest screen.** The local email/password form checked nothing and logged in
  any name, and it pre-filled "Guest User", "Karachi" and "Product Designer". It is replaced by
  "Continue without an account" plus optional Google sign-in, and a short note that says exactly
  what leaves the phone.
- **Text scan states its cost.** OCR still runs, but the first scan shows a notice that the photo
  goes to api.ocr.space. The tool is labelled "Scan Text" instead of the bare acronym.
- **Version bookkeeping fixed.** `version.properties` said 6.1 / build 59 while the changelog was
  at 6.3 / build 58. Both now read 6.4 / build 60.

## 6.3 — build 58 (2026-11-12)

Security hardening, Google Drive auto-sync, and multi-currency formatting.

- **Vault Hardware Encryption at Rest (`VaultCrypto`):** Sensitive personal datasets — Khata, My Profile,
  Family Rescue, Future Letters, and Notes — are now transparently encrypted at rest with hardware-backed
  AES-256 GCM authenticated encryption via `AndroidKeyStore`. Inspection of the XML on rooted devices
  or storage dumps yields only authenticated cipher blobs (`ENC_V1:...`), with automatic zero-migration
  backward compatibility for existing data.
- **Real Google Drive Auto-Sync (`DriveSync`):** Google OAuth PKCE now captures offline refresh tokens,
  and syncs backups directly to Google Drive's private `appDataFolder` using the native REST API with zero
  external libraries. Supports automatic sync on daily snapshots, offline retry queuing with auto-sync on
  reconnection, "Sync Now", and "Restore from Google Drive".
- **Multi-Currency & Custom Formatting (`Money`):** Added comprehensive currency selection (PKR, USD, EUR,
  GBP, INR, AED, SAR, TRY, CAD, AUD) with configurable placement: Amount then Currency (e.g. `15,000 Rs`)
  or Currency then Amount (e.g. `Rs 15,000`), with clean localized number grouping and compact formats (`15k Rs`).
- **Atomic File Persistence (`Snapshots`):** Snapshots now use `AtomicFile` (`startWrite()`, `finishWrite()`)
  to prevent half-written corruptions from power loss or process termination.
- **Backup & Restore Completeness:** Added missing `rescue` and `letters` export/import to backup JSON,
  preventing data loss during backup migrations.

## 6.2 — build 57 (2026-11-04)

The five My Self features, plus two fixes found while testing them on the emulator.

- My Self is now six segments — Overview · Details · Khata · Expiry · Family · Letter — so the
  new screens did not have to be crammed under the form.
- Lock screen medical card. A switch in Details keeps one ongoing, public notification (id 800001
  on the silent `cbl_medical_card_v2` channel) that reads "Emergency medical info" and lists only
  the lines you actually filled: blood group, allergies, current medicine, emergency contact. It
  is visible with the phone still locked, which is the whole point — an app cannot draw on the
  keyguard itself, so an always-on public notification is the only route a first responder can
  take without a passcode. Copy puts the same text on the clipboard for pasting into the phone's
  own medical ID, and that button now tries `SHOW_EMERGENCY_INFO_SETTINGS`, then
  `EMERGENCY_INFO_SETTINGS`, then plain Settings with a toast that says so. It used to ask
  `resolveActivity()` first, but from API 11 that answers "nothing" for an OEM screen the app has
  no `<queries>` entry for, so it would have skipped a screen the phone really has.
- Expiry Brain. One list for documents, medicine, cards and subscriptions, each with its own
  expiry date. `Expiry.ALERT_DAYS` fires at 30, 7 and 1 days before, and Overview shows the count
  instead of hiding it.
- Family Rescue info: who to call, account last-4 and branch, where the papers physically are, a
  Drive folder link, and the "after me" note.
- Future Self letter. Write it, pick 3 months, 6 months, 1 year or your own date, and the app
  posts the notification itself on that morning — "A letter from past-you is open" over "3 months
  ago you wrote this…" — and the Letter segment moves the row from Still sealed to Ready to read.
- Reminder intelligence: a task overdue by `Task.AGED_DAYS` (3) is drawn in the waiting colour
  rather than as if it were fresh, `Expiry.SOFT_DAYS` (15) starts the quiet lead-in before the
  hard 30/7/1 alerts, and a broken routine gets one low-importance nudge a day that says
  "nothing is lost, today still counts" instead of a guilt line.
- The blood group picker now offers "Not set" once a group is chosen, so a wrong tap is not
  permanent.

## 6.2 — build 55 (2026-11-03)

- Today's number is white everywhere. The Tracker and Tasks day headers were painting it
  `primary_dark` on top of the `primary` fill, which is dark on dark — the circle looked empty.
  It now uses `on_primary`, the same colour the Add Event button uses, so the digit reads on the
  Home strip, the month popup, the Events grid and both routine headers.
- The Events calendar is compact: rows went from 44dp to 34dp, the number bubble from 27dp to
  22dp, the card's side padding from 26dp to 36dp and the legend dot from 12dp to 9dp. The month
  now ends above the fold and the event list starts on the same screen. The Home month popup
  keeps its own larger cells — the Events screen shrinks the shared row layout in code rather
  than in XML, so the popup is untouched.
- Documents is a shelf, not a pile. Opening it for the first time creates five folders —
  Identity Documents, Education, Medical, Financial, Personal — and + Folder still adds any
  name you want. A search box at the top matches files and folders anywhere in the shelf, and
  the chip beside it switches between All files, Favourites, PDFs and Images. Every row carries a
  star; starred files and folders are kept in `docs_fav_v1` by their path under
  `files/documents`, and a rename, a move or a delete moves or drops the star with the file so
  favourites cannot point at something that is gone.

## 6.1 — build 53 (2026-11-03)

The six UI changes, with no feature removed on purpose.

- Calendar: any date that carries an event now shows a dot under the number, and today is filled
  with the same teal as the Add Event button with the date in white, so the eye lands on today
  first and on the busy days second.
- Routines: one tap walks the same three states everywhere — blank → ✓ → ✕ → blank. Daily, Weekly
  and Monthly on both the Tracker and the Tasks screen use `WorkItem.nextMark()`, and the ✕ is
  stored per period key next to the ✓, so a missed week or month survives a restart instead of
  falling back to blank.
- Events screen: Add Event and Add Alerts & Notifications sit at the very top, the month heading
  directly under them, then a smaller calendar, then All Events. Tapping a date narrows the list to
  that date; leaving it on a date still opens on All Events.
- Alerts & Notifications is its own section, reachable from the Events screen and from Settings →
  Notifications. It now states the truth it read from the OS — "Notifications ON · exact alarms
  blocked" — straight from `NotificationManager.areNotificationsEnabled()` and
  `AlarmManager.canScheduleExactAlarms()`, because a blocked exact-alarm permission means no alerts
  at all, and the section used to imply otherwise.
- Notes: the bottom nav is five items and Notes is a block inside My Self → Details, sitting
  between the Name field and Date of Birth. Add, edit, pin and delete are the same rows as before,
  and a note hit in Search now opens My Self instead of a screen that no longer exists.

## 6.1 — build 52 (2026-11-03)

Failure reporting, not new screens.

- The Vault no longer punishes a technical failure as if it were a wrong PIN. `VaultLock.matches()`
  turned any exception — a damaged stored salt or hash, a key-derivation that could not run — into
  `false`, and `UnlockActivity` charged that to the attempt counter, so a phone could lock its own
  owner out for up to five minutes while telling them "Wrong PIN". A check now reports three
  endings (ok / wrong / broken), and only the wrong one counts. Settings had the mirror bug: a
  failed `setup()` toasted "Write a recovery question and answer" even though the question had
  already been checked two lines earlier.
- The old event reminder asks for the notification permission before posting, like every other
  path does, and re-arms a repeating event whether or not the ring could be shown. On Android 13+
  a denied permission used to drop it silently.
- A snapshot that cannot be written is now logged. `Snapshots.write()` had three bare `return`s —
  export threw, the folder could not be created, the file could not be written — so rolling
  backups could stop existing on day one and stay invisible until the day one was needed.
- `Store.loadMyProfile()` returning an empty profile is indistinguishable on screen from one the
  user cleared; the broken blob is now reported. Same for `loadAccount()`, `saveAccount()` (which
  deletes the only stored account) and `loadRecentSearches()`.
- `Share.copy()` and `Share.stage()` report why a share produced nothing.
- 11 UI strings that were typed into Java moved to `strings.xml`: the category dialog's Colour,
  Icon, New/Edit/Add/Delete labels, the notification's Dismiss and "Snooze N min" actions, and the
  fallback title and body of an event reminder.

## 6.1 — build 51 (2026-11-03)

- Reminders re-arm when the clock moves. `BootReceiver` now also answers `TIMEZONE_CHANGED`,
  `DATE_CHANGED` and `TIME_SET`, not only boot and replace. Alarms are armed against absolute
  RTC time, so a flight or a DST change left every event alert, task reminder and the daily
  khata digest on the old hour until the phone was next rebooted.

## 6.1 — build 50 (2026-11-03)

- A reminder on a task that has a date but no time now rings at 09:00 that day. Before this `Task.reminderAt()` returned 0 for such a task, so the reminder looked armed in the list and never fired.

## 6.1 — build 49 (2026-11-03)

Small fixes and removals, no new screens.

- TalkBack now names the category rows' ↑ ↓ ✎ × buttons instead of reading the glyphs.
- Category task counts come from a plurals resource ("1 task" was the only Java-side plural left in that dialog).
- Khata amounts group with the phone's own number locale rather than always English.
- The "Sign in with Google" button stays hidden until a client id exists in `local.properties`, so no dead control ships.
- Removed 6 strings with no remaining references (`home_see_all`, `home_no_category_tasks`, `mode_daily`, `dialog_add_event`, `dialog_event_hint`, `dialog_event_time`).

## 6.0 — build 48 (2026-11-02)

- **Task reminders** — a task can now arm an alert like events and Khata dues can.
- **Event repeats** — daily/weekly/monthly events, sharing the task repeat vocabulary.
- **Notes carry dates and a pin** — pinned first, then newest touched; the monthly report can filter them.
- **Khata** — monthly statement, settle/mark-clear, due dates and an entry log.
- **Currency picker** — Rs, $, ₹, £, €, AED, RM, TRY selectable in Settings.
- **Plurals** — report and count strings no longer say "1 days".
- **Vault** — app lock with a PIN (`Vault`, `VaultLock`, `UnlockActivity`), `allowBackup="false"` so a device backup cannot bypass it.
- **Dark mode** — `Theme` wraps every activity, `values-night` colours, real Settings toggle.
- **Monthly report** and **My Self** rebuilt as a tile hub with categorised details plus Documents.
- **Search** covers My Self fields, with its own in-page search.
- **Backup restores** — import was added, so export is no longer one-way; rolling snapshots keep 5 local copies.
- **Google sign-in** — OAuth 2.0 authorisation-code + PKCE in the browser; identifies the account only, syncs nothing. Needs `googleClientId` in `local.properties`.
- **Legibility pass** — type and tap-target floors, drafts survive rotation, signing secrets moved out of the build script.
- Dead resources removed: 50 strings, 10 drawables, 10 colours, plus `add_circle.xml` and the duplicate `accent2`/`card_stroke` tokens.

## Before 6.0

The first tracker build (2026-10-23) shipped as the Home / Tracker / Events / Tasks / Notes / My Self app with the 30-day habit grid, work categories (Laptop, Mobile, Outside, Business) and lifetime goals. No changelog was kept before 6.0 — `git log` is the record.
