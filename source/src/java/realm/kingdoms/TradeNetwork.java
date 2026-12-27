package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.MarketGoods.*;
import static realm.kingdoms.Stockroom.*;

/** The town factor uses the existing public trading desk. Its stock, private
 * tills and all money in transit are saved by the same TradeArchive commit. */
final class TradeNetwork {
    static final class Town {
        int site,origin,owner,x,z;
        Industry industry;
        int hands;
        // Derived from the current sovereign at enrolment, never from the
        // original goods catalogue. In-flight prices and duty remain fixed.
        transient boolean merchantRepublic;
        UUID merchant,porter;
        long day=-1;
        // Separate surveyed guild concessions, never the cooperative's lease.
        int quarry,grove,river;
        long quarried,logged,fished,regrown,spawned,worked,meals;
        int depth;
        long workDay(long turn){return (turn+site%20)/20;}
        int target(Product p){return p.goal(industry,origin);}
        int rate(Product p,int units){return index(p,industry,origin,units);}
        boolean local(Product p){return p.local(industry,origin);}
        int allowance(Product p,boolean bid){
            int n=p.lots(industry,origin,bid);
            return merchantRepublic&&bid?Math.min(16,n+n/4):n;
        }
        boolean canDispatch(int sent){return sent<3||sent==3&&merchantRepublic;}
        long transit(long distance){
            return merchantRepublic?1+(distance+399)/400:2+(distance+299)/300;
        }
        Goods.Price quote(Product p,int units,boolean bid,int reputation,int tariff){
            int floor=0;
            if(!bid&&site==origin*3){
                // Include still-valid legacy public orders as well.
                var order=Goods.get(origin,"order_"+p.item());
                if(order!=null){
                    int ceiling=order.base()+(order.food()?2:0);
                    floor=Math.max(floor,ceiling*p.lot()/order.count()+1);
                }
            }
            return price(p,rate(p,units),rate(p,target(p)),bid,reputation,tariff,floor);
        }
        long distance(Town to){
            long dx=(long)x-to.x,dz=(long)z-to.z;
            return Math.round(Math.sqrt(dx*dx+dz*dz));
        }
    }
    static final class Wagon {
        long id,start,due;
        int from,to,seller,buyer,slot,units,price,tax,wait;
        float health=20,helper=20;
        int cost(){return price+tax;}
        Product product(){return BY_SLOT.get(slot);}
        double progress(long turn,double fraction){
            return Math.max(0,Math.min(1,(turn-start+fraction)/(due-start)));
        }
    }
    // Positive units go to the public bay. An escrow has one corresponding
    // durable receipt in the frontier ledger, even after a server restart.
    record Dock(long id,int site,int owner,long bay,int slot,int units,int price){}
    long next=1,delivered,returned,losses,lostUnits;
    final Map<Integer,Visit> visits=new LinkedHashMap<>();
    /** A delivered lot belongs to the destination. Its travelling factor may
     * sell that same lot at the square. The desk receives the unsold balance
     * and actual net takings together, before the empty trip home. */
    static final class Visit {
        Wagon trip;
        long arrived,until,home;
        boolean returning;
    }
    static String post(int site,boolean leader){return "caravan/"+site+(leader?"/factor":"/porter");}
    void present(Stockroom stock,Wagon w,long turn){
        var town=towns.get(w.from);
        var buyer=stock.shops.get(w.to);
        String item=w.product().item();
        if(town.merchant==null||buyer.count(item)<w.units||visits.containsKey(w.from))return;
        if(!stock.admit(town.merchant,post(w.from,true),w.to,0,town.origin,Goods.GUILD))return;
        var shop=stock.traders.get(town.merchant);
        if(shop.cash!=0||!shop.goods.isEmpty())throw new IllegalStateException("Unsettled consignment");
        shop.site=w.to;shop.owner=w.buyer;shop.services=Goods.GUILD;shop.stocked=true;
        buyer.goods.merge(item,-w.units,Integer::sum);
        shop.goods.put(item,w.units);
        var v=new Visit();
        v.trip=w;v.arrived=turn;v.until=turn+5;v.home=v.until+(w.due-w.start);
        visits.put(w.from,v);stock.changed();
    }
    void close(Stockroom stock,Visit v,long turn){
        var w=v.trip;
        if(v.returning||visits.get(w.from)!=v)return;
        var town=towns.get(w.from);
        var shop=stock.traders.get(town.merchant);
        var buyer=stock.shops.get(w.to);
        shop.goods.forEach((item,n)->buyer.goods.merge(item,n,Math::addExact));
        shop.goods.clear();buyer.cash=Math.addExact(buyer.cash,shop.cash);shop.cash=0;
        // Death can precede the resolution of a disputed sale. Keep the
        // original keeper through settlement, then free its recruitment slot.
        if(w.health==0)town.merchant=null;
        v.until=turn;v.home=turn+(w.due-w.start);
        v.returning=true;stock.changed();
    }
    void returnHome(Stockroom stock,Visit v){
        if(!v.returning||!visits.remove(v.trip.from,v))return;
        // Earlier saves can already be on their way home with a dead factor.
        if(v.trip.health==0)towns.get(v.trip.from).merchant=null;
        stock.changed();
    }
    void wreck(Stockroom stock,Wagon w){
        if(!wagons.remove(w))return;
        stock.shops.get(w.to).cash+=w.cost();
        losses++;lostUnits+=w.units;
        stock.changed();
    }

    final Map<Integer,Town> towns=new LinkedHashMap<>();
    final List<Wagon> wagons=new ArrayList<>();
    final Map<Integer,Dock> docks=new LinkedHashMap<>();

    Town admit(Stockroom stock,int site,int origin,int owner,int x,int z,Industry industry,int workers){
        var t=towns.get(site);
        if(t==null){
            t=new Town();
            t.site=site;t.origin=origin;t.owner=owner;t.x=x;t.z=z;t.industry=industry;
            t.depth=industry==Industry.MINING?4800:1200;
            t.quarry=t.depth;t.grove=96;t.river=120;
            towns.put(site,t);
            var seller=stock.shops.computeIfAbsent(site,i->new Shop(origin,0));
            var grant=stock.grants.get(origin);
            // Founding funds come out of a finite regional stake exactly once.
            int opening=(int)Math.min(grant.cash,site<128?1680:660);
            grant.cash-=opening;seller.cash+=opening-opening/5;
            stock.guild.offices[owner].cash+=opening/5;
            stock.changed();
        }
        int n=Math.max(0,Math.min(32,workers));
        if(t.hands!=n||t.owner!=owner){
            t.owner=owner;t.hands=n;stock.changed();
        }
        return t;
    }
    private static boolean available(Shop s,Product p){
        for(var e:p.inputs().entrySet()){
            int n=s.count(e.getKey());
            if(e.getKey().equals("coal"))n+=s.count("charcoal");
            if(n<e.getValue())return false;
        }
        return true;
    }
    private static int reserve(Town t,Source source){
        return switch(source){
            case QUARRY->t.quarry;case GROVE->t.grove;case RIVER->t.river;
            case FIELD,RANCH->Integer.MAX_VALUE;
        };
    }
    private static void extract(Town t,Source source,int units){
        switch(source){
            case QUARRY->{t.quarry-=units;t.quarried+=units;}
            case GROVE->{t.grove-=units;t.logged+=units;}
            case RIVER->{t.river-=units;t.fished+=units;}
            case FIELD,RANCH->{} // cultivated acreage and feed are bounded by shifts below
        }
    }
    // The daily bill is a finite number of shifts on this charter's land.
    // A closed market forfeits that day. No production per quote or catch-up.
    boolean produce(Stockroom stock,Town t,long day,boolean open,List<Product> goods){
        // Discovery precedes the first POI leases. Do not spend the first
        // shift on the empty tick between a survey and its actual arrivals.
        if(t.day>=day||t.day<0&&t.hands==0)return false;
        boolean first=t.day<0;
        t.day=day;stock.changed();
        if(!open||t.hands<1)return false;
        var desk=stock.shops.get(t.site);
        if(!first){
            int timber=Math.min(96-t.grove,t.industry==Industry.TIMBER_MASONRY?42:12);
            int fish=Math.min(120-t.river,t.industry==Industry.FISHERY_RIVER?56:16);
            t.grove+=timber;t.regrown+=timber;t.river+=fish;t.spawned+=fish;
        }
        int shifts=Math.min(180,t.hands*10);
        int base=Math.floorMod(day+t.site*17,goods.size());
        // Process the recipe graph in ingredient order. Share each first run
        // before spending the remaining labour on the regional specialty.
        for(int level=0;level<=LAST_STAGE&&shifts>0;level++)
        for(int pass=0;pass<2&&shifts>0;pass++)for(int i=0;i<goods.size()&&shifts>0;i++){
            var p=goods.get((base+i)%goods.size());
            if(STAGE.get(p.item())!=level||pass==1&&!t.local(p))continue;
            // A sawmill may process imported logs. Only logging requires
            // a local concession, with oak as shared construction timber.
            if(p.wood()&&p.source()==Source.GROVE&&!p.localWood(t.origin)&&!p.item().equals("oak_log"))continue;
            int runs=pass==0?1:6;
            for(int j=0;j<runs&&shifts>0;j++){
                int n=p.yield();
                if(desk.count(p.item())>=t.target(p)*(t.local(p)?3:1)/2||
                   desk.room(p.item())<n||!available(desk,p))break;
                if(p.source()!=null){
                    if(reserve(t,p.source())<n)break;
                    extract(t,p.source(),n);
                }
                // Fuel may be substituted, ore may not. Each charcoal run
                // consumes four real oak logs including its own firing cost.
                for(var input:p.inputs().entrySet()){
                    String item=input.getKey();int amount=input.getValue();
                    if(item.equals("coal")&&desk.count(item)<amount){
                        int extra=amount-desk.count(item);
                        desk.goods.merge("charcoal",-extra,Integer::sum);amount-=extra;
                    }
                    if(amount>0)desk.goods.merge(item,-amount,Integer::sum);
                }
                desk.goods.merge(p.item(),n,Integer::sum);
                shifts--;t.worked++;
            }
        }
        // Operating meals are consumed from the guild's own cooked output.
        // They never count towards a household's existing ration entitlement.
        int needed=Math.min(6,(t.hands+3)/4);
        for(int i=0;i<goods.size()&&needed>0;i++){
            var p=goods.get((base+i)%goods.size());
            if(!p.edible()||p.source()!=null||desk.count(p.item())<=1)continue;
            desk.goods.merge(p.item(),-1,Integer::sum);needed--;t.meals++;
        }
        return true;
    }
    static int moved(Stockroom stock,Shop seller,Shop buyer,Product p,int lots,int unit){
        int n=(int)Math.min(Math.min(lots,seller.count(p.item())/p.lot()),
            Math.min(buyer.cash/unit,buyer.room(p.item())/p.lot()));
        if(n<=0)return 0;
        seller.goods.merge(p.item(),-n*p.lot(),Integer::sum);
        buyer.goods.merge(p.item(),n*p.lot(),Integer::sum);
        seller.cash+=n*unit;buyer.cash-=n*unit;
        stock.changed();return n;
    }
    // Merchandise already at a shop is included in the town price. Moving
    // a stack between keepers cannot manufacture a new regional shortage.
    Map<String,Integer> inventory(Stockroom stock,Town t){
        var counts=new HashMap<>(stock.shops.get(t.site).goods);
        for(var shop:stock.traders.values())if(shop.site==t.site&&shop.owner==t.owner)
            shop.goods.forEach((item,n)->counts.merge(item,n,Integer::sum));
        return counts;
    }
    void counter(Stockroom stock,Town t,Shop shop,List<Product> goods,Map<String,Integer> counts){
        var desk=stock.shops.get(t.site);
        for(int pass=0;pass<2;pass++)for(var p:goods){
            if((pass==0)!=t.local(p))continue;
            boolean retail=(p.licences(t.origin,false)&shop.services)!=0;
            boolean buyback=(p.licences(t.origin,true)&shop.services)!=0;
            if(!retail&&!buyback)continue;
            int lots=shop.count(p.item())/p.lot();
            int want=retail?(t.local(p)?3:1):0;
            int unit=mid(p,t.rate(p,counts.getOrDefault(p.item(),0)));
            if(lots<want&&shop.cash>40){
                int price=Math.max(1,unit*3/5);
                moved(stock,desk,shop,p,Math.min(want-lots,(int)Math.min(64,(shop.cash-40)/price)),price);
            }else if(buyback&&lots>want&&desk.count(p.item())<t.target(p)){
                moved(stock,shop,desk,p,lots-want,Math.max(1,unit*3/5));
            }
        }
    }
    record Route(Town from,Town to,Product p,int lots,int price,int tax,int margin,long distance){
        boolean better(Route other){
            if(other==null)return true;
            long weight=(long)margin*(other.distance+600);
            long previous=(long)other.margin*(distance+600);
            return weight>previous||weight==previous&&distance<other.distance;
        }
    }
    Route best(Stockroom stock,Town source,List<Town> neighbours,List<Product> goods,
               Map<Integer,Map<String,Integer>> totals,java.util.function.IntPredicate taxable){
        Route best=null;
        var seller=stock.shops.get(source.site);
        for(var target:neighbours){
            if(target==source||target.hands==0)continue;
            var buyer=stock.shops.get(target.site);
            long distance=source.distance(target);
            if(distance==0)continue;
            boolean duty=taxable.test(target.owner);
            for(var p:goods){
                int spare=seller.count(p.item())-Math.max(1,source.target(p)/4);
                int missing=target.target(p)-totals.get(target.site).getOrDefault(p.item(),0);
                int lots=Math.min(64/p.lot(),Math.min(spare,Math.min(missing,buyer.room(p.item())))/p.lot());
                if(lots<1)continue;
                int here=totals.get(source.site).getOrDefault(p.item(),0);
                int there=totals.get(target.site).getOrDefault(p.item(),0);
                int ask=source.quote(p,here,false,0,0).unit(),bid=target.quote(p,there,true,0,0).unit();
                if(bid<=ask)continue;
                int unit=ask+(bid-ask)/2;
                lots=(int)Math.min(lots,buyer.cash/unit);
                while(lots>0){
                    int amount=unit*lots,tax=Guild.duty(amount,duty,target.merchantRepublic);
                    if(buyer.cash>=amount+tax){
                        int spread=lots*(bid-ask)-tax;
                        var r=new Route(source,target,p,lots,amount,tax,spread,distance);
                        if(spread>0&&r.better(best))best=r;
                        break;
                    }
                    lots--;
                }
            }
        }
        return best;
    }
    Set<Town> busy(){
        var result=new HashSet<Town>();
        for(var v:visits.values()){
            result.add(towns.get(v.trip.from));
            if(!v.returning)result.add(towns.get(v.trip.to));
        }
        for(var w:wagons){result.add(towns.get(w.from));result.add(towns.get(w.to));}
        return result;
    }
    boolean serving(int site){
        if(visits.containsKey(site))return true;
        for(var v:visits.values())if(!v.returning&&v.trip.to==site)return true;
        for(var w:wagons)if(w.from==site||w.to==site)return true;
        return false;
    }
    Wagon depart(Stockroom stock,Route route,long turn){
        if(route==null||serving(route.from.site)||serving(route.to.site)||wagons.size()>=24)return null;
        var seller=stock.shops.get(route.from.site);var buyer=stock.shops.get(route.to.site);
        int units=route.p.lot()*route.lots;
        if(units<1||units>64||seller.count(route.p.item())<units||
           buyer.room(route.p.item())<units||buyer.cash<route.price+route.tax)return null;
        if(route.from.merchant==null)route.from.merchant=UUID.randomUUID();
        if(route.from.porter==null)route.from.porter=UUID.randomUUID();
        var w=new Wagon();
        w.id=next++;w.start=turn;w.due=turn+route.from.transit(route.distance);
        w.from=route.from.site;w.to=route.to.site;w.seller=route.from.owner;w.buyer=route.to.owner;
        w.units=units;w.slot=route.p.slot();w.price=route.price;w.tax=route.tax;
        seller.goods.merge(route.p.item(),-units,Integer::sum);
        buyer.cash-=w.cost();
        wagons.add(w);stock.changed();return w;
    }
    boolean advance(Stockroom stock,Wagon w,long turn,boolean clear){
        if(!wagons.contains(w))return false;
        var seller=stock.shops.get(w.from);var buyer=stock.shops.get(w.to);
        String item=w.product().item();
        boolean seized=towns.get(w.from).owner!=w.seller||towns.get(w.to).owner!=w.buyer;
        if(!clear&&!seized&&++w.wait<Guild.MAX_WAIT){
            w.start++;w.due++;stock.changed();return false;
        }
        if(clear&&!seized&&w.wait>0){w.wait=0;stock.changed();}
        if(clear&&!seized&&turn<w.due)return false;
        boolean accepted=clear&&!seized&&buyer.room(item)>=w.units;
        if(!accepted){
            seller.goods.merge(item,w.units,Integer::sum);buyer.cash+=w.cost();returned++;
        }else{
            buyer.goods.merge(item,w.units,Integer::sum);seller.cash+=w.price;
            // The payee is the buyer's government. Provenance in an office
            // receipt always refers to the geographic catalogue, as with shop crates.
            stock.guild.assess(w.buyer,towns.get(w.from).origin,w.tax);delivered++;
        }
        wagons.remove(w);stock.changed();return accepted;
    }

    Dock order(Stockroom stock,Town t,long bay,Product p,int quantity,int price){
        if(quantity==0||Math.abs((long)quantity)>64||price<1||docks.containsKey(t.site))return null;
        var shop=stock.shops.get(t.site);
        var office=stock.guild.offices[t.owner];
        if(quantity>0){
            if(office.cash<price||shop.count(p.item())<quantity)return null;
            office.cash-=price;shop.goods.merge(p.item(),-quantity,Integer::sum);
        }else{
            if(shop.cash<price||shop.room(p.item())< -quantity)return null;
            shop.cash-=price;
        }
        var d=new Dock(next++,t.site,t.owner,bay,p.slot(),quantity,price);
        docks.put(t.site,d);stock.changed();return d;
    }
    boolean confirm(Stockroom stock,Dock d,long durable){
        if(Math.abs(durable)!=d.id||!docks.remove(d.site,d))return false;
        var shop=stock.shops.get(d.site);
        var office=stock.guild.offices[d.owner];
        boolean intoPublic=d.units>0,success=durable>0;
        if(intoPublic==success)shop.cash+=d.price;
        else office.cash+=d.price;
        if(intoPublic!=success)shop.goods.merge(BY_SLOT.get(d.slot).item(),Math.abs(d.units),Integer::sum);
        stock.changed();return true;
    }

    void validate(Stockroom stock,long clock){
        if(next<1||next==Long.MAX_VALUE||towns.size()>8192||wagons.size()>24||docks.size()>towns.size()||
            delivered<0||returned<0||losses<0)throw new IllegalStateException("Invalid trade network");
        var crew=new HashSet<UUID>();
        for(var e:towns.entrySet()){
            var t=e.getValue();
            if(t.site<0||t.site>LandGrid.LAST_SITE||e.getKey()!=t.site||t.industry==null||t.origin<0||t.origin>7||
               t.owner<0||t.owner>7||t.day< -1||t.day>t.workDay(clock)||t.hands<0||t.hands>32||
               Math.abs((long)t.x)>30000000||Math.abs((long)t.z)>30000000||
               t.merchant!=null&&!crew.add(t.merchant)||t.porter!=null&&!crew.add(t.porter)||
               !stock.shops.containsKey(t.site)||t.depth!=(t.industry==Industry.MINING?4800:1200)||
               t.quarry<0||t.quarried<0||t.quarry+t.quarried!=t.depth||t.grove<0||t.grove>96||
               t.logged<0||t.regrown<0||t.grove+t.logged!=96+t.regrown||t.river<0||t.river>120||
               t.fished<0||t.spawned<0||t.river+t.fished!=120+t.spawned||t.meals<0||t.worked<0)
                throw new IllegalStateException("Invalid market charter");
        }
        var ids=new HashSet<Long>();var busy=new HashSet<Integer>();
        for(var w:wagons){
            if(w.id<1||w.id>=next||!ids.add(w.id)||!busy.add(w.from)||!busy.add(w.to)||
                !towns.containsKey(w.from)||!towns.containsKey(w.to)||w.seller<0||w.seller>7||w.buyer<0||w.buyer>7||
                w.product()==null||w.units<1||w.units>64||w.units%w.product().lot()!=0||
                w.price<1||w.price>1000000||w.tax<0||w.tax>w.price||w.wait<0||w.wait>=Guild.MAX_WAIT||
                w.start<0||w.start>clock||w.due<=w.start||w.due-w.start>500000||
                !Float.isFinite(w.health)||w.health<=0||w.health>20||!Float.isFinite(w.helper)||w.helper<0||w.helper>20)throw new IllegalStateException("Invalid trade wagon");
        }
        if(visits.size()>towns.size()||lostUnits<0)throw new IllegalStateException("Invalid merchants");
        for(var e:visits.entrySet()){
            var v=e.getValue();var w=v.trip;
            var t=towns.get(w.from);
            if(e.getKey()!=w.from||!busy.add(w.from)||!v.returning&&!busy.add(w.to)||
                t==null||!towns.containsKey(w.to)||!ids.add(w.id)||w.id<1||w.id>=next||w.product()==null||
                w.units<1||w.units>64||w.seller<0||w.seller>7||w.buyer<0||w.buyer>7||
                w.start<0||w.due<=w.start||w.due>v.arrived||v.arrived>clock||v.until<v.arrived||v.home<=v.until)
                throw new IllegalStateException("Invalid visiting merchant");
            if(!v.returning){
                var shop=stock.traders.get(t.merchant);
                if(shop==null||shop.site!=w.to||!shop.post.equals(post(w.from,true))||shop.goods.size()!=1||
                    !shop.goods.containsKey(w.product().item())||shop.count(w.product().item())>w.units)
                    throw new IllegalStateException("Invalid consignment stock");
            }
        }
        for(var e:docks.entrySet()){
            var d=e.getValue();
            if(e.getKey()!=d.site||d.id<1||d.id>=next||!ids.add(d.id)||!towns.containsKey(d.site)||
               d.owner<0||d.owner>7||BY_SLOT.get(d.slot)==null||d.units==0||Math.abs((long)d.units)>64||
               d.price<1||d.price>1000000)throw new IllegalStateException("Invalid public order");
        }
    }
}
