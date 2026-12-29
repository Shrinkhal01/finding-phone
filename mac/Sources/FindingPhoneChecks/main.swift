import FindingPhoneCore
import Foundation

var failures = 0
func check(_ name: String, _ ok: Bool) {
    print(ok ? "ok   " : "FAIL ", name)
    if !ok { failures += 1 }
}

// protocol.md test vectors
let key = Data((0..<32).map { UInt8($0) })
let challenge = Data(hex: "a0a1a2a3a4a5a6a7a8a9aaabacadaeaf")!
check("base32 of key", Base32.encode(key) == "AAAQEAYEAUDAOCAJBIFQYDIOB4IBCEQTCQKRMFYYDENBWHA5DYPQ")
check("base32 round trip with groups and case", Base32.decode("aaaq-eayE AUDA OCAJ BIFQ YDIO B4IB CEQT CQKR MFYY DENB WHA5 DYPQ") == key)
check("base32 rejects junk", Base32.decode("AAA1") == nil)
check("tag", CommandBuilder.tag(key: key).hex == "8d964742")
check("RING", CommandBuilder.command(.ring, key: key, challenge: challenge).hex == "0201d6371557cd7f478cc49dbe7ed74ee662")
check("STOP", CommandBuilder.command(.stop, key: key, challenge: challenge).hex == "0202ad5fcdc8f1d6c7c8ac4d364a4e3b43dd")
check("PING", CommandBuilder.command(.ping, key: key, challenge: challenge).hex == "0203cb807cf4c8c5a7af583ef14cc075b8d7")

@MainActor func controllerChecks() {
    var clock = Date(timeIntervalSince1970: 1_800_000_000)
    let reach = MemoryReach()
    func make(paired: Bool = true, radio: Radio = .ready) -> (RingController, FakeLink, FakeScheduler, MemoryKeys) {
        let link = FakeLink(); link.radio = radio
        let keys = MemoryKeys(); if paired { _ = keys.createNew() }
        let sched = FakeScheduler()
        return (RingController(link: link, keys: keys, scheduler: sched, reach: reach, now: { clock }), link, sched, keys)
    }

    do { // resting states
        check("not paired shows Pair a phone", make(paired: false).0.state == .notPaired)
        check("Bluetooth off is named", make(radio: .off).0.state == .radio(.off))
        check("Bluetooth not allowed is named", make(radio: .denied).0.state == .radio(.denied))
        check("paired and ready is idle", make().0.state == .idle)
        let (c, l, _, _) = make(); l.radio = .off
        check("radio turning off while idle shows it", c.state == .radio(.off))
        l.radio = .ready
        check("radio coming back returns to idle", c.state == .idle)
    }
    do { // happy path
        let (c, l, _, keys) = make()
        c.ring()
        check("ring starts searching with the key", c.state == .searching(slow: false) && l.connects == [keys.key!])
        c.ring()
        check("second click while searching does nothing", l.connects.count == 1)
        c.linkReady()
        check("RING is sent when the link is ready", l.sent == [.ring])
        c.commandFinished(.ring, success: true)
        check("accepted RING alone does not say Ringing", c.state == .searching(slow: false))
        c.statusChanged(ringing: true)
        check("Ringing only after the phone reports it", c.state == .ringing)
        c.stop()
        check("Stop sends STOP", l.sent == [.ring, .stop])
        c.commandFinished(.stop, success: true)
        check("Stop returns to idle and drops the link", c.state == .idle && l.disconnects > 0)
    }
    do { // stop on the phone
        let (c, l, _, _) = make()
        c.ring(); c.linkReady(); c.statusChanged(ringing: true)
        c.statusChanged(ringing: false)
        check("Stop on the phone is noticed", c.state == .idle && l.disconnects > 0)
    }
    do { // not found
        let (c, _, s, _) = make()
        c.ring()
        s.advance(14)
        check("still plain searching before 15 s", c.state == .searching(slow: false))
        s.advance(2)
        check("hint after 15 s", c.state == .searching(slow: true))
        s.advance(100)
        check("still looking before 2 min", c.state == .searching(slow: true))
        s.advance(20)
        check("gives up after 2 min", c.state == .notFound)
        c.ring()
        check("Try again searches again", c.state == .searching(slow: false))
    }
    do { // cancel and timers
        let (c, l, s, _) = make()
        c.ring(); c.cancel()
        check("Cancel goes back to idle and drops the link", c.state == .idle && l.disconnects > 0)
        s.advance(500)
        check("timers died with Cancel", c.state == .idle)
    }
    do { // found late, still counts
        let (c, _, s, _) = make()
        c.ring(); s.advance(60); c.linkReady(); c.statusChanged(ringing: true)
        s.advance(500)
        check("ringing is not cut off by the old timers", c.state == .ringing)
    }
    do { // link drops
        let (c, l, _, keys) = make()
        c.ring(); c.linkLost()
        check("link lost while searching keeps looking", c.state == .searching(slow: false) && l.connects == [keys.key!, keys.key!])
        c.linkReady(); c.statusChanged(ringing: true); c.linkLost()
        check("link lost while ringing says so", c.state == .lostContact)
        c.ring()
        check("Ring again works", c.state == .searching(slow: false))
    }
    do { // rejected
        let (c, _, _, _) = make()
        c.ring(); c.linkReady(); c.commandFinished(.ring, success: false)
        check("phone refusing RING is reported as not found", c.state == .notFound)
    }
    do { // radio dies mid-search
        let (c, l, _, _) = make()
        c.ring(); l.radio = .off
        check("Bluetooth off during search is shown", c.state == .radio(.off))
    }
    do { // pairing
        let (c, _, _, keys) = make(paired: false)
        c.ring()
        check("ring does nothing when not paired", c.state == .notPaired)
        c.beginPairing()
        check("pairing makes a key and goes idle", c.isPaired && keys.key != nil && c.state == .idle)
        let url = c.pairingURL!
        check("QR text round trips", Base32.decode(String(url.dropFirst("findingphone:2:".count))) == keys.key)
        check("typed code is groups of four", c.typedCode!.split(separator: " ").allSatisfy { $0.count == 4 })
        let old = keys.key
        c.newCode()
        check("new code replaces the key", keys.key != old && c.state == .idle)
        c.forgetPhone()
        check("forget removes the key", keys.key == nil && c.state == .notPaired)
        c.beginPairing(); c.ring(); c.linkReady(); c.statusChanged(ringing: true)
        c.forgetPhone()
        check("forgetting while ringing drops the link", c.state == .notPaired)
    }
    do { // an old Keychain item this build cannot read or replace
        let (c, _, _, keys) = make(paired: false)
        keys.locked = true
        c.beginPairing()
        check("locked old key: no crash, not paired, plain help shown", !c.isPaired && c.state == .notPaired && c.keychainProblem == RingController.keychainHelp)
        c.newCode()
        check("locked old key: new code does not pair", !c.isPaired && c.keychainProblem != nil)
        keys.locked = false; keys.key = nil
        c.beginPairing()
        check("help goes away once the item is gone", c.isPaired && c.keychainProblem == nil)
    }
    do { // connected but the phone's app never answers
        let (c, l, s, _) = make()
        c.testConnection(); c.linkConnected()
        s.advance(RingController.testGiveUpAfter + 1)
        check("connected without an answer says so", c.test == .failed && c.connectedNoAnswer)
        c.ring(); c.linkConnected(); s.advance(RingController.giveUpAfter + 1)
        check("ring gives up with the same help", c.state == .notFound && c.connectedNoAnswer)
        c.ring(); c.linkReady()
        check("an answer clears it", !c.connectedNoAnswer)
        _ = l
    }
    do { // test connection
        let (c, l, s, _) = make()
        c.testConnection()
        check("test connects", c.test == .running && l.connects.count == 1)
        c.linkReady()
        check("test sends PING, not RING", l.sent == [.ping])
        c.commandFinished(.ping, success: true)
        check("test succeeds and drops the link", c.test == .ok && l.disconnects > 0 && c.state == .idle)
        c.testConnection(); s.advance(35)
        check("test gives up after 30 s", c.test == .failed)
        do { // connected but never answered: dropped and tried again
            let (c, l, s, _) = make()
            c.testConnection(); c.linkConnected()
            s.advance(RingController.stallRetryAfter + 0.5)
            check("a silent connection is retried", l.connects.count == 2 && l.disconnects > 0)
            c.linkConnected(); c.linkReady(); s.advance(30)
            check("an answer stops the retries", l.connects.count == 2 && l.sent == [.ping])
        }
        do { // the phone drops a silent link to rebuild: wait, then connect again instead of failing
            let (c, l, s, _) = make()
            c.testConnection(); c.linkConnected(); c.linkLost()
            check("a dropped silent link does not fail the test at once", c.test == .running)
            s.advance(RingController.afterDropDelay + 0.5)
            check("it connects again after a pause", l.connects.count == 2)
            c.linkConnected(); c.linkReady(); c.commandFinished(.ping, success: true)
            check("and then the test can pass", c.test == .ok)
        }
    }
    do { // last reached
        reach.date = nil
        let (c, _, _, _) = make()
        check("never reached at first", c.lastReached == nil)
        c.ring(); c.linkReady(); c.commandFinished(.ring, success: false)
        check("a refused command is not reaching the phone", c.lastReached == nil && reach.date == nil)
        let t = clock
        c.ring(); c.linkReady(); c.commandFinished(.ring, success: true)
        check("an accepted command saves the date", c.lastReached == t && reach.date == t)
        clock = t.addingTimeInterval(86_400 * 3)
        let (c2, _, _, _) = make()
        check("the date survives a restart of the app", c2.lastReached == t)
        c2.testConnection(); c2.linkReady(); c2.commandFinished(.ping, success: true)
        check("Test connection counts as reaching it", c2.lastReached == clock)
        c2.forgetPhone()
        check("forgetting the phone forgets the date", c2.lastReached == nil && reach.date == nil)
    }
    do { // reach text
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "UTC")!
        func ago(_ days: Double) -> Date { now.addingTimeInterval(-86_400 * days) }
        check("text: never", Reach.text(last: nil, now: now, calendar: cal) == "Not reached yet")
        check("text: today", Reach.text(last: now.addingTimeInterval(-60), now: now, calendar: cal) == "Last reached today")
        check("text: yesterday", Reach.text(last: ago(1), now: now, calendar: cal) == "Last reached yesterday")
        check("text: 12 days", Reach.text(last: ago(12), now: now, calendar: cal) == "Last reached 12 days ago")
        check("no test suggested at 13 days", !Reach.testSuggested(last: ago(13), now: now))
        check("test suggested at 14 days", Reach.testSuggested(last: ago(14), now: now))
        check("test suggested when never reached", Reach.testSuggested(last: nil, now: now))
    }
}
MainActor.assumeIsolated { controllerChecks() }

if failures > 0 { print("\(failures) check(s) failed"); exit(1) }
print("all checks passed")
