package realm.kingdoms;

import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import static realm.kingdoms.ForgeCheck.ok;
import static realm.kingdoms.Works.*;
import static realm.kingdoms.Works.Reason.*;

/** A real charter and a new-terrain marker fixture, never a player's existing chunks. */
final class CampChecks {
    private static final int X=442,Z=72;
    private static Draft camp(int x,int z){return new Draft(Kind.FORT,x,65,z,1,1,48,0);}
    private static Check authorize(Works works,ServerPlayer p,Draft d,boolean sign)throws Exception{
        // A GameTestServer deliberately has no single-player owner. Exercise
        // the same inner validator after checking denial at the public gate.
        var call=Works.class.getDeclaredMethod("camp",ServerPlayer.class,Draft.class,boolean.class);
        call.setAccessible(true);
        return (Check)call.invoke(works,p,d,sign);
    }
    private static Frontier reload(Watch watch,Frontier previous){
        var restored=Ledger.read(previous.ledger.save(new CompoundTag()),watch.chart.sites);
        return watch.frontier=new Frontier(watch,watch.world,restored);
    }
    private static void sealedPrincipal(Ledger source,long pos,int key,int edition){
        var old=Ledger.read(source.save(new CompoundTag()));var m=old.sim;
        var crown=m.realms[0];var depot=crown.warehouse.find(pos);
        // v29 signed every outpost under the capital. v30 signed the right
        // site but still let the first field depot take the royal balance.
        m.edition=edition;depot.site=edition==29?0:key;depot.branch=false;
        if(edition==30){
            var secondary=crown.warehouse.add(key,BlockPos.of(pos).east(4).asLong());
            ok(crown.warehouse.put(crown,secondary,1,7,"signed consignment")==7,"existing second allocation");
        }
        ok(m.diplomacy.declare(m,m.diplomacy.preview(m,1))==Diplomacy.Result.OK&&
            m.militaryTitle(depot.site,0,1),"old title loss");
        ok(depot.seized&&crown.grain==0&&depot.raw(1)==36,"old implicit balance frozen");
        var upgraded=Ledger.read(old.save(new CompoundTag()));
        var restored=Ledger.read(upgraded.save(new CompoundTag())).sim.realms[0];
        var office=restored.warehouse.find(pos);
        ok(office.site==key&&office.branch&&office.seized==(edition==30)&&office.raw(1)==0&&
            restored.grain==36&&restored.held(1)==(edition==30?7:0)&&restored.valid(),"separate old national hold v"+edition+
                " bin="+office.raw(1)+" grain="+restored.grain+" held="+restored.held(1));
        if(edition==30){
            var secondary=restored.warehouse.find(BlockPos.of(pos).east(4).asLong());
            ok(secondary.seized&&secondary.branch&&secondary.raw(1)==7,"real secondary stock remains sealed");
        }
    }
    private static void depot(Frontier f,FakePlayer p)throws Exception{
        int key=Justice.FRONTIER+1;
        var d=new Draft(Kind.GRANARY,X+55,65,Z,0,1,48,0);
        var plots=f.buildings.plots;
        ok(plots.owner(d)==key&&plots.inspect(d,null).ok(),"field permit");
        var order=new Order(d,key,p.getUUID(),Parley.seal(f.watch.court,key),1);
        var worker=Human.create(f.world);
        for(var part:order.plan().parts){
            ok(plots.place(order,part,worker)==OK,"build "+part);
            order.cursor++;
        }
        order.phase=Phase.OPEN;
        var at=order.plan().facility;var a=Granary.at(f,at);
        ok(a!=null&&a.open()&&a.bay().site==key&&a.bay().branch&&a.count(Warehouse.BREAD)==0&&
            a.owner().grain==36&&Provision.retire(f.world,0,at,false),"first outpost is empty and removable");
        // Old principal held the entire implicit treasury. A changed shell
        // or removal order cannot erase title evidence for an intact depot.
        f.buildings.book.orders.add(order);f.buildings.book.next=2;
        for(int edition:new int[]{29,30})sealedPrincipal(f.ledger,at.asLong(),key,edition);
        a.bay().branch=false;a.bay().site=0;f.sim.edition=29;
        for(var phase:new Phase[]{Phase.OPEN,Phase.REMOVING,Phase.WORKING,Phase.CANCELLED}){
            order.tampered=phase==Phase.OPEN;order.phase=phase;
            var restored=Ledger.read(f.ledger.save(new CompoundTag()));
            var b=restored.sim.realms[0].warehouse.find(at.asLong());
            ok(b.site==key&&b.branch&&restored.sim.realms[0].grain==36,"signed late order "+phase);
        }
        order.phase=Phase.OPEN;
        f=reload(f.watch,f);
        var m=f.sim;
        a=Granary.at(f,at);
        ok(a!=null&&a.open()&&a.bay().site==key&&a.bay().branch&&a.count(1)==0,"repaired address, no windfall");
        ok(a.owner().issue(12,0,0,"allocate")&&a.store().put(a.owner(),a.bay(),1,12,"delivered")==12,
            "twelve loaves from the original 36");
        ok(m.diplomacy.declare(m,m.diplomacy.preview(m,1))==Diplomacy.Result.OK,"war");
        ok(m.militaryTitle(key,0,1)&&a.bay().seized&&Granary.at(f,at)==null,"lost town seals its own branch");
        ok(m.realms[0].grain==24&&!m.realms[0].issue(25,0,0,"sealed")&&
            !Warehouse.routeKingdom(m,id->false),"only local stock sealed, 24 at home");
        f=reload(f.watch,f);m=f.sim;
        ok(Granary.at(f,at)==null&&m.militaryTitle(key,1,0)&&m.militaryTitle(0,0,1),"recover outpost then lose capital");
        a=Granary.at(f,at);
        ok(a!=null&&a.open()&&a.bay().site==key&&a.count(Warehouse.BREAD)==12&&a.owner().grain==36,"twelve at site, 36 in total");
        System.out.println("CHECK outpost warehouse: sealed v29/v30, separate secondary, interrupted inspection, 12 field + 24 home");
    }
    static void run(ServerLevel w)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var field=Watch.class.getDeclaredField("live");field.setAccessible(true);
        Object prior=field.get(null);
        var watch=ctor.newInstance(w);
        var old=watch.chart.sites;boolean wide=watch.chart.continent;
        try{
            watch.chart.sites=List.of(new Site(0,0,0,64,0,0),new Site(1,0,5300,66,800,1,2,true));
            watch.chart.continent=true;
            var data=new Ledger();data.sim.continent=true;
            data.terrain=Terrain.start(w,watch.chart);
            data.sim.found(new Expanse.Founding(0,0,3,0,1,1));
            var f=watch.frontier=new Frontier(watch,w,data);
            field.set(null,watch);
            var p=new FakePlayer(w,new GameProfile(new UUID(150,11),"CampTester"));
            p.moveTo(X+.5,65,Z+34.5,0,0);w.addNewPlayer(p);
            watch.court.book.ruler=p.getUUID();
            for(int a=(X-38)>>4;a<=(X+102)>>4;a++)for(int b=(Z-38)>>4;b<=(Z+38)>>4;b++)w.getChunk(a,b);
            for(int x=X-32;x<X+96;x++)for(int z=Z-32;z<Z+32;z++)
                w.setBlock(new BlockPos(x,64,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            var d=camp(X,Z);var works=f.buildings;
            ok(works.validate(p,d).reason()==DENIED,"a test visitor cannot bypass royal authority");
            ok(!works.plots.campGround(X,Z).equals(OK),"absence of first growth remains protected");
            for(int a=(X-38)>>4;a<=(X+102)>>4;a++)for(int b=(Z-38)>>4;b<=(Z+38)>>4;b++)
                data.growth(Ledger.chunk(a,b));
            ok(!f.geo.available(X,Z)&&works.plots.campArea(X,Z)==OK,"only a manual charter opens near land");
            ok(works.plots.campArea(250,Z)==OUTSIDE&&works.plots.campArea(469,Z)==OUTSIDE,"protected capital and edge");
            ok(works.plots.district(480,Z)&&!works.plots.district(490,Z),"complete 33-square authorization");
            var project=new Draft(Kind.HOME,X,65,Z,0,1,48,0);
            ok(works.plots.owner(project)==0&&DistrictPermit.check(works,project,1|(1<<2))==OK,"domestic district");
            var priorJob=new Order(new Draft(Kind.HOME,X-60,65,Z,0,1,48,0),0,p.getUUID(),0,1);
            priorJob.phase=Phase.RESERVED;works.book.orders.add(priorJob);
            ok(works.plots.campArea(X,Z)==OCCUPIED,"a non-intersecting signed job must not change district");
            works.book.orders.remove(priorJob);
            var district=new DistrictPermit();district.x=X-64;district.z=Z;
            works.book.districts.add(district);
            ok(works.plots.campArea(X,Z)==OCCUPIED,"prior district keeps its permit");
            works.book.districts.remove(district);
            data.occupied.set(Survey.tile(X,Z));
            ok(works.plots.campGround(X,Z)==PRIVATE,"old private parcel");
            data.occupied.clear(Survey.tile(X,Z));
            var claim=new BlockPos(X+27,65,Z+26);
            data.claims.note(claim,Blocks.AIR.defaultBlockState(),false);
            w.setBlock(claim,Blocks.CHEST.defaultBlockState(),Masonry.FLAGS);
            ok(works.plots.campGround(X,Z)==PRIVATE&&w.getBlockState(claim).is(Blocks.CHEST),"private corner");
            w.setBlock(claim,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            ok(!data.claims.at(w,claim),"restored prior state");
            var r=f.sim.realms[0];r.grain=48;r.men=14;
            f.sim.advance(f.geo,k->true,false); // first dispatch watch, charter still unsigned
            int g=r.grain,a=r.wood,b=r.stone;
            int chunks=w.getChunkSource().getLoadedChunksCount();
            // A steep patch between coarse measurements used to pass the desk
            // and then freeze as soon as the same charter surveyed all columns.
            var peak=new BlockPos(X+4,76,Z);
            w.setBlock(peak,Blocks.STONE.defaultBlockState(),Masonry.FLAGS);
            var cliff=authorize(works,p,d,false);
            ok(Terrain.local(f.works,X,Z)!=null&&cliff.reason()==CAMP_SLOPE&&cliff.pos().equals(peak)&&
                authorize(works,p,d,true).equals(cliff)&&!d.equals(works.findCamp(d)),"hidden cliff: specific denial at "+cliff);
            w.setBlock(peak,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            var chosen=works.findCamp(d);
            var preview=authorize(works,p,d,false);
            ok(d.equals(chosen)&&preview.ok(),"real nine-column camp search, choice="+chosen+" preview="+preview+
                " turn="+f.sim.turn+" next="+r.next);
            ok(data.terrain.observations.isEmpty()&&f.sim.towns.isEmpty()&&r.grain==g&&r.wood==a&&r.stone==b&&
                w.getChunkSource().getLoadedChunksCount()==chunks,"no charges, extra chunks or synthetic cells");
            ok(authorize(works,p,d,true).ok()&&f.sim.towns.size()==1&&r.grain==g,"signed, not spent");
            var t=f.sim.town(1);
            ok(t.pinned&&t.purpose==3&&t.x==X&&t.z==Z&&t.y==64&&t.azimuth==1,"exact fort pin");
            ok(!authorize(works,p,d,true).ok()&&f.sim.towns.size()==1,"duplicate rejected");
            for(int i=0;i<8&&t.stage<1;i++)f.sim.advance(f.geo,k->true,false);
            ok(t.stage==1&&t.made==0&&r.grain==g-12&&r.wood==a-16&&r.stone==b-6,"one paid pioneer camp");
            f=reload(watch,f);t=f.sim.town(1);
            ok(f.ledger.newPlot(t)&&!f.dominion.owns(0,X+64,Z),"pending pin cannot grant itself");
            var plan=Charter.plan(t);
            for(int i=0;i<64&&t.cursor==0;i++)f.works.advance(t,plan);
            ok(t.surveyed&&t.cursor>0&&!t.frozen&&t.made==0,"construction opened");
            int cursor=t.cursor;
            f=reload(watch,f);t=f.sim.town(1);plan=Charter.plan(t);
            ok(t.cursor==cursor&&t.x==X&&t.z==Z,"exact saved cursor");
            var hostile=new Expanse.Town(0,true);
            hostile.id=2;hostile.x=X+100;hostile.z=Z;hostile.stage=hostile.made=1;
            hostile.occupier=1;hostile.surveyed=true;f.dominion.update(hostile);
            f.works.advance(t,plan);
            ok(t.cursor==cursor&&t.hold==Expanse.SIEGE,"no writes into lost ground");
            hostile.occupier=-1;f.dominion.update(hostile);
            for(int i=0;i<1600&&t.made==0&&!t.frozen;i++){
                if(t.cursor>=18&&!f.workers.staffed(t))f.workers.worksite(t,Charter.base(t).at(1,1,0),false);
                f.works.advance(t,plan);
            }
            ok(t.made==1&&!t.frozen,"first stage constructed, cursor="+t.cursor+" hold="+t.hold+" "+t.reason);
            f=reload(watch,f);
            ok(f.dominion.owns(0,X+64,Z)&&f.dominion.covers(0,X+32,Z-32,X+95,Z+31),"adjacent grant after restart");
            ok(f.buildings.findCamp(camp(X+64,Z))!=null&&
                f.buildings.plots.owner(new Draft(Kind.HOME,X+55,65,Z,0,1,48,0))==Justice.FRONTIER+1,"camp extension and town zoning");
            ok(f.sim.realms[0].grain==g-12&&f.sim.realms[0].wood==a-16&&f.sim.realms[0].stone==b-6,"no repeat charge");
            depot(f,p);
            System.out.println("CHECK free camp: live terrain, 64-square ownership, private land, paid outpost, real construction and restart");
        }finally{
            watch.chart.sites=old;watch.chart.continent=wide;field.set(null,prior);
        }
    }
}
