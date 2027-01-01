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
    void yieldDoor(Watch w,Human h,long now){
        var at=h.blockPosition();
        for(int i=0;i<8;i++){
            double angle=(i+Math.floorMod(h.getId(),8))*Math.PI/4;
            var next=at.offset((int)Math.round(Math.cos(angle)*3),0,(int)Math.round(Math.sin(angle)*3));
            if(!floor(w.world,next)||MarketLife.door(w,next)||!free(h,next,now))continue;
            h.day.routeAt=now;walk(w,h,next,.8,0);break;
        }
    }
    // The usual stand can be occupied by a spectator. Walk the builder
    // clear of the next block without changing the job or pushing the visitor.
    void clearStep(Watch w,Human h,Building plan,AABB cell){
        long now=w.world.getGameTime();
        if(h.day.coarse||now<h.day.routeAt)return;
        var front=plan.origin.rotation().rotate(Direction.SOUTH);
        // One cardinal step at a time. A path to a free neighbouring
        // stand can otherwise route straight through the occupied one.
        for(var dir:new Direction[]{front,front.getClockWise(),front.getCounterClockWise()}){
            var at=h.blockPosition().relative(dir);
            if(at.distSqr(plan.stand)>4||!floor(w.world,at)||!free(h,at,now)||w.court.response.unsafe(at))continue;
            var box=h.getBoundingBox().move(at.getX()+.5-h.getX(),at.getY()-h.getY(),at.getZ()+.5-h.getZ());
            // Include vanilla's horizontal push radius, even if the two
            // collision boxes at rest would just miss each other.
            if(box.intersects(cell)||!w.world.noCollision(h,box)||
                !w.world.isUnobstructed(h,Shapes.create(box.inflate(.2,0,.2))))continue;
            // A finished identical path is otherwise reused as already done.
            h.getNavigation().stop();
            walk(w,h,at,.76,0);return;
        }
    }
    private boolean permit(long now){
        if(now!=tick){
            routes=0;tick=now;
            if(now%80==0||seats.size()>512)seats.values().removeIf(s->s.until<now);
        }
        if(routes>=MarketLife.RULES.pathBudget()){denied++;return false;}
        routes++;paths++;
        return true;
    }
    static boolean floor(ServerLevel world,BlockPos p){
        if(!Watch.loaded(world,p,1))return false;
        if(Watch.clear(world,p))return true;
        return world.getBlockState(p.below()).is(Blocks.DIRT_PATH)&&world.isEmptyBlock(p)&&world.isEmptyBlock(p.above());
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
        var origin=h.blockPosition();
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
    private Path haulLeg(Watch w,Human h,BlockPos origin,int reach,long now){
        var nav=h.getNavigation();var trip=h.day.haul;
        int range=Watch.loaded(w.world,origin,72)?64:32;
        var path=nav.createPath(trip.next(origin),reach,range);
        if(path!=null&&path.canReach())return path;
        var end=path==null||path.getEndNode()==null?null:path.getEndNode().asBlockPos();
        if(end==null||end.getY()>=origin.getY()){
            var exit=trip.descent(w,origin,range);
            if(exit!=null&&free(h,exit,now)&&!w.court.response.unsafe(exit)&&permit(now)){
                var leg=nav.createPath(exit,0,range);
                if(leg!=null&&leg.canReach()&&leg.getNodeCount()>1)return leg;
            }
        }
        // A partial leg can be useful, but three nodes can also double
        // back to the same fence post at a different height.
        if(end==null||end.atY(origin.getY()).equals(origin))return null;
        var support=w.world.getBlockState(end.below());
        return support.is(BlockTags.FENCES)||support.is(BlockTags.WALLS)?null:path;
    }
    /** Search only loaded feet next to a desk, bed, or public destination.
     * A failed route returns control to the next decision, never teleports. */
    boolean walk(Watch w,Human h,BlockPos aim,double speed,int reach){
        long now=w.world.getGameTime();
        if(h.day.coarse||now<h.day.routeAt||!permit(now)||!Watch.loaded(w.world,h.blockPosition(),40))return false;
        h.day.routeAt=now+36+Math.floorMod(h.getId(),19);
        var origin=h.blockPosition();
        int salt=h.getUUID().hashCode()+h.day.trip++*31;
        boolean stroll=aim==null;
        if(stroll&&(salt&3)!=0)aim=plaza(w,h,salt);
        if(aim==null)aim=origin;
        double distance=Math.sqrt(origin.distSqr(aim));
        if(!stroll&&distance>23&&h.person!=null&&h.person.sentUntil>now&&h.person.assigned==aim.asLong()){
            // Give the vanilla navigator the real destination. A straight
            // 21-block projection from an upstairs room can end in mid-air.
            // Its bounded search may return a partial, walkable leg.
            if(h.day.haul==null||!h.day.haul.destination.equals(aim))h.day.haul=new HaulPath(w.world,origin,aim);
            var path=haulLeg(w,h,origin,reach,now);
            if(path==null||path.getNodeCount()<2||path.getEndNode()==null){
                h.day.haul.skip();return false;
            }
            var landing=path.getEndNode().asBlockPos();
            if(!free(h,landing,now)||w.court.response.unsafe(landing)||!h.getNavigation().moveTo(path,speed))return false;
            return reserve(h,landing,now);
        }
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
            if(failed!=null){
                if(failed.equals(point))continue;
                if(!permit(now))return false;
            }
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
