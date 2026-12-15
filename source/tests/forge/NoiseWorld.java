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
            // Like CreateWorldScreen, first select a seed and preset against
            // built-in data. Then let the world's actual registry loader resolve
            // the dimension entries supplied by generator packs.
            var lookup=RegistryAccess.BUILTIN.get();
            var gen=WorldGenSettings.makeDefault(lookup).withSeed(false,OptionalLong.of(seed));
            switch(System.getProperty("check.phase")){
                case "worldNoStructures" -> gen=gen.withFeaturesToggled();
                case "worldFlat","worldLarge","worldSingle" -> {
                    var structures=lookup.registryOrThrow(Registry.STRUCTURE_SET_REGISTRY);
                    var biomes=lookup.registryOrThrow(Registry.BIOME_REGISTRY);
                    var type=lookup.registryOrThrow(Registry.DIMENSION_TYPE_REGISTRY);
                    var over=switch(System.getProperty("check.phase")){
                        case "worldFlat"->new net.minecraft.world.level.levelgen.FlatLevelSource(structures,
                            net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings.getDefault(biomes,structures));
                        case "worldSingle"->new net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator(
                            structures,lookup.registryOrThrow(Registry.NOISE_REGISTRY),
                            new net.minecraft.world.level.biome.FixedBiomeSource(
                                biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS)),seed,
                            lookup.registryOrThrow(Registry.NOISE_GENERATOR_SETTINGS_REGISTRY)
                                .getHolderOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD));
                        default->WorldGenSettings.makeOverworld(lookup,seed,net.minecraft.world.level.levelgen.NoiseGeneratorSettings.LARGE_BIOMES);
                    };
                    gen=new WorldGenSettings(seed,true,false,WorldGenSettings.withOverworld(type,gen.dimensions(),over));
                }
            }
            var settings=new LevelSettings("Frontier check",GameType.SURVIVAL,false,Difficulty.NORMAL,false,new GameRules(),config);
            var registries=RegistryAccess.builtinCopy();
            var input=RegistryOps.create(JsonOps.INSTANCE,lookup);
            var output=RegistryOps.createAndLoad(JsonOps.INSTANCE,registries,resources);
            var selected=WorldGenSettings.CODEC.encodeStart(input,gen).setLifecycle(Lifecycle.stable())
                .flatMap(json->WorldGenSettings.CODEC.parse(output,json));
            var loaded=selected.getOrThrow(false,System.err::println);
            String profile=System.getProperty("check.profile","");
            if(!profile.isEmpty()){
                long count=loaded.overworld().getBiomeSource().possibleBiomes().stream().filter(b->
                    b.unwrapKey().orElseThrow().location().getNamespace().equals(profile)).count();
                System.out.println("CHECK Preset after datapacks "+profile+" possible="+count+" seed="+loaded.seed());
            }
            return Pair.of(new PrimaryLevelData(settings,loaded,selected.lifecycle()),registries.freeze());
        };
        var stem=WorldStem.load(setup,saved?WorldStem.DataPackConfigSupplier.loadFromWorld(access):()->DataPackConfig.DEFAULT,
                saved?WorldStem.WorldDataSupplier.loadFromWorld(access):fresh,Util.backgroundExecutor(),Runnable::run).get();
        stem.updateGlobals();
        System.out.println("CHECK Noise world "+System.getProperty("check.phase")+" from disk="+saved);
        var spawn=seed==-5377699103830758403L&&System.getProperty("check.profile","").isEmpty()?new BlockPos(0,80,-56):
            stem.worldData().worldGenSettings().overworld().climateSampler().findSpawnPosition();
        return new GameTestServer(Thread.currentThread(),access,packs,stem,tests,spawn);
    }
}
