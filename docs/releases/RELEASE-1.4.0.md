# 龙冠诸国 1.4.0 · 七国市集与行商

**Minecraft Java 1.20.1 · Forge 47.4.23 · Java 17**　[完整 HMCL 整合包](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.4.0/Dragonhold-Kingdoms-1.4.0-MC1.20.1-HMCL.zip) · [独立模组](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.4.0/DragonholdKingdoms-1.4.0-forge-1.20.1.jar) · [SHA-256](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.4.0/SHA256SUMS) · [1.18.2 玩家请用 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10)

白天去磨溪村的风车下看看。摊主可能刚从田里回来，货架上已经摆好米饭和蔬菜汤。问问他认识谁，再跟着商队去下一座镇子，比一比两地的粮价。

## 这次可以玩到什么

- **七国市集**　七座村庄、七座前哨有了围绕水井和地标的市集。摊位、食肆、工坊、公仓和民居沿街布置。各国使用自己的木石、屋顶和旗色。新边镇从第四期开放摊位。铺石路、搭雨棚、砌石基都要从仓库领料。
- **地区贸易**　矿材、木料、砖石和食物共 67 种原版货物。五类产业影响产量、需求和当地报价。商行按库存和资金采购，商队按价差运货。目的地的游商卖出一份，运单就少一份。店主各有自己的库存、货款和收购额度。
- **农夫乐事**　整合包内含 [Farmer's Delight 1.3.4](https://modrinth.com/mod/farmers-delight/version/SiIpcZzM)，加入 4 种作物和 12 道料理。摊位、厨房和宴席可见板条箱、炉灶、厨锅和盛宴。独立 JAR 可单独运行，缺少联动时使用原版货品与装饰。
- **居民作息**　摊主错峰轮班，居民在午间和傍晚聚到井边、摊前和食肆。右击营业中的摊主交易，按 **T** 切换交谈，或用 **K** 直接找他。远处居民减少寻路，商队沿途不会强制加载区块。
- **交易与重进**　公仓新增分类翻页。个人刚存入的物资在存盘确认前由本人取回。补强商铺、公仓、光标和副手物品交接，以及中断后恢复工程的核对。

## 安装和旧世界

1. **新开局**　将完整 ZIP 拖入 HMCL，导入为新实例，建议分配 6 GiB。选择「龙冠堡 · 七国市集 1.4.0」。保留预建王城和原有地形，14 处尚未生成的村哨使用新版市集。附带三相飞龙方块版 2.1.0 与琥珀潮光影，按 **I** 可切换光影。
2. **继续 1.20.1 的 1.3.x 旧档**　退出游戏或停服，备份完整世界、配置及模组。移出旧版龙冠 JAR，客户端和服务端都换成 1.4.0，使用一致的模组组合。保留整个 `data` 目录及所有账本分页，已完成迁移的世界无需再次转档。旧地图沿用登记过的布局和在建工程。想从开局体验全部新市集，请用本版整合包或新建默认主世界。
3. **更早的世界与回退**　[迁移工具](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.4.0/DragonholdKingdoms-1.4.0-world-upgrade.zip)供尚未迁移的 1.2.x 等早期世界使用，请仅处理关闭后的副本。工具不转换 Minecraft 版本。回退须一起恢复升级前的世界、模组和配置。移除农夫乐事前也请完整备份，缺失物品可能在保存时丢失。

## 兼容性与已知限制

本版拓境账本 26、商业账本 9，拓境志、大陆图志和商铺协议分别为 20、7、10。请勿混用新旧客户端或单独回滚某份账本。

在缺少反向贸易的长期模拟中，部分商行的铜币可能逐渐集中到少数产粮镇，影响后续采购与发车。此项仍待平衡。大规模战争、多人同时交易和不同光影配置下的表现会有差异。

[地区贸易](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.4.0/docs/dev/MARKETS-1.4.0.md) · [市集与七国配色](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.4.0/docs/dev/BOROUGHS-1.4.0.md) · [游商和作息](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.4.0/docs/dev/MARKET-LIFE-1.4.0.md) · [构建与验收](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.4.0/source/README.md)

## English · Markets of the Seven Kingdoms

For **Minecraft Java 1.20.1, Forge 47.4.23 and Java 17**. Import the HMCL ZIP as a new instance and open **龙冠堡 · 七国市集 1.4.0** for the castle and all 14 new market districts. The pack includes Farmer's Delight 1.3.4, Triune Wyverns MC 2.1.0 and Amber Tide shaders. Farmer's Delight is optional for the standalone mod.

Visit village and outpost markets, follow caravans and trade 67 vanilla goods plus 16 optional crops and dishes. Local industries and stock influence prices. Right-click a vendor to trade, press **T** to talk or use **K** directly. Workers take shifts and gather in town at midday and dusk. Distant residents use less pathfinding.

Back up the entire world, configuration and mods first. Replace the previous JAR on both the client and server. Existing 1.20.1 worlds on 1.3.x retain their recorded layouts and do not need the legacy converter. Restore the full backup to roll back. Some trading houses can run short of copper in long simulations with little return trade. Minecraft 1.18.2 remains on [1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10).
