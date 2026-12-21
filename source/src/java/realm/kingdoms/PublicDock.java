package realm.kingdoms;

import static realm.kingdoms.Warehouse.*;

/** Deliver only to a matching address, count accepted units and preserve
 * outstanding contracts as well as the public emergency floor. */
final class PublicDock implements Cooperative.Dock {
    static final int FLOOR=12;
    private final int site;
    private final Expanse.Stores store;
    private final Warehouse stock;
    private int remaining;
    PublicDock(Expanse.Stores store,int site,int residents,boolean sealed){
        this.site=site;this.store=store;stock=store.warehouse;
        remaining=sealed?0:Math.max(1,residents/20);
    }
    @Override public int deliver(int item,int count){
        if(count<=0||item<BREAD||item>ROCK)return 0;
        int total=0;
        for(var bay:stock.bays)if(!bay.broken&&bay.site==site){
            total+=stock.put(store,bay,item,count-total,"合作社交仓");
            if(total==count)break;
        }
        return total;
    }
    @Override public int replenish(int amount,int people){
        int limit=Math.min(amount,store.grain-Math.max(24,people));
        return limit<=0?0:take(limit,"实交面包分拨");
    }
    @Override public int emergency(int count){
        int limit=Math.min(count,Math.min(remaining,store.grain-FLOOR));
        if(limit<=0)return 0;
        int total=take(limit,"家庭救济");remaining-=total;return total;
    }
    private int take(int limit,String reason){
        int total=0;
        for(var bay:stock.bays)if(!bay.broken&&bay.site==site){
            total+=stock.take(store,bay,BREAD,limit-total,reason,false);
            if(total==limit)break;
        }
        return total;
    }
}
