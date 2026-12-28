# Phase 4: Warmer or colder

**Goal:** while looking for the phone, the menu shows whether you are getting closer. Mac only, with no protocol change.

Read first: `00-overview.md` and the notes from phases 2 and 3.

- [ ] **1. `ProximityEstimator`,** a plain struct, tests first: median of the last 5 readings, then a moving average (weight 0.3). Compare with 3 seconds ago. More than 3 dB up is warmer, more than 3 dB down is colder, otherwise steady.
- [ ] **2. Readings:** while ringing or in Find mode, call `readRSSI()` twice a second. The protocol drops a connection 5 minutes after the last command, so Find mode ends before that.
- [ ] **3. Display:** a 5-bar meter with words, never colour alone: "Very close", "Close", "Same area", "Far". Start at −55, −70 and −85 dBm and tune on the real phone.
- [ ] **4. Find mode:** a small always-on-top window, so the person can walk around with the Mac. It closes on **Found it** or after 4 minutes, and then disconnects.

## Check (the person)

- [ ] Walking towards the phone shows warmer within about 3 seconds, and walking away shows colder.
- [ ] After closing Find mode, the Mac is disconnected from the phone.

Signal strength jumps around indoors. If the hint is wrong more often than it helps, drop the words and keep only the meter.

## Notes for next phase
