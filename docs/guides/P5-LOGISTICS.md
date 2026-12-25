# 众生 · 粮仓、生产和店铺

> 首轮验证记录保留原状。1.3.0 在此基础上增加了[职业和税款](P5-COMMERCE.md)、[王城远田](P5-RETURN.md)与本文末尾的独立存档恢复。

1.3 的离城交接、种子补给和单仓预留见[收获与回城](P5-RETURN.md)。以下保留前一阶段的现场基线。

本页记录 P5 的生产分支。测试环境为 Minecraft 1.18.2、Forge 40.3.12 和 Java 17。生产分支的测试玩家、村民和工地都在隔离目录内。整合版另行核验统一人类、家庭、王令、远征和客户端。

## 1.3 公仓取放与异常恢复

连续取货时，暂时关窗或改开另一间公仓仍保留鼠标到背包的槽位变化。下一笔交割把这些变化连同货物数量写进同一张收据。只在存档中的相关格位和收据相符时补齐缺失的一方。换维度、重生或退出时清空临时记录，已写入的收据仍随世界保留。

如果出现「已封存」，请完整保留当前世界及原备份。管理员启用诊断后，可用 `/dragonhold stock trace <x> <y> <z>` 查询仓位、收据编号和封存清单。该仓余货不能领取或拿去生产，拆仓也不能使它们掉落。其他正常公仓继续工作。恢复时使用同一时点的完整世界备份，单独删除账本会破坏核账依据。

## 玩家可以怎样查账

- 龙冠堡的公仓顶部有干草纹，侧面为木桶纹。靠近右击可以取放，按住 Shift 点物品可直接入库。捐进公仓的物品归公。获准调拨的人空手潜行右击可查最近五笔收支。公仓不接漏斗，原箱、私人箱和奖励箱保持原样。
- 实际取货会改变库存。未经许可拿取外邦公仓物资，目击者可以报案。仓毁后原址换个箱子不会恢复财物。
- 农夫只收已经成熟的登记作物，补种要有种子。满载、收工或田垄无活时才送货。原粮不能直接当餐食。领到三份小麦，在有效工位加工一块面包。缺一份就开不了这炉。
- 店主的现货、零钱和限额按本人区分。移动或换期不会补货，同一户位的继任者接手余货。公共订单共用额度和订单预算。三块面包为一批，只有两块时整批成交不会扣钱。
- 启用前请备份完整世界，保留原 JAR 和依赖。新拓境账与商业账写入后，回退要恢复升级前整份副本。直接换回旧 JAR 或单独删账本不能安全回退。

## 龙冠堡地块和初粮

地点只有在模板带有王城标志，相关区块已加载，地标、地面和空位均通过核验后才会启用。所有坐标均为世界方块坐标。表中为标准开局总额 80 份的分配，原账不足时按已有余额收缩。未核实的点不发货。玩家新建仓不附送开局物资。

| 地点 | 仓位 | 初粮 |
| --- | --- | ---: |
| 喷泉市场橙蓬摊 | (-21, 71, 22) | 34 |
| 金穗圩田粮仓 | (-228, 71, 141) | 14 |
| 内田 | (-111, 71, 101) | 12 |
| 海棠客栈 | (110, 71, -19) | 4 |
| 铸铁行会 | (-113, 71, -24) | 2 |
| 银汐矿井 | X 为 -169、-151，Y 为 13、-19、-51，Z 为 -29 | 六处各 2 |
| 林地 | (-263, 69, 28)、(-231, 71, -33) | 两处各 1 |

矿道在同层领餐。家庭从附近公仓支取抚养用粮时，取后本仓至少留四餐，仓群至少留二十四餐。预留给工程的物资仍能在原仓看见，不能再拨给军队和家庭。原王库一粮按一份现成口粮承继，历史经营金保留原单位，未折算金币。

下表按建城脚本和登记公式计算生产候选格。现场还会核对作物、成熟度、保护、入口、距离和视线，候选格数不能当作实际收成。

| 地块 | X、Z 范围及通道 | 生产候选格 |
| --- | --- | ---: |
| 西圩麦田 | X -305 至 -262，Z 75 至 92、98 至 116、134 至 151 | 2,200 |
| 西圩薯田和胡萝卜田 | 同一 X，Z 157 至 174、179 至 196 | 720、720 |
| 东圩胡萝卜田和甜菜田 | X -246 至 -212，Z 75 至 92、98 至 116 | 576、608 |
| 瓜田 | X 从 -246 和 -218 各起三组，Z 168 至 187，只收果实 | 南瓜 240、西瓜 240 |
| 内田 | 四片外框西北角依次为 (-137,86)、(-109,86)、(-135,104)、(-101,121)，扣除边框和水格 | 麦 316、胡萝卜 269、甜菜 274、薯 217 |
| 甘蔗和甜浆果 | 圩田南侧水渠、内田两岸、原有两处莓园 | 332、52 |

共 6,764 个作物候选格。圩田主道沿 X -254 和 Z 125，田间小路沿 Z 95、154、176。磨坊有烟熏炉 (-197,71,144) 和 (-197,71,148)，粮仓内有工作台。矿工使用已核准的 25 个有限作业面，每处最多八份，深层西侧临空面排除。林地只处理清单上的 12 株树，每株最多三段。边镇木垛、石面和成熟作物不会定时回填。

## 数据与验证

`Expanse.Stores` 管可拨余额和预留，`Warehouse` 管分仓位置和原料。`Granary` 是原版六行菜单的服务端入口。`Fields` 复核方块、可操作距离、保护与实际掉落。`Harvest` 管在途、炉次和交铺凭据。工班、作业和仓位随 `Ledger` 保存。店铺到账须先证实原粮仓一侧已经存盘，重新读取同一凭据不重复补货。

`TradeArchive` 版本 6 保存实名经营者、户位承接、商货、零钱、代收税和开局拨付来源。新账由区域备货账户一次建立，王城按 160 份、其他七国各 96 份、独立旗各 32 份准备，单份周转金 480 铜。只有获得经营授权的人按实际货目从中领取。孩子不直接领创始配给。公共订单的预算每国 2,400 铜。旧商业账有据可查的余货按每批件数承继，显式零库存保留零。已代收税与经营金分账。

七国每个已授权村社有两名收割者、一名面包师、一名伐木者、一名石工和一名车夫。乡村工班占用固定的两片 18 格抽象田、种子、料场和运力，不占用玩家可采的方块。木料和石料有总限额。未派人、撤走车夫、断路和仓满均会限制交付。玩家王城没有离城工班自动进项。

在 `source` 内配置项目依赖后可重复以下检查。生产分支的隔离构建 SHA-256 为 `ce0e7c8a07266766d7cfc2282ea588cd4184f71da3b4ae61e128601c37c58723`。它用于规则和压力试验，不能代替整合版散列。无头案例在各自代码检查点上运行。

| 入口 | 实际观察 |
| --- | --- |
| `python -B tests/p5/supply.py` | 无生产者、无接收方、无收入、禁战时签令十轮为 72 粮、76 木、45 石、41 经营金，400 轮为 60、76、45、41。未签令始终为 80、76、45、42。历史三版签令十轮为 112、106、65、46。两仓预留、7+5 部分签收、同址回放和封地工班守恒通过 |
| `python -B tests/quiet.py crownStores` | 26 项。快捷移动、数字键、拆分、归还、预留取消、远距离拒绝、拆仓只掉一次和私箱对照 |
| `python -B tests/quiet.py reuse crownHarvest` | 版本 6 实测 150 项。取走 0、3、12 小麦，分别做出 4、3、0 面包。正常组卖 3 收 11 铜，短缺组不扣款。首株 40 刻，未成熟作物不变，Forge 取消不发货 |
| `python -B tests/quiet.py reuse crownMine` | 真实封顶矿道寻路，第 61 刻采得一份，第 106 刻送达，封路 300 刻零入账，解封后再签收一次 |
| `python -B tests/quiet.py reuse crownTradePair` | 37 项。同行 A 卖完 36 块面包并收满 80 根胡萝卜后，同行 B 仍有自己的 12 批库存和 10 批收购额度。A 换柜并经过两期仍无货 |
| `python -B tests/quiet.py reuse crownTradeWalk`、`python -B tests/quiet.py reuse crownTrade` | 247 项营业、服务、原版交互及报价回归。第二组含 15,822 项钱袋、交易恢复和损坏档案检查，另有两万轮归档压力测试 |
| `python -B tests/keeper_archive.py`、`python -B tests/economy.py` | 旧商业档 v1–4 读取、稀疏单据、继任、同业隔离、订单与已定收购条款通过 |
| `python -B tests/rules.py` | 民心三组在相同来源下第 42、31、27 轮完成首座城堡备料，无供给组在工坊阶段缺木停滞 290 轮并最终弃镇。两万轮存读 426 次无分歧。规则 8,899 项，边拓 440,155 项 |
| `python -B tests/defence.py` | 需完整 Git 历史。从 c135eb6 导出交战前输入，用候选独立裁决原 236 对、旧自治 19 对及当前供给下 6 对。所有未建成设施均未获防守收益 |
| `python -B tests/scale.py` | 五轮独立推演，32 镇、两万经营轮。每轮中位 18.127 微秒，100 轮批均值 P95 为 26.587 微秒。没有计入实体、区块、图形端和磁盘开销 |
| `python -B tests/campaigns.py --maps 5 --watches 2000` | 五个首都布局各 32 镇。用固定的合成村社补足仅含首都的布局夹具。共 13 场战争，种子 42 未自行开战 |

旧的对照允许无人增产。供给版对照固定三批外部物资，每批各 300 粮木石，从真实有限的源仓出货，检查每批两端守恒。长期政令压力组另用 64 批明确的供给。旧守城样本 154、500 在无补给时分别剩 0、54 粮，显式交付 8、5 后仍严格核对旧值 8、59 及原战果。初次无供给测试、首次矿工无路、早期仓位悬空和第一次工单重放冲突的日志保留在开发工作树的 `.build` 中。

**边界**　离城工班用独立抽象地块，尚未证明所有卸载的原版田格能逐格远演。矿井按有限作业面扣减储量，保留矿道衬墙。生产分支只验证了部分中断位置，普通仓位与玩家文件在断电瞬间的全部组合、第三方保护模组、每个旧世界升级样本及实机视频需在整合阶段另验。早期商业档 v5 跨进程故障点试验已运行，不能直接替代 v6 的所有断电试验。

## Player notes

In 1.3, moves between the cursor and your backpack survive closing and reopening the granary before your next transfer. If a transfer conflicts with saved stock, the storekeeper seals the affected bay. Its contents stay on record and cannot be collected, consumed or dropped by breaking the block. Other intact bays remain available. With diagnostics enabled, operators can use `/dragonhold stock trace <x> <y> <z>` to inspect the retained stock and receipt number. Preserve the whole world and use a matching full backup for recovery.

Use a marked granary at close range. Shift-click to donate. Sneak and use the block with an empty hand to see recent receipts if authorised. Taking public goods without permission can lead to a report when a witness sees it. Private chests, exploration rewards and hopper inventories remain separate.

Farmers cut mature crops and need real seed to replant. Three wheat make one loaf. Rations, construction and armies draw on the available balance. Each trader has a separate purse and stock. Moving a counter or entering another trading period does not replace missing goods. A successor inherits the remaining goods. Public orders still share their published allowance.

Back up the entire world and keep the original mod and dependencies before upgrading. Restoring the complete pre-upgrade copy is the supported rollback path. It discards later progress.
