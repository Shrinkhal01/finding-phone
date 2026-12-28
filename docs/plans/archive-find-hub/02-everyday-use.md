# Phase 2: Everyday use

**Goal:** ringing is quick, and setup problems show up before the phone is lost.

Read first: `00-overview.md` and the notes in `01-mac-ring.md`. Turn this into small tasks once those notes are filled in, because they decide the details.

## Scope

1. **Global shortcut:** default ⌃⌥⌘P, changeable, does the same as Ring. Use the `KeyboardShortcuts` Swift package.
2. **Launch at login:** a toggle using `SMAppService.mainApp`.
3. **Stop:** after a press, the Ring button becomes **Stop**. It presses the stop button in the same tab, using the text recorded in phase 1. If the tab is gone, say "Stop it on the phone."
4. **Which phone:** if the Google account has several devices, let the person type their phone's name. The app selects it before pressing Play sound, and presses nothing if it cannot confirm the selection.
5. **Chrome profile:** if the wrong profile opens, let the person pick one.
6. **Setup check:** a window that walks through overview section 4 and ends with a real test on silent and on Do Not Disturb. The person confirms that they heard it. Store the date and show "Last tested 12 days ago" in the menu. Never ring on a schedule.
7. **README:** what it does, setup, the Chrome security cost, and the limits in overview section 3.

## Acceptance checklist

- [ ] The shortcut rings the phone with the menu closed.
- [ ] After a Mac restart the app is in the menu bar.
- [ ] Stop silences the phone, or says how to.
- [ ] With two devices on the account, only the chosen one rings.
- [ ] Someone new can set it up from the README alone.

## Notes for next phase
