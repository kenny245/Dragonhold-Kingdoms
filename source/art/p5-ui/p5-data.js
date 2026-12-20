/* Dragonhold Kingdoms — P5「众生」共享演示数据与文案对照表
 * 仅供离线 HTML 原型演示使用，所有游戏内实装必须读取真实 PersonStore / Site / Ration 数据。
 */
(function () {
  const TEX = "../../src/resources/assets/dragonkingdoms/textures/gui/";

  window.P5_DATA = {
    meta: {
      version: "v1.2.52 → P5「众生」设计准备包",
      kingdomName: "龙冠王国",
      capitalName: "龙脊城",
      motto: {
        human: "龙翼之下，万家灯火。",
        old: "本存档领地规则已初始化，未配置自定义例外策略。"
      },
      crest: TEX + "seal_0.png",
      worldMap: TEX + "northwind.png",
      marchesMap: TEX + "marches.png",
      vellumTex: TEX + "vellum.png",
      seals: {
        dragonhold: TEX + "seal_0.png",
        amber: TEX + "seal_1.png",
        goldgrain: TEX + "seal_2.png",
        ironpeak: TEX + "seal_3.png",
        frostwatch: TEX + "seal_4.png",
        bandit: TEX + "seal_9.png"
      }
    },

    initialState: {
      day: 14,
      weather: "晴 · 晨风",
      treasury: 420,
      playerBread: 3,
      wood: 48,
      stone: 32,
      armyRations: 60,
      wheatField: 36,
      granaryWheat: 24,
      millFlour: 12,
      shopBread: 8,
      granaryBuilt: false,
      granaryClearedTest: false,
      warDeclaredGoldgrain: false,
      autonomy: "direct"
    },

    /* 8 个王国一级入口（对应任务书第 11.4 节） */
    navTabs: [
      {
        id: "overview",
        label: "总览",
        oldLabel: "系统总控台",
        icon: "👑",
        badge: "3 急件",
        title: { human: "今日王廷要务", old: "待处理事务聚合视图（3 项异常状态）" },
        lead: {
          human: "城里大体安稳，眼下最紧要的三件事都摆在案头：东田收麦卡在过河、城南铺子快见底、东门守军正候命。",
          old: "系统检测到 3 个未归因阻塞事件，请按优先级依次下发事务指令。"
        }
      },
      {
        id: "map",
        label: "地图",
        oldLabel: "世界坐标与区块图",
        icon: "🗺️",
        badge: "北境",
        title: { human: "北境舆图与商路战线", old: "全局聚落态势与航路映射" },
        lead: {
          human: "右键任意据点就能把顶部罗盘指过去；橙湾枫田求援急报刚到，金穗王国目前仍保持中立通商。",
          old: "支持实体聚落节点定位，外域节点按远方推演周期同步状态。"
        }
      },
      {
        id: "build",
        label: "营建",
        oldLabel: "蓝图事务与规划区",
        icon: "🏗️",
        badge: "东田",
        title: { human: "城内营建与东田选址", old: "建筑蓝图空间校验与材料预留" },
        lead: {
          human: "先挑块平坦草地看看样子，不急着动料；点下「盖印动工」才会去仓库领木料和石料，绝不动你私宅和箱子。",
          old: "预览不消耗材料，盖印后按实存预留；原有建筑随世界保留，不覆盖私产。"
        }
      },
      {
        id: "people",
        label: "臣民",
        oldLabel: "人口实存表（PersonStore）",
        icon: "🧑‍🌾",
        badge: "42 人",
        title: { human: "龙脊城臣民近况", old: "具名人口实体状态追踪列表" },
        lead: {
          human: "每一位镇民都在城里过着自己的日子——谁背袋满了、谁去顶了城门岗、谁记得你昨天的善意，这儿都清清楚楚。",
          old: "显示当前活跃人口职责锁、体力值与事件记忆索引条目。"
        }
      },
      {
        id: "economy",
        label: "经济",
        oldLabel: "物资产出与库存审计",
        icon: "🌾",
        badge: "实存链",
        title: { human: "实存粮链与国库流水", old: "生产链路吞吐监控与余额流水" },
        lead: {
          human: "从东田割麦、进仓、磨面到面包铺出炉，全看仓库箱子里的真家伙；哪一环断了，下面一眼揪出原因。",
          old: "按实体箱存统计库存增量；有自定义数据的钱币不计入可用余额。"
        }
      },
      {
        id: "military",
        label: "军事",
        oldLabel: "编队调度与远征推演",
        icon: "⚔️",
        badge: "10 兵",
        title: { human: "东门整军与远征沙盘", old: "战术小队分配与第 12.7 节军粮推演" },
        lead: {
          human: "东门现有 10 名守军，出兵之前先留足守城弟兄和路上干粮；真要动邻国，得先去外交桌签好战书。",
          old: "执行上位任务锁分配，按第 12.7 节扣除每日标准口粮；宣战独立确认，不自动派兵。"
        }
      },
      {
        id: "diplomacy",
        label: "外交",
        oldLabel: "派系关系矩阵与声望表",
        icon: "📜",
        badge: "3 国",
        title: { human: "各国邦交与国书往来", old: "外交状态机与独立宣战确认入口" },
        lead: {
          human: "和气生财，能通商就不轻易动刀兵；但真要下战书，也在这里堂堂正正写明白，绝不糊里糊涂开打。",
          old: "管理多国关系阶段与个人声望补偿事务，仅存档主人可执王印。"
        }
      },
      {
        id: "royal",
        label: "王室",
        oldLabel: "继承权配置与历史日志",
        icon: "🏰",
        badge: "初代",
        title: { human: "龙冠王室与历代纪事", old: "王室继承序列与事件日志归档" },
        lead: {
          human: "记下你亲手走过的每一段路——从荒野立国到东田起仓，后人翻开这页，看到的不是账目，是王朝的来处。",
          old: "维护继承人索引、领地分封权限与持久化纪年日志。"
        }
      }
    ],

    /* 场景 1：当面交谈浮窗（严格遵循第 11.2 节「事实先于台词」与有限认知） */
    npcs: [
      {
        id: "yueqinghe",
        name: "月青禾",
        role: "东田麦农",
        avatar: "🌾",
        crest: TEX + "seal_0.png",
        location: "龙脊城 · 东田水渠边",
        relation: "熟识 · 好感 +18",
        energy: 58,
        bag: "小麦 16 捆（已装满）",
        status: {
          human: "满袋停工 · 旧粮仓隔河太远",
          old: "状态阻塞：背包阈值满载，投递路径超长"
        },
        greeting: {
          human: "陛下，您瞧我这背袋都塞满小麦了！旧粮仓隔着条河太远，一来一回天都快黑了，手里这把镰刀都下不去手。",
          old: "报告存档主人：当前实存小麦 16/16 已满，距离目标容器过远，产出任务进入待核查状态。"
        },
        greetingAfterGranary: {
          human: "陛下您快看，东田边上新起的大粮仓真敞亮！今早送麦子一趟少走百来步，腰都不酸了。",
          old: "检测到东田区块新增合法存储建筑，路径距离缩短 68%，阻塞状态已解除。"
        },
        greetingAfterEmpty: {
          human: "陛下，大粮仓里一颗麦子都不剩了……面包房停了火，大伙儿晚饭都还没着落呢！",
          old: "警告：目标存储容器库存为 0，下游加工链已触发停机异常。"
        },
        memories: [
          "今早天刚亮就在东田下镰，已收割 16 捆小麦",
          "两次背麦过木桥耗时过长，正盼着东田边起座粮仓"
        ],
        topics: [
          {
            id: "bottleneck",
            label: { human: "问问最近哪儿卡壳", old: "查询阻塞归因诊断" },
            reply: {
              human: "不是大伙儿偷懒，是田里的麦子运不出去！东田跟旧粮仓隔着条清溪河，背一袋来回得绕半个镇子。要是田边空草地上能修座新粮仓，每天能多收好几袋！",
              old: "归因结果：当前生产节点至仓储节点曼哈顿距离超限，建议于东田空地执行蓝图建造事务。"
            },
            actionHint: "前往东田选址"
          },
          {
            id: "rumor",
            label: { human: "打听昨晚东门警报", old: "检索城门事件感知源" },
            reply: {
              human: "昨晚我在东田草棚里早睡下了，只听见东门钟声响得吓人，具体是谁闯进来的、打没打起来，我真没亲眼瞧见，您得去问城门当值的何川队长。",
              old: "该角色无此事件感知来源，无法作答（感知半径外事件已按第 11.2 节屏蔽）。"
            }
          }
        ],
        giftReply: {
          human: "哎呀，陛下您还亲自送热面包来！真香——我这就先啃两口缓口气，歇过来就能把西边那两垄也抢收完！",
          old: "已接收物品：面包 ×1（已从玩家背包实扣并写入实体消耗队列，体力值 +28%，已新增亲历记忆 1 条）。"
        },
        nextDayPreview: {
          human: "次日重逢预告：「陛下早！多亏您昨天那块热面包，我傍晚顺顺当当把那袋麦子交进仓了。」",
          old: "次日记忆触发预览：检索到 T-1 日正向赠礼记录，对话模板切换为友好态。"
        }
      },
      {
        id: "suwanhe",
        name: "苏晚禾",
        role: "城南面包铺店主",
        avatar: "🥖",
        crest: TEX + "seal_0.png",
        location: "龙脊城 · 城南集市 3 号摊",
        relation: "熟客 · 好感 +24",
        energy: 82,
        bag: "现烤面包（实时读柜台货存）",
        status: {
          human: "炉火正旺 · 营业中",
          old: "商铺节点在线 · 支持交易与对话模式切换"
        },
        greeting: {
          human: "热乎面包刚出炉！今早柜上还摆着刚烤好的大麦面包，陛下是要带几块上路，还是想顺口打听点市面上的消息？",
          old: "欢迎进入商铺交互界面。当前支持交易模式与闲聊模式无缝切换；有自定义数据的钱币不计入可用余额。"
        },
        greetingAfterEmpty: {
          human: "真对不住陛下，今天磨坊没送来新麦子，烤炉都凉透了。柜上就剩昨晚留的最后一点存货，卖完就得收摊啦。",
          old: "原料输入链路中断：磨坊面粉实存为 0，烘焙队列暂停，仅允许出售既有库存。"
        },
        memories: [
          "今早天亮从石磨坊领回 6 袋新面粉，生起头一炉火",
          "听过往的橙湾客商说，北边狼牙山近来不太平"
        ],
        topics: [
          {
            id: "market",
            label: { human: "顺口打听过往客商消息", old: "切换闲聊模式并读取传闻" },
            reply: {
              human: "买卖归买卖，陛下想听什么尽管问——刚有个从橙湾逃难来的马夫买干粮，说狼牙匪徒摸到了枫田外头，庄稼汉都不敢出村了。您要是抽得出人手，大伙儿都盼着龙冠旗去撑腰呢。",
              old: "已切换至自由交谈模式（未关闭窗口）。传闻实体指向据点：橙湾枫田（匪患活跃）。"
            },
            actionHint: "查看军事沙盘"
          },
          {
            id: "guardduty",
            label: { human: "要是城里征调你守门呢？", old: "查询临时征调职责锁行为" },
            reply: {
              human: "真到了危急关头，我肯定先盖上炉火去顶城门岗，铺子暂时收摊。等换防回来立刻重新点炉开张，绝不糊弄老主顾！",
              old: "上位任务触发时将暂停营业状态，解除后恢复原岗位。"
            }
          }
        ],
        canBuyBread: true,
        breadPrice: 4
      },
      {
        id: "shiheng",
        name: "石衡",
        role: "龙脊城营造官",
        avatar: "📐",
        crest: TEX + "seal_0.png",
        location: "龙脊城 · 市政工棚",
        relation: "臣属 · 忠心 +35",
        energy: 76,
        bag: "营造尺、蓝图卷轴",
        status: {
          human: "刚勘测完东田归来",
          old: "建筑蓝图分发节点就绪"
        },
        greeting: {
          human: "陛下回来了！我刚去东田转了一圈——那儿土质平坦，只要在溪边空草地起一座新粮仓，料也不贵，16 木 8 石就能动土，收麦效率立竿见影！",
          old: "营造事务待命。推荐蓝图：东田粮仓（预估扣料：木料 16、石料 8），预览阶段不消耗实存。"
        },
        memories: [
          "上午实地踏勘东田草地，避开了公田麦垄和陛下私宅的储物箱",
          "已核对城内木石库：现存木料 48、石料 32"
        ],
        topics: [
          {
            id: "protect",
            label: { human: "修新房子会不会拆了我盖的屋子？", old: "校验玩家私产保护规则" },
            reply: {
              human: "放心吧陛下，给工匠十个胆子也不敢动您亲手搭的房子和箱子！摆蓝图的时候但凡挨着您的私产，框子当场就亮红提醒，绝不会偷偷覆盖。",
              old: "原有建筑随世界保留，系统已开启私产冲突检测，落点与私产重叠时禁止签发。"
            },
            actionHint: "打开东田营建选址"
          }
        ]
      },
      {
        id: "adou",
        name: "阿豆",
        role: "西街孩童",
        avatar: "🪁",
        crest: TEX + "seal_0.png",
        location: "龙脊城 · 喷泉广场",
        relation: "好奇 · 好感 +8",
        energy: 95,
        bag: "木剑玩具 1 把",
        status: {
          human: "正在广场追鸽子",
          old: "未成年人口实体（受征召限制）"
        },
        greeting: {
          human: "哇，是国王陛下！听说东门的大哥哥们又要练阵啦？等我再长高两头，也要拿大盾牌守城门！",
          old: "非成年人实体交互响应。该对象不具备生产或军事征调资格。"
        },
        memories: [
          "刚才看见何川队长带着盾卫从广场走过，特别神气"
        ],
        topics: [
          {
            id: "recruit_child",
            label: { human: "试着征召入伍（测试边界）", old: "执行非法征募边界校验" },
            reply: {
              human: "我还小呢，提不动大盾牌！等长大了我也去当龙冠禁卫，您先让何川哥哥他们去吧！",
              old: "征募校验失败：目标年龄阶段为 CHILD，不符合兵役条件，未扣除物品与编队槽位。"
            }
          }
        ]
      }
    ],

    /* 场景 2：东田 6x5 交互地块矩阵（含 Walkthrough 丙 exact 48/32 -> 32/24 -> 48/32 / 38/27） */
    blueprints: [
      {
        id: "granary",
        name: "东田粮仓",
        oldName: "仓储建筑蓝图 #G-01",
        wood: 16,
        stone: 8,
        partialWoodUsed: 10,
        partialStoneUsed: 5,
        size: "5×5",
        desc: {
          human: "贴着东田收麦，省去背袋过河的冤枉路，天黑前能多收两趟。",
          old: "就近提供小麦实体存储容器，降低农夫往返路径成本。"
        },
        effect: "农夫运粮路程 -68%，面粉断供风险大幅下降"
      },
      {
        id: "mill",
        name: "溪畔石磨坊",
        oldName: "初加工建筑蓝图 #M-02",
        wood: 18,
        stone: 10,
        partialWoodUsed: 11,
        partialStoneUsed: 6,
        size: "5×6",
        desc: {
          human: "把新收的小麦就地磨成雪白面粉，城南面包铺再也不怕等米下锅。",
          old: "将小麦实存转化为面粉，直接供给下游商铺。"
        },
        effect: "每日稳定多磨 10 袋面粉"
      },
      {
        id: "tower",
        name: "东门哨箭楼",
        oldName: "防御建筑蓝图 #T-03",
        wood: 14,
        stone: 12,
        partialWoodUsed: 8,
        partialStoneUsed: 7,
        size: "4×4",
        desc: {
          human: "让陈岳的弓手小队占住高台，视野直看清溪东岸，绝不误伤自家盾卫。",
          old: "提供高程射界加成并减少友军遮挡概率。"
        },
        effect: "弓手射界 +40%，提前预警东林匪患"
      }
    ],

    eastFieldGrid: [
      /* Row 0 */
      { id: "0-0", type: "oldbarn", label: "旧粮仓", sub: "河对岸·太远" },
      { id: "0-1", type: "river", label: "清溪河", sub: "河道" },
      { id: "0-2", type: "farmland", label: "东田麦垄", sub: "公田" },
      { id: "0-3", type: "open", label: "草坪北", sub: "可建" },
      { id: "0-4", type: "open", label: "东坡平地", sub: "推荐选址" },
      { id: "0-5", type: "unexplored", label: "东林深处", sub: "未探路" },
      /* Row 1 */
      { id: "1-0", type: "road", label: "进城木桥", sub: "官道" },
      { id: "1-1", type: "river", label: "清溪河", sub: "河道" },
      { id: "1-2", type: "farmland", label: "东田麦垄", sub: "月青禾在此" },
      { id: "1-3", type: "open", label: "水渠东草地", sub: "推荐选址" },
      { id: "1-4", type: "open", label: "麦场空地", sub: "可建" },
      { id: "1-5", type: "unexplored", label: "东林深处", sub: "未探路" },
      /* Row 2 */
      { id: "2-0", type: "private", label: "你的私宅箱子", sub: "私产保护" },
      { id: "2-1", type: "river", label: "清溪河", sub: "河道" },
      { id: "2-2", type: "farmland", label: "东田麦垄", sub: "公田" },
      { id: "2-3", type: "private", label: "你的工作台屋", sub: "私产保护" },
      { id: "2-4", type: "open", label: "南草坪", sub: "可建" },
      { id: "2-5", type: "steep", label: "碎石陡坡", sub: "地势太陡" },
      /* Row 3 */
      { id: "3-0", type: "road", label: "城南大路", sub: "通面包铺" },
      { id: "3-1", type: "river", label: "清溪河", sub: "河道" },
      { id: "3-2", type: "open", label: "河畔绿地", sub: "可建" },
      { id: "3-3", type: "open", label: "晾麦空场", sub: "可建" },
      { id: "3-4", type: "steep", label: "碎石陡坡", sub: "地势太陡" },
      { id: "3-5", type: "steep", label: "峭壁", sub: "地势太陡" }
    ],

    tileConflicts: {
      river: {
        human: "这儿是清溪河道，打不下地基，往东边高坡草地挪两格吧。",
        old: "选址冲突 [WATER_BLOCKED]：目标区块含水体，禁止落点，未扣除材料。"
      },
      farmland: {
        human: "踩到公田的麦苗了！换旁边那块空草地更好，别耽误秋收。",
        old: "选址冲突 [PUBLIC_FARM_OVERLAP]：与现有公田区域重叠，禁止落点。"
      },
      private: {
        human: "这里摆着您亲手搭的房子和箱子，工匠绝不敢动——放心，挪旁边草地就行。",
        old: "选址冲突 [PLAYER_PROPERTY_PROTECTED]：原有建筑随世界保留，不覆盖私产。"
      },
      steep: {
        human: "这坡太陡了，地基垫不平，稍微往平坦草地移一移。",
        old: "选址冲突 [TERRAIN_SLOPE_EXCEEDED]：高程方差超限，无法通过平整校验。"
      },
      unexplored: {
        human: "那边东林深处还没派人探过路，得先走过去瞧一眼才敢定地基。",
        old: "选址冲突 [CHUNK_UNEXPLORED]：目标区块尚未勘测，拒绝生成蓝图。"
      },
      road: {
        human: "这是进城运粮的主道，堵上官道马车就过不去了，往旁边空地摆吧。",
        old: "选址冲突 [ROAD_BLOCKED]：主干道通行槽位禁止占用。"
      },
      oldbarn: {
        human: "这儿本来就是河对岸的旧粮仓啦，咱得把新仓修到东田这边来！",
        old: "选址冲突 [EXISTING_STRUCTURE]：目标格已被既有建筑实体占用。"
      }
    },

    autonomyTiers: [
      {
        id: "direct",
        name: "国王亲政",
        oldName: "模式 0：全手动审批",
        desc: {
          human: "城里每座新房子、每次补修都等你亲自拍板盖印，事事攥在自己手里。",
          old: "领主自动规划器关闭，所有蓝图须经存档主人手动签发。"
        }
      },
      {
        id: "limited",
        name: "有限自治",
        oldName: "模式 1：配额内自动建造",
        desc: {
          human: "领主可以自己修补农田、补建小粮仓，但盖大营房或动重料仍须向你请示。",
          old: "允许 AI 领主在低资源阈值内自主落点，高额事务仍须玩家审批。"
        }
      },
      {
        id: "lord",
        name: "领主自治",
        oldName: "模式 2：完全委任托管",
        desc: {
          human: "放手让领主按实存木石打理全城扩建，你只管带兵远征、偶尔回来验收成果（同样绝不动你的私产）。",
          old: "领主拥有全部公共区块营建授权，私产保护锁始终生效。"
        }
      }
    ],

    /* 场景 3：阵前 9 条军令 + 3 支实存小队（对应任务书第 12.1–12.3 节） */
    squads: [
      {
        id: "shield",
        name: "盾卫一队",
        captain: "何川",
        count: 4,
        members: ["何川（队长）", "林铁", "周二郎", "赵大柱"],
        icon: "🛡️",
        role: "前排持盾",
        garrison: false,
        x: 34,
        y: 62
      },
      {
        id: "archer",
        name: "弓手一队",
        captain: "陈岳",
        count: 3,
        members: ["陈岳（队长）", "吴小箭", "陆明"],
        icon: "🏹",
        role: "远程齐射",
        garrison: false,
        x: 24,
        y: 52
      },
      {
        id: "gate",
        name: "东门常备哨",
        captain: "孙守仁",
        count: 3,
        members: ["孙守仁（哨长）", "钱石头", "马小六"],
        icon: "🏯",
        role: "留守城门",
        garrison: true,
        x: 16,
        y: 44
      }
    ],

    fieldOrders: [
      {
        id: "follow",
        angle: -90,
        icon: "🚩",
        label: { human: "随我来", old: "指令：FOLLOW" },
        short: "跟随国王",
        voice: {
          human: "遵命！陛下往哪儿走，弟兄们就跟到哪儿。",
          old: "收到 FOLLOW 指令，已将小队寻路锚点绑定至玩家坐标。"
        },
        receipt: {
          human: "全队领命贴身护卫：已跟上国王脚步，阵型完整。",
          old: "回执：全部成员距离锚点 < 6 格，状态 FOLLOW_ACTIVE。"
        },
        targetPos: { x: 48, y: 58 }
      },
      {
        id: "hold",
        angle: -50,
        icon: "⚓",
        label: { human: "原地驻守", old: "指令：HOLD_POS" },
        short: "钉死阵脚",
        voice: {
          human: "明白，钉死在这儿！没您的新命令绝不乱追。",
          old: "收到 HOLD_POS 指令，已关闭索敌追击半径。"
        },
        receipt: {
          human: "全员就地站稳脚跟，盾牌向外，绝不擅自脱离岗位。",
          old: "回执：所有单位速度归零，驻守锚点锁定完成。"
        },
        targetPos: { x: 36, y: 60 }
      },
      {
        id: "move",
        angle: -10,
        icon: "📍",
        label: { human: "前往东桥", old: "指令：MOVE_TO" },
        short: "抢占桥头",
        voice: {
          human: "得令！全队立刻赶往清溪东桥，到齐了马上报您！",
          old: "收到 MOVE_TO(东桥) 指令，开始路径规划。"
        },
        receipt: {
          human: "4 人领命奔赴东桥：3 人已到桥头列队，何川正在闸门边绕过木栅栏（不假报全员已到）。",
          old: "回执：3/4 实体已抵达目标半径，1 实体路径遇阻重试中。"
        },
        targetPos: { x: 74, y: 58 }
      },
      {
        id: "shieldwall",
        angle: 30,
        icon: "🛡️",
        label: { human: "列阵防御", old: "指令：FORMATION_DEF" },
        short: "盾前弓后",
        voice: {
          human: "盾卫顶前、弓手压后！摆好阵势了，放马过来吧！",
          old: "收到防御编队指令，已切换近战前排与远程后排站位。"
        },
        receipt: {
          human: "盾墙已架好！陈岳回报：前排盾牌刚好错开箭道，弓手正压阵待射。",
          old: "回执：盾墙减伤生效，射界无友军遮挡。"
        },
        targetPos: { x: 56, y: 62 }
      },
      {
        id: "attack",
        angle: 70,
        icon: "⚔️",
        label: { human: "攻击目标", old: "指令：ATTACK_TGT" },
        short: "集火强敌",
        voice: {
          human: "盯紧那伙绯狼匪徒了！弟兄们，上！",
          old: "收到 ATTACK_TGT 指令，目标实体已写入仇恨列表。"
        },
        receipt: {
          human: "前锋已扑向林边匪徒！陈岳回报：前排弟兄挡住箭路，弓手正往左侧石台侧移找空当！",
          old: "回执：近战接敌中；远程单位触发友军防误伤侧移（第 12.2 节）。"
        },
        targetPos: { x: 82, y: 48 }
      },
      {
        id: "escort",
        angle: 110,
        icon: "🛒",
        label: { human: "护送运粮车", old: "指令：GUARD_ENT" },
        short: "人在货在",
        voice: {
          human: "放心，人在货在！我们护着东田粮车寸步不离。",
          old: "收到护卫指令，已绑定目标容器载具实体。"
        },
        receipt: {
          human: "两翼护卫展开，正沿着石板路护送粮车进城，一路平安。",
          old: "回执：护卫偏移阵型生效，当前威胁等级低。"
        },
        targetPos: { x: 46, y: 48 }
      },
      {
        id: "engage",
        angle: 150,
        icon: "🔥",
        label: { human: "自由交战", old: "指令：FREE_ENGAGE" },
        short: "清剿匪患",
        voice: {
          human: "这一带交给我们清理，绝不放过一个匪徒，绝不误伤半个百姓！",
          old: "收到自由交战指令，敌对过滤白名单已启用（中立/友军免疫）。"
        },
        receipt: {
          human: "小队已散开清剿林边绯狼斥候，绕开了东田割麦的镇民。",
          old: "回执：活跃敌对目标 2 个，平民友军避让校验正常。"
        },
        targetPos: { x: 70, y: 42 }
      },
      {
        id: "retreat",
        angle: 190,
        icon: "📯",
        label: { human: "吹号撤退", old: "指令：RETREAT" },
        short: "交替掩护",
        voice: {
          human: "吹号撤退！扶好伤员，交替掩护往东门城墙后头撤！",
          old: "收到撤退指令，强制清除仇恨并向城门撤离。"
        },
        receipt: {
          human: "号角吹响！盾卫断后挡住追兵，全队正有序退回东门瓮城。",
          old: "回执：全部单位进入脱离战斗状态，返回集结点。"
        },
        targetPos: { x: 22, y: 54 }
      },
      {
        id: "release",
        angle: 230,
        icon: "🏠",
        label: { human: "回原岗换防", old: "指令：RELEASE_LOCK" },
        short: "解除军令",
        voice: {
          human: "明白，弟兄们收刀回原岗换防去，有事您随时吹哨！",
          old: "上位军令任务锁已释放，人员交还默认日常岗位调度。"
        },
        receipt: {
          human: "军令解除：何川带队回营歇脚，东门常备哨继续正常站岗。",
          old: "回执：小队任务锁释放完成，回归基础日常循环。"
        },
        targetPos: { x: 26, y: 58 }
      }
    ],

    /* 场景 4：远征沙盘与独立宣战（对应任务书第 12.4–12.7 节 Walkthrough 丁） */
    expeditionTargets: [
      {
        id: "orangebay",
        name: "橙湾枫田",
        faction: "龙冠王国 · 本国附庸村",
        crest: TEX + "seal_0.png",
        relation: "本国领地",
        needsWar: false,
        daysOut: 2,
        daysOp: 1,
        daysBack: 2,
        tag: "本国驰援 · 免宣战",
        desc: {
          human: "绯狼匪徒昨夜摸到了枫田外头，村里老人孩子正盼着王师解围。自己家的地盘，点齐人马随时出发！",
          old: "目标归属本国，无需触发独立宣战状态机；预计往返 5 日。"
        },
        risk: "匪众约 5~6 人，轻甲短弓，盾卫前压即可击溃"
      },
      {
        id: "wolfcamp",
        name: "狼牙营地",
        faction: "绯狼匪帮 · 敌对流寇",
        crest: TEX + "seal_9.png",
        relation: "天然敌对",
        needsWar: false,
        daysOut: 2,
        daysOp: 1,
        daysBack: 2,
        tag: "匪寨讨伐 · 免宣战",
        desc: {
          human: "这伙流寇专抢东田商队，端了他们老窝能保北路商道半月太平，顺道夺回被劫的麦袋。",
          old: "目标派系为常驻敌对匪帮，可直接签发远征令。"
        },
        risk: "营寨有木栅箭手，建议带足 20 份以上军粮"
      },
      {
        id: "wheatford",
        name: "麦溪渡",
        faction: "金穗王国 · 中立邻邦",
        crest: TEX + "seal_2.png",
        relation: "中立通商",
        needsWar: true,
        daysOut: 2,
        daysOp: 1,
        daysBack: 2,
        tag: "中立邻邦 · 须先独立宣战",
        desc: {
          human: "金穗王国掌控着清溪下游的渡口与粮市。两国眼下还在正常通商，想发兵夺渡口，必须先在外交桌堂堂正正签下战书！",
          old: "目标归属中立主权实体。依据第 12.5 节，宣战独立确认，不自动派兵。"
        },
        risk: "一旦签发战书，金穗守军 2 日内可能顺溪反攻我方东田，务必留足城防！"
      }
    ],

    /* 第 12.7 节精确四分支军粮结算与逐人点名 */
    expeditionBranches: [
      {
        id: "cancel_muster",
        label: "集结期撤令（未出发）",
        cost: 0,
        remain: 60,
        headline: {
          human: "大军还没出城门便收了兵，60 份军粮原封不动退回粮库。",
          old: "集结阶段取消远征：消耗 0 份，实存回退至 60/60 份。"
        },
        roster: [
          { name: "何川", role: "队长", state: "全员安好", tone: "ok", note: "带队回东门营房待命" },
          { name: "林铁", role: "盾卫", state: "全员安好", tone: "ok", note: "军粮原数封存交仓" },
          { name: "周二郎", role: "盾卫", state: "全员安好", tone: "ok", note: "回原岗正常值守" },
          { name: "赵大柱", role: "盾卫", state: "全员安好", tone: "ok", note: "回原岗正常值守" }
        ]
      },
      {
        id: "recall_day1",
        label: "行军 1 日中途召回",
        cost: 8,
        remain: 52,
        headline: {
          human: "队伍走出一天接到急召掉头回城：路上来回两天吃掉 8 份军粮，余下 52 份已交回军库，4 人一个不少。",
          old: "第 1 日折返结算：4 人 × 2 日 = 8 份消耗，实存结余 52/60 份。"
        },
        roster: [
          { name: "何川", role: "队长", state: "平安归营", tone: "ok", note: "点清 52 份余粮入库" },
          { name: "林铁", role: "盾卫", state: "平安归营", tone: "ok", note: "风尘仆仆，体健无伤" },
          { name: "周二郎", role: "盾卫", state: "平安归营", tone: "ok", note: "押运余粮车返回东门" },
          { name: "赵大柱", role: "盾卫", state: "平安归营", tone: "ok", note: "已交还长矛入库" }
        ]
      },
      {
        id: "victory_injured",
        label: "全程凯旋（1 人负伤）",
        cost: 20,
        remain: 40,
        headline: {
          human: "五日往返旗开得胜！4 名弟兄全程吃掉 20 份军粮，余下 40 份悉数归库。人都带回来了，何川挨了一刀，已送回营里养伤。",
          old: "全程 5 日结算：4 人 × 5 日 = 20 份消耗，实存结余 40/60 份；1 伤 0 亡。"
        },
        roster: [
          { name: "何川", role: "队长", state: "轻伤休养", tone: "warn", note: "右臂挨了一刀还在嚷着上夜岗，已令其静养" },
          { name: "林铁", role: "盾卫", state: "平安立功", tone: "ok", note: "顶住首波冲锋，盾牌添了两道豁口" },
          { name: "周二郎", role: "盾卫", state: "平安归营", tone: "ok", note: "沿途护住粮车与伤员" },
          { name: "赵大柱", role: "盾卫", state: "平安归营", tone: "ok", note: "清点缴获麦袋并交回 40 份余粮" }
        ]
      },
      {
        id: "pyrrhic_fallen",
        label: "第 3 日分餐前阵亡 1 人",
        cost: 17,
        remain: 43,
        headline: {
          human: "……陛下，仗打赢了，可赵大柱没能回来。前两日 4 人吃 8 份，第 3 日他牺牲在桥头，后三日余下 3 人吃 9 份，共耗 17 份，剩下的 43 份军粮已原数入库。",
          old: "减员精确口粮结算：前 2 日 4×2=8 份 + 后 3 日 3×3=9 份 = 17 份，实存结余 43/60 份。"
        },
        roster: [
          { name: "何川", role: "队长", state: "轻伤休养", tone: "warn", note: "亲手把赵大柱的木盾带回营中" },
          { name: "林铁", role: "盾卫", state: "平安归营", tone: "ok", note: "眼眶通红，将 43 份余粮交回粮仓" },
          { name: "周二郎", role: "盾卫", state: "平安归营", tone: "ok", note: "已替大柱家报信并领抚恤" },
          { name: "赵大柱", role: "盾卫", state: "光荣阵亡", tone: "dead", note: "第 3 日黎明死守桥头牺牲，名字已刻入王室纪事" }
        ]
      }
    ],

    /* 12 组工程师腔 vs 活人腔对照（同步 P5-COPY-BIBLE.md） */
    copyPairs: [
      { id: 1, tag: "交易失败", old: "交易失败，未扣除物品与余额。", human: "没成交，银子不够，东西都好好留在你包里。" },
      { id: 2, tag: "铸币校验", old: "有自定义数据的钱币不计入可用余额。", human: "店主只收标准铸币。" },
      { id: 3, tag: "私产保护", old: "原有建筑随世界保留，不覆盖私产。", human: "放心，工匠绝不动你亲手盖的房子和箱子。" },
      { id: 4, tag: "异常兜底", old: "未找到可归因原因，进入待核查状态。", human: "让我先去前头看一眼再回你，账本刚对不上。" },
      { id: 5, tag: "职责冲突", old: "该人员已被另一上位任务占用。", human: "陈岳正带着人在东门换防，这会儿走不开。" },
      { id: 6, tag: "距离校验", old: "当前距离超出有效交涉范围。", human: "离太远听不清，走近两步再说话吧。" },
      { id: 7, tag: "王权身份", old: "当前无权签发本国文书，仅存档主人可执王印。", human: "只有龙冠国王本人能下这道王令。" },
      { id: 8, tag: "蓝图预留", old: "预览不消耗材料，盖印后按实存预留。", human: "先摆好位置看看样子，点「盖印动工」才真正领料。" },
      { id: 9, tag: "独立宣战", old: "宣战独立确认，不自动派兵。", human: "下了战书就会正式开战（还没发兵，点兵另行签发）。" },
      { id: 10, tag: "有限认知", old: "该角色无此事件感知来源，无法作答。", human: "我一直守在磨坊里，外头出什么事真没听见。" },
      { id: 11, tag: "口粮推演", old: "按第 12.7 节扣除每日标准口粮（远方推演）。", human: "每人每天吃 1 份军粮，队伍正在路上赶路。" },
      { id: 12, tag: "空态文案", old: "尚无亲历记录 / 暂无待裁事项。", human: "刚认识不久还没打过交道 / 城里安稳，眼下没啥急事。" }
    ],

    /* 三套方案对比评分卡片数据 */
    optionsMeta: [
      {
        id: "option-1",
        file: "option-1-oak-craft.html",
        badge: "方案 1 · 经典延续（最稳首推）",
        name: "方块匠作 · 经典橡木版",
        tagline: "100% 沿用 v1.2.52 刚合入的 OakTheme 橡木铜钉与奶油羊皮纸，零风格割裂",
        effort: "实装成本：最低（直接复用现有 OakTheme.java）",
        scores: { immersion: 4, density: 4, forgeEase: 5, consistency: 5 },
        highlights: [
          "橡木雕框 + 四角铜钉 + 奶油羊皮卡 + 像素分格条，和现有商铺/地图界面严丝合缝",
          "右侧非冻结交谈浮窗 + 规整 3×3 橡木军令牌阵 + 经典 8 页签王国总账",
          "Forge 1.18.2 落地返工最少，Astra 接手 P5 时几乎不用重写基础控件"
        ]
      },
      {
        id: "option-2",
        file: "option-2-open-air.html",
        badge: "方案 2 · 视野最大（动作 RPG 感）",
        name: "轻雾原野 · 无遮挡沉浸极简版",
        tagline: "70%+ 屏幕永远透出活生生的 3D Minecraft 世界，真正准星环形军令轮盘",
        effort: "实装成本：中等（需新增环形轮盘与贴边浮层动画）",
        scores: { immersion: 5, density: 3, forgeEase: 3, consistency: 4 },
        highlights: [
          "当面交谈做成底部 RPG 字幕条，聊天时依然能完整看见面前的麦田和人物表情",
          "阵前军令采用真正的 360° 环形扇区轮盘，鼠标顺手一甩即可下达 9 条指令",
          "东田选址做成轻量顶边+底边浮条，彻底告别大弹窗挡风景"
        ]
      },
      {
        id: "option-3",
        file: "option-3-war-desk.html",
        badge: "方案 3 · 治国掌控（策略沙盘感）",
        name: "赤铜战桌 · 统帅沙盘高密度版",
        tagline: "烟熏胡桃常驻王国脉搏顶栏 + 实存粮链可视化流程图 + 高密度战术战桌",
        effort: "实装成本：中低（基于 OakTheme 扩展顶栏与链路图）",
        scores: { immersion: 3, density: 5, forgeEase: 4, consistency: 4 },
        highlights: [
          "常驻顶部王国脉搏条：实时跳动「麦田 → 粮仓 → 磨坊 → 面包铺」四环真存货与留守兵力",
          "左册右表双栏高效布局，一眼同时盯住建筑选址、材料实存与城镇自治档位",
          "远征沙盘与 4 分支口粮推演并排铺开，最适合喜欢《庄园领主》《骑砍》的统帅玩家"
        ]
      }
    ]
  };
})();
