package realm.kingdoms.mixin;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import realm.kingdoms.Site;

/** Village pieces enqueue their inhabitants before top-layer decoration.
 * Avoid that one new start if it would put a second village inside a town.
 * Existing starts, other structures and the player's capital stay intact. */
@Mixin(value=StructureFeatureManager.class,remap=false)
public abstract class VillageSites {
    @Shadow(aliases={"level"}) @Final private LevelAccessor f_47266_;

    @Inject(method={"m_207806_","setStartForFeature"},at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void dragonkingdoms$separate(SectionPos start,ConfiguredStructureFeature<?,?> type,
            StructureStart village,FeatureAccess target,CallbackInfo ci){
        if(type.feature!=StructureFeature.VILLAGE||!village.isValid()||
            !(target instanceof ProtoChunk)||target instanceof ImposterProtoChunk||
            !(f_47266_ instanceof ServerLevelAccessor level))return;
        var world=level.getLevel();
        if(world.dimension()!=Level.OVERWORLD)return;
        for(var site:Site.chart(world).sites){
            if(!site.districts()&&!(site.house()>7&&site.variant()!=0))continue;
            if(!site.intersects(village.getBoundingBox()))continue;
            for(var piece:village.getPieces())if(site.usesGround(piece.getBoundingBox())){
                ci.cancel();return;
            }
        }
    }
}
