package realm.kingdoms;

import java.io.IOException;
import java.nio.file.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.*;
import net.minecraftforge.event.world.WorldEvent;

/** A seed describes terrain, never permission to change an existing world.
 * Forge announces the first spawn before normal chunk decoration. An existing
 * frontier continues via its own saved ledger, including the original starter. */
enum Opening {
    ACTIVE(""),
    ASK("这是既有世界。请先备份完整存档，再由存档主人按图志键 → Tab 查看接入说明。"),
    NO_STRUCTURES("本世界关闭了生成结构，无法建立据点或拓境。请在创建世界时开启生成结构。"),
    ORIGINAL("原银汐王城保留原貌。请另建世界并选择「龙冠新境」。"),
    GENERATOR("此生成器暂不支持拓境。可查看已有据点，或用默认主世界开启生成结构另建世界。");

    final String message;
    Opening(String message){this.message=message;}
    static boolean owner(ServerPlayer player,ServerLevel world){
        return player.level==world&&player.isAlive()&&!player.isRemoved()&&!player.isSpectator()&&Court.owner(player);
    }
    static void spawn(WorldEvent.CreateSpawnPosition event){
        if(!(event.getWorld() instanceof ServerLevel w)||w.dimension()!=Level.OVERWORLD||event.getSettings().isInitialized())return;
        // Imported worlds sometimes leave the spawn uninitialised despite
        // already having explored chunks. Require a real fresh start.
        var region=BookIO.directory(w).resolveSibling("region");
        if(!Files.notExists(region,LinkOption.NOFOLLOW_LINKS)){
            try(var files=Files.newDirectoryStream(region,"*.mca")){
                if(files.iterator().hasNext())return;
            }catch(IOException|DirectoryIteratorException unavailable){return;}
        }
        Site.birth(w);
    }
    static boolean recorded(ServerLevel w){
        return !Files.notExists(BookIO.directory(w).resolve(Ledger.KEY+".dat"),LinkOption.NOFOLLOW_LINKS);
    }
    static Opening check(ServerLevel w,Site.Atlas chart,boolean guard){
        if(chart.sites.isEmpty())return w.getServer().getWorldData().worldGenSettings().generateFeatures()?ORIGINAL:NO_STRUCTURES;
        if(guard)return ACTIVE;
        if(!(w.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g)||
           !g.stable(w.getSeed(),NoiseGeneratorSettings.OVERWORLD))return GENERATOR;
        return chart.fresh||recorded(w)?ACTIVE:ASK;
    }
}
