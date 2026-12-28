import FindingPhoneCore
import SwiftUI

@main
struct FindingPhoneApp: App {
    @StateObject private var controller = RingController(
        link: CoreBluetoothLink(), keys: KeychainKeyStore(), scheduler: MainScheduler())

    var body: some Scene {
        MenuBarExtra("Finding Phone", systemImage: "iphone.radiowaves.left.and.right") {
            MenuView(controller: controller)
        }
        .menuBarExtraStyle(.window)

        Window("Pair a phone", id: "pair") {
            PairView(controller: controller)
        }
        .windowResizability(.contentSize)
    }
}
