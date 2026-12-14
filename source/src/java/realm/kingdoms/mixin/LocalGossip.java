package realm.kingdoms.mixin;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import realm.kingdoms.Watch;

/** Do not fine the same guest a second time through vanilla gossip. Vanilla
 * trade, curing, work and unrelated villages retain all their own memories. */
@Mixin(value=Villager.class,remap=false)
public abstract class LocalGossip {
    @Inject(method={"m_6814_(Lnet/minecraft/world/entity/ai/village/ReputationEventType;Lnet/minecraft/world/entity/Entity;)V",
                     "onReputationEventFrom(Lnet/minecraft/world/entity/ai/village/ReputationEventType;Lnet/minecraft/world/entity/Entity;)V"},
            at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void dragonhold$law(ReputationEventType kind,Entity actor,CallbackInfo call){
        if((kind==ReputationEventType.VILLAGER_HURT||kind==ReputationEventType.VILLAGER_KILLED)&&
                Watch.recordsPlayerIncidents((Villager)(Object)this,actor))call.cancel();
    }
}
