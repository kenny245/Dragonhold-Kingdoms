package realm.kingdoms.client;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

/** Resolve a short obstruction in front of a walking player. The street graph
 * remains the long-distance route. Never search for an NPC or during draw. */
final class NearRoad {
    private static final int LIMIT=16,MAX_VISITS=128;
    private final Deque<BlockPos> detour=new ArrayDeque<>();
    private BlockPos origin,previous,held;
    private int retry;
    boolean blocked;
    void clear(){detour.clear();origin=previous=held=null;blocked=false;}
    private static int gap(BlockPos a,BlockPos b){
        return Math.abs(a.getX()-b.getX())+Math.abs(a.getZ()-b.getZ());
    }
    private static boolean head(BlockGetter world,BlockPos p){
        var b=world.getBlockState(p);
        return b.getFluidState().isEmpty()&&(b.getCollisionShape(world,p).isEmpty()||ShopTrail.door(b));
    }
    private static BlockPos step(BlockGetter world,BlockPos a,BlockPos b){
        if(world instanceof Level level&&!level.hasChunkAt(b))return null;
        if(ShopTrail.free(world,b))return b;
        if(ShopTrail.free(world,b.above())&&head(world,a.above(2)))return b.above();
        if(ShopTrail.free(world,b.below())&&head(world,b.above()))return b.below();
        return null;
    }
    private static Direction toward(BlockPos a,BlockPos b){
        int dx=b.getX()-a.getX(),dz=b.getZ()-a.getZ();
        return Math.abs(dx)>=Math.abs(dz)?dx<0?Direction.WEST:Direction.EAST:dz<0?Direction.NORTH:Direction.SOUTH;
    }
    BlockPos aim(BlockGetter world,BlockPos feet,BlockPos pin,int tick){
        // A bottom slab, dirt path or stair can share the player's feet cell.
        var p=ShopTrail.free(world,feet.above())?feet.above():feet;
        if(gap(p,pin)==0&&Math.abs(p.getY()-pin.getY())<=1){clear();return pin;}
        while(!detour.isEmpty()&&gap(p,detour.peek())==0&&Math.abs(p.getY()-detour.peek().getY())<=1)detour.remove();
        if(!detour.isEmpty()){
            var next=detour.peek();
            if(gap(p,next)==1&&next.equals(step(world,p,next.atY(p.getY()))))return next;
            clear();
        }
        if(p.equals(origin)&&pin.equals(previous)&&tick<retry)return held;
        origin=p;previous=pin;retry=tick+5;blocked=false;
        var direction=toward(p,pin);
        boolean across=direction.getStepX()!=0;
        int advance=Math.min(4,Math.abs(across?pin.getX()-p.getX():pin.getZ()-p.getZ()));
        int lateral=across?pin.getZ()-p.getZ():pin.getX()-p.getX();
        var target=gap(p,pin)<=6?pin:p.relative(direction,advance);
        var straight=p;
        for(int i=0;i<advance;i++){
            straight=step(world,straight,straight.relative(direction));
            if(straight==null)break;
        }
        if(straight!=null&&advance>0){
            if(lateral==0)return held=pin;
            // Avoid cutting a diagonal through a crate or the door jamb.
            if(step(world,p,p.relative(toward(straight,pin)))==null)return held=straight;
            if(step(world,straight,straight.relative(toward(straight,pin)))!=null)return held=pin;
        }
        if(search(world,p,target,direction))return held=detour.peek();
        // A player can also block the fourth cell itself, not just the approach.
        if(gap(p,pin)>6&&search(world,p,p.relative(direction,6),direction))return held=detour.peek();
        blocked=true;
        return held=feet;
    }
    private boolean search(BlockGetter world,BlockPos start,BlockPos target,Direction forward){
        var queue=new ArrayDeque<BlockPos>();
        var back=new HashMap<BlockPos,BlockPos>();
        queue.add(start);back.put(start,start);
        var order=List.of(forward,forward.getClockWise(),forward.getCounterClockWise(),forward.getOpposite());
        while(!queue.isEmpty()&&back.size()<MAX_VISITS){
            var p=queue.remove();
            for(var dir:order){
                var q=p.relative(dir);
                if(gap(q,start)>LIMIT||back.containsKey(q))continue;
                var next=step(world,p,q);
                if(next==null||back.putIfAbsent(next,p)!=null)continue;
                if(gap(next,target)==0&&Math.abs(next.getY()-target.getY())<=1){
                    for(var n=next;!n.equals(start);n=back.get(n))detour.addFirst(n);
                    return true;
                }
                queue.add(next);
            }
        }
        return false;
    }
}
