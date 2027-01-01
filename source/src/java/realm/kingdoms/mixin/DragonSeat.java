package realm.kingdoms.mixin;

import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import realm.kingdoms.Aerie;
import realm.kingdoms.Human;

/** Ice and Fire otherwise treats a non-player passenger as prey in its jaws.
 * Ownership is synchronized, Forge persistent tags are server-only. */
@Pseudo
@Mixin(targets="com.github.alexthe666.iceandfire.entity.EntityDragonBase",remap=false)
public abstract class DragonSeat implements Aerie.Saddle {
    // IAF's Tabula animator skips its entire locomotion pass for NoAI
    // dragons. Restore that client-side pass for a knight in its own saddle,
    // without changing the actual mob flag, goals or server authority.
    @Inject(method="isAiDisabled()Z",at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void dragonhold$animateKnight(CallbackInfoReturnable<Boolean> result){
        var mount=(TamableAnimal)(Object)this;
        if(mount.level().isClientSide&&Aerie.ridden(mount))result.setReturnValue(false);
    }

    @Unique private Vec3 dragonhold$offset;
    @Unique private int dragonhold$frame;
    @Override public void dragonhold$mouth(Vec3 offset){
        dragonhold$offset=offset;
        dragonhold$frame=((Entity)(Object)this).tickCount;
    }
    @Inject(method="getHeadPosition()Lnet/minecraft/world/phys/Vec3;",at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void dragonhold$breath(CallbackInfoReturnable<Vec3> result){
        var mount=(TamableAnimal)(Object)this;
        if(dragonhold$offset!=null&&mount.level().isClientSide&&mount.tickCount-dragonhold$frame<=2&&Aerie.ridden(mount))
            result.setReturnValue(mount.position().add(dragonhold$offset));
    }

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
