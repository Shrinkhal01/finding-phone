# Stage 3: Warmer / colder proximity

**Goal:** while the menu is open, show how close the phone is and whether you're getting closer. This helps when the phone is buried under cushions or the ring is muffled.

Read first: `00-overview.md`, `protocol.md`, and stage 2's notes. **There's no protocol change in this stage.**

## Scope (Mac only)

1. **While the menu is open:** connect to the phone (same match-by-tag flow) and poll `peripheral.readRSSI()` every 500 ms. Disconnect when the menu closes, so nothing runs in the background.
2. **Smoothing:** take the median of the last 5 readings, then an exponential moving average (α ≈ 0.3). Keep it in a pure `ProximityEstimator` struct with unit tests (feed it a sequence, assert the output and trend).
3. **Trend:** compare the smoothed value now with ~3 s ago, using ±3 dB hysteresis → `.warmer`, `.colder` or `.steady`.
4. **UI** (add to the menu):
   ```
   Signal ▮▮▮▮▯   Very close
   🔥 Warmer  — keep going
   ```
   Buckets (tune on real devices and note the final values): ≥ −55 very close, −55…−70 close, −70…−85 same area, < −85 far. Use a 5-bar meter with an accessible text label, not just colour.
5. **"Find mode" toggle:** keeps the menu's proximity view updating in a small floating panel (`NSPanel`, always on top), so you can walk around with the laptop. It closes after 3 minutes or when the phone is found (the person clicks "Found it").

## Acceptance checklist

- [ ] Walking toward the phone moves the meter up and shows Warmer within about 3 s; walking away shows Colder.
- [ ] No Bluetooth activity once the menu and Find mode are closed (check in Console / Bluetooth Explorer, or just confirm the code path).
- [ ] `ProximityEstimator` tests pass.

## Notes for next stage
_(coding thread fills this in)_
