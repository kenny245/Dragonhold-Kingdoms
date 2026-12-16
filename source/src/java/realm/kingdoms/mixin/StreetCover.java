package realm.kingdoms.mixin;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import realm.kingdoms.Site;

/** A new tree can leave a beehive in a wall. A later forest boulder can
 * replace the roof next door. Skip only the feature trying to start on a
 * planned surface. Saplings in playable chunks retain vanilla behaviour. */
@Mixin(value={TreeFeature.class,BlockBlobFeature.class},remap=false)
public abstract class StreetCover {
    @Inject(method={"m_142674_","place"},at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void dragonkingdoms$street(FeaturePlaceContext<?> context,CallbackInfoReturnable<Boolean> result){
        if(!(context.level() instanceof WorldGenRegion region)||region.getLevel().dimension()!=Level.OVERWORLD)return;
        var at=context.origin();
        var site=Site.chart(region.getLevel()).atChunk(at.getX()>>4,at.getZ()>>4);
        if(site!=null&&site.gradedAt(at))result.setReturnValue(false);
    }
}
