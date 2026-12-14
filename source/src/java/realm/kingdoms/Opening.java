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
            Site.chart(w).fresh=true;
    }
    static String restriction(ServerLevel w,Site.Atlas chart,boolean guard){
        if(chart.sites.isEmpty()){
            if(!w.getServer().getWorldData().worldGenSettings().generateFeatures())
                return "本世界关闭了生成结构，无法建立据点或拓境。请在创建世界时开启生成结构。";
            return "原银汐王城保留原貌。请另建世界并选择「龙冠新境」。";
        }
        if(guard)return "";
        if(!chart.home)return "本版仅在新境开放拓境。可另建世界，点击右上角「龙冠新境」。";
        if(!(w.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g)||
           !g.stable(w.getSeed(),NoiseGeneratorSettings.OVERWORLD))
            return "此地形不适用新境勘测图。请用默认主世界和生成结构创建新境。";
        if(chart.fresh||!Files.notExists(BookIO.directory(w).resolve(Ledger.KEY+".dat"),LinkOption.NOFOLLOW_LINKS))return "";
        return "这是既有世界，未启用拓境。请保留原档，在创建世界页另选「龙冠新境」。";
    }
}
