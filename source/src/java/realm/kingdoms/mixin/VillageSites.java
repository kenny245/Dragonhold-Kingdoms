package realm.kingdoms.mixin;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.tags.StructureTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import realm.kingdoms.Site;

/** Village pieces enqueue residents, and surface portals can seal a street
 * with a loot chest. Avoid an overlapping start before either one is built.
 * Never edit an existing start or reserve the player's own capital. */
@Mixin(value=StructureManager.class,remap=false)
public abstract class VillageSites {
    @Shadow(aliases={"level"}) @Final private LevelAccessor f_220460_;

    @Inject(method={"m_220516_","setStartForStructure"},at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void dragonkingdoms$separate(SectionPos start,Structure type,
            StructureStart proposed,StructureAccess target,CallbackInfo ci){
        boolean portal=type.type()==StructureType.RUINED_PORTAL;
        if((!portal&&!f_220460_.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(type).is(StructureTags.VILLAGE))||!proposed.isValid()||
            !(target instanceof ProtoChunk)||target instanceof ImposterProtoChunk||
            !(f_220460_ instanceof ServerLevelAccessor level))return;
        var world=level.getLevel();
        if(world.dimension()!=Level.OVERWORLD)return;
        for(var site:Site.chart(world).sites){
            if(!site.districts()&&!(site.house()>7&&site.variant()!=0))continue;
            if(!site.intersects(proposed.getBoundingBox()))continue;
            if(portal&&(!site.districts()||proposed.getBoundingBox().maxY()<site.y()-32))continue;
            for(var piece:proposed.getPieces())if(site.usesGround(piece.getBoundingBox(),true)){
                ci.cancel();return;
            }
        }
    }
}
