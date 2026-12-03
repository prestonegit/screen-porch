# Releasing Screen Porch

## Signing

Both Gradle modules use the same `release-signing.properties` (ignored by Git), based on `release-signing.properties.example`. Keep the keystore outside the repository. Alternatively set `SCREENPORCH_STORE_FILE`, `SCREENPORCH_STORE_PASSWORD`, `SCREENPORCH_KEY_ALIAS`, and `SCREENPORCH_KEY_PASSWORD`. Missing signing configuration stops release packaging; debug builds and lint still work without credentials.

A private upload key was created at `/Users/preston/keys/screenporch-upload.p12` on December 2, 2026. Its password is in the local ignored properties file. An encrypted backup of both was created and verified at `/Volumes/PlexDrive/Screen Porch Signing Backup/screenporch-signing-2026-12-02.tar.enc`. Its separate password is in `/Users/preston/keys/screenporch-backup-password.txt`; save that password in your password manager before publishing. Neither belongs in source control or support reports. The public upload certificate is exported in `docs/upload-certificate.pem` for Play Console; it contains no private key.

Google Play App Signing uses a different concept from an upload key: Google signs installed apps with the **app signing key**. When enrolling Household Key, choose **Use the same key as another app in this account** and select Screen Porch. `Plan.readKey()` requires matching installed signatures. Using the same upload key alone is insufficient. Verify the actual Play-installed pair through an internal test track.

## Checks and artifacts

```sh
./gradlew testDebugUnitTest lintRelease assembleDebug bundleRelease
python3 scripts/prepare-pages.py --check
node scripts/test-support-page.cjs
```

Bundles: `app/build/outputs/bundle/release/app-release.aab` and `key/build/outputs/bundle/release/key-release.aab`. Increase each version code before uploading a replacement version. Do not publish debug or acceptance builds.

An isolated TV test build uses `./gradlew :app:assembleDebug -PacceptanceBuild`. It has application ID `app.screenporch.tv.acceptance`, so it does not overwrite real profiles or PINs. It is still a launcher: do not make it the default home app, and restore Accessibility services, font scale, and other TV settings after testing. Remove the acceptance app when finished.

## Public support and privacy

Run `python3 scripts/prepare-pages.py` to generate `public/` from `support/index.html` and `PRIVACY.md`. Run `python3 scripts/publish-pages.py` with authenticated GitHub CLI to publish **only** `public/` to the root of the `gh-pages` branch. GitHub Pages must serve that branch with HTTPS. Never publish the project root or local credentials.

- Support: https://prestonegit.github.io/screen-porch/support/
- Privacy: https://prestonegit.github.io/screen-porch/privacy/

The QR payload is a URL fragment decoded locally in the browser; it is not sent in the website request. Test scanning on a real phone, including the browser fallback-code field, before each release.

## Play Console tasks

These require the owner's Play Console account and cannot be completed by local build checks:

- Create/verify both app entries, package IDs, pricing and Play App Signing configuration.
- Upload signed bundles to internal testing; verify the purchase/key unlock on Play-installed apps.
- Supply listing, privacy URL, target audience, content rating and accurate Data safety answers, accounting for optional user-initiated support exports.
- Complete the Accessibility declaration and reviewer video; ensure the listing explains the service and parental-control behavior.
- Review any account-specific testing/production-access requirements shown by Play Console.
- Capture final screenshots from the release build and run the device matrix in `BETA_CHECKLIST.md`.

Do not mark public production ready until the external steps and device checks have evidence.
