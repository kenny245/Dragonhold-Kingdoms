package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import static realm.kingdoms.ForgeCheck.*;

final class TitleTradeChecks {
    static void run(ServerLevel w)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);
        var home=new Site(0,0,0,64,0,0);var place=new Site(1,1,850,64,540,1,2,true);
        watch.chart.sites=List.of(home,place);
        var data=new Ledger();var m=data.sim;m.continent=true;m.found(new Expanse.Founding(0,0,0,0,1,1));
        var f=watch.frontier=new Frontier(watch,w,data);var c=watch.court;c.map.sites.clear();c.map.registerSites();
        w.setDayTime(3400);StreetLifeChecks.load(w,place.at(0,1,0));
        BoroughChecks.build(watch,w,place);ok(watch.landmarks.inspect(place).valid(),"intact town");
        var plan=CityPlan.of(place);
        var p=JournalChecks.hero(w,919,place.at(0,1,4));
        var cm=Commerce.market(w);var book=cm.book;var all=new ArrayList<Human>();
        for(var mark:plan.shops){
            int ix=plan.trader(mark);ok(watch.book.house(w,place,plan.homes.get(ix),ix),"tenant");
            var h=(Human)w.getEntity(watch.book.tenant(place,ix));var feet=mark.feet(place);h.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
            var front=mark.block(place).offset(mark.block(place).subtract(feet));
            p.moveTo(front.getX()+.5,front.getY(),front.getZ()+.5,0,0);
            var start=cm.openResident(p,h.blockPosition(),Counters.personal(c,h));ok(start.view()!=null,"open "+start.status());
            cm.close(p.getUUID());all.add(h);
        }
        ok(all.size()==4,"four stands");
        m.turn++;MarketSupply.step(c,book);
        var id=all.get(0).getUUID();
        var stall=book.stock.traders.get(id);var pool=book.stock.grants.get(1);
        var line=Goods.lines(1).stream().filter(l->l.kind()==Goods.Kind.BUY&&
            Goods.offered(l,stall.services,4,1)&&pool.count(l.item())>=l.count()).findFirst().orElseThrow();
        pool.goods.merge(line.item(),stall.count(line.item()),Integer::sum);
        stall.goods.put(line.item(),0);
        if(stall.crate!=null)book.stock.guild.arrive(stall,false,true);
        var price=stall.cash;int units=pool.count(line.item());
        ok(book.stock.guild.ship(stall,line,1,4,true),"prepaid crate");
        var parcel=stall.crate;ok(stall.cash==price-parcel.paid(),"escrow");
        long total=copper(book);
        ok(m.diplomacy.declare(m,m.diplomacy.preview(m,1))==Diplomacy.Result.OK&&m.militaryTitle(4,1,0),"captured");
        long turn=book.stock.guild.lastRun;
        c.map.refresh();
        checkOwners(book,all,0);
        ok(stall.crate==null&&pool.count(line.item())==units&&copper(book)==total&&book.stock.guild.lastRun==turn,
            "the entire market moves before a click or a new watch");
        checkOwners(new TradeBook(w),all,0);
        for(int i=0;i<40;i++){
            m.turn++;MarketSupply.step(c,book);
            ok(!book.failed&&copper(book)==total,"money and escrow "+i);
            if(i==0)ok(stall.crate==null&&pool.count(line.item())==units,"prior cargo returned exactly");
        }
        checkOwners(book,all,0);
        var reloaded=new TradeBook(w);
        ok(!reloaded.failed&&copper(reloaded)==total,"durable settlement");checkOwners(reloaded,all,0);
        var first=all.get(0);var mark=plan.shops.get(0);
        var front=mark.block(place).offset(mark.block(place).subtract(mark.feet(place)));p.moveTo(front.getX()+.5,front.getY(),front.getZ()+.5,0,0);
        var sale=cm.openResident(p,first.blockPosition(),Counters.personal(c,first));ok(sale.view()!=null,"conqueror open "+sale.status());
        checkOwners(book,all,0);
        var menu=sale.view();
        var request=new TradeView.Request(menu.session(),menu.token(),0,1);
        var tray=new Tray(p);long next=book.next();
        ok(m.militaryTitle(4,0,1),"counterattack");c.map.refresh();
        checkOwners(book,all,1);
        long revision=book.stock.revision();
        var expired=cm.act(p,request,Counters.personal(c,first));
        ok(expired.status()==TradeStatus.EMBARGO&&expired.view()==null&&tray.matches(p)&&
            book.next()==next&&book.stock.revision()==revision,"pre-capture quote cannot settle");
        for(int i=0;i<20;i++){m.turn++;MarketSupply.step(c,book);}
        checkOwners(book,all,1);ok(copper(book)==total,"no regrant after recapture");
        watch.chart.sites=List.of(home,place);
        var origin=home.at(2,1,1);StreetLifeChecks.load(w,origin);p.moveTo(2.5,65,3.5,0,0);
        var seller=Human.create(w);seller.moveTo(2.5,65,1.5,0,0);
        seller.setVillagerData(seller.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
        ok(watch.book.people.register(seller.getUUID(),"district/audit/grower",0,w.getGameTime())!=null,"home");
        ok(w.addFreshEntity(seller)&&Life.managed(seller),"home keeper");
        var prior=Counters.personal(c,seller);var res=cm.openResident(p,seller.blockPosition(),prior);
        ok(prior.owner()==0&&res.view()!=null,"original address");
        cm.close(p.getUUID());ok(m.militaryTitle(0,0,1),"home lost");c.map.refresh();
        var counter=Counters.personal(c,seller);var result=cm.openResident(p,seller.blockPosition(),counter);
        ok(counter.owner()==1&&counter.origin()==0&&result.status()==TradeStatus.EMBARGO,"new jurisdiction, same catalogue");
        // The old treasury is not a personal stack. An approved local job may
        // use exactly its remaining material bill once, through the normal proof.
        var source=m.realms[1];var stock=source.warehouse;
        ok(m.militaryTitle(3,1,0)&&m.dead(1)&&stock.inherited,"permanent inheritance");
        c.map.refresh();
        var city=Provision.class.getDeclaredMethod("city",Frontier.class,Site.class);
        city.setAccessible(true);city.invoke(null,f,place);
        var depot=stock.bays.stream().filter(b->b.site==4).findFirst().orElseThrow();
        int timber=source.wood,bread=source.grain;
        ok(stock.at(source,depot,Warehouse.WOOD)==0&&stock.civil(source,Warehouse.WOOD)==timber,"no treasury loot");
        var task=plan.upgrades.get(1);var work=List.of(task);
        ok(!MarketWorks.improve(f,place,4,6,work)&&source.wood==timber&&source.grain==bread,"incomplete bill");
        stock.put(source,depot,26,10,"wool");stock.put(source,depot,19,1,"iron");
        ok(MarketWorks.improve(f,place,4,6,work)&&!MarketWorks.improve(f,place,4,6,work)&&
            source.wood==timber-1&&source.grain==bread-1&&depot.raw(26)==0&&depot.raw(19)==0,"civil funds paid once");
        missingHost(c,book,true);missingHost(c,book,false);
        System.out.println("CHECK inherited works use restricted grain and wood once and require real wool and iron");
        System.out.println("CHECK four shop licences before clock advance, prepaid return, actual desks, unopened tenants, recapture, stale quote and embargo");
    }
    private static void missingHost(Court court,TradeBook book,boolean dead)throws Exception{
        var sim=court.watch.frontier.sim;
        var field=new Expanse.Town(5,true);field.id=sim.towns.size()+1;
        field.stage=field.made=4;field.surveyed=true;field.x=1500+256*field.id;field.z=500;field.name="Test post";
        sim.towns.add(field);court.map.refresh();
        var net=book.network;var stock=book.stock;
        var a=net.admit(stock,dead?21:22,7,7,1600,400,MarketGoods.Industry.MINING,10);
        var b=net.admit(stock,Justice.FRONTIER+field.id,5,5,field.x,field.z,MarketGoods.Industry.FISHERY_RIVER,10);
        var item=MarketGoods.BY_ITEM.get("gold_ingot");var seller=stock.shops.get(a.site);var buyer=stock.shops.get(b.site);
        seller.goods.put(item.item(),20);int total=buyer.count(item.item())+20;
        long coins=copper(book);
        var route=new TradeNetwork.Route(a,b,item,2,5,0,1,a.distance(b));
        var trip=net.depart(stock,route,book.clock);ok(trip!=null,"dispatch to a frontier town");
        book.clock=trip.due;ok(net.advance(stock,trip,book.clock,true),"arrival");
        net.present(stock,trip,book.clock);
        var visit=net.visits.get(a.site);var original=a.merchant;
        ok(visit!=null&&!visit.returning&&original!=null,"arrived");
        // Fork before checkout. The main case pays for one lot and closes the
        // remainder. The other branch must not close an unresolved transaction.
        var actor=JournalChecks.hero(court.world,950+field.id,BlockPos.ZERO);
        actor.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER)));
        var tray=new Tray(actor);
        var line=Goods.get(b.origin,item.id(true));
        var shelf=stock.quote(b.site,0,original,b.origin,line,book.clock,false,0);
        int before=shelf.bin().left();
        ok(before==2&&tray.buy(new ItemStack(Items.GOLD_INGOT),
            item.lot(),7)==TradeStatus.OK,"part of consignment");
        var receipt=new TradeBook.Receipt(book.next(),book.clock,b.site,0,b.owner,b.origin,line.id(),1,item.lot(),7,0,before,before-1);
        var ticket=book.ticket(actor,tray,receipt,shelf,null,null,null);
        ok(book.saveOrders(),"visit checkpoint");
        var branch=java.nio.file.Files.createTempDirectory(book.file.getParent(),"interrupted-visit-").resolve("book.dat");
        java.nio.file.Files.copy(book.file,branch);
        var held=new TradeBook(branch);var pending=held.network.visits.get(a.site);
        ok(!held.failed&&pending!=null,"unpaid branch");
        ok(book.exchange(actor,court,tray,ticket,()->TradeStatus.OK)==TradeStatus.OK,"settle one real lot");
        long paid=buyer.cash;
        var desk=stock.traders.get(original);
        ok(desk.cash==7&&desk.count(item.item())==item.lot(),"cash and remainder waiting");
        if(dead){trip.health=0;pending.trip.health=0;}
        field.occupier=dead?4:-1;
        ok(court.map.refresh()&&visit.returning&&Objects.equals(a.merchant,dead?null:original),"visitor stranded after title change dead="+dead);
        net.close(stock,visit,book.clock);
        ok(copper(book)==coins+7&&buyer.cash==paid+7&&new Tray(actor).total()==93&&desk.cash==0&&desk.goods.isEmpty()&&
            seller.count(item.item())+buyer.count(item.item())+actor.getInventory().countItem(Items.GOLD_INGOT)==total,
            "one return of stock and money");
        held.prepared=ticket;held.sequence=receipt.id();held.checkpoint.put(actor.getUUID(),0L);
        MarketSupply.titles(court.map,held);
        ok(!pending.returning&&held.network.towns.get(a.site).merchant.equals(original),"retain prepared sale");
        held.prepared=null;held.frozen.add(actor.getUUID());held.disputed.put(actor.getUUID(),ticket);
        MarketSupply.titles(court.map,held);
        ok(!held.failed&&!pending.returning&&copper(held)==coins&&held.stock.traders.get(original).count(item.item())==trip.units,
            "retain disputed stock and money");
        court.world.removePlayerImmediately(actor,Entity.RemovalReason.DISCARDED);
        var copy=new TradeBook(court.world);
        ok(!copy.failed&&copy.network.visits.get(a.site).returning&&
            Objects.equals(copy.network.towns.get(a.site).merchant,dead?null:original),"pending return survives restart");
        book.clock=visit.home;net.returnHome(stock,visit);
        if(dead){
            // The preceding writer could have stored a dead UUID on the way home.
            var past=copy.network;var oldSource=past.towns.get(a.site);oldSource.merchant=original;
            var oldTrip=past.visits.get(a.site);copy.clock=oldTrip.home;
            past.returnHome(copy.stock,oldTrip);
            ok(oldSource.merchant==null,"old dead return retired");
            var next=past.depart(copy.stock,new TradeNetwork.Route(oldSource,past.towns.get(b.site),item,1,5,0,1,a.distance(b)),copy.clock);
            ok(next!=null&&oldSource.merchant!=null&&!original.equals(oldSource.merchant),"old dead return replaced");
            copy.clock=next.due;
            ok(past.advance(copy.stock,next,copy.clock,true),"next merchant arrived");
            past.present(copy.stock,next,copy.clock);
            ok(past.visits.containsKey(a.site)&&!copy.stock.traders.containsKey(original)&&
                oldSource.merchant.equals(copy.stock.destination(original)),"new factor holds the former post");
            var repeat=net.depart(stock,route,book.clock);
            ok(repeat!=null&&a.merchant!=null&&!original.equals(a.merchant),"replace the dead factor");
        }
        System.out.println("CHECK partial consignment, 7 copper paid once, prepared and disputed retained, dead="+dead);
        System.out.println("CHECK title closure, dead factor="+dead+" abandoned="+!dead+", stock and coins retained");
    }
    private static void checkOwners(TradeBook book,List<Human> keepers,int owner){
        var town=book.network.towns.get(4);
        ok(town.owner==owner,"district owner");
        for(var h:keepers){
            var shop=book.stock.traders.get(h.getUUID());
            ok(shop.owner==owner&&shop.origin==1&&shop.site==4,"licence survives turnover");
        }
        var counts=book.network.inventory(book.stock,town);
        int expected=book.stock.shops.get(4).count("bread");
        for(var h:keepers)expected+=book.stock.traders.get(h.getUUID()).count("bread");
        ok(counts.getOrDefault("bread",0)==expected,"all loaves included in price");
    }
    private static long copper(TradeBook book){
        long n=0;var stock=book.stock;
        for(var group:List.of(stock.shops,stock.grants,stock.traders))
            for(var s:group.values())n+=s.cash+(s.crate==null?0:s.crate.paid());
        for(long due:stock.duties)n+=due;
        for(var o:stock.guild.offices)n+=o.cash+o.moving;
        for(var wagon:book.network.wagons)n+=wagon.cost();
        for(var dock:book.network.docks.values())n+=dock.price();
        return n;
    }
}
