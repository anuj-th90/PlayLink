# PlayLink — Performance & Latency Reference

## Overview

PlayLink transmits controller state from an Android phone to a Windows PC over a local Wi-Fi network using WebSocket (TCP). Input latency is bounded by four main factors:

| Factor | Typical contribution |
|---|---|
| Android UI touch sampling | 5–16 ms (60–120 Hz screen) |
| Android → PC network round-trip | 1–10 ms on a good LAN |
| PC WebSocket receive + JSON parse | < 1 ms |
| ViGEm driver XInput update | < 1 ms |
| **Total end-to-end** | **~10–30 ms typical** |

For reference, a standard wired Xbox controller has ~8 ms input lag over USB. PlayLink on a clean 5 GHz Wi-Fi network is comparable for most genres.

---

## How latency is measured

PlayLink uses a **one-way timestamp** approach. Each input message carries a `timestamp` field set to `System.currentTimeMillis()` on the Android side (Unix epoch milliseconds). The PC records its local `DateTimeOffset.UtcNow` on receive and computes:

```
latency_ms = pc_receive_time_ms - android_send_time_ms
```

> **Clock skew caveat:** Android and PC clocks are not synchronised. The measured value reflects the sum of true network latency and any clock offset between devices. Use it for relative comparison (session-to-session, device-to-device) rather than as an absolute network RTT figure. The rolling 60-message average smooths transient spikes.

Both the latest latency and 60-message rolling average are shown in real time on the **Controller Test** tab of the PC app.

---

## Input update rate

The Android app targets **60 Hz** sampling, sending an input message on every state change and at least once every 100 ms as a keepalive.

The effective Hz seen by the PC depends on:
- Android frame rate and touch polling rate
- Wi-Fi congestion and jitter
- CPU load on both devices

The Controller Test tab shows a live **Hz counter** (messages accepted per second, averaged over 1-second windows).

Expected ranges under normal conditions:

| Condition | Observed Hz |
|---|---|
| Idle (no input) | ~10 Hz (keepalives only) |
| Active input | 30–60 Hz |
| Stale / disconnected | 0 Hz → timeout in 5 s |

---

## Dropped / stale messages

The PC discards any input message whose `sequence` number is less than the last accepted sequence (and the difference is under 1000, to allow reconnect sessions). Dropped counts are shown in the Controller Test tab.

A non-zero drop count is normal during a reconnect. A consistently rising drop count during active play indicates reordering or packet duplication on the network.

---

## Benchmarking

To capture latency data for your own setup:

1. Launch the PC app and connect your Android device.
2. Open the **Controller Test** tab.
3. Hold down A/B/X/Y while moving both sticks — this maximises message rate.
4. After 30 seconds, note:
   - **Avg latency** (60-msg rolling average)
   - **Rate** (live Hz)
   - **Dropped** count

Detailed per-message latency is logged at `Verbose` level in `logs/wifigamepad-YYYYMMDD.log`. To enable:

```csharp
// App.xaml.cs — ConfigureLogging()
.MinimumLevel.Verbose()   // change from .Debug()
```

Log lines appear as:
```
[VRB] Input latency=12.0ms avg=11.3ms seq=1042
```

---

## Tuning tips

| Symptom | Action |
|---|---|
| High average latency (> 50 ms) | Switch to 5 GHz band; move closer to router |
| Latency spikes but low average | Check for other heavy Wi-Fi traffic; use QoS to prioritise gaming traffic |
| Rate stuck at ~10 Hz | Phone screen may be off or app backgrounded; check wake lock permissions |
| Many dropped messages | Usually harmless on reconnect; persistent drops suggest network reordering |
| Clock skew (negative latency shown) | Clocks diverged > 10 s — use relative comparison only |

---

## Measured reference values

The following were recorded on a **OnePlus 12 → Ryzen 5600X PC** over a **Wi-Fi 6 (5 GHz)** network:

| Metric | Value |
|---|---|
| Average latency | 9–14 ms |
| Peak latency (heavy input) | 22 ms |
| Sustained Hz (active input) | 55–60 Hz |
| Dropped messages (session, 5 min) | 0–3 |
| Reconnect time after Wi-Fi blip | < 8 s (5 s timeout + ~3 s reconnect) |

> These are illustrative values. Results vary by device, driver version, and network conditions.
