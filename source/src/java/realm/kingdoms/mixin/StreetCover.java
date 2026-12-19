package realm.kingdoms.mixin;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import realm.kingdoms.Site;

/** A new tree can leave a beehive in a wall. A later forest boulder can
 * replace the roof next door. Dungeon chests can also interrupt grading.
 * Check only new world generation. Saplings in playable chunks are unaffected. */
@Mixin(value={TreeFeature.class,BlockBlobFeature.class,MonsterRoomFeature.class,LakeFeature.class},remap=false)
public abstract class StreetCover {
    @Inject(method={"m_142674_","place"},at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void dragonkingdoms$street(FeaturePlaceContext<?> context,CallbackInfoReturnable<Boolean> result){
        if(!(context.level() instanceof WorldGenRegion region)||region.getLevel().dimension()!=Level.OVERWORLD)return;
        var at=context.origin();
        var atlas=Site.chart(region.getLevel());
        if((Object)this instanceof LakeFeature){
            // LakeFeature carves a 16 x 8 x 16 mask starting four blocks down.
            // Its far bank can remove a finished floor in the next chunk.
            var basin=BoundingBox.fromCorners(at.below(4),at.offset(15,3,15));
            for(var town:atlas.sites){
                if(!town.districts()&&!(town.house()>7&&town.variant()!=0))continue;
                if(town.usesGround(basin,false)){result.setReturnValue(false);break;}
            }
            return;
        }
        var site=atlas.atChunk(at.getX()>>4,at.getZ()>>4);
        if(site==null||!site.districts())return;
        // A surface tree rooted below a raised plaza still grows through it.
        // The ceiling of a vanilla dungeon is four blocks above its origin.
        boolean surface=context.config() instanceof TreeConfiguration&&
            at.getY()>=region.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,at.getX(),at.getZ())-1;
        if((Object)this instanceof MonsterRoomFeature)at=at.above(4);
        if(site.gradedAt(at,surface))result.setReturnValue(false);
    }
}
