# BLE protocol (v1)

Source of truth for both apps. Any change needs a version bump and updates on both sides.

## UUIDs

| Item | UUID |
|---|---|
| Service | `b4ebbba5-9670-4c01-a81a-b0f597a0e31c` |
| Command characteristic (write, with response) | `be515e3c-f27c-4c8b-a5d3-06f0e20969e7` |
| Status characteristic (read + notify) | `fdd607ed-2338-4207-8b21-0650c5a96e52` |

## Advertising (phone)

- **Advertise data:** the service UUID (128-bit). Connectable.
- **Scan response:** manufacturer data, company ID `0xFFFF` (the test/reserved ID, fine for personal use), payload = 4-byte **device tag**.
- `deviceTag = HMAC-SHA256(key, ASCII "finding-phone-id")[0..4]`. The Mac uses it to pick *its* phone when several are nearby.
- Settings: `ADVERTISE_MODE_LOW_POWER`, `ADVERTISE_TX_POWER_MEDIUM`. Before pairing, the phone does not advertise.

## Command (Mac → phone): 26 bytes

| Offset | Size | Field |
|---|---|---|
| 0 | 1 | version = `0x01` |
| 1 | 1 | command: `0x01` RING, `0x02` STOP, `0x03` PING |
| 2 | 8 | timestamp, Unix ms, big-endian uint64 |
| 10 | 16 | `HMAC-SHA256(key, bytes[0..10])`, first 16 bytes |

The phone **rejects** a command (GATT error `0x80`, no action) if any of these are true:
- the length isn't 26 or the version is unknown
- the HMAC doesn't match (use constant-time compare)
- `|now − timestamp| > 60 000 ms`
- the timestamp is ≤ the last accepted timestamp (replay). Keep the last one in memory and in DataStore.

RING starts ringing (it's a no-op if already ringing). STOP stops it. PING does nothing but proves the link works.

## Status (phone → Mac): 2 bytes

| Byte | Meaning |
|---|---|
| 0 | state: `0x00` idle, `0x01` ringing |
| 1 | battery percent 0–100 |

The phone notifies on every state change. The Mac subscribes after connecting.

## Pairing QR

The Mac shows a QR with the text `findingphone:1:<base32 key, no padding>` (32-byte key → 52 chars). Manual fallback: the same base32 string, grouped in fours for typing; ignore dashes, spaces and case.

## Test vectors (both platforms must pass)

`key = 00 01 02 … 1f` (bytes 0..31), `timestamp = 1765270800000`

| Command | Expected 26-byte hex |
|---|---|
| RING | `01010000019b0256c6807957bc94a86cf07e567e56dc0613062a` |
| STOP | `01020000019b0256c68006b11b4a32d9ef0f6841e76e4047bd7a` |
| PING | `01030000019b0256c6809c680177b981a1aa019088c3a6136531` |
| deviceTag | `aaf23f3f` |
