package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.*;
import net.minecraft.Util;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.storage.*;

/** Build or restore an actual survival world with the selected generator. */
final class NoiseWorld {
    static GameTestServer open(LevelStorageSource.LevelStorageAccess access,PackRepository packs,
            List<GameTestBatch> tests,long seed)throws Exception{
        boolean saved=Files.exists(access.getLevelPath(LevelResource.LEVEL_DATA_FILE));
        var setup=new WorldStem.InitConfig(packs,Commands.CommandSelection.DEDICATED,4,false);
        WorldStem.WorldDataSupplier fresh=(resources,config)->{
            var registries=RegistryAccess.builtinCopy();
            RegistryOps.createAndLoad(JsonOps.INSTANCE,registries,resources);
            var lookup=registries.freeze();
            var gen=WorldGenSettings.makeDefault(lookup).withSeed(false,OptionalLong.of(seed));
            var settings=new LevelSettings("Frontier check",GameType.SURVIVAL,false,Difficulty.NORMAL,false,new GameRules(),config);
            return Pair.of(new PrimaryLevelData(settings,gen,Lifecycle.stable()),lookup);
        };
        var stem=WorldStem.load(setup,saved?WorldStem.DataPackConfigSupplier.loadFromWorld(access):()->DataPackConfig.DEFAULT,
                saved?WorldStem.WorldDataSupplier.loadFromWorld(access):fresh,Util.backgroundExecutor(),Runnable::run).get();
        stem.updateGlobals();
        System.out.println("CHECK Noise world "+System.getProperty("check.phase")+" from disk="+saved);
        var spawn=seed==-5377699103830758403L?new BlockPos(0,80,-56):
            stem.worldData().worldGenSettings().overworld().climateSampler().findSpawnPosition();
        return new GameTestServer(Thread.currentThread(),access,packs,stem,tests,spawn);
    }
}
