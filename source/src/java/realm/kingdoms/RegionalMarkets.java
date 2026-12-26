package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import static realm.kingdoms.MarketGoods.*;
import static realm.kingdoms.TradeNetwork.Town;

/** Server-side bridge between the independently committed market and frontier. */
final class RegionalMarkets {
    private RegionalMarkets(){}
    static Industry industry(Expanse.Town t){
        if(t.purpose==1)return Industry.AGRICULTURE;
        if(t.purpose==2)return Industry.TIMBER_MASONRY;
        if(t.water>=8&&t.slope<=4)return Industry.FISHERY_RIVER;
        if(t.rock>t.forest&&t.rock>t.soil)return Industry.MINING;
        if(t.forest>t.soil)return Industry.TIMBER_MASONRY;
        return t.soil>=9?Industry.AGRICULTURE:Industry.FRONTIER_GARRISON;
    }
    private static Town enrol(Court c,TradeBook b,int site,List<Product> goods){
        // The court also exists in worlds which have not opted into the
        // frontier economy. A conversation alone cannot issue a land grant.
        if(c.watch.frontier==null)return null;
        var place=c.map.sites.get(site);
        if(place==null||place.house()>7)return null;
        int origin,hands;
        Industry industry;
        if(site<Justice.FRONTIER){
            origin=site/3;
            if(origin>7)return null;
            industry=profile(origin,site%3);
            hands=site%3==0?24:site%3==1?14:11;
            for(var s:c.watch.chart.sites)if(s.key()==site&&MarketLife.borough(s)){
                // The unvisited charter has a finite roster. After first arrival
                // count actual adult workers, excluding hired-out and farm crews.
                hands=CityPlan.of(s).homes.size();
                if((c.watch.book.visited()&(1L<<site))!=0){
                    hands=0;
                    for(var p:c.watch.book.people.at(site))if(p.living()&&p.adult<=c.time()&&
                        p.dutyUntil<=c.time()&&p.sentUntil<=c.time()&&!p.source.startsWith("outfarm/"))hands++;
                }
                break;
            }
        }else{
            var f=c.watch.frontier;
            var t=f==null?null:f.sim.town(site-Justice.FRONTIER);
            if(t==null||t.fallen()||!t.surveyed||t.made<2)return null;
            origin=t.builder;industry=industry(t);
            hands=t.residents;
        }
        var t=b.network.admit(b.stock,site,origin,place.house(),place.x(),place.z(),industry,hands);
        if(t.day<0)b.network.produce(b.stock,t,t.workDay(b.clock),open(c,t),goods);
        return t;
    }
    private static boolean open(Court c,Town t){
        var p=c.map.sites.get(t.site);
        if(p==null||p.house()!=t.owner||t.hands<1||MarketSupply.blocked(c,t.site))return false;
        var f=c.watch.frontier;
        if(f==null)return t.site<Justice.FRONTIER;
        if(f.sim.dead(t.owner))return false;
        if(t.site<Justice.FRONTIER)return true;
        var town=f.sim.town(t.site-Justice.FRONTIER);
        return town!=null&&town.made>=2&&!town.invalidWork()&&!town.frozen&&
            (town.hold==Expanse.OPEN||town.hold==Expanse.UNLOADED||town.hold==Expanse.CREW);
    }
    private static boolean permitted(Court c,Town a,Town b){
        if(a.owner==b.owner)return true;
        var f=c.watch.frontier;
        return f==null?!Crown.foes(a.owner,b.owner):f.sim.permitted(a.owner,b.owner,true);
    }
    static boolean taxable(Court c,Town from,int owner){
        var f=c.watch.frontier;
        return owner!=from.owner&&(f==null||f.sim.relation(from.owner,owner)!=Diplomacy.Relation.TRADE);
    }
    // Visible public stock affects prices, but never counts as a keeper's saleable stack.
    static Map<String,Integer> inventory(Court c,TradeBook b,Town town){
        var counts=b.network.inventory(b.stock,town);
        publicCounts(c,town,counts);
        return counts;
    }
    private static void publicCounts(Court c,Town town,Map<String,Integer> counts){
        var f=c.watch.frontier;
        var owner=f==null?null:Provision.owner(f,town.site);
        if(owner!=null)for(var bay:owner.warehouse.bays)if(!bay.broken&&bay.site==town.site&&!f.deposits.held(bay.at)){
            for(int slot:Warehouse.BAYS){
                var p=BY_SLOT.get(slot);if(p==null)continue;
                int n=owner.warehouse.available(owner,bay,slot);
                if(n>0)counts.merge(p.item(),n,Integer::sum);
            }
            for(var e:bay.merchandise.entrySet()){
                var p=BY_SLOT.get(e.getKey());
                if(p!=null)counts.merge(p.item(),e.getValue(),Integer::sum);
            }
        }
    }
    record Board(Town town,Map<String,Integer> counts,List<Product> products){
        int count(Product p){return counts.getOrDefault(p.item(),0);}
        Industry industry(){return town==null?null:town.industry;}
        List<Goods.Line> lines(Collection<Goods.Line> old,int services){
            var lines=new ArrayList<Goods.Line>();
            // Preserve public orders and services. A product has only one
            // local bid/ask pair even when its profession and stall overlap.
            var covered=new HashSet<String>();
            for(var p:products)if((p.services()&services)!=0)covered.add(p.item());
            for(var line:old)if(line.kind()==Goods.Kind.ORDER||!covered.contains(line.item()))lines.add(line);
            for(boolean local:new boolean[]{true,false})for(var p:products){
                if(!covered.contains(p.item())||town.local(p)!=local)continue;
                lines.add(LINES.get(p.id(true)));
                lines.add(LINES.get(p.id(false)));
            }
            return lines;
        }
    }
    static Board board(Court c,TradeBook b,Commerce.Counter counter,boolean openShop){
        if(c.watch.frontier==null)return new Board(null,Map.of(),List.of());
        var products=Delight.goods();
        var t=openShop?enrol(c,b,counter.site(),products):b.network.towns.get(counter.site());
        if(t==null)return new Board(null,Map.of(),List.of());
        var counts=inventory(c,b,t);
        var id=counter.merchant().getUUID();
        var shop=b.stock.traders.get(id);
        if(openShop&&shop!=null&&!shop.stocked&&!MarketSupply.disputed(b,id,shop)&&open(c,t)){
            shop.stocked=true;b.stock.changed();
            b.network.counter(b.stock,t,shop,products,counts);
        }
        return new Board(t,counts,products);
    }
    static void step(Court c,TradeBook b,long turn){
        if(c.watch.frontier==null)return;
        var net=b.network;var stock=b.stock;
        var goods=Delight.goods();
        var open=new ArrayList<Town>();
        var totals=new HashMap<Integer,Map<String,Integer>>();
        for(var place:c.map.sites.values()){
            var town=enrol(c,b,place.key(),goods);
            if(town==null)continue;
            boolean active=open(c,town);
            net.produce(stock,town,town.workDay(turn),active,goods);
            if(active)open.add(town);
        }
        open.sort(Comparator.comparingInt(t->t.site));
        var accessible=new HashSet<>(open);
        for(var v:List.copyOf(net.visits.values())){
            var w=v.trip;
            var source=net.towns.get(w.from);var destination=net.towns.get(w.to);
            if(!v.returning&&(w.health==0||turn>=v.until||w.buyer!=destination.owner||!accessible.contains(destination)||
                !permitted(c,source,destination)||!Delight.active(w.product()))&&
                !MarketSupply.disputed(b,source.merchant,stock.traders.get(source.merchant))){
                net.close(stock,v,turn);
                if(w.health==0)source.merchant=null;
            }
            if(v.returning&&turn>=v.home)net.returnHome(stock,v);
        }
        for(var wagon:List.copyOf(net.wagons)){
            var a=net.towns.get(wagon.from);var z=net.towns.get(wagon.to);
            if(net.advance(stock,wagon,turn,accessible.contains(a)&&accessible.contains(z)&&permitted(c,a,z)
                &&Delight.active(wagon.product())))net.present(stock,wagon,turn);
        }
        for(var town:open){
            var counts=new HashMap<>(stock.shops.get(town.site).goods);
            publicCounts(c,town,counts);totals.put(town.site,counts);
        }
        // One scan over all traders per watch, never one per destination.
        for(var shop:stock.traders.values()){
            var counts=totals.get(shop.site);
            if(counts!=null&&shop.owner==net.towns.get(shop.site).owner)
                shop.goods.forEach((item,n)->counts.merge(item,n,Integer::sum));
        }
        for(var entry:stock.traders.entrySet()){
            var shop=entry.getValue();
            var t=net.towns.get(shop.site);
            if(t==null||!accessible.contains(t)||shop.owner!=t.owner||shop.services==0||
                !MarketSupply.licensed(c,entry.getKey(),shop)||MarketSupply.disputed(b,entry.getKey(),shop))continue;
            net.counter(stock,t,shop,goods,totals.get(t.site));
            shop.stocked=true;
        }
        int sent=0;
        for(int i=0;i<open.size();i++){
            var t=open.get(Math.floorMod(i+turn/4,open.size()));
            if(c.watch.frontier!=null)order(c.watch.frontier,b,t,goods,turn);
            if(sent>=3||(t.site+turn)%4!=0||net.serving(t.site))continue;
            var neighbours=open.stream().filter(to->to!=t&&!net.serving(to.site)&&permitted(c,t,to))
                .sorted(Comparator.comparingLong(t::distance)).limit(6).toList();
            var route=net.best(stock,t,neighbours,goods,totals,h->taxable(c,t,h));
            if(net.depart(stock,route,turn)!=null)sent++;
        }
    }
    private static void order(Frontier f,TradeBook b,Town t,List<Product> goods,long turn){
        var ledger=f.ledger;
        if(f.deposits.stopped()||b.network.docks.containsKey(t.site)||
            ledger.exchange!=null&&!ledger.exchange.equals(b.identity))return;
        var owner=Provision.owner(f,t.site);
        if(owner==null)return;
        var desk=b.stock.shops.get(t.site);
        int start=Math.floorMod(turn*13+t.site,goods.size());
        for(var bay:owner.warehouse.bays){
            if(bay.site!=t.site||bay.broken||f.deposits.held(bay.at))continue;
            for(int i=0;i<goods.size();i++){
                var p=goods.get((start+i)%goods.size());
                int lot=p.lot(),onHand=owner.warehouse.available(owner,bay,p.slot());
                int floor=p.slot()<=3?32:lot*2;
                int held=desk.count(p.item());
                int n=onHand>floor+lot&&held<t.target(p)?-lot:
                    onHand<floor&&held>=lot*2&&owner.warehouse.room(owner,bay,p.slot())>=lot?lot:0;
                if(n==0)continue;
                int price=Math.max(1,mid(p,t.rate(p,onHand+held))*3/5);
                if(b.network.order(b.stock,t,bay.at,p,n,price)!=null)return;
            }
        }
    }
    // Only apply a published reservation. A negative receipt means that the
    // precise bay no longer qualified: repay its original purse and cargo.
    static void clear(Frontier f,TradeBook b){
        var ledger=f.ledger;
        if(b.failed||b.prepared!=null||b.network.docks.isEmpty()||f.deposits.stopped()||
            ledger.exchange!=null&&!ledger.exchange.equals(b.identity)||!b.saveOrders())return;
        for(var d:List.copyOf(b.network.docks.values())){
            long ack=ledger.confirmed.getOrDefault(d.site(),0L);
            if(b.network.confirm(b.stock,d,ack))continue;
            if(Math.abs(ledger.applied.getOrDefault(d.site(),0L))>=d.id()||f.deposits.held(d.bay()))continue;
            var a=Granary.at(f,BlockPos.of(d.bay()));
            int k=d.slot(),n=d.units();
            boolean ok=a!=null&&a.bay().site==d.site()&&a.house()==d.owner()&&
                open(f.watch.court,b.network.towns.get(d.site()))&&Delight.active(BY_SLOT.get(k))&&
                (n>0?a.room(k)>=n:a.store().available(a.owner(),a.bay(),k)>=-n+(k<=3?32:0));
            if(ok){
                String reason="#"+d.id()+" @"+d.site();
                int moved=n>0?a.store().put(a.owner(),a.bay(),k,n,reason):a.store().take(a.owner(),a.bay(),k,-n,reason,false);
                if(moved!=Math.abs(n))throw new IllegalStateException("Incomplete public trade");
            }
            ledger.exchange=b.identity;
            ledger.applied.put(d.site(),ok?d.id():-d.id());f.changed();
        }
        b.saveOrders();
    }
}
