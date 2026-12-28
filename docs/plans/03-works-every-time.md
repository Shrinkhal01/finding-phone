# Phase 3: Still works on the day you need it

**Goal:** the finder survives restarts, days of no use and the phone maker's battery saver, and its battery cost is measured.

Read first: `00-overview.md` and the notes from phases 1 and 2.

## Android

- [ ] **1. Start after a restart, before the first unlock.** Mark the service and receiver `directBootAware`, handle `LOCKED_BOOT_COMPLETED`, `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`, and keep key and saved settings in device-protected storage. Google's [list of service types barred from starting at boot][boot] does not include `connectedDevice`.
- [ ] **2. Check sound after a restart.** On Android 17, [background sound rules][audio17] fail silently, and Google's page warns about services started at boot. Our targetSdk of 34 should avoid the stricter rule, but only a test proves it. If it is silent, try the documented exemption: hold `USE_EXACT_ALARM` while playing with `USAGE_ALARM`.
- [ ] **3. Battery saver:** ask to be exempt from battery optimisation, and show the extra "auto-start" step for the person's phone brand. See dontkillmyapp.com.
- [ ] **4. Health line** on the app's home screen: "Ready since 09:12", or a red line with a fix button when Bluetooth, a permission or the service is off.

## Mac

- [ ] **5. Shortcut:** ⌃⌥⌘P does the same as Ring. Register it with Carbon's `RegisterEventHotKey`, which needs no extra package. Offer two or three alternatives in the menu in case it clashes. Show a notification if the phone is not found.
- [ ] **6. Launch at login** with `SMAppService.mainApp`.
- [ ] **7. Last reached:** save the date of each successful command, and show "Last reached 12 days ago". After 14 days, suggest **Test connection**, which makes no sound. Never contact the phone on a schedule.
- [ ] **8. `README.md`:** what it does, setup, permissions and why, and the limits in overview section 3.

## Check with both devices (the person)

- [ ] Restart the phone and do **not** unlock it. Ring from the Mac.
- [ ] Restart, unlock, do not open the app. Ring from the Mac.
- [ ] Leave the phone alone for 3 days of normal life, then ring it.
- [ ] Ring it with battery saver on.
- [ ] Turn Bluetooth off and on. Ring works again without opening the app.
- [ ] Restart the Mac. The app is there and the shortcut works.
- [ ] **Battery:** run `adb shell dumpsys batterystats --reset`, use the phone normally unplugged for a day, then read `adb shell dumpsys batterystats app.findingphone`. Target: 2% per day or less. If it is higher, broadcast less often and measure again.

If ringing before the first unlock cannot be made to work, record it as a known limit and tell the person.

## Notes for next phase

_(The coding thread fills this in, including the battery number.)_

[boot]: https://developer.android.com/about/versions/15/changes/foreground-service-types
[audio17]: https://developer.android.com/about/versions/17/changes/bg-audio
