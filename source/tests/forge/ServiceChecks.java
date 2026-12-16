package realm.kingdoms;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

/** Actual generated counters, designated residents, physical guest bed and
 * horse pen. Money and raw inputs here are a controlled service budget. */
final class ServiceChecks {
    /** The returning buyer has not ticked in the overworld yet. Load the paid
     * horse in the Nether, then let it die before a first visit to its stall.
     * The final lookup cannot rely on finding a still-loaded horse by UUID. */
    private static void nether(WorldChecks x,String phase)throws Exception{
        var p=x.host;
        var nether=x.server.getLevel(Level.NETHER);
        var at=new BlockPos(8,136,8);
        var identity=Path.of(System.getProperty("check.sandbox"),"horse-id.txt");
        x.w.setDayTime(6000);x.w.updateSkyBrightness();
        if(phase.equals("worldServicesNether")){
            var t=new TownTrade(x);
            p.getInventory().clearContent();
            p.getInventory().items.set(0,new ItemStack(Mint.GOLD.get()));
            t.select(7,"stable");
            // The pen can be in another chunk. Process its entity callbacks
            // like the merchant's before querying the synchronous test world.
            CityChecks.restore(x,t.counter.paddock(),null);
            t.act("horse",1,DELIVERED);
            var mounts=x.w.getEntitiesOfClass(Horse.class,new AABB(t.counter.paddock()).inflate(3));
            x.verify(mounts.size()==1&&p.getUUID().equals(mounts.get(0).getOwnerUUID()),
                "paid mount at "+t.counter.paddock()+" found="+mounts+" expected="+t.market.book.mounts.keySet());
            var horse=mounts.get(0);
            var id=horse.getUUID();
            nether.getChunk(0,0);CityChecks.restore(x,nether,at,null);
            for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++)
                nether.setBlock(at.offset(a,-1,b),Blocks.NETHERRACK.defaultBlockState(),3);
            var visitor=EntityType.HORSE.create(nether);
            visitor.load(horse.saveWithoutId(new CompoundTag()));horse.discard();
            visitor.moveTo(at,0,0);
            x.verify(nether.addFreshEntity(visitor)&&nether.getEntity(id)==visitor&&x.w.getEntity(id)==null&&
                t.market.book.mounts.containsKey(id),"a dimension transfer alone is not a disk witness");
            Files.writeString(identity,id.toString());
            t.save();
            say("ECO-04 "+phase+" PASS paid="+id+" in Nether, awaiting disk evidence");
            return;
        }
        var id=UUID.fromString(Files.readString(identity));
        if(phase.equals("worldServicesNetherBack")){
            nether.getChunk(0,0);CityChecks.restore(x,nether,at,id);
            var horse=(Horse)nether.getEntity(id);
            x.verify(horse!=null&&horse.isAlive()&&p.getUUID().equals(horse.getOwnerUUID()),"original owner and UUID");
            x.finishDecoration();
            var disk=new TradeBook(x.w);
            say("ECO-04 "+phase+" seen before first overworld purchase="+!disk.mounts.containsKey(id));
            horse.kill();horse.discard();
            x.verify(nether.getEntity(id)==null,"original horse gone before market recovery");
            x.verify(!disk.failed&&!disk.mounts.containsKey(id),"Nether load must settle a paid mount before death");
        }
        var t=new TownTrade(x);
        t.restore();t.select(7,"stable");
        var page=t.market.open(p,t.pos,t.counter).view();
        var row=page.rows().stream().filter(r->r.id().equals("horse")).findFirst().orElseThrow();
        var book=t.market.book;
        x.verify(!book.mounts.containsKey(id)&&row.reason()==OK&&row.left()==1&&book.sequence==1&&
            book.recent.size()==1&&page.wallet()==Wallet.value(Wallet.GOLD)-book.recent.getLast().debit(),
            "stable available, original receipt, no refund or replacement "+row);
        t.save();
        say("ECO-04 "+phase+" PASS receipts=1 wallet="+page.wallet()+" left="+row.left()+" status="+row.reason());
    }
    static void run(WorldChecks x,String phase)throws Exception{
        if(phase.startsWith("worldServicesNether")){nether(x,phase);return;}
        if(phase.startsWith("worldServicesLost")){
            // Simulate a missing player file after external delivery. Inventing
            // a new balance or another horse here would be unsafe.
            var market=Commerce.market(x.w);
            var book=market.book;
            long n=book.sequence;
            x.verify(n==10&&x.host.getInventory().isEmpty(),"committed services with missing patron data");
            x.verify(book.recover(x.host,x.watch.court)==FROZEN,"ambiguous external delivery");
            x.verify(book.recover(x.host,x.watch.court)==FROZEN&&!book.failed&&book.sequence==n&&
                x.host.getInventory().isEmpty(),"local freeze, no credit or replay");
            say("ECO-04 "+phase+" PASS retained="+n+" guest only");
            return;
        }
        int h=Character.digit(phase.charAt(phase.length()-1),10);
        var site=x.watch.chart.sites.stream().filter(s->s.house()==h&&s.type()==0).findFirst().orElseThrow();
        var t=new TownTrade(x);
        var identity=t.inventory.resolveSibling("horse-id.txt");
        var p=x.host;
        if(phase.startsWith("worldServicesMount")){
            var id=UUID.fromString(java.nio.file.Files.readString(identity));
            t.restore();
            x.w.setDayTime(6000);x.w.updateSkyBrightness();
            t.select(h,"stable");
            var pen=t.counter.paddock();
            CityChecks.restore(x,pen,id);
            x.verify(x.w.getEntity(id) instanceof Horse animal&&p.getUUID().equals(animal.getOwnerUUID()),
                "returned to the same owned horse");
            var page=t.market.open(p,t.pos,t.counter).view();
            var row=page.rows().stream().filter(r->r.id().equals("horse")).findFirst().orElseThrow();
            x.verify(!t.market.book.mounts.containsKey(id)&&row.reason()!=FROZEN&&row.left()==1&&
                t.market.book.sequence==10,"reopened horse sale settled without repetition");
            say("ECO-04 "+phase+" PASS original="+id+" receipts=10 left=1 status="+row.reason());
            return;
        }
        if(java.nio.file.Files.isRegularFile(t.inventory))t.restore();
        say("BLD-02 services "+site);
        var bag=p.getInventory();
        bag.clearContent();
        bag.items.set(0,new ItemStack(Mint.GOLD.get()));
        bag.items.set(1,new ItemStack(Mint.SILVER.get(),4));
        var tool=new ItemStack(Items.IRON_PICKAXE).setHoverName(new TextComponent("Worn tool"));
        tool.setDamageValue(21);tool.enchant(Enchantments.UNBREAKING,2);
        bag.items.set(2,tool.copy());
        bag.items.set(3,new ItemStack(Items.COBBLESTONE,16));
        long initial=t.market.book.sequence;
        x.w.setDayTime(6000);x.w.updateSkyBrightness();
        t.select(h,"market");t.act("buy_bread",1,BOUGHT);
        t.select(h,"smith");bag.selected=2;t.act("repair",1,REPAIRED);
        tool.setDamageValue(0);
        x.verify(ItemStack.matches(tool,p.getMainHandItem()),"tool metadata");
        t.select(h,"guild");t.act("sell_cobblestone",1,SOLD);
        t.select(h,"books");t.act("chart",1,BOUGHT);
        var chart=t.market.chart(p).view();
        x.verify(chart.routes().size()==7,"all trade routes");
        for(var route:chart.routes()){
            var gate=x.watch.chart.sites.stream().filter(s->s.type()==0&&s.house()==route.house()).findFirst().orElseThrow().waypoint();
            x.verify(route.x()==gate.getX()&&route.z()==gate.getZ()&&route.due()>route.opened(),"route "+route.house());
        }
        t.select(h,"exchange");t.act("split_silver",1,EXCHANGED);
        t.select(h,"gems");t.act("buy_amethyst_shard",1,BOUGHT);
        t.select(h,"royal");t.act("sample",1,BOUGHT);t.act("masterwork",1,LEVEL);
        x.verify(x.watch.court.law.help(p.getUUID(),h,new UUID(132,h),Justice.Help.DRAGON,x.watch.court.time(),x.watch.court),"earn patronage");
        t.act("masterwork",1,BOUGHT);
        for(int k=0;k<2;k++){
            var item=(BlockItem)Mint.decoration(h,k);
            x.verify(new Tray(p).amount(new ItemStack(item))==k+1,"delivery "+k);
            var at=t.pos.above(80);
            x.verify(x.w.getBlockState(at).isAir()&&x.w.setBlock(at,item.getBlock().defaultBlockState(),3),"display");
            var drops=Block.getDrops(x.w.getBlockState(at),x.w,at,null,p,ItemStack.EMPTY);
            x.verify(drops.size()==1&&drops.get(0).is(item)&&drops.get(0).getCount()==1,"drops "+item);
            x.w.removeBlock(at,false);
        }
        t.select(h,"stable");t.act("horse",1,DELIVERED);
        var horses=x.w.getEntitiesOfClass(Horse.class,new AABB(t.counter.paddock()).inflate(3));
        x.verify(horses.size()==1&&p.getUUID().equals(horses.get(0).getOwnerUUID()),"one horse");
        java.nio.file.Files.writeString(identity,horses.get(0).getUUID().toString());
        t.select(h,"inn");t.act("guest_room",1,DAY);
        x.w.setDayTime(16000);x.w.updateSkyBrightness();
        var spawn=p.getRespawnPosition();
        t.act("guest_room",1,RESTED);
        x.verify(p.isSleeping()&&p.getSleepingPos().orElseThrow().equals(t.counter.bed())&&Objects.equals(spawn,p.getRespawnPosition()),"guest bed");
        x.verify(t.market.book.sequence==initial+10,"exact receipts");
        p.stopSleeping();
        t.save();
        say("BLD-02 ECO-03 "+phase+" PASS "+x.checked+" services=9 receipts=10 guests=1 horses=1 crafts=2");
    }
}
