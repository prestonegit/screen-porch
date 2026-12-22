# Screen Porch privacy policy

_Last updated: December 2, 2026_

Screen Porch is a home screen (launcher) for Android TV and Google TV. It is built so that nothing about your family leaves your TV.

## What we collect

Nothing. Screen Porch has no account, no analytics, no ads, no automatic crash reporting and no application servers. It does not request the internet permission, so it cannot send anything anywhere.

## What stays on your TV

To work, Screen Porch keeps a few things in its own private storage on the TV:

- **People you add**: name, avatar, colour, which apps each person may open, and session settings.
- **PINs**: stored salted and hashed, never as the numbers you typed.
- **Who was using the TV and when**: a short log, kept for 8 days, so screen time can be shown per person.
- **House-rule counts**: how many timed sessions were started and ran to time's up, whose sessions they were, and how many times an app that wasn't on someone's list was closed. Counts only, with no times, app names or viewing history. They're shown to a caretaker on the Household Key screen.
- **Your folder choices**: which folders are hidden and which apps you moved.
- **Local diagnostics**: up to 100 event/error summaries in a file capped at 64 KiB. These contain event codes, exception class names, up to three Screen Porch stack frames, counts and timestamps. They exclude exception messages, profile names, PINs, app package names and viewing history.

This data is not automatically transmitted. Uninstalling Screen Porch, or clearing its storage in Android settings, deletes it. It is excluded from Android backups.

## Optional support sharing

A grown-up can open Support info and choose to display a QR code. Scanning it with a phone transfers a diagnostic summary to that phone. It includes app/Android versions, device model, language, permission status, profile count, trial/key status and the local diagnostic summaries described above. It does not include names, PINs, recovery codes or viewing history.

The support page decodes the summary in your phone's browser. The encoded data is in the URL fragment (after `#`), which is not included in the HTTP request to the website. The website host receives ordinary connection information, such as your phone's IP address and browser information, when serving the page. You choose whether to copy or share the decoded report with support. Clearing app storage deletes the TV's local diagnostic file.

## Permissions and why

- **Accessibility service**: used only to (1) open Screen Porch when you press Home, because Google TV does not let other home screens do this, and (2) see which app is on screen, so Screen Porch can return to its home screen when someone opens an app that is not on their list or their session ends, and show a small time-left reminder. It only learns the app's name. It never reads screen content, what you type, or anything inside other apps.
- **Usage access**: used to count screen time per app this week. The count is worked out on the TV and shown only on the TV.
- **Network state**: used only to show whether a VPN is connected, if the TV has a VPN app. It does not give Screen Porch internet access.
- **Query installed apps**: used to show your apps on the home screen and in folders.

## Children

Screen Porch is used by parents and guardians to set up the TV for their household. It collects no personal information from anyone, including children.

## Open source

Screen Porch is open source under the GPL-3.0 licence, so anyone can check exactly what it does: https://github.com/prestonegit/screen-porch.

## Contact

Questions: https://github.com/prestonegit/screen-porch/issues. Do not include names, PINs, recovery codes or viewing history in a public issue.
