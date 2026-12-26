# 龙冠诸国 1.4.0 · Forge 1.20.1 · 七国市集与行商

[地区贸易](../docs/dev/MARKETS-1.4.0.md) · [市集蓝图与调色板](../docs/dev/BOROUGHS-1.4.0.md) · [作息、游商与性能](../docs/dev/MARKET-LIFE-1.4.0.md) · [1.4.0 发行说明](../docs/releases/RELEASE-1.4.0.md) · [上一个正式版 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10)

本版面向 Minecraft 1.20.1、Forge 47.4.23 和 Java 17。复建正式版请检出 `v1.4.0`。新建默认主世界可启用 B 版市集。已有世界沿用已登记的蓝图与工地。请用独立实例和存档副本验证。农夫乐事是可选联动，编译无需安装。

Check out `v1.4.0` for this release. It targets Minecraft 1.20.1, Forge 47.4.23 and Java 17. A fresh Overworld uses the new market plans. Existing worlds retain their original layouts and unfinished construction orders. Use a separate instance and a copy of your save. Farmer's Delight is optional.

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

构建产物为 `.build/DragonholdKingdoms-1.4.0-forge-1.20.1.jar`。仓库根目录的 SHA256SUMS 对应本版正式附件。不会自动安装或打开世界。

The output is `.build/DragonholdKingdoms-1.4.0-forge-1.20.1.jar`. The root checksum list covers the 1.4.0 release assets. No installation or game launch takes place during compilation.

## 静态检查 / Static checks

普通回归不需要个人存档或旧版 JAR。拓境账本 26、司法账本 2、商业账本 9。拓境志协议 20，大陆图志协议 7，商铺通道 10、声望通道 7、王廷通道 4、对话通道 4、营建通道 5、民政通道 4、军务通道 4，私人交接账本写入第 2 版并兼容读取第 1 版。

The regular suite needs no old binaries or player saves. 1.4.0 uses frontier ledger 26, justice ledger 2, commercial ledger 9, frontier protocol 20, map protocol 7, shop protocol 10, accord protocol 7, royal protocol 4, parley protocol 4, build protocol 5, civic protocol 4 and military protocol 4. The handover journal reads editions 1 and 2 and writes edition 2. Match the client and server builds.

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

## 市集回归 / Market checks

在独立 Forge 实例运行 `python -B tests/p5/markets.py`。传入 `--delight` 可验证农夫乐事安装、卸载和重装。`--old` 与 `--prior` 分别使用 1.3.9 和 1.3.10 的正式 JAR 写出旧档并复验升级。`--baseline` 使用从 `1e51025` 构建的早期 1.4.0 JAR 复验商业账本 8 和拓境账本 25。图形验证使用 [Windows 私有桌面测试](../docs/dev/MARKET-LIFE-1.4.0.md)。合并门禁见 [check.yml](../.github/workflows/check.yml)。

Run `python -B tests/p5/markets.py` with an isolated Forge setup. Use `--delight` to test Farmer's Delight installation, removal and reinstallation. The `--old` and `--prior` options take the official 1.3.9 and 1.3.10 release JARs as save writers. Use `--baseline` with an earlier 1.4.0 build from `1e51025` to check the v8 market and v25 frontier. The optional Windows client probe uses a private desktop.

## 旧世界工具 / World upgrade kit

```powershell
python -B tools/package_upgrade.py
```

此命令生成同一份迁移压缩包，无需提供世界文件。解压后按照 README 操作。The ZIP is source only. It contains no player world or game files. See [the copy procedure](../docs/guides/P5-13-HISTORY.md) for requirements.

## 复建 1.4.0 整合包 / Rebuild the 1.4.0 starter

仅使用[公开 1.3.10 整合包](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.10/Dragonhold-Kingdoms-1.3.10-MC1.20.1-HMCL.zip)、[农夫乐事 1.3.4](https://modrinth.com/mod/farmers-delight/version/SiIpcZzM)和[三相飞龙方块版 2.1.0](https://github.com/kenny245/Triune-Wyverns/releases/tag/v2.1.0)作为打包输入。请将公开文件放入单独的输入目录。脚本校验文件散列，使用 nbtlib 2.0.4 更新新开局显示名和七国 14 处未生成村哨的蓝图编号。旧版王城、已生成区块和拓境账本原样保留。打包器不接受玩家世界。

Use the unmodified downloads linked above, including the **MC** edition of Triune Wyverns. Install nbtlib 2.0.4 in the packaging environment. The tool checks the input hashes and updates the title and 14 ungenerated sites in the public starter. It preserves existing chunks and never reads installed worlds.

```powershell
$inputs = Read-Host 'Directory containing the three public downloads'
$out = '.build/release'
python -B tools/package_hmcl.py "$inputs/Dragonhold-Kingdoms-1.3.10-MC1.20.1-HMCL.zip" .build/DragonholdKingdoms-1.4.0-forge-1.20.1.jar $out --delight "$inputs/FarmersDelight-1.20.1-1.3.4.jar" --wyverns "$inputs/TriuneWyverns-MC-2.1.0-forge-1.20.1.jar"
python -B tools/package_upgrade.py
Copy-Item -LiteralPath .build/DragonholdKingdoms-1.4.0-world-upgrade.zip,.build/DragonholdKingdoms-1.4.0-forge-1.20.1.jar,../SHA256SUMS -Destination $out
python -B tests/release_files.py $out
python -B tests/p5/issue22_runtime.py --hmcl "$out/Dragonhold-Kingdoms-1.4.0-MC1.20.1-HMCL.zip"
```

整套发布校验要求文件逐字节一致。编译器版本和压缩库不同会改变散列。无头检查读取公开地图及注册表。Windows 图形测试使用临时实例、私有桌面和测试角色，载入预建世界副本，启用包内模组和光影，使用独立的分辨率、视距和静音配置。加 `--tour` 巡检七村七哨。

Release checks require byte-identical artifacts. The optional Windows client test loads the verified pack on a private desktop with test-only video and sound settings. Use `--tour` to visit all 14 districts.

```powershell
python -B tests/p5/markets_client.py --hmcl "$out/Dragonhold-Kingdoms-1.4.0-MC1.20.1-HMCL.zip"
```
