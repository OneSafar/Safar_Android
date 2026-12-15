# Revision Buddy — fix plan (2026-12-15)

Source review: code read of `app/src/main/java/com/safarparmar/app/feature/revisionbuddy/`
against the "Open Revision Buddy → Continue with the next revision" flowchart.
Nothing here has been run on a device yet.

Files involved:

| File | Role |
|---|---|
| `RevisionReminderPolicy.kt` | `Revision` model, `nextRevisionReminder()` (which reminder fires next), timing helpers |
| `RevisionBuddyReminders.kt` | Storage (SharedPreferences + Gson), `save` / `respond` / `deliver`, alarms, notification posting, receiver |
| `RevisionBuddyScreen.kt` | List, editor, detail screens |
| `RevisionTicket.kt` | Ticket UI, `RevisionReminderTimeline` |
| `res/values/revision_buddy.xml` | Strings |
| `test/.../RevisionReminderPolicyTest.kt`, `RevisionTimingTest.kt` | Unit tests |

Stages are ordered by harm. Each stage is shippable alone.

> **Done 2026-12-15 (kept simple, promise-critical only):** 1.1, 1.2, 2.3 (Mark completed
> on heads-up and due notifications), 3.3, P.1, P.2, P.3 (editor notice, no dialog), and
> P.5 as a simple web page: `SAFAR/client/pages/RevisionBuddy.tsx` at `/revision-buddy`
> (sidebar link), stored in browser storage per user, 30-min nudge via "Add to Calendar"
> (.ics with a −30 min alert) plus in-page nudges while open. Not synced with Android.
> Everything else below is still open and optional.

---

## Announcement promises: status

| Promise | Status | Gap |
|---|---|---|
| **Add a revision** (log it so you don't have to remember) | ✅ Met | Home tool card, tablet dashboard and drawer all open it; editor saves subject, topic, date and time. |
| **Get a nudge 30 min before** | ⚠️ Met only when everything is set up | Silently skipped when the revision is saved less than 30 min ahead; nothing fires when notifications are off (permission, in-app toggle or channel), and the editor doesn't warn — it still says "Revision saved". Without exact-alarm permission the nudge can arrive late. See P.1–P.3. |
| **Mark as done** | ✅ Met | Works from the detail screen and the follow-up notifications. Not one tap from the list (P.4, nice-to-have). |
| **Built into the Android app** | ✅ Met | — |
| **iPhone users can use the web version** | ❌ Not met | No Revision Buddy on the website at all (searched `SAFAR/client` and `SAFAR_2`; only the study-planner revision screens exist). Revisions are stored only on the phone, so there's no shared data a web version could show. See P.5. |

### P.1 Warn when no reminders will fire (editor)
In `RevisionEditor`, before saving, check notification permission,
`notificationsEnabled` and `channelAllowed()` (already exposed on
`RevisionBuddyReminders`). If any is off, show an inline notice above Save
("Reminders are off — you won't get the 30-minute nudge") with the same fix button as
the list banner (see 3.5). Saving stays allowed. After save, the snackbar says
"Saved — reminders are off" instead of "Revision saved".

### P.2 Say when the 30-minute nudge is skipped
If `at − 30 min < now`, show under the time picker:
"Less than 30 minutes away — you'll get one reminder at <time>." (Pairs with 3.4.)

### P.3 Ask for exact alarms at the right moment
The "Allow timely reminders" banner only shows on the list. On the first save when
`exactAlarmsAllowed()` is false, show a one-time dialog explaining that without it the
nudge may be late, with a button to `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`. Also
consider an OEM battery-optimisation hint (Xiaomi/Oppo/Vivo kill alarms) on the same
dialog, linking to `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` only if Play policy
allows it for this use — otherwise a help link.

### P.4 (nice-to-have) Mark done from the list
A check button on each pending row/ticket calling `respond(id, COMPLETE)` with the same
snackbar. Keeps "mark it off in the app" to one tap.

### P.5 Web version for iPhone users (decision needed, largest gap)
The announcement promises something that doesn't exist. Two ways out:

1. **Fix the announcement** (fast): say "Android app now; web version coming soon".
2. **Build it** (needs Stage 4 server sync first):
   - Backend: `revision-buddy` collection + CRUD routes in `SAFAR/server` (owner,
     subject, topic, scheduledAt, completedAt, remindLaterAt, updatedAt).
   - Android: switch `RevisionBuddyReminders` storage to sync with those routes
     (local-first, keep alarms local).
   - Web: Revision Buddy page in `SAFAR/client` — add, list (Pending/Completed),
     mark done, new time.
   - Nudges on iPhone: web push only works for a PWA added to the Home Screen
     (iOS 16.4+). Either ship that, or send the 30-min nudge by email/WhatsApp from
     the server. Without one of these, iPhone users can log and mark revisions but get
     **no** nudge — the announcement should say so.

Recommend option 1 now, option 2 as its own spec after Stage 4.

---

## Stage 1 — Real bugs (ship first)

### 1.1 Snooze can pull a revision earlier

**Problem.** `respond(LATER)` sets `remindLaterAt = now + 30 min` no matter when the
revision is. The detail screen shows "Later options" for every pending revision,
including upcoming ones. Snoozing a 5 PM revision at 2 PM moves it to 2:30 PM, and
`nextRevisionReminder()` then drops the heads-up and due reminders (the
`remindLaterAt` branch only has FOLLOW_UP + RETRY). The student gets "Have you
completed…?" hours early.

**Fix (both parts):**

1. `RevisionBuddyScreen.kt` → `RevisionDetail`: show the "Later options" menu only
   when `revisionTiming(row, detailNow) == EXPIRED` or `detailNow >= row.scheduledAt`.
   For an upcoming revision show just "Mark completed" and a plain "Change time"
   button (calls `onEdit`).
2. `RevisionBuddyReminders.respond(LATER)`: guard on the server side of the logic too,
   so a stale notification action can't do it either:
   `if (now < (old.remindLaterAt ?: old.scheduledAt)) return@withLock`
   (snoozing something not yet due is a no-op). The notification only offers LATER on
   FOLLOW_UP/RETRY, which are always after the due time, so normal use is unaffected.

**Tests (`RevisionReminderPolicyTest` or a new `RevisionRespondTest` with a fake store):**
- snoozing before the due time leaves `scheduledAt`, `remindLaterAt == null` and the
  heads-up/due reminders unchanged;
- snoozing after the due time still works as today.

### 1.2 "New time" notification button opens the wrong revision

**Problem.** `RevisionBuddyReminders.post()` (≈ line 215) builds the action with
`PendingIntent.getActivity(context, 0, …, FLAG_UPDATE_CURRENT)`. The intent has the
same component and no data, so Android treats every revision's intent as equal; each
new post overwrites the extras. With two follow-ups visible, "New time" on the older
one edits the newer revision.

**Fix.** Give each revision its own request code, the same way
`SafarNotificationManager.buildNotification` does for the content tap:

```kotlin
PendingIntent.getActivity(context, "$link?edit=true".hashCode(), …)
```

(Optionally also `setData(Uri.parse("$link?edit=true"))` on the intent for extra
safety — but check `MainActivity` doesn't treat data as an external link first.)

**Manual check.** Create two revisions 1 minute apart, wait for both follow-ups, tap
"New time" on the first → editor must show the first revision's topic.

---

## Stage 2 — Match the flowchart

### 2.1 "No reply" should keep reminding (decision needed)

**Today.** HEADS_UP → DUE → FOLLOW_UP (+30) → RETRY (+60) → silence. The test
`deliveredRetryStopsAutomaticNudgesUntilStudentResponds` locks this in. The flowchart's
"No reply" branch goes to "Keep pending / Remind later" and loops.

**Recommended (bounded loop, not endless nagging):**
- After RETRY with no reply, treat it like an automatic "Remind later": start a new
  cycle with `remindLaterAt = now + 60 min`.
- Cap automatic loops at **3** per revision, and never fire between 22:00 and 07:00
  (push to 07:00 instead). After the cap, stop and leave it as Expired.
- Add `autoSnoozes: Int = 0` to `Revision`. Increment on automatic snooze, reset to 0
  on manual LATER or `save()`.

**Where.** In `deliver()`, after posting a RETRY, if `autoSnoozes < 3` write the
auto-snoozed copy instead of only `handledThrough`, then `arm()`. Keep
`nextRevisionReminder()` pure; add a small `autoSnooze(row, now): Revision?` helper
next to it so it's unit-testable.

**Tests.** Update `deliveredRetryStopsAutomaticNudgesUntilStudentResponds` → it should
now stop only after the 3rd loop; add quiet-hours test.

> If you'd rather keep the current "stop after two follow-ups" behaviour, skip 2.1 and
> update the flowchart instead. Either way, the code and the diagram should agree.

### 2.2 Snoozed reminder should say "time to revise", not "have you completed?"

After "Keep pending", the flowchart returns to **Revision time arrives**. Today the
snoozed reminder reuses the FOLLOW_UP text.

**Fix.** In `nextRevisionReminder()`, the `remindLaterAt` branch becomes
`DUE at later`, `FOLLOW_UP at later + 30`. In `post()`, the DUE body stays
`revision_buddy_notice_due`. This also gives 2.3 a single place to add buttons.

Check `handledThrough` ordinals still work: `HEADS_UP(0) DUE(1) FOLLOW_UP(2) RETRY(3)`
— the snoozed list is DUE then FOLLOW_UP, still ascending, fine. Update
`remindLaterReplacesTheOriginalScheduleReminders`.

### 2.3 "Mark completed" on the due notification

Flowchart: "Can mark it as completed anytime". Today HEADS_UP and DUE have no buttons.

**Fix.** In `post()`, give DUE one action: "Mark completed" (the COMPLETE broadcast).
Keep HEADS_UP button-free (it's before the revision). Keep the 3-button set for
FOLLOW_UP/RETRY.

### 2.4 "Show next revision" after completing from a notification

Today the "Next · X" card only appears on the detail screen after completing there.

**Fix.** In `respond(COMPLETE)`, when the call came from the notification (add a
`fromNotification: Boolean` param, true from the receiver), post one quiet,
auto-cancelling notification on the same tag:
"Great job! Next: Science at 7 PM" or "All revisions completed".
Use `nextUpcomingRevision(rows, now)` (upcoming only) for the next item.

### 2.5 Next-revision text: include time, skip expired

`RevisionDetail` picks `next` from all pending rows, including expired ones, and the
string has no time.

**Fix.**
- `next = nextUpcomingRevision(rows.filter { it.id != row.id }, detailNow)`.
- Change `revision_buddy_next` to `Next: %1$s at %2$s` and pass the localized time of
  `remindLaterAt ?: scheduledAt`.

### 2.6 "Update progress" (decision needed)

Today completion only sets `completedAt`. The flowchart says "Update progress".
Options, cheapest first:
1. Treat the Completed tab counts as "progress" and just relabel the flowchart.
2. Add a "This week: N revisions done" line at the top of the Pending tab.
3. Feed completions into Nishtha streaks / the study planner (needs a cross-feature
   contract — out of scope for this plan).

Recommend option 2.

---

## Stage 3 — Housekeeping

### 3.1 Delete a revision
No way to remove a wrong/duplicate revision.
- `RevisionBuddyReminders.delete(id)`: under the mutex, `cancel(row)` then write the list
  without it.
- Detail screen: overflow "Delete" with a confirm dialog; list: no swipe for now.
- Snackbar "Revision deleted" with Undo (re-`save` the old row with the same id if it's
  still in the future; otherwise just restore it to the list).

### 3.2 Expired revisions pile up
- Pending tab: group expired ones in a collapsible "Missed (N)" section below upcoming
  ones, so the "Up next" ticket stays at the top.
- Each missed row gets a quick "New time" action.
- No auto-deletion.

### 3.3 Editor opens at the original time after a snooze
`RevisionEditor` uses `original.scheduledAt`. Use
`original.remindLaterAt ?: original.scheduledAt`, and if that's already past, default to
now + 1 hour rounded to the next 5 minutes.

### 3.4 Timeline shows a heads-up that will never fire
`RevisionReminderTimeline` always shows `at − 30 min`. Pass `now` in and, when
`at − 30 min < now`, dim that step and label it "Skipped" (new string).

### 3.5 Three identical "Enable notifications" banners
Collapse into one banner that names the actual problem, checked in this order:
1. system permission missing → "Allow notifications" (opens the requester);
2. in-app setting off → "Turn on Safar notifications";
3. Study-reminders channel blocked → "Turn on Study reminders" (opens channel settings).
Exact-alarm banner stays separate.

---

## Stage 4 — Data durability (decision needed, larger)

Revisions live only in `SharedPreferences("revision_buddy")`. Reinstalling or changing
phones loses them.

- **Minimum:** make sure `revision_buddy.xml` prefs are included in Android Auto Backup
  (check `backup_rules.xml` / `data_extraction_rules.xml`), so Google backup restores
  them. Alarms come back via the existing `MY_PACKAGE_REPLACED` / `BOOT_COMPLETED`
  `reconcile()` path.
- **Later:** server sync (needs a backend route; separate spec).

Also, before adding `autoSnoozes` (2.1): Gson skips Kotlin defaults when a field is
missing from stored JSON, so old rows will read `autoSnoozes = 0` (fine). But keep this
in mind for any future non-nullable `String` field — it would read as `null`.

---

## Order and sizing

| Stage | Items | Size | Needs a decision? |
|---|---|---|---|
| P | P.1, P.2, P.3 | small | no |
| P | P.4 | small | no |
| P | P.5 web version | large | yes: fix wording vs. build |
| 1 | 1.1, 1.2 | small | no |
| 2 | 2.2, 2.3, 2.5 | small | no |
| 2 | 2.1, 2.4 | medium | 2.1: loop vs. stop |
| 2 | 2.6 | small (option 2) | yes |
| 3 | 3.1–3.5 | medium | no |
| 4 | backup | small | sync: yes |

## On-device test pass (after Stage 1 + 2)

1. Add revision 35 min ahead → heads-up at −30, due at 0, follow-up at +30.
2. On the due notification, tap "Mark completed" → notification cleared, "Next…" notice shown.
3. Ignore everything → follow-up, retry, then the auto-loop (if 2.1 is chosen) stops after 3.
4. On a follow-up, tap "Remind in 30 min" → "time to revise" 30 min later.
5. Two follow-ups visible → "New time" on each opens the right revision.
6. Open an upcoming revision's detail screen → no snooze option.
7. Reboot during a pending cycle → the latest missed reminder arrives once.
