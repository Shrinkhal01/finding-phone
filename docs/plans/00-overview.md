# finding-phone: overview and design (offline)

> Read this first, then `protocol.md`, then the phase file you are building. Rewritten 2026-12-28.
>
> **Status: the person chose the small phone app on 2026-12-28.** Section 2 records what the other routes gave up.

## 1. What we are building

A Mac menu-bar app that rings a lost Android phone at home, with no internet on either device.

**Success:** one click on the Mac, and within about 10 seconds the phone rings at full alarm volume, even on silent, weeks after setup and without anyone having looked after it.

**Failure, even if it seems to work:**
- It needs internet, an account or a server.
- It quietly stopped working before the day it was needed.
- It uses more than 2% of the phone's battery per day.
- Someone else nearby can ring the phone.
- It leaves the phone's volume or Do Not Disturb changed.

## 2. Why the wishes conflict

The person asked for: offline, any time, loud in any mode, little battery, and preferably no phone app. We found no route that gives all five.

| Route | Offline | Loud on silent | Works weeks later | No phone app | Main cost |
|---|---|---|---|---|---|
| **Small phone app over Bluetooth** (chosen) | Yes | Yes, phone speaker at alarm volume | Yes, if phase 3 passes | **No** | One app, installed once |
| **Bluetooth beeper tag stuck on the phone** | Yes | **Only as loud as its buzzer** | Yes, until its coin battery runs out | Yes | Buy it, attach it, change the battery |
| **Wi-Fi debugging (adb)** | Yes | Should be. Untested. | **No** | Yes | Can switch off unnoticed |
| Google Find Hub | **No** | Yes | Yes | Yes | Internet on both devices |

**Why the phone app:** loudness and "any time" were firm wishes. "No app" was put as "I would love it if". Something has to be listening on the phone when the Mac calls, and Android offers no built-in listener that rings on silent.

### Details behind the table

- **Tag.** Simple "iTag" style tags beep when any computer writes one byte to them over Bluetooth ([example][itag]). The Mac can do that directly. It rings even if the phone is off. Loudness and battery life for these cheap tags are not documented in what we found. Louder tags exist, such as one [advertised at 120 dB][chipolo], but those are made to ring through Apple's or Google's finder, and we found no documented way for our own Mac app to ring them.
- **Wi-Fi debugging.** Android 17 turns it [off on untrusted networks and back on at trusted ones][adb2], which is better than before. Google's page does not say what happens after a restart. See `archive-find-hub/03-optional-offline-ring.md`.
- **The Mac pretending to be a Bluetooth keyboard**, to press volume and play keys. macOS [no longer lets apps do this][hid].
- **Samsung Routines.** A Samsung phone can run a routine when a [Bluetooth device connects][routine], with no installed app. We found volume and "open an app" actions, but no documented action that rings on silent. Worth a 10-minute try only if the phone is a Samsung.
- **An existing app.** [KDE Connect][kde] already has "Ring my phone" and Mac and Android versions, and works over the local network or Bluetooth. It is a much bigger app (clipboard, files, notifications). It is a fair stopgap, and a reason to stop if it turns out to be good enough.

## 3. Limits to know before building

- **Range.** Bluetooth covers a home, not a city. Thick walls or another floor may mean carrying the Mac around. No offline route can ring a phone left somewhere else.
- **The phone must be on, with Bluetooth on.** If someone turns Bluetooth off, the app warns on the phone, but the Mac cannot reach it.
- **"Total silence" Do Not Disturb** blocks even alarms. The app will try to lift it, and phase 1 tests whether the phone allows that. If not, the fix is one phone setting.
- **Phone makers** sometimes kill background apps. Phase 3 exists for this.
- **Privacy.** While Bluetooth is on, the phone broadcasts a fixed 4-byte tag, so someone nearby could recognise the same phone again. It carries no name or personal data. A rotating tag is in `05-later-ideas.md`.

## 4. How it works

```
Mac menu-bar app (Swift)                         Android app (Kotlin)
  Ring / Stop                                      always-on service
  looks for the phone only after a click           low-power Bluetooth broadcast
        │                                                │
        ├── 1. find the broadcast with our tag ◄─────────┤
        ├── 2. connect, read a random challenge ◄────────┤
        ├── 3. send RING, signed with the shared key ───►│ check signature → ring
        └── 4. show "Ringing", offer Stop ◄──────────────┘
```

- The phone broadcasts and the Mac searches, so the phone never has to scan.
- They are paired once with a QR code. The Mac makes a random key, and the phone scans it.
- Each command is signed over a fresh random challenge, so it cannot be copied and replayed, and the two clocks need not agree.

## 5. Tech decisions

| Area | Choice |
|---|---|
| Layout | `android/`, `mac/`, `docs/plans/` |
| Android | Kotlin, Jetpack Compose, Gradle Kotlin DSL, package `app.findingphone`, minSdk 29, latest stable compileSdk |
| **targetSdk 34, on purpose** | Apps targeting 35+ [cannot turn off Do Not Disturb][dnd15]. Apps targeting 37 face [extra limits on background sound][audio17]. Fine for a personal install, not for the Play Store. |
| QR scan | `com.journeyapps:zxing-android-embedded` (no Google services) |
| Key on the phone | Private `SharedPreferences` in device-protected storage, so it can be read before the first unlock after a restart. The key can only ring this phone. |
| Mac | Swift, SwiftUI `MenuBarExtra` (window style), macOS 13+, CoreBluetooth, CryptoKit, Keychain |
| Mac project | A Swift package, built with `swift build`, plus `mac/scripts/bundle.sh` to make the `.app`. **Full Xcode is not needed,** only Apple's Command Line Tools, which this Mac has. No sandbox. Do not use `#Preview` or packages that contain it, because it may not build without Xcode. |
| Mac signing | One self-signed "Code Signing" certificate made in Keychain Access, used for every build, so that macOS should not ask for permissions again each time. |
| Mac tests | A small command-line target, `swift run FindingPhoneChecks`, that exits with an error if a check fails. The usual test library, XCTest, [comes with Xcode][xctest]. |
| Internet | The Android manifest must **not** request `INTERNET`. The Mac app makes no network calls. |

**Installing on the phone:** **no USB debugging**, because the person's banking apps refuse to work while it is on. Android Studio builds an APK (`./gradlew assembleDebug`, file at `android/app/build/outputs/apk/debug/app-debug.apk`). Copy it to the phone (cable file transfer, LocalSend or a messaging app), open it there, and allow installs from that app when asked. On Samsung, Settings → Security and privacy → **Auto Blocker** may block this: turn it off for the install, then back on. Updates are installed the same way over the old copy.

**The `mac/` folder** holds a scaffold from the Find Hub plan. It has never been compiled. Phase 2 may reuse `FindingPhoneApp.swift`, `MenuView.swift` and `Theme.swift`, and removes the rest, including `project.yml` and the `.xcodeproj`.

**Look (both apps):** background `#1E1E1E`, cards `#242424`, 1 px `#3A3A3A` borders, 3 px corners. Primary button `#E95420` with `#1A0802` text. Text `#F2F2F2`, secondary `#C5C5C5`. Success `#8AE234`, warning `#FCE94F`, error `#EF2929`. Ubuntu font if available, otherwise the system font. Flat and compact.

## 6. Phases

| # | File | Result |
|---|---|---|
| 1 | `01-phone-ring.md` | A test button on the phone rings it at full volume in every mode |
| 2 | `02-bluetooth-link.md` | Ring in the Mac menu bar rings the phone, offline |
| 3 | `03-works-every-time.md` | Still works after restarts and days untouched; battery measured |
| 4 | `04-warmer-colder.md` | The menu shows whether you are getting closer |
| 5 | `05-later-ideas.md` | Backlog |

Phase 1 comes first because it settles the riskiest question, ringing on silent, on the real phone. The finder is usable after phase 2 and can be trusted after phase 3.

## 7. Rules for coding threads

- Do only your phase. Write follow-ups in its "Notes for next phase".
- `protocol.md` is the only source for the Bluetooth details. Change it there first, then on both sides.
- The folder is not a git repository yet. Give the person the git commands to run instead of running them. They are learning git.
- Warn the person before anything makes their phone ring.
- Do not tick a real-phone check unless the person ran it.
- Needed on the Mac: Command Line Tools (already there), Android Studio (free; check whether it is installed), and a way to copy a file to the phone (cable file transfer, LocalSend or similar). No USB debugging.

[xctest]: https://forums.swift.org/t/will-swift-testing-allow-testing-w-o-xcode-on-macos/73843
[itag]: https://github.com/mcauser/micropython-aioble-itag
[chipolo]: https://www.tomsguide.com/home/smart-home/forget-airtags-chipolos-new-item-trackers-are-louder-and-work-with-both-apple-and-google
[adb2]: https://developer.android.com/blog/posts/introducing-fast-and-reliable-wireless-debugging-with-android-debug-bridge-adb-wi-fi-2-0
[hid]: https://www.github.com/ArthurYidi/Bluetooth-Keyboard-Emulator
[routine]: https://www.engadget.com/2330842/samsung-galaxy-phone-useful-modes-routines/
[kde]: https://userbase.kde.org/KDEConnect
[dnd15]: https://developer.android.com/about/versions/15/behavior-changes-15
[audio17]: https://developer.android.com/about/versions/17/changes/bg-audio
[verify]: https://developer.android.com/developer-verification/guides/faq
