package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;

/** Optional shore hints for one active construction trip. A chunk centre
 * and its crossing only suggest direction. Vanilla validates every step. */
final class HaulPath {
    private record Hop(int x,int z,int cost,int estimate,Hop prior){}
    private static final int MAX_CHUNKS=96;
    final BlockPos destination;
    private final Deque<BlockPos> route=new ArrayDeque<>();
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
