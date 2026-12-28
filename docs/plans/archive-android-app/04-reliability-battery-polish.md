# Stage 4: Reliability, battery and polish

**Goal:** make it work on the day you actually need it, weeks after setup, and prove it barely uses battery.

Read first: `00-overview.md`, `protocol.md`, notes from stages 1 to 3.

## Android

1. **Start on boot:** a `BOOT_COMPLETED` (and `MY_PACKAGE_REPLACED`) receiver starts `FinderService`. Check it on the target Android version, since Android 15 limits which foreground service types may start from boot (`connectedDevice` should be allowed).
2. **Battery optimisation:** on setup, ask to ignore battery optimisations (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`). Detect the manufacturer and show a one-screen guide for its extra "auto-start / app launch" setting (Xiaomi, OnePlus, Oppo, Vivo, Samsung, Huawei). Link to dontkillmyapp.com.
3. **Health:** the app's home screen shows "Ready · advertising since 09:12" or a red banner with a one-tap fix if the service isn't running, Bluetooth is off, or a permission was revoked. If Bluetooth is turned off, update the persistent notification to say finding won't work.
4. **Stop with a volume button** while ringing (`MediaSession` or a key-event approach that works on the lock screen). Optional if it gets messy; note it.
5. **Battery measurement:**
   - `adb shell dumpsys batterystats --reset`
   - 24 h of normal use
   - `adb bugreport` → Battery Historian, or `dumpsys batterystats app.findingphone`

   Record the result in this file. **The target is ≤ 2 % per day.** If it's over, try a longer advertising interval or lower TX power and remeasure.

## Mac

1. **Launch at login:** `SMAppService.mainApp`, with a toggle in the menu.
2. **Global hotkey** (default ⌃⌥⌘P, changeable) that rings immediately without opening the menu. Use the `KeyboardShortcuts` Swift package.
3. **Last seen:** whenever the menu opens and the phone's advertisement is seen, store the time. Show "Last seen nearby: 10 min ago" if it's not found now.
4. A notification if a hotkey ring fails ("Phone not found nearby").
5. **Settings sheet:** re-pair, launch at login, hotkey, about. Ring duration (30 / 60 / 120 s) and flashlight on/off are phone-side settings, so add them to the Android app; that keeps the protocol unchanged.

## Release

- Write the top-level `README.md`: what it is, the problem it solves, install steps for both apps, the permissions and why, and known limits (Bluetooth range).
- Build an ad-hoc-signed `.app` zipped and a debug-signed APK, attached to a GitHub release. Notarisation needs a paid Apple Developer account; list it as optional.

## Acceptance checklist

- [ ] Reboot the phone, don't open the app, ring from the Mac → it works.
- [ ] Leave it 3 days untouched → it still works.
- [ ] Battery result recorded and ≤ 2 % per day.
- [ ] Hotkey rings with the menu closed; launch at login works.
- [ ] README lets a new Mac + Android user set it up without help.

## Notes for next stage
_(coding thread fills this in)_
