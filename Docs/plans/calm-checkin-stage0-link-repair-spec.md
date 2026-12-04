# Stage 0 spec: repair the Check-in → Calm Centre link

Date: 2026-11-13 · Parent: [calm-centre-checkin-integration-review-2026-11-13.md](calm-centre-checkin-integration-review-2026-11-13.md)
Scope: Android only (`Safar_Android_v4`). No backend change, no new UI surfaces, and no change to what is stored in `moods`.

## Goal

When a student taps the Calm card on the check-in:

1. Calm Centre features **the same practice** the card named.
2. **One Back** returns them to the check-in.
3. Everything they had entered (mood, intensity, note, tags) is **still there**.
4. The whole path appears in their app language.

The Browse entry points (drawer, All Tools, Dhyan tab, deep link) keep working exactly as today.

## Current behaviour (seen on device ZA222QNQ7D, 2026-11-13)

| Step | Today | Cause |
|---|---|---|
| Anxious → card says "Come back to here" → tap | Calm features "Find your rhythm" (breathing) | `CalmCentreScreen.kt:97` builds the recommendation from Calm's own null mood and intention |
| Back on the catalogue | "3 of 3" questionnaire, then 2/3, 1/3, Deep breaths, Home (5 presses) | `goBack` at `CalmCentreScreen.kt:100`; `onExit` → Dhyan tab (`DhyanScreen.kt:661`) |
| Return to Nishtha | Not possible; the check-in draft is gone | `CALM_CENTRE` is in `topLevelDestinations` (`SafarNavGraph.kt:120`), so `popUpTo(HOME)`; the draft uses `remember` (`CheckInScreen.kt:252-258`) |
| Language हिन्दी | Check-in in Hindi, Calm entirely English | `ui/calmcentre/*` has zero `stringResource` calls |

## Work items

Ship them as four small PRs in this order: **0.1+0.2**, then **0.3**, then **0.4**, then **0.5**. Each one compiles and ships on its own.

---

### 0.1 Single mood → practice mapping

**New file** `ui/calmcentre/CalmCheckInMapping.kt`:

```kotlin
/** Stable, language-independent check-in moods. Never derived from the stored mood string. */
enum class CheckInMoodKey { HAPPY, CALM, NEUTRAL, SAD, ANGRY, ANXIOUS, TIRED, EXCITED, MOTIVATED }

internal data class CalmSuggestion(
    val practice: CalmPractice,
    val technique: CalmBreathTechnique?,   // non-null only when practice == BREATHE
)

internal fun calmSuggestionFor(mood: CheckInMoodKey): CalmSuggestion = when (mood) {
    CheckInMoodKey.ANXIOUS -> CalmSuggestion(CalmPractice.GROUND, null)
    CheckInMoodKey.SAD     -> CalmSuggestion(CalmPractice.KINDNESS, null)
    CheckInMoodKey.TIRED   -> CalmSuggestion(CalmPractice.REST, null)
    CheckInMoodKey.ANGRY   -> CalmSuggestion(CalmPractice.BREATHE, CalmBreathTechnique.LONG_EXHALE)
    else                   -> CalmSuggestion(CalmPractice.BREATHE, CalmBreathTechnique.GENTLE)
}
```

- Intensity, `isDifficult` and `showSupport` belong to Stage 1. Don't add them here. Keep this function pure.
- `CheckInMoodKey` must be `public`, because `MoodOption` in `ui.nishtha.checkin` is public. `CalmSuggestion` stays `internal` (same module).

**`CheckInScreen.kt`:**
- Add the key to the option: `data class MoodOption(val key: CheckInMoodKey, val emoji: String, val labelRes: Int, val color: Color)` (`:105`). Fill it in the `moodOptions` list (`:238-250`).
- Replace the `when (selectedMood?.labelRes)` block (`:382-390`) with `remember(selectedMood) { selectedMood?.let { calmSuggestionFor(it.key) } }`.
- Change the callback type: `onOpenCalmPractice: (CalmSuggestion?) -> Unit` (`:236`). The History card still passes `null`.
- `NishthaPracticeStage.kt:38` builds `CheckInScreenContent` for the tutorial. It uses the default lambda, so it only needs to keep compiling.

**Don't** change `createMood(label, …)` at `:436-440`. The stored mood string stays as it is today (fixing stable keys is a separate migration).

**Tests** — new `app/src/test/.../ui/calmcentre/CalmCheckInMappingTest.kt`:
- Every `CheckInMoodKey` returns a suggestion. When `practice == BREATHE`, technique is non-null; otherwise it is null.
- `ANGRY` and `ANXIOUS` never get a technique with `hold > 0`.
- `ANXIOUS → GROUND`, `SAD → KINDNESS`, `TIRED → REST` (locks in today's behaviour).

---

### 0.2 Carry practice + technique + source through navigation

**`Routes.kt`:**

```kotlin
const val CALM_PRACTICE = "calm_practice"
const val CALM_PRACTICE_ROUTE = "calm_practice?practice={practice}&technique={technique}&source={source}"

fun calmPractice(practice: String, technique: String? = null, source: String = "checkin"): String =
    "$CALM_PRACTICE?practice=${encodeParam(practice)}" +
        (technique?.let { "&technique=${encodeParam(it)}" } ?: "") +
        "&source=${encodeParam(source)}"
```

- Keep `CALM_CENTRE`, `CALM_CENTRE_ROUTE` and `calmCentreWithPractice()` unchanged for Browse and the deep link.
- `CALM_PRACTICE` must **not** be added to `topLevelDestinations`. That is what makes it a child of Nishtha (`navigate()` falls into the `else` branch at `SafarNavGraph.kt:153-156` and pushes with `launchSingleTop` only).

**`CheckInScreen.kt:223-225`:**

```kotlin
onOpenCalmPractice = { s ->
    onNavigate(if (s == null) Routes.CALM_CENTRE
               else Routes.calmPractice(s.practice.name, s.technique?.name))
}
```

The History card (`null`) keeps opening the full Calm Centre as a Browse destination. That's intended: it isn't tied to a mood.

**Parsing:** add a small pure helper in `CalmCheckInMapping.kt`:

```kotlin
internal fun parseCalmArgs(practice: String?, technique: String?): CalmSuggestion? {
    val p = practice?.let { runCatching { CalmPractice.valueOf(it) }.getOrNull() } ?: return null
    val t = if (p == CalmPractice.BREATHE)
        technique?.let { runCatching { CalmBreathTechnique.valueOf(it) }.getOrNull() } ?: CalmBreathTechnique.GENTLE
    else null
    return CalmSuggestion(p, t)
}
```

- Use it in the new route (0.3).
- Also use it in `DhyanScreen.kt:662-664`, replacing the inline `valueOf`, so the old `calm_centre?practice=` path stays tolerant of bad input.

**Tests** — extend `CalmCheckInMappingTest`:
- `Routes.calmPractice("BREATHE", "LONG_EXHALE")` → `"calm_practice?practice=BREATHE&technique=LONG_EXHALE&source=checkin"`.
- `parseCalmArgs("GROUND", "BOX")` → technique `null` (ignored when the practice isn't BREATHE).
- `parseCalmArgs("BREATHE", null)` → `GENTLE`.
- `parseCalmArgs("NOPE", null)` → `null`.

---

### 0.3 A focused child screen, and Back that exits

**`CalmCentreFlow` (`CalmCentreScreen.kt:79-159`) — new parameters:**

```kotlin
internal enum class CalmEntry { BROWSE, CHECK_IN }

internal fun CalmCentreFlow(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
    initialPractice: CalmPractice? = null,          // existing, Browse/deep-link path
    suggestion: CalmSuggestion? = null,             // new, check-in path
    entry: CalmEntry = CalmEntry.BROWSE,
)
```

Behaviour when `entry == CHECK_IN` (with `suggestion` non-null):

| Item | Rule |
|---|---|
| Initial `page` | `3` (catalogue). No auto-start, no auto-play. |
| Initial `practice` / `technique` | `suggestion.practice` / `suggestion.technique ?: GENTLE` |
| `recommendation` (`:97`) | `CalmRecommendation(suggestion.practice, <check-in reason>)` and **not** `recommendCalmPractice(...)`, unless the student has since completed Calm's own questionnaire (`mood != null && intention != null`). In that case their newer answer wins. |
| Check-in reason copy | New string `calm_reason_from_checkin`: "Picked for the mood you just noted. Or choose any practice below." No mood name, no promise. |
| `hasCheckIn` passed to `CalmCatalogue` (`:141`) | `true`, so the catalogue shows the reason instead of the generic "A gentle place to begin" (`CalmCatalogue.kt:35`) |
| Suggested card technique (`CalmCatalogue.kt:36`) | Use the suggestion's technique (needs a `technique` field on `CalmRecommendation`). Today it hard-codes `GENTLE`, so Angry's LONG_EXHALE would be lost. |
| `goBack` from page 3 | `onExit()` |
| `goBack` from pages 4 and 5 | back to page 3 (unchanged) |
| `goBack` from pages 0–2 | unchanged (`page - 1`). Page 0 → **page 3** (they came from the catalogue's "Find my recommendation" / "Change my check-in"), not `onExit` |
| Header back arrow (`:108-112`) | Same `goBack`. On page 3 with `CHECK_IN` it must be **shown** (today `page > 0` → shown; keep it). Content description "Back to check-in" (string). |
| Completion `onCheckIn` (`:152`, "Check in again") | With `CHECK_IN`, label → "Back to my check-in" and action → `onExit()`. With `BROWSE`, unchanged. |

**Saveable keys:** the `rememberSaveable` calls at `:87-94` take their initial value from parameters. Key them so a new suggestion resets them: `rememberSaveable(entry, suggestion) { … }`. `CalmSuggestion` must then be saveable as a key. Easiest is to key on `suggestion?.practice?.name + suggestion?.technique?.name` (a String). This also fixes the stale-page risk when an entry is reused through `launchSingleTop`.

**New composable** in `ui/calmcentre/CalmPracticeScreen.kt` (public; it's the nav entry point):

```kotlin
@Composable
fun CalmPracticeScreen(practice: String?, technique: String?, isDarkTheme: Boolean, onBack: () -> Unit)
```

- `val suggestion = remember(practice, technique) { parseCalmArgs(practice, technique) }`. If it's `null`, call `LaunchedEffect(Unit) { onBack() }` and return. A bad deep link never shows an empty screen.
- Render `CalmCentreFlow(isDarkTheme, Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), onExit = onBack, suggestion = suggestion, entry = CalmEntry.CHECK_IN)`.
- **No** Dhyan tabs, drawer or Titli tutorial. The flow's own header row is the top bar.
- Check the status-bar colour against `CalmColors.background` in light and dark. Follow `Docs/` edge-to-edge conventions if they differ from `safeDrawing`.

**`SafarNavGraph.kt`** — register after the `CALM_CENTRE_ROUTE` block (`:750-769`):

```kotlin
composable(
    route = Routes.CALM_PRACTICE_ROUTE,
    arguments = listOf(
        navArgument("practice")  { type = NavType.StringType; nullable = true; defaultValue = null },
        navArgument("technique") { type = NavType.StringType; nullable = true; defaultValue = null },
        navArgument("source")    { type = NavType.StringType; nullable = true; defaultValue = null },
    ),
) { entry ->
    CalmPracticeScreen(
        practice = entry.arguments?.getString("practice"),
        technique = entry.arguments?.getString("technique"),
        isDarkTheme = isDarkTheme,
        onBack = ::safeBack,
    )
}
```

- No deep link for now. `source` is parsed but unused until Stage 3 analytics. Read it now so the URL contract is fixed.
- The drawer highlight: `SafarDrawer.kt:938` doesn't know `calm_practice`. While on that route, nothing should be highlighted (or Nishtha should stay highlighted). Check that it doesn't crash or highlight Home. Since this is a child screen with no drawer, it shouldn't matter, but verify `currentRoute`-dependent UI (Titli `TitliRouteOwnershipTest`) still passes. Add `CALM_PRACTICE` to whatever "unowned / no tutorial" list that test enforces.

**Leaving `DhyanScreen` alone:** the Browse path (`calm_centre?practice=`) keeps `entry = BROWSE`, so today's behaviour is unchanged for the drawer and All Tools. Only change the parsing call (0.2).

**Tests:**
- New `app/src/androidTest/.../ui/calmcentre/CalmCheckInEntryTest.kt` (Compose rule, `MotionPolicy(animationsEnabled = false)`, like `CalmCentreJourneyTest`):
  1. `entry = CHECK_IN`, suggestion GROUND → "Come back to here" is shown in the "FOR THIS MOMENT" card; `Espresso.pressBack()` → `onExit` called once; "3 of 3" never shown.
  2. Suggestion BREATHE+LONG_EXHALE → tap "Begin practice" → the session title shows "Longer exhale"; Back → catalogue; Back → `onExit`.
  3. Catalogue → "Change my check-in" → page 0 → Back → catalogue (not `onExit`).
  4. `entry = BROWSE`, `initialPractice = KINDNESS` → Back from catalogue → "3 of 3" (locks in unchanged Browse behaviour).
- Run the existing `CalmCentreJourneyTest` unchanged. It must still pass.

---

### 0.4 Keep the check-in draft

The Nishtha route stays on the back stack now (0.3), so the `NishthaViewModel` survives. Move the draft into it so it also survives configuration change and process death.

**`NishthaViewModel`:**
- Add `private val savedState: SavedStateHandle` to the `@Inject constructor` (`NishthaViewModel.kt:25-30`). Hilt supplies it.
- `data class CheckInDraft(val moodKey: CheckInMoodKey? = null, val intensity: Float = 0.5f, val note: String = "", val tags: Set<String> = emptySet())`.
- `val checkInDraft: StateFlow<CheckInDraft>` backed by `savedState` (store the pieces as primitives: `moodKey` name String, Float, String, `ArrayList<String>`).
- Add `fun updateDraft(transform: (CheckInDraft) -> CheckInDraft)`.
- On `Resource.Success` in `createMood` (`:99`), reset the draft at the same moment `checkInSuccess = true` is set.
- `causedBy` (`CheckInScreen.kt:257`) has no input field that writes it. Drop it from the draft and leave the `buildString` branch alone (dead but harmless). Note this in the PR.

**`CheckInScreen` / `CheckInScreenContent`:**
- `CheckInScreenContent` gets `draft: CheckInDraft` and `onDraft: ((CheckInDraft) -> CheckInDraft) -> Unit` parameters with in-memory defaults, so `NishthaPracticeStage` and previews keep their local state. Use a small `rememberLocalDraft()` helper inside the default.
- Replace `selectedMood`, `intensity`, `note`, `selectedTags` (`:252-258`) with reads from `draft`. `selectedMood = moodOptions.firstOrNull { it.key == draft.moodKey }`.
- The success effect (`:279-289`) no longer resets fields itself. It shows the toast and calls `onClearSuccess()`; the VM has already cleared the draft.
- `LilacCheckInNotes` (`:480-498`) already syncs from `value`, so restoring a note after process death works without change.
- `showHistory` (`:259`) → `rememberSaveable`, so Back from Calm doesn't flip the view.
- `onDraftChange(selectedMood != null)` (`:253`, the tutorial eligibility hook) keeps working off `draft.moodKey != null`.

**Tests:**
- Unit test `NishthaViewModelDraftTest`: `updateDraft` writes to `SavedStateHandle`; a new VM built from the same handle restores the draft; a successful `createMood` clears it; a failed one keeps it (mock `NishthaRepository`).

---

### 0.5 Localise the Calm path

**Scope:** every user-visible string reachable from `CalmPracticeScreen`, and the Calm cards on the check-in. That covers all of `ui/calmcentre/*`, because the catalogue, questionnaire, session and completion are all reachable. Roughly 100 literals across `CalmPractice.kt` (33), `CalmCatalogue.kt` (24), `CalmCentreScreen.kt` (19), `CalmBreathTechnique.kt` (9), `CalmCanvasAnimations.kt` (8, check which are user-visible versus tags), and `CalmImmersiveSession.kt` (7). The check-in's own hard-coded strings are listed in the review §3.6 (`CheckInScreen.kt:707, 890, 904, 978, 984`).

**Pattern:**
- **Enums** keep stable `name`s (they're nav args). Swap `val title: String` for `@StringRes val titleRes: Int` (and the same for `category`, `description`, `detail`, `pattern`). Resolve with `stringResource` in composables.
- **Cue lists** (`calmCue`, `calmBreathFrame`) return `@StringRes` IDs plus format args instead of Strings: `CalmCue(@StringRes title: Int, @StringRes detail: Int)`. `calmBreathFrame` details carry the count as a `%1$d` format arg. These functions stay pure and unit-testable (`CalmPracticeTest`, `DhyanTechniquesTest` update their assertions to compare IDs).
- **Plurals:** "1 minute" / "%d minutes" (`CalmCentreScreen.kt:207, 322`) → `<plurals name="calm_minutes">`. "%d min" chips → `calm_minutes_short`.
- **Content descriptions** too: "Go back" (`:110`), "%s remaining" (`CalmImmersiveSession.kt:72`).
- **Test tags** and the `filter` state values (`"All"`, `"Breathe"`, … at `CalmCatalogue.kt:34-50`) must become an enum (`CalmFilter`) with label resources. Today the filter state *is* the English label, and `rememberSaveable` persists it.
- `CalmCatalogueShelf` picks its test tag by comparing `title == "Guided moments"` (`CalmCatalogue.kt:109`). Pass the tag in explicitly, or it breaks in Hindi.
- **Files:** new keys go in `values/strings.xml` (prefix `calm_`), `values-hi/strings.xml`, and `values-b+hi+Latn/` (follow wherever that locale's existing additions live; mood labels are in `generated_strings.xml`).

**Copy rules for the Hindi and Hinglish translations** (for whoever translates):
- Gender-neutral phrasing: avoid कर रहा/रही, prefer noun or imperative forms ("साँस अंदर लें", "धीरे-धीरे छोड़ें").
- Practice = "अभ्यास", never "एक्सरसाइज़". Keep "Calm Centre"/"शांत केंद्र" consistent with `nav_calm_centre`.
- Don't reuse `mood_calm` (शांत) for any other meaning.
- Keep the current reassuring tone. No promises ("ठीक हो जाएगा" ✗).
- Hinglish follows the existing `values-b+hi+Latn` style (Roman Hindi, English nouns allowed).

**Acceptance:**
- `grep -nE '"[A-Z][a-z]+[^"]*"' app/src/main/java/com/safarparmar/app/ui/calmcentre/*.kt` returns only non-user-facing literals (test tags, log tags, enum lookups). List the leftovers in the PR description.
- A key-parity check (add `CalmStringParityTest` reading the three XML files, or extend an existing localisation check if `Docs/localization-review.csv` has a script) shows every `calm_*` key present in all three locales.
- Update `CalmCentreJourneyTest`'s `onNodeWithText("…")` lookups to `getString(R.string.…)` so they're locale-proof.

---

## Out of scope for Stage 0 (and why)

| Item | Where |
|---|---|
| Card after saving, offline offer, Tele-MANAS line, "ready" session state | Stage 1 |
| Reflection at the end of a practice | Stage 2 |
| Calm session tracking (`trackDhyanSession(source=…)`) | Stage 3 (the `source` arg is already in the 0.2 URL for it) |
| Stable mood keys sent to the backend; `mood_score` meaning | Separate backend+client migration |
| **`SupportScreen` is not registered in `SafarNavGraph`.** `Routes.SUPPORT` exists (`Routes.kt:57`) but no `composable(Routes.SUPPORT)` does, so the only screen with the Tele-MANAS button is unreachable. | Must be fixed **before Stage 1** (Stage 1 and 2 link to it). Small, separate PR. |

## Files touched (summary)

| File | 0.1 | 0.2 | 0.3 | 0.4 | 0.5 |
|---|---|---|---|---|---|
| `ui/calmcentre/CalmCheckInMapping.kt` (new) | ✓ | ✓ | | | |
| `ui/calmcentre/CalmPracticeScreen.kt` (new) | | | ✓ | | |
| `ui/calmcentre/CalmCentreScreen.kt` | | | ✓ | | ✓ |
| `ui/calmcentre/CalmCatalogue.kt` | | | ✓ | | ✓ |
| `ui/calmcentre/CalmPractice.kt`, `CalmBreathTechnique.kt`, `CalmImmersiveSession.kt`, `CalmCanvasAnimations.kt` | | | | | ✓ |
| `ui/navigation/Routes.kt` | | ✓ | | | |
| `ui/navigation/SafarNavGraph.kt` | | | ✓ | | |
| `ui/dhyan/DhyanScreen.kt` (parsing only) | | ✓ | | | |
| `ui/nishtha/checkin/CheckInScreen.kt` | ✓ | ✓ | | ✓ | ✓ |
| `ui/nishtha/NishthaViewModel.kt` | | | | ✓ | |
| `res/values*/strings.xml` (+ `values-b+hi+Latn` file) | | | ✓ | | ✓ |
| Tests: `CalmCheckInMappingTest`, `CalmCheckInEntryTest`, `NishthaViewModelDraftTest`, `CalmStringParityTest`; update `CalmPracticeTest`, `DhyanTechniquesTest`, `CalmCentreJourneyTest`, `TitliRouteOwnershipTest` | ✓ | ✓ | ✓ | ✓ | ✓ |

## Definition of done

**Build and tests:**
- `./gradlew :app:compileProdDebugKotlin` is clean.
- `./gradlew :app:testProdDebugUnitTest --tests "com.safarparmar.app.ui.calmcentre.*" --tests "com.safarparmar.app.ui.dhyan.*" --tests "com.safarparmar.app.ui.nishtha.*" --tests "com.safarparmar.app.ui.tutorial.*"` is green. (The memory notes say an unrelated `AuthViewModelTest` has broken full unit runs before. If it still does, run the filtered set and say so in the PR.)
- `./gradlew :app:connectedProdDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.package=com.safarparmar.app.ui.calmcentre` is green.

**Device script.** Use a dev backend or test account; nothing in this script saves a check-in.

1. **English.** Nishtha → Check-in → Anxious → intensity 4/5 → type the note "test" → select the "Study" tag. The card says "Come back to here".
2. Tap the card. A Calm screen with no Dhyan tabs; "FOR THIS MOMENT" says **Come back to here** with the check-in reason line.
3. Press system Back **once** → the check-in, with Anxious, 4/5, "test" and Study all intact.
4. Tap the card again → the header back arrow → same result as step 3.
5. Angry → card → "Begin practice" → the session title reads **Longer exhale**. Back → catalogue → Back → check-in.
6. Card → "Change my check-in" → "1 of 3" → Back → catalogue (not Home, not Dhyan).
7. Card → let a 1-min practice finish → the completion button reads "Back to my check-in" → tap → check-in.
8. Developer options → **Don't keep activities** on → repeat steps 1–3 → the draft survives. Turn it off.
9. Rotate on the catalogue and mid-session → page, practice and elapsed time are kept.
10. History → "Calm Centre" card → the full Dhyan/Calm Centre (Browse) opens as today. Back behaviour there is unchanged.
11. Drawer → Dhyan & Calm Centre → Calm tab → unchanged from today (Browse questionnaire flow).
12. **हिन्दी**, then **Hinglish**: repeat steps 1, 2, 5 and 7 → no English text except intended brand names.
13. TalkBack: on the step 2 screen, the first focus is the header back button ("Back to check-in") or the heading. "Begin practice" is announced as a button.

Record a short screen capture of steps 1–3 and 12 for the PR.
