package realm.kingdoms.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import realm.kingdoms.Aerie;
import realm.kingdoms.client.DragonBreath;

/** Reuse the same articulated neck chain IAF uses for its passengers. */
@Pseudo
@Mixin(targets="com.github.alexthe666.iceandfire.client.render.entity.layer.LayerDragonRider",remap=false)
public abstract class DragonJaw {
    @Unique private boolean dragonhold$missingBones;
    @Shadow(remap=false) protected abstract void translateToBody(PoseStack pose);
    @Shadow(remap=false) protected abstract void translateToHead(PoseStack pose);

    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I"+
        "Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;FFFFFF)V",
        at=@At("HEAD"),remap=false,require=0)
    private void dragonhold$jaw(PoseStack pose,MultiBufferSource buffers,int light,@Coerce TamableAnimal dragon,
                               float walk,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci){
        if(dragonhold$missingBones||!Aerie.ridden(dragon))return;
        pose.pushPose();
        try{
            translateToBody(pose);translateToHead(pose);
            DragonBreath.capture(dragon,pose);
        }catch(RuntimeException|LinkageError incompatible){
            // A resource reload creates another renderer. Stop sampling this
            // incompatible skeleton without disabling the mount or its AI.
            dragonhold$missingBones=true;
            if(dragon instanceof Aerie.Saddle saddle)saddle.dragonhold$mouth(null);
            com.mojang.logging.LogUtils.getLogger().warn("Cannot sample this dragon model. Using its native breath origin.",incompatible);
        }finally{pose.popPose();}
    }
}
