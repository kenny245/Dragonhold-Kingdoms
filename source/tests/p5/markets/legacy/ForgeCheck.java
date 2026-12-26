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
    static void test(ServerLevel w,String phase)throws Exception{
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
