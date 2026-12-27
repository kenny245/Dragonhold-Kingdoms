package realm.kingdoms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Read only the optional mod's item IDs and the ownership record on a
 * newly placed egg. Vanilla ender dragon eggs and loaded saves are untouched. */
public enum EggCare {
    FIRE,ICE,LIGHTNING;

    public static EggCare of(Item item){
        if(!ModList.get().isLoaded("iceandfire"))return null;
        var key=ForgeRegistries.ITEMS.getKey(item);
        if(key==null||!key.getNamespace().equals("iceandfire"))return null;
        return switch(key.getPath()){
            case "dragonegg_red","dragonegg_green","dragonegg_bronze","dragonegg_gray"->FIRE;
            case "dragonegg_blue","dragonegg_white","dragonegg_sapphire","dragonegg_silver"->ICE;
            case "dragonegg_electric","dragonegg_amythest","dragonegg_copper","dragonegg_black"->LIGHTNING;
            default->null;
        };
    }
    public Component tip(){
        return Component.translatable("dragonkingdoms.egg."+name().toLowerCase(java.util.Locale.ROOT));
    }
    private static int duration(){
        try{
            return Class.forName("com.github.alexthe666.iceandfire.IafConfig").getField("dragonEggTime").getInt(null);
        }catch(ReflectiveOperationException|LinkageError ignored){return 0;}
    }
    // 2.1.13 beta 5 writes OwnerUUID as text. Other builds also use
    // Minecraft's int-array encoding. Neither format requires a hard link.
    static java.util.UUID owner(CompoundTag tag){
        if(tag.hasUUID("OwnerUUID"))return tag.getUUID("OwnerUUID");
        var text=tag.getString("OwnerUUID");
        if(text.length()!=36)return null;
        try{return java.util.UUID.fromString(text);}
        catch(IllegalArgumentException malformed){return null;}
    }
    static void placed(EntityJoinLevelEvent event){
        if(event.isCanceled()||event.loadedFromDisk()||!(event.getLevel() instanceof ServerLevel world))return;
        var egg=event.getEntity();
        var id=ForgeRegistries.ENTITY_TYPES.getKey(egg.getType());
        if(id==null||!id.getPath().equals("dragon_egg")||!id.getNamespace().equals("iceandfire")||
           !ModList.get().isLoaded("iceandfire"))return;
        var tag=egg.saveWithoutId(new CompoundTag());
        var who=owner(tag);
        if(who==null||!tag.contains("Color")||tag.getInt("DragonAge")!=0)return;
        int colour=tag.getInt("Color");
        if(colour<0||colour>=12)return;
        var owner=world.getServer().getPlayerList().getPlayer(who);
        if(owner==null||owner.level()!=world||owner.distanceToSqr(egg)>64)return;
        var kind=values()[colour/4];
        var tips=owner.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        String key="DragonholdEggTip"+kind.name();
        if(tips.getBoolean(key))return;
        tips.putBoolean(key,true);
        owner.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG,tips);
        owner.displayClientMessage(kind.tip(),false);
        int time=duration();
        if(time>0)owner.displayClientMessage(Component.translatable("dragonkingdoms.egg.duration",(time+19L)/20),false);
    }
}
