# Setup Guide

## 1. Prerequisites

### Windows PC
- Windows machine with Wi-Fi or Ethernet on the same local network as the Android device.
- .NET SDK compatible with the solution target.
- Visual Studio or another IDE with WPF/.NET support.
- Android device and Android development environment for the mobile app.
- ViGEmBus driver for real virtual gamepad emulation; the mock adapter can be used during development without it.

### Android
- Android device connected to the same local network as the PC.
- Android Studio and the required Android SDK for building the app.

## 2. Network requirements

| Service | Protocol | Port |
|---|---|---:|
| PC WebSocket host | TCP | 55556 |
| PC discovery beacon | UDP | 55557 |

Allow the application through Windows Firewall on trusted/private networks. Avoid exposing the host ports to public networks.

## 3. Build and run

The exact commands depend on the final solution and Gradle project configuration. Once those are created, document the verified build and run commands here.

## 4. Virtual gamepad driver

Install the supported ViGEmBus driver before selecting the ViGEm adapter. If the driver is unavailable, run with `MockGamepadAdapter` for development and network testing.

## 5. Pairing

1. Start the PC host.
2. Read the pairing PIN shown in the PC app, or scan its QR code from Android.
3. Open the Android app and select the discovered PC.
4. Enter the PIN if it was not supplied through QR scanning.
5. Confirm that both apps show a connected state.
