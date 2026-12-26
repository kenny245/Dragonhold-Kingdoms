# 龙冠诸国 1.3.10 · Forge 1.20.1 适配版 / Forge 1.20.1 port

[双版本下载 / Downloads](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10) · [主线 1.18.2 / Mainline](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.10/source) · [SHA-256](../SHA256SUMS) · [交易](../docs/guides/P5-COMMERCE.md) · [升级与回退](../docs/guides/P5-13-HISTORY.md) · [MITNC-1.0](LICENSE)

本分支构建 1.20.1 适配版。检出标签 `v1.3.10-forge-1.20.1` 即可取得本版源码。GitHub 自动生成的 `v1.3.10` 源码包对应 1.18.2 主线。两版共享商业账 7、拓境账 24 及人物、农业、营建和军事规则。1.20.1 在地形装饰阶段通过方块实体数据初始化招牌和集市告示。

This branch builds the 1.20.1 port. Use the port commit linked from the release to rebuild this JAR. The automatic source archive for `v1.3.10` tracks the 1.18.2 mainline. Both builds use market edition 7, frontier edition 24 and the same population, production, government and campaign rules. Town generation on 1.20.1 initializes signs through block entity data.

[众生 · 游玩 / Play](../docs/guides/P5-PLAY.md) · [本版验证 / Release checks](../docs/releases/RELEASE-1.3.10.md) · [生产与物流](../docs/guides/P5-RETURN.md) · [营建](../docs/guides/P5-COURT.md) · [军务](../docs/guides/P5-ARMY.md) · [诊断](../docs/guides/P5-DIAGNOSTICS.md) · [迁移与回退 / Migration](../docs/guides/P5-13-HISTORY.md)

## 在干净环境中构建 / Clean build

检出发布说明所链接的适配版提交，保留 `.gitattributes` 规定的文件字节。编译时请保留已经提交的资源，不要先重画贴图。以下 PowerShell 命令在含 `build.py` 的目录内执行。

Check out the port commit linked from the release. Run these commands from the directory containing `build.py`. Keep the checked-in resource bytes. No graphical client or save is required for compilation.

- Windows x64，Microsoft OpenJDK 21.0.9+10 LTS 编译，目标 Java 17。CPython 3.14.0，zlib 1.3.1.zlib-ng。静态引用检查使用 JDK 17。
- Minecraft Java 1.20.1，Forge 47.4.23，MCP 1.20.1-20230612.114412。用合法安装生成游戏库、客户端补丁和映射。将 `MC_HOME` 指向有 `libraries` 与 `versions` 的游戏目录，将 `DK_INSTANCE` 设置为实际实例文件夹名。客户端文件为 `versions/<id>/<id>.jar`。若启动器使用继承式实例，可在独立构建目录按此布局提供原版客户端和库。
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

2026-12-26 覆盖更新的 1.3.10 正式包按上述 Windows 环境构建。GitHub Actions 在 Ubuntu 24.04 上用 JDK 17 验证，编译器和压缩库差异可能导致 CI 产物与发布包的字节不同。以下校验示例用于在 `source/.build` 中核对从发布页下载的 JAR。构建不会自动安装模组或打开世界。标准开局无需模板。

The December 26, 2026 refresh of 1.3.10 was built on Windows with the toolchain above. GitHub Actions verifies the code on Ubuntu 24.04 with JDK 17. Its artifacts may differ in byte content. The checksum example below verifies the downloaded release JAR in `source/.build`. Building leaves your instance and worlds untouched.

```powershell
$jar = '.\.build\DragonholdKingdoms-1.3.10-forge-1.20.1.jar'
$file = Split-Path -Leaf $jar
$expected = ((Get-Content -LiteralPath ../SHA256SUMS | Where-Object { $_.EndsWith("  $file") }) -split '\s+')[0]
if ((Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash -ne $expected) { throw 'JAR mismatch' }
```

## 静态检查 / Static checks

普通回归不需要个人存档或旧版 JAR。拓境账本 24、司法账本 2、商业账本 7。拓境志协议 19，大陆图志协议 6，商铺通道 8、声望通道 7、王廷通道 4、对话通道 4、营建通道 5、民政通道 4、军务通道 4，私人交接账本写入第 2 版并兼容读取第 1 版。

The regular suite needs no old binaries or player saves. 1.3.10 uses frontier ledger 24, justice ledger 2, commercial ledger 7, frontier protocol 19, map protocol 6, shop protocol 8, accord protocol 7, royal protocol 4, parley protocol 4, build protocol 5, civic protocol 4 and military protocol 4. The handover journal reads editions 1 and 2 and writes edition 2. Match the client and server builds.

```powershell
python -B tests/links.py
python -B tests/desks.py
python -B tests/keeper_archive.py
python -B tests/streets.py
python -B tests/rules.py
python -B tests/defence.py
python -B tests/economy.py
```

上述命令检查重映射后的引用、商业账本升级与职业货架。复建与静态检查只需本地依赖，不需要个人存档。其余主线游戏场景和历史文档保留用于对照，其中的 1.18.2 运行指令只适用于主线。详见[版本记录](../docs/releases/CHECKPOINTS.md)。

This command checks remapped references with ASM. Building and checking links require no player save. The historical gameplay fixtures still target 1.18.2. Run those scenarios on the mainline only. See the [verification record](../docs/releases/CHECKPOINTS.md).

## 旧世界工具 / World upgrade kit

```powershell
python -B tools/package_upgrade.py
```

此命令生成同一份迁移压缩包，无需提供世界文件。解压后按照 README 操作。The ZIP is source only. It contains no player world or game files. See [the copy procedure](../docs/guides/P5-13-HISTORY.md) for requirements.
