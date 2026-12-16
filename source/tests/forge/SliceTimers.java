package realm.kingdoms.mixin;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import realm.kingdoms.SliceChecks;

// Loaded only by worldSlices. The simulator and client timing pairs run
// without either clock. The obfuscated target is Feature.place on 1.18.2.
@Mixin(targets="realm.kingdoms.CityPlan",remap=false)
abstract class PageTimer {
    @Shadow @Final private String name;
    @Inject(method="read",at=@At("HEAD"),require=1)
    private void fixture$readStart(CallbackInfoReturnable<?> info){SliceChecks.begin(0);}
    @Inject(method="read",at=@At("RETURN"),require=1)
    private void fixture$readEnd(CallbackInfoReturnable<?> info){SliceChecks.page(name);}
}

@Mixin(targets="realm.kingdoms.TownFeature",remap=false)
abstract class FeatureTimer {
    @Inject(method="m_142674_",at=@At("HEAD"),require=1)
    private void fixture$placeStart(CallbackInfoReturnable<Boolean> info){SliceChecks.begin(1);}
    @Inject(method="m_142674_",at=@At("RETURN"),require=1)
    private void fixture$placeEnd(FeaturePlaceContext<?> c,CallbackInfoReturnable<Boolean> info){
        if(info.getReturnValueZ())SliceChecks.placed(((WorldGenRegion)c.level()).getCenter());
    }
}
