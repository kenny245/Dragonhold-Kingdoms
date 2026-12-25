# 龙冠诸国 1.3.3 · 居民与交易修复

[正式发布](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.3) · [双版本构建与验证](https://github.com/kenny245/Dragonhold-Kingdoms/actions/runs/50706729315) · [SHA256SUMS](../../SHA256SUMS)

## 更新和回退

停服或退出游戏，备份整个世界与原模组。已完成迁移的 1.3.x 世界可直接替换同一 Minecraft 版本的 JAR。对话协议由 2 升至 3，客户端与服务端应同时更新。1.2.x 等旧世界请先阅读[迁移说明](../guides/P5-13-HISTORY.md)。

私人交接账本可以读取旧格式，写入时会使用第 2 版。请将世界目录内的 `data/dragonkingdoms_handovers.dat` 和配套的 `data/dragonkingdoms_handovers.dat.*.page` 一并备份。请勿单独删除分页，或将旧 JAR 直接装回已经写入新版账本的世界。需要回退时，恢复完整的升级前备份和原模组。

## 修复

1. 私人交接累计到 2,048 笔后可能停用。现在会将未核销记录分批写入独立文件，再更新索引。存档事件只触发异步核对，清理依据为双方已保存的交接编号。若引用的分页损坏或缺失，会暂停私人交接并保留原账本。
2. 打开商店失败时，店主可能仍要等候 1,200 个游戏刻。现在只有成功建立交易会话后才登记访客。
3. 两版使用相同的 1.3.3 版本号，模组元数据和 JAR 清单一致。避免将使用新对话协议的构建识别成 1.3.2。

本版还包含居民基类调整。王国居民沿用原有实体标识和户籍，停止播放村民待机声。原版村民保留原行为。

## 验证范围

- Minecraft 1.18.2 / Forge 40.3.12 和 Minecraft 1.20.1 / Forge 47.4.23，Ubuntu 24.04、JDK 17。校验依赖、编译、重映射引用、人物、生产与经济测试，以及两个 JAR 的版本字段。
- 各用对应的 1.3.2 正式 JAR 创建临时世界并完成一笔交易，再由新版独立启动两次。核对身份、住址、经验、生命值、私人物品、货架库存、钱包和收据。模拟冻结账户开店失败，再验证正常打开和关闭。
- 两版分别执行 2,176 笔物品交换，覆盖双方各自落后、重复恢复、旧版满账本继续交易、清理已确认分页和缺页时保护原账本。另用临时文件单独核对玩家、单人世界主人、居民区块及异世界标记。日志中测试账本缺页引发的隔离是有意触发的保护。
- 以上使用无头 Forge 测试服务器与临时数据，未覆盖图形客户端、真实多人长时间联机或突然断电。

## English

The two Forge builds fix the private handover limit and failed shop visits, and identify the new protocol with version 1.3.3. Both passed headless checks including two opens of a 1.3.2 world, 2,176 swaps per build and recovery of a full legacy journal. No live multiplayer or graphical client session was tested. Keep the entire world and its handover pages together. Restore the complete pre-update backup when rolling back.
