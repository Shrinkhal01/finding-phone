# Phase 4: release to the public

**Goal:** a stranger can download both apps from GitHub Releases, install them, and trust what the README says.

## Versioning
- One file, `VERSION`, holds `x.y.z` (semantic versioning: x breaks things, y adds features, z fixes bugs).
- Mac: `mac/scripts/bundle.sh` writes it into the app's Info.plist.
- Android: Gradle reads it for `versionName`, and sets `versionCode = x*10000 + y*100 + z` (0.4.0 → 400, 1.0.0 → 10000), so it always rises.
- To release: edit `VERSION`, commit, tag `vX.Y.Z`.

## 0.5.3 (self-healing service, battery row)
- Evidence: service entries starting at 0xAC and 0xCA worked; at 0xBB the Mac connected, found the service, subscribed, and the phone app never saw the request (four Mac identities, 35 minutes). A fresh registration cleared it once.
- Suspected, not confirmed: closing the old Bluetooth server and opening a new one in the same moment (the close is asynchronous). The phone now clears the old service, waits 1.5 s after any close before opening the next, and logs the result of adding the service.
- Self-heal: if a Mac connects and sends no request within 4 s, the phone rebuilds its service (logged with the reason). Limited to one per 5 s and four per 10 minutes. The Mac waits 3 s after such a drop and connects again; Test now allows 30 s and three retries.
- Battery row: Allow tries the direct request, then the battery list, then the app's Settings page; a second button and a hint say to choose Battery, then Unrestricted.

## 0.5.2 (service kept, Mac retries)
- The phone keeps its Bluetooth service registered across app opens, unpair and re-pairing (it only stops broadcasting, or changes key and tag). It is rebuilt only if the broadcast dies or Bluetooth is turned off.
- The Mac drops and retries a connection the phone's app has not answered within 6 s (twice).
- The phone log also records each answered read and each subscribe request.
- Cause still unproven: the Mac log shows a live discovery at the failing attempt, so a stale Mac memory is not established. A phone-side stuck registration is the other candidate. See the thread notes.

## 0.5.1 (Bluetooth hardening)
- The phone answers a command as soon as its signature is checked, then carries it out; all Bluetooth callbacks are moved to the main thread; errors are caught and logged; a failed broadcast is retried and the status line is only green while the broadcast runs; a late disconnect of an old link can no longer wipe a newer one; a local Bluetooth log is viewable and copyable in the app.
- Reason: the Mac connected but the phone's app sometimes did not answer (see the thread notes). The cause was not confirmed on a phone, so test after installing.

## Decisions (2026-12-28)
- First public release: **0.5.0 beta**. 1.0.0 comes after the offline, three-day and battery checks pass.
- Android signed with a **new private release key**. MIT licence. Logo D.
- Only tunes we may use: Gran Vals is removed (Nokia holds it as a trademark). Left: Find pings, Für Elise, Rondo alla Turca.

## Signing
- **Android key:** you make it yourself and choose its password. The password must never go into a chat, a file in the repository or a typed command. Back the key file up in two places: lose it and nobody can update the app.
  ```bash
  mkdir -p ~/finding-phone-keys && keytool -genkeypair -v -keystore ~/finding-phone-keys/release.p12 -storetype PKCS12 -alias finding-phone -keyalg RSA -keysize 4096 -validity 10000
  ```
  `keytool` asks for the password itself. Use the same one when it asks for the key password. The folder is outside the repository.
- Moving from the debug key means uninstalling the phone app and pairing again once.
- **Mac:** no paid Apple certificate, so the app is not notarized and macOS warns. The README gives the Open Anyway steps.

## Before the first public release
- [ ] Logo D merged
- [x] Gran Vals removed, MIT licence added
- [ ] Release key made and backed up twice
- [ ] Release files tested on your own phone before publishing
- [x] Sound files were generated in this project (tunes are public domain)

## Before 1.0.0
- [ ] Offline test (internet off), three-day idle test, battery reading
- [ ] A second phone model

## Release steps
`scripts/package-release.sh` builds both apps into `dist/` with checksums. Then tag `v0.5.0`, push, and attach `dist/*` in GitHub → Releases → Draft a new release, ticking **Set as a pre-release**.
