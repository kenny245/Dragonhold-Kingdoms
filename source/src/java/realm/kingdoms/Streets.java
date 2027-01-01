package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Local destinations for people who are actually present. No chunk tickets.
 * Only one visitor claims a standing place. Path requests are staggered. */
final class Streets {
    private record Stay(UUID id,long until){}
    private final Map<BlockPos,Stay> seats=new HashMap<>();
    private long tick;
    private int routes;
    int paths, denied;
    private static final int[][] SQUARES={
        {-20,23},{19,23},{11,34},{-11,34},{9,11},{-9,11},{0,2},{44,1},{-44,1},
        {-70,1},{70,1},{-35,57},{35,57},{10,75},{-10,75},{-53,83},{53,83},
        {-74,83},{74,83},{-115,81},{-97,116},{100,81},{105,104},{12,125},{-12,125},
        {-162,-19},{-120,-25},{112,-17},{137,-17},{-248,124},{-275,95},{-228,156}
    };
    void release(Human h){
        h.day.centering=0;h.day.handoff=null;
        var who=h.day.spot;
        if(who==null)return;
        var stay=seats.get(who);
        if(stay!=null&&stay.id.equals(h.getUUID()))seats.remove(who);
        h.day.spot=null;
    }
    boolean free(Human h,BlockPos pos,long now){
        var old=seats.get(pos);
        return old==null||old.until<=now||old.id.equals(h.getUUID());
    }
    boolean reserve(Human h,BlockPos pos,long now){
        if(!free(h,pos,now))return false;
        if(!pos.equals(h.day.spot))release(h);
        h.day.spot=pos.immutable();
        seats.put(h.day.spot,new Stay(h.getUUID(),now+180));
        return true;
    }
    // Street surveys follow the occupied storey, even on a rail or slab.
    // Only a recessed path/field puts the road surface inside the feet cell.
    static BlockPos streetCell(Watch w,Human h){
        var feet=h.blockPosition();
        if(h.getY()==feet.getY()||!Watch.loaded(w.world,feet,0))return feet;
        var block=w.world.getBlockState(feet);
        return block.is(Blocks.DIRT_PATH)||block.is(Blocks.FARMLAND)?feet.above():feet;
    }
    void yieldDoor(Watch w,Human h,long now){
        var at=streetCell(w,h);
        for(int i=0;i<8;i++){
            double angle=(i+Math.floorMod(h.getId(),8))*Math.PI/4;
            var next=at.offset((int)Math.round(Math.cos(angle)*3),0,(int)Math.round(Math.sin(angle)*3));
            if(!floor(w.world,next)||MarketLife.door(w,next)||!free(h,next,now))continue;
            h.day.routeAt=now;walk(w,h,next,.8,0);break;
        }
    }
    // A newly loaded mob can spend its first decision in the air. Vanilla
    // will reject both legs without searching. Preserve the budget and exit.
    private static boolean ready(Human h,long now){
        return !h.day.coarse&&now>=h.day.routeAt&&
            (!(h.getNavigation() instanceof Human.StreetNavigation nav)||nav.ready());
    }
    private Vec3 workStand(Watch w,Human h,BlockPos at,long now){
        if(!floor(w.world,at)||!free(h,at,now)||w.court.response.unsafe(at))return null;
        double y=net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel(w.world,at);
        return new Vec3(at.getX()+.5,y,at.getZ()+.5);
    }
    private Vec3 workPoint(Watch w,Human h,Building plan,AABB cell,BlockPos at,long now){
        var pos=workStand(w,h,at,now);
        if(pos==null||plan.stand.distToCenterSqr(pos)>Works.WORK_REACH_SQR)return null;
        var box=h.getBoundingBox().move(pos.subtract(h.position()));
        if(box.intersects(cell)||!w.world.noCollision(h,box)||
            !w.world.isUnobstructed(h,Shapes.create(box.inflate(.2,0,.2))))return null;
        return pos;
    }
    // The usual stand can be occupied by a spectator. Walk the builder
    // clear of the next block without changing the job or pushing the visitor.
    void clearStep(Watch w,Human h,Building plan,AABB cell){
        long now=w.world.getGameTime();
        if(!ready(h,now)||!Watch.loaded(w.world,h.blockPosition(),2))return;
        // A newly hired worker can already be in the footprint. Enter the
        // assignment before moving, or the next routine change cancels it.
        switch(h.day.action){
            case WALK,WORK -> h.day.set(w,h,Temper.Act.BUILD,now);
            case BUILD,REST,EAT -> {}
            default -> {return;}
        }
        var front=plan.origin.rotation().rotate(Direction.SOUTH);
        var nav=h.getNavigation();
        var origin=Provision.standingCell(h);
        // The worker may already be in the only free cell, with just
        // the edge of their box overlapping the next construction block.
        var here=workPoint(w,h,plan,cell,origin,now);
        if(here!=null&&Provision.moveWithin(w.world,h,here,.76)){
            nav.stop();reserve(h,origin,now);
            h.day.handoff=null;h.day.centering=8;
            h.day.stepDirection=0;h.day.routeAt=now+20;return;
        }
        // A resting or eating worker can make room in place, without
        // abandoning a meal or starting a new route.
        if(h.day.action!=Temper.Act.BUILD||!Watch.loaded(w.world,h.blockPosition(),40))return;
        // One cardinal step, including the one-block dip allowed by the
        // blueprint. Never route through a spectator to reach a free cell.
        var sides=new Direction[]{front,front.getClockWise(),front.getCounterClockWise(),front.getOpposite()};
        for(int i=0;i<sides.length;i++){
            int index=(h.day.stepDirection+i)%sides.length;
            var next=origin.relative(sides[index]);
            for(int dy:new int[]{0,-1,1}){
                var at=next.above(dy);
                if(workPoint(w,h,plan,cell,at,now)==null)continue;
                // Even with one request left per slice, do not keep
                // spending it on the first unreachable neighbour.
                if(!permit(now)){h.day.stepDirection=index;return;}
                var step=nav.createPath(at,0,32);
                if(step==null||!step.canReach()||step.getNodeCount()>2)continue;
                // Discard an identical finished path only when its replacement is ready.
                nav.stop();
                if(!nav.moveTo(step,.76))continue;
                h.day.stepDirection=0;
                reserve(h,at,now);h.day.routeAt=now+20;return;
            }
        }
    }
    // MoveControl consumes a request in one tick. Finish only the remaining
    // fraction of a cell, with a fresh sweep each tick and no path request.
    boolean finishStep(Watch w,Human h,long now){
        if(h.day.coarse||!h.getNavigation().isDone())return false;
        var depot=h.day.handoff;
        if(depot!=null)return h.day.action==Temper.Act.BUILD&&h.person.assigned==depot.asLong()&&
            !Provision.arrived(w.world,h,depot)&&Provision.center(w.world,h,depot);
        if(h.day.action!=Temper.Act.BUILD&&h.day.action!=Temper.Act.REST&&h.day.action!=Temper.Act.EAT)return false;
        var at=h.day.spot;
        if(at==null||!at.equals(Provision.standingCell(h)))return false;
        var point=workStand(w,h,at,now);
        return point!=null&&point.distanceToSqr(h.position())>.14*.14&&Provision.moveWithin(w.world,h,point,.76);
    }
    private boolean available(long now){
        if(now!=tick){
            routes=0;tick=now;
            if(now%80==0||seats.size()>512)seats.values().removeIf(s->s.until<now);
        }
        if(routes>=MarketLife.RULES.pathBudget()){denied++;return false;}
        return true;
    }
    boolean permit(long now){
        if(!available(now))return false;
        routes++;paths++;
        return true;
    }
    static boolean floor(ServerLevel world,BlockPos p){
        if(!Watch.loaded(world,p,1))return false;
        if(Watch.clear(world,p))return true;
        return world.getBlockState(p.below()).is(Blocks.DIRT_PATH)&&Watch.clearSpace(world,p);
    }
    static boolean escapeWall(ServerLevel world,Human person){
        BlockPos at=person.blockPosition(),best=null;
        double distance=Double.POSITIVE_INFINITY;
        for(int dy=-2;dy<=2;dy++)for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            int squared=dx*dx+dy*dy+dz*dz;
            if(squared>9)continue;
            var to=at.offset(dx,dy,dz);
            double x=to.getX()+.5,y=to.getY(),z=to.getZ()+.5;
            double d=person.distanceToSqr(x,y,z);
            if(d>=distance||d<.01||!floor(world,to)||!world.getWorldBorder().isWithinBounds(to))continue;
            var box=person.getBoundingBox().move(x-person.getX(),y-person.getY(),z-person.getZ());
            if(!world.noCollision(person,box)||!world.isUnobstructed(person,Shapes.create(box)))continue;
            best=to;distance=d;
        }
        if(best==null)return false;
        if(person.isSleeping())person.stopSleeping();
        person.getNavigation().stop();
        person.teleportTo(best.getX()+.5,best.getY(),best.getZ()+.5);
        return true;
    }
    /** The work position and home come from the character, not the nearest house. */
    static BlockPos address(Human h,boolean bed){
        long pos=bed?h.person.home:h.person.station;
        if(pos!=0)return BlockPos.of(pos);
        var key=bed?MemoryModuleType.HOME:MemoryModuleType.JOB_SITE;
        var at=h.getBrain().getMemory(key).orElse(null);
        return at!=null&&at.dimension()==h.level().dimension()?at.pos():null;
    }
    private static BlockPos plaza(Watch w,Human h,int salt){
        var origin=streetCell(w,h);
        int site=h.person.site;
        if(site==0&&w.marked&&Math.abs(origin.getY()-71)<4){
            for(int i=0;i<SQUARES.length;i++){
                var a=SQUARES[Math.floorMod(salt+i,SQUARES.length)];
                var p=new BlockPos(a[0],71,a[1]);
                double d=p.distSqr(origin);
                if(d>36&&d<=38*38&&floor(w.world,p))return p;
            }
        }
        for(var place:w.chart.sites)if(place.key()==site&&place.districts()){
            var shops=CityPlan.of(place).shops;
            for(int i=0;i<shops.size();i++){
                var point=shops.get(Math.floorMod(salt+i,shops.size()));
                var at=point.feet(place);
                if(point.phase()==0&&at.distSqr(origin)<40*40&&floor(w.world,at))return at;
            }
        }
        return null;
    }
    // The next leg can be an exit, a shore crossing or the real destination.
    // Only a final work stand takes a long reservation.
    private boolean follow(Watch w,Human h,Path path,double speed,boolean stay,long now){
        if(path==null||path.getNodeCount()<2||path.getEndNode()==null)return false;
        var end=path.getEndNode().asBlockPos();
        if(w.court.response.unsafe(end)||!free(h,end,now))return false;
        var nav=h.getNavigation();
        if(nav.isDone())nav.stop();
        if(!nav.moveTo(path,speed))return false;
        release(h);
        return !stay||reserve(h,end,now);
    }
    private boolean leaveBuilding(Watch w,Human h,BlockPos exit,int range,double speed,long now){
        var trip=h.day.haul;
        // Retry the exit before doing another primary search. Even one
        // available request per tick is enough to make progress.
        trip.pendingExit=true;
        if(!free(h,exit,now)||w.court.response.unsafe(exit)){
            trip.busyExit();return false;
        }
        if(!permit(now))return false;
        var leg=h.getNavigation().createPath(exit,0,range);
        boolean moved=leg!=null&&leg.canReach()&&follow(w,h,leg,speed,false,now);
        trip.triedExit(moved);
        return moved;
    }
    boolean haul(Watch w,Human h,BlockPos aim,double speed,boolean depot){
        long now=w.world.getGameTime();
        if(!ready(h,now))return false;
        var origin=streetCell(w,h);
        // Provision can still reach local stands with a smaller loaded margin.
        boolean local=Watch.loaded(w.world,origin,40);
        if(!local&&!depot)return false;
        if(h.day.haul==null||!h.day.haul.destination.equals(aim))h.day.haul=new HaulPath(w.world,origin,aim);
        var trip=h.day.haul;
        // The upper landing may itself be a valid depot stand. Finish the
        // local approach before spending another search on the street leg.
        if(depot&&Provision.center(w.world,h,aim)){
            trip.pendingExit=false;
            h.day.handoff=aim;h.day.centering=8;return true;
        }
        int range=local&&Watch.loaded(w.world,origin,72)?64:32;
        if(trip.pendingExit&&local){
            if(!available(now))return false;
            var exit=trip.descent(w,origin,range);
            if(exit!=null){
                h.day.routeAt=now+20;
                return leaveBuilding(w,h,exit,range,speed,now);
            }
            trip.pendingExit=false;
        }
        // Skip stand enumeration on a saturated tick. A depot request
        // is charged only when Provision actually calls the pathfinder.
        if(!(depot?available(now):permit(now)))return false;
        h.day.routeAt=now+36+Math.floorMod(h.getId(),19);
        var via=depot?aim:trip.next(origin);
        var path=depot?Provision.approach(w.world,h,aim,this):h.getNavigation().createPath(via,1,range);
        if(path!=null&&path.canReach())return follow(w,h,path,depot ? .85 : speed,!depot&&via.equals(aim),now);
        var end=path==null||path.getEndNode()==null?null:path.getEndNode().asBlockPos();
        boolean stalled=end==null||end.atY(origin.getY()).equals(origin);
        if(!stalled){
            var support=w.world.getBlockState(end.below());
            stalled=support.is(BlockTags.FENCES)||support.is(BlockTags.WALLS);
        }
        // The far end of a perfectly open elevated street may just be
        // outside the search radius. Never replace real progress with a door.
        boolean advances=!stalled&&end.distSqr(origin)>=4&&end.distSqr(via)<origin.distSqr(via);
        if(local&&!advances&&(stalled||end.getY()>=origin.getY()-1)){
            var exit=trip.descent(w,origin,range);
            if(exit!=null)return leaveBuilding(w,h,exit,range,speed,now);
        }
        if(!stalled)return follow(w,h,path,speed,false,now);
        if(!via.equals(aim))trip.skip();
        return false;
    }
    /** Search only loaded feet next to a desk, bed, or public destination.
     * A failed route returns control to the next decision, never teleports. */
    boolean walk(Watch w,Human h,BlockPos aim,double speed,int reach){
        long now=w.world.getGameTime();
        if(!ready(h,now)||!Watch.loaded(w.world,h.blockPosition(),40)||!available(now))return false;
        h.day.routeAt=now+36+Math.floorMod(h.getId(),19);
        var origin=streetCell(w,h);
        int salt=h.getUUID().hashCode()+h.day.trip++*31;
        boolean stroll=aim==null;
        if(stroll&&(salt&3)!=0)aim=plaza(w,h,salt);
        if(aim==null)aim=origin;
        double distance=Math.sqrt(origin.distSqr(aim));
        if(distance>23)aim=BlockPos.containing(origin.getX()+(aim.getX()-origin.getX())*21/distance,
            origin.getY(),origin.getZ()+(aim.getZ()-origin.getZ())*21/distance);
        BlockPos failed=null;
        for(int i=0;i<12;i++){
            double angle=(salt%113+i*2.4);
            int r=stroll?i%7+4:Math.min(reach,(i+3)/4);
            int dx=(int)Math.round(Math.cos(angle)*r),dz=(int)Math.round(Math.sin(angle)*r);
            var point=aim.offset(dx,0,dz);
            if(!floor(w.world,point)){
                if(floor(w.world,point.above()))point=point.above();
                else if(floor(w.world,point.below()))point=point.below();else continue;
            }
            if(!Watch.loaded(w.world,point,5)||w.court.response.unsafe(point))continue;
            var occupied=seats.get(point);
            if(occupied!=null&&occupied.until>now&&!occupied.id.equals(h.getUUID()))continue;
            if(stroll&&(origin.distSqr(point)<9||MarketLife.door(w,point)||w.markets.stallAt(h,point)))continue;
            if(point.equals(failed))continue;
            if(!permit(now))return false;
            if(!stroll&&reach==0){
                // A one-block approximation can leave a stallholder outside
                // survival reach across the counter. Walk to the marked cell.
                var path=h.getNavigation().createPath(point,0);
                if(path==null||!path.canReach()||!h.getNavigation().moveTo(path,speed))return false;
            }else if(!h.getNavigation().moveTo(point.getX()+.5,point.getY(),point.getZ()+.5,speed)){
                // One distinct fallback, charged to the same per-tick budget.
                if(failed!=null)return false;
                failed=point;continue;
            }
            return reserve(h,point,now);
        }
        return false;
    }
}
