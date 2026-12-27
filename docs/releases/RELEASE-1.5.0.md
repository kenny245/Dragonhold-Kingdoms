# 龙冠诸国 1.5.0 · 王旗与龙骑

**Minecraft Java 1.20.1 · Forge 47.4.23 · Java 17**

[完整 HMCL 整合包](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.0/Dragonhold-Kingdoms-1.5.0-MC1.20.1-HMCL.zip) · [独立模组](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.0/DragonholdKingdoms-1.5.0-forge-1.20.1.jar) · [SHA-256](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.0/SHA256SUMS) · [1.18.2 请用 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10)

## 先选一种开局

把完整 ZIP 拖入 HMCL，导入为独立新实例，建议分配 6 GiB。整合包包含冰火传说、农夫乐事 1.3.4、三相飞龙方块版 2.1.0 和琥珀潮光影。

- **想选国和龙蛋**　创建默认主世界，开启生成结构。用数字键选国，左右键翻页，在最后一页按 Enter 登基。可从原野开拓，或选择本次勘测到的七国首都。装有冰火传说时可选火、冰、电或随机龙蛋。每个世界只签发一份开国选择，重进不会重复发放。
- **想住进龙冠堡**　直接进入「龙冠堡 · 王旗与龙骑 1.5.0」。这张预建地图保留王城、原住民和 14 座市集，沿用原有王国，跳过选国，不会补发初始龙蛋。新建同种子世界不会带入预建王城。

## 从登基到夺旗

1. **选择政体**　封建分封加强封臣与驻军，商邦议会增加商队运力和收购额度，军国体制加快操练并扩大编制，开拓领主降低建营用料。建筑风格、起始人口与资源可以单独调整。
2. **勘验疆域**　在图志内按 **N** 打开国境和实控图层，按住 Shift 悬停看归属。王都周围 2,000 格是国境，初始实控区为 1,000 × 1,000 格。主世界实控区限制敌怪自然生成，保留刷怪笼、入侵和事件。按 **G** 在营建界面找地，建成合格营地或夺取据点会改变实控范围。
3. **指挥军队**　在 **J → 军事** 按 **H** 看兵种与龙巢，长按 **V** 下令。步兵和骑兵可与水路部队、轻型空骑协同。冰火传说提供海马、翼蚺和狮鹫。没有它时改用船只、水路步兵和高位弓手。
4. **守卫王都**　每个 AI 王国最多养成一组护国龙骑士，累计 36 个满足条件且实际支付物资的养育日后才能出战。护国龙只在王都危急或大规模交锋时出动，军用龙的攻击受地形保护约束。玩家的私人龙仍遵循冰火传说的规则。
5. **争夺市集战旗**　警钟响起后摊主收摊，平民避难，守军布防。正式宣战后，带至少两名有效战斗人员在旗点附近保持唯一兵力优势 900 刻，20 TPS 时约 45 秒。前半程降旗，后半程升旗。平手、撤离或停战会打断占领。战后转交据点和实控区，恢复民生与贸易。

## 升级已有世界

**继续玩 1.20.1 的 1.3.x 或 1.4.0 世界**　先退出游戏或停服，备份整个世界、配置和模组。移出旧龙冠 JAR，客户端和服务端都换成 1.5.0。保留整个 `data` 目录、全部 `.page`、区域和角色档。已迁移的世界无需再转档，也不会重新选国或改建旧城。请勿用整合包中的地图覆盖自己的进度。

- 公仓先恢复旧票据，再一次性交割。暂时失守按原址封存。原主灭国后，原址实物和可查分仓继续按原账本管理，未分配粮木石用于当地救济和实际改建。个人暂存仍须核对存档，无法证明归属的历史封存资产不会凭空补发。
- 店主、商队和公仓按新的领主与原运单结算。修复了独立服务器交易回执堵塞、边镇仓位误判、占领地停产和多方夺城后的主权问题。
- 拓境账本升至 31，拓境志协议 22，军务协议 5。首次升级会在 `data/dragonkingdoms-recovery` 留存原拓境账本。缺少配套流水时请停止操作并检查备份。回退必须恢复同一时间点的完整备份。
- [早期迁移工具](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.0/DragonholdKingdoms-1.5.0-world-upgrade.zip)只供尚未迁移的早期世界使用。仅处理已关闭的副本，遇到扇区异常请保留原件并反馈。它不转换 Minecraft 版本。

## 兼容性

独立 JAR 可在未安装冰火传说、农夫乐事的 Forge 环境运行。已经存入联动物品的世界请保持模组组合一致。长时间模拟时，部分地区商行可能缺少周转资金。大跨度传送和新地形生成可能短暂停顿。

[政体数值](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.0/docs/dev/ACCESSION-1.5.0.md) · [国境与营地](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.0/docs/dev/DOMINION-1.5.0.md) · [军制与夺旗](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.0/docs/dev/WAR-1.5.0.md) · [构建与验收](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.5.0/source/README.md)

## English · Crowns and Dragon Knights

**Minecraft Java 1.20.1 · Forge 47.4.23 · Java 17.** Import the [HMCL pack](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.0/Dragonhold-Kingdoms-1.5.0-MC1.20.1-HMCL.zip) as a new instance with 6 GiB of memory, or install the [standalone JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.5.0/DragonholdKingdoms-1.5.0-forge-1.20.1.jar).

**Create a default Overworld with structures enabled** to choose a realm, government, architecture, starting population and resources. Ice and Fire adds a choice of one starting egg. The included castle map **龙冠堡 · 王旗与龙骑 1.5.0** retains its original kingdom and 14 markets. The castle and existing saves skip coronation and receive no extra egg.

Press **N** in the atlas to view borders and controlled land. Each capital starts with a claim radius of 2,000 blocks and a controlled core of 1,000 × 1,000 blocks. Build camps and capture towns to expand. Press **H** in Military to inspect units and hold **V** to command them. During a declared war, maintain a clear advantage with at least two combatants near the market standard for 900 ticks to capture a town. Bells warn civilians and guards. Each AI kingdom can raise at most one royal dragon rider. Terrain protection applies to military dragons.

Ice and Fire and Farmer’s Delight are optional. Without Ice and Fire, crews use boats and archers replace airborne troops. For existing 1.20.1 worlds on 1.3.x or 1.4.0, back up the entire world, configuration and mods, then replace the old JAR on both sides. Keep regional data, player files, journals and ledger pages together. Captured stores settle once. Restore the full backup to roll back. Some trading houses may run short of copper in long simulations. Minecraft 1.18.2 remains on [1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.3.10).
