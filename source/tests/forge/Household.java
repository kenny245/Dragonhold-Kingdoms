package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.*;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.entity.*;

/** A small player-built home, private inventory and non-mod villager.
 * Compiled into both the pre-installation writer and the upgrade checks. */
final class Household {
    static final BlockPos HOUSE=new BlockPos(-928,132,32);
    static final UUID ID=new UUID(94575,4815162342L);
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    static void load(ServerLevel w){
        var cp=new ChunkPos(HOUSE);
        w.getChunkSource().addRegionTicket(TicketType.START,cp,3,Unit.INSTANCE);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)w.getChunk(cp.x+x,cp.z+z);
    }
    static void create(ServerLevel w){
        load(w);
        for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++){
            w.setBlock(HOUSE.offset(i,-1,j),Blocks.OAK_PLANKS.defaultBlockState(),FLAGS);
            if(Math.abs(i)==4||Math.abs(j)==4)
                w.setBlock(HOUSE.offset(i,0,j),Blocks.OAK_FENCE.defaultBlockState(),FLAGS);
        }
        w.setBlock(HOUSE,Blocks.CHEST.defaultBlockState(),FLAGS);
        var chest=(ChestBlockEntity)w.getBlockEntity(HOUSE);
        chest.setCustomName(new TextComponent("远行私储"));
        chest.setItem(7,new ItemStack(Items.EMERALD,13));
        chest.setItem(18,new ItemStack(Items.DIAMOND,4));
        var bed=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST);
        w.setBlock(HOUSE.north(2),bed.setValue(BedBlock.PART,BedPart.FOOT),FLAGS);
        w.setBlock(HOUSE.north(2).east(),bed.setValue(BedBlock.PART,BedPart.HEAD),FLAGS);
        w.setBlock(HOUSE.west(2),Blocks.COMPOSTER.defaultBlockState(),FLAGS);
        var v=EntityType.VILLAGER.create(w);
        v.setUUID(ID);v.setCustomName(new TextComponent("许谷"));
        v.setNoAi(true);v.setPersistenceRequired();
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.FARMER));
        v.setVillagerXp(23);
        var offer=new MerchantOffer(new ItemStack(Items.WHEAT,17),new ItemStack(Items.EMERALD,2),8,5,.05f);
        v.getOffers().clear();v.getOffers().add(offer);offer.increaseUses();
        v.moveTo(HOUSE.getX()+2.5,HOUSE.getY(),HOUSE.getZ()+.5,0,0);
        if(!w.addFreshEntity(v))throw new AssertionError("prior resident");
    }
    static void recover(ServerLevel w)throws Exception{
        load(w);
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(PersistentEntitySectionManager<?>)field.get(w);
            manager.updateChunkStatus(new ChunkPos(HOUSE),Visibility.TICKING);
            long until=System.nanoTime()+9_000_000_000L;
            w.getServer().managedBlock(()->{manager.tick();return w.getEntity(ID)!=null||System.nanoTime()>until;});
        }
    }
    static Villager verify(ServerLevel w){
        if(!(w.getBlockEntity(HOUSE) instanceof ChestBlockEntity box)||!"远行私储".equals(box.getName().getString())||
            !box.getItem(7).is(Items.EMERALD)||box.getItem(7).getCount()!=13||
            !box.getItem(18).is(Items.DIAMOND)||box.getItem(18).getCount()!=4)
            throw new AssertionError("private inventory");
        for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++)
            if(!w.getBlockState(HOUSE.offset(i,-1,j)).is(Blocks.OAK_PLANKS)||
               (Math.abs(i)==4||Math.abs(j)==4)&&!w.getBlockState(HOUSE.offset(i,0,j)).is(Blocks.OAK_FENCE))
                throw new AssertionError("floor and fence");
        if(!w.getBlockState(HOUSE.north(2)).is(Blocks.RED_BED)||!w.getBlockState(HOUSE.north(2).east()).is(Blocks.RED_BED)||
           !w.getBlockState(HOUSE.west(2)).is(Blocks.COMPOSTER))throw new AssertionError("bed and composter");
        if(!(w.getEntity(ID) instanceof Villager v))throw new AssertionError("prior resident not visible");
        if(v.getVillagerXp()!=23||!v.isAlive()||v.getVillagerData().getProfession()!=VillagerProfession.FARMER||
           v.getCustomName()==null||!"许谷".equals(v.getCustomName().getString())||v.getOffers().size()!=1||
           v.getOffers().get(0).getUses()!=1)
            throw new AssertionError("prior resident "+v.getUUID()+" "+v.getCustomName()+" xp="+v.getVillagerXp()+
                " profession="+v.getVillagerData().getProfession()+" offers="+v.getOffers().size());
        return v;
    }
}
