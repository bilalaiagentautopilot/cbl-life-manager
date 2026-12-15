# Release checklist

Run this before each release. Tick each line. Note the date and version.

## Build
- [ ] `node build_apk.js --release` ends with "Release checks passed".
- [ ] Version code went up by one in `version.properties`.

## First install
- [ ] App opens without a crash. Home shows the period filter and the 8 cards.
- [ ] TODAY and PERSONAL headings show above the card rows.
- [ ] Tap Khata card: the panel title says "Khata — who owes you".

## My Self panels
- [ ] Bottom tab "My Self" opens. Khata, Expiry, Family and Letter panels open.
- [ ] Home Khata card → panel action "Open Khata ›" lands on the Khata panel.
- [ ] Home Expiry card → panel action "Manage ›" lands on the Expiry panel.

## Reminders
- [ ] Reminders card → "Send a test reminder (in 8 seconds)" → notification arrives.
- [ ] Reboot the phone (or restart the emulator) → reminders still arrive.

## Drive backup (needs a real Google sign-in)
- [ ] Settings → Google sign-in works in the browser and returns to the app.
- [ ] First "Sync to Drive now" asks for the Drive password.
- [ ] A short password (under 4 chars) is rejected and the dialog stays open.
- [ ] Second sync does NOT ask for the password and ends with "Synced successfully".
- [ ] Wrong password on restore is rejected with a clear message.
- [ ] Restore with the same password brings back tasks, events, habits, notes and khata.
- [ ] New phone (fresh install, same Google account, same password): restore works.

## File backup
- [ ] Settings → Export Backup writes a `.cbl` file. Import it back → data returns.
- [ ] Wrong password on import is rejected.

## Vault
- [ ] Settings → App lock: set a PIN. Close and reopen the app → PIN screen shows.
- [ ] Wrong PIN is rejected. Correct PIN opens the app.

## Upgrade
- [ ] Install this build over the previous version. Old data is still there.
- [ ] No duplicate alarms fire after the upgrade.
