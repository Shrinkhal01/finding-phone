import FindingPhoneCore
import SwiftUI

struct MenuView: View {
    @ObservedObject var controller: RingController
    @ObservedObject var hotkey: Hotkey
    @ObservedObject var login: LoginItem
    @Environment(\.openWindow) private var openWindow

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Finding Phone")
                .font(Theme.font(15, weight: .bold))
                .foregroundColor(Theme.text)

            primaryButton
            if let note { Text(note.text).font(Theme.font(13)).foregroundColor(note.color).fixedSize(horizontal: false, vertical: true) }
            secondaryButtons
            if controller.isPaired { reachBlock }

            Divider().background(Theme.border)
            settingsBlock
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

    /// "Last reached 12 days ago", and after 14 days a nudge to run the silent test.
    private var reachBlock: some View {
        TimelineView(.everyMinute) { context in
            VStack(alignment: .leading, spacing: 6) {
                let suggest = Reach.testSuggested(last: controller.lastReached, now: context.date)
                Text(Reach.text(last: controller.lastReached, now: context.date))
                    .font(Theme.font(12)).foregroundColor(suggest ? Theme.warning : Theme.textSecondary)
                if suggest || controller.test != .none {
                    Text("Test connection checks the phone without ringing it.")
                        .font(Theme.font(12)).foregroundColor(Theme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                    TestConnectionRow(controller: controller)
                }
            }
        }
    }

    private var settingsBlock: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Shortcut").foregroundColor(Theme.textSecondary)
                Spacer()
                Menu(hotkey.current.label) {
                    ForEach(Shortcut.all) { shortcut in
                        Button(shortcut.label) { hotkey.choose(shortcut) }
                    }
                }
                .menuStyle(.borderlessButton).fixedSize()
            }
            if hotkey.taken {
                Text("Another app already uses \(hotkey.current.label). Choose a different shortcut.")
                    .font(Theme.font(12)).foregroundColor(Theme.warning)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Toggle("Open at login", isOn: Binding(get: { login.enabled }, set: { login.set($0) }))
                .toggleStyle(.checkbox).foregroundColor(Theme.textSecondary)
            if let error = login.error {
                Text(error).font(Theme.font(12)).foregroundColor(Theme.warning)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .font(Theme.font(13))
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
        case .notPaired:
            if let problem = controller.keychainProblem { return (problem, Theme.warning) }
            return ("No phone paired yet.", Theme.textSecondary)
        case .radio(.off): return ("Bluetooth is off on this Mac.", Theme.warning)
        case .radio(.denied): return ("Bluetooth is not allowed for Finding Phone.", Theme.warning)
        case .radio(.unsupported): return ("This Mac has no Bluetooth.", Theme.error)
        case .radio(_): return ("Waiting for Bluetooth…", Theme.textSecondary)
        case .searching(let slow):
            return slow ? ("Not found yet. Carry the Mac to another room. I'm still looking.", Theme.warning) : nil
        case .ringing: return ("Ringing", Theme.success)
        case .notFound:
            if controller.connectedNoAnswer { return (RingController.noAnswerHelp, Theme.warning) }
            return ("Couldn't find it. The phone may be off, out of range, or have Bluetooth off. If you reinstalled the phone app, pair again.", Theme.warning)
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
