# PlayLink — Setup Guide

## Prerequisites

### PC (Windows 10 / 11)

| Requirement | Version | Link |
|---|---|---|
| .NET 10 Runtime | 10.0+ | https://dotnet.microsoft.com/download/dotnet/10.0 |
| Visual Studio 2022 | 17.8+ (optional, for building) | https://visualstudio.microsoft.com |
| ViGEmBus Driver | Latest | https://github.com/nefarius/ViGEmBus/releases |

### Android

| Requirement | Detail |
|---|---|
| Android version | 8.0 Oreo (API 26) or higher |
| Camera | Required for QR scanning (can be skipped with manual IP) |
| Wi-Fi | Same network as the PC |

---

## Step 1 — Install ViGEmBus (PC)

ViGEmBus is a kernel-mode Windows driver that creates virtual Xbox 360 / DualShock 4 controllers. PlayLink uses it to make your phone appear as an Xbox controller to games.

1. Go to: https://github.com/nefarius/ViGEmBus/releases
2. Download the latest `ViGEmBus_Setup_*.exe`
3. Run the installer **as Administrator**
4. Reboot if prompted
5. Verify: open **Device Manager** → look for **"Nefarius Virtual Gamebus Enumerator"** under System devices

> **Without ViGEmBus:** PlayLink still runs but uses a Mock adapter that logs inputs without creating a real controller device. Games will not see the controller. The Settings page in the PC app shows which adapter is active.

---

## Step 2 — Configure Windows Firewall

PlayLink needs two inbound rules. Run these in **PowerShell as Administrator**:

```powershell
# WebSocket server (controller input)
netsh advfirewall firewall add rule `
  name="PlayLink WebSocket" `
  dir=in action=allow protocol=TCP localport=55556

# UDP discovery beacon
netsh advfirewall firewall add rule `
  name="PlayLink Discovery" `
  dir=in action=allow protocol=UDP localport=55557
```

To remove later:
```powershell
netsh advfirewall firewall delete rule name="PlayLink WebSocket"
netsh advfirewall firewall delete rule name="PlayLink Discovery"
```

---

## Step 3 — Build and Run the PC App

### Option A — Visual Studio
1. Open `pc-host/PlayLink.sln`
2. Set **WifiGamepad.Host** as startup project
3. Press **F5** (Debug) or **Ctrl+F5** (Release)

### Option B — dotnet CLI
```powershell
cd pc-host
dotnet run --project WifiGamepad.Host
```

### Option C — Publish a self-contained, single-file EXE
This is what you want for handing the app to someone else to run — it bundles
the .NET runtime into the exe itself, so it works on a PC with no .NET
installed. It does NOT include the ViGEmBus driver (step above) — that's a
one-time separate install on the target machine; without it the app still
runs, just using a mock controller that doesn't actually appear to
Windows/Steam.
```powershell
cd pc-host
dotnet publish WifiGamepad.Host -c Release -p:PublishProfile=win-x64-standalone
# Output: WifiGamepad.Host/bin/Release/net10.0-windows/win-x64/publish/WifiGamepad.Host.exe
```
(Profile defined in `WifiGamepad.Host/Properties/PublishProfiles/win-x64-standalone.pubxml`
if you want to see or tweak the exact settings.)

Once running:
1. Click **Start Server** on the Dashboard
2. Note the **4-digit PIN** displayed (or point your phone at the **QR code**)
3. Note the **IP address** shown (e.g. `192.168.1.100`)

---

## Step 4 — Build and Install the Android App

### Option A — Android Studio
1. Open `android-controller/` as a project in Android Studio Hedgehog (2023.1) or later
2. Wait for Gradle sync to complete
3. Connect your Android device via USB with **USB Debugging** enabled
4. Click **Run ▶**

### Option B — Gradle CLI
```bash
cd android-controller
./gradlew assembleDebug
# APK at: app/build/outputs/apk/debug/app-debug.apk
```

Install via ADB:
```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Enable USB Debugging on Android
Settings → About Phone → tap **Build Number** 7 times → go back → Developer Options → enable **USB Debugging**

---

## Step 5 — Connect and Play

1. Open **PlayLink** on your Android phone
2. Your PC appears in **Discovered PCs** within a few seconds
3. Tap the PC name
4. Enter the **4-digit PIN** shown on the PC (or tap **Scan QR** and scan the code)
5. The controller interface opens
6. Test inputs in the PC app's **Controller Test** tab

---

## Step 6 — Verify Controller in Windows

1. Press **Win + R** → type `joy.cpl` → Enter
2. You should see **"Xbox 360 Controller for Windows"**
3. Click **Properties** → **Test** tab
4. Move joysticks and press buttons — values should update in real time

---

## Running Tests (PC)

```powershell
cd pc-host
dotnet test WifiGamepad.Tests
```

Expected output:
```
Passed! - Failed: 0, Passed: 25, Skipped: 0
```

> The test suite includes real-time watchdog tests that sleep for ~1.5 s each — total run time is approximately 20–25 seconds.

See [`docs/performance.md`](performance.md) for latency benchmarking instructions.

---

## Ports Reference

| Port | Protocol | Direction | Purpose |
|---|---|---|---|
| 55556 | TCP (WebSocket) | Inbound to PC | Controller input stream |
| 55557 | UDP | Inbound to PC | Discovery beacon listener |

Both must be open in Windows Firewall on the **private** network profile.

---

## Battery & Performance Tips

**Android:**
- Settings → Battery → PlayLink → set to **Unrestricted** (prevents OS from throttling the networking thread)
- Keep screen brightness low during play
- The app holds a wake lock — it won't sleep mid-game

**PC:**
- Run PlayLink Host as a normal user (no elevation needed after firewall rules are set)
- Logs rotate daily and are kept for 7 days: `logs/wifigamepad-YYYYMMDD.log`
