import CoreBluetooth
import FindingPhoneCore
import Foundation

/// The Mac's side of docs/plans/protocol.md. Scans only between connect() and disconnect().
@MainActor final class CoreBluetoothLink: NSObject, PhoneLink {
    weak var delegate: PhoneLinkDelegate?

    private lazy var central = CBCentralManager(delegate: self, queue: .main)
    private var peripheral: CBPeripheral?
    private var challengeChar: CBCharacteristic?
    private var commandChar: CBCharacteristic?
    private var statusChar: CBCharacteristic?
    private var wantedTag: Data?
    private var ready = false
    private var pendingCommand: Command?
    private var key = Data()
    private var wantsScan = false

    private let serviceID = CBUUID(string: Wire.service)
    private let challengeID = CBUUID(string: Wire.challenge)
    private let commandID = CBUUID(string: Wire.command)
    private let statusID = CBUUID(string: Wire.status)

    override init() {
        super.init()
        _ = central // creating it starts the Bluetooth state reports (and the permission prompt)
    }

    var radio: Radio {
        switch central.state {
        case .poweredOn: return .ready
        case .poweredOff: return .off
        case .unauthorized: return .denied
        case .unsupported: return .unsupported
        default: return .unknown
        }
    }

    func connect(key: Data) {
        self.key = key
        wantedTag = CommandBuilder.tag(key: key)
        if ready, peripheral?.state == .connected { delegate?.linkReady(); return }
        reset()
        wantsScan = true
        startScanIfPossible()
    }

    func send(_ command: Command) {
        guard ready, let p = peripheral, let challengeChar else { return delegate?.commandFinished(command, success: false) ?? () }
        pendingCommand = command
        p.readValue(for: challengeChar) // a fresh challenge for every command
    }

    func disconnect() {
        reset()
    }

    private func reset() {
        wantsScan = false
        if central.isScanning { central.stopScan() }
        if let p = peripheral { central.cancelPeripheralConnection(p) }
        peripheral = nil
        challengeChar = nil; commandChar = nil; statusChar = nil
        ready = false
        pendingCommand = nil
    }

    private func startScanIfPossible() {
        guard wantsScan, central.state == .poweredOn, !central.isScanning else { return }
        // Duplicates on: the tag arrives in the scan response, which may follow the first packet.
        central.scanForPeripherals(withServices: [serviceID], options: [CBCentralManagerScanOptionAllowDuplicatesKey: true])
    }
}

extension CoreBluetoothLink: CBCentralManagerDelegate {
    nonisolated func centralManagerDidUpdateState(_ central: CBCentralManager) {
        MainActor.assumeIsolated {
            if central.state == .poweredOn { startScanIfPossible() }
            delegate?.radioChanged()
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral,
                                    advertisementData: [String: Any], rssi RSSI: NSNumber) {
        MainActor.assumeIsolated {
            guard wantsScan, self.peripheral == nil, let tag = wantedTag,
                  let data = advertisementData[CBAdvertisementDataManufacturerDataKey] as? Data,
                  data == Data([UInt8(Wire.companyID & 0xFF), UInt8(Wire.companyID >> 8)]) + tag else { return }
            central.stopScan()
            self.peripheral = peripheral // keep it alive
            peripheral.delegate = self
            central.connect(peripheral)
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        MainActor.assumeIsolated {
            delegate?.linkConnected()
            peripheral.discoverServices([serviceID])
        }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        MainActor.assumeIsolated { lost(peripheral) }
    }

    nonisolated func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        MainActor.assumeIsolated { lost(peripheral) }
    }

    private func lost(_ p: CBPeripheral) {
        guard p === peripheral else { return } // one we dropped ourselves
        reset()
        delegate?.linkLost()
    }
}

extension CoreBluetoothLink: CBPeripheralDelegate {
    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        MainActor.assumeIsolated {
            guard let s = peripheral.services?.first(where: { $0.uuid == serviceID }) else { return lost(peripheral) }
            peripheral.discoverCharacteristics([challengeID, commandID, statusID], for: s)
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        MainActor.assumeIsolated {
            for c in service.characteristics ?? [] {
                if c.uuid == challengeID { challengeChar = c }
                if c.uuid == commandID { commandChar = c }
                if c.uuid == statusID { statusChar = c }
            }
            guard challengeChar != nil, commandChar != nil, let statusChar else { return lost(peripheral) }
            peripheral.setNotifyValue(true, for: statusChar)
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didUpdateNotificationStateFor characteristic: CBCharacteristic, error: Error?) {
        MainActor.assumeIsolated {
            guard error == nil else { return lost(peripheral) }
            ready = true
            peripheral.readValue(for: characteristic) // current status
            delegate?.linkReady()
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        MainActor.assumeIsolated {
            if characteristic.uuid == statusID, let b = characteristic.value?.first {
                delegate?.statusChanged(ringing: b == 1)
            } else if characteristic.uuid == challengeID, let cmd = pendingCommand, let commandChar {
                guard error == nil, let challenge = characteristic.value, challenge.count == Wire.challengeLength else {
                    pendingCommand = nil
                    return delegate?.commandFinished(cmd, success: false) ?? ()
                }
                peripheral.writeValue(CommandBuilder.command(cmd, key: key, challenge: challenge),
                                      for: commandChar, type: .withResponse)
            }
        }
    }

    nonisolated func peripheral(_ peripheral: CBPeripheral, didWriteValueFor characteristic: CBCharacteristic, error: Error?) {
        MainActor.assumeIsolated {
            guard characteristic.uuid == commandID, let cmd = pendingCommand else { return }
            pendingCommand = nil
            delegate?.commandFinished(cmd, success: error == nil)
            if error == nil, let statusChar { peripheral.readValue(for: statusChar) } // in case a notification was missed
        }
    }
}
