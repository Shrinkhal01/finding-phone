import SwiftUI

@main
struct FindingPhoneApp: App {
    @StateObject private var controller = RingController(
        opener: WorkspaceOpener(), chrome: nil, defaults: .standard)

    var body: some Scene {
        MenuBarExtra("Finding Phone", systemImage: "iphone.radiowaves.left.and.right") {
            MenuView(controller: controller)
        }
        .menuBarExtraStyle(.window)
    }
}
