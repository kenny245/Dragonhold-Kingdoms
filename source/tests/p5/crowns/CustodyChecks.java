package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import static realm.kingdoms.Expedition.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.ForgeCheck.ok;
import static realm.kingdoms.Warehouse.*;

/** The site and its physical supplies outlive the sovereign. Capture is
 * neither a withdrawal nor permission to spend another nation's ledger. */
final class CustodyChecks {
    private static final UUID DONOR=new UUID(150,593);
    private static final BlockPos MARKET=new BlockPos(1380,64,512),HOME=MARKET.east(80),FORT=HOME.east(80);
    private static Ledger reopen(Ledger data){return Ledger.read(data.save(new CompoundTag()));}

    private static void orderOfDiscovery(){
        for(boolean cityFirst:new boolean[]{false,true}){
            var data=new Ledger();var m=data.sim;
            m.found(new Founding(1,0,0,0,1,1));
            var r=m.realms[0];var stock=r.warehouse;
            int bread=r.grain,timber=r.wood,rock=r.stone;
            var city=cityFirst?stock.add(3,HOME.asLong()):null;
            var village=stock.add(4,MARKET.asLong());stock.outstation(r,village,false);
            ok(stock.primary()==city&&stock.at(r,village,BREAD)==bread/6,"village is not the treasury");
            ok(r.issue(1,0,0,"pay")&&r.grain==bread-1,"spending from the unassigned balance");
            ok(m.transfer(4,0,2)&&village.seized&&r.grain==bread-1-bread/6&&r.wood==timber-timber/6&&r.stone==rock-rock/6,
                "opening a village first cannot pledge the entire nation");
            if(city==null)city=stock.add(3,HOME.asLong());
            ok(stock.primary()==city&&stock.at(r,city,BREAD)==r.grain&&stock.at(r,city,ROCK)==r.stone,"principal is at the city");
            var saved=reopen(data);
            ok(saved.sim.transfer(4,2,0),"return village");
            var home=saved.sim.realms[0];var depot=home.warehouse;
            ok(home.grain==bread-1&&home.wood==timber&&home.stone==rock&&depot.primary().site==3,"recovered total and principal");
            ok(depot.balance(home,p->false)&&depot.at(home,depot.primary(),BREAD)+
                depot.at(home,depot.find(MARKET.asLong()),BREAD)==bread-1,"balanced after either visit order");
            reopen(saved);
        }
        var m=new Expanse();var r=m.realms[1];var stock=r.warehouse;
        var village=stock.add(4,MARKET.asLong());stock.outstation(r,village,false);
        ok(r.issue(r.grain-3,0,0,"late payroll")&&stock.at(r,village,BREAD)==3&&r.valid(),"no overdraft before loading a city");
    }
    private static void operations(){
        var data=new Ledger();var m=data.sim;
        m.found(new Founding(1,0,0,0,1,1));
        var r=m.realms[0];var stock=r.warehouse;
        var street=stock.add(4,MARKET.asLong());var house=stock.add(3,HOME.asLong());
        int food=r.grain,wood=r.wood,stone=r.stone;
        ok(stock.put(r,house,BREAD,15,"branch")==15&&stock.put(r,house,WOOD,10,"branch")==10&&
            stock.put(r,house,ROCK,5,"branch")==5,"local branch supplies");
        ok(stock.put(r,street,WHEAT,20,"grain")==20&&stock.put(r,street,32,8,"wares")==8,"extra goods");
        stock.stage(r,street,DONOR,1,WHEAT,3);data.transferred=1;
        String ticket="build/117";
        ok(r.reserve(ticket,0,12,4)&&r.bind(ticket,street),"old pledge attached to the main bay");
        ok(m.transfer(4,0,2)&&street.seized&&stock.primary()==house,"occupied primary closed");
        ok(r.grain==15&&r.wood==10&&r.stone==5&&r.physical(1)==food+15&&r.physical(2)==wood+10&&
            r.physical(3)==stone+5,"separate accessible and physical totals");
        ok(!r.issue(16,0,0,"forbidden")&&!r.bind(ticket,house)&&!r.collect(ticket,"forbidden")&&
            !stock.gather(r,house,ticket,p->false),"no remote spending, gathering or re-binding");
        ok(stock.take(r,street,BREAD,food,"breach",true)==0&&stock.put(r,street,BREAD,1,"delivery")==0&&
            new PublicDock(r,4,32,false).emergency(2)==0&&stock.destroy(r,street)[BREAD]==0,"no siege loot or delivery");
        ok(!stock.release(r,Map.of(DONOR,1L))&&stock.inbox.size()==1,"retain sender evidence");
        ok(r.accept(BREAD,7,"later harvest")==7&&stock.at(r,house,BREAD)==22,"new harvest stays at home");
        routeKingdom(m,p->false);
        ok(street.raw(WHEAT)==20&&street.raw(32)==8&&street.raw(BREAD)==food,"routing bypasses the occupied bay");
        var snapshot=reopen(data);
        r=snapshot.sim.realms[0];stock=r.warehouse;street=stock.find(MARKET.asLong());
        ok(street.seized&&r.grain==22&&r.pendingAt(street.at)&&!r.collect(ticket,"forbidden"),"restart preserves seal and order");
        ok(snapshot.sim.transfer(4,2,0)&&stock.primary()==street&&!street.seized&&r.grain==food+22,
            "restore the previous primary without pulling the branch's harvest");
        ok(stock.at(r,street,BREAD)==food&&stock.at(r,stock.find(HOME.asLong()),BREAD)==22&&
            stock.release(r,Map.of(DONOR,1L))&&!stock.release(r,Map.of(DONOR,1L))&&street.raw(WHEAT)==23,"one confirmed deposit");
        ok(r.collectBuilding(ticket,street.at,12,4)&&!r.collect(ticket,"again")&&r.physical(2)==wood-2&&
            r.physical(3)==stone+1,"one pickup with the original receipt");
        ok(reopen(snapshot).sim.realms[0].grain==food+22,"stable recovered totals");
    }

    private static void loneBay(){
        var m=new Expanse();m.continent=true;m.found(new Founding(0,0,0,0,1,1));
        var r=m.realms[1];var street=r.warehouse.add(4,MARKET.asLong());
        int original=r.grain;
        ok(r.reserve("march/1",12,0,0)&&r.reserve("march/2",8,0,0)&&r.bind("march/2",street),"mixed pledges");
        ok(m.militaryTitle(4,1,2)&&r.warehouse.primary()==null&&r.grain==0,"all granaries occupied");
        ok(!r.collect("march/1","blocked")&&r.release("march/2")&&r.grain==0&&r.release("march/1")&&
            r.grain==0&&r.physical(1)==original,"cancelled pledges stay in physical custody");
        ok(m.militaryTitle(4,2,1)&&r.grain==original&&r.held(1)==0&&r.warehouse.primary()==street,
            "return to the former ruler");
        m.validate();
    }

    private static void outstanding(){
        var m=new Expanse();m.found(new Founding(1,0,0,0,1,1));
        var r=m.realms[0];int before=r.grain;
        r.warehouse.add(4,MARKET.asLong());r.warehouse.add(3,HOME.asLong());
        ok(r.reserve("march/6",12,0,0)&&m.transfer(4,0,2),"unassigned payment pending");
        ok(r.accept(BREAD,12,"new bread")==12&&r.collect("march/6","pickup")&&!r.issue(1,0,0,"duplicate spend"),
            "a post-capture credit can cover one pledge, never a second payment");
        ok(r.valid()&&m.transfer(4,2,0)&&r.grain==before,"all original goods recovered");
    }
    private static Point dock(BlockPos p){return new Point(Kind.DEPOT,0,0,0,p.getX(),p.getY(),p.getZ(),"Dock");}
    private static void convoy(boolean loseOrigin){
        var m=new Expanse();m.found(new Founding(1,0,0,0,1,1));
        var r=m.realms[0];int before=r.grain;
        r.warehouse.add(4,MARKET.asLong());r.warehouse.add(3,HOME.asLong());r.warehouse.add(5,FORT.asLong());
        var guard=m.army.enlist(new UUID(150,182),100,1,MARKET.getX(),64,MARKET.getZ(),24);
        var offer=Expedition.quote(m,DONOR,Duty.ESCORT,dock(MARKET),dock(HOME),null,List.of(guard),guard.post,
            false,false,false,10,25,8,0);
        var e=Expedition.launch(m,offer);
        ok(e!=null&&e.depart(m),"escort left once: "+offer.result);
        ok(m.transfer(3,0,2)&&!dock(HOME).current(m)&&dock(HOME).unload(m,5,"blocked")==0,"new title invalidates destination");
        if(loseOrigin)ok(m.transfer(4,0,2),"return office captured");
        for(int i=0;i<12;i++){m.turn++;Expedition.advance(m,true);}
        ok(e.stage==Stage.CLOSED&&e.handed==0&&e.returned==e.initial&&r.physical(1)==before,
            "in-flight supplies returned once: "+e.result+" "+e.stage);
        if(loseOrigin)ok(r.warehouse.primary().site==5&&r.grain==e.initial,"return cargo reached a free branch");
        m.validate();
    }

    private static void physical(Frontier f)throws Exception{
        var live=Watch.class.getDeclaredField("live");live.setAccessible(true);
        var prior=live.get(null);
        var w=f.world;var state=Mint.GRANARY.get().defaultBlockState();var old=w.getBlockState(MARKET);
        var visitor=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(DONOR,"DepotTester"));
        try{
            w.setBlock(MARKET,state,Masonry.FLAGS);live.set(null,f.watch);
            var breach=new net.minecraftforge.event.level.BlockEvent.BreakEvent(w,MARKET,state,visitor);
            ok(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(breach),"sealed bay cannot be mined for loot");
            var blast=new net.minecraft.world.level.Explosion(w,null,MARKET.getX(),MARKET.getY(),MARKET.getZ(),3,List.of(MARKET,HOME));
            var event=new net.minecraftforge.event.level.ExplosionEvent.Detonate(w,blast,new ArrayList<>());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event);
            ok(!event.getAffectedBlocks().contains(MARKET)&&event.getAffectedBlocks().contains(HOME),
                "only the occupied physical address is protected");
        }finally{
            live.set(null,prior);w.setBlock(MARKET,old,Masonry.FLAGS);
        }
    }
    static void run(ServerLevel w)throws Exception{
        orderOfDiscovery();operations();loneBay();outstanding();convoy(false);convoy(true);
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);
        var data=new Ledger();
        data.sim.found(new Founding(1,0,0,0,1,1));
        var f=watch.frontier=new Frontier(watch,w,data);
        var r=f.sim.realms[0];var bay=r.warehouse.add(4,MARKET.asLong());
        var a=Granary.at(f,MARKET);
        ok(a!=null&&a.house()==0&&a.owner()==r&&a.bay()==bay,"original location");
        ok(f.sim.transfer(4,0,2)&&Granary.at(f,MARKET)==null&&!f.deposits.available(a)&&
            a.room(1)==0&&a.count(1)==0,"old menu and new authority both denied");
        physical(f);
        ok(f.sim.transfer(4,2,0)&&Granary.at(f,MARKET).bay()==bay&&a.count(1)==r.grain,"original address restored");
        System.out.println("CHECK custody: primary, claims, new income, goods, sponsor receipt, title recovery and paid convoy reroute");
    }
}
