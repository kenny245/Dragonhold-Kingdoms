package realm.kingdoms;

import java.nio.file.*;
import net.minecraft.world.item.*;
import static realm.kingdoms.ForgeCheck.say;

/** The overnight fixture keeps one receipt, one tenant and the original
 * personal chest. A visit to another country must not refill the shelf. */
final class CircuitChecks {
    private static int bread(TownTrade shop){
        var page=shop.market.open(shop.x.host,shop.pos,shop.counter);
        shop.x.verify(page.status()==TradeStatus.OK,"working sales desk "+page.status());
        return page.view().rows().stream().filter(row->row.id().equals("buy_bread")).findFirst().orElseThrow().left();
    }
    static void run(WorldChecks x,String phase)throws Exception{
        int h=Character.digit(phase.charAt(phase.length()-1),10);
        var site=x.watch.chart.sites.stream().filter(s->s.type()==0&&s.house()==h).findFirst().orElseThrow();
        var shop=new TownTrade(x);
        var record=shop.inventory.resolveSibling("market.txt");
        var loaf=Goods.get(h,"buy_bread");
        boolean back=phase.startsWith("worldCircuitBack");
        x.w.setDayTime(6000);x.w.updateSkyBrightness();
        if(back)shop.restore();
        else{
            x.capital(h);
            x.host.getInventory().clearContent();
            x.host.getInventory().items.set(0,new ItemStack(Mint.SILVER.get()));
        }
        shop.select(h,"market");
        var seller=shop.counter.merchant().getUUID();
        var key=site+" "+site.waypoint()+" "+shop.pos+" "+shop.counter.stall()+" "+seller;
        if(!back){
            x.verify(bread(shop)==loaf.limit(),"full shelf");
            shop.act("buy_bread",1,TradeStatus.BOUGHT);
        }
        var bag=new Tray(x.host);
        long money=bag.total();
        x.verify(bread(shop)==loaf.limit()-1&&bag.amount(new ItemStack(Items.BREAD))==loaf.count()&&
            shop.market.book.sequence==1&&money>0&&money<100,"same goods, quota and receipt");
        if(!back)Files.writeString(record,key+" "+money);
        else x.verify(Files.readString(record).equals(key+" "+money),"same location, stall, villager and cash");
        YardChecks.explore(x,site,back);
        if(back){
            int away=h==3?7:3;
            shop.select(away,"market");
            x.verify(bread(shop)==Goods.get(away,"buy_bread").limit(),"independent stores");
            shop.select(h,"market");
            x.verify(seller.equals(shop.counter.merchant().getUUID())&&bread(shop)==loaf.limit()-1,"returned to original shelf");
            x.settle(19);
            x.verify(bread(shop)==loaf.limit()-1,"still first period");
            x.settle(1);
            x.verify(bread(shop)==loaf.limit()&&shop.market.book.sequence==1&&new Tray(x.host).total()==money,
                "scheduled goods only");
            YardChecks.explore(x,site,true);
        }
        shop.save();
        say("BLD-02 ECO-03 LOOT-01 "+phase+" PASS "+key+" coins="+money+
            " turn="+x.f.sim.turn+" checks="+x.checked);
    }
}
