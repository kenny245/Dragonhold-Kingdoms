package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import static realm.kingdoms.ForgeCheck.ok;

final class RegionalCounterChecks {
    private static void prices(){
        int checked=0;
        for(int origin=0;origin<=7;origin++)for(int type=0;type<=2;type++){
            var town=new TradeNetwork.Town();town.origin=origin;town.site=origin*3+type;
            town.industry=MarketGoods.profile(origin,type);
            var board=new RegionalMarkets.Board(town,Map.of(),MarketGoods.CONFIG.products());
            for(int mask=1;mask<=Goods.ALL;mask<<=1){
                var seen=new HashSet<String>();
                for(var line:board.lines(Goods.lines(origin),mask)){
                    if(!Goods.offered(line,mask,town.site,origin))continue;
                    var p=MarketGoods.BY_ITEM.get(line.item());
                    if(p==null||line.kind()==Goods.Kind.ORDER)continue;
                    ok(MarketGoods.product(line)==p&&line.count()==p.lot()&&seen.add(line.id()),"duplicate or legacy bid "+line);
                    checked++;
                }
                for(var old:Goods.lines(origin)){
                    var p=MarketGoods.BY_ITEM.get(old.item());
                    if(p!=null&&(old.services()&mask)!=0&&old.kind()!=Goods.Kind.ORDER)
                        ok(seen.contains(p.id(!old.bid())),"lost legacy licence "+old.id());
                }
            }
        }
        System.out.println("CHECK all occupation and facility masks, "+checked+" regional rows, no alternate retail price");
    }
    static void verify(Watch watch,ServerPlayer hero)throws Exception{
        prices();
        var w=watch.world;var c=watch.court;
        var place=new Site(6,1,640,64,640,1,2,true);
        var city=CityPlan.of(place);
        StreetLifeChecks.load(w,place.at(0,1,0));
        BoroughChecks.build(watch,w,place);
        ok(watch.landmarks.inspect(place).valid(),"real district 6");
        w.setDayTime(2900);
        var market=Commerce.market(w);var book=market.book;
        var dispatch=Watch.class.getDeclaredMethod("dispatch");dispatch.setAccessible(true);
        hero.moveTo(place.x(),175,place.z(),0,0);
        dispatch.invoke(watch);
        ok((watch.book.visited()&(1L<<place.key()))!=0&&watch.book.tenant(place,0)==null,"flyover without occupants");
        var prior=watch.book.marketHands(place,c.time());
        ok(prior==16,"unissued leases");
        hero.moveTo(850,65,810,0,0);
        long start=book.clock;
        for(int i=1;i<=101;i++)RegionalMarkets.step(c,book,book.clock=start+i);
        var t=book.network.towns.get(place.key());
        ok(t.hands==16&&t.worked>160,"flyover cannot stop background shifts "+t.hands+" / "+t.worked);
        hero.moveTo(place.x(),65,place.z()+5,0,0);
        var posts=new HashMap<String,Human>();
        for(var mark:city.shops){
            int slot=city.trader(mark);
            ok(watch.book.house(w,place,city.homes.get(slot),slot),"new lease "+slot);
            var human=(Human)w.getEntity(watch.book.tenant(place,slot));
            ok(human!=null&&Life.managed(human),"current lease");
            var feet=mark.feet(place);
            human.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
            posts.put(mark.id(),human);
            ok(watch.book.marketHands(place,c.time())==16,"partial discovery cannot double staff");
        }
        var grower=posts.get("stall_produce");var mason=posts.get("stall_stone");
        grower.person.sentUntil=c.time()+500;
        ok(watch.book.marketHands(place,c.time())==15,"no phantom worker during secondment");
        grower.person.sentUntil=0;
        System.out.println("CHECK high visit, 101 watches, 0 to 4 real leases, 16 hands, 15 on secondment");
        hero.getInventory().clearContent();
        hero.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
        var ask=open(watch,hero,place,grower);
        var row=ask.rows().stream().filter(r->r.id().equals("ask_terracotta")).findFirst().orElseThrow();
        ok(ask.rows().stream().noneMatch(r->r.id().equals("buy_terracotta")||r.id().equals("bid_terracotta")),
            "former produce stall sells only at common ask");
        var debit=market.act(hero,new TradeView.Request(ask.session(),ask.token(),ask.rows().indexOf(row),4),Counters.personal(c,grower));
        ok(debit.status()==TradeStatus.BOUGHT&&hero.getInventory().countItem(Items.TERRACOTTA)==16,"retail 16 blocks "+debit.status());
        long paid=500-new Tray(hero).total();
        var bid=open(watch,hero,place,mason);
        var line=bid.rows().stream().filter(r->r.id().equals("bid_terracotta")).findFirst().orElseThrow();
        var sale=market.act(hero,new TradeView.Request(bid.session(),bid.token(),bid.rows().indexOf(line),4),Counters.personal(c,mason));
        long balance=new Tray(hero).total();
        ok(sale.status()==TradeStatus.SOLD&&balance<500&&balance>500-paid&&hero.getInventory().countItem(Items.TERRACOTTA)==0,
            "same item returned to a different stall "+sale.status());
        System.out.println("CHECK real terracotta 16 units, 500 -> "+(500-paid)+" -> "+balance);
        var previous=open(watch,hero,place,mason);
        var country=watch.frontier.sim.realms[6];
        country.capitalLost=1;country.extinct=1;c.map.refresh();
        var claimed=Counters.personal(c,mason);
        ok(claimed.origin()==6&&claimed.owner()==0,"occupied counter");
        long coins=new Tray(hero).total();
        var stale=market.act(hero,new TradeView.Request(previous.session(),previous.token(),0,1),claimed);
        ok(stale.status()==TradeStatus.CHANGED&&new Tray(hero).total()==coins,"no pre-occupation quote");
        ok(open(watch,hero,place,mason).owner()==0&&book.stock.traders.get(mason.getUUID()).owner==0,"current ruler");
        w.setDayTime(12000);
        ok(Counters.personal(c,mason).origin()==6&&Counters.personal(c,mason).owner()==0,"culture survives off duty");
        country.capitalLost=country.extinct=0;c.map.refresh();w.setDayTime(3000);
        ok(open(watch,hero,place,mason).owner()==6&&book.stock.traders.get(mason.getUUID()).owner==6,"restored ruler");
        market.close(hero.getUUID());
        ok(!new TradeBook(w).failed,"saved trade history");
        System.out.println("CHECK occupation, stale quote, restoration and original shop culture");
    }
    private static TradeView open(Watch w,ServerPlayer hero,Site place,Human h){
        var market=Commerce.market(w.world);market.close(hero.getUUID());
        var pos=Counters.assigned(w,place.key(),h);
        var front=pos.offset(pos.subtract(h.blockPosition()));
        hero.moveTo(front.getX()+.5,front.getY(),front.getZ()+.5,0,0);
        var counter=Counters.findResident(w,pos);
        ok(counter!=null&&counter.merchant()==h&&counter.equals(Counters.personal(w.court,h)),"staffed desk "+pos);
        var start=market.openResident(hero,h.blockPosition(),counter);
        ok(start.view()!=null,"open "+start.status());return start.view();
    }
}
