# Port spec — Leap menu

The menu and its behaviour come from Odin's `LeapMenu` (BSD-3-Clause, adapted — see `NOTICE`).
The **only** behavioural change: clicking a player also sends the user's configured message.

## 1. Teammates

Source: the player-info (tab) list. Each display name line is parsed by

```
^\[(\d+)] (?:\[[^\]]{1,8}] ?)*(\w+) .*?\((\w+)(?: (\w+))*\)$
```

Group 1 = dungeon level, group 2 = name, group 3 = class, group 4 = class level.
The rank prefix is tolerated in any bracket form (`[MVP+]`, `[VIP]`, …) — `\w` alone would reject the
`+` in real Hypixel ranks, so the character class is `[^\]]{1,8}`.

`isDead` when the class token is `DEAD`. The local player is excluded. `DungeonPlayer(name, clazz,
level, isDead)` where `clazz` is `ARCHER, BERSERK, HEALER, MAGE, TANK, EMPTY`.

## 2. Sorting (`leap.sorting`)

* `ODIN` (default): Odin's `odinSorting`, verbatim. Players are visited in ascending class
  **priority** — `BERSERK 0`, `TANK 1`, `ARCHER 2`, `HEALER 2`, `MAGE 2` (equal priorities keep the
  tab-list order) — and each one takes their class's default quadrant (ARCHER→0, BERSERK→1,
  HEALER→2, MAGE→3, TANK→3) while it is still free; everyone else goes to a second round. The second
  round then fills the remaining empty quadrants in index order (0, 1, 2, 3). Always returns exactly
  4 entries, padded with `EMPTY`.
* `DSD`: `ODIN`, except that BERSERK and MAGE swap their default quadrants when the local player is
  an ARCHER (BERSERK→0, MAGE→1), so a standard party reads BERSERK, MAGE, HEALER, TANK in slots
  0–3. With any other local class, or when the local class is unknown, the result is identical to
  `ODIN`. `LeapSorter.sort` takes the local class as `selfClass`; the menu passes the class from the
  local player's own player-info line.
* `CLASS`: by class ordinal, then name.
* `NAME`: alphabetical.
* `CUSTOM`: by the configured custom order (names, lowercase), unknown names last.
* `NONE`: as parsed.

**Every mode returns exactly 4 slots**, padded with `EMPTY` (`DungeonPlayer("Empty", EMPTY, 0, false)`).
For `ODIN`, the priority order is what decides a contested quadrant: TANK (1) outranks MAGE (2), so
**TANK keeps quadrant 3 and MAGE is the one that spills** into the first free quadrant (0 → 3) — and
the one dropped when all four quadrants are already taken. BERSERK is always placed first.

## 3. Menu takeover

* Active only while the open screen is an `AbstractContainerScreen` whose title is `Spirit Leap` or
  `Teleport to Player`, the leap feature is initialised, `leap.enabled` is on, and at least one card
  holds a player. With no teammates **or with the master switch off** the vanilla screen is shown
  unchanged: DSD does not draw, does not consume input and does not send leap messages.
  The switch exists so a player can use another mod's leap menu (e.g. Odin) while keeping every other
  DSD feature; it defaults to on.
* The custom menu **replaces** the vanilla screen: the screen render is cancelled, so the container,
  its title, item tooltips and the vanilla dim/blur background are never drawn — this matches Odin,
  whose `CustomGUIImpl` cancels `ScreenEvent.Render`. The background is the live world.
  It is implemented by exactly one client mixin (`mc/mixin/LeapMenuScreenMixin`, the §1 exception in
  `AGENTS.md`): it injects at the head of `Screen.extractRenderStateWithTooltipAndSubtitles`, asks
  `McLeapOverlay.drawReplacement(...)`, and cancels when it returns `true`. The decision itself is the
  pure `LeapMenuGate.takesOver(title, slots, enabled)` in `leap/LeapMenuGate.kt`.
* Four cards, one per quadrant (200×75 logical units, scaled by `leap.scale`):
  player head, name (or class name when `onlyClass`), class subtitle; `DEAD` in red.
* **The screen is the hit target, split 2×2** (Odin's `LeapQuadrant`): the two centre lines divide the
  screen into four half-open quadrants (`< centre` counts as left/top): a point exactly on the vertical
  centre line counts as right, exactly on the horizontal line as bottom, and the centre point itself
  belongs to the bottom-right. The mouse anywhere in a quadrant targets that quadrant's player —
  hovering far from the card still grows it.
* Hover grows the **whole card** (panel, head, title and subtitle) anchored at the card's inner corner
  (the corner nearest the screen centre), by ~5 units per side over ~200 ms: the pose is scaled about
  that corner (`LeapLayout.hoverTransform`), so the inner corner stays put and the card grows only
  outward — exactly Odin's `leapCard` behaviour.
* **Card background is one of three** (`leap.cardBackground`, default `NONE`), decided by the pure
  `panelRgb(background, clazz)` + `panelAlpha(background)` in `leap/CardBackground.kt`
  (`panelRgb` null = draw nothing):
  `NONE` = no panel behind the cards — head, class-coloured title and text (with shadow) only;
  `DARK` = a translucent dark grey panel (`0x383838` at alpha `0xBF`, Odin's 75%);
  `CLASS_COLOR` = the same panel in the player's class colour, **fully opaque** (`0xFF`) to match
  Odin's card style, and the title turns white so it stays readable. Turning the panel off must never
  turn the class colour off: the title stays class-coloured under `NONE` and `DARK`.
  Panel edges use coverage-approximated anti-aliasing, supersampled by the window GUI scale so one
  fill unit is one device pixel (capped at 8×; above that the edges are slightly softer, never
  jagged), so the rounded corners stay smooth without a custom shader (Odin uses one; we deliberately
  do not port it).
* There is no full-screen backdrop and no dim sheet: the cards sit directly on the world, exactly like
  Odin. `leap.previewBackdrop` styles the preview screen only (see `ui.md`).
* Drawing happens directly with `GuiGraphicsExtractor` (rects + text + `blit` of the player face) from
  the one call into `McLeapOverlay.drawReplacement`; no Odin UI framework is reused.
* Mouse: while the menu replaces the screen, every mouse button, drag and scroll is consumed
  (`ScreenMouseEvents.allowMouseClick`/`Release`/`Drag`/`Scroll` return `false`), so no click reaches
  the hidden container. A left click anywhere in a quadrant activates that quadrant's player; clicks
  in a quadrant without a player do nothing but are still consumed.
* Keys: `ScreenKeyboardEvents.allowKeyPress(screen)` — mode `CORNERS` maps keys 1-4 to quadrants,
  mode `CLASS` maps keys 1-5 to classes (ARCHER, BERSERK, HEALER, MAGE, TANK); the remaining digit
  keys 1-9 and the drop key are swallowed so the invisible container never gets a hotbar swap or drop;
  every other key (`Esc`, `E`, …) passes through so the screen can still be closed.
* Empty slot → do nothing (the click is still consumed). Dead player →
  `DSD> This player is dead, can't leap.`

## 4. Click behaviour

1. Find the container slot index in `menu.slots[11..15]` whose `hoverName` ends with the player name
   (case-insensitive, colour codes stripped). If none, do nothing (log at debug).
2. Perform the real leap: `interactionManager.handleContainerInput(menu.containerId, slotIndex, 0,
   ContainerInput.PICKUP, player)` — in 26.2 `clickSlot`/`SlotActionType.PICKUP` no longer exist;
   `MultiPlayerGameMode.handleContainerInput(..., ContainerInput.PICKUP, ...)` is the replacement.
3. If `leap.sendOnClick`, send the template message: replace `{name}` with the player name and send it
   to `leap.channel` (`PARTY` → `/pc <msg>`, `CHAT` → plain chat).
4. De-duplicate: ignore repeat activations for the same player within 500 ms.

## 5. Template

Default: `Leaped to {name}`. Validation: must contain the literal `{name}`; `{}`-style formatting of
other tokens must **not** be interpreted (no `String.format`), so `{0}` stays literal text.
`/dsd → Leap` shows the template with inline validation.

## 5a. No manual-leap announce

Earlier builds also reacted to `You have teleported to <name>!` and sent the template again
(`leap.announceOnManualLeap`). That duplicated the click message whenever "send message on click" was
enabled, so the option and the chat path were removed. **The click is the only trigger.**

## 6. Party tracking

Port Odin's party chat parser (`PartyTracker`) so future features and the UI can show party state:
join/leave/kick/offline-kick/transfer/leader-disconnect/leader-rejoin/party-chat/invite/
`Party (Leader|Moderators|Members): ...`/`You'll be partying with: ...`/party-finder queue/dungeon join.
Keep `members`, `partyLeader`, `isInParty`, `isLeader(localName)`.

## 8. Public API (pure)

```kotlin
object TeammateParser { fun parseTabLine(line: String): DungeonPlayer? }
object LeapSorter { fun sort(players: List<DungeonPlayer>, mode: LeapSorting, customOrder: List<String>): List<DungeonPlayer> }
object LeapTemplate { fun render(template: String, name: String): String; fun validate(template: String): Boolean }
class PartyTracker { fun onChat(line: String) ; val members: List<String>; val partyLeader: String?; val isInParty: Boolean }
object LeapMenuGate { fun isLeapTitle(title: String?): Boolean; fun takesOver(title: String?, slots: List<DungeonPlayer>, enabled: Boolean): Boolean }
object LeapKeymap { fun quadrantFor(mode: LeapKeybindMode, keyCode: Int, slots: List<DungeonPlayer>): Int?; fun isHotbarSwapKey(keyCode: Int): Boolean }
```
