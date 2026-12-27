package realm.kingdoms.mixin;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-only role fixture on Mojang's GameTestServer. Never targets a
 * dedicated or integrated game server. Only included in the isolated host test. */
@Mixin(value=GameTestServer.class,remap=false)
public abstract class FixtureHost {
    @Inject(method={"m_6982_()Z","isDedicatedServer()Z"},at=@At("HEAD"),remap=false,cancellable=true,require=1)
    private void fixture$dedicated(CallbackInfoReturnable<Boolean> result){
        if(Boolean.getBoolean("java.awt.headless")&&"crownAuthority".equals(System.getProperty("check.phase"))&&
                Boolean.getBoolean("check.dedicated"))result.setReturnValue(true);
    }
    @Inject(method={"m_7779_(Lcom/mojang/authlib/GameProfile;)Z","isSingleplayerOwner(Lcom/mojang/authlib/GameProfile;)Z"},
            at=@At("HEAD"),remap=false,cancellable=true,require=1)
    private void fixture$host(GameProfile subject,CallbackInfoReturnable<Boolean> result){
        String phase=System.getProperty("check.phase","");
        if(Boolean.getBoolean("java.awt.headless")&&(phase.equals("ownerOrders")||phase.equals("ownerOrdersice")||phase.startsWith("crown")||phase.startsWith("world"))
            &&subject!=null&&new UUID(45,781).equals(subject.getId())&&"CourtGuest".equals(subject.getName()))
            result.setReturnValue(true);
    }
}
