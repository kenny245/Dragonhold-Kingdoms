package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import static realm.kingdoms.ForgeCheck.*;

/** Tick real workers for a complete trading day at an inhabited border town.
 * Only the two clocks and normal periodic callbacks are driven by the test. */
final class ShiftChecks {
    private static java.lang.reflect.Field clock;
    static void tick(ServerLevel w,int time)throws Exception{
        if(clock==null){clock=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");clock.setAccessible(true);}
        long stamp=w.getGameTime()+1;
        ((ServerLevelData)w.getLevelData()).setGameTime(stamp);
        w.setDayTime(time);clock.setInt(w.getServer(),(int)stamp);
    }
    static void run(ServerLevel w)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var f=watch.frontier;var court=watch.court;
        var t=new Expanse.Town(7,true);
        t.id=f.sim.towns.size()+1;t.x=t.ax=352;t.z=t.az=352;t.y=63;t.base=64;t.stage=6;t.surveyed=t.claimed=true;
        t.azimuth=3;t.residents=10;t.order=95;t.name="Trading post";t.paint=t.occupier;t.seal=42;
        int key=Justice.FRONTIER+t.id;
        f.sim.towns.add(t);court.map.sites.put(key,new Justice.Place(key,7,t.x,t.z,t.name));
        court.map.radii.put(key,40);court.map.established.add(key);
        var base=Charter.base(t);var plan=Charter.plan(t);
        StreetLifeChecks.load(w,base.at(0,1,0));
        var viewer=JournalChecks.hero(w,5,new BlockPos(355,65,357));
        viewer.moveTo(355,65,359,0,0);tick(w,3200);
        for(int x=-28;x<=28;x++)for(int z=-28;z<=28;z++)
            w.setBlock(base.at(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
        var actors=new ArrayList<Human>();
        for(int rank=1;rank<=6;rank++){
            for(var task:plan.phases.get(rank)){
                var at=base.at(task.x(),task.y(),task.z());
                ok(f.works.place(t,task,at)>=0,"blocked "+rank+" "+task+" "+t.reason);
            }
            t.made=rank;tick(w,3200);
            for(int slot=0;slot<plan.homes.size();slot++){
                var entry=plan.homes.get(slot);if(entry.rank()!=rank)continue;
                ok(watch.book.repopulate(w,t,base,entry.home(),slot),"occupant "+slot+" rank="+rank);
                var member=(Human)w.getEntity(watch.book.household(t.id,slot));
                ok(member!=null&&Life.managed(member),"entity "+slot);
                actors.add(member);
                var desk=Counters.findResident(watch,Counters.job(base,entry.home()));
                if(rank==2||rank==3)ok(desk!=null&&desk.merchant()==member,"household active before outdoor stall");
            }
        }
        t.households=watch.book.occupied(t.id);
        var a=Provision.border(f,t);
        ok(actors.size()==6&&a!=null&&a.open(),"public depot and six households");
        a.store().put(t.local,a.bay(),Warehouse.WHEAT,36,"harvest");
        var harvest=f.ledger.harvest;
        var market=Commerce.market(w).book;
        var smith=(Human)w.getEntity(watch.book.household(t.id,1));
        court.map.sites.put(21,new Justice.Place(21,7,1100,1100,"Supply"));
        ok(market.admit(smith.getUUID(),Life.shop(smith),key,1,7,Goods.TOOLSMITH),"licensed smith");
        var shop=market.stock.traders.get(smith.getUUID());
        var pick=Goods.get(7,"buy_iron_pickaxe");
        var sale=market.stock.quote(key,1,smith.getUUID(),7,pick,0,false,0);
        int lots=shop.count(pick.item());
        market.stock.settle(sale.key(),7,pick,lots,65*lots,0);
        market.stock.store(sale.take(lots));
        ok(market.stock.guild.ship(shop,pick,7,1,false),"paid shipment");
        market.stock.guild.hold(shop,a.bay().at);
        int cargo=shop.crate.units();long cash=shop.cash;
        // A field assignment acquired just before the previous shift ended.
        // The worker is still empty-handed when a new crate is unloaded.
        var farmer=(Human)w.getEntity(watch.book.household(t.id,0));
        harvest.fields.charter(f,t);
        var field=harvest.fields.assign(f,key,Warehouse.BREAD,farmer);
        ok(field!=null,"genuine field assignment");
        var pending=new Harvest.Load();pending.ticket=harvest.next++;pending.site=key;pending.house=7;
        pending.aim(field.at);harvest.carriers.put(farmer.getUUID(),pending);
        ok(market.admit(farmer.getUUID(),Life.shop(farmer),key,0,7,Goods.FARMER),"farmer licence");
        var farm=market.stock.traders.get(farmer.getUUID());
        var food=Goods.get(7,"buy_baked_potato");
        var offer=market.stock.quote(key,0,farmer.getUUID(),7,food,0,false,0);
        int retail=farm.count(food.item())/food.count();
        market.stock.settle(offer.key(),7,food,retail,retail*food.base(),0);
        market.stock.store(offer.take(retail));
        ok(market.stock.guild.ship(farm,food,7,1,false),"food crate from actual stock");
        market.stock.guild.hold(farm,a.bay().at);
        int prepared=farm.crate.units();
        long fee=farm.cash;
        var helpers=new HashSet<Human>();
        var jobs=new HashSet<UUID>();var trading=new HashSet<UUID>();
        int staffed=0;
        for(int time=500;time<=12000;time++){
            tick(w,time);
            if(time%20==0){
                harvest.tick(f);f.workers.clear();f.workers.collect(t,plan);
                for(var e:w.getAllEntities())if(e instanceof Human h&&h.crew()&&h.project==t.id)helpers.add(h);
            }
            for(var actor:actors)w.tickNonPassenger(actor);
            for(var h:helpers)if(h.isAlive()&&!h.isRemoved())w.tickNonPassenger(h);
            for(var task:harvest.carriers.entrySet())if(task.getValue().at==w.getGameTime())jobs.add(task.getKey());
            if(time==1550){
                ok(!farmer.getUUID().equals(field.assigned)&&farm.crate==null&&farm.count(food.item())==prepared&&farm.cash==fee,
                    "off-shift pickup despite an abandoned empty field target");
                System.out.println("CHECK abandoned empty field assignment released before first shift, actual food crate="+prepared);
            }
            if(time%100==0){
                int open=0;
                for(var mark:plan.shops){
                    var co=Counters.findResident(watch,mark.point().block(base));
                    if(co!=null&&co.merchant()!=null){open++;trading.add(co.merchant().getUUID());}
                }
                if(open>=2)staffed++;
            }
        }
        int bread=a.count(Warehouse.BREAD);
        System.out.println("CHECK day: working="+jobs.size()+" vendors="+trading.size()+" staffed samples="+staffed+
            " bread="+bread+" wheat="+a.count(Warehouse.WHEAT)+" pickaxes="+shop.count(pick.item())+" waiting="+(shop.crate!=null));
        ok(jobs.size()>=4&&trading.size()==4&&staffed>=50,"four real jobs and four vendors");
        ok(bread>0&&a.count(Warehouse.WHEAT)+bread*3<=54,"real food from wheat");
        ok(shop.count(pick.item())==cargo&&shop.crate==null&&shop.cash==cash,"two tools collected without refund");
        for(var point:plan.shops){
            var h=(Human)w.getEntity(watch.book.household(t.id,point.slot()));
            var desk=Counters.findResident(watch,Counters.job(base,plan.homes.get(point.slot()).home()));
            var direct=Counters.personal(court,h);
            ok(desk!=null&&desk.merchant()==h&&desk.equals(direct)&&(direct.services()&Goods.WORKSHOP)!=0&&
                direct.revision()==t.seal,"workshop still licensed after closing "+point.slot());
            var outdoor=Counters.findResident(watch,point.point().block(base));
            ok(outdoor!=null&&outdoor.merchant()==null,"evening stall closed");
        }
        t.soil=14;t.blight=0;t.scorched=false;
        for(int radius:new int[]{60,138,160,138,60}){
            viewer.moveTo(t.x+radius+.5,t.base+1,t.z+.5,0,0);
            int paths=watch.streets.paths;
            for(int time=0;time<160;time++){
                tick(w,3000+time);f.workers.clear();
                for(var h:actors)w.tickNonPassenger(h);
            }
            long far=actors.stream().filter(h->h.day.coarse).count();
            var before=t.work.shifts;
            for(int turn=0;turn<20;turn++){
                Provision.gates(f);f.sim.turn++;t.work.step(f.sim,t,k->false);
                ok(t.work.summary(f.sim.turn)!=Harvest.mayProduce(f,key),"exactly one producer");
            }
            System.out.println("CHECK radius="+radius+" distant="+far+" paths="+(watch.streets.paths-paths)+
                " present="+t.work.present+" offline shifts="+(t.work.shifts-before));
            if(radius>112)ok(far==6&&t.work.shifts==before+4&&!t.work.present,"no LOD gap");
            else ok(far==0&&t.work.shifts==before&&t.work.present,"live only");
        }
    }
}
