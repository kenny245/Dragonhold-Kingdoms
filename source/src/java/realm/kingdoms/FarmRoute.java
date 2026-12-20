package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

/** Shortest walking distances on the last verified, still unloaded road
 * surface. Rebuilt per depot only when a participating chunk changes hands. */
final class FarmRoute {
    final Warehouse.Bay bay;
    final BlockPos door;
    private final Long2IntOpenHashMap steps=new Long2IntOpenHashMap();
    record Plot(Cropland.Page row,int index,int steps){}
    final List<Plot> plots=new ArrayList<>();
    static final int LIMIT=144;
    FarmRoute(Warehouse.Bay depot,Map<Long,Cropland.Page> away){
        bay=depot;door=BlockPos.of(depot.at);
        var q=new ArrayDeque<BlockPos>();
        q.add(door);steps.put(depot.at,0);steps.defaultReturnValue(-1);
        while(!q.isEmpty()){
            var from=q.removeFirst();
            int distance=steps.get(from.asLong())+1;
            if(distance>LIMIT)continue;
            for(var d:Direction.Plane.HORIZONTAL){
                var to=from.relative(d);
                if(steps.containsKey(to.asLong()))continue;
                var row=away.get(ChunkPos.asLong(to.getX()>>4,to.getZ()>>4));
                if(row==null||row.site!=bay.site||row.y!=door.getY())continue;
                int square=(to.getX()&15)|((to.getZ()&15)<<4);
                if(!row.clear(square))continue;
                steps.put(to.asLong(),distance);q.addLast(to);
                int i=Arrays.binarySearch(row.squares,square);
                if(i>=0)plots.add(new Plot(row,i,distance));
            }
        }
    }
    int from(BlockPos p){
        // Farmland and dirt paths are slightly lower than full blocks.
        if(p.getY()!=door.getY()&&p.getY()+1!=door.getY())return -1;
        return steps.get(p.atY(door.getY()).asLong());
    }
    int toMill(BlockPos p){
        int cost=Integer.MAX_VALUE;
        for(var d:Direction.Plane.HORIZONTAL){
            var stand=p.relative(d);
            if(stand.equals(door))continue;
            int n=from(stand);
            if(n>=0)cost=Math.min(cost,n);
        }
        return cost;
    }
}
