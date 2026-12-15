package dragonhold.test;

import java.util.concurrent.Callable;
import net.minecraftforge.fml.loading.targets.ForgeServerLaunchHandler;
import net.minecraftforge.fml.loading.targets.ForgeClientLaunchHandler;

/**
 * A local Forge test target. Only use the installation's existing jar layout.
 * It is a server distribution. It cannot start Minecraft's client, a display,
 * a network listener, an integrated client, or the dedicated server entry point.
 */
public final class TestTarget extends ForgeServerLaunchHandler {
    @Override public String name(){return "dragonholdchecks";}
    @Override public LocatedPaths getMinecraftPaths(){
        return new ForgeClientLaunchHandler().getMinecraftPaths();
    }
    @Override public Callable<Void> launchService(String[] args,ModuleLayer layer){
        return ()->{
            if(!Boolean.getBoolean("java.awt.headless")||!getDist().isDedicatedServer())
                throw new IllegalStateException("Only headless server checks are allowed");
            boolean bare="beforeWorld".equals(System.getProperty("check.phase"));
            var mod=layer.findModule(bare?"priorworld":"dragonkingdoms").orElseThrow();
            var entry=Class.forName(mod,bare?"realm.kingdoms.PriorWorld":"realm.kingdoms.ForgeCheck");
            entry.getMethod("run").invoke(null);
            return null;
        };
    }
}