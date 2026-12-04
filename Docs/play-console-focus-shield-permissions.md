# Play Console notes for Safar Accessibility

Use this material with the [content blocking release notes](plans/safar-content-blocking-release.md) when submitting a build with YouTube Focus and the independent Kavach content rules.

## Prominent in-app disclosure

> YouTube Focus uses Android’s AccessibilityService API while enabled to read visible text and screen controls in the YouTube app.

> Data accessed: names (including channel or account display names), personal identifiers (such as YouTube @handles), and other user-generated content visible on screen (such as video titles, descriptions and comments). This information may be present in the screen text read by the service.

> Purpose: SAFAR uses channel names and handles, player controls and screen text to identify the channel being watched, detect videos and Shorts, apply your blocking choices, and measure viewing time. Comments and unrelated account text are not used to identify channels.

> To enforce your blocking settings, Safar can pause playback, go back from blocked content, and show blocking controls over YouTube.

> Data sent and saved: newly detected channel @handles are sent to SAFAR’s server to resolve channel identities and add them to the shared channel catalogue. Channel names, identifiers and your channel choices are saved on this device. Daily viewing totals by category are synced to SAFAR for your analytics. Raw screen text, video titles, descriptions and comments are not uploaded by this feature.

> This access is optional. You can turn it off anytime in Android Settings → Accessibility → SAFAR YouTube Focus.

The disclosure appears in the dedicated YouTube Study Mode onboarding before Android Accessibility Settings opens. Consent version and time are recorded locally. The feature is off by default and is separate from Kavach app blocking.

## Accessibility declaration

- API: `AccessibilityService`
- Accessibility tool: `false`
- Package scope while enabled: `com.google.android.youtube` for YouTube Focus, `com.instagram.android` for Reels blocking, and `com.android.chrome` for website blocking. Instagram and Chrome each require their own affirmative consent.
- Purpose: optional YouTube content measurement and user-configured blocking of YouTube content, Instagram Reels and Chrome domains.
- Information accessed: YouTube player and channel semantics, Instagram viewer controls and layout, and the committed Chrome address from the toolbar.
- Actions: Safar shows blocking controls. YouTube Focus can pause playback, navigate YouTube and use bounded gestures to recover player metadata. For Instagram and Chrome, the explicit Leave action requests Android Back after verifying that the original target window is still active.
- Local data: channel names, allowlist, viewing intervals and parser input
- Synced data: channel-free daily totals for productive, distracting, Shorts and unidentified seconds, split into entire-day and Protected-time totals
- Never retained or uploaded: Accessibility node snapshots, arbitrary screen text, video titles, typed text, messages or passwords

## Store listing and privacy policy

State that YouTube Focus and the two Kavach content rules are optional and use Android Accessibility. YouTube Focus blocks Shorts and channels outside the study list while enabled, with an optional Home feed rule. The Instagram and Chrome switches apply independently of Kavach sessions. Explain that Instagram detection and Chrome address matching are performed on the device.

Data Safety should declare the derived usage totals according to the production backend's retention and account-deletion behavior. Detected channel handles are transmitted to the shared server catalogue. Disclose that transfer and daily usage totals in the Accessibility declaration, privacy policy and applicable Data Safety answers. Distinguish on-device screen access from off-device collection. Verify backend retention, logging and deletion before submission.

## Reviewer video checklist

1. Open the separate YouTube Study Mode drawer destination and show it off by default.
2. Complete onboarding, starter-channel choices and the complete prominent disclosure.
3. Open Android Accessibility Settings and grant SAFAR access.
4. Show the optional **Block YouTube Home** control and open YouTube Search from the Home block sheet.
5. Play a normal video, a Short and a channel later marked productive.
6. Show the blocked playback sheet and tap **Back** once to return to the previous screen.
7. Open YouTube Study Mode analytics and show category totals and local channel controls.
8. Enable the independent Instagram and Chrome rules with their disclosures. Demonstrate both block sheets, a normal Instagram screen, and an allowed Chrome search.
9. Disable the features, then revoke permission and show the saved rules' permission status when relevant.

## Release checks

- Keep `isAccessibilityTool=false`.
- Confirm the existing YouTube gesture capability and the per-feature runtime package allowlist agree with the declaration.
- Verify the disclosure, privacy policy, store listing, Data Safety form and reviewer video all describe the shipped behavior identically.

## Updated consent

Disclosure version 2 replaces the old Boolean consent. Existing users must accept the updated disclosure before YouTube Focus can run, even if Android permission remains enabled. Verify fresh install, upgrade, decline, accept with permission already enabled, and accept before granting permission.

Existing YouTube disclosure consent does not activate either new Kavach feature. Both features start off and present their own disclosure when first enabled.
