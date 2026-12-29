# Bluetooth protocol, version 2

The only source for both apps. Version 1 in `archive-android-app/` is dead. It relied on the two clocks agreeing, which an offline finder should not.

## IDs

| Item | UUID | Access |
|---|---|---|
| Service | `b4ebbba5-9670-4c01-a81a-b0f597a0e31c` | |
| Challenge | `6f0d9c52-3f0e-4b8e-9d5c-7a1c2e84b310` | read |
| Command | `be515e3c-f27c-4c8b-a5d3-06f0e20969e7` | write with response |
| Status | `fdd607ed-2338-4207-8b21-0650c5a96e52` | read, notify |

No Bluetooth-level pairing. The signature does the protecting.

## Broadcast (phone)

- Advertising data: the service UUID. Connectable.
- Scan response: manufacturer data, company ID `0xFFFF`, payload = the 4-byte device tag.
- `tag = HMAC-SHA256(key, ASCII "fp2-device-tag")`, first 4 bytes.
- `ADVERTISE_MODE_LOW_POWER`, `ADVERTISE_TX_POWER_HIGH`, no timeout. Nothing is broadcast before pairing.
- The Mac matches on the tag, never on the Bluetooth address, because Android changes its address.

## Sending a command

1. The Mac connects, subscribes to Status and reads **Challenge**: 16 random bytes from `SecureRandom`, made for this connection.
2. The Mac writes **Command**, 18 bytes:

| Offset | Size | Field |
|---|---|---|
| 0 | 1 | version `0x02` |
| 1 | 1 | `0x01` RING, `0x02` STOP, `0x03` PING |
| 2 | 16 | first 16 bytes of `HMAC-SHA256(key, "fp2-command" + byte 0 + byte 1 + challenge)` |

3. The phone answers `GATT_SUCCESS`, or error `0x80` and does nothing if the length, version, command or signature is wrong, or if no challenge was read on this connection. Compare signatures in constant time.
4. After **every** command, accepted or not, the challenge is discarded. The Mac reads a new one before the next command.

RING while ringing restarts the auto-stop timer. STOP while idle succeeds. PING only proves the link works.

The phone drops a connection that has sent no valid command for 10 seconds. Once one is accepted, the limit is 5 minutes after the last. It must keep or resume broadcasting after every disconnect.

Service entries: the phone registers the service once and keeps it registered while the app runs, including across unpair and re-pairing (a new key changes only the tag and the secret). The Mac must not rely on remembered entry numbers; it discovers them on every connection. If the phone's app does not answer within 6 s of connecting, the Mac drops the link and connects again, up to three times. If a Mac connects and sends no request for 4 s, the phone rebuilds its service (rate-limited) and the Mac connects again about 3 s after the drop.

## Status (1 byte)

`0x00` idle, `0x01` ringing. The phone notifies on every change.

## Pairing QR

`findingphone:2:<key>`, where the key is 32 random bytes in base32 without padding (52 characters). For typing by hand, show it in groups of four. Ignore spaces, dashes and case. A new pairing replaces the old key.

## Test vectors (both apps must pass)

Key = bytes `00 01 … 1f`, base32 `AAAQEAYEAUDAOCAJBIFQYDIOB4IBCEQTCQKRMFYYDENBWHA5DYPQ`.
Challenge = `a0a1a2a3a4a5a6a7a8a9aaabacadaeaf`.

| Item | Expected hex |
|---|---|
| tag | `8d964742` |
| RING | `0201d6371557cd7f478cc49dbe7ed74ee662` |
| STOP | `0202ad5fcdc8f1d6c7c8ac4d364a4e3b43dd` |
| PING | `0203cb807cf4c8c5a7af583ef14cc075b8d7` |
