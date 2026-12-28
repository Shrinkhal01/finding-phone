import FindingPhoneCore
import SwiftUI

struct MenuView: View {
    @ObservedObject var controller: RingController
    @Environment(\.openWindow) private var openWindow

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Finding Phone")
                .font(Theme.font(15, weight: .bold))
                .foregroundColor(Theme.text)

            primaryButton
            if let note { Text(note.text).font(Theme.font(13)).foregroundColor(note.color).fixedSize(horizontal: false, vertical: true) }
            secondaryButtons

            Divider().background(Theme.border)
            HStack {
                if controller.isPaired {
                    Button("Pair again") { showPairWindow() }.buttonStyle(.plain)
                }
                Spacer()
                Button("Quit") { NSApplication.shared.terminate(nil) }.buttonStyle(.plain)
            }
            .font(Theme.font(13))
            .foregroundColor(Theme.textSecondary)
        }
        .padding(14)
        .frame(width: 280)
        .background(Theme.background)
    }

    @ViewBuilder private var primaryButton: some View {
        switch controller.state {
        case .idle, .notFound, .lostContact:
            bigButton(controller.state == .idle ? "Ring my phone"
                      : controller.state == .notFound ? "Try again" : "Ring again") { controller.ring() }
        case .searching:
            bigButton("Looking for your phone…", enabled: false) {}
        case .ringing:
            bigButton("Stop") { controller.stop() }
        case .notPaired:
            bigButton("Pair a phone") { showPairWindow() }
        case .radio(let r):
            bigButton(r == .denied ? "Allow Bluetooth for this app" : "Open Bluetooth settings", enabled: r != .unsupported) {
                openSettings(r)
            }
        }
    }

    @ViewBuilder private var secondaryButtons: some View {
        if case .searching = controller.state {
            Button("Cancel") { controller.cancel() }
                .buttonStyle(.plain).font(Theme.font(13)).foregroundColor(Theme.textSecondary)
        }
    }

    private var note: (text: String, color: Color)? {
        switch controller.state {
        case .idle: return nil
        case .notPaired: return ("No phone paired yet.", Theme.textSecondary)
        case .radio(.off): return ("Bluetooth is off on this Mac.", Theme.warning)
        case .radio(.denied): return ("Bluetooth is not allowed for Finding Phone.", Theme.warning)
        case .radio(.unsupported): return ("This Mac has no Bluetooth.", Theme.error)
        case .radio(_): return ("Waiting for Bluetooth…", Theme.textSecondary)
        case .searching(let slow):
            return slow ? ("Not found yet. Carry the Mac to another room. I'm still looking.", Theme.warning) : nil
        case .ringing: return ("Ringing", Theme.success)
        case .notFound:
            return ("Couldn't find it. The phone may be off, out of range, or have Bluetooth off.", Theme.warning)
        case .lostContact:
            return ("Lost contact. It stops by itself within 2 minutes.", Theme.warning)
        }
    }

    private func bigButton(_ title: String, enabled: Bool = true, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(Theme.font(16, weight: .bold))
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(enabled ? Theme.primary : Theme.border)
                .foregroundColor(enabled ? Theme.onPrimary : Theme.textSecondary)
                .cornerRadius(Theme.radius)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }

    private func showPairWindow() {
        controller.beginPairing()
        openWindow(id: "pair")
        NSApp.activate(ignoringOtherApps: true)
    }

    private func openSettings(_ r: Radio) {
        let page = r == .denied ? "com.apple.preference.security?Privacy_Bluetooth" : "com.apple.BluetoothSettings"
        NSWorkspace.shared.open(URL(string: "x-apple.systempreferences:\(page)")!)
    }
}
