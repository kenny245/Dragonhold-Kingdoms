package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expanse.Stores;

/**
 * A location is a real public storage block. The first location holds the
 * unallocated part of the existing treasury. A branch's earmarked goods are
 * part of that same total. Raw materials have no equivalent treasury entry.
 * No second balance in a block entity or unloaded chunk can be spent.
 */
final class Warehouse {
    static final int BREAD=1,WOOD=2,ROCK=3,WHEAT=5,SEED=6,CARROT=7,POTATO=8,
        BEET=9,BEET_SEED=10,PUMPKIN=11,MELON=12,CANE=13,BERRY=14,GOODS=15;
    static final int[] BAYS={BREAD,WOOD,ROCK,WHEAT,SEED,CARROT,POTATO,BEET,BEET_SEED,PUMPKIN,MELON,CANE,BERRY};
    static final String[] LABEL={"","面包","木材","石料","","小麦","麦种","胡萝卜","马铃薯","甜菜","甜菜种子","南瓜","西瓜片","甘蔗","甜浆果"};
    static int capacity(int id){return id<=SEED?384:192;}
    static final class Bay {
        long at;
        int site;
        int[] bins=new int[GOODS];
        boolean broken;
        // Frozen units are evidence on a closed bay. They never re-enter live bins.
        int[] custody;
        Bay(){}
        Bay(int site,long at){this.site=site;this.at=at;}
    }
    final List<Bay> bays=new ArrayList<>();
    final Set<Long> mills=new LinkedHashSet<>();
    final Set<Long> endowed=new LinkedHashSet<>();
    int opening=-1;
    /** One named serving station may receive one share of the existing
     * balance. An intact unloaded or retired address never gets it again. */
    int allot(Stores owner,Bay bay,int share){
        if(share<1||share>80||!bays.contains(bay)||bay.broken||!endowed.add(bay.at))return 0;
        if(opening<0)opening=Math.min(80,owner.grain);
        var source=primary();
        if(source==bay||owner.pendingAt(source.at))return 0;
        int n=Math.min(share*opening/80,Math.min(owner.grain,at(owner,source,BREAD)));
        if(n<=0)return 0;
        bay.bins[BREAD]+=n;
        return n;
    }
    Bay find(long pos){
        for(var b:bays)if(b.at==pos)return b;
        return null;
    }
    Bay add(int site,long pos){
        if(bays.size()>=96||find(pos)!=null)return null;
        var bay=new Bay(site,pos);bays.add(bay);return bay;
    }
    Bay primary(){
        for(var b:bays)if(!b.broken)return b;
        return null;
    }
    int at(Stores owner,Bay bay,int item){
        if(bay.broken)return 0;
        if(item>ROCK||bay!=primary())return bay.bins[item];
        int count=owner.physical(item);
        for(var b:bays)if(b!=bay)count-=b.bins[item];
        return count;
    }
    int available(Stores owner,Bay bay,int item){
        int n=at(owner,bay,item);
        if(item>ROCK)return n;
        return Math.max(0,Math.min(owner.amount(item),n-owner.bound(bay.at,item)));
    }
    /** Public duty rations are district-local, never a debit from whatever
     * treasury happens to be closest. available() protects every pledge. */
    boolean dutyRation(Stores owner,int site,java.util.function.Predicate<Bay> usable,String reason){
        Bay best=null;int stock=0;
        for(var bay:bays)if(!bay.broken&&bay.site==site){
            int n=available(owner,bay,BREAD);
            if(n>stock&&usable.test(bay)){best=bay;stock=n;}
        }
        return best!=null&&take(owner,best,BREAD,1,reason,false)==1;
    }
    int room(Stores owner,Bay bay,int item){
        if(bay.broken||item==4||!bays.contains(bay))return 0;
        return item<=ROCK?owner.room(item):capacity(item)-bay.bins[item];
    }
    void collected(Bay source,int[] units){
        if(source!=primary())for(int i=BREAD;i<=ROCK;i++)source.bins[i]-=units[i-1];
    }
    int put(Stores owner,Bay bay,int item,int count,String reason){
        int n=Math.min(room(owner,bay,item),count);
        if(n<=0||reason==null||reason.isBlank())return 0;
        if(item<=ROCK){
            n=owner.accept(item,n,reason);
            if(bay!=primary())bay.bins[item]+=n;
        }else{
            bay.bins[item]+=n;
            owner.record(reason+" "+LABEL[item]+" +"+n);
        }
        return n;
    }
    /** Caller already validated distance and ownership. Forced withdrawals
     * invalidate any order whose held units can no longer be guaranteed. */
    int take(Stores owner,Bay bay,int item,int count,String reason,boolean force){
        if(count<=0||bay.broken||item==4||!bays.contains(bay)||reason==null||reason.isBlank())return 0;
        int n=Math.min(count,at(owner,bay,item));
        if(force&&item<=ROCK&&n>0)owner.revoke(bay.at,item,n,at(owner,bay,item)-n);
        n=Math.min(n,available(owner,bay,item));
        if(n<=0)return 0;
        if(item>ROCK||bay!=primary())bay.bins[item]-=n;
        if(item<=ROCK)owner.spend(item,n,reason);
        else owner.record(reason+" "+LABEL[item]+" -"+n);
        return n;
    }
    /** General levies draw the principal balance first. Reconcile only
     * the remainder with branch allocations. */
    void reconcile(Stores owner,int item){
        if(bays.size()<2||item>ROCK)return;
        var main=primary();
        if(main==null)return;
        int excess=owner.bound(main.at,item)-at(owner,main,item);
        for(int i=bays.size()-1;i>=0&&excess>0;i--){
            var b=bays.get(i);
            int free=Math.max(0,b.bins[item]-owner.bound(b.at,item));
            int n=Math.min(free,excess);
            b.bins[item]-=n;excess-=n;
        }
    }
    void isolate(Stores owner,Bay b,long receipt){
        if(b.broken)return;
        b.custody=close(owner,b,"封存 #"+receipt);
    }
    int[] destroy(Stores owner,Bay b){return close(owner,b,"仓毁");}
    private int[] close(Stores owner,Bay b,String reason){
        int[] dropped=new int[GOODS];
        if(!bays.contains(b)||b.broken)return dropped;
        for(int i:BAYS)dropped[i]=take(owner,b,i,at(owner,b,i),reason,true);
        b.broken=true;
        var replacement=primary();
        if(replacement!=null)for(int i=BREAD;i<=ROCK;i++)replacement.bins[i]=0;
        owner.record("关仓 "+b.at);
        return dropped;
    }
    boolean valid(Stores owner){
        if(bays==null||bays.size()>96||mills==null||mills.size()>96||endowed==null||endowed.size()>96||
            opening< -1||opening>80)return false;
        Set<Long> occupied=new HashSet<>();
        for(var bay:bays){
            if(bay==null||!occupied.add(bay.at)||bay.site<0||bay.site>Justice.LAST_SITE||bay.bins==null||
                bay.bins.length!=GOODS||bay.bins[0]!=0||bay.bins[4]!=0)return false;
            var locked=bay.custody;
            if(locked!=null&&(!bay.broken||locked.length!=GOODS||locked[0]!=0||locked[4]!=0))return false;
            for(int item:BAYS){
                if(locked!=null&&(locked[item]<0||locked[item]>capacity(item)))return false;
                int n=bay.bins[item];
                if(n<0||n>capacity(item)||bay.broken&&n!=0)return false;
            }
        }
        var root=primary();
        if(root!=null)for(int i=BREAD;i<=ROCK;i++)if(root.bins[i]!=0||at(owner,root,i)<0)return false;
        return true;
    }
}
