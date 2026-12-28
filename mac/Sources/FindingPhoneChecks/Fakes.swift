import FindingPhoneCore
import Foundation

@MainActor final class FakeLink: PhoneLink {
    weak var delegate: PhoneLinkDelegate?
    var radio: Radio = .ready { didSet { delegate?.radioChanged() } }
    var connects: [Data] = []
    var sent: [Command] = []
    var disconnects = 0
    func connect(key: Data) { connects.append(key) }
    func send(_ command: Command) { sent.append(command) }
    func disconnect() { disconnects += 1 }
}

final class MemoryKeys: KeyStore {
    var key: Data?
    func load() -> Data? { locked ? nil : key }
    /// A key this build cannot read or replace, like an old Keychain item from another build.
    var locked = false
    func createNew() -> Data? {
        if locked { return nil }
        key = Data((0..<32).map { _ in UInt8.random(in: 0...255) }); return key!
    }
    func exists() -> Bool { locked || key != nil }
    func delete() { if !locked { key = nil } }
}

final class MemoryReach: ReachStore {
    var date: Date?
    func load() -> Date? { date }
    func save(_ date: Date) { self.date = date }
    func clear() { date = nil }
}

final class FakeScheduler: Scheduler {
    private var jobs: [Int: (at: Double, block: @MainActor () -> Void)] = [:]
    private var next = 0
    private(set) var now = 0.0
    func after(_ seconds: Double, _ block: @escaping @MainActor () -> Void) -> () -> Void {
        let id = next; next += 1
        jobs[id] = (now + seconds, block)
        return { [weak self] in self?.jobs[id] = nil }
    }
    /// Moves the clock and runs what is due, oldest first.
    @MainActor func advance(_ seconds: Double) {
        now += seconds
        for (id, job) in jobs.sorted(by: { $0.value.at < $1.value.at }) where job.at <= now {
            jobs[id] = nil
            job.block()
        }
    }
}
