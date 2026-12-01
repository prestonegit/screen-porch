# Screen Porch

A calm, private Android TV launcher for families.

- **Locked until a parent says so.** Kids profiles do nothing until a parent enters the PIN, and each kids session can have a time limit.
- **Family profiles.** Two by default (Grown-ups and Kids), with one per kid as an option, each with its own apps.
- **Screen time you can read.** A weekly total with the top apps, kept on the TV.
- **Private by design.** No account, no analytics, no ads, no phone app. Nothing leaves the TV.

The home screen is a neon city skyline whose sky follows your real sunrise and sunset.

> Status: beta (0.9.0). First run, profiles, folders, sessions and the house rules all work; see the roadmap for what is next.

## Build

Requirements: Android Studio (or its bundled JDK 17+) and the Android SDK.

```bash
./gradlew assembleDebug
```

Install on a TV over adb:

```bash
adb connect <tv-ip>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Optional: set your location in `local.properties` so the sky matches your sunrise and sunset (the default is New York):

```
screenporch.lat=40.7
screenporch.lon=-74.0
```

## Setup on the TV

The first run walks you through everything on the remote. If you are sideloading for development, the same switches can be set over adb:

```bash
# Make Screen Porch the default home app
adb shell cmd package set-home-activity app.screenporch.tv/.MainActivity
# Allow weekly screen time
adb shell appops set app.screenporch.tv GET_USAGE_STATS allow
# Google TV ignores the default home app; this service sends the Home button to Screen Porch
adb shell settings put secure enabled_accessibility_services app.screenporch.tv/app.screenporch.tv.HomeGuard
```

## Roadmap

1. **Foundation:** own idle, sleep and TV-off handling; prototype the lock that blocks the TV until the PIN.
2. **Parent control:** profiles set up by parents, per-profile apps, session limits and bedtime.
3. **Setup and insight:** a guided first run with no adb, and a first-run app picker that replaces the built-in default signs; folders with icons; week-over-week screen time.
4. **Beta to launch:** test with families on several devices, then Google Play.

## Privacy

Screen Porch collects nothing and has no internet permission. See [PRIVACY.md](PRIVACY.md).

## Tests

```bash
./gradlew testDebugUnitTest
```

Unit tests cover the house rules (who may open what, session end, the heads-up), folder sorting, people, and the screen-time week.

## License

GPL-3.0 (the LICENSE file is still to be added). Fonts: Tilt Neon and Yellowtail, both under the SIL Open Font License; their license files are still to be added.
