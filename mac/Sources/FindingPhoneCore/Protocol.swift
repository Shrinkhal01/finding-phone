import CryptoKit
import Foundation

/// Constants and signing from docs/plans/protocol.md (version 2). Change that file first.
public enum Wire {
    public static let service = "b4ebbba5-9670-4c01-a81a-b0f597a0e31c"
    public static let challenge = "6f0d9c52-3f0e-4b8e-9d5c-7a1c2e84b310"
    public static let command = "be515e3c-f27c-4c8b-a5d3-06f0e20969e7"
    public static let status = "fdd607ed-2338-4207-8b21-0650c5a96e52"
    public static let companyID: UInt16 = 0xFFFF
    public static let version: UInt8 = 0x02
    public static let challengeLength = 16
    public static let keyLength = 32
}

public enum Command: UInt8 { case ring = 0x01, stop = 0x02, ping = 0x03 }

public enum CommandBuilder {
    private static func hmac(_ key: Data, _ message: Data) -> Data {
        Data(HMAC<SHA256>.authenticationCode(for: message, using: SymmetricKey(data: key)))
    }

    /// First 4 bytes of HMAC(key, "fp2-device-tag"): what the phone broadcasts.
    public static func tag(key: Data) -> Data {
        hmac(key, Data("fp2-device-tag".utf8)).prefix(4)
    }

    /// 18 bytes: version, command, first 16 bytes of HMAC(key, "fp2-command" + version + command + challenge).
    public static func command(_ cmd: Command, key: Data, challenge: Data) -> Data {
        let head = Data([Wire.version, cmd.rawValue])
        let sig = hmac(key, Data("fp2-command".utf8) + head + challenge).prefix(16)
        return head + sig
    }
}

public extension Data {
    var hex: String { map { String(format: "%02x", $0) }.joined() }
    init?(hex: String) {
        guard hex.count % 2 == 0 else { return nil }
        var d = Data(), i = hex.startIndex
        while i < hex.endIndex {
            let j = hex.index(i, offsetBy: 2)
            guard let b = UInt8(hex[i..<j], radix: 16) else { return nil }
            d.append(b); i = j
        }
        self = d
    }
}
