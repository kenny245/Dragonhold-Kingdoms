package realm.kingdoms;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** No optional class literals, mixins, recipe lookups or eager registry reads. */
final class Delight {
    private Delight(){}
    static boolean loaded(){return ModList.get().isLoaded("farmersdelight");}
    static Item item(MarketGoods.Product p){
        if(p==null||p.optional()&&!loaded())return Items.AIR;
        var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(p.item()));
        return item==null?Items.AIR:item;
    }
    static boolean active(MarketGoods.Product p){
        if(!p.optional())return true;
        var item=item(p);
        if(item==Items.AIR)return false;
        // Older FD versions lack some food tags. In that case only the
        // explicitly configured registry IDs may act as the fallback.
        if(p.tag()==null)return true;
        var key=TagKey.create(Registries.ITEM,ResourceLocation.tryParse(p.tag()));
        var tags=ForgeRegistries.ITEMS.tags();
        return tags==null||!tags.isKnownTagName(key)||new ItemStack(item).is(key);
    }
    static List<MarketGoods.Product> goods(){
        return MarketGoods.CONFIG.products().stream().filter(Delight::active).toList();
    }
}
