# Troubleshooting

## PC does not appear in Android discovery

- Confirm both devices are connected to the same local network.
- Check that Windows Firewall allows UDP traffic on port `55557` for private networks.
- Confirm the PC beacon service is running.
- Some guest Wi-Fi networks enable client isolation and block device-to-device traffic.
- Try manual host entry using the PC's current local IP address.

## WebSocket connection fails

- Confirm the PC host is running and listening on TCP port `55556`.
- Confirm the Android device can reach the PC over the LAN.
- Check Windows Firewall rules for the host application.
- Confirm the WebSocket path is `/ws`.
- Verify the IP address has not changed.

## Pairing is rejected

- Confirm the PIN matches the one currently displayed by the PC host.
- Check whether the PC generated a new PIN after restarting.
- Verify the Android app is connecting to the intended PC.

## Games do not detect a controller

- Confirm the ViGEmBus driver is installed and functioning.
- Confirm the application is using `ViGEmGamepadAdapter`, not the mock adapter.
- Verify the virtual controller is created successfully.
- Check that input messages are being received and mapped.
- Test with a controller inspection utility before troubleshooting an individual game.

## Buttons or sticks remain pressed

- Verify disconnect and timeout handlers reset all controls.
- Confirm the five-second stale-input timeout is active.
- Ensure neutral state is sent to the virtual gamepad when the WebSocket closes or errors.
- Check that application shutdown disposes the adapter.

## High latency or unstable input

- Keep both devices on the same stable Wi-Fi network.
- Avoid congested or weak Wi-Fi connections.
- Check that input messages are not queued faster than they can be processed.
- Measure receive-to-gamepad-update time and log dropped or stale sequence numbers.

---

## Connection times out immediately after pairing

The five-second stale-input timeout starts as soon as a device is paired. If the controller screen does not open quickly or touch input is not reaching the network:

- Confirm the app is in the foreground and the screen is on.
- Check that Android battery optimisation is not suspending the networking thread (Settings → Battery → PlayLink → Unrestricted).
- Verify the WebSocket connection did not close silently after pairing (check PC logs).
- Reconnect and open the controller screen before the five-second window expires.

## App disconnects when Android screen turns off

The Android app holds a wake lock during active connection. If the screen turns off and the connection drops:

- Check that the system did not revoke the wake lock (some custom ROMs restrict this).
- Set the display timeout to a longer value while playing.
- Enable the "Keep screen on while connected" toggle in PlayLink's Settings screen.

## PC app shows "Mock adapter" warning

The ViGEmBus driver is not installed or failed to initialise:

1. Download `ViGEmBus_Setup_*.exe` from https://github.com/nefarius/ViGEmBus/releases
2. Run the installer **as Administrator**.
3. Reboot.
4. Restart the PC app — the warning should be gone.
5. Verify: Device Manager → System devices → **Nefarius Virtual Gamebus Enumerator**.

If the driver is installed but the warning persists, check for a Windows update that may have blocked the kernel driver signature. Roll back to the previous driver version and report the issue to the ViGEmBus project.

## Controller input works in the test view but not in games

- Some games (older DirectInput titles) do not detect XInput controllers automatically. Use x360ce to wrap DirectInput for those titles.
- Confirm the game is not using raw HID or its own device list — restart the game after PlayLink connects.
- Ensure only one virtual controller is active: check `joy.cpl` and disconnect any other virtual or real controllers.

## Reconnect fails after Wi-Fi drop

After the PC's five-second timeout disconnects the stale session, the server immediately accepts new connections — no restart is needed:

1. On Android, the app will show "Connection lost".
2. Tap **Reconnect** (or return to the discovery screen and select the PC again).
3. Enter the new PIN shown on the PC (a fresh PIN is generated after each session ends).

If reconnect consistently fails: confirm the PC's IP address has not changed (DHCP lease renewed), and verify the firewall rules are still present (`netsh advfirewall firewall show rule name="PlayLink WebSocket"`).

## Firewall rules lost after Windows update

Firewall rules can be reset by Windows updates that change the network profile from Private to Public. Re-add them:

```powershell
netsh advfirewall firewall add rule `
  name="PlayLink WebSocket" `
  dir=in action=allow protocol=TCP localport=55556 profile=private

netsh advfirewall firewall add rule `
  name="PlayLink Discovery" `
  dir=in action=allow protocol=UDP localport=55557 profile=private
```

Adding `profile=private` explicitly prevents the rules from applying on public networks, which is the safer default.
