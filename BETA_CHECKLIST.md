# Beta checklist

## Done
- Setup, profiles, optional PINs, folders/grid, per-person apps
- Grown-up-started sessions (15 min – 8 h), heads-up at 5 and 1 min, session-over drawing + birdsong
- Weekly screen time per person and app
- Accessibility disclosure shown before the settings screen opens
- No INTERNET permission; 21 unit tests on rules, folders, people, screen time
- Play listing copy (Claude Docs), demo video and accessibility reviewer video (`marketing/`, not committed)

## Needs you
1. **GitHub repo** – create it (public, GPL-3.0) and push.
2. **License files** – add `LICENSE` (GPL-3.0 text from gnu.org) and the two OFL font license files (Google Fonts pages for Tilt Neon and Yellowtail).
3. **Privacy policy** – fill the placeholders in `PRIVACY.md` and host it (GitHub Pages works). Put the URL in Play Console.
4. **Upload key** – create a release keystore in Android Studio (Build ▸ Generate Signed Bundle) and keep it out of git; then wire `signingConfigs.release`.
5. **Play Console** – developer account, app entry, listing copy, data safety (“no data collected”), accessibility declaration + reviewer video (upload to YouTube, unlisted).
6. **Closed test** – at least 12 testers opted in for 14 days before production access (new personal accounts).
7. **Screenshots** – retake on the release build.

## Known gaps (fine for beta)
- No billing yet: the beta is free.
- Welcome-screen QR code not built.
- Usage access must be granted for the screen-time line.
- Kids can still open the system quick-settings panel.
