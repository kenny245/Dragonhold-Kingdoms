# 1.3.10｜冰火龙尸误报、射箭防护与世界生成修复

适用：Minecraft Java 1.18.2 / Forge 40.3.12 与 Minecraft Java 1.20.1 / Forge 47.4.23（两版同步发布）。本版不改动存档格式、网络协议或玩法数值，1.3.x 世界可直接平滑升级。

## 2026-12-26 同版更新

**版本号和文件名仍为 1.3.10。** 两版 JAR 和 1.20.1 HMCL 整合包已更新。已经安装的玩家请退出游戏或停服，备份世界和旧模组，再替换客户端与服务端对应的 JAR。请按 [SHA256SUMS](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.10/SHA256SUMS) 区分新旧包。

- 冰火传说的龙尸、采集中的遗骸和自然生成的龙骨不再触发边镇停工、道路停建、选址危险、居民避险或卫兵攻击。活龙警戒、驯龙保护和击退野龙的救援奖励保留。
- 旧档中已因龙尸停工的边镇，回到附近后会在下一次工地安全检查时解除该警报。若龙尸正好占住施工方块，该处仍会等待实体移开。无需清理整片区域或转换存档。
- 整合包仅替换龙冠模组及包内校验清单，原厂预建世界、光影及其他模组保持原样。

**1.3.10 hotfix**　Replace both client and server JARs and verify the new checksums. Ice and Fire carcasses and skeletons no longer halt work or draw guard fire. Revisit a stalled town to trigger the next safety check. Live dragons still count, and builders still wait for occupied blocks to clear.

源码标签 [1.18.2](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.10/source) · [1.20.1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.10-forge-1.20.1/source)。覆盖前的源码分别保留在 [b13c5d1](https://github.com/kenny245/Dragonhold-Kingdoms/commit/b13c5d1a433b9fdd005c4144a9ed3f41544e9439) 和 [790f3a7](https://github.com/kenny245/Dragonhold-Kingdoms/commit/790f3a7aa037eb59549c58395642febbfed4ec81)。

## 本版变化

| 项目 | 现在会怎样 |
|---|---|
| 冰火传说兼容 Mixin（P0 修复） | `CompatMixinPlugin` 移除 `Class.forName(IafWorldRegistry)`，改为优先查询 `LoadingModList.get().getModFileById("iceandfire")` 并以 `getResource("...IafWorldRegistry.class")` 兜底，不再提前加载目标类。修复 1.3.9 在装有冰火传说时启动报错 `was loaded too early` 导致 `SurfaceSpacing` 龙巢/蚁巢避让失效的问题；未装冰火传说时保持零告警软依赖安全。 |
| 弓手射箭旋转防护（P1 修复） | `Human.Shoot` 抽出 `Human.aimArrow`：发射前校验方向向量长度 `Double.isFinite(len) && len > 1.0E-4`，调用 `shoot()` 后二次校验 `Float.isFinite(YRot/XRot)`，退化零向量或非有限值直接丢弃箭矢，避免 `Invalid entity rotation: NaN, discarding.`。 |
| 世界生成写入与并发安全（P2 修复） | `TownFeature.write` 与 `Discovery.rest` 在目标为 `WorldGenRegion` 时统一前置 `ensureCanWrite(pos)` 检查，超半径安全跳过；`TownFeature.builtColumns` 改为以 `ChunkPos.toLong()` 为键的有界并发 `ConcurrentHashMap` + 不可变 `long[]` 快照 + `WeakReference<ProtoChunk>` 身份校验，并在区块/主世界卸载时清理。 |
| 外邦公仓自动调拨核查 | 复核 `Warehouse.routeKingdom` / `Provision` / `Granary` / `DepotJournal` 归属隔离，确认王国自动调拨严格限定在己方王城与己方在营边镇，不会跨国动用或清空外邦公仓，并在 `StoresChecks` 新增跨国隔离断言。 |
| 仓库与 CI 整理 | 将原散落在 `source/` 的历史文档整理归档至 `docs/{releases,guides,dev}/` 并提供 [文档索引](../README.md)；更新 `check.yml` 补齐 `forge-1.20.1` 推送触发与 `hotfix1310.py` 门禁检查。 |

## 兼容性

- 所有网络通道协议号与 1.3.9 完全一致：拓境志 19、大陆图志 6、商铺 8、声望 7、王廷 4、对话 4、营建 5、民政 4、军务 4。
- 所有持久化账本版本不变：拓境账本 24、司法账本 2、商业账本 7、私人交接账本读写第 2 版并兼容第 1 版。
- 1.3.x 世界备份后直接替换同 Minecraft 版本的 1.3.10 JAR 即可，无需运行旧转档器。1.2.x 及更早世界继续使用本版附带的 `DragonholdKingdoms-1.3.10-world-upgrade.zip`（与 1.3.9 迁移规则一致）。

## 复核入口（在 `source/` 下，Java 17）

本次覆盖更新使用两版独立 Forge GameTestServer 验证。旧包写入停工世界，新包重启后在未采完龙尸的情况下恢复施工。弓手面对半采集龙尸连续 160 tick 未耗箭，换成活龙后正常射击。已核对自然龙骨、居民避险、救援奖励和未安装冰火的启动场景。本次未做图形客户端验收。

```sh
python -B tests/p5/bindings.py
python -B tests/p5/localization.py
python -B tests/p5/cities.py
python -B build.py
python -B tests/p5/supply.py
python -B tests/p5/people.py
python -B tests/p5/expansion.py
python -B tests/p5/hotfix1310.py --ice
python -B tests/economy.py
python -B tests/rules.py
python -B tests/p5/fiscal.py 120 600 2
python -B tests/p5/issue22_runtime.py --production
python -B tests/links.py
```

## 安装或回退

退出游戏/停服，备份整个世界、配置及旧模组，再在客户端和服务端替换同一 Minecraft 版本的 JAR。完整 HMCL 包 `Dragonhold-Kingdoms-1.3.10-MC1.20.1-HMCL.zip` 请导入为新实例（原厂预建世界名保留 1.3.7，实际模组为 1.3.10）。回退时同时还原升级前的完整备份和旧 JAR。
