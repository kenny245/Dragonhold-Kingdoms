package realm.kingdoms.client;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

public final class ShoreChecks {
    public static void run(ServerLevel level,BlockPos dock){
        var far=dock.offset(67000,0,-24000);
        int before=level.getChunkSource().getLoadedChunksCount();
        if(level.hasChunkAt(far)||GateSurvey.loaded(level,far)||GateSurvey.surface(level,far)!=GateSurvey.State.UNCONFIRMED||
            before!=level.getChunkSource().getLoadedChunksCount()||level.hasChunkAt(far))
            throw new AssertionError("Unknown land must not load a chunk");
        var p=dock.above(28);
        level.setBlock(p.below(),Blocks.STONE.defaultBlockState(),2);
        level.setBlock(p,Blocks.WATER.defaultBlockState(),2);
        level.setBlock(p.above(4),Blocks.OAK_LEAVES.defaultBlockState(),2);
        if(!GateSurvey.loaded(level,p)||GateSurvey.surface(level,p)!=GateSurvey.State.WATER_FRONT)throw new AssertionError("visible water");
        level.setBlock(p.above(),Blocks.SPRUCE_SLAB.defaultBlockState(),2);
        if(GateSurvey.surface(level,p)!=GateSurvey.State.DRY_CONFIRMED||!level.getBlockState(p).is(Blocks.WATER)||
            !level.getBlockState(p.above()).is(Blocks.SPRUCE_SLAB))throw new AssertionError("player bridge is read only");
        System.out.println("CHECK loaded bridge, water and unloaded shore with zero chunk delta");
    }
}
