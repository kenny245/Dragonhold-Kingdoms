package realm.kingdoms;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
import static net.minecraft.world.level.block.Blocks.*;

/** A short approach from a town gate toward its parent territory. A trail ends at the first
 * private or impassable cell. It never attempts a straight road through an entire mountain. */
final class Causeway {
    private final Frontier f;
    private final ServerLevel w;
    Causeway(Frontier frontier){f=frontier;w=frontier.world;}
    private boolean free(int house,BlockPos at){
        int x=at.getX(),z=at.getZ();
        if(f.sim.continent){
            int owner=f.dominion.owner(x,z);
            if(owner>=0&&owner!=house)return false;
            var seat=f.ledger.terrain.seat;
            if(!LandGrid.inside(x,z)||seat.d2(x,z)<700L*700)return false;
        }else if(x< -3990||x>3990||z< -3990||z>3990||Math.max(Math.abs(x),Math.abs(z))<700)return false;
        if(!f.ledger.fresh(x>>4,z>>4)||f.ledger.claims.uncertain(at))return false;
        if(f.watch.chart.atChunk(x>>4,z>>4)!=null)return false;
        return true;
    }
    private boolean lightCover(BlockState s){
        return s.isAir()||s.is(GRASS)||s.is(FERN)||s.is(DEAD_BUSH)||s.is(SNOW)||s.is(BlockTags.SMALL_FLOWERS)||s.is(TALL_GRASS)||GroundCover.herb(s);
    }
    private int natural(int x,int z){
        int y=f.works.top(x,z);
        if(y<40)return -1000;
        var cursor=new BlockPos.MutableBlockPos(x,y,z);
        for(int j=0;j<=3;j++){
            BlockState b=w.getBlockState(cursor.setY(y-j));
            if(lightCover(b))continue;
            if(b.is(WATER)||Masonry.filler(b))return y-j;
            break;
        }
        return -1000;
    }
    // A bridge is authorized only after both natural banks and every deck
    // position have been checked. The build still rechecks each row on arrival.
    private int span(int house,Site base,int start,int floor){
        int low=0;
        for(int k=start;k<=Math.min(74,start+21);k++){
            boolean pass=true;
            for(int dx=-1;dx<=1;dx++){
                var p=base.at(dx,floor-base.y(),k);
                if(!free(house,p)||!Watch.loaded(w,p,1))return -1;
                int top=natural(p.getX(),p.getZ());
                if(top<0||top>floor+2||(!lightCover(w.getBlockState(p.above(2)))))return -1;
                if(top<floor-2||w.getBlockState(p.atY(top)).is(WATER)){
                    pass=false;low++;
                }
            }
            if(pass&&k>start+1&&low>0)return k;
        }
        return -1;
    }
    private final java.util.Map<Integer,Long> retry=new java.util.HashMap<>();
    private void status(Expanse.Town t,int state){
        boolean closed=t.lane>=74||state==Expanse.PRIVATE||state==Expanse.UNCERTAIN||state==Expanse.TERRAIN;
        if(t.roadHold!=state||closed!=t.culdesac){t.roadHold=state;t.culdesac=closed;f.changed();}
        if(closed&&t.lane<74)retry.put(t.id,w.getGameTime()+80);
    }
    private void stop(Expanse.Town t){status(t,Expanse.TERRAIN);}
    void build(Expanse.Town t){
        if(t.fallen()||!f.sim.active(t.occupier)||t.made<5||f.sim.contest(t.id)!=null)return;
        if(t.lane>=74){status(t,Expanse.OPEN);return;}
        if(t.culdesac&&w.getGameTime()<retry.getOrDefault(t.id,0L))return;
        var base=Charter.base(t);
        int index=t.lane+1;
        var mid=base.at(0,0,index);
        if(!f.near(mid,91)||!Watch.loaded(w,mid,5)){status(t,Expanse.UNLOADED);return;}
        if(Watch.nearDragon(w,mid,18)){status(t,Expanse.DRAGON);return;}
        if(f.ledger.claims.uncertain(mid)){status(t,Expanse.UNCERTAIN);return;}
        int old=t.laneY<0?t.base:t.laneY;
        int surface=natural(mid.getX(),mid.getZ());
        if(surface<0){status(t,Expanse.PRIVATE);return;}
        if(t.bridgeEnd<index){
            boolean crossing=w.getBlockState(mid.atY(surface)).is(WATER)||surface<old-2;
            for(int ox:new int[]{-1,1}){
                var side=base.at(ox,0,index);
                int bh=natural(side.getX(),side.getZ());
                if(bh>=0&&bh<old-2)crossing=true;
            }
            if(crossing){
                int end=span(t.occupier,base,index,old);
                if(end>=index){t.bridgeEnd=end;t.bridgeHeight=old;f.ledger.setDirty();}
            }
        }
        boolean span=index<=t.bridgeEnd;
        if(!span&&(surface<old-7||surface>old+5)){stop(t);return;}
        int level=Math.max(old-1,Math.min(old+1,surface));
        boolean stream=w.getBlockState(mid.atY(surface)).is(WATER);
        if(!span&&stream&&t.waterCrossing>=8){stop(t);return;}
        if(span){level=t.bridgeHeight;stream=true;}
        else if(stream)level=Math.max(level,surface+1);
        if(Math.abs(level-old)>1){stop(t);return;}
        BlockPos[] axis=new BlockPos[3];int[] floor=new int[3];
        int width=index<54||stream?1:0;
        for(int dx=-width;dx<=width;dx++){
            var p=base.at(dx,level-t.base,index);
            int bottom=natural(p.getX(),p.getZ());
            if(!free(t.occupier,p)||bottom<0||f.ledger.claims.obstructs(w,p,
                    span?Math.max(level-7,bottom+1):Math.min(level,bottom+1),Math.max(level,bottom)+2)){
                status(t,f.ledger.claims.uncertain(p)?Expanse.UNCERTAIN:Expanse.PRIVATE);return;
            }
            if(bottom<(span?1:level-7)||bottom>level+4){stop(t);return;}
            if(w.getBlockState(p.atY(bottom)).is(WATER)){
                if(bottom>=level){stop(t);return;}
                stream=true;
            }
            int hi=Math.max(level,bottom);
            for(int y=span?level:Math.min(level,bottom);y<=hi+2;y++){
                var s=w.getBlockState(p.atY(y));
                if(!lightCover(s)&&!Masonry.filler(s)&&!s.is(WATER)||y>hi&&!lightCover(s)){stop(t);return;}
                if(s.hasBlockEntity()){status(t,Expanse.PRIVATE);return;}
            }
            if(!w.getEntitiesOfClass(LivingEntity.class,new AABB(p).inflate(.3,6,.3),a->!a.isSpectator()).isEmpty()){status(t,Expanse.OBSTRUCTED);return;}
            axis[dx+1]=p;floor[dx+1]=bottom;
        }
        for(int k=0;k<3;k++){
            var p=axis[k];if(p==null)continue;
            int bottom=floor[k];
            // Leave streams intact. A boardwalk spans them, only the bank carries fill.
            for(int h=bottom+2;h>level;h--){
                if(!w.getBlockState(p.atY(h)).isAir())w.setBlock(p.atY(h),AIR.defaultBlockState(),Masonry.FLAGS);
            }
            if(!stream)for(int h=bottom+1;h<level;h++)w.setBlock(p.atY(h),COBBLESTONE.defaultBlockState(),Masonry.FLAGS);
            var block=stream?SPRUCE_PLANKS:level>bottom+1?STONE_BRICKS:t.biome==4?SMOOTH_SANDSTONE:(k+index)%5==0?COARSE_DIRT:ANDESITE;
            w.setBlock(p,block.defaultBlockState(),Masonry.FLAGS);
            if(stream&&k!=1){
                var rail=p.above();
                if(w.isEmptyBlock(rail)){
                    w.setBlock(rail,SPRUCE_FENCE.defaultBlockState(),Block.UPDATE_ALL);
                    if(index%5==0&&w.isEmptyBlock(rail.above()))w.setBlock(rail.above(),LANTERN.defaultBlockState(),Masonry.FLAGS);
                }
                if(index%4==0){
                    for(int y=level-1;y>Math.max(bottom,level-8);y--){
                        var pier=p.atY(y);
                        if(!w.isEmptyBlock(pier))break;
                        w.setBlock(pier,STRIPPED_SPRUCE_LOG.defaultBlockState(),Masonry.FLAGS);
                    }
                }
            }
        }
        t.lane=index;t.laneY=level;t.roads++;t.waterCrossing=stream?t.waterCrossing+1:0;
        if(stream)t.deck++;
        status(t,Expanse.OPEN);f.ledger.setDirty();
    }
}
