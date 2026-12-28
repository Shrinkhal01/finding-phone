# Stage 1: Android app that rings as loud as possible

**Goal:** prove the hardest phone-side part first. A button in the Android app makes the phone ring at **max volume, whatever mode it's in** (normal, vibrate, silent, Do Not Disturb), then puts every setting back. There's no Bluetooth yet.

Read first: `00-overview.md` (sections 4, 5, 7).

## Scope

1. **Project setup:** `android/` Gradle project (Kotlin DSL, Compose, minSdk 29, targetSdk 35), package `app.findingphone`, app name "Finding Phone".
2. **`Ringer` class** (`ring/Ringer.kt`), the single place that makes noise:
   - `start()`:
     - Save the current alarm-stream volume, ringer mode and DND interruption filter.
     - Set `STREAM_ALARM` to its max volume.
     - Play a loud, looping, attention-grabbing sound (bundled `res/raw/ring.ogg`, royalty-free or generated) through `MediaPlayer` with `AudioAttributes(USAGE_ALARM, CONTENT_TYPE_SONIFICATION)`. The alarm stream still plays when the ringer is on silent or vibrate.
     - If DND is set so alarms are blocked (`INTERRUPTION_FILTER_NONE`, or the policy doesn't allow alarms) **and** the app has notification policy access, switch the filter to `INTERRUPTION_FILTER_ALL` for the duration.
     - Vibrate with a repeating strong pattern (alarm usage attributes).
     - Optional, on by default: strobe the flashlight with `CameraManager.setTorchMode` at about 2 Hz. Ignore errors.
     - Show an ongoing high-priority notification "Finding Phone is ringing" with a **Stop** action. Use a full-screen intent when `NotificationManager.canUseFullScreenIntent()` is true. The full-screen activity shows a huge Stop button and turns the screen on over the lock screen.
     - Request audio focus (`AUDIOFOCUS_GAIN_TRANSIENT`) but keep ringing if focus is denied.
   - `stop()`: stop sound, vibration and torch, and **restore volume, ringer mode and DND exactly as saved**. Make it idempotent.
   - **Auto-stop after 60 s.** Make it a constant so a later settings screen can change it.
   - Expose `isRinging: StateFlow<Boolean>` for later stages.
   - Run it from a small foreground service (`RingService`) so the ring survives the app leaving the screen. In stage 2 this logic moves into the main service, so keep `Ringer` free of Activity references.
3. **Setup screen (Compose):** check and request each permission with a one-line reason and a status tick:
   - Post notifications (API 33+)
   - Notification policy access (DND override), via `Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS`
   - Full-screen intent (API 34+), via `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` if it isn't granted
   - A **"Test ring"** button and a **Stop** button
4. **Unit tests:** the "save then restore" logic for volume and DND, written against a small interface wrapping `AudioManager` / `NotificationManager` so it can be faked in JUnit.

## Watch out for

- **Android 15+ "Modes":** for apps targeting 35, `setInterruptionFilter` may create or activate an app-owned mode instead of changing global DND. Test it on the real phone. If it doesn't let the alarm through, fall back to showing a one-time tip: "Allow alarms in Do Not Disturb." Record what you saw in "Notes for next stage."
- Some OEM skins (Samsung, Xiaomi) have their own "mute alarms" or "Bedtime" modes. Note any you hit; don't fight them in this stage.
- **Never leave the phone at max alarm volume.** Restore in `stop()`, in `onDestroy()`, and when the auto-stop timer fires.

## Acceptance checklist (on a real phone; the person runs these)

- [ ] Normal mode → Test ring is at max volume and vibrates; Stop silences it; alarm volume is back to what it was.
- [ ] Vibrate mode → it still rings out loud.
- [ ] Silent mode → it still rings out loud.
- [ ] DND on (alarms not allowed) with policy access granted → it rings; DND is back on afterwards.
- [ ] Screen locked → full-screen Stop UI (or heads-up notification) appears.
- [ ] Not stopped → it stops by itself after 60 s and settings are restored.
- [ ] `./gradlew test` passes.

## Notes for next stage
_(coding thread fills this in)_
