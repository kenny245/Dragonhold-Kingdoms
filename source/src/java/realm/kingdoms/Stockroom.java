package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Goods.*;

/** Only touched stock and actually issued public orders need storage.
 * No task is queued per settlement or for a period missed while away. */
final class Stockroom {
    static final int PERIOD=20,MAX_BINS=8192,SHARED=-1,PERSONAL=-2;
    // V1–3 used a stall number for retail and -1 for all bids. V4 keeps those
    // entries readable, but keys new private trades by the keeper's full UUID.
    record Key(int site,int stall,String id,UUID keeper){
        Key(int site,int stall,String id){this(site,stall,id,null);}
        Key {
            if(site<0||site>LandGrid.LAST_SITE||stall<PERSONAL||(stall==PERSONAL)!=(keeper!=null)||id==null||id.length()>48)
                throw new IllegalArgumentException("Invalid stock key");
        }
    }
    static Key legacy(int site,int stall,Line line){
        return new Key(site,line.bid()?SHARED:stall,line.id());
    }
    record Bin(int origin,int left,long opened,long due,boolean shortage){
        Bin {
            if(origin<0||origin>10||left<0||left>MAX_LOTS||opened<0||opened>=due||due>Long.MAX_VALUE/2)
                throw new IllegalArgumentException("Invalid stock");
        }
        Bin take(int lots){
            if(lots<1||lots>left)throw new IllegalArgumentException("Unavailable lot");
            return new Bin(origin,left-lots,opened,due,shortage);
        }
    }
    record Shelf(Key key,Bin bin){
        Line line(){return Objects.requireNonNull(Goods.get(bin.origin,key.id));}
        Shelf {
            Line line=Goods.get(bin.origin,key.id);
            if(line==null||line.limit()<bin.left||
                (key.keeper==null?line.bid()!=(key.stall==SHARED):line.kind()==Kind.ORDER)||
                line.kind()==Kind.ORDER&&key.site!=3*bin.origin||
                line.kind()!=Kind.ORDER&&(bin.opened%PERIOD!=0||bin.due-bin.opened!=PERIOD))
                throw new IllegalArgumentException("Inconsistent stock key");
        }
        Shelf take(int lots){return new Shelf(key,bin.take(lots));}
    }
    /** An authorised keeper owns one till and one stock of goods, even
     * away from the original desk. Only a public order uses the site till.
     * Initial allocations leave finite regional stores, never a quote. */
    static final int CAPACITY=4096,STAKE=480;
    static final class Shop {
        final int origin;
        long cash,received;
        int lastBread;
        int site=-1,owner,services,stall;
        boolean established,stocked;
        Guild.Batch work;
        Guild.Crate crate;
        String post="";
        final Map<String,Integer> goods=new LinkedHashMap<>();
        Shop(int origin,long cash){this.origin=owner=origin;this.cash=cash;}
        int count(String item){return goods.getOrDefault(item,0);}
        // Leave space for goods already paid for and for returning unfinished inputs.
        int room(String item){
            int inbound=crate!=null&&crate.item().equals(item)?crate.units():0;
            int held=work==null?0:work.recipe().inputs().getOrDefault(item,0);
            return Math.max(0,CAPACITY-count(item)-inbound-held);
        }
    }
    final Map<Integer,Shop> shops=new LinkedHashMap<>(),grants=new LinkedHashMap<>();
    final Map<UUID,Shop> traders=new LinkedHashMap<>();
    final Map<UUID,String> retired=new LinkedHashMap<>();
    private final Map<UUID,Map<String,Bin>> personal=new HashMap<>();
    private final Map<String,UUID> posts=new HashMap<>();
    final long[] duties=new long[11];
    final Guild guild=new Guild(this);
    private final Map<Key,Bin> bins=new LinkedHashMap<>();
    /** The per-origin founding allocation exists before the first offer.
     * A charter may draw only the goods actually sold by this profession. */
    void opening(){
        if(!grants.isEmpty())throw new IllegalStateException("Market already endowed");
        for(int h=0;h<=10;h++){
            int posts=h==0?160:h<=7?96:32;
            var store=new Shop(h,(long)posts*STAKE);
            for(var line:Goods.lines(h))if(line.kind()==Kind.BUY)
                store.goods.put(line.item(),posts*line.limit()*line.count());
            grants.put(h,store);
            // The public desk funds orders only. Private bids never draw here.
            shops.putIfAbsent(h*3,new Shop(h,2400));
        }
        revision++;
    }
    void inherit(){
        boolean pooled=!shops.isEmpty();
        opening();
        for(var entry:bins.entrySet()){
            var key=entry.getKey();var bin=entry.getValue();
            var line=Goods.get(bin.origin,key.id);
            var shop=key.keeper==null?shops.computeIfAbsent(key.site,k->new Shop(bin.origin,0)):
                traders.computeIfAbsent(key.keeper,k->new Shop(bin.origin,0));
            if(line.kind()==Kind.BUY){
                // Keep explicit zeroes. No untouched line, service or bid
                // constitutes a second surviving stack of this merchandise.
                int n=bin.left*line.count();
                if(pooled&&key.keeper!=null){
                    var prior=shops.get(key.site);
                    n=prior==null?0:Math.min(n,prior.count(line.item()));
                    if(n>0)prior.goods.put(line.item(),prior.count(line.item())-n);
                }
                shop.goods.merge(line.item(),n,Math::min);
            }
        }
        revision++;
    }
    void readKeeper(UUID id,Shop shop){
        if(traders.putIfAbsent(id,shop)!=null||!shop.post.isEmpty()&&posts.putIfAbsent(shop.post,id)!=null)
            throw new IllegalStateException("Duplicate shop identity");
    }
    private void transfer(UUID prior,UUID keeper,Shop shop){
        retired.put(prior,shop.post);traders.remove(prior);traders.put(keeper,shop);
        var quota=personal.remove(prior);if(quota!=null)personal.put(keeper,quota);
        posts.put(shop.post,keeper);
        var moved=new LinkedHashMap<Key,Bin>();
        for(var it=bins.entrySet().iterator();it.hasNext();){
            var entry=it.next();var key=entry.getKey();
            if(!prior.equals(key.keeper))continue;
            moved.put(new Key(key.site,PERSONAL,key.id,keeper),entry.getValue());
            it.remove();
        }
        bins.putAll(moved);revision++;
    }
    UUID operator(String post){return posts.get(post);}
    UUID destination(UUID original){
        String former=retired.get(original);
        return former==null?original:operator(former);
    }
    boolean admit(UUID id,String post,int site,int stall,int origin,int services){
        if(id==null||retired.containsKey(id)||post==null||post.isBlank()||post.length()>256||
                origin<0||origin>=11||site<0||site>LandGrid.LAST_SITE||stall<0||services<1||services>Goods.ALL)return false;
        var existing=traders.get(id);
        UUID prior=posts.get(post);
        if(prior!=null&&!prior.equals(id)){
            if(existing!=null||retired.size()>=MAX_BINS)return false;
            transfer(prior,id,traders.get(prior));return true;
        }
        var shop=existing;
        if(shop==null){
            if(traders.size()>=MAX_BINS)return false;
            shop=new Shop(origin,0);traders.put(id,shop);
        }
        var pool=grants.get(origin);
        boolean founder=!post.startsWith("child/")&&!post.startsWith("caravan/")&&pool!=null;
        if(shop.post.isEmpty()){
            shop.post=post;posts.put(post,id);shop.site=site;shop.services=services;shop.stall=stall;
            if(founder){
                long allotment=Math.min(pool.cash,STAKE);
                pool.cash-=allotment;shop.cash+=allotment;
            }
            revision++;
        }
        if(!founder||shop.post.startsWith("child/"))return true;
        for(var line:Goods.lines(origin)){
            if(line.kind()!=Kind.BUY||!Goods.offered(line,services,site,origin)||shop.goods.containsKey(line.item()))continue;
            int count=line.limit()*line.count();
            var old=bins.get(legacy(site,stall,line));
            if(old!=null)count=Math.min(count,old.left*line.count());
            var legacy=old==null?null:shops.get(site);
            boolean unclaimed=legacy!=null&&legacy.goods.containsKey(line.item());
            var source=unclaimed?legacy:pool;
            int sold=Math.min(source.count(line.item()),count);
            if(unclaimed&&source.count(line.item())==sold)source.goods.remove(line.item());
            else if(sold>0)source.goods.put(line.item(),source.count(line.item())-sold);
            shop.goods.put(line.item(),sold);revision++;
        }
        return true;
    }
    Shop holder(int site,UUID person){return person==null?shops.get(site):traders.get(person);}
    int count(int site,UUID person,String item){
        var shop=holder(site,person);return shop==null?0:shop.count(item);
    }
    int supply(UUID person,String item,int offered){
        var shop=traders.get(person);
        if(offered<1||shop==null)return 0;
        int units=Math.min(offered,shop.room(item));
        if(units<=0)return 0;
        shop.goods.merge(item,units,Math::addExact);revision++;
        return units;
    }
    int sellable(Key key,Line line,int limit,int unit){
        if(line.kind()==Kind.CHANGE)return limit;
        var shop=holder(key.site,key.keeper);
        if(shop==null)return 0;
        if(line.kind()==Kind.BUY)return Math.min(limit,shop.count(line.item())/line.count());
        if(line.bid()){
            int room=shop.room(line.item())/line.count();
            return (int)Math.min(Math.min(room,limit),shop.cash/Math.max(1,unit));
        }
        return limit;
    }
    boolean covers(Key key,Line line,int lots,int debit,int tax){
        if(line.kind()==Kind.CHANGE)return debit==0&&tax==0;
        var shop=holder(key.site,key.keeper);
        if(shop==null)return false;
        int n=line.units(lots);
        if(line.bid())return debit<0&&tax==0&&shop.cash>=-(long)debit&&shop.room(line.item())>=n;
        return debit>=tax&&tax>=0&&(line.kind()!=Kind.BUY||shop.count(line.item())>=n);
    }
    void settle(Key key,int owner,Line line,int lots,int debit,int tax){
        if(!covers(key,line,lots,debit,tax))throw new IllegalStateException("Unfunded market transfer");
        if(line.kind()==Kind.CHANGE)return;
        var shop=holder(key.site,key.keeper);
        if(line.kind()==Kind.BUY||line.bid())
            shop.goods.merge(line.item(),(line.bid()?1:-1)*line.units(lots),Math::addExact);
        shop.cash=Math.addExact(shop.cash,(long)debit-tax);
        guild.assess(owner,shop.origin,tax);
        revision++;
    }
    private long revision;
    long revision(){return revision;}
    void changed(){revision++;}
    Map<Key,Bin> entries(){return Collections.unmodifiableMap(bins);}
    // Only new regional lines refill completely at the end of one period.
    // Legacy orders and partial refills retain their exact, longer-lived bins.
    void expireRegional(long turn){
        for(var it=bins.entrySet().iterator();it.hasNext();){
            var e=it.next();var key=e.getKey();var bin=e.getValue();
            if(bin.due>turn||key.keeper==null||!MarketGoods.LINES.containsKey(key.id))continue;
            var byKeeper=personal.get(key.keeper);
            if(byKeeper!=null)byKeeper.remove(bin.origin+"/"+key.id,bin);
            it.remove();revision++;
        }
    }
    void store(Shelf shelf){
        if(!shelf.line().limited())throw new IllegalArgumentException("Exchange has no inventory");
        if(!bins.containsKey(shelf.key)&&bins.size()>=MAX_BINS)throw new IllegalStateException("Stock capacity");
        bins.put(shelf.key,shelf.bin);
        if(shelf.key.keeper!=null)personal.computeIfAbsent(shelf.key.keeper,k->new HashMap<>())
            .merge(shelf.bin.origin+"/"+shelf.key.id,shelf.bin,(a,b)->
                a.opened>b.opened||a.opened==b.opened&&a.left<b.left?a:b);
        revision++;
    }
    /** Distance in blocks. Allow a sustained two blocks/second (up to
     * 120 per watch), then double travel time and add loading/wayfinding. */
    static long term(int distance){
        if(distance<0)throw new IllegalArgumentException("Distance");
        long travel=((long)distance+119)/120;
        return Math.max(120,2*travel+40);
    }
    // Convert the unexpired predecessor by actual items. Never mutate the
    // archived key: a prepared legacy sale must still settle on that shelf.
    private Bin carry(int site,int stall,UUID keeper,int origin,Line line,long turn){
        var old=Goods.predecessor(origin,line);
        if(old==null||keeper==null)return null;
        var prior=personal.getOrDefault(keeper,Map.of()).get(origin+"/"+old.id());
        if(prior==null)prior=bins.get(legacy(site,stall,old));
        if(prior==null||prior.origin!=origin||turn>=prior.due)return null;
        int left=Math.min(line.limit(),prior.left*old.count()/line.count());
        return new Bin(origin,left,prior.opened,prior.due,prior.shortage);
    }
    int allowance(Shelf shelf,int stall,int limit,long turn){
        var key=shelf.key;var line=shelf.line();
        var shop=traders.get(key.keeper);
        if(shop!=null&&shop.post.startsWith("caravan/"))return shelf.bin.left;
        var prior=carry(key.site,stall,key.keeper,shelf.bin.origin,line,turn);
        int start=prior==null?line.limit():prior.left;
        return Math.min(shelf.bin.left,Math.max(0,limit-(start-shelf.bin.left)));
    }
    Shelf quote(int site,int stall,UUID keeper,int origin,Line line,long turn,boolean shortage,int distance){
        var shelf=project(site,stall,keeper,origin,line,turn,shortage,distance);
        if(line.kind()==Kind.ORDER&&shelf.bin()!=bins.get(shelf.key()))store(shelf);
        return shelf;
    }
    // Pure projection for signs and reports. Only a real quotation can publish an order.
    Shelf project(int site,int stall,UUID keeper,int origin,Line line,long turn,boolean shortage,int distance){
        if(turn<0||turn>=Long.MAX_VALUE/2||stall<0||line!=Goods.get(origin,line.id()))throw new IllegalArgumentException("Quote inputs");
        Key old=legacy(site,stall,line);
        Key key=line.kind()==Kind.ORDER?old:new Key(site,PERSONAL,line.id(),keeper);
        var shop=traders.get(keeper);
        if(shop!=null&&shop.post.startsWith("caravan/")&&MarketGoods.product(line)!=null){
            // The visit owns one physical consignment, never a cross-trip
            // household quota. Closing it empties the till and the shelf.
            long start=turn-turn%PERIOD;
            int n=shop.site==site&&line.kind()==Kind.BUY?Math.min(line.limit(),shop.count(line.item())/line.count()):0;
            return new Shelf(key,new Bin(origin,n,start,start+PERIOD,shortage));
        }
        // A keeper's first sale inherits the old remainder at this desk. Never
        // debit that shared snapshot again. The same keeper cannot reset by moving.
        Bin bin=key.keeper==null?bins.get(key):personal.getOrDefault(key.keeper,Map.of()).get(origin+"/"+key.id);
        if(bin==null&&key.keeper!=null)bin=bins.get(old);
        var prior=carry(site,stall,keeper,origin,line,turn);
        if(prior!=null&&(bin==null||turn>=bin.due||bin.left>prior.left))bin=prior;
        if(bin!=null&&bin.origin!=origin)throw new IllegalStateException("Merchandise origin changed");
        if(bin!=null&&turn<bin.due){
            if(line.kind()==Kind.BUY&&line.food()&&bin.shortage!=shortage)
                bin=new Bin(origin,bin.left,bin.opened,bin.due,shortage);
            return new Shelf(key,bin);
        }
        if(line.kind()==Kind.ORDER){
            var fresh=new Shelf(key,new Bin(origin,line.limit(),turn,Math.addExact(turn,term(distance)),shortage));
            // A published order fixes both terms and expiry on observation.
            // Quoting never consumes any of its independent budget.
            return fresh;
        }
        long start=turn-turn%PERIOD;
        int count=line.limit();
        if(bin!=null){
            long steps=Math.min(line.limit(),(start-bin.opened)/PERIOD);
            count=(int)Math.min(line.limit(),bin.left+steps*line.refill());
        }
        return new Shelf(key,new Bin(origin,count,start,start+PERIOD,shortage));
    }
}
