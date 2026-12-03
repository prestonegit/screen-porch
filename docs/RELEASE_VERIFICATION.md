# Release verification — December 2, 2026

Scope: current local checkout, including the theme, diagnostics and support work that was already uncommitted when the readiness work began. App changes have not been pushed to the source branch or uploaded to Google Play. Only the isolated `gh-pages` public-site branch was published.

## Automated checks

- `./gradlew testDebugUnitTest lintRelease bundleRelease --offline`: passed.
- 67 unit tests passed, zero failures (latest parent-experience pass).
- Release lint: zero errors. Existing warnings/hints remain; this is not a claim of warning-free lint.
- Signed AABs generated for Screen Porch and Household Key. Both contain the same new RSA-4096 upload certificate, CN=Screen Porch; SHA-256 fingerprint `12:F7:AC:E4:A5:FA:E4:8B:B5:B1:F0:34:2A:B6:31:49:AD:DF:B6:FA:AE:2E:A4:9B:82:7B:38:FC:8F:18:AD:31`.
- Encrypted key/credential backup created on PlexDrive; decrypt-and-byte-compare verification passed. The separate backup password still needs to be saved in the owner's password manager.
- Signing credentials are ignored by Git. Release packaging no longer falls back to Android debug signing.
- `python3 scripts/prepare-pages.py --check`: passed.
- `node scripts/test-support-page.cjs`: passed payload decoding, spaced fallback input, HTML escaping, clipboard output, public support link and invalid-payload handling.
- Added a GitHub Actions workflow for unit tests, release lint, debug builds and public-site checks. The workflow has not run remotely because the source changes are still local.

## Hosting

Published only the four generated public files to `gh-pages`. GitHub Pages reports public HTTPS hosting. Retrieved support and privacy pages matched the final local files byte for byte.

- https://prestonegit.github.io/screen-porch/support/
- https://prestonegit.github.io/screen-porch/privacy/

The support decoder uses Copy summary and the public repository's issues link. It has no placeholder support email. A QR code captured from the actual TV screen was decoded using ZXing; it pointed to the live support URL and its raw-deflate payload decoded as valid diagnostic JSON. This is a machine decoding test, not a claim that a real phone camera was tested.

## Physical TV checks

Device: onn Streaming Device 4K pro, Android 14 / SDK 34, 1920×1080 output. Used the separate `app.screenporch.tv.acceptance` debug application ID and demo household, preserving the existing launcher's stored profiles and PINs.

Confirmed:

- Fresh welcome screen and remote focus.
- Restricted setup shows inactive-protection warning and requires turning on house rules instead of finishing.
- Home toolbar exposes Settings and Switch person accessibility labels.
- Support summary/QR navigation and enlarged text at font scale 1.3; captured Porch/8-bit surfaces.
- Grown-up PIN starts a child session. PIN handler was moved before its focus target and the keypad now describes its operation/digit count without announcing the entered digits.
- Netflix, absent from the demo child's allowed list, returns to Screen Porch.
- Allowed YouTube Kids stays in the foreground. Its installed version displays a migration notice; actual video playback was not tested.
- Five-minute and one-minute overlay reminders were visible over that app (debug clock shortcuts).
- Expiration returns from the allowed app to Screen Porch (debug clock shortcut).
- Sleep ends the active session.
- Expired debug trial displays the household gate. Installing the temporary matching-signature key unlocks the gate while it stays in front; diagnostics recognize the key and its removal. The visible gate now refreshes entitlement instead of depending only on Activity restart. This local check does not validate Play purchase licensing.

Android UIAutomator temporarily suppresses Accessibility services. Initial guard measurements made with it were invalidated; the final guard tests used window focus, private test-session state and screenshots without UIAutomator. One setup assertion was case-sensitive against uppercase 8-bit labels; the saved UI hierarchy confirmed the expected action and warning.

Local screenshots/results are in ignored `artifacts/release-readiness-2026-12-02/`. Screenshots containing the demo recovery code were excluded. Original Accessibility-service, font-scale and animation settings were restored after each bounded test. The temporary key and acceptance app were removed after testing; the TV was returned to its original asleep state.

## Still required before public production

- Play Console account/app entries, declaration/approval, listing, Data safety, reviewer video and account-specific production-access requirements.
- Verify both installed Play apps share the **app signing** certificate, then test actual purchase/unlock and refund/reinstall behavior on an internal track. Matching local upload signatures do not prove this.
- Save the separate password for the verified PlexDrive key backup in a password manager.
- Android 9 runtime acceptance (the incompatible API was replaced and lint passes, but no Android 9 device/emulator was available).
- Actual phone-camera scan, full TalkBack use, physical remote variations, cold reboot and HDMI-CEC/TV-off acceptance.
- Real media playback and background/process-restart coverage on the signed release build; repeat the matrix in `BETA_CHECKLIST.md` on more than one device/OEM.

Play Console inspection was blocked by automatic approval review when the requested console URL redirected to `google.play`; the reviewer did not grant authority for that origin. No account settings, agreements, purchases or releases were submitted.


## Parent feedback follow-up

- Raised the nature mix and moved bird calls into a lower range for TV speakers, with a more audible wind/leaf bed and a three-second fade-in. The deterministic 24-second preview has peak 0.393 and settled RMS 0.061, with no clipping. Tests cover headroom and continuity between streamed buffers. Final perceived loudness still needs the owner's ears on their own TV/audio setup.
- Calm day scenes now have an anchored kite sway, drifting clouds and small bird movement. Night scenes have slow starlight and movement inside the painting. A still “Time for a break” message explains what happened and how to leave. Motion stops with the Activity and respects Android's reduced-motion setting.
- Replaced the inactive-house-rules message with a consequence (“Apps can stay open after time runs out”) and a directly reachable Fix app limits button.
- Setup presents one TV permission at a time, explaining its purpose and naming the Android setting. Optional steps can be skipped; restricted households still require the guard. Cancelling the consent explanation restores focus to the action.
- Help starts with a short explanation and support-code action. The raw diagnostic report is behind Technical details; the typed fallback code is hidden until requested.
- On the onn / Android 14 acceptance build, nine parent-facing navigation/content checks passed. Verified enlarged text at 1.3; fixed the Help layout so the heading stays visible. Compared day/night scene regions across captures to verify continuing motion, and confirmed the kite stays still with reduced motion.
- Tests, release lint and signed release bundles passed after the final source changes. Screenshots, check results and the audio preview are in ignored `artifacts/parent-experience/`. Test-only profiles were used; the acceptance app was removed and original TV settings restored afterward.


## Recorded-bird replacement (supersedes synthesized nature audio above)

The synthesized bird generator and its waveform-specific tests were removed. The calm screens now use an Akum20 field recording from Wikimedia Commons, dedicated to the public domain under CC0; full provenance, changes and checksums are in `licenses/Birdsong-CC0.txt`.

The bundled 177-second, 24 kHz mono PCM recording starts at full fixed level without an intro fade. A circular three-second overlap and start-position rotation form a continuous loop; an AudioTrack static buffer repeats the exact sample range without re-decoding or inserting playlist gaps. The recording is bundled offline. The raw asset adds about 8.1 MiB before APK compression.

`python3 scripts/check-bird-loop.py` passes format/duration, headroom, audible-start and boundary-jump checks. The full WAV preview is `artifacts/real-birds/birds-loop-preview.wav`; it has exactly the same samples as the bundled loop. A TV smoke test was attempted, but the previous TV address was unreachable (“No route to host”); no installation or device setting changes occurred in this attempt. Actual playback of this new static-buffer implementation on a TV remains unverified.


## December 3 — selected recordings and third calm scene

Replaced the rejected bird recording with the owner's three supplied Downloads files. Originals remain untouched. Daytime uses BurghRecords' Scotland birds (CC0); sunset uses Alex_Jauk's Beach Waves Zen (Pixabay); night retains the existing painting scene and uses the supplied City sounds recording (Pixabay item 296780). Source/license notes are in `licenses/Calm-Audio.txt`.

Added a third, matching sunset beach drawing: sun at the horizon, open sea, shoreline, shell and seabirds. Two wave layers move slowly; reduced motion leaves them still. A shared CalmScene selection drives both the drawing and its audio. Selection follows the existing solar sky's dusk/night blend, with winter and summer sunset timing covered by tests.

The three exact loops are 24 kHz stereo PCM, retaining stereo and the supplied levels. No artificial intro fade, pitch change, added synthesized sounds or upward normalization is applied. Tail-to-head overlaps make the loops continuous. Durations are about 31.56 seconds (birds), 53.14 seconds (beach) and 156.03 seconds (city). Source/PCM hashes and lengths are in `app/src/main/res/raw/calm_audio.json`; `python3 scripts/check-calm-audio.py` verifies every shipped file.

No TV was attached, and reconnecting to the prior address returned “No route to host.” The third scene and new stereo AudioTrack buffers have not been verified on a TV. `artifacts/sunset-beach/illustration-preview.svg` is a static export of the beach paths for design review, not an app screenshot. Local WAV previews are in ignored `artifacts/selected-calm-sources/`; they are not published as standalone Pixabay downloads.

December 3 final checks: 68 unit tests passed, release lint passed, signed bundles built, and all three audio manifest/checksum checks passed. Native beach rendering and stereo playback remain unverified because the TV is unreachable.

## December 3 — sunset and city painting refinement

- Sunset beach now uses a lavender, rose and peach sky, a larger low sun and small reflected light ribbons.
- Night easel depicts a city skyline, echoed by a muted skyline behind it, with a palette and resting brush. City recording remains paired with NIGHT.
- Offline debug unit tests, release lint and isolated acceptance APK build passed.
- Captured completed sunset and night time-up screens on the onn TV in `artifacts/calm-refinement/`. Restarting the local ADB server restored connectivity. Removed the isolated acceptance app and restored animation settings afterward; original app data was not changed.

## December 3 — city detail and brush correction

- Calm night now reuses `genCity()` from the home sky for rooftop shapes, water tanks, antennas and window positions. Both the background and easel painting use layered silhouettes rather than generic stepped blocks. The easel city is framed taller and clipped inside the canvas.
- Shortened the paintbrush and placed it to the right of the palette, clear of all paint wells.
- Fixed the stroke renderer to measure all path contours, retaining disconnected details such as both easel legs and star crossbars. Draw washes and strokes in scene order so foreground objects cover background details.
- Offline unit tests, release lint and acceptance APK build passed. Initial TV inspection prompted removing rectangle outlines; the confirmation capture is `artifacts/calm-refinement/city-painting-refined.png`.

## December 3 — independent city background review

- Independent visual review identified translucent overlapping buildings, excessive window thinning and city windows behind footer text as the causes of the unnatural background.
- Replaced alpha-based skyline depth with opaque solid-colour layers, retained all lit source-city windows, increased background building height and established a solid terrace beneath the easel/footer. Brush stays beside palette.
- Unit tests, release lint and acceptance APK build passed. Device capture for reviewer confirmation: `artifacts/calm-refinement/city-reviewed.png`.
- Reviewer inspected the corrected TV capture and confirmed the core issues resolved: opaque buildings, clear layering, recognizable window floors, visible rooftop details and a quiet foreground. No remaining material visual defects reported. Isolated acceptance app removed and TV settings restored.

## December 3 — calm caption and paintbrush placement

- Removed the visible “Press OK to choose who's watching” hint across calm scenes, and lowered “Time for a break” with 38 design-unit bottom padding. Existing remote action remains available.
- Rested the brush's bristle tip on the gold paint well; its handle extends out to the right without crossing other colours.
- Acceptance APK build and whitespace checks passed. TV preview: `artifacts/calm-refinement/city-final-text-brush.png`.
