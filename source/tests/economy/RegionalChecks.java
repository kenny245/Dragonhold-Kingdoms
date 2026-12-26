package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.MarketGoods.*;
import static realm.kingdoms.MarketGoods.Industry.*;

/** Real stock and escrow, deterministic tests with neither Minecraft nor a registry. */
public final class RegionalChecks {
    static void ok(boolean result,String message){if(!result)throw new AssertionError(message);}
    static long cash(Stockroom s,TradeNetwork n){
        long value=0;
        for(var pool:List.of(s.shops,s.grants,s.traders))for(var x:pool.values())value+=x.cash;
        for(var o:s.guild.offices)value+=o.cash+o.moving;
        for(long duty:s.duties)value+=duty;
        for(var w:n.wagons)value+=w.cost();
        for(var d:n.docks.values())value+=d.price();
        return value;
    }
    // No supplied stock and no player. Every configured good must be
    // obtainable by the lot in at least one of the fourteen settlements.
    private static void coverage(boolean delight){
        var s=new Stockroom();s.opening();
        var net=new TradeNetwork();
        var goods=CONFIG.products().stream().filter(p->delight||!p.optional()).toList();
        var missing=new LinkedHashSet<String>();
        for(var p:goods)missing.add(p.item());
        for(int h=1;h<=7;h++)for(int type=1;type<=2;type++){
            var t=net.admit(s,3*h+type,h,h,h*850,type*540,profile(h,type),type==1?16:14);
            var desk=s.shops.get(t.site);
            for(int day=0;day<60;day++){
                net.produce(s,t,day,true,goods);
                for(var p:goods)if(desk.count(p.item())>=p.lot())missing.remove(p.item());
            }
        }
        net.validate(s,1200);
        ok(missing.isEmpty(),"no local source for "+missing);
        System.out.println("Production coverage: "+goods.size()+" goods available by the lot without player deliveries");
    }
    public static void main(String[] args){
        coverage(false);coverage(true);
        int cases=0;
        for(var p:CONFIG.products()){
            for(boolean buy:List.of(true,false)){
                var l=Goods.get(1,p.id(buy));
                ok(l.count()==p.lot()&&l.item().equals(p.item())&&l.bid()!=buy,"line");
            }
            for(var type:Industry.values())for(int owner=0;owner<8;owner++){
                var town=new TradeNetwork.Town();town.industry=type;town.origin=owner;town.site=owner*3+1;
                int last=Integer.MAX_VALUE;
                var trough=town.quote(p,Integer.MAX_VALUE,false,-20,0);
                var peak=town.quote(p,0,true,24,0);
                ok(trough.unit()>=peak.unit()+CONFIG.price().step(),"whole shelf round trip "+p.item());
                for(int count:new int[]{0,1,p.lot(),p.goal(type,owner),p.goal(type,owner)*2,65535,Integer.MAX_VALUE}){
                    int factor=index(p,type,owner,count);
                    ok(factor<=last&&factor>=CONFIG.price().low()&&factor<=CONFIG.price().high(),"elasticity "+p);
                    var bid=town.quote(p,count,true,24,10000);
                    var cheap=town.quote(p,count,false,-20,0);
                    var expensive=town.quote(p,count,false,24,10000);
                    ok(bid.unit()>0&&bid.tax()==0&&cheap.unit()>=bid.unit()+CONFIG.price().step(),"no same-town loop "+p);
                    ok(expensive.unit()-expensive.tax()==town.quote(p,count,false,24,0).unit(),"tariff");
                    last=factor;cases++;
                }
            }
        }
        for(int h=1;h<=7;h++){
            var town=new TradeNetwork.Town();
            town.site=3*h;town.origin=h;town.industry=profile(h,0);
            for(var order:Goods.lines(h))if(order.kind()==Goods.Kind.ORDER){
                var p=BY_ITEM.get(order.item());if(p==null)continue;
                var floor=town.quote(p,Integer.MAX_VALUE,false,-20,0);
                ok((long)floor.unit()*order.count()>(long)(order.base()+(order.food()?2:0))*p.lot(),
                    "cannot complete public order from local retail "+order.id());
            }
        }
        var stock=new Stockroom();stock.opening();var n=new TradeNetwork();
        long before=cash(stock,n);
        var a=n.admit(stock,22,7,7,0,0,MINING,12);
        var b=n.admit(stock,10,3,3,100,0,AGRICULTURE,12);
        var far=n.admit(stock,4,1,1,3000,0,AGRICULTURE,12);
        var seller=stock.shops.get(a.site);var buyer=stock.shops.get(b.site);
        ok(cash(stock,n)==before,"regional stake is a transfer");
        var p=BY_ITEM.get("iron_ingot");
        seller.goods.put(p.item(),80);
        var totals=Map.of(a.site,n.inventory(stock,a),b.site,n.inventory(stock,b),far.site,n.inventory(stock,far));
        var route=n.best(stock,a,List.of(far,b),CONFIG.products(),totals,h->true);
        ok(route!=null&&route.to()==b&&route.p()==p&&route.margin()>0,"nearest profitable sale");
        var cart=n.depart(stock,route,1);
        ok(80==seller.count(p.item())+cart.units&&buyer.count(p.item())==0&&cash(stock,n)==before,"in transit");
        ok(n.depart(stock,route,1)==null,"no double booking");
        n.advance(stock,cart,2,false);
        n.advance(stock,cart,cart.due,true);n.advance(stock,cart,cart.due,true);
        ok(seller.count(p.item())+buyer.count(p.item())==80&&buyer.count(p.item())==cart.units&&
            n.delivered==1&&stock.duties[b.owner]==cart.tax&&cash(stock,n)==before,"arrives once");
        long turn=cart.due;
        var back=n.depart(stock,route,turn);
        for(int i=1;i<=Guild.MAX_WAIT;i++)n.advance(stock,back,turn+i,false);
        ok(n.returned==1&&n.wagons.isEmpty()&&seller.count(p.item())+buyer.count(p.item())==80&&cash(stock,n)==before,"blocked cargo returned");
        int from=seller.count(p.item());
        var d=n.order(stock,a,47,p,4,12);
        ok(d!=null&&!n.confirm(stock,d,0)&&n.confirm(stock,d,-d.id())&&!n.confirm(stock,d,d.id()),"dock rollback exactly once");
        ok(cash(stock,n)==before&&seller.count(p.item())==from,"repaid reserved goods");
        d=n.order(stock,a,47,p,-4,12);
        ok(n.confirm(stock,d,d.id())&&seller.count(p.item())==from+4&&cash(stock,n)==before,"real import paid");
        // Move the seller's entire balance into a separate till. A dry desk
        // cannot buy, but still exports material and earns its next purchase.
        stock.guild.offices[a.owner].cash+=seller.cash;seller.cash=0;
        ok(n.order(stock,a,47,p,-4,12)==null,"no credit or emergency mint");
        var cashless=n.best(stock,a,List.of(far),List.of(p),Map.of(
            a.site,n.inventory(stock,a),far.site,n.inventory(stock,far)),h->true);
        ok(cashless!=null,"a real export can restore the till");
        var outgoing=n.depart(stock,cashless,turn+Guild.MAX_WAIT+1);
        ok(outgoing!=null&&seller.cash==0&&n.advance(stock,outgoing,outgoing.due,true)&&
            seller.cash==outgoing.price&&cash(stock,n)==before,"restore cash after delivery, never before");
        var funded=n.order(stock,a,47,p,-4,12);
        ok(funded!=null&&n.confirm(stock,funded,-funded.id())&&cash(stock,n)==before,"recovered desk may bid again");
        int ore=a.quarry;
        ok(n.produce(stock,a,1,true,CONFIG.products())&&!n.produce(stock,a,1,true,CONFIG.products()),"one day only");
        ok(a.quarry<ore&&a.quarry+a.quarried==a.depth,"mine depleted");
        long strokes=a.worked;
        n.produce(stock,a,2,false,CONFIG.products());
        ok(strokes==a.worked&&cash(stock,n)==before,"no work while blocked");
        n.validate(stock,60);
        var network=new TradeNetwork();var world=new Stockroom();world.opening();
        var board=new LinkedHashMap<Integer,Map<String,Integer>>();
        for(int h=1;h<=7;h++)for(int type=1;type<=2;type++){
            var t=network.admit(world,h*3+type,h,h,h*1000,type*300,profile(h,type),12);
            network.produce(world,t,0,true,CONFIG.products());
            board.put(t.site,network.inventory(world,t));
        }
        var first=network.admit(world,129,3,3,0,0,AGRICULTURE,0);
        ok(!network.produce(world,first,1,false,CONFIG.products())&&first.day==-1&&first.worked==0,"empty arrival");
        network.admit(world,129,3,3,0,0,AGRICULTURE,16);
        ok(network.produce(world,first,1,true,CONFIG.products())&&first.worked>0&&
            !network.produce(world,first,1,true,CONFIG.products()),"first staffed day exactly once");
        var inn=new UUID(104,103);
        ok(world.admit(inn,"home/test",129,1,3,Goods.INN|Goods.BUTCHER),"food venue");
        var goods=world.traders.get(inn);
        network.counter(world,first,goods,CONFIG.products(),network.inventory(world,first));
        long stocked=CONFIG.products().stream().filter(p1->p1.optional()&&p1.role().equals("meal")&&
            goods.count(p1.item())>=p1.lot()).count();
        ok(stocked>0,"tavern must actually stock a cooked dish");
        System.out.println("Prepared Farmer's Delight dishes ready for sale="+stocked);
        int opportunities=0;
        var settled=network.towns.values().stream().filter(s->s.site<128).toList();
        for(var t:settled)if(network.best(world,t,settled,
                CONFIG.products(),board,h->h!=t.owner)!=null)opportunities++;
        System.out.println("First day independent suppliers: "+opportunities);
        ok(opportunities>=7,"unassisted trade after the first production cycle");
        System.out.println("Regional markets PASS: "+cases+" price cases, "+opportunities+" spontaneous routes, paid delivery, blockade and escrow");
    }
}
