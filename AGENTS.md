# AGENTS.md — DSD (Fabric / Minecraft 26.2 / Kotlin)

This file is the contract for every human or AI agent working in this repository. Read it fully
before touching code. If something here conflicts with an instruction in a task, ask the lead first.

---

## 1. What this project is

DSD (**Dungeon Stats Display**) was a Python/Minescript script for Hypixel Skyblock dungeons that was
configured with in-game chat commands (`!dsd …`) and worked by tailing `latest.log`.

This repository is the **native reimplementation**: a Fabric client mod for **Minecraft 26.2**
(written in Kotlin, may be ported to future versions) that

* ports DSD's features,
* uses **Odin** (`github.com/odtheking/Odin`) as the code-base/architecture reference, and
* reads **live game state** — never log files.

Only features we actually change are included. Odin's other features (puzzle solvers, waypoints,
HUD, dungeon map, terminals, Kuadra, render/ESP, …) are **out of scope**.

### Owner requirements (原文整理)

> 我需要你去創作一個 java mod，fabric, mc version 26.2（之後可能會換版本），可以使用 kotlin。
> 參考 odtheking/Odin（Kotlin 基底）與 NotKeKe/dungeon-stats-display（要搬運的功能）。
> 功能相關程式碼以 Odin 為基底，再把 DSD 的功能疊上去；最終只保留我們有異動的功能。
> minescript 版依賴 `!dsd` 指令設定，我希望它有一個 **UI**（可以自己畫或用現成的，但不要直接複用 Odin 的），
> UI 要**分類**，每個分類點進去後有細項可調。
> `!dsd search` 對應 Odin 的 Dungeon → Better Party Finder → Stats display，但 DSD 多了其他檢查（pet、特殊 item），
> 輸出顏色也不同；DSD 是 **BYOK**，所以要有 config 儲存使用者的 key。
> leap：直接照抄 Odin 的 leap menu 與整體邏輯，但**點擊某位玩家時要在聊天欄送出使用者指定的訊息**。
> autofill：Odin 沒有，參考 DSD 的邏輯復刻。其他 DSD 有但沒提到的功能同樣要實作。
> 不要再讀 log，直接讀遊戲狀態。
> 只用一個 `/dsd` 指令開啟 UI，使用者直接在 UI 上修改；**不保留 `!dsd` 或其他子指令**。
> API key 儲存後在 UI 上只顯示**前 5 個字元**，其餘用 `*` 隱藏。
> 用 git 做版控，避免奇怪的事情發生。

Additional binding decisions taken with the owner:

| Topic | Decision |
|---|---|
| Mod identity | id `dsd`, package `com.notkeke.dsd`, config dir `config/dsd/` |
| UI | YACL (`3.9.7+26.2-fabric`) as the **soft** dependency; ModMenu entry point optional |
| UI language | English |
| Command surface | `/dsd` opens the settings UI; `/dsd search <player>` prints a stats block; `/dsd tps` prints `DSD> TPS: 12.6`; `/dsd ping` prints `DSD> Ping: 123ms`. Nothing else. |
| API key storage | plaintext in `config/dsd/config.json` (like DSD), masked everywhere else |
| Mixins | Fabric API events by default. **Two approved exceptions**: `mc/mixin/LeapMenuScreenMixin` cancels the vanilla Spirit Leap / Teleport to Player screen render so the custom leap menu replaces it (Odin parity); `mc/mixin/LagDetectorTimePacketMixin` observes `ClientPacketListener.handleSetTime` and `handlePongResponse` so the QOL lag detector can measure server TPS and real play-state ping without log files. Any *new* mixin still requires lead approval. |

---

## 2. Layering rules (hard rules)

```
Minecraft events ─► mc/ adapters ─► core/ + feature packages (pure) ─► RichText ─► mc/ adapter ─► chat
                                          ▲
                              ConfigStore (Gson) ◄── ui/ (YACL screens, editor screens)
```

1. **`core/`, `stats/`, `leap/`, `block/`, `autofill/`, `qol/` and `ui/*Model.kt` must not import `net.minecraft.*`.**
   One deliberate exception: the `*Feature.kt` wiring objects and the two screen entry points
   (`ui/DsdRootScreen.kt`, `ui/DsdConfigScreen.kt`) may import `mc/` and Fabric events, because they
   register listeners and send chat. Keep them thin: every decision belongs in a pure class.
   Enforced by a grep gate in review (see §8).
2. Any Minecraft type crossing the boundary is converted in `mc/` into a plain Kotlin model
   (`ScannedItem`, `DungeonPlayer`, `GameChatLine`, …).
3. Chat output is built as `RichText` (our own span model) and converted to `Component` only in
   `mc/McTextAdapter`.
4. Network access goes through the `HttpClient` interface; features never construct a JDK client
   directly. Time comes from the injected `Clock`, never `System.currentTimeMillis()` in pure code.
5. Everything user-visible that can fail must degrade gracefully: no exception may escape an event
   handler (log it, show a one-line chat error at most).
6. `mc/mixin/` is Minecraft glue like the rest of `mc/`: it may import `net.minecraft.*`, but it only
   translates a game hook into one call on an `mc/` adapter. Every decision belongs in the pure
   classes, and nothing inside a mixin may let an exception escape.

---

## 3. Directory map

```
src/main/kotlin/com/notkeke/dsd/
  Dsd.kt, DsdMod.kt            constants, logging, client initializer, `/dsd` + keybind
  core/config/                 DsdConfig, ConfigCodec, ConfigStore, SchemaMigration
  core/text/                   RichText, LegacyText (§ parser), Palette
  core/chat/                   ChatNormalizer, ChatRouter
  core/net/                    HttpClient, HttpGet, TtlCache, ApiErrorMapper
  core/util/                   Clock, Mask, PlayerName
  mc/                          Minecraft adapters only (chat send/listen, commands, keybinds, text,
                               tick scheduler, inventory + item ids, NBT/container scan, tab list,
                               leap overlay rendering + container click, lag-detector hook glue)
  mc/mixin/                    the two approved client mixins (screen render replacement, time
                               packet observation); glue only
  stats/                       XpTable, ProfileParser, StatsFormatter, ItemScanner, ArmorLoreFilter,
                               HypixelApi, MojangApi, StatsService, PartyFinderListener
  block/                       BlockEntry, BlockList, KickLine, AutoKickPlanner, BlockFeature
  qol/                         TpsLagDetector, TpsMeter, PingTracker, HypixelAddress,
                               LagAlertFormatter, QolStatusFormatter, QolFeature (pure QOL logic)
  leap/                        DungeonPlayer/DungeonClass, TeammateParser, TeammateRoster, PartyTracker,
                               LeapSorter, LeapTemplate, LeapClickPlanner, LeapMenuGate (takeover
                               predicate), LeapMenuOverlay (pure geometry/hover/hit-testing model),
                               LeapFeature
  autofill/                    AutofillRule, TriggerMatcher, AutofillPlanner, AutofillService,
                               SkyblockItemIds
  ui/                          SettingsModel (pure), DsdConfigScreen (YACL), UiGuard, panels/, list/,
                               modmenu/
src/test/kotlin/com/notkeke/dsd/   JUnit 5 tests, mirrored package layout; `parity/` is tester-owned
src/test/resources/fixtures/       Hypixel/Mojang JSON fixtures, NBT samples (fake keys only)
```

---

## 4. Runtime behaviour contract

* `/dsd`, `/dsd search <player>`, `/dsd tps` and `/dsd ping` are the only commands. `/dsd`,
  Right Shift (click-to-bind `ui.openKey`) and (if installed) ModMenu open/use the settings UI;
  `/dsd search <player>` prints stats. `/dsd tps` prints `DSD> TPS: 12.6` (one decimal, or
  `DSD> TPS: ?` before one sync interval); `/dsd ping` prints `DSD> Ping: 123ms` (or
  `DSD> Ping: ?` before a valid pong). Both status commands work in any live world, independent of
  party, Hypixel gate or the lag detector toggle.
* Settings live in `config/dsd/config.json` (schema shown in the plan/README). Writes are atomic
  (temp file + move) and debounced; `schemaVersion` drives migrations.
* The API key is never logged, never echoed in full, never committed. UI shows
  `Mask.apiKey(key)` = first 5 characters + `*`.
* Feature summary:
  * **Stats**: auto-print on party-finder joins + manual search from the UI. Hypixel API v2
    `skyblock/profiles` with `API-Key` header, Mojang UUID lookup, 180 s TTL cache, 8-line DSD
    output (the seven data lines plus a closing `--------------------`) with hover details.
  * **Block list**: auto-kick blocked players who join the dungeon group (party-chat notice, then kick).
  * **Leap**: replaces the vanilla Spirit Leap / Teleport to Player screen (one client mixin cancels
    the screen render, Odin-style); 4 quadrant cards; clicking performs the real slot click **and**
    sends the configured template message. The master switch `leap.enabled` (first row on the Leap
    page, default on) leaves the screen, its input and the leap messages alone when off, so another
    mod's leap menu (e.g. Odin) can be used instead.
  * **AutoFill**: exact-message triggers refill the configured Skyblock item with `/gfs`.
  * **QOL**: the **TPS lag detector** (default on) measures server TPS from the interval between
    vanilla `ClientboundSetTimePacket` syncs. When TPS stays below `thresholdTps` (default 18) for
    longer than `durationSeconds` (default 1.0, slider 0.1–10.0 step 0.1), it sends
    `/pc DSD> Lag detected (TPS: <tps>, Ping: <ping ms>)` and resends at most once per
    `resendSeconds` (default 5) while low. Recovery rearms it. It runs only on official Hypixel
    hosts while in a tracked party; everywhere else it is silent. Tuning lives on the seventh
    settings tab, **QOL**, inside a collapsible feature group (groups start folded).
* Non-Hypixel servers: features stay silent, never error-spam.

---

## 5. Build / run / test

```powershell
# First run downloads Gradle 9.8.2 + Minecraft 26.2 (needs network).
$env:JAVA_HOME = 'FIND_YOUR_JAVA_HOME_HERE'
.\gradlew.bat build            # compiles + runs unit tests + produces build/libs/dsd-<version>.jar
.\gradlew.bat test             # unit tests only
.\gradlew.bat runClient        # dev client (needs a GPU/display)
```
(
  Possible java home path: 
    - `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`
)

* Java **25** is mandatory (game requirement, `options.release = 25`, Kotlin `jvmTarget = 25`).
* Minecraft 26.1+ is unobfuscated: there is deliberately **no `mappings(...)` line**.
* Never run `gradle` from PATH; always the wrapper (repo pins Gradle 9.8.2).

---

## 6. TDD workflow

We work test-first, in **vertical slices**: one seam, one failing test, the smallest implementation
that passes, repeat. Refactoring happens in review, not in the red→green loop. Inside a task the
loop is executed by the tester/coder subagents of §9.1 (the tester never gets more than one test
ahead); the lead only integrates.

Seams (test files mirror these names):

1. `ChatNormalizer` / `ChatRouter`
2. `ConfigCodec`
3. `Mask` / `PlayerName`
4. `TtlCache`
5. `XpTable` + stats maths
6. `ProfileParser`
7. `StatsFormatter`
8. `ItemScanner` + `ArmorLoreFilter`
9. `LegacyText`
10. `PartyTracker`
11. `TeammateParser` + `LeapSorter`
12. `LeapTemplate`
13. `TriggerMatcher` + `AutofillPlanner`
14. `BlockList` + auto-kick plan
15. `SettingsModel` + editor/search models
16. `UiGuard`
17. `ApiErrorMapper`
18. `LeapMenuGate` + `LeapKeymap` (screen takeover gate + hotbar-swap keys)
19. `TextWrap` (pixel-accurate word wrap for screen descriptions)
20. `TpsLagDetector` + `PingTracker` + `HypixelAddress` + `QolFeature` (lag threshold/duration/resend
    state machine, ping/pong sampling, Host gate, `LagAlertFormatter` for the exact
    `DSD> Lag detected (TPS: ..., Ping: ...)` alert and collapsible `GroupSpec` settings layout)
21. `TpsMeter` + `QolStatusFormatter` (always-on manual status commands `/dsd tps` and `/dsd ping`)

Test rules:

* Assert **behaviour through the public API**, never private helpers.
* Expected values come from the DSD specification (documented in this repo), not from re-deriving
  the implementation.
* No network, no Minecraft bootstrapping, no sleeps in unit tests.
* Fixtures use obviously fake credentials (`TEST-KEY-0000`).

---

## 7. Git workflow (mandatory)

* `main` is always green: compiles, `./gradlew test` passes, and it is **protected on GitHub**.
  Nobody — agent or human — commits or pushes to `main` directly. The only way into `main` is a
  merged pull request.
* Roles: **owner** = NotKeKe, who owns the repository; a **second collaborator** also pushes here;
  **lead** = the integration agent (§9). The `main` protection applies to all three.
  Currently enforced: *require a pull request before merging* (0 approvals), *do not allow force
  pushes*, *do not allow deletions*, with the rules applying to admins as well. Do not weaken these
  settings without the owner asking.
* Work on branches. Use as many as the work needs (`feat/<area>`, `fix/<area>`, `test/<area>`,
  `docs/<topic>`). Parallel agents still get their own **git worktree** under
  `E:\my_workers\_wt\dsd-<area>` (outside this repo), so they never share a working directory.
  Local branch count is unconstrained; the remote may also hold several branches at once (ours and
  the other collaborator's) — that is normal, not a problem.
* **Before any push, read the remote first**: `git fetch`, `gh pr list --state all` and
  `git ls-remote --heads --tags` (or `gh api repos/NotKeKe/dsd/branches`). The second collaborator
  may have moved `main`, opened or merged a PR, or pushed a tag since you last looked. If `main`
  moved, rebase your branch onto the latest `origin/main` before pushing; if someone else already
  pushed a branch or tag you were about to create, stop and ask instead of overwriting it.
* Branch → test → PR flow:
  1. Make the change on a feature branch; keep `./gradlew test` green.
  2. Push the feature branch to `origin` and hand it to the owner. The owner and the agent
     play-test it together (`runClient`) **before** anything goes to `main`.
  3. Only after the owner says the branch is good, open the PR:
     `gh pr create --base main --head <branch> --title "<type>(<area>): …" --body …` —
     Conventional-Commit title, what changed and why, the test evidence (`./gradlew test` result),
     and anything the reviewer must know.
  4. The owner reviews and merges on GitHub. **The agent never merges a PR on its own**; it may run
     `gh pr merge` only after the owner explicitly says "merge it" in the conversation.
  5. After the merge, delete the merged remote branch and fast-forward local `main` from
     `origin/main` (`git switch main && git pull --ff-only`).
* A second collaborator shares this repository: never force-push, rebase, delete, or commit to a
  branch you did not create. Rebase your own branch onto `origin/main` instead.
* Commit style: Conventional Commits — `feat(stats): …`, `test(leap): …`, `fix(ui): …`,
  `chore(build): …`, `docs: …`. One logical change per commit; never commit failing tests to a
  feature branch tip that will be merged.
* Before every commit: `./gradlew test` must pass, and `git status` must contain only files in your
  write scope (§9).
* Never commit: `build/`, `dist/`, `run/`, `.gradle/`, IDE files, logs, `config/`, real API keys.
  Built jars are published as release assets, never as tracked files.
* Secrets: fixture keys only. Review greps the staged diff for `apiKey`/`API-Key` values and for
  high-entropy 30+ character strings.
* Destructive operations (`reset --hard`, `checkout --`, `branch -D`, `clean -fdx`) require lead
  approval and a clean `git status` first. Recovery is via `git reflog`.
* Version and tags: `gradle.properties` → `mod_version` is the **only** source of truth (currently
  **0.3.0**) and the jar is stamped with it. A tag must equal that string exactly and may
  only sit on a commit whose `mod_version` has that value — never a `1.x` tag while the project is
  0.x. Bumping the beta number is free; changing the `0.x.x` part needs the owner's explicit
  approval.
* Release tags are **annotated** — `git tag -a v0.2.0 -m "DSD 0.2.0"` — and are created on the
  merge commit in `main` after the PR lands. Tag pushes bypass branch protection, so run the remote
  check above before pushing one. The release line starts at `v0.1.0-beta.1`; `v0.1.0` is the first
  stable release. The `0.1.0` release was published from a tag without the prefix — that is the only
  exception: **from `v0.1.1` on, every tag carries the `v` prefix** (`v0.1.1`, `v0.2.0`,
  `v0.2.0-beta.1`, …), annotated, matching `mod_version` exactly.
* Pre-release betas stay available for every upcoming version: `0.2.0-beta.1`, `0.2.0-beta.2`, …
  can be tagged and published as pre-releases before the matching `0.2.0`, exactly like the
  `0.1.0-beta.N` line did. A tag always equals `mod_version` at that commit, and the beta number is
  free to bump. Do not open a new version line on your own — wait for the owner to say when.
* The remote is `origin` = `https://github.com/NotKeKe/dsd` (private); `main` tracks `origin/main`.
  Do not add other remotes without the owner asking.

---

## 8. Review gates

A branch is only proposed as a PR — and `main` only accepts it — if all of the following hold:

1. `./gradlew build` is green on a clean checkout of the branch.
2. Layering gate (`*Feature.kt` wiring files are exempt, see §2):
   ```powershell
   Get-ChildItem -Recurse -Include *.kt src\main\kotlin\com\notkeke\dsd\core,
       src\main\kotlin\com\notkeke\dsd\stats, src\main\kotlin\com\notkeke\dsd\leap,
       src\main\kotlin\com\notkeke\dsd\autofill, src\main\kotlin\com\notkeke\dsd\block,
       src\main\kotlin\com\notkeke\dsd\qol |
     Where-Object { $_.Name -notlike '*Feature.kt' } |
     Select-String -Pattern 'import net\.minecraft\.'
   ```
   must return nothing (the brace-path form does not parse in PowerShell 7). `mc/` and
   `mc/mixin/` are the Minecraft adapter layer and may import `net.minecraft.*` by design.
3. No real credentials in the diff; `Mask.apiKey` still used wherever a key is displayed.
4. User-facing strings match the DSD spec (English, exact wording where specified).
5. No copy-pasted Odin UI code, no Odin mod id / asset paths / private endpoints.
6. New behaviour has tests at the agreed seam (tester-written parity tests count double).

The reviewer posts findings as a task comment; the author fixes; the gates are re-run on the
rebased branch before the PR is opened, and again before it is merged if `main` has moved since.

---

## 9. Ownership / write scopes

| Area | Owner | Write scope |
|---|---|---|
| build, core/, docs, integration | lead | `build.gradle.kts`, `gradle.properties`, `src/main/kotlin/com/notkeke/dsd/{Dsd,DsdMod,core}/**`, `*.md`, `NOTICE` |
| stats | coder-stats | `src/main/kotlin/com/notkeke/dsd/{stats,core/net,core/text}/**` |
| leap | coder-leap | `src/main/kotlin/com/notkeke/dsd/leap/**` |
| autofill + block | coder-autofill | `src/main/kotlin/com/notkeke/dsd/{autofill,block}/**` |
| qol | coder-qol | `src/main/kotlin/com/notkeke/dsd/qol/**` |
| UI | coder-ui | `src/main/kotlin/com/notkeke/dsd/ui/**`, `assets/dsd/lang/**` |
| mc adapters + mixins | coder-mc | `src/main/kotlin/com/notkeke/dsd/mc/**`, `src/main/resources/dsd.mixins.json` |
| tests | tester | `src/test/kotlin/com/notkeke/dsd/**`, `src/test/resources/fixtures/**` |
| review | reviewer | none (read-only) |

Shared files (`DsdConfig`, `RichText`, `HttpClient`, `fabric.mod.json`, `build.gradle.kts`) are
**lead-owned**: request a change instead of editing them.

### 9.1 Subagent roles (tester / coder / reviewer)

The lead runs implementation with three *classes* of subagents. Each subagent gets one task and one
write scope, and never claims work outside it. There may be **several coders at once**, one per
area (e.g. `coder-leap`, `coder-mc`, `coder-stats`, `coder-ui`); there is usually one tester and one
reviewer.

| Class | Write scope | Does | Never does |
|---|---|---|---|
| tester | `src/test/kotlin/**` (see §9) | writes **one** failing test at an agreed seam, proves it red, then — after the coder proves green — writes the next one | edit `src/main/**`; test an unagreed seam or a private helper; get more than one test ahead of the coder |
| coder (one per area) | the area's row in §9 (`mc/mixin/**` and `dsd.mixins.json` belong to `coder-mc`) | the smallest change that makes the current red test pass, then refactors only on reviewer findings | write tests; edit shared files (`fabric.mod.json`, `gradle.properties`, `build.gradle.kts`, `*.md`, `NOTICE`); touch another coder's scope |
| reviewer | none (read-only) | reviews the slice diff against §2/§8, runs the gates, posts `file:line` findings | edit anything, run git write commands, or silently fix the diff |
| lead | shared files, `*.md`, integration | sequences slices, owns `fabric.mod.json`/`gradle.properties`/docs, integrates, runs the final build, pushes, opens the PR after owner approval | merge a PR without the owner; edit a subagent's in-flight files |

Rules that apply to every subagent:

* Read this file and the matching `docs/spec/*.md` before touching anything.
* The loop is **red → green** in vertical slices (`tdd` skill): one seam, one test, one minimal
  implementation per cycle. Refactoring belongs to review, not to the loop.
* A subagent does not decide API shape: if the task needs a new public seam, a shared file, or a
  file outside its scope, it stops and asks the lead.
* Subagents never commit, push, merge, rebase, or delete branches. The lead owns git and runs the
  final `./gradlew test` + `./gradlew build`.
* Only one agent runs a Gradle build at a time (the build directory is shared state). Per slice:
  tester runs red → coder runs green → reviewer runs gates.
* Report back: paths changed, the exact test command and its result, blockers. No process narration.
* If the environment provides the worktrees of §7, each parallel coder gets its own. When it does
  not (no `E:\my_workers`), parallel coders share the checkout and must stay in disjoint write
  scopes; the lead serialises shared files and builds.

---

## 10. Licensing

* Our code: Apache-2.0 (`LICENSE`).
* Ported feature specification and data tables: DSD, Apache-2.0, Copyright 2026 NotKeKe.
* Adapted architecture/patterns: Odin, BSD-3-Clause, Copyright (c) 2025 odtheking
  (`THIRD-PARTY-LICENSES/Odin-LICENSE.txt`).
* Keep `NOTICE` accurate when adding code derived from either project. Never use Odin's mod id,
  asset paths, or its private API endpoints (`*.odtheking.com`).

---

## 11. Version bump checklist (e.g. MC 26.3)

1. Update `gradle.properties`: `minecraft_version`, `minecraft_version_range`, `loader_version`,
   `loom_version`, `fabric_api_version`, `fabric_kotlin_version`, `kotlin_version`, `yacl_version`.
2. Update the wrapper if Fabric docs pin a newer Gradle.
3. Compile; fix API drift **only in `mc/`** (that is why the boundary exists). Re-verify all mixin
   targets — `Screen.extractRenderStateWithTooltipAndSubtitles`, `ClientPacketListener.handleSetTime`
   and `ClientPacketListener.handlePongResponse` — still exist under those names; update the mixins
   or they will fail to apply (and `required: true` turns that into a startup crash).
4. Re-run all tests (`./gradlew test`) and the manual checklist in §12 of the plan.
5. Re-verify third-party UI versions (YACL/ModMenu) for the new game version.
6. Update `fabric.mod.json` ranges, run `runClient`, tag a new version.

---

## 12. Current status

- [x] Phase 0 — repo, Gradle/Loom 26.2 skeleton, `/dsd` + placeholder screen, JUnit harness
- [x] Phase 1 — core layer (config, text, chat, net, utils) + tests
- [x] Phase 2 — stats display (BYOK)
- [x] Phase 3 — block list + auto kick
- [x] Phase 4 — party tracker + leap menu + leap message
- [x] Phase 5 — autofill
- [x] Phase 6 — YACL UI + editor screens + ModMenu
- [x] Phase 7 — integration, review, first release
- [x] v0.1.0-dev — `/dsd` opens reliably from chat (deferred screen swap), `/dsd search` restored,
  click-to-bind keybind, real "Show sample stats" button, config schema v2
- [x] v0.1.0-beta.5 — the leap menu replaces the vanilla Spirit Leap / Teleport to Player screen
  (one client mixin), with all container interaction blocked while it is open
- [x] v0.1.0-beta.6 — the leap menu gets a master switch (`leap.enabled`) so it can be turned off in
  favour of the vanilla menu or another mod's (e.g. Odin)
- [x] v0.1.0-beta.7 — leap cards get Odin-style opaque class-colour panels and anti-aliased rounded
  corners (coverage AA supersampled up to 8× GUI scale; no custom shader)
- [x] v0.1.0-beta.8 — Odin-parity hover: the whole card (panel, head, text) scales about its inner
  corner, and hover/click target the screen quadrant instead of the card rectangle
- [x] v0.1.0-beta.9 — the enum picker (`ChoiceScreen`) word-wraps each option explanation to the
  panel width (`TextWrap`, measured with the game font), so long entries such as *Keybind mode* and
  *Card sorting* stay inside the dark panel and the value rows start below the text
- [x] **v0.1.0 (stable, first supported release)** — the beta line above folded into one release:
  `/dsd` + right-shift settings UI (YACL, six categories: General, API, Stats Display, Block List,
  Leap, AutoFill), stats display (BYOK, party-finder auto-print + manual search), block list with
  auto kick, the Odin-style leap menu replacement with click messages and its master switch, and
  auto-fill. Verified with `./gradlew build` (58 suites / 538 tests) and an in-game playtest before
  tagging.
- [x] **v0.1.1** — the stats block ends with DSD's closing rule (`--------------------`, line 8), the
  `Show sample stats` button moved from General to the Stats Display page, the `Searching for ...`
  line is white and the `DSD> ` key-test line gets an aqua prefix (new `core/text/DsdLine`), the
  `ODIN` leap sort now uses Odin's real class priorities (BERSERK 0, TANK 1, ARCHER/HEALER/MAGE 2),
  and there is a new `DSD sort`: Odin's order with berserker and mage swapped when you are the
  archer. Verified with `./gradlew build` (59 suites / 550 tests).
- [x] **v0.2.0** — block list gets three kick modes (Off / Manual kick / Auto kick) plus descriptions for
  the kick-line options. Manual kick prints a clickable chat notice; clicking HERE sends the party-chat
  kick line (honouring Send kick line / Inform reason) and kicks 5 ticks later. Config schema v5 migrates
  the old `block.autoKick` boolean. Verified with `./gradlew clean build` (563 tests).
- [x] **v0.3.0** — seventh settings tab **QOL** with a collapsible
  feature group for the TPS lag detector: below 18 TPS for over 1 second sends
  `/pc DSD> Lag detected (TPS: <tps>, Ping: <ping ms>)` (resend default 5 s, sliders for threshold,
  fractional low duration 0.1–10.0 and resend; default on) through the second approved client mixin
  observing time-sync and ping/pong packets; silent outside Hypixel/party. Adds `/dsd tps` and
  `/dsd ping` manual status commands backed by always-on TPS/ping measurement. Fixed real
  play-state ping measurement, detailed UI tooltips, and capitalised `Lag detected`. Verified with
  `./gradlew clean build` (69 suites / 609 tests).

Known follow-ups: unify the Mojang UUID resolver used by `block/` and `stats/`;
extract the remaining keybind/command registration in `DsdMod` into `mc/` adapters; the client
gametest CI job (Linux + Xvfb) is not set up.
