package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.*;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.storage.ServerLevelData;
import static realm.kingdoms.ForgeCheck.*;

/** Replay one worker on the recorded terrain, starting from the saved
 * position. The input is a closed test world. No original entities or
 * inventory are loaded. Both the carrier and their work are ticked. */
final class JobRoute {
    static void run(ForgeCheck t,Path folder)throws Exception{
        var w=t.w;
        var records=NbtIo.readCompressed(folder.resolve(Ledger.KEY+".dat").toFile()).getCompound("data");
        var prior=Works.Register.read(records);
        var old=prior.orders.get(prior.orders.size()-1);var d=old.draft();
        ok(old.site==0&&old.phase==Works.Phase.RESERVED&&old.crew.size()==1,"a reserved one-person job");
        var from=BlockPos.of(old.from);
        var census=NbtIo.readCompressed(folder.resolve("dragonkingdoms.dat").toFile()).getCompound("data");
        var people=BookIO.JSON.fromJson(BookIO.json(census.getByteArray("People"),1,"records","sequence"),People.class);
        people.rebuild();
        var who=people.get(old.crew.get(0));var start=BlockPos.of(who.position);
        var atlas=NbtIo.readCompressed(folder.resolve("plan.dat").toFile());
        var rows=atlas.getIntArray("Sites");var places=new ArrayList<Site>();
        for(int i=0;i<rows.length;i+=7)places.add(new Site(rows[i],rows[i+1],rows[i+2],rows[i+3],rows[i+4],rows[i+5],
            rows[i+6],(atlas.getLong("Districts")&(1L<<(rows[i]*3+rows[i+1])))!=0));
        t.watch.chart.sites=List.copyOf(places);t.newRealm();
        var f=t.f;int home=f.sim.capital(0);var r=f.sim.realms[0];
        ok(who.site==home&&start.distSqr(d.anchor())<170*170&&from.distSqr(d.anchor())<=144*144,"district bounds");
        boolean balcony=Files.exists(folder.resolve("balcony"));
        if(balcony){
            ok(start.equals(new BlockPos(3625,71,6499))&&d.anchor().equals(new BlockPos(3592,66,6553))&&
                from.equals(new BlockPos(3659,64,6457)),"expected the recorded Jadeport job");
            t.warm(start.offset(25,-5,11),82);
        }else t.warm(d.anchor(),151);
        var floor=w.getBlockState(start.below());
        boolean rail=floor.is(BlockTags.FENCES)||floor.is(BlockTags.WALLS);
        double y=WalkNodeEvaluator.getFloorLevel(w,start);
        ok(w.getBlockState(from).is(Mint.GRANARY.get())&&
            (Watch.clear(w,start)||rail&&y==start.getY()+.5),"preserved depot and worker floor "+start);
        r.warehouse.add(home,from.asLong());
        var guest=d.anchor().south(6);
        t.king.moveTo(guest.getX()+.5,guest.getY(),guest.getZ()+.5,0,0);
        var manager=Arrays.stream(w.getClass().getDeclaredFields()).filter(a->a.getType()==PersistentEntitySectionManager.class)
            .findFirst().orElseThrow();
        manager.setAccessible(true);
        var em=(PersistentEntitySectionManager<?>)manager.get(w);
        var at=new ChunkPos(d.anchor());
        for(int x=at.x-10;x<=at.x+10;x++)for(int z=at.z-10;z<=at.z+10;z++)em.updateChunkStatus(new ChunkPos(x,z),Visibility.TICKING);
        var h=Human.create(w);
        h.setUUID(who.id);h.moveTo(start.getX()+.5,y,start.getZ()+.5,0,0);
        ok(w.noCollision(h),"worker fits the saved floor");
        ok(w.addFreshEntity(h),"new isolated carrier");
        var citizen=t.watch.book.people.register(h.getUUID(),"fixture/worker",home,w.getGameTime());
        ok(citizen!=null&&Life.join(t.watch,h),"worker assignment");
        h.setOnGround(true);
        if(balcony)BalconyChecks.run(t,h,d,start,from);
        var works=f.buildings;var check=works.validate(t.king,d);
        if(rail){
            var point=new HaulPath(w,start,from).descent(t.watch,start,32);
            ok(point!=null&&point.getY()>=start.getY()-1,"short search: first reach the stair landing");
            var leg=h.getNavigation().createPath(point,0,32);
            ok(leg!=null&&leg.canReach()&&leg.getNodeCount()>1,"real short path to the stair landing");
            h.getNavigation().stop();
        }
        int wood=r.wood,stone=r.stone;
        ok(check.ok()&&works.sign(t.king,d)==Works.Reason.OK,"real permission "+check);
        var o=works.book.orders.get(0);
        int loaded=w.getChunkSource().getLoadedChunksCount();
        int requests=t.watch.streets.paths;
        int pickup=0,arrival=0;boolean fetching=false,delivery=false,recorded=false;
        long[] times=new long[7200];
        long maximum=0;int peak=0,count=0;
        for(int tick=1;tick<=times.length;tick++){
            var data=(ServerLevelData)w.getLevelData();long now=w.getGameTime()+1;
            data.setGameTime(now);t.clock.setInt(w.getServer(),(int)now);
            long then=System.nanoTime();
            var previous=h.position();
            w.tickNonPassenger(h);works.step(now);
            ok(h.position().distanceToSqr(previous)<4,"no teleport to the basement or depot");
            if(o.active())ok(o.crew.size()==1&&o.crew.get(0).equals(who.id),"original worker retained");
            long duration=System.nanoTime()-then;
            times[count++]=duration;
            if(duration>maximum){maximum=duration;peak=tick;}
            if(o.report(now)==Works.Reason.FETCHING)fetching=true;
            if(o.report(now)==Works.Reason.IN_TRANSIT)delivery=true;
            if(o.report(now)==Works.Reason.FETCHING||o.report(now)==Works.Reason.IN_TRANSIT)
                ok(!o.blocked(now)&&o.blocked(now+80),"motion must expire without another observed step");
            if(o.phase==Works.Phase.LOADED&&pickup==0){
                pickup=tick;ok(Provision.arrived(w,h,from)&&o.wood==d.wood()&&o.stone==d.stone(),"physical pickup");
            }
            if(o.phase==Works.Phase.WORKING&&arrival==0){
                arrival=tick;ok(o.plan().stand.distToCenterSqr(h.position())<=10,"reached site");
            }
            if(rail&&arrival!=0&&guest.equals(o.plan().stand))
                ok(!h.getBoundingBox().inflate(.2,0,.2).intersects(t.king.getBoundingBox()),"no push through the visitor");
            if(o.why==Works.Reason.ANIMAL&&!recorded){
                var part=o.plan().parts.get(o.cursor);
                info("pending cell="+part.pos()+" step="+part.state()+" worker="+h.position()+
                    " stand="+o.plan().stand+" guest="+t.king.position()+" overlapping="+
                    w.getEntities(h,new net.minecraft.world.phys.AABB(o.plan().stand)).stream()
                        .map(v->v.getType().toShortString()).toList());
                recorded=true;
            }
            if(tick%250==0||tick==1||tick==pickup||tick==arrival){
                var path=h.getNavigation().getPath();
                info("journey "+tick+" "+o.phase+"/"+o.why+" pos="+h.position()+" "+h.day.action+
                    " coarse="+h.day.coarse+" path="+(path==null?"none":path.getEndNode()+" done="+path.isDone()));
            }
            if(o.phase==Works.Phase.OPEN)break;
        }
        Arrays.sort(times,0,count);
        info("controlled worker sample ticks="+count+" p95us="+times[(count*95-1)/100]/1000+
            " p99us="+times[(count*99-1)/100]/1000+" peakTick="+peak);
        info("carrier depot="+from+" site="+d.anchor()+" pickup="+pickup+" arrival="+arrival+" parts="+o.cursor+
            " status="+o.why+" paths="+(t.watch.streets.paths-requests)+" tickMaxUs="+maximum/1000+
            " extraChunks="+(w.getChunkSource().getLoadedChunksCount()-loaded));
        ok(fetching&&delivery,"both stretches of real travel are distinguished from an obstruction");
        ok(pickup>0&&arrival>pickup&&o.phase==Works.Phase.OPEN&&works.plots.usable(o),"real delivery and acceptance");
        ok(r.wood==wood-d.wood()&&r.stone==stone-d.stone()&&r.held(2)+r.held(3)==0,"physical material conservation");
        ok(w.getChunkSource().getLoadedChunksCount()==loaded,"no extra chunks");
        ok(t.watch.streets.paths-requests<96,"bounded carrier path requests");
    }
}
