# Phase 3 (optional): Ring over home Wi-Fi with no internet

**Build this only if** phases 1 and 2 are in use and either internet outages or Do Not Disturb turn out to be a real problem.

**Goal:** a second route using adb, Android's own debugging tool. Nothing is installed on the phone.

## Costs to accept first

- Developer options and Wireless debugging must stay on. Some banking apps object. Test yours first.
- A Mac paired this way has deep access to the phone, not just ringing.
- It can switch off after a restart or Wi-Fi change (overview section 2), so it can only be an extra. Find Hub stays the main route.

## Try by hand before planning any code

Run these in Terminal on the person's own phone, with their agreement. None has been tested, and phone makers may differ.

1. Pair: `adb pair <ip>:<port>`, then `adb connect <ip>:<port>`.
2. Read the alarm volume and note it: `adb shell cmd media_session volume --stream 4 --get`
3. Set it to the maximum shown: `adb shell cmd media_session volume --stream 4 --set <max>`
4. Start a one-second timer in the phone's own clock app: `adb shell am start -a android.intent.action.SET_TIMER --ei android.intent.extra.alarm.LENGTH 1 --ez android.intent.extra.alarm.SKIP_UI true`
5. Put the alarm volume back.
6. Repeat with the phone on silent, on Do Not Disturb, and locked for 30 minutes. Then restart the phone and see whether the Mac can still connect.

**Go ahead only if** it rings on silent, on Do Not Disturb, and after 30 minutes locked. Otherwise drop this phase and write down why.

## If it passes

Write a task plan like phase 1's. The app tries adb for about 3 seconds, then uses Find Hub. It always restores the alarm volume, and the menu shows whether the offline route is ready.
