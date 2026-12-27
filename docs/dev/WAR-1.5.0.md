# 1.5.0 开发版 · 王旗与龙骑

适用于 Minecraft 1.20.1、Forge 47.4.23、Java 17。请在独立实例中新建默认主世界并开启结构生成。旧世界保留原有王冠、军籍和货仓，不会补发龙蛋或要求重新选国。

## 从沙盘到市集

1. 进入军事页，按 **H** 查看军种和八国龙巢。派兵前把卫兵编入队伍。长按 **V** 打开军令轮盘。骑手和步兵沿用同一套集结、进攻和撤退指令。
2. 探明目标后，从远征沙盘选择王都、村庄或前哨的旗点，或选择合格的边镇。涉及玩家时必须正式宣战。检查军粮和反攻风险，宣战与出兵分别签署。敌国占领的旧都按当前旗主判定。
3. 进入警戒区或在镇内交火会触发警钟。靠近市集查看旗名和战况提示。占领需要本方在旗点周围 10 格、上下 4 格内至少有两名有效战斗人员，并持续 900 个服务器刻占据唯一兵力优势。20 TPS 时约 45 秒。盟军与第三国不合并计数。生存模式君主可以给本国士兵助阵，独自站在旗旁无法占城。
4. 前 450 刻降旗，后 450 刻升旗。同数、撤出、停战、阶段中断或换攻方均重新计时。易主后播放号角并通报全境。战旗由两个临时展示实体构成，不占用方块，不掉落战利品。低顶棚下改用短旗。展示实体消失或无处放置时，仍以已核验的真实广场为中心计时。固定建筑保留原装饰旗，营建边镇仍按原有保护规则更新可更换的标记。
5. 在 **J** 图志中按 **N** 看国境和实控。易主只移交相应据点的控制区。夺下一个村庄不会自动拿下王都。王都失守仍遵守迁都、反攻与王廷解散的既有规则。

## 军种与回退

| 岗位 | 装有冰火传说 | 未装冰火传说 |
| --- | --- | --- |
| 陆上近战 | 盾卫、长柄兵、原版马骑兵 | 同左 |
| 水路 | 海马骑手近岸巡逻、突击和登岸 | 原版船与水路步兵 |
| 远程 | 翼蚺、狮鹫轻骑与留守弓手 | 弓手在阵列或接敌时寻找可达高地 |
| 王国护卫 | 每国至多一组护国龙与骑手 | 隐藏选蛋，现有养育进度暂停，不扣粮木 |

岗位来源为现有军籍、驻地岗、巡逻与战役席位。`WarMounts` 用岗位和职责确定军种。营地、地形、弹药与净空决定是否实际骑乘，水兵在没有合适水面时步行。只接管本次军务生成的坐骑，玩家的马和宠物不受征用。临时坐骑不落盘，离岗、下马、死亡和卸载会清理。军籍记录骑手身份、位置、箭矢与伤势，重新出现时以地面或水面为准。军用骑乘物不提供免费掉落或经验。守卫可识别有在役敌方骑手的军用坐骑、护国龙及其部件，命中时重查外交状态。普通宠物和脱离军令的坐骑不因此成为目标。

## 龙巢

- 开局检测到冰火传说及三个蛋的注册项后，玩家领取一枚可选或随机蛋。玩家养育遵循冰火传说自己的规则。玩家王国不再生成后台护国龙。其余七国各从一枚确定属性的龙蛋开始。
- 服务端每个战略日最多结算一次。王都必须在手、国库至少 12、兵力至少 6，并通过财政余量检查。前 6 个合格日每天用 1 木，之后 30 天每天用 2 粮。累计 36 个付费日成军。财力不足时不推进，也不追补中断日。受伤后仅在休整并支付口粮时每天恢复最多 5 个百分点。
- 护国龙仅在王都警报下附近有真实敌人，或双方原始编制至少 12 攻、8 守且已经接战时出动。要求真实敌手在现场，未观察区不生成实体。用世界军籍和国家派生唯一龙、骑手身份。任一方阵亡则永久退役，卸载保留伤势。
- `Aerie` 只对军用龙禁用地形破坏。拦截冰火的方块破坏、吐息与蓄力毁地事件，拒绝对应的 Forge 破坏和爆炸。战斗使用视线检查、直接伤害及元素粒子。每 8 刻在当前和预定位置附近抽查已加载的屋顶高度，转弯前优先爬升。不会全局修改 `mobGriefing`，也不替玩家的私人龙关闭原模组规则。不能确认保护钩子时停止投放护国龙。

## 警报与主权结算

- `BannerSiege` 在玩家附近用 512 格空间分桶找据点，每 10 刻对已登记部队采样，警戒半径 272 格。有效交火也会报警。存在持续争夺时逐刻检查。旗点须进入已加载现场，玩家距离不超过 104 格。夺旗高度使用原始测绘坐标，0 号原野王都也遵循这条规则。屋顶遮挡时可缩短旗杆或暂缓显示，计时仍按原坐标判定。远处仅能听到警钟，不能锁死后台战局。
- `WarAlarm` 在警报开始时敲响已加载的钟，暂停该镇交易和交谈，居民撤向可达的床位或公仓，携带中的货物和身份不变。守军按岗分守城门和市集，不覆盖已有军令。没有新威胁 120 刻后解除，易主即时撤旧岗、恢复作息，真实援军可以再次触发。
- `Expanse.militaryTitle` 统一处理固定据点、实景边镇和已有战役。现场由战旗裁定，离开后按原战略节奏推演，不能同时扣除两次战损。`titles` 按地理编号记录变更，`titleSeals` 使旧军令在夺回后也失效。边镇继续使用 `occupier` 与 `seal`。沙盘签署时重新核对部队、所属、关系和库存。
- 1.5 新世界的固定村哨首次开设分仓时，各分配至多当时可用粮、木、石的六分之一。只记账内划分，王都未加载也不会把全国产物划给最先到访的村庄。旧档保留原有实物分配。固定公仓暂时失守时按原址封存，原主不能远程支出，新主不能提取对方的全国余额。民政登记易主时，商行先退回不再有效的预付货箱，再同步当地店铺与地区市场的领主。无需点击柜台或等待下一轮。到站游商按原合同归还未售货物与实收款后返程。民用合作社可以在警报解除后使用已核验的本地农场，缺粮时由现有库存支付有限救济。收复后原单据继续有效。边镇领主账按旧制交割，战损与在途物资各走原来的结算路径。
- 拓境账本 31，军务协议 5，客户端和服务端用同一构建。1.20.1 不需要冰火传说参与编译。可选验证组合为 Ice and Fire 2.1.13 beta 5 与 Citadel 2.6.3，农夫乐事为另一条独立可选联动。

## 第三国与公仓交割

玩家从第三方手中取得王都或占领军灭国时，未与玩家宣战的在世原主收回王都。已宣战的原主按既有流亡、复国和灭国规则结算。占领第三国的村庄仍只改变对应站点。

进入旧档先备份整个世界。拓境账本首次升级到第 31 版时，加载器在世界 data/dragonkingdoms-recovery 下按摘要保留原始拓境账本，再按旧地址回放凭证。恢复完成后，凭唯一的已签营建单和仍在账上的实体仓位更正辖区。核对已放置仓位但尚未验收、已改外墙和正在拆除的建筑。没有匹配的现行施工单时，才核对已放完全部部件的撤令记录。已拆掉的仓位不参与。边镇自建仓单独记货，不代管全国未分配余额。迁移未完成时不覆盖原账本。回退须恢复同一次整份备份，不可只还原单本账或删除 .page 文件。

原主灭国后，原址实物和有据可查的分仓配额由接管方在原地使用。旧王室的未分配粮、木、石在原账内单列，供民生救济与实际改建使用，不能作为第二份个人可提取库存。打开公仓可查看余额。未清委托保留原单号，个人暂存仍须核对角色和仓库两端，后续改旗不会重复交割。领主和商行资金规则维持原状。

第 28 版虽已记录辖区易主，公仓收据仍按旧领主规则签发。第 29 版起才按实控封仓。第 31 版先按原签发规则恢复已确认的入库，再回放后续存取，最后划分实物和储备。王都在第 29 版之前已经失守的，主权变更计数为零也不能证明原主一直在位。旧仓若经历多次主仓更替，且没有独立配额、原址签收或可核对的主权记录，无法确认的粮木石留作民用。已经交割过的仓库不会重跑分配。

## 复验

在 `source` 目录运行。前四条不打开客户端，后两条仅用于 Windows 的独立 Forge 环境和私有桌面。

```powershell
python -B build.py
python -B tests/p5/supply.py
python -B tests/p5/crowns.py --ice
python -B tests/p5/localization.py
python -B tests/p5/markets_client.py --siege --lang zh_cn
python -B tests/p5/markets_client.py --siege --ice --lang en_us
```

图形演练通过真实沙盘签署宣战，在真实市集放置测试攻方并让其守住阵位，用于复核计时、降升旗、归属、警报和重开。冰火场景压缩农庄生产及养育日数，物资由生产和收支代码结算。测试军队的固定站位和保护仅用于计时对照。骑兵路径、登岸、实伤、龙息防护和死亡重载另有无头 Forge 用例。图形演练不能证明每处地形上的自然攻城成功率或长期多人性能。

## English quick reference

Create a fresh Overworld with structures enabled. In Military, press **H** for the unit guide and the eight royal clutches. Hold **V** for orders. Visit a target, select its standard on the expedition table, review the declaration and issue a march separately. Hold an uncontested numerical advantage within ten blocks for 900 server ticks. At least one real soldier must be present. A ruler can join that soldier, but cannot take a square alone. A tie, truce or withdrawal ends the attempt. Press **N** on the map to inspect control after the horn.

Without Ice and Fire, sailors use vanilla boats and archers seek high ground. An AI realm can train one guardian after six paid incubation days and thirty more days of feeding. It may defend the capital or join a major battle. Military dragons cannot terraform towns. Older worlds keep existing troops, buildings, inventories and orders. Keep a full world backup before updating. The edition 31 ledger retains the original file under data/dragonkingdoms-recovery, reconciles legacy receipts, and then updates verified depot addresses. A dissolved kingdom’s local goods stay at their recorded depots. Its unallocated stores are restricted to relief and civic work. Reopening a save cannot repeat this handover. The loader checks receipts against the authority that issued them. When a former principal cannot be distinguished from a secondary depot, unproven base goods remain in the civil reserve.

A hostile relationship alone does not authorize a military intercept. An undeclared third party recovers its capital when the occupying court falls. Deployed mounts share their riders’ allegiance. A low roof shortens the banner without moving the capture circle. The wilderness court fields up to eight available defenders. Dedicated hosts use each ruler’s playerdata file for settlement. Keep the same optional mods when reloading an established world.
