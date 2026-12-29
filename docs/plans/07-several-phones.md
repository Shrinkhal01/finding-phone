# Several phones, one Mac (version 0.6.0)

**Goal:** one Mac rings any Android phone in the house, by name. Adding or removing one phone never affects the others.

**Status:** planned 2026-12-29 against `main` at 0.5.3 (`b73dcf0`). Nothing is built.

**Do not start until** the Bluetooth link has worked for three days of normal use without a phone or Mac restart. That means 0.5.3 passes (due Friday 1 January 2027), or its L2CAP replacement passes the same test. Every extra phone would inherit an unsteady link.

Read first: `00-overview.md` (sections 5 and 7), `protocol.md`, `02-bluetooth-link.md` (state table), `06-release.md`.

## 1. What the code does today

- **The Mac holds one key.** `KeychainKeyStore` (`Support.swift`) uses one fixed Keychain account, `pairing-key`. Its `createNew()` deletes the old key before saving the new one. `AppModel` makes one `RingController`, and there is one `lastReached` date.
- **"Pair again" shows the same code.** `beginPairing()` makes a key only if there is none. Only **Make a new code** replaces it, and then the first phone stops ringing.
- **So a second phone that scans the same code gets the same key and tag.** Both phones then answer to one entry, and the Mac rings whichever it hears first. Nothing warns about this. Section 4 deals with homes that already did it.
- **The phone holds one key,** so one phone answers to one Mac.
- **The Mac already ignores other phones.** `CoreBluetoothLink` connects only when the 4-byte tag matches exactly.

## 2. Decisions

| Question | Decision |
|---|---|
| Protocol | **No change on the air.** Each phone gets its own key, so its own tag and signatures. |
| Phone app | **No code change.** Phones on 0.5.3 keep working and need no update. The 0.6.0 APK differs only in its version number. |
| Existing pairing | Becomes the first phone in the list, "My phone". Its Keychain item is not moved, copied or rewritten. No new scan. |
| Names | Typed on the Mac and kept only there. Never sent to the phone, broadcast or logged. 1 to 30 characters after trimming, unique ignoring case. |
| Ring and Stop | Each phone has its own Ring, Cancel and Stop. Searching for one does not block another, and two can ring at once. There is no "Ring all". |
| Out of range | The same 15-second hint and 2-minute limit, shown only on that phone's card. |
| Nearby or away | Not shown. That would need background scanning, which the overview forbids. The menu shows "Last reached" instead. |
| Shortcut ⌃⌥⌘P | Rings one chosen phone: the first by default, changed in the menu. |
| Several Macs per phone | Not in this phase. Pairing a phone with a second Mac still replaces the first. |

### How it is built

One `RingController` **and one `PhoneLink` per phone**, owned by a new `PhoneBook`. The tested state table then stays as it is, and a stuck phone cannot hold up the others.

**`CoreBluetoothLink.swift`, `BleLink.kt` and the `PhoneLink` protocol are not edited in this phase.** That keeps the plan valid whether the link uses service entries or L2CAP. An L2CAP link only has to:

- keep the same `PhoneLink` methods and callbacks
- keep all its state per instance, with nothing static or shared
- never reuse a channel number (PSM) learned from one phone for another

**Known risk:** this creates one `CBCentralManager` per phone. Developers report that [several in one app work independently][cb1] when they talk to different devices, [on macOS too][cb2]. The same threads mention a crash while several were scanning (iOS 11) and a second manager reporting "unsupported". Task 5 tests this early, with one phone.

**If that test fails:** let only one phone be active at a time. `PhoneBook` gets `canStart(id)`, the other cards' Ring buttons are disabled with "Finish with <name> first", and `PhoneBook` passes the same link to every controller, setting its `delegate` to the active one. Tell the person before switching to this.

## 3. Files

| File | Change |
|---|---|
| `mac/Sources/FindingPhoneCore/PhoneBook.swift` | **New.** The list, names, keys, migration, one controller per phone |
| `mac/Sources/FindingPhoneCore/Support.swift` | `KeychainKeyStore(account:)`; new `PhoneListStore` |
| `mac/Sources/FindingPhoneCore/RingController.swift` | Pairing functions move out; `shutDown()` added |
| `mac/Sources/FindingPhoneChecks/PhoneBookChecks.swift` | **New.** Checks for the list |
| `mac/Sources/FindingPhoneChecks/Fakes.swift`, `main.swift` | New fakes; pairing checks move |
| `mac/Sources/FindingPhone/PhoneCard.swift` | **New.** One phone in the menu |
| `mac/Sources/FindingPhone/PairView.swift` → `PhoneSetupView.swift` | Add, name, code, test, remove |
| `AppModel`, `FindingPhoneApp`, `MenuView`, `TestConnectionRow`, `Notifier` (same folder) | Use the list |
| `README.md`, `protocol.md`, `VERSION` | Task 6 |

## 4. How it behaves

**Update from 0.5.3.** On first launch there is no saved list. If the Keychain has a `pairing-key` item, the list starts with "My phone", pointing at that same item and carrying over its `lastReached` date. If not, the list is empty. The old `lastReached` setting is left in place, so going back to 0.5.3 still works until that phone is removed or given a new code.

**Add a phone.**
1. **Add a phone** in the menu opens the setup window. It asks for a name and suggests "Phone 2", "Phone 3" and so on ("My phone" if the list is empty).
2. **Show the code** saves the phone with a fresh key and shows its QR and typed code, headed "Code for Mum's phone. Scan it only with this phone."
3. The person scans it and runs **Test connection**.

Closing the window early leaves a card marked "Not reached yet", which can be finished or removed later. A phone already paired elsewhere must tap **Unpair** first, because the phone app offers scanning only when unpaired. The window says so.

**Set up** on a card opens the same window for that phone, with rename, code, test, **Make a new code** and **Remove**:
- Showing the code again is safe and changes nothing. It is what a reinstalled phone app needs.
- **Make a new code** asks first: "Mum's phone stops ringing from this Mac until you scan the new code."
- **Remove** asks first: "This Mac can no longer ring Mum's phone. Also tap Unpair on the phone, so it stops broadcasting."
- Both are disabled while that phone is searching, ringing or being tested.

**Two phones sharing one code from 0.5.3.** The Mac cannot detect this. The README gives the fix: on the second phone tap **Unpair**, then use **Add a phone** on the Mac.

**Menu**, 280 points wide:

```
Finding Phone
┌──────────────────────────────────┐
│ Mum's phone               Set up │
│ [             Ring             ] │
│ Last reached today               │
├──────────────────────────────────┤
│ Shaki's phone             Set up │
│ [             Stop             ] │
│ Ringing                          │
└──────────────────────────────────┘
Add a phone
Shortcut  ⌃⌥⌘P    rings  Mum's phone
```

- A single phone uses the same card.
- With more than four phones, the cards scroll.
- A Bluetooth problem on the Mac is shown once, above the cards, and every Ring is disabled.
- **Test connection** appears on a card under the same rule as today (never reached, 14 days, or a test result to show), and always in the setup window.
- Existing messages stay, with the phone's name in place of "your phone" or "it" where that reads naturally.

## 5. Tasks

Work on branch `phase-6-several-phones`. Checks come first in tasks 1 to 3: write them, see them fail, then write the code. Run them with `cd mac && swift run FindingPhoneChecks`; the last line must be `all checks passed`. After each task, give the person the git commands.

### Task 1: Storage for several phones

`Support.swift` and `Fakes.swift`.

- [ ] `KeychainKeyStore.init(account: String = "pairing-key")`. The service stays `app.findingphone.mac`.
- [ ] Add these types:

```swift
public struct PhoneRecord: Codable, Equatable, Identifiable {
    public let id: UUID
    public var name: String
    public var keyAccount: String      // "pairing-key" for the migrated phone, else "phone-<new UUID>"
    public var lastReached: Date?
}
public struct PhoneList: Codable, Equatable {
    public var phones: [PhoneRecord]
    public var shortcutPhoneID: UUID?
}
public protocol PhoneListStore: AnyObject {
    func load() -> PhoneList?          // nil: never saved, or unreadable
    func save(_ list: PhoneList)
}
```

- [ ] `DefaultsPhoneListStore`: JSON in `UserDefaults` under `phoneList`. **Never put a key in it.**
- [ ] Fakes: `MemoryPhoneList`, and `MemoryKeychain` with `func store(_ account: String) -> KeyStore`, where each account can be locked separately.
- [ ] Checks: a `PhoneList` survives encoding and decoding; the encoded text contains no `Base32` key.

### Task 2: `PhoneBook`

`PhoneBook.swift` and `PhoneBookChecks.swift`.

```swift
public enum PhoneBookError: Error, Equatable { case badName, nameTaken, keychainRefused, busy }

@MainActor public final class PhoneBook: ObservableObject {
    public struct Entry: Identifiable { public var record: PhoneRecord; public let controller: RingController
                                        public var id: UUID { record.id } }
    @Published public private(set) var entries: [Entry]
    @Published public private(set) var shortcutPhoneID: UUID?

    public init(list: PhoneListStore, legacyReach: ReachStore, keys: @escaping (String) -> KeyStore,
                makeLink: @escaping () -> PhoneLink, scheduler: Scheduler, now: @escaping () -> Date = Date.init)
    public var suggestedName: String { get }
    public func add(name: String) -> Result<UUID, PhoneBookError>
    public func rename(_ id: UUID, to name: String) -> PhoneBookError?
    public func makeNewCode(_ id: UUID) -> PhoneBookError?
    public func remove(_ id: UUID) -> PhoneBookError?
    public func setShortcutPhone(_ id: UUID)
    public func ringShortcutPhone()
}
```

- [ ] **Migration** as in section 4. An unreadable list counts as no list.
- [ ] **Order of writes, so a crash never loses a working pairing:**
  - add: save the key, then the list
  - new code: save a key under a **new** account, then the list, then delete the old key
  - remove: save the list, then delete the key
- [ ] Give each controller a small private `ReachStore` that reads and writes its own record's `lastReached`. A new code clears that date.
- [ ] `RingController`: remove `beginPairing`, `newCode`, `forgetPhone`, `keychainProblem` and `keychainHelp`. Keep `init(link:keys:scheduler:reach:now:)`, `pairingURL` and `typedCode`. Add `public var isBusy: Bool` (searching, ringing or testing) and `public func shutDown()`, which cancels the timers, drops the link and clears `link.delegate`. Call `shutDown()` before discarding a controller. `.notPaired` now means "this phone's key cannot be read".
- [ ] Checks for migration:
  - old key and date → one phone, "My phone", same key bytes, same date, nothing written to the Keychain
  - old key present but locked → "My phone" is listed with state `.notPaired`; a new code fixes it without touching the locked item
  - no old key → empty list
  - migrated, then removed, then relaunched → still empty
- [ ] Checks for the list:
  - two added phones have different keys and tags, and both survive a relaunch
  - removing or re-coding one leaves the other's key, date and state unchanged
  - Keychain refuses on add → no new entry; on new code → the old key still works
  - `""`, spaces only and 31 characters → `.badName`; `"mum's PHONE "` after `"Mum's phone"` → `.nameTaken`; renaming a phone to its own name with different capitals is allowed
  - renaming while ringing keeps the same controller, still `.ringing`
  - remove and new code while busy → `.busy`, nothing changed
  - the shortcut phone starts as the first; when it is removed, the first remaining phone takes over; with no phones the shortcut does nothing

### Task 3: Phones do not disturb each other

`PhoneBookChecks.swift`, with one `FakeLink` per phone. These should pass without new code. If one fails, fix `PhoneBook`.

- [ ] A is not found while B rings: A ends `.notFound`, B stays `.ringing`.
- [ ] Both ringing: Stop on A sends STOP only on A's link, and B stays `.ringing`.
- [ ] A connects but never answers: its retries never touch B's link.
- [ ] A answers: only A's `lastReached` changes.
- [ ] After removing A, a late callback from its old link changes nothing.

### Task 4: Menu and setup window

- [ ] `AppModel` owns the `PhoneBook`, with `makeLink: { CoreBluetoothLink() }`. The shortcut calls `ringShortcutPhone()`. Watch every controller for `.notFound`, including phones added later. The notification says "Couldn't find Mum's phone" with identifier `not-found-<id>`, so one phone's notice does not replace another's.
- [ ] `PhoneCard` and `MenuView` as in section 4. With no phones, the main button is **Add a phone**. No phones means no `CoreBluetoothLink`, so a new user sees macOS's Bluetooth question only after adding one.
- [ ] A card in `.notPaired` says "This Mac can't read this phone's key. Open Set up and make a new code."
- [ ] `PhoneSetupView` in the existing `pair` window, driven by `enum SetupTarget { case new; case phone(UUID) }` in `AppModel`. If that phone is removed, close the window. Show the Mac's Bluetooth problem here too, because Test connection does nothing without Bluetooth.
- [ ] Messages for errors: `badName` "Use 1 to 30 characters.", `nameTaken` "Another phone already has that name.", `keychainRefused` "The Mac's Keychain refused to save the key. Nothing was changed.", `busy` "Stop or cancel first."
- [ ] The shortcut row gets a second menu with the phone names, shown only with two or more phones.
- [ ] `swift build` has no new warnings, then `mac/scripts/bundle.sh`.

### Task 5: Early test with one phone

Before the release work. The person does this with the real phone. **Warn them that it will ring.**

- [ ] Quit the old app and open the new build. "My phone" is there and rings, **without scanning again**.
- [ ] Add "Test phone" and do not scan its code. Ring it, and while it searches, ring "My phone". "My phone" rings and stops normally, and "Test phone" gives up after 2 minutes.
- [ ] Repeat that five times. If the app crashes, or "My phone" is slower or fails, use the fallback in section 2.
- [ ] On the phone tap **Unpair**, then scan "Test phone"'s code. Now "Test phone" rings and "My phone" is not found. This proves the keys are separate.
- [ ] Undo it: **Unpair** on the phone, **Set up → scan** the code for "My phone", then remove "Test phone".

### Task 6: Words and version

- [ ] `protocol.md`, under Pairing QR: replace "A new pairing replaces the old key." with "A phone holds one key, so a new pairing replaces its old one. A Mac may hold several keys, one per phone, and must never give two phones the same key." The version stays 2 and the test vectors do not change.
- [ ] `README.md`: a "Several phones" section covering adding, removing, the shortcut phone, one Mac per phone, and the fix for two phones sharing a code. Correct the Keychain help, since a new code no longer needs the old item deleted.
- [ ] `VERSION` to `0.6.0`. Release notes say the phone app does not need updating.
- [ ] Run both test suites once more: `FindingPhoneChecks`, and `./gradlew test` in `android/`.

## 6. Check with two phones (the person)

**The second phone** can be any phone in the house with Android 10 or newer, with its owner's agreement. Not every phone can broadcast over Bluetooth: if the app never says "Ready since…", its Bluetooth log shows why. Install the released APK with LocalSend, as on the first phone. **No USB debugging on either phone.** Afterwards, Unpair and uninstall if the owner does not want to keep it.

- [ ] Add the second phone by scanning. The first still rings without scanning again.
- [ ] Both phones side by side, on silent: ring each one five times. The right phone rings every time.
- [ ] Ring both at once. Stop one from the Mac: the other keeps ringing. Stop the other on the phone itself: the Mac notices.
- [ ] Turn Bluetooth off on one. The Mac says it can't find that one, and the other still rings.
- [ ] Restart one phone and do not unlock it. Both ring.
- [ ] Restart the Mac. Both names are there, both ring, and the shortcut rings the chosen one.
- [ ] Remove the second phone. It no longer appears, and the first still rings.
- [ ] Leave both alone for a day, then ring each once.

Publish 0.6.0 only if every row passes. Without a second phone, tasks 1 to 6 can be finished but not published as "supports several phones".

## 7. Not in this phase

- One phone answering to several Macs. It needs phone-side changes.
- "Ring all", icons or colours per phone, syncing the list between Macs.
- Chips and tags. The list could hold them later, but they need their own plan.

## Notes for next phase

[cb1]: https://developer.apple.com/forums/thread/20810
[cb2]: https://developer.apple.com/forums/thread/130633
