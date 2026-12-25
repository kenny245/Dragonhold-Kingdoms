package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.network.chat.Component;

/** Only called at first decoration, or by a new construction task. The chest
 * owns the unopened loot table. Normal opening, breaking and extraction consume
 * it in vanilla. No chunk-load, repair, restock or change-of-banner callbacks. */
final class Discovery {
    static void assign(ChestBlockEntity chest,long seed,int house,String id,String tier){
        var tag=chest.getPersistentData();
        if(tag.contains("DragonholdDiscovery"))return;
        long salt=seed^chest.getBlockPos().asLong()^0x9e3779b97f4a7c15L*id.hashCode();
        tag.putString("DragonholdDiscovery",id);
        chest.setLootTable(ResourceLocation.tryParse("dragonkingdoms:discovery/"+house+"/"+tier),salt==0?1:salt);
        chest.setChanged();
    }
    static void city(ChestBlockEntity chest,Site site,long seed){
        for(var mark:CityPlan.of(site).points)if(mark.kind().equals("loot")&&mark.phase()==0&&mark.block(site).equals(chest.getBlockPos())){
            assign(chest,seed,site.house(),mark.key(site),mark.profile());return;
        }
    }

    /** The independent outposts retain their old layout and job sites.
     * These extra stops use specifically vacant positions along the approach. */
    static void rest(WorldGenLevel world,Site p,int x,int z,int flags){
        if(p.variant()==0||p.house()<8)return;
        if(p.house()==Crown.MARKET){
            var notice=p.at(2,1,32);
            if(notice.getX()==x&&notice.getZ()==z&&TownFeature.canWrite(world,notice)&&world.getBlockState(notice).isAir()&&
                world.setBlock(notice,Blocks.SPRUCE_SIGN.defaultBlockState().rotate(p.rotation()),flags)&&
                world.getBlockEntity(notice) instanceof SignBlockEntity sign){
                var text=sign.getFrontText();
                for(int i=0;i<4;i++)text=text.setMessage(i,Component.translatable("dragonkingdoms.market.board."+i));
                TownFeature.writeGeneratedSign(sign,text);
            }
        }
        int side=p.house()==8?-5:p.house()==9?10:8;
        int depth=p.house()==8?25:p.house()==9?19:23;
        var at=p.at(side,1,depth);
        if(at.getX()!=x||at.getZ()!=z||!TownFeature.canWrite(world,at)||!world.getBlockState(at).isAir()||
                !world.getBlockState(at.above()).isAir()||!world.getBlockState(at.below()).isSolid())return;
        if(world.setBlock(at,Blocks.CHEST.defaultBlockState().rotate(p.rotation()),flags)&&
                world.getBlockEntity(at) instanceof ChestBlockEntity chest)
            assign(chest,world.getSeed(),p.house(),"1/"+p.key()+"/meeting/supplies","supply");
    }
}
