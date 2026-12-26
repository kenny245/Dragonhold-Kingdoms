package realm.kingdoms;

import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import static realm.kingdoms.ForgeCheck.ok;

/** Real rotated market, paths, live counter/visit sessions and a hit posted through Forge. */
final class AlarmChecks {
    private final Watch watch;
    private final ServerLevel world;
    private final Site site=new Site(3,1,168,64,-168,1,2,true);
    private final int key=site.key();
    private final BlockPos flag=site.at(3,1,3),gate=site.waypoint();
    private final CityPlan plan=CityPlan.of(site);
    private final ArrayList<LivingEntity> spawned=new ArrayList<>();
    private final ServerLevelData clock;
    private final java.lang.reflect.Field serverTick;
    private long now;
    private AlarmChecks(Watch watch)throws Exception{
        this.watch=watch;world=watch.world;clock=(ServerLevelData)world.getLevelData();
        serverTick=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");
        serverTick.setAccessible(true);
    }
    static void run(ServerLevel world)throws Exception{
        var constructor=Watch.class.getDeclaredConstructor(ServerLevel.class);constructor.setAccessible(true);
        var live=Watch.class.getDeclaredField("live");live.setAccessible(true);
        var original=live.get(null);
        var watch=constructor.newInstance(world);
        var old=watch.chart.sites;var index=Site.Atlas.class.getDeclaredMethod("index");index.setAccessible(true);
        var test=new AlarmChecks(watch);
        long stamp=world.getGameTime(),day=world.getDayTime();int tick=test.serverTick.getInt(world.getServer());
        try{
            watch.chart.sites=List.of(test.site);index.invoke(watch.chart);
            var ledger=new Ledger();ledger.sim.continent=true;
            watch.frontier=new Frontier(watch,world,ledger);
            live.set(null,watch);
            watch.court.map.sites.clear();watch.court.map.registerSites();
            test.run();
        }finally{
            for(var person:test.spawned)if(person instanceof ServerPlayer p)world.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
            else person.discard();
            test.clock.setGameTime(stamp);world.setDayTime(day);test.serverTick.setInt(world.getServer(),tick);
            watch.chart.sites=old;index.invoke(watch.chart);live.set(null,original);
        }
    }

    private void prepare()throws Exception{
        var field=Arrays.stream(ServerLevel.class.getDeclaredFields()).filter(r->r.getType()==PersistentEntitySectionManager.class).findFirst().orElseThrow();
        field.setAccessible(true);
        var entities=(PersistentEntitySectionManager<?>)field.get(world);
        var cp=new ChunkPos(flag);
        world.getChunkSource().addRegionTicket(TicketType.START,cp,6,net.minecraft.util.Unit.INSTANCE);
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
            var dest=new ChunkPos(cp.x+x,cp.z+z);world.getChunk(dest.x,dest.z);
            if(Math.abs(x)>3||Math.abs(z)>3)continue;
            entities.updateChunkStatus(dest,Visibility.TICKING);
            long limit=System.nanoTime()+5_000_000_000L;
            world.getServer().managedBlock(()->{
                entities.tick();
                return entities.areEntitiesLoaded(dest.toLong())||System.nanoTime()>=limit;
            });
        }
        var apply=TownFeature.class.getDeclaredMethod("write",WorldGenLevel.class,Site.class,int.class,int.class,
            Blueprint.Column.class,BlockState[].class);
        apply.setAccessible(true);var feature=new TownFeature();
        for(int x=-38;x<=38;x++)for(int z=-38;z<=38;z++){
            var column=plan.column(x,z);if(column==null||column.margin!=0)continue;
            var at=site.at(x,0,z);
            world.setBlock(at.below(),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            ok((boolean)apply.invoke(feature,world,site,at.getX(),at.getZ(),column,plan.palette),"market terrain");
        }
        ok(watch.landmarks.inspect(site).valid(),"real town");
        watch.court.map.discover(site);
        var city=Provision.class.getDeclaredMethod("city",Frontier.class,Site.class);
        city.setAccessible(true);city.invoke(null,watch.frontier,site);
        world.setBlock(flag.below(),Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
        world.setBlock(flag,Blocks.BELL.defaultBlockState(),Masonry.FLAGS);
    }
    private void time(long next)throws Exception{
        now=next;clock.setGameTime(now);world.setDayTime(6000);serverTick.setInt(world.getServer(),(int)now);
    }
    private FakePlayer player(int n,BlockPos feet){
        var p=new FakePlayer(world,new GameProfile(new UUID(150,80+n),"TownVisitor"+n));
        p.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        world.addNewPlayer(p);spawned.add(p);return p;
    }
    private Human resident(int slot,BlockPos pos,boolean child){
        var h=Human.create(world);h.setUUID(new UUID(150,96+slot));
        var record=watch.book.people.register(h.getUUID(),"resident/"+h.getUUID(),key,now);
        if(child){h.setAge(-12000);record.adult=now+12000;}
        h.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        ok(world.addFreshEntity(h)&&Life.managed(h),"live household "+slot);spawned.add(h);return h;
    }
    private Human guard(int seat,BlockPos pos){
        var h=Human.create(world);h.setUUID(new UUID(150,101+seat));
        h.muster(3,Human.GUARD,key*20+seat,pos,pos,false);
        ok(world.addFreshEntity(h)&&Life.managed(h),"standing guard");
        watch.active.put(h.slot,h);
        spawned.add(h);return h;
    }
    private void run()throws Exception{
        time(48000);prepare();
        var f=watch.frontier;var alarm=f.alarms;
        var bell=(BellBlockEntity)world.getBlockEntity(flag);
        var stand=plan.shops.get(0);var feet=stand.feet(site);var desk=stand.block(site);
        int lot=plan.trader(stand);
        ok(watch.book.house(world,site,plan.homes.get(lot),lot),"vendor lease");
        var vendor=(Human)world.getEntity(watch.book.tenant(site,lot));spawned.add(vendor);
        ok(vendor!=null&&Life.managed(vendor),"vendor materialised");
        vendor.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        var front=desk.offset(desk.subtract(feet).multiply(2));
        var hero=player(1,front);var neighbour=player(2,front);
        var book=Commerce.market(world);var counter=Counters.personal(watch.court,vendor);
        ok(counter!=null&&watch.markets.selling(vendor),"outdoor market open");
        var quote=book.openResident(hero,feet,counter);
        ok(quote.view()!=null,"actual quote "+quote.status());
        var visit=Parley.begin(watch.court,neighbour,vendor,0);
        ok(visit!=null&&visit.has(ParleyWire.TRADE),"counter and conversation open");
        long sequence=book.book.sequence,cash=new Tray(hero).total();
        var child=resident(0,site.at(3,1,0),true);
        child.person.home=Streets.address(vendor,true).asLong();
        var worker=resident(1,site.at(-3,1,0),false);
        var carrier=new Harvest.Load();carrier.site=key;carrier.house=3;carrier.ticket=f.ledger.harvest.next++;
        carrier.step=Harvest.UNLOAD;carrier.goods[Warehouse.WHEAT]=4;
        carrier.aim(desk);f.ledger.harvest.carriers.put(worker.getUUID(),carrier);
        worker.getInventory().addItem(new ItemStack(Items.EMERALD,3));
        var one=guard(0,site.at(0,1,-9));var two=guard(1,site.at(0,1,-7));
        var depot=BlockPos.of(f.sim.realms[3].warehouse.bays.stream().filter(b->b.site==key).findFirst().orElseThrow().at);
        ok(flag.distToCenterSqr(one.position())>100&&gate.distToCenterSqr(two.position())>400,"posts away from rally");
        int loaded=world.getChunkSource().getLoadedChunksCount();
        var zombie=EntityType.ZOMBIE.create(world);
        zombie.moveTo(flag.getX()+2.5,flag.getY(),flag.getZ()+.5,0,0);
        var damage=new LivingDamageEvent(zombie,world.damageSources().playerAttack(hero),2);
        MinecraftForge.EVENT_BUS.post(damage);
        damage.setCanceled(true);
        alarm.sample(key,3,false,flag,gate,now);
        ok(!alarm.active(key)&&!bell.shaking,"cancelled damage ignored");
        MinecraftForge.EVENT_BUS.post(new LivingDamageEvent(zombie,world.damageSources().playerAttack(hero),2));
        alarm.sample(key,3,false,flag,gate,now);
        ok(alarm.active(key)&&!alarm.active(key+1)&&bell.shaking,"physical bell and combat alarm");
        bell.shaking=false;
        alarm.sample(key,3,true,flag,gate,now);
        ok(!bell.shaking,"no bell spam");
        ok(book.session(hero)==null&&Parley.current(neighbour)==null&&vendor.day.visitor==null,"live UI sessions revoked");
        ok(!watch.markets.selling(vendor)&&!watch.markets.onDuty(vendor)&&
            !MarketLife.trading(watch,stand,feet,vendor)&&Counters.personal(watch.court,vendor)==null,"no occupation fallback during alarm");
        ok(book.openResident(hero,feet,counter).status()==TradeStatus.ALARM,"stale counter closed");
        var prior=quote.view();
        ok(book.act(hero,new TradeView.Request(prior.session(),prior.token(),0,1),counter).view()==null&&
            new Tray(hero).total()==cash&&book.book.sequence==sequence,"stale quote cannot settle");
        time(now+1);
        var locked=Parley.begin(watch.court,hero,vendor,0);
        ok(locked!=null&&locked.reply()==ParleyWire.Reply.UNSAFE&&locked.flags()==0,"K refused during alarm");
        for(var h:List.of(vendor,child,worker))h.day.step(watch,h,now);
        ok(vendor.day.refuge!=null&&child.day.refuge!=null&&worker.day.refuge!=null,"household and public depot shelters");
        ok(vendor.day.action==Temper.Act.COVER&&child.day.action==Temper.Act.COVER&&
            !MarketLife.door(watch,child.day.refuge),"child sheltered away from door");
        ok(one.order.move(one)&&two.order.move(two)&&one.day.refuge!=null&&two.day.refuge!=null&&
            flag.distSqr(one.day.refuge)<=20&&gate.distSqr(two.day.refuge)<=20,"defend gate and flag");
        ok(WarAlarm.holds(one,gate,3)&&WarAlarm.defending(one),"real defence leash");
        one.sortie=true;ok(!WarAlarm.defending(one),"patrol isolated");one.sortie=false;
        var bed=Streets.address(vendor,true);var origin=vendor.position();
        for(int i=0;i<320;i++){
            time(now+1);
            if(i%10==0)alarm.sample(key,3,true,flag,gate,now);
            world.tickNonPassenger(vendor);world.tickNonPassenger(child);world.tickNonPassenger(worker);
            world.tickNonPassenger(one);world.tickNonPassenger(two);
        }
        ok(vendor.position().distanceToSqr(origin)>4&&vendor.position().distanceToSqr(origin)>bed.distToCenterSqr(vendor.position()),
            "vendor really evacuated toward home "+vendor.position()+" bed="+bed+" refuge="+vendor.day.refuge);
        ok(flag.distToCenterSqr(one.position())<=49&&gate.distToCenterSqr(two.position())<=49,
            "physical flag and gate response "+one.position()+" "+two.position());
        ok(bed.distToCenterSqr(child.position())<=16&&!MarketLife.door(watch,child.blockPosition()),"child reached home");
        ok(depot.distToCenterSqr(worker.position())<=16&&!MarketLife.door(watch,worker.blockPosition()),"worker at public depot");
        ok(worker.getInventory().countItem(Items.EMERALD)==3&&carrier.amount()==4&&carrier.target==desk.asLong()&&
            carrier.step==Harvest.UNLOAD&&f.ledger.harvest.carriers.get(worker.getUUID())==carrier,"carrier and personal goods retained");
        ok(!Life.assign(worker,flag,60),"sheltering worker cannot double as builder");
        ok(world.getChunkSource().getLoadedChunksCount()<=loaded,"no chunks from bells, orders or evacuation");
        // Forge loads the destination synchronously when moving a real player to a new
        // chunk. Change the actual 3D distance without introducing that unrelated ticket.
        for(var observer:List.of(hero,neighbour))
            observer.moveTo(observer.getX(),observer.getY()+160,observer.getZ(),0,0);
        ok(world.getChunkSource().getLoadedChunksCount()<=loaded,"no chunks from the test's LOD transition");
        vendor.day.checkRange=now;
        ok(vendor.day.light(watch,vendor,now)&&vendor.day.coarse,"distant shelter keeps LOD");
        int paths=watch.streets.paths;
        for(int i=0;i<40;i++){time(now+1);world.tickNonPassenger(vendor);}
        ok(vendor.day.coarse&&watch.streets.paths==paths,"distant alarm cannot restart pathfinding");
        alarm.sample(key,3,false,flag,gate,now);
        ok(alarm.active(key),"brief gap retained");
        time(now+120);alarm.expire(now);
        ok(!alarm.active(key)&&!WarAlarm.defending(two),"expired even if district unloads");
        hero.moveTo(front.getX()+.5,front.getY(),front.getZ()+.5,0,0);
        vendor.day.checkRange=now;
        for(int i=0;i<700&&(!watch.markets.selling(vendor)||!hero.hasLineOfSight(vendor));i++){
            time(now+1);world.tickNonPassenger(vendor);
        }
        ok(vendor.day.warning==null&&watch.markets.selling(vendor)&&Counters.personal(watch.court,vendor)!=null,
            "return to the same stall "+vendor.position()+" target="+feet);
        var reopened=book.openResident(hero,vendor.blockPosition(),Counters.personal(watch.court,vendor));
        ok(reopened.view()!=null&&reopened.view().session()!=prior.session(),"fresh quote after all clear "+reopened.status());
        book.close(hero.getUUID());
        ok(world.getChunkSource().getLoadedChunksCount()<=loaded,"no additional chunks");
        alarm.sample(key,3,true,flag,gate,now);alarm.restored(key);
        ok(!alarm.active(key),"ownership handoff ends prior warning");
        System.out.println("CHECK war alarm: live bell, revoked quote and conversation, covers, cargo, defence, LOD and reopening");
    }
}
