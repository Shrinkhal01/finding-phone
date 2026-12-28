# Finding Phone

Rings a lost Android phone from a Mac menu-bar app. Fully offline: Bluetooth only, no internet, no account, no server.

**Result:** click **Ring my phone** (or press **⌃⌥⌘P**) on the Mac, and within about 10 seconds the phone rings at full alarm volume, even on silent.

## How it works

- The Android app runs a small always-on service that broadcasts a 4-byte tag over low-power Bluetooth.
- The Mac app looks for that tag only after you ask, connects, and sends a command signed with a key you shared once by QR code.
- Each command is signed over a fresh random challenge, so a copied message cannot ring the phone.
- Details: `docs/plans/protocol.md`. Design and why: `docs/plans/00-overview.md`.

## Setup

**Needs:** a Mac with macOS 13+, an Android phone (built and tested on a Samsung Galaxy A26 5G), JDK 17, and Apple's Command Line Tools (full Xcode is not needed).

1. **Phone app**
   ```bash
   cd android
   export JAVA_HOME=/Library/Java/JavaVirtualMachines/openjdk-17.jdk/Contents/Home
   ./gradlew test assembleDebug
   ```
   Copy `android/app/build/outputs/apk/debug/app-debug.apk` to the phone and tap it. Do not use USB debugging: banking apps refuse to work while it is on. On Samsung, turn **Auto Blocker** off for the install, then back on. To update, install the new APK over the old one. Keep `~/.android/debug.keystore`: with a different key the phone refuses the update.
2. **Mac app**
   ```bash
   cd mac
   ./scripts/bundle.sh
   open "build/Finding Phone.app"
   ```
   Always start it with `open`. For macOS to remember its Bluetooth permission between builds, make one self-signed code-signing certificate named `Finding Phone Dev` in Keychain Access (Certificate Assistant → Create a Certificate).
3. **Pair:** on the Mac choose **Pair a phone**, then on the phone tap **Scan the code**. Run **Test connection** to check without ringing.
4. **Keep it working** (on the phone, the app's main screen lists these): allow notifications, Do Not Disturb access, full-screen notifications, and **Battery: don't put this app to sleep**. On Samsung also check Settings → Battery → Background usage limits: Finding Phone must not be in Sleeping apps or Deep sleeping apps.
5. **Mac conveniences:** turn on **Open at login** in the menu, and pick a different shortcut there if ⌃⌥⌘P clashes with another app.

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
