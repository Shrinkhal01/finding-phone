# Stage 2: Bluetooth link and Mac menu-bar app (first end-to-end version)

**Goal:** pair the Mac and phone once. Then **Ring** in the Mac menu bar rings the phone (using stage 1's `Ringer`) and **Stop** stops it, over BLE, with no internet.

Read first: `00-overview.md`, **`protocol.md` (normative)**, and stage 1's "Notes for next stage."

## Part A: Android

1. **`FinderService`:** an always-on foreground service, `foregroundServiceType="connectedDevice"`. It has a low-priority persistent notification ("Finding Phone is ready") and owns:
   - **Advertiser** (`BluetoothLeAdvertiser`): advertise data and scan response exactly per `protocol.md`. Low power, medium TX. Only runs when a key is stored.
   - **GATT server:** a service with the Command and Status characteristics. Command writes go to `CommandVerifier`. Respond with `GATT_SUCCESS` or error `0x80`.
   - **`CommandVerifier`** (pure Kotlin, no Android imports): length, version, HMAC (constant-time), ±60 s window, strictly increasing timestamp (persisted). Returns RING / STOP / PING / Rejected(reason).
   - It wires RING / STOP to `Ringer` (move `RingService` logic in here; one service only) and notifies Status on every `isRinging` change and when the battery % changes by ≥ 5.
2. **Permissions** (add to the setup screen): `BLUETOOTH_ADVERTISE` and `BLUETOOTH_CONNECT` (API 31+, runtime), legacy `BLUETOOTH` / `BLUETOOTH_ADMIN` with `maxSdkVersion="30"`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`. Start the service only once the BT permissions are granted (Android 14 enforces this).
3. **Pairing screen:** "Scan the QR on your Mac" (ZXing), plus a manual entry field. Parse `findingphone:1:<base32>`. Save the key encrypted (Keystore-wrapped AES-GCM, in DataStore). Show "Paired ✓" and the device tag. Add an **Unpair** button that wipes the key and stops advertising.
4. **Tests:** `CommandVerifier` passes all `protocol.md` test vectors, plus rejection cases: bad HMAC, wrong length, old timestamp, replay, future timestamp > 60 s.

## Part B: Mac

1. **Project setup:** `mac/project.yml` (XcodeGen), app "Finding Phone", bundle id `app.findingphone.mac`, macOS 13+, `LSUIElement=YES`, `NSBluetoothAlwaysUsageDescription` = "Finding Phone uses Bluetooth to ring your Android phone." App Sandbox off and Hardened Runtime on for v1 (not distributing via the App Store). Add a unit test target.
2. **`CommandBuilder`** (pure Swift): builds 26-byte commands per `protocol.md` using CryptoKit. XCTest passes all test vectors.
3. **`KeyStore`:** creates a 32-byte random key (`SecRandomCopyBytes`), saves and loads it from the Keychain, and computes the device tag.
4. **`PhoneLink`** (CoreBluetooth central, `@MainActor ObservableObject`):
   - `ring()` / `stop()`: power on → scan for the service UUID → match the device tag in the manufacturer data → connect → discover → subscribe to Status → write the command (with response) → report the result.
   - Timeout after 10 s with "Phone not found nearby. Is Bluetooth on and is the phone in range?"
   - Stay connected while the phone reports ringing, so Stop is instant and the UI shows status. Disconnect after it goes idle.
   - **Don't scan in the background.** Scan only on a user action (stage 3 adds scanning while the menu is open).
   - Don't rely on `CBPeripheral.identifier` staying the same, because Android rotates its Bluetooth address. Always match on the device tag.
5. **Menu (`MenuBarExtra`, window style):**
   ```
   📱 Finding Phone
   ─────────────────────
   [ 🔔 Ring my phone ]      ← big button; becomes [ ⏹ Stop ] while ringing
   Status: Ringing · Battery 64%
   ─────────────────────
   Pair a phone…   |   Quit
   ```
   The menu-bar icon changes while ringing (e.g. `iphone.radiowaves.left.and.right` SF Symbol, or a neutral phone glyph).
6. **Pairing window:** generate the key, show the QR (`CIQRCodeGenerator`, scaled crisp) and the grouped manual code, and "Waiting for phone…". After the phone scans, the user clicks **Test**, which sends PING and shows ✓ when it succeeds. "Re-pair" replaces the key.

## Acceptance checklist (person runs on real devices)

- [ ] Pair by QR in under a minute; PING test shows ✓.
- [ ] Phone locked, screen off, app swiped away from recents → Ring from the Mac rings it within about 3 s.
- [ ] Stop from the Mac silences it; the menu returns to idle.
- [ ] Out of range → a clear "not found" message within 10 s.
- [ ] After Unpair on the phone, the Mac can't ring it.
- [ ] Unit tests pass on both platforms, including the shared test vectors.

## Notes for next stage
_(coding thread fills this in)_
