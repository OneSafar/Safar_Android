# Spec: make "Talk to someone" reachable, with a helpline that is always visible

Date: 2026-11-13 · Related: [calm-checkin-stage0-link-repair-spec.md](calm-checkin-stage0-link-repair-spec.md) (this must land before Calm Stage 1)
Scope: Android only. No backend change needed.

## Why

Calm Stage 1 and 2 link a distressed student to "talk to someone". Today that destination doesn't exist in the app, and even once it does, the helpline number only appears in one narrow state.

## Findings

1. **The route isn't registered.** `Routes.SUPPORT = "support"` exists (`Routes.kt:57`), but `SafarNavGraph` has no `composable(Routes.SUPPORT)`. Calling `navigate(Routes.SUPPORT)` hits no destination. `navigate()` wraps `navController.navigate` in a `try`, so this most likely fails silently.
2. **It was removed on 2026-10-31**, in commit `0ee6a449` ("Refresh app UI, home assets, localization…"). That commit removed all three pieces together:
   - `composable(Routes.SUPPORT) { SupportScreen(onBack = ::safeBack) }`
   - `Routes.SUPPORT` from `topLevelDestinations`
   - the drawer item `DrawerItem(R.string.sidebar_help_support, Icons.AutoMirrored.Filled.HelpOutline, Routes.SUPPORT)` (`SafarDrawer.kt:138`) and its `SoftSidebar.kt:181` row

   The same commit added `Routes.SUPPORT` to `TitliRouteOwnershipTest`'s "no tutorial" list. **Decide whether this removal was intentional** (for example, volunteer callbacks paused) or collateral damage of the refresh. See D1.
3. **The backend is live and already gates itself.** `/api/support` is mounted (`SAFAR/server/index.ts:348`). `GET /support/availability` returns `enabled: isSupportIntakeEnabled()` (`routes/support.ts:67-80, 170-180`), driven by `SUPPORT_INTAKE_ENABLED`. When it is off, the screen shows `Unavailable` instead of the intake form (`SupportScreen.kt:103, 120-130`). **So registering the route is safe even if volunteers are paused.**
4. **The helpline button only shows in one state.** The tap-to-call Tele-MANAS card is rendered only inside `Intake`, and only when `urgency == "immediate"` (`SupportScreen.kt:215-249`). In every other state there is **no button**:

   | State | What the student sees today |
   |---|---|
   | `loading` (`:85`) | spinner only |
   | `loadError` (`:88`), for example **offline** | "couldn't load" + Try again |
   | `Unavailable` (`:120-130`) | the number in body text (`support_check_back_emergency`), not tappable |
   | Existing ticket (`:95`) | ticket status only |
   | Intake, urgency ≠ immediate | small-print notice (`support_emergency_notice`), not tappable |

   A distressed student who is offline gets no helpline at all, and that is exactly the case Calm Stage 1 handles.
5. **Gaps in the helpline strings:**
   - `support_call_telemanas`, `support_crisis_banner_title` and `support_crisis_banner_desc` exist in `values` and `values-hi` only. Hinglish falls back to English.
   - `sidebar_help_support` is English only.
   - The phone placeholder `"e.g. 98765 43210"` is hard-coded (`SupportScreen.kt:274`).
6. **No fallback when there's no dialer.** `context.startActivity(Intent(ACTION_DIAL, "tel:14416"))` (`:240-241`) has no `ActivityNotFoundException` handling. On tablets with no telephony, the tap crashes or does nothing.

## Decisions for you

- **D1. Should Support be in the drawer again? DECIDED 2026-11-13: (b) context only.** There is no drawer or sidebar row. Support is reachable only from context: Calm Stage 1/2, and optionally Settings → Help. The `Unavailable` state already covers the case where intake is closed, and the helpline strip (S2) keeps the screen useful even then. Option (a), restoring the rows removed in 0ee6a449, is not being done.
- **D2. Should 112 get its own button? DECIDED 2026-11-13: yes.** 112 gets a secondary text button in the full card only. Tele-MANAS stays the primary action because it's the right first call for distress, and 112 is for immediate danger. The compact strip keeps a single Tele-MANAS action, so it never offers two numbers side by side.

## Work items

### S1. One shared helpline component

New file `ui/support/CrisisHelpline.kt`:

```kotlin
object Helplines {
    const val TELE_MANAS = "14416"
    const val EMERGENCY = "112"
}

/** Opens the dialer prefilled. Never places the call. Returns false if no dialer exists. */
fun Context.dialHelpline(number: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) { false }

@Composable
fun CrisisHelplineCard(modifier: Modifier = Modifier, compact: Boolean = false)
```

`CrisisHelplineCard` behaviour:
- **`compact = false`** (the current "immediate" card): title `support_crisis_banner_title`, body `support_crisis_banner_desc`, primary `OutlinedButton` "Call Tele-MANAS (14416)", and a secondary `TextButton` with a new string `support_call_emergency` ("Emergency: call 112") that calls `dialHelpline(Helplines.EMERGENCY)`. Its content description is a new string `support_call_emergency_cd`, "Emergency, call 1 1 2". The same no-dialer fallback applies, showing 112.
- **`compact = true`** (the always-visible strip, about one line): new string `support_helpline_strip` ("Need to talk right now? Tele-MANAS 14416 · free, 24/7"), with the whole row as one button that dials Tele-MANAS.
- **No dialer** (`dialHelpline` returns false): show an inline line with the number as `SelectionContainer` text and a "Copy number" action (`ClipboardManager`). Never fail silently.
- **Accessibility:**
  - Buttons get `Role.Button`.
  - The content description spells the digits out, "Call Tele-MANAS, 1 4 4 1 6", so TalkBack doesn't read "fourteen thousand…". Use a new string `support_call_telemanas_cd`.
  - Touch target ≥ 48 dp.
- **No network calls, no analytics payload.** It must work in airplane mode.
- **Colours:** use the existing `errorContainer` treatment for the full card and a neutral `surfaceVariant` for the strip. The strip must not look like an error on every visit.

Replace the inline card at `SupportScreen.kt:215-249` with `CrisisHelplineCard()`.

### S2. A helpline strip in every Support state

In `SupportScreen`, put `CrisisHelplineCard(compact = true, modifier = Modifier.padding(horizontal = 16.dp))` **directly under the top app bar, above the `when`** (`:83`), so it renders in loading, error, unavailable, existing-ticket and intake states alike.

- Keep the full card inside `Intake` when `urgency == "immediate"`. In that case hide the strip so it isn't shown twice.
- In `Unavailable`, `support_check_back_emergency` already says the number. Leave the text and rely on the strip for the action.

### S3. Register the route as a child screen

In `SafarNavGraph.kt`, next to the `PREMIUM` composable:

```kotlin
composable(Routes.SUPPORT) {
    SupportScreen(onBack = ::safeBack)
}
```

- **Don't** add it back to `topLevelDestinations`. As a child, Back returns to whoever opened it (the Calm completion screen, the check-in, Settings). The old top-level version would `popUpTo(HOME)` and lose that context.
- **Optional:** a `safar://app/support` deep link (`navDeepLink { uriPattern = "$DEEP_LINK_BASE/support" }`) so that notifications or the website can open it. Add it only if you want that.
- `TitliRouteOwnershipTest` already lists `Routes.SUPPORT` as having no tutorial, so no change is needed. `SupportScreen` shows `TitliGuideButton()` in its top bar (`:53`). Check that it renders harmlessly with no owned feature, as on `PREMIUM`/`SETTINGS`.

### S4. Entry points (per D1)

- **Always:** none needed for this PR beyond the route. Calm Stage 1/2 will call `onNavigate(Routes.SUPPORT)`.
- **D1 = (b), decided:** don't touch `SafarDrawer.kt` or `SoftSidebar.kt`. Optionally add a "Talk to someone" row in Settings → Help (if that section exists), using `support_talk_to_someone`.
- **Accept when:** no drawer or sidebar item routes to `Routes.SUPPORT`. `git grep "Routes.SUPPORT" app/src/main` shows only `Routes.kt`, `SafarNavGraph.kt`, and the contextual callers (Calm, and Settings if added).

### S5. Strings

| Key | en | hi | hi-Latn |
|---|---|---|---|
| `support_call_telemanas` | exists | exists | **add** "Tele-MANAS ko call karein (14416)" |
| `support_crisis_banner_title` | exists | exists | **add** |
| `support_crisis_banner_desc` | exists | exists | **add** |
| `support_helpline_strip` | **new** "Need to talk right now? Tele-MANAS 14416 · free, 24/7" | **new** "अभी किसी से बात करनी है? Tele-MANAS 14416 · मुफ़्त, 24/7" | **new** |
| `support_call_telemanas_cd` | **new** "Call Tele-MANAS, 1 4 4 1 6" | **new** | **new** |
| `support_call_emergency` | **new** "Emergency: call 112" | **new** "आपातकाल: 112 पर कॉल करें" | **new** "Emergency: 112 par call karein" |
| `support_call_emergency_cd` | **new** "Emergency, call 1 1 2" | **new** "आपातकाल, 1 1 2 पर कॉल करें" | **new** |
| `support_copy_number` | **new** "Copy number" | **new** | **new** |
| `support_no_dialer` | **new** "Your device can't place calls. The number is %1$s." | **new** | **new** |
| `support_phone_placeholder` | **new** "e.g. 98765 43210" (replaces the hard-coded `:274`) | **new** | **new** |

**Copy rules:**
- Factual and calm. No "you are in danger", no "don't worry".
- The number always appears in digits.
- Gender-neutral Hindi.
- Before shipping, check the Tele-MANAS details (number 14416, free, 24/7) against the official source. They match the app's existing copy, but helpline facts must be re-checked, not assumed.

### S6. Tests

- **Unit test, `CrisisHelplineTest`:** `dialHelpline` with a mocked `Context` that throws `ActivityNotFoundException` → returns `false`; with a normal context → an `ACTION_DIAL` intent with `tel:14416` (capture with MockK). Assert it is **never** `ACTION_CALL`.
- **Compose test, `SupportScreenHelplineTest`** (androidTest). Build `SupportViewModel` with a fake `SupportApi` (a plain object implementing the interface, which is easy because it is a Retrofit interface of suspend funs) and a test context:
  1. `availability()` throws `IOException` → `loadError` → the node with content description "Call Tele-MANAS, 1 4 4 1 6" is displayed and has a click action.
  2. `availability` returns `enabled = false` → `Unavailable` → strip displayed.
  3. `enabled = true`, no ticket → intake → strip displayed; select "Very urgent" → full card displayed, strip gone. Exactly one Tele-MANAS button and one "Emergency, call 1 1 2" button.
  5. In the compact strip, there is no node with the 112 content description.
  4. While `loading` (delay the fake) → strip displayed.
- **Existing tests:** `TitliRouteOwnershipTest` stays green.

Commands:
`./gradlew :app:testProdDebugUnitTest --tests "com.safarparmar.app.ui.support.*" --tests "com.safarparmar.app.ui.tutorial.*"`
`./gradlew :app:connectedProdDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.safarparmar.app.ui.support.SupportScreenHelplineTest`

## Device check (ZA222QNQ7D or any phone; no ticket is submitted)

1. Temporary debug hook (or the Calm Stage 1 button once it exists): `onNavigate(Routes.SUPPORT)`. The "Talk to someone" screen opens. Back once returns to the previous screen, not Home.
2. The strip is visible at the top. Tap it → the dialer opens with **14416** prefilled and no call is placed. Back to the app.
3. Airplane mode, reopen → the "couldn't load" state **and** the strip are both shown. Tap the strip → dialer.
4. Against a backend with `SUPPORT_INTAKE_ENABLED` unset → the Unavailable text plus the strip.
5. Intake → choose "Very urgent" → the full card appears and the strip hides. "Emergency: call 112" opens the dialer prefilled with 112 and no call is placed. Back to the app without dialing.
6. TalkBack: the strip is announced as "Call Tele-MANAS, 1 4 4 1 6, button".
7. Language हिन्दी, then Hinglish → the strip and the card are in that language.
8. (Optional) A tablet or emulator without telephony → tap → inline "can't place calls" plus Copy number, with no crash.

## Definition of done

- Every Support state shows a working Tele-MANAS action, offline included.
- The route is reachable as a child screen, and Back returns to the caller.
- D1 (context only) is applied, with no drawer entry. D2 is applied: a secondary 112 button in the full card only.
- The S6 tests pass. `compileProdDebugKotlin` is clean.
- Calm Stage 1/2 can now link to `Routes.SUPPORT`, and reuse `CrisisHelplineCard(compact = true)` for their own helpline line instead of copying the dial code.
