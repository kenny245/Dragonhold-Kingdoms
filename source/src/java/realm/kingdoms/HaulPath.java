package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;

/** Optional street exits and shore hints for one active construction trip.
 * Vanilla validates every step. */
final class HaulPath {
    private record Hop(int x,int z,int cost,int estimate,Hop prior){}
    private static final int MAX_CHUNKS=96;
    final BlockPos destination;
    private final Deque<BlockPos> route=new ArrayDeque<>();
    private final Deque<BlockPos> exits=new ArrayDeque<>();
    private BlockPos surveyed;
    private long rescan;
    private int searchRange;
    boolean pendingExit;

    // An upstairs worker may need to descend even to reach a higher depot.
    // Refresh negative results, and keep alternatives for a door behind a wall.
    BlockPos descent(Watch w,BlockPos feet,int range){
        long now=w.world.getGameTime();
        if(surveyed==null||range!=searchRange||Math.abs(surveyed.getY()-feet.getY())>=3||
            surveyed.distSqr(feet)>24*24||exits.isEmpty()&&now>=rescan){
            exits.clear();surveyed=feet;searchRange=range;rescan=now+100;
            var site=w.chart.nearest(feet.getX(),feet.getZ());
            if(site==null||!site.districts()||site.d2(feet.getX(),feet.getZ())>2L*site.envelope()*site.envelope())return null;
            var doors=new ArrayList<BlockPos>();
            for(var p:CityPlan.of(site).points){
                if(!p.kind().equals("door")||p.phase()!=0)continue;
                var at=p.feet(site);
                if(feet.getY()-at.getY()>=3&&at.distSqr(feet)<24*24&&Streets.floor(w.world,at))doors.add(at);
            }
            doors.sort(Comparator.comparingDouble(feet::distSqr));
            if(range==32&&!doors.isEmpty())stairs(w.world,feet,doors.get(0));
            for(int i=0;i<Math.min(3,doors.size());i++)exits.add(doors.get(i));
        }
        while(!exits.isEmpty()){
            var at=exits.peek();
            if(at.distSqr(feet)>4&&at.distSqr(feet)<32*32&&Streets.floor(w.world,at))return at;
            exits.remove();
        }
        return null;
    }
    // On a short search use an upper landing first. Two parallel runs
    // can share a landing, so do not send a worker back across the stairs.
    private void stairs(ServerLevel w,BlockPos feet,BlockPos door){
        if(!Watch.loaded(w,door,14))return;
        var upper=door.atY(feet.getY());
        var tops=new ArrayList<BlockPos>();
        for(var p:BlockPos.betweenClosed(upper.offset(-12,-2,-12),upper.offset(12,-1,12))){
            var stair=w.getBlockState(p);
            if(!(stair.getBlock() instanceof StairBlock)||stair.getValue(StairBlock.HALF)!=Half.BOTTOM)continue;
            var up=stair.getValue(StairBlock.FACING);
            var lower=w.getBlockState(p.relative(up.getOpposite()).below());
            if(!(lower.getBlock() instanceof StairBlock)||lower.getValue(StairBlock.FACING)!=up||
                lower.getValue(StairBlock.HALF)!=Half.BOTTOM)continue;
            var top=p.relative(up).above();
            if(top.distSqr(feet)<32*32&&Streets.floor(w,top))tops.add(top);
        }
        tops.sort(Comparator.comparingDouble(feet::distSqr));
        for(int i=0;i<Math.min(2,tops.size());i++)exits.add(tops.get(i));
    }
    void busyExit(){
        if(exits.size()>1)exits.addLast(exits.removeFirst());
    }
    void triedExit(boolean reachable){
        exits.poll();
        if(reachable)while(!exits.isEmpty()&&surveyed.getY()-exits.peek().getY()<3)exits.remove();
        pendingExit=!reachable&&!exits.isEmpty();
    }
    private static int dryY(ServerLevel w,int x,int z){
        var chunk=w.getChunkSource().getChunkNow(x>>4,z>>4);
        if(chunk==null)return Integer.MIN_VALUE;
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15);
        return y>=w.getMinBuildHeight()&&chunk.getFluidState(new BlockPos(x,y,z)).isEmpty()?y+1:Integer.MIN_VALUE;
    }
    private static boolean dry(ServerLevel w,int x,int z){return dryY(w,x,z)!=Integer.MIN_VALUE;}
    private int distance(int x,int z){
        int dx=Math.abs((destination.getX()>>4)-x),dz=Math.abs((destination.getZ()>>4)-z);
        return 10*Math.max(dx,dz)+4*Math.min(dx,dz);
    }
    HaulPath(ServerLevel w,BlockPos start,BlockPos end){
        destination=end;
        if(start.distSqr(end)<=23*23)return;
        int dx=end.getX()-start.getX(),dz=end.getZ()-start.getZ();
        int n=Math.max(3,Math.min(32,Math.max(Math.abs(dx),Math.abs(dz))/6));
        int missing=0;
        for(int i=1;i<n;i++)if(!dry(w,start.getX()+dx*i/n,start.getZ()+dz*i/n)&&++missing>=2)break;
        if(missing<2)return;
        var frontier=new PriorityQueue<Hop>(Comparator.comparingInt(Hop::estimate).thenComparingInt(Hop::cost));
        var best=new HashMap<Long,Integer>();
        int x=start.getX()>>4,z=start.getZ()>>4;
        frontier.add(new Hop(x,z,0,distance(x,z),null));best.put(ChunkPos.asLong(x,z),0);
        // Bounded A* once per destination, never a per-tick terrain search.
        for(int count=0;count<MAX_CHUNKS&&!frontier.isEmpty();count++){
            var here=frontier.remove();
            if(best.get(ChunkPos.asLong(here.x,here.z))<here.cost)continue;
            if(distance(here.x,here.z)==0){
                for(var at=here.prior;at!=null&&at.prior!=null;at=at.prior){
                    int cx=at.x*16+8,cz=at.z*16+8;
                    int y=dryY(w,cx,cz);
                    if(y!=Integer.MIN_VALUE)route.addFirst(new BlockPos(cx,y,cz));
                }
                return;
            }
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                if(i==0&&j==0)continue;
                int a=here.x+i,b=here.z+j,cost=here.cost+(i*j==0?10:14);
                long key=ChunkPos.asLong(a,b);
                if(best.getOrDefault(key,Integer.MAX_VALUE)<=cost)continue;
                int left=distance(a,b);
                if(left!=0&&!dry(w,a*16+8,b*16+8)||!dry(w,here.x*16+8+8*i,here.z*16+8+8*j))continue;
                best.put(key,cost);frontier.add(new Hop(a,b,cost,cost+left,here));
            }
        }
    }
    BlockPos next(BlockPos feet){
        while(!route.isEmpty()&&route.peek().atY(feet.getY()).distSqr(feet)<=36)route.remove();
        return route.isEmpty()?destination:route.peek();
    }
    void skip(){route.poll();}
}
