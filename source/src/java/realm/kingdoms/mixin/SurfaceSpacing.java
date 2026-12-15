package realm.kingdoms.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import realm.kingdoms.Site;

/**
 * Ice & Fire 2.1.13's own surface generator keeps history. The sites of roosts
 * and entrances can therefore vary with the order in which terrain is explored.
 * Check the footprint *before* that generator records a site, in newly decorating
 * overworld chunks only. Never suppress the underground dragon-cave overload,
 * change the global config, delete mobs, or alter damage and grief rules.
 */
@Pseudo
@Mixin(targets="com.github.alexthe666.iceandfire.world.IafWorldRegistry",remap=false)
public abstract class SurfaceSpacing {
    @Inject(method="isFarEnoughFromDangerousGen(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Ljava/lang/String;)Z",
            at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private static void dragonkingdoms$reserveSurface(ServerLevelAccessor access,BlockPos origin,String id,CallbackInfoReturnable<Boolean> result){
        if(!(access instanceof WorldGenRegion region)||!("dragon_roost".equals(id)||"myrmex_hive".equals(id)))return;
        var world=region.getLevel();
        if(world.dimension()!=Level.OVERWORLD)return;
        int buffer="dragon_roost".equals(id)?62:50;
        Site.Atlas atlas=Site.chart(world);
        if(atlas.inCharter(origin.getX(),origin.getZ(),buffer)){result.setReturnValue(false);return;}
        for(Site p:atlas.sites){
            if(p.house()==0)continue;
            int dx=Math.max(0,Math.abs(p.x()-origin.getX())-p.envelope());
            int dz=Math.max(0,Math.abs(p.z()-origin.getZ())-p.envelope());
            if(dx<=buffer&&dz<=buffer&&dx*dx+dz*dz<=buffer*buffer){
                result.setReturnValue(false);return;
            }
        }
    }
}
