import Foundation
import Security

/// Where the pairing key lives. The real one is the Keychain.
public protocol KeyStore: AnyObject {
    func load() -> Data?
    /// Makes 32 fresh random bytes and keeps them, replacing any old key. Nil when the store
    /// refuses, for example an old Keychain item this build is not allowed to replace.
    func createNew() -> Data?
    /// Whether a key is stored, readable or not.
    func exists() -> Bool
    func delete()
}

public final class KeychainKeyStore: KeyStore {
    private let service = "app.findingphone.mac"
    private let account = "pairing-key"
    public init() {}

    private var query: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: service,
         kSecAttrAccount as String: account]
    }

    public func load() -> Data? {
        var q = query
        q[kSecReturnData as String] = true
        q[kSecMatchLimit as String] = kSecMatchLimitOne
        var out: CFTypeRef?
        guard SecItemCopyMatching(q as CFDictionary, &out) == errSecSuccess, let data = out as? Data,
              data.count == Wire.keyLength else { return nil }
        return data
    }

    public func createNew() -> Data? {
        var bytes = [UInt8](repeating: 0, count: Wire.keyLength)
        guard SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes) == errSecSuccess else { return nil }
        let key = Data(bytes)
        delete()
        var q = query
        q[kSecValueData as String] = key
        q[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        // Fails, instead of crashing, when an old item from another build could not be deleted.
        return SecItemAdd(q as CFDictionary, nil) == errSecSuccess ? key : nil
    }

    /// Looks at the item's attributes only, which the Keychain gives out without asking permission.
    public func exists() -> Bool {
        var q = query
        q[kSecReturnAttributes as String] = true
        return SecItemCopyMatching(q as CFDictionary, nil) == errSecSuccess
    }

    public func delete() { SecItemDelete(query as CFDictionary) }
}

/// When the phone last answered a command. Kept across launches.
public protocol ReachStore: AnyObject {
    func load() -> Date?
    func save(_ date: Date)
    func clear()
}

public final class DefaultsReachStore: ReachStore {
    private let key = "lastReached"
    public init() {}
    public func load() -> Date? { UserDefaults.standard.object(forKey: key) as? Date }
    public func save(_ date: Date) { UserDefaults.standard.set(date, forKey: key) }
    public func clear() { UserDefaults.standard.removeObject(forKey: key) }
}

/// "Last reached 12 days ago". Pure, so the checks can pin the clock.
public enum Reach {
    public static let staleAfterDays = 14

    public static func text(last: Date?, now: Date, calendar: Calendar = .current) -> String {
        guard let last else { return "Not reached yet" }
        let days = calendar.dateComponents([.day], from: calendar.startOfDay(for: last), to: calendar.startOfDay(for: now)).day ?? 0
        switch days {
        case ..<1: return "Last reached today"
        case 1: return "Last reached yesterday"
        default: return "Last reached \(days) days ago"
        }
    }

    /// Time to suggest a silent Test connection: never reached, or not for 14 days.
    public static func testSuggested(last: Date?, now: Date) -> Bool {
        guard let last else { return true }
        return now.timeIntervalSince(last) >= Double(staleAfterDays) * 86_400
    }
}

/// Runs a block later. The returned closure cancels it. Fake in the checks.
public protocol Scheduler {
    func after(_ seconds: Double, _ block: @escaping @MainActor () -> Void) -> () -> Void
}

public struct MainScheduler: Scheduler {
    public init() {}
    public func after(_ seconds: Double, _ block: @escaping @MainActor () -> Void) -> () -> Void {
        let item = DispatchWorkItem { Task { @MainActor in block() } }
        DispatchQueue.main.asyncAfter(deadline: .now() + seconds, execute: item)
        return { item.cancel() }
    }
}

/// What the Bluetooth radio on this Mac allows.
public enum Radio: Equatable { case ready, off, denied, unsupported, unknown }

/// The Bluetooth side, as the controller sees it. The real one wraps CoreBluetooth.
@MainActor public protocol PhoneLink: AnyObject {
    var delegate: PhoneLinkDelegate? { get set }
    var radio: Radio { get }
    /// Looks for the phone whose broadcast carries this key's tag, connects and subscribes.
    /// Calls `linkReady()` when commands can be sent. Scans only between this and `disconnect()`.
    func connect(key: Data)
    /// Reads a fresh challenge and writes the signed command. Calls `commandFinished`.
    func send(_ command: Command)
    func disconnect()
}

@MainActor public protocol PhoneLinkDelegate: AnyObject {
    func radioChanged()
    /// The phone's Bluetooth accepted the connection. It may still not answer.
    func linkConnected()
    func linkReady()
    func linkLost()
    func statusChanged(ringing: Bool)
    func commandFinished(_ command: Command, success: Bool)
}
