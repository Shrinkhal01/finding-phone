# finding-phone: overview and design (Mac app only)

> Read this first, then the phase file you are building. Rewritten 2026-12-28. The older design with an Android app is in `archive-android-app/`.

## 1. What we are building

A Mac menu-bar app that rings a lost Android phone, mainly when it is somewhere at home and on silent. **Nothing is installed on the phone.** One-time changes in the phone's own settings are allowed.

The ringing is done by **Google Find Hub**, which is part of Google's services on most Android phones. The Mac app opens Find Hub in the person's own browser and, once they turn it on, presses **Play sound** for them.

**Success:** one click on the Mac, and the phone rings at full volume while on silent or vibrate, with no extra battery use on the phone.

## 2. Routes compared

"Documented" means the vendor or source code says so. "Reported" means a user or third-party article says so. Nothing here has been tried on the person's phone yet.

| | Find Hub in the person's browser | adb over Wi-Fi |
|---|---|---|
| Phone setup | Signed in to Google, Find Hub on. Often already true. | Developer options, Wireless debugging on, pair with the Mac |
| Silent / vibrate | Full volume for 5 minutes ([documented][help]) | Should work through the alarm volume. Untested. |
| Do Not Disturb | **Not documented.** One [report][dnd] of no sound, where the advice was to allow alarms. | We could turn it off by command first. Untested. |
| Phone restarts | No setting to turn back on. Ringing before the first unlock is untested. | Wireless debugging is off again ([reported][ray]) |
| Wi-Fi changes | Works on any internet connection, including mobile data | Android 11 turns it off ([source code][aosp]). Android 17 turns it back on when a trusted network returns ([reported][a17]). |
| Needs internet | Yes, on both the Mac and the phone | No, only the same Wi-Fi |
| Extra battery | None from us | Small, not measured |
| Main drawback | Google can change the page. One-click ring needs a Chrome setting. | Off when you need it. ICICI Bank, for example, [asks customers to turn USB debugging off][icici]. |

**Decision: Find Hub.** A finder must work weeks after setup without being looked after. adb fails that test, because one restart or Wi-Fi change can switch it off unnoticed. It stays as an optional extra in phase 3.

### Routes ruled out

- **Find Hub inside our own window (`WKWebView`).** Google [blocks account sign-in from embedded frameworks][embed]. Do not get around this by faking the browser's identity.
- **Unofficial Find Hub clients**, such as [GoogleFindMyTools][gfmt]. They keep Google login secrets in a file on disk, call themselves experimental, and are GPL-3.0.
- **The Mac acting as a Bluetooth hands-free kit.** An [existing project][bridge] controls calls this way, but we found no command that makes the phone ring itself at full volume.
- **Calling the phone.** It stays quiet on silent, which is the problem we started with.

## 3. What is lost without a phone app

- **No internet, no ring.** This applies to the Mac and the phone.
- **Do Not Disturb is not guaranteed.** We cannot override it from the Mac. The fix is a one-time phone setting (section 4), and it must be tested.
- **No warmer/colder display.** Find Hub gives a map location, which is too coarse inside a house.
- **We depend on Google.** If the page changes, one-click ring stops until we update it. The app then leaves Find Hub open so the person can press the button.
- **We cannot prove the phone is ringing.** The app only knows that it pressed the button.

## 4. One-time setup

**Phone**
1. Settings → Google → Find Hub (the path varies by phone): make sure it is on.
2. Settings → Modes or Do Not Disturb → "Alarms & other interruptions" (the name varies): allow **alarms**. Do this for every mode in use, including bedtime.

**Mac**
1. In Chrome, open <https://www.google.com/android/find> with the phone's Google account. Google may ask for the phone's screen lock PIN.
2. Only for one-click ring: in that Chrome profile, turn on View → Developer → **Allow JavaScript from Apple Events**. Then allow Finding Phone to control Chrome when macOS asks.

> **Security cost of step 2:** any Mac app that has macOS permission to control Chrome can then run scripts in any open tab, including signed-in ones. The app must say this before the person turns one-click ring on. Without it the app still works, with one extra press on the page.

## 5. How it works

```
Menu-bar click → open Find Hub in Chrome (their own sign-in)
                   ├─ one-click ring OFF → person presses Play sound
                   └─ one-click ring ON  → app presses Play sound in that one tab
                                             └─ can't? leave the tab open and say why
Google → phone rings
```

## 6. Tech decisions

| Area | Choice |
|---|---|
| App | Swift, SwiftUI `MenuBarExtra` (window style), macOS 13+, `LSUIElement = YES`, bundle id `app.findingphone.mac`, name "Finding Phone" |
| Project | XcodeGen (`mac/project.yml`). Do not commit the `.xcodeproj`. |
| Sandbox / Hardened Runtime | Both off for now (personal use, not the App Store) |
| Signing | Apple Development certificate from a free Personal Team. With ad-hoc signing, macOS may ask for permission again after each rebuild. |
| Chrome control | `/usr/bin/osascript` run with `Process`, only on the tab the app opened |
| Storage | `UserDefaults`, settings only. Never store Google passwords, cookies or tokens. |
| Dependencies | None in phase 1 |

**Look:** background `#1E1E1E`, cards `#242424`, 1 px `#3A3A3A` borders, 3 px corners. Primary button `#E95420` with `#1A0802` text. Text `#F2F2F2`, secondary `#C5C5C5`. Success `#8AE234`, warning `#FCE94F`, error `#EF2929`. Ubuntu font if installed, otherwise the system font. Flat, compact, no glow or blur.

## 7. Phases

| # | File | Result |
|---|---|---|
| 1 | `01-mac-ring.md` | Click Ring on the Mac and the phone rings |
| 2 | `02-everyday-use.md` | Shortcut, launch at login, Stop, setup guide, phone choice |
| 3 | `03-optional-offline-ring.md` | Optional: ring over home Wi-Fi with no internet |
| 4 | `04-later-ideas.md` | Backlog |

## 8. Rules for coding threads

- Do only your phase. Write follow-ups in its "Notes for next phase".
- The folder is not a git repository yet. Give the person the git commands to run at the end of each task instead of running them. They are learning git.
- Never press Play sound on the person's real phone without asking. It rings at full volume for 5 minutes.
- Do not claim a phone check passed unless the person ran it.
- Needed on the Mac: Xcode 15 or later, Google Chrome, and `brew install xcodegen`.

[help]: https://support.google.com/android/answer/6160491?hl=en
[dnd]: https://community.myteracube.com/t/find-my-device-sound-wont-ring-if-phone-is-in-do-not-disturb/1263
[ray]: https://raylabs.app/articles/why-android-wireless-debugging-keeps-turning-off/
[aosp]: https://android.googlesource.com/platform/prebuilts/fullsdk/sources/android-30/+/refs/heads/androidx-datastore-release/com/android/server/adb/AdbDebuggingManager.java
[a17]: https://www.androidauthority.com/android-17-adb-wi-fi-2-0-3678411/
[icici]: https://www.icici.bank.in/usb-debugging
[embed]: https://developers.googleblog.com/en/guidance-to-developers-affected-by-our-effort-to-block-less-secure-browsers-and-applications/
[gfmt]: https://github.com/leonboe1/GoogleFindMyTools
[bridge]: https://github.com/hari157/PhoneBridge
