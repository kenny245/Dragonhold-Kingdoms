package realm.kingdoms;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.*;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.*;

/** Exercise actual 1.20 registry/dimension loading for the saved and fresh fixtures. */
final class NoiseWorld {
    static GameTestServer open(LevelStorageSource.LevelStorageAccess access,PackRepository packs,
            List<GameTestBatch> tests,long seed)throws Exception{
        boolean saved=Files.exists(access.getLevelPath(LevelResource.LEVEL_DATA_FILE));
        var config=saved?Objects.requireNonNull(access.getDataConfiguration()):WorldDataConfiguration.DEFAULT;
        var data=new WorldLoader.PackConfig(packs,config,false,!saved);
        var setup=new WorldLoader.InitConfig(data,Commands.CommandSelection.DEDICATED,4);
        WorldLoader.WorldDataSupplier<WorldData> source=context->{
            var lookup=context.datapackWorldgen();
            var stems=context.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM);
            if(saved){
                var ops=RegistryOps.create(NbtOps.INSTANCE,lookup);
                var read=Objects.requireNonNull(access.getDataTag(ops,context.dataConfiguration(),stems,lookup.allRegistriesLifecycle()));
                return new WorldLoader.DataLoadOutput<>(read.getFirst(),read.getSecond().dimensionsRegistryAccess());
            }
            String phase=System.getProperty("check.phase");
            var preset=switch(phase){
                case "worldFlat"->WorldPresets.FLAT;
                case "worldLarge"->WorldPresets.LARGE_BIOMES;
                default->WorldPresets.NORMAL;
            };
            var selected=lookup.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(preset).value().createWorldDimensions();
            if(phase.equals("worldSingle")){
                var biomes=lookup.registryOrThrow(Registries.BIOME);
                var fixed=new FixedBiomeSource(biomes.getHolderOrThrow(Biomes.PLAINS));
                var settings=lookup.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
                selected=selected.replaceOverworldGenerator(lookup,new NoiseBasedChunkGenerator(fixed,settings));
            }
            var loaded=selected.bake(stems);
            var settings=new LevelSettings("Frontier check",GameType.SURVIVAL,false,Difficulty.NORMAL,false,new GameRules(),context.dataConfiguration());
            var options=new WorldOptions(seed,!phase.equals("worldNoStructures"),false);
            var level=new PrimaryLevelData(settings,options,loaded.specialWorldProperty(),lookup.allRegistriesLifecycle().add(loaded.lifecycle()));
            return new WorldLoader.DataLoadOutput<>(level,loaded.dimensionsRegistryAccess());
        };
        var stem=WorldLoader.load(setup,source,WorldStem::new,Util.backgroundExecutor(),Runnable::run).get();
        var registries=stem.registries().compositeAccess();
        var generator=registries.registryOrThrow(Registries.LEVEL_STEM).getOrThrow(net.minecraft.world.level.dimension.LevelStem.OVERWORLD).generator();
        String profile=System.getProperty("check.profile","");
        long count=generator.getBiomeSource().possibleBiomes().stream().filter(b->
            b.unwrapKey().orElseThrow().location().getNamespace().equals(profile)).count();
        System.out.println("CHECK Noise world "+System.getProperty("check.phase")+" from disk="+saved+" profile="+profile+" possible="+count);
        var spawn=new BlockPos(0,80,-56);
        if((seed!=-5377699103830758403L||!profile.isEmpty())&&generator instanceof NoiseBasedChunkGenerator g)
            spawn=RandomState.create(g.generatorSettings().value(),registries.registryOrThrow(Registries.NOISE).asLookup(),
                stem.worldData().worldGenOptions().seed()).sampler().findSpawnPosition();
        return new GameTestServer(Thread.currentThread(),access,packs,stem,tests,spawn);
    }
}
