import AppKit
import Foundation

enum RingState: Equatable { case idle, opening, waiting, pressed, needsYou(String) }

protocol PageOpener { func openInDefaultBrowser(_ url: URL) }

struct WorkspaceOpener: PageOpener {
    func openInDefaultBrowser(_ url: URL) { NSWorkspace.shared.open(url) }
}

@MainActor final class RingController: ObservableObject {
    static let findHubURL = URL(string: "https://www.google.com/android/find")!
    static let oneClickKey = "oneClickRing"
    static let pressPrompt = "Press Play sound in the browser."

    @Published private(set) var state: RingState = .idle
    @Published var oneClick: Bool {
        didSet { defaults.set(oneClick, forKey: Self.oneClickKey) }
    }

    private let opener: PageOpener
    private let chrome: ChromeControlling?
    private let defaults: UserDefaults

    init(opener: PageOpener, chrome: ChromeControlling?, defaults: UserDefaults) {
        self.opener = opener
        self.chrome = chrome
        self.defaults = defaults
        self.oneClick = defaults.bool(forKey: Self.oneClickKey) // false when unset
    }

    /// Task 1: open Find Hub in the default browser. Task 2 adds the one-click path.
    func ring() async {
        guard state != .opening, state != .waiting else { return }
        state = .opening
        opener.openInDefaultBrowser(Self.findHubURL)
        state = .needsYou(Self.pressPrompt)
    }
}
