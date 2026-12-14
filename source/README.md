# 龙冠诸国 · 从源码复建 / Rebuilding Dragonhold Kingdoms

[检查点记录 / Checkpoints](CHECKPOINTS.md) · [构建输入 / Locked inputs](build-inputs.json) · [MIT](LICENSE)

## 选择检查点 / Choose a checkpoint

| 源码 / Source | 用途 / Purpose |
| --- | --- |
| [v1.2.1-cp0](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp0/source) | 重建原版 1.2.1，核对字节 · Reproduce the published binary |
| [v1.2.1-cp1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp1/source) | 验证账本保护和异常施工进度 · Protect ledgers and isolate invalid work |
| [v1.2.1-cp2](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp2/source) | 包含 CP1，修复同刻战损 · Include CP1 and settle same-tick casualties consistently |
| [v1.2.1-cp2-fix1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp2-fix1/source) | 修复 [#1](https://github.com/kenny245/Dragonhold-Kingdoms/issues/1) 的存档字段误读 · Validate ledger value types |
| [v1.2.1-cp3](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp3/source) | 本地物资交接与入库 · Persist local cargo and settle deliveries once |
| [v1.2.1-cp4](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp4/source) | 移民队伤亡与四户落营 · Remember casualties without debiting households |
| [v1.2.1-cp5](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp5/source) | 核实旧王都空户 · Verify legacy fixed-site households |
| [v1.2.1-cp6](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp6/source) | 扩建受阻时保留城镇经营 · Keep established towns working during construction holds |
| [v1.2.1-cp7](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp7/source) | 容量满额时保护与撤销 · Retain reversible edits under pressure |
| [v1.2.1-cp8](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8/source) | 统一权限与分段时限 · Align reports and live server decisions |
| [v1.2.1-cp8-fix1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8-fix1/source) | 跨维度户籍与停工扣料 · Resident deaths and work holds |
| [v1.2.1-cp8-fix2](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8-fix2/source) | 改址重试与撤销复核 · Retrying sites and draining edit checks |
| [v1.2.1-cp8-fix3](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8-fix3/source) | 城防按完工生效 · Credit completed defences |

以下专项命令以当前检出为准。复建早期检查点时使用其标签中的说明。
Use the instructions in the matching tag when building earlier checkpoints.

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

输出目录为 `.build`。按 CHECKPOINTS.md 的文件名和 SHA-256 核验。每个检查点都用独立目录，不跨版本复用缓存。构建脚本不会安装成品或写入存档。
Compare the output in `.build` to the named checkpoint. Use a fresh directory per checkpoint. Building does not install the mod.

## 验证 / Checks

`links.py` 验证重映射后的类引用。推演和升级测试按需使用已发布的历史包。下列下载只写入构建目录，测试脚本会核验历史包散列。也可以从 GitHub Releases 手动下载同名文件。
The logic and upgrade comparisons use pinned historical JARs in `.build`. The checks never require installing those JARs into a live instance.

```powershell
python -B tests/links.py
foreach ($v in '1.1.0','1.2.0','1.2.1') {
    gh release download "v$v" --repo kenny245/Dragonhold-Kingdoms --pattern "DragonholdKingdoms-$v-forge-1.18.2.jar" --dir .build --skip-existing
}
python -B tests/replay.py
python -B tests/rules.py
python -B tests/quiet.py
python -B tests/quiet.py reuse border
python -B tests/quiet.py reuse upgrade
python -B tests/quiet.py reuse cold
```

Forge 无头测试采用 Windows 下已安装的 1.18.2 Forge 实例提供的 `<id>.json`，需要 BootstrapLauncher、JVM 参数和库清单。只使用隔离服务端与临时世界。测试类只注入成品副本。用可信的本地实例描述文件，勿分享含账号或私人路径的配置。

The Forge harness uses the local Forge bootstrap main class, JVM arguments and library list in the installed instance's `<id>.json`. The test launch target runs server-side GameTest worlds in isolation. Never share launcher profiles. Run the first test without `reuse` whenever the checkout or test code changes.

冰火联动验证需另装相应版本的 Ice and Fire 与 Citadel。若存在 Dragonhold Ward 或绯契，测试也会加载它们。本机参考组合的散列在 `optionalTestMods` 中。
Optional integration runs require Ice and Fire 2.1.13 and Citadel 1.11.3. Dragonhold Ward and Higan are loaded when present. The reference configuration lists their exact hashes.

```powershell
python -B tests/quiet.py reuse ice
python -B tests/quiet.py reuse border ice
```

`art/` 保存资源生成代码和输入。只想编译 JAR 时不需要美术工具。按需使用 Pillow、NumPy、SciPy 运行 `raiment.py`、`marches.py`、`frontier.py`、`vellum.py` 和 `survey.py`。在单独副本中重新生成以免盖掉检查点资源。
Resource regeneration is optional. The build uses the checked-in outputs. The companion gallery generator expects separate photographs and is independent of the mod build.

## CP1 · 账本与工地 / Ledger and construction checks

```powershell
python -B tests/quiet.py books
python -B tests/quiet.py reuse sites
python -B tests/quiet.py reuse baseline
```

`books` 只在临时世界创建刻意破损的记录。此项日志中出现加载错误是预期的。请核对 PASS、每个进程退出码和退出后的字节比较。`sites` 在同一临时世界连续启动三次，比较异常与正常工地。`baseline` 先从 1.2.1 发行包写出原始存档，再用当前代码重读两次。

`books` deliberately creates broken records in a disposable world. Loader errors are expected in these negative tests. Check the assertions, process exit codes and post-shutdown byte comparisons. `sites` compares invalid and working job indices across three processes. `baseline` creates a world with the released v1.2.1 JAR and opens it twice with the candidate.

**看到读取失败提示时**　请退出游戏并确认使用了对应的程序版本。保留完整世界，尤其是 `data/dragonkingdoms*.dat`。不要通过删除账本重新初始化。仅施工进度越界时，拓境志会标明对应工地。原始输入单独保存在世界的 `data/dragonkingdoms-recovery/` 下。它只保留受影响的原始账本，不包含地形或其他文件。恢复应使用相互匹配的完整世界副本。

**If a register is unreadable**, close the game and check the version. Keep the complete world, including `data/dragonkingdoms*.dat`. Do not delete the files to force a new register. When only a work cursor is out of range, the frontier atlas identifies the paused site. Its original ledger is preserved under `data/dragonkingdoms-recovery/`. This single file does not contain the rest of the world. Restore a matching full save for rollback.

## CP2 · 同刻阵亡 / Same-tick casualties

```powershell
python -B tests/quiet.py loss
python -B tests/quiet.py reuse loss ice
python -B tests/quiet.py reuse settlement
```

`loss` 使用真实死亡事件及两种固定顺序，并枚举两名攻方、一名固定岗哨和一名机动守卫同时阵亡时的 24 种排列。另测重复通知、晚取消、救活、普通离场、未参战、已撤军和不同目击人数。`settlement` 在同一临时世界分三个进程依次核对扣兵、战报和再次载入。

The loss suite covers normal map iteration, both two-person orders, all 24 four-person permutations and independent witness outcomes. The settlement test exits after debits but before the verdict, restarts to settle, then restarts again to check the final record and the original relief deadline.

可选的 CP1 反例需要在另一目录检出 `v1.2.1-cp1` 并按照其说明编译。把该目录生成、校验过的 `DragonholdKingdoms-1.2.1-cp1-forge-1.18.2.jar` 复制到当前 `.build`，再运行 `python -B tests/quiet.py priorLoss`。它只用旧包观察修复前的顺序依赖。不同虚拟机的遍历次序和漏记样本数可能不同。

For the optional predecessor comparison, build the `v1.2.1-cp1` tag in a separate checkout. Copy that verified CP1 JAR into the current `.build` and run `python -B tests/quiet.py priorLoss`. This control expects the old behavior. Identity-map iteration order and the number of predecessor failures vary by JVM.

## Issue #1 · 账本字段 / Ledger value types

```powershell
python -B tests/quiet.py types
python -B tests/quiet.py reuse books sites
python -B tests/quiet.py reuse cold
```

`types` 核对布尔值、整数边界与护卫阵亡记录。后两条命令分别检查多次退出、施工原值、其他工地的进度和真实 1.2.0 旧记录。损坏的司法记录会暂停依赖它的操作。单个施工游标无法用整数表示时，该工地停止推进，原值仍保留在账本和恢复原件中。

For a negative control, build the [CP2 tag](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp2/source) separately. Copy its verified JAR into `.build` and run `python -B tests/quiet.py priorTypes`. Only that comparison expects the old lossy behavior. The current checks verify type and range rejection, preservation of the raw cursor token, unaffected sites, and the difference between missing modern data and a genuine pre-roster save.

## CP3 · 本地产物 / Local cargo

```powershell
python -B tests/quiet.py cargo
python -B tests/quiet.py reuse cargoRestart
python -B tests/quiet.py reuse cargo ice
python -B tests/quiet.py reuse routes
python -B tests/quiet.py reuse routes ice
python -B tests/quiet.py reuse types
```

在独立目录复建 [CP2 修补版](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp2-fix1/source)，把核对过散列的 JAR 放进当前工程的 `.build`。运行 `python -B tests/quiet.py priorCargo` 可复现旧版的两条异常。新版的 `cargo` 验证换工、停工、实地寻路、易主、仓满和荒废。`cargoRestart` 在一个隔离世界里连续启动四个服务端进程，检查收割、交接、入库和再次读档。拓境志中悬停城镇详情可查三类货物的最近记录。

`routes` 在八套满级蓝图的四个朝向中分别检查原主与易主后的粮、木、石路线，共 192 条。路线对照按需预置待交货物，工人自行寻路。另在每套城镇中让三个工种从实际作业到入库各完成至少两次。

拓境账本从格式 2 升至 3。旧账已有的库存和趟数保留，旧版未写入存档的货物无法推算。请使用配套世界副本回退。

For the negative control, build the linked CP2 patch separately, copy the matching JAR into `.build` and run `python -B tests/quiet.py priorCargo`. The four-process restart sequence keeps both stocks at 80 through handover. Only arrival at the depot changes the receiving stock to 82. The `routes` check covers 192 paths using all eight completed layouts, four rotations, two ownership cases and three trades. Its separate production check lets each worker gather and return at least twice. The last receipt per material is visible in the selected town’s tooltip. Edition 3 reads edition 2, retaining existing stocks and trip counts. Lots never written by older builds cannot be recovered.

## CP4 · 移民队 / Migrant parties

```powershell
python -B tests/quiet.py crew
python -B tests/quiet.py reuse crewRestart
python -B tests/quiet.py reuse crew ice
python -B tests/quiet.py reuse types
```

另行复建 [CP3](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp3/source)，核对散列后把它放入当前工程的 `.build`。运行 `python -B tests/quiet.py priorCrew` 可对照 CP3 的复活问题。`python -B tests/quiet.py reuse crewUpgrade` 用 CP3 写出已有护卫损失和待交物资的世界，由新版读回。

`crew` 核验离场、伤员身份、获救、重复通知、同刻伤亡和落营。`crewRestart` 让四个独立进程先后保存伤亡、重入现场、落营和重读营地。三名代表与一名护卫阵亡时，剩余队伍应为零名代表、两名护卫。只要落营条件满足，仍有四户落户。代表和护卫均按行程记录，绑定住房的村民另行登记。规模对照用一支近处队伍和 31 支远方队伍连续检查两万次名册，验证空闲时不标记写盘，也不加载远方区块。

拓境账本格式 4 接收格式 2 和 3。旧档已记下的护卫损失和待交货物继续生效。旧版没有记录的代表损失无法追溯。回退需使用升级前的完整世界副本。

The field party and the household count have separate roles. After three representative deaths and one guard death, two guards remain on the road. Four households still settle when the expedition arrives. The four-process restart check compares identities, health, time, losses and the final settlement. A separate stress fixture keeps 31 out of 32 parties at a distance and checks for accidental chunk loads or idle saves. For the negative control and upgrade checks above, put a verified CP3 JAR into `.build`. Edition 4 accepts editions 2 and 3 and preserves recorded escort losses and cargo. Deaths never recorded by older builds cannot be inferred.

## CP5 · 固定城镇的旧户籍 / Legacy households

```powershell
python -B tests/quiet.py capitalFresh
python -B tests/quiet.py reuse capitalBeds
python -B tests/quiet.py reuse capitalTravel
python -B tests/quiet.py reuse capitalTravel ice
python -B tests/quiet.py reuse capital
python -B tests/quiet.py reuse capitalEvidence
python -B tests/quiet.py reuse capitalRace
```

后面三项使用校验过的 1.2.0 JAR 写出旧城。将按上文复建的 [CP4](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp4/source) JAR 放入 `.build`，可运行 `python -B tests/quiet.py reuse priorCapital` 对照旧行为。固定城镇和拓荒镇的补户等待各自保留。1.2.0 的固定城镇只有城镇编号时，核对已保存的居民身份及床位、工位记忆。已确认的死亡按死亡时刻计时。旧档已有的真实空缺缺少时间记录时，从核实空缺起等待 12,000 刻。暂离、身份矛盾或旧档缺少足够证据时，保留原户位。

The last three checks start with an actual 1.2.0 town. Use a verified CP4 JAR in `.build` and run `python -B tests/quiet.py reuse priorCapital` for the negative control. A fixed household can be matched by resident identity and the original bed or job site. Old vacancies without a timestamp wait 12,000 ticks from confirmation. Unresolved slots stay reserved. The travel check covers stored passengers and a living resident in the Nether.

## CP6 · 局部停工 / Blocked construction

```powershell
python -B tests/quiet.py towns
python -B tests/quiet.py reuse towns ice
python -B tests/quiet.py reuse townRestart
python -B tests/quiet.py reuse cargo
```

在独立目录复建 [CP5](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp5/source)，核对散列后将 JAR 复制到当前 `.build`。运行 `python -B tests/quiet.py reuse priorTown` 可复现停工导致的整体停摆。`towns` 在五期边镇放置装有 13 颗绿宝石的箱子，阻挡第六期第一道工序，同时记录 36 点龙袭冲击。六轮后应保留箱子，镇龄增加六轮，冲击归零。`townRestart` 在三次独立启动中检查停工、接续、二次受阻、完成及重读。

The CP5 control uses the same settlement and player chest. The CP6 runs check six watches of ordinary upkeep, growth and shock recovery, local deliveries, roads, occupied homes and guards, and a restart before and after resuming the paid construction. The separate cargo pause test uses an active siege. A blocked upgrade alone allows the working depot to accept deliveries.

## CP7 · 保护记录与撤销 / Edit protection

```powershell
python -B tests/quiet.py claims
python -B tests/quiet.py reuse claims ice
python -B tests/quiet.py reuse claimsRestart
```

另行复建 [CP6](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp6/source)，将核对过散列的 JAR 放入当前 `.build`，再运行 `python -B tests/quiet.py reuse priorClaims` 和 `python -B tests/quiet.py reuse claimsUpgrade`。对照组分别保有 65,535 和 65,536 条同时有效的记录。临时火把放拆、上下不同高度的改动、箱子、道路、超额容量和跨进程复查分别核验。

拓境账本格式 5 支持读取格式 2 至 4。旧档只标记整块保护区的位置仍会保留。请勿删掉保护标记强行复工。回退时使用与旧程序匹配的完整世界。

The paired controls fill the ledger with simultaneous edits, then place and remove a real torch. The tests check construction, roads, the exact vertical interval, pending verification on shutdown and retention of old protected parcels. The last two commands require the verified CP6 JAR. Edition 5 reads editions 2–4. Keep the pre-upgrade world for rollback.

## CP8 · 时限与权限 / Deadlines and permissions

```powershell
python -B tests/quiet.py notices
python -B tests/quiet.py reuse notices ice
python -B tests/quiet.py reuse ownerOrders
python -B tests/quiet.py reuse ownerOrders ice
```

将单独复建、核对过散列的 [CP7](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp7/source) JAR 放入 `.build`，可用 `python -B tests/quiet.py reuse priorNotice` 复现上一版的提示偏差，以及商店已打开、权限刚失效时仍能成交的问题。

- 36 点本地标记在没有其他事件时，4,200 刻后可返城，12,600 刻后恢复交易。声望簿按剩余时长向上取整到秒。通缉、追击和警报仍按实际情况处理。
- 无叛乱时，民心达到 30 可以签令。民心门槛只决定新派遣，已签令时仍可暂停。物资、人口、名额、间隔、前队进度和选址另行决定出发条件。施工、离乡、禁卫抗命仍使用各自的原有规则。
- `notices` 核验实际消息编解码、访客权限、商店点击和结算。专用测试服默认不承认世界主人。只有 `ownerOrders` 两个测试在临时 `check.jar` 中给测试服的合成玩家分配主人角色。正式模组不含该测试类或测试配置。
- 拓境账本沿用格式 5。拓境志消息协议升至 2，客户端与服务端请配套使用同一检查点。切换版本保留完整世界副本。

In a 36-point case without further events, expulsion ends at tick 4,200 and trade resumes at tick 12,600. Ordinary visitors and the simulated host have separate fixtures. Only the two `ownerOrders` tests attach the synthetic owner fixture to a disposable GameTestServer copy. Production builds exclude test classes and test hooks. The tests check the real report codecs, current decisions at confirmation, repeated relief requests, and normal and quick-move purchases in actual merchant menus. Build CP7 separately for the negative control. CP8 retains ledger edition 5 and uses frontier channel version 2. Use matching game and server builds.

## CP8-Fix1 · [Issue #2](https://github.com/kenny245/Dragonhold-Kingdoms/issues/2) · 户籍和停工 / Residents and holds

```powershell
python -B tests/quiet.py netherHomes
python -B tests/quiet.py reuse netherBorder
python -B tests/quiet.py reuse netherHomes ice
python -B tests/quiet.py reuse netherBorder ice
```

将单独复建的 [CP8](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8/source) 成品放入 `.build`，核对散列后可运行 `python -B tests/quiet.py reuse priorAudit1` 复现旧问题。测试在下界加载同一 UUID 的居民，触发实际死亡事件并重启两次。额外测试覆盖取消、获救、重复消息、边镇及等待让路、避龙和避险。使用 `tests/rules.py` 独立检查筹备进度与收费。

Use the verified CP8 JAR for the negative control. The Nether tests transfer the saved resident identity into a second server level, trigger a real fatal event and verify the overworld register. Independent simulations test eight construction holds, continuity across saves, and the single debit after release.

## CP8-Fix2 · [Issue #2](https://github.com/kenny245/Dragonhold-Kingdoms/issues/2) · 再次选址与撤销 / Resiting and edit checks

```powershell
python -B tests/quiet.py auditSites
python -B tests/quiet.py reuse auditSites ice
python -B tests/quiet.py reuse editWave
python -B tests/quiet.py reuse claims
```

将核验过的 [CP8-Fix1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8-fix1/source) 放入 `.build` 后，运行 `python -B tests/quiet.py reuse priorAudit2` 对照旧行为。`python -B tests/quiet.py reuse editRepair` 先用旧程序保存已经耗尽名额的首营和漏复核的四条记录，再以当前版本恢复。测试在隔离 Forge 世界里批量放置和撤销玻璃，调用与玩家编辑事件相同的记录入口。不同批次在自然加载后执行 512 次复核，核对残留、首选地及区块数量。

Use a verified CP8-Fix1 JAR in `.build` to run the negative control and the two-process upgrade. The fixtures exercise a stranded first charter at the launch cap, real block state changes, placement rollback before shutdown, and repeated reads of the same world. No world outside the temporary test server is used.

## CP8-Fix3 · [Issue #2](https://github.com/kenny245/Dragonhold-Kingdoms/issues/2) · 已建城防 / Completed defences

```powershell
python -B tests/defence.py
python -B tests/rules.py
python -B tests/quiet.py walls
python -B tests/quiet.py reuse walls ice
python -B tests/quiet.py reuse loss
```

先按上文准备依赖并构建当前版本。将分别复建、核验过散列的 [CP8](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8/source) 和 [CP8-Fix2](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8-fix2/source) JAR 放入当前 `.build`。

- `defence.py` 分别针对三个成品启动独立推演。以默认世界推演 2,000 轮，在自然战役结算前复制世界，固定为已勘验、二期完工、六户、扩建暂停的状态，仅改变筹备等级。另测实际完工、远方推演、伤亡变化与守备征调。
- `walls` 在隔离 Forge 世界放置真实蓝图，检查暂停、离场、读档、完工收益、拓境志数据和战报。测试不会打开图形客户端。
- 前两次修正见 [户籍与停工](https://github.com/kenny245/Dragonhold-Kingdoms/commit/71235a8c8d2df5575fba280f4d05eed15aeb7477) 和 [选址与保护](https://github.com/kenny245/Dragonhold-Kingdoms/commit/bc652da83b018f84b8f5812e5075a29c50c52eb0)。

Build the current JAR and place the verified CP8 and CP8-Fix2 JARs in `.build`. The independent replay compares all three builds at natural siege decisions over 2,000 watches. Only the planned rank differs between the two surveyed farm branches. The Forge fixture places the real districts and checks the transmitted map data and siege record.

## 恢复 / Recovery

从检查点标签检出并重新构建，或下载该标签对应的源文件。公开稳定版仍以 [Releases](https://github.com/kenny245/Dragonhold-Kingdoms/releases) 为准。切换程序版本前退出游戏，保存整个世界的副本。回退时恢复与程序配套的世界，避免单独回退一个账本。

Use the tag to recover the source. Stable player downloads are listed under Releases. Before changing builds, close the game and keep a full copy of the world. Roll back the program and its matching world together.
