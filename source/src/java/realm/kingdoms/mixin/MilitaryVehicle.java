package realm.kingdoms.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mounted unit belongs to its military roll. Saving its vehicle would
 * also write the transient rider as a passenger, bypassing Human.shouldBeSaved. */
@Mixin(value=Entity.class,remap=false)
public abstract class MilitaryVehicle {
    // Forge's field is lazy. Avoid creating ForgeData for every saved entity.
    @Shadow(remap=false) private CompoundTag persistentData;

    @Inject(method={"m_142391_","shouldBeSaved"},at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void dragonkingdoms$militaryRoot(CallbackInfoReturnable<Boolean> result){
        if(persistentData!=null&&persistentData.getBoolean("DragonholdMilitaryMount"))result.setReturnValue(false);
    }
    @Inject(method={"m_20086_","saveAsPassenger"},at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void dragonkingdoms$militaryPassenger(CompoundTag data,CallbackInfoReturnable<Boolean> result){
        if(persistentData!=null&&persistentData.getBoolean("DragonholdMilitaryMount"))result.setReturnValue(false);
    }
}
