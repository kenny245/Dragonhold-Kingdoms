package realm.kingdoms;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;
import com.google.gson.Gson;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Reuse the borough compiler's material names. A skin is independent of
 * occupation: signs, banners, workstations, crops and lights keep their roles. */
final class Architecture {
    private record Materials(String wood,String beam,String wall,String stone,String wattle,
                             String roof,String rib,String dye,String accent,String glass){}
    private static final Materials[] SETS=load();
    private static Materials[] load(){
        try(var reader=Crown.resource("architecture.json")){
            return new Gson().fromJson(reader,Materials[].class);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }

    private static final Architecture DEFAULT=new Architecture();
    private final Map<Block,Block> blocks=new IdentityHashMap<>();

    static Architecture of(int source,int target,boolean capital){
        return of(source,target,capital,false);
    }
    static Architecture of(int source,int target,boolean capital,boolean assigned){
        if(source==target||target==0&&!assigned)return DEFAULT;
        var style=new Architecture();
        var from=SETS[source];
        var to=SETS[target];
        style.timber(from.wood,to.wood);
        style.timber(from.beam,to.beam);
        style.roof(from.roof,to.roof);
        style.roof(from.rib,to.rib);
        style.swap(from.wall,to.wall);
        style.swap(from.stone,to.stone);
        style.swap(from.wattle,to.wattle);
        style.swap(from.glass+"_stained_glass",to.glass+"_stained_glass");
        style.swap(from.glass+"_stained_glass_pane",to.glass+"_stained_glass_pane");
        if(assigned)style.swap(from.dye+"_wool",to.dye+"_wool");
        style.swap(from.accent+"_wool",to.accent+"_wool");
        style.swap(from.dye+"_carpet",to.dye+"_carpet");
        // Hand-built capitals predate the common market kit.
        if(capital)switch(source){
            case 2->{
                style.timber("spruce",to.wood);
                style.swap("polished_diorite",to.stone);
                style.roof("deepslate_tile",to.roof);
            }
            case 3->style.timber("dark_oak",to.beam);
            case 4->{
                style.timber("spruce",to.wood);
                style.timber("oak",to.wood);
                style.swap("stripped_oak_wood",to.wattle);
            }
            case 5->{
                style.timber("jungle",to.wood);
                style.timber("dark_oak",to.beam);
                style.swap("smooth_sandstone",to.wall);
                style.swap("bricks",to.stone);
            }
            case 6->style.swap("sandstone",to.wall);
            case 7->style.swap("polished_andesite",to.stone);
        }
        return style;
    }
    private static Block lookup(String name){
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse("minecraft:"+name)).orElseThrow();
    }
    private void swap(String source,String target){
        blocks.put(lookup(source),lookup(target));
    }
    private void timber(String source,String target){
        for(var suffix:List.of("_log","_wood","_planks","_stairs","_slab","_fence","_fence_gate","_trapdoor","_door"))
            swap(source+suffix,target+suffix);
        for(var suffix:List.of("_log","_wood"))swap("stripped_"+source+suffix,"stripped_"+target+suffix);
    }
    private static String solid(String roof){
        return switch(roof){
            case "brick","mossy_stone_brick","deepslate_tile","prismarine_brick","polished_blackstone_brick"->roof+"s";
            case "purpur"->"purpur_block";
            case "dark_oak","spruce"->roof+"_planks";
            default->roof;
        };
    }
    private void roof(String source,String target){
        swap(source+"_stairs",target+"_stairs");
        swap(source+"_slab",target+"_slab");
        // Shared wood is used for floors, counters and house upgrade slots.
        if(!solid(source).endsWith("_planks"))swap(solid(source),solid(target));
    }
    BlockState apply(BlockState original){
        var replacement=blocks.get(original.getBlock());
        return replacement==null?original:replacement.withPropertiesOf(original);
    }
}
