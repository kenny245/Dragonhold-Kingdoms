# Dragonhold Kingdoms · 正式版与源码记录 / Release and source history

## 正式版 · [v1.3.2](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.2) · 龙冠魔典与实景营建 / Dragonhold Codex and building previews

合入 [#16](https://github.com/kenny245/Dragonhold-Kingdoms/pull/16) 和 [#17](https://github.com/kenny245/Dragonhold-Kingdoms/pull/17)。两版沿用 1.3.0 的王国账本与通信协议。更新后首次进入会记录个人领书标记。按原游戏版本备份后替换模组即可。[修复、图形复测和回退](RELEASE-1.3.2.md) · [校验清单](../../SHA256SUMS)

## 正式版 · [v1.3.0](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.0) · 众生 / Living Realms

从 1.2.54 接续战时司法、守军和冰火传说城防。由同一个人承接职业、家庭、工作货物和服役。商铺要进货，离城后的公田仍受劳力、种子和通路约束。新设划区营建与王室钱箱，远征队可护送物资、换将或撤军。[完整验证记录](RELEASE-1.3.md)区分规则、无头 Forge、图形客户端及跨进程恢复。[PR #11](https://github.com/kenny245/Dragonhold-Kingdoms/pull/11) 的中英文词条与界面建议按游戏中的实际条件接入。

第一次升级先保留完整备份，按照[迁移指南](../guides/P5-13-HISTORY.md)生成副本。商业档为 7，拓境账为 21。两版安装文件分开下载。服务器与客户端请同步升级。实机主要覆盖单人集成服。

The two Forge builds share the same occupational, settlement and campaign rules. Keep the old world and mod set intact. Use the [world-copy guide](../guides/P5-13-HISTORY.md) to upgrade in the same Minecraft version.

| 版本 | 文件 | 字节 | SHA-256 |
| --- | --- | ---: | --- |
| 1.18.2 | `DragonholdKingdoms-1.3.0-forge-1.18.2.jar` | 33,849,086 | `a23cba68426952957d162d04fa0907126c669fcc7a40676e84ed4a3a46f8adb4` |
| 1.20.1 | `DragonholdKingdoms-1.3.0-forge-1.20.1.jar` | 33,849,860 | `13147a901c841da6ff458f9f4aa1cfc621c47a726716a23eb818391d542f0bbd` |
| 两版共用 | `DragonholdKingdoms-1.3.0-world-upgrade.zip` | 16,912 | `95d11f52ad4104ac264543cc6aee205c75c2d90c3c1ee7347b97b66093ac3f06` |

## 正式版 · [v1.2.54](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.54) · 战时敌意与城防 / Wartime Aggro and Defenses

合入 [#12](https://github.com/kenny245/Dragonhold-Kingdoms/pull/12)（1.18.2）与 [#13](https://github.com/kenny245/Dragonhold-Kingdoms/pull/13)（1.20.1），打通国家交战敌意与远征军自卫、有目击弑君自动宣战与血债加重、守军扩大至防御一切原版与模组敌对生物及野生冰火龙（苦力怕仅弓手点杀）、为冰火传说 `#iceandfire:villagers` 补充 `dragonkingdoms:pioneer` 镇民标签、封堵驯龙/TNT/骑乘/风筝/穿甲隐身漏洞，并将赔款销案调整为须靠近和平城镇且按重案阶梯计价。

- 沿用拓境账本 20、司法账本 2、商业账本 4、商铺协议 5、拓境志协议 14、大陆图志协议 6；因新增城镇销案提示（`Advice.TOWN`）与弑君宣战理由（`Reason.REGICIDE`），声望通道升至 5、王廷通道升至 2。
- 1.18.2 与 1.20.1 双端均完成全套自动化验证：`build.py`、`links.py`（1.18.2: 287 类 33,576 引用 0 损坏；1.20.1: 285 类 33,655 引用 0 损坏）、`desks.py`（347 条双语与协议校验）、`keeper_archive.py`、`streets.py`（760 条街区图志）、`rules.py`（含更新后的 `RegicideChecks` 弑君宣战与 `debt==4`、`RULES PASS 8899`、`FRONTIER PASS 467522`）、`defence.py` 与 `economy.py`（1500+ 万条断言）。本次未启动图形客户端做实机走查。

| Minecraft | 文件 | 字节数 | SHA-256 |
| --- | --- | --- | --- |
| 1.18.2 主线 | `DragonholdKingdoms-1.2.54-forge-1.18.2.jar` | 33,252,172 | `3fe0f96771fc42c917ddd8d1ed92c30404b24a03520c990da195e2f76b070cfd` |
| 1.20.1 适配版 | `DragonholdKingdoms-1.2.54-forge-1.20.1.jar` | 33,252,714 | `3ad1d9c58846d637504566677ca312ed36329c99e35697e16a48dbd5eba2b05b` |

## 正式版 · [v1.2.53](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.53) · 王城市集 · 职业交易修正版

此版替换了同号初版。请按散列区分。原店主直接营业和制图台增开商铺的入口保留。各职业分别选品，每位店主分开记库存和收购额度，公开商单仍由全城共同履约。详见[行当和商品](../guides/P4-MARKET.md)以及[存档升级](../guides/P4-MIGRATION.md)。

- 商业账本 4，商铺协议 5。两个版本均已编译并完成静态链接检查。独立规则检查覆盖 14 套货架、同职业店主分别买卖、换柜台、补货以及公开订单。使用临时账本验证格式 1、2、3 升级和格式 4 重读。本次未启动游戏，未进行图形或实机复验。
- `DragonholdKingdoms-1.2.53-forge-1.18.2.jar` · SHA-256 `3bea800c198117b675d47c98c984b2b25f164c9051a04ac8f4203a80712f9d3a`
- `DragonholdKingdoms-1.2.53-forge-1.20.1.jar` · SHA-256 `42e553ba9639284137666d402a5c165d8b4f7e9b5e8fb59557e7355ffe148b96`

## 已撤换 · [v1.2.53 初版](https://github.com/kenny245/Dragonhold-Kingdoms/commit/c39154f4ace00ed5089492a57103e5783808d465) · 王城市集 / The Capital Market

- 定制龙冠堡的登记居民可以在城内直接接待顾客。按名册匹配居民与原工位，玩家增开的制图台商铺仍需挂图。所有王城店铺共用原有零售库存和收购额度，商业账本及协议不变。详见[商铺与铜币](../guides/P4-MARKET.md)。
- [Forge 1.20.1 适配分支](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1/source) 使用新版职业工位、界面与群系接口。生成城镇时通过方块实体数据写入告示牌，避免尚未关联世界时触发方块更新。
- 发布时只做构建和静态检查。1.18.2 核对 74 个输入、287 个类和 33,254 处引用。1.20.1 核对 83 个输入、285 个类和 33,333 处引用。两包都通过 29 组城镇资源、84 组居民与工位、989 个双语键的检查。没有启动游戏。
- 适配版与此前验证过的 1.20.1 修正版仅有两个版本声明不同。此前在独立副本里，离柜且没有床的店主完成了两笔交易，卖出 32 个圆石收 12 铜，再花 9 铜买入 3 个面包。重进后余额与两笔凭据相符。增开制图台挂图后营业，取图后停业。风盐集市的招牌和告示在重进后仍可读取。1.18.2 的本次变更尚未实机复验。

| Minecraft | 文件 | 字节数 | SHA-256 |
| --- | --- | --- | --- |
| 1.18.2 主线 | `DragonholdKingdoms-1.2.53-forge-1.18.2.jar` | 33,243,643 | `30dd5f3e48c7a1570270b548e9c0fcfb18138a4e9615759ae1ffb3a1f62bf78a` |
| 1.20.1 适配版 | `DragonholdKingdoms-1.2.53-forge-1.20.1.jar` | 33,244,186 | `42a1d34597e25238ee877a566e1180658ce223f32bb53d086034ca5315f0b954` |

## 正式版 · [v1.2.52](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.52) · 王廷来信 / Letters from Court

- [#9](https://github.com/kenny245/Dragonhold-Kingdoms/pull/9) 和 [#10](https://github.com/kenny245/Dragonhold-Kingdoms/pull/10) 带来新的界面、双语文案、贵族交互、确认倒计时和初封修正。
- 合入 [店主营业修复](https://github.com/kenny245/Dragonhold-Kingdoms/commit/66a808919a5aab33a64c68516b8c0547ede443ec)。户籍可附带已核实的公共铺位，旧档无此记录可读取。升级和回退见[迁移说明](../guides/P4-MIGRATION.md)。
- 发布复核覆盖 74 份构建输入、346 项中英文标签检查、贵族和分封断言、地图检查以及无头 Forge 交易场景。图形界面的实测范围见 [#10](https://github.com/kenny245/Dragonhold-Kingdoms/pull/10) 作者记录。发布构建未另做完整图形走查。

`DragonholdKingdoms-1.2.52-forge-1.18.2.jar` · 33,241,945 bytes · SHA-256 `8fc2e0825ee230e5059c171114bd6cecf60771c9c4f59020c4c17f86d2191e86`

## 正式版 · [v1.2.51](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.51) · 店主交易修正 / Shopkeeper Trading

- **交互**　在所属城镇内右击登记店主打开商铺，右击柜台查看店主姓名和位置。普通村民、流浪商人和雇用普通制图师的自设柜台沿用原有入口。
- **结算**　开店、刷新及付款时复核店主身份和玩家距离。原铺位继续承担库存、订单与服务校验。店主换人时旧报价失效。请愿和救助继续优先处理。
- **兼容**　从 1.2.5 升级不改变存档和通信格式。保留原有村民的职业、床位、交易记录及经验。
- **复核**　基于 [098c525](https://github.com/kenny245/Dragonhold-Kingdoms/commit/098c5255f4a1a21d6da1f0032b84833aeade92cb)，核验 74 份构建输入。解压后逐项比较 994 个条目，只有 `META-INF/MANIFEST.MF` 与 `META-INF/mods.toml` 的版本号有变化。测试入口见[构建说明](../../source/README.md)与[交易说明](../guides/P4-MARKET.md)。

`DragonholdKingdoms-1.2.51-forge-1.18.2.jar` · 33,210,417 bytes · SHA-256 `743717f1fe41bdb1eeaefdf17c289cf43babad81b868d9113176c1f21e547d87`

## 正式版 · [v1.2.5](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.5) · 七国与商路 / Seven Realms and Trade Routes

[第一次远行](../guides/P4-PLAY.md) · [升级与回退](../guides/P4-MIGRATION.md) · [P4 验收](../dev/P4-ACCEPTANCE.md) · [P4.5 复核与样本](../dev/P45.md) · [复建步骤](../../source/README.md)

- **本版变化**　合入 [P4](https://github.com/kenny245/Dragonhold-Kingdoms/commit/f477fb2) 和 [P4.5](https://github.com/kenny245/Dragonhold-Kingdoms/commit/e6b4a4c528dcc6f47fb841fe5127ba1fa7d20ee8)。七国王都、地区商铺、商队、特色边镇、王朝和条约进入正式版。新大陆七都及龙冠会面点水平中心间距至少 5,000 格，沿途可生成六个独立势力聚落。旧世界沿用原规划。
- **维护成本**　沿用审查包的存档与协议。大陆规划 2 兼读 1，拓境账本 20、司法账本 2、商业账本 3、拓境志协议 14、大陆图志协议 6。回退请恢复升级前的完整世界和原程序。
- **验证结果**　核验 74 份构建输入。正式包与 P4.5 候选包的 994 个条目逐项比对，281 个编译类和资源完全相同，只有 `META-INF/MANIFEST.MF` 和 `META-INF/mods.toml` 的版本号变更。沿用候选阶段的地形取样、推演和无头 Forge 实地检查。发布时未另开客户端或重新跑地形模组组合。
- **检查点建议**　后续开发基于 `v1.2.5`。需要观察远行成本和外交节奏。合成经营地块的对照中远征总数下降 18.1%，不能据此预测某一真实存档的国境变化。

`DragonholdKingdoms-1.2.5-forge-1.18.2.jar` · 33,207,757 bytes · SHA-256 `8a1e360131dc080ad34b42338304a6c3917e8d0901fe75886d20be7c48e44b1e`

## 正式版 · [v1.2.3](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.3) · 王冠与封臣 / Crown and Vassals

[单 JAR 开局与地形设置](../dev/P25.md) · [领主、王令与继承](../dev/P3.md) · [整合修复对照](../dev/INTEGRATION.md) · [复建与复验](../../source/README.md)

**本版变化**　合入 [P3-CP8](https://github.com/kenny245/Dragonhold-Kingdoms/commit/31881b6bf0f3a5056b19036af23d4bc785b56e8e) 与 [P2.5-D](https://github.com/kenny245/Dragonhold-Kingdoms/commit/668e7ce046fc75f33483b7ad5c406f5e91eae321)，包含旧档首发、口粮申诉、退运消息与免征期延期四项修复。默认地形开启生成结构，新世界不需要模板。已有普通生存世界由主人确认接入。既有新境沿用进度。按 **J → Tab → 4** 查王廷。

**维护成本**　保留[整合验收提交](https://github.com/kenny245/Dragonhold-Kingdoms/commit/5dee3934e69fcf670f4a7b6e544cd3bfe0dc3492)的全部运行逻辑、资源与测试。正式版只改构建版本与发布资料。与整合包逐项比较 548 个文件，只有 `META-INF/MANIFEST.MF` 和 `META-INF/mods.toml` 中的版本号不同。原模板脚本保留给早期新境的可复现测试。

**验证结果**　本轮共完成 59 次无头 Forge 启动，其中 49 次运行 1.2.3 的测试副本，8 次运行 1.2.2 正式版或两条分支的旧包，2 次在未装本模组时写入测试世界。另用两个图形客户端进程验证正式 JAR。

| 层次 | 实际结果 |
| --- | --- |
| 发行文件 | `DragonholdKingdoms-1.2.3-forge-1.18.2.jar`，23,925,724 字节。SHA-256 为 `71a1011c4b2cd3ecbf28f3d5fdbbdcf026d37bb6553d986ceafdb3d7e9d035f7`。 |
| 构建 | 本地工程、分发源码、独立导出的干净源码生成同一 JAR。74 份输入、63 份 Java 源码、142 个 Java 17 类，17,981 个引用无缺失。单独生成的历史模板与 1.2.2 模板逐字节一致。 |
| 独立推演 | 8,899 项司法和 464,393 项拓境断言。两组 20,000 轮分别含 426 与 702 次存读。固定直辖 236 组、自治 239 组城防对照无差异。 |
| 无头 Forge · 1.2.2 升级 | `upgrade.py` 共 16 次启动。4 份原版世界分别升级，换旗货物仅签收一次，受阻工地从五期续至六期，跨维度死亡只补一户，移民伤亡和四户计数保持。两万轮远方推演后旧版与本版的拓境文件分别为 6,763 和 9,524 字节，加载区块均为 2,209。 |
| 无头 Forge · 新建世界 | 推荐种子与种子 42 共 8 次启动。两地均走完六期、入住六户、实收 2 粮。种子 42 的首营从 (−864, 32) 改到 (−928, 32)，施工中途保存，重进后续建。回访副本另推演 20,000 轮，最终 32 镇。 |
| 无头 Forge · 旧档接入 | 原模板、接入中断及远地首发共 9 次启动。种子 42 写入接入账本后中断，恢复和重进后原农夫经验 23、一次交易和箱内 13 颗绿宝石、4 颗钻石均保留。另在推荐种子保留真实旧屋，用占用位模拟已探索的中心 ±1,408 格。第 1,000 轮存盘，第 1,100 轮确认橙旗 4 队、全图 32 镇，首队在 (−1440, −96) 通过实勘，旧屋与交易保持原样。 |
| 无头 Forge · 两条开发线 | `branch_upgrade.py` 共 12 次启动。P2.5-D 的格式 7 和 P3-CP8 的格式 12 迁入格式 15，原领主、经历、签令和坐标保持，勘测从 2,840 继续至 2,877。每组 20 粮援助重启后只收一次。另验 P3 的摄政中断，重读后王位唯一、税粮与援助各签收一次。 |
| 无头 Forge · 基础与冰火联动 | 14 次启动。`full` 和 `border` 分别完成 390、420 项断言，另验王令、请愿、公账、王位交接、弑君报案和玩家重生。冰火传说 2.1.13、Citadel 1.11.3、Dragonhold Ward 1.0.0 与绯契 1.1.0 同装时，`full ice` 完成 398 项断言，`crownReview ice` 复核口粮、退运和延期。 |
| 图形客户端 | 两次独立启动，使用未修改的正式 JAR 和单独的临时操作工具。简体中文、1100 × 680、视距与模拟距离 5、普通难度、生存模式，无时间加速。推荐种子选择、撤销、建世、[签令](../../images/release-123-frontier.png)、[名册](../../images/release-123-council.png)、继承页和保存重进均通过。读盘时八国及所有城镇记录一致，橙旗只出发一次。 |

首次图形检查时，临时操作工具缺少 `pack.mcmeta`，Forge 停在加载警告页。补齐测试工具资源声明后在新目录重跑。两次正式检查都在启动前和退出后核对了模组文件哈希。测试工具、临时世界与任何第三方模组都不随包分发。

**检查点建议**　以 `v1.2.3` 作为后续基线。拓境账本 15、司法账本 2、拓境志协议 9。升级前请备份整份世界与原版模组，回退时同时恢复。地形模组结果沿用[整合验收](../dev/INTEGRATION.md)，分别测试了 Terralith、Biomes O’ Plenty 和 Regions Unexplored。未验证地形包混装、中途更换生成器、多人服或光影。冰火传说 2.1.13 的龙锻炉重复注册和恐惧女王战利品表解析提示仍可能出现。

The release uses the approved integration code and resources. A fresh build matched the published JAR byte for byte. Its two embedded version strings are the only changes inside the archive. The 59 headless Forge starts include 49 release runs, eight runs with older builds, and two initial runs without the mod. The graphical client opened the unmodified JAR with a separate input fixture. A new survival campaign and a fresh process reopening a copy of that world preserved all realm and town records. Use complete world backups and the matching mod for rollback. See [integration results](../dev/INTEGRATION.md) for the individual terrain mod combinations.

---

## 历史版本 · [v1.2.2](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.2) · 城防与民生 / Walls and Livelihoods

- **范围**　从 [CP8-Fix3](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.1-cp8-fix3/source) 直接发布。包含 CP0 到 CP8 及两次审计涉及的全部修复。沿用拓境账本格式 5 和拓境志协议 2。现有世界无需套用模板。退回旧版时请同时恢复升级前的世界。
- **成品**　`DragonholdKingdoms-1.2.2-forge-1.18.2.jar`，23,819,553 字节。SHA-256 为 `d6a95ba76b4ae1d7e69d50151d5647970fb9446a6314927a5e079ac085522f42`。
- **模板**　`Northwind-Starter-1.2.2.zip`，844 字节。SHA-256 为 `ec547321130f982a5aa59e08b86772cb59f4aa28e515911237472ddeae60aabe`。与 1.2.1 逐字节相同，核对普通生存、三维度、种子及全零标记。
- **复建**　私有工程和独立导出的公开源码分别从空缓存构建。74 份依赖输入通过校验，成品和模板均可复建。测试入口移除旧包依赖后，在没有旧模组的目录中再次构建，散列相同。与 CP8-Fix3 对照 516 个包内文件，仅两处版本声明变化。111 个类的 13,607 个引用全部解析成功。
- **独立推演**　8,872 项规则断言及 285,900 项拓境断言通过。20,000 轮中途存读 426 次。236 组围城对照仅改筹备等级，战果和民心等结算值的差异为零。另验 3,918 个伤亡分支。
- **无头 Forge**　本轮 1.2.2 共完成 26 次无头启动，其中 6 次读取或继续运行升级测试世界。基础和冰火联动分别完成 388 / 396 项世界断言及 420 / 426 项边镇断言。另有 3 次由历史版本写入起始测试世界，在停止维护前已结束。单版本测试入口在不含旧包的目录中复核冰火城防和三次启动的战损结算。
- **边界**　未启动图形客户端，未测试多人联机或光影帧率。冰火传说 2.1.13 的龙锻炉重复注册、恐惧女王战利品表解析日志仍会出现。无法还原旧版从未保存的伤亡和货物。

The v1.2.2 release keeps the runtime and assets of CP8-Fix3 intact. The only differences inside the JAR are the version strings in two metadata entries. Clean rebuilds reproduced both download hashes. The release JAR passed 26 headless launches, six of which loaded or continued simulated upgrade worlds. Three separate historical writers ran before retirement. The current suite requires no earlier binaries. No graphical, shader or multiplayer checks were performed. Restore the original world together with its matching JAR to roll back.

---

以下为 1.2.1 及更早的验收记录。这些旧版成品已停止分发，检查点标签保留源码和当时的测试说明。下方历史文件名与散列仅供审查。当前命令见[复建说明](../../source/README.md)。

The entries below preserve results for 1.2.1 and earlier. Those binaries are retired. Source tags and historical hashes remain available for review. Use the current [build instructions](../../source/README.md) for active checks.

## CP0 · v1.2.1-cp0

- **基线**　与 最初的 1.2.1 正式版 的游戏源码、资源和产物一致。锁定客户端、库、补丁、映射与工具版本。未改动玩法、存档或网络格式。
- **文件**　`DragonholdKingdoms-1.2.1-forge-1.18.2.jar`，23,772,602 字节。
- **SHA-256**　`285f842acc32e5bce0561075bb5dc1ec72f393321dd79bd1d50d11ede6fc2ce6`
- **验证**　全新目录、全新构建缓存、单独的游戏依赖目录。74 个本地输入散列一致。96 个类的 12,245 个链接无缺失。独立规则断言 81 + 264,531 项通过，20,000 轮中的 426 次存读与连续推演一致。Forge 服务端无头验证为基础 388 + 415 项，冰火联动 396 + 421 项。未运行图形客户端。
- **已知边界**　此标签保留原有行为，包括异常账本及同刻死亡的待修问题。它是比较起点。

The reference build reproduces the published v1.2.1 JAR byte for byte from a clean directory. Game code and resource bytes are unchanged. This snapshot preserves the known failure cases for comparison. Checks cover isolated simulation, link verification and headless Forge with and without the optional mods. Client visuals were not retested.

## CP1 · v1.2.1-cp1

- **变化**　区分缺失和不可读的户籍、司法与拓境账本。核心账本无法信任时，会提示具体文件并暂停依赖它们的王国活动，避免以空账派遣、补员或结案。只有工序越界时，先保留原始输入，再单独暂停受影响的施工。其他镇仍可推进。
- **维护**　三个入口共用相同的新建条件，业务校验仍由各账本负责。蓝图提供实际工序边界。可用旧字段继续沿用，未对不明确的数据做猜测性修补。该历史版本的游戏内模组信息标注 MIT，并随包附上当时的许可。1.3.0 使用 [MITNC-1.0](../../source/LICENSE)。
- **文件**　`DragonholdKingdoms-1.2.1-cp1-forge-1.18.2.jar` · 23,783,445 字节。
- **SHA-256**　`4d13c96118e7f9d50f4e204ab4eaa64816cd7b207e0d217ad83f8e493026c788`
- **验证**　存储异常与新建对照通过 227 项断言。重复启动三次并在进程退出后复核字节。已测试截断、版本不支持、局部非法记录、多账同时异常及无法保留原始输入。越界工序 −1、320（恰好到末端）、1,000,000 均停止，旁边的工地继续推进，保留的原件逐字节一致且仅有一份。1.2.1 混合世界重启后，住户身份与商品使用次数、受伤的行军队及运货人、工程进度、证词与通缉均可接续。全新目录的 21 个无头测试进程全部正常退出，含 1.1.0 / 1.2.0 对照、基础与冰火联动回归。12,467 个代码引用无缺失，未测试图形客户端。
- **回退**　此检查点可作为同刻战损修复的起点。回退到 CP0 时要恢复先前的完整世界，不能让旧版写入已知的异常账本。恢复目录只保存受影响账本的原始输入。

CP1 distinguishes a missing register from an unreadable one. When a core register cannot be trusted, the dependent simulation pauses with a warning instead of reinitializing. An invalid construction cursor is isolated locally only after retaining the exact input file. If that copy cannot be verified, the ledger stays protected. Restore a full matching world on rollback. See the [verification guide](../../source/README.md) for the controlled fault cases.

## CP2 · v1.2.1-cp2

- **变化**　先等本刻所有死亡事件确认，再对照扣损前的名册认定席位。固定岗哨与机动队一次结清，最后一位攻方先被处理也不会漏记守方。死亡被取消、救活或正常离场不会扣兵。重复通知不会延长补员等待。
- **维护**　Watch 把已确认的实体损失交给名册和户籍。Muster 认定参战人员，Expanse 负责实际扣账。证词判定随后独立进行。保留 CP1 账本保护、原有伤亡位和胜负公式，未新增存档字段。
- **文件**　`DragonholdKingdoms-1.2.1-cp2-forge-1.18.2.jar` · 23,785,349 字节。
- **SHA-256**　`874685290abfaf420d2cd6c4674832dd7d937d583b4889a1dc32683e1f71f064`
- **验证**　CP1 对照包的 64 次试验中，攻方先处理的 32 次均漏记岗哨。CP2 在基础和冰火联动环境各重放 64 次，128 次均为攻损 10、守损 1。另在两种环境中各枚举了四人同刻死亡的全部 24 种次序，每次结算为攻损 10、守损 2。取消、救活、重复事件、离场与撤军通过。无人目击和三人作证时，战损与居民损失相同。扣兵、结案、再读分三个独立进程，结算只有一次。这些是受控回归案例，旧版的遍历次序和缺失次数并非固定概率。
- **回归**　全新检出的 21 个无头进程均正常退出。战损专项基础与联动各 2,511 项断言，另含 CP1 异常存储和工地测试。独立规则为 81 + 264,534 项，20,000 轮推演的 426 个存读点均一致。12,512 个代码引用无缺失。
- **检查点**　这是独立验证的开发检查点。游戏世界仍建议与对应程序成对保存和回退。未进行图形客户端、光影或联机实测。

CP2 resolves membership for the entire tick before charging casualties. Repeated, cancelled and stale notifications cannot move a post's relief deadline. Witnesses affect criminal charges independently of military and resident losses. The victory formula and CP1 storage protections are unchanged. All 128 two-person trials and all 24 four-person orderings in both test environments produced consistent outcomes. A separate three-process test confirmed a single final report and no second loss. Historical comparison commands are documented in the source tags.

## 存档修复 · v1.2.1-cp2-fix1 · [Issue #1](https://github.com/kenny245/Dragonhold-Kingdoms/issues/1)

- **输入**　沿用 CP2 的存档格式。账本先核验布尔值和整数，再交给经营与司法规则。损坏的叛乱状态、非法民心或新版缺失的护卫阵亡位会阻止依赖该账本的操作。真正的 1.2.0 记录仍按旧格式读取。
- **工地**　单个游标不是有效整数时，保留异常值，隔离对应工地。正常城镇可继续施工。保存后的账本和独立恢复原件中都能找回原始值。
- **文件**　`DragonholdKingdoms-1.2.1-cp2-fix1-forge-1.18.2.jar` · 23,788,866 字节。
- **SHA-256**　`46bf25530b06c6d259bab624f4e01c901471b18df32ea599959042533fba5752`
- **验证**　CP2 上复现 `"tru"`、`"NOPE"`、`4294967296`、`-0.5`、`100.5` 与缺失 `escortLosses` 的错误。修复后重复三次启动，原始异常值没有被改写为合法值。正常工地继续推进，1.2.0 在途四户按原记录接续。基础 Forge 和冰火联动各复测 64 次同刻阵亡，未漏记。共 16 个无头测试进程正常退出。所有异常输入均由隔离测试构造。

This patch validates scalar values before Gson can coerce them. Invalid work indices retain their original JSON tokens and pause only the affected sites. A missing modern escort mask blocks unsafe recovery. An actual 1.2.0 save without that field remains readable. The negative controls and regression cases run in isolated Forge worlds.

## CP3 · v1.2.1-cp3 · 本地物资交接 / Local cargo

- **规则**　粮、木、石各有一个独立货位。收割成功后生成两份待交货。换旗后货主暂时不变，新领主的工人须到场接收，再将货物送至仓库。交接和入库的地点分开判定。换工、离场、停工和经过足够长时间都不会单独触发交付。
- **去向**　仓容不足两份时整批暂存，腾出位置后一次入账。边镇荒废时记明货物损失，复兴不会找回旧货。拓境志显示每个工种的当前货物或最近收据，异常与交接另记入国史。原有攻城缴获和远行队承运仍各自结算。
- **存档**　拓境账本格式 3 可读格式 2。旧版未保存的待交货无法补回。回退请一并恢复原世界副本。
- **文件**　`DragonholdKingdoms-1.2.1-cp3-forge-1.18.2.jar` · 23,793,993 字节。
- **SHA-256**　`3633c3b921b947be4f85b50ceaabeb10fe075ecc657fc13fd496e2b587d5a7cf`
- **验证**　以 CP2 修补版复现读档丢粮和换旗直接入账。CP3 的四次独立启动依次读得 80/80、80/80、80/82、80/82，实际入库仅一趟。同主六种对照均为 82/80。修复摊位围栏和工坊导致的卡路。覆盖八套满级蓝图的 192 条交付路线，每套另跑三个工种的连续往返。复测木石分开交货、仓满、荒废、复兴、实际战役、损坏输入与存档升级。独立推演含两万次交付及两万轮经营，隔离环境完成 36 次无头 Forge 进程，含冰火传说。未进行图形客户端目测。

Each town keeps one outstanding lot or the latest receipt per trade. A change of flag leaves the former owner on the receipt until a new worker accepts the goods at the handoff point. Only physical arrival at the depot credits the new owner. Full stores hold an entire lot. Abandonment records a loss. Four isolated server starts verified one delivery across both transitions and a final reload. Ledger edition 3 reads edition 2 but cannot reconstruct unrecorded cargo. Revert using a matching world copy.

## CP4 · v1.2.1-cp4 · 移民代表与护卫 / Migrant parties

- **规则**　四户先民由三名代表和三名护卫同行。每名随行者在本次行程中占用固定名额，同一刻的伤亡按队伍汇总。代表阵亡不扣经营户数。三名代表与一名护卫阵亡后，另两名护卫仍可随行。六人全灭也不改变原有落营条件。
- **记录**　国史写明途中损失与落户数。拓境志区分随行人员、经营户数和实际入住。重进恢复途中幸存者的身份与生命值，落营后释放现场名册，保留本次损失。拓境志只接收队伍人数和伤亡汇总。
- **存档**　拓境账本格式 4 可读格式 2、3。既有护卫损失和 CP3 待交货物继续有效。旧版未记录的代表损失无法推断。回退需恢复配套世界副本。
- **文件**　`DragonholdKingdoms-1.2.1-cp4-forge-1.18.2.jar` · 23,797,467 字节。
- **SHA-256**　`0c9cbec2e28bbd4b6695499783a0471f422f746d8cb2d20f2c264698e9121b0c`
- **验证**　以 CP3 对照复现代表重新出现。独立推演覆盖六名随行者的 64 种伤亡组合。隔离环境完成 47 次无头 Forge 进程，含冰火传说。连续游玩、离场返回、重启均保留零名代表和两名受伤护卫，最终四户落户。还验证了救回伤员、取消死亡、重复通知、两支移民队同刻受损、全灭、落营重读、旧档升级与 CP3 交接。32 支队伍的两万次名册检查没有额外加载区块或触发空闲写盘。未进行图形客户端目测。

The field roster tracks three representatives and three guards independently of the four households. Only confirmed deaths in the current travelling party count. Departing the area and restarting preserve injuries, identities and recorded losses. The final camp report records both losses and settled households. The new ledger accepts editions 2 and 3. A prior save cannot reveal casualties that were never recorded. The reproducible tests include all 64 loss patterns and four independent server processes.

## CP5 · v1.2.1-cp5 · 旧王都补户 / Legacy capital vacancies

- **修复**　旧版固定城镇沿用户籍账本。只读扫描现有实体区，再核对各维度的在场居民。按身份和原住房记录核实户号。缺失、冲突或暂时无法核实的证据会保留未确认的户位，并在抵达城镇时说明情况。居民离开视野不会启动补户。
- **等待**　已知死亡沿用死亡时间。旧档有可信空缺却没有原始时间时，从确认时开始等待 12,000 刻。在此期间重启不重置进度。床与工位仍须完整且可用。未改动边镇的补员规则。
- **存档**　沿用已有户籍字段，保存核实的身份和空缺时间。没有证据的早期记录不补造身份。回退使用升级前的完整世界副本。
- **文件**　`DragonholdKingdoms-1.2.1-cp5-forge-1.18.2.jar` · 23,803,562 字节。
- **SHA-256**　`61a9b0cb8cb9cd09f552aa3876b1cbbd1deb624034c5d24e59eea784a355d93e`
- **验证**　CP4 对照在第 14,000 刻仍为七户。CP5 在新建和升级的寒枝堡均于第 12,000 刻恢复八户，前一刻仍为七户，七名幸存者的身份、职业、交易经验与商品使用次数相同。隔离环境完成 36 次无头 Forge 启动，覆盖1.2.0 原版存档、跨维度、核验期间死亡、设施损坏与修复、冰火传说及旧版升级。未打开图形客户端。

CP5 extends the existing census to fixed sites. In a real 1.2.0 upgrade and a new capital, only one household returned at tick 12,000. The other seven kept their identities, professions, XP and offer use counts. Ambiguous matches are reserved. The existing census format stores the verified results.

## CP6 · v1.2.1-cp6 · 边镇经营与施工 / Settlement operations

- **修复**　未到访的聚落按远方推演发展。现场勘验后按已完工的设施计算产出和住房容量。工序受阻时暂停扩建与下一期扣料，已建部分继续计时、消耗、生产、处理饥荒与龙袭。尚未落地的受阻营地不提前获得产出。
- **现场**　原有住房、岗哨、道路和收货点各自核查使用条件。围城和避险规则保留。拓境志显示实际运转的阶段和受阻工序。部分完成的施工批次遇阻时也保存已完成数量。
- **存档**　沿用拓境账本格式 4。回退时请恢复与程序对应的完整世界。
- **文件**　`DragonholdKingdoms-1.2.1-cp6-forge-1.18.2.jar` · 23,803,796 字节。
- **SHA-256**　`ebb94f43253eab99bdb884d90456156ccabba67e3233afedbb07426c613311d8`
- **验证**　CP5 对照停在 0 轮和 36 点冲击。CP6 经六轮后镇龄增加 6、冲击归零、民心 66、人口 11，原箱中 13 颗绿宝石完整。清障后原址续建，未重复扣料。独立推演覆盖饥荒、复兴和远行资格，隔离环境完成 32 次无头 Forge 启动，含冰火传说。未打开图形客户端。

After a local survey the settlement uses completed districts for output. A blocked project retains its paid work and cursor, while the town continues to age and respond to shortages and dragon attacks. A three-process check preserved the chest, resumed twice and verified completion. The existing ledger format is unchanged.

## CP7 · v1.2.1-cp7 · 满额地块保护 / Edit protection under load

- **修复**　保留原有 65,536 条精确记录。超出后，同一 16×16×16 区段内原状态相同的方块共用位图。核实撤销后释放对应位置。区块暂未加载时保留待复核项，等自然加载后检查。
- **边界**　额外位图最多 2,048 组，每区段最多 16 种原状态。仍无法记录的新改动仅保留对应地表列，全列暂缓写入。拓境志区分“玩家施工”和“保护记录不足，暂无法核实”。旧档中已经整片封存的范围继续保护。
- **存档**　拓境账本格式 5 可读格式 2 至 4，旧版程序无法识别新格式。回退时使用升级前的世界副本。
- **文件**　`DragonholdKingdoms-1.2.1-cp7-forge-1.18.2.jar` · 23,806,859 字节。
- **SHA-256**　`4db7100f3a0714128376a168b2736902969ad27e29a2044b2634277ac659a0da`
- **验证**　CP6 在 65,536 条时封存整片，附近道路停在第 27 段。CP7 在 65,535 和 65,536 条时均能拆除临时火把，原记录保留，道路推进到第 28 段。在密集对照里，131,072 条同时有效的记录经读档后保留，后 65,536 处由 16 个位图表示。覆盖两千次放拆、下层开挖、带物品的箱子、保护空间耗尽、关服前尚未复核、旧整片保护及异常输入。隔离环境完成 43 次无头 Forge 启动，含冰火传说。未打开图形客户端。

The ordinary capacity remains 65,536 simultaneous records. Extra edits with a common original state share section bitmaps. If that budget is also exhausted, only the affected column is held. Old whole-parcel holds stay in effect. Both boundary cases cleared the temporary torch and resumed the neighbouring road without losing earlier records. Revert using the matching pre-upgrade world.

## CP8 · v1.2.1-cp8 · 时限与权限 / Deadlines and permissions

- **声望簿**　司法记录分别计算驱逐和拒市到期时刻。36 点对照中，最初显示 210 秒后可返回、630 秒后可交易。驱逐结束时，拒市还剩 420 秒。第 12,600 刻转为观察，交易恢复并执行当前报价。两个时点都触发报告刷新。
- **拓境志**　签令资格、现有签令和出发条件分别显示。无叛乱时民心 29 不可签令，30 和 31 可以。高民心不能绕过叛乱。已有授权仍能暂停。单纯民心不足不再冻结旧镇和在途队伍，叛乱及现场危险仍有各自的停工规则。
- **交易和赈济**　打开商店和点击交易时核对商人、领地、权限与价格。原报价失效时退回交易栏物品。赈济复核当前案件、付款记录、普通绿宝石余额与冷却期。冷却结束后旧确认仍无效。
- **兼容**　沿用拓境账本格式 5。拓境志通信协议升至 2，请使用配套的客户端和服务端。回退时恢复对应世界副本。
- **文件**　`DragonholdKingdoms-1.2.1-cp8-forge-1.18.2.jar` · 23,817,219 字节。
- **SHA-256**　`0f656ed1ad247714493e0dc6d9039b3f00331ed8dbbc8383968d5ca534e64af3`
- **验证**　CP7 对照复现了 630 秒误报、签令资格偏差及过期交易。独立推演比较 4,395 个时限边界，并运行两万轮经营。干净环境共完成 89 次无头 Forge 启动，含历版对照、冰火传说、存档升级及 CP5 至 CP8 的专项回归。主人权限由隔离测试服中的合成身份验证。未打开图形客户端。

Expulsion and trade refusal now have independent deadlines. New dispatches use the same mandate in the report and at confirmation. Existing routes continue under low morale, while the separate revolt rules still apply. A changed debt, stale relief request, revoked trade permission or outdated price cannot complete the original transaction. The host tests use a synthetic role on an isolated GameTestServer. Ledger edition 5 remains supported and the frontier protocol is version 2.

## CP8-Fix1 · v1.2.1-cp8-fix1 · [Issue #2](https://github.com/kenny245/Dragonhold-Kingdoms/issues/2) · P1

- **户籍**　CP8 在下界发生真实死亡后仍保留原 UUID。修复后，同一服务器的居民沿用原户籍及刻末死亡核验。寒枝堡第 200 刻记空缺，重启后第 12,199 刻仍为七户，第 12,200 刻补回八户。其他七人的身份、职业、交易经验和商品使用次数保持不变。边镇扣一次人口，异维度的死亡地点不会触发主世界同坐标的围城伤亡或龙袭。
- **停工**　二期完工、三期已付、四期进度 39/40。等待让路、避龙、避险在 CP8 的首轮库存为 145/112/125，28 轮后已付到六期。修复后与建筑阻挡组一样，首轮库存为 159/148/149（粮/木/石），28 轮后仍为三期。复工后只付一次 14 粮、36 木、24 石。
- **验证**　独立推演覆盖八类停工和经营连续性。隔离环境共 8 次无头 Forge 启动，含前序对照、实际下界实体、重启及冰火传说。未打开图形客户端。沿用格式 5，无法从旧记录倒推未登记的历史死亡。
- **文件**　`DragonholdKingdoms-1.2.1-cp8-fix1-forge-1.18.2.jar` · 23,817,535 字节。
- **SHA-256**　`b202688cfa0c6e28e6c48eebe6098014ed0a40e23e1a0cf816db03ffd422b49a`

A confirmed death in another dimension clears the original household once. The capital replacement waits 12,000 ticks, including time before restart. A sustained hold preserves paid work and postpones the next debit without interrupting normal upkeep. No save format change.

## CP8-Fix2 · v1.2.1-cp8-fix2 · [Issue #2](https://github.com/kenny245/Dragonhold-Kingdoms/issues/2) · P2

- **改址**　原先即使没有候选地也会宣布成功，首营 1,000 轮后仍冻结。现在明确显示原址及等待原因。每轮最多复查一支原队，仍按原有地形和用地限制选址，名额用尽也能重试。保留队伍、住户和已付投入。默认世界的就近改址对照从 (−864, −352) 改到 (−800, −32)。旧档四次派遣已满时，恢复后仍为四次。
- **撤销**　65,536 / 65,537 / 65,540 处同时待核实，旧版在 512 刻后分别残留 0 / 1 / 4 条。修复后全部为 0，首选地均恢复到 (−864, −352)。常规记录和压缩区段共享每刻 256 次检查预算。启动时从原状态重建复核工作，旧版漏排的记录也能恢复。未加载、建筑未撤销和历史整片保护继续保留。
- **验证**　独立推演核对旧队继续发展、其他队伍可出发、保护区跳过和费用不重复。隔离环境共 12 次无头 Forge 启动，含前序对照、旧档修复、跨进程大批撤销与冰火传说。未打开图形客户端。沿用账本格式 5。
- **文件**　`DragonholdKingdoms-1.2.1-cp8-fix2-forge-1.18.2.jar` · 23,819,118 字节。
- **SHA-256**　`ab3f8a8da085557e2d662d1606e999eb4f652ef4e3c4e96ba4d24863a2d4f67d`

Existing parties retry site selection without another launch. Deferred checks use the protected positions themselves as the recovery source. After 512 ticks with all test blocks loaded and restored, all three batches had zero residual edits. Unverified columns and old whole-parcel holds remain protected.

## CP8-Fix3 · v1.2.1-cp8-fix3 · [Issue #2](https://github.com/kenny245/Dragonhold-Kingdoms/issues/2) · 城防规则

- **判定**　已勘验城镇的守备征调、围城防御、地图标记和领地范围共用已完工等级。后续工序受阻时，原设施继续有效。未到访城镇保留远方推演。既已参战的兵员仍沿用原名册。战报在易主或荒废前记录设施与建设计划。
- **独立推演**　CP8 和 CP8-Fix2 的 236 组对照中，45 组的战果或民心等结算值不同，其中 28 组从易主变为守住。修复后两项均为 0。征调对照由 9 人与 12 人变为 8 人与 8 人，实际建成六期后为 12 人。第 86 轮第 8 场铁石林坡，三期与六期筹备组的民心由 42 与 88 变为 42 与 42，建成城堡或从未到访的六期对照均为 88。另验 3,918 个伤亡分支。以上是受控对照，不能据此估计正常游玩中的发生率。
- **Forge 验证**　隔离环境共 14 次无头启动，含冰火传说。实地施工由二期至六期，停工与重进没有额外加成。核对图志传输、围城记录、同刻战损和前两次修正。未目测客户端画面。沿用存档格式 5 和拓境志协议 2。回退时恢复对应的世界副本。
- **文件**　`DragonholdKingdoms-1.2.1-cp8-fix3-forge-1.18.2.jar` · 23,819,571 字节。
- **SHA-256**　`921aa4c861ea98d6f9689df878f1284b6a17b9c62b25dde990c9c2f93fc5dc03`

After survey, only completed districts contribute to a town’s defensive strength. The paired replay found no changes in outcomes across 236 decisions when only the planned rank was increased. The previous builds flipped 28 captures into successful defences. Existing rosters and offscreen development remain intact. The Forge fixture verifies real construction and report data without a graphical client.
