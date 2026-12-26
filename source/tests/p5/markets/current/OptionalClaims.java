package realm.kingdoms;

import java.nio.file.Files;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static realm.kingdoms.ForgeCheck.*;

/** Keep a genuine block-entity claim through removal and reinstallation. */
final class OptionalClaims {
    // Farmer's Delight changes vanilla BowlFoodItem stack sizes. A saved
    // 16-bowl receipt must still settle into ordinary one-bowl slots.
    static void soup(Watch watch,String phase,Human seller)throws Exception{
        var w=watch.world;var f=watch.frontier;var book=Commerce.market(w).book;
        var a=Granary.at(f,JournalChecks.HERE);
        var item=Items.BEETROOT_SOUP;int slot=Granary.kind(new ItemStack(item));
        int size=new ItemStack(item).getMaxStackSize();
        System.out.println("CHECK "+phase+" bowl limit="+size);
        ok(size==(Delight.loaded()?16:1),"default vanilla soup override "+size);
        if(phase.equals("optionalWrite")){
            ok(a.store().put(a.owner(),a.bay(),slot,48,"test kitchen")==48,"three full stacks");
            for(int id=85;id<=87;id++){
                var p=JournalChecks.hero(w,id,JournalChecks.HERE);
                if(id==87)p.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),1));
                if(id!=86)JournalChecks.save(p);
                var menu=new Granary.Menu(id,p.getInventory(),a);
                menu.clicked(44,0,ClickType.PICKUP,p);
                int index=JournalChecks.slot(menu,item);ok(index>=0,"soup on shelf");
                menu.clicked(index,id==87?40:0,id==85?ClickType.QUICK_MOVE:id==86?ClickType.PICKUP:ClickType.SWAP,p);
                if(id==86){ok(menu.getCarried().getCount()==16,"saved cursor");JournalChecks.save(p);}
                menu.removed(p);
                if(id==87)prepareBread(w,seller,p);
            }
            ok(a.count(slot)==0,"48 bowls removed");
            var personal=JournalChecks.hero(w,91,JournalChecks.HERE);
            personal.getInventory().setItem(0,new ItemStack(item,16));
            personal.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),1));
            JournalChecks.save(personal);
            var swap=new Granary.Menu(91,personal.getInventory(),a);
            swap.clicked(81,40,ClickType.SWAP,personal);swap.removed(personal);
            prepareBread(w,seller,personal);
            var p=JournalChecks.hero(w,88,JournalChecks.HERE);
            p.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
            JournalChecks.save(p);
            ok(book.stock.supply(seller.getUUID(),"beetroot_soup",8)==8,"eight prepared bowls");
            var market=Commerce.market(w);var counter=Counters.personal(watch.court,seller);
            var view=market.openResident(p,seller.blockPosition(),counter).view();
            var row=view.rows().stream().filter(r->r.id().equals("ask_beetroot_soup")).findFirst().orElseThrow();
            var purchase=market.act(p,new TradeView.Request(view.session(),view.token(),view.rows().indexOf(row),8),counter);
            ok(purchase.status()==TradeStatus.BOUGHT&&p.getInventory().countItem(item)==8,"stacked sale");
            market.close(p.getUUID());
            return;
        }
        for(int id:new int[]{85,86,87,88,91}){
            var p=JournalChecks.hero(w,id,JournalChecks.HERE);
            p.load(NbtIo.readCompressed(JournalChecks.file(p).toFile()));
            if(id==85&&!Delight.loaded()){
                for(int i=9;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.DIAMOND,64));
                var shortage=book.recover(p,watch.court);
                ok(shortage==TradeStatus.SPACE&&p.getInventory().countItem(item)==0&&
                    p.getInventory().countItem(Items.DIAMOND)==27*64,"no partial delivery into a full bag");
                ok(Commerce.recoveryMessage(p,shortage).equals(net.minecraft.network.chat.Component.translatable(
                    "dragonkingdoms.depot.hold")),"pending public delivery notice");
                p.getInventory().clearContent();
            }
            if(id==88&&!Delight.loaded()){
                var inv=p.getInventory();
                for(int i=5;i<36;i++)if(i!=10)inv.setItem(i,new ItemStack(Items.DIAMOND,64));
                var before=new Tray(p);
                var shortage=book.recover(p,watch.court);
                ok(shortage==TradeStatus.SPACE&&before.matches(p)&&Commerce.recoveryMessage(p,shortage).equals(
                    TradeStatus.SPACE.message()),"shop-only receipt does not claim a depot debt");
                for(int i=5;i<36;i++)if(i!=10)inv.setItem(i,ItemStack.EMPTY);
            }
            var current=id==87||id==91?new TradeBook(BookIO.directory(w).resolve("bread-offer-"+id+".dat")):book;
            if(!Delight.loaded()&&(id==87||id==91))quoteRecovery(watch,current,p,a,id==87);
            var state=current.recover(p,watch.court);
            ok(state==TradeStatus.OK&&current.recover(p,watch.court)==TradeStatus.OK,"changed stack size "+id+" "+state);
            if(id==87||id==91){
                ok(current.prepared==null&&current.disputed.isEmpty()&&current.frozen.isEmpty()&&
                    new Tray(p).total()==100&&p.getInventory().countItem(Items.BREAD)==0&&
                    p.getInventory().getItem(40).is(item)&&p.getInventory().getItem(40).getCount()==1,
                    "preparation checked before splitting off-hand");
                System.out.println("CHECK "+phase+" actor "+id+" cancelled bread intent, 100 copper retained, 1 soup off-hand + 15 in bag");
            }
            int total=0;
            for(int index=0;index<p.getInventory().getContainerSize();index++){
                var stack=p.getInventory().getItem(index);
                if(stack.is(item)){
                    ok(stack.getCount()<=size,"legal stack after removal");
                    total+=stack.getCount();
                }
            }
            ok(total==(id==88?8:16)&&a.count(slot)==0,"all bowls exactly once "+id+" got "+total);
            JournalChecks.save(p);
        }
        System.out.println("CHECK 48 public + 8 purchased + 16 private bowls across main, cursor and off-hand");
    }
    private static void quoteRecovery(Watch watch,TradeBook book,FakePlayer p,Granary.Address a,boolean owed)throws Exception{
        var tray=new Tray(p);var hand=p.getInventory().getItem(40).copy();
        var marks=p.getPersistentData().copy();
        p.containerMenu=new Granary.Menu(6,p.getInventory(),a);
        ok(book.recover(p,watch.court)==TradeStatus.MENU&&book.prepared!=null,"quote waits for menu close");
        p.containerMenu=p.inventoryMenu;

        // Deterministic failure on Windows and Linux: move only the test
        // copy after reading it. The writer must refuse a missing original.
        var file=book.file;
        var copy=Files.copy(file,file.resolveSibling("failed-"+file.getFileName()));
        var failed=new TradeBook(copy);
        ok(!failed.failed&&failed.prepared!=null,"valid preparation before write failure");
        Files.move(copy,copy.resolveSibling("held-"+file.getFileName()));
        ok(failed.recover(p,watch.court)==TradeStatus.FROZEN&&failed.failed&&Files.notExists(copy)&&
            tray.matches(p)&&ItemStack.matches(hand,p.getInventory().getItem(40))&&marks.equals(p.getPersistentData()),
            "failed publication leaves the player at the saved boundary");
        JournalChecks.save(p);
        p.load(NbtIo.readCompressed(JournalChecks.file(p).toFile()));

        // Leave 14 slots for 15 bowls. A real withdrawal remains due,
        // whereas a private swap need not be repeated for a cancelled sale.
        var other=new FakePlayer(watch.world,p.getGameProfile());
        other.load(NbtIo.readCompressed(JournalChecks.file(p).toFile()));
        var inv=other.getInventory();
        for(int i=15;i<36;i++)inv.setItem(i,new ItemStack(Items.DIAMOND,64));
        var before=new Tray(other);
        var shortBag=new TradeBook(Files.copy(file,file.resolveSibling("full-"+file.getFileName())));
        var expected=owed?TradeStatus.SPACE:TradeStatus.OK;
        ok(shortBag.recover(other,watch.court)==expected&&shortBag.prepared==null,"no uncommitted order left");
        var again=new TradeBook(shortBag.file);
        ok(again.prepared==null&&again.recover(other,watch.court)==expected&&before.matches(other)&&
            ItemStack.matches(hand,inv.getItem(40))&&marks.equals(other.getPersistentData()),"stable retry without space");
        if(owed){
            var removed=inv.removeItemNoUpdate(35);
            ok(removed.is(Items.DIAMOND)&&removed.getCount()==64&&again.recover(other,watch.court)==TradeStatus.OK&&
                again.recover(other,watch.court)==TradeStatus.OK&&inv.countItem(Items.DIAMOND)==20*64&&
                inv.countItem(Items.BEETROOT_SOUP)==16&&inv.getItem(40).getCount()==1&&
                new Tray(other).total()==100&&inv.countItem(Items.BREAD)==0,"last slot freed, exact delivery");
        }
        System.out.println("CHECK quote menu and failed write kept player intact, owed="+owed+" short bag twice="+expected);
    }
    private static void prepareBread(ServerLevel w,Human seller,net.minecraft.server.level.ServerPlayer p){
        var book=new TradeBook(BookIO.directory(w).resolve("bread-offer-"+p.getUUID().getLeastSignificantBits()+".dat"));
        ok(book.admit(seller.getUUID(),"test/bread",0,1,0,Goods.FARMER),"bread counter");
        var shelf=book.stock.quote(0,1,seller.getUUID(),0,Goods.get(0,"ask_bread"),0,false,0);
        var tray=new Tray(p);int left=shelf.bin().left();
        ok(p.getInventory().getItem(40).getCount()==16&&tray.buy(new ItemStack(Items.BREAD),3,10)==TradeStatus.OK&&
            tray.changes().stream().anyMatch(e->e.slot()==0&&e.before().getByte("Count")==0),"sale needs empty slot zero");
        var r=new TradeBook.Receipt(1,0,0,1,0,0,"ask_bread",1,3,10,0,left,left-1);
        book.prepared=book.ticket(p,tray,r,shelf,null,null,null);
        book.sequence=1;book.checkpoint.put(p.getUUID(),0L);
        ok(book.flush(),"cut before bread payment");
    }
    // An offer prepared after a withdrawal, with neither sale receipt
    // committed. A temporarily absent registry must not stall other accounts.
    static void interruption(Watch watch,String phase,Human seller)throws Exception{
        var w=watch.world;var f=watch.frontier;
        var a=Granary.at(f,JournalChecks.HERE);
        var item=MarketGoods.BY_ITEM.get("farmersdelight:tomato");
        var p=JournalChecks.hero(w,89,JournalChecks.HERE);
        var path=BookIO.directory(w).resolve("uncommitted-offer.dat");
        var b=new TradeBook(path);
        if(phase.equals("optionalWrite")){
            JournalChecks.save(p);
            ok(a.store().put(a.owner(),a.bay(),item.slot(),4,"produce")==4,"four additional tomatoes");
            var menu=new Granary.Menu(13,p.getInventory(),a);
            menu.clicked(53,0,ClickType.PICKUP,p);
            menu.clicked(JournalChecks.slot(menu,Delight.item(item)),0,ClickType.QUICK_MOVE,p);menu.removed(p);
            ok(b.admit(seller.getUUID(),"test/counter",0,1,0,Goods.FARMER),"merchant registered");
            var shelf=b.stock.quote(0,1,seller.getUUID(),0,Goods.get(0,item.id(false)),0,false,0);
            var tray=new Tray(p);
            ok(tray.take(new ItemStack(Delight.item(item)),4)==TradeStatus.OK&&tray.pay(-5)==TradeStatus.OK,"sell preview");
            int left=shelf.bin().left();
            var r=new TradeBook.Receipt(1,0,0,1,0,0,item.id(false),1,4,-5,0,left,left-1);
            b.prepared=b.ticket(p,tray,r,shelf,null,null,null);
            b.sequence=1;b.checkpoint.put(p.getUUID(),0L);
            ok(b.flush(),"interrupt before inventory changes");
            return;
        }
        p.load(NbtIo.readCompressed(JournalChecks.file(p).toFile()));
        var status=b.recover(p,watch.court);
        ok(!b.failed&&b.pending.isEmpty()&&b.recent.isEmpty()&&new Tray(p).total()==0,"unpaid offer stays unpaid");
        if(!Delight.loaded()){
            ok(status==TradeStatus.UNAVAILABLE,"missing stock deferred");
            var other=JournalChecks.hero(w,90,JournalChecks.HERE);
            // Exercise an actual payment on the reopened ledger copy while
            // leaving the interrupted owner's evidence intact for reinstallation.
            var test=java.nio.file.Files.copy(path,path.resolveSibling("other-customer.dat"));
            var market=new TradeBook(test);
            ok(market.recover(other,watch.court)==TradeStatus.OK,"unrelated customer during registry removal");
            var keeper=market.stock.traders.keySet().iterator().next();
            var shelf=market.stock.quote(0,1,keeper,0,Goods.get(0,"ask_bread"),0,false,0);
            var shop=market.stock.traders.get(keeper);
            int bread=shop.count("bread");long cash=shop.cash;
            other.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),1));
            var tray=new Tray(other);int left=shelf.bin().left();
            ok(tray.buy(new ItemStack(Items.BREAD),3,10)==TradeStatus.OK,"unrelated bread purchase");
            var receipt=new TradeBook.Receipt(market.next(),0,0,1,0,0,"ask_bread",1,3,10,0,left,left-1);
            var ticket=market.ticket(other,tray,receipt,shelf,null,null,null);
            ok(market.exchange(other,watch.court,tray,ticket,()->TradeStatus.OK)==TradeStatus.OK&&
                new Tray(other).total()==90&&other.getInventory().countItem(Items.BREAD)==3&&
                shop.count("bread")==bread-3&&shop.cash==cash+10,"second player pays once and takes three loaves");
            System.out.println("CHECK independent player bought 3 actual loaves, 100 -> 90 copper");
        }else ok(status==TradeStatus.OK&&b.prepared==null&&p.getInventory().countItem(Delight.item(item))==4,
            "the withdrawal survives but the unsigned sale was never paid");
        System.out.println("CHECK "+phase+" interrupted offer, other account unaffected, zero mistaken payment");
    }
    static void transfers(Watch watch,String phase)throws Exception{
        var w=watch.world;var f=watch.frontier;var r=f.sim.realms[0];
        var pos=JournalChecks.HERE;w.getChunkAt(pos);
        var court=watch.court;
        court.map.sites.put(0,new Justice.Place(0,0,4,4,"Kitchen"));court.map.radii.put(0,100);court.map.established.add(0);
        var book=Commerce.market(w).book;
        var product=MarketGoods.BY_ITEM.get("farmersdelight:tomato");
        var tomato=Delight.item(product);
        if(phase.equals("optionalWrite")){
            var bay=r.warehouse.add(0,pos.asLong());
            w.setBlock(pos,Mint.GRANARY.get().defaultBlockState(),2);
            ok(r.warehouse.put(r,bay,product.slot(),8,"produce")==8,"eight tomatoes");
            var a=Granary.at(f,pos);
            var seller=Human.create(w);seller.moveTo(5.5,64,6.5,0,0);
            seller.setVillagerData(seller.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
            ok(watch.book.people.register(seller.getUUID(),"district/fixture/cook",0,w.getGameTime())!=null&&
                w.addFreshEntity(seller)&&Life.managed(seller),"licensed cook");
            for(int id=1;id<=4;id++){
                var p=JournalChecks.hero(w,80+id,pos);
                if(id>=3)p.getInventory().setItem(9,new ItemStack(tomato,id==3?4:1));
                if(id!=4)JournalChecks.save(p);
                var menu=new Granary.Menu(id,p.getInventory(),a);
                if(id<=2){
                    menu.clicked(53,0,ClickType.PICKUP,p);
                    int at=JournalChecks.slot(menu,tomato);ok(at>=0,"food column");
                    menu.clicked(at,id==1?1:0,ClickType.PICKUP,p);
                    menu.clicked(54,0,ClickType.PICKUP,p);
                    ok(p.getInventory().countItem(tomato)==4,"took four");
                }else if(id==3)menu.clicked(54,0,ClickType.QUICK_MOVE,p);
                else{
                    menu.clicked(54,0,ClickType.PICKUP,p);
                    ok(menu.getCarried().is(tomato),"optional cursor");
                    JournalChecks.save(p);
                }
                menu.removed(p);
                if(id==1)JournalChecks.trade(f,p,seller,product.id(false),TradeStatus.SOLD);
            }
            ok(a.count(product.slot())==4&&f.deposits.outstanding()==3&&book.pending.size()==1,"open receipts");
            soup(watch,phase,seller);interruption(watch,phase,seller);
        }else for(int id=1;id<=4;id++){
            var p=JournalChecks.hero(w,80+id,pos);
            p.load(NbtIo.readCompressed(JournalChecks.file(p).toFile()));
            var status=book.recover(p,court);
            if(!Delight.loaded()){
                if(id==3)NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),
                    BookIO.directory(w).resolve("without-registry.nbt").toFile());
                ok(status==TradeStatus.UNAVAILABLE&&!f.deposits.blocked()&&!book.frozen.contains(p.getUUID()),
                    "temporary missing item "+id+" "+status);
                ok(Commerce.recoveryMessage(p,status).getString().equals(StatusNote.of(StatusNote.Code.DEPOT_MISSING)
                    .render(!p.getLanguage().startsWith("zh"))),"missing item shows backup advice");
            }else{
                ok(status==TradeStatus.OK&&book.recover(p,court)==TradeStatus.OK&&p.getInventory().countItem(tomato)==
                    (id==2?4:id==4?1:0),"reinstall delivered exactly once "+id+" "+status);
                ok((new Tray(p).total()>0)==(id==1),"only one paid sale");
                if(id==3){
                    // Compare the saved missing-mod player with the untouched
                    // original on independent copies of the same journal.
                    var erased=new FakePlayer(w,p.getGameProfile());
                    erased.load(NbtIo.readCompressed(BookIO.directory(w).resolve("without-registry.nbt").toFile()));
                    var copy=new Frontier(watch,w,Ledger.read(f.ledger.save(new CompoundTag())));
                    var old=Granary.at(copy,pos);
                    ok(erased.getInventory().countItem(tomato)==0&&copy.deposits.status(erased)==TradeStatus.FROZEN&&
                        !old.bay().broken&&old.store().available(old.owner(),old.bay(),product.slot())==0&&
                        old.store().waiting(old.bay(),product.slot(),p.getUUID())==4,"erased personal slot never releases a duplicate");
                    System.out.println("CHECK erased player snapshot held only the unmatched parcel, original snapshot restored");
                }
            }
        }
        if(!phase.equals("optionalWrite")){soup(watch,phase,null);interruption(watch,phase,null);}
        ok(!book.failed&&!f.deposits.blocked()&&Granary.at(f,pos).count(product.slot())==4,"protected parcel");
        System.out.println("CHECK "+phase+" pending optional withdrawal, deposit, sale and cursor");
    }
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
        transfers(watch,phase);
        ledger.setDirty();w.getDataStorage().save();
        System.out.println("CHECK "+phase+" exact cutting board key and properties, protected coordinate, court and 53 loaves");
    }
}
