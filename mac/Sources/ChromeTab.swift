import Foundation

// Declared in phase 1 so RingController can take it; implemented in Task 2.

struct ChromeTabID: Equatable { let window: String; let tab: String }

enum ChromeError: Error, Equatable { case automationDenied, javascriptOff, tabGone, other(String) }

protocol ChromeControlling {
    var isInstalled: Bool { get }
    func openWindow(_ url: URL) async throws -> ChromeTabID
    func runJavaScript(_ js: String, in tab: ChromeTabID) async throws -> String
}
