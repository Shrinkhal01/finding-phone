import SwiftUI

@main
struct FindingPhoneApp: App {
    var body: some Scene {
        MenuBarExtra("Finding Phone", systemImage: "iphone.radiowaves.left.and.right") {
            VStack(alignment: .leading, spacing: 12) {
                Text("Finding Phone").font(Theme.font(15, weight: .bold)).foregroundColor(Theme.text)
                Text("Ready to be built out.").font(Theme.font(13)).foregroundColor(Theme.textSecondary)
                Button("Quit") { NSApplication.shared.terminate(nil) }.buttonStyle(.plain)
            }
            .padding(14).frame(width: 260).background(Theme.background)
        }
        .menuBarExtraStyle(.window)
    }
}
