# Regain Android blocking investigation

1 December 2026 · Regain 76.3.2158 · Safar 1.6.87 worktree

## Decision

Start with device replay of YouTube Focus and improve the window and owner evidence used by Safar’s existing recovery scan. Regain periodically reads the active screen. Safar already runs a one-second watchdog, confirms playback without a tap, and has dedicated fullscreen, miniplayer and picture-in-picture handling. The strongest concrete source finding is that the watchdog’s visibility gate accepts an active YouTube root or YouTube PiP, while its reader can also find YouTube in the interactive windows. A transient overlay or split-window focus change can prevent the reader from reaching a usable YouTube window. Reproduce that candidate failure before changing the gate, and validate which window is truly foreground before taking any action.

Build Instagram Reels and browser website blocking as separate Kavach controls, with whole-app blocking taking precedence. Begin with **block all Reels** and a **Chrome domain blocklist**. Regain’s first-Reel exception and Browser Study Mode can follow once the basic classifiers work across device captures. Use Safar’s existing Compose UI, persistence and protection state. Implement the techniques in Safar Kotlin. The recovered implementation is useful as research reference and is tightly coupled to Regain’s obfuscated repositories, coroutines and UI.

## Evidence and scope

| Item | Verified |
| --- | --- |
| Device | Moto G45 5G, Android 15, USB ADB |
| Regain | `ai.regainapp`, Play-installed, version name `76.3.2158`, version code `2158`, min SDK 24, target SDK 36 |
| Base APK | SHA-256 `ebd04b36a1897a717ec1dac7af8b90a5f2096226a4c78200df016125e67b6aa2`. Android SDK `apksigner verify` succeeded. REA inventoried 29,878 classes and 4,883 resources. |
| Splits | `arm64_v8a` SHA-256 `2f40b7e6503df78885444414bbb2f1c8676417525702feda802a8b34d7918379` and `xhdpi` SHA-256 `3588bc9cf8d09b027de98a98514721f0612ef8024753ddb0e07ec1387d9cc4b6`. Split inventory exposed AndroidX graphics and image/surface JNI libraries. The three feature paths below were recovered from the base DEX. |
| Installed comparison apps | YouTube 21.45.83, Instagram 457.0.0.55.73, Chrome 157.0.8103.78, Safar 1.6.87 |
| Safar source | `feature/youtube-study-mode` at `c62c97a0`, with local edits present when inspected |
| Live Regain coverage | ADB/UI hierarchy captured Regain’s welcome screen and Get Started button. The phone subsequently presented the lock screen, and the enabled accessibility service setting was empty. Live enforcement, overlay appearance, plan entitlements and comparative timings are pending. |

The sections below distinguish installed APK behavior recovered from static code, UI options backed by packaged text or Regain’s public documentation, and proposed Safar behavior. The base APK proves which paths ship. Remote flags, actual accessibility trees and device measurements determine which paths execute for a given user.

## Shared Regain mechanism

1. `MyMonitorInAppBlockService` declares access to window content, view IDs, interactive windows and otherwise unimportant views. Its XML requests all event types and sets a 500 ms notification timeout. `onAccessibilityEvent` only checks that its argument is present. `onCreate` starts a coroutine that calls `checkAndOpenOverlay` repeatedly. It reads `CHECK_APP_INTERVAL_IN_MS`, whose packaged fallback is **900 ms**. Actual remote value and sampling latency remain unmeasured. `onServiceConnected` initializes content, app-limit and protection windows. [R1, R2]
2. The dispatcher routes to YouTube study logic, browser study logic and content blocking. Its helpers read the active root or interactive application windows. `getBestEvent` can compare an accessibility timestamp and a usage event timestamp. That helper alone does not establish which source wins in real sessions. The tree conversion breadth-first flattens nodes into text, description, view ID, class, visibility and bounds, and creates spatial groups for row and column heuristics. [R2, R3]
3. Detection, configured policy and presentation have distinct entry points. The Reels handler can back out before presenting a blocker. Website blocking can present an overlay, and specific challenge branches also request back and an address action. YouTube has separate presentation paths for diversion and channel decisions. This is Android-side enforcement over existing apps. [R3–R8]

## 1. YouTube Study Mode

### Product behavior

Regain advertises keeping study channels available while blocking Shorts and the Home feed. APK resources expose three controls for Home, Shorts and distracting channels, a study-channel management list, in-context channel addition and a blocked state directing users to study channels. Some screens present study channels with a green check. There is also packaged copy for Shorts from study channels and a focus-timer integration. Those strings identify product paths in the build. Their defaults, availability and free limits were not confirmed on the phone. [R4, R9] [Official study-mode screen](https://regainapp.ai/features/phones/youtube-study.png) · [Regain’s Play listing](https://play.google.com/store/apps/details?id=ai.regainapp)

### Detection and action

| Stage | Recovered implementation |
| --- | --- |
| Classify surface | `getYoutubeChannelNameAndContentType` reads the root and spatial groups. It has an explicit Home-detection branch controlled by `SHOW_YT_HOME_PAGE_DIVERSION_SCREEN_V2`. `isYTHomePage` uses the pivot, tab/navigation signals and localized labels. The detector distinguishes regular video, Shorts, Home and unknown. |
| Watch page owner | Portrait and tablet modes use a row-oriented pass. Regain looks for channel cues in grouped nodes, keeps a handle fallback, and has an alternative row heuristic using short numeric labels and a button. The landscape phone branch looks near `player_video_heading` and rejects implausible/timestamp candidates. This is a fallback surface, with no measured accuracy advantage over Safar’s parser. |
| Shorts | Reuses the short-form detector with a YouTube label set. It requires a candidate action column on the right side and extracts numeric engagement values. For YouTube, the derived content type and available channel evidence enter study-mode handling. |
| Rules | `findWhitelistedStudyChannel` tries extracted handles before falling back to a channel-name lookup. `handleYoutubeProductiveMode` invokes the configured study handling, including diversion and matching productive handles. The decompiled handler contains several conditional branches and its complete flag/default truth table is unverified. |
| Response | Code paths include a diversion screen for Home, content overlays, an in-context study-channel toast and a helper for pausing YouTube. The monitor also contains miniplayer and multi-window protection. The exact overlay layout and delay on this build remain unmeasured. |

Evidence for these rows is indexed under R3, R4, R6 and R9.

### How Safar compares

| Capability | Safar now | Change to evaluate |
| --- | --- | --- |
| Trigger | Package-scoped accessibility events with immediate Shorts probes, a 120 ms coalesced read/stability gap and a one-second watchdog that can enter a confirmed watch page without a tap. | Reuse the scan. Resolve the visible window once for the gate, tree read and confirmation. Prioritize YouTube only when its window is actionable. Add replay cases with a transient system or Safar window, a concurrent non-YouTube app and rapid app switches. |
| Owner evidence | Existing parser already uses view IDs, bounds, owner avatars/rows, Subscribe controls, ancestry, view state and fullscreen metadata. It excludes recommendations, comments and side panels. Existing channel rules use stable IDs and exact aliases where available. | Add a separate row/column fallback only for a confirmed playback surface with missing owner evidence. Require a verified exact handle or strong uploader corroboration. Test the Regain-style count/button cue as a weak signal. |
| Layout lifecycle | Existing verified playback, stale-evaluation cancellation, explicit fullscreen recovery, miniplayer and PiP policies, and rule revocation handling. | Preserve these safeguards. Bind every delayed observation or decision to its active window, playback generation and rule revision. Cover cold start, autoplay and next-video transitions even when metadata arrives late. |
| Home and Shorts | Safar blocks Shorts, including special tap and exit handling. Home is a navigation destination in current block recovery. Its current UI has no independent Home feed rule in the inspected YouTube Focus entry points. | Add optional Home diversion after detector stabilization. When enabled, give blocked users a route to Search or saved study channels. Avoid sending them back to a Home surface the new rule immediately blocks. Keep current Shorts behavior for existing users. |
| Diagnostics | Existing detection report and captured replay tests. The share button is currently feature-disabled in production code. | Record reason codes, event versus recovery source, elapsed time to first decision, APK version and orientation. Reuse an explicitly opted-in local capture workflow for dev fixtures. Avoid collecting raw trees in routine telemetry. |

Two further testable hypotheses follow from the source. An unrecognized or late owner row can keep Safar in its 3.5-second portrait owner recovery path. A tree capped at 900 nodes can omit owner evidence in a busy layout. The parser already records whether it hit the cap. Add fixture cases for a recognized player with missing owner proof and for nodes beyond the cap, then instrument which path users encounter. Comparison results here are architecture and source findings. User complaints identify a reliability problem to reproduce. They do not establish false-positive rates, latency or the precise fault in either app.

Relevant Safar entry points are [watchdog](../../app/src/main/java/com/safarparmar/app/feature/youtubestudyv2/YoutubeStudyV2AccessibilityService.kt#L144), [visibility gate](../../app/src/main/java/com/safarparmar/app/feature/youtubestudyv2/YoutubeStudyV2AccessibilityService.kt#L1338), [snapshot read](../../app/src/main/java/com/safarparmar/app/feature/youtubestudyv2/YoutubeStudyV2AccessibilityService.kt#L1500), [parser](../../app/src/main/java/com/safarparmar/app/feature/youtubestudyv2/YoutubeStudyV2Parser.kt#L110), [session confirmation](../../app/src/main/java/com/safarparmar/app/feature/youtubestudyv2/YoutubeStudyV2Session.kt#L24), [channel rules](../../app/src/main/java/com/safarparmar/app/feature/youtubestudyv2/YoutubeStudyV2Data.kt#L333), and [device replay tests](../../app/src/test/java/com/safarparmar/app/feature/youtubestudyv2/YoutubeDeviceReportReplayTest.kt).

## 2. Instagram Reels

### What Regain offers

The APK exposes an Instagram Reels setting with two named policies: block all and allow the first item while blocking scrolling. Native in-app blocking is selective: it targets the Reels viewer and aims to leave other Instagram surfaces usable. The landing page also advertises that distinction. Which entry points and variants succeed on the attached Instagram build remain open. [R5, R9] [Regain’s feature page](https://regainapp.ai/)

### Detection and action

1. `checkForBlockContent` contains dispatch branches for `com.instagram.android` and `com.instagram.lite` and invokes `isShortFormContentPresent`. Package references show explicit awareness of both. They do not prove Lite parity. The detector checks the active tree and passes the Instagram comment-thread edit field ID as a distinguishing signal in the Instagram path. [R5]
2. The detector groups controls by screen position and matches a localized vocabulary for actions such as Like, Comment, Share and Send. It checks whether the matching group is in the right portion of the screen. The static threshold in the inspected path is 75% of the derived right edge and is sensitive to layout. The action rail provides stronger proof than the presence of a Reels tab, inline card or word. [R3, R5]
3. For the first-item exception, the monitor extracts numeric engagement values from the matched group, compares them with the previous digest, and resets when the surface goes away. A change can serve as a signal for scrolling to another item. Counts can also change on the same Reel, and two Reels can expose the same numbers. Treat the digest as supporting evidence. [R5]
4. `showBLOverlay` rate-limits enforcement, clears Reel tracking, invokes Android Back and dispatches a content-block presentation. It performs the intervention through UI actions after recognition. Time-to-block and whether the previous screen survives an external deep link require live verification. [R6]

### Safar implementation

Add a **Block Instagram Reels** control to Kavach, independent of whole-app Instagram selection. The source audit found Instagram in the suggested whole-app picker and no Instagram-specific accessibility detector in the current feature paths. Scope version one to `com.instagram.android` and a foreground application window. Build a pure classifier returning viewer, ordinary Instagram or unknown. Require a viewer anchor or multiple independent actions grouped in the same rail, plus exclusion evidence for feed cards, comments, Stories and direct messages. Prefer known resource IDs when available and retain localized semantics and normalized bounds as fallbacks.

For version one, block the first confirmed Reel with a Safar sheet and a guarded Back action. Reconfirm the target window before issuing Back, apply once per transition, and keep the overlay scoped to Instagram. Keep the user’s whole-app lock authoritative. Add the first-Reel exception later using session-scoped transition evidence and count changes as corroboration. Add Lite only after independent captures establish compatible selectors.

## 3. Website blocking

### How Regain recognizes Instagram in a browser

1. The website dispatcher reads the active browser’s accessibility tree, and `getWebsiteDomain` selects the address-bar node by browser package. Chromium-style browsers use `url_bar`, with an edit-state guard for many packages. Opera, DuckDuckGo, Firefox and Samsung Internet have separate selectors. Firefox uses the `ADDRESSBAR_URL_BOX` tag and a tree-walk fallback. These are shipped selectors, independent of demonstrated compatibility for a given browser version. [R7]
2. Domain extraction cleans control characters, accepts address-bar text without a scheme where it resembles a domain, parses a URL host, and strips leading `www.` and then `m.`. The custom-rule lookup first checks an exact normalized domain against enabled rules within the user's configured rule limit. The normal block path passes its verdict to an overlay. The separately gated challenge branch contains an explicit `instagram.com` entry alongside X/Twitter and can issue Back, request the routine named `closeCurrentTab`, and show protection. In the inspected routine, `closeCurrentTab` locates the address bar and attempts a click/text reset. Closing a real tab on every browser is unverified. [R7, R8]
3. The code contains a Browser Study Mode path using the same address reader and study-site rules. The APK also presents custom website blocks, adult-site blocking and time/strict controls. The inspected path uses browser UI visibility. The base manifest declares no VPN service, and this path contains browser-node lookups and overlays. Requests may already have reached the website before the intervention. [R1, R7–R9] [Official website-block screen](https://regainapp.ai/features/phones/website-blocked.png)

Typing **Instagram** and remaining on the search results is different from navigating to **instagram.com**. The confirmed code matches the address-bar host, so a Google search whose host is `google.com` supplies no match for an `instagram.com` rule. Selecting an Instagram result or committing its URL can expose `instagram.com` to the detector. Whether Regain acts while text is still being edited, during an autocomplete navigation, or after the Instagram page commits is an outstanding device test. Some browser-specific guard nodes suppress address detection during editing; the behavior is not uniform across the shipped selectors.

### Safar implementation

Ship a Chrome adapter first, with a separate **Block websites** list in Kavach and an optional Instagram preset. A read should return the browser package, window identity, normalized host and whether the address is committed. Use browser-specific IDs and confirm the address came from the toolbar in the active browser window. Ignore editable input, arbitrary page text, search results and autocomplete panels. Canonicalize case, safely handle a missing scheme, IDN and a trailing dot, and accept HTTP(S) endpoints only. Match a rule using exact host or a dot-delimited subdomain. An `instagram.com` rule should match `www.instagram.com` and `m.instagram.com` while allowing `instagram.com.example.org`, `notinstagram.com` and URLs containing Instagram only in their path, query or userinfo.

Report the matching site in Safar’s own blocking UI. Bind dismissal and any explicit Leave action to the original browser/window, with a bounded Back attempt and recheck. Tab retention and form preservation are preferable to editing the browser address field. Extend to Samsung Internet and Firefox through tested adapters. Provide a coverage state for tabs or browsers that do not expose a reliable committed address, including any unsupported custom tabs, fullscreen or incognito variants. Browser Study Mode can later reuse the same host signal with its own allowlist. A network-level blocker is a separate product scope and would carry Android VPN requirements. [Android accessibility service API](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService) · [Android VPN API](https://developer.android.com/reference/android/net/VpnService.Builder)

## Implementation plan and release gates

| Order | Work | Evidence required before shipping |
| --- | --- | --- |
| 0. Baseline | Run Regain and Safar in isolation with the same apps and flows. Capture device trees around the visible transition. Replay redacted fixtures in Safar’s existing parser harness. | Record app versions, mode settings, elapsed time, first verdict, final visible result and potential false blocks. Store a no-event trace alongside normal traces. |
| 1. YouTube recovery | Instrument the existing watchdog. Make foreground window selection consistent from snapshot through confirmation, then add only the missing classifiers or recovery paths confirmed by fixtures. Consider a targeted player/owner subtree scan before widening the node limit. Cancel pending actions after policy/window changes. | Cold links, autoplay and transitions reach the right decisions with no usable event. Existing verified sessions survive rotation and side panels. Feed previews, ads, ads ending, comments, live chat and ordinary browsing do not create false owner decisions. |
| 2. YouTube controls | Add explicit Home policy and diversion once surface detection tests pass. Add diagnostic reasons to the current flow. Consider study-channel Shorts only after verified Shorts owner coverage. | Independent toggles and Kavach/timer coexistence, clear recovery from unknown owner, and no Back/Home loops. Existing prefs retain current behavior on upgrade. |
| 3. Instagram | Extend the accessibility package scope and add the Instagram classifier behind its user-enabled Kavach rule. Route to shared UI intervention with per-window action guards. | Reels tab, Explore, profile, DM and external Reel links block. Home inline video, Stories, DM inbox, ordinary posts and comments stay usable. Repeated attempts recover cleanly. |
| 4. Browser | Add Chrome adapter and persisted host blocklist. Expand only with fresh device fixtures. Keep URL handling local and minimal. | Direct/bare URL, typed search, search-result link, redirects, switch tabs, same-tab address edits, subdomains, misleading strings, and incognito/custom-tab coverage. |

Extend the existing Android accessibility service registration, with package scope tied to the rules that the user enables. Dispatch known, enabled packages to their classifiers and leave Kavach’s app-level monitor in charge of whole-app rules. Within content enforcement, whole-app block takes precedence, then the configured session rule, then a base content rule. Scope grants and back actions to the current package and window. Handle lock/unlock, service reconnect, process death, policy edits and app-switch cancellation without leaving stale protection status. Reuse Safar’s affirmative consent flow and update its disclosure and Play listing before reading other apps’ window content. Routine logs should contain rule identifiers and outcomes. [Google Play Accessibility API policy](https://support.google.com/googleplay/android-developer/answer/16558241?hl=en)

### Device comparison matrix

Run each test with only the blocker under test enabled. Record failures separately for recognition, rule evaluation and action. Use video or timestamped observations for latency, and include Motorola plus at least one additional OEM and API level before rollout.

| Feature | Positive cases | False-block and transition cases |
| --- | --- | --- |
| YouTube | Allowed and denied channel from Search, Home, subscription, cold watch link, notification, playlist, autoplay/Next, fullscreen, PiP/miniplayer. Shorts through tab, preview and direct link. | Ads, sponsored side panel, live chat, comments, blurred/hidden metadata, same display name for two different channels, rotation during resolution, allowlist revoked during playback, returning from Home diversion. |
| Instagram | Reels tab, Reel from Explore/profile, shared Reel from chat, external Reel deep link, second Reel swipe, rapid viewer re-entry. | Home inline clip, carousel containing video, Stories, DM inbox, comment sheet, fullscreen video that is not a Reel, same engagement counts across adjacent Reels, locale change. |
| Browser | Direct URL, autocomplete result, link from search, deep link to Chrome, redirect to blocked host, subdomain, foreground resume to a blocked tab. | Google result page for the word Instagram, typing then cancelling, unrelated hosts mentioning Instagram, URL userinfo/lookalikes, tab switch during delayed action, hidden toolbar and unsupported browser choice. |

Suggested engineering gates pending a recorded baseline: every deterministic replay agrees with the expected decision, zero false interventions in the negative-control device cases, and report p50/p95 from first actionable target exposure to the visible enforcement outcome. A candidate target is p95 within 1.5 seconds for a confirmed visible Reel or blocked browser host. Measure YouTube separately for known versus newly resolved owners and report recovery outcomes separately from steady state. Battery and main-thread costs should be measured against current Safar in the same session.

## Evidence index

Symbols refer to one APK hash. JADX Java projections were used for simple paths. Smali was used where the Java projection failed, and the large YouTube handler was read together with its focused helpers. Regain’s active remote configuration, runtime events and unsupported screen variants are outside static coverage.

| ID | REA observations and related local evidence |
| --- | --- |
| R1 | Package/manifest `ev_713dd6bbd5bbe5bc9bf60b21cae728efcd19a70b9288c620d5e077742c27ab94`. APK XML `accessibility_service_config.xml`. |
| R2 | Empty event callback `ev_400398d6ed2523ba8b5f6b059808eb5e1f347f279f5cd685ea7829d68f7c3d3f`; `onCreate` `ev_eb3641961f7591f7734eb0aefb1d6cd7257e1a24c02c3b5a253ef59684e9c555`; poll coroutine `ev_5ad15bc65dc47851d02493fe15f5cf3c1b7bfbcda99154d77f4e9d823a6c8f04`; service connection `ev_ca18fce82a903d232c3a7d0d4f6d80704f6a4645bbb1daaa93b08ad8bebcdee3`; APK XML `rc_defaults.xml`. |
| R3 | Dispatcher `ev_3f6f1570c20cb59997545cff885d27a2a601f90bf6b8679e1dbd996d36a03fde`; spatial snapshot `ev_5f9fbfe384808bb9bd9b2101ff50ea2d76a04db863d5d9e99a8fae5eec40fe2e`; foreground event helper `ev_d243636653d49c24d3e6a58852d4fd987a16671e61fdf7dca50344ce72c0f9e3`. |
| R4 | YouTube classification `ev_416b468bd9909db028811f252ee32163f40322698417ef171050f1382e78ffeb`; portrait `ev_d5a826532cb33b65926aa44fff7fc09eed7a44b3621e5eb52711dba39675071e`; landscape `ev_9cd06da800352bc29eee686c966d85d52e0c4233a8a04109049e5f6ff7ee4f7b`; Home `ev_611c5f9d98a45233b30b9c7814dcdfb7c4accf22b28a23a30b2d78c14fb87c44`; study whitelist `ev_b3bc4182f53fb853cecb497cee1c853a648ea5142ca4f489148c7375573a5047`; handling `ev_36acc13d11d81bd7959b586ff784c7a644bea6f771961b23cf8243cd7d391442`. |
| R5 | Short-form dispatch `ev_6bca0b6b222448980ff68fc226c2a8e6ea08befea8be64b0606998853eb381ed`; presence `ev_0bfd5bc58fa55174f0186edd95251396137b03d44ac1ec4fcce6cc164ef3dcb9`; group matcher `ev_f44c6964a0214e9c432cf50687b10cfa57ffe336152f15df89d4b6b4e409b3bb`; vocabulary `ev_19de39f5c948e8a7ff9d432f8fc7aa3603ce5defd8180f1a45e0809dd37c36da`; scroll inference `ev_3df5ba1f588917caf7e0b2490873a7f5c49c310903bdcbe9cdd8b3c99e16c446`. |
| R6 | Content block action `ev_0493299d6a195302e466837a21fff3f90f192665a226dcc130ed16a28a81f224`; Home diversion `ev_761d0a45b0a4cb9de10d82b75b9dc3f3e61d60f55051b8a2e8c061e39cfa1767`; presentation dispatch `ev_c55f85a0710c0339bcad52855c2eee30721cce5f8983b63ba42e521ffb6c551a`. |
| R7 | Browser selector map `ev_96c7188dc2ae18ae202e551e01582f6429e27f233106a99d3fc20b2eb4ac34a7`; address lookup `ev_9766f97626f62a2aca05790b1762e2c5fe02f16aeab3792e58e08a49355b4065`; domain extraction `ev_a9074fa5e2e61746be530e33d949d9599e986601db89f387ac035751ee0379da` and `ev_fcd66a8b93962164306464ead6fa0d81c6bdb8fb8fc9f191ed1ca449d049e522`. |
| R8 | Website policy/Instagram challenge `ev_57a8a7cc2faf8716f803860b703e315f6d200862e3608d1e9331485f451a9f0e`; custom domain lookup `ev_bdb310d7e6f68585513ce76447e526df12d5af075f45ae916fb193b6b753322d`; browser Study Mode `ev_2e72c8dbfd5b75df1673dd7fc97d29a6182cb162c03364758962522de96f12e3`; normal website overlay `ev_2612391d6cedb128b11bb1ccfaa519e0b33ef59c1452934cae2a768190a92060`; address action `ev_ea62529f1c981250a12820565fc8bec8305f97782f0c8b8c8f706193ff91a110`. |
| R9 | Packaged default `res/values/strings.xml` keys for `youtube_study_mode`, `focus_timer_block_homepage`, `allow_only_study_channels`, `block_feature_difficulty_easy`, `block_feature_difficulty_normal`, `block_websites` and `browser_study_mode`. APK resource coverage plus [developer listing](https://play.google.com/store/apps/details?id=ai.regainapp). |

The local evidence export contains 50 REA records, all tied to the base APK hash. The research directory also contains the signed APKs, a JADX rendition of the monitor class, the service XML, the observed welcome-screen hierarchy and the Safar test log. These reference files are stored outside the Safar repository.

Local artifact paths are [REA evidence](/Users/shashankkumar/.codex/research/regain-76.3.2158-2026-12-01/rea-evidence.json), [Regain monitor projection](/Users/shashankkumar/.codex/research/regain-76.3.2158-2026-12-01/RegainMonitor-jadx.java), [welcome screen hierarchy](/Users/shashankkumar/.codex/research/regain-76.3.2158-2026-12-01/regain-welcome.xml) and [Safar test log](/Users/shashankkumar/.codex/research/regain-76.3.2158-2026-12-01/safar-tests.log).

## Verification status

| Request | Result |
| --- | --- |
| YouTube mechanism and Safar comparison | Static trace and source comparison complete for the paths described. Live study-mode screen flow, effectiveness and relative accuracy are pending. |
| Instagram Reels mechanism | Static detector and block paths confirmed. Live detection errors, first-Reel behavior and Instagram Lite parity are pending. |
| Browser Instagram block | Static address-bar, rule and explicit Instagram challenge paths confirmed. Search typing versus committed navigation and browser/version coverage are pending on-device. |
| Safar delivery | This report and implementation plan cover the three features. Existing YouTube Focus and Kavach QA unit tests passed, 314 tests across 43 suites with zero failures, errors or skips. The benchmark is the first coding gate. |
