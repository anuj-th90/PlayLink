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

1. Run **PlayLink Host** on your Windows PC → starts a WebSocket server and broadcasts a UDP beacon.
2. Open **PlayLink** on your Android phone → discovers the PC automatically.
3. Enter the 4-digit PIN shown on the PC (or scan the QR code).
4. Phone becomes an Xbox-style wireless controller instantly.

---

## Features

- 🕹️ Dual analog joysticks with configurable dead zone and sensitivity
- 🔵🔴🟡🟣 Full Xbox face button cluster (A / B / X / Y)
- ⬆️ 8-direction D-pad
- LB / RB bumpers + LT / RT analog triggers (full 0–100% range)
- Start / Select / Guide center buttons
- QR code pairing — no manual IP entry needed
- UDP auto-discovery — PC appears in the app within seconds
- Ping/pong heartbeat every 3 s with live latency display
- Input watchdog — virtual controller resets to neutral on disconnect
- Mock mode — runs without ViGEmBus (safe for testing)
- Rolling 60-frame latency average shown in the PC dashboard

---

## Requirements

### Windows PC
- Windows 10 / 11
- .NET 10 Runtime
- **ViGEmBus driver** — required for real Xbox controller emulation
  - Download: https://github.com/nefarius/ViGEmBus/releases
  - Without it the app runs in Mock mode (inputs are logged; games won't see the controller)
- Both PC and phone on the **same Wi-Fi network**

### Android
- Android 8.0+ (API 26)
- Camera permission (QR scanning only)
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
Or open `PlayLink.sln` in Visual Studio 2022+ and press **F5**.

Click **Start Server**. The dashboard shows your local IP, PIN, and QR code.

### 3 — Build PlayLink (Android)
```bash
cd android-controller
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```
Or open the `android-controller` folder in Android Studio and run directly on your device.

### 4 — Connect
- Open PlayLink on your phone.
- Your PC appears in **Discovered PCs** within a few seconds.
- Enter the 4-digit PIN shown on the PC — or tap **Scan QR** and point at the screen.
- Tap the PC entry to connect. The controller screen appears immediately.

### 5 — Verify (optional)
Open **Control Panel → Devices and Printers → Game Controllers** on Windows.  
You should see **"Xbox 360 Controller for Windows"** listed and responding to input.

---

## Project Structure

```
PlayLink/
├── pc-host/
│   ├── PlayLink.sln
│   ├── WifiGamepad.Core/        # Domain models, protocol DTOs, interfaces
│   ├── WifiGamepad.Networking/  # WebSocket server, UDP beacon
│   ├── WifiGamepad.Gamepad/     # ViGEm adapter, Mock adapter
│   ├── WifiGamepad.Host/        # WPF application (MVVM)
│   └── WifiGamepad.Tests/       # xUnit + NSubstitute tests
│
├── android-controller/
│   └── app/src/main/java/com/wifigamepad/controller/
│       ├── data/                # DataStore preferences
│       ├── di/                  # Hilt modules (NetworkModule, ApplicationScope)
│       ├── domain/model/        # Domain models (ConnectionState, ControllerInput…)
│       ├── network/             # WebSocket client, UDP discovery, protocol
│       └── ui/
│           ├── connection/      # Discovery, QR scanner, manual IP entry
│           ├── controller/      # Gamepad layout — joysticks, buttons, triggers
│           └── theme/           # PlayLink dark theme
│
├── protocol/                    # Wire protocol documentation
├── docs/                        # Architecture, setup, troubleshooting, performance
└── README.md
```

---

## Network Ports

| Port  | Protocol | Purpose                         |
|-------|----------|---------------------------------|
| 55556 | TCP/WS   | WebSocket controller input      |
| 55557 | UDP      | PC discovery beacon (broadcast) |

If the PC doesn't appear automatically, add Windows Firewall inbound rules:

```powershell
# Run as Administrator
netsh advfirewall firewall add rule name="PlayLink WS"  dir=in action=allow protocol=TCP localport=55556
netsh advfirewall firewall add rule name="PlayLink UDP" dir=in action=allow protocol=UDP localport=55557
```

---

## Security

- WebSocket server only accepts RFC-1918 private IP ranges (10.x, 172.16–31.x, 192.168.x).
- 4-digit PIN required for every new pairing session.
- PIN regenerates after each successful pair and on server restart.
- QR code encodes `wfgp://IP:PORT?pin=XXXX` — valid for the current session only.
- Unauthenticated input messages (before pairing completes) are silently dropped.

---

## Communication Protocol

See [`protocol/messages.md`](protocol/messages.md) for the full message specification.

| Concern | Detail |
|---------|--------|
| Input rate | ~60 Hz max (16 ms throttle), state-change driven |
| Keepalive | Input sent at least every 100 ms even when state is unchanged |
| Heartbeat | Ping/pong every 3 s — runs on an application-scoped coroutine (survives screen navigation) |
| Idle timeout | PC disconnects the client after 5 s of silence |
| Disconnect safety | All virtual controller axes and buttons reset to neutral immediately |

---

## Architecture Notes

### PC (WPF + ASP.NET Core Kestrel)
- **`HostService`** — central orchestrator; wires WebSocket events to pairing, input processing, and the virtual gamepad
- **`WebSocketServer`** — embedded Kestrel server; one client at a time; private-IP guard
- **`UdpBeaconService`** — broadcasts discovery packets every second on port 55557
- **`ControllerInputService`** — sequence validation, one-way latency tracking (60-frame rolling average), ViGEm feed
- **`ViGEmGamepadAdapter`** — full Xbox 360 axis + button mapping via ViGEmBus
- **`PairingService`** — 4-digit PIN generation and validation

### Android (Kotlin + Jetpack Compose + Hilt)
- **`GamepadWebSocketClient`** — `@Singleton`; heartbeat runs on `@ApplicationScope` so it survives `ViewModel` recreation and navigation stack changes
- **`UdpDiscoveryService`** — listens for UDP beacons and surfaces discovered hosts as a `StateFlow`
- **`ConnectionViewModel`** — drives the discovery + pairing screen
- **`ControllerViewModel`** — translates touch events into `ControllerInput` and streams them to the WebSocket client
- **`NetworkModule`** — Hilt module providing `OkHttpClient` and the application-scoped `CoroutineScope`

---

## Troubleshooting

See [`docs/troubleshooting.md`](docs/troubleshooting.md) for the full guide.

**PC not appearing in the app?**
- Confirm both devices are on the same Wi-Fi network (not guest vs. main, not 5 GHz vs. 2.4 GHz on a split SSID router).
- Add port 55557 UDP inbound to Windows Firewall (see above).
- Use **Manual IP Entry** as a fallback.

**Games don't see the controller?**
- ViGEmBus must be installed — the PC Settings page shows the current adapter status.
- After installing ViGEmBus, restart PlayLink Host.

**Disconnects a few seconds after connecting?**
- Ensure your Android Wi-Fi is not in power-saving mode (Settings → Wi-Fi → Advanced → Keep Wi-Fi on during sleep → Always).
- The heartbeat now runs on an application-scoped coroutine and will not be cancelled by navigation. If you are on an older build, update to the latest `GamepadWebSocketClient`.

**High latency?**
- Use 5 GHz Wi-Fi — lower congestion, lower latency.
- Avoid Wi-Fi extenders or mesh hops between the two devices.
- Check the latency readout in the PC dashboard (rolling 60-frame average).

---

## Running Tests (PC)

```bash
cd pc-host
dotnet test
```

Covers protocol parsing, sequence validation, timeout/reliability scenarios, and network info detection. The test suite uses `NSubstitute` mocks — ViGEmBus is never required to run tests.