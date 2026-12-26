package realm.kingdoms;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static realm.kingdoms.ForgeCheck.*;

/** Keep a genuine block-entity claim through removal and reinstallation. */
final class OptionalClaims {
    static void run(ServerLevel w,String phase)throws Exception{
        ok(Delight.loaded()!=phase.equals("optionalOff"),"registry profile");
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);
        ok(watch.court!=null&&!watch.chart.broken,"court available "+watch.unavailable);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var ledger=watch.frontier.ledger;
        var at=new BlockPos(900,65,8);
        var old=BookIO.directory(w).resolve("original-state.dat").toFile();
        w.getChunkAt(at);
        if(phase.equals("optionalWrite")){
            w.setBlock(at.below(),Blocks.STONE.defaultBlockState(),2);
            var board=Delight.decoration(new String[]{"fd:cutting_board","facing=east"},Rotation.NONE);
            ok(board.hasBlockEntity()&&w.setBlock(at,board,2),"cutting board");
            var p=JournalChecks.hero(w,76,at);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));
            var hit=new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false);
            MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,at,hit));
            ok(w.getBlockState(at)==board,"right click alone kept the block");
            NbtIo.writeCompressed(NbtUtils.writeBlockState(board),old);
            ledger.sim.realms[0].grain=53;
        }
        ledger.claims.finish(w);
        ok(ledger.sim.realms[0].grain==53&&ledger.claims.at(w,at),"claim and account retained");
        var tag=ledger.save(new CompoundTag());
        var original=NbtIo.readCompressed(old);
        ok(original.getString("Name").equals("farmersdelight:cutting_board")&&
            tag.getList("EditsPalette",Tag.TAG_COMPOUND).contains(original),"lossless optional state");
        for(var bad:new String[]{"minecraft:bad_block","BAD KEY","farmersdelight:cutting_board"}){
            var damaged=tag.copy();
            var state=damaged.getList("EditsPalette",Tag.TAG_COMPOUND).getCompound(0);
            state.putString("Name",bad);state.putInt("Properties",1);
            try{Ledger.read(damaged);throw new AssertionError("accepted damaged claim");}
            catch(IllegalStateException expected){}
        }
        ledger.setDirty();w.getDataStorage().save();
        System.out.println("CHECK "+phase+" exact cutting board key and properties, protected coordinate, court and 53 loaves");
    }
}
