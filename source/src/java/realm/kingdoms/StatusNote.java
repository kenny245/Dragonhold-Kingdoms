package realm.kingdoms;

/**
 * Type-safe status, refusal, reply and delay codes shared by the deterministic
 * server model and client screens. Every enum value renders exhaustive Chinese
 * and English text without brittle raw-string matching or silent fallback.
 */
public record StatusNote(Code code,int a,int b,int c,int d,String legacy) {
    public static final StatusNote EMPTY=new StatusNote(Code.NONE,0,0,0,0,"");

    public enum Code {
        NONE,
        FOUND_INVALID,FOUND_NO_ROOM,FOUND_SAVE,FOUND_UNSAFE,FOUND_EGG_MISSING,
        ALARM_RAISED,ALARM_CLEAR,BANNER_LOWER,BANNER_RAISE,BANNER_CAPTURED,RIDER_READY,RIDER_LOST,
        BANNER_FALL,BANNER_EXILE,BANNER_RESTORED,BANNER_EXTINCT,BANNER_SORTIE,BANNER_DEFENDED,BANNER_RECALLED,BANNER_INTERCEPT,
        // Succession
        SUCCESSION_NOT_ON_ROSTER, SUCCESSION_ALREADY_REIGNING, SUCCESSION_LOYALTY_LOW, SUCCESSION_OPEN_DEFIANCE,
        // Decree
        DECREE_SUCCESSION_CHANGED, DECREE_CANNOT_NOMINATE, DECREE_ALREADY_NOMINATED, DECREE_SETTLED_TOWN_REQUIRED,
        DECREE_CONDITIONS_CHANGED, DECREE_INVALID_AID_AMOUNT, DECREE_CROWN_FUNDS_DIRECT, DECREE_RELIEF_EN_ROUTE,
        DECREE_INSUFFICIENT_STORES, DECREE_NO_RELIEF_EN_ROUTE, DECREE_NEIGHBOUR_CARRYING, DECREE_STORES_FULL,
        DECREE_PETITION_CHANGED, DECREE_DIRECT_NO_TRIBUTE, DECREE_RESOLVE_OPEN_LEVY, DECREE_ALREADY_EXEMPT,
        DECREE_NO_GRAIN_DUE, DECREE_LEVY_PAUSED_REVOLT, DECREE_INVALID_LEVY, DECREE_SAME_RATE,
        // Manors
        MANOR_APPOINT_PAUSED_REVOLT, MANOR_ALREADY_GOVERNING, MANOR_BUILD_FARM_FIRST,
        MANOR_CANDIDATE_WITHOUT_FIEF, MANOR_INSUFFICIENT_STARTUP,
        MANOR_TERMS_ENDOW, MANOR_TERMS_REVERT, MANOR_TERMS_KEEP_LOCAL,
        MANOR_TERMS_REVERT_PROTEST, MANOR_TERMS_KEEP_LOCAL_PROTEST,
        // Writ refusals & responses
        WRIT_PETITION_EXPIRED, WRIT_OPEN_ORDER_EXISTS, WRIT_PAUSED_REVOLT, WRIT_DEFIANT_COOLDOWN,
        WRIT_DEMAND_ONLY_FIEF, WRIT_CLEAR_PRIOR_TRIBUTE, WRIT_STILL_EXEMPT, WRIT_NEED_RECEIVER_TOWN,
        WRIT_ONE_POST_AT_A_TIME, WRIT_ALREADY_SERVING, WRIT_NEED_BUILT_POST, WRIT_SIEGE_NO_CALL,
        WRIT_UNKNOWN_FOCUS, WRIT_INVALID_ORDER,
        WRIT_ARRIVES_NEXT_WATCH, WRIT_DIRECT_RULE, WRIT_READY_TO_OBEY,
        WRIT_LOST_TRUST, WRIT_UNREST_STAY, WRIT_GRAIN_TIGHT_FARM,
        // Peerage replies (including parameterized stock/reserve/partial offers)
        REPLY_DEFY_LOCAL, REPLY_NO_TRUST, REPLY_LOW_MORALE_LOYALTY, REPLY_HELP_NEIGHBOUR,
        REPLY_SPARE_AFTER_RATIONS, REPLY_GRANARY_EMPTY, REPLY_FEAR_RATIONS, REPLY_OBEY_RATIONS,
        REPLY_DOUBT_PROMISE, REPLY_PROTECT_PEOPLE, REPLY_DEFER_STOCK, REPLY_PARTIAL_STOCK,
        // Development & Petition & Service
        DEV_NEEDS_RANK, DEV_WORK_HALTED, DEV_GRANARY_FULL, DEV_NEEDS_GRAIN,
        DEV_TREASURY_FULL, DEV_MORALE_MAX, DEV_NEEDS_WOOD_STONE,
        PETITION_WAIVE_DEBT, PETITION_SEND_GOODS,
        SERVICE_LOST, SERVICE_RETURNING, SERVICE_SERVING_TURNS, SERVICE_SERVING_SIEGE,
        // Frontier town construction & road delays
        DELAY_WORK_INDEX, DELAY_AWAITING_SITE, DELAY_SUSPENDED, DELAY_DRAGON, DELAY_OBSTRUCTED,
        DELAY_ALARM, DELAY_SIEGE, DELAY_CREW, DELAY_UNLOADED,
        DELAY_PLAYER_BUILT, DELAY_TERRAIN_CHANGED, DELAY_EXISTING_BUILDING, DELAY_CHEST_HEADROOM, DELAY_UNCERTAIN,
        DELAY_HEIGHT_DIFF, DELAY_SLOPE, DELAY_WATER_WIDE, DELAY_FOUNDATION_HIGH,
        DELAY_DEEP_WATER, DELAY_NO_GROUND, DELAY_PRIVATE_PLOT,
        ROAD_DRAGON, ROAD_OBSTRUCTED, ROAD_PRIVATE, ROAD_UNCERTAIN, ROAD_TERRAIN, ROAD_UNLOADED,
        MINING, TIMBER_MASONRY, AGRICULTURE, FISHERY_RIVER, FRONTIER_GARRISON, DEPOT_CORE, DEPOT_MINERALS, DEPOT_TIMBER, DEPOT_MASONRY, DEPOT_FOOD, DEPOT_KITCHEN, MARKET_FREIGHT, MARKET_DELAY, MARKET_LOCAL, MARKET_DEMAND,
        CARAVAN_TRAVEL, CARAVAN_SELL, CARAVAN_RETURN, CARAVAN_FACTOR, CARAVAN_PORTER, STALL_TRADING, SQUARE_VISIT,
        // Legacy fallback solely for unknown persisted text from pre-1.3.9 saves
        LEGACY_TEXT,
        MARKET_CONSIGNED, DEPOT_PENDING, DEPOT_MISSING, DEPOT_ESTATE,
        FOUND_ACCEPTED,FOUND_PREPARING,FOUND_CHECKING,FOUND_DELAY,FOUND_DISABLED,FOUND_DAMAGED,
        FARM_RECEIVED,FARM_CHANGED,FARM_WAIT,
        SUPPLY_OFFER,SUPPLY_DONE,SUPPLY_RETURN,SUPPLY_PACKED,SUPPLY_FULL,SUPPLY_RESERVE,SUPPLY_CLOSED,SUPPLY_EMPTY,SUPPLY_CHANGED,MANOR_NO_SPACE
    }

    /** Personal reputation rank transmitted over the :accord channel. */
    public enum Rank {
        REVOLT, WANTED, EXILE, REFUSAL, WATCH, WARY, SOVEREIGN, HERO, PATRON, FRIEND, TRAVELLER, PENDING, HOSTILE
    }

    /** Structured kind for Reputation.Row recent/thanks status lines. */
    public enum RowNote {
        NONE, WOLVES, TEXT
    }

    public static StatusNote of(Code code){return code==Code.NONE?EMPTY:new StatusNote(code,0,0,0,0,"");}
    public static StatusNote of(Code code,int a){return new StatusNote(code,a,0,0,0,"");}
    public static StatusNote of(Code code,int a,int b){return new StatusNote(code,a,b,0,0,"");}
    public static StatusNote of(Code code,int a,int b,int c){return new StatusNote(code,a,b,c,0,"");}
    public static StatusNote of(Code code,int a,int b,int c,int d){return new StatusNote(code,a,b,c,d,"");}
    public static StatusNote legacyText(String text){
        return text==null||text.isEmpty()?EMPTY:new StatusNote(Code.LEGACY_TEXT,0,0,0,0,text);
    }

    public boolean isEmpty(){return code==Code.NONE;}

    private static String rankZh(int rank){
        return rank>=0&&rank<Expanse.RANK.length?Expanse.RANK[rank]:"#" + rank;
    }
    private static String rankEn(int rank){
        return switch(rank){
            case 0->"Settlers";
            case 1->"Camp";
            case 2->"Farm";
            case 3->"Workshop";
            case 4->"Town";
            case 5->"Fort";
            case 6->"Castle";
            default->"Rank "+rank;
        };
    }
    private static String goodsServer(int job){
        return job>=0&&job<Accounts.GOODS.length?Accounts.GOODS[job]:"";
    }
    private static String goodsZh(int job){
        return switch(job){case 1->"粮食";case 2->"木材";case 3->"石料";case 4->"金币";default->"物资";};
    }
    private static String goodsEn(int job){
        return switch(job){case 1->"grain";case 2->"wood";case 3->"stone";case 4->"gold";default->"supplies";};
    }

    /** Canonical Chinese server text preserved for chronicles, diagnostics and legacy callers. */
    public String server(){
        return switch(code){
            case NONE->"";
            case SUCCESSION_NOT_ON_ROSTER->"人选不在本国名册";
            case SUCCESSION_ALREADY_REIGNING->"已在位";
            case SUCCESSION_LOYALTY_LOW->"忠诚不足 "+a;
            case SUCCESSION_OPEN_DEFIANCE->"仍在公开抗命";
            case DECREE_SUCCESSION_CHANGED->"继承名册有变";
            case DECREE_CANNOT_NOMINATE->"当前无权指定";
            case DECREE_ALREADY_NOMINATED->"已是当前指定";
            case DECREE_SETTLED_TOWN_REQUIRED->"限本国已落营边镇";
            case DECREE_CONDITIONS_CHANGED->"情形有变，请重新核对";
            case DECREE_INVALID_AID_AMOUNT->"无效的调拨额";
            case DECREE_CROWN_FUNDS_DIRECT->"直辖地材料已由王库负担";
            case DECREE_RELIEF_EN_ROUTE->"已有救济在途";
            case DECREE_INSUFFICIENT_STORES->"王库不足";
            case DECREE_NO_RELIEF_EN_ROUTE->"无在途救济";
            case DECREE_NEIGHBOUR_CARRYING->"援粮由友邻承运";
            case DECREE_STORES_FULL->"王库无处收回余货";
            case DECREE_PETITION_CHANGED->"请愿已变，毋须复议";
            case DECREE_DIRECT_NO_TRIBUTE->"直辖地不纳贡";
            case DECREE_RESOLVE_OPEN_LEVY->"请先裁定当前征令";
            case DECREE_ALREADY_EXEMPT->"已免征";
            case DECREE_NO_GRAIN_DUE->"无应征粮";
            case DECREE_LEVY_PAUSED_REVOLT->"叛乱中，暂缓征调";
            case DECREE_INVALID_LEVY->"无效的征粮额";
            case DECREE_SAME_RATE->"当前定额";
            case MANOR_APPOINT_PAUSED_REVOLT->"叛乱中，暂缓任免";
            case MANOR_ALREADY_GOVERNING->"当前已在任";
            case MANOR_BUILD_FARM_FIRST->"先建成灌溉田庄，营地暂由王库供养";
            case MANOR_CANDIDATE_WITHOUT_FIEF->"须选本国无封地的候选人";
            case MANOR_INSUFFICIENT_STARTUP->"王库不足以承担首次拨款";
            case MANOR_NO_SPACE->"封地仓容不足，无法接收首次拨款";
            case MANOR_TERMS_ENDOW->"拨粮 "+a+" 木 "+b+" 石 "+c+"，此后地方自理";
            case MANOR_TERMS_REVERT->"余资归王库，溢出暂存本地";
            case MANOR_TERMS_KEEP_LOCAL->"沿用地方库存，不再拨款";
            case MANOR_TERMS_REVERT_PROTEST->"余资归王库，溢出暂存本地。撤换将损 "+a+" 民心";
            case MANOR_TERMS_KEEP_LOCAL_PROTEST->"沿用地方库存，不再拨款。撤换将损 "+a+" 民心";
            case WRIT_PETITION_EXPIRED->"请愿已经失效";
            case WRIT_OPEN_ORDER_EXISTS->"上一道王令尚未结案";
            case WRIT_PAUSED_REVOLT->"叛乱中暂缓发令";
            case WRIT_DEFIANT_COOLDOWN->"领主抗命，尚需 "+a+" 轮";
            case WRIT_DEMAND_ONLY_FIEF->"仅向封地征粮 "+a;
            case WRIT_CLEAR_PRIOR_TRIBUTE->"请先处理原欠与在途贡赋";
            case WRIT_STILL_EXEMPT->"仍在免征期";
            case WRIT_NEED_RECEIVER_TOWN->"需另一座可接收救济的本国边镇";
            case WRIT_ONE_POST_AT_A_TIME->"每次限一岗";
            case WRIT_ALREADY_SERVING->"已有服役者";
            case WRIT_NEED_BUILT_POST->"需先实地建成岗哨";
            case WRIT_SIEGE_NO_CALL->"围城中不得调离";
            case WRIT_UNKNOWN_FOCUS->"未知发展方向";
            case WRIT_INVALID_ORDER->"无效王令";
            case WRIT_ARRIVES_NEXT_WATCH->"下一轮送达";
            case WRIT_DIRECT_RULE->"王室直辖";
            case WRIT_READY_TO_OBEY->"愿遵王命";
            case WRIT_LOST_TRUST->"王室无信，难再听令";
            case WRIT_UNREST_STAY->"当地不稳，请准留守";
            case WRIT_GRAIN_TIGHT_FARM->"存粮未足，请先务农";
            case REPLY_DEFY_LOCAL->"宁失王宠也要守住本地，当时存粮 "+a+"，须留 "+b;
            case REPLY_NO_TRUST->"不再信任王室，不肯交出余量";
            case REPLY_LOW_MORALE_LOYALTY->"民心与忠诚不足，拒绝出资";
            case REPLY_HELP_NEIGHBOUR->"友邻有难，愿以余粮相助";
            case REPLY_SPARE_AFTER_RATIONS->"留足生计后仍有余量";
            case REPLY_GRANARY_EMPTY->"仓中已空，请待下次收成";
            case REPLY_FEAR_RATIONS->"畏惧惩处，将动用口粮";
            case REPLY_OBEY_RATIONS->"服从王命，将动用口粮";
            case REPLY_DOUBT_PROMISE->"难信王室承诺。当时存粮 "+a+"，须留 "+b;
            case REPLY_PROTECT_PEOPLE->"优先保全民生，请重议。当时存粮 "+a+"，须留 "+b;
            case REPLY_DEFER_STOCK->"当时存粮 "+a+"，须留 "+b+"，请求延期";
            case REPLY_PARTIAL_STOCK->"当时存粮 "+a+"，须留 "+b+"，先交 "+c+"，余 "+d+" 请延期";
            case DEV_NEEDS_RANK->"须先建成"+rankZh(a);
            case DEV_WORK_HALTED->"工地暂停";
            case DEV_GRANARY_FULL->"粮仓不足";
            case DEV_NEEDS_GRAIN->"须备粮 "+a;
            case DEV_TREASURY_FULL->"金库不足";
            case DEV_MORALE_MAX->"民心已满";
            case DEV_NEEDS_WOOD_STONE->"需木石各 "+a;
            case PETITION_WAIVE_DEBT->"免欠粮 "+a;
            case PETITION_SEND_GOODS->"拨"+goodsServer(a)+" "+b;
            case SERVICE_LOST->"应召者阵亡 · 原岗待补";
            case SERVICE_RETURNING->"役毕，待回原岗";
            case SERVICE_SERVING_TURNS->"第 "+a+" 岗应召 · 余 "+b+" 轮";
            case SERVICE_SERVING_SIEGE->"第 "+a+" 岗应召 · 待解围归队";
            case DELAY_WORK_INDEX->"工序编号越界";
            case DELAY_AWAITING_SITE->"暂无合适地块，等候改址";
            case DELAY_SUSPENDED->"长期停工";
            case DELAY_DRAGON->"避龙";
            case DELAY_OBSTRUCTED->"等待让路";
            case DELAY_ALARM->"避险停工";
            case DELAY_SIEGE->"战时停工";
            case DELAY_CREW->"等候工匠";
            case DELAY_UNLOADED->"待抵达";
            case DELAY_PLAYER_BUILT->"玩家施工";
            case DELAY_TERRAIN_CHANGED->"地形变化";
            case DELAY_EXISTING_BUILDING->"已有建筑";
            case DELAY_CHEST_HEADROOM->"箱盖上方需留空";
            case DELAY_UNCERTAIN->Expanse.UNCERTAIN_REASON;
            case DELAY_HEIGHT_DIFF->"高差过大";
            case DELAY_SLOPE->"陡坡";
            case DELAY_WATER_WIDE->"水面过宽";
            case DELAY_FOUNDATION_HIGH->"地基过高";
            case DELAY_DEEP_WATER->"深水";
            case DELAY_NO_GROUND->"未探到坚实地基";
            case DELAY_PRIVATE_PLOT->"旧地或私人用地";
            case ROAD_DRAGON->"道路避龙";
            case ROAD_OBSTRUCTED->"道路等候让路";
            case ROAD_PRIVATE->"道路遇到设施";
            case ROAD_UNCERTAIN->"道路"+Expanse.UNCERTAIN_REASON;
            case ROAD_TERRAIN->"路段地形受阻";
            case ROAD_UNLOADED->"待路段加载";
            case MINING->"矿镇";
            case TIMBER_MASONRY->"林石建材镇";
            case AGRICULTURE->"粮仓农镇";
            case FISHERY_RIVER->"渔港镇";
            case FRONTIER_GARRISON->"边境军镇";
            case DEPOT_CORE->"粮草与基材";
            case DEPOT_MINERALS->"矿石与原料";
            case DEPOT_TIMBER->"原木与木板";
            case DEPOT_MASONRY->"砖石与工料";
            case DEPOT_FOOD->"农产与熟食";
            case DEPOT_KITCHEN->"农夫乐事食材与菜肴";
            case MARKET_FREIGHT->"商队将送达 "+a+" 件货物，还需 "+b+" 轮";
            case MARKET_DELAY->"商队正等候道路恢复通行";
            case MARKET_CONSIGNED->"商队代售 · 余 "+a+" 件";
            case DEPOT_ESTATE->"原仓实物已交割。另有民生与修建储备 · 粮 "+a+"、木 "+b+"、石 "+c+"，不可直接提取。";
            case DEPOT_MISSING->"物品模组未加载，交割已暂缓。存盘可能清空缺失物品，请保留卸载前的完整备份。";
            case DEPOT_PENDING->"已暂存 "+a+" 件。存档确认后可调拨，此前可在原仓取回。";
            case MARKET_LOCAL->"本地特产";
            case MARKET_DEMAND->"本地紧缺";
            case CARAVAN_TRAVEL->"我在押送这批货，到市集再开箱。";
            case CARAVAN_SELL->"这批货刚从邻镇运来，可以看看货单。";
            case CARAVAN_RETURN->"货款已经交清，我们正在返程。";
            case CARAVAN_FACTOR->"游商";
            case CARAVAN_PORTER->"脚夫";
            case STALL_TRADING->"今天轮到我看摊，傍晚就收市。";
            case SQUARE_VISIT->"我正要去广场和邻居碰面。";
            case FOUND_ACCEPTED->"开国条款已签署";
            case FOUND_PREPARING->"正在准备首都和安全落点";
            case FOUND_CHECKING->"正在核验降生位置和开局物资";
            case FOUND_DELAY->"首都区块尚未就绪。选择已保存，请重新进入继续。";
            case FOUND_DISABLED->"服务器已暂停存档。恢复保存后才能领取开局物资。";
            case FOUND_DAMAGED->"建国记录损坏，王国模拟已暂停。请恢复同一备份中的完整世界。";
            case FARM_RECEIVED->"已签收村社运单 #"+a+"，货物已入公仓。";
            case FARM_CHANGED->"货单或收货条件已变，请重新查看公仓。";
            case FARM_WAIT->"运单 #"+a+" 待收 · 粮 "+b+" 木 "+c+" 石 "+d;
            case SUPPLY_OFFER->"可补 "+a+" 个面包 · 身上已有 "+b+" 个";
            case SUPPLY_DONE->"已从公仓领取 "+a+" 个面包，随身共 "+b+" 个。";
            case SUPPLY_RETURN->"先单独取回暂存面包，再领公粮。";
            case SUPPLY_PACKED->"已带足 6 个普通面包。";
            case SUPPLY_FULL->"普通背包没有可用空间。";
            case SUPPLY_RESERVE->"口粮须留给居民或已签工单。";
            case SUPPLY_CLOSED->"公仓封存、警戒或账目待核，暂停补给。";
            case SUPPLY_EMPTY->"此仓没有可领的面包。";
            case SUPPLY_CHANGED->"物资或背包已变化，请重新核对补给。";
            case FOUND_INVALID->"选项与当前世界不符，请重新选择。";
            case FOUND_NO_ROOM->"请为开局物资腾出四个背包空位。";
            case FOUND_SAVE->"建国记录无法写入或核验。请检查世界文件和磁盘后重进。";
            case FOUND_UNSAFE->"首都附近没有安全落脚点，已保留开局选择。";
            case FOUND_EGG_MISSING->"已选龙蛋的模组缺失。请恢复冰火传说后重进。";
            case ALARM_RAISED->"警钟响起，市集停业";
            case ALARM_CLEAR->"警报解除，居民恢复作息";
            case BANNER_LOWER->"正在降下敌旗";
            case BANNER_RAISE->"正在升起己方战旗";
            case BANNER_CAPTURED->"广场已占领";
            case RIDER_READY->"护国龙骑士待命";
            case RIDER_LOST->"护国龙骑士已阵亡";
            case BANNER_FALL->"王都陷落，城防已移交";
            case BANNER_EXILE->"王廷迁往临时王都";
            case BANNER_RESTORED->"王都收复，王廷归来";
            case BANNER_EXTINCT->"王廷解散，居民和家产保留";
            case BANNER_SORTIE->"一日后将反攻旧都。驻防王宫或围攻临时王都可阻止反攻。";
            case BANNER_DEFENDED->"广场仍有守军";
            case BANNER_RECALLED->"战事中止，生还者归队。军费与损失见战局。";
            case BANNER_INTERCEPT->"你已被认出是交战国君主，卫队正在拦截！";
            case LEGACY_TEXT->legacy==null?"":legacy;
        };
    }

    /** Exhaustive bilingual UI prose; compiler rejects any unhandled Code. */
    public String render(boolean english){
        return switch(code){
            case NONE->"";
            case SUCCESSION_NOT_ON_ROSTER->english?"Not on this roster":"这位不在本国名册里";
            case SUCCESSION_ALREADY_REIGNING->english?"Already reigning":"已经在位了";
            case SUCCESSION_LOYALTY_LOW->english?"Loyalty below "+a:"忠诚太低（需要至少 "+a+"）";
            case SUCCESSION_OPEN_DEFIANCE->english?"Still in open defiance":"正在抗命中，无法指定";
            case DECREE_SUCCESSION_CHANGED->english?"Succession roster changed":"王廷人员有变动，请重新查看";
            case DECREE_CANNOT_NOMINATE->english?"Cannot name an heir now":"只有本国国王能指定继承人";
            case DECREE_ALREADY_NOMINATED->english?"Already designated":"已经是当前继承人了";
            case DECREE_SETTLED_TOWN_REQUIRED->english?"Requires a settled town":"得先在地图上建成边镇才行";
            case DECREE_CONDITIONS_CHANGED->english?"Conditions changed. Review again":"领地情况刚变了，请再点一次确认";
            case DECREE_INVALID_AID_AMOUNT->english?"Invalid supply amount":"调拨数量不对";
            case DECREE_CROWN_FUNDS_DIRECT->english?"Crown already funds direct towns":"国王直管领地直接花国库，不用额外拨木材石料";
            case DECREE_RELIEF_EN_ROUTE->english?"Relief is already en route":"上一批救济已经在路上了";
            case DECREE_INSUFFICIENT_STORES->english?"Insufficient royal stores":"国库里存货不够";
            case DECREE_NO_RELIEF_EN_ROUTE->english?"No relief en route":"当前没有在路上的救济车队";
            case DECREE_NEIGHBOUR_CARRYING->english?"Another town is carrying this grain":"这批援粮是邻镇发出的";
            case DECREE_STORES_FULL->english?"Royal stores are full":"国库装不下了，暂时收不回来";
            case DECREE_PETITION_CHANGED->english?"The petition has already changed":"对方请愿已经解决了";
            case DECREE_DIRECT_NO_TRIBUTE->english?"Direct towns owe no tribute":"这是你直管的城，不用自己给自己交税";
            case DECREE_RESOLVE_OPEN_LEVY->english?"Resolve the open levy first":"先批复手里那封征粮回信吧";
            case DECREE_ALREADY_EXEMPT->english?"Already exempt":"已经免过税了";
            case DECREE_NO_GRAIN_DUE->english?"No grain due":"眼下不欠粮";
            case DECREE_LEVY_PAUSED_REVOLT->english?"Suspended during revolt":"正在平叛中，暂时不能征调";
            case DECREE_INVALID_LEVY->english?"Invalid levy":"征粮数额不对";
            case DECREE_SAME_RATE->english?"Already at this rate":"已经是这个税率了";
            case MANOR_APPOINT_PAUSED_REVOLT->english?"Appointments paused during revolt":"正在平叛中，暂缓任免领主";
            case MANOR_ALREADY_GOVERNING->english?"Already governing here":"已经在管这座城了";
            case MANOR_BUILD_FARM_FIRST->english?"Build the irrigated farm first; Crown supplies camps":"得先建成灌溉田庄，营地暂由王库供养";
            case MANOR_CANDIDATE_WITHOUT_FIEF->english?"Choose a candidate without a fief":"请选一位还没分封领地的将领";
            case MANOR_NO_SPACE->english?"Make room in the fief's stores before granting it.":"封地仓容不足，先腾出地方再分封。";
            case MANOR_INSUFFICIENT_STARTUP->english?"Not enough stores for startup grant":"国库物资不够给新领主发启动资金";
            case MANOR_TERMS_ENDOW->english?"Grant "+a+" grain, "+b+" wood, "+c+" stone; self-funded after":"首次拨付粮 "+a+"、木 "+b+"、石 "+c+"，此后地方自理";
            case MANOR_TERMS_REVERT->english?"Surplus returns to Crown; extra stays local":"收回后余粮归国库，装不下的留在城里";
            case MANOR_TERMS_KEEP_LOCAL->english?"Keeps local stores; no extra grant":"换任直接接手城里现存物资，不花国库钱";
            case MANOR_TERMS_REVERT_PROTEST->english?"Returns surplus, but replacing costs "+a+" morale":"收回后余资归国库，但撤换爱戴的领主会掉 "+a+" 民心";
            case MANOR_TERMS_KEEP_LOCAL_PROTEST->english?"Keeps local stores; replacing costs "+a+" morale":"沿用地方库存，但撤换爱戴的领主会掉 "+a+" 民心";
            case WRIT_PETITION_EXPIRED->english?"Petition expired":"这份请愿已经过期了";
            case WRIT_OPEN_ORDER_EXISTS->english?"Wait for the current order to finish":"先等上一道命令办完吧";
            case WRIT_PAUSED_REVOLT->english?"Orders paused during revolt":"正在平叛中，先稳住局面再发令";
            case WRIT_DEFIANT_COOLDOWN->english?"Lord in defiance for "+a+" more watches":"领主抗命中，尚需 "+a+" 轮";
            case WRIT_DEMAND_ONLY_FIEF->english?"Only fiefs can be levied "+a+" grain":"只能向分封出去的领主征粮 "+a;
            case WRIT_CLEAR_PRIOR_TRIBUTE->english?"Wait for current tribute first":"先结清之前的欠粮或等在途粮车送到";
            case WRIT_STILL_EXEMPT->english?"Town is currently tax-exempt":"这座城还在免税期内";
            case WRIT_NEED_RECEIVER_TOWN->english?"Choose another town to receive aid":"需要选另一座能收粮的本国城镇";
            case WRIT_ONE_POST_AT_A_TIME->english?"One post at a time":"每次只能抽调一处岗哨";
            case WRIT_ALREADY_SERVING->english?"A guard is already serving":"已经抽调过一队人马在王城值守了";
            case WRIT_NEED_BUILT_POST->english?"Build a guard post on site first":"得先实地建起岗哨才能抽调守卫";
            case WRIT_SIEGE_NO_CALL->english?"Cannot leave during a siege":"城池正在被围攻，守军走不开";
            case WRIT_UNKNOWN_FOCUS->english?"Unknown priority":"发展方向不对";
            case WRIT_INVALID_ORDER->english?"Invalid order":"这道命令当前用不了";
            case WRIT_ARRIVES_NEXT_WATCH->english?"Arrives next watch":"下一轮就会送到";
            case WRIT_DIRECT_RULE->english?"Direct rule":"国王直管";
            case WRIT_READY_TO_OBEY->english?"Ready to obey":"愿意听从调遣";
            case WRIT_LOST_TRUST->english?"Lost trust in the Crown":"对你已失去信任，不愿听令";
            case WRIT_UNREST_STAY->english?"Unrest at home — asks to stay":"城里不太平，请求留守本地";
            case WRIT_GRAIN_TIGHT_FARM->english?"Grain is tight — farm first":"存粮不够，得先种田稳住口粮";
            case REPLY_DEFY_LOCAL->english?"Defies the Crown to guard home (grain "+a+", reserve "+b+")":"宁失王宠也要守住本地（当时存粮 "+a+"，须留 "+b+"）";
            case REPLY_NO_TRUST->english?"No longer trusts the Crown":"对你心存疑虑，不愿交出余粮";
            case REPLY_LOW_MORALE_LOYALTY->english?"Low morale and loyalty":"城里民心与忠诚太低，拒绝交粮";
            case REPLY_HELP_NEIGHBOUR->english?"Gladly sends surplus to a friend":"友邻有难，愿以余粮相助";
            case REPLY_SPARE_AFTER_RATIONS->english?"Has grain to spare after rations":"留够百姓口粮后还有余粮可交";
            case REPLY_GRANARY_EMPTY->english?"Granary is empty until harvest":"粮仓见底了，等下次收成再说";
            case REPLY_FEAR_RATIONS->english?"Fears penalty; will cut into rations":"畏惧惩处，被迫动用口粮";
            case REPLY_OBEY_RATIONS->english?"Obeys the Crown; will cut into rations":"服从王命，动用口粮";
            case REPLY_DOUBT_PROMISE->english?"Doubts Crown promise (grain "+a+", reserve "+b+")":"难信王室承诺（当时存粮 "+a+"，须留 "+b+"）";
            case REPLY_PROTECT_PEOPLE->english?"Puts local rations first (grain "+a+", reserve "+b+")":"优先保全民生，请重议（当时存粮 "+a+"，须留 "+b+"）";
            case REPLY_DEFER_STOCK->english?"Asks to defer (grain "+a+", reserve "+b+")":"当时存粮 "+a+"，须留 "+b+"，请求延期";
            case REPLY_PARTIAL_STOCK->english?"Offers "+c+" now, deferring "+d+" (grain "+a+", reserve "+b+")":"当时存粮 "+a+"，须留 "+b+"，先交 "+c+"，余 "+d+" 请延期";
            case DEV_NEEDS_RANK->english?"Upgrade to "+rankEn(a)+" first":"得先升到「"+rankZh(a)+"」再说";
            case DEV_WORK_HALTED->english?"Work halted":"工地暂停施工";
            case DEV_GRANARY_FULL->english?"Granary full":"粮仓快装满了";
            case DEV_NEEDS_GRAIN->english?"Needs "+a+" grain":"至少要备 "+a+" 份粮食";
            case DEV_TREASURY_FULL->english?"Treasury full":"金库快装满了";
            case DEV_MORALE_MAX->english?"Morale at maximum":"百姓民心已满";
            case DEV_NEEDS_WOOD_STONE->english?"Needs "+a+" wood & "+a+" stone":"需要木材和石料各 "+a+" 份";
            case PETITION_WAIVE_DEBT->english?"Forgive "+a+" grain":"免除欠粮 "+a;
            case PETITION_SEND_GOODS->english?"Send "+b+" "+goodsEn(a):"送 "+b+" "+goodsZh(a);
            case SERVICE_LOST->english?"Guard fell in battle; post vacant":"来援的守卫阵亡了，原岗空缺";
            case SERVICE_RETURNING->english?"Duty done; heading home":"值守期满，正在回程";
            case SERVICE_SERVING_TURNS->english?"Post #"+a+" called · "+b+" watches left":"第 "+a+" 岗应召 · 余 "+b+" 轮";
            case SERVICE_SERVING_SIEGE->english?"Post #"+a+" called · awaiting siege end":"第 "+a+" 岗应召 · 待解围归队";
            case DELAY_WORK_INDEX->english?"Work index out of range":"施工蓝图异常";
            case DELAY_AWAITING_SITE->english?"No suitable site. Picking another":"附近地势不适，正在另选新址";
            case DELAY_SUSPENDED->english?"Work suspended":"工程已暂停";
            case DELAY_DRAGON->english?"Dragon nearby":"附近有恶龙出没";
            case DELAY_OBSTRUCTED->english?"Path blocked":"有人挡在工地";
            case DELAY_ALARM->english?"Town alarm":"城中拉响警报";
            case DELAY_SIEGE->english?"Battle nearby":"周边正在交战";
            case DELAY_CREW->english?"Awaiting builders":"等待工匠赶到";
            case DELAY_UNLOADED->english?"Visit to resume":"走近现场自动动工";
            case DELAY_PLAYER_BUILT->english?"Player built nearby":"你在附近动过土，暂缓施工";
            case DELAY_TERRAIN_CHANGED->english?"Terrain changed":"地势有变，暂缓施工";
            case DELAY_EXISTING_BUILDING->english?"Building in the way":"原地已有建筑";
            case DELAY_CHEST_HEADROOM->english?"Chest lid blocked above":"箱盖上方需留空，暂缓施工";
            case DELAY_UNCERTAIN->english?"Land record incomplete":"地块记录不全，暂缓施工";
            case DELAY_HEIGHT_DIFF->english?"Elevation gap too steep":"附近高差过大，暂缓落址";
            case DELAY_SLOPE->english?"Terrain too steep":"地势过陡，暂缓落址";
            case DELAY_WATER_WIDE->english?"Too much open water":"水面过宽，暂缓落址";
            case DELAY_FOUNDATION_HIGH->english?"Foundation too high":"地基落差过大，暂缓落址";
            case DELAY_DEEP_WATER->english?"Deep water blocks site":"深水阻挡，暂缓落址";
            case DELAY_NO_GROUND->english?"No solid ground found":"未探到坚实地基，暂缓落址";
            case DELAY_PRIVATE_PLOT->english?"Protected or claimed land":"旧地或私人用地，暂缓落址";
            case ROAD_DRAGON->english?"Dragon near road":"道路附近有恶龙";
            case ROAD_OBSTRUCTED->english?"Road occupied":"路上有行人挡道";
            case ROAD_PRIVATE->english?"Road obstructed":"前方道路有建筑阻挡";
            case ROAD_UNCERTAIN->english?"Road record incomplete":"路段记录不全";
            case ROAD_TERRAIN->english?"Terrain blocks road":"前方地势太陡，修路暂停";
            case ROAD_UNLOADED->english?"Visit road to continue":"靠近路段后继续铺路";
            case MINING->english?"Mining town":"矿镇";
            case TIMBER_MASONRY->english?"Timber and stone":"林石建材镇";
            case AGRICULTURE->english?"Farming town":"粮仓农镇";
            case FISHERY_RIVER->english?"Fishing port":"渔港镇";
            case FRONTIER_GARRISON->english?"Garrison town":"边境军镇";
            case DEPOT_CORE->english?"Staples":"粮草与基材";
            case DEPOT_MINERALS->english?"Ores and supplies":"矿石与原料";
            case DEPOT_TIMBER->english?"Logs and planks":"原木与木板";
            case DEPOT_MASONRY->english?"Masonry and fittings":"砖石与工料";
            case DEPOT_FOOD->english?"Produce and meals":"农产与熟食";
            case DEPOT_KITCHEN->english?"Farmer's Delight pantry":"农夫乐事食材与菜肴";
            case MARKET_FREIGHT->english?"Caravan bringing "+a+" items in "+b+" watches":"商队将送达 "+a+" 件货物，还需 "+b+" 轮";
            case MARKET_DELAY->english?"Caravan waiting for a clear road":"商队正等候道路恢复通行";
            case DEPOT_ESTATE->english?"Local stock transferred. "+a+" food, "+b+" timber and "+c+" stone are reserved for relief and construction.":server();
            case DEPOT_MISSING->english?"Item mod missing. Transfer paused. Saving may erase missing items. Keep a full backup from before removal.":
                "物品模组未加载，交割已暂缓。存盘可能清空缺失物品，请保留卸载前的完整备份。";
            case DEPOT_PENDING->english?a+" items pending. You may reclaim them here until the next confirmed save.":
                "已暂存 "+a+" 件。存档确认后可调拨，此前可在原仓取回。";
            case MARKET_CONSIGNED->english?"Consignment · "+a+" remaining":"商队代售 · 余 "+a+" 件";
            case MARKET_LOCAL->english?"Local specialty":"本地特产";
            case MARKET_DEMAND->english?"Local demand":"本地紧缺";
            case CARAVAN_TRAVEL->english?"I am guarding this load. We trade at the next market.":"我在押送这批货，到市集再开箱。";
            case CARAVAN_SELL->english?"This load just arrived from a nearby town. Have a look.":"这批货刚从邻镇运来，可以看看货单。";
            case CARAVAN_RETURN->english?"The accounts are settled. We are heading home.":"货款已经交清，我们正在返程。";
            case CARAVAN_FACTOR->english?"Traveling merchant":"游商";
            case CARAVAN_PORTER->english?"Porter":"脚夫";
            case STALL_TRADING->english?"I am tending the stall until dusk.":"今天轮到我看摊，傍晚就收市。";
            case SQUARE_VISIT->english?"I am meeting the neighbours in the square.":"我正要去广场和邻居碰面。";
            case FOUND_ACCEPTED->english?"Your charter is sealed":"开国条款已签署";
            case FOUND_PREPARING->english?"Preparing your capital and checking the landing":"正在准备首都和安全落点";
            case FOUND_CHECKING->english?"Verifying your arrival and supplies":"正在核验降生位置和开局物资";
            case FOUND_DELAY->english?"The capital is still loading. Your choice is saved. Rejoin to continue.":"首都区块尚未就绪。选择已保存，请重新进入继续。";
            case FOUND_DISABLED->english?"Saving is disabled. Enable world saves to receive your supplies.":"服务器已暂停存档。恢复保存后才能领取开局物资。";
            case FOUND_DAMAGED->english?"The charter is unreadable. Simulation paused. Restore a complete matching backup.":"建国记录损坏，王国模拟已暂停。请恢复同一备份中的完整世界。";
            case FARM_RECEIVED->english?"Village delivery #"+a+" received into public stores.":"已签收村社运单 #"+a+"，货物已入公仓。";
            case FARM_CHANGED->english?"Delivery or access changed. Check the depot again.":"货单或收货条件已变，请重新查看公仓。";
            case FARM_WAIT->english?"Shipment #"+a+" waiting · "+b+" food, "+c+" timber, "+d+" stone":"运单 #"+a+" 待收 · 粮 "+b+" 木 "+c+" 石 "+d;
            case SUPPLY_OFFER->english?"Collect "+a+" bread · carrying "+b:"可补 "+a+" 个面包 · 身上已有 "+b+" 个";
            case SUPPLY_DONE->english?"Took "+a+" bread from the depot. Carrying "+b+".":"已从公仓领取 "+a+" 个面包，随身共 "+b+" 个。";
            case SUPPLY_RETURN->english?"Collect your pending bread separately first.":"先单独取回暂存面包，再领公粮。";
            case SUPPLY_PACKED->english?"Already carrying at least 6 plain bread.":"已带足 6 个普通面包。";
            case SUPPLY_FULL->english?"No space in your main inventory.":"普通背包没有可用空间。";
            case SUPPLY_RESERVE->english?"Reserved for residents or signed orders.":"口粮须留给居民或已签工单。";
            case SUPPLY_CLOSED->english?"Supply suspended during a seal, alarm or account review.":"公仓封存、警戒或账目待核，暂停补给。";
            case SUPPLY_EMPTY->english?"No bread available at this depot.":"此仓没有可领的面包。";
            case SUPPLY_CHANGED->english?"Supplies or inventory changed. Check the depot again.":"物资或背包已变化，请重新核对补给。";
            case FOUND_INVALID->english?"The options have changed. Please choose again.":"选项与当前世界不符，请重新选择。";
            case FOUND_NO_ROOM->english?"Leave four empty inventory slots for starting supplies.":"请为开局物资腾出四个背包空位。";
            case FOUND_SAVE->english?"The founding charter could not be written or verified. Check the world files and disk before rejoining.":"建国记录无法写入或核验。请检查世界文件和磁盘后重进。";
            case FOUND_UNSAFE->english?"No safe landing near the capital. Your choice has been saved.":"首都附近没有安全落脚点，已保留开局选择。";
            case FOUND_EGG_MISSING->english?"The chosen egg is unavailable. Restore Ice and Fire and rejoin.":"已选龙蛋的模组缺失。请恢复冰火传说后重进。";
            case ALARM_RAISED->english?"Alarm raised. Market closed.":"警钟响起，市集停业";
            case ALARM_CLEAR->english?"All clear. Residents resume their routines.":"警报解除，居民恢复作息";
            case BANNER_LOWER->english?"Lowering the enemy standard":"正在降下敌旗";
            case BANNER_RAISE->english?"Raising our standard":"正在升起己方战旗";
            case BANNER_CAPTURED->english?"Square captured":"广场已占领";
            case RIDER_READY->english?"Dragon knight ready":"护国龙骑士待命";
            case RIDER_LOST->english?"The dragon knight has fallen":"护国龙骑士已阵亡";
            case BANNER_FALL->english?"The capital has fallen and its watch has stood down.":"王都陷落，城防已移交";
            case BANNER_EXILE->english?"The court has moved to a temporary seat.":"王廷迁往临时王都";
            case BANNER_RESTORED->english?"The court has reclaimed its capital.":"王都收复，王廷归来";
            case BANNER_EXTINCT->english?"The court has dissolved. Residents keep their homes and belongings.":"王廷解散，居民和家产保留";
            case BANNER_SORTIE->english?"A counterattack begins in one day. Guard the palace or besiege the temporary seat to stop it.":"一日后将反攻旧都。驻防王宫或围攻临时王都可阻止反攻。";
            case BANNER_DEFENDED->english?"Defenders still hold the square.":"广场仍有守军";
            case BANNER_RECALLED->english?"Fighting has ended. Survivors are returning. The campaign report lists costs and losses.":"战事中止，生还者归队。军费与损失见战局。";
            case BANNER_INTERCEPT->english?"The guards recognise you as an enemy ruler and are moving to intercept!":"你已被认出是交战国君主，卫队正在拦截！";
            case LEGACY_TEXT->legacy==null?"":legacy;
        };
    }

    public static String answer(Peerage.Answer ans,boolean english){
        return switch(ans){
            case ACCEPT->english?"Agreed":"愿意遵命";
            case PART->english?"Partial offer":"请求少交一点";
            case DEFER->english?"Asks to defer":"请求宽限几日";
            case REVIEW->english?"Asks to review":"请求重新商议";
            case REFUSE->english?"Refused":"婉言谢绝";
            case DEFY->english?"Open defiance":"公然抗命";
        };
    }
    public static String development(Development d,boolean english){
        return switch(d){
            case AUTO->english?"Auto":"自由发展";
            case FARM->english?"Farm":"重点种田";
            case TRADE->english?"Trade":"重点通商";
            case DEFENCE->english?"Defend":"加强城防";
        };
    }
    public static String petition(Petition p,boolean english){
        return switch(p){
            case NONE->english?"All quiet — no petitions":"城里一切安稳，眼下没有急事";
            case APPEAL->english?"Townsfolk appeal: levy cut into rations":"百姓告状：征粮太重，快吃不上饭了";
            case HUNGER->english?"Short on food — asking for grain":"城里缺粮，请求王城拉一把";
            case TIMBER->english?"Short on timber for building":"建城缺木头，请求调拨一批";
            case STONE->english?"Short on stone for building":"建城缺石料，请求调拨一批";
        };
    }
    public static String rankServer(Rank rank){
        return switch(rank){
            case REVOLT->"叛乱";
            case WANTED->"通缉";
            case EXILE->"驱逐";
            case REFUSAL->"拒市";
            case WATCH->"警戒";
            case WARY->"戒备";
            case SOVEREIGN->"君主";
            case HERO->"英雄";
            case PATRON->"恩人";
            case FRIEND->"友善";
            case TRAVELLER->"旅客";
            case PENDING->"待报";
            case HOSTILE->"敌对";
        };
    }
    public static String rank(Rank rank,boolean english){
        return switch(rank){
            case REVOLT->english?"Revolt":"叛乱中";
            case WANTED->english?"Wanted":"通缉犯";
            case EXILE->english?"Exiled":"禁止入城";
            case REFUSAL->english?"Refused trade":"拒绝交易";
            case WATCH->english?"Under watch":"严密盯防";
            case WARY->english?"Wary":"略有戒心";
            case SOVEREIGN->english?"Sovereign":"国王（本国）";
            case HERO->english?"Hero":"护国英雄";
            case PATRON->english?"Patron":"城邦恩人";
            case FRIEND->english?"Friend":"友善贵客";
            case TRAVELLER->english?"Traveller":"陌生旅人";
            case PENDING->english?"Pending":"消息在途";
            case HOSTILE->english?"Hostile":"敌对匪帮";
        };
    }
    public static String rule(Justice.Rule r,boolean english){
        return switch(r){
            case REVOLT->english?"Revolt":"叛乱中";
            case NEAR_REVOLT->english?"Near revolt":"民怨沸腾";
            case GUARD_DEFIANCE->english?"Guards defiant":"禁卫不听号令";
            case TEAMS_HALTED->english?"Teams halted":"暂停向外拓荒";
            case FOLKS_LEAVING->english?"Folks leaving":"百姓陆续离乡";
            case UNREST->english?"Unrest":"人心浮动";
            case UNITED->english?"United":"万众一心";
            case STABLE->english?"Stable":"安居乐业";
        };
    }
    public static String recent(RowNote kind,String text,boolean english){
        return switch(kind){
            case NONE->english?"Clear — welcome to trade":"清白（可安心进城交易）";
            case WOLVES->english?"Fighting back against Crimson Wolves carries no penalty.":"绯狼团是主动抢劫的匪帮，反击他们不会遭各国通缉。";
            case TEXT->text==null?"":text;
        };
    }
    public static String thanks(RowNote kind,String text,boolean english){
        return switch(kind){
            case NONE->english?"No deeds recorded yet":"尚未在当地帮过居民";
            case WOLVES->english?"The Wolves never negotiate and accept no relief.":"绯狼团只认刀剑不认钱，无法花钱买平安。";
            case TEXT->text==null?"":text;
        };
    }

    /** Legacy 1.3.8 SavedData compatibility for persisted Writ.reason strings without reasonCode. */
    public static StatusNote fromLegacyWritReason(String s){
        if(s==null||s.isEmpty())return EMPTY;
        return switch(s){
            case "下一轮送达"->of(Code.WRIT_ARRIVES_NEXT_WATCH);
            case "王室直辖"->of(Code.WRIT_DIRECT_RULE);
            case "愿遵王命"->of(Code.WRIT_READY_TO_OBEY);
            case "王室无信，难再听令"->of(Code.WRIT_LOST_TRUST);
            case "当地不稳，请准留守"->of(Code.WRIT_UNREST_STAY);
            case "存粮未足，请先务农"->of(Code.WRIT_GRAIN_TIGHT_FARM);
            case "不再信任王室，不肯交出余量"->of(Code.REPLY_NO_TRUST);
            case "民心与忠诚不足，拒绝出资"->of(Code.REPLY_LOW_MORALE_LOYALTY);
            case "友邻有难，愿以余粮相助"->of(Code.REPLY_HELP_NEIGHBOUR);
            case "留足生计后仍有余量"->of(Code.REPLY_SPARE_AFTER_RATIONS);
            case "仓中已空，请待下次收成"->of(Code.REPLY_GRANARY_EMPTY);
            case "畏惧惩处，将动用口粮"->of(Code.REPLY_FEAR_RATIONS);
            case "服从王命，将动用口粮"->of(Code.REPLY_OBEY_RATIONS);
            default->{
                int[] nums=extractInts(s);
                if(s.startsWith("宁失王宠也要守住本地")&&nums.length>=2)yield of(Code.REPLY_DEFY_LOCAL,nums[0],nums[1]);
                if(s.startsWith("难信王室承诺")&&nums.length>=2)yield of(Code.REPLY_DOUBT_PROMISE,nums[0],nums[1]);
                if(s.startsWith("优先保全民生")&&nums.length>=2)yield of(Code.REPLY_PROTECT_PEOPLE,nums[0],nums[1]);
                if(s.contains("请求延期")&&nums.length>=2)yield of(Code.REPLY_DEFER_STOCK,nums[0],nums[1]);
                if(s.contains("先交")&&nums.length>=4)yield of(Code.REPLY_PARTIAL_STOCK,nums[0],nums[1],nums[2],nums[3]);
                yield legacyText(s);
            }
        };
    }

    /** Legacy 1.3.8 SavedData compatibility for persisted Town.reason strings without freezeCode. */
    public static StatusNote fromLegacyFreezeReason(String s){
        if(s==null||s.isEmpty())return of(Code.DELAY_SUSPENDED);
        if(Expanse.UNCERTAIN_REASON.equals(s))return of(Code.DELAY_UNCERTAIN);
        return switch(s){
            case "长期停工"->of(Code.DELAY_SUSPENDED);
            case "玩家施工"->of(Code.DELAY_PLAYER_BUILT);
            case "地形变化"->of(Code.DELAY_TERRAIN_CHANGED);
            case "已有建筑"->of(Code.DELAY_EXISTING_BUILDING);
            case "箱盖上方需留空"->of(Code.DELAY_CHEST_HEADROOM);
            case "高差过大"->of(Code.DELAY_HEIGHT_DIFF);
            case "陡坡"->of(Code.DELAY_SLOPE);
            case "水面过宽"->of(Code.DELAY_WATER_WIDE);
            case "地基过高"->of(Code.DELAY_FOUNDATION_HIGH);
            case "深水"->of(Code.DELAY_DEEP_WATER);
            case "未探到坚实地基"->of(Code.DELAY_NO_GROUND);
            case "旧地或私人用地"->of(Code.DELAY_PRIVATE_PLOT);
            default->legacyText(s);
        };
    }

    private static int[] extractInts(String s){
        int[] buf=new int[4];int count=0,i=0,n=s.length();
        while(i<n&&count<4){
            if(s.charAt(i)>='0'&&s.charAt(i)<='9'){
                int v=0;
                while(i<n&&s.charAt(i)>='0'&&s.charAt(i)<='9'){v=v*10+(s.charAt(i)-'0');i++;}
                buf[count++]=v;
            }else i++;
        }
        return java.util.Arrays.copyOf(buf,count);
    }
}
