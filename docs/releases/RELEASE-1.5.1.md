# 龙冠诸国 1.5.1 · 初入王国

**Minecraft Java 1.20.1 · Forge 47.4.23 · Java 17**

[完整 HMCL 整合包](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.1/Dragonhold-Kingdoms-1.5.1-MC1.20.1-HMCL.zip) · [独立模组](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.1/DragonholdKingdoms-1.5.1-forge-1.20.1.jar) · [SHA-256](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.1/SHA256SUMS) · [1.18.2 请用 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10)

## 进城做第一笔买卖

1. **登基**　新建默认主世界并开启生成结构。签署后，游戏分步准备首都和安全落点，再核验出生位置与开局物资。看见进度提示时不用重复确认。签署后中途退出，重进会沿用原选择，继续尚未完成的发放。
2. **找铺面**　按 **Shift + J** 打开图志，按 **C** 优先指向沿街最近的在营商铺，再按切换。金框是入口，绿框是柜台。也可以按 **K** 向居民问路。
3. **找店主**　右击柜台查看营业情况。店主在本城外出时也可能营业，跟随标记，走近本人右击买卖，按 **T** 转为交谈。休息、尚未入住、设施受阻和战时停业会分别说明。
4. **照顾龙蛋**　装有冰火传说时，物品提示和首次放置会告诉你怎么孵化。火蛋放在火里，冰蛋浸水等结冰，电蛋露天淋雨。留在附近，具体时长取决于服务器配置。

## 看清王国能动用什么

- **钱和物资**　随身钱币用于个人交易。王室钱箱按铜币计，公仓采购先暂扣货款，交接后才结算。可在待结订单中查看去向。军政预算按点计，用于军饷、赈济等。自动拓境看粮、木、石储备，缺口和复工条件会分别显示。
- **兵力**　战略兵员反映王国整体军力。在册守卫中，驻守、归队、另有军令和暂不可调的人会单列。附近接令还要看距离与视线。行军受阻时显示人数与大致位置。
- **营地和街道**　营建会分别提示地势、水深、补给距离、占地与缺料等原因。新城公仓选址会检查道路和净空。保留旧城公仓与账本，柜台附近受阻时优先寻找安全站位。
- **稳定性**　改进开局落盘失败恢复和多人等待期间的保护，修复图志初始化异常，减少近处反复改向。整合包同步修正琥珀潮光影中的两处方块匹配条件。

## 安装与续玩

**新安装**　将完整 ZIP 导入 HMCL 的独立实例，推荐分配 6 GiB 内存。内含冰火传说、农夫乐事 1.3.4、三相飞龙方块版 2.1.0 和琥珀潮光影。想体验选国请新建世界。预建「龙冠堡 · 初入王国 1.5.1」保留王城、原住民与 14 座市集，跳过选国，不补发初始龙蛋。

**升级 1.20.1 旧世界**　从 1.3.x、1.4.0 或 1.5.0 升级时，先退出游戏或停服，备份完整世界、配置和模组，再移出旧龙冠 JAR。客户端与服务端须同步更新至 1.5.1。保留整个 `data` 目录、全部 `.page`、区域和角色档。无需重置或重新选国。请勿用预建地图覆盖自己的进度。回退时恢复同一时间点的整份备份。

独立模组可选联动冰火传说与农夫乐事。已有联动物品的存档请保留对应模组。仅尚未迁移的早期世界需要[旧居民迁移工具](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.1/DragonholdKingdoms-1.5.1-world-upgrade.zip)，请只在关闭的副本上操作。该工具不能转换 Minecraft 版本。

## 验证与限制

独立 Forge 客户端在同一种子、32 区块视距下，从确认到登基完成的一次实测为 4.21 秒。另在新世界和旧档副本中通过步行找到店主，完成交易并重进核账。测试还覆盖重复提交、签署中断、存档回读故障和恢复。实际耗时取决于硬件、模组和地形。旧档首次加载仍可能短暂停顿。本版保留现有长期经济与兵员机制，未进行长期多人压力测试。

[玩法与验收](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.1/docs/dev/FIRST-DAYS-1.5.1.md) · [选国与政体](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.1/docs/dev/ACCESSION-1.5.0.md) · [疆域与营地](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.1/docs/dev/DOMINION-1.5.0.md) · [军令与夺旗](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.1/docs/dev/WAR-1.5.0.md) · [构建与协议](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.1/source/README.md)

## English · First Days in the Kingdom

**Minecraft Java 1.20.1 · Forge 47.4.23 · Java 17.** Import the [HMCL pack](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.1/Dragonhold-Kingdoms-1.5.1-MC1.20.1-HMCL.zip) as a separate instance with 6 GiB of memory, or install the [standalone JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.1/DragonholdKingdoms-1.5.1-forge-1.20.1.jar). Ice and Fire and Farmer’s Delight are optional.

Create a default Overworld with structures enabled to choose a realm. The game now shows progress while it prepares your landing and verifies your supplies. If you disconnect after signing, rejoin to finish the same charter. The bundled castle map and established worlds skip coronation and receive no extra starter items.

Press **Shift + J**, then **C** to find a nearby open shop. Gold marks the entrance and green marks the counter. Right-click the counter to locate the keeper, then approach them to trade. Press **T** to talk. Residents can also give directions. Dragon eggs now explain their hatching conditions.

The royal coffer shows copper and pending payments. The strategic budget uses points. Expansion needs real food, wood and stone. Military reports distinguish national strength from guards who can take orders. Camp surveys give more specific reasons for rejected sites.

For existing 1.20.1 worlds, close the game or server and back up your whole world, configuration and mods. Replace the old Dragonhold JAR on both sides. Keep all save files and ledger pages together. Restore the complete backup to roll back. Initial loading can still pause briefly. Minecraft 1.18.2 stays on [1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10).
