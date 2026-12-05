# Communication Protocol

## 1. Transport

- WebSocket endpoint: `ws://<pc-ip>:55556/ws`
- Discovery: UDP broadcast on port `55557`
- Message encoding: UTF-8 JSON
- Controller input target rate: up to 60 Hz

## 2. UDP discovery beacon

The PC broadcasts a beacon every two seconds.

```json
{
  "type": "beacon",
  "name": "PC-NAME",
  "ip": "192.168.x.x",
  "port": 55556,
  "version": "1"
}
```

## 3. Android → PC messages

### Pairing request

```json
{
  "type": "pair",
  "pin": "1234",
  "deviceName": "Pixel 8"
}
```

### Controller input

```json
{
  "type": "input",
  "sequence": 123,
  "timestamp": 1700000000000,
  "buttons": {
    "a": false,
    "b": true,
    "x": false,
    "y": false,
    "lb": false,
    "rb": false,
    "start": false,
    "select": false
  },
  "triggers": {
    "lt": 0.0,
    "rt": 0.8
  },
  "sticks": {
    "leftX": 0.5,
    "leftY": -0.4,
    "rightX": 0.0,
    "rightY": 0.0
  },
  "dpad": {
    "up": false,
    "down": false,
    "left": false,
    "right": false
  }
}
```

### Heartbeat

```json
{
  "type": "ping",
  "timestamp": 1700000000000
}
```

## 4. PC → Android messages

### Pairing result

```json
{
  "type": "pair_result",
  "success": true,
  "message": "Connected"
}
```

### Heartbeat reply

```json
{
  "type": "pong",
  "timestamp": 1700000000000
}
```

### Server closing

```json
{
  "type": "disconnect",
  "reason": "server_shutdown"
}
```

## 5. Protocol rules

- Send input when controller state changes, or send a keepalive state at least every 100 ms.
- The controller UI may sample input at up to 60 Hz.
- Discard input with a sequence number older than the latest accepted sequence number.
- If no valid input is received for five seconds, consider the connection stale and disconnect it.
- On disconnect, immediately reset all virtual gamepad buttons, triggers, and axes to neutral values.
- Validate message type, required fields, numeric ranges, and message size before applying input.

## 6. Suggested value ranges

| Field | Expected range |
|---|---|
| Stick axes | `-1.0` to `1.0` |
| Triggers | `0.0` to `1.0` |
| Buttons and D-pad | `true` or `false` |
| Sequence | Monotonically increasing integer per connection |

Timestamps are Unix epoch milliseconds in the examples. Sequence validation should be the primary ordering mechanism; do not rely solely on device clocks.
