package realm.kingdoms;

import java.util.*;
import net.minecraft.util.Mth;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static realm.kingdoms.Warehouse.*;

/** The daily planner calls exactly one of work or eat per decision. This
 * listener only discovers locations and keeps the shared field index fresh. */
@Mod.EventBusSubscriber(modid=Kingdoms.ID)
public final class Provision {
    private Provision(){}
    static final BlockPos ORCHARD=new BlockPos(-228,71,141),INNER=new BlockPos(-111,71,101);
    private static boolean install(Frontier f,Expanse.Stores owner,int site,BlockPos pos){
        var w=f.world;
        var storage=owner.warehouse;
        if(owner instanceof Expanse.Realm r&&f.sim.ownerOf(site)!=r.stewardId())return false;
        if(!Watch.loaded(w,pos,1))return false;
        var current=storage.find(pos.asLong());
        if(current!=null)return !current.closed()&&w.getBlockState(pos).is(Mint.GRANARY.get());
        if(storage.bays.size()>=96||!w.isEmptyBlock(pos)||!Watch.clear(w,pos)||f.ledger.claims.at(w,pos)||
            !w.getEntitiesOfClass(LivingEntity.class,new AABB(pos)).isEmpty())return false;
        if(!w.setBlock(pos,Mint.GRANARY.get().defaultBlockState(),3))return false;
        var bay=storage.add(site,pos.asLong());
        if(owner instanceof Expanse.Realm&&site>=Justice.FRONTIER)bay.branch=true;
        else if(!storage.inherited&&f.sim.founding!=null&&owner instanceof Expanse.Realm&&Expanse.permanent(site)&&site%3!=0){
            var main=storage.primary();
            storage.outstation(owner,bay,main!=null&&main!=bay&&f.deposits.held(main.at));
        }
        owner.record("启用 "+pos.toShortString());
        f.changed();
        return true;
    }
    static boolean register(ServerLevel w,int house,BlockPos pos){
        var f=Watch.border(w);
        return f!=null&&house>=0&&house<8&&register(w,house,f.sim.capital(house),pos);
    }
    static boolean register(ServerLevel w,int house,int site,BlockPos pos){
        var f=Watch.border(w);
        return f!=null&&house>=0&&house<8&&install(f,f.sim.realms[house],site,pos);
    }
    static boolean retire(ServerLevel w,int house,BlockPos pos,boolean commit){
        var f=Watch.border(w);
        if(f==null||house<0||house>=8||!Watch.loaded(w,pos,1))return false;
        var owner=f.sim.realms[house];
        var storage=owner.warehouse;
        if(owner.pendingAt(pos.asLong())||f.ledger.harvest.delivering(pos.asLong()))return false;
        if(storage.mills.contains(pos.asLong())){
            if(commit){storage.mills.remove(pos.asLong());f.changed();}
            return true;
        }
        var b=storage.find(pos.asLong());
        if(b==null||b.closed()||!w.getBlockState(pos).is(Mint.GRANARY.get()))return false;
        if(!b.merchandise.isEmpty()||storage.inbox.stream().anyMatch(l->l.bay()==b.at))return false;
        for(int i:BAYS)if(storage.at(owner,b,i)>0)return false;
        if(commit){
            storage.destroy(owner,b);
            storage.bays.remove(b);
            f.changed();
        }
        return true;
    }
    static boolean mill(ServerLevel w,int house,BlockPos pos){
        var f=Watch.border(w);
        if(f==null||house<0||house>=8)return false;
        return mill(f,f.sim.realms[house],pos);
    }
    static boolean bench(ServerLevel w,BlockPos pos){
        if(!Watch.loaded(w,pos,0))return false;
        var state=w.getBlockState(pos);
        return state.is(Blocks.CRAFTING_TABLE)||state.is(Blocks.SMOKER);
    }
    private static boolean mill(Frontier f,Expanse.Stores owner,BlockPos pos){
        if(!bench(f.world,pos))return false;
        var mills=owner.warehouse.mills;
        if(mills.size()<96&&mills.add(pos.asLong()))f.changed();
        return mills.contains(pos.asLong());
    }
    /** Split inherited meals, never issue a second founding balance.
     * Normal construction registers empty branches through register(). */
    private static void initial(Frontier f,BlockPos pos,int share){
        var r=f.sim.realms[0];
        if(r.warehouse.find(pos.asLong())!=null||!install(f,r,0,pos))return;
        int n=r.warehouse.allot(r,r.warehouse.find(pos.asLong()),share);
        if(n>0)r.record("期初分仓 → "+pos.toShortString()+" 面包 "+n);
    }
    private static void crown(Frontier f){
        if(!f.watch.marked||f.sim.ownerOf(0)!=0)return;
        var w=f.world;
        var r=f.sim.realms[0];
        // The public bakery keeps the largest share. Check the authored
        // canopy and stall, never adopt the adjacent chest or counter.
        var market=new BlockPos(-21,71,22);
        if(Watch.loaded(w,market,4)&&w.getBlockState(market.above(3)).is(Blocks.ORANGE_WOOL)&&
           w.getBlockState(market.west()).is(Blocks.SPRUCE_PLANKS)&&w.getBlockState(market.below()).is(Blocks.SPRUCE_PLANKS))
            initial(f,market,34);
        if(mill(w,0,new BlockPos(-229,71,154))||mill(w,0,new BlockPos(-233,71,154)))
            initial(f,ORCHARD,14);
        mill(w,0,new BlockPos(-197,71,144));mill(w,0,new BlockPos(-197,71,148));
        var bed=new BlockPos(-114,70,97);
        if(Watch.loaded(w,bed,0)&&w.getBlockState(bed).is(Blocks.FARMLAND)){
            initial(f,INNER,12);
            var table=INNER.south(2);
            if(Watch.loaded(w,table,1)&&w.isEmptyBlock(table)&&Watch.clear(w,table)&&!f.ledger.claims.at(w,table)&&
                    !r.warehouse.mills.contains(table.asLong())&&w.getEntitiesOfClass(LivingEntity.class,new AABB(table)).isEmpty())
                w.setBlock(table,Blocks.CRAFTING_TABLE.defaultBlockState(),3);
            mill(w,0,table);
        }
        if(mill(w,0,new BlockPos(112,71,-32)))initial(f,new BlockPos(110,71,-19),4);
        if(mill(w,0,new BlockPos(-113,71,-19)))initial(f,new BlockPos(-113,71,-24),2);
        for(int y:new int[]{13,-19,-51})for(int sign:new int[]{-1,1}){
            var marker=new BlockPos(-160+16*sign,y+3,-27);
            if(Watch.loaded(w,marker,0)&&w.getBlockState(marker).is(Blocks.SHROOMLIGHT))
                initial(f,new BlockPos(-160+9*sign,y,-29),2);
        }
        for(var at:List.of(new BlockPos(-263,69,28),new BlockPos(-231,71,-33))){
            if(Watch.loaded(w,at,2)&&w.getBlockState(at.offset(-1,0,-1)).is(net.minecraft.tags.BlockTags.LOGS))
                initial(f,at,1);
        }
    }
    /** The signed blueprint, not the mere presence of a chest, authorises
     * public storage. Leave doors, work blocks, loot and player edits alone. */
    private static void city(Frontier f,Site s){
        if(s.house()<1||s.house()>7||!f.watch.landmarks.status(s).valid())return;
        var owner=f.sim.realms[f.sim.original(s.house())];
        if(f.sim.ownerOf(s.key())!=owner.stewardId())return;
        if(s.districts()){
            var plan=CityPlan.of(s);
            for(var p:plan.points){
                if(!p.kind().equals("delivery")||p.phase()!=0)continue;
                var anchor=p.feet(s);
                if(!Watch.loaded(f.world,anchor,3))continue;
                if(owner.warehouse.bays.stream().noneMatch(b->b.site==s.key()&&BlockPos.of(b.at).closerThan(anchor,4))){
                    // Every candidate was checked against streets, stops, entrances
                    // and future works. Keep an existing bay and all its receipts in place.
                    for(var spot:plan.depots(p))
                        if(install(f,owner,s.key(),s.at(spot[0],spot[1],spot[2])))break;
                }
            }
        }else if(owner.warehouse.bays.stream().noneMatch(b->b.site==s.key())){
            for(var b:Blueprint.forSite(s).beds)if(install(f,owner,s.key(),s.at(b.jobX()+2,b.floor()+1,b.jobZ())))break;
        }
        for(var b:Blueprint.forSite(s).beds)mill(f,owner,s.at(b.jobX(),b.floor()+1,b.jobZ()));
    }
    static Granary.Address border(Frontier f,Expanse.Town t){
        if(!t.surveyed||t.made<2||t.fallen()||t.invalidWork())return null;
        int site=Justice.FRONTIER+t.id;
        var base=Charter.base(t);
        var owner=t.local;
        for(var b:owner.warehouse.bays)if(b.site==site){
            var a=new Granary.Address(f,owner,b,t.occupier);
            return a.open()?a:null;
        }
        for(int z:new int[]{2,3,4,5})for(int x:new int[]{-3,3,-4,4}){
            var pos=base.at(x,1,z);
            if(t.held(pos.getX()-t.x,pos.getZ()-t.z))continue;
            if(install(f,owner,site,pos)){
                var bench=pos.offset(x<0?-1:1,0,0);
                if(!t.held(bench.getX()-t.x,bench.getZ()-t.z)&&Watch.loaded(f.world,bench,1)&&
                    Watch.clear(f.world,bench)&&f.world.isEmptyBlock(bench)&&!f.ledger.claims.at(f.world,bench)&&
                    f.world.getEntitiesOfClass(LivingEntity.class,new AABB(bench)).isEmpty()){
                    f.world.setBlock(bench,Blocks.CRAFTING_TABLE.defaultBlockState(),3);
                    mill(f,owner,bench);
                }
                return Granary.at(f,pos);
            }
        }
        return null;
    }
    // The normal saved-data pass precedes the final chunk snapshots.
    // A sealed public address and its uncollected receipts must survive
    // until relief. Ordinary granaries retain their normal break and loot rules.
    private static boolean sealed(ServerLevel w,BlockPos at){
        var f=Watch.border(w);
        if(f==null)return false;
        if(f.deposits.held(at.asLong()))return true;
        for(var r:f.sim.realms){
            var b=r.warehouse.find(at.asLong());
            if(b!=null&&b.locked())return true;
        }
        return false;
    }
    @SubscribeEvent public static void protect(net.minecraftforge.event.level.BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel w&&e.getState().is(Mint.GRANARY.get())&&sealed(w,e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public static void protect(net.minecraftforge.event.entity.living.LivingDestroyBlockEvent e){
        if(e.getEntity().level() instanceof ServerLevel w&&e.getState().is(Mint.GRANARY.get())&&sealed(w,e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public static void protect(net.minecraftforge.event.level.ExplosionEvent.Detonate e){
        if(!(e.getLevel() instanceof ServerLevel w)||e.getAffectedBlocks().isEmpty())return;
        var f=Watch.border(w);
        if(f==null)return;
        e.getAffectedBlocks().removeIf(pos->f.deposits.held(pos.asLong())&&
            Watch.loaded(w,pos,0)&&w.getBlockState(pos).is(Mint.GRANARY.get()));
        for(var r:f.sim.realms)for(var b:r.warehouse.bays)if(b.seized){
            var at=BlockPos.of(b.at);
            if(e.getAffectedBlocks().contains(at)&&Watch.loaded(w,at,0)&&w.getBlockState(at).is(Mint.GRANARY.get()))
                e.getAffectedBlocks().remove(at);
        }
    }
    @SubscribeEvent public static void afterSave(net.minecraftforge.event.level.LevelEvent.Save e){
        if(!(e.getLevel() instanceof ServerLevel w))return;
        var f=Watch.border(w);
        if(f!=null&&f.ledger.harvest.land.dirty&&f.ledger.isDirty()){
            f.ledger.save(BookIO.directory(w).resolve(Ledger.KEY+".dat").toFile());
            f.ledger.harvest.land.dirty=false;
        }
    }
    @SubscribeEvent public static void resume(ChunkEvent.Load e){handoff(e,true);}
    // A player can return while a ticket is expiring. That chunk becomes
    // visible again without another Load, before the next economic turn.
    @SubscribeEvent public static void revisit(ChunkWatchEvent.Watch e){
        var f=Watch.border(e.getLevel());
        if(f!=null){
            f.ledger.harvest.fields.arriving(e.getChunk().getPos());
            f.ledger.harvest.land.apply(f,e.getChunk());
        }
    }
    @SubscribeEvent public static void suspend(ChunkEvent.Unload e){handoff(e,false);}
    @SubscribeEvent public static void workReceipts(ChunkDataEvent.Load e){MarketWorks.load(e.getChunk(),e.getData());}
    @SubscribeEvent public static void snapshot(ChunkDataEvent.Save e){
        MarketWorks.save(e.getChunk(),e.getData());
        handoff(e,false);
    }
    private static void handoff(ChunkEvent e,boolean entering){
        if(!(e.getChunk() instanceof LevelChunk chunk)||!(chunk.getLevel() instanceof ServerLevel w)||
                !w.getServer().isSameThread())return;
        var f=Watch.border(w);
        if(f==null)return;
        var land=f.ledger.harvest.land;
        if(entering){
            f.ledger.harvest.fields.arriving(chunk.getPos());
            land.apply(f,chunk);
        }else{
            // Autosaves also capture fields. Only an unload ends a live appointment.
            if(e instanceof ChunkEvent.Unload)for(var r:f.sim.realms){
                var farm=r.outfarm;
                if(farm.receivingBay!=0&&new net.minecraft.world.level.ChunkPos(BlockPos.of(farm.receivingBay)).equals(chunk.getPos()))
                    farm.gate(false,false,0);
            }
            land.capture(f,chunk);
        }
    }
    @SubscribeEvent public static void maintain(TickEvent.LevelTickEvent e){
        if(e.phase==TickEvent.Phase.END&&e.level instanceof ServerLevel w)tick(w);
    }
    static void tick(ServerLevel w){
        var f=Watch.border(w);
        if(f==null||w.players().isEmpty())return;
        f.ledger.harvest.tick(f);
        if(w.getGameTime()%80==0){
            f.deposits.resume();
            crown(f);
            for(var site:f.watch.chart.sites)if(site.house()!=0&&f.watch.nearby(site.waypoint(),site.envelope()*2+64))city(f,site);
            for(var t:f.sim.towns)if(!t.fallen()&&t.made>=2&&Watch.loaded(w,Charter.base(t).at(0,1,0),0)){
                border(f,t);
            }
            route(f,null);
        }
    }
    static boolean route(Frontier f){return route(f,null);}
    static boolean route(Frontier f,ServerPlayer closing){
        if(f==null||f.deposits.stopped())return false;
        for(var sp:f.world.players())if(sp!=closing&&sp.containerMenu instanceof Granary.Menu)return false;
        boolean moved=Warehouse.routeKingdom(f.sim,f.deposits::held);
        if(moved)f.changed();
        return moved;
    }
    static void gates(Frontier f){
        var markets=f.watch.book.people.markets;
        for(var t:f.sim.towns){
            if(t.fallen())continue;
            int district=Justice.FRONTIER+t.id;
            t.work.bind(markets.get(district),f.sim.turn);
            t.work.unsafe=f.watch.court.stopped(t)||f.watch.court.response.sealed(district);
            // Loaded chunks alone do not work. Keep one owner while a crew
            // can start, a carrier is delivering, or a resident is still live.
            // TownWork.summary fences a same-watch return to the street.
            boolean active=f.watch.book.people.at(district).stream().anyMatch(p->p.present&&!p.distant);
            t.work.present=t.work.unsafe||active||f.workers.carrying(t)||
                t.surveyed&&t.made>=2&&f.nearWork(t)&&Watch.loaded(f.world,new BlockPos(t.x,t.base,t.z),0);
        }
        for(var r:f.sim.realms)if(r.outfarm.commissioned())receiving(f,r);
    }
    private static boolean bayOpen(Frontier f,Bay b){
        var at=BlockPos.of(b.at);
        return !b.closed()&&!f.deposits.held(b.at)&&Watch.loaded(f.world,at,1)&&
            f.world.getBlockState(at).is(Mint.GRANARY.get())&&!f.watch.court.response.unsafe(at);
    }
    // A loaded bay is not a receipt. Recheck its identity and both ends of
    // the route before handing the same manifest to an actor or the ledger.
    private static void receiving(Frontier f,Expanse.Realm r){
        var farm=r.outfarm;
        int site=f.sim.capital(r.id);
        var main=r.warehouse.primary();
        if(main==null||main.site!=site){
            // An old ledger may have listed a village bay first.
            main=null;
            for(var b:r.warehouse.bays)if(b.site==site&&!b.closed()&&!f.deposits.held(b.at)){main=b;break;}
        }
        var door=main==null?new BlockPos(farm.toX,70,farm.toZ):BlockPos.of(main.at);
        // A surveyed city centre is not a depot. Use the same safe reach
        // window as bayOpen and arrived, even at a loaded chunk boundary.
        boolean visible=main!=null&&main.site==site&&Watch.loaded(f.world,door,1);
        boolean risk=!f.sim.controlsFarm(r.id)||f.deposits.stopped()||r.warehouse.inherited||
            WarAlarm.closed(f.watch,site)||WarAlarm.closed(f.watch,farm.district)||
            f.watch.court.response.sealed(site)||f.watch.court.response.sealed(farm.district)||
            f.watch.court.response.unsafe(door)||!farm.roadOpen(f.ledger::reserved)||
            main!=null&&f.deposits.held(main.at)||
            main==null&&r.warehouse.bays.stream().anyMatch(b->b.site==site)&&
                r.warehouse.bays.stream().noneMatch(b->b.site==site&&!b.closed()&&!f.deposits.held(b.at));
        long to=0;
        if(!risk){
            if(main!=null&&main.site==site&&bayOpen(f,main))to=main.at;
            if(to==0)for(var b:r.warehouse.bays){
                if(b.site!=site||b.closed())continue;
                if(Watch.loaded(f.world,BlockPos.of(b.at),1))visible=true;
                if(bayOpen(f,b)){to=b.at;break;}
            }
        }
        farm.gate(visible||to!=0,risk,to);
    }
    private static boolean clerk(Frontier f,Human h,int capital,long now){
        var p=h.person;
        if(p==null||p.site!=capital||!p.current(h.ticket)||!h.resident()||h.guard()||h.crew()||
            h.freight!=0||!h.isAlive()||h.isRemoved()||h.level()!=f.world||h.isBaby()||h.isSleeping()||
            h.getTarget()!=null||h.day.coarse||h.day.inn!=null||h.day.visitor!=null||h.day.meeting!=null||
            h.day.safeAfter>now||p.sentUntil>now||p.dutyUntil>now||p.body.tired||p.body.sleepy||
            p.body.hungry||p.body.startled||!Life.fit(h)||f.world.isNight())return false;
        var load=f.ledger.harvest.carriers.get(h.getUUID());
        if(load!=null&&(load.amount()!=0||load.plant!=0||load.step!=Harvest.GATHER||load.target!=0))return false;
        return !f.buildings.occupied(h.getUUID())&&!f.watch.court.response.unsafe(h.blockPosition())&&
            f.watch.court.map.localResident(h)==capital&&!f.watch.markets.onDuty(h)&&!f.watch.markets.cityKeeper(h);
    }
    static void abandon(Frontier f,LivingEntity v){
        if(f==null)return;
        for(var r:f.sim.realms)if(v.getUUID().equals(r.outfarm.claimedBy))r.outfarm.releaseClaim();
    }
    private static boolean claimed(Frontier f,Expanse.Realm r,long now){
        var farm=r.outfarm;
        if(farm.claimedBy==null)return false;
        if(now>=farm.claimUntil||!farm.awaitingLive(r,f.sim.turn)||
            !(f.world.getEntity(farm.claimedBy) instanceof Human h)||!clerk(f,h,f.sim.capital(r.id),now)){
            farm.releaseClaim();return false;
        }
        return true;
    }
    static void service(Frontier f,long now){
        for(var r:f.sim.realms){
            var farm=r.outfarm;
            if(!farm.commissioned()||farm.arrival==0)continue;
            if(farm.claimedBy==null&&now%20!=0)continue;
            if(farm.claimedBy!=null&&now%10!=0&&now<farm.claimUntil)continue;
            receiving(f,r);
            claimed(f,r,now);
        }
    }
    private static boolean unload(Frontier f,Expanse.Realm r,long target,int trip,String actor){
        var farm=r.outfarm;
        receiving(f,r);
        if(!farm.awaitingLive(r,f.sim.turn)||farm.receivingBay!=target||farm.journey!=trip)return false;
        var bay=r.warehouse.find(target);
        if(bay==null||!bayOpen(f,bay)||farm.settle(r,f.sim.turn,bay,actor)==0)return false;
        f.changed();return true;
    }
    static boolean receiveOutfarm(Frontier f,Human h,long now){
        int site=h.person.site;
        if(site<3||site>=24||site%3!=0)return false;
        var r=f.sim.realms[f.sim.original(site/3)];
        var farm=r.outfarm;
        if(now<h.day.receiveAfter||now<farm.retryAfter||!farm.awaitingLive(r,f.sim.turn)||farm.claimedBy!=null&&!h.getUUID().equals(farm.claimedBy))return false;
        var pos=BlockPos.of(farm.receivingBay);
        if(!clerk(f,h,site,now)||pos.distSqr(h.blockPosition())>36*36)return false;
        if(!farm.claim(h.getUUID(),now))return false;
        h.day.set(f.watch,h,Temper.Act.WORK,now);
        if(!arrived(f.world,h,pos)){
            if(walk(f.world,h,pos))return true;
            // Back off the blocked walker longer than the shared path
            // budget so a second clerk can approach from the other side.
            farm.retryAfter=now+20;h.day.receiveAfter=now+100;
            farm.releaseClaim();return false;
        }
        boolean delivered=unload(f,r,pos.asLong(),farm.journey,Life.name(h));
        farm.releaseClaim();
        if(delivered){
            h.getNavigation().stop();h.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            h.person.memory.note(f.watch.book.people.next(),now,Memories.Kind.COLLECT,null,true);
            f.watch.book.setDirty();
        }
        return delivered;
    }
    static boolean royalBay(Granary.Address a,ServerPlayer p){
        var f=a.f();
        return a.house()==0&&a.owner()==f.sim.realms[0]&&a.bay().site==f.sim.capital(0)&&
            f.sim.controlsHome(0)&&!a.store().inherited&&a.authorised(p)&&Court.actual(p)&&!p.isSleeping()&&
            p.getUUID().equals(f.watch.court.book.ruler)&&!WarAlarm.closed(f.watch,a.bay().site)&&
            !f.watch.court.response.sealed(a.bay().site)&&bayOpen(f,a.bay())&&a.reachable(p);
    }
    static int signable(Granary.Address a,ServerPlayer p){
        if(!royalBay(a,p))return 0;
        var f=a.f();var r=f.sim.realms[0];
        receiving(f,r);
        var farm=r.outfarm;
        return farm.awaitingLive(r,f.sim.turn)&&farm.receivingBay==a.bay().at&&!claimed(f,r,f.world.getGameTime())?farm.journey:0;
    }
    static boolean signOutfarm(Granary.Address a,ServerPlayer p,int trip){
        return trip>0&&signable(a,p)==trip&&unload(a.f(),a.f().sim.realms[0],a.bay().at,trip,p.getScoreboardName());
    }

    private static boolean inRange(double distance,BlockPos origin,BlockPos pos){
        return distance<=144*144&&Math.abs(pos.getY()-origin.getY())<=24;
    }
    static BlockPos depot(ServerLevel w,int house,Works.Draft draft){
        // The preview has no assigned carrier yet. Its caller and a
        // working adult share the same standing eye height.
        return depot(w,house,draft,null,null);
    }
    static BlockPos depot(ServerLevel w,int house,Works.Draft draft,String ticket,LivingEntity carrier){
        var f=Watch.border(w);
        if(f==null||house<0||house>=8)return null;
        var owner=f.sim.realms[house];
        boolean preview=ticket==null;
        if(preview)carrier=f.watch.court.player(f.watch.court.book.ruler);
        if(carrier==null||!preview&&(owner.blocked(ticket)||owner.heldSource(ticket,f.deposits::held)))return null;
        var need=preview?new int[]{0,draft.wood(),draft.stone()}:owner.reservedBatch(ticket);
        if(need==null)return null;
        var from=draft.anchor();
        Bay nearest=null,fallback=null;
        double best=Double.POSITIVE_INFINITY,second=Double.POSITIVE_INFINITY;
        for(var bay:owner.warehouse.bays){
            var pos=BlockPos.of(bay.at);
            double distance=pos.distSqr(from);
            if(distance>=best||bay.closed()||f.deposits.held(bay.at))continue;
            // Existing saves may already have an authorized remote pickup.
            // Keep it eligible, but never create a new out-of-range binding.
            if(!inRange(distance,from,pos)&&!owner.boundTo(ticket,bay.at))continue;
            var place=f.watch.court.map.sites.get(bay.site);
            if(place==null||place.house()!=owner.stewardId()||!Watch.loaded(w,pos,2)||
                !w.getBlockState(pos).is(Mint.GRANARY.get())||f.watch.court.response.unsafe(pos))continue;
            boolean stocked=owner.stocked(bay,need,ticket);
            if(!stocked&&(nearest!=null||house!=0||distance>=second))continue;
            if(gate(w,carrier,pos)==null)continue;
            if(stocked){nearest=bay;best=distance;}
            else{fallback=bay;second=distance;}
        }
        if(preview){
            if(nearest!=null)return BlockPos.of(nearest.at);
            return fallback!=null&&owner.warehouse.canGather(owner,fallback,need,f.deposits::held)?
                BlockPos.of(fallback.at):null;
        }
        if(nearest!=null){
            if(!owner.bind(ticket,nearest))return null;
        }else{
            if(fallback==null||!owner.warehouse.gather(owner,fallback,ticket,f.deposits::held))return null;
            nearest=fallback;
        }
        f.ledger.setDirty();
        return BlockPos.of(nearest.at);
    }
    static Granary.Address closest(Frontier f,Expanse.Stores owner,BlockPos origin,int item,boolean needsRoom,long avoid){
        return closest(f,owner,origin,item,needsRoom,pos->pos==avoid);
    }
    static Granary.Address closest(Frontier f,Expanse.Stores owner,BlockPos origin,int item,boolean needsRoom,java.util.function.LongPredicate avoid){
        Granary.Address best=null;
        double cost=Double.MAX_VALUE;
        for(var b:owner.warehouse.bays){
            if(b.closed()||f.deposits.held(b.at))continue;
            var pos=BlockPos.of(b.at);
            // Branch stores in the signed mine and timber stands are for
            // that work area. A blocked farmhouse is no reason to send a
            // sack of grain through a forest or down a mine shaft.
            if(item!=0&&f.watch.marked&&b.site==0){
                boolean mine=pos.getY()<32&&(pos.getX()==-169||pos.getX()==-151)&&pos.getZ()==-29;
                boolean timber=pos.equals(new BlockPos(-263,69,28))||pos.equals(new BlockPos(-231,71,-33));
                if(mine||timber){
                    if(!needsRoom&&item==BREAD){
                        if(Math.abs(pos.getY()-origin.getY())>4||pos.distSqr(origin)>20*20)continue;
                    }else if(mine?item!=ROCK:item!=WOOD)continue;
                }
                if(needsRoom&&(pos.equals(new BlockPos(110,71,-19))||pos.equals(new BlockPos(-113,71,-24))||
                        pos.equals(new BlockPos(-21,71,22)))&&item!=BREAD)continue;
            }
            double distance=pos.distSqr(origin);
            if(distance>=cost||!inRange(distance,origin,pos)||!Watch.loaded(f.world,pos,1))continue;
            if(item!=0&&(needsRoom?owner.warehouse.room(owner,b,item):owner.warehouse.available(owner,b,item))<=0)continue;
            if(!f.world.getBlockState(pos).is(Mint.GRANARY.get())||f.watch.court.response.unsafe(pos))continue;
            var place=f.watch.court.map.sites.get(b.site);
            if(place==null||owner instanceof Expanse.Realm r&&place.house()!=r.stewardId()||avoid.test(b.at))continue;
            best=new Granary.Address(f,owner,b,place.house());cost=distance;
        }
        return best;
    }
    static Expanse.Stores owner(Frontier f,int site){
        var place=f.watch.court.map.sites.get(site);
        if(place==null||place.house()>=8)return null;
        if(site<Justice.FRONTIER){
            int origin=f.sim.original(site/3);
            var r=f.sim.realms[origin];
            int ruler=r.stewardId();
            return ruler==place.house()&&f.sim.ownerOf(site)==ruler?r:null;
        }
        var town=f.sim.town(site-Justice.FRONTIER);
        return town==null||town.fallen()?null:town.local;
    }
    /** The local relief courier serves posts, the court and idle local
     * workers in place. No path to a depot, forced chunk load or implicit
     * ration for a distant patrol, caravan or army expedition. */
    static boolean dutyRation(Watch w,Human h){
        var f=w.frontier;
        if(f==null||(!h.guard()&&!h.crew())||h.sortie||h.journey!=0||h.carriage!=0||h.freight!=0||
            h.campaign!=0||h.convoy!=0||h.order.job!=GuardOrder.Job.POST||
            !h.getInventory().canAddItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD)))return false;
        if(h.guard()&&(f.field.away(h)||f.field.detached(h.slot)||h.slot<0&&!h.resident()))return false;
        var home=w.court.map.home(h);
        if(home==null||home.house()!=h.house()||w.court.response.sealed(home.key())||
            w.court.response.unsafe(h.blockPosition()))return false;
        if(home.key()==0&&!w.marked&&h.house()>0&&h.house()<8&&f.sim.controlsHome(h.house())&&
            f.sim.capital(h.house())==0&&home.distance(h.getBlockX(),h.getBlockZ())<=28){
            var r=f.sim.realms[h.house()];
            if(r.grain<=PublicDock.FLOOR||!r.issue(1,0,0,Life.name(h)+" 驻地领餐"))return false;
            f.changed();return true;
        }
        if(!w.court.map.inSettlement(home.key(),h))return false;
        var owner=owner(f,home.key());
        if(owner==null)return false;
        if(home.key()>=Justice.FRONTIER){
            var town=f.sim.town(home.key()-Justice.FRONTIER);
            if(town==null||w.court.stopped(town)||f.sim.contest(town.id)!=null)return false;
        }
        boolean served=owner.warehouse.dutyRation(owner,home.key(),bay->{
            var pos=BlockPos.of(bay.at);
            // Unloaded certified bays use the same persistent stock as
            // PublicDock. For a loaded bay also verify the physical block.
            return !w.court.response.unsafe(pos)&&(!Watch.loaded(w.world,pos,0)||
                w.world.getBlockState(pos).is(Mint.GRANARY.get()));
        },Life.name(h)+" 驻地领餐");
        if(served)f.changed();
        return served;
    }
    private static Granary.Address meal(ServerLevel w,Human v){
        var f=Watch.border(w);
        if(f==null||!v.isAlive()||v.isRemoved()||w!=v.level())return null;
        var s=owner(f,f.watch.court.map.residence(v));
        if(s==null||s.grain<1)return null;
        var data=v.getPersistentData();
        long avoid=data.getLong("MealRouteRetry")>w.getGameTime()?data.getLong("MealRoute"):0;
        return closest(f,s,v.blockPosition(),BREAD,false,avoid);
    }
    static boolean hasMeal(ServerLevel w,Human v){return meal(w,v)!=null;}
    static boolean takeMeal(ServerLevel w,Human v){
        var a=meal(w,v);
        if(a==null)return false;
        if(!arrived(w,v,a.pos())){
            if(!walk(w,v,a.pos())&&v.onGround()){
                v.getPersistentData().putLong("MealRoute",a.bay().at);
                v.getPersistentData().putLong("MealRouteRetry",w.getGameTime()+180);
            }
            return false;
        }
        if(a.store().take(a.owner(),a.bay(),BREAD,1,v.getName().getString()+" 领餐",false)!=1)return false;
        a.f().changed();
        return true;
    }
    private static Granary.Address familyStore(ServerLevel w,Human v,int portions){
        var a=meal(w,v);
        // Birth grants may use a local surplus only. Keep a serving reserve
        // for the present residents and never draw from a remote district.
        return a!=null&&portions>0&&a.store().available(a.owner(),a.bay(),BREAD)-portions>=4&&a.owner().grain-portions>=24&&
            a.pos().distToCenterSqr(v.position())<=36*36?a:null;
    }
    static boolean canFeedFamily(ServerLevel w,Human v,int portions){
        return familyStore(w,v,portions)!=null;
    }
    static boolean household(ServerLevel w,Human v,int portions){
        var a=familyStore(w,v,portions);
        if(a==null||a.store().take(a.owner(),a.bay(),BREAD,portions,v.getName().getString()+" 育儿",false)!=portions)return false;
        a.f().changed();
        return true;
    }
    static boolean arrived(ServerLevel w,Mob v,BlockPos target){
        return target.distToCenterSqr(v.position())<=6.25&&Watch.loaded(w,target,1)&&
            !v.blockPosition().equals(target.above())&&Granary.visible(w,v,target);
    }
    /** Vanilla navigation builds a square region around the actor, including
     * an eight-block margin. Refuse to ask it for unexplored chunks. */
    static boolean walk(ServerLevel w,Mob v,BlockPos target){
        var nav=v.getNavigation();
        if(!nav.isDone()&&nav.getPath()!=null&&nav.getPath().getTarget().distSqr(target)<=7)return true;
        if(center(w,v,target))return true;
        var path=approach(w,v,target,null);
        return path!=null&&path.getNodeCount()>1&&nav.moveTo(path,.85);
    }
    // Match the grounded WalkNodeEvaluator start. On paths and farmland
    // blockPosition() is the supporting block, one cell below that start.
    static BlockPos standingCell(Mob v){
        return BlockPos.containing(v.getX(),v.getY()+.5,v.getZ());
    }
    private static Vec3 standingPoint(ServerLevel w,BlockPos feet){
        var floor=w.getBlockState(feet.below());
        if(floor.is(Mint.GRANARY.get()))return null;
        boolean low=floor.is(Blocks.FARMLAND)||floor.is(Blocks.DIRT_PATH);
        if(!(low?Watch.clearSpace(w,feet):Watch.clear(w,feet)))return null;
        return Vec3.atBottomCenterOf(feet).add(0,low?-.0625:0,0);
    }
    private static Vec3 stand(ServerLevel w,LivingEntity v,BlockPos target,BlockPos feet){
        var at=standingPoint(w,feet);
        if(at==null)return null;
        // The farthest level approach is two cells away, with the target
        // centre half a block plus one sixteenth above a path or field.
        if(target.distToCenterSqr(at)>4+.5625*.5625||
            !Granary.visible(w,v,at.add(0,v.getEyeHeight(Pose.STANDING),0),target))return null;
        return at;
    }
    // Depot selection and navigation must agree about all visible stands.
    // Under a low ceiling the first row can be blind but the second usable.
    private static final List<BlockPos> APPROACHES=approaches();
    private static List<BlockPos> approaches(){
        var offsets=new ArrayList<BlockPos>();
        for(int dy:new int[]{0,-1,1})for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            if(dx==0&&dz==0||dx*dx+dz*dz>4)continue;
            offsets.add(new BlockPos(dx,dy,dz));
        }
        offsets.sort(Comparator.comparingDouble(p->p.distSqr(BlockPos.ZERO)));
        return List.copyOf(offsets);
    }
    static BlockPos gate(ServerLevel w,LivingEntity carrier,BlockPos depot){
        if(!Watch.loaded(w,depot,2))return null;
        for(var offset:APPROACHES){
            var feet=depot.offset(offset);
            if(stand(w,carrier,depot,feet)!=null)return feet;
        }
        return null;
    }
    // A path ends at a cell, but the actual delivery uses eye sight and
    // physical distance. Walk the remaining fraction within that cell.
    static boolean center(ServerLevel w,Mob v,BlockPos target){
        var feet=standingCell(v);
        if(target.distSqr(feet)>5||Math.abs(feet.getY()-target.getY())>1||!Watch.loaded(w,target,3))return false;
        var at=stand(w,v,target,feet);
        return at!=null&&moveWithin(w,v,at,.85);
    }
    static boolean moveWithin(ServerLevel w,Mob v,Vec3 at,double speed){
        if(at.distanceToSqr(v.position())<1.0E-6)return false;
        // A full block may still support the trailing edge over a path.
        // Keep that edge at its current height until it clears the lip.
        var delta=at.subtract(v.position());
        var body=v.getBoundingBox();
        var sweep=body.expandTowards(delta.x,Math.max(0,delta.y),delta.z);
        if(!room(w,v,sweep)||delta.y<0&&!room(w,v,body.move(delta)))return false;
        // MoveControl turns at most 90 degrees before moving. Turn toward
        // the checked segment first so the first impulse cannot go sideways.
        float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        if(Math.abs(Mth.wrapDegrees(yaw-v.getYRot()))>90)
            v.setYRot(Mth.approachDegrees(v.getYRot(),yaw,90));
        v.getMoveControl().setWantedPosition(at.x,at.y,at.z,speed);
        return true;
    }
    private static boolean room(ServerLevel w,Mob v,AABB box){
        return w.noCollision(v,box)&&w.isUnobstructed(v,net.minecraft.world.phys.shapes.Shapes.create(box));
    }
    // Builders inspect the same visible stands before accepting a partial path.
    static Path approach(ServerLevel w,Mob v,BlockPos target,Streets budget){
        var nav=v.getNavigation();
        int margin=(int)v.getAttributeValue(Attributes.FOLLOW_RANGE)+8;
        if(!Watch.loaded(w,target,2))return null;
        boolean full=Watch.loaded(w,v.blockPosition(),margin);
        // Actors near a simulation border often still have a complete local
        // corridor. Bound the pathfinding search itself to loaded chunks.
        int range=Math.min(24,margin-8);
        if(!full){
            while(range>=8&&!Watch.loaded(w,v.blockPosition(),range+8))range-=8;
            if(range<8)return null;
        }
        // A solid target makes GroundPathNavigation search upward to the
        // first air block (often the roof, or the surface above a mine).
        // Search *standing positions* with a line of sight to the work.
        var stands=new LinkedHashSet<BlockPos>();
        var current=standingCell(v);
        // Other jobs (e.g. crops) can occupy the target cell itself.
        if(!target.equals(current)&&!w.getBlockState(target).is(Mint.GRANARY.get())&&stand(w,v,target,target)!=null)
            stands.add(target);
        for(var offset:APPROACHES){
            var feet=target.offset(offset);
            if(!feet.equals(current)&&stand(w,v,target,feet)!=null)stands.add(feet);
        }
        if(stands.isEmpty()||budget!=null&&!budget.permit(w.getGameTime()))return null;
        if(full)return nav.createPath(stands,0);
        if(nav instanceof Human.StreetNavigation local)return local.approach(stands,range);
        var nearest=stands.stream().min(Comparator.comparingDouble(p->p.distToCenterSqr(v.position()))).orElseThrow();
        return nav.createPath(nearest,0,range);
    }
    static boolean work(ServerLevel w,Human v){
        var f=Watch.border(w);
        if(f==null||v.level()!=w)return false;
        int key=f.watch.court.map.residence(v);
        return key>=0&&f.ledger.harvest.work(f,v,key);
    }
    static String status(Mob v){return v.getPersistentData().getString("DragonholdTask");}
    static boolean open(ServerLevel w,ServerPlayer p,BlockPos pos){return Granary.open(w,p,pos);}
}
