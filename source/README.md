# 龙冠诸国 1.5.0 正式版 · Forge 1.20.1 · 王旗与龙骑

[开局选国与政体](../docs/dev/ACCESSION-1.5.0.md) · [实控区与建营](../docs/dev/DOMINION-1.5.0.md) · [军制、夺旗与护国龙](../docs/dev/WAR-1.5.0.md)

[1.5.0 发行说明](../docs/releases/RELEASE-1.5.0.md) · [地区贸易](../docs/dev/MARKETS-1.4.0.md) · [市集蓝图与调色板](../docs/dev/BOROUGHS-1.4.0.md) · [作息、游商与性能](../docs/dev/MARKET-LIFE-1.4.0.md) · [1.4.0 发行说明](../docs/releases/RELEASE-1.4.0.md) · [1.18.2 正式版 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10)

本版面向 Minecraft 1.20.1、Forge 47.4.23 和 Java 17。复建本版请检出 `v1.5.0`。新建默认主世界并启用结构生成可选择王国、政体、物资和风格。旧世界沿用原有账本和工地，不自动补发开局奖励。请用独立实例和存档副本验证。农夫乐事和冰火传说均为可选联动，编译无需安装。

Check out `v1.5.0` to build this release. It targets Minecraft 1.20.1, Forge 47.4.23 and Java 17. Create a fresh Overworld with structures enabled to choose a crown. Existing worlds keep their layouts and orders, with no retroactive grants. Use a separate instance and a copy of your save. Both Ice and Fire and Farmer's Delight are optional.

## 在干净环境中构建 / Clean build

保留 `.gitattributes` 规定的文件字节。编译时请保留已经提交的资源，不要先重画贴图。以下 PowerShell 命令在含 `build.py` 的目录内执行。

Run these commands from the directory containing `build.py`. Keep the checked-in resource bytes. No graphical client or save is required for compilation.

- Windows x64，Temurin 17.0.2 编译，目标 Java 17。CPython 3.14.0，zlib 1.3.1.zlib-ng。静态引用检查使用 JDK 17。
- Minecraft Java 1.20.1，Forge 47.4.23，MCP 1.20.1-20230612.114412。用合法安装生成游戏库、客户端补丁和映射。将 `MC_HOME` 指向有 `libraries` 与 `versions` 的游戏目录，将 `DK_INSTANCE` 设置为实际实例文件夹名。客户端文件为 `versions/<id>/<id>.jar`。若启动器使用继承式实例，可在独立构建目录按此布局提供原版客户端和库。
- Provide the client JAR under `versions/<id>/<id>.jar` and the libraries, Forge installer outputs and mappings under `libraries`. The manifest lists the exact relative paths and file hashes from the reference build. The build reads those files locally and downloads Tiny Remapper 0.10.4 from Fabric Maven on first use, checking its pinned SHA-256 before execution. Do not commit or redistribute the game files.
- Enter your local paths at the prompts. A different JDK, compressor or installer output can affect byte-for-byte comparisons. The reference build deliberately ignores unrelated JARs outside the manifest.

```powershell
$env:JAVA_HOME = Read-Host 'JDK 17 home'
$env:DK_JAVA17_HOME = Read-Host 'JDK 17 home'
$env:MC_HOME = Read-Host 'Minecraft root directory'
$env:DK_INSTANCE = Read-Host 'Instance folder name'
python -B build.py inputs
python -B build.py
Get-ChildItem -LiteralPath .build -File -Filter 'DragonholdKingdoms-*.jar' | Get-FileHash -Algorithm SHA256
```

构建产物为 `.build/DragonholdKingdoms-1.5.0-forge-1.20.1.jar`。仓库根目录的 SHA256SUMS 对应已发布的 1.5.0。不会自动安装或打开世界。

The output is `.build/DragonholdKingdoms-1.5.0-forge-1.20.1.jar`. The root checksum list covers the 1.5.0 release assets. No installation or game launch takes place during compilation.

## 静态检查 / Static checks

修改固定聚落蓝图的农田布局后，运行 `python -B art/streetmaps.py --crop-index` 重新生成 `crop_tiles.json`。`tests/p5/cities.py` 从打包蓝图复算并核对索引。索引只定位候选列，实际产能仍需现场耕地与作物或已保存的有效勘测记录。

After changing fixed settlement fields, regenerate `crop_tiles.json` with `python -B art/streetmaps.py --crop-index`. The city checks compare it with the packed plans. Production still requires live crops and farmland or a valid saved survey.

普通回归不需要个人存档或旧版 JAR。拓境账本 31、司法账本 2、商业账本 9。拓境志协议 22，大陆图志协议 8，商铺通道 10、声望通道 7、王廷通道 4、对话通道 4、营建通道 5、民政通道 4、军务通道 5，私人交接账本写入第 2 版并兼容读取第 1 版。

The regular suite needs no old binaries or player saves. 1.5.0 uses frontier ledger 31, justice ledger 2, commercial ledger 9, frontier protocol 22, map protocol 8, shop protocol 10, accord protocol 7, royal protocol 4, parley protocol 4, build protocol 5, civic protocol 4 and military protocol 5. The handover journal reads editions 1 and 2 and writes edition 2. Match the client and server builds.

```powershell
python -B tests/links.py
python -B tests/desks.py
python -B tests/keeper_archive.py
python -B tests/streets.py
python -B tests/rules.py
python -B tests/defence.py
python -B tests/economy.py
python -B tests/p5/bindings.py
python -B tests/p5/localization.py
python -B tests/p5/expansion.py
python -B tests/p5/cities.py
python -B tests/p5/people.py
python -B tests/p5/supply.py
python -B art/boroughs.py --geometry
```

上述命令检查重映射后的引用、商业账本升级与职业货架。复建与静态检查只需本地依赖，不需要个人存档。通用测试入口已适配 1.20.1，历史文档里绑定旧版本的世界与模组参数仍须按对应版本准备。详见[版本记录](../docs/releases/CHECKPOINTS.md)。

This command checks remapped references with ASM. Building and checking links require no player save. The shared Forge test harness now compiles on 1.20.1. Historical world inputs remain version-specific. See the [verification record](../docs/releases/CHECKPOINTS.md).

## Forge 回归 / Forge checks

```powershell
python -B tests/quiet.py compile
python -B tests/quiet.py reuse full
python -B tests/quiet.py reuse cityAssets
python -B tests/quiet.py reuse crownStores
```

## 王旗与龙骑 / Crowns and Dragon Knights

```powershell
python -B tests/p5/crowns.py
python -B tests/p5/crowns.py --ice
```

第二条命令在独立角色测试之后，依次复验纯模组和装有冰火传说的 Forge 环境。只需跑其中一条。冰火环境使用 Ice and Fire 2.1.13 beta 5 与 Citadel 2.6.3，校验值见 `ci_prepare.py`。图形测试另见[实机演练](../docs/dev/WAR-1.5.0.md)。

The `--ice` run checks both profiles. Install only the verified optional JARs in an isolated test instance. The separate Windows client tests use private desktops.

## 市集回归 / Market checks

在独立 Forge 实例运行 `python -B tests/p5/markets.py`。传入 `--delight` 可验证农夫乐事安装、卸载和重装。`--old` 与 `--prior` 分别使用 1.3.9 和 1.3.10 的正式 JAR 写出旧档并复验升级。`--baseline` 使用从 `1e51025` 构建的早期 1.4.0 JAR 复验商业账本 8 和拓境账本 25。使用 `--release` 另验正式 1.4.0 商业账本 9 与拓境账本 26，包括永久接管、旧仓暂存、重开及中途恢复。图形验证使用 [Windows 私有桌面测试](../docs/dev/MARKET-LIFE-1.4.0.md)。合并门禁见 [check.yml](../.github/workflows/check.yml)。

Run `python -B tests/p5/markets.py` with an isolated Forge setup. Use `--delight` to test Farmer's Delight installation, removal and reinstallation. The `--old` and `--prior` options take the official 1.3.9 and 1.3.10 release JARs as save writers. Use `--baseline` with an earlier 1.4.0 build from `1e51025` to check the v8 market and v25 frontier. Add `--release` with the official 1.4.0 JAR to test the v9 market, v26 frontier, inherited depots and interrupted handovers. The Windows client probe uses a private desktop.

## 旧世界工具 / World upgrade kit

```powershell
python -B tools/package_upgrade.py
```

此命令生成同一份迁移压缩包，无需提供世界文件。解压后按照 README 操作。The ZIP is source only. It contains no player world or game files. See [the copy procedure](../docs/guides/P5-13-HISTORY.md) for requirements.

## 1.5.0 整合包复建 / Rebuilding the HMCL pack

使用 [1.4.0 公开整合包](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.4.0/Dragonhold-Kingdoms-1.4.0-MC1.20.1-HMCL.zip) 作为输入。打包工具校验整个 ZIP 和每个文件的 SHA-256，保留公开开局中的 14 座市集和预建王城。无需读取玩家实例。使用参考构建环境，并为打包脚本安装 nbtlib 2.0.4。以下命令在 source 目录运行，输出到独立目录。

Use the official 1.4.0 HMCL ZIP. The tool verifies the pack and its contents before updating the public starter. It retains the castle and the 14 market layouts. Run these commands from source after building the JAR. Packaging also requires nbtlib 2.0.4.

```powershell
$inputZip = Read-Host 'Official 1.4.0 HMCL ZIP'
$out = New-Item -ItemType Directory -Path .build/release-150
python -B tools/package_upgrade.py
Copy-Item -LiteralPath .build/DragonholdKingdoms-1.5.0-forge-1.20.1.jar, .build/DragonholdKingdoms-1.5.0-world-upgrade.zip, ../SHA256SUMS -Destination $out
python -B tools/package_hmcl.py $inputZip .build/DragonholdKingdoms-1.5.0-forge-1.20.1.jar $out
python -B tests/release_files.py $out
```

可在隔离的 Windows Forge 环境使用 `python -B tests/p5/markets_client.py --hmcl <ZIP>` 检查预建地图，追加 `--founding` 验证同一套模组下的新建世界、选国和重新进入。使用仓库 SHA256SUMS 对应的客户端构建，测试只运行在私有桌面。

For the optional Windows client check, pass the verified 1.5.0 pack to tests/p5/markets_client.py with --hmcl. Add --founding to create a new world with the same components and verify coronation and reload. Use the release JAR matching SHA256SUMS in an isolated instance.
