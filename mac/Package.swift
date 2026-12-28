// swift-tools-version:5.9
import PackageDescription

// No Xcode needed: `swift build` plus scripts/bundle.sh. Checks run with `swift run FindingPhoneChecks`
// because XCTest ships with Xcode, which this Mac does not have.
let package = Package(
    name: "FindingPhone",
    platforms: [.macOS(.v13)],
    targets: [
        .target(name: "FindingPhoneCore"),
        .executableTarget(name: "FindingPhone", dependencies: ["FindingPhoneCore"]),
        .executableTarget(name: "FindingPhoneChecks", dependencies: ["FindingPhoneCore"]),
    ]
)
