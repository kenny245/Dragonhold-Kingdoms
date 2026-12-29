# 龙冠诸国 · 治国有道

简体中文 · [English](README.en.md) · [下载 1.6.0](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.6.0) · [SHA-256](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/SHA256SUMS) · [文档索引](docs/README.md) · [反馈问题](https://github.com/kenny245/Dragonhold-Kingdoms/issues) · [MIT + NO CLAUDE · MITNC-1.0](LICENSE)

**1.6.0 · Forge 1.20.1**　**出发前交代一件国事，回来看看结果。** 按 **J** 查看要务和实收，给总管选定要建的设施与每日限额。签发前先看还够不够下一队拓境，出门时可以找有货的店主、领取公仓富余口粮，或向附近可调护卫下令。[治国有道操作指南](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/GOVERNANCE-1.6.0.md)

[登基与找店指南](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/FIRST-DAYS-1.5.1.md) · [选国与政体](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/ACCESSION-1.5.0.md) · [疆域与建营](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/DOMINION-1.5.0.md) · [军令、龙骑与夺旗](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/dev/WAR-1.5.0.md) · [更新说明](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/releases/RELEASE-1.6.0.md)

此分支维护 1.18.2 的 1.3.10。1.6.0 主线见 [forge-1.20.1](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1) · [1.3.10 SHA-256](SHA256SUMS)

**早上收你粗铁的那位工具匠，傍晚会去哪里？**

你可以跟他走到锻造台，也可以请他去城门值半天岗。等他回来，手上的伤、没做完的活、铺里的货款和他认识的人都还跟着他。隔天走在街上遇到他，直接右击就能买卖。

<img src="images/talk-132.png" width="49%" alt="当面询问居民的工作"> <img src="images/living-orders.png" width="49%" alt="喷泉广场上的阵前军令轮盘">

[远征沙盘](images/living-march.png) · [王室钱箱](images/living-coffer.png)　截图使用龙冠堡地图与可选光影。

[翻开龙冠魔典](images/codex-132.png)查看当前按键。遇到居民，按 **K** 就能边看着他边聊。在 [实景营建](images/works-132.png) 里绕着图纸走一圈，再决定大门朝哪开。

## 选择一个版本

| Minecraft Java | Forge 验证环境 | 模组文件 | 源码 |
| --- | --- | --- | --- |
| 1.20.1 | 47.4.23 | [下载 JAR · 1.6.0](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/DragonholdKingdoms-1.6.0-forge-1.20.1.jar) | [v1.6.0](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.6.0/source) |
| 1.18.2 | 40.3.12 | [下载 JAR · 1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.3.10/DragonholdKingdoms-1.3.10-forge-1.18.2.jar) | [v1.3.10](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.3.10/source) |

**[完整 HMCL 整合包 · 1.6.0](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/Dragonhold-Kingdoms-1.6.0-MC1.20.1-HMCL.zip)**　导入为新实例，推荐 Java 17 和 6 GiB 内存。内含冰火传说、农夫乐事 1.3.4、三相飞龙方块版 2.1.0 和琥珀潮光影。

- **想选国和龙蛋**　新建默认主世界，开启生成结构。推荐种子 `-5377699103830758403`。
- **想住进龙冠堡**　选择「龙冠堡 · 治国有道 1.6.0」。这张预建地图保留王城、居民和 14 座市集，沿用原有王国，跳过选国，不会补发初始龙蛋。

**单独安装**　将对应版本的 JAR 放入实例的 `mods` 目录，使用 Java 17。冰火传说与农夫乐事对 1.6.0 都是可选联动。

**继续玩 1.20.1 的 1.3.x、1.4.0 或 1.5.x 世界**　先退出游戏或停服，备份完整世界、配置和模组，再替换对应的龙冠 JAR。客户端和服务端须同步。旧档无需重置或重新选国。保留角色、账本与所有 `.page` 文件，回退时恢复同一时间点的整份备份。

**更早的世界**　先备份，再对已关闭的世界副本使用[迁移工具](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.6.0/DragonholdKingdoms-1.6.0-world-upgrade.zip)。工具只迁移身份可核实的旧居民，不能转换 Minecraft 版本。[迁移与回退指引](docs/guides/P5-13-HISTORY.md)

## 从一袋小麦认识这座城

1. 跟田工走一段，看他收割、补种，再把麦子送到哪个公仓。三份小麦烤一块面包。搬空仓库，后面的炉次就要等下一趟粮。有人已经领到手的那一袋，仍然能做完。
2. 找个忙不过来的运粮人，按 **K** 交谈。问问工作，听听他认识谁，也可以请旁边的人搭手。帮忙的人接走原单，货到仓门才入账。
3. 回市集看铺面。同行各有各的货、钱袋和收购额度。给工具匠卖粗铁，留意工位和铁镐的存量。外地来的货会受道路和商路影响。
4. 按 **J → 经济** 看粮仓、收支和王室钱箱。王城公仓前空手潜行右击可以存取钱币。商铺代收和路上的税款还不能直接花。
5. 试着在田边盖一座新粮仓，或在 **营建 → 划区营建** 画出 33 × 33 格的授权区。选好建筑与预算后盖印。规划员仍要找可用地面、材料和人手，原来钉选的工程留在原处。

## 王城内外

| 想做什么 | 从这里开始 |
| --- | --- |
| 找店主 | 在图志里按 **C** 轮选柜台，右击柜台查看营业状态和店主去向 |
| 找人、问话、送礼、换物、治疗 | **K** 与眼前的人交谈，按数字选择。店主右击直达交易页，按 **T** 转交谈 |
| 查看八个王国入口 | **J** 打开总览，数字 **1–8** 切页。**Shift + J** 打开图志 |
| 派拓荒队、处理请愿和分封 | **J → Tab** 查看拓境，或在总览进入王廷 |
| 委托建设 | **J → 营建托管** 选择地点、设施和每日预算。托管默认关闭 |
| 查阅来报 | **Alt + J** 打开政务簿，主世界中可从待裁决的弹窗直达相关边镇。**J → 政务簿** 设置提醒范围 |
| 预览施工 | 城内营建默认显示实景蓝图。**R** 旋转，**F** 切地图。自由走动时用 **K** 移到准星，**J** 返回核对，**Shift + J** 退出踏勘 |
| 编队与阵前命令 | **J → 军事** 分组，轻按 **V** 切队，长按 **V** 选择军令，移回中心取消 |
| 亲征、委任、驰援或撤军 | 军事页进入远征沙盘。宣战后另行点兵，撤军与停战分别下令 |
| 声望与赔礼 | **J → R** 查看。托人送赔礼要靠近平静城镇，金额随未结重案变化 |

同一名守卫换岗、远行和回城后保留军纪、操练与伤势。守军主动迎击敌怪，弓手远射苦力怕和野龙。伤害平民的动物按个体追踪。驯龙、坐骑、旁观者和普通家畜有各自的保护条件。民兵退役后回原职。见证弑君会引发追责和战争。

**游玩边界**　主要面向单人游戏。远处公田只推进已核验、能走通的同层湿润耕地，覆盖小麦、胡萝卜、马铃薯和甜菜。林矿按劳力、储量和交付结算。获准的远程营建可临时加载一处工地及邻区。拆除仍需到场。商行按有货源和运力的路线运输，长途段不生成另一份可拾取的货。对战、跨维与其他模组的全部组合尚未穷尽。

[第一天的路线](docs/guides/P5-PLAY.md) · [职业和货目](docs/guides/P5-COMMERCE.md) · [远田与重进](docs/guides/P5-RETURN.md) · [军令与军粮](docs/guides/P5-ARMY.md) · [王位与领主](docs/guides/DYNASTIES.md) · [构建](source/README.md) · [本版验收](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.6.0/docs/releases/RELEASE-1.6.0.md)

## 继续探索

[七国导览](docs/guides/P4-PLAY.md) · [创建世界示例](images/p25-new.png) · [拓荒队](images/release-123-frontier.png) · [王廷](images/release-123-council.png) · [1.2 系列完整玩法存档](https://github.com/kenny245/Dragonhold-Kingdoms/blob/v1.2.54/README.md)

<details>
<summary>1.2 系列历史版本和旧界面截图</summary>

## 1.2.54 · 战时敌意与城防

| Minecraft 版本 | 下载 | 构建环境 | 源码 |
| --- | --- | --- | --- |
| 1.18.2 主线 | [下载 JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.54/DragonholdKingdoms-1.2.54-forge-1.18.2.jar) | Forge 40.3.12 | [主线](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.54/source) |
| 1.20.1 适配版 | [下载 JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.54/DragonholdKingdoms-1.2.54-forge-1.20.1.jar) | Forge 47.4.23 | [适配分支](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1/source) |

两国开战之后，敌国守军不再对敌国国王笑脸相迎，野龙袭城时满城弓手也会真正拉弓迎敌。本次正式版全面理顺战时敌意、守军防卫、冰火龙与镇民互动及司法赎罪规则，**沿用现有全部存档格式，从 1.2.53 无缝升级**。

- **国家交战与远征自卫**　两国进入敌对（`HOSTILE`）时，敌国城防守军会直接拔刀拦截敌国国王（不污染个人案底，停战即刻清零），敌国商铺与市集同步战时拒市。行军与攻城远征军不再当木桩：敌国远征军主动迎敌，中立国远征军遇袭会局部反击；交战中击杀敌国出征/巡逻兵视作合法作战。有目击的弑君证词送达后自动触发两国宣战，并记 4 份重案血债。
- **全敌对生物防卫与冰火龙联动**　驻城守军从固定 8 种原版怪扩大至自动防御一切原版与模组敌对生物、野生冰火龙及袭城威胁（严格保护驯服龙/宠物/坐骑/傀儡/中立生物；苦力怕仅由弓手远程点杀，近战不贴脸引爆）。同步将本模组镇民实体（`dragonkingdoms:pioneer`）加入冰火传说 `#iceandfire:villagers` 标签，野生龙会主动猎杀镇民、镇民遇龙避难、玩家驯龙自动豁免，守军则原地抗空迎战。
- **司法与潜行漏洞修补**　赔款销案须靠近任意和平城镇（如本国城镇或风盐集市），按 `8 + 4 × (重案数 - 1)` 阶梯计价，并解除联机专用服个人销案限制。驯龙吐息、宠物、TNT 与药水云造成的致死/重伤或骑龙主动袭击均归因到主人（非骑乘轻擦豁免，守军绝不砍你的驯龙）；取消绯狼团对骑乘玩家的一刀切免疫；解除本国护民弓手 11 格射程锁死；穿甲隐身按穿甲与持武动态暴露，误伤反击不再免除反杀守卫的罪责。

## 1.2.53 · 王城市集

| Minecraft 版本 | 下载 | 构建环境 | 源码 |
| --- | --- | --- | --- |
| 1.18.2 主线 | [下载 JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.53/DragonholdKingdoms-1.2.53-forge-1.18.2.jar) | Forge 40.3.12 | [主线](https://github.com/kenny245/Dragonhold-Kingdoms/tree/v1.2.53/source) |
| 1.20.1 适配版 | [下载 JAR](https://github.com/kenny245/Dragonhold-Kingdoms/releases/download/v1.2.53/DragonholdKingdoms-1.2.53-forge-1.20.1.jar) | Forge 47.4.23 | [适配分支](https://github.com/kenny245/Dragonhold-Kingdoms/tree/forge-1.20.1/source) |

**这是同版本重发的职业交易修正版。** 已下载首版 1.2.53 的玩家请重新下载对应 JAR，并核对 [SHA-256](SHA256SUMS)。旧包无法读取新版商业账本，升级前请备份整个世界。

在定制龙冠堡里，把 16 个圆石卖给石匠换 6 铜，或者把胡萝卜带给农夫。屠夫收生肉，制箭师收羽毛，绘图师出售商路图。右击店主做买卖，右击原工位查找店主。

- 每位店主独立补货和收购。同城两位石匠各有各的余量。同一位店主换柜台、离开后再回来或重进世界，余量都跟着本人走。商会公开订单仍按全城累计交货。
- 13 种原版职业和冰火传说的抄书吏分别有自己的商品。专门的柜台继续提供住宿、马匹、兑换等服务。

- 原有商铺无需挂图。店主可以离柜、没有个人床铺，但仍须在城内认领有效的原工位。只有增开的制图台商铺需要在展示框里挂商路图。
- 1.20.1 适配版修复了生成风盐集市等城镇的告示牌时可能引发的崩溃。
- 两个 JAR 均只包含模组。普通世界可前往风盐集市等地交易，或在龙冠会面点附近[自设商铺](docs/guides/P4-MARKET.md)。定制主城和居民需另有对应存档。升级时请选择同一 Minecraft 版本的文件，跨版本迁移需单独处理。

## 1.2.52 · 王廷来信

在庭院遇到芮娜，**空手右击她**。右侧的羊皮纸上能看见她的职务、性格和态度。她已有封地时，可以查看当地存粮或追踪领地。有待裁回函时，可以当面答复，也可以展开内政查看详情。

- 世界地图、领地、内政和商铺等界面换上橡木与羊皮纸外观。急件有红色标记，签发和裁定时可见确认倒计时。
- 登记店主在所属城镇内仍可离柜营业，个人床铺不再是营业条件。走近并右击店主本人，柜台可以帮你找人。旧档如提示尚未核实铺位，先到店里看一眼。
- 首次分封会清除直辖时期留下的缺料标记。下一轮仍按地方实际库存判断。新地名减少重复字根，已有城镇保留原名。

## 1.2.51 · 店主交易修正

**右击店主本人就能买卖。** 找不到人时，右击柜台查看店主姓名和坐标。潜行时可以照常使用方块。

登记居民在所属城镇内停用原版交易。普通村民和流浪商人照旧。由未登记制图师经营的自建商铺仍从制图台开店。旧档保留居民、库存、订单和钱币。

## 1.2.5 · 七国与商路

日穗城的谷市在卖小麦，铁脊堡的工坊正缺粮。出发前先查两地行情和收购余量。路上可以到苇湾商栈和风盐集市补给。到了铁脊堡，沿着岩廊上楼，把挣来的铜币换成一盏玄铁吊灯。

- **新大陆**　七座王都和龙冠会面点两两至少相隔 5,000 格，按水平中心距离计算。各国有自己的建筑、村庄、前哨和边镇。碧潮港依水路选址，铁脊堡会区分连崖、谷地与台地。
- **沿途聚落**　白羽修会、靛帆商盟和绯狼团最多增设六处聚落。地形不适合时会缺站。绯狼团仍是敌对势力，远行要带够给养。
- **王廷与外交**　君主可以签订通商与停战条约，换王后仍要履约。国史记录历任君主和大事，边境易主后可以追查事情的来龙去脉。

[第一次远行](docs/guides/P4-PLAY.md) · [七国风物](docs/guides/P4-CITIES.md) · [商铺与铜币](docs/guides/P4-MARKET.md) · [王朝与条约](docs/guides/DYNASTIES.md) · [新境坐标与选址复核](docs/dev/P45.md)

### 王冠与封臣

镇里有 100 粮，居民过日子得留下 80。你下令征收 50，领主回信说能先交 20，剩下的请宽限几天。你可以准奏、坚持征收，或亲自带小麦去救急。下一次发令，领主还会记得你上次有没有守信。

<img src="images/p3-lord.png" width="48%" alt="在橙湾春田空手拜访领主芮娜"> <img src="images/p3-answer.png" width="48%" alt="王令页显示来信时存粮 52、当前存粮 63 与留粮 80">

封地拜访与另一封缓征请求。画面来自隔离客户端，测试时加速了经营时间并辅助移动观察角色。

</details>

## 参与开发

**代码、测试、建筑蓝图、原创贴图、勘测输入及生成脚本均已按 [MITNC-1.0 许可](LICENSE) 开放。** [源码与复建步骤](source/README.md) · [检查点与回归记录](docs/releases/CHECKPOINTS.md)

1.20.1 对应 1.6.0，1.18.2 对应 1.3.10。历史标签保留用于源码追溯。Minecraft、Forge 与其他第三方作品仍按各自许可使用。

欢迎通过 Issue 或 Pull Request 提交有相同起点的复现步骤，写明预期、实际结果和版本。请勿提交含账号、私密配置或个人世界的文件。

本项目为玩家创作，与 Mojang 或 Microsoft 无隶属关系，未经其认可。
