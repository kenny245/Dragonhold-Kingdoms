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
            if(site<0||site>255||stall<PERSONAL||(stall==PERSONAL)!=(keeper!=null)||id==null||id.length()>48)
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
    // Quotas belong to the keeper, but the actual merchandise and till
    // remain at the selling post. This table is never reset by a new term.
    static final int CAPACITY=4096;
    static final class Shop {
        final int origin;
        long cash,received;
        int lastBread;
        final Map<String,Integer> goods=new LinkedHashMap<>();
        Shop(int origin,long cash){this.origin=origin;this.cash=cash;}
        int count(String item){return goods.getOrDefault(item,0);}
    }
    final Map<Integer,Shop> shops=new LinkedHashMap<>();
    final long[] duties=new long[11]; // copper held by collecting authority, not spending gold
    private final Map<Key,Bin> bins=new LinkedHashMap<>();
    /** This is a finite founding manifest, fixed before any stock request.
     * Replacements inherit the same shop. Neither opening a desk nor moving
     * a proprietor can create articles. New frontier posts draw from here. */
    void opening(){
        if(!shops.isEmpty())throw new IllegalStateException("Market already endowed");
        for(int h=0;h<=10;h++)for(int type=0;type<(h>0&&h<=7?3:1);type++){
            var shop=new Shop(h,type==0?2400:600);
            for(var line:Goods.lines(h))if(line.kind()==Kind.BUY){
                int lots=type==0?line.limit():Math.min(3,line.limit());
                shop.goods.put(line.item(),line.count()*lots);
            }
            shops.put(h*3+type,shop);
        }
        revision++;
    }
    /** Migrate only sale balances recorded on the previous shelf. Quotas
     * for services, bids and orders are neither items nor cash on hand. */
    void inherit(){
        for(var entry:bins.entrySet()){
            var key=entry.getKey();var bin=entry.getValue();
            var line=Goods.get(bin.origin,key.id);
            var shop=shops.computeIfAbsent(key.site,k->new Shop(bin.origin,0));
            if(line.kind()==Kind.BUY){
                int count=bin.left*line.count();
                shop.goods.merge(line.item(),count,Math::addExact);
            }
        }
        revision++;
    }
    boolean found(int site,int origin){
        if(site<128||site>255||shops.containsKey(site)||origin<0||origin>=8)return false;
        var parent=shops.get(origin*3);
        if(parent==null)return false;
        var shop=new Shop(origin,Math.min(parent.cash,160));
        parent.cash-=shop.cash;
        for(var line:Goods.lines(origin))if(line.kind()==Kind.BUY){
            int before=parent.count(line.item());
            int n=before>=line.count()*2?line.count():0;
            if(n>0){parent.goods.put(line.item(),before-n);shop.goods.put(line.item(),n);}
        }
        shops.put(site,shop);revision++;return true;
    }
    int count(int site,String item){
        var shop=shops.get(site);return shop==null?0:shop.count(item);
    }
    int supply(int site,String item,int offered){
        var shop=shops.get(site);
        if(offered<1||shop==null)return 0;
        int units=Math.min(offered,CAPACITY-shop.count(item));
        if(units<=0)return 0;
        shop.goods.merge(item,units,Math::addExact);revision++;
        return units;
    }
    int sellable(int site,Line line,int limit,int unit){
        if(line.kind()==Kind.CHANGE)return limit;
        var shop=shops.get(site);
        if(shop==null)return line.kind()==Kind.BUY||line.bid()?0:limit;
        if(line.kind()==Kind.BUY)return Math.min(limit,shop.count(line.item())/line.count());
        if(line.bid()){
            int room=Math.max(0,CAPACITY-shop.count(line.item()))/line.count();
            return (int)Math.min(Math.min(room,limit),shop.cash/Math.max(1,unit));
        }
        return limit;
    }
    boolean covers(int site,Line line,int lots,int debit,int tax){
        if(line.kind()==Kind.CHANGE)return debit==0&&tax==0;
        var shop=shops.get(site);
        if(shop==null)return false;
        int n=line.units(lots);
        if(line.bid())return debit<0&&tax==0&&shop.cash>=-(long)debit&&shop.count(line.item())<=CAPACITY-n;
        return debit>=tax&&tax>=0&&(line.kind()!=Kind.BUY||shop.count(line.item())>=n);
    }
    void settle(int site,int owner,Line line,int lots,int debit,int tax){
        if(!covers(site,line,lots,debit,tax))throw new IllegalStateException("Unfunded market transfer");
        if(line.kind()==Kind.CHANGE)return;
        var shop=shops.get(site);
        if(line.kind()==Kind.BUY||line.bid())
            shop.goods.merge(line.item(),(line.bid()?1:-1)*line.units(lots),Math::addExact);
        shop.cash=Math.addExact(shop.cash,(long)debit-tax);
        duties[owner]=Math.addExact(duties[owner],tax);
        revision++;
    }
    private long revision;
    long revision(){return revision;}
    Map<Key,Bin> entries(){return Collections.unmodifiableMap(bins);}
    void store(Shelf shelf){
        if(!shelf.line().limited())throw new IllegalArgumentException("Exchange has no inventory");
        if(!bins.containsKey(shelf.key)&&bins.size()>=MAX_BINS)throw new IllegalStateException("Stock capacity");
        bins.put(shelf.key,shelf.bin);revision++;
    }
    /** Distance in blocks. Allow a sustained two blocks/second (up to
     * 120 per watch), then double travel time and add loading/wayfinding. */
    static long term(int distance){
        if(distance<0)throw new IllegalArgumentException("Distance");
        long travel=((long)distance+119)/120;
        return Math.max(120,2*travel+40);
    }
    Shelf quote(int site,int stall,UUID keeper,int origin,Line line,long turn,boolean shortage,int distance){
        if(turn<0||turn>=Long.MAX_VALUE/2||stall<0||line!=Goods.get(origin,line.id()))throw new IllegalArgumentException("Quote inputs");
        Key old=legacy(site,stall,line);
        Key key=line.kind()==Kind.ORDER?old:new Key(site,PERSONAL,line.id(),keeper);
        // A keeper's first sale inherits the old remainder at this desk. Never
        // debit that shared snapshot again. The same keeper cannot reset by moving.
        Bin bin=bins.get(key);
        if(bin==null&&key.keeper!=null)bin=bins.get(old);
        if(bin!=null&&bin.origin!=origin)throw new IllegalStateException("Merchandise origin changed");
        if(bin!=null&&turn<bin.due)return new Shelf(key,bin);
        if(line.kind()==Kind.ORDER){
            var fresh=new Shelf(key,new Bin(origin,line.limit(),turn,Math.addExact(turn,term(distance)),shortage));
            // A published order fixes both terms and expiry on observation.
            // Quoting never consumes any of its independent budget.
            store(fresh);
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
