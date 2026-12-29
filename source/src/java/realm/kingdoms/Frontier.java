package realm.kingdoms;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;
import static realm.kingdoms.Expanse.*;

/** Ordinary strategic turns never request chunks. The opt-in steward owns one short construction lease. */
final class Frontier {
    final Watch watch;
    final Steward manager=new Steward(this);
    private final CourtPost.Feed post=new CourtPost.Feed();
    private UUID recipient;
    final Capitals capitals=new Capitals(this);
    final ServerLevel world;
    final Ledger ledger;
    final Expanse sim;
    final Survey geo;
    final Dominion dominion;
    final BannerSiege sieges;
    final WarAlarm alarms;
    final Aerie aerie;
    final Labour workers;
    final Masonry works;
    final Works buildings;
    final DepotJournal deposits;
    final Causeway causeway;
    final Muster muster;
    final FieldCommand field;
    final MilitaryDesk military;
    final Audience audience;
    final YardWorks yards;
    final RoyalDesk royal;
    private final Set<UUID> synced=new HashSet<>();
    private int round,previous,knownHeir;
    private final Map<Integer,Long> hazard=new HashMap<>();
    boolean dirty=true;

    Frontier(Watch commander,ServerLevel w){
        this(commander,w,Ledger.get(w));
    }
    Frontier(Watch commander,ServerLevel w,Ledger register){
        watch=commander;world=w;ledger=Objects.requireNonNull(register);sim=ledger.sim;
        var chart=commander.chart;
        var terrain=ledger.terrain;
        if(terrain!=null)chart.meetingPoint(terrain.seat);
        var hubs=chart.sites.stream().map(s->new Survey.Hub(sim.original(s.house()),s.x(),s.z(),s.envelope(),s.type())).toList();
        dominion=new Dominion(sim,chart.sites);
        alarms=new WarAlarm(this);sieges=new BannerSiege(this);aerie=new Aerie(this);
        geo=new Survey(w.getSeed(),terrain==null?Survey.northwind():terrain.observations,hubs,dominion);
        geo.roaming=terrain!=null;geo.scouting=geo.roaming&&!terrain.complete();
        chart.recording=true;
        if(sim.continent&&sim.convoys.lanes.isEmpty()){
            sim.convoys=routes(chart.sites);
            ledger.setDirty();
        }
        workers=new Labour(this);works=new Masonry(this);causeway=new Causeway(this);muster=new Muster(this);
        audience=new Audience(this);royal=new RoyalDesk(this);field=new FieldCommand(this);military=new MilitaryDesk(this);
        knownHeir=sim.realms[0].peers.line.heir;
        yards=new YardWorks(this);
        buildings=new Works(this);
        deposits=new DepotJournal(this);
        if(ledger.oldDepots!=0&&!deposits.stopped()){
            ledger.handover();
            deposits.release();
        }
        reserve();
    }
    static Convoys routes(List<Site> sites){
        int[][] gates=new int[11][];
        for(var site:sites)if(site.type()==0&&site.house()!=0){
            var p=site.waypoint();
            gates[site.house()]=new int[]{p.getX(),p.getZ()};
        }
        var book=new Convoys();
        for(int h=1;h<=7;h++)book.connect(h,gates);
        return book;
    }
    void reserve(){
        dominion.refresh();sieges.refresh();
        int[] points=new int[2*sim.towns.size()];int i=0;
        for(var t:sim.towns)if(!t.awaitingSite()){points[i++]=t.x;points[i++]=t.z;}
        watch.chart.frontier=i==points.length?points:Arrays.copyOf(points,i);
    }
    boolean near(BlockPos at,int radius){return watch.nearby(at,radius);}
    static BlockPos ground(ServerLevel world,int x,int z){
        var c=world.getChunkSource().getChunkNow(x>>4,z>>4);
        if(c==null)return null;
        int y=c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)+1;
        // A route through a compact market is at street level. A canopy,
        // windmill or porch on the same column is not a scout spawn point.
        var running=Watch.running(world);
        var site=running==null?null:running.chart.atChunk(x>>4,z>>4);
        if(site!=null&&MarketLife.borough(site)){
            int dx=x-site.x(),dz=z-site.z();
            var col=Blueprint.forSite(site).column(site.dx(dx,-dz),-site.dz(dx,-dz));
            if(col!=null&&col.margin==0)y=site.y()+1;
        }
        var p=new BlockPos(x,y,z);
        if(world.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.SNOW))p=p.below();
        return Watch.clear(world,p)?p:null;
    }
    void changed(){
        dirty=true;ledger.setDirty();
        var line=sim.realms[0].peers.line;
        if(knownHeir!=line.heir){
            knownHeir=line.heir;
            for(var player:world.players())if(allowed(player))watch.court.chat(player,line.report);
        }
    }
    static void register(){
        Aerie.register();
        var events=MinecraftForge.EVENT_BUS;
        events.addListener(EventPriority.LOWEST,false,BlockEvent.BreakEvent.class,e->touched(e.getLevel(),e.getPos(),e.getState(),true));
        events.addListener(EventPriority.LOWEST,false,BlockEvent.EntityPlaceEvent.class,e->{
            if(e.getLevel() instanceof ServerLevel level){
                var border=Watch.border(level);
                if(border!=null&&border.buildings.plots.preview==e)return;
            }
            if(e.getEntity() instanceof net.minecraft.world.entity.player.Player){
                if(e instanceof BlockEvent.EntityMultiPlaceEvent group){
                    for(var b:group.getReplacedBlockSnapshots())touched(e.getLevel(),b.getPos(),b.getReplacedBlock(),false);
                }else touched(e.getLevel(),e.getPos(),e.getBlockSnapshot().getReplacedBlock(),false);
            }
        });
        events.addListener(EventPriority.LOWEST,false,PlayerInteractEvent.RightClickBlock.class,e->{
            var i=e.getItemStack().getItem();
            if(i instanceof net.minecraft.world.item.BucketItem||i instanceof net.minecraft.world.item.HoeItem||
               i instanceof net.minecraft.world.item.ShovelItem||i instanceof net.minecraft.world.item.AxeItem||
               i instanceof net.minecraft.world.item.BoneMealItem){
                tool(e.getLevel(),e.getPos());
                if(e.getFace()!=null)tool(e.getLevel(),e.getPos().relative(e.getFace()));
            }
        });

        events.addListener(EventPriority.LOWEST,false,SleepFinishedTimeEvent.class,e->{
            if(e.getLevel() instanceof ServerLevel w){
                var manager=Watch.border(w);
                if(manager!=null){
                    long bonus=e.getNewTime()-w.getDayTime();
                    if(bonus>0&&bonus<=24000){manager.sim.remainder+=(int)bonus;manager.changed();}
                }
            }
        });
    }
    static void touched(LevelAccessor level,BlockPos pos,net.minecraft.world.level.block.state.BlockState before,boolean breaking){
        if(!(level instanceof ServerLevel w)||w.dimension()!=Level.OVERWORLD)return;
        var f=Watch.border(w);if(f==null||before==null)return;
        if(f.buildings.edited(pos))return;
        int x=pos.getX(),z=pos.getZ();
        int cx=Math.floorDiv(x,64)*64+32,cz=Math.floorDiv(z,64)*64+32;
        if(!f.sim.continent&&!Survey.inRange(cx,cz)&&(Math.max(Math.abs(x),Math.abs(z))<700||Math.max(Math.abs(x),Math.abs(z))>3990))return;
        f.ledger.claims.note(pos,before,breaking);
    }
    static void tool(LevelAccessor level,BlockPos pos){
        if(level instanceof ServerLevel w&&Watch.loaded(w,pos,0))touched(w,pos,w.getBlockState(pos),false);
    }
    void recordDeaths(Set<LivingEntity> confirmed){
        muster.recordDeaths(confirmed);
        field.deaths(confirmed);
        workers.migrantDeaths(confirmed);
        audience.deaths(confirmed);
    }
    /** The court has checked final death state after any totem or cancellation. */
    void casualty(LivingEntity body,DamageSource source){
        buildings.death(body);
        if(body instanceof Human p&&p.crew())workers.casualty(p);
        // A civilian enlisted for a shift keeps the household. Death on
        // watch must open that vacancy, not charge a second garrison post.
        if(body instanceof Human h?h.resident():body instanceof net.minecraft.world.entity.npc.Villager)lostHome(body);
        if(body.level()!=world)return;
        var cause=source.getEntity();
        if(cause==null)return;
        var name=ForgeRegistries.ENTITY_TYPES.getKey(cause.getType());
        if(name==null||!"iceandfire".equals(name.getNamespace())||!name.getPath().endsWith("_dragon"))return;
        for(Town t:sim.towns){
            if(Survey.dist(t.x,t.z,body.getBlockX(),body.getBlockZ())<54&&
                Scriptorium.profile(body)!=null){
                sim.danger(t,"龙袭",36);changed();
            }
        }
    }
    private void lostHome(LivingEntity v){
        if(!watch.book.death(v,world.getGameTime()))return;
        int slot=ResidentIndex.slot(v);
        if(!ResidentIndex.border(slot))return;
        var t=sim.town((slot-512)/8);
        if(t==null||t.fallen())return;
        if(t.residents>0){
            t.residents--;
            Battle b=sim.contest(t.id);
            if(v.level()==world&&b!=null&&sim.turn>=b.arrival)b.civilians++;
        }
        t.order=Math.max(0,t.order-2);
        t.households=watch.book.occupied(t.id);changed();
    }
    boolean allowed(ServerPlayer p){
        return Opening.owner(p,world);
    }
    void govern(){
        var c=watch.court;
        var previous=sim.mandate();
        sim.govern(c.loyalty(),c.rebellion());
        if(sim.mandate()!=previous)dirty=true;
    }
    void order(ServerPlayer p,Decree order){
        if(!allowed(p))return;
        watch.court.recognize(p);govern();
        String why=order.apply(sim,Crown.HOME);
        if(!why.isEmpty())watch.court.chat(p,why);
        else{
            sim.realms[0].peers.line.review(sim,sim.realms[0]);
            changed();
            if(order.action()==Decree.Action.APPOINT)audience.pulse();
        }
        send(p);
    }
    static final String NO_LAND="本国"+Launch.NO_SITE.label+"。旧地不补建，原有聚落照常运作。可另建默认世界。";
    boolean exhausted(){
        return !geo.scouting&&sim.realms[0].launches==0&&geo.seek(sim,0,0,ledger::reserved)==null;
    }
    void toggle(ServerPlayer p,boolean value){
        if(!allowed(p)||sim.charter==value)return;
        watch.court.recognize(p);govern();
        if(value&&!sim.accepts()){
            watch.court.chat(p,"陛下，"+sim.mandate().reason()+"。按 J → R 查看。");
            send(p);return;
        }
        sim.permit(value);
        String message="§e暂停新派遣，已有城镇和在途队伍保留。";
        if(value){
            message="§6拓境令已签发，王室自备物资。";
            if(sim.realms[0].launches==0){
                var launch=sim.attempt(geo,sim.realms[0],ledger::reserved);
                if(launch==Launch.READY){reserve();message+="斥候已出发。";}
                else if(launch==Launch.NO_SITE)message+=NO_LAND;
                else message+=launch.label+"。";
            }
        }
        p.displayClientMessage(Component.literal(message),true);
        changed();send(p);
    }
    private void bulletin(String key,Object... values){
        var line=Component.translatable("dragonkingdoms.frontier.news",Component.translatable("dragonkingdoms.border."+key,values));
        for(var p:world.players())p.displayClientMessage(line,false);
    }
    void announce(String text){
        for(var p:world.players())p.displayClientMessage(Component.literal("§6◆ §e拓境志  §7·  §f"+text),false);
    }
    boolean open(BlockPos pos){
        for(Town t:sim.towns)if(!t.fallen()&&!t.awaitingSite()&&Survey.dist(t.x,t.z,pos.getX(),pos.getZ())<72)return false;
        return true;
    }
    int fieldOwner(int x,int z,int otherwise){
        int best=9999,owner=otherwise;
        for(var t:sim.towns)if(!t.fallen()&&!t.awaitingSite()&&t.stage>0){
            int d=Survey.dist(t.x,t.z,x,z);
            if(d<t.zone()&&d<best){best=d;owner=t.occupier;}
        }
        return owner;
    }
    private void dispatchMail(){
        var court=watch.court;
        var ruler=court.book.ruler;
        var player=ruler==null?null:world.getServer().getPlayerList().getPlayer(ruler);
        // The existing decree screen still requires the overworld. Reading a
        // message in the Nether does not grant the right to send a decree.
        if(player==null||!Court.owner(player)){post.reset();recipient=null;return;}
        if(!player.isAlive()||player.isRemoved()||player.isSpectator())return;
        if(!ruler.equals(recipient)){post.reset();recipient=ruler;}
        var batch=post.poll(sim,court.response::sealed);
        if(batch!=null)Chronicle.deliver(player,batch);
    }
    void mailLogout(UUID id){
        if(id.equals(recipient)){post.reset();recipient=null;}
    }
    // The production/watch path used by the live server and its regression
    // harness. Freeze the choice before any material producer is run.
    void economyWatch(long stamp){
        Provision.gates(this);
        Warehouse.accounting(sim,()->{
            Provision.route(this);
            int cleared=sim.army.cleared.size();
            sim.advance(geo,ledger::reserved,watch.wildEnabled());
            capitals.report();
            if(sim.army.cleared.size()>cleared)watch.campReport();
            ledger.harvest.land.step(this);
            LocalEconomy.step(this,stamp);
            Provision.route(this);
        });
    }
    public void step(){
        aerie.tick();
        if(world.getServer().getPlayerList().getPlayers().isEmpty()){sieges.idle();manager.stop();return;}
        long stamp=world.getGameTime();
        works.reports(stamp);
        ledger.claims.finish(world);
        sieges.tick(stamp);
        capitals.tick(stamp);
        if(geo.scouting){
            int count=geo.cells.size();
            ledger.terrain.tick(world,geo,ledger);
            if((count!=geo.cells.size()||!geo.scouting)&&sim.charter&&sim.realms[0].launches==0&&
               sim.attempt(geo,sim.realms[0],ledger::reserved)==Launch.READY){
                reserve();changed();
                bulletin("march",sim.towns.get(sim.towns.size()-1).name);
            }
            if(!geo.scouting){
                announce(exhausted()?NO_LAND:
                    "地形勘测完成，共 "+geo.cells.size()+" 处候选地。队伍抵达后仍会复核地面。");
                dirty=true;
            }
        }
        checkMarches();
        int work=0;
        while(work<96){
            Integer id=watch.chart.growing.poll();
            if(id==null)break;
            ledger.growth(id);work++;
        }
        if(work!=0)ledger.setDirty();
        if(sim.clock<0){sim.clock=stamp;sim.remainder=PERIOD-80;changed();}
        long dt=stamp-sim.clock;sim.clock=stamp;
        if(dt>0)sim.remainder+=(int)Math.min(dt,PERIOD);
        if(sim.remainder>=PERIOD){
            sim.remainder-=PERIOD;
            int count=sim.towns.size(),captures=sim.taken,falls=sim.deserted,last=sim.claimed,before=sim.completed;
            int oldDepartures=sim.emigrants;
            field.beforeTurn();
            economyWatch(stamp);
            field.effects();
            muster.recall();workers.recall();
            watch.court.map.refresh();
            if(sim.emigrants>oldDepartures){
                workers.depart();
                if(sim.emigrants==1||sim.emigrants%3==0)bulletin("depart");
            }
            // A deferred relocation may move a charter without changing the count.
            reserve();
            if(sim.towns.size()!=count){
                var start=sim.towns.get(sim.towns.size()-1);
                if(count==0)bulletin("first",Component.keybind("key.dragonkingdoms.atlas"));
                else if(start.builder==0)bulletin("march",start.name);
            }
            if(last<1&&sim.claimed>0)bulletin("raised");
            if(before==0&&sim.completed>0)bulletin("supplied");
            if(falls==0&&sim.deserted>0)bulletin("ruin");
            if(captures==0&&sim.taken>0)bulletin("first_conquest");
            changed();
        }
        royal.step();
        manager.tick(stamp);
        Provision.service(this,stamp);
        if(stamp%10==0)dispatchMail();
        if((stamp%100)==0)ledger.setDirty();
        if(world.players().isEmpty()){if(sim.steward.running)buildNext(stamp);return;}
        yards.step(stamp);
        MarketWorks.step(this,stamp);
        buildings.step(stamp);
        buildNext(stamp);
    }
    void checkMarches(){
        muster.remember();
        field.remember();
        if(!sim.wars.isEmpty()||!sim.army.marches.isEmpty()){
            if(!watch.wildEnabled()&&sim.standDown(world.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL?"和平":"停战")){
                muster.recall();
                for(var p:world.players())p.displayClientMessage(Accession.message(StatusNote.Code.BANNER_RECALLED),false);
                changed();
            }
        }
        workers.remember();
        audience.remember();
    }
    void hold(Town t,int why){
        if(t.hold==why)return;
        t.hold=why;t.blockedAt=why==DRAGON?-2:why==OBSTRUCTED?t.cursor:-1;
        changed();
    }
    void buildNext(long stamp){
        // At most one real work slice per tick. Even an old frozen camp is probed
        // again on a visit, without consuming a task, removing a block or forcing a chunk.
        int n=sim.towns.size();
        for(int j=0;j<n;j++){
            var t=sim.towns.get((j+round)%n);
            if(t.invalidWork()||t.stage<=t.made||t.stage<=0||!t.fallen()&&!sim.active(t.occupier)||t.fallen()&&t.firstRound>0)continue;
            var center=new BlockPos(t.x,t.y,t.z);
            if(!manager.working(t)&&!near(center,81))continue;
            if(watch.court.stopped(t)){hold(t,ALARM);continue;}
            if(sim.contest(t.id)!=null){hold(t,SIEGE);continue;}
            if(t.awaitingSite())continue;
            if(t.occupier==0&&watch.court.loyalty()<55&&stamp%(watch.court.loyalty()<30?3:2)!=0)continue;
            if(!works.safeCell(t)){hold(t,UNLOADED);continue;}
            if(hazard.getOrDefault(t.id,0L)<=stamp||t.hold!=DRAGON&&t.blockedAt==-2){
                hazard.put(t.id,stamp+20);
                if(Watch.nearDragon(world,center,34)){hold(t,DRAGON);continue;}
                if(t.hold==DRAGON)hold(t,OPEN);
            }
            if(t.hold==DRAGON)continue;
            var plan=Charter.plan(t);
            if(t.frozen&&!works.reopen(t,plan,stamp))continue;
            if(t.lastNear==0||stamp-t.lastNear>1000)t.advanceTo=Math.max(t.advanceTo,t.stage>1?t.stage:0);
            t.lastNear=stamp;
            if(t.hold!=OBSTRUCTED&&t.hold!=CREW)hold(t,OPEN);
            works.advance(t,plan);
            round=(j+round+1)%n;
            break;
        }
    }
    // When only the gate is visible, verify this patrol against its own
    // finished paving and colours without touching any other part of town.
    private boolean localPost(Town t,Charter plan,Site site,Blueprint.Post post,BlockPos a,BlockPos b){
        if(!Landmarks.post(world,a,b)||!publicGround(t,a)||!publicGround(t,b))return false;
        boolean start=false,end=false;
        for(var floor:plan.surfaces){
            if(floor.x()==post.x()&&floor.z()==post.z())start=world.getBlockState(a.below()).is(floor.state().getBlock());
            if(floor.x()==post.toX()&&floor.z()==post.toZ())end=world.getBlockState(b.below()).is(floor.state().getBlock());
            if(start&&end)break;
        }
        if(!start||!end)return false;
        for(var emblem:plan.emblems){
            if(!(emblem.state().getBlock() instanceof net.minecraft.world.level.block.WallBannerBlock))continue;
            int dx=emblem.x()-post.x(),dz=emblem.z()-post.z();
            if(dx*dx+dz*dz>12*12)continue;
            var flag=site.at(emblem.x(),emblem.y(),emblem.z());
            if(!Watch.loaded(world,flag,0)||t.held(flag.getX()-t.x,flag.getZ()-t.z)||ledger.claims.at(world,flag))continue;
            var id=ForgeRegistries.BLOCKS.getKey(world.getBlockState(flag).getBlock());
            if(id!=null&&id.getNamespace().equals("minecraft")&&id.getPath().equals(Crown.of(sim.original(t.occupier)).dye()+"_wall_banner"))return true;
        }
        return false;
    }
    private boolean publicGround(Town t,BlockPos at){
        return !t.held(at.getX()-t.x,at.getZ()-t.z)&&!ledger.claims.obstructs(world,at,at.getY()-1,at.getY()+1);
    }
    private void guardPosts(Town t,Charter plan,Site site,boolean partial){
        if(partial&&(!t.claimed||t.relocating||t.invalidWork()||t.paint!=t.occupier||!Charter.validCursor(t)))return;
        for(int ix=0;ix<plan.posts.size();ix++){
            var post=plan.posts.get(ix);
            if(post.rank()>t.made)continue;
            int slot=Army.townPost(t.id,ix);
            var sentry=post.station();
            var a=site.at(sentry.x(),sentry.floor()+1,sentry.z());
            var b=site.at(sentry.toX(),sentry.floor()+1,sentry.toZ());
            if(partial&&(watch.postBudget==0||watch.active.containsKey(slot)||!localPost(t,plan,site,sentry,a,b)))continue;
            if(muster.usable(t,ix))watch.garrison(t.occupier,sentry.role(),slot,a,b);
        }
    }
    boolean nearWork(Town t){return near(new BlockPos(t.x,t.base,t.z),92);}
    void pulse(){
        field.pulse();
        workers.clear();
        for(Town t:sim.towns){
            if(t.stage<=0){workers.road(t);continue;}
            if(!t.surveyed||t.made<1||!nearWork(t))continue;
            Charter plan=Charter.plan(t);
            if(!works.safeCell(t)){
                if(!t.fallen())guardPosts(t,plan,Charter.base(t),true);
                continue;
            }
            if(!t.invalidWork())works.recolor(t,plan);
            if(t.fallen())continue;
            Site site=Charter.base(t);
            int ix=0;
            for(var h:plan.homes){
                if(h.rank()<=t.made&&watch.settleBudget>0&&!watch.court.stopped(t)&&sim.contest(t.id)==null&&
                   watch.markets.room(Justice.FRONTIER+t.id)&&
                    watch.book.repopulate(world,t,site,h.home(),ix))watch.settleBudget--;
                ix++;
            }
            int count=watch.book.occupied(t.id);
            String state=watch.book.condition(t.id);
            if(t.households!=count||!state.equals(t.censusNote)){t.households=count;t.censusNote=state;changed();}
            if(t.made>=2&&(previous+t.id)%5==0)watch.book.reconcile(world,t,plan);
            guardPosts(t,plan,site,false);
            if(!t.invalidWork()&&!watch.court.stopped(t)){
                if(sim.contest(t.id)==null)Counters.duty(watch,t,site,plan);
                workers.collect(t,plan);
                causeway.build(t);
            }
        }
        for(var mission:sim.journeys)workers.caravan(mission);
        for(var lane:sim.convoys.lanes)workers.mail(lane);
        for(var war:sim.wars)muster.deploy(war);
        muster.levies();
        audience.pulse();
        for(ServerPlayer p:world.players()){
            if(synced.add(p.getUUID())||dirty||previous%5==0)send(p);
        }
        previous++;
        dirty=false;
    }
    void send(ServerPlayer p){Chronicle.send(p,this);}
    void remove(UUID uuid){synced.remove(uuid);royal.remove(uuid);military.remove(uuid);buildings.desk.leave(uuid);deposits.leave(uuid);}
    boolean obsolete(Human unit){
        return sim.dead(unit.house())||!unit.sortie&&unit.slot>=0&&unit.slot<1000&&
            (!field.detached(unit.slot)&&sim.ownerOf(unit.slot/20)!=unit.house()||capitals.defeated(unit.house(),unit.slot)||
             unit.slot<Army.PALACE&&unit.house()>0&&(sim.rallyPosts(unit.house())&(1<<unit.slot))==0)||
            muster.released(unit)||muster.ended(unit)||
            unit.campaign==0&&unit.route&&unit.orderExpiry<=world.getGameTime();
    }
}
