# DSD — Dungeon Stats Display

A Fabric client mod for **Hypixel Skyblock dungeons** (Minecraft **26.2**), written in Kotlin.
It shows a party member's dungeon stats the moment they join your dungeon group, gives you a proper
**leap menu** that can announce who you jumped to, monitors server TPS and real play-state ping
with party lag alerts, refills consumables when a trigger message appears, and lets you keep a
personal block list.

This is the native rewrite of the Minescript project
[**dungeon-stats-display**](https://github.com/NotKeKe/dungeon-stats-display): same behaviour, but it
reads live game state instead of tailing `logs/latest.log`, and everything is configured in an in-game
UI instead of chat commands.

## Download

Published builds are attached to [GitHub Releases](https://github.com/NotKeKe/dsd/releases/latest).
Download the latest `dsd-<version>.jar` and put it in your Minecraft `mods` folder alongside the
dependencies listed below.

## Features

* **Party finder stats** — when someone joins the dungeon group, DSD prints their catacombs level,
  secrets (and average), class levels, floor PBs (hover), magical power, armour with lore (hover),
  and which of the usual "dungeon kit" items they own or are missing (hover).
* **Search** — look up any player from the settings screen, same output.
* **Leap menu** — replaces the vanilla Spirit Leap / Teleport to Player screen with four class-sorted
  cards and the real slot click. Clicking a player also sends your own configurable message
  (`{name}` is replaced), so your team knows where you went. Turn it off on the **Leap** page
  (`Enable leap menu`) to keep DSD's other features but leave the leap screen to the vanilla game or
  another mod such as Odin.
* **AutoFill** — watch chat for a trigger sentence and top your Skyblock item back up with `/gfs`.
* **QOL · TPS lag detector** — estimates server TPS from vanilla time-sync packets and measures
  real play-state ping from ping/pong round-trip time. When TPS stays below the threshold
  (default **18.0**) for longer than the low duration (default **1.0 s**), DSD tells your party:

  ```text
  DSD> Lag detected (TPS: 17.9, Ping: 42)
  ```

  It repeats at most once per resend interval (default **5 s**) while TPS remains low, and
  recovery rearms it. Alerts only run on Hypixel while you are in a tracked party. Tune the
  master switch, TPS threshold, fractional low duration (**0.1–10.0 s**, step 0.1) and resend
  interval inside the collapsible **TPS lag detector** group on the **QOL** page; groups start
  folded. Ping shows `?` until a valid pong arrives. Use `/dsd tps` and `/dsd ping` any time in a
  live world to print the current TPS or ping.
* **Block list** — three kick modes: off (no lookup), manual (a chat notice with a hoverable reason
  and a clickable **HERE** link that kicks the player), or auto kick; with a reason. **Send kick
  line** and **Inform reason** apply to both manual and auto kick; in manual mode the line is sent
  only after **HERE** is clicked.
* **Settings UI** — one command: `/dsd` (or Right Shift). Seven categories, live validation, and your
  API key is only ever displayed as `abcde********`.

![The stats block DSD prints for a party member](docs/screenshots/stats-sample.png)
![The four leap cards, one per screen quadrant](docs/screenshots/leap-cards.png)

**Bring your own key.** DSD asks Hypixel's API directly with *your* Hypixel API key; no third-party
proxy is involved. The key is stored in `config/dsd/config.json` on your machine and is never printed
in chat or written to a log.

## Requirements

| Component | Version |
|---|---|
| Minecraft | 26.2 (Java 25 runtime) |
| Fabric Loader | 0.20.1 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | 0.161.0+26.2 or newer |
| [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) | 1.14.2+kotlin.2.4.21 or newer |
| [Yet Another Config Lib](https://modrinth.com/mod/yacl) | 3.9.7+26.2-fabric (optional — needed for the UI only) |
| [ModMenu](https://modrinth.com/mod/modmenu) | 20.0.3 (optional — adds the "Configure" button) |

Without YACL the mod still loads and every non-UI feature keeps working; `/dsd` will tell you to
install it.

## Usage

1. Install the jar from [GitHub Releases](https://github.com/NotKeKe/dsd/releases/latest) into
   `.minecraft/mods` with Fabric API + Fabric Language Kotlin (plus YACL, and optionally ModMenu,
   for the settings UI).
2. Launch the game, join `mc.hypixel.net`, then run `/dsd`.
3. Paste your Hypixel API key into **API → Change key → Save** (you can create one with
   `/api new` on Hypixel), then press **Test key**.
4. Play. Party finder joins print stats automatically; open the Spirit Leap menu in a dungeon to see
   the leap cards.

### Commands

| Command | Output / behaviour |
|---|---|
| `/dsd` | Opens the settings UI. |
| `/dsd search <player>` | Prints that player's stats block without opening the UI. |
| `/dsd tps` | Prints `DSD> TPS: 12.6` (one decimal place); `DSD> TPS: ?` before a sync interval has completed. |
| `/dsd ping` | Prints `DSD> Ping: 123ms`; `DSD> Ping: ?` before a valid pong has arrived. |

`/dsd tps` and `/dsd ping` use always-on TPS/ping measurement and work in any live world, even
outside a party, off Hypixel, or with the lag detector switched off. Automatic lag alerts are
still restricted to Hypixel while you are in a party. The open-UI key (default Right Shift) is a
click-to-bind control on the General page: click it, press the key you want, done.

Your API key's prefix is shown for recognition only (`abcde********`); the full key is never
displayed again.

### Settings categories

| Category | What you can change |
|---|---|
| General | Open-UI keybind, version |
| API | Key (masked input, test, clear), cache TTL |
| Stats Display | Auto-display toggle, hover toggles, sample-stats preview, player search |
| Block List | Kick mode (Off / Manual kick / Auto kick), kick-line options, list editor (add/remove/reason) |
| Leap | Enable/disable the leap menu, message template, channel, sorting, keybind mode, scale, card background, preview |
| AutoFill | Rule editor, match mode, command delay |
| QOL | Collapsible TPS lag detector group: enable toggle, TPS threshold, fractional low duration, resend interval |

![Settings — General](docs/screenshots/settings-general.png)
![Settings — API](docs/screenshots/settings-api.png)
![Settings — Leap](docs/screenshots/settings-leap.png)
![The keybind mode picker](docs/screenshots/settings-keybind-mode.png)
![The card-sorting picker](docs/screenshots/settings-sorting.png)

The API key is shown as `abcde********` (first five characters, then `*`) — the full key is never
displayed again after saving, and it is never logged.

## Build from source

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-25'  # Java 25 is required
.\gradlew.bat build          # runs the unit tests and produces build/libs/dsd-<version>.jar
.\gradlew.bat test           # unit tests only
.\gradlew.bat runClient      # dev client
```

The project targets Minecraft 26.2 and intentionally has no `mappings(...)` dependency: Minecraft 26.1+
ships unobfuscated. See `AGENTS.md` for the architecture and the version-bump checklist.

## Credits

* Feature set, output format and data tables ported from **dungeon-stats-display** by NotKeKe
  (Apache-2.0).
* Architecture and the leap-menu logic adapted from **Odin** by odtheking (BSD-3-Clause) — see
  `NOTICE` and `THIRD-PARTY-LICENSES/`.

## Disclaimer

Not affiliated with Hypixel Inc. or Mojang Studios. Reading other players' public Hypixel API data
and automating party actions is your responsibility — use it at your own risk and follow the Hypixel
rules.
