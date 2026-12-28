import FindingPhoneCore
import SwiftUI

/// "Test connection": the phone answers, but does not ring.
struct TestConnectionRow: View {
    @ObservedObject var controller: RingController

    var body: some View {
        HStack(spacing: 10) {
            Button("Test connection") { controller.testConnection() }
                .disabled(controller.test == .running)
            Text(text).font(Theme.font(13)).foregroundColor(color)
                .fixedSize(horizontal: false, vertical: true)
        }
        .buttonStyle(.bordered)
    }

    private var text: String {
        switch controller.test {
        case .none: return ""
        case .running: return "Looking for the phone…"
        case .ok: return "Connected"
        case .failed:
            if controller.connectedNoAnswer { return RingController.noAnswerHelp }
            return "No answer. Is Bluetooth on? If you reinstalled the phone app, scan the code again."
        }
    }

    private var color: Color {
        switch controller.test {
        case .ok: return Theme.success
        case .failed: return Theme.warning
        default: return Theme.textSecondary
        }
    }
}
