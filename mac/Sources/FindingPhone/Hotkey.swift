import Carbon.HIToolbox
import Foundation

/// A global shortcut: ⌃⌥⌘ plus one letter. Needs no extra permission or package.
struct Shortcut: Identifiable, Hashable {
    let letter: String
    let keyCode: Int
    var id: String { letter }
    var label: String { "⌃⌥⌘" + letter }

    static let all = [
        Shortcut(letter: "P", keyCode: kVK_ANSI_P), // phone (the default)
        Shortcut(letter: "L", keyCode: kVK_ANSI_L), // locate
        Shortcut(letter: "F", keyCode: kVK_ANSI_F), // find
    ]
}

/// Registers the chosen shortcut with Carbon's RegisterEventHotKey and calls `onPress`.
@MainActor final class Hotkey: ObservableObject {
    @Published private(set) var current: Shortcut
    /// True when another app already owns the shortcut, so it does nothing until another is chosen.
    @Published private(set) var taken = false

    var onPress: () -> Void = {}
    private let defaultsKey = "shortcutLetter"
    private var hotKey: EventHotKeyRef?
    private var handler: EventHandlerRef?

    init() {
        let saved = UserDefaults.standard.string(forKey: defaultsKey)
        current = Shortcut.all.first { $0.letter == saved } ?? Shortcut.all[0]
        installHandler()
        register()
    }

    func choose(_ shortcut: Shortcut) {
        current = shortcut
        UserDefaults.standard.set(shortcut.letter, forKey: defaultsKey)
        register()
    }

    private func installHandler() {
        var spec = EventTypeSpec(eventClass: OSType(kEventClassKeyboard), eventKind: UInt32(kEventHotKeyPressed))
        let callback: EventHandlerUPP = { _, _, userData in
            guard let userData else { return noErr }
            let me = Unmanaged<Hotkey>.fromOpaque(userData).takeUnretainedValue()
            Task { @MainActor in me.onPress() }
            return noErr
        }
        InstallEventHandler(GetApplicationEventTarget(), callback, 1, &spec,
                            Unmanaged.passUnretained(self).toOpaque(), &handler)
    }

    private func register() {
        if let hotKey { UnregisterEventHotKey(hotKey); self.hotKey = nil }
        let id = EventHotKeyID(signature: OSType(0x4650484B), id: 1) // 'FPHK'
        let status = RegisterEventHotKey(UInt32(current.keyCode), UInt32(controlKey | optionKey | cmdKey), id,
                                         GetApplicationEventTarget(), 0, &hotKey)
        taken = status != noErr
    }
}
