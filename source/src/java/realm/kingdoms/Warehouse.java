package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expanse.Stores;

/**
 * A location is a real public storage block. The first principal location
 * holds the unallocated treasury. A branch's earmarked goods are
 * part of that same total. Raw materials have no equivalent treasury entry.
 * No second balance in a block entity or unloaded chunk can be spent.
 */
final class Warehouse {
    static final int BREAD=1,WOOD=2,ROCK=3,WHEAT=5,SEED=6,CARROT=7,POTATO=8,
        BEET=9,BEET_SEED=10,PUMPKIN=11,MELON=12,CANE=13,BERRY=14,GOODS=15;
    // The first 15 entries are also carried by old farm and Army receipts.
    // New public stock is sparse, indexed by permanent goods.json numbers.
    static final int SLOTS=128;
    static final int[] BAYS={BREAD,WOOD,ROCK,WHEAT,SEED,CARROT,POTATO,BEET,BEET_SEED,PUMPKIN,MELON,CANE,BERRY};
    static final String[] LABEL={"","面包","木材","石料","","小麦","麦种","胡萝卜","马铃薯","甜菜","甜菜种子","南瓜","西瓜片","甘蔗","甜浆果"};
    static int capacity(int id){return id<=SEED?384:192;}
    static final class Bay {
        long at;
        int site;
        int[] bins=new int[GOODS];
        final Map<Integer,Integer> merchandise=new LinkedHashMap<>();
        int raw(int id){return id<GOODS?bins[id]:merchandise.getOrDefault(id,0);}
        void set(int id,int n){
            if(id<GOODS)bins[id]=n;
            else if(n==0)merchandise.remove(id);
            else merchandise.put(id,n);
        }
        boolean broken,seized,branch;
        Long disputed; // Absent from healthy bays. Receipt id. A change of flag cannot resolve a player-side dispute.
        // Only for proven receipts replayed against a pre-handover principal.
        transient int[] replayed;
        void replay(int kind,int delta){
            if(replayed==null)replayed=new int[ROCK+1];
            replayed[kind]=Math.max(0,replayed[kind]+delta);
        }
        void separate(Stores owner){
            for(int k=BREAD;k<=ROCK;k++)bins[k]=owner.bound(at,k)+(replayed==null?0:replayed[k]);
            replayed=null;branch=true;
        }
        boolean locked(){return seized||disputed!=null;}
        boolean closed(){return broken||locked();}
        // Frozen units are evidence on a closed bay. They never re-enter live bins.
        int[] custody;
        Bay(){}
        Bay(int site,long at){this.site=site;this.at=at;}
    }
    // A pending donation occupies space, but only its sender can take it back.
    // Its receipt and the public bins are saved in the same frontier snapshot.
    record Parcel(long id,long bay,UUID sender,int kind,int count){}
    final List<Parcel> inbox=new ArrayList<>();
    int incoming(int kind){
        if(kind>ROCK||inbox.isEmpty())return 0;
        int n=0;
        for(var lot:inbox)if(lot.kind==kind)n+=lot.count;
        return n;
    }
    int waiting(Bay bay,int kind,UUID sender){
        if(inbox.isEmpty())return 0;
        int n=0;
        for(var lot:inbox)if(lot.bay==bay.at&&lot.kind==kind&&(sender==null||sender.equals(lot.sender)))n+=lot.count;
        return n;
    }
    void stage(Stores owner,Bay bay,UUID sender,long id,int kind,int delta){
        if(id<=0||sender==null||delta==0||bay.closed()||!bays.contains(bay)||
            delta>room(owner,bay,kind)||-delta>waiting(bay,kind,sender))throw new IllegalStateException("Invalid deposit");
        int units=delta;
        if(delta>0)inbox.add(new Parcel(id,bay.at,sender,kind,delta));
        else for(var it=inbox.listIterator();it.hasNext()&&delta<0;){
            var lot=it.next();
            if(lot.bay!=bay.at||lot.kind!=kind||!sender.equals(lot.sender))continue;
            if(lot.count+delta>0)it.set(new Parcel(lot.id,lot.bay,sender,kind,lot.count+delta));
            else it.remove();
            delta+=lot.count;
        }
        owner.record("#"+id+" @"+bay.at+" "+label(kind)+" "+(units>0?"… +":"↩ ")+units);
    }
    boolean release(Stores owner,Map<UUID,Long> confirmed){
        return release(owner,confirmed,false);
    }
    boolean release(Stores owner,Map<UUID,Long> confirmed,boolean replay){
        boolean changed=false;
        for(var it=inbox.iterator();it.hasNext();){
            var lot=it.next();
            if(confirmed.getOrDefault(lot.sender,0L)<lot.id)continue;
            var bay=find(lot.bay);
            // A destroyed depot cannot spawn an unverified stack. Preserve the
            // receipt until the surviving network has room for the shipment.
            if(bay.locked())continue;
            if(bay.closed()){
                bay=null;
                for(var candidate:bays)if(!candidate.closed()&&(lot.kind<=ROCK||room(owner,candidate,lot.kind)>=lot.count)){
                    bay=candidate;break;
                }
                if(bay==null)continue;
            }
            it.remove();
            if(put(owner,bay,lot.kind,lot.count,"#"+lot.id+" @"+lot.bay)!=lot.count)
                throw new IllegalStateException("Missing space for confirmed deposit");
            if(replay&&lot.kind<=ROCK&&bay==primary())bay.replay(lot.kind,lot.count);
            changed=true;
        }
        return changed;
    }
    final List<Bay> bays=new ArrayList<>();
    final Set<Long> mills=new LinkedHashSet<>();
    final Set<Long> endowed=new LinkedHashSet<>();
    int opening=-1;
    // A dissolved crown retains its original accounts, warehouse addresses
    // and receipt IDs. Its stores become local depots, never a second treasury.
    boolean inherited;
    /** One named serving station may receive one share of the existing
     * balance. An intact unloaded or retired address never gets it again. */
    int allot(Stores owner,Bay bay,int share){
        if(share<1||share>80||!bays.contains(bay)||bay.closed()||!endowed.add(bay.at))return 0;
        if(opening<0)opening=Math.min(80,owner.grain);
        var source=primary();
        if(source==null||source==bay||owner.pendingAt(source.at))return 0;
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
        var bay=new Bay(site,pos);bay.branch=inherited;bays.add(bay);return bay;
    }
    // A visit to a village must not relocate a whole nation's treasury.
    // Keep the unassigned balance at the capital even before its first
    // physical store is loaded. Existing saves retain their actual allocations.
    void outstation(Stores owner,Bay branch,boolean locked){
        branch.branch=true;
        if(locked||bays.stream().anyMatch(b->b!=branch&&b.site==branch.site))return;
        var root=primary();
        if(root!=null&&owner.pendingAt(root.at))return;
        // One working share per original district. This is an allocation
        // of the existing total; no material or fiscal income is created.
        for(int i=BREAD;i<=ROCK;i++){
            int free=root==null?unassigned(owner,i):available(owner,root,i);
            branch.bins[i]=Math.min(owner.amount(i)/6,Math.max(0,free));
        }
        owner.record("分仓 @"+branch.at+" "+branch.bins[BREAD]+"/"+branch.bins[WOOD]+"/"+branch.bins[ROCK]);
    }
    private int unassigned(Stores owner,int item){
        int n=owner.physical(item);
        for(var b:bays)n-=b.bins[item];
        return n;
    }
    Bay primary(){
        for(var b:bays)if(!b.closed()&&!b.branch)return b;
        return null;
    }
    int at(Stores owner,Bay bay,int item){
        if(bay.closed())return 0;
        if(item>ROCK||bay!=primary())return bay.raw(item);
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
        for(var bay:bays)if(!bay.closed()&&bay.site==site){
            int n=available(owner,bay,BREAD);
            if(n>stock&&usable.test(bay)){best=bay;stock=n;}
        }
        return best!=null&&take(owner,best,BREAD,1,reason,false)==1;
    }
    int room(Stores owner,Bay bay,int item){
        if(bay.closed()||item==4||!bays.contains(bay))return 0;
        return item<=ROCK?owner.room(item):capacity(item)-bay.raw(item)-waiting(bay,item,null);
    }
    void collected(Bay source,int[] units){
        if(source!=primary())for(int i=BREAD;i<=ROCK;i++)source.bins[i]-=units[i-1];
    }
    private static String label(int item){return item<GOODS?LABEL[item]:"#"+item;}
    int put(Stores owner,Bay bay,int item,int count,String reason){
        int n=Math.min(room(owner,bay,item),count);
        if(n<=0||reason==null||reason.isBlank())return 0;
        if(item<=ROCK){
            n=owner.accept(item,n,reason);
            if(bay!=primary())bay.bins[item]+=n;
        }else{
            bay.set(item,bay.raw(item)+n);
            owner.record(reason+" "+label(item)+" +"+n);
        }
        return n;
    }
    /** Caller already validated distance and ownership. Forced withdrawals
     * invalidate any order whose held units can no longer be guaranteed. */
    int take(Stores owner,Bay bay,int item,int count,String reason,boolean force){
        if(count<=0||bay.closed()||item==4||!bays.contains(bay)||reason==null||reason.isBlank())return 0;
        int n=Math.min(count,at(owner,bay,item));
        if(force&&item<=ROCK&&n>0)owner.revoke(bay.at,item,n,at(owner,bay,item)-n);
        n=Math.min(n,available(owner,bay,item));
        if(n<=0)return 0;
        if(item>ROCK||bay!=primary())bay.set(item,bay.raw(item)-n);
        if(item<=ROCK)owner.spend(item,n,reason);
        else owner.record(reason+" "+label(item)+" -"+n);
        return n;
    }
    /** General levies draw the principal balance first. Reconcile only
     * the remainder with branch allocations. */
    void reconcile(Stores owner,int item){
        if(bays.isEmpty()||item>ROCK)return;
        var main=primary();
        int excess=main==null?-unassigned(owner,item):owner.bound(main.at,item)-at(owner,main,item);
        for(int i=bays.size()-1;i>=0&&excess>0;i--){
            var b=bays.get(i);
            if(b.locked())continue;
            int free=Math.max(0,b.bins[item]-owner.bound(b.at,item));
            int n=Math.min(free,excess);
            b.bins[item]-=n;excess-=n;
        }
    }
    // Preserve the exact address and its bound orders. The national
    // balance must no longer be able to spend this bay's unbound remainder.
    void protect(Stores owner,Bay b,long receipt){
        if(b.broken||b.disputed!=null)return;
        if(b==primary())for(int i=BREAD;i<=ROCK;i++)b.bins[i]=at(owner,b,i);
        b.disputed=receipt;
        var replacement=primary();
        if(replacement!=null)for(int i=BREAD;i<=ROCK;i++)replacement.bins[i]=0;
        owner.secure();
    }
    void isolate(Stores owner,Bay b,long receipt){
        if(b.closed())return;
        b.custody=close(owner,b,"封存 #"+receipt);
    }
    int[] destroy(Stores owner,Bay b){return close(owner,b,"仓毁");}
    private int[] close(Stores owner,Bay b,String reason){
        int[] dropped=new int[b.merchandise.isEmpty()?GOODS:SLOTS];
        if(!bays.contains(b)||b.closed())return dropped;
        keepAllocations(owner);
        for(int i:BAYS)dropped[i]=take(owner,b,i,at(owner,b,i),reason,true);
        for(int id:List.copyOf(b.merchandise.keySet()))
            dropped[id]=take(owner,b,id,at(owner,b,id),reason,true);
        b.broken=true;
        var replacement=primary();
        if(replacement!=null)for(int i=BREAD;i<=ROCK;i++)replacement.bins[i]=0;
        owner.record("关仓 "+b.at);
        return dropped;
    }
    static int px(long p){return (int)(p>>38);}
    static int py(long p){return (int)(p<<52>>52);}
    static int pz(long p){return (int)(p<<26>>38);}
    boolean isMillBay(Bay bay){
        return bay!=null&&!bay.closed()&&nearMill(bay);
    }
    // Civilian shifts may use a registered local mill without authorising
    // deliveries to the closed depot next door.
    boolean nearMill(Bay bay){
        if(bay.broken||mills.isEmpty())return false;
        int bx=px(bay.at),by=py(bay.at),bz=pz(bay.at);
        for(long m:mills){
            int dx=bx-px(m),dy=by-py(m),dz=bz-pz(m);
            if(Math.abs(dy)<=6&&(long)dx*dx+(long)dy*dy+(long)dz*dz<=40L*40L)return true;
        }
        return false;
    }
    /** Evenly distribute unreserved core stocks across all healthy unlocked bays
     * of this settlement. Total physical balance and bound reservations never change. */
    boolean balance(Stores owner,java.util.function.LongPredicate locked){
        var main=primary();
        if(main==null||locked.test(main.at)||bays.size()<2)return false;
        var eligible=new ArrayList<Bay>(bays.size());
        eligible.add(main);
        for(var b:bays)if(b!=main&&!b.closed()&&!locked.test(b.at))eligible.add(b);
        int k=eligible.size();
        if(k<2)return false;
        boolean changed=false;
        for(int item=BREAD;item<=ROCK;item++){
            int[] floor=new int[k],cur=new int[k],target=new int[k];
            int pool=0;
            boolean ok=true;
            for(int i=0;i<k;i++){
                var b=eligible.get(i);
                floor[i]=owner.bound(b.at,item);
                cur[i]=at(owner,b,item);
                if(cur[i]<floor[i]){ok=false;break;}
                pool+=cur[i]-floor[i];
            }
            if(!ok||pool==0)continue;
            int base=pool/k,rem=pool%k,limit=capacity(item);
            for(int i=0;i<k;i++){
                target[i]=floor[i]+base+(i<rem?1:0);
                if(target[i]>limit){ok=false;break;}
            }
            if(!ok)continue;
            boolean need=false;
            for(int i=0;i<k;i++)if(Math.abs(cur[i]-target[i])>=2||(cur[i]==0&&target[i]>0)){need=true;break;}
            if(!need)continue;
            for(int i=1;i<k;i++)eligible.get(i).bins[item]=target[i];
            changed=true;
        }
        return changed;
    }
    // A quote must be able to check the same sources without reserving,
    // moving materials or appending a receipt.
    boolean canGather(Stores owner,Bay dest,int[] need,java.util.function.LongPredicate locked){
        return shortages(owner,dest,need,null,locked)!=null;
    }
    private int[] shortages(Stores owner,Bay dest,int[] need,String ticket,java.util.function.LongPredicate locked){
        if(need==null||dest==null||dest.closed()||locked.test(dest.at)||!bays.contains(dest))return null;
        if(ticket!=null&&(owner.blocked(ticket)||owner.heldSource(ticket,locked)))return null;
        int[] miss=new int[3];
        for(int item=BREAD;item<=ROCK;item++){
            int req=need[item-1]+owner.bound(dest.at,item,ticket);
            if(req>capacity(item))return null;
            int deficit=req-at(owner,dest,item);
            if(deficit<=0)continue;
            int pullable=0;
            for(var b:bays)if(b!=dest&&!b.closed()&&!locked.test(b.at))
                pullable+=Math.max(0,at(owner,b,item)-owner.bound(b.at,item,ticket));
            if(pullable<deficit)return null;
            miss[item-1]=deficit;
        }
        return miss;
    }
    /** Move an order's own allocation and any free stock into its new bay.
     * Validate every item before moving any, then bind the existing ticket. */
    boolean gather(Stores owner,Bay dest,String ticket,java.util.function.LongPredicate locked){
        var miss=shortages(owner,dest,owner.reservedBatch(ticket),ticket,locked);
        if(miss==null)return false;
        var main=primary();
        boolean moved=false;
        for(int item=BREAD;item<=ROCK;item++){
            int deficit=miss[item-1];
            if(deficit<=0)continue;
            if(dest==main){
                for(var b:bays)if(b!=main&&!b.closed()&&!locked.test(b.at)&&deficit>0){
                    int n=Math.min(deficit,Math.max(0,b.bins[item]-owner.bound(b.at,item,ticket)));
                    b.bins[item]-=n;deficit-=n;
                }
            }else{
                if(main!=null&&!locked.test(main.at)){
                    int fromMain=Math.min(deficit,Math.max(0,at(owner,main,item)-owner.bound(main.at,item,ticket)));
                    dest.bins[item]+=fromMain;deficit-=fromMain;
                }
                for(var b:bays)if(b!=main&&b!=dest&&!b.closed()&&!locked.test(b.at)&&deficit>0){
                    int n=Math.min(deficit,Math.max(0,b.bins[item]-owner.bound(b.at,item,ticket)));
                    b.bins[item]-=n;dest.bins[item]+=n;deficit-=n;
                }
            }
            moved=true;
        }
        return moved&&owner.bind(ticket,dest);
    }
    /** Route wheat from non-mill bays to mill-adjacent bays and keep mill bays
     * balanced so bakers always have 3 wheat per loaf. Total wheat is conserved. */
    static boolean routeWheat(List<Stores> network,java.util.function.LongPredicate locked){
        var millBays=new ArrayList<Bay>();
        var millOwners=new ArrayList<Stores>();
        var donors=new ArrayList<Bay>();
        var donorOwners=new ArrayList<Stores>();
        for(var s:network)for(var b:s.warehouse.bays){
            if(b.closed()||locked.test(b.at))continue;
            if(s.warehouse.waiting(b,WHEAT,null)>0)continue;
            if(s.warehouse.isMillBay(b)){millBays.add(b);millOwners.add(s);}
            else if(b.bins[WHEAT]>0){donors.add(b);donorOwners.add(s);}
        }
        if(millBays.isEmpty())return false;
        int cap=capacity(WHEAT);
        boolean changed=false;
        for(int d=0;d<donors.size();d++){
            var src=donors.get(d);var owner=donorOwners.get(d);
            while(src.bins[WHEAT]>0){
                int best=-1;
                for(int pass=0;pass<2&&best<0;pass++){
                    for(int i=0;i<millBays.size();i++){
                        if(pass==0&&millOwners.get(i)!=owner)continue;
                        var dst=millBays.get(i);
                        if(dst.bins[WHEAT]>=cap)continue;
                        if(best<0||dst.bins[WHEAT]<millBays.get(best).bins[WHEAT])best=i;
                    }
                }
                if(best<0)break;
                var dst=millBays.get(best);
                int n=Math.min(src.bins[WHEAT],cap-dst.bins[WHEAT]);
                src.bins[WHEAT]-=n;dst.bins[WHEAT]+=n;changed=true;
            }
        }
        int m=millBays.size();
        if(m>=2){
            int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE,total=0;
            for(var b:millBays){
                int v=b.bins[WHEAT];
                if(v<min)min=v;if(v>max)max=v;total+=v;
            }
            if(max-min>=3||(min<3&&max>=6)){
                int base=total/m,rem=total%m;
                for(int i=0;i<m;i++){
                    int want=base+(i<rem?1:0);
                    if(millBays.get(i).bins[WHEAT]!=want){millBays.get(i).bins[WHEAT]=want;changed=true;}
                }
            }
        }
        return changed;
    }
    static List<Stores> kingdomNodes(Expanse sim){
        var nodes=new ArrayList<Stores>();
        nodes.add(sim.realms[0]);
        for(var t:sim.towns)if(t.occupier==0&&!t.fallen()&&t.stage>=1&&!t.awaitingSite()&&(t.made>=2||t.lord!=0))
            nodes.add(t.local);
        return nodes;
    }
    // The ordinary watch pools direct-town stores before production and
    // redistributes them afterwards. Record the net transfer per store, not
    // both internal legs. Inventory, pledges and fiscal postings stay live.
    private transient int[] routed;
    static void accounting(Expanse sim,Runnable watch){
        var nodes=kingdomNodes(sim);
        if(nodes.size()<2){watch.run();return;}
        for(var s:nodes)s.warehouse.routed=new int[ROCK+1];
        try{watch.run();}
        finally{
            for(var s:nodes){
                var net=s.warehouse.routed;
                s.warehouse.routed=null;
                for(int item=BREAD;item<=ROCK;item++)if(net[item]!=0)
                    s.record((net[item]>0?"自动路由入库 ":"自动路由调出 ")+label(item)+" "+Math.abs(net[item]));
            }
        }
    }
    static boolean transfer(Stores from,Stores to,int item,int amount){
        var debit=from.warehouse.routed;
        var credit=to.warehouse.routed;
        if(debit==null||credit==null||item<BREAD||item>ROCK||amount<=0||
            from.amount(item)<amount||to.room(item)<amount)return false;
        from.receive(item,-amount);to.receive(item,amount);
        debit[item]-=amount;credit[item]+=amount;
        return true;
    }
    private static int healthyBays(Stores s){
        int n=0;
        for(var b:s.warehouse.bays)if(!b.closed())n++;
        return n;
    }
    /** Unconditional kingdom-wide auto-routing across the player capital and all
     * active player towns: conserves total bread/wood/stone/wheat across all depots. */
    static boolean routeKingdom(Expanse sim,java.util.function.LongPredicate locked){
        var capital=sim.realms[0];
        if(capital.warehouse.primary()==null)return false;
        var nodes=kingdomNodes(sim);
        boolean changed=false;
        if(nodes.size()>=2){
            var active=new ArrayList<Stores>(nodes.size());
            var weights=new ArrayList<Integer>(nodes.size());
            for(int idx=0;idx<nodes.size();idx++){
                var s=nodes.get(idx);
                boolean busy=false;
                for(var b:s.warehouse.bays)if(!b.closed()&&locked.test(b.at)){busy=true;break;}
                if(busy)continue;
                active.add(s);
                int hb=healthyBays(s);
                weights.add(idx==0?Math.max(4,hb):Math.max(2,hb*2));
            }
            int m=active.size();
            if(m>=2){
                for(int item=BREAD;item<=ROCK;item++){
                    int[] cur=new int[m],cap=new int[m],target=new int[m];
                    int total=0;
                    for(int i=0;i<m;i++){
                        var s=active.get(i);
                        cur[i]=s.amount(item);
                        cap[i]=cur[i]+s.room(item);
                        total+=cur[i];
                    }
                    if(total==0)continue;
                    boolean[] fixed=new boolean[m];
                    int left=total;
                    while(true){
                        int ws=0;
                        for(int i=0;i<m;i++)if(!fixed[i])ws+=weights.get(i);
                        if(ws==0)break;
                        boolean capped=false;
                        for(int i=0;i<m;i++)if(!fixed[i]){
                            long share=(long)left*weights.get(i)/ws;
                            if(share>=cap[i]){target[i]=cap[i];fixed[i]=true;left-=cap[i];capped=true;}
                        }
                        if(!capped){
                            int assigned=0;
                            for(int i=0;i<m;i++)if(!fixed[i]){
                                target[i]=(int)((long)left*weights.get(i)/ws);
                                assigned+=target[i];
                            }
                            int rem=left-assigned;
                            for(int i=0;i<m&&rem>0;i++)if(!fixed[i]&&target[i]<cap[i]){target[i]++;rem--;}
                            break;
                        }
                    }
                    int floor=item==BREAD?Expanse.SURVIVAL_GRAIN:1;
                    for(int j=0;j<m;j++){
                        int need=target[j]-cur[j];
                        if(need<=0||(need<2&&cur[j]>=floor))continue;
                        for(int i=0;i<m&&need>0;i++){
                            int spare=cur[i]-target[i];
                            if(spare<=0)continue;
                            int move=Math.min(need,spare);
                            if(transfer(active.get(i),active.get(j),item,move)){
                                cur[i]-=move;cur[j]+=move;need-=move;changed=true;
                            }else if(active.get(i).issue(item==BREAD?move:0,item==WOOD?move:0,item==ROCK?move:0,"自动路由调出")){
                                int got=active.get(j).accept(item,move,"自动路由入库");
                                if(got<move)active.get(i).accept(item,move-got,"自动路由退回");
                                cur[i]-=got;cur[j]+=got;need-=got;
                                if(got>0)changed=true;
                            }
                        }
                    }
                }
            }
        }
        for(var s:nodes)if(s.warehouse.balance(s,locked))changed=true;
        if(routeWheat(nodes,locked))changed=true;
        if(routeCargo(nodes,locked))changed=true;
        return changed;
    }
    // Only the Crown network is eligible. A bay under a depot receipt never
    // participates, and a single item is left at its source until demand exists.
    private static boolean routeCargo(List<Stores> nodes,java.util.function.LongPredicate locked){
        var bays=new ArrayList<Bay>();
        var owners=new ArrayList<Stores>();
        var kinds=new BitSet(SLOTS);
        for(var s:nodes)for(var b:s.warehouse.bays)if(!b.closed()&&!locked.test(b.at)){
            bays.add(b);owners.add(s);
            for(int i:b.merchandise.keySet())kinds.set(i);
        }
        if(bays.size()<2||kinds.isEmpty())return false;
        boolean moved=false;
        for(int id=kinds.nextSetBit(GOODS);id>=0;id=kinds.nextSetBit(id+1)){
            int sum=0;for(var b:bays)sum+=b.raw(id);
            int floor=sum/bays.size(),extra=sum%bays.size();
            int donor=0;
            for(int i=0;i<bays.size();i++){
                var dst=bays.get(i);
                int need=Math.min(floor+(i<extra?1:0)-dst.raw(id),
                    owners.get(i).warehouse.room(owners.get(i),dst,id));
                if(need<1||need==1&&dst.raw(id)>0)continue;
                while(need>0&&donor<bays.size()){
                    var src=bays.get(donor);
                    int n=Math.min(need,src.raw(id)-floor-(donor<extra?1:0));
                    if(n<=0||src.raw(id)==1&&floor==0){donor++;continue;}
                    src.set(id,src.raw(id)-n);dst.set(id,dst.raw(id)+n);
                    owners.get(donor).record("#"+id+" -"+n+" → "+dst.site);
                    owners.get(i).record("#"+id+" +"+n+" ← "+src.site);
                    need-=n;moved=true;
                }
            }
        }
        return moved;
    }
    /** Read-only summary [bread, wheat, wood, stone, activePlayerTowns] across the player network. */
    static int[] kingdomTotals(Expanse sim){
        var nodes=kingdomNodes(sim);
        int bread=0,wheat=0,wood=0,stone=0;
        for(var s:nodes){
            bread+=s.grain;wood+=s.wood;stone+=s.stone;
            for(var b:s.warehouse.bays)if(!b.closed())wheat+=b.bins[WHEAT];
        }
        return new int[]{bread,wheat,wood,stone,nodes.size()-1};
    }
    // An AI crown can dissolve. Before a change of principal, remember which
    // addresses already have explicit balances. An occupied capital may not
    // promote a village's own food into the national remainder.
    private void keepAllocations(Stores owner){
        if(!(owner instanceof Expanse.Realm r)||r.id==0||inherited)return;
        var main=primary();
        for(var b:bays)if(b!=main&&!b.closed())b.branch=true;
    }
    // Older writers did not mark all branches. A second address at the
    // same site, or behind a never-displaced principal, cannot have been
    // principal. A possible former principal without proof stays restricted.
    void identifyLegacy(Expanse m,Expanse.Realm r){
        if(inherited)return;
        boolean stable=false;
        var sites=new HashSet<Integer>();
        for(var b:bays)if(!b.broken&&!b.branch){
            if(b.seized&&(stable||sites.contains(b.site)))b.branch=true;
            sites.add(b.site);
            if(!Expanse.permanent(b.site)||m.titles.containsKey(b.site))continue;
            int changes=m.titleSeals[b.site];
            // v29 incremented the seat seal just before dissolving the court.
            // A single, terminal loss left no intervening watch for a village
            // behind that seat to assume the national account.
            // A pre-v29 exile has no seal counter, even though it lost
            // the capital and may have given a village national custody.
            boolean capital=b.site==m.capital(r.id);
            boolean terminal=capital&&r.extinct>0&&r.extinct==r.capitalLost;
            if((changes==0&&(!capital||r.capitalLost==0))||(terminal&&changes<=1))stable=true;
        }
    }
    // Before the handover the principal's base balance was computed from
    // the national ledger. Do not turn that implicit remainder into loot.
    // Explicit branch allocations, physical merchandise and pending parcels
    // stay at their exact address. A bound pledge remains there too.
    private void inherit(Expanse.Realm r){
        for(var b:bays)if(!b.broken&&!b.branch)b.separate(r);
        inherited=true;
    }
    int civil(Stores owner,int item){
        if(!inherited||item<BREAD||item>ROCK)return 0;
        return Math.max(0,Math.min(unassigned(owner,item),owner.amount(item)));
    }
    int administer(Stores owner,int item,int need,String reason){
        int n=Math.min(need,civil(owner,item));
        if(n<=0)return 0;
        owner.spend(item,n,reason);return n;
    }
    /** A fixed granary stays attached to its original books when the banner
     * changes. Close both ends of the address. The primary bay normally holds
     * the implicit remainder, so make its physical share explicit before
     * electing a different primary. No cargo, tickets or fiscal flow are copied. */
    static void custody(Expanse sim){
        for(var owner:sim.realms){
            var stock=owner.warehouse;
            stock.keepAllocations(owner);
            boolean handover=sim.dead(owner.id)&&!stock.inherited;
            if(handover)stock.inherit(owner);
            boolean changed=handover;
            var primary=stock.primary();
            int holder=owner.stewardId();
            for(var b:stock.bays){
                boolean seized=!b.broken&&(Expanse.permanent(b.site)||b.site>=Justice.FRONTIER)&&sim.ownerOf(b.site)!=holder;
                if(seized==b.seized)continue;
                if(!changed&&primary!=null){
                    for(int i=BREAD;i<=ROCK;i++)primary.bins[i]=stock.at(owner,primary,i);
                }
                b.seized=seized;changed=true;
            }
            if(!changed)continue;
            var next=stock.primary();
            if(next!=null)for(int i=BREAD;i<=ROCK;i++)next.bins[i]=0;
            owner.secure();
            if(handover)owner.record(stock.estateNote(owner).server());
        }
    }
    StatusNote estateNote(Stores owner){
        return StatusNote.of(StatusNote.Code.DEPOT_ESTATE,civil(owner,BREAD),civil(owner,WOOD),civil(owner,ROCK));
    }
    // Only outstanding orders already tied to this address are covered
    // by their own reservation. The rest cannot back a fresh public expense.
    boolean occupied(){for(var b:bays)if(b.locked())return true;return false;}
    int[] exposure(Stores owner){
        int[] locked=new int[3];
        for(var b:bays)if(b.locked())for(int i=BREAD;i<=ROCK;i++)
            locked[i-1]+=Math.max(0,b.bins[i]-owner.bound(b.at,i));
        return locked;
    }
    // An old unbound march may already have pledged part of an occupied
    // granary. It must wait for an accessible ration or cancel for a refund.
    boolean reachable(Stores owner,int[] needs){
        for(int i=BREAD;i<=ROCK;i++)if(needs[i-1]>0){
            int left=owner.physical(i);
            for(var b:bays)if(!b.broken)left-=b.locked()?b.bins[i]:owner.bound(b.at,i);
            if(left<needs[i-1])return false;
        }
        return true;
    }
    boolean valid(Stores owner){
        if(bays==null||bays.size()>96||mills==null||mills.size()>96||endowed==null||endowed.size()>96||
            opening< -1||opening>80)return false;
        Set<Long> occupied=new HashSet<>();
        for(var bay:bays){
            if(bay==null||!occupied.add(bay.at)||bay.site<0||bay.site>Justice.LAST_SITE||bay.bins==null||
                bay.bins.length!=GOODS||bay.bins[0]!=0||bay.bins[4]!=0)return false;
            if(inherited&&!bay.broken&&!bay.branch)return false;
            if(bay.disputed!=null&&bay.disputed<=0||bay.merchandise==null||bay.broken&&(bay.locked()||!bay.merchandise.isEmpty()))return false;
            for(var e:bay.merchandise.entrySet())if(e.getKey()<GOODS||e.getKey()>=SLOTS||
                e.getValue()<1||e.getValue()>capacity(e.getKey()))return false;
            var locked=bay.custody;
            if(locked!=null&&(!bay.broken||locked.length!=GOODS&&locked.length!=SLOTS||locked[0]!=0||locked[4]!=0))return false;
            if(locked!=null)for(int i=GOODS;i<locked.length;i++)
                if(locked[i]<0||locked[i]>capacity(i))return false;
            for(int item:BAYS){
                if(locked!=null&&(locked[item]<0||locked[item]>capacity(item)))return false;
                int n=bay.bins[item];
                if(n<0||n>capacity(item)||bay.broken&&n!=0)return false;
            }
        }
        if(inbox==null)return false;
        long last=0;
        for(var lot:inbox){
            if(lot==null||lot.id<=last||lot.sender==null||lot.kind<=0||lot.kind==4||lot.kind>=SLOTS||
                lot.count<=0||lot.count>capacity(lot.kind))return false;
            var bay=find(lot.bay);
            if(bay==null||!bay.broken&&room(owner,bay,lot.kind)<0)return false;
            last=lot.id;
        }
        var root=primary();
        for(int i=BREAD;i<=ROCK;i++)if(root!=null&&root.bins[i]!=0||unassigned(owner,i)<0)return false;
        return true;
    }
}
