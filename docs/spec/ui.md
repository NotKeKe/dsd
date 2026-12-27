# Port spec ??Settings UI

Library: **YACL** `3.9.7+26.2-fabric` (soft dependency, `compileOnly` in the build). ModMenu `20.0.3`
adds the "Configure" button. Everything is English.

## Entry points

* `/dsd` (client command) ??open the config screen.
* `/dsd search <player>` ??print that player's stats block (the same pipeline as the UI search page).
* `/dsd tps` ??print `DSD> TPS: 12.6` (or `DSD> TPS: ?` before a measurement) from the always-on TPS
  meter; works in any live world, independent of party/Hypixel/detector toggle.
* `/dsd ping` ??print `DSD> Ping: 123ms` (or `DSD> Ping: ?` before a valid pong) from the always-on
  play-state ping sampler.
* Right Shift keybind (`ui.openKey`, click-to-bind in General).
* ModMenu "Configure" button (only when ModMenu is installed).
* No other commands exist. If YACL is missing at runtime, show one chat line
  `DSD> Install YACL to use the settings UI.` and keep every other feature working.

Opening a screen from a chat command must be deferred to the next client tick: the chat screen clears
the current screen right after the command runs and would otherwise swallow it.

## Masking rule (owner requirement)

The API key field displays `Mask.apiKey(key)` ??first 5 characters + `*` for the rest ??and never the
full key. Editing flow: read-only masked label + "Change key" button that reveals an empty input with
the masked value as placeholder; Save stores it, Clear empties it.

## Categories (tabs)

1. **General**
   * open-UI keybind as a **click-to-bind** button: pressing it opens a capture screen, the next key
     press becomes the binding (Escape cancels) and the button always shows the binding in effect
   * version label
2. **API**
   * masked key + Change/Save/Clear
   * `Test key` button ??status line (`Valid` / `Invalid API key` / `Rate limited` / network error)
     printed to chat with DSD's own `DSD> ` prefix: the prefix is aqua, the body is green for a valid
     key and red for every other outcome (DSD's chat convention; the prefix must never take the body
     colour)
   * cache TTL slider (30??00 s, step 30, default 180)
3. **Stats Display**
   * auto-display on party-finder join
   * armour / floor / owned hover toggles
   * `Show sample stats` action button ??prints the fixture stats block to chat, no network access
   * **Search panel**: player-name field + Search button + status line; the search prints
     `DSD (StatsDisplay)> Searching for <name>...` to chat before the request and the result after
4. **Block List**
   * kick mode (`Kick mode`: Off / Manual kick / Auto kick), chosen through `ChoiceScreen`, with a description that explains every mode
   * send kick line, inform reason (used by both Manual kick and Auto kick); each option has a description
   * "Manage list" button ??`BlockListScreen`: rows (name, reason, added), add-by-name field,
     remove button per row, edit reason inline, empty state text
5. **Leap**
   * master switch (`leap.enabled`, default on): **Enable leap menu**. On = DSD replaces the Spirit
     Leap / Teleport to Player screen and sends leap messages; Off = that screen is left to the vanilla
     game or another mod (for example Odin), no leap message is sent, and every other DSD feature keeps
     working
   * template text field with inline validation (must contain `{name}`)
   * channel, send-on-click, sorting, keybind mode, card background: each is a **button showing the
     value in effect** that opens `ChoiceScreen` (one row per value, current one marked, `Esc`
     cancels). YACL's dropdown popup renders broken on 26.2, so no YACL dropdowns are used. Every
     entry has a description that explains every choice; the description is word-wrapped to the
     panel width (`TextWrap`, measured with the game font, hard-breaking a word that cannot fit) so
     a long paragraph stays inside the dark panel and the value rows start below it:
     * keybind mode: *Corners* = hotkeys 1?? map to the four screen quadrants; *Class* = hotkeys 1??
       map to Archer, Berserker, Healer, Mage, Tank.
     * sorting: *Odin sort* (class-preferred quadrants, overflow into free ones), *DSD sort* (Odin
       sort, except that berserker and mage swap places when you are the archer: berserker top-left,
       mage top-right), *Class*, *Name*, *Custom* (uses "Custom order"), *None* (tab-list order).
     * channel: *Party* (`/pc`) vs *Chat* (public).
   * custom order text field: used only by *Custom* sorting ??it pins named teammates to fixed card
     slots (comma- or newline-separated). The control is disabled unless sorting is *Custom*.
   * card background (`None` / `Dark` / `Class colour`, default `None`): `None` draws no panel but keeps
     the class-coloured title, `Dark` draws the translucent dark panel (`0xBF`), `Class colour` paints
     an opaque panel (`0xFF`) in the class colour and turns the title white; the card corners are
     anti-aliased. Overlay scale, only-class title
   * backdrop (`Clean` / `Blur` / `Dim`, default `Clean`): what sits behind the whole card cluster in
     the preview screen. `Clean` skips the vanilla background entirely so the world stays sharp,
     `Blur` is the vanilla menu blur, `Dim` adds a translucent black sheet (`0xC0101010`) on top of the
     blur. It is a separate setting from the card background: one styles each card, this one styles the
     surroundings. It only affects the preview ??in a dungeon the custom menu replaces the whole screen
     and the background is the live world (same as Odin)
   * "Preview leap cards" button: opens `LeapPreviewScreen`, which draws the four cards through the
     same `McLeapCardRenderer` as the dungeon overlay, with four dummy players covering the class
     colours. It never leaps; `Esc`/Done returns to the settings screen. This is the only way to see
     the card styling without entering a Spirit Leap menu
6. **AutoFill**
   * "Manage rules" button ??`AutofillScreen`: rule rows (item id, target, trigger, enabled toggle),
     add rule form, pause/resume, delete, validation messages
   * match mode (Exact / Contains, via `ChoiceScreen`), command delay slider (0??000 ms, step 50)
7. **QOL**
   * each QOL feature is a collapsible YACL `OptionGroup` section with a title and tooltip; groups
     start folded (compact for future QOL features) and the arrow expands/collapses the settings
   * `TPS lag detector` group:
     * TPS lag detector toggle (first row, default on)
     * TPS threshold slider (1.0–20.0 TPS, step 0.5, default 18.0)
     * low duration slider (0.1–10.0 seconds, step 0.1, default 1.0, decimals allowed): low TPS must
       last strictly longer
     * resend interval slider (1–60 seconds, step 1, default 5)
     * the three tuning sliders are disabled while the toggle is off; each option has a detailed
       English tooltip covering its meaning, measurement/behaviour, range (sliders), default and
       what higher/lower values do, including the `(TPS: ..., Ping: ...)` party-message suffix and
       that Ping is measured from a direct ping request rather than the tab list.
       Behaviour is specified in `docs/spec/qol.md`

## Behaviour

* Every control binds directly to `DsdConfig` (getter/setter) and marks the store dirty; the tick
  loop flushes at most once per second and the screen flushes on close.
* Invalid input never reaches the config: the control shows an inline error and keeps the old value.
* YACL `Option`s must be rebuilt each time the screen is created (YACL requirement) ??never cache them.
* The pure `SettingsModel` describes categories, labels and option kinds so the layout can be unit
  tested without Minecraft; the screen is a thin mapping layer.

## Public API (pure)

```kotlin
object SettingsModel {
    fun categories(config: DsdConfig): List<CategorySpec>   // id, title, option specs
    fun searchRequest(rawName: String): SearchRequest       // validated/trimmed or error
    fun validateKeyInput(raw: String): KeyInputResult
    fun validateTemplate(raw: String): TemplateValidation
}
class BlockListEditorModel { fun add(name: String, reason: String): Result; fun remove(index: Int): Boolean; ... }
class AutofillEditorModel { fun add(itemId: String, target: String, trigger: String): Result; fun toggle(index: Int); ... }
object UiGuard { fun isConfigUiAvailable(yaclLoaded: Boolean): Boolean }
```
