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
