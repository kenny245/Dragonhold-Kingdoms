# 龙冠诸国 1.3.10 · 从源码复建 / Rebuilding release 1.3.10

[P4.5 复核](../docs/dev/P45.md) · [P4 验收记录](../docs/dev/P4-ACCEPTANCE.md) · [第一次远行](../docs/guides/P4-PLAY.md) · [检查点](../docs/dev/P4.md) · [P4 迁移](../docs/guides/P4-MIGRATION.md) · [七国与腹地](../docs/guides/P4-CITIES.md) · [交易和恢复](../docs/guides/P4-MARKET.md) · [边镇](../docs/guides/P4-BORDER.md) · [王廷](../docs/guides/DYNASTIES.md) · [图形试验](tests/visits/README.md) · [MITNC-1.0](LICENSE)

这里维护 **Forge 1.18.2 的 1.3.10**。请从 [v1.4.0](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.4.0/source) 构建 1.20.1 正式版，从 [forge-1.20.1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1/source) 参与后续开发。

This branch builds **1.3.10 for Forge 1.18.2**. For Forge 1.20.1 use the [v1.4.0 source](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.4.0/source) or the [development branch](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1/source).

本目录对应[正式版 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10)。正式包用仓库根目录的 [SHA256SUMS](../SHA256SUMS) 校验。[版本记录](../docs/releases/CHECKPOINTS.md)保留各历史包的复核信息。

Use tag `v1.3.10` and [SHA256SUMS](../SHA256SUMS) for the published JAR. The P4 and P4.5 checksums refer to their historical candidates. See [release history](../docs/releases/CHECKPOINTS.md) for the comparison.

[众生 · 游玩 / Play](../docs/guides/P5-PLAY.md) · [本版验证 / Release checks](../docs/releases/RELEASE-1.3.10.md) · [生产与物流](../docs/guides/P5-RETURN.md) · [营建](../docs/guides/P5-COURT.md) · [军务](../docs/guides/P5-ARMY.md) · [诊断](../docs/guides/P5-DIAGNOSTICS.md) · [迁移与回退 / Migration](../docs/guides/P5-13-HISTORY.md)

## 在干净环境中构建 / Clean build

检出 `v1.3.10`，保留 `.gitattributes` 规定的文件字节。编译时请保留已经提交的资源，不要先重画贴图。以下 PowerShell 命令在含 `build.py` 的目录内执行。

Use a fresh checkout of `v1.3.10`. Run these commands from the directory containing `build.py`. Keep the checked-in resource bytes. No graphical client or save is required for compilation.

- Windows x64，Microsoft OpenJDK 21.0.9+10 LTS 编译，目标 Java 17。CPython 3.14.0，zlib 1.3.1.zlib-ng。无头游戏测试另用 Temurin 17.0.2+8。
- Minecraft Java 1.18.2，Forge 40.3.12，MCP 1.18.2-20220404.173914。用合法安装生成游戏库、客户端补丁和映射。将 `MC_HOME` 指向有 `libraries` 与 `versions` 的游戏目录，将 `DK_INSTANCE` 设置为实际实例文件夹名。客户端文件为 `versions/<id>/<id>.jar`。若启动器使用继承式实例，可在独立构建目录按此布局提供原版客户端和库。
- Provide the client JAR under `versions/<id>/<id>.jar` and the libraries, Forge installer outputs and mappings under `libraries`. The manifest lists the exact relative paths and file hashes from the reference build. The build reads those files locally and downloads Tiny Remapper 0.10.4 from Fabric Maven on first use, checking its pinned SHA-256 before execution. Do not commit or redistribute the game files.
- Enter your local paths at the prompts. A different JDK, compressor or installer output can affect byte-for-byte comparisons. The reference build deliberately ignores unrelated JARs outside the manifest.

```powershell
$env:JAVA_HOME = Read-Host 'JDK 21 home'
$env:DK_JAVA17_HOME = Read-Host 'JDK 17 home'
$env:MC_HOME = Read-Host 'Minecraft root directory'
$env:DK_INSTANCE = Read-Host 'Instance folder name'
python -B build.py inputs
python -B build.py
Get-ChildItem -LiteralPath .build -File -Filter 'DragonholdKingdoms-*.jar' | Get-FileHash -Algorithm SHA256
```

2026-12-26 覆盖更新的 1.3.10 正式包按上述 Windows 环境构建。GitHub Actions 在 Ubuntu 24.04 上用 JDK 17 验证，编译器和压缩库差异可能导致 CI 产物与发布包的字节不同。以下校验示例用于在 `source/.build` 中核对从发布页下载的 JAR。构建不会自动安装模组或打开世界。标准开局无需模板。根目录的 `make_starter.py` 仅在复验早期新境时提供世界设置和空白标记。

The December 26, 2026 refresh of 1.3.10 was built on Windows with the toolchain above. GitHub Actions verifies the code on Ubuntu 24.04 with JDK 17. Its artifacts may differ in byte content. The checksum example below verifies the downloaded release JAR in `source/.build`. Building leaves your instance and worlds untouched. The legacy starter fixture uses `make_starter.py` from the repository root.

```powershell
$jar = '.\.build\DragonholdKingdoms-1.3.10-forge-1.18.2.jar'
$file = Split-Path -Leaf $jar
$expected = ((Get-Content -LiteralPath ../SHA256SUMS | Where-Object { $_.EndsWith("  $file") }) -split '\s+')[0]
if ((Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash -ne $expected) { throw 'JAR mismatch' }
```

## 复验入口 / Repeating the checks

普通回归不需要个人存档或旧版 JAR。下文两组升级对照需要旧包，全部使用临时世界。拓境账本 24、司法账本 2、商业账本 7。拓境志协议 19，大陆图志协议 6，商铺通道 8、声望通道 7、王廷通道 4、对话通道 4、营建通道 5、民政通道 4、军务通道 4，私人交接账本写入第 2 版并兼容读取第 1 版。回退时同时恢复原版程序与升级前的完整世界。

The regular suite needs no old binaries or player saves. Only the optional upgrade comparisons require earlier builds. They create their own worlds. 1.3.10 uses frontier ledger 24, justice ledger 2, commercial ledger 7, frontier protocol 19, map protocol 6, shop protocol 8, accord protocol 7, royal protocol 4, parley protocol 4, build protocol 5, civic protocol 4 and military protocol 4. The handover journal reads editions 1 and 2 and writes edition 2. Match the client and server builds.

### 构建与推演 / Build and simulation

```powershell
python -B tests/links.py
python -B tests/keeper_archive.py
python -B tests/rules.py
python -B tests/defence.py
python -B tests/economy.py
python -B tests/streets.py
python -B tests/desks.py
python -B tests/visits/inventory.py --complete
```

- `links.py` 核对打包后的代码引用。加 `installed` 可检查已安装的同名正式包。
- `rules.py` 检查司法、经济、施工、王廷、结算与存读一致性，包含两组 20,000 轮推演。`tests/logic/sieges/` 仅保存铁石鸣坡和赫日枫泉两场战役结算前的模拟参数，查验目标是当前逻辑。两组输入均不含玩家世界或可执行代码。
- `defence.py` 直接加载本次构建的 JAR，固定已勘验且二期完工的城镇，仅改变后续建设计划。对比征调、民心与攻守结局，再检查已建成和远方城镇。包含直辖 236 组、自治 239 组。

The two small siege fixtures contain deterministic economic and battle inputs. The rule suite tests only the current implementation. The defense replay uses the current JAR to compare different planned ranks at a surveyed farm, with completed and remote towns as controls.

### 无头 Forge / Headless Forge

在 Windows 上使用本地可信 Forge 实例的启动参数和依赖。测试在临时世界运行，测试类仅注入模组的临时副本。首次运行或构建、测试源码变更后，第一条命令请省略 `reuse`。任选后续场景单独执行。默认不会打开客户端。

Use a trusted local Forge instance with its BootstrapLauncher configuration. The harness injects test classes into a disposable copy. Run the first command without `reuse` after changing the mod or tests. Subsequent cases can run individually. No graphical client is launched.

```powershell
python -B tests/quiet.py compile
if ($LASTEXITCODE) { throw 'Test compilation failed' }
$env:DK_TEST_SEED = '42'
python -B tests/quiet.py reuse northwind random starter adoptionCut
if ($LASTEXITCODE) { throw 'New world or interrupted enrollment failed' }
$env:DK_TEST_SEED = '-5377699103830758403'
python -B tests/quiet.py reuse remoteAdoption
if ($LASTEXITCODE) { throw 'Old world departure failed' }
foreach ($scene in 'royals','ownerOrders','crownLand','crownTax','crownWrits','crownReview','crownService','throne','regicide','crownPlayer','yielding','atlas','scale') {
    python -B tests/quiet.py reuse $scene
    if ($LASTEXITCODE) { throw "Failed $scene" }
}
```

- `northwind` 新建推荐世界，`random` 用指定种子，`starter` 复核早期模板。`adoptionCut` 检查接入中断恢复，`remoteAdoption` 检查旧地外的橙旗首发。地形模组和其他设置的复验命令见 [P2.5](../docs/dev/P25.md) 与[整合记录](../docs/dev/INTEGRATION.md)。
- `quiet.py` 在真实 Forge GameTestServer 的临时副本里运行。只有 `ownerOrders`、`crown*` 和 `world*` 场景模拟房主。`throne` 连续启动四次。`atlas` 构造满额图志，`scale` 实写并读回 SavedData。两者均不代表同时加载 32 个实体城镇。
- `books` 故意构造错误输入，进程退出后核对原件字节。冰火联动使用 Ice and Fire 2.1.13 与 Citadel 1.11.3。本地如有 Dragonhold Ward、绯契，测试也会加载。可对照 `build-inputs.json` 中的 `optionalTestMods`。

The sequence covers Northwind, seed 42, the original starter, interrupted opt-in, distant settlement and the court. A fresh process opens each saved stage. The test harness simulates the integrated host only in selected fixtures. See [P2.5](../docs/dev/P25.md) and [integration checks](../docs/dev/INTEGRATION.md) for terrain combinations. Ice and Fire and Citadel are optional. The integration harness also loads Dragonhold Ward and Higan if present.

| 场景 / Scenario | 核对内容 / Coverage |
| --- | --- |
| `capitalFresh` · `capitalBeds` · `capitalTravel` | 固定据点、床位和离城居民 · Households, beds and travelling residents |
| `netherBorder` · `routes` | 跨维度住户与工人路线 · Cross-dimensional losses and worker routes |
| `books` · `sites` | 损坏账本原件和异常工序隔离 · Preserve unreadable records and isolate broken work |
| `settlement` · `cargoRestart` · `crewRestart` | 战损、交货与随行人员重启 · Persist casualties, handovers and rosters |
| `townRestart` · `netherHomes` | 停工复建与跨维度补户 · Resume construction and refill a confirmed vacancy |
| `claimsRestart` · `editWave` | 高密度地块保护与撤销 · Recheck dense edits across restarts |

### 补充回归 / Additional scenarios

可单独复跑下列基础与联动场景。若先前的结果已保留，重复运行同名场景会刷新本地验收日志。各组均会新建临时世界。最后一组需要上文列出的可选模组。

These additional runs cover the original gameplay and stop/start fixtures. The final group needs the optional mod set.

```powershell
foreach ($scene in 'full','border','types','walls','crew','cargo','routes','towns','claims','notices','netherBorder','auditSites','loss','capitalTravel','capitalFresh','capitalBeds') {
    python -B tests/quiet.py reuse $scene
    if ($LASTEXITCODE) { throw "Failed $scene" }
}
python -B tests/quiet.py reuse books sites settlement townRestart netherHomes crewRestart cargoRestart claimsRestart editWave
if ($LASTEXITCODE) { throw "Failed a restart group" }
foreach ($scene in 'full','border','royals','crownLand','crownWrits','crownService','regicide','crownPlayer','crownTax','yielding','loss','walls','netherBorder','ownerOrders','cargo','crew','claims','notices','towns','crownReview') {
    python -B tests/quiet.py reuse $scene ice
    if ($LASTEXITCODE) { throw "Failed $scene with Ice and Fire" }
}
```

## 1.2.2 升级与规模对照 / Previous release and scale

`tests/scale.py` 可单独运行。传入 [1.2.2 原包](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.2) 后交替启动五对 Java 进程。每份热身 4,000 轮，测试 20,000 轮，按 100 轮的批次取均值，排除序列化和写盘。报告五次中位数及五次批均值 P95 的中位数。`tests/upgrade.py` 另测两版文件大小，再在旧版创建四个世界，用新版读取副本，核对换旗货物、工地保护、固定户籍和移民伤亡。

The optional comparison verifies the 1.2.2 JAR by SHA-256. To measure only the current implementation, run `tests/scale.py` with no argument. The upgrade script measures saved data and checks four separate upgrades on copies.

```powershell
$baseline = Read-Host 'Full path to the original 1.2.2 JAR'
python -B tests/scale.py $baseline
python -B tests/upgrade.py $baseline
```

## 跨分支升级 / Upgrading the two development builds

可选的升级对照需要 [P2.5-D](https://github.com/kenny245/Dragonhold-Kingdoms/commit/668e7ce046fc75f33483b7ad5c406f5e91eae321) 和 [P3-CP8](https://github.com/kenny245/Dragonhold-Kingdoms/commit/31881b6bf0f3a5056b19036af23d4bc785b56e8e) 两份原包。在独立目录复建两个旧包。构建好本版后按下列命令执行。测试脚本核对包的 SHA-256，再让旧版写入临时测试世界。新版只运行在副本上。

The optional upgrade comparison takes the original P2.5-D and P3-CP8 JARs. It verifies both checksums, creates its own worlds, and upgrades only copies. No player saves are needed.

```powershell
$compat = Read-Host 'P2.5-D JAR'
$crown = Read-Host 'P3-CP8 JAR'
python -B tests/branch_upgrade.py $compat $crown
```

## 范围与许可 / Scope and license

本目录包含模组运行代码、Mixin、客户端、全部打包资源、原创美术与建筑生成脚本、数值勘测输入、构建工具和回归测试。项目作者发布的这些原创内容均采用 MITNC-1.0 许可。地图输入为数值数组，`people.txt` 是 84 名游戏村民的外观索引。这里不包含真实玩家世界、登录信息、Minecraft 本体、第三方模组或启动器缓存。

The MITNC-1.0 license covers this project's original code, tests, build tools, resource generators, authored assets and documentation. Third-party works retain their own licenses. The numerical terrain inputs contain no player saves. The 84 identifiers in `people.txt` identify villager entities. Obtain Minecraft, Forge and optional mods separately.

为逐字节重现历史成品，CP0 原样保留了 1.2.1 内部的历史声明。作者对本次公开的原创内容明确授予 MITNC-1.0 许可，历史包内的旧声明不限制这份授权。
CP0 preserves the historical metadata of the original 1.2.1 binary for verification. The MITNC-1.0 grant for the original project materials published here applies despite the earlier notice in that snapshot.

## 资源与恢复 / Assets and recovery

`art/` 内的生成器可在独立目录用 Pillow、NumPy 和 SciPy 运行。直接构建使用已纳入版本管理的资源。更换模组前请退出游戏，备份整个世界。需要回退时使用此前保留的完整世界和对应程序。

The generators in `art/` are optional. Normal builds use the tracked resources. Close Minecraft and copy the entire world before switching versions. A rollback requires a previous copy of both the world and its matching mod.

## 旧世界工具 / World upgrade kit

```powershell
python -B tools/package_upgrade.py
```

此命令生成同一份迁移压缩包，无需提供世界文件。解压后按照 README 操作。The ZIP is source only. It contains no player world or game files. See [the copy procedure](../docs/guides/P5-13-HISTORY.md) for requirements.
