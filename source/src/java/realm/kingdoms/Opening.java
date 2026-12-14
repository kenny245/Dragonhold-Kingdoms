package realm.kingdoms;

import java.nio.file.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.*;
import net.minecraftforge.event.world.WorldEvent;

/** A seed describes terrain, never permission to change an existing world.
 * Forge announces the first spawn before normal chunk decoration. An existing
 * frontier continues via its own saved ledger, including the original starter. */
final class Opening {
    private Opening(){}
    static void spawn(WorldEvent.CreateSpawnPosition event){
        if(event.getWorld() instanceof ServerLevel w&&w.dimension()==Level.OVERWORLD&&!event.getSettings().isInitialized())
            Site.birth(w);
    }
    static boolean recorded(ServerLevel w){
        return !Files.notExists(BookIO.directory(w).resolve(Ledger.KEY+".dat"),LinkOption.NOFOLLOW_LINKS);
    }
    static String restriction(ServerLevel w,Site.Atlas chart,boolean guard){
        if(chart.sites.isEmpty()){
            if(!w.getServer().getWorldData().worldGenSettings().generateFeatures())
                return "本世界关闭了生成结构，无法建立据点或拓境。请在创建世界时开启生成结构。";
            return "原银汐王城保留原貌。请另建世界并选择「龙冠新境」。";
        }
        if(guard)return "";
        if(!(w.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g)||
           !g.stable(w.getSeed(),NoiseGeneratorSettings.OVERWORLD))
            return "此生成器暂不支持拓境。可查看已有据点，或用默认主世界开启生成结构另建世界。";
        if(chart.fresh||recorded(w))return "";
        return "这是既有世界，未启用拓境。请保留原档，在创建世界页另选「龙冠新境」。";
    }
}
