# CBL Life Manager — project review

Date: 9 December 2026
Scope: the web app (PWA) in this folder, compared with the Android app in `CBL Life Manager/`.

---

## 1. What I checked, and how

| Check | How | Result |
| --- | --- | --- |
| Every screen opens | Browser walked all 18 routes (`/`, `/tracker`, `/tracker/insights`, `/events`, `/events/alerts`, `/tasks`, `/routines`, `/routines/settings`, `/notes`, `/khata`, `/khata/statement`, `/documents`, `/self`, `/settings`, `/search`, `/calendar`, `/report`, a bad URL) | All render, correct title and subtitle, **0 console errors** |
| Add a task | Clicked +, typed, saved on `/tasks` | Saved, row shows on the list |
| Add a note | Same flow on `/notes` | Saved, row shows |
| Add a khata entry | Person + 500 amount on `/khata` | Saved, "Smoke Person" row shows, balance counted |
| Confirm before a delete | Settings → Clear all local data | New in-app sheet asked "Delete all local data?" with Cancel / Delete everything. Cancel closed it and **no data was lost** |
| Desktop look | 1280×900, Khata and My Self | Side menu, page title, wide cards, no bottom bar |
| Phone look | 390×844, My Self | Top header, bottom bar with 5 tabs, one column, no side menu |
| Dark mode | 1280×900, My Self | Colours correct on both shells |
| Vault PIN | Turned it on (PIN 1234, answer, 1 minute), used Lock now, entered a wrong PIN, then the right one | Lock screen after reload; "Wrong PIN"; unlocked with the right PIN |
| Vault auto-lock | Set "leaving the app", faked a hidden tab | App locked at once; unlocked again with the PIN |
| Snapshot restore | Filled all five slots, restored the oldest (Daily, 0 tasks) | Restored, not rejected; a new "Before restore" copy was kept |
| .ics round trip | Exported the events, parsed the file back, imported a test file | Title, date, time, notes (comma, newline, semicolon) and repeat came back the same; "1 events imported" |
| Event attachments | Added a photo, a text file and a voice note, saved, reopened the event, opened the photo | All three saved in IndexedDB and still listed; the photo opened as a real blob |
| Report and CSV | Clicked Share report with the clipboard blocked, then Share CSV | `cbl-report-2026-12.txt` and `cbl-khata-2026-12.csv` downloaded; the CSV has the header, the row and the currency |
| Call Me | Scheduled a call from Home, and one 2.5 s ahead | Rang 156 ms after its time, showed the right name, Decline closed it and it did not ring twice |
| Undo | Task done twice, habit tick, routine tick, khata add | Each showed Undo; the second action kept the first Undo; Undo restored the exact state |
| Build | `npx tsc -b` + `npm run build` | See section 2 |

Not checked: sign-in with Google, Firestore sync, Drive backup, OCR, greetings by real data, iOS install. These need keys or a second account. Not checked: reminders while the tab is closed — the browser cannot do that without push.

---

## 2. What I changed today

1. **One confirm sheet instead of the browser box.** New `src/components/Confirm.tsx` with `askConfirm()`. All 10 `window.confirm` calls are gone (Tasks, Settings ×4, Self, Khata ×2, Documents, RoutineSettings). The question now looks like the APK dialog on both shells, and every destructive step has its own words.
2. **No more `window.alert`.** Home ("Pick a time in the future") and AlertHub (3 messages) now use the app toast.
3. **Side menu scrolls, footer stays.** `src/components/Layout.tsx` + `src/desktop.css`: the menu list scrolls inside the rail, so "Your data stays on this device…" is no longer cut off at the bottom on a short screen.
4. **Page title is a real `<h1>`.** Better for screen readers and browser tools; the look is the same.
5. **My Self hero cleaned.** It showed "Guest User" twice. It now shows "Guest" (badge) and "Add your name" once the name is empty. The badge no longer says "Verified Profile" — the data is local, so it now says "Profile on this device".
6. **Small tidy up.** The lazy `qrcode` helper in `Self.tsx` sat between imports; it is now below them.
7. **No double icons on desktop.** The Home hero had its own Search and Settings buttons, the same two the page title bar shows. On wide screens the hero copy is hidden in `src/desktop.css`; the phone keeps it.
8. **`README.md`** now points to this file.
9. **Checks:** `tsc -b` passed, production build passed, 18 routes and 4 flows tested in a real browser. `dist/` is rebuilt and ready for a new Netlify drop.
10. **Undo on the actions people repeat.** Task done or reopened, habit tick (done, then missed, then clear), routine tick on Home, Tracker, Routines and Calendar, and a new khata entry now show Undo. A plain toast no longer pushes an Undo away: `toast()` keeps the undoable ones and drops a plain toast first.
11. **Auto-lock was dead.** `VaultGate` ran its timer only while the app was already locked, so an open app never locked. It now locks at once for "leaving the app" and checks the away time when a 1 or 5 minute timer ends.
12. **The oldest snapshot could not be restored.** The "Before restore" copy was saved first, which pushed the fifth snapshot out of the five kept slots before it was read. The copy is now read first, then the backup snapshot is taken.
13. **Opening an event attachment was blocked.** The file was read from the database before `window.open`, and browsers block a window opened after an `await`. The tab now opens inside the tap, then gets the file; a missing file says so.
14. **Call Me checks every second**, not every 15. In the test it rang 156 ms after the scheduled time, and a call scheduled from Home rang too.

---

## 3. Additions — what to add next (in this order)

**Do first (small, high value)**

1. **Undo everywhere.** Delete already has a toast; add Undo to "task done", "habit ticked", "routine ticked", "khata entry added". One `update()` snapshot in the toast is enough.
2. **A short "first run" card on Home.** Three steps: add one task, add one habit, set a backup reminder. New users see empty lists and leave.
3. **Reminder permission banner on Home.** If notifications are `default`, show one line: "Reminders need permission" with a button. Today the user only finds this in Settings.
4. **One "Today" list.** A single scroll that puts today's tasks, routines, habits and events in time order. The APK splits them; on a laptop this is the screen people will open first.
5. **Keyboard palette (desktop).** `Ctrl/⌘ + K` opens search, `N` new task, `G then H` Home. Cheap with the hash router, big for a website.
6. **Skip-to-content link** and a focus ring that is visible on the dark hero.

**Then (real features)**

7. **Daily expense tracker** (the file `Features Will Add.txt` already lists it): money out, money in, categories, monthly budget, one alert at 80 % of the budget.
8. **Recycle bin** for tasks, notes, khata entries, documents — 30 days.
9. **PDF export** of the khata statement and the monthly report (print CSS or `jsPDF`).
10. **Streak and "best day" widgets** on Home, from the data you already have.
11. **Templates for routines** ("morning", "office", "travel") so a new user does not start from a blank grid.
12. **Recurring khata dues** ("every month on the 5th").
13. **Per-item sync merge.** Today sync is last-write-wins per collection: edit a task on the phone and a note on the laptop within one sync window and one side loses. Merge per item by `updatedAt`.
14. **Web push** (FCM + a small function) so reminders work with the tab closed. This is the one gap a phone app has over the PWA.
15. **Multi-account in one browser** ("Work" and "Home" spaces), with a switch in the side menu.

---

## 4. Improvements — make what exists better

1. **`src/pages/Self.tsx` is 1.7k lines.** Split it into `SelfOverview`, `SelfDetails`, `SelfSecondLife`, `SelfFiles` and `SelfSheets`. It is the file most likely to break next.
2. **`src/pages/Settings.tsx` is 950 lines.** Same idea: `SettingsData`, `SettingsVault`, `SettingsNotifications`, `SettingsCloud`.
3. **One source of truth for titles.** `HEADERS` in `Layout.tsx` repeats what each page already knows. Let each page set its title, or generate the header from the route table.
4. **Empty states get an action.** Some pages say "No items" with no button. Each empty state should carry the one button that fixes it.
5. **Number formatting.** Khata shows `0 PKR` in red for "You will give". A zero should be neutral grey.
6. **Long lists.** Tasks, notes, khata and documents render every row. Add "show 20 more" or a windowed list at 200+ rows.
7. **Search results need grouping and a count** ("Tasks 3 · Notes 1 · Khata 2") and a highlight of the matched text.
8. **The report and insights screens** should print well (one page, black on white) — they are the screens people share.
9. **Toast placement on desktop** is bottom-centre; the FAB is bottom-right. Fine, but a toast must never cover the sheet's footer. Test with two toasts open.
10. **Storage pressure.** Ask for `persist()` once, then show the real quota in Settings and warn under 15 % free.
11. **Import safety.** Show a summary before `replace()`: "42 tasks, 8 events, 1.2 MB of files — replace this device?" Today the import replaces at once and only the snapshot saves you.
12. **`normalize()` is a repair shop.** Keep it, but add a `version` bump path so the next data change is not a chain of `??`.
13. **Focus handling in sheets.** `Sheet` closes on Escape and locks scroll, but focus stays behind it. Move focus into the sheet, trap Tab, and give focus back to the button that opened it.
14. **The `nav-dot` on My Self** means "khata due or expiry soon". It has no label. Add `aria-label` or a title.
15. **Time zone and clock.** `todayKey()` is device-local. If a user travels, "today" moves mid-session. Recompute on `visibilitychange`.

---

## 5. Issues and bugs

Found by reading and by the browser run. Severity: **H** high, **M** medium, **L** low.

| # | Sev | Where | Issue |
| --- | --- | --- | --- |
| 1 | H | `src/lib/store.tsx` | Sync meta is per collection, not per item. Two devices editing different items of the same collection lose one edit. (Known, still open.) |
| 2 | H | `src/lib/notifications.ts` | Reminders only fire while a tab is open. A closed PWA is silent. The UI says so in Settings, but Home does not. |
| 3 | M | `src/App.tsx` | The offline bar is inserted at the top of `.app`. When it appears the whole page shifts down, and on desktop it starts left of the sidebar's column. Make it fixed, or reserve its height. |
| 4 | M | `src/lib/store.tsx` | Fixed: `toast()` now keeps undoable toasts when a plain one arrives, so two quick actions both keep Undo (a third undoable action still drops the oldest). |
| 5 | M | `src/pages/Settings.tsx` | Import replaces the device at once. One wrong file and the user must find a snapshot. (Improvement 11.) |
| 6 | M | `src/components/Confirm.tsx` (new) | The sheet is not focus-trapped and does not return focus. Same as every sheet today; it matters most for a yes/no question. |
| 7 | M | `src/pages/Home.tsx` | The ring shows task progress, or routine progress, or habit progress — whichever list is not empty. The label under it does not say which. A user cannot tell what 60 % means. |
| 8 | L | `src/pages/Self.tsx` | The completion bar at "0 %" still paints a 1 px lime line. |
| 9 | L | `src/pages/Khata.tsx` | "You will give 0 PKR" is drawn in red. Zero is not a warning. |
| 10 | L | `src/pages/Notes.tsx`, `Home.tsx` | A note row shows the first 60 characters with no ellipsis, and the date is derived from `updatedAt` through `toISOString()`, which is UTC — a note saved at 00:30 shows as yesterday. Use `todayKey()`-style local formatting. |
| 11 | L | `src/components/Layout.tsx` | The side menu has no entry for Habit Insights, Alerts or Routine Settings. They are reachable from their pages only. On a laptop a user may not find them. |
| 12 | L | `index.html` | No `<meta name="color-scheme">`, no social preview tags, no `lang` variants. Small, but this is a public site now. |
| 13 | L | `src/desktop.css` | `.topbar` is sticky inside a padded `.app`, so at some widths a 1 px gap shows under it while scrolling. Use a solid background or `top: -1px`.
| 14 | L | `src/pages/Home.tsx` | On a 1280×760 screen the floating + button sits over the "Calendar ›" link of the Events & tasks card while the page is near the bottom. Add bottom padding or move the button up. |
| 15 | L | `src/pages/Home.tsx` | The hero had its own Search and Settings icons, a second copy of the ones in the page title bar. On wide screens I hid them in `src/desktop.css` (`.hero-actions { display: none }`); the phone keeps them. |

Not a bug, but worth a decision: **the Home greeting is "Assalam-o-Alaikum"** (APK parity) while the rest of the UI is English. Keep it for the app feel, or make it a setting.

---

## 6. Removals — what to cut

1. **The duplicate My Self block in the README table** (My Self is listed twice) and the duplicate "Profile + medical…" line.
2. **The words "Verified Profile"** — already removed from the UI; do not bring it back. Nothing here is verified.
3. **"File Manager" as a separate README feature block** — it is a My Self segment. One line is enough.
4. **Unused icon names** in `src/components/Icon.tsx` (check `androidIcons.ts` for glyphs no page uses). Dead weight in the first bundle.
5. **`desktop.png` and `mobile.png` in the project root.** They are leftover review images, not app assets. Move them to `docs/` or delete.
6. **The `side-foot` sentence "Open this site on a phone to get the app look."** It is a note to you, not to the user. Replace it with a small version number or drop it.
7. **Both dev servers** from earlier sessions (ports 5173, 5174) — only one is needed.
8. **Do not add** a second notification system, a second money format, or a second calendar. The app already has one of each, and duplicates are the fastest way to lose data.

---

## 7. UI/UX enhancements

1. **One visual rhythm.** Home uses 26 px radius on the hero, 20 on cards, 18 on quick tiles, 16 on rows. Pick 3 values (24 / 18 / 12) and use them everywhere.
2. **Type scale.** Today: 25, 23, 19, 17, 15, 14.5, 13.5, 12.5, 12, 11, 10.5 px. Cut to 6 steps.
3. **Colour meaning.** Lime = action, teal = information, red = danger, amber = waiting. The accent lime is also used for the progress bar gradient and for habit pills — it starts to mean "everything".
4. **Desktop density.** 1280 px wide shows one column of 880 px. Use two columns on Home (today list + calendar) and on Khata (people + detail). This is the biggest "website" win left.
5. **A real page header per screen.** Title, one line of context, and the main action on the right. Today the title bar has Search and My Self icons only.
6. **Tables on desktop.** Khata, Statement and Monthly Report read better as a table with a sticky header than as stacked cards.
7. **Bottom bar on phone is 5 fixed tabs.** "My Self" carries the alert dot, so a khata due date hides under a menu. Consider a badge on Home instead.
8. **Motion.** The screen fade is 0.22 s on every route. Keep it, but do not animate when the user has reduced motion (already handled) and do not animate on the desktop menu.
9. **Focus and hover on desktop.** Links have hover; rows and cards have border-only hover. Add the same 2 px lift the phone gets on tap.
10. **Print stylesheet** for Report, Statement and a single event.

---

## 8. Where the project stands

**Done**
- Every APK screen has a web page: Home, Tracker, Insights, Events, Calendar, Alerts, Tasks, Routines, Routine Settings, Notes, Khata, Statement, Documents, My Self (6 segments), Settings, Search, Report.
- Local-first storage (IndexedDB + localStorage mirror), snapshots (5 kept), JSON export/import including Android backups, ICS export, Drive backup/restore, QR, OCR hook, voice, Call Me, Vault PIN, dark mode, PWA install, offline shell.
- Two shells: APK look under 900 px, website look at 900 px and up.
- In-app confirm sheet, toast everywhere, one `<h1>` per page.
- Undo on task done, habit tick, routine tick and khata add, plus the old deletes.
- Vault lock, unlock and auto-lock; snapshot restore; .ics export/import; event attachments; report and CSV downloads; Call Me ring time — all tested in a browser.

**Left, in order**
1. Netlify drop of the new `dist/` (you do this).
2. Per-item sync merge (5.1).
3. Split `Self.tsx` and `Settings.tsx`.
4. Two-column desktop layouts (7.4).
5. Firebase project + keys, then test sign-in and two accounts.
6. Push notifications for closed-tab reminders.
7. Recycle bin, PDF export, expense tracker.

---

## 9. 100 feature ideas

### Home and Today (10)
1. One "Today" timeline of tasks, routines, events and habits in time order.
2. "Next up" card with a countdown to the next event or task.
3. Streak strip: habits, tasks, routines, with the best streak.
4. Weekly heat map of done vs missed.
5. "Yesterday you missed 2 routines — do them now?" nudge.
6. Sunrise/sunset or prayer-time-aware greeting.
7. Pinned note of the day on Home.
8. Weather line for the day (optional, one API call).
9. "Quick capture" bar: `#tag` task, `!` note, `$` khata entry.
10. Month progress bar ("day 9 of 31, 4 tasks open").

### Tasks (10)
11. Subtasks with a small checklist.
12. Kanban board (To do / Doing / Done) on desktop.
13. Drag to reorder and drag between days on the calendar.
14. "Someday" list with no date.
15. Task tags next to category.
16. Attach a photo or voice note to a task.
17. Natural language input: "pay bill fri 5pm !high".
18. Focus timer on a single task (25 min) with a done prompt.
19. Bulk actions: select many, move, complete, delete.
20. Task template ("weekly shop") that adds 8 rows at once.

### Habits and Tracker (8)
21. Habit targets ("3 times a week") instead of a daily tick.
22. Habit notes on a missed day ("sick").
23. Monthly calendar heat view per habit.
24. "Best day" and "longest streak" badges.
25. Habit reminders at a chosen hour.
26. Habit groups (Health, Study).
27. Habit archive without losing history.
28. Share a streak card as an image.

### Routines (6)
29. Routine templates (morning, office, travel).
30. Copy a whole week to another week.
31. Skip a routine for one day with a reason.
32. Reorder with drag on the grid.
33. Routine time of day (morning / evening sections).
34. Progress bar for today's routine chain.

### Events and Calendar (10)
35. Week view and agenda view next to the month.
36. Drag an event to another day.
37. Event colours by category.
38. Multi-day events.
39. "Every 2nd Monday" and "last Friday" repeats.
40. Import and subscribe to an ICS URL.
41. Location field with a maps link.
42. Attendees as free-text names.
43. Countdown badge on Home for birthdays.
44. "Black day" notes on the month grid (the APK has the marks; show the reason).

### Khata and money (12)
45. Daily expense and income tracker with categories.
46. Monthly budget per category, with an 80 % alert.
47. Recurring dues ("rent, 5th of every month").
48. Partial settle with a remaining balance.
49. Person page: photo, phone, note, history chart.
50. Reminder to the person: copy a polite WhatsApp message.
51. Monthly statement PDF with your name and logo.
52. Currency per entry, not per device only.
53. Split a bill between people.
54. Cash / bank / card method per entry.
55. Receipt photo on an entry.
56. "Who owes most" leaderboard on Statement.

### Documents (8)
57. Camera scan with edge crop and PDF output.
58. OCR text stored with the document, searchable.
59. Password/PIN on one folder.
60. Expiry date on a document (links to the expiry brain).
61. Share several files at once as a zip.
62. Sort by name, date, size, type.
63. Storage meter per folder.
64. Document templates (rent agreement, leave letter).

### My Self and safety (10)
65. Emergency card as a shareable image or PDF.
66. One-tap "I am safe" message to the emergency contact.
67. Medicine schedule with tick marks.
68. Doctor visits log with notes.
69. Blood group and allergies in the QR pass (already partly there).
70. Insurance and policy list with renewal dates.
71. Wish list with prices and a saving goal.
72. "After me" checklist for the family.
73. Encrypted export with a passphrase (web, not device-bound).
74. Panic hide: one tap hides the khata and letters.

### Notes (6)
75. Markdown-lite (bold, list, checkbox).
76. Note tags and a tag filter.
77. Attach a photo to a note.
78. Note to a future date (already have letters; reuse for notes).
79. Lock one note behind the vault.
80. Export all notes as one text or PDF file.

### Search (4)
81. Search filters (type, date range, person).
82. Recent searches and suggestions.
83. Search inside document text (from OCR).
84. Result highlight and "jump to" the exact row.

### Settings, data and sync (8)
85. Per-item sync merge.
86. "Sync now" with a last-sync time on Home.
87. Export one collection only (tasks only, khata only).
88. Auto backup to Drive once a day, with a switch.
89. Data health check: duplicates, orphan files, empty folders.
90. Conflict list: "this item changed on two devices" with a pick.
91. Account switch for Work / Home spaces.
92. Delete my account and all cloud data, in one confirmed step.

### Platform, PWA and polish (8)
93. Push reminders with the tab closed (FCM + a function).
94. Keyboard shortcuts and a command palette.
95. Share target: share a photo or text into the app from Android.
96. Offline queue with a "3 changes waiting" chip.
97. Widget-like home screen shortcut tiles (PWA shortcuts exist; add a "Today" one).
98. Install prompt with a short "add to home screen" how-to for iPhone.
99. Print stylesheet for report, statement and event.
100. Onboarding tour of 4 cards, once per device, skippable.

---

## 10. Questions I need answered

1. Do you want the expense tracker (idea 7 / 45) next, or the split of `Self.tsx` first? The first adds value, the second makes the code safer.
2. Should the greeting stay "Assalam-o-Alaikum" on an English UI?
3. Is the site going on your own domain, or staying on the Netlify name?
4. Can you create the Firebase project (free Spark plan) so I can test sign-in and two users? Without it that part stays untested.

---

## 11. Round two — 11 December 2026

### Done in this round

**Recycle bin (30 days).** New `trash` list in the saved state, new `src/lib/trash.ts`, new
`/#/trash` page and a side-menu entry. Deleting a task, note, khata entry or document now copies it
into the bin instead of losing it. Restore puts it back, "Delete for good" removes it, the bin is
emptied one item at a time or all at once, and anything older than 30 days is dropped when the app
starts. Document files stay on disk while the item sits in the bin, so a restore still opens.

**Home.**
- Reminder permission banner when notifications are still `default`, with an Allow button.
- First-run card with three steps (task, habit, backup reminder) and a Hide button; it stays hidden
  after that on that device.
- One "Today" list: tasks, routines, habits and events in one scroll, timed items first, then
  all-day items. Each row can be ticked or opened.
- Quick capture: `#` makes a task for today, `!` makes a note, `$ Name 500` makes a khata entry.
  Each one shows Undo.
- Month progress inside the hero ("Day 11 of 31", "1 task open", a bar).
- Islamic (Umm al-Qura) date under the greeting, from `Intl`, with a quiet fallback.
- Streaks card: day streak, best habit run, best day, from `src/lib/streaks.ts`.

**Lists and search.**
- Tasks, notes, khata people and documents draw 20 rows at a time, with "Show 20 more (n left)".
- Search shows a result count and a per-group line ("Tasks 3 · Notes 1") and marks the matched text.

**Layout, type and colour.**
- Three radii only: 24 px big surfaces, 18 px rows, 12 px controls, in a final block in
  `android.css`. Six type steps: 12, 13, 15, 17, 21, 25.
- The progress bar is teal (information), not lime (action). Habit pills already used soft green.
- `0 PKR` for "You will give" is neutral grey now, not red.
- Skip-to-content link, a visible focus ring (lime on the dark hero), and a solid desktop title bar
  so no 1 px gap shows while scrolling.
- Desktop rows and cards lift 2 px on hover.
- The offline bar is fixed, so the page no longer jumps down when the connection drops.
- Toasts step up when a sheet is open, so they cannot cover the sheet's footer.
- Extra bottom padding on every screen so the floating + button never covers the last row.
- `meta color-scheme` and basic social preview tags in `index.html`.

**Focus and time.**
- `Sheet` moves focus into the sheet (first field), traps Tab, closes on Escape and hands focus back
  to the button that opened it. Confirm uses the same sheet.
- The store bumps a `now` value every minute and when the tab comes back, so "today" can move
  mid-session after travel.

**Print.** A print stylesheet turns the Report, Statement and any screen into one black-on-white
page: chrome, buttons and the side menu are hidden, cards keep their borders. `agent-browser pdf`
of `/#/report` produced a 62 KB PDF.

**Routine templates.** The empty Routine card offers Morning, Office and Travel; each adds four
routines with Undo.

**Removals done.** README table had My Self twice and a separate File Manager row — both removed.
`desktop.png` and `mobile.png` moved to `docs/`. The side-menu footer now shows the version instead
of a note to the developer. `nav-dot` has an `aria-label` and a `title`.

### Still open (not touched in this round)

The big features from section 3 and the 100-idea list that need their own round:

- Split `Self.tsx` (1.7k lines) and `Settings.tsx` (950 lines).
- One source of truth for titles; a page header with the main action on the right.
- Per-item sync merge, conflict list, "Sync now".
- Web push with FCM + a function (closed-tab reminders).
- Multi-account "Work / Home" spaces.
- Daily expense tracker, budgets, recurring dues, partial settle, receipts.
- Kanban, drag to reorder, drag between days, subtasks, bulk actions, "Someday" list, natural
  language input, task attachments.
- Habit groups, habit heat map per habit, habit reminders, best-day badges (Home has the numbers).
- Event multi-day, location, attendees, drag to another day; black-day reasons.
- Document OCR, folder PIN, zip share, per-folder meter, sorting.
- Locked note and export-all-notes (markdown, tags and single-note `.md` export are done).
- Sync/data: export one collection, Drive daily backup, data health check, account delete.
- Share target, offline "n changes waiting" chip, iPhone install how-to, onboarding tour.
- Tables on desktop for Khata, Statement and Report; two-column Home and Khata.
- 1/5 minute auto-lock not yet waited out; real microphone and real popup window still untested.
- Firebase keys are still needed for sign-in, two-account isolation and Firestore sync.

---

## 12. Round three: GitHub Pages, palette, notes, budget, heat map, PDF

### Done and checked

**GitHub Pages instead of Netlify.** `vite.config.ts` now uses `base: './'`, so assets load from any
sub-path (`https://USER.github.io/REPO/`). `.github/workflows/deploy.yml` builds on every push to
`main` and publishes `dist` with the official Pages actions. `public/.nojekyll` is added, and
`README.md` has the exact setup steps. Checked: `npm run build` passes, and the built site served from
a sub-path loads `./assets/...` and all hash routes work.

**One source for page titles.** New `src/lib/pages.ts` holds every path, title, subtitle and menu
group. `Layout.tsx` reads its top bar from it and also sets the browser tab title, so the two cannot
say different things.

**Command palette.** `Ctrl+K` (or `Cmd+K`) opens a filterable jump list of every screen. Arrow keys
move, Enter opens, Esc closes. The side-menu search box now opens the same list. Checked in the
browser: the list shows all 18 screens.

**Notes: tags, Markdown, export.** Notes now have up to 8 tags (filter chips above the list, a tag
search, badges on each row), a Markdown-lite preview (headings, bold, italic, inline code, links and
bullet lists; input is escaped first) and **Save .md**. Checked: a note with `#`, `**bold**`,
`*italic*`, a link and a list rendered correctly, saved, and showed its two tag chips.

**Note type change.** `Note.tags` is required, so `store.tsx` fills it for older saves, `backup.ts`
reads it from JSON, and Home quick capture / Self quick note set it.

**Monthly budget.** `settings.monthlyBudget` (Settings → Money). Khata shows spent-this-month (money
given or paid) against the budget, with a red bar when it goes over. Checked: with no budget, Khata
shows the "Set a monthly budget" button.

**Habit heat map.** Habit Insights shows the last 12 weeks for all habits: 84 cells, darker means more
habits done that day, with a legend. Checked in the browser: 89 cells render (84 days + 5 legend
boxes).

**Save as PDF.** Statement and Report have a **Save as PDF** button that calls the existing print
stylesheet, next to the CSV/share button. Screens are marked `no-print`, and each page prints a
`print-only` title and line of context.

### Still open

Everything else in the list above: `Self.tsx`/`Settings.tsx` split, per-item sync merge, FCM push,
multi-account spaces, expense tracker (beyond the budget bar), kanban and drag, habit groups,
event extras, OCR and folder PIN, desktop tables and two-column layouts, share target, onboarding
tour. The last two rounds' untested items (auto-lock wait, real mic, real popup) also stand.

Firebase is still not configured, so sign-in, two-account isolation, Firestore sync and push could
not be tested.

## 13. Next round: board, subtasks, habit groups, event extras, tour, tools

**Task board.** Tasks now has a **Board** view next to Tasks and Routine. Five columns: Overdue,
Today, Next 7 days, Later, Done. Drag a card to another column on a computer, or use the arrow on
the card. Each card shows its steps. Checked in the browser: a new task with one step landed in
Today and showed `0/1 steps`; the move button was present.

**Steps inside a task.** `Task.subtasks` holds small steps with their own tick. They show as
`2/3 steps` on the row and on the board card. Older saves get an empty list from `store.tsx`.

**Bulk actions.** The **Select** chip turns the task rows into a selection list. The bar at the
bottom marks the chosen tasks done, or moves them to the recycle bin with one Undo.

**Habit groups.** A habit can have a group (`Habit.group`). The tracker lists habits by group and
shows the group name under the habit. Insights now has a small 12-week heat map for each habit. The
group field was checked in the habit sheet.

**Event extras.** `CalEvent` now has `endDate`, `location` and `attendees`. The event sheet has
**Ends on**, **Place** and **People** fields; the day list shows the last day, the place and the
people. A multi-day event also shows on each day it covers. The three fields were checked in the
browser.

**Onboarding tour.** `components/Tour.tsx` shows six short pages on first run (localStorage
`cbl:tour-done`). Settings → Tools → **Show the tour** opens it again. Checked: it opened on a fresh
load and Skip closed it.

**Settings → Tools.** Export one list as JSON, a **Check the data** report (unused files, missing
files, repeated ids, empty rows, old bin items, with a button to remove unused files) and the tour
button. Checked: the report opened and showed all five checks.

**Per-item sync merge.** `syncNow` no longer replaces a whole collection. It keeps both sides and
takes the newer copy of each row; habits and routines also join their tick maps. Not tested: no
Firebase keys yet.

**Waiting-changes chip.** The side menu shows `n changes waiting to sync` when any collection changed
after the last sync (`cbl:lastSync`). It only appears when Firebase is configured.

**Install guide.** Settings → App now has short steps for Android, iPhone/iPad and a computer.

`npm run build` passes. Preview: `http://127.0.0.1:4188/`.

Still open: expense tracker beyond the budget bar, documents sort, OCR, folder PIN, zip export,
multi-account spaces, push with the app closed, desktop tables and two-column layouts, share target,
and the `Self.tsx`/`Settings.tsx` file split.

## 14. Review and cleanup, expense tracker, documents, spaces, share, splits

### Review fixes (this round's new code)

**Tasks.** The board arrow now moves a card to the next column, not always "tomorrow";
a dead `id2` copy in `moveTask` is gone and the date map is built once.

**Events.** "Upcoming" and the calendar marks now use `endDate`, so a multi-day event
shows in Upcoming and shades every day it covers.

**Sync.** The counts in `syncNow` use id maps instead of scanning both lists for
every row, so large collections stay fast.

**Dead code cut.** `Self.tsx` no longer carries its own QR helper or kind lists;
`editors.tsx`/`sheets.tsx` own them. Old `window.path`-style leftovers removed.

### Expense tracker

New `expenses` list (`Expense` with out/in, category, amount, date, note), synced and
backed up like the others, with a new `/#/expenses` page: month switch, spent /
received / left, budget progress, totals per category, filter chips (All, Food,
Travel, Bills, Shopping, Health, Home, Other), an editor sheet, and delete into the
recycle bin with Undo. Search and Trash know the new kind.

Checked in the browser: added "Groceries 1,250 PKR" for Food; the page showed
1,250 spent, −1,250 left, and Food at 100 %.

### Documents

- **Sort** by newest, oldest, name or size, with starred files always first.
- **OCR text search**: the search box now also matches text read from a photo, and a
  "Text read" filter shows only files with saved text.
- **Read text from a photo** in the preview, using the same `ocrImage` helper as
  My Self (needs `VITE_OCR_KEY`; without it the sheet says so).
- **Folder PIN**: a folder can get a PIN (Manage → lock). Locked folders show a lock
  on the chip; tapping one asks for the PIN. Unlock lasts for the page load.
- **Download ZIP**: with a folder open, all its files download as one `.zip` built by
  the small store-only builder in `src/lib/files.ts` (no new library).

Checked: sort options and the Text read chip show; the OCR section title is present
in the preview. PIN set/unlock and a real OCR scan need `VITE_OCR_KEY` and a file to
scan, so they stay untested end to end.

### Share target

The manifest now has `share_target` (GET), and `/#/share` accepts the shared title,
text and link whether they arrive before or after the `#`. The page shows the body
and offers **Save as a note**, **Save as a task for today** or **Save as an event for
today**. Checked: `#/share?title=Test Title&text=Hello shared text` showed both lines;
saving as a task landed on the saved screen.

### Spaces

Separate data piles on one device. The main space is the original data and database;
other spaces use `cbl-life-manager--<id>`. Settings → Spaces can add a space, open
one (the app reloads into it) and delete one (main space cannot be deleted).
Checked: created "Family", opened it (active id changed), and switched back to
Main space.

### File splits

- `Self.tsx`: editors, sheets and helpers moved to `components/self/`
  (`editors.tsx`, `sheets.tsx`, `helpers.ts`); the QR helper and the kind lists live
  there now. The OCR sheet uses the shared `ocrImage`.
- `Settings.tsx`: Tools, the data-health check and Spaces moved to
  `components/settings/tools.tsx` (`ToolsCard`, `SpacesCard`, `HealthSheet`).

Checked: Self opens, the QR sheet generates a real QR image, and the OCR sheet
opens with the "no key" note. Settings shows Tools (with `expenses` in the export
list) and Spaces.

### Desktop

At 1200 px and up, documents use a 3-column grid, rows are tighter, and the board
keeps its five columns. `.plain-pre` now has a real style for OCR text and shared
text.

### Not tested

Firebase keys are still missing, so sign-in, two-account sync and per-item merge
stay untested. Push with the app closed needs the Blaze plan. OCR needs a key.
Folder PIN needs a real set-and-open check with a file in the folder.

`npm run build` passes (166 modules). Preview: `http://127.0.0.1:4188/`.

## 15. Round 15 — digest, reminders, receipts, tests

### New on the screens

- **Home — Today at a glance**: events today, tasks still due, and the money left in
  the monthly budget. A backup banner appears when the last file backup is over 14
  days old or has never been made.
- **Khata — reminders**: an entry can hold a phone number. The person sheet then has
  **WhatsApp** and **SMS** buttons. The message is plain text with the balance and the
  promise date. A photo or PDF can go with the WhatsApp message through the phone's
  own share sheet; without file sharing the text opens in WhatsApp and the file is
  attached there. Due dates also fire a browser reminder one day before, on the day,
  one day after and a week after.
- **Expenses — receipt photo**: a photo can be added to an expense, with an optional
  "Read amount" button that uses the OCR key.
- **Search — saved searches and recent items**: a star keeps a search; opening a
  result puts it in a Recent items list.
- **Settings — vault**: "Fingerprint or face" adds device unlock (WebAuthn). The lock
  screen shows the button only when it is on. "Storage" now also shows the number of
  items and files.
- **Settings — Backup**: shows the last file backup and the latest on-phone snapshot.

### Behind the screens

- `src/lib/khata.ts`: one place for balances, due people, the reminder text and the
  WhatsApp and SMS links.
- Every route is now loaded on its own (`React.lazy`). The main file went from 582 kB
  to 335 kB and the chunk warning is gone.
- Vitest is in the project. `npm test` runs 8 smoke tests: money text, repeat dates,
  khata balances and links, and the locked-folder counts.
- `scripts/push-api.mjs` pushes the branch with the GitHub REST API when `git push`
  hangs. It needs `GITHUB_TOKEN`.
- The one-time git and icon scripts are removed; README says where the icons live now.

### Not tested

Device unlock was not tried on a real fingerprint reader; only the code path that
hides the button is visible in a desktop browser without one. OCR still needs
`VITE_OCR_KEY`. The WhatsApp share of an image or PDF was not tried on a phone.

## 16. Round 16 — desktop website shell v2, Drive and sign-in fixes

### Desktop look

- **Calmer page.** Neutral background, cards without heavy shadows, 28px page title,
  the screen's subtitle under it, and the main action on the right of the title bar
  ("Quick add", "New task", "Add entry", "New note" …). The two round icons are gone
  on desktop because the side menu already has Search and My Self.
- **Side menu fits.** Tighter rows, group labels and footer. Settings is pinned above
  the account card, so a 768px-tall laptop screen never hides it. The account card
  shows "Local only" or the signed-in Google name and opens Settings.
- **No floating button on desktop.** Every screen that had one now puts its main
  action in the title bar (`src/lib/pageAction.ts`). The phone keeps the FAB.
- **Two-column dashboards from 1100px.** Home has the main column (Today at a glance,
  reminders, quick capture, Today list, Events & tasks, Habits) beside the side column
  (Daily/Weekly/Monthly, the eight cards, week strip, streaks, routine, banners).
  Khata has the people list beside a sticky balance card. Settings shows its cards in
  two columns. Below 1100px they stay one column.
- **Controls sized for a mouse.** Segmented tabs and wide banner rows are capped in
  width, and buttons inside Settings cards keep their natural width.
- **Phone unchanged.** The two Home columns are `display: contents` under 900px, so the
  APK shell keeps the same single column and gaps.

### Sign-in, Drive and backup fixes

- Settings → Cloud sync no longer shows developer setup text. Without Firebase it
  says cloud is not available on this copy, and the Drive buttons are hidden.
- "Save to Drive" and "Restore" give a real message when cloud is not set up or
  sign-in fails, instead of the old "Connect Google first".
- A Drive backup sets `settings.lastDriveBackupAt`. The Home backup card uses the newer
  of the file backup and the Drive backup, so it clears after a Drive save.
- **Daily Drive backup:** after Google sign-in, a backup is saved automatically when
  the last one is 24 hours old or older. Settings shows the last Drive backup time
  beside the file backup and snapshot times.
- **Redirect fallback:** when a browser or installed app blocks the sign-in popup,
  the app uses a full-page redirect and reads the result on return.
- README sync text now describes the real per-item merge. `desktop-khata-table.png`
  moved to `docs/`.

### Checked

`npm run typecheck`, `npm test` (8/8) and `npm run build` pass. Browser at 1440×900
and 1024×768 on the built site: Home, Khata, Settings and Tasks; the title-bar action
opened Quick add; phone at 390×844 kept the FAB and single column; dark mode checked
on Home; Cloud sync card shows the short user text and no Drive buttons.

### Still not tested

Real Google sign-in, Drive backup/restore and the daily auto backup need the Firebase
and Google Cloud setup (six `VITE_FIREBASE_*` values plus the Drive API and OAuth
consent screen). Popup-to-redirect fallback was not tried on a real iPhone.

## 17. Round 17 — one-screen Home, section tabs and corner side panel

- **Home fits the window on desktop.** From 1100px the Home page is locked to the
  window height, so the page itself never scrolls. The hero is a compact strip; the
  Today list takes the rest of the left column and scrolls inside its own card when
  it has many rows; the right column holds Today at a glance, the eight cards and the
  week strip. Duplicate blocks (Events & tasks, Habits, Streaks, Routine and the
  banner rows) stay on the phone, where the full list is expected.
- **Side panel is a floating card.** The desktop side menu sits in the top-left
  corner with a rounded border, soft shadow and a short list of four sections:
  Daily, Plan, Money and You. Settings and the account card sit below them.
- **Section pages moved to the top bar.** The pages of the open section show as tabs
  under the page title. In Money the tabs are Khata, Expenses, Statement and Monthly
  Report. Sub-pages such as Statement or Habit Insights light the right tab.
- **Phone unchanged.** The side panel and tabs stay hidden under 900px; the bottom
  bar, single column and Home block order are the same as before.
- **Checked:** `npm run typecheck`, `npm test` (8/8) and `npm run build` pass. Browser
  at 1440×900 and 1366×768: Home did not scroll with 18 tasks (the Today list
  scrolled inside its card); Money showed the four tabs, and Statement lit its own
  tab; phone at 390×844 kept the old order, bottom bar and no tabs.

## 18. Round 18 — full-page desktop, dark-mode check and CSS cleanup

- **Side panel fills the height.** The desktop side panel is now a full-height
  floating card (`calc(100dvh - 40px)`) with the footer pinned at the bottom, so the
  left side no longer stops halfway down the page.
- **Pages use the full width.** The app frame grew from 1320px to 1600px and the
  940px cap on `.screen` is gone. Pages other than Home now use all the room beside
  the side panel.
- **Home balances both columns.** The Habits card is back on the desktop, in the
  right column under Today at a glance (hidden on screens shorter than 800px). The
  right column ends level with the Today card, with no inner scrollbar. The empty
  Today state is centred instead of sitting in a tall blank card.
- **Dark-mode check.** Opened the built site in dark mode at 1440×900: Home, the
  side panel, section tabs and the Khata page. Fixed two contrast items: the active
  section tab now uses a brighter surface with a visible border, and small footer or
  label text on the dark panel uses the stronger secondary ink colour. The quick
  capture placeholder and the empty Today text also use the stronger colour in dark
  mode.
- **Code cleanup.** `src/desktop.css` was rewritten as one clean sheet: the old
  duplicate sidebar and top-bar rules are gone. Home's hero, notices, glance card,
  start steps and Today list now use classes instead of inline styles.
- **Checked:** typecheck, tests (8/8) and build pass. Browser: dark mode 1440×900
  (Home, Khata), light mode 1440×900 and 1366×768 (Home, no page scroll, side column
  no overflow), phone 390×844 (same order, bottom bar, no tabs).

## Round 19 — Web-style desktop pages (home, site, phone untouched)
- **Home rail cleaned.** The phone category tiles and their inline panel are hidden
  on desktop (the side panel and section tabs do that job). The duplicate hero
  numbers and ring are hidden; the glance card is the single source of those
  numbers. Streaks stay in the phone "more" list only.
- **Week card shows the chosen day.** On desktop, the week strip shows events and
  tasks for the selected day under the strip (phone keeps its Events & tasks card).
- **Rail fills the height.** Today at a glance, this week and Habits share the free
  height, so the right rail ends level with the Today card with no inner scroll.
  Alerts stay at the bottom of the rail.
- **Website page layouts.** Events and Calendar use two columns on desktop (month
  left, day details right). Lists on Notes, Expenses, Tasks, Search, Events, Trash
  and Calendar turn into card grids instead of one thin row. Notes search is
  capped to a readable width. Documents use an auto-filling 4-column grid.
- **Phone unchanged.** New desktop rules live in min-width media queries. Calendar
  column wrappers use `display: contents` on phone, so its order and spacing stay
  the same.
- **Checked:** typecheck, tests (8/8) and build pass. Browser at 1280×800 and
  1440×900 (Home light/dark, Notes, Events, Calendar split columns, rail overflow 0)
  and phone 390×844 (Home tiles and hero stats still visible, Calendar flow and
  bottom bar unchanged).

## Round 20 — Backup honesty, encrypted exports and tested desktop grids
- **Truthful vault labels.** The Vault is a PIN screen lock, not storage encryption. The
  "ENCRYPTED" badge on My Self is gone; it now reads "PIN ON". Settings says clearly that
  data on the device is not encrypted.
- **Encrypted backup files.** Settings → Export Backup asks for an optional password and
  locks the whole backup (data and files) with PBKDF2-SHA256 + AES-GCM into a
  `web-encrypted` JSON file. Import detects that format and asks for the password. Wrong
  passwords show a clear error; plain web backups and Android exports still import as before.
  Unit tests cover round trip, wrong password and the locked error.
- **Layout fixes from test data.** Loaded sample notes, tasks, events, expenses and
  documents in preview and checked at 1280×800 and 1440×900. Fixed Home habit pills that
  scrolled off the rail (they wrap now) and short screens where the Habits card ignored
  the hide rule and pushed the rail into a scrollbar.
- **Simplified desktop CSS.** Removed unused category-tile, panel and duplicate glance
  rules. Calendar column wrappers stay with `display: contents` on phone so the phone
  order did not change.
- **Checked:** typecheck, tests (10/10) and build pass. Browser with test data at 1280 and
  1440 (Home no page scroll and no rail overflow, Notes/Expenses/Tasks/Search 2-column
  grids, Events and Calendar split views, Documents 4-column grid, no horizontal overflow),
  phone 390×844 order intact, and encrypted export/import UI tested end to end.
