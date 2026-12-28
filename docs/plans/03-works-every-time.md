# Phase 3: Still works on the day you need it

**Goal:** the finder survives restarts, days of no use and the phone maker's battery saver, and its battery cost is measured.

Read first: `00-overview.md` and the notes from phases 1 and 2.

## Android

- [x] **1. Start after a restart, before the first unlock.** Mark the service and receiver `directBootAware`, handle `LOCKED_BOOT_COMPLETED`, `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`, and keep key and saved settings in device-protected storage. Google's [list of service types barred from starting at boot][boot] does not include `connectedDevice`.
- [x] **2. Check sound after a restart.** *(Passed: the phone rang after a restart while locked, so `USE_EXACT_ALARM` is not needed.)* On Android 17, [background sound rules][audio17] fail silently, and Google's page warns about services started at boot. Our targetSdk of 34 should avoid the stricter rule, but only a test proves it. If it is silent, try the documented exemption: hold `USE_EXACT_ALARM` while playing with `USAGE_ALARM`.
- [x] **3. Battery saver:** ask to be exempt from battery optimisation, and show the extra "auto-start" step for the person's phone brand. See dontkillmyapp.com.
- [x] **4. Health line** on the app's home screen: "Ready since 09:12", or a red line with a fix button when Bluetooth, a permission or the service is off.

## Mac

- [x] **5. Shortcut:** ⌃⌥⌘P does the same as Ring. Register it with Carbon's `RegisterEventHotKey`, which needs no extra package. Offer two or three alternatives in the menu in case it clashes. Show a notification if the phone is not found.
- [x] **6. Launch at login** with `SMAppService.mainApp`.
- [x] **7. Last reached:** save the date of each successful command, and show "Last reached 12 days ago". After 14 days, suggest **Test connection**, which makes no sound. Never contact the phone on a schedule.
- [x] **8. `README.md`:** what it does, setup, permissions and why, and the limits in overview section 3.

## Check with both devices (the person)

- [x] Restart the phone and do **not** unlock it. Ring from the Mac. *(Passed 2026-12-28, run by the person; it rang.)*
- [ ] Restart, unlock, do not open the app. Ring from the Mac.
- [ ] Leave the phone alone for 3 days of normal life, then ring it.
- [ ] Ring it with battery saver on.
- [ ] Turn Bluetooth off and on. Ring works again without opening the app.
- [ ] Restart the Mac. The app is there and the shortcut works.
- [ ] **Battery, without adb** (USB debugging stays off for the banking apps): charge to 100%, use the phone normally unplugged for a day, then open Settings → Battery → Battery usage and read Finding Phone's percentage. Target: 2% per day or less. If it is higher, broadcast less often and measure again.

If ringing before the first unlock cannot be made to work, record it as a known limit and tell the person.

## Notes for next phase

**Built 2026-12-28 (code and checks only; none of the checks above has been run on the phone yet).**

- **Android:** `./gradlew test assembleDebug` passes (25 JVM tests, new `HealthTest`). versionCode 3, versionName 0.3, same debug signing key, still no `INTERNET`. New: `BootReceiver` (handles `LOCKED_BOOT_COMPLETED`, `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`), `directBootAware` on the service, receiver and `RingingActivity`, `FinderService.ensureRunning` (starts without restarting Bluetooth if already running), `Health` plus a health card at the top of the app, a battery-optimisation row, and a Samsung "Background usage limits" card. Storage was already device-protected from phase 1 and 2.
- **Install this 0.3 APK over 0.2** (copy and tap, no uninstall, pairing is kept). Then open the app once and allow "Battery: don't put this app to sleep".
- **Sound after restart (task 2):** passed on the real phone, so `USE_EXACT_ALARM` was not needed. Restart-without-unlock check: **passed**. The other real-phone checks and the battery number are **not reported yet**.
- **Boot start:** the receiver catches `RuntimeException` from a refused background start (Android can refuse after an update). Opening the app then starts the finder.
- **Mac:** `swift run FindingPhoneChecks` passes (new checks for last-reached and its text). New: ⌃⌥⌘P shortcut via Carbon (alternatives ⌃⌥⌘L and ⌃⌥⌘F in the menu; the menu warns if another app owns it), a notification when a search ends "not found", launch at login via `SMAppService.mainApp`, "Last reached …" with a Test connection nudge after 14 days or when never reached. Test connection is now also in the menu, shared with the pairing window.
- **Mac things to try:** macOS asks once to allow notifications. "Open at login" may need approval in System Settings → General → Login Items; it works best with the app kept in one place such as Applications. Moving the app can break the login item.
- **Last reached** is saved when the phone answers any command (ring, stop or test), and cleared when the phone is forgotten or a new code is made.
- **Not measured yet:** battery percentage, and every real-phone check above. The phone-side health line and Samsung steps are untested on a real screen.
- **Offline check from phase 2** (ring with internet off on both devices): **not run**, by the person's choice.

[boot]: https://developer.android.com/about/versions/15/changes/foreground-service-types
[audio17]: https://developer.android.com/about/versions/17/changes/bg-audio
