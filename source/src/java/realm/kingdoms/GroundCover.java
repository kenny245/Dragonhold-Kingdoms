package realm.kingdoms;

import net.minecraft.core.Registry;
import net.minecraft.tags.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;

/** Only recognise natural, tagged additions to a biome. Preserve mod storage,
 * crops, persistent leaves, uncertified stonework and the original edit veto. */
final class GroundCover {
    private static final TagKey<Block> WOODLAND=TagKey.create(Registry.BLOCK_REGISTRY,
        ResourceLocation.tryParse(Kingdoms.ID+":woodland_cover"));
    private GroundCover(){}
    private static boolean foreign(BlockState b){
        return !b.hasBlockEntity()&&!Registry.BLOCK.getKey(b.getBlock()).getNamespace().equals("minecraft");
    }
    static boolean mineral(BlockState b){
        if(b.hasBlockEntity())return false;
        if(b.is(BlockTags.TERRACOTTA)&&!(b.getBlock() instanceof GlazedTerracottaBlock))return true;
        return foreign(b)&&(b.is(BlockTags.DIRT)||b.is(BlockTags.SAND)||b.is(BlockTags.BASE_STONE_OVERWORLD));
    }
    static boolean herb(BlockState b){
        return foreign(b)&&!b.is(BlockTags.CROPS)&&!(b.getBlock() instanceof CropBlock)&&
            (b.is(BlockTags.REPLACEABLE_PLANTS)||b.is(BlockTags.FLOWERS)||
             b.getMaterial()==Material.REPLACEABLE_PLANT||b.getMaterial()==Material.REPLACEABLE_WATER_PLANT);
    }
    static boolean growth(BlockState b){
        if(b.hasBlockEntity()||b.is(BlockTags.CROPS)||b.getBlock() instanceof CropBlock)return false;
        if(b.getBlock() instanceof LeavesBlock)return !b.getValue(LeavesBlock.PERSISTENT);
        if(b.is(WOODLAND))return true;
        if(b.is(BlockTags.LOGS))return foreign(b)&&!Registry.BLOCK.getKey(b.getBlock()).getPath().contains("stripped");
        return herb(b);
    }
}
