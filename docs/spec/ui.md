# Port spec — Settings UI

Library: **YACL** `3.9.7+26.2-fabric` (soft dependency, `compileOnly` in the build). ModMenu `20.0.3`
adds the "Configure" button. Everything is English.

## Entry points

* `/dsd` (client command) → open the config screen.
* `/dsd search <player>` → print that player's stats block (the same pipeline as the UI search page).
* Right Shift keybind (`ui.openKey`, click-to-bind in General).
* ModMenu "Configure" button (only when ModMenu is installed).
* No other commands exist. If YACL is missing at runtime, show one chat line
  `DSD> Install YACL to use the settings UI.` and keep every other feature working.

Opening a screen from a chat command must be deferred to the next client tick: the chat screen clears
the current screen right after the command runs and would otherwise swallow it.

## Masking rule (owner requirement)

The API key field displays `Mask.apiKey(key)` — first 5 characters + `*` for the rest — and never the
full key. Editing flow: read-only masked label + "Change key" button that reveals an empty input with
the masked value as placeholder; Save stores it, Clear empties it.

## Categories (tabs)

1. **General**
   * open-UI keybind as a **click-to-bind** button: pressing it opens a capture screen, the next key
     press becomes the binding (Escape cancels) and the button always shows the binding in effect
   * `Show sample stats` action button — prints the fixture stats block to chat, no network access
   * version label
2. **API**
   * masked key + Change/Save/Clear
   * `Test key` button → status line (`Valid` / `Invalid API key` / `Rate limited` / network error)
   * cache TTL slider (30–600 s, step 30, default 180)
3. **Stats Display**
   * auto-display on party-finder join
   * armour / floor / owned hover toggles
   * **Search panel**: player-name field + Search button + status line; result goes to chat
4. **Block List**
   * auto-kick, send kick line, inform reason
   * "Manage list" button → `BlockListScreen`: rows (name, reason, added), add-by-name field,
     remove button per row, edit reason inline, empty state text
5. **Leap**
   * template text field with inline validation (must contain `{name}`)
   * channel (Party / Chat), send-on-click, sorting, keybind mode, scale slider (0.5–2.0),
     colour style, announce on manual leap
6. **AutoFill**
   * "Manage rules" button → `AutofillScreen`: rule rows (item id, target, trigger, enabled toggle),
     add rule form, pause/resume, delete, validation messages
   * match mode (Exact / Contains), command delay slider (0–1000 ms, step 50)

## Behaviour

* Every control binds directly to `DsdConfig` (getter/setter) and marks the store dirty; the tick
  loop flushes at most once per second and the screen flushes on close.
* Invalid input never reaches the config: the control shows an inline error and keeps the old value.
* YACL `Option`s must be rebuilt each time the screen is created (YACL requirement) — never cache them.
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
