package realm.kingdoms;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Optional Ice & Fire integration through registry identities. Never register a second
 * profession or replace trades. The workstation and profession fall back as a pair. */
public final class Scriptorium {
    private static final ResourceLocation SCRIBE=ResourceLocation.tryParse("iceandfire:scribe");
    private static final ResourceLocation DESK=ResourceLocation.tryParse("iceandfire:lectern");
    private Scriptorium(){}
    /** Both generations can have a profession. A zombie villager also
     * holds VillagerData, but is never a resident or a keeper. */
    public static VillagerData profile(Entity actor){
        if(actor instanceof Human h)return h.getVillagerData();
        return actor instanceof Villager v?v.getVillagerData():null;
    }
    public static boolean isScribe(VillagerProfession profession){
        return SCRIBE.equals(BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession));
    }
    static int trade(VillagerProfession profession){
        var key=BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession);
        if(SCRIBE.equals(key))return Goods.SCRIBE;
        return key!=null&&key.getNamespace().equals("minecraft")?Goods.profession(key.getPath()):0;
    }
    static Block desk(){
        var author=BuiltInRegistries.VILLAGER_PROFESSION.getOptional(SCRIBE).orElse(null);
        var desk=BuiltInRegistries.BLOCK.getOptional(DESK).orElse(null);
        if(author!=null&&desk!=null&&PoiTypes.forState(desk.defaultBlockState()).filter(author.heldJobSite()).isPresent())return desk;
        return Blocks.LECTERN;
    }
    static VillagerProfession profession(String job,Block workplace){
        if(job.equals("scribe"))return workplace==Blocks.LECTERN?VillagerProfession.LIBRARIAN:
            BuiltInRegistries.VILLAGER_PROFESSION.getOptional(SCRIBE).orElse(VillagerProfession.LIBRARIAN);
        return BuiltInRegistries.VILLAGER_PROFESSION.get(ResourceLocation.tryParse("minecraft:"+job));
    }
}
