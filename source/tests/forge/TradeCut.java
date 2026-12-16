package realm.kingdoms.mixin;

import java.nio.file.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the explicitly named disposable game-test JAR installs this cut.
 * Preserve the new player alone, before the market receives its receipt. */
@Mixin(targets="realm.kingdoms.TradeBook",remap=false)
public abstract class TradeCut {
    @Inject(method="mark",at=@At("RETURN"),remap=false,require=1)
    private void fixture$trade(ServerPlayer p,long id,CallbackInfo ci)throws java.io.IOException{
        String phase=System.getProperty("check.phase","");
        if(!Boolean.getBoolean("java.awt.headless")||!java.util.Set.of("crownTradeBag","crownTradeHorse","crownTradeRoom").contains(phase))return;
        Path dir=Path.of(System.getProperty("check.sandbox"));
        NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),dir.resolve("customer.nbt").toFile());
        System.out.println("CHECK EXPECTED CUT "+phase);System.out.flush();
        Runtime.getRuntime().halt(86);
    }
}
