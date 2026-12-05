# Implementation Plan

## 1. Project structure

```text
wifi-gamepad/
├── pc-host/
│   ├── WifiGamepad.Host/          # WPF app, MVVM, entry point
│   ├── WifiGamepad.Core/          # Domain models, protocol, interfaces
│   ├── WifiGamepad.Networking/    # WebSocket server, UDP beacon
│   ├── WifiGamepad.Gamepad/       # IVirtualGamepad, ViGEm adapter, Mock
│   └── WifiGamepad.Tests/         # xUnit tests
├── android-controller/
│   └── app/src/main/
│       ├── data/                  # DataStore preferences, repositories
│       ├── domain/                # Models, use cases
│       ├── network/               # WebSocket client, UDP discovery
│       ├── ui/
│       │   ├── connection/        # Discovery + QR scan
│       │   └── controller/        # Gamepad layout
│       └── settings/              # Settings screen
├── protocol/
│   ├── messages.md
│   └── examples/
├── phases/
└── docs/
```

## 2. PC solution responsibilities

- `WifiGamepad.Core`: shared domain models, protocol DTOs, validation abstractions, and `IVirtualGamepad`.
- `WifiGamepad.Networking`: Kestrel WebSocket server, UDP beacon service, and connection lifecycle.
- `WifiGamepad.Gamepad`: ViGEm adapter and mock adapter.
- `WifiGamepad.Host`: WPF views, view models, dependency composition, and application lifecycle.
- `WifiGamepad.Tests`: unit tests for protocol parsing, validation, state mapping, and services.

## 3. Android responsibilities

- `data`: DataStore preferences and repository implementations.
- `domain`: controller state, host model, and use cases.
- `network`: UDP discovery and WebSocket client.
- `ui/connection`: discovered host list, manual connection, QR scanning, and pairing state.
- `ui/controller`: responsive Xbox-style controls and input sampling.
- `settings`: connection and controller preferences.

## 4. Implementation order

| Phase | Scope | Initial status |
|---:|---|---|
| 1 | PC WPF host, WebSocket server, UDP beacon, QR code, dashboard | In progress |
| 2 | Android project, discovery, QR scan, WebSocket connection | Pending |
| 3 | Android controller UI and input transmission | Pending |
| 4 | PC input processing, controller state, ViGEm integration | Pending |
| 5 | Integration testing, latency, reconnection, cleanup | Pending |

See the individual documents in `phases/` for phase-level scope and acceptance criteria.
