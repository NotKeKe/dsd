---
name: dsd-handoff
description: 交接文件 — DSD Fabric mod（MC 26.2）目前狀態、使用者在本輪提出的問題、已完成的修改，以及尚未完成的兩個 UI/背景調整（含已定方案的實作步驟）。
---

# DSD 交接文件（2026-11-26 傍晚）

## 0. 直接可用的狀態

- Repo：`https://github.com/NotKeKe/dsd`（**private**），分支 `main`
- 最新已 push：`0.1.0-beta.3`（tag `v0.1.0-beta.3`）
- `main` 是**綠的**：`gradlew build` 成功、**499 tests / 0 failures**、working tree 乾淨
- 產物：`build/libs/dsd-0.1.0-beta.3.jar`
- 版本規則（使用者指示）：`0.1.0-beta.N` 的 **beta 號我可以自由改**；`0.x.x` 要**使用者同意**才能動

建置指令（Windows，JDK 25 必要）：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.4.7-hotspot'
.\gradlew.bat build      # 測試 + jar
.\gradlew.bat runClient  # 開發客戶端（需要顯示卡/桌面）
```

## 1. 使用者本輪（下午）提出的問題

1. 版本號要改成 `0.1.0-beta.*`，beta 號由 agent 決定，`0.x.x` 要同意。
2. `!dsd search` 少了 Python 版的 `DSD (StatsDisplay)> Searching for USERNAME...`。
3. leap menu 的半透明黑色背景不要。
4. `announce manual leaps` 與 `send message on click` 衝突，訊息會送兩次；只保留 send on click。
5. leap 設定裡的 `custom order` 看不懂在幹嘛。
6. 希望 Odin leap menu 的所有 sorting 都在，而且用**下拉選單**選，而不是點一下換一下。
7. （追加）背景顏色也讓使用者可選；選項的說明要寫清楚每個值差在哪（例如 keybind mode 兩種模式的差別）。
8. （最新，**尚未完成**）下拉選單彈出視窗渲染很怪（透明、疊到別的列上）；`draw card background` 關閉時應該只取消「黑色背景」，**不該連職業色一起關**。

## 2. 已完成（都已 commit / push）

| 版本 | 內容 |
|---|---|
| `0.1.0-beta.1` | 版本號改 beta；`leap.drawBackground`（初版，預設關）與 `leap.announceOnManualLeap` 移除（schema v3，點擊是唯一發送時機） |
| `0.1.0-beta.2` | `StatsFeature.search` 先印 `DSD (StatsDisplay)> Searching for <name>...` 再查詢（`/dsd search` 與 UI 共用）；leap 頁所有 enum 改下拉；每個選項都有逐值說明（sorting 五種、keybind mode、channel、match mode、custom order、背景）；`custom order` 只在 sorting=Custom 時可編輯；`Draw card background` 預設關 |
| `0.1.0-beta.3` | 修 `fabric.mod.json` 的 YACL recommend id（`yacl` → `yet_another_config_lib_v3`）；修 enum dropdown 的 `ClassCastException`（原本會讓 `/dsd` 退回空白畫面，改用「翻譯後標籤字串 ↔ enum」對應） |

驗證證據：

- 實機截圖（dev client，已 committed）：`docs/screenshots/settings-general.png`（顯示 `DSD version 0.1.0-beta.3`）、`docs/screenshots/settings-leap.png`（十個控制項、Custom order 反灰、Draw card background 未勾）
- 聊天實測：`/dsd search NotKeKe` 依序出現 `Searching for NotKeKe...`、`No API key set...`
- 背景/overlay 的**視覺**沒有在 dungeon 內驗證過（本機無法進 Hypixel dungeon）

## 3. 尚未完成（下次接手先做這兩件）

> 這兩項的程式碼我已經開始改，但為了不讓 `main` 停在不能編譯的狀態，**已全部 revert**；
> `main` 目前仍是上表 beta.3 的行為（`drawBackground` + `colorStyle` 兩個布林、YACL 下拉）。

### 3.1 卡片背景改成三選一（解決問題 8 的後半）

**語意**：`draw card background` 關閉時只取消黑色底板，不該把職業色一起關掉；而且兩個布林互相糾纏，改成單一列舉最清楚。

- 新 config：`enum class LeapCardBackground { NONE, DARK, CLASS_COLOR }`（放 `core/config/DsdConfig.kt`），`LeapConfig.cardBackground` 預設 `NONE`；刪除 `drawBackground`、`colorStyle`；`CURRENT_SCHEMA = 4`，`SchemaMigration` 加 v3→v4 註解（舊布林直接丟棄、用預設值）。
- `ConfigCodec`：`cardBackground = section.enumValue("cardBackground", defaults.leap.cardBackground)`。
- `leap/LeapMenuOverlay.kt`：刪掉本地 `LeapCardBackground` 與 `of(...)`，改成
  `val LeapConfig.cardTitleIsWhite: Boolean get() = cardBackground == LeapCardBackground.CLASS_COLOR`
- `mc/McLeapOverlay.kt`：`val background = settings.cardBackground`；`NONE` 不畫底板；`DARK` 用 `0x383838` + alpha `0xBF`；`CLASS_COLOR` 用職業色；標題顏色 `if (settings.cardTitleIsWhite) WHITE else classRgb(...)`。
- `ui/SettingsModel.kt`：兩個布林換成一個 `EnumOptionSpec("leap.cardBackground", ...)`。
- 測試要改：`ConfigCodecTest`（原本傳 `drawBackground=true/colorStyle=true`）、`ConfigParityTest`（`colorStyle` 斷言與 JSON）、`SettingsModelTest`（欄位清單、toggle 測試）、`LeapMenuOverlayTest`（把四個 `of(...)` 測試換成 `cardTitleIsWhite` 與「config 直接驅動」測試）。
- 語系：`en_us.json` 移除 `dsd.option.leap.draw_background*`、`dsd.option.leap.color_style*`，新增 `dsd.option.leap.card_background`、`.tooltip`，以及 `dsd.enum.none/dark/class_color`（`SettingsLangTest` 會檢查缺字）。
- 文件：`docs/spec/leap.md` §3、`docs/spec/ui.md` §5、`docs/spec/data-types.md` 的 `LeapConfig`。

### 3.2 下拉選單改成自製選擇頁（解決問題 8 的前半）

YACL 的 `DropdownStringController` 在這台機器/26.2 上彈出視窗渲染不正常（透明、文字疊到其他列）。
**不要再修 YACL 的下拉**，改成跟 Block List / AutoFill 一樣的自製頁面：

- `SettingsModel` 的 `EnumOptionSpec` 改成 `ActionOptionSpec`（或保留 spec 但 UI 以按鈕呈現），按鈕文字顯示目前值（例：`Card sorting: Odin layout`）。
- 新增 `ui/screens/ChoiceScreen.kt`（照 `BlockListScreen` 的寫法）：標題 + 選項列表，點一個就寫回 config、`markDirty()`、並重建設定頁（`DsdConfigScreen.create(configParent, config)`）；Esc 取消。
- 套用到：`leap.cardBackground`、`leap.sorting`、`leap.channel`、`leap.keybindMode`、`autofill.matchMode`。
- `SettingsModelTest`／`SettingsLangTest` 同步（kind 從 ENUM 改成 ACTION，label 仍是同一組 key；值仍用 `dsd.enum.*` 翻譯）。

## 4. 驗證注意事項（踩過的坑）

- **DSH auto-review 會擋輸入注入**：`mc-tester` subagent 的 `SetCursorPos`/`SendKeys` 幾乎全被拒，導致無法自動化進遊戲；若要自動測試，用 root agent 自己跑同一套 PowerShell，或手動操作。
- **Windows 11 的 GDI 截圖（`CopyFromScreen`）會抓到桌布**，不是遊戲畫面；改用遊戲內 F2（`run/screenshots/`）或確認視窗真的是前景。
- 進遊戲流程（854×480 client 區）：`Singleplayer`(427,236) → 世界列(420,120) → `Play Selected World`(267,394)；在聊天打字用 `SendKeys('t')`、`SendKeys('/dsd')`、`SendKeys('{ENTER}')`；`Esc` 會開暫停選單（`Back to Game` 在 427,155）。
- leap overlay 的實際外觀只能在 Hypixel dungeon 的 Spirit Leap 容器看到；本機只有單人世界，無法驗證。

## 5. 其他已知事項

- `.gitignore` 的執行期路徑一定要加前導斜線（`/config/`、`/run/`、`/logs/`）。之前寫成 `config/`，把 `core/config/` 整個排除，導致所有 worktree 編譯失敗。
- YACL 的 mod id 是 `yet_another_config_lib_v3`（不是 `yacl`）；`UiGuard` 已同時接受兩者。
- 從聊天指令開畫面要**延到下一 tick**（`DsdMod.pendingOpen`），否則會被關閉中的聊天畫面蓋掉。
- `EnumDropdownControllerBuilder` 的泛型是 `E extends Enum<E>`，**不能**把 `Option<Enum<*>>` 轉成自訂 marker enum（會 runtime `ClassCastException`）。
- 分層規則：`core/stats/leap/block/autofill` 不准 `import net.minecraft.*`（`*Feature.kt` 例外），review gate 指令在 `AGENTS.md` §8。

## 6. 相關文件

- `AGENTS.md` — 專案契約（需求原文、分層、TDD seams、git 規則、換版清單、版本規則）
- `docs/spec/{stats,leap,autofill-block,ui,data-types}.md` — 行為規格（測試的依據）
- `README.md` — 使用者安裝/使用說明
- `build/mc-test/` — 本輪實機截圖（未進版控）
