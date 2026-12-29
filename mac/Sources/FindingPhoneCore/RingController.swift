import Combine
import Foundation

/// What the menu shows (docs/plans/02-bluetooth-link.md, task 10).
public enum RingState: Equatable {
    case notPaired
    case radio(Radio)            // Bluetooth off, not allowed or unsupported on the Mac
    case idle
    case searching(slow: Bool)   // slow: nothing found after 15 s
    case ringing
    case notFound                // gave up after 2 minutes, or the phone refused
    case lostContact             // link dropped while ringing
}

public enum TestState: Equatable { case none, running, ok, failed }

@MainActor public final class RingController: ObservableObject, PhoneLinkDelegate {
    public static let slowAfter = 15.0
    public static let giveUpAfter = 120.0
    public static let testGiveUpAfter = 30.0
    /// Connected but no answer after this long: drop the link and connect again, up to `stallRetries` times.
    public static let stallRetryAfter = 6.0
    public static let stallRetries = 3
    /// After the phone drops a silent link (it rebuilds its service), wait this long before connecting again.
    public static let afterDropDelay = 3.0

    @Published public private(set) var state: RingState = .idle
    @Published public private(set) var test: TestState = .none
    @Published public private(set) var pairingKey: Data?
    @Published public private(set) var lastReached: Date?
    /// Set when the Keychain holds an old key this build cannot read or replace.
    @Published public private(set) var keychainProblem: String?
    /// True when the last attempt connected to the phone but got no answer from its app.
    @Published public private(set) var connectedNoAnswer = false

    public static let noAnswerHelp = "Connected to the phone, but its app didn't answer. Turn Bluetooth off and on on this Mac and test again. If it still fails, restart the phone."

    public static let keychainHelp = "Finding Phone can't use the old key in your Keychain. Quit the app, open Keychain Access, search for app.findingphone.mac and delete that item, then open the app and pair again."

    private let link: PhoneLink
    private let keys: KeyStore
    private let scheduler: Scheduler
    private let reach: ReachStore
    private let now: () -> Date
    private var cancels: [() -> Void] = []
    private var testing = false
    private var stallCancel: (() -> Void)?
    private var stallRetriesLeft = 0

    public init(link: PhoneLink, keys: KeyStore, scheduler: Scheduler, reach: ReachStore, now: @escaping () -> Date = Date.init) {
        self.link = link
        self.keys = keys
        self.scheduler = scheduler
        self.reach = reach
        self.now = now
        self.pairingKey = keys.load()
        self.lastReached = pairingKey == nil ? nil : reach.load()
        link.delegate = self
        checkKeychain()
        settle()
    }

    // MARK: Pairing

    public var isPaired: Bool { pairingKey != nil }

    /// `findingphone:2:<key>` for the QR code.
    public var pairingURL: String? { pairingKey.map { "findingphone:2:" + Base32.encode($0) } }

    /// The key in groups of four, for typing by hand.
    public var typedCode: String? {
        pairingKey.map { key in
            let s = Array(Base32.encode(key))
            return stride(from: 0, to: s.count, by: 4).map { String(s[$0..<min($0 + 4, s.count)]) }.joined(separator: " ")
        }
    }

    /// Makes a key if there is none. A phone paired with an older key stops matching.
    public func beginPairing() {
        if pairingKey == nil { pairingKey = keys.createNew(); checkKeychain(failed: pairingKey == nil); settle() }
    }

    public func newCode() {
        guard let key = keys.createNew() else { return checkKeychain(failed: true) }
        pairingKey = key
        checkKeychain()
        forgetReach() // the old phone no longer answers to this key
        test = .none
        rest()
    }

    public func forgetPhone() {
        keys.delete()
        pairingKey = keys.load()
        checkKeychain(failed: pairingKey != nil)
        forgetReach()
        test = .none
        rest()
    }

    // MARK: Actions

    public func ring() {
        switch state {
        case .idle, .notFound, .lostContact: break
        default: return // a second click while searching does nothing
        }
        guard let key = pairingKey, link.radio == .ready else { return settle() }
        testing = false
        connectedNoAnswer = false
        stallRetriesLeft = Self.stallRetries
        state = .searching(slow: false)
        link.connect(key: key)
        cancels.append(scheduler.after(Self.slowAfter) { [weak self] in
            if case .searching = self?.state { self?.state = .searching(slow: true) }
        })
        cancels.append(scheduler.after(Self.giveUpAfter) { [weak self] in
            guard let self, case .searching = self.state else { return }
            self.quiet()
            self.state = .notFound
        })
    }

    public func cancel() {
        guard case .searching = state else { return }
        rest()
    }

    public func stop() {
        guard state == .ringing else { return }
        link.send(.stop)
    }

    /// Pairing window: connect and send PING.
    public func testConnection() {
        guard state == .idle || state == .notFound || state == .lostContact, let key = pairingKey,
              link.radio == .ready, !testing else { return }
        testing = true
        test = .running
        connectedNoAnswer = false
        stallRetriesLeft = Self.stallRetries
        link.connect(key: key)
        cancels.append(scheduler.after(Self.testGiveUpAfter) { [weak self] in
            guard let self, self.testing else { return }
            self.finishTest(ok: false)
        })
    }

    // MARK: PhoneLinkDelegate

    public func radioChanged() {
        if link.radio != .ready, testing { finishTest(ok: false) }
        if link.radio != .ready, case .searching = state { rest() } else { settle() }
    }

    public func linkConnected() {
        connectedNoAnswer = true
        stallCancel?()
        stallCancel = scheduler.after(Self.stallRetryAfter) { [weak self] in self?.retryStalledLink() }
    }

    /// A connection the phone's app never answers is dropped and tried again, a few times.
    private func retryStalledLink() {
        stallCancel = nil
        guard connectedNoAnswer, stallRetriesLeft > 0, let key = pairingKey else { return }
        guard testing || { if case .searching = state { return true } else { return false } }() else { return }
        stallRetriesLeft -= 1
        link.disconnect()
        link.connect(key: key)
    }

    public func linkReady() {
        stallCancel?(); stallCancel = nil
        connectedNoAnswer = false
        if testing { link.send(.ping) }
        else if case .searching = state { link.send(.ring) }
    }

    public func linkLost() {
        if testing, connectedNoAnswer, stallRetriesLeft > 0, let key = pairingKey {
            // The phone dropped a link its app never answered: give it a moment to rebuild, then try again.
            stallRetriesLeft -= 1
            stallCancel?(); stallCancel = nil
            cancels.append(scheduler.after(Self.afterDropDelay) { [weak self] in
                guard let self, self.testing else { return }
                self.link.connect(key: key)
            })
        } else if testing { finishTest(ok: false) }
        else if case .searching = state, let key = pairingKey { link.connect(key: key) } // keep looking
        else if state == .ringing { quiet(); state = .lostContact }
    }

    public func statusChanged(ringing: Bool) {
        if ringing {
            if case .searching = state { cancelTimers(); state = .ringing }
        } else if state == .ringing {
            rest()
        }
    }

    public func commandFinished(_ command: Command, success: Bool) {
        if success { markReached() }
        switch command {
        case .ping:
            if testing { finishTest(ok: success) }
        case .ring:
            if !success, case .searching = state { quiet(); state = .notFound }
        case .stop:
            if success, state == .ringing { rest() }
        }
    }

    // MARK: Helpers

    /// A key that exists but cannot be read, or a pairing that could not be made, needs the person's help.
    private func checkKeychain(failed: Bool = false) {
        keychainProblem = failed || (pairingKey == nil && keys.exists()) ? Self.keychainHelp : nil
    }

    private func forgetReach() {
        lastReached = nil
        reach.clear()
    }

    /// The phone answered a command: remember when. Never called on a timer.
    private func markReached() {
        let date = now()
        lastReached = date
        reach.save(date)
    }

    private func finishTest(ok: Bool) {
        testing = false
        test = ok ? .ok : .failed
        quiet()
    }

    private func cancelTimers() {
        stallCancel?(); stallCancel = nil
        cancels.forEach { $0() }
        cancels = []
    }

    /// Drop the link and the timers.
    private func quiet() {
        cancelTimers()
        link.disconnect()
        testing = false
    }

    /// Ends any activity and goes to the resting state.
    private func rest() {
        quiet()
        state = .idle
        settle()
    }

    /// Picks the resting state: not paired, radio problem, or idle. Leaves active states alone.
    private func settle() {
        switch state {
        case .searching, .ringing, .lostContact: return
        case .notFound: if pairingKey != nil && link.radio == .ready { return }
        default: break
        }
        if pairingKey == nil { state = .notPaired }
        else if link.radio != .ready { state = .radio(link.radio) }
        else { state = .idle }
    }
}
