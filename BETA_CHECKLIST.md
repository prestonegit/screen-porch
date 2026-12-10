# Release checklist

## Implemented and checked in this checkout

- Profiles, per-person app lists, optional PINs, session limits and reminders.
- Salted PIN hashes, wrong-guess lockout and recovery-code flow.
- Accessibility disclosure and affirmative consent before opening Android settings.
- Restricted households require the live guard before finishing setup; home screens warn if protection stops.
- Android 9-compatible usage-access check; release lint errors resolved.
- Named home toolbar/avatar/color controls, switch/selection state semantics, system font scaling.
- Explicit backup and device-transfer exclusions.
- Private release signing shared by both apps; no fallback to the debug key.
- Free tier is a plain home screen (every app, folders/grid, looks; no profiles, PINs, app limits or screen time). The household is a 30-day Play-installed trial, said at setup and in its last week, then a week to choose with "Remind me tomorrow"; paid Household Key, buyable from a phone by QR; source/sideloaded copies stay free.
- Local bounded diagnostics and user-initiated support export, described in the privacy policy.
- Automated unit tests and release lint. See `docs/RELEASE_VERIFICATION.md` for current results and limits.

## Owner/account work before release

- Save the verified PlexDrive backup's separate password in your password manager.
- Complete Play Console configuration for both apps with the same **app signing key**.
- Validate the real Play-installed paid-key purchase/unlock, removal and reinstall flows.
- Complete listing, Data safety, Accessibility declaration/reviewer video and any account-specific testing requirements.
- Capture screenshots from the release build.

## Device acceptance matrix

Record device, Android version, artifact/build type, result and evidence for each item. Unit tests do not replace these checks.

- Fresh setup with one unrestricted person; restricted household cannot finish without a live guard.
- Grown-up PIN, wrong guesses/lockout, lost PIN recovery and replacement recovery code.
- Folder/grid navigation using only a remote; all three themes, day/night, enlarged text and TalkBack.
- Allowed app playback, blocked app, Settings guard and expiration during playback, including both reminders.
- Home and Back from apps; sleep/wake, process restart and cold reboot; Accessibility disabled/re-enabled.
- Last week of the trial, the week to choose ("Remind me tomorrow", kid sessions never interrupted), after it, switching to the free home screen (PINs, recovery code, app lists and screen time gone; Settings skips PINs and app lists; Add person asks for the key), key installation/removal and returning from Google Play.
- A single-profile household with a PIN or chosen apps is asked like any other household.
- First run: "Just a home screen" goes Layout → Folders → TV settings (no people, PINs, app lists or usage access; step bar says 1–3 of 3) and lands on a plain grid with no profile chip; "Set up a household" runs the full setup, or shows the Household Key screen after the free month.
- Household Key QR scanned on Android and iPhone: the Play page opens and the purchase can install to the TV.
- Support QR scanned on a phone; decoded summary and fallback code match and exclude household secrets.
- At least an Android 9 device/emulator and a modern Google TV device; test HDMI-CEC/TV-off on physical hardware.

## Product limitations to disclose

- Accessibility must remain enabled for enforcement. Screen Porch is not Android device-owner/kiosk management.
- Usage access is needed for screen-time reporting.
- System quick settings may remain accessible; OEM behavior varies.
- No daily budgets or bedtime schedule yet.
