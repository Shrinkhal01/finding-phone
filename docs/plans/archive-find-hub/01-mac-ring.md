# Phase 1: Ring the phone from the Mac menu bar

> **For the coding thread:** work task by task and tick the boxes. If you have the superpowers skills, use `superpowers:executing-plans`.

**Goal:** the smallest Mac app that really rings the phone, through Find Hub.

**Architecture:** a menu-bar app opens Find Hub in the person's browser. With one-click ring on, it opens its own Chrome window, remembers that tab's id, and runs a short script there until it can press Play sound.

**Spec:** `00-overview.md` (all sections).

## Constraints

- macOS 13+, no third-party packages, nothing installed on the phone.
- URL, exactly: `https://www.google.com/android/find`
- One-click ring is **off** by default.
- Only script the tab the app opened. Never use "active tab" or "window 1".
- Never automate sign-in or a PIN prompt.
- If anything fails, leave Find Hub open and say what to do.

## Review focus

1. Chrome is signed out: say "Sign in to Google in the Chrome window, then ring again." Do not keep trying.
2. The Chrome setting or the macOS permission is missing: name the exact one.
3. The person closes the tab while the app is waiting: stop quietly, with no crash.
4. Ring is clicked twice: only one attempt runs.
5. Chrome is not installed: open the default browser instead.

## Files

```
mac/project.yml
mac/Sources/FindingPhoneApp.swift   app entry, MenuBarExtra
mac/Sources/MenuView.swift          the menu
mac/Sources/Theme.swift             colours from overview section 6
mac/Sources/RingController.swift    state and flow
mac/Sources/ChromeTab.swift         opens and scripts one Chrome tab
mac/Sources/PressScript.swift       the page script and its result type
mac/Tests/PressScriptTests.swift
mac/Tests/RingControllerTests.swift
```

---

### Task 0: Check the route by hand (the person, about 5 minutes)

Do this before trusting the plan. Task 1 can be built meanwhile.

- [ ] Do the phone setup and Mac step 1 in overview section 4.
- [ ] Put the phone on **silent**. In Chrome, press **Play sound**. Does it ring loudly?
- [ ] Repeat on **vibrate**.
- [ ] Repeat with **Do Not Disturb** on and alarms allowed.
- [ ] Note the button's exact text, how the ringing was stopped, and whether the right phone was already selected.

**If silent does not ring,** stop and tell the person, because the route has failed. **If only Do Not Disturb fails,** carry on and record it as a known limit.

### Task 1: Menu-bar app that opens Find Hub

**Produces:**

```swift
enum RingState: Equatable { case idle, opening, waiting, pressed, needsYou(String) }

protocol PageOpener { func openInDefaultBrowser(_ url: URL) }

@MainActor final class RingController: ObservableObject {
    @Published private(set) var state: RingState
    @Published var oneClick: Bool          // UserDefaults "oneClickRing", default false
    init(opener: PageOpener, chrome: ChromeControlling?, defaults: UserDefaults)
    func ring() async
}
```

`ChromeControlling` is declared in this task as in Task 2's block, with no implementation yet, so pass `nil`.

- [ ] **Write the failing test** `testRingWithOneClickOffOpensFindHub`: after `ring()`, the fake opener has received exactly `https://www.google.com/android/find` once, and the state is `.needsYou("Press Play sound in the browser.")`.
- [ ] **Create `mac/project.yml`**: app target "FindingPhone" with product name "Finding Phone", a unit test target, and a "FindingPhone" scheme that runs the tests. Use the settings in overview section 6. Set `NSAppleEventsUsageDescription` to "Finding Phone presses Play sound on the Find Hub page in Chrome."
- [ ] **Implement** `RingController`, with an opener built on `NSWorkspace.shared.open`.
- [ ] **Build the menu:** title, one large **Ring my phone** button, a status line, and Quit. The button is disabled in `.opening` and `.waiting`.
- [ ] **Run** `cd mac && xcodegen && xcodebuild test -scheme FindingPhone -destination 'platform=macOS'`. Expect `** TEST SUCCEEDED **`.
- [ ] **The person checks:** Ring opens Find Hub, and pressing Play sound rings the phone.

This is already a usable app.

### Task 2: One-click ring

**Produces:**

```swift
struct ChromeTabID: Equatable { let window: String; let tab: String }

enum PressResult: String { case pressed, waiting, signin, ambiguous }

enum ChromeError: Error, Equatable { case automationDenied, javascriptOff, tabGone, other(String) }

protocol ChromeControlling {
    var isInstalled: Bool { get }
    func openWindow(_ url: URL) async throws -> ChromeTabID
    func runJavaScript(_ js: String, in tab: ChromeTabID) async throws -> String
}

enum PressScript { static func source(label: String) -> String }
```

**The page script.** Encode `label` as a JSON string when inserting it. Use the exact button text from Task 0, or "Play sound" until it is known.

```js
(function (label) {
  if (location.hostname === "accounts.google.com") return "signin";
  if (location.hostname !== "www.google.com") return "waiting";
  var norm = function (s) { return (s || "").replace(/\s+/g, " ").trim().toLowerCase(); };
  var hits = Array.from(document.querySelectorAll("button,[role=button]")).filter(function (b) {
    return b.getClientRects().length > 0 && !b.disabled &&
      b.getAttribute("aria-disabled") !== "true" &&
      (norm(b.innerText) === norm(label) || norm(b.getAttribute("aria-label")) === norm(label));
  });
  if (hits.length === 0) return "waiting";
  if (hits.length > 1) return "ambiguous";
  hits[0].click();
  return "pressed";
})("Play sound")
```

- [ ] **Write the failing `PressScriptTests`.** Run the script in a `JSContext` with stub `location` and `document` objects. Assert: one visible match returns `pressed` and is clicked once; no match returns `waiting`; two matches return `ambiguous` and click nothing; host `accounts.google.com` returns `signin`; a disabled match returns `waiting`; a label containing `"` still parses.
- [ ] **Write the failing `RingControllerTests`** with a fake `ChromeControlling` and an injected delay (add `sleep: (Duration) async -> Void` to `init`):

| Chrome behaviour | Expected |
|---|---|
| `waiting`, `waiting`, `pressed` | `.pressed`, 3 script runs |
| always `waiting` | 25 runs, then `.needsYou("Couldn't find Play sound. Press it in the Chrome window.")` |
| `signin` | 1 run, then `.needsYou("Sign in to Google in the Chrome window, then ring again.")` |
| `ambiguous` | `.needsYou("Choose your phone in the Chrome window, then press Play sound.")` |
| throws `.automationDenied` | `.needsYou("Allow Finding Phone to control Chrome in System Settings → Privacy & Security → Automation.")` |
| throws `.javascriptOff` | `.needsYou("In Chrome, turn on View → Developer → Allow JavaScript from Apple Events.")` |
| throws `.tabGone` | `.idle` |
| throws `.other` from `openWindow` | default browser opened, same state as one-click off |
| throws `.other` from `runJavaScript` | same state as the always `waiting` row |
| `isInstalled == false` | default browser opened, same state as one-click off |
| `ring()` called twice at once | `openWindow` called once |

- [ ] **Implement the flow:** `openWindow`, then run the script once a second, at most 25 times.
- [ ] **Implement `ChromeTab: ChromeControlling`.** Pass the URL, ids and script to `osascript` as arguments (`on run argv`), never by building AppleScript text. `openWindow` makes a new Chrome window, sets its URL, and returns the window id and tab id. `runJavaScript` targets `tab id … of window id …`. Stop an `osascript` call after 10 s, but allow 60 s for `openWindow` because macOS may be asking for permission. Map error `-1743` to `.automationDenied`, `-1723` to `.javascriptOff`, `-1728` to `.tabGone`, and anything else to `.other`. The first two come from a third-party write-up, so check them on the Mac by turning each permission off.
- [ ] **Add the "One-click ring (Chrome)" toggle.** Turning it on first shows: "This needs a Chrome setting that lets any app with permission to control Chrome run scripts in your open tabs, including signed-in ones. You can leave it off and press Play sound yourself." Buttons: **Turn on** and **Cancel**.
- [ ] **Set the `.pressed` text** to "Pressed Play sound. Listen for your phone." Do not say "Ringing", because the app cannot know that.
- [ ] **Run the tests** with the Task 1 command. Expect `** TEST SUCCEEDED **`.

## Acceptance checklist (the person, with the real phone)

- [ ] One-click off: Ring opens Find Hub, and Play sound rings the phone.
- [ ] One-click on, phone on silent: one click on the Mac rings it loudly. Note the seconds taken.
- [ ] Same with the phone locked and untouched for 30 minutes.
- [ ] Same with the phone on mobile data only.
- [ ] Do Not Disturb with alarms allowed: record what happens.
- [ ] Restart the phone and do not unlock it: record what happens.
- [ ] Turn the Chrome setting off: the app names the setting, and Find Hub stays open.

If a scripted click does nothing on Google's page, keep one-click off and ship Task 1. Record it below. Do not add workarounds in this phase.

## Notes for next phase

_(The coding thread fills this in: exact button text, how to stop the ringing, seconds to ring, Do Not Disturb result, phone model and Android version.)_
