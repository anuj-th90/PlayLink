# System Architecture

## 1. Overview

Wi-Fi Gamepad lets an Android phone act as a wireless game controller for a Windows PC. The Android app provides an Xbox-style controller interface. The PC host receives input over the local network and forwards it to a virtual gamepad adapter so supported games can recognize it as a physical controller.

## 2. High-level components

### Android controller
- Displays the controller interface.
- Discovers PC hosts on the local Wi-Fi network using UDP beacons.
- Supports QR-based or manual PIN pairing.
- Sends controller state to the PC over WebSocket.
- Displays connection and pairing status.

### Windows PC host
- Runs as a WPF desktop application.
- Hosts an ASP.NET Core Kestrel WebSocket endpoint.
- Broadcasts UDP discovery beacons.
- Displays a pairing PIN and connection status.
- Validates incoming controller messages.
- Passes controller state to the virtual gamepad implementation.

### Virtual gamepad layer
- Defines a common `IVirtualGamepad` interface.
- Uses a ViGEm-backed adapter when the required driver is installed.
- Provides a mock adapter for development and testing without the driver.

## 3. Network communication

| Purpose | Transport | Port |
|---|---|---:|
| Controller connection | WebSocket | 55556 |
| Host discovery | UDP broadcast | 55557 |

The PC broadcasts a JSON beacon every two seconds. The Android app listens for beacons and presents discovered hosts to the user.

The Android app connects to the PC's WebSocket endpoint at `/ws`.

## 4. Data flow

1. The PC host starts and creates a pairing PIN.
2. The PC host broadcasts its name, IP address, WebSocket port, and protocol version.
3. The Android app receives the beacon and displays the PC.
4. The user selects the PC or scans its QR code.
5. The Android app opens a WebSocket connection and sends a pairing request containing the PIN.
6. The PC validates the PIN and returns a pairing result.
7. The Android app sends controller input messages.
8. The PC validates message sequence and freshness, updates controller state, and forwards it to the virtual gamepad adapter.
9. If the connection becomes stale or closes, the PC resets all virtual gamepad controls.

## 5. Reliability and safety behavior

- Discard stale or out-of-order input sequence numbers.
- Treat five seconds without input as a stale connection and disconnect it.
- Reset all axes, triggers, and buttons immediately when a controller disconnects.
- Send periodic keepalive input updates even when the controller state has not changed.
- Release network and gamepad resources when the host shuts down.
