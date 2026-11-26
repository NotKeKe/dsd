---
name: dsd-handoff
description: 交接文件 — DSD Fabric mod（MC 26.2）目前狀態、已完成與未完成的工作、驗證方式與踩過的坑。
---

# DSD 交接文件（2026-11-26 晚間）

## 0. 直接可用的狀態

- Repo：`https://github.com/NotKeKe/dsd`（**private**）
- `main` ＝ `0.1.0-beta.3`（未動）
- 交接時的工作分支：`feat/leap-card-background`（＝ `0.1.0-beta.4`，已 push 到 origin 等 lead 合併）
- 該分支上是**綠的**：`./gradlew build` 成功、**513 tests / 0 failures**、working tree 乾淨
- 產物：`build/libs/dsd-0.1.0-beta.4.jar`
- 版本規則（使用者指示）：`0.1.0-beta.N` 的 **beta 號可以自由改**；`0.x.x` 要**使用者同意**才能動
- 合併規則：只有 lead（使用者）能把分支 `--no-ff` 併回 `main`；agent 只推自己的 `feat/*`

建置指令（三種環境都通）：

```powershell
# Windows（JDK 25 必要）
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.4.7-hotspot'
.\gradlew.bat build      # 測試 + jar
.\gradlew.bat runClient  # 開發客戶端（需要顯示卡/桌面）
```

```bash
# Linux / Hermes 工具容器（JDK 25 放在 /root/jdk25）
export JAVA_HOME=/root/jdk25 PATH=/root/jdk25/bin:$PATH
sh ./gradlew build --no-daemon     # 用 sh 呼叫，不要把 gradlew 的 chmod 一起 commit
```

實測：Linux 容器 24 核純建置約 2m57s（冷快取）／30s（熱快取）。

## 1. 使用者提出的問題（本輪來源）

1. 版本號要改成 `0.1.0-beta.*`，beta 號由 agent 決定，`0.x.x` 要同意。
2. `!dsd search` 少了 Python 版的 `DSD (StatsDisplay)> Searching for USERNAME...`。
3. leap menu 的半透明黑色背景不要。
4. `announce manual leaps` 與 `send message on click` 衝突，訊息會送兩次；只保留 send on click。
5. leap 設定裡的 `custom order` 看不懂在幹嘛。
6. 希望 Odin leap menu 的所有 sorting 都在，而且用**下拉選單**選，而不是點一下換一下。
7. 背景顏色也讓使用者可選；選項的說明要寫清楚每個值差在哪。
8. 下拉選單彈出視窗渲染很怪（透明、疊到別的列上）；`draw card background` 關閉時應該只取消「黑色背景」，**不該連職業色一起關**。

第 8 點是本輪最後兩個 commit 要解的，已完成（見 §2）。第 6 點後來被第 8 點推翻：**不要修 YACL 下拉，改成自製選擇頁**。

## 2. 已完成（都已 commit）

| 版本 | 內容 |
|---|---|
| `0.1.0-beta.1` | 版本號改 beta；`leap.drawBackground`（初版，預設關）與 `leap.announceOnManualLeap` 移除（schema v3，點擊是唯一發送時機） |
| `0.1.0-beta.2` | `StatsFeature.search` 先印 `DSD (StatsDisplay)> Searching for <name>...`；leap 頁所有 enum 改下拉；每個選項逐值說明；`custom order` 只在 sorting=Custom 可編輯 |
| `0.1.0-beta.3` | 修 `fabric.mod.json` 的 YACL recommend id（`yacl` → `yet_another_config_lib_v3`）；修 enum dropdown 的 `ClassCastException` |
| `0.1.0-beta.4` | ① `leap.drawBackground` + `leap.colorStyle` 兩個布林 → 單一 `LeapCardBackground { NONE, DARK, CLASS_COLOR }`，schema v4，v3 的舊布林在 `SchemaMigration` 一對一轉成新值（draw=false→NONE、draw+style→CLASS_COLOR、draw only→DARK），設定不會在升級時被清掉；`NONE` 只取消黑色底板、標題維持職業色。② 廢掉 YACL 下拉，所有 enum 改成按鈕（顯示目前值）→ `ChoiceScreen` 自製選擇頁，Esc 取消、選了就寫回 config 並重建設定頁且**留在同一分類**；③ 卡片繪製規則抽到純 `leap/CardBackground.kt`（`panelRgb`/`classRgb`/`cardTitleIsWhite`）並補測試；④ Leap 分類加 **Preview 按鈕** → `LeapPreviewScreen`，用四個假玩家（arch/dark red/light purple/aqua，其中一個 DEAD）走同一支 `McLeapCardRenderer` 畫出四張卡，滑鼠移上去會長大，畫面頂端顯示目前 cardBackground |

驗證證據：

- `./gradlew build`：513 tests / 0 failures（Linux 容器、JDK 25）
- 上一輪留下的實機截圖 `docs/screenshots/settings-general.png`、`settings-leap.png` 是 **beta.3** 的畫面，beta.4 的 UI **尚未在遊戲內截圖**
- 背景/選擇頁的**視覺**沒有在 dungeon 內驗證過（容器只有軟體渲染，且本機無法進 Hypixel dungeon）

## 3. 尚未完成（下次接手先做這件）

### 3.1 實機驗收 beta.4 的 UI

程式與測試都綠了，缺的是**眼睛**：

- `/dsd` → Leap 頁：`Card background` 應為按鈕，按下去開 `ChoiceScreen`（三列：None / Dark / Class colour，目前值前有 `>`），標題下方顯示 `Current: ...`
- **先用 `Preview leap cards` 驗樣式**（不用進 dungeon）：四張卡、hover 會長大、頂端兩行顯示 `Card background: <值>` 與 `Backdrop: <值>`
- 新的 **`Backdrop`** 列（`leap.previewBackdrop`，預設 `Clean`）只影響預覽畫面：`Clean` 世界保持清晰、`Blur` 原版模糊、`Dim` 模糊再加半透明黑（`0xC0101010`）。實戰 dungeon 不吃這個值 —— 那裡背景是 Spirit Leap 容器，HUD overlay 也沒辦法模糊世界
  - `None`：沒有底板，但標題仍是職業色（這是使用者回報的 bug，不要復發）
  - `Dark`：深灰半透明底板 + 職業色標題
  - `Class colour`：職業色底板 + 白色標題
- 選完值應該**留在 Leap 分頁**（不是被踢回 General）
- 順便確認 `Card sorting` / `Channel` / `Keybind mode` / `Trigger match mode` 四個按鈕都能開選擇頁且寫回成功
- 目前四張卡沒有真頭像（預覽用的假玩家不在 tab list），顯示的是灰色佔位方塊；真機在 dungeon 內才會貼皮膚

截圖建議存成 `docs/screenshots/settings-choice.png`（未進版控前先放 `build/mc-test/`）。

### 3.2 合併

只有 lead 能 `git merge --no-ff feat/leap-card-background`。合併後要驗：`./gradlew build` 綠，且 `AGENTS.md` §8 的六道 review gate 全部通過。

## 4. 驗證注意事項（踩過的坑）

- **DSH auto-review 會擋輸入注入**：`mc-tester` subagent 的 `SetCursorPos`/`SendKeys` 幾乎全被拒，導致無法自動化進遊戲；若要自動測試，用 root agent 自己跑同一套 PowerShell，或手動操作。
- **Windows 11 的 GDI 截圖（`CopyFromScreen`）會抓到桌布**，不是遊戲畫面；改用遊戲內 F2（`run/screenshots/`）或確認視窗真的是前景。
- 進遊戲流程（854×480 client 區）：`Singleplayer`(427,236) → 世界列(420,120) → `Play Selected World`(267,394)；在聊天打字用 `SendKeys('t')`、`SendKeys('/dsd')`、`SendKeys('{ENTER}')`；`Esc` 會開暫停選單（`Back to Game` 在 427,155）。
- leap overlay 的實際外觀只能在 Hypixel dungeon 的 Spirit Leap 容器看到；本機只有單人世界，無法驗證。
- **`gradlew` 的執行權限不要 commit**：Windows 上它是 644，Linux 容器要 `chmod +x` 才能跑，但送出的 mode 變更是噪音。用 `sh ./gradlew`，或 commit 前 `git checkout -- gradlew`。
- 本容器有 GPU（RTX 2080 Ti、CUDA 13），但 X 顯示走 `llvmpipe` 軟體渲染 → GUI 能開但很慢，`runClient` 只適合驗證「有沒有崩」，不適合看畫面。
- 容器沒有內建 Java：JDK 25 要自己裝到 `/root/jdk25`（`api.adoptium.net` 抓 `OpenJDK25U-jdk_x64_linux_hotspot`）。

## 5. 其他已知事項

- `.gitignore` 的執行期路徑一定要加前導斜線（`/config/`、`/run/`、`/logs/`）。之前寫成 `config/`，把 `core/config/` 整個排除，導致所有 worktree 編譯失敗。
- YACL 的 mod id 是 `yet_another_config_lib_v3`（不是 `yacl`）；`UiGuard` 已同時接受兩者。
- 從聊天指令開畫面要**延到下一 tick**（`DsdMod.pendingOpen`），否則會被關閉中的聊天畫面蓋掉。
- YACL 的下拉（`DropdownStringController`）在 26.2 渲染不正常，`OptionKind` 已**移除 ENUM**：新增 enum 設定時要給 `EnumOptionSpec`（kind 自動是 ACTION），並在 `en_us.json` 補 `dsd.enum.<name.lowercase()>`。
- 分層規則：`core/stats/leap/block/autofill` 不准 `import net.minecraft.*`（`*Feature.kt` 例外），review gate 指令在 `AGENTS.md` §8。驗法：`grep -rn 'import net\.minecraft\.' src/main/kotlin/com/notkeke/dsd/{core,stats,leap,autofill,block} | grep -v Feature.kt`。

## 6. 相關文件

- `AGENTS.md` — 專案契約（需求原文、分層、TDD seams、git 規則、換版清單、版本規則）
- `docs/spec/{stats,leap,autofill-block,ui,data-types}.md` — 行為規格（測試的依據）
- `README.md` — 使用者安裝/使用說明
- `build/mc-test/` — 實機截圖（未進版控）
