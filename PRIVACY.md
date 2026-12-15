# Privacy — CBL Life Manager

Short version: your data stays on your phone, unless you turn on Drive backup.

## What the app stores
- Tasks, events, habits, routines, notes, khata entries, expiries, expenses,
  letters, family info and your profile.
- All of it is saved on this phone only, locked with a key that only this
  phone can use (AES-256). Android cloud backup for this app is off.
- Optional app lock (PIN or fingerprint) protects the app itself.

## What leaves the phone
1. **Google Drive backup (only if you sign in and sync).** A locked copy of
   your data goes to the private "app data" folder in your Google Drive.
   Only this app can see that folder. The copy is locked with a password
   you choose. You need the same password to restore it on a new phone.
2. **Text scanner (OCR).** When you scan text from a photo, the photo is
   sent to the OCR service at api.ocr.space. The app tells you this before
   the first scan.
3. **Google sign-in.** Checking your Google account uses Google's sign-in
   pages. The app keeps only the sign-in token, locked on this phone.

## What never leaves the phone
- Photo and voice attachments on events.
- Documents you put in the Documents shelf.
- Daily local snapshots (kept on this phone only).

## Accounts and tracking
- No analytics. No ads. No tracking.
- You can use the app with no account at all.

## Data safety answers for store listings
- Data collected: none off-device except the items above, and only when
  you use those features.
- Data shared with third parties: none, except the OCR photo you choose
  to scan, sent to api.ocr.space.
