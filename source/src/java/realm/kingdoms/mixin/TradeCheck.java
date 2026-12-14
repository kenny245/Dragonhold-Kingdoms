package realm.kingdoms.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import realm.kingdoms.Watch;

/** MerchantMenu inherits clicked. Recheck a managed quote before any
 * result is moved, including the first quick-move purchase. */
@Mixin(value=AbstractContainerMenu.class,remap=false)
public abstract class TradeCheck {
    @Inject(method={"m_150399_(IILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/entity/player/Player;)V",
                    "clicked(IILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/entity/player/Player;)V"},
            at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void dragonhold$trade(int slot,int button,ClickType click,Player actor,CallbackInfo ci){
        if((Object)this instanceof MerchantMenu menu&&actor instanceof ServerPlayer p&&!Watch.validTrade(p,menu))ci.cancel();
    }
}
