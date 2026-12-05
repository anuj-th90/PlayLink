# Implementation Phases

## Phase 1 – PC Host (WPF)

## Goal

Create the Windows desktop host application, expose the network endpoints, advertise the PC on the local network, and provide a basic dashboard for pairing and connection status.

## Key projects and files

- `WifiGamepad.Core`: models, protocol DTOs, and `IVirtualGamepad`.
- `WifiGamepad.Networking`: `WebSocketServer` and `UdpBeaconService`.
- `WifiGamepad.Gamepad`: `ViGEmGamepadAdapter` and `MockGamepadAdapter`.
- `WifiGamepad.Host`: `App.xaml`, `MainWindow`, view models, and views.

## Scope

- Create the WPF application using MVVM.
- Embed ASP.NET Core Kestrel in the WPF process.
- Expose the WebSocket endpoint at `/ws` on port `55556`.
- Broadcast discovery beacons over UDP port `55557` every two seconds.
- Generate and display a four-digit pairing PIN.
- Generate a QR code containing the `wfgp://` connection URI.
- Display host name, local IP address, server status, and connected-device status.
- Implement clean startup and shutdown of hosted services.

## Acceptance criteria

- [ ] WPF application launches successfully.
- [ ] WebSocket server listens on the configured port.
- [ ] UDP beacon is broadcast at the configured interval.
- [ ] Pairing PIN is visible in the UI.
- [ ] QR code contains the expected host, port, and PIN.
- [ ] Server and beacon services stop cleanly when the app exits.
- [ ] Basic logs or status messages help diagnose startup/network errors.

## Notes

Keep UI code separate from networking and gamepad logic. Use the mock gamepad adapter until the virtual driver integration phase.

---

## Phase 2 – Android Connectivity

## Goal

Create the Android app foundation and connect it to a discovered or manually selected PC host.

## Scope

- Create the Android application and Compose navigation structure.
- Implement UDP beacon listening on port `55557`.
- Parse and display discovered PC hosts.
- Add manual host entry as a fallback.
- Implement QR scanning for the `wfgp://` URI.
- Implement a WebSocket client for `ws://<pc-ip>:55556/ws`.
- Send the pairing request containing the PIN and device name.
- Parse pairing success and failure responses.
- Display connection state and useful error messages.
- Persist suitable connection preferences with DataStore.

## Suggested package areas

- `data`: DataStore preferences and repositories.
- `domain`: host and connection models, use cases.
- `network`: UDP discovery and WebSocket client.
- `ui/connection`: discovery list, QR scan, and pairing screens.
- `settings`: connection preferences.

## Acceptance criteria

- [ ] App can receive and parse PC discovery beacons.
- [ ] Discovered hosts are shown without duplicates.
- [ ] User can connect using a discovered host.
- [ ] User can connect using manually entered host details.
- [ ] QR scan extracts host, port, and PIN.
- [ ] WebSocket connection succeeds against the PC host.
- [ ] Pairing success and failure are shown clearly.
- [ ] Connection can be closed cleanly.

---

## Phase 3 – Android Controller UI

## Goal

Build a responsive Xbox-style controller interface and transmit controller state to the paired PC.

## Scope

- Create a landscape-friendly controller layout.
- Add A, B, X, and Y face buttons.
- Add LB, RB, LT, and RT controls.
- Add Start and Select buttons.
- Add a D-pad.
- Add left and right analog sticks.
- Convert touch and drag gestures into normalized controller values.
- Send input messages when state changes.
- Send a keepalive input state at least every 100 ms.
- Sample and transmit input at a rate up to 60 Hz where practical.
- Reset local control state when the user disconnects.

## Input mapping

- Stick axes: `-1.0` to `1.0`.
- Trigger values: `0.0` to `1.0`.
- Buttons and D-pad directions: Boolean values.
- Sequence number: monotonically increasing per connection.

## Acceptance criteria

- [ ] All controller controls respond to touch.
- [ ] Stick values return to neutral when released.
- [ ] Trigger values map smoothly to the expected range.
- [ ] Input messages match `protocol/messages.md`.
- [ ] Input is sent on state changes and periodic keepalive.
- [ ] UI remains responsive while connected.
- [ ] Disconnecting resets local state and stops transmission.

---

## Phase 4 – PC Input Processing and Virtual Gamepad

## Goal

Validate controller input on the PC and map it to a virtual Xbox 360 gamepad.

## Scope

- Parse incoming WebSocket messages into protocol DTOs.
- Validate message type, required fields, sequence, and value ranges.
- Track the latest controller state.
- Map buttons, D-pad, triggers, and stick axes to the virtual controller.
- Implement `IVirtualGamepad`.
- Implement the ViGEm-backed adapter.
- Keep `MockGamepadAdapter` available for development and automated tests.
- Display received input or controller state in a PC testing view.
- Reset virtual controller state on disconnect, timeout, or host shutdown.

## Acceptance criteria

- [ ] Valid input messages update the controller state.
- [ ] Stale sequence numbers are discarded.
- [ ] Invalid or out-of-range values are rejected or safely normalized.
- [ ] Correct controls are mapped to the virtual Xbox controller.
- [ ] Mock adapter works without the driver.
- [ ] ViGEm adapter works when the required driver is installed.
- [ ] Disconnect and timeout immediately neutralize all controls.

---

## Phase 5 – Integration Testing and Reliability

## Goal

Verify the complete Android-to-PC controller flow and improve reliability under normal Wi-Fi conditions.

## Scope

- Test discovery across supported Windows and Android devices.
- Test pairing success, incorrect PIN, and repeated pairing attempts.
- Test sustained controller input and simultaneous button/stick actions.
- Measure input latency and update frequency.
- Test Wi-Fi loss, PC shutdown, Android app backgrounding, and reconnect.
- Verify five-second input timeout behavior.
- Verify all controls reset on every disconnect path.
- Verify WebSocket, UDP, and virtual gamepad resources are disposed correctly.
- Add useful logging and troubleshooting guidance.
- Test firewall and network-profile scenarios.

## Acceptance criteria

- [ ] Android reliably discovers the PC on the same LAN.
- [ ] Pairing works and invalid PINs are rejected.
- [ ] Controller input remains stable during sustained use.
- [ ] Disconnects do not leave buttons or axes stuck.
- [ ] Reconnection works without restarting the PC app.
- [ ] Latency and input update rate are measured and documented.
- [ ] App shutdown releases network and gamepad resources.
- [ ] Troubleshooting documentation covers common setup failures.

---
