# Phase 2: Ring the phone from the Mac, offline

**Goal:** pair once. After that, **Ring** in the Mac menu bar rings the phone over Bluetooth, and **Stop** stops it.

Read first: `00-overview.md`, `protocol.md`, and the notes in `01-phone-ring.md`.

## Part A: Android

- [ ] **1. `CommandVerifier`,** plain Kotlin, tests first. It passes every vector in `protocol.md`, and rejects a wrong key, length, version or command, a reused challenge and a missing challenge.
- [x] **2. `FinderService` becomes always-on:** type `connectedDevice`, a quiet permanent notification "Ready to be found". It runs only when paired and holds the broadcaster and the GATT server from `protocol.md`. An accepted RING or STOP goes to `Ringer`.
- [x] **3. Bluetooth off and on:** listen for `ACTION_STATE_CHANGED`. When off, the notification says "Bluetooth is off, so this phone can't be found". When it comes back, broadcast again.
- [x] **4. Pairing:** scan the QR, or type the key. Show "Paired". **Unpair** deletes the key and stops the service.
- [x] **5. Permissions:** `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `CAMERA` (for the QR only), `FOREGROUND_SERVICE_CONNECTED_DEVICE`, and the older Bluetooth permissions for API 30 and below. Start the service only after they are granted.

## Part B: Mac

- [x] **6. Mac project without Xcode.** Replace the scaffold as described in overview section 5. `mac/Package.swift` has three targets: `FindingPhoneCore` (logic), `FindingPhone` (the app) and `FindingPhoneChecks` (tests). `mac/scripts/bundle.sh` builds, creates `Finding Phone.app` with its `Info.plist`, and signs it. The plist needs bundle id `app.findingphone.mac`, `LSUIElement` true, and `NSBluetoothAlwaysUsageDescription`: "Finding Phone uses Bluetooth to ring your phone." Always run the bundled app, because macOS needs that text to allow Bluetooth.
  Do this first and have the person open the empty menu, since nothing in `mac/` has been compiled yet.
- [ ] **7. `CommandBuilder`,** plain Swift in `FindingPhoneCore`, checks first. It passes every vector in `protocol.md`.
- [x] **8. `KeyStore`:** make the 32-byte key with `SecRandomCopyBytes` and keep it in the Keychain.
- [x] **9. `PhoneLink`** (CoreBluetooth): scan for the service, match the tag, connect, subscribe, read the challenge, send. Stay connected while ringing, so Stop is instant. Disconnect when idle. Never scan unless the person has clicked something.
- [x] **10. `RingController`** states, tested with a fake `PhoneLink`:

| State | Menu shows |
|---|---|
| idle | **Ring my phone** |
| searching | "Looking for your phone…" and **Cancel** |
| searching, after 15 s | "Not found yet. Carry the Mac to another room. I'm still looking." |
| ringing | "Ringing" and **Stop** |
| not found, after 2 min | "Couldn't find it. The phone may be off, out of range, or have Bluetooth off." and **Try again** |
| Bluetooth off or not allowed on the Mac | says which, with a button to the right settings page |
| not paired | **Pair a phone** |

  Say "Ringing" only after the phone reports it. If the link drops while ringing, say "Lost contact. It stops by itself within 2 minutes." and offer **Ring again**. A second click while searching does nothing.
- [x] **11. Pairing window:** the QR, the typed code, and a **Test connection** button that sends PING.

## Check with both devices (the person)

Turn off Wi-Fi on the Mac, and Wi-Fi and mobile data on the phone, but leave Bluetooth on. Keep it that way for every row.

- [ ] Pairing works, and Test connection succeeds.
- [ ] Phone locked and on silent: Ring works. Note the seconds taken.
- [ ] The same after 30 minutes untouched.
- [ ] The same after swiping the app away from recent apps.
- [ ] Stop on the Mac works. Stop on the phone works, and the Mac notices.
- [ ] Ring three times in a row. Each one works.
- [ ] From the farthest room: note whether it is reached.
- [ ] Bluetooth off on the phone: the Mac says "Not found yet" at 15 s and gives up at 2 min.
- [ ] After Unpair, the Mac cannot ring it.

## Notes for next phase

**Built 2026-12-28 (code and checks only; nothing here has run between the two devices yet).**

- **Android:** `./gradlew test assembleDebug` passes (9 + 10 JVM tests, including the protocol vectors). versionCode 2, versionName 0.2, still no `INTERNET` permission, still targetSdk 34. New code is in `link/` (`Base32`, `Protocol`, `CommandVerifier`, `PairingStore`, `BleLink`). `FinderService` is now the owner of both `Ringer` and `BleLink`.
- **Mac:** `swift run FindingPhoneChecks` passes (protocol vectors, plus every row of the state table with a fake link and fake clock). `scripts/bundle.sh` makes `mac/build/Finding Phone.app`. The app launched and stayed running for 6 seconds. Bluetooth itself is untested.
- **Run the Mac app with `open`, never the binary inside it.** Started from a shell, macOS blames the shell for the Bluetooth request and kills the app because the shell has no usage text.
- **Signing certificate (the person does this once):** Keychain Access → menu Keychain Access → Certificate Assistant → Create a Certificate. Name `Finding Phone Dev`, Identity Type Self Signed Root, Certificate Type Code Signing. Then re-run `scripts/bundle.sh`; it signs with that name when it exists. Until then builds are ad-hoc signed and macOS may ask for Bluetooth permission again after each build.
- **Updates on the phone:** the APK is signed with the debug key in `~/.android/debug.keystore`, which Android Studio made once. Keep that file. If it is lost, the phone refuses the update and the app must be uninstalled first (the pairing is lost too).
- **Choices to recheck:** `BleLink` restarts broadcasting after every disconnect. The service type is `connectedDevice` while idle and adds `mediaPlayback` while ringing. The key is stored in the Mac Keychain as `app.findingphone.mac` / `pairing-key`.
- **Not done on purpose:** start after phone reboot, battery numbers, Samsung background limits (phase 3). The service only restarts when the app is opened or the system restarts it.
- **Likely trouble to look for first:** if the Mac never finds the phone, check that the phone shows "Ready to be found" and that the Mac was allowed Bluetooth. If Mac finds it but the ring is refused, the two key copies differ: pair again.
