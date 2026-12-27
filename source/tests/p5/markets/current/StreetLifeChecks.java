package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.storage.ServerLevelData;
import static realm.kingdoms.ForgeCheck.ok;

/** Real POI ownership, path navigation and AI, with the two game clocks driven
 * explicitly. Durations below measure this fixture, not whole-client TPS. */
final class StreetLifeChecks {
    private final ServerLevel w;
    private final Watch watch;
    private final Site site;
    private final ServerPlayer hero;
    private final CityPlan plan;
    private final List<Human> residents=new ArrayList<>();
    private final java.lang.reflect.Field gameTick;
    private long now;
    StreetLifeChecks(Watch watch,Site site,ServerPlayer hero)throws Exception{
        this.watch=watch;this.w=watch.world;this.site=site;this.hero=hero;plan=CityPlan.of(site);
        gameTick=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");gameTick.setAccessible(true);
        now=48000;
    }
    private void hero(BlockPos at){
        hero.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
    }
    private void tick(int angle)throws Exception{
        ((ServerLevelData)w.getLevelData()).setGameTime(++now);
        w.setDayTime(angle);gameTick.setInt(w.getServer(),(int)now);
        for(var h:residents)w.tickNonPassenger(h);
    }
    private int run(int start,int duration)throws Exception{
        int before=watch.streets.paths;
        long[] ticks=new long[duration];
        for(int t=0;t<duration;t++){
            long mark=System.nanoTime();
            tick(start+t);
            ticks[t]=System.nanoTime()-mark;
        }
        if(duration>=400){
            Arrays.sort(ticks);
            System.out.println("CHECK resident slice "+start+" ticks="+duration+" p50us="+ticks[duration/2]/1000+
                " p95us="+ticks[duration*95/100]/1000+" paths="+(watch.streets.paths-before));
        }
        return watch.streets.paths-before;
    }
    private static PersistentEntitySectionManager<?> entities(ServerLevel w)throws Exception{
        var field=Arrays.stream(ServerLevel.class.getDeclaredFields()).filter(f->f.getType()==PersistentEntitySectionManager.class)
            .findFirst().orElseThrow();
        field.setAccessible(true);
        return (PersistentEntitySectionManager<?>)field.get(w);
    }
    private static void publish(ServerLevel w,PersistentEntitySectionManager<?> entities,ChunkPos cp){
        entities.updateChunkStatus(cp,Visibility.TICKING);
        long limit=System.nanoTime()+5_000_000_000L;
        w.getServer().managedBlock(()->{
            entities.tick();
            return entities.areEntitiesLoaded(cp.toLong())||System.nanoTime()>limit;
        });
    }
    static void load(ServerLevel w,BlockPos center)throws Exception{
        var entities=entities(w);
        var cp=new ChunkPos(center);
        w.getChunkSource().addRegionTicket(TicketType.START,cp,6,net.minecraft.util.Unit.INSTANCE);
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
            w.getChunk(cp.x+x,cp.z+z);
            if(Math.abs(x)<=3&&Math.abs(z)<=3)publish(w,entities,new ChunkPos(cp.x+x,cp.z+z));
        }
    }
    private void settle()throws Exception{
        load(w,site.at(0,1,0));hero(site.at(0,1,6));tick(120);
        for(int i=0;i<plan.homes.size();i++){
            var home=plan.homes.get(i);
            var bed=site.at(home.bedX(),home.floor()+1,home.bedZ());
            ok(watch.book.house(w,site,home,i),"lease "+i+" "+home+" "+w.getBlockState(bed));
            var id=watch.book.tenant(site,i);
            var h=(Human)w.getEntity(id);
            ok(h!=null&&Life.managed(h)&&h.person.site==site.key()&&h.person.current(h.ticket),"current household "+i);
            ok(!watch.book.house(w,site,home,i),"no duplicate "+i);
            residents.add(h);
        }
        ok(watch.markets.cap(site.key())==20&&watch.book.people.at(site.key()).size()==16,"local population");
        System.out.println("CHECK settled "+residents.size()+" registered residents");
    }
    private List<Human> booths(){
        return plan.shops.stream().map(p->(Human)w.getEntity(watch.book.tenant(site,plan.trader(p)))).toList();
    }
    private int serving(){
        int active=0;
        for(var point:plan.shops){
            var h=(Human)w.getEntity(watch.book.tenant(site,plan.trader(point)));
            var c=Counters.findResident(watch,point.block(site));
            var front=point.block(site).offset(point.block(site).subtract(point.feet(site)));
            double reach=front.distToCenterSqr(h.position());
            if(c!=null&&c.merchant()==h&&h.day.action==Temper.Act.WORK&&reach<9)active++;
            else if(MarketLife.hours(watch))System.out.println("CHECK stall "+point.id()+" at "+point.feet(site)+" actual "+h.position()+
                " state="+h.day.action+" pathDone="+h.getNavigation().isDone()+" retries="+h.day.retries+" door="+MarketLife.door(watch,h.blockPosition()));
        }
        return active;
    }
    // A commuter used to jump across this desk and pin the vendor beyond
    // the opposite customer's reach. Exercise the crossing even on quiet days.
    private boolean through(Human actor,BlockPos from,BlockPos to,BlockPos desk,BlockPos feet){
        var prior=actor.position();var nav=actor.getNavigation();
        boolean grounded=actor.onGround();
        ok(Watch.clear(w,from),"unsupported or blocked crossing start "+from);
        try{
            nav.stop();actor.moveTo(from.getX()+.5,from.getY(),from.getZ()+.5,0,0);
            // moveTo retains a previous jump. Ground navigation needs the state of this street.
            actor.setOnGround(true);
            var path=nav.createPath(to,0);
            ok(path!=null&&path.canReach(),"walk to "+to);
            for(int n=0;n<path.getNodeCount();n++){
                var at=path.getNodePos(n);
                if(at.equals(desk)||at.equals(desk.above())||!to.equals(feet)&&at.equals(feet))return true;
            }
            return false;
        }finally{
            actor.moveTo(prior.x,prior.y,prior.z,actor.getYRot(),actor.getXRot());
            actor.setOnGround(grounded);
        }
    }
    private void crossing(){
        var stand=plan.shops.stream().filter(s->s.id().equals("stall_stone")).findFirst().orElseThrow();
        var feet=stand.feet(site);var desk=stand.block(site);var direction=desk.subtract(feet);
        var front=desk.offset(direction.multiply(2));var behind=feet.subtract(direction.multiply(3));
        var sellers=booths();var own=sellers.get(plan.shops.indexOf(stand));
        var walker=residents.stream().filter(h->!sellers.contains(h)).findFirst().orElseThrow();
        ok(!through(walker,front,behind,desk,feet),"path cuts through a working stall");
        boolean grounded=walker.onGround();
        try{
            walker.setOnGround(false);
            ok(!through(walker,front,behind,desk,feet)&&!walker.onGround(),"crossing during a jump must detour and restore state");
        }finally{walker.setOnGround(grounded);}
        ok(!through(own,front,feet,desk,feet),"owner reaches own post from the side");
        long time=w.getDayTime();var held=walker.getMainHandItem().copy();
        try{
            w.setDayTime(MarketLife.RULES.close());
            ok(through(walker,front,behind,desk,feet),"closed booth releases the route");
            w.setDayTime(time);
            walker.localWatch(site.house(),true);
            ok(through(walker,front,behind,desk,feet),"a resident serving as a guard is exempt");
        }finally{
            w.setDayTime(time);walker.localWatch(site.house(),false);
            walker.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,held);
        }
        var alarms=watch.frontier.alarms;
        alarms.sample(site.key(),site.house(),true,desk,front,now);
        try{ok(through(walker,front,behind,desk,feet),"war alarm releases route");}
        finally{alarms.restored(site.key());}
        var scene=new Response.Scene();scene.local=scene.bell=true;scene.gate=site.key();scene.ends=now+100;scene.noise=desk;
        watch.court.response.alarms.add(scene);
        try{ok(through(walker,front,behind,desk,feet),"civil alarm releases route");}
        finally{watch.court.response.alarms.remove(scene);}
        ok(!through(walker,front,behind,desk,feet),"ordinary service resumes");
        System.out.println("CHECK commuter detour, owner admission, guard, closing time and both alarm releases");
    }
    private void dialogue()throws Exception{
        var p=plan.shops.get(0);var seller=booths().get(0);
        var desk=p.block(site);var feet=p.feet(site);
        hero(desk.offset(desk.subtract(feet).multiply(2)));
        var counter=Counters.personal(watch.court,seller);
        var market=Commerce.market(w);
        var report=market.openResident(hero,seller.blockPosition(),counter);
        ok(report.view()!=null,"stall trade "+report.status()+" counter="+counter);
        var trade=report.view();
        ok(trade.rows().stream().anyMatch(r->r.id().equals("ask_coal")),"mineral stock");
        var talk=Parley.begin(watch.court,hero,seller,trade.session());
        ok(talk!=null&&talk.from()==trade.session()&&talk.has(ParleyWire.TRADE),"shop to conversation");
        var chat=new ParleyWire.Intent(ParleyWire.Act.CHAT,talk.session(),talk.token(),seller.getId(),seller.getUUID(),0,1);
        var after=Parley.respond(hero,chat);
        ok(after!=null&&after.reply()==ParleyWire.Reply.CHAT,"chat action "+after);
        var id=seller.getUUID();
        ok(seller.person.memory.find(hero.getUUID())!=null,"personal greeting memory");
        tick(3000);
        var again=Parley.begin(watch.court,hero,seller,0);
        ok(again!=null&&again.person().equals(id)&&again.story().length()>0,"inspect same keeper");
        Parley.respond(hero,new ParleyWire.Intent(ParleyWire.Act.CLOSE,again.session(),again.token(),seller.getId(),id,0,1));
        System.out.println("CHECK stall counter, shop-to-talk and direct inspection share UUID, treasury and personal memory");
    }
    private void trip()throws Exception{
        var market=Commerce.market(w);
        var book=market.book;var net=book.network;var stock=book.stock;
        var destination=net.towns.get(site.key());
        ok(destination!=null,"visited town charter");
        var source=net.admit(stock,22,7,7,48,144,MarketGoods.Industry.MINING,12);
        var supplier=stock.shops.get(22);var buyer=stock.shops.get(site.key());
        var gold=MarketGoods.BY_ITEM.get("gold_ingot");
        supplier.goods.put("gold_ingot",80);
        var route=net.best(stock,source,List.of(destination),List.of(gold),
            Map.of(22,net.inventory(stock,source),site.key(),net.inventory(stock,destination)),i->true);
        ok(route!=null,"funded export");
        long cash=supplier.cash+buyer.cash, tax=stock.duties[3];
        int all=buyer.count(gold.item())+supplier.count(gold.item());
        var load=net.depart(stock,route,book.clock);
        ok(load!=null&&book.saveOrders(),"paid wagon");
        for(int x=30;x<=117;x++)for(int z=142;z<=146;z++){
            w.getChunk(x>>4,z>>4);
            w.setBlock(new BlockPos(x,64,z),Blocks.COBBLESTONE.defaultBlockState(),Masonry.FLAGS);
        }
        var entities=entities(w);
        for(int i=2;i<=7;i++)for(int z=8;z<=9;z++)publish(w,entities,new ChunkPos(i,z));
        hero(new BlockPos(82,65,147));
        book.clock=load.start+1;
        var gate=site.at(2,1,20);
        int slot=site.key()*20;
        ok(watch.spawn(site.house(),Human.GUARD,slot,gate,gate.north(2),false),"stationed guard");
        var stationed=watch.active.get(slot);
        int guards=watch.active.size();
        watch.caravans.pulse();
        var trader=(Human)w.getEntity(source.merchant);
        var porter=(Human)w.getEntity(source.porter);
        ok(trader!=null&&porter!=null&&trader.factor&&!porter.factor&&trader.freight==load.id&&porter.freight==load.id&&
            trader.slot<0&&porter.slot<0&&trader.carriage==0&&porter.carriage==0&&watch.active.size()==guards,
            "two distinct non-military actors on the actual road");
        ok(trader.crewKey().equals("dragonkingdoms.market.factor")&&porter.crewKey().equals("dragonkingdoms.market.porter")&&
            !Court.job(trader).equals(Court.job(porter)),"separate synchronised merchant and carrier roles");
        ok(!trader.shouldBeSaved()&&!porter.shouldBeSaved()&&Counters.personal(watch.court,trader)==null&&
            porter.getMainHandItem().is(Items.GOLD_INGOT),"in-transit lot is display-only");
        var person=trader.person;
        Life.record(trader,hero,Memories.Kind.GREETING);
        long epoch=person.epoch;
        hero(new BlockPos(400,65,400));watch.caravans.pulse();
        ok(!person.present&&watch.caravans.bodies()==0&&net.wagons.size()==1,"release projections only");
        var snapshot=new TradeBook(w);
        ok(!snapshot.failed&&snapshot.network.wagons.get(0).id==load.id&&
            snapshot.network.towns.get(22).merchant.equals(person.id),"persisted cargo identity");
        book.clock=load.due;
        ok(net.advance(stock,load,book.clock,true),"arrival");
        net.present(stock,load,book.clock);
        ok(book.saveOrders(),"published counter");
        var consignment=stock.traders.get(source.merchant);
        ok(consignment.cash==0&&consignment.count(gold.item())==load.units&&
            buyer.count(gold.item())+supplier.count(gold.item())+load.units==all,"no copy on buyer shelf");
        hero(site.at(0,1,7));watch.caravans.pulse();
        trader=(Human)w.getEntity(source.merchant);
        ok(trader!=null&&trader.person==person&&person.epoch>epoch&&person.memory.find(hero.getUUID())!=null,
            "reused person and remembered greeting");
        var at=trader.blockPosition();
        hero(at.offset(0,0,2));
        var counter=Counters.personal(watch.court,trader);
        ok(counter!=null,"at square");
        var sale=market.openResident(hero,at,counter);
        ok(sale.view()!=null&&sale.view().rows().size()==1,"only the actual load "+sale.status());
        var view=sale.view();var quote=view.rows().get(0);
        ok(quote.id().equals(gold.id(true))&&quote.reason()==TradeStatus.OK&&quote.left()==load.units/gold.lot(),
            "offered consignment "+quote);
        ok(view.origin()==destination.origin&&view.freight().size()==1&&view.freight().get(0).source()==source.origin&&
            view.freight().get(0).reason().equals("consigned"),"price region separate from supplier");
        int held=hero.getInventory().countItem(Items.GOLD_INGOT);
        var outcome=market.act(hero,new TradeView.Request(view.session(),view.token(),0,1),counter);
        ok(outcome.status()==TradeStatus.BOUGHT&&consignment.count(gold.item())==load.units-gold.lot()&&
            hero.getInventory().countItem(Items.GOLD_INGOT)==held+gold.lot(),"consignment sold once "+outcome.status());
        var pitch=net.visits.get(22);
        var written=new TradeBook(w);
        ok(!written.failed&&written.network.visits.size()==1&&written.stock.traders.get(source.merchant).count(gold.item())==
            load.units-gold.lot(),"sold stock on disk");
        market.close(hero.getUUID());
        var sim=watch.frontier.sim;long arrived=book.clock;
        ok(sim.transfer(site.key(),site.house(),4),"change host while selling");
        watch.court.map.refresh();watch.caravans.pulse();
        ok(book.clock==arrived&&pitch.returning&&trader.tripState==StatusNote.Code.CARAVAN_RETURN&&
            Counters.personal(watch.court,trader)==null,"end the consignment before the next watch");
        ok(sim.transfer(site.key(),4,site.house()),"restore trading town");
        watch.court.map.refresh();
        net.close(stock,pitch,book.clock);net.close(stock,pitch,book.clock);
        ok(consignment.cash==0&&consignment.goods.isEmpty()&&Counters.personal(watch.court,trader)==null,
            "close once");
        ok(supplier.cash+buyer.cash+stock.duties[3]-tax==cash+quote.unit()&&
            buyer.count(gold.item())+supplier.count(gold.item())+gold.lot()==all,"all coins, duty and unsold goods");
        book.clock=pitch.home-1;
        hero(new BlockPos(82,65,147));watch.caravans.pulse();
        ok(trader.tripState==StatusNote.Code.CARAVAN_RETURN,"return route");
        book.clock=pitch.home;net.returnHome(stock,pitch);watch.caravans.pulse();
        ok(!person.present&&watch.caravans.bodies()==0&&watch.active.size()==guards&&book.saveOrders(),"no ghost workers");
        System.out.println("CHECK paid caravan "+load.units+" units, two actors, unload, arrival, sold "+gold.lot()+
            ", immediate title return and persistent stock. Guard slots unchanged");
        // Second trip: no cargo or cash may be copied when a live carrier dies.
        long funded=buyer.cash;
        var casualty=net.depart(stock,route,book.clock);
        ok(casualty!=null,"second expedition");
        int reserve=supplier.count(gold.item());
        book.clock=casualty.start+1;
        watch.caravans.pulse();
        var victim=(Human)w.getEntity(source.merchant);
        var helper=(Human)w.getEntity(source.porter);
        ok(victim!=null&&helper!=null&&victim.getUUID().equals(person.id),"returning crew identities");
        long arrival=casualty.due;
        ok(helper.hurt(w.damageSources().generic(),1000),"lost porter");
        watch.court.step();
        ok(casualty.due==arrival+1&&casualty.helper==0&&net.wagons.contains(casualty),"survivor carries on");
        ok(victim.hurt(w.damageSources().generic(),1000),"lost factor");
        watch.court.step();
        net.wreck(stock,casualty);
        ok(net.wagons.isEmpty()&&net.losses==1&&net.lostUnits==casualty.units&&buyer.cash==funded&&
            supplier.count(gold.item())==reserve&&!person.living()&&watch.active.size()==guards,"one loss and one refund only");
        var loss=new TradeBook(w);
        ok(!loss.failed&&loss.network.losses==1&&loss.network.wagons.isEmpty(),"durable caravan loss");
        System.out.println("CHECK porter and merchant deaths, one loss, one repayment, no guard retirement");
        ok(watch.active.get(slot)==stationed&&stationed.isAlive(),"guard identity unchanged");
    }
    void verify()throws Exception{
        settle();
        int paths=run(500,760);
        int service=serving();
        System.out.println("CHECK morning staffed="+service+" paths="+paths);
        ok(service==4,"all four vendors must walk to their own desk");
        crossing();dialogue();
        hero(site.at(0,1,5));
        int noon=run(5150,780);
        int visiting=0;
        for(var h:residents)if(!booths().contains(h)&&site.at(0,1,0).distToCenterSqr(h.position())<=13*13)visiting++;
        System.out.println("CHECK noon visitors="+visiting+" paths="+noon);
        ok(visiting>=4,"residents at square");
        run(11100,660);
        ok(serving()==0,"close outdoor stalls at dusk");
        run(14600,1000);
        int sleeping=0;
        for(var h:residents)if(h.isSleeping())sleeping++;
        System.out.println("CHECK night sleeping="+sleeping);
        ok(sleeping>=8,"return to actual assigned beds");
        hero(site.at(180,1,0));
        run(15600,100);
        int far=run(6300,400);
        ok(far==0&&residents.stream().allMatch(h->h.day.coarse&&h.person.distant&&h.person.present),"far AI handoff");
        for(var h:residents)ok(now-h.person.last<=MarketLife.RULES.summaryTicks(),"summary clock");
        hero(site.at(0,1,5));
        run(1600,100);
        ok(residents.stream().noneMatch(h->h.day.coarse||h.person.distant),"near AI restored");
        System.out.println("CHECK far path requests="+far+" over 400 ticks, same residents restored");
        trip();
    }
}
