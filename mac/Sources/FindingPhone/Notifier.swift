import Foundation
import UserNotifications

/// Tells the person when a shortcut press found nothing, since the menu is closed then.
enum Notifier {
    // A bare executable (swift run) has no bundle, and UNUserNotificationCenter would crash there.
    private static var available: Bool { Bundle.main.bundleURL.pathExtension == "app" }

    static func askPermission() {
        guard available else { return }
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert]) { _, _ in }
    }

    static func phoneNotFound() {
        guard available else { return }
        let content = UNMutableNotificationContent()
        content.title = "Couldn't find your phone"
        content.body = "It may be off, out of range, or have Bluetooth off."
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "not-found", content: content, trigger: nil))
    }
}
