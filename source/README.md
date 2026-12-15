# 龙冠诸国 · 从源码复建 / Rebuilding Dragonhold Kingdoms

本分支整合 [P2.5-D · 世界兼容](P25.md) 与 [P3-CP8 · 王冠与封臣](P3.md)。最新的测试场景及存档注意事项见[整合修复记录](INTEGRATION.md)。当前源码产物的文件名取自 `build.py` 的 VERSION。下方正式版校验值仅用于 1.2.2。

This branch combines [P2.5-D world compatibility](P25.md) with [P3-CP8](P3.md). See the [integration checks](INTEGRATION.md). The starter is optional. The release checksums apply only to the stable release.

## 跨分支升级 / Upgrading the two development builds

可选的升级对照需要 [P2.5-D](https://github.com/kenny245/Dragonhold-Kingdoms/commit/668e7ce046fc75f33483b7ad5c406f5e91eae321) 和 [P3-CP8](https://github.com/kenny245/Dragonhold-Kingdoms/commit/31881b6bf0f3a5056b19036af23d4bc785b56e8e) 两份原包。各自在独立目录复建后，按下方流程构建本版并执行。测试脚本核对包的 SHA-256，再让旧版写入临时测试世界。新版只运行在副本上。

The optional upgrade comparison takes the original P2.5-D and P3-CP8 JARs. It verifies both checksums, creates its own worlds, and upgrades only copies. No player saves are needed.

```powershell
$compat = Read-Host 'P2.5-D JAR'
$crown = Read-Host 'P3-CP8 JAR'
python -B tests/branch_upgrade.py $compat $crown
```

## P3 验收入口 / Crown and vassal checks

在下方构建环境中先运行 `python -B build.py inputs` 和 `python -B build.py`。旧档验证只用临时世界。每次修改源码或测试后先重新编译测试。图形客户端请按 [P3 操作说明](P3.md) 在独立世界副本里复核。

After building, run the checks below in order. The optional comparison accepts only the unmodified stable 1.2.2 JAR. It creates its own temporary worlds.

```powershell
python -B tests/links.py
python -B tests/rules.py
python -B tests/defence.py
python -B tests/scale.py
python -B tests/quiet.py compile
foreach ($scene in 'royals','ownerOrders','crownLand','crownTax','crownWrits','crownReview','crownService','throne','regicide','crownPlayer','yielding','atlas','scale') {
    python -B tests/quiet.py reuse $scene
    if ($LASTEXITCODE) { throw "Failed $scene" }
}
```

- `rules.py` 包含正常经营和密集任免两组 20,000 轮对照。`defence.py` 复跑固定直辖的 236 组旧对照，再比较启用分封时的实勘城防。
- `quiet.py` 使用真实 Forge GameTestServer。仅受控的 `ownerOrders`、`crown*` 和 `world*` 进程在临时测试包中模拟整合服主人。`throne` 依次启动四个进程。`atlas` 构造满额图志，`scale` 实写并读回 SavedData，均不代表同时加载 32 个实体城镇。
- `scale.py` 可选传入旧 JAR，交替起五对独立 Java 进程。每次热身 4,000 轮，测试 20,000 轮，每 100 轮取一次均值，排除序列化和文件写入。报告五次中位数及五次批均值 P95 的中位数。
- `upgrade.py` 在同样的 Forge 测试环境中测两版文件大小，再用旧包写四个世界，给副本换当前包，复核换旗货物、工地保护、固定户籍和移民伤亡。无需也不接受个人世界路径。

```powershell
$baseline = Read-Host 'Full path to the original 1.2.2 JAR (optional)'
python -B tests/scale.py $baseline
python -B tests/upgrade.py $baseline
```

### CP8 完整场景清单 / Full CP8 matrix

在以上 P3 命令之外，可单独复跑下列基础与联动场景。若先前的结果已保留，重复运行同名场景会刷新本地验收日志。各组均会新建临时世界。最后一组需要下文列出的可选模组。

These additional runs cover the original gameplay and stop/start fixtures. The final group needs the optional mod set.

```powershell
foreach ($scene in 'full','border','types','walls','crew','cargo','routes','towns','claims','notices','netherBorder','auditSites','loss','capitalTravel','capitalFresh','capitalBeds') {
    python -B tests/quiet.py reuse $scene
    if ($LASTEXITCODE) { throw "Failed $scene" }
}
python -B tests/quiet.py reuse books sites settlement townRestart netherHomes crewRestart cargoRestart claimsRestart editWave
if ($LASTEXITCODE) { throw "Failed a restart group" }
foreach ($scene in 'full','border','royals','crownLand','crownWrits','crownService','regicide','crownPlayer','crownTax','yielding','loss','walls','netherBorder','ownerOrders','cargo','crew','claims','notices','towns') {
    python -B tests/quiet.py reuse $scene ice
    if ($LASTEXITCODE) { throw "Failed $scene with Ice and Fire" }
}
```

[检查点记录 / Checkpoints](CHECKPOINTS.md) · [构建输入 / Locked inputs](build-inputs.json) · [MIT](LICENSE)

## 1.2.2 · 正式版 / Stable release

[下载 1.2.2 / Download](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.2) · [SHA-256](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.2.2/SHA256SUMS) · [验收记录 / Results](CHECKPOINTS.md)

本版从 CP8-Fix3 直接发布。游戏规则和存档格式保持不变，测试仅维护当版。与该检查点比较，成品中只有 `META-INF/MANIFEST.MF` 和 `META-INF/mods.toml` 的版本号变化。沿用拓境账本格式 5 和拓境志协议 2。旧版程序无法读取新账本，回退时请恢复完整的旧世界副本。

The release uses the CP8-Fix3 runtime and resources. The active tests now run against this release alone. Only the two embedded version strings change. Frontier ledger edition 5 and atlas protocol 2 carry over from the checkpoint. Keep a complete pre-upgrade world for rollback.

按下方说明在全新目录构建 JAR。在公开仓库根目录的空白检出中运行以下命令生成新境模板，核对两个发行文件。命令只在文件不存在时生成模板。

After building in `source/`, run the following from the root of a fresh public checkout. The starter generator refuses to overwrite an existing ZIP. The two hashes should match the entries in `SHA256SUMS`.

```powershell
python -B make_starter.py
Get-FileHash -Algorithm SHA256 -LiteralPath '.\source\.build\DragonholdKingdoms-1.2.2-forge-1.18.2.jar', '.\Northwind-Starter-1.2.2.zip'
Get-Content -LiteralPath .\SHA256SUMS
```

## 范围与许可 / Scope and license

本目录包含模组运行代码、Mixin、客户端、全部打包资源、原创美术与建筑生成脚本、数值勘测输入、构建工具和回归测试。项目作者发布的这些原创内容均采用 MIT 许可。地图输入为数值数组，`people.txt` 是 84 名游戏村民的外观索引。这里不包含真实玩家世界、登录信息、Minecraft 本体、第三方模组或启动器缓存。

The MIT license covers this project's original code, tests, build tools, resource generators, authored assets and documentation. Third-party works retain their own licenses. The numerical terrain inputs contain no player saves. The 84 identifiers in `people.txt` identify villager entities. Obtain Minecraft, Forge and optional mods separately.

为逐字节重现历史成品，CP0 原样保留了 1.2.1 内部的历史声明。作者对本次公开的原创内容明确授予 MIT 许可，历史包内的旧声明不限制这份授权。
CP0 preserves the historical metadata of the original 1.2.1 binary for verification. The MIT grant for the original project materials published here applies despite the earlier notice in that snapshot.

## 在干净环境中构建 / Clean build

用对应标签新建检出，保留 `.gitattributes` 规定的文件字节。编译时请保留已经提交的资源，不要先重画贴图。以下 PowerShell 命令在含 `build.py` 的目录内执行。

Use a fresh checkout of the selected tag. Run these commands from the directory containing `build.py`. Keep the checked-in resource bytes. No graphical client or save is required for compilation.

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

输出目录为 `.build`。按 CHECKPOINTS.md 的文件名和 SHA-256 核验。构建脚本不会安装成品或写入存档。
Compare the output in `.build` to the named checkpoint. Use a fresh directory per checkpoint. Building does not install the mod.

## 只验证当前版本 / Current release checks

当前维护 1.2.2。构建、规则推演和 Forge 验收都只使用当前源码或本次构建的 JAR。历史标签供审查和追溯。原有跨版本对照命令已经退役，现有回归不需要下载其他版本。

All active checks use the current checkout and its own JAR. Source tags document earlier decisions. No earlier release, checkpoint binary or personal save is required.

### 构建与推演 / Build and simulation

```powershell
python -B tests/links.py
python -B tests/rules.py
python -B tests/defence.py
```

- `links.py` 核对打包后的代码引用。加 `installed` 可检查已安装的同名正式包。
- `rules.py` 检查司法、经济、施工、结算与存读一致性。`tests/logic/sieges/` 仅保存铁石鸣坡和赫日枫泉两场战役结算前的模拟参数，查验目标是当前逻辑。两组输入均不含玩家世界或可执行代码。
- `defence.py` 直接加载本次构建的 JAR，固定已勘验且二期完工的城镇，仅改变后续建设计划。对比征调、民心与攻守结局，再检查已建成和远方城镇。

The two small siege fixtures contain deterministic economic and battle inputs. The rule suite tests only the current implementation. The defense replay uses the current JAR to compare different planned ranks at a surveyed farm, with completed and remote towns as controls.

### 服务端无头验证 / Headless Forge

在 Windows 上使用本地可信 Forge 实例的启动参数和依赖。测试在临时世界运行，测试类仅注入模组的临时副本。首次运行或构建、测试源码变更后，第一条命令请省略 `reuse`。任选后续场景单独执行。默认不会打开客户端。

Use a trusted local Forge instance with its BootstrapLauncher configuration. The harness injects test classes into a disposable copy. Run the first command without `reuse` after changing the mod or tests. Subsequent cases can run individually. No graphical client is launched.

```powershell
python -B tests/quiet.py
python -B tests/quiet.py reuse border
python -B tests/quiet.py reuse types
python -B tests/quiet.py reuse loss
python -B tests/quiet.py reuse cargo
python -B tests/quiet.py reuse crew
python -B tests/quiet.py reuse towns
python -B tests/quiet.py reuse walls
python -B tests/quiet.py reuse claims
python -B tests/quiet.py reuse auditSites
python -B tests/quiet.py reuse notices
python -B tests/quiet.py reuse ownerOrders
```

| 场景 / Scenario | 核对内容 / Coverage |
| --- | --- |
| `capitalFresh` · `capitalBeds` · `capitalTravel` | 固定据点、床位和离城居民 · Households, beds and travelling residents |
| `netherBorder` · `routes` | 跨维度住户与工人路线 · Cross-dimensional losses and worker routes |
| `books` · `sites` | 损坏账本原件和异常工序隔离 · Preserve unreadable records and isolate broken work |
| `settlement` · `cargoRestart` · `crewRestart` | 战损、交货与随行人员重启 · Persist casualties, handovers and rosters |
| `townRestart` · `netherHomes` | 停工复建与跨维度补户 · Resume construction and refill a confirmed vacancy |
| `claimsRestart` · `editWave` | 高密度地块保护与撤销 · Recheck dense edits across restarts |

多次启动的场景仍使用同一版本。`books` 故意构造错误输入，需要核对进程退出后原件字节。`ownerOrders` 仅在临时模组内模拟世界主人。冰火联动需要 Ice and Fire 2.1.13 和 Citadel 1.11.3。本地如有 Dragonhold Ward、绯契，测试也会加载。可对照 `build-inputs.json` 中的 `optionalTestMods`。

Restart scenarios keep the same version throughout. The ledger tests deliberately introduce malformed data. The host role is simulated only in the owner fixture. Ice and Fire and Citadel are optional. The integration harness also loads Dragonhold Ward and Higan if present.

```powershell
python -B tests/quiet.py reuse ice
python -B tests/quiet.py reuse border ice
python -B tests/quiet.py reuse walls ice
python -B tests/quiet.py reuse netherBorder ice
```

## 资源与恢复 / Assets and recovery

`art/` 内的生成器可在独立目录用 Pillow、NumPy 和 SciPy 运行。直接构建使用已纳入版本管理的资源。更换模组前请退出游戏，备份整个世界。需要回退时使用此前保留的完整世界和对应程序。

The generators in `art/` are optional. Normal builds use the tracked resources. Close Minecraft and copy the entire world before switching versions. A rollback requires a previous copy of both the world and its matching mod.
