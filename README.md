# PlayLink 🎮

**Turn your Android phone into a wireless Xbox-compatible gamepad for Windows — over Wi-Fi.**

No Bluetooth. No USB. No internet. Just your local network.

---

## How It Works

```
Android (PlayLink app)  ──Wi-Fi──►  Windows PC (PlayLink Host)  ──virtual HID──►  Games
     touch input                     WebSocket server                 ViGEmBus
     UDP discovery                   UDP beacon                       Xbox 360 device
```

1. Run **PlayLink Host** on your Windows PC → it starts a WebSocket server and broadcasts a UDP beacon.
2. Open **PlayLink** on your Android phone → it discovers the PC automatically.
3. Enter the 4-digit PIN shown on the PC (or scan the QR code).
4. The phone becomes an Xbox-style wireless controller.

---

## Requirements

### Windows PC
- Windows 10 / 11
- .NET 10 Runtime
- **ViGEmBus driver** (for real Xbox controller emulation)
  - Download: https://github.com/nefarius/ViGEmBus/releases
  - Without it, the app runs in Mock mode (logs inputs, games won't see the controller)
- Both PC and phone on the **same Wi-Fi network**

### Android
- Android 8.0+ (API 26)
- Camera permission (for QR scanning)
- Same Wi-Fi network as the PC

---

## Quick Start

### 1 — Install ViGEmBus (PC)
Download and run `ViGEmBus_Setup_*.exe` from the releases page. Reboot if prompted.

### 2 — Run PlayLink Host (PC)
```
cd pc-host
dotnet run --project WifiGamepad.Host
```
Or open `PlayLink.sln` in Visual Studio 2022+ and press F5.

Click **Start Server**. Note the PIN and QR code displayed.

### 3 — Install PlayLink (Android)
Build via Android Studio, or sideload the APK:
```
cd android-controller
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

### 4 — Connect
- Open PlayLink on your phone.
- Your PC appears in **Discovered PCs** within a few seconds.
- Enter the 4-digit PIN (or tap **Scan QR** and point at the PC screen).
- Tap the PC name → the controller appears.

### 5 — Verify (optional)
Open **Control Panel → Devices and Printers → Game Controllers** on Windows.
You should see "Xbox 360 Controller for Windows" listed and responsive.

---

## Project Structure

```
wifi-gamepad/
├── pc-host/
│   ├── PlayLink.sln
│   ├── WifiGamepad.Core/        # Domain models, protocol DTOs, interfaces
│   ├── WifiGamepad.Networking/  # WebSocket server, UDP beacon
│   ├── WifiGamepad.Gamepad/     # ViGEm adapter, Mock adapter
│   ├── WifiGamepad.Host/        # WPF application (MVVM)
│   └── WifiGamepad.Tests/       # xUnit tests
│
├── android-controller/
│   └── app/src/main/java/com/wifigamepad/controller/
│       ├── data/                # DataStore preferences
│       ├── domain/model/        # Domain models
│       ├── network/             # WebSocket client, UDP discovery, protocol
│       └── ui/
│           ├── connection/      # Discovery + QR scan screen
│           ├── controller/      # Gamepad layout (joysticks, buttons, triggers)
│           └── theme/           # PlayLink dark theme
│
├── protocol/                    # Protocol documentation
├── docs/                        # Setup and troubleshooting guides
└── README.md
```

---

## Network Ports

| Port  | Protocol | Purpose                        |
|-------|----------|--------------------------------|
| 55556 | TCP/WS   | WebSocket controller input     |
| 55557 | UDP      | PC discovery beacon (broadcast)|

Add Windows Firewall rules if the PC doesn't auto-discover:
```powershell
# Run as Administrator
netsh advfirewall firewall add rule name="PlayLink WS" dir=in action=allow protocol=TCP localport=55556
netsh advfirewall firewall add rule name="PlayLink UDP" dir=in action=allow protocol=UDP localport=55557
```

---

## Security

- WebSocket server only accepts connections from RFC-1918 private IP ranges (10.x, 172.16-31.x, 192.168.x).
- 4-digit PIN required for every new pairing session.
- PIN regenerates after each successful pair and after server restart.
- QR code encodes `wfgp://IP:PORT?pin=XXXX` — valid for the current session only.

---

## Communication Protocol

See [`protocol/messages.md`](protocol/messages.md) for the full message specification.

**Input rate:** ~60 Hz (16ms throttle), state-change driven — no unnecessary repeated messages.  
**Heartbeat:** ping/pong every 3 seconds.  
**Disconnect safety:** all virtual controller inputs reset to zero immediately on disconnect.

---

## Troubleshooting

See [`docs/troubleshooting.md`](docs/troubleshooting.md).

**PC not appearing in app?**
- Check both devices are on the same Wi-Fi network (not guest vs main).
- Check Windows Firewall — add port 55557 UDP inbound.
- Try manual IP entry.

**Games don't see the controller?**
- ViGEmBus driver must be installed (see Settings page in the PC app for status).
- After installing ViGEmBus, restart PlayLink Host.

**High latency?**
- Use 5 GHz Wi-Fi for lower latency.
- Avoid Wi-Fi extenders between the devices.
