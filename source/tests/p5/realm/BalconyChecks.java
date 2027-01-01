package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.*;
import net.minecraft.world.level.storage.ServerLevelData;
import static realm.kingdoms.ForgeCheck.*;

/** Additional dispatches in the disposable copy of the Jadeport terrain.
 * The signed job in JobRoute still runs from pickup to final inspection. */
final class BalconyChecks {
    // Count actual searches, including multi-target granary approaches.
    private static final class Meter extends PathFinder {
        final PathFinder original;
        int calls;
        Meter(PathFinder original){super(new MarketLife.Walker(),512);this.original=original;}
        @Override public Path findPath(PathNavigationRegion region,Mob mob,Set<BlockPos> goals,float range,int accuracy,float scale){
            calls++;return original.findPath(region,mob,goals,range,accuracy,scale);
        }
    }
    private static void reset(ForgeCheck t,Human h,BlockPos start){
        Life.release(h);t.watch.streets.release(h);
        h.getNavigation().stop();h.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        h.moveTo(start.getX()+.5,WalkNodeEvaluator.getFloorLevel(t.w,start),start.getZ()+.5,0,0);
        h.setOnGround(true);h.day.routeAt=0;
    }
    private static void fetch(ForgeCheck t,Human h,Works.Draft d,BlockPos start,BlockPos depot,
                              Meter meter,boolean narrow,boolean obstruct)throws Exception{
        var w=t.w;var data=(ServerLevelData)w.getLevelData();
        reset(t,h,start);t.newRealm();
        var previous=w.getBlockState(depot);
        if(!previous.is(Mint.GRANARY.get())){
            ok(previous.isAir(),"clear depot fixture "+depot);
            w.setBlock(depot,Mint.GRANARY.get().defaultBlockState(),2);
        }
        var realm=t.f.sim.realms[0];var works=t.f.buildings;
        realm.warehouse.add(t.f.sim.capital(0),depot.asLong());
        var door=new BlockPos(3616,64,6502);var before=w.getBlockState(door);
        int wood=realm.wood,stone=realm.stone;
        ok(works.sign(t.king,d)==Works.Reason.OK,"genuine dispatch");
        var o=works.book.orders.get(0);
        int requests=t.watch.streets.paths;
        meter.calls=0;
        if(obstruct)w.setBlock(door,Blocks.STONE.defaultBlockState(),2);
        if(narrow)ok(Watch.loaded(w,start,40)&&!Watch.loaded(w,start,72),"short search on first leg");
        int chunks=w.getChunkSource().getLoadedChunksCount(),tick=0;
        boolean expanded=false;
        try{
            while(o.phase==Works.Phase.RESERVED&&tick++<2200){
                if(narrow&&!expanded&&h.getY()<=65){
                    ok(w.getChunkSource().getLoadedChunksCount()==chunks,"no chunks requested to descend");
                    t.warm(d.anchor(),151);chunks=w.getChunkSource().getLoadedChunksCount();expanded=true;
                }
                if(obstruct&&tick==160)w.setBlock(door,before,2);
                long now=w.getGameTime()+1;data.setGameTime(now);t.clock.setInt(w.getServer(),(int)now);
                var pos=h.position();w.tickNonPassenger(h);works.step(now);
                ok(pos.distanceToSqr(h.position())<4&&o.crew.equals(List.of(h.getUUID())),"same carrier walks");
            }
            info("extra pickup="+depot+" ticks="+tick+" narrow="+narrow+" reopened="+obstruct+
                " actual searches="+meter.calls+" charged="+(t.watch.streets.paths-requests));
            ok(o.phase==Works.Phase.LOADED&&Provision.arrived(w,h,depot)&&(!narrow||expanded),"physical pickup");
            ok(realm.wood+o.wood==wood&&realm.stone+o.stone==stone&&o.wood==d.wood()&&o.stone==d.stone()&&
                realm.held(2)+realm.held(3)==0,"no second charge, no residual pledge");
            if(start.getY()-depot.getY()<3){
                int elapsed=0;boolean paused=false;
                while(o.phase==Works.Phase.LOADED&&elapsed++<3200){
                    long now=w.getGameTime()+1;data.setGameTime(now);t.clock.setInt(w.getServer(),(int)now);
                    var pos=h.position();w.tickNonPassenger(h);works.step(now);
                    ok(pos.distanceToSqr(h.position())<4&&o.crew.equals(List.of(h.getUUID())),"walk high return");
                    if(!paused&&elapsed>120&&o.phase==Works.Phase.LOADED&&!h.getNavigation().isDone()&&
                        h.onGround()&&Streets.floor(w,h.blockPosition())&&pos.distanceToSqr(h.position())>.0025){
                        var stop=h.position();
                        ok(works.pause(o,true)==Works.Reason.OK&&h.getNavigation().isDone(),"stop mid-leg");
                        for(int i=0;i<180;i++){
                            data.setGameTime(++now);t.clock.setInt(w.getServer(),(int)now);
                            w.tickNonPassenger(h);works.step(now);
                            ok(h.position().distanceToSqr(stop)<1&&o.crew.equals(List.of(h.getUUID()))&&
                                o.wood==d.wood()&&o.stone==d.stone(),"stay with cargo while paused");
                        }
                        ok(h.person.sentUntil>now&&works.pause(o,false)==Works.Reason.OK,"resume same carrier");
                        paused=true;
                    }
                }
                info("elevated return ticks="+elapsed+" phase="+o.phase+" feet="+h.position());
                ok(paused&&o.phase==Works.Phase.WORKING&&o.cursor==0&&o.wood==d.wood()&&o.stone==d.stone()&&
                    o.plan().stand.distToCenterSqr(h.position())<=10,"entire consignment returned from the elevated depot");
            }
            ok(meter.calls>0&&meter.calls<=t.watch.streets.paths-requests&&meter.calls<32,"searches accounted for");
            ok(w.getChunkSource().getLoadedChunksCount()==chunks,"loaded corridor only");
        }finally{
            if(obstruct)w.setBlock(door,before,2);
            if(!previous.is(Mint.GRANARY.get()))w.setBlock(depot,previous,2);
        }
    }
    private static void contention(ForgeCheck t,Human h,BlockPos start,BlockPos depot)throws Exception{
        var streets=t.watch.streets;var visitor=Human.create(t.w);
        var door=new BlockPos(3616,64,6502);
        var water=List.of(start.offset(9,-7,-12),start.offset(14,-7,-18));
        var permit=Streets.class.getDeclaredMethod("permit",long.class);permit.setAccessible(true);
        try{
            for(var p:water){
                ok(t.w.isEmptyBlock(p),"water sample");t.w.setBlock(p,Blocks.WATER.defaultBlockState(),2);
            }
            for(boolean busy:new boolean[]{true,false}){
                reset(t,h,start);
                long now=t.w.getGameTime()+1;var data=(ServerLevelData)t.w.getLevelData();data.setGameTime(now);
                var waypoint=new HaulPath(t.w,start,depot).next(start);
                ok(!waypoint.equals(depot)&&Life.assign(h,depot,140),"crossing and real assignment");
                if(busy)ok(streets.reserve(visitor,door,now),"door in use");
                else for(int i=1;i<MarketLife.RULES.pathBudget();i++)ok((boolean)permit.invoke(streets,now),"reserve budget");
                ok(!streets.haul(t.watch,h,depot,.76,false)&&h.day.haul.next(start).equals(waypoint),
                    "temporary failure must retain the crossing");
                streets.release(visitor);data.setGameTime(now+60);
                ok(streets.haul(t.watch,h,depot,.76,false)&&streets.free(visitor,door,now+60)&&
                    h.day.haul.next(start).equals(waypoint),"retry exit without reserving the passage or consuming a crossing");
            }
        }finally{
            visitor.discard();
            for(var p:water)t.w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
    static void run(ForgeCheck t,Human h,Works.Draft d,BlockPos start,BlockPos depot)throws Exception{
        var field=Arrays.stream(PathNavigation.class.getDeclaredFields()).filter(x->x.getType()==PathFinder.class)
            .findFirst().orElseThrow();field.setAccessible(true);
        var counter=new Meter((PathFinder)field.get(h.getNavigation()));field.set(h.getNavigation(),counter);
        var original=t.f;
        var pads=new ArrayList<BlockPos>();
        try{
            fetch(t,h,d,start,depot,counter,true,false);
            fetch(t,h,d,start,depot,counter,false,true);
            fetch(t,h,d,start,new BlockPos(3625,64,6484),counter,false,false);
            fetch(t,h,d,start,new BlockPos(3636,64,6481),counter,false,false);
            var high=new BlockPos(3649,69,6478);
            for(int z=-2;z<=6;z++)for(int x=-2;x<=2;x++){
                int height=z<=1?4:6-z;
                for(int y=0;y<=height;y++){
                    var p=high.offset(x,y-5,z);
                    ok(t.w.isEmptyBlock(p),"temporary platform");
                    var block=z>=2&&y==height?Blocks.STONE_STAIRS:Blocks.STONE;
                    t.w.setBlock(p,block.defaultBlockState(),2);pads.add(p);
                }
            }
            fetch(t,h,d,start,high,counter,false,false);
            contention(t,h,start,depot);
        }finally{
            reset(t,h,start);field.set(h.getNavigation(),counter.original);
            t.watch.frontier=t.f=original;
            for(var p:pads)t.w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
}
