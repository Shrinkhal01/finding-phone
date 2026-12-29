<p align="center"><img src="docs/images/logo.png" alt="Finding Phone logo: a phone with sound pulses" width="128"></p>

<h1 align="center">Finding Phone</h1>

Rings a lost Android phone from a Mac menu-bar app. Fully offline: Bluetooth only, no internet, no account, no server.

> **Status:** beta (0.5.3). Tested only on one Samsung Galaxy A26 5G.

**Result:** click **Ring my phone** (or press **⌃⌥⌘P**) on the Mac, and within about 10 seconds the phone rings at full alarm volume, even on silent.

<p align="center">
  <img src="docs/images/mac-menu.png" alt="The Finding Phone menu on the Mac, with a Ring my phone button" height="300">
  &nbsp;&nbsp;
  <img src="docs/images/phone-main.png" alt="The Finding Phone app on Android, showing it is paired and ready" height="300">
</p>

## How it works

- The Android app runs a small always-on service that broadcasts a 4-byte tag over low-power Bluetooth.
- The Mac app looks for that tag only after you ask, connects, and sends a command signed with a key you shared once by QR code.
- Each command is signed over a fresh random challenge, so a copied message cannot ring the phone.
- Details: `docs/plans/protocol.md`. Design and why: `docs/plans/00-overview.md`.

## Install (from a release)

1. **Phone:** download `FindingPhone-x.y.z.apk` from the [Releases page](https://github.com/Shrinkhal01/finding-phone/releases), open it, and allow installing from your browser or file app. On Samsung, turn **Auto Blocker** off for the install, then back on. No USB debugging is needed.
2. **Mac:** download `FindingPhone-mac-x.y.z.zip`, unzip, and move **Finding Phone** to Applications. The app is not signed with a paid Apple certificate, so the first launch is blocked:
   - Try to open it once, then go to **System Settings → Privacy & Security**, scroll to **Security**, and click **Open Anyway** (shown for about an hour after the attempt). Enter your login password and confirm. See [Apple's steps](https://support.apple.com/guide/mac-help/mh40617).
   - Only do this because you trust this repository. Checksums are in `SHA256SUMS.txt`: `shasum -a 256 <file>`.
3. **Pair:** on the Mac choose **Pair a phone**, then on the phone tap **Scan the code**. Run **Test connection** to check without ringing.
4. **Keep it working** (listed on the phone app's main screen): allow notifications, Do Not Disturb access (if Finding Phone is not in that list, open Settings → Notifications → Do not disturb and turn **Alarms** on instead; the ring plays as an alarm, and this was tested to ring with Do Not Disturb on), full-screen notifications, and **Battery: don't put this app to sleep**. On Samsung also check Settings → Battery → Background usage limits: Finding Phone must not be in Sleeping or Deep sleeping apps.
5. **Mac extras:** turn on **Open at login** in the menu; pick another shortcut there if ⌃⌥⌘P clashes.

## What has been tested

| Claim | Status |
|---|---|
| Phone rings loudly on silent | Tested |
| Mac rings the phone over Bluetooth | Tested |
| Rings after a phone restart, before unlocking | Tested |
| Works with internet off | Not yet reported (nothing in the design needs it) |
| Still works after 3 days idle | Not yet tested |
| Battery use under 2% a day | Not yet measured |
| Phones other than Galaxy A26 5G | Not tested |

## Build from source

**Needs:** macOS 13+, JDK 17, Apple Command Line Tools (full Xcode is not needed).

```bash
cd android && export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
./gradlew test assembleDebug     # APK: app/build/outputs/apk/debug/app-debug.apk
cd ../mac && ./scripts/bundle.sh && open "build/Finding Phone.app"
```

- Always start the Mac app with `open`: macOS needs the bundle for its Bluetooth permission.
- Make one self-signed code-signing certificate named `Finding Phone Dev`: Keychain Access → menu **Keychain Access → Certificate Assistant → Create a Certificate…**, Name `Finding Phone Dev`, Identity Type **Self Signed Root**, Certificate Type **Code Signing**, then Create. Without it every build is a "different app" to macOS, which forgets the Bluetooth permission and can no longer read the saved pairing key. `scripts/package-release.sh` refuses to run without it.
- If the app says it can't use the old key in your Keychain: quit it, open Keychain Access, search `app.findingphone.mac`, delete that item, then open the app and pair again.
- Updating a debug build needs the same `~/.android/debug.keystore`, or the phone refuses the update.
- Making a release: see `docs/plans/06-release.md`. The version is in `VERSION`.

## Ring sounds

Pick one in the phone app: **Find pings** (soft, default), **Für Elise** or **Rondo alla Turca**. The tunes are public-domain compositions. All of them ring at alarm volume, even on silent.

## Permissions, and why

| Where | Permission | Why |
|---|---|---|
| Phone | Bluetooth (nearby devices) | Broadcast and answer the Mac |
| Phone | Notifications, full-screen notifications | The service notification with Stop, and a big Stop over the lock screen |
| Phone | Do Not Disturb access | Let the ring through, then put the setting back |
| Phone | Battery optimisation exemption | So the phone does not put the finder to sleep |
| Phone | Run at startup | Start the finder after a restart, even before the first unlock |
| Phone | Camera | Only to scan the pairing QR code |
| Mac | Bluetooth | Find and talk to the phone |
| Mac | Notifications | Say "couldn't find your phone" when you used the shortcut and the menu was closed |

The phone app has **no internet permission**, on purpose.

## Troubleshooting

- **"Couldn't find it".** The phone may be off, out of range or have Bluetooth off. If you reinstalled the phone app, pair again: it forgets the key.
- **"Connected to the phone, but its app didn't answer".** The Mac reaches the phone but gets no reply. The cause is not confirmed. It was seen after the phone app had re-registered its Bluetooth service, and turning Bluetooth off and on **on the Mac only** cleared it. From 0.5.3 the phone app keeps its service when opened, unpaired or re-paired, rebuilds it by itself when a Mac connects and gets no answer, and the Mac retries by itself. If it still happens, send the phone Bluetooth log (see below).
- **Anything else on the phone side.** In the phone app, scroll to **Bluetooth log**: Show, then Copy. It lists times and events only (connections, commands, broadcast start or failure), never keys or names. Send it with your report.
- **"Can't use the old key in your Keychain".** Quit the Mac app, delete the `app.findingphone.mac` item in Keychain Access, and pair again.

## Limits

- **Range:** Bluetooth covers a home, not a city. Thick walls or another floor may mean carrying the Mac around.
- **The phone must be on, with Bluetooth on.** If Bluetooth is off, the app says so on the phone, but the Mac cannot reach it.
- **"Total silence" Do Not Disturb** blocks even alarms. Grant Do Not Disturb access so the app can lift it for the ring.
- **Phone makers** sometimes stop background apps. That is what the battery steps above are for.
- **Privacy:** while Bluetooth is on, the phone broadcasts a fixed 4-byte tag. Someone nearby could recognise the same phone again. It carries no name or personal data.
- **Not for the Play Store:** targetSdk is 34 on purpose, so the app can switch off Do Not Disturb.

## Checks

```bash
cd android && ./gradlew test       # phone side
cd mac && swift run FindingPhoneChecks   # Mac side
```

These run without any phone. Whether the phone really rings after a restart or days of idling is checked by hand: see `docs/plans/03-works-every-time.md`.

## Licence

[MIT](LICENSE). Use it, change it, share it.
