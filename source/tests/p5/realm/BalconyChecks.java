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
            ok(meter.calls>0&&meter.calls==t.watch.streets.paths-requests&&meter.calls<32,"searches accounted for");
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
        for(var p:water)ok(t.w.isEmptyBlock(p),"water sample");
        try{
            for(var p:water)t.w.setBlock(p,Blocks.WATER.defaultBlockState(),2);
            for(boolean busy:new boolean[]{true,false}){
                reset(t,h,start);
                long now=t.w.getGameTime()+1;var data=(ServerLevelData)t.w.getLevelData();data.setGameTime(now);
                var waypoint=new HaulPath(t.w,start,depot).next(start);
                ok(!waypoint.equals(depot)&&Life.assign(h,depot,140),"crossing and real assignment");
                if(busy)ok(streets.reserve(visitor,door,now),"door in use");
                else for(int i=1;i<MarketLife.RULES.pathBudget();i++)ok(streets.permit(now),"reserve budget");
                ok(!streets.haul(t.watch,h,depot,.76,false)&&h.day.haul.next(start).equals(waypoint),
                    "temporary failure must retain the crossing");
                streets.release(visitor);now+=60;data.setGameTime(now);
                if(!busy){
                    for(int i=0;i<MarketLife.RULES.pathBudget();i++)ok(streets.permit(now),"saturate next leg");
                    long retry=h.day.routeAt;
                    ok(!streets.haul(t.watch,h,depot,.76,false)&&h.day.haul.pendingExit&&h.day.routeAt==retry,
                        "keep the pending exit without adding a cooldown");
                    now++;data.setGameTime(now);
                }
                ok(streets.haul(t.watch,h,depot,.76,false)&&streets.free(visitor,door,now)&&
                    h.day.haul.next(start).equals(waypoint),"retry exit without reserving the passage or consuming a crossing");
            }
        }finally{
            visitor.discard();
            for(var p:water)t.w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
    // A dead-end upper gallery points toward the goal. The only way out
    // starts in the opposite direction and doubles back below the gallery.
    private static void twoLegs(ForgeCheck t,Human h,BlockPos rail)throws Exception{
        var w=t.w;var old=t.watch.chart.sites;
        var door=rail.offset(-7,58,6);var top=door.north(8).above(6);
        var end=top.east(15);var goal=door.east(76);
        var city=new Site(5,0,0,0,0,1,1,true);
        var marker=CityPlan.of(city).points.stream().filter(p->p.kind().equals("door")&&p.phase()==0)
            .findFirst().orElseThrow();
        var base=door.subtract(marker.feet(city));
        t.watch.chart.sites=List.of(new Site(5,0,base.getX(),base.getY(),base.getZ(),1,1,true));
        var blocks=new HashSet<BlockPos>();
        var placed=new ArrayList<BlockPos>();
        try{
            for(int i=0;i<=15;i++)blocks.add(top.east(i).below());
            for(int i=0;i<=8;i++)blocks.add(door.north(2).west(i).below());
            blocks.add(door.north().west(8).below());
            for(int i=-8;i<=76;i++)blocks.add(door.east(i).below());
            for(var p:blocks){
                ok(w.isEmptyBlock(p),"new test corridor");
                ok(w.setBlock(p,Blocks.STONE.defaultBlockState(),2),"place test floor");placed.add(p);
            }
            for(int i=0;i<6;i++){
                var stair=door.north(i+2).above(i);
                ok(w.isEmptyBlock(stair),"open stair");
                ok(w.setBlock(stair,Blocks.STONE_STAIRS.defaultBlockState(),2),"place test step");placed.add(stair);
            }
            reset(t,h,top);var nav=h.getNavigation();
            var back=nav.createPath(goal,1,32);var down=nav.createPath(door,0,32);
            reset(t,h,end);var direct=nav.createPath(door,0,32);
            info("short gallery: main from landing="+back.getEndNode()+" direct door="+direct.canReach()+
                " landing to door="+down.canReach()+" full search="+Watch.loaded(w,end,72));
            ok(!direct.canReach()&&down.canReach()&&!back.canReach()&&back.getEndNode().x>top.getX()+4&&
                !Watch.loaded(w,end,72)&&!Watch.loaded(w,top,72)&&Watch.loaded(w,top,40),"the exit requires two short searches");
            ok(Life.assign(h,goal,1800),"gallery task");
            int initial=w.getChunkSource().getLoadedChunksCount(),calls=t.watch.streets.paths;
            boolean platform=false,street=false;
            var data=(ServerLevelData)w.getLevelData();
            for(int tick=0;tick<1300&&door.distToCenterSqr(h.position())>3;tick++){
                long now=w.getGameTime()+1;data.setGameTime(now);t.clock.setInt(w.getServer(),(int)now);
                var pos=h.position();w.tickNonPassenger(h);
                ok(pos.distanceToSqr(h.position())<4,"no jumps between gallery and gate");
                var leg=nav.getPath();
                if(leg==null)continue;
                if(leg.getTarget().equals(top))platform=true;
                if(platform&&leg.getTarget().equals(door))street=true;
            }
            info("short gallery route platform="+platform+" street="+street+" feet="+h.position()+
                " calls="+(t.watch.streets.paths-calls));
            ok(platform&&street&&door.distToCenterSqr(h.position())<=3,"follow landing with door, not gallery");
            ok(w.getChunkSource().getLoadedChunksCount()==initial,"no extra terrain for the second leg");
            // A landing at an elevated depot can itself be the handover
            // stand. A queued street leg must yield to the last fraction.
            var counter=top.east(2);
            ok(w.isEmptyBlock(counter)&&w.setBlock(counter,Mint.GRANARY.get().defaultBlockState(),2),"depot on upper gallery");
            placed.add(counter);
            reset(t,h,top);
            h.moveTo(top.getX()+.06,top.getY(),top.getZ()+.94,0,0);h.setOnGround(true);
            ok(Life.assign(h,counter,400)&&!Provision.arrived(w,h,counter),"upper depot just out of reach");
            var trip=h.day.haul=new HaulPath(w,end,counter);
            ok(top.equals(trip.descent(t.watch,end,32)),"survey reaches depot landing");
            trip.triedExit(true);
            ok(trip.pendingExit&&door.equals(trip.descent(t.watch,top,32)),"street leg queued");
            int used=t.watch.streets.paths;
            boolean moved=t.watch.streets.haul(t.watch,h,counter,.76,true);
            info("upper depot pending="+trip.pendingExit+" handoff="+h.day.handoff+" paths="+(t.watch.streets.paths-used));
            ok(moved&&counter.equals(h.day.handoff)&&!trip.pendingExit&&t.watch.streets.paths==used,
                "finish handover instead of returning to street level");
        }finally{
            reset(t,h,rail);t.watch.chart.sites=old;
            for(var p:placed)w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
    private static boolean handover(ForgeCheck t,Human h,BlockPos depot,BlockPos stand,Meter meter,String label)throws IllegalAccessException{
        var w=t.w;
        long begin=w.getGameTime();
        int requests=t.watch.streets.paths,calls=meter.calls;
        var data=(ServerLevelData)w.getLevelData();
        for(int i=0;i<240&&!Provision.arrived(w,h,depot);i++){
            long now=w.getGameTime()+1;data.setGameTime(now);t.clock.setInt(w.getServer(),(int)now);
            w.tickNonPassenger(h);
        }
        info("final fraction of depot approach="+h.position()+" reached="+Provision.arrived(w,h,depot)+
            " "+label+" ticks="+(w.getGameTime()-begin)+" searches="+(t.watch.streets.paths-requests)+" measured="+(meter.calls-calls));
        return Provision.arrived(w,h,depot)&&BlockPos.containing(h.getX(),h.getY()+.5,h.getZ()).equals(stand)
            &&w.getGameTime()-begin<15&&requests==t.watch.streets.paths&&meter.calls==calls;
    }
    private static void boundary(ForgeCheck t,Human h,BlockPos rail,Meter meter)throws Exception{
        var w=t.w;var start=rail.offset(-25,76,0);var depot=start.east(8);
        var plots=new HashSet<BlockPos>();
        for(int n=0;n<=3;n++)plots.add(start.north(n).below());
        for(int n=1;n<=8;n++)plots.add(start.north(3).east(n).below());
        plots.add(depot.north(2).below());plots.add(depot.west(2).below());plots.add(depot.below());
        for(var pos:plots)ok(w.isEmptyBlock(pos),"clear for boundary test");
        ok(w.isEmptyBlock(depot)&&Watch.loaded(w,start,32)&&!Watch.loaded(w,start,40),"short local border");
        int chunks=w.getChunkSource().getLoadedChunksCount();
        try{
            for(var pos:plots)w.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
            w.setBlock(depot,Mint.GRANARY.get().defaultBlockState(),2);
            reset(t,h,start);
            var nav=h.getNavigation();
            var first=nav.createPath(depot.west(2),0,24);
            var second=nav.createPath(depot.north(2),0,24);
            ok(first!=null&&!first.canReach()&&second!=null&&second.canReach(),"nearest island vs connected approach");
            var route=Provision.approach(w,h,depot,t.watch.streets);
            info("boundary: selected="+(route==null?null:route.getTarget())+" reachable="+(route!=null&&route.canReach()));
            ok(route!=null&&route.canReach()&&route.getTarget().equals(depot.north(2)),"choose the reachable depot stand");
            int calls=t.watch.streets.paths;
            ok(!t.watch.streets.walk(t.watch,h,start.north(),.76,0)&&t.watch.streets.paths==calls,
                "reject an unloaded street search before spending a request");
            var voidPoint=depot.above(8);
            ok(Provision.approach(w,h,voidPoint,t.watch.streets)==null&&t.watch.streets.paths==calls,
                "no path budget spent on an empty candidate set");
            // Vanilla may finish inside the right cell but just outside the
            // handover radius. The adjacent gate behind the shelf is cut off.
            var gate=depot.south().below();
            ok(w.isEmptyBlock(gate),"isolated counter");
            w.setBlock(gate,Blocks.STONE.defaultBlockState(),2);plots.add(gate);
            var failures=new ArrayList<String>();
            var platform=depot.north(2);
            ok(plots.contains(platform.below())&&plots.contains(platform.north().below()),"tracked ground under both cells");
            ok(w.isEmptyBlock(platform)&&w.isEmptyBlock(platform.north()),"clear for raised counter");
            plots.add(platform);plots.add(platform.north());
            for(var base:List.of(Blocks.DIRT_PATH,Blocks.FARMLAND,Blocks.STONE))for(int height=0;height<=1;height++){
                var stand=platform.above(height);
                if(height==0){
                    w.setBlock(platform,Blocks.AIR.defaultBlockState(),2);
                    w.setBlock(platform.north(),Blocks.AIR.defaultBlockState(),2);
                }
                w.setBlock(stand.below(),base.defaultBlockState(),2);
                for(boolean edge:new boolean[]{false,true}){
                    if(edge&&base==Blocks.STONE)continue;
                    // Enter from the north by normal collision-resolved motion.
                    // With a stone behind, the rear of the box still rests on it.
                    var rear=stand.north();
                    w.setBlock(rear.below(),(edge?Blocks.STONE:base).defaultBlockState(),2);
                    reset(t,h,rear);
                    double y=WalkNodeEvaluator.getFloorLevel(w,rear);
                    h.moveTo(rear.getX()+.94,y,rear.getZ()+.5,0,0);h.setOnGround(true);
                    h.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(0,-.08,.56));
                    ok(h.getY()==y&&h.onGround()&&h.blockPosition().equals(edge||base==Blocks.STONE?stand:stand.below())
                        &&w.noCollision(h,h.getBoundingBox()),"actual support height and unobstructed start");
                    ok(Provision.gate(w,h,depot)!=null&&Granary.visible(w,h,depot)&&
                        !Provision.arrived(w,h,depot)&&Life.assign(h,depot,400),"visible stand outside physical reach");
                    var label="base="+base+" height="+height+" fullRear="+edge;
                    if(!handover(t,h,depot,stand,meter,label))failures.add(label);
                }
            }
            ok(failures.isEmpty(),"step into final handover range without a self-path: "+failures);
            // On a path beside a counter, distance may already be adequate
            // but its contents can hide the depot from just one corner.
            var diagonal=depot.west().north();
            for(var pos:List.of(diagonal.below(),depot.west(),depot.west().above())){
                ok(w.isEmptyBlock(pos),"clear for sight test");plots.add(pos);
            }
            w.setBlock(diagonal.below(),Blocks.DIRT_PATH.defaultBlockState(),2);
            w.setBlock(depot.west(),Blocks.STONE.defaultBlockState(),2);
            w.setBlock(depot.west().above(),Blocks.CAKE.defaultBlockState(),2);
            reset(t,h,diagonal);
            var middle=h.getEyePosition();
            h.moveTo(diagonal.getX()+.08,h.getY(),diagonal.getZ()+.68,0,0);h.setOnGround(true);
            ok(depot.distToCenterSqr(h.position())<6.25&&!Provision.arrived(w,h,depot)&&
                Granary.visible(w,h,middle,depot),"only the edge of the path is screened");
            var other=Provision.approach(w,h,depot,t.watch.streets);
            ok(other==null||!other.canReach()||!other.getTarget().equals(diagonal),"never route to the current path cell");
            ok(Life.assign(h,depot,400),"sight test assignment");
            ok(handover(t,h,depot,diagonal,meter,"screened path corner"),"walk within the cell until the depot is visible");
            reset(t,h,diagonal);
            h.moveTo(diagonal.getX()+.08,h.getY(),diagonal.getZ()+.68,67,0);h.setOnGround(true);
            var inward=net.minecraft.world.phys.Vec3.atBottomCenterOf(diagonal).subtract(h.position()).normalize();
            ok(h.getLookAngle().dot(inward)<-.95,"look away from the centre of the depot stand");
            ok(!Provision.arrived(w,h,depot)&&Life.assign(h,depot,400),"same corner facing away");
            ok(handover(t,h,depot,diagonal,meter,"turned corner"),"do not wait for another routine decision");
            ok(h.day.centering>0&&depot.equals(h.day.handoff),"release while still approaching");
            Life.release(h);
            ok(h.day.centering==0&&h.day.handoff==null,"release stops depot adjustment");
            h.moveTo(diagonal.getX()+.08,h.getY(),diagonal.getZ()+.68,0,0);h.setOnGround(true);
            ok(!Provision.arrived(w,h,depot)&&Provision.center(w,h,depot),"same path stand is usable before hazards");
            ok(w.isEmptyBlock(diagonal)&&w.isEmptyBlock(diagonal.above()),"clear feet and head for hazard check");
            for(var p:List.of(diagonal,diagonal.above())){
                // Fire needs adjacent fuel to stay in a non-solid path cell.
                ok(w.isEmptyBlock(p.north()),"clear space for fuel");
                plots.add(p);plots.add(p.north());
                w.setBlock(p.north(),Blocks.OAK_PLANKS.defaultBlockState(),2);
                ok(Provision.center(w,h,depot),"clear approach beside the wood");
                for(var hazard:List.of(Blocks.WATER,Blocks.FIRE,Blocks.POWDER_SNOW,Blocks.SWEET_BERRY_BUSH,Blocks.TRIPWIRE)){
                    w.setBlock(p,hazard.defaultBlockState(),2);
                    ok(w.getBlockState(p).is(hazard),"place "+hazard+" at "+p);
                    ok(!Provision.center(w,h,depot),"reject unsafe path stand "+hazard+" at "+p);
                    w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
                }
            }
            ok(w.getChunkSource().getLoadedChunksCount()==chunks,"no terrain pull on a short multi-stand search");
        }finally{
            reset(t,h,rail);w.setBlock(depot,Blocks.AIR.defaultBlockState(),2);
            for(var pos:plots)w.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
    }
    private static void pocket(ForgeCheck t,Human h,BlockPos rail,boolean edge)throws Exception{
        var w=t.w;var streets=t.watch.streets;
        var plan=new Building(Works.Kind.GRANARY,edge?rail.offset(-25,100,-6):rail.above(100),0,false);
        var entry=plan.stand.north();
        ok(Watch.loaded(w,entry,9)&&Watch.loaded(w,entry,40)!=edge,"shelf at the expected loading margin");
        var cell=new net.minecraft.world.phys.AABB(entry);
        var places=List.of(entry.below(),plan.stand.below());
        for(var p:places)ok(w.isEmptyBlock(p),"empty temporary test shelf");
        var data=(ServerLevelData)w.getLevelData();
        var bad=new ArrayList<String>();
        try{
            for(var block:List.of(Blocks.STONE,Blocks.DIRT_PATH))for(double offset:new double[]{0,.501,.58,.74}){
                if(edge&&offset==0)continue; // A whole step requires a path.
                for(var p:places)w.setBlock(p,block.defaultBlockState(),2);
                reset(t,h,entry);
                h.moveTo(entry.getX()+.5,h.getY(),entry.getZ()+.5+offset,offset==.501?180:0,0);h.setOnGround(true);
                ok(Life.assign(h,plan.stand,400)&&h.getBoundingBox().intersects(cell),"worker in the only blocked cell");
                int ticks=0,searches=streets.paths;
                while(ticks<240&&h.getBoundingBox().intersects(cell)){
                    long now=w.getGameTime()+1;data.setGameTime(now);t.clock.setInt(w.getServer(),(int)now);
                    if(ticks%40==0&&h.getNavigation().isDone())streets.clearStep(t.watch,h,plan,cell);
                    w.tickNonPassenger(h);ticks++;
                }
                info("pocket "+block+" from="+offset+" ticks="+ticks+" edge="+edge+" paths="+(streets.paths-searches)+" tail="+(h.getBoundingBox().minZ-cell.maxZ));
                if(h.getBoundingBox().intersects(cell)||offset>.5&&(ticks>=40||streets.paths!=searches))bad.add(block+"/"+offset);
                Life.release(h);
                ok(h.day.centering==0,"release cancels the remaining fraction of the step");
            }
            ok(bad.isEmpty(),"clear the footprint with just one level stand: "+bad);
            // Start at the same edge before BUILD is selected, or while
            // resting or eating. A short adjustment must not consume a meal.
            for(var act:List.of(Temper.Act.WALK,Temper.Act.WORK,Temper.Act.REST,Temper.Act.EAT)){
                reset(t,h,entry);
                h.moveTo(entry.getX()+.5,h.getY(),entry.getZ()+1.001,180,0);h.setOnGround(true);
                h.day.set(t.watch,h,act,w.getGameTime());
                h.day.next=w.getGameTime()+15;
                boolean meal=act==Temper.Act.EAT;
                var bread=net.minecraft.world.item.Items.BREAD;
                int stock=h.getInventory().countItem(bread);
                if(meal){
                    if(stock==0)ok(h.getInventory().addItem(new net.minecraft.world.item.ItemStack(bread)).isEmpty(),"meal fixture");
                    h.day.askAfter=0;h.day.next=w.getGameTime()+1;h.day.eating=1;
                }
                boolean resting=act==Temper.Act.REST||act==Temper.Act.EAT;
                ok(Life.assign(h,plan.stand,400)&&h.getBoundingBox().intersects(cell),"fresh edge assignment");
                int searches=streets.paths,ticks=0;
                streets.clearStep(t.watch,h,plan,cell);
                while(ticks<15&&h.getBoundingBox().intersects(cell)){
                    long now=w.getGameTime()+1;data.setGameTime(now);t.clock.setInt(w.getServer(),(int)now);
                    w.tickNonPassenger(h);ticks++;
                }
                info("clearance from="+act+" ticks="+ticks+" action="+h.day.action+" edge="+edge);
                ok(!h.getBoundingBox().intersects(cell)&&streets.paths==searches,"one local step from "+act);
                ok(h.day.action==(resting?act:Temper.Act.BUILD),"preserve rest or the new assignment");
                ok(h.day.centering>0&&plan.stand.equals(h.day.spot),"occupied spot with a step in progress");
                Life.release(h);
                ok(h.day.centering==0&&h.day.spot==null&&h.day.eating==(meal?2:0),
                    "release immediately without consuming a meal");
                if(meal){
                    ok(h.getInventory().countItem(bread)==Math.max(stock,1),"no extra meal during clearance");
                    if(stock==0)h.getInventory().removeItemType(bread,1);
                }
            }
        }finally{
            h.day.set(t.watch,h,Temper.Act.BUILD,w.getGameTime());
            reset(t,h,rail);
            for(var p:places)w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
    static void run(ForgeCheck t,Human h,Works.Draft d,BlockPos start,BlockPos depot)throws Exception{
        var field=Arrays.stream(PathNavigation.class.getDeclaredFields()).filter(x->x.getType()==PathFinder.class)
            .findFirst().orElseThrow();field.setAccessible(true);
        var counter=new Meter((PathFinder)field.get(h.getNavigation()));field.set(h.getNavigation(),counter);
        var original=t.f;
        var pads=new ArrayList<BlockPos>();
        try{
            boundary(t,h,start,counter);
            pocket(t,h,start,true);
            twoLegs(t,h,start);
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
            pocket(t,h,start,false);
        }finally{
            reset(t,h,start);field.set(h.getNavigation(),counter.original);
            t.watch.frontier=t.f=original;
            for(var p:pads)t.w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
}
