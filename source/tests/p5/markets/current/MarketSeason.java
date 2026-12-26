package realm.kingdoms;

import java.util.*;
import java.nio.file.Path;
import static realm.kingdoms.ForgeCheck.ok;

/** Advance the real market clock over a fixed, peaceful test geography.
 * No player purchases or extra stock. Use another archive, so this replay
 * cannot spend the public bays from the physical transfer tests. */
final class MarketSeason {
    private static long copper(TradeBook b){
        long n=0;
        var s=b.stock;
        for(var pool:List.of(s.shops,s.grants,s.traders))for(var shop:pool.values()){
            ok(shop.cash>=0,"overdrawn merchant");
            n+=shop.cash;
        }
        for(long duty:s.duties)n+=duty;
        for(var office:s.guild.offices)n+=office.cash+office.moving;
        for(var wagon:b.network.wagons)n+=wagon.cost();
        for(var dock:b.network.docks.values())n+=dock.price();
        return n;
    }
    static void run(Watch w){
        var c=w.court;
        var districts=new ArrayList<Site>();
        c.map.sites.clear();
        for(int h=1;h<=7;h++)for(int kind=1;kind<=2;kind++){
            var place=new Site(h,kind,850*h,64,540*kind,h%4,2,true);
            districts.add(place);
            c.map.sites.put(place.key(),new Justice.Place(place.key(),h,place.x(),place.z(),place.label()));
        }
        w.chart.sites=List.copyOf(districts);
        Path file=Path.of(System.getProperty("check.sandbox"),"season.dat");
        var b=new TradeBook(file);
        long before=copper(b),midpoint=0;
        var items=new HashSet<Integer>();
        int resumes=0;
        for(int turn=1;turn<=2000;turn++){
            b.clock=turn;
            for(int h=1;h<=7;h++)b.stock.guild.collect(h,true);
            RegionalMarkets.step(c,b,turn);
            for(var wagon:b.network.wagons)items.add(wagon.slot);
            ok(copper(b)==before&&b.network.docks.isEmpty(),"coins or foreign ledger changed at "+turn);
            if(turn==1000)midpoint=b.network.delivered;
            if(turn%250==0){
                ok(b.saveOrders(),"save the market season");
                b=new TradeBook(file);
                ok(!b.failed&&b.clock==turn&&copper(b)==before,"reload cash and active consignments");
                resumes++;
            }
        }
        ok(b.network.towns.size()==14&&midpoint>0&&b.network.delivered>midpoint&&items.size()>=3,"continued regional sales");
        System.out.println("CHECK 100 market days, 14 towns, "+resumes+" reloads, "+b.network.delivered+
            " deliveries ("+midpoint+" by day 50), "+items.size()+" goods, constant "+before+" copper");
    }
}
