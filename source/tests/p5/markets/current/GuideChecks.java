package realm.kingdoms;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import static realm.kingdoms.ForgeCheck.ok;
import static realm.kingdoms.ShopGuide.Category.*;
import static realm.kingdoms.ShopGuide.StockState.*;

final class GuideChecks {
    static void run(Watch watch,CounterMarket market,ServerPlayer p,Commerce.Counter source,boolean delight){
        var book=market.book;var stock=book.stock;var keeper=source.merchant();
        var id=keeper.getUUID();var shop=stock.traders.get(id);
        var prior=new HashMap<>(shop.goods);var crate=shop.crate;int services=shop.services;
        var counter=new Commerce.Counter(source.site(),source.stall(),source.origin(),source.owner(),
            Goods.ALL,keeper,null,null,0);
        var session=market.session(p);long clock=book.clock,revision=stock.revision(),cash=shop.cash;
        var bins=new HashMap<>(stock.entries());
        try{
            shop.goods.clear();shop.services=Goods.ALL;shop.crate=null;
            ok(Counters.stock(watch,p,counter).state()==OUT_OF_STOCK,"public stock cannot fill an empty shop");
            shop.goods.put("wheat",24);
            ok(!Counters.stock(watch,p,counter).offers(FOOD),"wheat is not bread");
            shop.goods.clear();shop.crate=new Guild.Crate(1,shop.owner,"bread",6,10,0,3,0,false,0);
            var expected=Counters.stock(watch,p,counter);
            ok(expected.incoming()&&expected.state()==OUT_OF_STOCK,"prepaid but not yet in stock");
            shop.crate=null;shop.goods.put("bread",32);shop.goods.put("iron_pickaxe",1);
            shop.goods.put("oak_log",32);
            var report=Counters.stock(watch,p,counter);
            ok(report.offers(FOOD)&&report.offers(TOOLS)&&report.offers(MATERIALS)&&!report.incoming(),
                "personal stock in three categories "+report);
            shop.goods.clear();
            var meal=MarketGoods.CONFIG.products().stream().filter(a->a.optional()&&"farmersdelight:meals".equals(a.tag())).findFirst().orElseThrow();
            shop.goods.put(meal.item(),meal.lot());
            ok(Counters.stock(watch,p,counter).offers(FOOD)==delight,"missing optional meal");
            shop.goods.clear();shop.goods.put("bread",32);
            shop.services=Goods.SMITH;
            ok(!Counters.stock(watch,p,counter).offers(FOOD),"unlicensed item");
            ok(stock.revision()==revision&&shop.cash==cash&&book.clock==clock&&stock.entries().equals(bins)&&
                market.session(p)==session,"no quotation, purchase, admission, clock or session write");
            // A real alarm intentionally interrupts a sale, independently of a lookup.
            watch.frontier.alarms.sample(0,0,true,keeper.blockPosition(),p.blockPosition(),watch.world.getGameTime());
            ok(market.session(p)==null&&Counters.stock(watch,p,counter).state()==UNCONFIRMED,
                "alarm interrupts the sale and hides supplies");
            watch.frontier.alarms.restored(0);
            shop.services=Goods.ALL;
            var bread=Goods.get(shop.origin,"ask_bread");
            var shelf=stock.project(shop.site,counter.stall(),id,shop.origin,bread,clock,false,0);
            stock.store(shelf.take(shelf.bin().left()));
            ok(!Counters.stock(watch,p,counter).offers(FOOD),"bread lacks a retail quota");
        }finally{
            shop.goods.clear();shop.goods.putAll(prior);shop.crate=crate;shop.services=services;
        }
        System.out.println("CHECK TRADE-01 personal lots, unlicensed, empty vs freight, alarm, immutable books, optional meals="+delight);
    }
}
