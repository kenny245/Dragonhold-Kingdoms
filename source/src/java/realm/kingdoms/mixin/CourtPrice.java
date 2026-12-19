package realm.kingdoms.mixin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import realm.kingdoms.Quote;

/** The merchant offer packet sends the getter in the trade packet, but serializes the original field
 * in createTag. Returning a matched pair keeps client autofill and payment equal. */
@Mixin(value=MerchantOffer.class,remap=false)
public abstract class CourtPrice implements Quote {
    @Unique private int dragonhold$amount;
    @Unique private int dragonhold$packet;
    @Override public void dragonhold$quote(int amount,int packet){
        dragonhold$amount=amount;dragonhold$packet=packet;
    }
    @Inject(method={"m_45358_()Lnet/minecraft/world/item/ItemStack;","getCostA()Lnet/minecraft/world/item/ItemStack;"},
            at=@At("RETURN"),cancellable=true,remap=false,require=1)
    private void dragonhold$amount(CallbackInfoReturnable<ItemStack> cir){
        if(dragonhold$amount<=0)return;
        ItemStack result=cir.getReturnValue().copy();
        result.setCount(dragonhold$amount);
        cir.setReturnValue(result);
    }
    @Inject(method={"m_45377_()I","getSpecialPriceDiff()I"},at=@At("RETURN"),cancellable=true,remap=false,require=1)
    private void dragonhold$price(CallbackInfoReturnable<Integer> cir){
        if(dragonhold$amount>0)cir.setReturnValue(dragonhold$packet);
    }
}
