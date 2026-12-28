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

if failures > 0 { print("\(failures) check(s) failed"); exit(1) }
print("all checks passed")
