package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.BOUGHT;

/** One patron, one home and all seven real workshop counters. Reopen the
 * world between outings to bound the number of distant city tickets. */
final class WorkshopChecks {
    private final WorldChecks x;
    private final TownTrade trade;
    private final BlockPos room;

    private WorkshopChecks(WorldChecks x){
        this.x=x;
        trade=new TownTrade(x);
        var spawn=new ChunkPos(x.w.getSharedSpawnPos());
        room=new BlockPos(spawn.getMiddleBlockX(),x.w.getMaxBuildHeight()-16,spawn.getMiddleBlockZ());
    }
    private void prepare(){
        // Only the supporting floor, ceiling and initial gold are supplied.
        for(int dx=-8;dx<8;dx++)for(int dz=-6;dz<6;dz++){
            var at=room.offset(dx,0,dz);
            for(int i=-1;i<=3;i++)x.verify(x.w.isEmptyBlock(at.above(i)),"empty fixture "+at);
            x.w.setBlock(at.below(),Blocks.OAK_PLANKS.defaultBlockState(),3);
            x.w.setBlock(at.above(3),Blocks.SPRUCE_PLANKS.defaultBlockState(),3);
        }
        x.host.getInventory().clearContent();
        x.host.getInventory().items.set(0,new ItemStack(Mint.GOLD.get()));
    }
    private BlockPos display(int h,int style){
        return room.offset(2*h-8,h==7&&style==0?2:0,style==0?2:-3);
    }
    private BlockHitResult aim(BlockPos target,int style,double y){
        var p=x.host;
        p.moveTo(target.getX()+.5,room.getY(),target.getZ()+(style==0?-1.5:2.5),style==0?0:180,0);
        var end=Vec3.atCenterOf(target).add(0,y,0);
        var hit=x.w.clip(new ClipContext(p.getEyePosition(),end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        x.verify(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(target)&&
            hit.getLocation().distanceToSqr(p.getEyePosition())<4.5*4.5,"reach "+target+" hit "+hit);
        return hit;
    }
    private void buy(int h)throws Exception{
        var p=x.host;
        trade.select(h,"royal");
        trade.act("sample",1,BOUGHT);
        var court=x.watch.court;
        x.verify(court.law.help(p.getUUID(),h,new UUID(132,h),Justice.Help.DRAGON,court.time(),court),"patronage "+h);
        trade.act("masterwork",1,BOUGHT);
        trade.market.close(p.getUUID());
        x.w.getChunkSource().removeRegionTicket(TicketType.START,new ChunkPos(p.blockPosition()),3,Unit.INSTANCE);
        for(int style=0;style<2;style++){
            var item=Mint.decoration(h,style);
            var bag=p.getInventory();
            int slot=bag.findSlotMatchingItem(new ItemStack(item));
            x.verify(slot>=0&&new Tray(p).amount(new ItemStack(item))==style+1,"bought "+item);
            bag.pickSlot(slot);
            var at=display(h,style);
            boolean hanging=at.getY()>room.getY();
            var hit=aim(hanging?at.above():at.below(),style,hanging?-.45:.45);
            x.verify(hit.getDirection()==(hanging?Direction.DOWN:Direction.UP)&&x.w.isEmptyBlock(at),"free support face "+at);
            var result=p.gameMode.useItemOn(p,x.w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            x.verify(result.consumesAction()&&new Tray(p).amount(new ItemStack(item))==style,"spent one "+item+" "+result);
            say("Workshop placed "+at.toShortString()+" "+x.w.getBlockState(at));
        }
    }
    private List<ItemEntity> drops(){
        return x.w.getEntitiesOfClass(ItemEntity.class,new AABB(room).inflate(8,4,6));
    }
    private void collect(int h,int style){
        var p=x.host;
        var at=display(h,style);
        var item=Mint.decoration(h,style);
        p.getInventory().pickSlot(p.getInventory().getFreeSlot());
        aim(at,style,0);
        x.verify(p.getMainHandItem().isEmpty()&&p.gameMode.destroyBlock(at)&&x.w.isEmptyBlock(at),"survival removal "+item);
        var items=drops();
        x.verify(items.size()==1&&ItemStack.matches(items.get(0).getItem(),new ItemStack(item)),"one drop "+item+" "+items);
        var drop=items.get(0);
        for(int i=0;i<20&&drop.hasPickUpDelay();i++)x.w.tickNonPassenger(drop);
        p.moveTo(drop.getX(),room.getY(),drop.getZ(),0,0);
        x.verify(p.getBoundingBox().inflate(1,.5,1).intersects(drop.getBoundingBox()),"within pickup reach "+item);
        drop.playerTouch(p);
        x.verify(drop.isRemoved()&&new Tray(p).amount(new ItemStack(item))==style+1,"recovered "+item);
        say("Workshop picked up "+item+" count="+(style+1));
    }
    private void verify(int bought,boolean recovered){
        var bag=new Tray(x.host);
        var book=trade.market.book;
        int paid=0;
        for(var receipt:book.recent){
            int h=(int)((receipt.id()+1)/2);
            String item=receipt.id()%2==1?"sample":"masterwork";
            x.verify(receipt.origin()==h&&receipt.product().equals(item)&&receipt.debit()>0&&receipt.lots()==1,
                "paid workshop receipt "+receipt);
            paid+=receipt.debit();
        }
        x.verify(book.sequence==2*bought&&book.recent.size()==2*bought&&
            bag.total()==Wallet.value(Wallet.GOLD)-paid&&drops().isEmpty(),"cash, receipts and no loose items");
        for(int h=1;h<=7;h++)for(int style=0;style<2;style++){
            var item=(BlockItem)Mint.decoration(h,style);
            var at=display(h,style);
            var state=x.w.getBlockState(at);
            int count=h>bought?0:recovered?style+1:style;
            x.verify(bag.amount(new ItemStack(item))==count,"inventory "+item+" expected "+count);
            if(h>bought||recovered)x.verify(state.isAir(),"clear display "+at);
            else{
                var expected=item.getBlock().defaultBlockState();
                if(expected.hasProperty(HORIZONTAL_FACING))
                    expected=expected.setValue(HORIZONTAL_FACING,style==0?Direction.NORTH:Direction.SOUTH);
                x.verify(state==expected,"placed state "+at+" expected "+expected+" got "+state);
            }
        }
    }
    static void run(WorldChecks x,String phase)throws Exception{
        var q=new WorkshopChecks(x);
        int step=Character.digit(phase.charAt(phase.length()-1),10);
        // Purchase from 2 + 2 + 3 capitals, break and recover, then reopen once more.
        int[] bought={0,2,4,7,7,7};
        if(step>1)q.trade.restore();
        CityChecks.load(x,q.room,0);
        if(step==1)q.prepare();
        x.verify(x.host.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!x.host.getAbilities().instabuild,"survival");
        x.w.setDayTime(6000);x.w.updateSkyBrightness();
        CityChecks.restore(x,q.room,null);
        q.verify(bought[step-1],step==5);
        for(int h=bought[step-1]+1;h<=bought[step];h++)q.buy(h);
        if(step==4)for(int h=1;h<=7;h++)for(int style=0;style<2;style++)q.collect(h,style);
        q.verify(bought[step],step>=4);
        q.trade.save();
        say("ECO-03 MIG-01 "+phase+" PASS checks="+x.checked+" receipts="+q.trade.market.book.sequence+
            " wallet="+new Tray(x.host).total()+" crafts="+(bought[step]*2)+" recovered="+(step>=4));
    }
}
