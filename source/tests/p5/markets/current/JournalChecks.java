package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import static realm.kingdoms.ForgeCheck.*;
import static realm.kingdoms.Warehouse.*;

/** Three independent server starts. The first stops with both journals on disk
 * but the two player files still at the pre-transaction checkpoint. */
final class JournalChecks {
    static final BlockPos HERE=new BlockPos(4,64,4),THERE=HERE.east(9);
    static FakePlayer hero(ServerLevel w,int id,BlockPos pos){
        var p=new FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(140,id),"Tester"+id));
        p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+2.5,0,0);w.addNewPlayer(p);
        return p;
    }
    static Path file(ServerPlayer p){
        return p.getServer().getWorldPath(LevelResource.ROOT).resolve("playerdata").resolve(p.getUUID()+".dat");
    }
    static void save(ServerPlayer p)throws Exception{
        Files.createDirectories(file(p).getParent());
        NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),file(p).toFile());
    }
    static int slot(Granary.Menu menu,Item it){
        for(int i=0;i<54;i++)if(menu.getSlot(i).getItem().is(it))return i;
        return -1;
    }
    static void trade(Frontier f,ServerPlayer p,Human seller,String id,TradeStatus expected){
        var market=Commerce.market(f.world);
        var counter=Counters.personal(f.watch.court,seller);
        var start=market.openResident(p,seller.blockPosition(),counter);
        var view=start.view();ok(view!=null,"market "+start.status());
        var row=view.rows().stream().filter(l->l.id().equals(id)).findFirst().orElseThrow();
        var sale=market.act(p,new TradeView.Request(view.session(),view.token(),view.rows().indexOf(row),1),counter);
        ok(sale.status()==expected,id+" "+sale.status()+" "+row);
        market.close(p.getUUID());
    }
    static void write(Frontier f,FakePlayer buyer,FakePlayer farmer)throws Exception{
        var w=f.world;var r=f.sim.realms[0];
        for(var point:List.of(THERE,HERE)){
            r.warehouse.add(0,point.asLong());
            w.setBlock(point,Mint.GRANARY.get().defaultBlockState(),2);
        }
        var a=Granary.at(f,HERE);
        a.store().put(r,a.bay(),CARROT,33,"unrelated stock");
        a.store().put(r,a.bay(),WHEAT,8,"harvest");
        var keeper=Human.create(w);keeper.moveTo(5.5,64,6.5,0,0);
        keeper.setVillagerData(keeper.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
        ok(f.watch.book.people.register(keeper.getUUID(),"district/test/grower",0,w.getGameTime())!=null,"keeper");
        ok(w.addFreshEntity(keeper)&&Life.managed(keeper),"grower");
        buyer.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
        save(buyer);save(farmer);
        trade(f,buyer,keeper,"ask_baked_potato",TradeStatus.BOUGHT);
        var menu=new Granary.Menu(1,buyer.getInventory(),a);
        int item=buyer.getInventory().findSlotMatchingItem(new ItemStack(Items.BAKED_POTATO));
        ok(item>=0,"received four potatoes");
        menu.clicked(item<9?81+item:45+item,0,ClickType.QUICK_MOVE,buyer);menu.removed(buyer);
        int kind=Granary.kind(new ItemStack(Items.BAKED_POTATO));
        ok(a.count(kind)==4&&a.store().available(r,a.bay(),kind)==0&&
            Granary.at(f,THERE).count(kind)==0&&buyer.getInventory().countItem(Items.BAKED_POTATO)==0,"no early routing");
        ok(f.deposits.recover(farmer),"independent player");
        menu=new Granary.Menu(2,farmer.getInventory(),a);
        menu.clicked(44,0,ClickType.PICKUP,farmer);
        ok(slot(menu,Items.BAKED_POTATO)<0,"unconfirmed goods inaccessible");
        menu.clicked(8,0,ClickType.PICKUP,farmer);
        menu.clicked(3,0,ClickType.PICKUP,farmer);
        ok(menu.getCarried().getCount()==8,"cursor before sale");
        NbtIo.writeCompressed(farmer.saveWithoutId(new CompoundTag()),BookIO.directory(w).resolve("cursor.dat").toFile());
        menu.clicked(55,0,ClickType.PICKUP,farmer);menu.removed(farmer);
        ok(farmer.getInventory().countItem(Items.WHEAT)==8,"physical withdrawal");
        trade(f,farmer,keeper,"bid_wheat",TradeStatus.SOLD);
        // Also interleave both journals for the same player: purchase,
        // hand deposit, withdrawal, sale. Keep the halfway player for a cut.
        var walker=hero(w,4,HERE);
        walker.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));save(walker);
        a.store().put(r,a.bay(),POTATO,4,"second harvest");
        trade(f,walker,keeper,"ask_bread",TradeStatus.BOUGHT);
        var bag=walker.getInventory();
        int bread=bag.findSlotMatchingItem(new ItemStack(Items.BREAD));
        menu=new Granary.Menu(4,bag,a);
        menu.clicked(bread<9?81+bread:45+bread,0,ClickType.PICKUP,walker);
        menu.clicked(0,0,ClickType.PICKUP,walker);
        ok(bag.countItem(Items.BREAD)==0&&menu.getCarried().isEmpty(),"bread deposited from cursor");
        var observed=new ArrayList<Integer>();
        var visible=new FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(140,87),"Viewer")){
            @Override public void displayClientMessage(net.minecraft.network.chat.Component text,boolean overlay){
                if(text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents message&&
                    message.getKey().equals("dragonkingdoms.depot.stock"))observed.add((Integer)message.getArgs()[0]);
            }
            @Override public OptionalInt openMenu(net.minecraft.world.MenuProvider provider){return OptionalInt.empty();}
        };
        visible.moveTo(4.5,64,6.5,0,0);w.addNewPlayer(visible);
        Granary.open(w,visible,HERE);
        int shown=new Granary.Menu(21,visible.getInventory(),a).getSlot(0).getItem().getCount();
        ok(shown==a.count(BREAD)-3&&observed.equals(List.of(shown)),"stock message cannot reveal another owner's parcel");
        NbtIo.writeCompressed(walker.saveWithoutId(new CompoundTag()),BookIO.directory(w).resolve("halfway.dat").toFile());
        menu.clicked(slot(menu,Items.POTATO),0,ClickType.QUICK_MOVE,walker);menu.removed(walker);
        ok(bag.countItem(Items.POTATO)==4,"received fresh produce");
        trade(f,walker,keeper,"bid_potato",TradeStatus.SOLD);
        var data=new CompoundTag();
        data.putLong("Walk",new Tray(walker).total());
        for(int id:new int[]{5,6}){
            var user=hero(w,id,HERE);var inventory=user.getInventory();
            inventory.setItem(id==5?40:0,new ItemStack(Items.WHEAT,8));
            if(id==6)inventory.setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
            save(user);
            var move=new Granary.Menu(id,inventory,a);
            move.clicked(81,40,ClickType.SWAP,user);move.removed(user);
            ok(inventory.getItem(id==5?0:40).is(Items.WHEAT),"F key swaps the off-hand");
            if(id==5)trade(f,user,keeper,"bid_wheat",TradeStatus.SOLD);
            else trade(f,user,keeper,"ask_bread",TradeStatus.BOUGHT);
            data.putLong("Swap"+id,new Tray(user).total());
        }
        prepared(f,a,keeper);
        shuffle(f,a);
        data.putLong("Paid",new Tray(buyer).total());data.putLong("Earned",new Tray(farmer).total());
        ok(data.getLong("Paid")<500&&data.getLong("Earned")>0,"settlement");
        NbtIo.writeCompressed(data,BookIO.directory(w).resolve("expected.dat").toFile());
        w.getDataStorage().save();
        System.out.println("CHECK real buy to deposit, cursor withdrawal to sale, player files at different checkpoints");
    }
    static void prepared(Frontier f,Granary.Address a,Human seller)throws Exception{
        var p=hero(f.world,7,HERE);
        p.getInventory().setItem(0,new ItemStack(Items.WHEAT,8));
        var menu=new Granary.Menu(7,p.getInventory(),a);
        menu.clicked(81,0,ClickType.PICKUP,p);save(p);
        menu.clicked(55,0,ClickType.PICKUP,p);menu.removed(p);
        var b=new TradeBook(BookIO.directory(f.world).resolve("only-prepared.dat"));
        ok(b.admit(seller.getUUID(),"test/prepare",0,1,0,Goods.FARMER),"prepare keeper");
        var shelf=b.stock.quote(0,1,seller.getUUID(),0,Goods.get(0,"bid_wheat"),0,false,0);
        var tray=new Tray(p);
        ok(tray.take(new ItemStack(Items.WHEAT),8)==TradeStatus.OK&&tray.pay(-4)==TradeStatus.OK,"preview");
        int left=shelf.bin().left();
        var r=new TradeBook.Receipt(b.next(),0,0,1,0,0,"bid_wheat",1,8,-4,0,left,left-1);
        b.prepared=b.ticket(p,tray,r,shelf,null,null,null);
        b.sequence=r.id();b.checkpoint.put(p.getUUID(),0L);
        ok(b.flush(),"interrupt before promotion");
    }
    static void shuffle(Frontier f,Granary.Address a)throws Exception{
        var p=hero(f.world,8,HERE);
        p.getInventory().setItem(9,new ItemStack(Items.PUMPKIN,5));
        var menu=new Granary.Menu(8,p.getInventory(),a);p.containerMenu=menu;
        for(int i=54;i<74;i++){
            menu.clicked(i,0,ClickType.PICKUP,p);menu.clicked(i+1,0,ClickType.PICKUP,p);
            if(i==54){
                save(p);
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                    new net.minecraftforge.event.entity.player.PlayerEvent.SaveToFile(p,file(p).getParent().toFile(),p.getStringUUID()));
            }
        }
        menu.clicked(74,0,ClickType.QUICK_MOVE,p);menu.removed(p);p.containerMenu=p.inventoryMenu;
        ok(a.count(PUMPKIN)==5&&p.getInventory().countItem(Items.PUMPKIN)==0,"long gesture donation");
    }
    static void supplemental(Frontier f,TradeBook b,Granary.Address a,CompoundTag expected)throws Exception{
        for(int id:new int[]{5,6,7,8}){
            var p=hero(f.world,id,HERE);p.load(NbtIo.readCompressed(file(p).toFile()));
            var book=id==7?new TradeBook(BookIO.directory(f.world).resolve("only-prepared.dat")):b;
            ok(book.recover(p,f.watch.court)==TradeStatus.OK&&book.recover(p,f.watch.court)==TradeStatus.OK,"resume actor "+id);
            var inv=p.getInventory();
            if(id==8)ok(a.count(PUMPKIN)==5&&inv.countItem(Items.PUMPKIN)==0,"preserved middle of 40 moves");
            else if(id==7)ok(book.prepared==null&&book.pending.isEmpty()&&inv.countItem(Items.WHEAT)==8&&
                new Tray(p).total()==0&&f.deposits.settled(p),"interrupted sale returns a single cursor stack");
            else{
                ok(new Tray(p).total()==expected.getLong("Swap"+id),"price after swap");
                ok(id==5?inv.getItem(40).isEmpty()&&inv.countItem(Items.WHEAT)==0:
                    inv.getItem(40).is(Items.WHEAT)&&inv.getItem(40).getCount()==8&&inv.countItem(Items.BREAD)==3,
                    "off-hand and main inventory move together "+id);
            }
            save(p);f.deposits.saved(p);book.saved(p,f.watch.court);
        }
        System.out.println("CHECK both F swaps, interruption before sale, saved cursor and 40 inventory moves");
    }
    static void drift(Frontier f,Granary.Address a)throws Exception{
        var p=hero(f.world,11,HERE);var inv=p.getInventory();
        var warehouse=a.store();
        int extra=a.count(BREAD)-40;
        ok(extra>=0&&warehouse.take(a.owner(),a.bay(),BREAD,extra,"meal",false)==extra,"40 public loaves");
        inv.setItem(0,new ItemStack(Items.BREAD,39));inv.setItem(1,new ItemStack(Items.BREAD,37));
        inv.setItem(9,new ItemStack(Items.BREAD,8));
        var before=p.saveWithoutId(new CompoundTag());
        var saved=f.ledger.save(new CompoundTag()).copy();
        ok(f.ledger.transferred>0&&warehouse.take(a.owner(),a.bay(),BREAD,1,"between saves",false)==1,"NPC meal");
        var menu=new Granary.Menu(11,inv,a);
        menu.clicked(54,0,ClickType.QUICK_MOVE,p);
        menu.clicked(0,0,ClickType.SWAP,p);
        ok(inv.getItem(0).getCount()==47&&a.count(BREAD)==39&&warehouse.waiting(a.bay(),BREAD,null)==0,"only my parcel");
        var returned=new Frontier(f.watch,f.world,Ledger.read(saved.copy()));
        ok(!returned.deposits.blocked()&&Granary.at(returned,HERE).count(BREAD)==40,"private return survives drift");
        menu.clicked(0,1,ClickType.SWAP,p);
        ok(inv.getItem(1).getCount()==39&&a.count(BREAD)==37,"two actual units");
        var again=new Frontier(f.watch,f.world,Ledger.read(saved.copy()));
        var loaded=new FakePlayer(f.world,p.getGameProfile());loaded.load(before);
        var live=Granary.at(again,HERE);
        ok(live!=null&&!again.deposits.blocked()&&again.deposits.recover(loaded)&&again.deposits.recover(loaded)&&
            live.count(BREAD)==38&&live.count(CARROT)==33&&loaded.getInventory().countItem(Items.BREAD)==86,"restore public debit only");
        for(boolean bound:new boolean[]{true,false}){
            var cut=Ledger.read(saved.copy());var owner=cut.sim.realms[0];
            var source=owner.warehouse.find(HERE.asLong());
            ok(owner.reserve("material",bound?3:owner.grain-1,0,0),"reserve before replay");
            if(bound)ok(owner.bind("material",source),"local pledge");
            var conflict=new Frontier(f.watch,f.world,cut);
            ok(conflict.deposits.blocked()&&conflict.deposits.heldReceipt(HERE)==cut.transferred&&
                source.custody[BREAD]==40&&Granary.at(conflict,THERE)!=null,"pledge drift refused "+bound);
        }
        System.out.println("CHECK 40 saved, one unsaved meal, 8 staged and returned, 2 withdrawn, 38 public + 86 player after cut");
        System.out.println("CHECK changed bound and unbound pledges held, neighbour remains operational");
    }
    static void run(ServerLevel w,String phase)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var f=watch.frontier;var c=watch.court;
        w.getChunkAt(HERE);w.getChunkAt(THERE);
        c.map.sites.put(0,new Justice.Place(0,0,4,4,"Test"));c.map.radii.put(0,100);c.map.established.add(0);
        var buyer=hero(w,1,HERE);var farmer=hero(w,2,HERE);
        if(phase.equals("journalWrite")){write(f,buyer,farmer);return;}
        var market=Commerce.market(w);
        var data=NbtIo.readCompressed(BookIO.directory(w).resolve("expected.dat").toFile());
        var a=Granary.at(f,HERE);var dest=Granary.at(f,THERE);
        int kind=Granary.kind(new ItemStack(Items.BAKED_POTATO));
        if(phase.equals("journalConflict")){
            buyer.load(NbtIo.readCompressed(file(buyer).toFile()));
            buyer.getInventory().setItem(10,new ItemStack(Items.DIAMOND,2));
            ok(market.book.recover(buyer,c)==TradeStatus.FROZEN&&buyer.getInventory().countItem(Items.DIAMOND)==2&&
                buyer.getInventory().countItem(Items.BAKED_POTATO)==0,"conflicting slot preserved");
            Provision.route(f);
            ok(a.store().available(a.owner(),a.bay(),kind)==0&&dest.count(kind)==0&&a.count(kind)==4&&
                a.count(CARROT)==33&&!a.bay().broken,"only the unconfirmed parcel is isolated");
            var other=hero(w,9,HERE);
            ok(f.deposits.recover(other),"unrelated player can enter");
            var menu=new Granary.Menu(6,other.getInventory(),a);
            menu.clicked(slot(menu,Items.CARROT),0,ClickType.QUICK_MOVE,other);
            ok(other.getInventory().countItem(Items.CARROT)==33&&a.count(CARROT)==0,"unrelated contents still usable");
            var interrupted=hero(w,7,HERE);
            interrupted.load(NbtIo.readCompressed(file(interrupted).toFile()));
            interrupted.getInventory().setItem(10,new ItemStack(Items.DIAMOND));
            var separate=new TradeBook(BookIO.directory(w).resolve("only-prepared.dat"));
            ok(separate.recover(interrupted,c)==TradeStatus.FROZEN&&separate.prepared==null&&
                separate.disputed.containsKey(interrupted.getUUID())&&interrupted.getInventory().getItem(10).is(Items.DIAMOND),
                "ambiguous preparation is isolated per player");
            var clean=hero(w,90,HERE);
            ok(new TradeBook(separate.file).recover(clean,c)==TradeStatus.OK,"unrelated market still opens after a cut");
            System.out.println("CHECK ambiguous trade, private slot intact, donated stock inaccessible and unrelated carrots available");
            return;
        }
        var walker=hero(w,4,HERE);
        for(var p:List.of(farmer,buyer,walker)){
            var input=file(p);
            if(phase.equals("journalMiddle")&&p!=buyer)
                input=BookIO.directory(w).resolve(p==walker?"halfway.dat":"cursor.dat");
            p.load(NbtIo.readCompressed(input.toFile()));
            var method=Commerce.class.getDeclaredMethod("tick",TickEvent.PlayerTickEvent.class);
            method.setAccessible(true);
            method.invoke(null,new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p));
            System.out.println("CHECK first recovery "+phase+" actor="+p.getUUID()+" wheat="+p.getInventory().countItem(Items.WHEAT)+
                " settled="+f.deposits.settled(p));
            ok(f.deposits.ready(p)&&market.book.recover(p,c)==TradeStatus.OK&&f.deposits.recover(p),"joint replay "+p.getUUID());
            System.out.println("CHECK repeated recovery "+phase+" wheat="+p.getInventory().countItem(Items.WHEAT));
            ok(f.deposits.settled(p),"cursor no longer payable");
            ok(new Tray(p).total()==data.getLong(p==buyer?"Paid":p==farmer?"Earned":"Walk"),"no second payment");
            ok(p.getInventory().countItem(Items.BAKED_POTATO)==0&&p.getInventory().countItem(Items.WHEAT)==0,"no second delivery");
        }
        ok(!f.deposits.blocked()&&a.count(CARROT)==33&&a.count(WHEAT)==0&&
            a.count(kind)+dest.count(kind)==4,"unrelated goods, no double delivery");
        ok(walker.getInventory().countItem(Items.POTATO)==0&&walker.getInventory().countItem(Items.BREAD)==0&&
            a.count(BREAD)+dest.count(BREAD)==83,"alternating chain settled once");
        if(phase.equals("journalMiddle")){
            System.out.println("CHECK middle of purchase / deposit / withdrawal / sale, all four receipts matched");
            return;
        }
        if(phase.equals("journalRecover")){
            for(var p:List.of(buyer,farmer,walker)){
                save(p);f.deposits.saved(p);market.book.saved(p,c);
            }
            supplemental(f,market.book,a,data);
            ok(f.deposits.outstanding()==0&&market.book.pending.isEmpty(),"confirmed player files");
            ok(a.store().available(a.owner(),a.bay(),kind)==4,"released after durable confirmation");
            // Reopen a frontier snapshot from before the pruning write.
            var restored=new Frontier(watch,w,Ledger.read(NbtIo.readCompressed(
                BookIO.directory(w).resolve(Ledger.KEY+".dat").toFile()).getCompound("data")));
            ok(Granary.at(restored,HERE).bay().raw(kind)==4,"pruned journal, older staged frontier");
            Provision.route(f);
            ok(a.count(kind)==2&&dest.count(kind)==2,"real auto-routing");
        }else{
            var guest=hero(w,3,THERE);
            ok(f.deposits.recover(guest),"third login");
            var menu=new Granary.Menu(3,guest.getInventory(),dest);
            menu.clicked(44,0,ClickType.PICKUP,guest);
            int at=slot(menu,Items.BAKED_POTATO);ok(at>=0,"other depot has stock");
            menu.clicked(at,0,ClickType.QUICK_MOVE,guest);menu.removed(guest);
            int take=guest.getInventory().countItem(Items.BAKED_POTATO);
            ok(take==2&&a.count(kind)+dest.count(kind)+take==4,"4 total, including second user");
            drift(f,a);
            for(var it:List.of(Items.BEETROOT_SOUP,Items.EGG,Items.HONEY_BOTTLE,Items.IRON_INGOT))limits(f,a,it);
        }
        System.out.println("CHECK "+phase+" 4 units exactly, both transaction directions, replay and other depot");
    }
    static void limits(Frontier f,Granary.Address a,Item it){
        var w=f.world;int k=Granary.kind(new ItemStack(it)),max=new ItemStack(it).getMaxStackSize();
        var p=hero(w,k+100,HERE);
        ok(f.deposits.recover(p),"entry");
        var menu=new Granary.Menu(7,p.getInventory(),a);p.containerMenu=menu;
        p.getInventory().setItem(0,new ItemStack(it,max));
        for(int i=0;i<4;i++){
            p.getInventory().setItem(9+i,new ItemStack(it,max));
            menu.clicked(54+i,0,ClickType.QUICK_MOVE,p);
        }
        int expected=Math.min(4*max,capacity(k));
        ok(a.count(k)==expected&&a.room(k)==capacity(k)-expected,"all bin space reachable "+it);
        if(max<64){
            int tab=MarketGoods.BY_SLOT.get(k).group().ordinal();
            var display=menu.getSlot(9*tab+8).getItem().getTagElement("display");
            ok(display!=null&&display.getList("Lore",Tag.TAG_STRING).toString().contains("× "+expected),
                "tab exposes actual count beyond the three visible stacks");
        }
        menu.clicked(slot(menu,it),0,ClickType.PICKUP,p);
        var image=p.saveWithoutId(new CompoundTag());
        var back=new FakePlayer(w,p.getGameProfile());back.load(image);
        if(max<64){
            for(int i=1;i<36;i++)back.getInventory().setItem(i,new ItemStack(Items.DIAMOND,64));
            ok(!f.deposits.recover(back)&&back.getInventory().getItem(0).getCount()==max,"full inventory keeps cursor receipt");
            back.getInventory().setItem(1,ItemStack.EMPTY);
        }
        ok(f.deposits.recover(back)&&f.deposits.recover(back),"cursor recovery");
        for(var stack:back.getInventory().items)ok(stack.getCount()<=stack.getMaxStackSize(),"legal stack");
        ok(back.getInventory().countItem(it)+a.count(k)==5*max,"exact physical count "+it);
        System.out.println("CHECK "+it+" full stacks="+max+" deposited="+expected+" cursor restored once");
    }
}
