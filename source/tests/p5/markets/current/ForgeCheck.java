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
        }catch(Throwable e){
            // The launcher keeps CHECK lines even when a long Forge stack fills the log tail.
            System.err.println("CHECK "+System.getProperty("check.phase")+" failed: "+e);
            e.printStackTrace();System.exit(4);
        }
    }
    static void set(Object obj,String name,Object value)throws Exception{
        var f=Watch.class.getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
    }
    static void upgrade(ServerLevel w,String phase)throws Exception{
        var pos=new BlockPos(4,64,4);w.getChunkAt(pos);
        var raw=net.minecraft.nbt.NbtIo.readCompressed(BookIO.directory(w).resolve(Ledger.KEY+".dat").toFile());
        boolean dev=phase.equals("marketUpgrade140"),released=phase.equals("marketUpgrade140release");
        var history=BookIO.JSON.fromJson(new String(raw.getCompound("data").getByteArray("History"),
            java.nio.charset.StandardCharsets.UTF_8),com.google.gson.JsonObject.class);
        ok(history.get("edition").getAsInt()==(released?26:dev?25:24),"actual old frontier");
        var ledger=Ledger.get(w);var realm=ledger.sim.realms[0];
        ok(ledger.sim.founding==null&&ledger.sim.titles.isEmpty()&&Arrays.stream(ledger.sim.realms).allMatch(r->
            r.government==null&&r.guardian==null)&&!Accession.waiting(w),"no retroactive charter, egg or government");
        if(dev)ok(ledger.improved.get(4)==2&&ledger.workReceipts.isEmpty(),"preserve unreceipted development work");
        ok(w.getBlockState(pos).is(Blocks.CHISELED_STONE_BRICKS),"old building preserved");
        var bay=realm.warehouse.find(pos.east().asLong());
        ok(realm.grain==47&&bay.raw(Warehouse.CARROT)==26&&bay.merchandise.isEmpty(),"old bins");
        var book=new TradeBook(w);var shop=book.stock.traders.get(KEEPER);
        ok(!book.failed&&shop.cash==157&&shop.count("bread")==13&&book.network.towns.isEmpty(),"previous keeper");
        book.stock.changed();ok(book.saveOrders(),"upgrade");
        var reloaded=new TradeBook(w);
        ok(!reloaded.failed&&reloaded.stock.traders.get(KEEPER).cash==157,"reopen");
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var baker=new UUID(91,140);var market=Commerce.market(w).book;
        var stock=market.stock;
        var p=JournalChecks.hero(w,29,new BlockPos(9,64,8));
        p.load(net.minecraft.nbt.NbtIo.readCompressed(BookIO.directory(w).resolve("legacy-player.nbt").toFile()));
        var a=Granary.at(watch.frontier,new BlockPos(9,64,8));
        ok(watch.frontier.deposits.recover(p)&&market.recover(p,watch.court)==TradeStatus.OK&&
            new Tray(p).total()==502&&p.getInventory().countItem(Items.WHEAT)==0&&p.getInventory().countItem(Items.BREAD)==0&&
            !a.bay().broken&&a.count(Warehouse.BREAD)==83&&a.count(Warehouse.WHEAT)==0,"exact interleaving of player and public receipts");
        System.out.println("CHECK "+phase+" purchase / deposit / withdrawal / sale, 502 coins and 83 public bread, no extra delivery");
        watch.court.map.sites.put(0,new Justice.Place(0,0,4,4,"Seat"));
        watch.book.people.register(baker,"resident/"+baker,0,w.getGameTime());
        market.network.admit(stock,0,0,0,4,4,MarketGoods.profile(0,0),16);
        var line=Goods.get(0,"ask_bread");var shopkeeper=stock.traders.get(baker);
        ok(stock.quote(0,2,baker,0,line,5,false,0).bin().left()==0&&shopkeeper.cash==265&&
            shopkeeper.count("bread")==36&&Coffer.balance(w).bread()==0,"v7 exhausted quota retained, coffer agrees");
        market.clock=20;
        var fresh=stock.quote(0,2,baker,0,line,20,false,0);
        ok(fresh.bin().left()==16&&Coffer.balance(w).bread()==36,"new period, available bread");
        stock.store(fresh.take(16));
        ok(Coffer.balance(w).bread()==0&&market.flush(),"quota cannot outlive the regional shelf");
        ok(new TradeBook(w).stock.quote(0,2,baker,0,line,20,false,0).bin().left()==0,"exhausted shelf reopened");
        System.out.println("CHECK "+phase+" -> current, building, stock, purse, exhausted quotas and coffer across two periods");
    }
    static void estate(ServerLevel w,String phase)throws Exception{
        var pos=new BlockPos(9,64,8);w.getChunkAt(pos);
        var directory=BookIO.directory(w);var file=directory.resolve(Ledger.KEY+".dat");
        var original=Files.readAllBytes(file);
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);
        if(phase.equals("estateMissing")){
            var data=Ledger.get(w);
            if(watch.opening==Opening.ACTIVE){
                ok(watch.frontier==null&&watch.court==null&&watch.unavailable.contains("dragonkingdoms_depot.dat"),"pause incomplete backup");
            }else ok(new Frontier(watch,w,data).deposits.stopped(),"test world refuses a missing journal");
            ok(data.oldDepots==26&&!data.sim.realms[1].warehouse.inherited,"defer title changes");
            data.setDirty();w.getDataStorage().save();
            ok(Arrays.equals(original,Files.readAllBytes(file)),"autosave preserves original");
            System.out.println("CHECK estateMissing paused before handover, old ledger byte-identical after autosave");
            return;
        }
        if(watch.frontier==null)watch.frontier=new Frontier(watch,w);
        var f=watch.frontier;var m=f.sim;var r=m.realms[1];
        boolean reopen=phase.equals("estateReopen");
        ok(m.edition==Expanse.EDITION&&m.founding==null&&!Accession.waiting(w)&&m.dead(1)&&r.warehouse.inherited,"permanent handover");
        if(!reopen)try(var snapshots=Files.list(directory.resolve("dragonkingdoms-recovery"))){
            var match=snapshots.filter(path->path.toString().endsWith(".dat.original")).findFirst().orElseThrow();
            ok(Arrays.equals(original,Files.readAllBytes(match)),"byte-identical original");
        }
        var addr=Granary.at(f,pos);
        if(phase.equals("estateAck")){
            ok(addr!=null&&!f.deposits.blocked()&&r.warehouse.inbox.isEmpty()&&!addr.bay().broken,
                "replay confirmed parcels before later withdrawals");
            ok(addr.count(19)==0&&addr.count(1)==8&&r.warehouse.civil(r,1)==80&&r.physical(1)==88,"no treasury leak");
            f.changed();w.getDataStorage().save();
            for(int id:new int[]{79,80}){
                var actor=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(
                    new UUID(140,id),id==79?"LegacyHolder":"Buyer"));
                actor.load(net.minecraft.nbt.NbtIo.readCompressed(JournalChecks.file(actor).toFile()));
                w.addNewPlayer(actor);ok(f.deposits.recover(actor),"unblocked after recovery");
                ok(actor.getInventory().countItem(Items.IRON_INGOT)==(id==79?9:0)&&
                    actor.getInventory().countItem(Items.BREAD)==(id==80?24:0),"each withdrawal paid once");
                f.deposits.saved(actor);
            }
            var back=Ledger.read(f.ledger.save(new net.minecraft.nbt.CompoundTag())).sim.realms[1];
            ok(f.deposits.outstanding()==0&&back.warehouse.civil(back,1)==80&&back.physical(1)==88,"durable receipt heads");
            System.out.println("CHECK confirmed v2 recovery: 9 iron returned, 24 bread withdrawn, 8 still local, 80 civil");
            return;
        }
        if(phase.equals("estateV1")||phase.equals("estateV1Split")){
            boolean split=phase.equals("estateV1Split");
            var journal=net.minecraft.nbt.NbtIo.readCompressed(directory.resolve("dragonkingdoms_depot.dat").toFile());
            ok(journal.getInt("Edition")==1,"legacy public transfer format");
            ok(addr!=null&&addr.house()==0&&addr.count(1)==32&&r.physical(1)==112&&r.warehouse.civil(r,1)==80,
               "v1 principal replay separates the signed deposit from the treasury");
            var actor=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(140,79),"LegacyHolder"));
            actor.load(net.minecraft.nbt.NbtIo.readCompressed(JournalChecks.file(actor).toFile()));
            w.addNewPlayer(actor);
            int carriedWood=split?16:64,carriedRock=split?11:45;
            int storedWood=split?16:0,storedRock=split?12:0;
            int civilWood=split?66:34,civilRock=split?22:0;
            ok(f.deposits.recover(actor)&&actor.getInventory().countItem(Items.BREAD)==0&&
                actor.getInventory().countItem(Items.OAK_LOG)==carriedWood&&actor.getInventory().countItem(Items.COBBLESTONE)==carriedRock&&
                r.physical(2)+carriedWood==98&&r.physical(3)+carriedRock==45,"v1 base goods recovered once");
            ok(addr.count(2)==storedWood&&addr.count(3)==storedRock&&r.warehouse.civil(r,2)==civilWood&&
                r.warehouse.civil(r,3)==civilRock,"separate signed returns from the national remainder");
            f.changed();w.getDataStorage().save();f.deposits.saved(actor);
            ok(f.deposits.outstanding()==0&&!f.deposits.blocked(),"v1 settled");
            var restored=Ledger.read(f.ledger.save(new net.minecraft.nbt.CompoundTag())).sim.realms[1];
            var wh=restored.warehouse;var bay=wh.find(pos.asLong());
            ok(wh.available(restored,bay,1)==32&&wh.civil(restored,1)==80&&
                wh.available(restored,bay,2)==storedWood&&wh.civil(restored,2)==civilWood&&
                wh.available(restored,bay,3)==storedRock&&wh.civil(restored,3)==civilRock&&
                restored.physical(2)+carriedWood==98&&restored.physical(3)+carriedRock==45,"signed allocations survive reload");
            System.out.println("CHECK v1 timber local="+storedWood+" civil="+civilWood+" in bag="+carriedWood+
                ", rock local="+storedRock+" civil="+civilRock+" in bag="+carriedRock+" after reload");
            System.out.println("CHECK v1 interrupted deposit retains 32 local and 80 civil bread, no duplicate");
            return;
        }
        ok(addr!=null&&addr.open()&&addr.house()==0&&addr.owner()==r&&addr.count(19)==14&&
            Granary.at(f,pos.east(5)).count(19)==4&&!f.deposits.blocked(),"source stock and surviving branch");
        ok(addr.count(1)==0&&r.physical(1)==(reopen?79:80)&&r.warehouse.civil(r,1)==r.physical(1),
            "national remainder is not loot");
        var p=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(140,79),"LegacyHolder"));
        p.load(net.minecraft.nbt.NbtIo.readCompressed(JournalChecks.file(p).toFile()));
        w.addNewPlayer(p);
        ok(f.deposits.recover(p)&&p.getInventory().countItem(Items.IRON_INGOT)==0,"no replay to treasury and backpack");
        ok(p.getInventory().countItem(Items.OAK_LOG)==64&&addr.count(Warehouse.WOOD)==0&&
            r.physical(Warehouse.WOOD)==34&&r.warehouse.civil(r,Warehouse.WOOD)==34,"withdraw once before handover");
        if(!reopen){
            ok(r.warehouse.available(r,addr.bay(),19)==9&&f.deposits.outstanding()==2,"no early release");
            ok(new PublicDock(r,3,8,false).emergency(1)==1&&r.physical(1)==79,"one civil meal");
        }
        f.changed();w.getDataStorage().save();
        f.deposits.saved(p);f.deposits.saved(p);
        ok(f.deposits.outstanding()==0&&addr.count(19)==14&&r.warehouse.available(r,addr.bay(),19)==14,
            "both sides saved, released once");
        ok(r.history().stream().filter(text->text.contains("原仓实物")).count()==1,"single handover");
        ok(m.realms[0].physical(1)==80,"no spoils credited to crown");
        f.changed();w.getDataStorage().save();
        System.out.println("CHECK "+phase+" verified local iron 14, capital iron 4, relief reserve 79, timber 64+34, no regrant");
    }
    static void test(ServerLevel w,String phase)throws Exception{
        if(phase.startsWith("read151")){EditionChecks.verify(w,phase);return;}
        if(phase.startsWith("estate")){estate(w,phase);return;}
        if(phase.startsWith("marketUpgrade")){upgrade(w,phase);return;}
        if(phase.startsWith("works")){WorksChecks.run(w,phase);return;}
        if(phase.equals("marketTitles")){TitleTradeChecks.run(w);return;}
        if(phase.equals("marketShifts")){ShiftChecks.run(w);return;}
        if(phase.startsWith("optional")){OptionalClaims.run(w,phase);return;}
        if(phase.startsWith("journal")){JournalChecks.run(w,phase);return;}
        boolean fd=phase.equals("marketDelight");
        ok(Delight.loaded()==fd,"optional environment");
        var goods=Delight.goods();
        int count=0;
        for(var p:MarketGoods.CONFIG.products()){
            if(p.optional()&&!fd){ok(!goods.contains(p)&&Delight.item(p)==Items.AIR,"optional item leaked");continue;}
            ok(goods.contains(p)&&Delight.item(p)!=Items.AIR,"missing item or tag "+p.item());
            ok(Granary.kind(new ItemStack(Delight.item(p)))==p.slot(),"warehouse item "+p.item());
            if(p.optional())count++;
        }
        ok(count==(fd?16:0),"FD product count");
        System.out.println("CHECK registry, tags and depot round-trip: "+goods.size()+" goods ("+count+" optional)");
        var constructor=Watch.class.getDeclaredConstructor(ServerLevel.class);constructor.setAccessible(true);
        var watch=constructor.newInstance(w);set(null,"live",watch);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var c=watch.court;var f=watch.frontier;
        var pos=new BlockPos(4,64,4);w.getChunkAt(pos);
        c.map.sites.put(0,new Justice.Place(0,0,4,4,"Town"));c.map.radii.put(0,100);c.map.established.add(0);
        var r=f.sim.realms[0];var b=r.warehouse.add(0,pos.asLong());
        w.setBlock(pos,Mint.GRANARY.get().defaultBlockState(),2);
        var address=Granary.at(f,pos);
        ok(address.open(),"depot physical block");
        var book=new TradeBook(w);
        var network=book.network;var stock=book.stock;
        var t=network.admit(stock,0,0,0,4,4,MarketGoods.Industry.MINING,12);
        network.produce(stock,t,0,true,goods);
        var p=MarketGoods.BY_ITEM.get("coal");
        var shop=stock.shops.get(0);int before=shop.count("coal");
        ok(before>=4,"coal produced from deposit");
        var transfer=network.order(stock,t,pos.asLong(),p,4,7);
        ok(transfer!=null&&book.saveOrders(),"saved dock intent");
        long copper=shop.cash;
        RegionalMarkets.clear(f,book);RegionalMarkets.clear(f,book);
        ok(address.count(p.slot())==4&&shop.cash==copper&&shop.count("coal")==before-4&&
            network.docks.size()==1,"no early settlement or reapplication");
        w.getDataStorage().save();
        var copy=Ledger.read(f.ledger.save(new net.minecraft.nbt.CompoundTag()));
        ok(copy.applied.equals(f.ledger.applied)&&copy.sim.realms[0].warehouse.find(pos.asLong()).raw(p.slot())==4,"read back typed bays");
        var restarted=new TradeBook(w);
        ok(!restarted.failed&&restarted.network.docks.size()==1,"reopen published order");
        RegionalMarkets.clear(f,restarted);RegionalMarkets.clear(f,restarted);
        var settled=new TradeBook(w);
        ok(!settled.failed&&settled.network.docks.isEmpty()&&settled.stock.shops.get(0).cash==copper+7&&
            address.count(p.slot())==4,"only pay once");
        var mine=settled.network.towns.get(0);
        ok(settled.network.order(settled.stock,mine,pos.asLong(),p,-4,7)!=null,"public sale");
        RegionalMarkets.clear(f,settled);w.getDataStorage().save();RegionalMarkets.clear(f,settled);
        ok(address.count(p.slot())==0&&settled.stock.shops.get(0).count("coal")==before&&settled.stock.shops.get(0).cash==copper,
            "public purchase reconciled");
        System.out.println("CHECK durable deposit and withdrawal, reload, coin and cargo conservation");
        var player=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(1,140),"MarketTester"));
        player.moveTo(4.5,64,6.5,0,0);w.addNewPlayer(player);
        ok(f.deposits.recover(player),"journal entry");
        var menu=new Granary.Menu(1,player.getInventory(),address);
        ok(menu.stillValid(player),"reachable public depot");
        player.getInventory().setItem(9,new ItemStack(Items.IRON_INGOT,9));
        var quick=ClickType.QUICK_MOVE;
        menu.clicked(54,0,quick,player);
        ok(address.count(19)==9&&player.getInventory().countItem(Items.IRON_INGOT)==0,"shift deposit");
        int slot=-1;
        for(int i=0;i<54;i++)if(menu.getSlot(i).getItem().is(Items.IRON_INGOT))slot=i;
        ok(slot>=0,"mineral tab selected");
        menu.clicked(slot,0,quick,player);
        ok(address.count(19)==0&&player.getInventory().countItem(Items.IRON_INGOT)==9,"shift withdrawal");
        menu.clicked(8,0,quick,player);ok(player.getInventory().countItem(Items.BREAD)==0,"non-transferable navigation");
        menu.removed(player);
        System.out.println("CHECK paged public depot and real player inventory");
        var seller=Human.create(w);seller.moveTo(5.5,64,6.5,0,0);
        seller.setVillagerData(seller.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.TOOLSMITH));
        ok(watch.book.people.register(seller.getUUID(),"district/test/smith",0,w.getGameTime())!=null,"keeper registration");
        ok(w.addFreshEntity(seller)&&Life.managed(seller),"attached shopkeeper");
        var counter=Counters.personal(c,seller);
        ok(counter!=null,"licensed keeper");
        var market=Commerce.market(w);
        player.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
        var rev=market.book.stock.revision();
        ok(Counters.stock(watch,player,counter)==ShopGuide.Stock.UNKNOWN&&market.book.stock.revision()==rev&&
            !market.book.stock.traders.containsKey(seller.getUUID())&&market.session(player)==null,"read cannot admit a seller");
        var result=market.openResident(player,seller.blockPosition(),counter);
        ok(result.view()!=null,"open shop "+result.status());
        var view=result.view();
        var row=view.rows().stream().filter(e->e.id().equals("ask_coal")).findFirst().orElseThrow();
        ok(row.left()>0&&row.reason()==TradeStatus.OK&&view.industry()==MarketGoods.Industry.MINING,"stocked coal "+row);
        var keeper=market.book.stock.traders.get(seller.getUUID());
        int oldCoal=keeper.count("coal");long purse=keeper.cash;
        var request=new TradeView.Request(view.session(),view.token(),view.rows().indexOf(row),1);
        var paid=market.act(player,request,counter);
        ok(paid.status()==TradeStatus.BOUGHT&&keeper.count("coal")==oldCoal-4&&
            player.getInventory().countItem(Items.COAL)==4&&keeper.cash==purse+row.unit()-row.tax(),"purchased regional coal "+paid.status());
        ok(market.act(player,request,counter).status()!=TradeStatus.BOUGHT&&keeper.count("coal")==oldCoal-4,"spent request");
        var offer=paid.view().rows().stream().filter(e->e.id().equals("bid_coal")).findFirst().orElseThrow();
        ok(offer.unit()<row.unit(),"local spread");
        var sale=market.act(player,new TradeView.Request(paid.view().session(),paid.view().token(),
            paid.view().rows().indexOf(offer),1),counter);
        ok(sale.status()==TradeStatus.SOLD&&keeper.count("coal")==oldCoal&&player.getInventory().countItem(Items.COAL)==0&&
            keeper.cash==purse+row.unit()-row.tax()-offer.unit(),"sale settled "+sale.status());
        ok(!new TradeBook(w).failed,"reopen live bid and receipt");
        System.out.println("CHECK keeper buy/sell, inventory, tax, replay token and archive");
        GuideChecks.run(watch,market,player,counter,fd);
        BoroughChecks.verify(watch,w,fd);
        MarketSeason.run(watch);
    }
}
