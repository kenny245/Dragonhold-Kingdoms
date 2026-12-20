# 众生 · P5 / Living Realms · Forge 1.20.1

本地开发构建 `1.2.53-p5-dev`，对应 [试玩指南](P5-PLAY.md) 和 [整合验收记录](P5-ACCEPTANCE.md)。使用 JDK 21 编译为 Java 17，先配置本版本的 `JAVA_HOME`、`DK_JAVA17_HOME`、`MC_HOME` 和 `DK_INSTANCE`。在此目录依次执行以下命令。

```powershell
python -B build.py inputs
python -B build.py
python -B tests/links.py
```

输出位于 `.build/DragonholdKingdoms-1.2.53-p5-dev-forge-1.20.1.jar`。商业档为第 6 版，商店协议 6，拓境账 21。构建不会自动安装。下文保留 1.2.53 正式版的依赖来源和旧流程，旧下载按钮、旧文件名与 SHA256SUMS 只对应正式基线。

For P5, use the commands above with the matching game libraries and instance. Do not share a build directory between Minecraft versions. Use [the P5 migration steps](P5-PLAY.md#english-quick-start) before trying a historical world. Download links and checksums below refer to the previous release.

---

# 龙冠诸国 1.2.53 · Forge 1.20.1 适配版 / Forge 1.20.1 port

[双版本下载 / Downloads](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.53) · [主线 1.18.2 / Mainline](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.53/source) · [SHA-256](../SHA256SUMS) · [交易](P4-MARKET.md) · [升级与回退](P4-MIGRATION.md) · [MIT](LICENSE)

本分支构建 1.20.1 适配版。发布页中的适配版源码链接指向该版本的确切提交。GitHub 自动生成的 `v1.2.53` 源码包对应 1.18.2 主线。两版共用王城店主、职业工位和货架规则，使用商业账本 4 和商铺协议 5。1.20.1 在地形装饰阶段通过方块实体数据初始化招牌和集市告示。

This branch builds the 1.20.1 port. Use the port commit linked from the release to rebuild this JAR. The automatic source archive for `v1.2.53` tracks the 1.18.2 mainline. Both builds use the same shop assignments, stock limits, market ledger edition 4 and shop protocol 5. Town generation on 1.20.1 initializes signs through block entity data.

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

在 `source` 目录核对输出与上级目录的 `SHA256SUMS`。构建不会自动安装模组或打开世界。标准开局无需模板。

Compare the release in `source/.build` with `SHA256SUMS` in the repository root. Building leaves your instance and worlds untouched.

```powershell
$jar = '.\.build\DragonholdKingdoms-1.2.53-forge-1.20.1.jar'
$file = Split-Path -Leaf $jar
$expected = ((Get-Content -LiteralPath ../SHA256SUMS | Where-Object { $_.EndsWith("  $file") }) -split '\s+')[0]
if ((Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash -ne $expected) { throw 'JAR mismatch' }
```

## 静态检查 / Static checks

```powershell
python -B tests/links.py
python -B tests/keeper_archive.py
python -B tests/economy.py
```

上述命令检查重映射后的引用、商业账本升级与职业货架。复建与静态检查只需本地依赖，不需要个人存档。其余主线游戏场景和历史文档保留用于对照，其中的 1.18.2 运行指令只适用于主线。详见[版本记录](CHECKPOINTS.md)。

This command checks remapped references with ASM. Building and checking links require no player save. The historical gameplay fixtures still target 1.18.2. Run those scenarios on the mainline only. See the [verification record](CHECKPOINTS.md).
