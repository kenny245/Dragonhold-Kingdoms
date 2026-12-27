package realm.kingdoms.mixin;

import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import realm.kingdoms.Aerie;
import realm.kingdoms.Human;

/** Ice and Fire otherwise treats a non-player passenger as prey in its jaws.
 * Ownership is synchronized, Forge persistent tags are server-only. */
@Pseudo
@Mixin(targets="com.github.alexthe666.iceandfire.entity.EntityDragonBase",remap=false)
public abstract class DragonSeat {
    @Inject(method={"m_6688_()Lnet/minecraft/world/entity/LivingEntity;",
                    "getControllingPassenger()Lnet/minecraft/world/entity/LivingEntity;"},
        at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void dragonhold$knight(CallbackInfoReturnable<LivingEntity> result){
        var mount=(TamableAnimal)(Object)this;
        if(mount.getFirstPassenger() instanceof Human rider&&rider.getUUID().equals(mount.getOwnerUUID())&&
            (mount.level().isClientSide||Aerie.dragon(mount)&&Aerie.knight(rider)))result.setReturnValue(rider);
    }

    // Damage or a nearby animal must not start an independent attack.
    @Inject(method={"m_6710_(Lnet/minecraft/world/entity/LivingEntity;)V",
                    "setTarget(Lnet/minecraft/world/entity/LivingEntity;)V"},
        at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void dragonhold$orders(LivingEntity target,CallbackInfo callback){
        if(target!=null&&Aerie.dragon((Entity)(Object)this))callback.cancel();
    }
}
