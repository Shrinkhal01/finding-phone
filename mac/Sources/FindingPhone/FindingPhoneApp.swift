import FindingPhoneCore
import SwiftUI

@main
struct FindingPhoneApp: App {
    @StateObject private var model = AppModel()

    var body: some Scene {
        MenuBarExtra("Finding Phone", systemImage: "iphone.radiowaves.left.and.right") {
            MenuView(controller: model.controller, hotkey: model.hotkey, login: model.login)
        }
        .menuBarExtraStyle(.window)

        Window("Pair a phone", id: "pair") {
            PairView(controller: model.controller)
        }
        .windowResizability(.contentSize)
    }
}
