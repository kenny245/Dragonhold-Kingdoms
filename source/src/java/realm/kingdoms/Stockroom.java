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
    private final Map<Key,Bin> bins=new LinkedHashMap<>();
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
