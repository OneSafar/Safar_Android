# Calm Centre catalogue: UX review and what to add

Date: 2026-11-13. Based on device screenshots taken earlier today (ZA222QNQ7D, 720×1600, English) and the code in `ui/calmcentre/`. The phone was disconnected for this pass, so nothing new was checked on the device. This builds on [Stage 0](calm-checkin-stage0-link-repair-spec.md) and doesn't repeat it.

## 1. What's wrong today

| # | Problem | Evidence |
|---|---|---|
| 1 | **Three stacked headers before any content.** The Dhyan title bar, the Deep breaths / Calm Centre tabs, the "MADE FOR THIS MOMENT" eyebrow, then "Your calm, your way." plus a subtitle. The featured card starts about 42% of the way down the screen, and its button is below the fold on a 720×1600 phone. | Screenshot; `CalmCentreScreen.kt:107-116`, `CalmCatalogue.kt:39-46` |
| 2 | **Filters are overkill.** There are 7 items in total. Ground, Kindness and Rest each filter to **one** card. Filter and time chips take two rows. | `CalmCatalogue.kt:24-29, 48-62` |
| 3 | **All four breathing cards look identical.** Every card draws the same peach flower, frozen at `0.55` expansion, so Gentle, Belly, Box and Longer exhale can only be told apart by their titles. | `CalmCatalogue.kt:114-115` (`motionEnabled = false`), `CalmArtwork.kt:110` |
| 4 | **Horizontal shelves hide content.** The cards are 220 dp wide, so about 1.4 show at a time. The fourth breathing technique and the third guided card are hidden, with no cue that more exist. | `CalmCatalogue.kt:109-111` |
| 5 | **Breath holds aren't flagged on the card.** Box (with holds) sits next to the no-hold options. The "Prefer no holds?" warning only appears *inside* the session. | `CalmImmersiveSession.kt:89` |
| 6 | **No memory.** No "recently used", no favourite, and the duration resets to 2 minutes. A returning student starts from scratch every time. | `CalmCentreScreen.kt:90` |
| 7 | **The session is visual only.** No sound and no vibration on breath phases, so it can't be followed with eyes closed. That's the normal way people breathe, and the only practical way at night or in an exam hall. | No haptics or audio in `CalmCentreScreen.kt`/`CalmImmersiveSession.kt` (the only haptic is the questionnaire tap, `:138`) |
| 8 | **Two separate breathing catalogues.** Dhyan "Deep breaths" has Diaphragmatic, Pursed-lip, Box, 4-7-8 and 6-7-8 (`DhyanScreen.kt` `BreathingTechnique`). Calm has Gentle, Belly, Box and Longer exhale. Box appears in both, and Belly overlaps with Diaphragmatic. Students see two "breathing" places with different lists. | `DhyanScreen.kt:82-92`, `CalmBreathTechnique.kt:8-11` |
| 9 | **Unused animation code.** `CalmBreathingBlob`, `CalmParallaxClouds`, `CalmVisualizerDisc` and `CalmCompletionCheckmark` (`CalmCanvasAnimations.kt`) have **zero callers**. | grep |
| 10 | **The filter choice sticks across visits.** It's `rememberSaveable` and stored as English text. One earlier visit opened straight onto "Kindness", showing one card and no featured card, which looks broken. | First screenshot today; `CalmCatalogue.kt:34, 63` |
| 11 | **Everything is in English** (covered in Stage 0.5). | — |

## 2. Redesigned catalogue (same screen, less to read)

From top to bottom:

1. **One compact header** (replaces items 1 and 2 of today's stack). Remove the "MADE FOR THIS MOMENT" eyebrow on the catalogue page and the "Your calm, your way" headline plus subtitle. The tabs above already say "Calm Centre".
2. **"For right now" hero card**, the first thing on screen with its button above the fold.
   - Smaller artwork (about 120 dp instead of 175), title, a one-line reason, and **[Begin · 2 min]**, with the duration inside the button.
   - The duration becomes a small stepper on the card (`1 · 2 · 5`), replacing the separate "Time for you" row.
   - When nothing is known yet, choose the suggestion by **time of day**: after about 9 pm suggest *Let the day settle*; before about 10 am suggest *Find your rhythm*. Label it honestly: "Picked for this evening."
3. **"Quick reset" row** (new): three intent chips, one tap from catalogue to a ready session.
   - **Before an exam**: 1 min, physiological sigh.
   - **Can't settle**: 2 min, grounding.
   - **Can't sleep**: 5 min, wind-down.

   These match the moments students actually arrive in, and drop the "what is box breathing?" decision.
4. **"Continue / Recent"**: the last 2 practices used, with their duration. Store them locally in DataStore with no server call. This replaces the need for favourites in v1.
5. **"Breathe"** as a **2-column grid**, not a horizontal shelf, so every technique is visible.
   - Each card shows a **unique mini-diagram of its rhythm** (see 4.1), the pattern ("4 in · 6 out"), and a **"No holds"** or **"Includes holds"** tag.
   - Order: no-hold techniques first.
6. **"Guided moments"**: Kindness, Grounding and Rest in the same grid, plus the new guided practices from section 3.
7. Footer: the "Every practice is optional" line and "Find my recommendation", unchanged.

**Remove the filter chips** until there are about 12 or more items. Section headings do the job. If you keep them, don't persist the choice across visits, and key the state on an enum, not the label.

**Accessibility:**
- Grid cards are a single merged node: "Box breathing, 4 · 4 · 4 · 4, includes holds, 2 minutes, button".
- The hero button keeps a target of at least 52 dp.
- The duration stepper uses `Role.RadioButton` with a selected state.

## 3. What to add

### 3.1 Breathing techniques (fit for students, low risk)

| Technique | Pattern | Why it fits SAFAR | Holds? |
|---|---|---|---|
| **Physiological sigh** | double inhale through the nose (2 + 1 s), long exhale (6 s) | Fastest "take the edge off" pattern; ideal for a 1-minute pre-exam reset | No |
| **Resonance / coherent breathing** | 5.5 in · 5.5 out (about 5.5 breaths per minute) | Steady and easy to follow; good for a 5-minute focus warm-up | No |
| **Bhramari (humming bee)** | 4 in, then hum on a 6–8 s exhale | Familiar to Indian students; the hum makes the long exhale easy and pairs well with a vibration cue | No |
| **Nadi Shodhana (alternate nostril), simplified** | 4 in left, 4 out right, 4 in right, 4 out left | Culturally familiar; needs a clear left/right visual (see 4.1) | No (skip the classical holds) |
| **4-7-8** | 4 in · 7 hold · 8 out | Popular for sleep; already in Dhyan. Bring it into the merged list with an "Includes holds" tag | Yes |

**Do not add:**
- Kapalbhati, Bhastrika or other rapid, forceful breathing. These risk hyperventilation and dizziness for an anxious user practising alone.
- Long breath holds (over 7 s).

Keep the existing rule: no-hold techniques are the defaults, and holds are always labelled.

**Merge the two breathing catalogues (problem 8):**
- Make `CalmBreathTechnique` the single source of truth.
- Dhyan's technique sheet reads from it (keep Dhyan's audio tracks as an optional sound per technique).
- Map the old entries: Diaphragmatic → Belly, Pursed-lip → Longer exhale, Box → Box, 4-7-8 → 4-7-8, and 6-7-8 → retire or keep as "Extended 4-7-8".

### 3.2 Guided practices (new `CalmPractice` entries, using the same cue-list pattern as today)

| Practice | Length | Content | Fits |
|---|---|---|---|
| **Body scan (short)** | 3–5 min | Attention moves head → toes, one region per cue | Can't sleep, tired |
| **Progressive muscle relaxation (PMR)** | 3–5 min | Tense 5 s, release 10 s, by muscle group | Exam tension, stiff shoulders after study |
| **Thought parking** | 2 min | Name the worry → "park it" on a cloud or leaf that drifts away → optional "Write it in Nishtha journal" link at the end | Racing thoughts before sleep; gently links to Nishtha |
| **Study reset** | 1 min | Look away from the screen 20 s → shoulder roll → 3 slow breaths | Between Ekagra sessions (could be offered when a Pomodoro ends) |
| **Gratitude, three things** | 2 min | Three prompts, nothing to type | Good-mood check-ins (an honest replacement for the plan's "Happy → Kindness") |

Each new practice needs: an enum entry with stable `name` plus `@StringRes` fields, a cue list, an artwork case, a stage colour, and tests similar to `CalmPracticeTest` for cue timing.

## 4. Animations and feedback

### 4.1 Card artwork per technique (fixes problem 3)

Give each breathing card a tiny static diagram of its rhythm, drawn with Canvas. No animation in the list, so it's cheap:

| Technique | Glyph |
|---|---|
| Gentle | A small wave with a longer down-slope |
| Belly | Two equal soft humps |
| Box | A square with a dot at one corner |
| Longer exhale | A short up-slope and a long down-slope |
| Physiological sigh | Two stacked up-steps, then a long fall |
| 4-7-8 | Three arcs of different lengths |
| Nadi Shodhana | A left/right alternating pair of dots |
| Bhramari | A wave with a vibrating tail |

**Optional:** animate **only the hero card** (one breath cycle, then rest), and only when `LocalMotionPolicy.animationsEnabled` allows it.

### 4.2 In the session

- **Haptic breath cues (biggest win).** A soft pulse at the start of each phase; a gentle continuous tick during Bhramari's hum. Use `VibrationEffect` with low amplitude. Make it a toggle (on by default), and also follow the system "touch feedback" setting. This makes eyes-closed practice possible.
- **Optional sound cue:** a soft chime at phase changes, or reuse Dhyan's breathing sounds via the shared catalogue. Use `MediaFileCache` (see memory: Vultr bandwidth) so looping audio is never downloaded again.
- **Shape that follows the technique:**
  - Box: a dot travels the edges of a square.
  - 4-7-8: a three-segment ring fills phase by phase.
  - Sigh: the flower opens in two steps.
  - Nadi Shodhana: the left and right halves glow alternately.

  These extend `calmBreathFrame`, which already provides the phase and progress.
- **Dim / eyes-closed mode:** after 2 breaths with no touch, fade everything except the shape and a faint timer to about 15% brightness. Any tap restores the screen. Keep the screen on with `FLAG_KEEP_SCREEN_ON` while playing; check whether the session does this today, since a timed practice should not lock the phone.
- **Pick up the unused animations:**
  - `CalmCompletionCheckmark` for the completion screen (replacing the static check icon at `CalmCentreScreen.kt:319-321`).
  - `CalmParallaxClouds` for the Rest and Thought-parking backgrounds.

  Delete whatever is still unused after that.
- **Card → session transition:** a shared-element (`SharedTransitionLayout`) grow from the tapped card's artwork into the session stage. This gives a sense of "entering" the practice. Use a fade fallback when motion is reduced.
- **Respect motion settings everywhere:** with animations off, the haptic and sound cues plus text become the guide, and the shape stays static.

## 5. Suggested order

| Step | What | Size |
|---|---|---|
| A | Compact header, hero above the fold, 2-column grid, holds tag, drop filters | S–M, catalogue only |
| B | Haptic breath cues + keep-screen-on | S, biggest experience gain |
| C | Per-technique card glyphs + Recent row (DataStore) | S–M |
| D | Quick-reset intents + 3 new breathing techniques (sigh, resonance, Bhramari) | M |
| E | Merge the Dhyan and Calm breathing catalogues | M, touches Dhyan |
| F | New guided practices (body scan, PMR, thought parking, study reset, gratitude) | M each, content-heavy; needs Hindi and Hinglish copy |
| G | Technique-specific session shapes, dim mode, shared-element transition, completion animation | M |

Do Stage 0 (the link repair and localisation) first. Step A changes `CalmCatalogue.kt`, which Stage 0.3 and 0.5 also touch.

## 6. How to check (once the phone is back)

- **720×1600 phone, catalogue opened fresh:** the hero's Begin button is visible without scrolling; every breathing technique is visible after at most one scroll; every card shows a holds tag.
- **Begin Box with haptics on, eyes closed:** you can follow 2 cycles by vibration alone. With "Remove animations" on, the haptics still run and the shape is static.
- **Return the next day:** Recent shows the last practice with its duration.
- **TalkBack:** every card is read as one sentence (name, pattern, holds, duration, button).
- **Hindi and Hinglish:** the new technique names and cues are translated (Bhramari and Nadi Shodhana keep their Sanskrit names in all three languages).
