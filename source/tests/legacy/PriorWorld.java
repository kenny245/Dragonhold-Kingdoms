package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.*;
import net.minecraft.world.level.storage.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.loading.ServerModLoader;

/** This fixture is a different, empty Forge mod. Dragonhold code, resources,
 * biome callbacks and mixins are absent while creating the old survival world. */
@Mod("priorworld")
public final class PriorWorld {
    public static void run(){
        try{
            if(!Boolean.getBoolean("java.awt.headless")||
               !Path.of("").toAbsolutePath().equals(Path.of(System.getProperty("check.where"))))
                throw new IllegalStateException("Fixture guard");
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();Bootstrap.validate();ServerModLoader.load();
            if(ModList.get().isLoaded("dragonkingdoms"))throw new AssertionError("unexpected installation");
            var tests=List.of(new GameTestBatch("prior",List.of(new TestFunction("prior","home","empty",1200,0L,true,h->h.succeed())),null,null));
            var access=LevelStorageSource.createDefault(Path.of(System.getProperty("check.sandbox"))).createAccess("court");
            var packs=new PackRepository(PackType.SERVER_DATA,new ServerPacksSource());
            var server=NoiseWorld.open(access,packs,tests,Long.getLong("check.seed",42L));
            if(!server.initServer())throw new AssertionError("prior server");
            var w=server.overworld();
            Household.create(w);
            Household.recover(w);Household.verify(w);
            ((ServerLevelData)w.getLevelData()).setGameTime(87654L);
            server.stopServer();
            System.out.println("CHECK FINISHED no Dragonhold, chest with 13 emeralds + 4 diamonds, level 87654, named farmer and trades");
            System.exit(0);
        }catch(Throwable problem){problem.printStackTrace();System.exit(4);}
    }
}
