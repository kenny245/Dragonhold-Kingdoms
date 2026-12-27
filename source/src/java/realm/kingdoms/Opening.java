package realm.kingdoms;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.*;
import net.minecraftforge.event.level.LevelEvent;

/** A seed describes terrain, never permission to change an existing world.
 * Forge announces the first spawn before normal chunk decoration. An existing
 * frontier continues via its own saved ledger, including the original starter. */
enum Opening {
    ACTIVE(""),
    DAMAGED("大陆布局无法读取。原件已保留，请还原匹配的世界与地形设置。"),
    ASK("这是既有世界。请先备份完整存档，再由国王按图志键 → Tab 查看接入说明。"),
    NO_STRUCTURES("本世界关闭了生成结构，无法建立据点或拓境。请在创建世界时开启生成结构。"),
    ORIGINAL("原银汐王城保留原貌。请另建世界并选择「龙冠新境」。"),
    FLAT("超平坦世界缺少拓境所需的自然地形。已有据点可继续使用。完整拓境请另选默认主世界。"),
    ONE_BIOME("单一生物群系暂不开放拓境。可继续查看据点，或改用默认主世界另开存档。"),
    HEIGHT("此世界的海拔或建造高度超出了勘测范围。现有据点可继续使用，拓境请另用默认主世界。"),
    GENERATOR("此生成器未通过拓境勘测。可继续查看据点，或用默认主世界开启生成结构另建世界。");

    final String message;
    Opening(String message){this.message=message;}
    static boolean owner(ServerPlayer player,ServerLevel world){
        return player.level()==world&&player.isAlive()&&!player.isRemoved()&&!player.isSpectator()&&Court.owner(player);
    }
    static void spawn(LevelEvent.CreateSpawnPosition event){
        if(!(event.getLevel() instanceof ServerLevel w)||w.dimension()!=Level.OVERWORLD||event.getSettings().isInitialized())return;
        // Imported worlds sometimes leave the spawn uninitialised despite
        // already having explored chunks. Require a real fresh start.
        var region=BookIO.directory(w).resolveSibling("region");
        if(!Files.notExists(region,LinkOption.NOFOLLOW_LINKS)){
            try(var files=Files.newDirectoryStream(region,"*.mca")){
                if(files.iterator().hasNext())return;
            }catch(IOException|DirectoryIteratorException unavailable){return;}
        }
        Site.birth(w);
        Accession.begin(w);
    }
    static boolean recorded(ServerLevel w){
        return !Files.notExists(BookIO.directory(w).resolve(Ledger.KEY+".dat"),LinkOption.NOFOLLOW_LINKS);
    }
    /** The original map has either no survey or a v1 survey. Since CP1 a
     * continental survey (v2) needs its own plan even on the Northwind seed.
     * World generation can reach this before Watch. Read just the survey version.
     * Calling Ledger.get would ask for this same atlas to validate the routes. */
    static void verifyLegacyMap(ServerLevel w)throws IOException{
        var file=BookIO.directory(w).resolve(Ledger.KEY+".dat");
        var survey=new CollectFields(new FieldSelector("data","Terrain",IntTag.TYPE,"Edition"));
        try(var input=new BufferedInputStream(Files.newInputStream(file))){
            input.mark(2);
            boolean compressed=input.read()==0x1f&&input.read()==0x8b;
            input.reset();
            if(compressed)NbtIo.parseCompressed(input,survey);
            else NbtIo.parse(new DataInputStream(input),survey);
        }
        if(!(survey.getResult() instanceof CompoundTag root)||!root.contains("data",Tag.TAG_COMPOUND))
            throw new IOException("Unreadable frontier survey in "+file);
        var data=root.getCompound("data");
        if(data.contains("Terrain")&&data.getCompound("Terrain").getInt("Edition")!=1)
            throw new IOException("Missing continental plan or incompatible survey in "+file);
    }
    static Opening generator(ServerLevel w){
        var g=w.getChunkSource().getGenerator();
        if(g instanceof FlatLevelSource)return FLAT;
        if(!(g instanceof NoiseBasedChunkGenerator noise))return GENERATOR;
        if(g.getBiomeSource() instanceof net.minecraft.world.level.biome.FixedBiomeSource)return ONE_BIOME;
        if(g.getSeaLevel()!=63||w.getMinBuildHeight()!=-64||w.getMaxBuildHeight()!=320)return HEIGHT;
        return noise.stable(NoiseGeneratorSettings.OVERWORLD)?
            ACTIVE:GENERATOR;
    }
    static boolean altered(ServerLevel w){
        return w.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().stream()
            .anyMatch(key->key.unwrapKey().map(k->!k.location().getNamespace().equals("minecraft")).orElse(true));
    }
    static Opening check(ServerLevel w,Site.Atlas chart,boolean guard){
        if(chart.broken)return DAMAGED;
        if(chart.sites.isEmpty())return w.getServer().getWorldData().worldGenOptions().generateStructures()?ORIGINAL:NO_STRUCTURES;
        if(guard)return ACTIVE;
        var reason=generator(w);
        if(reason!=ACTIVE)return reason;
        return chart.fresh||recorded(w)||Accession.approved(w)?ACTIVE:ASK;
    }
}
