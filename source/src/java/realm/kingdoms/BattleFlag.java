package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Vanilla display packets render a raised standard without placing a block,
 * editing a player's structure, dropping an item or saving a second owner. */
final class BattleFlag {
    private static ListTag vector(float... values){
        var v=new ListTag();
        for(float f:values)v.add(FloatTag.valueOf(f));
        return v;
    }
    private static CompoundTag transform(float x,float y,float z){
        var a=new CompoundTag();
        var trs=new CompoundTag();
        trs.put("scale",vector(x,y,z));trs.put("translation",vector(0,0,0));
        trs.put("left_rotation",vector(0,0,0,1));trs.put("right_rotation",vector(0,0,0,1));
        a.put("transformation",trs);
        a.putFloat("view_range",1.6f);
        return a;
    }
    private static final class Pole extends Display.BlockDisplay {
        Pole(ServerLevel w,BlockPos p){
            super(EntityType.BLOCK_DISPLAY,w);
            var n=transform(.19f,5.2f,.19f);
            n.put("block_state",NbtUtils.writeBlockState(Blocks.DARK_OAK_LOG.defaultBlockState()));
            readAdditionalSaveData(n);setPos(p.getX()+.405,p.getY(),p.getZ()+.405);
        }
        @Override public boolean shouldBeSaved(){return false;}
    }
    private static final class Cloth extends Display.ItemDisplay {
        Cloth(ServerLevel w){
            super(EntityType.ITEM_DISPLAY,w);
            var n=transform(2.5f,2.5f,2.5f);
            // Keep the vanilla nameplate above the crossbar and the cloth
            // in front of the pole from any horizontal viewing angle.
            n.getCompound("transformation").put("translation",vector(0,-3.95f,.42f));
            n.getCompound("transformation").put("right_rotation",vector(0,1,0,0));
            n.putString("billboard","vertical");
            readAdditionalSaveData(n);
        }
        @Override public boolean shouldBeSaved(){return false;}
    }
    private final BlockPos at;
    private final Pole pole;
    private final Cloth cloth;
    private int dye=-1,step=-1;
    BattleFlag(ServerLevel world,BlockPos p,int flag){
        at=p;pole=new Pole(world,p);cloth=new Cloth(world);
        set(flag,0);
        if(!world.addFreshEntity(pole)||!world.addFreshEntity(cloth))remove();
    }
    boolean valid(){return pole.isAlive()&&cloth.isAlive()&&pole.isAddedToWorld()&&cloth.isAddedToWorld();}
    void remove(){pole.discard();cloth.discard();}
    void set(int flag,int phase){
        if(dye!=flag){
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.tryParse("minecraft:"+Crown.of(flag).dye()+"_banner"));
            var banner=new ItemStack(item);
            banner.addTagElement("BlockEntityTag",Devices.heraldry(flag));
            cloth.getSlot(0).set(banner);
            cloth.setCustomName(Component.translatable("dragonkingdoms.siege.standard",Component.translatable("dragonkingdoms.atlas.realm."+flag)));
            cloth.setCustomNameVisible(true);
            dye=flag;
        }
        if(step!=phase){
            step=phase;
            cloth.setPos(at.getX()+.5,at.getY()+7.70-2.5*phase/45.0,at.getZ()+.5);
        }
    }
}
