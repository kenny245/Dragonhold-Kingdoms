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
    private static void relief(ServerLevel w)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);var live=Watch.class.getDeclaredField("live");live.setAccessible(true);var previous=live.get(null);live.set(null,watch);
        var prior=watch.chart.sites;long time=w.getDayTime();
        try{
            var sites=new ArrayList<Site>();var hubs=new ArrayList<Survey.Hub>();
            for(int h=1;h<=2;h++)for(int k=0;k<2;k++){
                var s=new Site(h,k,2100*h,64,400*k,0,2,true);
                sites.add(s);hubs.add(new Survey.Hub(h,s.x(),s.z(),s.envelope(),k));
            }
            var keep=new Site(1,2,2100,64,800,1,2,true);
            sites.add(keep);watch.chart.sites=List.copyOf(sites);
            var data=new Ledger();var m=data.sim;m.continent=true;m.found(new Expanse.Founding(0,0,1,0,1,1));
            var f=watch.frontier=new Frontier(watch,w,data);
            var c=watch.court;c.map.sites.clear();c.map.registerSites();
            Outfarm.appoint(m,data.workforce,hubs);
            var people=watch.book.people;
            for(int h=1;h<=2;h++){
                var r=m.realms[h];
                r.warehouse.add(3*h,new BlockPos(2100*h,64,1).asLong());
                var bay=r.warehouse.add(3*h+1,new BlockPos(2100*h,64,401).asLong());
                r.warehouse.outstation(r,bay,false);
                for(int i=0;i<8;i++){
                    var p=people.register(new UUID(h,100+i),"town/"+h+"/"+i,h*3+1,0);p.account.role=1;
                    p.body.energy=800;
                }
            }
            m.diplomacy.pair(1,2).relation=Diplomacy.Relation.HOSTILE;
            long baked=0;
            for(int turn=1;turn<=500;turn++){
                m.turn=turn;long now=turn*1200L;w.setDayTime(now);
                if(turn==101){
                    baked=people.markets.get(4).produced;
                    ok(m.militaryTitle(4,1,2),"occupation");c.map.refresh();
                }
                LocalEconomy.step(f,now);
            }
            ok(people.markets.get(4).produced>baked&&people.at(4).stream().allMatch(h->h.body.energy>0)&&
                people.at(7).stream().allMatch(h->h.body.energy>0),"occupied and control households fed for 20 days");
            var sealed=m.realms[1].warehouse.bays.get(1);
            ok(sealed.seized&&sealed.raw(BREAD)>0&&Provision.owner(f,4)==null,"former sovereign share still sealed");
            // No farm at a second occupied settlement: the emergency ration must have a donor.
            var donor=m.realms[2];
            int have=donor.grain;
            ok(new PublicDock(donor,5,8,true,donor).emergency(2)==0&&donor.grain==have,"no relief under fire");
            var dock=new PublicDock(donor,5,8,false,donor);
            ok(dock.emergency(3)==1&&dock.emergency(3)==0&&donor.grain==have-1,"one ration per watch");
            donor.issue(donor.grain-PublicDock.FLOOR,0,0,"emergency floor");
            ok(new PublicDock(donor,5,8,false,donor).emergency(2)==0,"no imaginary bread");
            var original=m.realms[1].warehouse;
            var depot=original.add(5,keep.at(0,1,0).asLong());
            ok(m.militaryTitle(5,1,2),"occupied keep");c.map.refresh();
            // A real rotated blueprint crop. The original farmer has never
            // visited this district and there is no archived survey to reopen.
            var plan=Blueprint.forSite(keep);var col=plan.column(-20,15);
            var field=keep.at(-20,1,15);w.getChunkAt(field);
            boolean planted=false;
            for(int i=0;i<col.states.length;i++){
                var state=plan.palette[col.states[i]];
                if(col.heights[i]==1&&state.getBlock() instanceof net.minecraft.world.level.block.CropBlock){
                    w.setBlock(field.below(),net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(),Masonry.FLAGS);
                    w.setBlock(field,state,Masonry.FLAGS);planted=true;
                }
            }
            ok(planted&&data.harvest.fields.get(field)==null&&data.harvest.land.pages.isEmpty(),"cold occupied district");
            int loaded=w.getChunkSource().getLoadedChunksCount();
            donor.warehouse.mills.add(new BlockPos(4200,64,1).asLong());
            original.mills.add(new BlockPos(2100,64,401).asLong());
            var capacity=LocalEconomy.capacity(f,5,donor,null);
            ok(capacity.farms()==1&&capacity.mills()==0&&data.harvest.fields.get(field)!=null,
                "index loaded occupation without a grant "+capacity);
            original.mills.add(field.east().asLong());
            ok(LocalEconomy.capacity(f,5,donor,null).mills()==1&&depot.seized&&!original.isMillBay(depot),
                "public dock stays closed to milling deliveries");
            var plant=w.getBlockState(field);
            w.setBlock(field.below(),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),Masonry.FLAGS);
            ok(LocalEconomy.capacity(f,5,donor,null).farms()==0&&w.getChunkSource().getLoadedChunksCount()==loaded,
                "no crop after removal, no chunk load");
            w.setBlock(field.below(),net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(),Masonry.FLAGS);
            w.setBlock(field,plant,Masonry.FLAGS);
            ok(data.harvest.fields.cultivated(f,5),"replant after a negative reading");
            var later=keep.at(-14,1,19);
            var chunk=w.getChunkAt(later);
            data.harvest.fields.arriving(chunk.getPos());
            ok(data.harvest.fields.get(later)!=null,"late loaded blueprint chunk");
            var dry=sites.get(0);var garden=dry.at(3,1,1);
            w.getChunkAt(garden);
            w.setBlock(garden.below(),net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(),Masonry.FLAGS);
            w.setBlock(garden,plant,Masonry.FLAGS);
            ok(m.militaryTitle(3,1,2)&&Fields.footprint(dry).isEmpty(),"crop-free palace");c.map.refresh();
            loaded=w.getChunkSource().getLoadedChunksCount();
            for(int i=0;i<1000;i++)ok(!data.harvest.fields.cultivated(f,3),"private garden grants no capacity");
            int largest=0;
            for(int turn=0;turn<4;turn++){
                var crops=Fields.footprint(new Site(3,0,-2105,64,-7,turn,2,true));
                ok(!crops.isEmpty()&&crops.size()<=114*4,"only authored crop chunks "+turn);
                largest=Math.max(largest,crops.size());
            }
            ok(loaded==w.getChunkSource().getLoadedChunksCount(),"no chunk ticket for farm index");
            // The wheat at (-28,-24) has no crops at its three rotated
            // counterparts. Align this edge tile so that even its chunk belongs
            // to only one rotation. Each row gives origin offsets and world deltas.
            int[][] poses={{11,0,-28,-24},{0,11,24,-28},{4,0,28,24},{0,4,-24,28}};
            for(int turn=0;turn<4;turn++){
                var p=poses[turn];
                var village=new Site(1,1,-3072-512*turn+p[0],64,-2560+p[1],turn);
                var oldField=new BlockPos(village.x()+p[2],65,village.z()+p[3]);
                var parcel=new net.minecraft.world.level.ChunkPos(oldField);
                ok(oldField.equals(village.at(-28,1,-24)),"legacy transform "+turn);
                for(int facing=0;facing<4;facing++){
                    var facingSite=new Site(1,1,village.x(),64,village.z(),facing);
                    ok(Fields.footprint(facingSite).contains(parcel.toLong())==(facing==turn),"distinct legacy projection "+turn+"/"+facing);
                }
                w.getChunkAt(oldField);
                w.setBlock(oldField.below(),net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(),Masonry.FLAGS);
                w.setBlock(oldField,net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState(),Masonry.FLAGS);
                var cold=new Fields();watch.chart.sites=List.of(village);
                int priorChunks=w.getChunkSource().getLoadedChunksCount();
                ok(cold.cultivated(f,4)&&cold.get(oldField)!=null&&w.getChunkSource().getLoadedChunksCount()==priorChunks,
                    "legacy cold field "+turn);
                w.setBlock(oldField,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
                ok(!cold.cultivated(f,4)&&w.getChunkSource().getLoadedChunksCount()==priorChunks,"legacy field removed "+turn);
            }
            System.out.println("CHECK legacy 1-1-L distinct wheat chunk for each rotation, 12 rejected orientations, removal, no loading");
            System.out.println("CHECK 1000 dry palace reads, zero crop chunks; largest rotated agricultural footprint="+largest);
            System.out.println("CHECK 20 days of occupied household shifts, sealed original stock, local fields and mill, bounded real relief");
        }finally{live.set(null,previous);watch.chart.sites=prior;w.setDayTime(time);}
    }
    private static void estate(){
        var l=new Ledger();var m=l.sim;var r=m.realms[1];var stock=r.warehouse;
        var capital=stock.add(3,HOME.asLong());var branch=stock.add(4,MARKET.asLong());
        ok(stock.put(r,branch,WOOD,13,"local")==13&&stock.put(r,capital,19,9,"metals")==9,"opening");
        ok(r.reserve("build/1",0,4,3)&&r.bind("build/1",capital),"real pledge");
        int food=r.physical(BREAD),wood=r.physical(WOOD),rock=r.physical(ROCK);
        ok(m.diplomacy.declare(m,m.diplomacy.preview(m,1))==Diplomacy.Result.OK&&m.captureCapital(1)&&m.dead(1),"terminal title");
        for(int i=0;i<3;i++){
            l=reopen(l);r=l.sim.realms[1];stock=r.warehouse;
            capital=stock.find(HOME.asLong());branch=stock.find(MARKET.asLong());
            ok(stock.inherited&&stock.primary()==null&&r.physical(BREAD)==food&&r.physical(WOOD)==wood&&
                r.physical(ROCK)==rock&&r.pendingAt(capital.at),"stable estate");
            ok(stock.available(r,capital,19)==9&&stock.available(r,branch,WOOD)==13&&stock.available(r,capital,BREAD)==0&&
                stock.civil(r,WOOD)==wood-17&&stock.civil(r,ROCK)==rock-3,"no pledge or principal becomes loot");
        }
        ok(r.collect("build/1","only once")&&!r.collect("build/1","again")&&r.physical(WOOD)==wood-4,"pledge cleared once");
        int available=stock.civil(r,WOOD);
        ok(stock.administer(r,WOOD,999,"public work")==available&&stock.administer(r,WOOD,1,"replay")==0&&
            r.physical(WOOD)==13&&stock.at(r,branch,WOOD)==13,"no cross-branch expense");
        ok(l.sim.transfer(4,0,2)&&branch.seized&&l.sim.transfer(4,2,0)&&!branch.seized&&
            stock.at(r,branch,WOOD)==13,"no second endowment after further changes");
        reopen(l);
    }
    private static void sealedOffices(){
        for(int prior=0;prior<4;prior++){
            var l=new Ledger();var m=l.sim;var r=m.realms[1];var stock=r.warehouse;
            var city=stock.add(3,HOME.asLong());var local=stock.add(4,MARKET.asLong());
            ok(stock.put(r,local,BREAD,120,"delivered")==120,"explicit local food");
            if(prior==1)ok(m.transfer(4,1,0),"lost the village first");
            ok(m.diplomacy.declare(m,m.diplomacy.preview(m,1))==Diplomacy.Result.OK&&m.captureCapital(1)&&m.dead(1),"terminal loss");
            // Mirror the old writer: both bays were sealed and neither was
            // labelled a branch. The principal held the national remainder.
            m.edition=29;stock.inherited=false;
            city.branch=local.branch=false;city.seized=local.seized=true;
            for(int k=BREAD;k<=ROCK;k++)city.bins[k]=r.physical(k)-local.bins[k];
            r.secure();
            if(prior==2)m.titleSeals[3]=3; // no proof which bay held the remainder
            if(prior==3){
                // A pre-seal court lost its capital and spent ten watches
                // in exile. Zero seal changes do not prove uninterrupted rule.
                m.turn=10;r.extinct=11;m.titleSeals[3]=0;
            }
            ok(r.grain==0&&city.raw(BREAD)==80&&local.raw(BREAD)==120,"old sealed balance");
            var restored=reopen(reopen(l)).sim.realms[1];var bays=restored.warehouse;
            int known=prior>=2?0:120;
            ok(bays.available(restored,bays.find(MARKET.asLong()),BREAD)==known&&
                bays.civil(restored,BREAD)==200-known&&restored.physical(BREAD)==200,"legacy attribution "+prior);
        }
        System.out.println("CHECK v29 sealed pair: 120 local and 80 civil, ambiguous principal restricted, reload stable");
    }
    private static void replayAddresses(Watch watch,ServerLevel w){
        var ledger=new Ledger();var f=new Frontier(watch,w,ledger);
        var m=f.sim;var r=m.realms[1];
        r.warehouse.add(3,HOME.asLong());
        m.realms[2].warehouse.add(7,MARKET.asLong());
        // Last pre-seal writer: an inherited palace, and a different
        // sovereign's district whose formal title has already changed.
        r.extinct=1;m.titles.put(7,3);
        var healthy=m.realms[3];var door=healthy.warehouse.add(9,FORT.asLong());
        door.replay(BREAD,23);
        ledger.oldDepots=28;
        ok(Granary.at(f,HOME).house()==0&&Granary.at(f,MARKET).house()==2,"replay the v28 receipt addresses");
        ledger.oldDepots=29;
        ok(Granary.at(f,HOME)==null&&Granary.at(f,MARKET)==null,"v29 honours title restrictions");
        ledger.handover();
        ok(door.replayed==null,"replay evidence expires before the next war");
        ok(Granary.at(f,HOME).owner()==r&&Granary.at(f,HOME).house()==0&&
            Granary.at(f,MARKET)==null&&m.realms[2].warehouse.find(MARKET.asLong()).seized,"return to current authority");
        System.out.println("CHECK v28 receipts use old offices only during replay, v29 and current enforce titles");
    }
    static void run(ServerLevel w)throws Exception{
        sealedOffices();estate();relief(w);
        orderOfDiscovery();operations();loneBay();outstanding();convoy(false);convoy(true);
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);
        replayAddresses(watch,w);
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
