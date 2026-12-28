# Phase 2: Ring the phone from the Mac, offline

**Goal:** pair once. After that, **Ring** in the Mac menu bar rings the phone over Bluetooth, and **Stop** stops it.

Read first: `00-overview.md`, `protocol.md`, and the notes in `01-phone-ring.md`.

## Part A: Android

- [ ] **1. `CommandVerifier`,** plain Kotlin, tests first. It passes every vector in `protocol.md`, and rejects a wrong key, length, version or command, a reused challenge and a missing challenge.
- [ ] **2. `FinderService` becomes always-on:** type `connectedDevice`, a quiet permanent notification "Ready to be found". It runs only when paired and holds the broadcaster and the GATT server from `protocol.md`. An accepted RING or STOP goes to `Ringer`.
- [ ] **3. Bluetooth off and on:** listen for `ACTION_STATE_CHANGED`. When off, the notification says "Bluetooth is off, so this phone can't be found". When it comes back, broadcast again.
- [ ] **4. Pairing:** scan the QR, or type the key. Show "Paired". **Unpair** deletes the key and stops the service.
- [ ] **5. Permissions:** `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `CAMERA` (for the QR only), `FOREGROUND_SERVICE_CONNECTED_DEVICE`, and the older Bluetooth permissions for API 30 and below. Start the service only after they are granted.

## Part B: Mac

- [ ] **6. Mac project without Xcode.** Replace the scaffold as described in overview section 5. `mac/Package.swift` has three targets: `FindingPhoneCore` (logic), `FindingPhone` (the app) and `FindingPhoneChecks` (tests). `mac/scripts/bundle.sh` builds, creates `Finding Phone.app` with its `Info.plist`, and signs it. The plist needs bundle id `app.findingphone.mac`, `LSUIElement` true, and `NSBluetoothAlwaysUsageDescription`: "Finding Phone uses Bluetooth to ring your phone." Always run the bundled app, because macOS needs that text to allow Bluetooth.
  Do this first and have the person open the empty menu, since nothing in `mac/` has been compiled yet.
- [ ] **7. `CommandBuilder`,** plain Swift in `FindingPhoneCore`, checks first. It passes every vector in `protocol.md`.
- [ ] **8. `KeyStore`:** make the 32-byte key with `SecRandomCopyBytes` and keep it in the Keychain.
- [ ] **9. `PhoneLink`** (CoreBluetooth): scan for the service, match the tag, connect, subscribe, read the challenge, send. Stay connected while ringing, so Stop is instant. Disconnect when idle. Never scan unless the person has clicked something.
- [ ] **10. `RingController`** states, tested with a fake `PhoneLink`:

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
- [ ] **11. Pairing window:** the QR, the typed code, and a **Test connection** button that sends PING.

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

_(The coding thread fills this in: seconds to ring, rooms reached, anything the phone maker's software did.)_
