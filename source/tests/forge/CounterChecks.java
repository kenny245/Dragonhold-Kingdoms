package realm.kingdoms;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static realm.kingdoms.Commerce.*;
import static realm.kingdoms.TradeStatus.*;
import static realm.kingdoms.ForgeCheck.say;

/** Real inventory, server quote logic, merchant, room, horse, packet
 * round-trips, local duplicate and court checks. No authored city needed. */
final class CounterChecks {
    final Scenario s;
    final Scenario.Traveller p;
    final CounterMarket shop;
    final BlockPos desk=new BlockPos(1,Scenario.Y,1),bed=desk.offset(8,0,3),pen=desk.offset(5,0,-5);
    Villager vendor;
    int size;
    CounterChecks(Scenario a)throws Exception{
        this.s=a;s.reset();p=s.hero;
        // A reopened service counter must quote the same keeper's stock.
        // Replacement villagers in the other tests still get their own IDs.
        var keeper=new UUID(140,14001);
        vendor=s.w.getEntity(keeper) instanceof Villager saved?saved:s.add(EntityType.VILLAGER,2,0,keeper);
        s.w.setBlock(desk,Blocks.SMITHING_TABLE.defaultBlockState(),3);
        var sites=new ArrayList<Site>();
        for(int h=1;h<=Crown.MARKET;h++){
            var site=new Site(h,0,h*1200,Scenario.Y,h*750,0);
            sites.add(site);s.c.map.sites.put(site.key(),new Justice.Place(site.key(),h,0,0,site.label()));
            s.c.map.radii.put(site.key(),24);
        }
        s.watch.chart.sites=List.copyOf(sites);
        shop=market(s.w);
    }
    private void ok(boolean b,String label){s.ok(b,label);}
    private Counter counter(int h,int services){return new Counter(h*3,0,h,h,services,vendor,bed,pen,1);}
    private void clear(){p.getInventory().clearContent();p.getInventory().selected=0;}
    private void put(int slot,ItemStack item){p.getInventory().items.set(slot,item);}
    private int count(Item item){return new Tray(p).amount(new ItemStack(item));}
    private long balance(){return new Tray(p).total();}
    private TradeView open(Counter c){
        var result=shop.open(p,desk,c);
        ok(result.status()==OK&&result.view()!=null,"open "+c.site()+" "+result.status());
        var view=result.view();
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try{
            view.write(wire);size=Math.max(size,wire.readableBytes());
            ok(view.equals(TradeView.read(wire))&&!wire.isReadable(),"wire round trip");
        }finally{wire.release();}
        return view;
    }
    private int index(TradeView view,String id){
        for(int i=0;i<view.rows().size();i++)if(view.rows().get(i).id().equals(id))return i;
        throw new IllegalArgumentException("Missing requested line "+id+" at "+view.label());
    }
    private TradeView.Request request(TradeView view,String id,int n){
        var q=new TradeView.Request(view.session(),view.token(),index(view,id),n);
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try{
            q.write(wire);
            ok(wire.readableBytes()==19&&q.equals(TradeView.Request.read(wire)),"choice packet");
        }finally{wire.release();}
        return q;
    }
    private TradeView act(TradeView view,Counter c,String id,int n,TradeStatus status){
        long last=shop.book.sequence;
        var result=shop.act(p,request(view,id,n),c);
        ok(result.status()==status,id+" returned "+result.status()+", expected "+status);
        if(status.ordinal()>DELIVERED.ordinal())ok(shop.book.sequence==last,"no rejected receipt "+id);
        return result.view();
    }
    private void malformed(){
        var all=open(counter(3,Goods.FACILITIES));
        ok(all.routes().size()==7,"all public routes");
        for(int i:new int[]{-100,-3,TradeView.MAX_ROWS,254})try{
            new TradeView.Request(all.session(),all.token(),i,1);throw new AssertionError("bad selection");
        }catch(IllegalArgumentException expected){}
        for(int n:new int[]{0,-1,65,256})try{
            new TradeView.Request(all.session(),all.token(),0,n);throw new AssertionError("bad amount");
        }catch(IllegalArgumentException expected){}
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try{
            all.write(wire);wire.writeByte(1);
            try{TradeView.read(wire);throw new AssertionError("extra bytes");}catch(IllegalArgumentException expected){}
            wire.clear();wire.writeZero(TradeView.MAX_BYTES+1);
            try{TradeView.read(wire);throw new AssertionError("oversize");}catch(IllegalArgumentException expected){}
        }finally{wire.release();}
        for(int h=1;h<=7;h++){
            var view=open(counter(h,Goods.FACILITIES));
            ok(view.rows().stream().noneMatch(r->r.reason()==UNAVAILABLE),"all products registered "+h);
            for(int style=0;style<=1;style++){
                var product=Goods.get(h,style==0?"sample":"masterwork");
                ok(Objects.requireNonNull(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(Mint.decoration(h,style)))
                    .toString().equals(product.item()),"same regional product in loot and shop");
            }
        }
        say("UI-01 market packet max "+size+" bytes with all services, 7 routes; malformed rejected");
    }
    private void route(){
        var first=counter(3,FARM);var second=counter(7,GUILD);var workshop=counter(7,WORKSHOP);
        clear();put(0,new ItemStack(Items.COBBLESTONE,16));
        var start=open(first);ok(start.wallet()==0,"zero coins");
        act(start,first,"sell_cobblestone",1,SOLD);
        ok(balance()==6&&count(Items.COBBLESTONE)==0,"earn from zero");
        clear();put(0,new ItemStack(Mint.GOLD.get()));
        for(int i=1;i<36;i++)put(i,new ItemStack(Items.STONE,64));
        var declined=act(open(first),first,"buy_wheat",10,SPACE);
        ok(declined.missing()==5&&balance()==10000&&count(Items.WHEAT)==0,"five extra stacks after freeing gold slot");
        clear();put(0,new ItemStack(Mint.SILVER.get()));
        var view=open(first);
        var destination=view.routes().stream().filter(r->r.house()==7).findFirst().orElseThrow();
        ok(destination.id().equals("order_wheat")&&destination.price()==13&&destination.left()==10,"public order");
        var stale=request(view,"buy_wheat",10);
        act(view,first,"buy_wheat",10,BOUGHT);
        ok(balance()==20&&count(Items.WHEAT)==160,"physical grain");
        ok(shop.act(p,stale,first).status()==EXPIRED,"double click rejected");
        var other=new TradeBook(s.w);
        ok(!other.failed&&other.stock.quote(9,0,vendor.getUUID(),3,Goods.get(3,"buy_wheat"),other.clock,false,0).bin().left()==0,"persisted sold-out line");
        var hall=open(second);
        hall=act(hall,second,"order_wheat",6,SOLD);
        ok(balance()==98&&count(Items.WHEAT)==64,"first partial");
        var replay=request(hall,"order_wheat",4);
        act(hall,second,"order_wheat",4,SOLD);
        ok(balance()==150&&count(Items.WHEAT)==0,"second partial");
        int records=shop.book.recent.size();
        ok(shop.act(p,replay,second).status()==EXPIRED,"used order quote invalid");
        vendor.discard();vendor=s.add(EntityType.VILLAGER,3,0);
        second=counter(7,FARM);
        var changed=open(second);var row=changed.rows().get(index(changed,"order_wheat"));
        ok(row.left()==0&&row.reason()==STOCK&&shop.book.recent.size()==records,"shared between two merchants and markets");
        workshop=counter(7,WORKSHOP);
        act(open(workshop),workshop,"sample",1,BOUGHT);
        ok(balance()==105&&count(Mint.decoration(7,0))==1,"one chandelier");
        ok(shop.book.recent.size()==records+1,"only one lamp receipt");
        say("ECO-02 Forge zero balance -> 6. Closed route 100 -> 20 (+160) -> 98 (+64) -> 150 -> 105 and one chandelier PASS");
    }
    void pair(){
        clear();put(0,new ItemStack(Mint.SILVER.get(),4));
        var a=vendor;
        var first=counter(3,Goods.FARMER);
        var sellerA=a.getUUID();
        var q=open(first);
        ok(q.rows().get(index(q,"buy_bread")).left()==12,"first farmer opening");
        act(q,first,"buy_bread",12,BOUGHT);
        ok(count(Items.BREAD)==36,"first farmer delivered all");
        put(4,new ItemStack(Items.CARROT,64));put(5,new ItemStack(Items.CARROT,16));
        act(open(first),first,"sell_carrot",10,SOLD);
        var spent=open(first);
        ok(spent.rows().get(index(spent,"buy_bread")).left()==0&&spent.rows().get(index(spent,"sell_carrot")).left()==0,
            "only first stock and purchase limit exhausted");
        vendor=s.add(EntityType.VILLAGER,3,0);
        var second=counter(3,Goods.FARMER);
        var q2=open(second);
        var sellerB=vendor.getUUID();
        var tillA=shop.book.stock.traders.get(sellerA);
        var tillB=shop.book.stock.traders.get(sellerB);
        long cashA=tillA.cash;
        ok(tillA!=tillB&&tillB.cash==Stockroom.STAKE,"two independent purses");
        ok(q2.rows().get(index(q2,"buy_bread")).left()==12&&q2.rows().get(index(q2,"sell_carrot")).left()==10,"second farmer unaffected");
        act(q2,second,"buy_bread",1,BOUGHT);
        ok(tillA.cash==cashA&&tillA.count("bread")==0&&tillB.cash>Stockroom.STAKE&&tillB.count("bread")==33,"no cross-sale");
        var disk=new TradeBook(s.w);
        ok(!disk.failed&&disk.stock.count(9,sellerA,"bread")==0&&disk.stock.count(9,sellerB,"bread")==33,"real stock reloaded");
        ok(disk.stock.traders.get(sellerA).cash==cashA&&disk.stock.traders.get(sellerB).cash==tillB.cash,"real tills reloaded");
        vendor=a;
        var moved=new Counter(9,52,3,3,Goods.FARMER,a,bed,pen,1);
        shop.book.clock+=40;
        var stale=open(moved);
        ok(stale.rows().get(index(stale,"buy_bread")).left()==0,"two periods and new counter cannot refill");
        ok(shop.book.stock.supply(sellerA,"bread",3)==3,"direct handoff");
        var delivery=open(moved);
        ok(delivery.rows().get(index(delivery,"buy_bread")).left()==1,"one physical lot");
        act(delivery,moved,"buy_bread",1,BOUGHT);
        ok(tillA.count("bread")==0&&tillB.count("bread")==33,"only first debited on renewal");
        say("P5 pair two real merchants separate cash, stock and quotas, reload, desk move, two periods, one true delivery PASS "+s.checks);
    }
    private void stale(){
        clear();put(0,new ItemStack(Mint.SILVER.get(),2));
        var old=counter(3,FARM);
        var a=open(old);var q=request(a,"buy_bread",1);open(old);
        ok(shop.act(p,q,old).status()==MENU,"previous menu rejected");
        var newOwner=new Counter(old.site(),0,3,2,FARM,vendor,bed,pen,2);
        act(open(old),newOwner,"buy_bread",1,CHANGED);
        var other=s.add(EntityType.VILLAGER,4,0);
        var alternate=new Counter(old.site(),0,3,3,FARM,other,bed,pen,2);
        act(open(old),alternate,"buy_bread",1,CHANGED);
        vendor.moveTo(19.5,Scenario.Y,1.5,0,0);
        var invalid=open(old);vendor.moveTo(30.5,Scenario.Y,1.5,0,0);
        act(invalid,old,"buy_bread",1,CLOSED);vendor.moveTo(2.5,Scenario.Y,1.5,0,0);
        invalid=open(old);s.pos(10,0);act(invalid,old,"buy_bread",1,DISTANCE);s.pos(0,0);
        invalid=open(old);var scene=new Response.Scene();scene.local=scene.bell=true;scene.gate=old.site();scene.ends=s.c.time()+80;
        s.c.response.alarms.add(scene);act(invalid,old,"buy_bread",1,ALARM);s.c.response.alarms.clear();
        invalid=open(old);put(1,new ItemStack(Items.STICK));act(invalid,old,"buy_bread",1,INVENTORY);
        invalid=open(old);s.law.help(p.getUUID(),3,UUID.randomUUID(),Justice.Help.CARE,s.c.time(),s.c);
        s.law.peek(p.getUUID(),3).esteem=50;act(invalid,old,"buy_bread",1,CHANGED);
        invalid=open(old);s.tableTime(s.c.time()+1200);act(invalid,old,"buy_bread",1,EXPIRED);
        invalid=open(old);p.setHealth(0);act(invalid,old,"buy_bread",1,WORLD);p.setHealth(20);
        invalid=open(old);vendor.discard();act(invalid,old,"buy_bread",1,CLOSED);
        vendor=s.add(EntityType.VILLAGER,2,0);
        ok(balance()==200&&count(Items.BREAD)==0,"all denied operations left assets alone");
        say("ECO-03 stale menus, merchant swap/death/distance, buyer death, occupation, danger, reputation, expiry and bag change PASS");
    }
    private net.minecraft.server.level.ServerPlayer anotherGuest(){
        var second=new net.minecraftforge.common.util.FakePlayer(s.w,new com.mojang.authlib.GameProfile(new UUID(45,782),"LotBuyer")){
            @Override public Vec3 position(){return new Vec3(getX(),getY(),getZ());}
            @Override public BlockPos blockPosition(){return BlockPos.containing(getX(),getY(),getZ());}
        };
        second.moveTo(2.5,Scenario.Y,1.5,0,0);s.w.addNewPlayer(second);
        return second;
    }
    private void race(){
        clear();
        put(0,new ItemStack(Items.TERRACOTTA,64));put(1,new ItemStack(Items.TERRACOTTA,16));
        var hall=counter(1,GUILD);
        var first=act(open(hall),hall,"order_terracotta",9,SOLD);
        var second=anotherGuest();
        second.getInventory().items.set(0,new ItemStack(Items.TERRACOTTA,8));
        var competing=shop.open(second,desk,hall).view();
        ok(competing!=null&&competing.rows().get(index(competing,"order_terracotta")).left()==1,"last lot visible twice");
        var other=request(competing,"order_terracotta",1);
        var finalLot=request(first,"order_terracotta",1);
        ok(shop.act(second,finalLot,hall).status()==MENU,"player binding");
        int receipts=shop.book.recent.size();
        ok(shop.act(p,finalLot,hall).status()==SOLD,"first to commit gets final lot");
        ok(shop.act(second,other,hall).status()==STOCK&&shop.book.recent.size()==receipts+1,"no second payout");
        ok(new Tray(second).total()==0&&new Tray(second).amount(new ItemStack(Items.TERRACOTTA))==8,"second cargo intact");
        shop.close(second.getUUID());s.w.removePlayerImmediately(second,Entity.RemovalReason.DISCARDED);
        var view=open(hall);var old=request(view,"sell_cobblestone",1);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
            new net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(
                p,net.minecraft.world.level.Level.OVERWORLD,net.minecraft.world.level.Level.NETHER));
        ok(shop.act(p,old,hall).status()==MENU,"dimension transition closes quotes");
        say("ECO-03 distinct player sessions race for the last public lot; dimension change event invalidates old menu PASS");
    }
    private void residentBoundary(){
        var local=s.add(EntityType.VILLAGER,2,0);
        var recipe=s.deal(local);var before=recipe.createTag();
        local.setVillagerXp(18);
        var data=local.getPersistentData();
        data.putInt("DragonholdSite",3);
        data.putInt("DragonholdHome",3*ResidentIndex.STRIDE+11);
        ok(!s.interact(local).isCanceled(),"unconfirmed address has no authority");
        s.watch.book.adopt(local);
        var face=Counters.personal(s.c,local);
        ok(face!=null&&face.merchant()==local&&face.services()==Goods.FARMER,"registered professional, no workstation");
        ok(shop.openResident(p,local.blockPosition(),face).status()==OK,"opens at home");
        ok(recipe.createTag().equals(before)&&local.getVillagerXp()==18,"retain stored offers and XP");
        local.moveTo(31.5,Scenario.Y,.5,0,0);s.pos(30,0);
        ok(s.c.map.localResident(local)<0&&s.c.map.residence(local)==3,"outside the registered settlement");
        var prior=shop.session(p).view();
        var result=shop.act(p,new TradeView.Request(prior.session(),prior.token(),TradeView.REFRESH,0),
            Counters.personal(s.c,local));
        ok(result.status()==OK&&result.view().services()==Goods.FARMER,"same professional after crossing boundary");
        shop.close(p.getUUID());
        local.moveTo(2.5,Scenario.Y,.5,0,0);s.pos(0,0);
        s.c.market.clean();
        ok(p.containerMenu==p.inventoryMenu&&local.getTradingPlayer()==null,"no emerald menu on return");
        local.discard();
        say("Resident boundary PASS enrollment, stored trades, exit and return");
    }
    private void oldMenus(){
        clear();long id=shop.book.sequence;
        var counter=counter(1,FARM);
        var vendorOffer=s.deal(vendor);vendor.setVillagerXp(22);
        var before=vendorOffer.createTag();
        open(counter);shop.close(p.getUUID());
        ok(vendorOffer.createTag().equals(before)&&vendor.getVillagerXp()==22,"opening a shop keeps villager trades and XP");
        residentBoundary();
        var trader=s.add(EntityType.WANDERING_TRADER,3,2);
        var offer=new net.minecraft.world.item.trading.MerchantOffer(new ItemStack(Items.EMERALD,3),new ItemStack(Items.BREAD,2),8,1,.05f);
        trader.getOffers().clear();trader.getOffers().add(offer);
        ok(!s.interact(trader).isCanceled(),"wandering trader available");
        trader.setTradingPlayer(p);trader.openTradingScreen(p,trader.getDisplayName(),1);
        ok(p.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu,"wandering merchant uses vanilla menu");
        var menu=(net.minecraft.world.inventory.MerchantMenu)p.containerMenu;
        menu.getSlot(0).set(new ItemStack(Items.EMERALD,offer.getCostA().getCount()));
        menu.clicked(2,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);
        ok(offer.getUses()==1&&count(Items.BREAD)==2&&shop.book.sequence==id,"wandering offer used once without market entry");
        p.closeContainer();trader.discard();
        say("ECO-05 existing villager trades and XP, real wandering merchant click, market isolation PASS");
        if(Boolean.getBoolean("check.ice"))thirdParty(id);
    }
    private void thirdParty(long last){
        var type=net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(
            net.minecraft.resources.ResourceLocation.tryParse("iceandfire:myrmex_worker"));
        var entity=Objects.requireNonNull(type).create(s.w);
        ok(entity instanceof LivingEntity&&entity instanceof net.minecraft.world.item.trading.Merchant,"optional merchant");
        var vendor=(LivingEntity)entity;
        var merchant=(net.minecraft.world.item.trading.Merchant)entity;
        vendor.moveTo(3.5,Scenario.Y,3.5,0,0);ok(s.w.addFreshEntity(vendor),"merchant spawned");
        var offers=merchant.getOffers();ok(!offers.isEmpty(),"native third-party offers");
        clear();var offer=offers.get(0);
        var costA=offer.getCostA().copy();var costB=offer.getCostB().copy();var output=offer.getResult().copy();
        int used=offer.getUses();
        ok(!s.interact(vendor).isCanceled(),"merchant remains separate");
        merchant.setTradingPlayer(p);merchant.openTradingScreen(p,vendor.getDisplayName(),1);
        ok(p.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu,"native merchant screen");
        var menu=(net.minecraft.world.inventory.MerchantMenu)p.containerMenu;
        menu.getSlot(0).set(costA.copy());if(!costB.isEmpty())menu.getSlot(1).set(costB.copy());
        menu.clicked(2,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,p);
        ok(offer.getUses()==used+1&&new Tray(p).amount(output)==output.getCount()&&shop.book.sequence==last&&
            ItemStack.matches(costA,offer.getCostA())&&ItemStack.matches(costB,offer.getCostB()),"native price, uses and goods");
        p.closeContainer();vendor.discard();
        say("ECO-05 Myrmex worker original recipe purchased via regular MerchantMenu, use +1; no kingdom charge");
    }
    private void services(){
        clear();put(0,new ItemStack(Mint.GOLD.get()));
        var smith=counter(7,SMITH);
        var tool=new ItemStack(Items.IRON_PICKAXE).setHoverName(Component.literal("Test"));
        tool.setDamageValue(21);tool.enchant(Enchantments.UNBREAKING,2);
        put(1,tool);p.getInventory().selected=1;
        var view=open(smith);var r=view.rows().get(index(view,"repair"));
        ok(r.damage()==21&&r.maximum()==250&&r.unit()==6,"repair preview");
        act(view,smith,"repair",1,REPAIRED);tool.setDamageValue(0);
        ok(ItemStack.matches(tool,p.getMainHandItem())&&balance()==9994,"repair delivery");
        var guild=counter(2,BOOKS);
        view=open(guild);ok(view.rows().get(index(view,"binding")).reason()==LEVEL,"restricted book");
        act(view,guild,"chart",1,BOUGHT);
        ok(count(Mint.CHART.get())==1&&shop.chart(p).view().routes().size()==7,"real chart and current world routes");
        var gems=counter(5,JEWEL);put(23,new ItemStack(Items.EMERALD,64));put(24,new ItemStack(Items.EMERALD,8));
        var coins=balance();act(open(gems),gems,"sell_emerald",8,SOLD);
        ok(count(Items.EMERALD)==8&&balance()==coins+8,"limited gems");
        var branch=new Counter(15,44,5,5,JEWEL,vendor,null,null,1);
        act(open(branch),branch,"sell_emerald",1,STOCK);
        var stable=counter(6,STABLE);var obstruction=s.add(EntityType.COW,pen.getX(),pen.getZ());
        act(open(stable),stable,"horse",1,HORSE_SPACE);obstruction.discard();
        var ask=open(stable);var repeat=request(ask,"horse",1);
        act(ask,stable,"horse",1,DELIVERED);
        ok(shop.act(p,repeat,stable).status()==EXPIRED,"horse duplication rejected");
        var horses=s.w.getEntitiesOfClass(Horse.class,new AABB(pen).inflate(3));
        ok(horses.size()==1&&horses.get(0).isTamed()&&p.getUUID().equals(horses.get(0).getOwnerUUID()),"single owned horse");
        var horse=horses.get(0);
        ok(shop.book.mounts.containsKey(horse.getUUID()),"payment still needs independent delivery proof");
        shop.book.witnessed(horse.getUUID(),vendor.getUUID());
        shop.book.witnessed(vendor.getUUID(),p.getUUID());
        ok(shop.book.mounts.containsKey(horse.getUUID()),"wrong owner or different horse cannot settle delivery");
        var charged=balance();var issued=shop.book.sequence;
        horse.kill();
        ok(!horse.isAlive()&&!shop.book.mounts.containsKey(horse.getUUID())&&balance()==charged&&issued==shop.book.sequence,
            "observed death cannot lead to compensation or duplicate");
        clear();put(0,new ItemStack(Mint.SILVER.get()));var exchange=counter(9,EXCHANGE);
        var page=act(open(exchange),exchange,"split_silver",1,EXCHANGED);
        ok(count(Mint.COPPER.get())==100,"registered change");
        act(page,exchange,"mint_silver",1,EXCHANGED);ok(count(Mint.SILVER.get())==1&&balance()==100,"constant exchange");
        say("ECO-03 actual repair, map, jewellery, horse and denomination services PASS");
    }
    private Reputation.Row quote(int h){
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try{Reputation.make(s.c,p).write(wire);return Reputation.read(wire).rows().get(h);}
        finally{wire.release();}
    }
    private void relief(){
        clear();put(0,new ItemStack(Mint.GOLD.get()));put(1,new ItemStack(Items.EMERALD,16));
        s.law.help(p.getUUID(),5,UUID.randomUUID(),Justice.Help.CARE,s.c.time(),s.c);
        var record=s.law.peek(p.getUUID(),5);record.debt=2;
        var writ=new Justice.Mark();writ.writ=2;record.seals.put(15,writ);
        ok(shop.open(p,desk,counter(5,JEWEL)).status()==REFUSAL,"trade ban");
        // Synthetic counters alone are not a peaceful delivery office.
        var village=new Justice.Place(4,1,0,0,"Pines");
        s.c.map.sites.put(4,village);s.c.map.established.add(4);
        s.pos(990,1001);
        s.c.pay(p,5,2,record.quoteStamp(),true);
        ok(balance()==10000&&record.debt==2&&!s.c.nearTownForRelief(p,5),"wilderness cannot accept a payment");
        s.pos(0,0);
        var witness=new Justice.Testimony(p.getUUID(),s.c.map.sites.get(15),0,0,"witness",s.c.time());
        s.law.runners.add(witness);
        var blocked=quote(5);ok(!blocked.pay()&&!blocked.coins()&&
            blocked.recovery().kind()==Reputation.Advice.TESTIMONY,"testimony blocks both");
        s.c.pay(p,5,blocked.debt(),blocked.stamp(),true);ok(balance()==10000,"pending witness no charge");
        s.law.runners.remove(witness);
        var q=quote(5);
        ok(q.pay()&&q.coins()&&q.debt()==2,"both forms offered during refusal");
        s.c.pay(p,5,q.debt(),q.stamp(),true);
        s.c.pay(p,5,q.debt(),q.stamp(),false);
        ok(record.debt==1&&balance()==8800&&count(Items.EMERALD)==16,"one copper relief, old emerald quote expired");
        var cooldown=quote(5);ok(!cooldown.coins()&&!cooldown.pay()&&
            cooldown.recovery().equals(new Reputation.Recovery(Reputation.Advice.COOLDOWN,Justice.AFTER_PAYMENT/20)),"same cooldown");
        s.tableTime(s.c.time()+Justice.AFTER_PAYMENT);
        s.c.pay(p,5,q.debt(),q.stamp(),false);ok(count(Items.EMERALD)==16,"old quote after cooldown");
        var second=quote(5);s.c.pay(p,5,second.debt(),second.stamp(),false);
        s.c.pay(p,5,second.debt(),second.stamp(),true);
        ok(record.debt==0&&count(Items.EMERALD)==8&&balance()==8800,"second instalment only once");
        say("ECO-06 refused trade, pending testimony, 1200 copper + 8 emeralds, replay and shared cooldown PASS");
    }
    private void lodging(){
        var inn=counter(4,INN);
        var state=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH);
        s.w.setBlock(bed.south(),state.setValue(BedBlock.PART,BedPart.FOOT),2);
        s.w.setBlock(bed,state.setValue(BedBlock.PART,BedPart.HEAD),2);
        s.w.setDayTime(6000);s.w.updateSkyBrightness();
        var funds=balance();
        act(open(inn),inn,"guest_room",1,DAY);
        s.w.setDayTime(16000);s.w.updateSkyBrightness();
        s.w.setBlock(bed,s.w.getBlockState(bed).setValue(BedBlock.OCCUPIED,true),2);
        act(open(inn),inn,"guest_room",1,OCCUPIED);
        s.w.setBlock(bed,s.w.getBlockState(bed).setValue(BedBlock.OCCUPIED,false),2);
        var monster=s.add(EntityType.ZOMBIE,bed.getX()+1,bed.getZ());
        act(open(inn),inn,"guest_room",1,DANGER);monster.discard();
        ok(funds==balance(),"no charge in daylight, danger or occupied");
        var spawn=p.getRespawnPosition();var dimension=p.getRespawnDimension();
        act(open(inn),inn,"guest_room",1,RESTED);
        ok(p.isSleeping()&&p.getSleepingPos().orElseThrow().equals(bed)&&
            Objects.equals(spawn,p.getRespawnPosition())&&dimension==p.getRespawnDimension()&&balance()==funds-8,"real guest stay, unchanged spawn");
        say("ECO-03 actual guest bed; day, occupancy and danger refuse without charge. "+s.checks+" checks");
    }
    // Stop after the external action and the debit in memory. The test
    // writes only the player to disk, never the matching creature or bed.
    void paidHorseCut(String phase)throws Exception{
        var stable=counter(6,STABLE);
        var dir=java.nio.file.Path.of(System.getProperty("check.sandbox"));
        var input=dir.resolve("customer.nbt").toFile();
        var animal=dir.resolve("separate-horse.nbt").toFile();
        if(phase.equals("crownTradeHorseFile")){
            clear();put(0,new ItemStack(Mint.GOLD.get()));
            act(open(stable),stable,"horse",1,DELIVERED);
            var horses=s.w.getEntitiesOfClass(Horse.class,new AABB(pen).inflate(3));
            ok(horses.size()==1&&balance()==9720&&shop.book.recent.size()==1,"real horse, receipt and payment");
            net.minecraft.nbt.NbtIo.writeCompressed(p.saveWithoutId(new net.minecraft.nbt.CompoundTag()),input);
            // Kept outside the world to model the original mount appearing later.
            net.minecraft.nbt.NbtIo.writeCompressed(horses.get(0).saveWithoutId(new net.minecraft.nbt.CompoundTag()),animal);
            say("EXPECTED CUT "+phase);System.out.flush();Runtime.getRuntime().halt(86);
        }
        p.load(net.minecraft.nbt.NbtIo.readCompressed(input));
        ok(shop.book.recover(p,s.c)==OK&&balance()==9720&&shop.book.recent.size()==1,"paid once");
        var held=open(stable);
        var row=held.rows().get(index(held,"horse"));
        say("ECO-04 "+phase+" paid balance="+balance()+" receipts="+shop.book.recent.size()+
            " pending="+shop.book.pending.size()+" horse="+row.reason());
        ok(row.reason()==FROZEN&&row.left()==1,"original keeper has one remaining lot, horse still needs evidence");
        ok(open(counter(3,FARM)).wallet()==9720,"other shop unaffected");
        var guest=anotherGuest();
        guest.getInventory().items.set(0,new ItemStack(Mint.GOLD.get()));
        var shared=shop.open(guest,desk,stable).view();
        ok(shared.rows().get(index(shared,"horse")).reason()==OK,"other buyer can use remaining stock");
        s.w.removePlayerImmediately(guest,Entity.RemovalReason.DISCARDED);
        if(phase.endsWith("Again")){
            var horse=EntityType.HORSE.create(s.w);
            horse.load(net.minecraft.nbt.NbtIo.readCompressed(animal));
            ok(s.w.addFreshEntity(horse),"returning unloaded original mount");
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.EntityJoinLevelEvent(horse,s.w,true));
            var screen=open(stable);
            var restored=screen.rows().get(index(screen,"horse"));
            ok(restored.reason()==HORSE_SPACE&&restored.left()==1&&shop.book.recent.size()==1&&balance()==9720&&
               p.getUUID().equals(horse.getOwnerUUID())&&!shop.book.mounts.containsKey(horse.getUUID()),
               "resolved original, occupied pen, no refund or new sale");
            say("ECO-04 same keeper, original horse present, one lot left, 9720 copper, one receipt");
        }
        say("ECO-04 "+phase+" PASS");
    }
    void serviceCut(String phase)throws Exception{
        if(phase.startsWith("crownTradeHorseFile")){paidHorseCut(phase);return;}
        boolean horse=phase.startsWith("crownTradeHorse");
        var counter=horse?counter(6,STABLE):counter(4,INN);
        String product=horse?"horse":"guest_room";
        if(!phase.endsWith("Back")&&!phase.endsWith("Again")){
            clear();put(0,new ItemStack(Mint.GOLD.get()));
            if(!horse){
                var state=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH);
                s.w.setBlock(bed.south(),state.setValue(BedBlock.PART,BedPart.FOOT),2);
                s.w.setBlock(bed,state.setValue(BedBlock.PART,BedPart.HEAD),2);
                s.w.setDayTime(16000);s.w.updateSkyBrightness();
            }
            act(open(counter),counter,product,1,horse?DELIVERED:RESTED);
            throw new AssertionError("external delivery cut was not reached");
        }
        var input=java.nio.file.Path.of(System.getProperty("check.sandbox"),"customer.nbt");
        p.load(net.minecraft.nbt.NbtIo.readCompressed(input.toFile()));
        if(p.isSleeping())p.stopSleeping();
        long before=balance();
        var book=shop.book;
        ok(before<10000&&!book.failed&&book.sequence>=1,"interrupted debit");
        ok(book.recover(p,s.c)==FROZEN&&book.recover(p,s.c)==FROZEN&&book.frozen.contains(p.getUUID())&&
            !book.failed&&balance()==before&&book.recent.stream().noneMatch(r->r.product().equals(product)),
            "no second debit or invented service receipt");
        var hold=book.disputed.get(p.getUUID());
        ok(hold!=null&&hold.id()==1&&hold.receipt().product().equals(product)&&book.held(hold.shelf())&&
            book.prepared==null,"ambiguous service evidence retained outside the payment slot");
        var other=anotherGuest();
        var guest=input.resolveSibling("guest.nbt");
        if(phase.endsWith("Again"))other.load(net.minecraft.nbt.NbtIo.readCompressed(guest.toFile()));
        else other.getInventory().items.set(0,new ItemStack(Mint.SILVER.get()));
        int loaves=new Tray(other).amount(new ItemStack(Items.BREAD));
        var food=counter(3,FARM);
        var access=shop.open(other,desk,food);
        say("ECO-04 "+phase+" original frozen with "+balance()+" unrelated guest="+access.status());
        ok(access.status()==OK,"a second guest should be able to buy food");
        var reply=shop.act(other,request(access.view(),"buy_bread",1),food);
        ok(reply.status()==BOUGHT&&new Tray(other).amount(new ItemStack(Items.BREAD))==loaves+3,"separate sale");
        net.minecraft.nbt.NbtIo.writeCompressed(other.saveWithoutId(new net.minecraft.nbt.CompoundTag()),guest.toFile());
        var locked=shop.open(other,desk,counter);
        ok(locked.status()==OK&&locked.view().rows().get(index(locked.view(),product)).reason()==FROZEN,
            "hold only the unverified service");
        ok(book.recover(p,s.c)==FROZEN&&balance()==before,"a new receipt cannot unfreeze the first guest");
        say("ECO-04 "+phase+" PASS unrelated purchase and preserved original evidence");
    }
    static void run(Scenario a)throws Exception{
        var test=new CounterChecks(a);
        test.malformed();test.route();test.stale();test.race();test.oldMenus();test.services();test.relief();test.lodging();
    }
}
