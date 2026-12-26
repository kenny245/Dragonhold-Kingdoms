package realm.kingdoms;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.Direction;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** No optional class literals, mixins, recipe lookups or eager registry reads. */
final class Delight {
    private Delight(){}
    static boolean loaded(){return ModList.get()!=null&&ModList.get().isLoaded("farmersdelight");}
    private static Block furniture(String key){
        if(loaded()){
            var ids=key.equals("basket")?List.of("basket","wooden_basket","bamboo_basket"):List.of(key);
            for(var id:ids){
                var block=ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryParse("farmersdelight:"+id));
                if(block!=null&&block!=Blocks.AIR)return block;
            }
        }
        return switch(key){
            case "carrot_crate","potato_crate","onion_crate","tomato_crate","cabbage_crate"->Blocks.BARREL;
            case "basket"->Blocks.COMPOSTER;
            case "stove"->Blocks.SMOKER;
            case "cooking_pot"->Blocks.CAULDRON;
            case "cutting_board"->Blocks.OAK_PRESSURE_PLATE;
            case "roast_chicken_block","honey_glazed_ham_block","shepherds_pie_block"->Blocks.CAKE;
            default->throw new IllegalArgumentException("Unknown market slot "+key);
        };
    }
    static BlockState decoration(String[] tokens,Rotation rotation){
        var state=furniture(tokens[0].substring(3)).defaultBlockState();
        if(tokens.length>1){
            var direction=Objects.requireNonNull(Direction.byName(tokens[1].substring("facing=".length())));
            if(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
                state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,direction);
            else if(state.hasProperty(BlockStateProperties.FACING))
                state=state.setValue(BlockStateProperties.FACING,direction);
        }
        return state.rotate(rotation);
    }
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
