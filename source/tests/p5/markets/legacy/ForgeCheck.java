package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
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
    static void test(ServerLevel w,String phase)throws Exception{
        ok(phase.startsWith("marketWrite"),"writer");
        var pos=new BlockPos(4,64,4);w.getChunkAt(pos);
        w.setBlock(pos,Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),2);
        var ledger=Ledger.get(w);var realm=ledger.sim.realms[0];
        realm.grain=47;
        var bay=realm.warehouse.add(0,pos.east().asLong());
        ok(realm.warehouse.put(realm,bay,Warehouse.CARROT,26,"fixture")==26,"old bin");
        ledger.setDirty();
        var old=new TradeBook(w);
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
        ok(old.flush(),"legacy cash");
        w.getDataStorage().save();
        System.out.println("CHECK v7 wrote physical block, 47 bread, 26 carrots and private 13 bread / 157 copper");
    }
}
