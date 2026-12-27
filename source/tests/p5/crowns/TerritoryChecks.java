package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.ok;

final class TerritoryChecks {
    static void run(ServerLevel w)throws Exception{
        var field=Watch.class.getDeclaredField("live");field.setAccessible(true);
        var old=field.get(null);
        var atlas=Site.chart(w);var places=atlas.sites;boolean wide=atlas.continent;
        try{automatic(w);posts(w);}
        finally{atlas.sites=places;atlas.continent=wide;field.set(null,old);}
    }
    private static void automatic(ServerLevel w)throws Exception{
        int X=5856,Z=32;
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);var live=Watch.class.getDeclaredField("live");live.setAccessible(true);live.set(null,watch);
        watch.chart.sites=List.of(new Site(0,0,0,64,0,0),new Site(1,0,5408,64,0,0,1,true),new Site(2,0,10528,64,0,0,1,true));
        watch.chart.continent=true;
        var l=new Ledger();l.terrain=Terrain.start(w,watch.chart);
        var m=l.sim;m.continent=true;m.found(new Expanse.Founding(2,0,0,0,1,1));
        var f=watch.frontier=new Frontier(watch,w,l);
        watch.court.map.sites.clear();watch.court.map.registerSites();
        for(int a=(X-52)>>4;a<=(X+52)>>4;a++)for(int b=(Z-52)>>4;b<=(Z+52)>>4;b++){w.getChunk(a,b);l.growth(Ledger.chunk(a,b));}
        for(int x=X-33;x<X+33;x++)for(int z=Z-33;z<Z+33;z++)
            w.setBlock(new BlockPos(x,64,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
        var first=new Expanse.Town(0,true);first.id=1;first.name="Previously settled";
        first.x=8480;first.z=32;first.y=64;first.ax=10528;first.az=0;first.residents=8;first.stage=3;first.order=95;first.claimed=true;
        m.towns.add(first);var r=m.realms[0];r.launches=1;r.grain=210;r.wood=190;r.stone=190;
        m.turn=90;m.permit(true);
        f.reserve();
        var sample=Terrain.local(f.works,X,Z);ok(sample!=null,"surface");
        f.geo.cells.clear();f.geo.cells.add(sample);
        f.geo.roaming=true;f.geo.scouting=false;
        ok(f.dominion.owner(X,Z)==1&&f.geo.available(X,Z)&&
            f.buildings.plots.campGround(X,Z)==Works.Reason.OUTSIDE,"manual rejected");
        int grain=r.grain,timber=r.wood,stone=r.stone,pop=r.home;
        ok(m.attempt(f.geo,r,l::reserved)==Expanse.Launch.NO_SITE&&m.towns.size()==1&&
            grain==r.grain&&timber==r.wood&&stone==r.stone&&pop==r.home,"automatic rejected before debit");
        // Lose the title after the previous refresh, with exactly one attractive
        // candidate. The watch must refresh before its automatic departure.
        ok(m.transfer(3,1,0),"move frontier");f.reserve();
        ok(m.transfer(3,0,1)&&f.dominion.owns(0,X,Z),"old survey map");
        for(int h=1;h<8;h++)m.realms[h].next=m.turn+40;
        r.next=m.turn;m.develop(f.geo,l::reserved,false);
        ok(f.dominion.owns(1,X,Z)&&r.launches==1&&m.towns.size()==1,"no same-watch stale departure");
        // A change of hands while the survey is in flight must not commit the settler bill.
        r.next=m.turn;
        ok(m.transfer(3,1,0),"claim");f.reserve();
        ok(m.attempt(f.geo,r,l::reserved)==Expanse.Launch.READY,"same candidate after grant");
        var t=m.town(2);
        ok(!t.pinned&&m.transfer(3,0,1),"not a pin");f.reserve();
        for(int i=0;i<6;i++)m.advance(f.geo,id->true,false);
        ok(t.stage<0&&t.residents==0&&t.waiting==4&&t.x==X,"hold before payment");
        ok(m.transfer(3,1,0),"regain");f.reserve();
        for(int i=0;i<12&&t.stage<0;i++)m.advance(f.geo,id->true,false);
        ok(t.stage==0&&t.residents==4,"paid migrants");
        ok(m.transfer(3,0,1),"lost again");f.reserve();
        // The alternative is in our own core, not unclaimed ground another
        // ruler can take during the several watches before the party arrives.
        var next=new Survey.Cell(10080,32,64,0,16,12,11,0,0);
        ok(f.geo.available(next.x(),next.z())&&f.dominion.owns(0,next.x(),next.z()),"valid alternative");
        f.geo.cells.add(next);
        ok(f.geo.seek(m,1,0,id->id!=next.key())==null,"foreign AI cannot launch on the alternative");
        for(int i=0;i<12&&t.stage<1;i++)m.advance(f.geo,id->id!=next.key(),false);
        ok(t.stage==1&&t.residents==4&&t.x==next.x()&&r.launches==2&&
            r.history().stream().filter(text->text.contains("设营 ")).count()==1,"same four households, one bill, stage="+t.stage+" residents="+t.residents+" x="+t.x+
                " launches="+r.launches+" due="+t.due+" now="+m.turn+" "+r.history());
        // A previously admitted automatic town must not write into a now hostile cell.
        t.x=X;t.z=Z;
        var plan=Charter.plan(t);
        for(int i=0;i<50;i++)f.works.advance(t,plan);
        ok(!t.surveyed&&t.cursor==0&&t.spent==0&&t.hold==Expanse.SIEGE,"automatic construction blocked");
        t.surveyed=true;t.made=1;t.base=64;t.paint=-2;
        var emblem=plan.emblems.stream().filter(q->q.state().getBlock() instanceof net.minecraft.world.level.block.WallBannerBlock)
            .findFirst().orElseThrow();
        var flag=Charter.base(t).at(emblem.x(),emblem.y(),emblem.z());
        w.setBlock(flag,emblem.state(),Masonry.FLAGS);
        f.works.recolor(t,plan);
        ok(t.paint==-2&&w.getBlockState(flag)==emblem.state(),"no repaint across a foreign title");
        approach(f,X+94,Z);
        System.out.println("CHECK manual, automatic, same-watch title, single bill, reroute, no foreign flag or road writes");
    }
    private static void approach(Frontier f,int x,int z){
        var w=f.world;
        var road=new Expanse.Town(0,true);
        road.id=3;road.made=road.stage=5;road.x=x;road.z=z;road.azimuth=1;road.base=64;road.lane=40;
        var site=Charter.base(road);var stop=site.at(0,0,43);
        var visitor=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(15,50),"RoadTester"));
        visitor.moveTo(x+.5,65,z+.5,0,0);w.addNewPlayer(visitor);
        try{
            for(int a=-12;a<=12;a++)for(int b=-9;b<=9;b++){
                var p=stop.offset(a,0,b);w.getChunkAt(p);
                f.ledger.growth(Ledger.chunk(p.getX()>>4,p.getZ()>>4));
                w.setBlock(p,Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            }
            ok(f.dominion.owner(stop.getX(),z)==1&&f.dominion.owner(stop.getX()+1,z)==-1,"boundary at road end");
            for(int i=0;i<3;i++)f.causeway.build(road);
            ok(road.lane==42&&road.roadHold==Expanse.PRIVATE&&w.getBlockState(stop).is(Blocks.GRASS_BLOCK),
                "road stops before foreign column "+road.lane+"/"+road.roadHold);
            ok(f.sim.transfer(3,1,0),"secure road");f.reserve();
            new Causeway(f).build(road);
            ok(road.lane==43&&!w.getBlockState(stop).is(Blocks.GRASS_BLOCK),"real road resumes after transfer");
        }finally{w.removePlayerImmediately(visitor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
    }
    private static void posts(ServerLevel w)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);var field=Watch.class.getDeclaredField("live");field.setAccessible(true);
        watch.chart.sites=List.of(new Site(0,0,-2200,64,0,0),new Site(3,0,0,64,0,0,2,true));
        var data=new Ledger();var m=data.sim;m.continent=true;m.found(new Expanse.Founding(3,0,0,0,1,1));
        var f=watch.frontier=new Frontier(watch,w,data);field.set(null,watch);watch.court.map.sites.clear();watch.court.map.registerSites();
        var t=new Expanse.Town(0,true);
        t.id=1;t.x=t.ax=740;t.z=t.az=738;t.y=63;t.base=64;t.stage=6;t.surveyed=t.claimed=true;
        t.azimuth=3;t.residents=10;t.order=95;t.name="Fort";t.paint=t.occupier;t.seal=42;
        m.towns.add(t);
        var site=Charter.base(t);var plan=Charter.plan(t);
        for(int dx=-48;dx<=48;dx+=16)for(int dz=-48;dz<=48;dz+=16)w.getChunkAt(site.at(dx,1,dz));
        for(int x=-32;x<32;x++)for(int z=-32;z<32;z++)w.setBlock(site.at(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
        for(int rank=1;rank<=6;rank++){
            for(var task:plan.phases.get(rank)){
                var pos=site.at(task.x(),task.y(),task.z());
                ok(f.works.place(t,task,pos)>=0,"blocked "+rank+" "+pos+" "+t.reason);
            }
            t.made=rank;
        }
        var valid=Frontier.class.getDeclaredMethod("localPost",Expanse.Town.class,Charter.class,Site.class,Blueprint.Post.class,BlockPos.class,BlockPos.class);valid.setAccessible(true);
        for(int owner:new int[]{0,3,0}){
            t.occupier=owner;t.paint=-2;f.works.recolor(t,plan);
            int n=0;
            for(var post:plan.posts){
                var s=post.station();
                var a=site.at(s.x(),s.floor()+1,s.z());var b=site.at(s.toX(),s.floor()+1,s.toZ());
                if((Boolean)valid.invoke(f,t,plan,site,s,a,b))n++;
            }
            ok(n==5,"partial guard posts, current ruler "+owner+" count "+n);
        }
        System.out.println("CHECK five partial outpost slots follow both exchanged colours");
        var seat=watch.chart.sites.get(0);
        var guest=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(15,88),"Scout"));
        var at=seat.waypoint();
        for(int x=-19;x<=19;x++)for(int z=-19;z<=19;z++)w.setBlock(at.offset(x,0,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
        guest.moveTo(seat.x()+.5,66,seat.z()+.5,0,0);w.addNewPlayer(guest);
        try{
            var r=m.realms[3];
            ok(m.diplomacy.declare(m,m.diplomacy.preview(m,3))==Diplomacy.Result.OK,"war");
            int men=r.men,food=r.grain;
            for(int i=0;i<3;i++){watch.postBudget=3;f.capitals.rally(seat);}
            ok(f.capitals.strength(3)==Army.PALACE&&watch.active.size()==Army.PALACE&&
                watch.active.values().stream().allMatch(h->h.house()==3&&h.slot>=0&&h.slot<Army.PALACE),
                "real reserve posts "+watch.active.size());
            ok(Provision.dutyRation(watch,watch.active.get(0))&&r.grain==food-1,"one real ration");
            f.capitals.loss(3,0);f.capitals.loss(3,0);
            ok(m.postDown(3,0)&&r.men==men-1&&f.capitals.strength(3)==Army.PALACE-1,"one loss");
            r.men=2;
            ok(f.capitals.strength(3)==2,"personnel cap");
            System.out.println("CHECK wilderness defence: eight real seats, bounded roster, paid rations, single casualty");
        }finally{
            w.removePlayerImmediately(guest,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            watch.active.values().forEach(Human::discard);
        }
    }
}
