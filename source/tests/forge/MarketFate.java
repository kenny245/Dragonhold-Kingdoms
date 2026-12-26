package realm.kingdoms;

import java.util.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

/** Two continuations of the same saved customer, market, empty shelf and
 * unopened discovery. Do not model a combat encounter or change the law. */
final class MarketFate {
    static TradeView view(TownTrade t){
        var result=t.market.open(t.x.host,t.pos,t.counter);
        t.x.verify(result.status()==OK,"operating counter "+result.status());
        return result.view();
    }
    static TradeView.Row find(TradeView v,String name){
        return v.rows().stream().filter(row->row.id().equals(name)).findFirst().orElseThrow();
    }
    static void run(WorldChecks x,String phase)throws Exception{
        var shop=new TownTrade(x);
        var city=x.watch.chart.sites.stream().filter(s->s.type()==0&&s.house()==3).findFirst().orElseThrow();
        var rare=CityPlan.of(city).points.stream().filter(m->m.kind().equals("loot")&&m.profile().equals("rare")).findFirst().orElseThrow();
        var start=phase.equals("worldMarketFork");
        var damaged=phase.equals("worldMarketBroken");
        var account=shop.market.book;
        if(start){
            x.w.setDayTime(6000);x.w.updateSkyBrightness();
            x.host.getInventory().clearContent();
            x.host.getInventory().items.set(0,new ItemStack(Mint.GOLD.get()));
        }else shop.restore();
        shop.select(3,"market");
        var person=shop.counter.merchant();
        String id=person.getUUID().toString();
        var loaf=Goods.get(3,"buy_bread");
        if(start)shop.act(loaf.id(),loaf.limit(),BOUGHT);
        var bag=new Tray(x.host);
        x.verify(account.sequence==1&&x.f.sim.turn==0&&bag.amount(new ItemStack(Items.BREAD))==loaf.units(loaf.limit())
            &&find(view(shop),loaf.id()).left()==0,"common sold-out store");
        var at=rare.block(city);
        CityChecks.load(x,rare.feet(city),1);
        var box=(ChestBlockEntity)x.w.getBlockEntity(at);
        var data=box.saveWithFullMetadata();
        x.verify(data.contains("LootTable")&&box.getPersistentData().getString("DragonholdDiscovery").equals(rare.key(city)),
            "same unopened chest");
        say("LOOT-01 "+phase+" seller="+id+" desk="+shop.pos+" chest="+at+" seed="+data.getLong("LootTableSeed")+" funds="+bag.total());
        if(start){shop.save();return;}
        var souvenir=Mint.decoration(3,0);
        if(damaged){
            x.verify(x.w.destroyBlock(at,true),"break unopened chest");
            var items=x.w.getEntitiesOfClass(ItemEntity.class,new AABB(at).inflate(2));
            x.verify(items.stream().filter(d->d.getItem().is(souvenir)&&d.getItem().hasCustomHoverName())
                .mapToInt(d->d.getItem().getCount()).sum()==1,"one named keepsake on break");
        }else{
            box.unpackLootTable(x.host);
            x.verify(box.countItem(souvenir)==1,"one named keepsake on open");
            box.clearContent();box.unpackLootTable(x.host);
            x.verify(box.isEmpty(),"does not refill");
        }
        shop.select(3,"market");
        x.verify(person==shop.counter.merchant(),"same staffed counter");
        var old=shop.pos;
        if(damaged){
            var offer=view(shop);
            x.verify(HomeTrade.hint(x.watch,old)==Goods.FARM,"city counter hint");
            var wheat=find(offer,"buy_wheat");
            x.verify(wheat.reason()==OK&&wheat.left()>0&&offer.wallet()>=wheat.unit(),"affordable in-stock purchase");
            var request=new TradeView.Request(offer.session(),offer.token(),offer.rows().indexOf(wheat),1);
            var stock=Map.copyOf(account.stock.entries());
            x.verify(x.w.destroyBlock(old,true),"removed counter");
            HomeTrade.privateChest(x.w,old);
            x.verify(shop.market.act(x.host,request,Counters.find(x.host,old)).status()==CLOSED&&
                shop.market.act(x.host,request,Counters.find(x.host,old)).status()==MENU,"reject and consume stale quote");
            x.verify(bag.matches(x.host)&&stock.equals(account.stock.entries())&&account.sequence==1,"no stale transfer");
            x.verify(HomeTrade.opensChest(x.host,old)&&shop.market.session(x.host)==null&&HomeTrade.hint(x.watch,old)==0,
                "ordinary click opens private chest without a shop hint");
            x.verify(x.w.getEntitiesOfClass(ItemEntity.class,new AABB(old).inflate(2)).stream()
                .noneMatch(it->Mint.standard(it.getItem())||it.getItem().is(Items.BREAD)),"no merchant funds or inventory drops");
        }else{
            // Supply one recorded rescue through the ordinary reputation rule.
            x.verify(x.watch.court.law.help(x.host.getUUID(),3,person.getUUID(),Justice.Help.DRAGON,x.watch.court.time(),
                x.watch.court),"protection credit");
        }
        x.settle(20);
        if(!damaged)x.verify(find(view(shop),loaf.id()).left()==loaf.refill(),"one refill");
        x.settle(20);
        if(damaged){
            x.verify(shop.market.open(x.host,old,Counters.find(x.host,old)).status()==CLOSED&&
                person.isAlive()&&x.w.getEntity(person.getUUID())==person,"damaged shop closed, household retained");
            x.verify(HomeTrade.opensChest(x.host,old),"private chest still holds 13 emeralds after two refills");
            x.verify(bag.matches(x.host)&&account.sequence==1,"no debit or retaliation");
            shop.select(3,"guild");
            x.verify(view(shop).wallet()==bag.total(),"guild still trading");
        }else{
            var report=view(shop);
            x.verify(find(report,loaf.id()).left()==loaf.limit()&&report.reputation()<0,"discount after two refills");
            shop.act(loaf.id(),1,BOUGHT);
            shop.select(3,"royal");
            var workshop=view(shop);
            var craft=find(workshop,"masterwork");
            x.verify(craft.reason()==OK&&craft.unit()<Goods.get(3,"masterwork").base(),"reputation opens discounted craft");
            shop.act("masterwork",1,BOUGHT);
            x.verify(account.sequence==3&&new Tray(x.host).amount(new ItemStack(Mint.decoration(3,1)))==2,
                "two true deliveries");
        }
        shop.save();
        say("LOOT-01 "+phase+" PASS turn="+x.f.sim.turn+" seller="+id+" receipts="+account.sequence+
            " coins="+new Tray(x.host).total()+" checks="+x.checked);
    }
}
