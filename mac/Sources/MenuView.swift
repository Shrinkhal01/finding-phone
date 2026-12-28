import SwiftUI

struct MenuView: View {
    @ObservedObject var controller: RingController

    private var busy: Bool { controller.state == .opening || controller.state == .waiting }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Finding Phone")
                .font(Theme.font(15, weight: .bold))
                .foregroundColor(Theme.text)

            Button(action: { Task { await controller.ring() } }) {
                Text("Ring my phone")
                    .font(Theme.font(16, weight: .bold))
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .background(busy ? Theme.border : Theme.primary)
                    .foregroundColor(busy ? Theme.textSecondary : Theme.onPrimary)
                    .cornerRadius(Theme.radius)
            }
            .buttonStyle(.plain)
            .disabled(busy)

            Text(statusText)
                .font(Theme.font(13))
                .foregroundColor(statusColor)
                .fixedSize(horizontal: false, vertical: true)

            Divider().background(Theme.border)

            Button("Quit") { NSApplication.shared.terminate(nil) }
                .buttonStyle(.plain)
                .font(Theme.font(13))
                .foregroundColor(Theme.textSecondary)
        }
        .padding(14)
        .frame(width: 260)
        .background(Theme.background)
    }

    private var statusText: String {
        switch controller.state {
        case .idle: return "Ready."
        case .opening: return "Opening Find Hub…"
        case .waiting: return "Waiting for the page…"
        case .pressed: return "Pressed Play sound. Listen for your phone."
        case .needsYou(let message): return message
        }
    }

    private var statusColor: Color {
        switch controller.state {
        case .pressed: return Theme.success
        case .needsYou: return Theme.warning
        default: return Theme.textSecondary
        }
    }
}
