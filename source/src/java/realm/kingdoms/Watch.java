package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Server-thread, distance-limited settlement streaming. No tickets or forced chunk reads.
 * 36 active guards maximum per server. Only one patrol action is attempted per second. */
public final class Watch {
    static final int MAX=36;
    private static Watch live;
    final ServerLevel world;
    final Site.Atlas chart;
    final Census book;
    final Landmarks landmarks;
    final Map<Integer,Human> active=new HashMap<>();
    final Streets streets=new Streets();
    final MarketLife markets=new MarketLife(this);
    final Caravans caravans=new Caravans(this);
    private final Map<UUID,Traveller> players=new HashMap<>();
    int playerCursor,postBudget,settleBudget;
    Frontier frontier;
    final Court court;
    final String unavailable;
    static Watch running(ServerLevel level){return live!=null&&live.world==level?live:null;}
    static Frontier border(ServerLevel w){return live!=null&&live.world==w?live.frontier:null;}
    static int banner(Level world,int house){
        var f=world instanceof ServerLevel w?border(w):null;
        var sim=f!=null?f.sim:world.isClientSide?Chronicle.current:null;
        return sim==null?house:sim.original(house);
    }
    static boolean foes(Level world,int a,int b){
        var f=world instanceof ServerLevel w?border(w):null;
        var sim=f!=null?f.sim:world.isClientSide?Chronicle.current:null;
        return sim==null?Crown.foes(a,b):sim.foes(a,b);
    }
    // Commercial hostility alone cannot authorise combat against an
    // undeclared rival. Outlaws and independent houses keep their own rules.
    static boolean atWar(Level world,int a,int b){
        if((a==0||b==0)&&a>=0&&b>=0&&a<8&&b<8&&world instanceof ServerLevel w){
            var f=border(w);
            if(f!=null)return f.sim.combatants(a,b);
        }
        return foes(world,a,b);
    }
    private final Random patrolRng;
    final boolean marked;
    Opening opening;
    private long lastNews=-1000;
    private int patrolIndex;
    private static final int[][] NEAR={{0,0},{1,0},{-1,0},{0,-1},{0,1},{1,-1},{-1,1}};
    private static final int[][] INNER={
        // Posts avoid both ends of the main tripwire and the dragon platforms.
        {0,-10,87,-56,-27,-56},{1,10,87,-56,27,-56},
        {2,-12,71,0,-31,0},{1,12,71,0,31,0},
        {0,-10,71,13,-10,31},{1,10,71,13,10,31},
        {1,-3,71,62,-3,83},{2,3,71,62,3,83},
        {0,-4,71,121,-4,143},{1,4,71,121,4,143}
    };
    private static final class Traveller {
        int welcome=2,delay=11,serial=0;
        int area=-1,authority=-1,posts=-1;
        long shopUpdate,trackingUntil;
        BlockPos tracking;
        boolean offered,legacy;
        String condition="";
    }
    static void bind(){
        if(Inspector.ENABLED)Inspector.bind();
        var f=MinecraftForge.EVENT_BUS;
        f.addListener(Watch::tick);f.addListener(Watch::stop);
        f.addListener(Watch::logout);
        f.addListener(Watch::returnToAtlas);
        f.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL,false,
            PlayerEvent.PlayerChangedDimensionEvent.class,Watch::invalidateDesk);
        f.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL,false,
            PlayerEvent.PlayerRespawnEvent.class,Watch::invalidateDesk);
        f.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,true,
            net.minecraftforge.event.level.LevelEvent.CreateSpawnPosition.class,Opening::spawn);
        // Reattach an already verified 1.2.0 UUID to its original address.
        // Arrival is never sufficient evidence to grant a vacant household.
        f.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,false,
            net.minecraftforge.event.entity.EntityJoinLevelEvent.class,e->{
                if(!(e.getLevel() instanceof ServerLevel w))return;
                if(e.getEntity() instanceof Mob mob)CitizenTarget.attach(mob);
                if(e.loadedFromDisk()&&e.getEntity() instanceof LivingEntity v&&Scriptorium.profile(v)!=null&&
                    ResidentIndex.site(v.getPersistentData())>=3&&live!=null&&live.court!=null&&live.world==w.getServer().overworld())
                    live.book.residence(v);
            });
        Accession.bind(f);
        Dominion.bind(f);
        WarMounts.bind(f);
        WarAlarm.bind(f);
        Frontier.register();
        Court.register();
    }
    private Watch(ServerLevel w){
        world=w;chart=Site.chart(w);book=Census.get(w);landmarks=new Landmarks(w);
        marked=chart.home&&java.nio.file.Files.isRegularFile(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data/dragonhold.guard"));
        var justice=CourtBook.get(w);
        opening=Opening.check(w,chart,marked);
        boolean needsFrontier=opening==Opening.ACTIVE;
        var expansion=needsFrontier?Ledger.get(w):null;
        var errors=new ArrayList<String>();
        if(chart.broken)errors.add("大陆 "+Continent.NAME+"/plan.dat");
        if(expansion!=null&&chart.fresh)expansion.sim.continent=chart.continent;
        if(expansion!=null&&(expansion.sim.continent!=chart.continent||
            expansion.terrain!=null&&!expansion.terrain.matches(chart)))errors.add("拓境与大陆布局版本不一致");
        if(book==null)errors.add("户籍 "+Census.KEY+".dat");
        if(justice==null)errors.add("司法 "+CourtBook.KEY+".dat");
        if(needsFrontier&&expansion==null)errors.add("拓境 "+Ledger.KEY+".dat");
        // Partial activation could authorize orders with default loyalty or
        // expire warrants against an incomplete map. Leave the books untouched.
        if(expansion!=null&&!chart.reference()&&expansion.terrain==null&&!chart.fresh)
            errors.add("拓境勘测 "+Ledger.KEY+".dat");
        chart.recording=needsFrontier&&errors.isEmpty();
        if(errors.isEmpty()){
            if(expansion!=null&&!chart.reference()&&expansion.terrain==null){
                expansion.terrain=Terrain.start(w,chart);
                expansion.setDirty();
            }
            frontier=needsFrontier?new Frontier(this,w,expansion):null;
            if(frontier!=null&&(expansion.oldDepots!=0||frontier.deposits.stopped())){
                errors.add("dragonkingdoms_depot.dat");
                chart.recording=false;
            }
        }
        unavailable=String.join("、",errors);
        if(errors.isEmpty()){
            court=new Court(this,justice);
            if(frontier!=null){frontier.govern();if(chart.fresh)expansion.setDirty();}
        }else{
            court=null;frontier=null;
            com.mojang.logging.LogUtils.getLogger().error("Dragonhold paused; cannot read {}",unavailable);
        }
        if(frontier!=null)Life.outlying(this);
        if(Inspector.ENABLED)Observation.attach(this);
        patrolRng=new Random(w.getSeed()^w.getGameTime());
    }
    public static boolean validTrade(ServerPlayer player,net.minecraft.world.inventory.MerchantMenu menu){
        var c=live!=null&&live.world.getServer()==player.getServer()?live.court:null;
        return c==null||c.market.current(player,menu);
    }
    public static boolean recordsPlayerIncidents(net.minecraft.world.entity.npc.Villager v,Entity actor){
        if(!(actor instanceof ServerPlayer))return false;
        var c=court(v.level());return c!=null&&c.map.home(v)!=null;
    }
    static Court court(Level w){return live!=null&&live.world==w?live.court:null;}
    private static void stop(ServerStoppedEvent e){
        if(live!=null){
            if(live.court!=null)live.court.market.clear();
            if(live.book!=null)live.book.index.cancel();
            if(live.frontier!=null&&live.frontier.ledger.terrain!=null)live.frontier.ledger.terrain.detach();
        }
        live=null;Accession.clear();Site.clear();
    }
    private static void returnToAtlas(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getTo()==Level.OVERWORLD&&event.getEntity() instanceof ServerPlayer p&&live!=null&&
           live.world==p.serverLevel()&&live.court!=null){
            live.chartTo(p);
            if(live.frontier!=null)live.frontier.send(p);
            Reputation.send(live.court,p);
        }
    }
    private static void invalidateDesk(PlayerEvent e){
        if(live!=null&&live.frontier!=null&&e.getEntity() instanceof ServerPlayer p&&p.getServer()==live.world.getServer())
            live.frontier.remove(p.getUUID());
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(live!=null&&e.getEntity() instanceof ServerPlayer p){
            live.players.remove(p.getUUID());
            if(live.frontier!=null)live.frontier.mailLogout(p.getUUID());
            if(live.court!=null)live.court.logout(p);
            if(live.frontier!=null)live.frontier.remove(p.getUUID());
        }
    }
    private static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        MinecraftServer server=ServerLifecycleHooks.getCurrentServer();
        if(server==null)return;
        var level=server.overworld();
        if(level==null||server.getPlayerList().getPlayers().isEmpty()&&live==null)return;
        if(Accession.waiting(level))return;
        if(live==null||live.world!=level)live=new Watch(level);
        if(Accession.arrive(live)&&server.getPlayerList().getPlayerCount()==1)return;
        if(live.court==null){
            if(server.getTickCount()%20==0)live.dispatch();
            return;
        }
        if(server.getTickCount()%4==0)CivicWire.flush();
        if(!live.chart.sites.isEmpty())live.court.step();
        if(live.frontier!=null)live.frontier.step();
        if(server.getTickCount()%20==0)live.dispatch();
    }
    static boolean loaded(ServerLevel w,BlockPos p,int margin){
        for(int x=(p.getX()-margin)>>4;x<=((p.getX()+margin)>>4);x++)
            for(int z=(p.getZ()-margin)>>4;z<=((p.getZ()+margin)>>4);z++)
                if(w.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    static boolean clear(BlockGetter w,BlockPos p){
        var b=w.getBlockState(p.below());
        if(b.is(BlockTags.LEAVES)||b.is(Blocks.MAGMA_BLOCK)||b.is(Blocks.CACTUS)||!b.isFaceSturdy(w,p.below(),Direction.UP))return false;
        return clearSpace(w,p);
    }
    static boolean clearSpace(BlockGetter w,BlockPos p){
        for(int i=0;i<2;i++){
            var q=p.above(i);var s=w.getBlockState(q);
            if(!s.getFluidState().isEmpty()||!s.getCollisionShape(w,q).isEmpty()||s.is(Blocks.TRIPWIRE)||s.is(BlockTags.FIRE)||
                s.is(Blocks.POWDER_SNOW)||s.is(Blocks.SWEET_BERRY_BUSH))return false;
        }
        return true;
    }
    static boolean nearDragon(ServerLevel w,BlockPos p,int radius){
        return !w.getEntitiesOfClass(LivingEntity.class,new AABB(p).inflate(radius),
                e->Court.isDragon(e)&&Court.dragonAlive(e)&&!Aerie.dragon(e)).isEmpty();
    }
    boolean nearby(BlockPos pos,double radius){
        for(ServerPlayer p:world.players())if(pos.distToCenterSqr(p.position())<=radius*radius)return true;
        return false;
    }
    // Ignore callbacks from an earlier occupant of an active slot.
    boolean retired(LivingEntity body){
        if(Aerie.knight(body))return frontier==null||!frontier.aerie.current(body);
        if(body instanceof Human h&&h.freight!=0)return !caravans.current(h);
        if(body instanceof Human p&&p.crew()&&p.peer!=0)return frontier==null||!frontier.audience.current(p);
        return body instanceof Human r&&r.guard()&&!r.resident()&&active.get(r.slot)!=r;
    }
    /** Confirmed deaths have a single settlement path. The active slot is
     * retired only AFTER every participant in this tick has been identified. */
    void recordDeaths(Map<LivingEntity,LivingDeathEvent> confirmed){
        if(confirmed.isEmpty())return;
        if(frontier!=null)frontier.recordDeaths(confirmed.keySet());
        long now=world.getGameTime();
        for(var entry:confirmed.entrySet()){
            var v=entry.getKey();
            if(v instanceof Human r&&r.guard()&&!r.resident()){
                active.remove(r.slot);
                int post=frontier==null?r.slot:frontier.muster.lossPost(r);
                if(!r.sortie&&post>=0){
                    book.loss(post,now);
                    if(frontier!=null)frontier.capitals.loss(r.house(),post);
                    if(frontier!=null&&r.house()==Crown.WOLVES){
                        book.retireCampPost(post);
                        campLoss(post,now);
                    }
                }
            }
            if(v instanceof Human human){
                if(human.freight!=0)caravans.casualty(human);
                Life.died(this,human,now);
            }
            if(frontier!=null)frontier.casualty(v,entry.getValue().getSource());
            else if(Scriptorium.profile(v)!=null)book.death(v,now);
        }
    }
    private void campLoss(int slot,long now){
        var army=frontier.sim.army;
        int key=slot/20;
        for(var site:chart.sites)if(site.key()==key&&site.house()==Crown.WOLVES){
            int count=Blueprint.forSite(site).posts.size();
            if(count==0||slot%20>=count)return;
            for(int i=0;i<count;i++)if(!book.depleted(key*20+i,now))return;
            // Let a battle already in contact settle its own victory, loot and return.
            for(var e:army.marches)if(e.duty==Expedition.Duty.RAID&&e.goal.key==key&&
                e.stage==Expedition.Stage.CONTACT)return;
            if(army.cleared.add(key)){frontier.changed();campReport();}
        }
    }
    boolean wolvesGone(){
        if(frontier==null||frontier.sim.army.cleared.isEmpty())return false;
        for(var s:chart.sites)if(s.house()==Crown.WOLVES&&!frontier.sim.army.cleared.contains(s.key()))return false;
        return true;
    }
    void campReport(){
        int left=0;
        for(var s:chart.sites)if(s.house()==Crown.WOLVES&&!frontier.sim.army.cleared.contains(s.key()))left++;
        String news=left==0?"绯狼团覆灭，所有营寨均已攻破，残兵不再获得增援。":"绯狼团营寨被攻破，尚余 "+left+" 座。";
        frontier.sim.note(0,-1,4,null,news);frontier.announce(news);
    }
    private void dispatch(){
        if(court==null){
            for(var p:world.players())if(!players.containsKey(p.getUUID())){
                players.put(p.getUUID(),new Traveller());
                p.displayClientMessage(Component.literal("§c龙冠诸国 · 账本读取失败或版本不兼容，原件已保留。§f"+unavailable),false);
                p.displayClientMessage(Component.literal("§e本次暂停王国经营、派遣、驻军、入住、司法和图志。请退出后核查版本或恢复匹配的完整存档，勿删除账本。"),false);
            }
            return;
        }
        if(chart.sites.isEmpty()&&frontier==null){
            for(var p:world.players())if(!players.containsKey(p.getUUID())){
                players.put(p.getUUID(),new Traveller());
                p.displayClientMessage(Component.literal("§6龙冠诸国 · §e"+opening.message),false);
                chartTo(p);
            }
            return;
        }
        long now=world.getGameTime();
        postBudget=3;settleBudget=2;
        for(var it=active.entrySet().iterator();it.hasNext();){
            Human u=it.next().getValue();
            if(!u.isAlive()||u.isRemoved()){
                // Streaming, cancellation and despawn are not confirmations.
                it.remove();continue;
            }
            if(u.dismissedPatrol()||(frontier!=null&&frontier.obsolete(u))||(u.sortie&&u.campaign==0&&(u.tickCount>2500||safeZone(u.blockPosition())||!wildEnabled()))
                ||!nearby(u.blockPosition(),u.sortie?106:118)
                ||(!u.sortie&&!nearby(u.start,120)&&!WarAlarm.defending(u)&&(frontier==null||!frontier.field.detached(u.slot)))||u.getY()<world.getMinBuildHeight()){
                u.discard();it.remove();
            }
        }
        caravans.pulse();
        if(world.players().isEmpty())return;
        book.index.check(world,book);
        if(marked){
            Households.settle(this);
            if(frontier==null||frontier.sim.ownerOf(0)==0)for(int i=0;i<INNER.length;i++){
                int[] f=INNER[i];
                var a=new BlockPos(f[1],f[2],f[3]);
                if(!nearby(a,78))continue;
                if(!loaded(world,a,3)||!clear(world,a))continue;
                // The same seed without Dragonhold is not a place to summon palace guards.

                garrison(0,f[0],i,a,new BlockPos(f[4],f[2],f[5]));
            }
        }
        for(Site place:chart.sites){
            if(place.house()==0){
                if(frontier!=null&&!marked)frontier.capitals.rally(place);
                continue;
            }
            var center=place.at(0,-1,0);
            if(!nearby(center,place.districts()?place.envelope()+125:119)||!landmarks.inspect(place).valid())continue;
            court.map.discover(place);
            // Household charters and shop identities survive a change of ruler.
            // Occupation cannot confer a second garrison on an extinct realm.
            boolean occupied=frontier!=null&&place.house()<8&&frontier.sim.ownerOf(place.key())!=frontier.sim.original(place.house());
            var plan=Blueprint.forSite(place);
            for(int ix=0;ix<plan.beds.size()&&settleBudget>0;ix++){
                int home=plan.city==null?ix:plan.city.homeAt(ix);
                var b=plan.beds.get(home);
                if(place.districts()&&!nearby(place.at(b.x(),b.floor()+1,b.z()),84))continue;
                if(!markets.room(place.key()))break;
                if(book.house(world,place,b,home))settleBudget--;
            }
            int i=0;
            if(place.districts())Counters.duty(this,place);
            if(occupied)continue;
            for(var post:plan.posts){
                if(postBudget<=0)break;
                var a=place.at(post.x(),post.floor()+1,post.z());
                var b=place.at(post.toX(),post.floor()+1,post.toZ());
                int key=place.key()*20+i++;
                if(frontier!=null&&frontier.capitals.defeated(frontier.sim.original(place.house()),key))continue;
                if(Landmarks.post(world,a,b))garrison(frontier==null?place.house():frontier.sim.ownerOf(place.key()),post.role(),key,a,b);
            }
        }
        if(frontier!=null){
            frontier.pulse();
            Households.place(this);
        }
        var humans=world.players();
        for(ServerPlayer p:humans)notify(p,now);
        court.second();
        if(wildEnabled()&&active.size()<=MAX-6){
            ServerPlayer p=humans.get(Math.floorMod(playerCursor++,humans.size()));
            var t=players.get(p.getUUID());
            if(!p.isSpectator()&&t.delay<=0&&openField(p.blockPosition())) {
                boolean ok=sendPair(p,t);
                t.delay=ok?128+patrolRng.nextInt(82):9;
            }
        }
    }
    void trackMerchant(ServerPlayer p,BlockPos desk){
        var t=players.get(p.getUUID());
        if(t!=null){t.tracking=desk.immutable();t.trackingUntil=world.getGameTime()+1200;}
    }
    private void notify(ServerPlayer p,long now){
        var t=players.computeIfAbsent(p.getUUID(),k->new Traveller());
        if(t.welcome>0&&--t.welcome==0){
            if(frontier!=null){
                var blocked=frontier.sim.towns.stream().filter(Expanse.Town::invalidWork).toList();
                if(!blocked.isEmpty()){
                    var names=blocked.stream().limit(3).map(town->town.name).toList();
                    p.displayClientMessage(Component.literal("§e拓境账 · "+String.join("、",names)+
                        (blocked.size()>3?"等 "+blocked.size()+" 处":"")+"工序编号越界，施工暂停，其他城镇照常运行。原件见 data/dragonkingdoms-recovery。"),false);
                }
            }
            if(Opening.owner(p,world)&&!world.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,
                p.getBoundingBox().inflate(96),v->v.getType()==EntityType.VILLAGER&&court.map.residence(v)>=0).isEmpty())
                migrationHint(p);
            boolean known=book.greeted(p);
            if(court.book.welcome.add(p.getUUID())||!known){
                if(marked)p.displayClientMessage(Component.translatable("dragonkingdoms.market.home_welcome"),false);
                else if(frontier!=null&&frontier.sim.founding!=null&&frontier.sim.founding.house>0&&Accession.ruler(p))
                    p.displayClientMessage(Component.translatable("dragonkingdoms.market.local_welcome",
                        Component.translatable("dragonkingdoms.atlas.place."+frontier.sim.capital(0)),Component.keybind("key.dragonkingdoms.atlas")),false);
                else if(chart.sites.stream().anyMatch(s->s.house()==Crown.MARKET))
                    p.displayClientMessage(Component.translatable("dragonkingdoms.market.welcome"),false);
                court.book.setDirty();
                p.displayClientMessage(Component.translatable("dragonkingdoms.living.welcome",Component.keybind("key.dragonkingdoms.atlas")),false);
            }
            if(frontier==null){
                p.displayClientMessage(Component.literal("§6◆ §e龙冠诸国 §7· §e"+opening.message),false);
            }else if(frontier.exhausted()){
                p.displayClientMessage(Component.literal("§6◆ §e龙冠传信 §7· §e"+Frontier.NO_LAND),false);
            }else{
                // The charter itself is world state; welcomed is persisted per
                // player. Existing towns are stronger evidence than a login.
                if(!frontier.sim.charter||!known&&frontier.sim.towns.stream().noneMatch(town->town.builder==0)){
                    String notice=frontier.sim.charter?"signed":frontier.allowed(p)?"owner":"guest";
                    p.displayClientMessage(Component.translatable("dragonkingdoms.living."+notice),false);
                }
            }
            chartTo(p);
        }
        if(t.welcome==0&&opening==Opening.ASK&&t.offered!=Opening.owner(p,world))chartTo(p);
        if(t.delay>0)t.delay--;
        Site a=chart.nearest(p.getX(),p.getZ());
        if(a==null)return;
        double r=a.house()==0?287:(a.districts()?a.envelope():a.radius())+15;
        int area=a.d2(p.getX(),p.getZ())>r*r?-1:a.key();
        // The wilderness seat has no discovery banner beyond its meeting
        // point. Its signed shops still need the normal public refresh.
        if(a.house()==0&&!marked&&(frontier==null||a.d2(p.getX(),p.getZ())>28*28))area=-1;
        if(area==-1&&frontier!=null){
            var seat=a.house()==0&&HomeCounter.inside(a,p.blockPosition())?a:null;
            refreshShops(t,p,seat,now,t.area!=-1);
        }
        if(area!=-1){
            var condition=a.house()==0?null:landmarks.status(a);
            if(condition!=null&&!condition.valid()){
                boolean known=(book.visited()&(1L<<a.key()))!=0;
                if(t.area!=-2&&!p.isSpectator()&&!condition.partial()&&(known||frontier!=null&&!chart.fresh)){
                    String hint=known?condition.warning():"未找到完整据点，旧区不补建。可在图志另选目的地。";
                    p.displayClientMessage(Component.literal("§e"+a.label()+" · "+hint),true);
                    t.area=-2;t.condition=hint;
                }
                return;
            }
            String notice=condition==null?"":condition.warning().trim();
            String census=a.house()==0?"":book.fixedStatus(a,now);
            int authority=frontier!=null&&a.house()<8?frontier.sim.original(frontier.sim.ownerOf(a.key())):a.house();
            boolean combat=frontier!=null&&authority==a.house()&&a.house()>0&&a.house()<8&&a.type()==Site.CAPITAL&&
                frontier.sim.diplomacy.declared(frontier.sim.original(a.house()));
            int posts=combat?frontier.capitals.strength(frontier.sim.original(a.house())):-1;
            if(combat)census="";
            if(!census.isEmpty())notice=notice.isEmpty()?census:notice+" · "+census;
            if(t.area!=area||t.authority!=authority||t.posts!=posts||!notice.equals(t.condition)){
                t.authority=authority;t.posts=posts;
                if(book.discover(a)){
                    if(frontier!=null&&a.type()==0&&frontier.sim.outworks.visit(a.house(),frontier.sim.turn))frontier.changed();
                    for(ServerPlayer s:world.players())chartTo(s);
                }
                var c=Crown.of(authority);
                String change=notice.isEmpty()?((t.area==area||t.area==-2)&&!t.condition.isEmpty()?"  §a设施已恢复":""):"  §e"+notice;
                var town=Component.translatable("dragonkingdoms.atlas.place."+a.key());
                var realm=Component.translatable("dragonkingdoms.atlas.realm."+authority);
                var label=authority==a.house()?Component.literal("◆  ").append(town).append("  ·  ").append(realm).append(change):
                    Component.translatable("dragonkingdoms.siege.governed",town,realm);
                if(combat)label.append(" · ").append(Component.translatable("dragonkingdoms.siege.fighting",posts));
                if(!p.isSpectator())p.displayClientMessage(label.withStyle(s->s.withColor(TextColor.fromRgb(c.contrast()))),true);
            }
            refreshShops(t,p,a,now,t.area!=area);
            t.condition=notice;
        }
        t.area=area;
    }
    private void refreshShops(Traveller t,ServerPlayer p,Site fixed,long now,boolean entered){
        if(!entered&&now<t.shopUpdate)return;
        if(now>=t.trackingUntil)t.tracking=null;
        var guide=fixed==null?ShopGuide.outlying(this,p,t.tracking):ShopGuide.nearby(this,fixed,p,t.tracking,false);
        var target=guide==null?null:guide.at(t.tracking);
        if(target==null||!target.available())t.tracking=null;
        if(guide!=null)guide.send(p);
        t.shopUpdate=now+40;
    }
    void migrationHint(ServerPlayer p){
        var t=players.get(p.getUUID());
        if(t!=null&&!t.legacy&&Opening.owner(p,world)){
            t.legacy=true;p.displayClientMessage(Component.translatable("dragonkingdoms.living.upgrade"),false);
        }
    }
    private void chartTo(ServerPlayer player){
        boolean offer=opening==Opening.ASK&&Opening.owner(player,world);
        var t=players.get(player.getUUID());
        if(t!=null)t.offered=offer;
        Gazette.send(player,chart,book,opening.message,offer);
    }
    static void accept(ServerPlayer player){
        Watch w=live;
        if(w==null||w.court==null||w.frontier!=null||w.opening!=Opening.ASK||!Opening.owner(player,w.world))return;
        Ledger ledger;
        try{
            ledger=Enrollment.commit(w.world,w.chart);
        }catch(java.io.IOException|RuntimeException problem){
            com.mojang.logging.LogUtils.getLogger().warn("Cannot activate Dragonhold frontier",problem);
            player.displayClientMessage(Component.literal("§e接入未完成。请检查存档空间和区域文件后重进。若已有拓境账本，请保留原件。"),false);
            return;
        }
        // Keep this court, its witnesses, registered residents and any open
        // market session. Only the new seat and strategic clock are attached.
        w.frontier=new Frontier(w,w.world,ledger);
        Life.outlying(w);
        w.opening=Opening.ACTIVE;
        w.court.map.registerSites();w.court.recognize(player);
        w.frontier.govern();w.frontier.changed();
        for(var p:w.world.players()){
            w.chartTo(p);
            w.frontier.send(p);
        }
        w.frontier.announce(w.frontier.exhausted()?Frontier.NO_LAND:
            "已接入。七国自动拓境，本国需由君主在图志 → Tab 签发。原有建筑和旧地保留。");
        if(!ledger.occupied.isEmpty())w.frontier.announce("已避开旧区块及无法核实的区域，共 "+ledger.occupied.cardinality()+
            " 个地块。仅在图内新地选址。若全图已探索，可另建世界。");
    }
    void garrison(int h,int role,int slot,BlockPos a,BlockPos b){
        if(frontier!=null&&frontier.field.detached(slot))return;
        if(frontier!=null&&h==Crown.WOLVES&&frontier.sim.army.cleared.contains(slot/20))return;
        if(postBudget==0||active.size()>=MAX||active.containsKey(slot)||book.depleted(slot,world.getGameTime())
            ||!nearby(a,82)||!loaded(world,a,6)||!loaded(world,b,1)||!clear(world,a))return;
        // A passer-by on a post must not suppress that whole post or cause a collision.
        for(int[] d:NEAR){
            var here=a.offset(d[0],0,d[1]);
            if(!clear(world,here)||!world.getEntitiesOfClass(LivingEntity.class,new AABB(here).inflate(.12),e->!e.isSpectator()).isEmpty())continue;
            if(spawn(h,role,slot,here,b,false))postBudget--;
            return;
        }
    }
    boolean spawn(int h,int role,int slot,BlockPos a,BlockPos b,boolean field){
        return spawn(h,role,slot,a,b,field,null);
    }
    boolean spawn(int h,int role,int slot,BlockPos a,BlockPos b,boolean field,java.util.function.Consumer<Human> bind){
        if(active.size()>=MAX||active.containsKey(slot))return false;
        var u=Human.create(world);
        if(u==null)return false;
        u.muster(h,role,slot,a,b,field);
        if(!field&&(slot<3000||Army.postTown(slot)>0))Life.recall(this,u,"watch/"+h+"/"+slot);
        if(bind!=null)bind.accept(u);
        if(!field&&frontier!=null)frontier.muster.restorePost(u);
        if(!field&&frontier!=null&&!frontier.field.enrol(u))return false;
        if(!world.addFreshEntity(u))return false;
        if(!field&&frontier!=null)frontier.muster.returned(u);
        active.put(slot,u);return true;
    }
    boolean wildEnabled(){
        return world.getDifficulty()!=Difficulty.PEACEFUL&&world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }
    private boolean safeZone(BlockPos p){return Math.max(Math.abs(p.getX()),Math.abs(p.getZ()))<470;}
    private boolean openField(BlockPos p){
        if(safeZone(p)||p.getY()<46||frontier!=null&&!frontier.open(p))return false;
        for(Site a:chart.sites){
            int buffer=a.envelope()+37;
            if(a.d2(p.getX(),p.getZ())<buffer*buffer)return false;
        }
        return true;
    }
    BlockPos surface(int x,int z){
        var c=world.getChunkSource().getChunkNow(x>>4,z>>4);
        if(c==null)return null;
        int y=c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)+1;
        BlockPos p=new BlockPos(x,y,z);
        if(world.getBlockState(p.below()).is(Blocks.SNOW))p=p.below();
        return clear(world,p)?p:null;
    }
    int patrolEnemy(int primary,int x,int z,int serial){
        int enemy=Crown.WOLVES;
        double min=Double.MAX_VALUE;
        for(var site:chart.sites){
            int flag=frontier==null?site.house():frontier.sim.ownerOf(site.key());
            if(flag==0||!atWar(world,primary,flag))continue;
            double d=site.d2(x,z);
            if(d<min){enemy=flag;min=d;}
        }
        if(primary>0&&primary<=7&&enemy==Crown.WOLVES&&serial%2==0){
            var opponents=new ArrayList<Integer>();
            for(int h=1;h<8;h++)if(atWar(world,primary,h))opponents.add(h);
            if(!opponents.isEmpty())enemy=opponents.get(patrolRng.nextInt(opponents.size()));
        }
        return enemy;
    }
    private boolean sendPair(ServerPlayer p,Traveller t){
        var here=p.blockPosition();
        if(Math.max(Math.abs(here.getX()),Math.abs(here.getZ()))<529||!p.onGround()&&!p.getAbilities().flying)return false;
        for(Human man:active.values())if(man.sortie&&man.distanceToSqr(p)<155*155)return false;
        // Look for two traversable converging paths, not two spawn points across a river.
        double initial=Math.toRadians(p.getYRot());
        for(int attempt=0;attempt<10;attempt++){
            double rad=initial+attempt*(Math.PI*.618034);
            int x=here.getX()-(int)Math.round(Math.sin(rad)*32),z=here.getZ()+(int)Math.round(Math.cos(rad)*32);
            int a=Math.abs(Math.cos(rad))>.70?1:0,b=1-a;
            BlockPos center=surface(x,z);
            if(center==null||Math.abs(center.getY()-here.getY())>10||!openField(center)||!loaded(world,center,18))continue;
            boolean ok=true;
            BlockPos[] path=new BlockPos[25];
            for(int j=-12;j<=12;j++){
                var test=surface(x+a*j,z+b*j);
                if(test==null||Math.abs(test.getY()-center.getY())>3||j>-12&&Math.abs(test.getY()-path[j+11].getY())>1){ok=false;break;}
                path[j+12]=test;
            }
            if(!ok||nearDragon(world,center,32))continue;
            BlockPos[] soldiers=new BlockPos[6];
            for(int i=0;i<6;i++){
                int j=i%3;
                var side=i<3?1:-1;
                int d=(10+j)*side;
                int dz=(j==0?0:j==1?-2:2)*side;
                var pos=surface(x+a*d+b*dz,z+b*d+a*dz);
                if(pos==null||Math.abs(pos.getY()-center.getY())>3||!openField(pos)||
                    !world.getEntitiesOfClass(LivingEntity.class,new AABB(pos).inflate(.12)).isEmpty()){ok=false;break;}
                soldiers[i]=pos;
            }
            if(!ok)continue;
            var closest=chart.nearest(x,z);
            int primary=frontier==null?closest.house():frontier.fieldOwner(x,z,frontier.sim.ownerOf(closest.key()));
            if(primary==0&&frontier==null&&!marked)primary=1;
            int enemy=patrolEnemy(primary,x,z,t.serial);
            if(wolvesGone()&&(primary==Crown.WOLVES||enemy==Crown.WOLVES))continue;
            boolean both=t.serial++%3!=2;
            for(int i=0;i<(both?6:3);i++){
                int rival=both?(i<3?enemy:primary):-1;
                spawn(i<3?primary:enemy,i%3,10000+(patrolIndex++&0x7fffff),soldiers[i],path[i<3?1:23],true,r->r.rival=rival);
            }
            var patrol=Component.translatable("dragonkingdoms.atlas.regiment."+banner(world,primary));
            p.displayClientMessage(both?Component.translatable("dragonkingdoms.war_alarm.encounter",patrol,
                Component.translatable("dragonkingdoms.atlas.regiment."+banner(world,enemy))):
                Component.translatable("dragonkingdoms.war_alarm.patrol",patrol),true);
            return true;
        }
        return false;
    }
    static void engaged(Human a,Human b){
        Watch w=live;
        if(w==null||w.world!=a.level()||!atWar(w.world,a.house(),b.house())||w.world.getGameTime()-w.lastNews<600)return;
        w.lastNews=w.world.getGameTime();
        var region=w.chart.nearest(a.getX(),a.getZ());
        if(region==null)return;
        String item=region.label()+"附近  "+Crown.of(banner(w.world,a.house())).badge()+"与"+Crown.of(banner(w.world,b.house())).badge()+"交锋";
        w.book.clash(item,w.lastNews);
        for(ServerPlayer s:w.world.players())w.chartTo(s);
    }
}
