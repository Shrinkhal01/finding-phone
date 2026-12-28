import CoreImage.CIFilterBuiltins
import FindingPhoneCore
import SwiftUI

struct PairView: View {
    @ObservedObject var controller: RingController

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Pair a phone").font(Theme.font(17, weight: .bold)).foregroundColor(Theme.text)
            Text("On the phone, open Finding Phone, tap Scan the code, and point it here. Keep Bluetooth on, both devices.")
                .font(Theme.font(13)).foregroundColor(Theme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)

            if let problem = controller.keychainProblem {
                Text(problem).font(Theme.font(13)).foregroundColor(Theme.warning)
                    .fixedSize(horizontal: false, vertical: true)
            }

            if let url = controller.pairingURL, let image = Self.qr(url) {
                Image(nsImage: image)
                    .interpolation(.none).resizable().frame(width: 220, height: 220)
                    .padding(8).background(Color.white).cornerRadius(Theme.radius)
            }

            if let code = controller.typedCode {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Or type this code on the phone").font(Theme.font(12)).foregroundColor(Theme.textSecondary)
                    Text(code).font(.custom("Ubuntu Mono", size: 14).monospaced())
                        .foregroundColor(Theme.text).textSelection(.enabled)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }

            TestConnectionRow(controller: controller)

            Divider().background(Theme.border)
            HStack(spacing: 14) {
                Button("Make a new code") { controller.newCode() }
                Button("Forget this phone") { controller.forgetPhone() }
            }
            .buttonStyle(.plain).font(Theme.font(12)).foregroundColor(Theme.textSecondary)
            Text("A new code stops the old pairing, so scan it again. Test connection makes the phone answer, but does not ring it.")
                .font(Theme.font(12)).foregroundColor(Theme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(18)
        .frame(width: 300)
        .background(Theme.background)
    }

    private static func qr(_ text: String) -> NSImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let out = filter.outputImage else { return nil }
        let scaled = out.transformed(by: CGAffineTransform(scaleX: 8, y: 8))
        let rep = NSCIImageRep(ciImage: scaled)
        let image = NSImage(size: rep.size)
        image.addRepresentation(rep)
        return image
    }
}
