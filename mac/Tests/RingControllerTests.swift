import XCTest
@testable import FindingPhone

final class FakeOpener: PageOpener {
    var opened: [URL] = []
    func openInDefaultBrowser(_ url: URL) { opened.append(url) }
}

@MainActor
final class RingControllerTests: XCTestCase {
    private func freshDefaults() -> UserDefaults {
        let name = "test-\(UUID().uuidString)"
        let d = UserDefaults(suiteName: name)!
        d.removePersistentDomain(forName: name)
        return d
    }

    func testRingWithOneClickOffOpensFindHub() async {
        let opener = FakeOpener()
        let c = RingController(opener: opener, chrome: nil, defaults: freshDefaults())
        XCTAssertFalse(c.oneClick)
        await c.ring()
        XCTAssertEqual(opener.opened, [URL(string: "https://www.google.com/android/find")!])
        XCTAssertEqual(c.state, .needsYou("Press Play sound in the browser."))
    }

    func testOneClickDefaultsOffAndPersists() {
        let d = freshDefaults()
        let c = RingController(opener: FakeOpener(), chrome: nil, defaults: d)
        XCTAssertFalse(c.oneClick)
        c.oneClick = true
        XCTAssertTrue(d.bool(forKey: "oneClickRing"))
    }
}
