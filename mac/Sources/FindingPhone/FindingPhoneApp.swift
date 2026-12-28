import FindingPhoneCore
import SwiftUI

@main
struct FindingPhoneApp: App {
    @StateObject private var model = AppModel()

    /// One-colour template image (branding/menubar.svg): macOS tints it for light and dark bars.
    private static let menuBarIcon: NSImage = {
        guard let url = Bundle.main.url(forResource: "MenuBarIcon", withExtension: "png"),
              let image = NSImage(contentsOf: url) else {
            return NSImage(systemSymbolName: "iphone", accessibilityDescription: "Finding Phone") ?? NSImage()
        }
        image.size = NSSize(width: 22, height: 22)
        image.isTemplate = true
        return image
    }()

    var body: some Scene {
        MenuBarExtra {
            MenuView(controller: model.controller, hotkey: model.hotkey, login: model.login)
        } label: {
            Image(nsImage: Self.menuBarIcon)
        }
        .menuBarExtraStyle(.window)

        Window("Pair a phone", id: "pair") {
            PairView(controller: model.controller)
        }
        .windowResizability(.contentSize)
    }
}
