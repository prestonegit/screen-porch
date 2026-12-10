# Screen Porch

A calm, private Android TV launcher for families.

- **A profile for each person.** Pick which apps each person can open; PINs are optional.
- **Sessions a grown-up starts.** For people who need it, a grown-up's PIN starts a session from 15 minutes to 8 hours, with a quiet heads-up at 5 and 1 minutes.
- **Rules that hold.** Opening an app that isn't on someone's list, or running out of time, brings them back to Screen Porch.
- **Screen time you can read.** This week's time per person and per app, kept on the TV.
- **Folders or a grid.** Apps are grouped by their own category; hide folders or move apps.
- **Private by design.** No account, no analytics, no ads, and no automatic data transmission. Optional support sharing is controlled by a grown-up.

Choose Porch, City lights, or 8-bit. The sky follows your real sunrise and sunset.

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

- **Beta (now):** test with families on a few Google TV boxes and TVs.
- **Next:** daily limits and bedtime, Screen Porch's own idle and TV-off handling, more backgrounds.
- **Launch:** Google Play: a free home screen, and the household with the Household Key.

## Privacy

Screen Porch collects nothing and has no internet permission. See [PRIVACY.md](PRIVACY.md).

## Tests

```bash
./gradlew testDebugUnitTest
```

Unit tests cover house rules, PINs and recovery, lockout, setup protection, folder sorting, people, screen-time boundaries, themes, trial logic, diagnostics and support QR encoding.

Release signing, checks, public support/privacy hosting, and Play Console steps are documented in [docs/RELEASING.md](docs/RELEASING.md). Screen Porch stays free as a simple home screen: every app, folders or a grid, any look, no profiles, PINs, app limits or screen time. On Play-installed copies the household (profiles, PINs, app limits, timed sessions and screen time) is free for 30 days, then a household gets a week to choose (asked only when a caretaker is on their own time, never while a kid waits): the separate Household Key app, bought on the TV or from a phone via QR code, or the free home screen. Source/sideloaded builds stay free.

## License

GPL-3.0, see [LICENSE](LICENSE). Fonts: Tilt Neon, Fraunces, Figtree and Pixelify Sans under the SIL Open Font License 1.1, and Yellowtail under the Apache License 2.0; their license texts are in [licenses/](licenses/).


Calm-scene recordings: daytime birds (BurghRecords, CC0), sunset beach waves (Alex_Jauk, Pixabay Content License), and nighttime city ambience (Pixabay item 296780). Audio assets have their own licenses; the Pixabay recordings are not licensed under the code’s GPL-3.0. See [audio credits and terms](licenses/Calm-Audio.txt).
