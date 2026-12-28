# finding-phone: overview and design

> Planning doc. Read this first, then the stage file you are building. Stage files assume you've read this and `protocol.md`.

## 1. Why this exists

Mac users with Android phones have no one-click "find my phone." The usual case: **you're at home, in a hurry, and the phone is somewhere in the house.** You can ask someone to call it, but that only works if the phone isn't on silent or vibrate.

Google Find Hub (formerly Find My Device) can ring the phone from a Mac browser, but it needs internet, a Google sign-in and several clicks. This project wins on:

- **One click from the Mac menu bar.**
- **It rings as loud as possible, whatever mode the phone is in** (normal, vibrate, silent or Do Not Disturb).
- **No internet, server or account needed.** It works over Bluetooth Low Energy (BLE).
- **Almost no battery drain on the phone.**
- **Warmer / colder:** the menu shows signal strength so you can home in on the phone (stage 3).

## 2. Goals, non-goals, anti-goals

**Goals (v1):** Mac menu-bar app plus Android companion app. You pair them once. After that, clicking "Ring" makes the phone blare at max volume until it's stopped, and the menu shows how close it is.

**Non-goals for v1:** finding the phone outside Bluetooth range (about 10 to 30 m), GPS or map location, iPhone, Windows or Linux, multiple users or accounts, publishing to the Play Store or Mac App Store.

**Anti-goals (count as failure even if it "works"):**
- It drains the phone battery noticeably. Target: **≤ 2 % per day** from the companion app.
- Anyone nearby with the app can ring your phone. Commands must be authenticated.
- It leaves the phone stuck at max volume or with Do Not Disturb off after ringing. Always restore the user's settings.
- Android quietly kills it in the background, so it fails when you need it.

## 3. Approaches considered

| Approach | Trade-off | Decision |
|---|---|---|
| **BLE only:** phone advertises, Mac connects and sends a signed ring command | Low power, offline, no server. Home range only. | **Chosen for v1** |
| BLE plus Firebase Cloud Messaging fallback | Rings from anywhere, but needs a Firebase project and internet | Later (stage 5) |
| Same Wi-Fi / LAN | Simple, but Android sleeps background network listeners, so it's unreliable | Rejected |
| Just open Find Hub in the browser | Already exists; slow and needs internet | Rejected (it's the bar to beat) |

## 4. Architecture

```
┌──────────── Mac (menu bar app, Swift) ────────────┐        ┌──────── Android (Kotlin) ────────┐
│ MenuBarExtra UI  ── Ring / Stop / proximity       │        │ Foreground service (always on)   │
│ BLEManager (CoreBluetooth central)                │  BLE   │  • BLE advertiser (low power)    │
│   scan → connect → write signed command  ─────────┼───────►│  • GATT server: Command, Status  │
│   read RSSI for warmer/colder            ◄────────┼────────│  • Verifies HMAC + replay        │
│ Keychain: shared 32-byte key                      │        │ Ringer: alarm stream, max vol,   │
│ Pairing window: shows QR with key                 │        │   override DND, vibrate, flash   │
└───────────────────────────────────────────────────┘        │ Pairing: scans the Mac's QR      │
                                                             └──────────────────────────────────┘
```

- **The phone is the BLE peripheral.** It advertises all the time in low-power mode and runs a GATT server.
- **The Mac is the BLE central.** It only scans while the menu is open or a ring is in progress, never all the time.
- **Security:** a 32-byte shared key. Every command carries a timestamp and an HMAC (see `protocol.md`).
- **Pairing:** the Mac creates the key and shows it as a QR code. The phone scans it. Typing the code by hand is the fallback.

## 5. Tech decisions (made in planning; change only with a reason)

| Area | Choice |
|---|---|
| Repo layout | Monorepo: `android/`, `mac/`, `docs/plans/` |
| Android | Kotlin, Jetpack Compose, Gradle Kotlin DSL, **minSdk 29, targetSdk 35** (bump to the latest stable if newer) |
| Android QR scan | ZXing (`com.journeyapps:zxing-android-embedded`), so there's no Google Play services dependency |
| Android key storage | AES key in Android Keystore wraps the shared key, stored in DataStore |
| Mac | Swift, SwiftUI `MenuBarExtra`, **macOS 13+**, `LSUIElement = YES` (no Dock icon) |
| Mac project | **XcodeGen** (`mac/project.yml`) so the project file is text the coding agent can write. Run `xcodegen` to generate the `.xcodeproj` (don't commit it). |
| Mac crypto / storage | CryptoKit (HMAC-SHA256), Keychain |
| Mac QR | CoreImage `CIQRCodeGenerator` |
| Tests | Android: JUnit for the protocol and replay logic. Mac: XCTest for command encoding. **Both must pass the shared test vectors in `protocol.md`.** |

## 6. Stages

Each stage is a self-contained hand-off for one coding thread. Build them in order: each one ends with something you can run and check.

| # | File | Result you can check |
|---|---|---|
| 1 | `01-android-loud-ring.md` | A test button on the phone makes it ring at max volume on silent, vibrate and DND, then restores settings |
| 2 | `02-ble-link-and-menu-bar.md` | Pair Mac ↔ phone; "Ring" in the Mac menu bar rings the phone; "Stop" stops it |
| 3 | `03-warmer-colder.md` | Menu shows live signal strength and a warmer/colder hint |
| 4 | `04-reliability-battery-polish.md` | Survives reboot and OEM battery killers, battery cost measured, hotkey, launch at login |
| 5 | `05-later-ideas.md` | Backlog, not for building yet |

## 7. Rules for coding threads

- Read `00-overview.md`, `protocol.md` and your stage file. Don't change the protocol without updating `protocol.md` and both platforms.
- Do only your stage. Write follow-ups down in the stage file's "Notes for next stage" section.
- Commit in small steps with clear messages, on a branch named `stage-N-<short-name>`.
- Finish by ticking the stage's acceptance checklist and listing anything you couldn't verify. Real-device checks need the person, so leave clear steps for them.

## 8. Prerequisites on the person's machine

- Android Studio (with SDK and platform-tools / `adb`) and an Android phone with USB debugging on
- Xcode 15+ and `brew install xcodegen`
- Bluetooth permission granted to the Mac app when asked
