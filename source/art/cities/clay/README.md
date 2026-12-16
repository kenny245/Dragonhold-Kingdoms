# 赤砂王国 · 赫日城

![赫日城竣工总图与三条路线](built.svg)

南门朝 +Z。进门后沿井亭折两次，门楣上的红黄布样指向陶市。陶市西边的染坊从天井上楼，穿过双院间的桥，沿玻璃坊侧廊可以直接走到客栈屋顶。另一条线从东门进城，顺刻漏楼找到商会和分水院，再沿阶台登日轮台。

第 6 国沿用 `crowns.json` 的赤砂王国、赫日城、赤陶村、砂门关、日轮卫队与烈日旗。主红、暗红、金边分别取 `#b5372f`、`#6c2825`、`#ffd472`。本包只提供建筑和功能标记。地区选择、户籍激活、商价、库存、扩建状态、奖励和旧档兼容由公共系统判定。

[竣工检查与取景脚位](SURVEY.md) · [去色轮廓](outline.svg) · [开工前总图](plan.svg) · [双院样段的独立对照](CHECKS.md)

## 空间和材料依据

| 依据 | 留下的做法 | 赫日城的原创处理 |
| --- | --- | --- |
| [联合国教科文组织的阿伊特·本·哈杜遗产说明](https://whc.unesco.org/en/list/444)与[申报评估](https://whc.unesco.org/document/153494) | 折门、相邻土屋、内院、墙角高楼和旅商停宿处 | 南门宽 7 格，门内连续两次转折。大窗朝天井，街面只露窄窗。旅商围着树院歇脚，回程能顺着织物颜色找到染坊。 |
| [世界遗产土建筑名录，阿伊特·本·哈杜条目](https://whc.unesco.org/uploads/activities/documents/activity-21-20.pdf#page=64) | 石基、夯土墙、上层土坯与几何砌纹 | 基座采用切制砂岩或石砖，普通陶瓦和橙色陶瓦分带。高处只在压顶附近嵌乳白斜纹和暗红砖。西楼从 13 × 11 收到 11 × 9，东楼由低台、偏置晒棚和窑烟道组成。 |
| [联合国粮农组织的菲吉格绿洲记录](https://www.fao.org/giahs/giahs-around-the-world/morocco-ksour-figuig-oasis/en) | 地下引水、蓄池、重力分水和多层种植 | 北池到分水院逐段落差，果园沿支渠取水。浅渠定方向，台阶刻度提示高差。城内只放有底有岸的静水，染缸和水渠各自封闭。 |
| [联合国教科文组织创意城市网络的萨菲陶业记录](https://www.unesco.org/en/creative-cities/safi) | 制坯、施釉、烧制和销售集中于手艺街区 | 泥料从东门进，沿整坯凳、天井晾架和砖窑走，成品架朝西侧柜台。门楣釉砖和透孔晒棚各预演一件地方商品。 |

屋顶保留水平轮廓，穿过遮阴廊看见明亮天井，再穿低梁走上收分角楼。和云钟的院落对照时，先遮旗、去色，比较一边高一边低的双院、平顶横桥、短烟道与连续退台。水边在两侧设低墙，桥口灯成对，西塔四角高灯在回程时指向楼梯。以上各地只提供空间与工艺参照，没有复刻历史平面。

## 地形与游线

地面为方块 Y，站位为脚部 Y。屋顶桥与街面相差 7 格。南北实物从北蓄水池岸 Z = −266 到外门照料所南墙 Z = 261，共 528 格。北池步道到南进城路为 Z = −265 至 278。边坡、空地与外接路不计入实物跨度。

| 变体 | 街面、低台、分水院、宫苑、日轮台 | 地面与退让 |
| --- | --- | --- |
| A 干燥河谷 | 0、6、16、24、30 | 切制砂岩基脚，渠面低于街面一格。红砂岩和陶土沿坡肩散落，台地间设梯圃和果树。 |
| B 非沙地或缓坡 | 0、3、8、12、15 | 石砖基脚，渠面低两格，岸上多一级出水踏步。低丘收窄至草地和粗泥土，不改写群系。 |

高区以五块台基随高程退让，西北角留给原地形。干燥版与缓坡版共用各幢入口的 X、Z，楼梯按本地高差绘制。水槽分段封闭，跨坡以浅蓝陶砖和矮岸表示分水走向。地下检修廊由分水院两侧各一条楼梯连接街面。烧窑使用静止炉口和透光砖。

## 街区与常住工作

| 标识 | 建议中英名 | 独立入口 / 户 / 奖励箱 | 用途与柜台 |
| --- | --- | --- | --- |
| `sunshade` | 南荫院 · South Shade Court | 5 / 3 / 2 | 折门双楼、旅人救济、兑换所、汲水人家 |
| `dyers` | 染坊街 · Dyers’ Lane | 4 / 4 / 3 | 染缸、织机、晒布架和高晒台 |
| `potters` | 陶市 · Potters’ Market | 4 / 4 / 1 | 农贸柜台、制坯和出货、成品库、玻璃间 |
| `caravan_guild` | 商会坊 · Caravan Guild | 5 / 3 / 2 | 商会秤台、珠宝、货册房、东门双楼 |
| `caravanserai` | 客商庭 · Caravanserai | 4 / 4 / 2 | 客栈、马厩、茶院和鞍具匠 |
| `watercourt` | 分水院 · Water Court | 4 / 2 / 1 | 刻漏楼、书图柜台、水册室、地下检修廊 |
| `sun_disc` | 日轮台 · Sun Disc Terrace | 5 / 2 / 1 | 王廷、双侧塔、候见厅、王室工坊 |
| `well_lane` | 井巷 · Well Lane | 5 / 5 / 2 | 上下两层居住街、茶棚和公井 |
| `red_kilns` | 东窑场 · Eastern Kilns | 2 / 2 / 1 | 近郊制陶、修具柜台与晒坯场 |
| `palm_groves` | 西南果园 · Southwest Date Groves | 2 / 2 / 1 | 近郊果园、压榨、看水人家与旅人歇脚院 |
| 合计 | 8 个城区、2 处近郊 | 40 / 31 / 16 | 9 类柜台、8 条巡逻线。干燥与缓坡两版相同。 |

独立入口逐幢登记一次，附室、雨棚、凉廊、井亭、晒架、手艺摊和露天窑均不另计。40 处包括地下检修廊和 4 座城门侧塔。仅计登记职业户也有 31 幢。王廷、旅馆、商会、书图铺、珠宝、兑换所、王室工坊、玻璃坊和染陶双院均有通往上层的楼梯。井巷能看到裁衣台的布匹垂到地面、糕饼房案后的砖炉与制陶户错开的高罐。普通民居有起居、卧室和工作间，厨房院和天井院保留单层。两种地方商品建议为花纹陶砖、镂空陶窗，王室工坊陈列釉面样品和透孔砌屏。贸易建议收购木料、水果与粮食，供应染料、陶器和玻璃。

### 地标、交货与扩建名称建议

| 类型 | 标识与中英名 |
| --- | --- |
| 地标 | `bent_gate` 荫院折门 · Bent Gate，`clay_gate` 陶土关门 · Clay Gate，`bottle_kilns` 瓶窑场 · Bottle Kilns |
| 地标 | `split_cistern` 分水池 · Divided Cistern，`drip_clock` 刻漏楼 · Water Clock，`sun_wheel` 日轮台 · Sun Disc Terrace |
| 交货 | `clay_yard` 陶市收泥场 · Clay Receiving Yard，`glass_cart` 玻璃货台 · Glass Loading Bay，`caravan_scales` 商队秤台 · Caravan Scales |
| 交货 | `ochre_bank` 赤土料堆 · Ochre Stockpile，`date_press` 椰枣榨坊 · Date Press |
| 扩建 | `bisque_racks` 晒坯场 · Drying Racks，`date_hostel` 歇脚院 · Wayside Court |
| 村哨 | `biscuit_yard` 晒坯院 · Pottery Yard，`sand_post` 砂门驿 · Sand Gate Post，`canal_settlement` 渠畔营镇 · Canal Hamlet |
| 腹地地标与交货 | `village_flue` 村窑 · Village Kiln，`sand_twins` 夹门双楼 · Gate Towers，`village_racks` 晒坯架 · Drying Benches |

## 重建与维护

`__init__.py` 导出 `build` 和 `border`，同时保存三条完整回环的折点。`streets.py` 处理坡线、道路、静水与检修廊，`gardens.py` 管理高低区的种植和阴棚。`fabric.py` 负责柱梁、门窗、楼梯和家庭房间，`houses.py` 安排住宅与商铺，`fittings.py` 只处理进门一侧的职业陈设与塔下值房。`courts.py` 保留独立验收的染陶双院，`towers.py` 处理宫苑、刻漏和门楼，`medina.py` 组织低区街巷，`outskirts.py` 负责两处近郊与预留地。`settlements.py` 提供赤陶村、砂门关和边镇手工增量。

在仓库根目录执行。`audit` 调用共享检查，`--pack` 把临时蓝图放在本目录内并在结束后清理，`--tiles` 做负坐标四向复原。`atlas` 只重写本目录的两幅静态方块投影。`verify` 单独复查最初的双院。详细户位坐标和所有交货、奖励格由最后一条只读命令列出。

```powershell
$env:PYTHONPATH=(Resolve-Path 'source/art').Path
python -B -m cities.clay.audit --tiles --pack
python -B -m cities.clay.atlas
python -B -m cities.clay.verify
python -B -c "from cityplan import make; p=make(6,'capital','A'); print(*p.markers.values(),sep='\n'); print(*p.beds,sep='\n'); print(p.posts,p.routes)"
```
