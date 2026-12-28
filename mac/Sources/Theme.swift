import SwiftUI

/// Colours from overview section 6.
enum Theme {
    static let background = Color(hex: 0x1E1E1E)
    static let card = Color(hex: 0x242424)
    static let border = Color(hex: 0x3A3A3A)
    static let primary = Color(hex: 0xE95420)
    static let onPrimary = Color(hex: 0x1A0802)
    static let text = Color(hex: 0xF2F2F2)
    static let textSecondary = Color(hex: 0xC5C5C5)
    static let success = Color(hex: 0x8AE234)
    static let warning = Color(hex: 0xFCE94F)
    static let error = Color(hex: 0xEF2929)
    static let radius: CGFloat = 3

    static func font(_ size: CGFloat, weight: Font.Weight = .regular) -> Font {
        NSFont(name: "Ubuntu", size: size) != nil
            ? .custom("Ubuntu", size: size).weight(weight)
            : .system(size: size, weight: weight)
    }
}

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}
