package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraftforge.server.loading.ServerModLoader;

public final class ForgeCheck {
    static final UUID KEEPER=new UUID(90,140);
    static void ok(boolean condition,String why){if(!condition)throw new AssertionError(why);}
    public static void run(){
        try{
            ok(Boolean.getBoolean("java.awt.headless")&&Path.of("").toAbsolutePath()
                .equals(Path.of(System.getProperty("check.where"))),"server test fixture");
            SharedConstants.tryDetectVersion();Bootstrap.bootStrap();Bootstrap.validate();ServerModLoader.load();
            var arena=Path.of(System.getProperty("check.sandbox"));
            var access=LevelStorageSource.createDefault(arena).createAccess("court");
            var packs=ServerPacksSource.createPackRepository(access);
            var batch=List.of(new GameTestBatch("regression",List.of(new TestFunction("regression","markets","empty",1200,0L,true,h->h.succeed())),null,null));
            var server=GameTestServer.create(Thread.currentThread(),access,packs,batch,new BlockPos(0,6,0));
            ok(server.initServer(),"GameTestServer init");
            test(server.overworld(),System.getProperty("check.phase"));
            server.stopServer();
            System.out.println("CHECK FINISHED");
            System.exit(0);
        }catch(Throwable e){e.printStackTrace();System.exit(4);}
    }
    // Write genuine edition 7 tickets and edition 1 public slips without
    // knowledge of the candidate's cross-journal link or staged stock fields.
    static void mixed(ServerLevel w,TradeBook old)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);
        var field=Watch.class.getDeclaredField("live");field.setAccessible(true);field.set(null,watch);
        if(watch.frontier==null)watch.frontier=new Frontier(watch,w);
        var f=watch.frontier;var court=watch.court;
        var at=new BlockPos(9,64,8);
        var store=f.sim.realms[1];
        var bay=store.warehouse.add(3,at.asLong());
        w.setBlock(at,Mint.GRANARY.get().defaultBlockState(),2);
        store.warehouse.put(store,bay,Warehouse.WHEAT,16,"harvest");
        var a=Granary.at(f,at);
        var p=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(140,29),"LegacyTrader"));
        p.moveTo(9.5,64,10.5,0,0);w.addNewPlayer(p);
        p.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
        net.minecraft.nbt.NbtIo.writeCompressed(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()),
            BookIO.directory(w).resolve("legacy-player.nbt").toFile());
        var keeper=new UUID(92,140);
        ok(old.admit(keeper,"home/51",3,1,1,Goods.FARM),"v7 farm desk");
        for(String product:List.of("buy_bread","sell_wheat")){
            var line=Goods.get(1,product);var shelf=old.stock.quote(3,1,keeper,1,line,old.clock,false,0);
            var tray=new Tray(p);
            int due=line.bid()?-11:9;
            if(line.bid())ok(tray.take(new ItemStack(Items.WHEAT),16)==TradeStatus.OK&&tray.pay(due)==TradeStatus.OK,"sell withdrawal");
            else ok(tray.buy(new ItemStack(Items.BREAD),3,due)==TradeStatus.OK,"buy bread");
            var receipt=new TradeBook.Receipt(old.next(),old.clock,3,1,1,1,product,1,line.count(),due,0,shelf.bin().left(),shelf.bin().left()-1);
            ok(old.exchange(p,court,tray,old.ticket(p,tray,receipt,shelf,null,null,null),()->TradeStatus.OK)==TradeStatus.OK,"trade");
            if(!line.bid()){
                int slot=p.getInventory().findSlotMatchingItem(new ItemStack(Items.BREAD));
                var menu=new Granary.Menu(5,p.getInventory(),a);
                menu.clicked(slot<9?81+slot:45+slot,0,ClickType.QUICK_MOVE,p);
                menu.clicked(3,0,ClickType.QUICK_MOVE,p);menu.removed(p);
                ok(a.count(Warehouse.BREAD)==83&&a.count(Warehouse.WHEAT)==0,"legacy public transfer");
            }
        }
        ok(new Tray(p).total()==502&&old.pending.size()==2&&f.deposits.outstanding()==2,"v7 membership and v1 slips");
    }
    // Run in the unmodified 1.4.0 release. The player could already use
    // this captured warehouse and has a second parcel awaiting confirmation.
    static void estate(ServerLevel w,String phase)throws Exception{
        var pos=new BlockPos(9,64,8);w.getChunkAt(pos);
        var data=Ledger.get(w);ok(data!=null,"readable frontier");
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);
        var field=Watch.class.getDeclaredField("live");field.setAccessible(true);field.set(null,watch);
        if(watch.frontier==null)watch.frontier=new Frontier(watch,w);
        var f=watch.frontier;var m=f.sim;
        var r=m.realms[1];var control=m.realms[0];
        var p=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(140,79),"LegacyHolder"));
        p.moveTo(9.5,64,10.5,0,0);w.addNewPlayer(p);
        ok(m.diplomacy.declare(m,m.diplomacy.preview(m,1))==Diplomacy.Result.OK,"legitimate declaration");
        var bay=r.warehouse.add(3,pos.asLong());
        w.setBlock(pos,Mint.GRANARY.get().defaultBlockState(),2);
        ok(m.captureCapital(1)&&m.dead(1),"old conquest without remaining town");
        var a=Granary.at(f,pos);ok(a!=null&&a.house()==0&&a.open(),"public door");
        ok(f.deposits.recover(p),"deposits ready");
        var file=p.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("playerdata").resolve(p.getUUID()+".dat");
        Files.createDirectories(file.getParent());
        if(phase.equals("estateWriteV1")||phase.equals("estateWriteV1Split")){
            ok(m.edition==24&&a.count(1)==80,"v1 opening balance");
            var dir=BookIO.directory(w);
            f.changed();w.getDataStorage().save();
            Files.copy(dir.resolve(Ledger.KEY+".dat"),dir.resolve("before-last-deposit.dat"));
            p.getInventory().setItem(9,new ItemStack(Items.BREAD,32));
            var move=new Granary.Menu(1,p.getInventory(),a);
            move.clicked(54,0,ClickType.QUICK_MOVE,p);move.removed(p);
            ok(p.getInventory().countItem(Items.BREAD)==0&&a.count(1)==112,"v1 deposit");
            move=new Granary.Menu(2,p.getInventory(),a);
            move.clicked(9,1,ClickType.PICKUP,p);move.clicked(54,0,ClickType.PICKUP,p);
            ok(p.getInventory().countItem(Items.BREAD)==24&&a.count(1)==88,"v1 food withdrawal");
            move.clicked(54,0,ClickType.QUICK_MOVE,p);
            if(phase.equals("estateWriteV1Split")){
                // Draw half of each displayed stack and put half of that back.
                // The player, local store and civil reserve all keep a nonzero share.
                move.clicked(1,1,ClickType.PICKUP,p);move.clicked(54,0,ClickType.PICKUP,p);
                move.clicked(2,1,ClickType.PICKUP,p);move.clicked(55,0,ClickType.PICKUP,p);
                ok(a.count(2)==66&&a.count(3)==22,"v1 unallocated principal");
                move.clicked(54,1,ClickType.PICKUP,p);move.clicked(10,0,ClickType.PICKUP,p);
                move.clicked(55,1,ClickType.PICKUP,p);move.clicked(2,0,ClickType.PICKUP,p);
                ok(move.getCarried().isEmpty(),"no split stack on cursor");
                move.removed(p);
                ok(a.count(2)==82&&a.count(3)==34&&p.getInventory().countItem(Items.OAK_LOG)==16&&
                    p.getInventory().countItem(Items.COBBLESTONE)==11,"v1 signed timber and rock returns");
                System.out.println("CHECK 1.3.10 timber 98-32+16, rock 45-23+12");
            }else{
                move.clicked(1,0,ClickType.QUICK_MOVE,p);move.clicked(2,0,ClickType.QUICK_MOVE,p);move.removed(p);
                ok(a.count(2)==34&&a.count(3)==0&&p.getInventory().countItem(Items.OAK_LOG)==64&&
                    p.getInventory().countItem(Items.COBBLESTONE)==45,"v1 timber and rock withdrawals");
                System.out.println("CHECK 1.3.10 signed 32 into 80, withdrew and returned 24 bread, withdrew 64 timber and 45 stone");
            }
            ok(a.count(1)==112,"v1 bread balance");
            net.minecraft.nbt.NbtIo.writeCompressed(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()),file.toFile());
            return;
        }
        var secure=control.warehouse.add(0,pos.east(5).asLong());
        w.setBlock(pos.east(5),Mint.GRANARY.get().defaultBlockState(),2);
        ok(control.warehouse.put(control,secure,19,4,"test")==4,"royal comparison");
        p.getInventory().setItem(9,new ItemStack(Items.IRON_INGOT,9));
        var menu=new Granary.Menu(1,p.getInventory(),a);
        ok(menu.stillValid(p),"usable old captured store");
        menu.clicked(54,0,ClickType.QUICK_MOVE,p);menu.removed(p);
        ok(a.count(19)==9&&p.getInventory().countItem(Items.IRON_INGOT)==0,"player deposit");
        if(phase.equals("estateWriteAck")){
            // Save the staging inbox. Confirm it, then withdraw before the next
            // frontier save. The first actor takes iron, a second takes bread.
            p.getInventory().setItem(9,new ItemStack(Items.BREAD,32));
            menu=new Granary.Menu(2,p.getInventory(),a);
            menu.clicked(54,0,ClickType.QUICK_MOVE,p);menu.removed(p);
            net.minecraft.nbt.NbtIo.writeCompressed(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()),file.toFile());
            f.changed();w.getDataStorage().save();
            var dir=BookIO.directory(w);
            Files.copy(dir.resolve(Ledger.KEY+".dat"),dir.resolve("pending.dat"));
            f.deposits.saved(p);
            ok(f.deposits.outstanding()==0&&a.count(1)==112&&a.count(19)==9,"confirmed v2 inbox");
            var q=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(140,80),"Buyer"));
            q.moveTo(9.5,64,10.5,0,0);w.addNewPlayer(q);ok(f.deposits.recover(q),"second actor");
            menu=new Granary.Menu(3,q.getInventory(),a);
            menu.clicked(9,1,ClickType.PICKUP,q);menu.clicked(54,0,ClickType.PICKUP,q);menu.removed(q);
            ok(q.getInventory().countItem(Items.BREAD)==24&&a.count(1)==88,"withdraw from the released bread");
            menu=new Granary.Menu(4,p.getInventory(),a);menu.clicked(17,0,ClickType.PICKUP,p);
            int slot=-1;
            for(int i=0;i<54;i++)if(menu.getSlot(i).getItem().is(Items.IRON_INGOT)){slot=i;break;}
            ok(slot>=0,"on display");
            menu.clicked(slot,0,ClickType.QUICK_MOVE,p);menu.removed(p);
            ok(p.getInventory().countItem(Items.IRON_INGOT)==9&&a.count(19)==0&&f.deposits.outstanding()==2,"withdraw own iron");
            for(var actor:List.of(p,q))net.minecraft.nbt.NbtIo.writeCompressed(actor.saveWithoutId(new net.minecraft.nbt.CompoundTag()),
                file.resolveSibling(actor.getUUID()+".dat").toFile());
            System.out.println("CHECK 1.4.0 acknowledged 32 bread and 9 iron, another player took 24 bread, sender took 9 iron");
            return;
        }
        net.minecraft.nbt.NbtIo.writeCompressed(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()),file.toFile());
        f.changed();w.getDataStorage().save();
        f.deposits.saved(p);
        ok(r.warehouse.available(r,bay,19)==9&&f.deposits.outstanding()==0,"confirmed receipt on 1.4.0");
        ok(m.edition==26&&a.count(1)==80,"pre-handover national remainder");
        f.changed();w.getDataStorage().save();
        var dir=BookIO.directory(w);
        Files.copy(dir.resolve(Ledger.KEY+".dat"),dir.resolve("before-last-deposit.dat"));
        p.getInventory().setItem(9,new ItemStack(Items.IRON_INGOT,5));
        menu=new Granary.Menu(2,p.getInventory(),a);
        menu.clicked(54,0,ClickType.QUICK_MOVE,p);menu.removed(p);
        net.minecraft.nbt.NbtIo.writeCompressed(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()),file.toFile());
        ok(a.count(19)==14&&r.warehouse.available(r,bay,19)==9&&f.deposits.outstanding()==1,"pending second receipt");
        // The old principal still included the national balance. A real
        // withdrawal before the cut must precede its reclassification.
        ok(a.count(Warehouse.WOOD)==98,"opening timber");
        menu=new Granary.Menu(3,p.getInventory(),a);
        menu.clicked(1,0,ClickType.QUICK_MOVE,p);menu.removed(p);
        ok(p.getInventory().countItem(Items.OAK_LOG)==64&&a.count(Warehouse.WOOD)==34&&
            f.deposits.outstanding()==2,"original principal withdrawal");
        net.minecraft.nbt.NbtIo.writeCompressed(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()),file.toFile());
        f.changed();w.getDataStorage().save();
        System.out.println("CHECK 1.4.0 captured store before upgrade: 9 iron settled, 5 pending, 80 unassigned, 4 at home, timber 64 withdrawn / 34 left");
    }
    static void test(ServerLevel w,String phase)throws Exception{
        if(phase.equals("write151")){OldFrontier.write(w);return;}
        if(phase.startsWith("estateWrite")){estate(w,phase);return;}
        ok(phase.startsWith("marketWrite"),"writer");
        var pos=new BlockPos(4,64,4);w.getChunkAt(pos);
        w.setBlock(pos,Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),2);
        var ledger=Ledger.get(w);var realm=ledger.sim.realms[0];
        realm.grain=47;
        var bay=realm.warehouse.add(0,pos.east().asLong());
        ok(realm.warehouse.put(realm,bay,Warehouse.CARROT,26,"fixture")==26,"old bin");
        if(phase.equals("marketWrite140"))ledger.improved.put(4,2);
        ledger.setDirty();
        var old=Commerce.market(w).book;
        ok(old.admit(KEEPER,"home/48",4,1,1,Goods.FARMER),"old keeper");
        var s=old.stock.traders.get(KEEPER);
        s.cash=157;s.goods.put("bread",13);
        old.clock=5;
        var exhausted=new UUID(91,140);
        ok(old.admit(exhausted,"home/49",0,2,0,Goods.FARMER),"licensed baker");
        var baker=old.stock.traders.get(exhausted);
        var bread=Goods.get(0,"buy_bread");
        var shelf=old.stock.quote(0,2,exhausted,0,bread,old.clock,false,0);
        baker.cash=157;baker.goods.put("bread",72);
        old.stock.settle(shelf.key(),0,bread,bread.limit(),bread.base()*bread.limit(),0);
        old.stock.store(shelf.take(bread.limit()));
        ok(baker.cash==265&&baker.count("bread")==36,"sold allowance, still stocked");
        mixed(w,old);
        ok(old.flush(),"legacy cash");
        w.getDataStorage().save();
        System.out.println("CHECK "+phase+" wrote physical block, 47 bread, 26 carrots and private 13 bread / 157 copper");
    }
}
