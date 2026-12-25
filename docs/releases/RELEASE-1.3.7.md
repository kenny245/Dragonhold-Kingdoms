## 龙冠诸国 1.3.7 · 自由拓境与王国财政

本次正式版包含 1.3.6 的扩张调整。玩家和七个邻国都能继续向外建城，取消每国 4 座、全图 32 座的旧上限。可用土地、补给距离、人口、物资和派遣间隔仍会影响开拓。

### 开拓前先看王库

- 按 **J** 打开政务界面，在「粮食与王库」的「王室钱箱」查看近五个完整游戏日的粮木石净收支、安全储备和续建后可用余量。
- 自动开拓会预留从营地建到工坊的物资，共需 32 粮、60 木、26 石。财政吃紧时会暂缓派遣和高阶升级，恢复后自动继续。手动指定地点仍可按开营条件签发，可能缺料时会提前提示。
- 王库出现缺粮或储备不足时会有政务来报。按 **Alt + J** 查看政务簿。

### 远处的边镇也参与生产

- 田庄提供余粮，工坊产出木石，村镇可出售当班余粮。人手、地力、民心、灾害、围城和运输都会影响入库。林木会再生，矿藏会耗尽。居民接管生产时继承已开采额度，避免重复结算。
- NPC 王国会为分封预留物资，封地自行经营并通过运单缴粮。领主堡可以支援缺粮的封地。玩家王国需要先启用覆盖边镇的托管。
- 修复单项满仓阻塞其他货物运输、兵力满编后仍扣募兵费用的问题。出征前会留出守军和赈济经费。

### 下载与旧档升级

| Minecraft Java | Forge | 安装包 | 对应源码 |
| --- | --- | --- | --- |
| 1.18.2 | 40.3.12 | [下载 1.18.2 JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.7/DragonholdKingdoms-1.3.7-forge-1.18.2.jar) | [v1.3.7](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.7/source) |
| 1.20.1 | 47.4.23 | [下载 1.20.1 JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.7/DragonholdKingdoms-1.3.7-forge-1.20.1.jar) | [v1.3.7-forge-1.20.1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.7-forge-1.20.1/source) |

**请先退出游戏或停服，备份完整世界和原模组。** 使用 Java 17，按 Minecraft 版本选择一个 JAR，替换旧版并同步更新服务端与客户端。

已完成迁移的 1.3.x 世界直接换包，保留原配置、交接账本及所有 `.page` 文件。拓境账本升级到第 24 版。回退时需一起恢复升级前的世界备份和原模组。

从 1.2.x 等早期版本升级，请先读[迁移说明](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.3.7/source/P5-13-HISTORY.md)，在关闭的世界副本上使用[旧世界迁移工具](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.7/DragonholdKingdoms-1.3.7-world-upgrade.zip)。迁移工具不会更改 Minecraft 版本。

[SHA-256 校验清单](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.7/SHA256SUMS) · [平衡测试与复跑方法](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.3.7/source/DEV-1.3.7.md)

### 构建与验证

| Minecraft | 构建记录 | 已测试的代码 |
| --- | --- | --- |
| 1.18.2 | [GitHub Actions](https://github.com/kenny245/Dragonhold-Kingdoms/actions/runs/50729547103) | [117544c7](https://github.com/kenny245/Dragonhold-Kingdoms/commit/117544c72c39977e6a46b40425775e03f089566f) |
| 1.20.1 | [GitHub Actions](https://github.com/kenny245/Dragonhold-Kingdoms/actions/runs/50729544882) | [286c31e6](https://github.com/kenny245/Dragonhold-Kingdoms/commit/286c31e6868d4c25de66b634578430266b5b34b2) |

- 每版完成 10,000 局战略模拟，每局 1,000 轮。场景包括普通、贫瘠、富饶、持续战争、灾荒断路和离境托管。两版的逐局结果完全一致，另通过 20,000 轮长测和存读档对照。详见[沙盘报告与复跑方法](../dev/DEV-1.3.7.md)。
- 这些数据来自固定测试场景。多人联机、实际区块加载和第三方模组兼容性仍需实机验证。
- 发布使用上表构建产生的原始 JAR。发行提交仅更新说明、校验清单和迁移工具的打包文件名。用 [SHA256SUMS](../../SHA256SUMS) 核对两份 JAR 和共用迁移包。

## English

Dragonhold Kingdoms 1.3.7 removes the old settlement limits for all eight realms. Land, workforce, supplies, distance and dispatch intervals still matter. Open **J → Food and treasury → Treasury** to review the last five full days. Automatic expansion sets aside supplies for the first three stages. You can still sign a charter manually when supplies are tight.

Remote settlements produce goods according to local labor and resources. Quarries are finite. Production carries over when residents take over the work. Full storage bays no longer hold up unrelated deliveries, and a full roster no longer pays for recruits who cannot join.

Use Java 17 and install only the JAR matching your Minecraft version. Stop the game or server and back up the entire world and old mod first. Use matching client and server builds. Converted 1.3.x worlds can upgrade directly. Keep the handover ledger and all `.page` files. For earlier saves, follow the [migration guide](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.3.7/source/P5-13-HISTORY.md) on a closed copy. Restore the complete backup and old mod to roll back.
