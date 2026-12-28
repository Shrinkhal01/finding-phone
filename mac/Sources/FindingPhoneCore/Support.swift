import Foundation
import Security

/// Where the pairing key lives. The real one is the Keychain.
public protocol KeyStore: AnyObject {
    func load() -> Data?
    /// Makes 32 fresh random bytes and keeps them, replacing any old key.
    func createNew() -> Data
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

    public func createNew() -> Data {
        var bytes = [UInt8](repeating: 0, count: Wire.keyLength)
        precondition(SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes) == errSecSuccess)
        let key = Data(bytes)
        delete()
        var q = query
        q[kSecValueData as String] = key
        q[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        precondition(SecItemAdd(q as CFDictionary, nil) == errSecSuccess, "Keychain refused the key")
        return key
    }

    public func delete() { SecItemDelete(query as CFDictionary) }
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
    func linkReady()
    func linkLost()
    func statusChanged(ringing: Bool)
    func commandFinished(_ command: Command, success: Bool)
}
