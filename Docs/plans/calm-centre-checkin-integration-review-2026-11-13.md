# Calm Centre ↔ Emotional Check-in: plan review and improved plan

Date: 2026-11-13
Reviewed plan: `~/.gemini/antigravity/brain/39432b0a-…/calm_centre_emotional_checkin_integration_plan.md`
Code checked: `Safar_Android_v4` (working tree, not committed) and backend `SAFAR/server/routes/moods.ts`.
Device checked: ZA222QNQ7D, English locale. Nothing was saved and no mood entry was created.

---

## 1. Verdict

**The idea is right, but the plan should not be built as written.**

Linking a hard check-in to a short calming practice is worth doing, and most of the parts already exist. The plan, though:

- treats things that already exist as new work, and misses the bugs in that existing link, which are the real problem today;
- adds a "how do you feel now?" step that offers **only positive answers** and **saves them as a second mood check-in**, which would corrupt mood history, analytics and snapshots;
- has **no handling at all for a student who is in real distress** (no helpline, no "I feel worse" path), even though the app already has Tele-MANAS copy and a dial intent;
- asks for things the code can't do as described: a `BALANCED` breathing technique and "Energizing" or "Gratitude" practices don't exist, and "Return to Check-in" can't work because Calm Centre is a top-level route that clears the back stack;
- leaves Calm Centre entirely in English for Hindi and Hinglish users;
- adds no way to measure whether the link helps anyone.

A smaller plan works better. Fix the existing link first: pass the recommendation through, make Back return to the check-in, and keep the student's draft. Then add one optional, honest step after saving, and only for difficult moods. Treat safety as a requirement, not a polish item.

---

## 2. What already exists (the plan describes most of it as new)

| Plan says "add" | Already in code |
|---|---|
| `calmCentreWithPractice()` route builder | `ui/navigation/Routes.kt:66` (practice only, no autoStart) |
| `practice` nav argument → `DhyanScreen` → `CalmCentreFlow` | `SafarNavGraph.kt:750-768`, `DhyanScreen.kt:657-665` |
| Mood → practice mapping | `CheckInScreen.kt:382-390` (Anxious→GROUND, Sad→KINDNESS, Tired→REST, else BREATHE) |
| Inline recommendation card shown before saving | `CheckInCalmCard`, `CheckInScreen.kt:391-395, 850-930`. **Live on device** (tested with Anxious: shows "Come back to here") |
| Calm link in the History view | `CheckInCalmHistoryCard`, `CheckInScreen.kt:462-465, 933-991` |
| Completion screen with a "Check in again" option | `CalmComplete`, `CalmCentreScreen.kt:316-333` |

So the real job is to **repair and finish** this link, not build a new one.

---

## 3. Major problems, with evidence

### 3.1 Navigation (the biggest user-facing break today, confirmed on device)

1. **The recommendation is lost on the way.** On the check-in, Anxious shows "Come back to here" (Grounding). After a tap, Calm Centre's "For this moment" card shows **"Find your rhythm · Gentle breathing"**. The cause: `CalmCentreScreen.kt:97` computes `recommendation` only from Calm's own `mood`/`intention` (both null, so `OKAY`/`RESET` → BREATHE). `initialPractice` only sets `practice` (`:92`) and `page = 3` (`:87`), and the catalogue never reads it (`CalmCatalogue.kt:35-36`).
2. **Back leads into a questionnaire the student never started.** Device test: from the catalogue, Back goes to "3 of 3 · A little time, just for you", then 2 of 3, 1 of 3, then the Deep breaths tab, then Home. That's **five presses, and none of them returns to the check-in.** The cause: `goBack` at `CalmCentreScreen.kt:100` does `page - 1` from 3, and `onExit` switches to the Dhyan tab (`DhyanScreen.kt:661`).
3. **"Return to Check-in" can't work as the plan describes.** `Routes.CALM_CENTRE` is in `topLevelDestinations` (`SafarNavGraph.kt:120`), so `navigate()` runs `popUpTo(HOME)` (`:144-147`). Nishtha is removed from the back stack the moment Calm opens.
4. **The unsaved check-in is lost.** The draft state uses plain `remember` (`CheckInScreen.kt:252-258`). Because the route is popped (point 3), a student who taps the pre-save card loses the mood, intensity, note and tags they entered. Tapping "Try this" before saving is the most natural flow, so this is the path the plan pushes students onto.
5. **A new practice can be ignored when Calm is already open.** `page` and `practice` are `rememberSaveable`, set once at first composition (`CalmCentreScreen.kt:87,92`). With `launchSingleTop`, reopening `calm_centre?practice=X` while a Calm entry is already on the stack can keep the old page and practice. This is a likely risk; check it during the fix.

### 3.2 Wrong assumptions in the mood-to-practice table

- `CalmBreathTechnique` has only `GENTLE, BELLY, BOX, LONG_EXHALE` (`CalmBreathTechnique.kt:8-11`). There is **no `BALANCED`** and no "energizing" breath.
- There is **no gratitude practice.** KINDNESS cues are self-compassion lines ("Notice how you feel. You do not have to change it.", `CalmPractice.kt:63-66`), which don't fit Happy.
- **Angry → BOX (4-4-4-4 with holds) conflicts with the app's own design.** Calm defaults to GENTLE with "No breath holds" (`CalmPractice.kt:22`), and the session already warns "Prefer no holds?" (`CalmImmersiveSession.kt:89`). For an upset student, a longer exhale with no holds is the safer default (`LONG_EXHALE` or `GENTLE`).
- The table's "Clinical Rationale" column and the phrase "clinically and intuitively appropriate" are **claims the app can't support.** Keep that wording out of the UI and the code comments.
- The plan **ignores intensity.** Anxious at 1/5 and at 5/5 get the same treatment. Intensity is the strongest signal available (`CheckInScreen.kt:438`).

### 3.3 Data and migration risks

- **The reflection would be saved as a second mood.** "Log to Nishtha" would mean another `POST /moods`. The server then (`SAFAR/server/routes/moods.ts:53-67`):
  - inserts a mood row with a free-text mood like "Calmer", which is not one of the 9 moods, so it shows the 😊 fallback (`CheckInScreen.kt:738-743`);
  - inserts a `moodSnapshots` row with `mood_score = intensity` and `pre_study_mood = "Calmer"`.

  This makes mood distribution, average scores and the History view all wrong. A post-practice feeling is a different kind of data and needs its own record (or nothing, in v1).
- **Saved mood names depend on the app language.** The client sends the *displayed label* (`CheckInScreen.kt:254, 437`), so Hindi users store `चिंतित` and Hinglish users store `chintit` (`values-b+hi+Latn/generated_strings.xml:92`). Anything that maps from **stored** history fails for those users. That includes the plan's "Calm → chip in HistoryMoodRow". `moodEmoji()` (`CheckInScreen.kt:738`) and `DashboardScreen.kt:1037` already fail this way. Don't build history chips until mood keys are stable; fixing that is a separate data migration.
- **Intensity is stored as `mood_score`** (`moods.ts:60`), so "Anxious 5/5" counts as a *high* mood score. This bug already exists, but it matters for any future before/after comparison. Don't build an "improvement" metric on top of `mood_score`.

### 3.4 Missing states

- **Save failure or offline.** `createMood` is online-only (`NishthaRepositoryImpl.kt:27-34`). On error there's only a toast (`CheckInScreen.kt:291-295`). The plan's sheet runs on `checkInSuccess`, so **an offline, distressed student gets an error toast and no calm offer.** Calm Centre itself is fully offline (canvas plus local timers), so it can still be offered.
- **Practice left early.** "Choose another practice" or Back mid-session has no end state, and the plan doesn't say whether that counts as a session.
- **Repeat check-ins.** Nothing stops the sheet from showing on every save. The backend allows many check-ins per day (`moods.ts:46-51`).
- **App backgrounded mid-session.** It already pauses (`CalmCentreScreen.kt:282-288`), which is good. With auto-start, the student comes back to a paused session with no context. That's acceptable if the "ready" state is clear.

### 3.5 Safety for distressed students (missing from the plan)

- **No helpline route.** The app already has `support_call_telemanas`, `support_crisis_banner_*` and `support_emergency_notice` in English and Hindi, plus `Intent.ACTION_DIAL tel:14416` (`ui/support/SupportScreen.kt:216-246`). The plan never shows them, even for Sad or Anxious at 5/5.
- **The Support screen can't be reached.** `SupportScreen` has no `composable(Routes.SUPPORT)` entry in `SafarNavGraph`, so its Tele-MANAS button can't be opened today. Register it before Stage 1.
- **Only positive answers.** Calmer, Grounded, Refreshed and At ease are the only options. A student who feels the same or worse has nothing to pick, which tells them the practice "should" have worked. This over-promises and is the most important wording fix.
- **Pressure to act.** A "Celebrate your calm" sheet after every save, including Happy, nags. For a distressed student, a sheet with a large primary button reads as pressure. It must be easy to dismiss, never a hard block, and shown at most once per check-in.
- **Auto-play on arrival.** Landing in a running timer and animation without choosing to start takes away the student's control. It also clashes with TalkBack and reduced-motion users (`LocalMotionPolicy` is honoured by the artwork but not by "playing"). Land on a ready, paused session instead: one tap to begin is still one tap.
- **Copy limits.** No "fix", "cure", "therapy" or "clinical" in user-facing text. "2 minutes" is fine; "reset your mind" over-promises. Keep the "Every practice is optional" tone already in `CalmCatalogue.kt:94`.
- **No note scanning.** Don't keyword-scan notes for crisis words in this feature. Use only what the student explicitly chose (mood plus intensity). Note scanning brings privacy, false-positive and false-negative risks and is a separate decision.

### 3.6 Localization

- **Calm Centre has zero `stringResource` calls** (all 10 files in `ui/calmcentre/`). Every title, cue, button and practice name is hard-coded English (for example `CalmPractice.kt:7-26, 58-80`, `CalmCentreScreen.kt:113, 169-176, 322-330`). Under the plan, a Hindi user taps a Hindi sheet and lands in an English practice.
- Hard-coded English **inside the check-in** too: `"MOMENT OF CALM"` (`CheckInScreen.kt:890`), `"2 mins"` (`:904`), `"Take a 2-min pause to center your mind"` (`:978`), `"Open →"` (`:984`), `"Due to:"` (`:707`).
- Problems with the proposed strings:
  - `calm_feeling_calmer = "शांत"` duplicates `mood_calm` (`values-hi/strings.xml:` "शांत") and the Hindi Calm Centre name `nav_calm_centre = "शांत केंद्र"`.
  - In Hinglish, "Calmer" becomes "Calm", which loses the comparison.
  - "सहेज लिया गया" doesn't match the app's existing "चेक-इन सेव हो गया!" (`values-hi/strings.xml:2159`).
  - "Feeling %1$s?" would need a gendered verb in Hindi (कर रहे/रही हैं). Use a neutral form: "आपने चुना: %1$s".
  - "Exercise" sounds clinical. Use "practice" / "अभ्यास".

### 3.7 Analytics

- **Calm sessions aren't tracked at all.** Dhyan breathing calls `trackCompletedSession` → `POST achievements/dhyan-session` (`DhyanViewModel.kt:52-55`, `HomeApi.kt:44`), but `CalmCentreFlow` never does. The request already has a `source` field (`HomeRepository.kt:73`).
- The plan defines no success metric, so nobody will know whether students accept the offer, finish, or feel better. Mood is sensitive health data, so events should carry categories and counts only, never notes.

### 3.8 Accessibility

- The inline card and the History card are clickable `Box`es with no `Role.Button` or merged description (`CheckInScreen.kt:866, 948`). Mood tiles have no `selected`/role semantics (`:816-820`). The plan adds more of the same.
- A bottom sheet needs focus moved to its title, a dismiss action TalkBack can reach, and swipe-to-dismiss.
- The Toast on save (`:281`) is easy to miss with TalkBack. Use an announced, inline success line.
- Calm's own a11y is decent: live-region cues (`CalmImmersiveSession.kt:68`), 48 dp targets, heading semantics. Keep it.

### 3.9 Verification gaps in the plan

- The manual steps save real check-ins to whatever backend the build points at. That changes streaks and snapshots (`moods.ts:69-91`). Use a dev backend or a test account.
- No test for back-stack behaviour, draft survival, Hindi rendering, offline, or TalkBack.

---

## 4. Improved plan

**Principles:** Students choose; nothing auto-plays or blocks. Offer help, don't push it. Be honest about what a 2-minute practice can do. Always have a route to a human for the hardest moods. Keep the link offline-safe. Never change stored mood data as a side effect.

### Stage 0: Repair the existing link (bug fixes, no new UI)

**0.1 One shared mapping, in one place.**
- New `ui/calmcentre/CalmCheckInMapping.kt`:
  `internal fun calmSuggestionFor(moodKey: CheckInMoodKey, intensity: Int): CalmSuggestion`
  - `CalmSuggestion(practice, technique, isDifficult: Boolean, showSupport: Boolean)`.
  - `CheckInMoodKey` is an enum of the 9 moods, built from `MoodOption.labelRes` and **never from the stored string**.
- Mapping:
  - Anxious → GROUND
  - Sad → KINDNESS
  - Tired → REST
  - Angry → BREATHE + `LONG_EXHALE` (no holds)
  - Neutral, Calm, Happy, Motivated, Excited → BREATHE + `GENTLE`
  - `isDifficult` = Anxious, Sad, Angry, Tired
  - `showSupport` = (Sad or Anxious) and intensity ≥ 4
- Remove the inline `when` at `CheckInScreen.kt:382-390`.
- **Accept when:** `CalmCheckInMappingTest` covers all 9 moods × intensities 1 and 5, and no `CalmBreathTechnique` without breath holds is ever paired with Angry or Anxious.

**0.2 Pass the suggestion through.**
- `Routes.calmCentreWithPractice(practice, technique: String? = null, source: String? = null)`.
- Add nullable `technique` and `source` nav args at `SafarNavGraph.kt:750-758`.
- `DhyanScreen` gets `initialCalmTechnique` and `calmSource` and forwards them.
- In `CalmCentreFlow`, when `initialPractice != null`, build `recommendation` from it (with a check-in-specific reason string) instead of `recommendCalmPractice(OKAY, RESET)` (`CalmCentreScreen.kt:97`), and set `technique`.
- **Accept when:** the device test in section 5 (step 2) shows the same practice title on the check-in card and on Calm's "For this moment" card.

**0.3 Back returns to where the student came from.**
- Add `entry: CalmEntry` (`BROWSE` or `CHECK_IN`) to `CalmCentreFlow`.
- With `CHECK_IN`, `goBack` from pages 3, 4 or 5 calls `onExit()`. The questionnaire (pages 0–2) is reachable only through "Find my recommendation".
- **Back stack:** Calm opened from the check-in must be a **child** of the check-in, not a top-level destination. Choose one:
  - **(Recommended)** Add a child route `Routes.CALM_PRACTICE = "calm_practice?practice=&technique=&source="` (not in `topLevelDestinations`). It renders `CalmCentreFlow` in a plain scaffold (no Dhyan tabs or drawer) with `onExit = safeBack`. That keeps the student in a focused, quiet surface.
  - Or: special-case `source=checkin` in `navigate()` so it pushes without `popUpTo(HOME)`. This is less clean because the Dhyan tab UI still appears.
- **Accept when:** from the check-in, open Calm and press system Back once on the catalogue. The check-in is showing, with the same tab.

**0.4 Keep the draft.**
- Move the check-in draft (`selectedMood` index, `intensity`, `note`, `causedBy`, `selectedTags`) into `NishthaViewModel` (backed by `SavedStateHandle`), or at least `rememberSaveable`.
- Clear it only on save success (existing `CheckInScreen.kt:279-289`).
- **Accept when:** select Anxious at 4/5 with the note "test", open the Calm card, go Back, and everything is still filled in. The same holds after "Don't keep activities" is turned on.

**0.5 Localise Calm Centre** (needed before any new entry point sends Hindi users there).
- Move every user-facing string in `ui/calmcentre/*` into `values/strings.xml` (prefix `calm_`) with `values-hi` and `values-b+hi+Latn`.
- Enums keep stable IDs plus `@StringRes` fields (for example `CalmPractice(@StringRes titleRes, …)`).
- Also convert the hard-coded strings at `CheckInScreen.kt:707, 890, 904, 978, 984`.
- Hindi review rules: gender-neutral phrasing, the same "सेव" register as existing strings, "अभ्यास" not "एक्सरसाइज़".
- **Accept when:** with the app language set to हिन्दी and to Hinglish, no English appears from the check-in through the Calm session and the completion screen, except the brand name if that's intended.

### Stage 1: One honest step after saving (difficult moods only)

**1.1 After a save, replace the Toast with an inline confirmation in the page** (not a modal):
- Line 1, always: "Check-in saved." Announced with `liveRegion = Polite`.
- If `isDifficult`, add an optional card below it: "**A 2-minute pause, if you'd like.** [practice title] · 2 min", with **[Start]** and **[Not now]**. Neutral wording, no mood restated, no promise.
- If `showSupport`, add one quiet line in the same card: "If things feel like too much right now, you can talk to someone: **Call Tele-MANAS (14416)** · free, 24/7." Reuse `support_call_telemanas` and the `ACTION_DIAL` intent (no CALL_PHONE permission). Also add a link to `Routes.SUPPORT`.
- For non-difficult moods: just the saved line, no offer. The existing pre-save card stays available for anyone who wants it.
- The card dismisses itself on [Not now], on any new mood selection, or when the student leaves the screen. Show it once per save.

**1.2 Offline or failed save.** On `checkInError`, keep the draft, show the error inline, and **still show the difficult-mood card and support line**, because Calm works offline. Copy: "Couldn't save just now. Your entry is still here."

**1.3 Arriving from the card lands in the session, ready but not playing.**
- Pass `start=ready`, so `CalmCentreFlow` opens on page 4 with `playing = false`, `elapsed = 0`.
- The existing "Resume practice" button needs a "Begin" label when `elapsed == 0`, plus a short line: "Start whenever you're ready. You can stop at any time."
- No auto-play. Reduced-motion and TalkBack users then get a calm, focusable screen.

**Accept when:**
- Sad 5/5 save → saved line, Kindness card and Tele-MANAS line. Tapping the number opens the dialer prefilled with 14416 without placing a call.
- Happy 3/5 save → saved line only.
- Airplane mode + Anxious 4/5 save → error, draft kept, Grounding card still offered, practice runs.
- [Start] → session page paused on "Begin". Back once → check-in.

### Stage 2: Completion that doesn't over-promise

**2.1 In `CalmComplete`, when `entry == CHECK_IN`,** ask "How are you feeling now?" with **neutral, two-sided, optional** choices: *A bit better* · *About the same* · *Worse*, and an obvious "Skip".
- *A bit better* → "Glad it helped a little." → [Back to my check-in] (calls `onExit`).
- *About the same* → "That's okay. Some moments need more than a pause." → [Try a different practice] · [Back to my check-in].
- *Worse* → "Thank you for telling us. You don't have to handle this alone." → Tele-MANAS line (always shown for *Worse*, whatever the mood or intensity) + [Talk to a volunteer] (`Routes.SUPPORT`) + [Back to my check-in].

**2.2 Don't save this as a mood.** v1 keeps it in memory and in analytics only (Stage 3). If a before/after view is wanted later, add a separate server record (`calm_sessions`: `practice`, `technique`, `minutes`, `source`, `pre_mood_key`, `pre_intensity`, `post_feeling`, `completed`). Never use `POST /moods` or `mood_score`.

**Accept when:** none of the three answers creates a row in `moods` or `moodSnapshots` (check on the dev DB), and *Worse* always shows the helpline.

### Stage 3: Measurement

- On completion (and on early exit after ≥ 30 s), call `homeRepository.trackDhyanSession(minutes, source = "calm_centre_checkin" | "calm_centre")` from a small `CalmCentreViewModel`. This reuses the existing endpoint, which already takes `source`. Confirm the server keeps `source`; if it doesn't, that's a one-line backend change.
- **Optional:** a later `calm_sessions` endpoint (Stage 2.2) for counts of offers shown, started, completed and the reflection answer. Store **mood category + intensity only**, never notes. Send these offline-first (queue in Room like Kavach analytics) so offline sessions still count.
- **Success metric to watch:** the share of difficult-mood check-ins where [Start] is tapped, the completion rate, and the reflection split. **Guardrail:** the *Worse* rate. If it's high for one practice, change that mapping.

### Out of scope for this work (separate tasks)

- **Stable mood keys.** Send an English `mood_key` alongside the label, then backfill or alias Hindi and Hinglish rows server-side. That fixes `moodEmoji`, the Dashboard and history mapping.
- The `mood_score = intensity` meaning bug in `moods.ts:60`.
- History-row "Calm →" chips. Do these only after stable mood keys exist.
- Any note-text crisis detection.

---

## 5. On-device verification script (dev backend or test account)

1. **Language: English.** Nishtha → Check-in → Anxious → slide to 4/5 → the pre-save card says "Come back to here".
2. Tap the card → Calm's "For this moment" card says **"Come back to here"**, not "Find your rhythm". System Back **once** → check-in with Anxious 4/5 still selected.
3. Save → "Check-in saved." line, the Grounding card, and the Tele-MANAS line (Anxious at ≥4 meets `showSupport`). [Not now] hides the card. Repeat with Anxious 2/5 → card shown, no Tele-MANAS line.
4. Sad 5/5 → save → Kindness card **and** the Tele-MANAS line. Tap the number → the dialer opens prefilled with 14416 and no call is placed.
5. [Start] → session page paused on "Begin". TalkBack on: focus lands on the title, and the Begin button reads as a button.
6. Begin, let it finish (or use the 1-min option) → completion with the three choices plus Skip. Choose *Worse* → helpline and volunteer link appear. Back to my check-in → Nishtha, one tap.
7. Turn on airplane mode → Angry 3/5 → save → inline error, draft kept, Longer-exhale card still offered, and the practice runs.
8. **Language: हिन्दी, then Hinglish.** Repeat steps 1–6 → no English text anywhere in the flow.
9. Developer options → *Don't keep activities* → repeat step 2 → the draft survives.
10. Dev DB → only the explicit saves created `moods` rows. Calm reflections created none.
11. Happy 3/5 → save → saved line only, no offer.

**Automated:**
- `CalmCheckInMappingTest`
- a route round-trip test for the new args
- a `CalmCentreFlow` Compose test: `entry = CHECK_IN` + Back on pages 3/4/5 calls `onExit`, and "ready" starts with `playing = false`
- extend `CalmCentreJourneyTest` for the reflection branches
- a `values-hi` / `values-b+hi+Latn` key-parity check

Commands:
`./gradlew :app:testProdDebugUnitTest --tests "com.safarparmar.app.ui.calmcentre.*" --tests "com.safarparmar.app.ui.dhyan.*"`
`./gradlew :app:connectedProdDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.safarparmar.app.ui.calmcentre.CalmCentreJourneyTest`

---

## 6. Suggested order and size

| Stage | Size | Ships alone? |
|---|---|---|
| 0.1–0.4 link repair | S–M | Yes. Fixes today's broken flow |
| 0.5 Calm localisation | M (mostly strings) | Yes. Needed before Stage 1 for Hindi users |
| 1 post-save step + offline + ready state | M | Yes |
| 2 honest completion | S | Yes, after 0.3 |
| 3 tracking | S (reuse endpoint) | Yes |
