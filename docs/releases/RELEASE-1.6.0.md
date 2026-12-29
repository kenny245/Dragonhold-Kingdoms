# 龙冠诸国 1.6.0 · 治国有道

**Minecraft Java 1.20.1 · Forge 47.4.23 · Java 17**

出城前，按 **J** 给总管交代一件事。回来时，总览会告诉你哪座设施已经验收，哪一车物资真正进了仓。点击记录，就能去现场看看。

[独立模组](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/DragonholdKingdoms-1.6.0-forge-1.20.1.jar) · [完整 HMCL 整合包](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/Dragonhold-Kingdoms-1.6.0-MC1.20.1-HMCL.zip) · [文件校验](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/SHA256SUMS) · [操作指南](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/GOVERNANCE-1.6.0.md)

## 先试这三件事

1. **交代国事**　可选自己管理、离城后照料民生或常驻总管。给总管设置目标、地区、设施和每日用料上限。托管与拓境令可以分别暂停，君主在民心低落时也能撤回授权。已撤销的托管工程需要另行批准才能重建。
2. **建一座设施**　从准星指向的地块开始勘验，比较朝向和备选位置。签单前能看到这次用料会让下一支开拓队还差多少资源。工人负责领料和施工，撤单时只退未用的材料。目的仓受损时工人会找可用的替代仓。分封或易主导致授权失效时，须由现任君主接管。
3. **出门补给**　从总览查找有货的食物、建材和工具店，或查看附近可调的护卫。到王都公仓按住 **Shift** 右击面包，用余粮补至最多六个普通面包。副手里的普通面包也计数。居民口粮、已签工单和私人暂存优先。

按 **Shift + J** 打开图志，在街道图按 **C** 找店、按 **B** 看陆路出口。城门建议只看已加载的地形。沿海城市仍可能建在岛上，水门和未知路段可以手动选择。

## 存档、物流和交易

- 村社车队到仓后可由居民接货，缺人时可到仓签收。部分货物满仓时，余货保留在原车，其他物资可继续运输。正常保存不会解除办事员的认领。
- 回放前会先检查收据是否完整。公仓遇到争议补给回执时，保留原有工单和实物证据，封存相关仓位。首次分封前会核对当地可收货空间，避免拨出的物资无处入库。
- 修复了工人所在区块短暂失去追踪后可能无法继续工作的问题。检查工作站时单独寻路，街道不通时不会误占柜台，原来的行走路线也不会被改写。
- 直属边镇的街边商铺可以在镇域外营业。修院与风盐集市沿用当地货单。王国总览按实收显示，营业和库存会随店主、额度及现场状态变化。

## 安装与升级

**全新安装**　把完整 ZIP 拖入 HMCL，导入为独立实例，建议分配 6 GiB 内存。内含冰火传说、农夫乐事 1.3.4、三相飞龙方块版 2.1.0 和琥珀潮光影。新建默认主世界并开启结构生成可选国登基。预建「龙冠堡 · 治国有道 1.6.0」保留王城、居民和 14 座市集，沿用原有王国，不补发龙蛋。

**继续已有 1.20.1 世界**　先退出游戏或停服，备份整个世界、模组与配置，再移出旧龙冠 JAR，同步更新服务器与客户端。保留整个 `data` 目录、所有 `.page` 文件和玩家数据。无需重置存档或重新选国。1.5.1 的第 31 版账本升级后不会重做历史公仓交割。新版写入第 32 版拓境账本和第 3 版公仓日志，回退时请恢复升级前同一时间点的完整备份。

冰火传说和农夫乐事均为可选联动。已经使用联动内容的存档请保留相应模组。仅未迁移的早期存档需要[旧居民迁移工具](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/DragonholdKingdoms-1.6.0-world-upgrade.zip)，请只对关闭的存档副本操作。该工具不能转换 Minecraft 版本。

[验证记录与已知限制](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/VERIFY-1.6.0.md) · [构建与协议](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/source/README.md) · [提交问题](https://github.com/kenny245/Dragonhold-Kingdoms/issues)

## English · Governing the Realm

**Minecraft Java 1.20.1 · Forge 47.4.23 · Java 17.** Get the [standalone mod](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/DragonholdKingdoms-1.6.0-forge-1.20.1.jar) or import the [HMCL pack](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/Dragonhold-Kingdoms-1.6.0-MC1.20.1-HMCL.zip) into a new instance with 6 GiB of memory.

- Press **J** to choose duties for your steward, set daily spending limits and review completed work and actual deliveries. You can revoke authority during unrest. Expansion requires its own charter.
- Survey from the crosshair and compare sites. Check what your next expedition would lack before signing. When you cancel a project, workers can return the unused materials and redirect a load if the receiving depot is lost. A change of authority requires the new ruler to take over the order.
- Find merchants with stock, locate available guards or visit the capital depot. **Shift + right-click** the bread tab to top up to six plain loaves, including bread in the off hand. Resident meals and existing commitments come first.
- **Shift + J** opens the atlas. Use **C** on a street map for counters and **B** for nearby land exits. The survey uses loaded terrain and leaves the original city layout intact. Coastal capitals may still be on islands.
- A worker who returns to tracking can resume the same job. Residents verify a real route to a new workplace without disturbing their current route. A blocked counter stays vacant until access returns.
- A cart with one saturated cargo type can still transport other supplies. Routine saves keep the receiving clerk assigned. Incomplete journals stop before the first transfer. Disputed supply receipts protect the stock and existing pledges. A new fief must have room for its endowment.

For a fresh coronation, create a default Overworld with structures enabled. The included castle map retains its existing kingdom, original residents and fourteen markets. Ice and Fire and Farmer’s Delight are optional for standalone installations. Keep any mods required by your world.

**Upgrading an existing 1.20.1 save**　Close the game or server and back up the whole world, configuration and mods. Replace the old Dragonhold JAR on both sides. Keep all data files and pages. Edition 31 saves retain their earlier depot settlement. The new frontier ledger uses edition 32 and the depot journal uses edition 3. Restore the entire backup to roll back. Only very early worlds require the [legacy resident tool](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/DragonholdKingdoms-1.6.0-world-upgrade.zip).

[Field guide](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/GOVERNANCE-1.6.0.md#field-guide) · [SHA-256 checksums](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/SHA256SUMS)
