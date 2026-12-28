# Stage 5+: Later ideas (backlog, not for building yet)

Each one needs its own short plan before coding.

- **Ring from anywhere:** a Firebase Cloud Messaging high-priority push as a fallback when BLE can't find the phone. Needs a Firebase project and a way for the Mac to send pushes. Keep it opt-in, so the core stays offline and account-free.
- **Ring the Mac from the phone** (reverse direction) to find a misplaced laptop.
- **Protocol v2:** configurable ring duration and sound sent in the command; a "hunt mode" command that switches the phone to low-latency advertising for 2 minutes for faster proximity updates.
- **More platforms:** Windows / Linux tray clients (same protocol), a Wear OS tile, a Raycast / Alfred extension.
- **Multiple phones** per Mac (family), each with its own key and tag.
- **Last known location** of the phone when it leaves range (phone-side, opt-in).
