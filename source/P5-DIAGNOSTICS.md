# 众生 · 开发诊断

只在测试世界的服务端 JVM 加入 `-Ddragonkingdoms.inspect=true` 才注册 `/dragonhold`。另需命令权限等级 2 或更高。在单人世界使用时只给隔离副本开启指令。拿掉 JVM 参数并重启即可关闭。正式运行默认不登记命令，不计量消息，也不建立观察记录。

命令由主世界的服务端线程执行。输出仅返回发起者，不广播。观察记录只在内存中，切换世界或停止服务会清空。不会因为查询而登记居民、代签工程、成交、给菜单发令牌或请求远方地形。查询末尾的 `loaded chunk delta` 是调用前后服务端实际载入的区块数之差。

## 从现象追到结果

| 命令 | 可以核对的内容 |
| --- | --- |
| `/dragonhold person inspect <人>` | 人物号、原始登记来源、当前执行代次、现场实例数、所属地、职责、工作交接及货单。人可用现场实体编号或完整 UUID。离场后请用 UUID。 |
| `/dragonhold person trace <人>` | 第一次开始跟踪，数秒后再查同一人。只留最近 12 次状态变化和四条记忆摘要。路径终点、座位、会面、访客、物料、事件号、时刻和身体变化可以互相核对。 |
| `/dragonhold person why <人>` | 上次实际行动、任务优先原因、下次重评刻、避险期限、求餐和寻路重试。普通选择另给出前三个潜在分数和散步、工作分数。 |
| `/dragonhold interaction why <人>` | 跟踪期间最后一次服务端应答、职业/军令/交易/疗伤等资格标记和交割号。可结合最近的亲见、转述和工作记录核对。 |
| `/dragonhold town audit <地点号>` | 在场、外出、离场、执行权待核和死亡分别列出。包含孩子、临时差遣、乡村工班、未核老户与驻军。王城用 0，边镇用 128 加边镇编号。列表末尾最多给五个现场实体号，可直接用于人物命令。战略人口另计，不能和人头、岗位相加。 |
| `/dragonhold field inspect <x> <y> <z>` | 当地田格登记、成熟、保护、认领、重试和装运进度。卸载后只看已有记录与播种代次，现场成熟度标为未知。 |
| `/dragonhold stock trace <x> <y> <z>` | 公仓分货种库存、本仓可领与已绑预留、相关工单和最近地址收据。 |
| `/dragonhold stock ticket <运单号>` | 在途真实货量、经手人、来源、工位和目的地。完成后按收货仓收据核账。 |
| `/dragonhold treasury explain [起轮 末轮]` | 橙旗的粮木石、原经营金和税款钱箱分开对照。轮次取当前或过去的经营轮，两端都包括。省略时显示最近两轮。 |
| `/dragonhold build inspect <工单号>` | 蓝图和权限版本、地点、进度、上次放置、当前阻碍、预留、用料与设施验收。 |
| `/dragonhold order trace <军籍岗号>` | 本岗军令、发令者、令号、状态、拒绝证据，以及仍持同一道令的其他士兵。替补不承接前任的命令。 |
| `/dragonhold campaign audit <战役行动号>` | 在途或近期归营报告里的指挥权、调令、交接、粮食去向和每名参战者结局。外交关系明确显示为查询时的状态。 |
| `/dragonhold migration report` | 核查模块开关、加载失败的文件、旧户籍卡点、生产版本、未结仓货和商业交割。 |
| `/dragonhold simulation profile start` | 从下一完整刻起计量 200 个服务端刻。使用 `/dragonhold simulation profile` 查看进度和结果。 |

例如在王城内田，先在已建立的公仓执行 `/dragonhold stock trace -111 71 101`。用货单号查询承运人，再用 `person inspect` 核对他是否离场。先发起 `person trace`，等他尝试送货，再查 `person why`。可以区分有人接了货、到达仓门、仓里尚无空位与已签收四种情况。服务端只精确识别实际存在的证据。

## 记录边界

- 同时观察一名人物 600 个游戏刻。首次查询 `why`、`trace` 或 `interaction` 都会开启记录。更换人物会丢弃上一人的临时记录。到期后再查 `trace` 会显示上一段并开始新一段。关闭对话也可以核对刚才的应答，不展示手中私人物品、钱包和令牌。
- 排名用原有 `Temper.rate` 在相同身体、班次和昼夜条件下计算，未添加假想同伴或拥挤惩罚。实际决定会先处理安全、饥饿、睡眠、工地、运单和幼年的硬条件。高分不能绕过权限或虚构一次已经发生的比较。军务和旅队保留各自裁决，不能用镇民的分数解释军令。
- 国库观察自开启诊断并接入拓境后开始，最多保留 64 行变动。原仓账每刻最多还原其保留的 24 项收据。较早记录不可回推，溢出明确标出。钱箱只把实际解送和确认过的存取列作来源，差额留作待核。查看上限为四条仓址收据、四笔同仓在途单和十二项绑仓预留。
- 计时的数字是同一服务端线程两次刻事件之间的时间，线程 CPU 时间不可用时会标记。决策次数只计民用日程重评，寻路数是街道规划器准入/拒绝次数，人数按与观察者的实际距离和登记状态分组。字节为交谈、仓政、营建、商铺、军令、沙盘六类回复有效载荷，未含网络封装。区块数是净变化，不能排除同时加载与卸载。
- `migration report` 反映本次运行的载入结果和未决交割。保留世界原件及相同版本依赖。在关服副本里运行 `python -B tools/citizens.py <副本路径>` 核对实体区域和地址证据。回退必须还原升级前的整份世界，不能只删一份账。

## 复验入口

在 1.18.2 的 `source` 目录配置项目所需的 Java 和 Forge 输入，依次运行 `python -B build.py`、`python -B tests/quiet.py crownInspect`。此用例单独打开诊断开关，走真实服务端命令树，包含无权限访问、现场人物、已成熟作物、真实仓位、临时运单、缺失战役、远地点、查询前后账目不变、一次真实支出和当面交谈。1.20.1 的命令树、参数与读数一致，查实机时需明确记录实际使用的版本。

## English

Start the test server with `-Ddragonkingdoms.inspect=true`. The commands above require permission level 2 and run in the overworld. Use an entity number or a full UUID for a person, a site number for a town, world coordinates for a field or depot, and the existing order, duty post or mission number for other reports. Readouts are private to the caller. They never reserve work or issue a trade.

Start a person trace before reproducing an incident. Repeat the query to see up to twelve changes over 600 game ticks. Scores describe potential actions. The actual decision and its priority gates are shown separately. Treasury observation keeps up to 64 lines. Timing runs cover 200 server ticks, with message counts limited to the six instrumented response types. Simultaneous chunk loads and unloads can cancel out in the net count. Nothing in these diagnostic samples is saved. Restart without the JVM property to remove the commands.
