import Combine
import FindingPhoneCore
import SwiftUI

/// Wires the controller to the Mac: the shortcut, the login item and the "not found" notification.
@MainActor final class AppModel: ObservableObject {
    let controller = RingController(
        link: CoreBluetoothLink(), keys: KeychainKeyStore(), scheduler: MainScheduler(), reach: DefaultsReachStore())
    let hotkey = Hotkey()
    let login = LoginItem()
    private var watching: AnyCancellable?

    init() {
        hotkey.onPress = { [controller] in controller.ring() }
        Notifier.askPermission()
        // The shortcut works with the menu closed, so a failed search has to reach the person some other way.
        watching = controller.$state.removeDuplicates().sink { state in
            if state == .notFound { Notifier.phoneNotFound() }
        }
    }
}
