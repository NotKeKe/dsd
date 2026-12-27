# Port spec — QOL

The **QOL** settings page collects optional quality-of-life features that are not part of DSD's
original stats / leap / autofill / block-list scope. Its first feature is the **TPS lag detector**.

## Lag detector

### Settings (schema defaults)

```jsonc
{
  "qol": {
    "lagDetector": {
      "enabled": true,
      "thresholdTps": 18.0,
      "durationSeconds": 1.0,
      "resendSeconds": 5
    }
  }
}
```

* `enabled` (default on): master switch for the lag detector only; every other DSD feature is
  unaffected.
* `thresholdTps` (default `18.0`, slider `1.0..20.0`, step `0.5`): TPS below this value is "low".
* `durationSeconds` (default `1.0`, slider `0.1..10.0`, step `0.1`, decimals allowed): low TPS must
  last **strictly longer** than this before the first party-chat alert is sent. For example `0.5`
  means over half a second and `1.5` means over one and a half seconds.
* `resendSeconds` (default `5`, slider `1..60`): while TPS stays low, the alert is repeated at most
  once per this interval. Recovery starts a fresh episode, including a fresh first alert.

All QOL options are on the **QOL** tab; invalid config values are clamped by the settings model, and
the runtime detector falls back to safe defaults for hand-edited garbage.

Each QOL feature is one collapsible **YACL group** on that tab (`SettingsModel` `GroupSpec` →
`OptionGroup`). Groups start folded so the tab stays compact as more QOL features are added; the
arrow/header expands a group to reveal its options. The lag detector group is titled
`TPS lag detector` (`dsd.group.qol.lag_detector`) with its own tooltip.

### TPS measurement

Minecraft servers broadcast `ClientboundSetTimePacket` every 20 server ticks (nominal one second).
Odin's `ServerUtils` derives TPS from the interval between these packets:

```
tps = 20 ticks * 1000 ms / milliseconds since the previous time packet
```

The first packet after joining a world / enabling the detector is only a baseline; it never sends.
`McLagDetector` hooks the packet handler (the second approved client mixin, glue only:
`mc/mixin/LagDetectorTimePacketMixin` → `McLagDetector.onServerTimePacket` / `onPongResponse`) and
polls the client tick for the frozen-server case and ping requests. The time-packet injection is at
`TAIL`, after `PacketUtils.ensureRunningOnSameThread` has moved off-thread packet handling onto the
client thread; the pong hook forwards to the client thread via `Minecraft.execute`, so detector and
ping state are only touched on the client thread.

### Low-TPS state machine (`TpsLagDetector`, pure)

`lowGapMs = 20 * 1000 / thresholdTps` (for 18 TPS this is about 1111.1 ms).

* A completed sync interval is low when its measured TPS `< thresholdTps` (equivalently its gap
  `> lowGapMs`). Low time starts when that interval first crossed `lowGapMs`.
* Between sync packets, the open interval is also low once the elapsed gap exceeds `lowGapMs`
  (the server is already overdue for its next sync). This detects a fully frozen server even while
  no time packet is arriving.
* Low time resets as soon as a completed sync interval measures `>= thresholdTps` (recovery).
* When continuous low time is strictly greater than `durationSeconds * 1000` (milliseconds rounded
  from the float), return an alert.
  Repeated alerts are allowed only after `resendSeconds * 1000` has elapsed; a healthy interval
  clears that cooldown.
* `reset()` forgets the baseline, low timer and cooldown (world unload, leaving the party/Hypixel,
  switching server, disabling the feature).

### Sending

* The outgoing party message is:

  ```
  DSD> Lag detected (TPS: <tps>, Ping: <ping>)
  ```

  For example: `DSD> Lag detected (TPS: 17.9, Ping: 42)`.
  * `<tps>` is the detector's current TPS estimate at the moment of the alert, floored to one
    decimal and clamped to `0.0..20.0`; flooring keeps `17.985` (low against 18.0) from displaying
    as a healthy-looking `18.0`.
  * `<ping>` is the latest valid play-state round-trip time in milliseconds. `PingTracker` sends a
    `ServerboundPingRequestPacket` once per second (with a monotonic timestamp as its request id)
    while a live world/player exists; `ClientboundPongResponsePacket` echoes that id and the RTT is
    the difference to receipt. Only pongs for a live, non-expired request with RTT in
    `0..10000 ms` update the value; tab-list latency is deliberately not used because Hypixel can
    report `1` for the local player. A missing, negative or failing ping lookup is shown as `?` in
    the `Ping` field.
  * The message is sent to party chat via `/pc` (`McChat.sendCommand("pc <message>")`).
* `QolFeature` (pure wiring) reads the live config, feeds the pure detector from the timestamped
  client hooks, formats the alert through the pure `LagAlertFormatter` using the installed
  `LagPingSource`, and forwards the exact message to an installed output sink. Every handler catches
  its own failures, so no exception escapes to the game or chat bus.
* The Minecraft adapter (`McLagDetector`) only calls the feature while:
  * the player is connected to Hypixel (`mc.hypixel.net`, `hypixel.net` or a `*.hypixel.net` host;
    optional port/case ignored),
  * the client level exists and a player is present, and
  * `LeapFeature.party.isInParty` says the live party tracker has a party.
  Any false gate resets the detector so stale time-packet gaps can never cause an alert later.
  Non-Hypixel servers and singleplayer stay completely silent.

## Manual status commands

`DsdMod` registers two extra client subcommands:

```
/dsd tps   ->  DSD> TPS: 12.6
/dsd ping  ->  DSD> Ping: 123ms
```

* Both work in any live world, independent of Hypixel, party membership or the lag-detector toggle.
  `McLagDetector` keeps the measurement trackers always-on while a world and player exist, and only
  the automatic alert path uses the Hypixel + party gate.
* `/dsd tps` reads `TpsMeter.currentTps`: the latest completed time-sync interval (ticks clamped to
  `0.0..20.0`), lowered when the next sync is overdue so a frozen server decays. The line uses the
  same one-decimal floor as alerts (`12.69 -> 12.6`) and prints `DSD> TPS: ?` before one interval
  has completed. The first packet is only a baseline.
* `/dsd ping` reads `PingTracker.currentPingMs`, the latest valid play-state RTT (see above). It
  prints `DSD> Ping: 123ms` (no space before `ms`) or `DSD> Ping: ?` before a valid pong.
* The body comes from the pure `QolStatusFormatter`; `DsdMod` sends it through
  `DsdLine.text(body, TextColor.WHITE)` (aqua `DSD> ` prefix, white body). `/dsd search <player>`
  and `/dsd` (open UI) are unchanged, and no other subcommands exist.

### Public API (pure)

```kotlin
class TpsLagDetector(thresholdTps: Double = 18.0, sustainedMs: Long = 1000, resendIntervalMs: Long = 5000) {
    fun onServerTimePacket(nowMs: Long): Boolean   // true -> send one alert now
    fun onTick(nowMs: Long): Boolean               // frozen-server poll
    fun reset()
    val lastTps: Double?                           // latest estimate, used for the alert suffix
}

object HypixelAddress { fun isHypixel(serverAddress: String?): Boolean }

class TpsMeter {
    val currentTps: Double?
    fun onServerTimePacket(nowMs: Long)
    fun onTick(nowMs: Long)
    fun reset()
}

class PingTracker(intervalMs: Long = 1000, timeoutMs: Long = 5000, maxRttMs: Int = 10000) {
    fun nextRequest(nowMs: Long): Long?           // timestamp id to send, throttled by interval
    fun onPong(requestId: Long, receivedAtMs: Long): Boolean
    val currentPingMs: Int?
    fun reset()
}

object LagAlertFormatter {
    fun format(tps: Double, pingMs: Int?): String   // "DSD> Lag detected (TPS: ..., Ping: ...)"
    fun formatTps(tps: Double): String
}

object QolStatusFormatter {
    fun pingBody(pingMs: Int?): String              // "Ping: 123ms" or "Ping: ?"
    fun tpsBody(tps: Double?): String               // "TPS: 12.6" or "TPS: ?"
}

fun interface LagAlertOutput { fun sendPartyMessage(message: String) }
fun interface LagPingSource { fun currentPingMs(): Int? }

object QolFeature {
    const val LAG_MESSAGE: String = "DSD> Lag detected"
    fun init(config: ConfigStore)
    fun installOutput(output: LagAlertOutput)
    fun installPingSource(source: LagPingSource)
    fun onServerTimePacket(nowMs: Long)
    fun onTick(nowMs: Long)
    fun onWorldUnload()
}
```
