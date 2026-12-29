package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.IntPredicate;

/** Licensed hinterland crew. Its two leased strips, timber stand and stone
 * allocation do not include a single world block managed by Fields. A post,
 * job, remaining resource, work time and receiving capacity are all necessary.
 * Only a district with an assigned lease can activate this production. */
public final class Outfarm {
    public UUID[] crew=new UUID[6];
    // 0,1 reapers; 2 baker; 3 woodsman; 4 stonecutter; 5 carter.
    public int active;
    int district=-1,x,z,toX,toZ;
    static final int STRIP=18,SPACE=96;
    final int[] growth=new int[2],planted=new int[2];
    int seeds,wheat,loaves,wood,rock,trees,stone,initialTrees,initialStone;
    int mill,last,journey,arrival,foodAboard,woodAboard,rockAboard,due;
    int cut,baked,eaten,received,logs,blocks;
    long regrown;
    // Last real unloading only, never the planned consignment. Older saves
    // have no receipt and should show no retrospective event.
    record Delivery(int trip,int turn,int bread,int wood,int stone,long bay){}
    Delivery receipt;
    boolean detour;
    // Only this manifest owns the cargo. A visible clerk merely owns a
    // short-lived appointment, never items in an entity inventory.
    transient boolean loaded,unsafe;
    transient long receivingBay,claimUntil,retryAfter;
    transient UUID claimedBy;
    void releaseClaim(){claimedBy=null;claimUntil=0;}
    void gate(boolean visible,boolean stop,long bay){
        if(!visible||stop||receivingBay!=bay){releaseClaim();retryAfter=0;}
        loaded=visible;unsafe=stop;receivingBay=bay;
    }
    private boolean fits(Expanse.Realm r){
        return foodAboard>0&&r.room(1)>0||woodAboard>0&&r.room(2)>0||rockAboard>0&&r.room(3)>0;
    }
    boolean awaitingLive(Expanse.Realm r,int turn){
        return loaded&&!unsafe&&receivingBay!=0&&arrival>0&&turn>=arrival&&working(5)&&due==0&&fits(r);
    }
    boolean claim(UUID who,long now){
        if(who==null||claimedBy!=null&&!who.equals(claimedBy)&&now<claimUntil)return false;
        if(claimedBy==null||now>=claimUntil){claimedBy=who;claimUntil=now+200;}
        return true;
    }
    public boolean commissioned(){return district>0;}
    public boolean working(int seat){return seat>=0&&seat<crew.length&&(active&(1<<seat))!=0;}
    public String source(int seat){return "outfarm/"+(district/3)+"/"+seat;}
    static boolean appoint(Expanse sim,UUID world,List<Survey.Hub> hubs){
        boolean changed=false;
        for(var village:hubs)if(village.type()==1&&village.house()>=1&&village.house()<=7){
            var r=sim.realms[sim.original(village.house())];
            var farm=r.outfarm;
            if(farm.commissioned())continue;
            for(var city:hubs)if(city.house()==village.house()&&city.type()==0){
                farm.district=village.house()*3+1;
                farm.x=village.x();farm.z=village.z();farm.toX=city.x();farm.toZ=city.z();
                for(int i=0;i<farm.crew.length;i++)
                    farm.crew[i]=UUID.nameUUIDFromBytes((world+"/"+farm.source(i)).getBytes(StandardCharsets.UTF_8));
                farm.active=63;farm.last=sim.turn;
                // Once per authorised district, including the source manifest.
                farm.seeds=STRIP*2;
                Arrays.fill(farm.planted,STRIP);
                farm.trees=farm.initialTrees=village.house()==1||village.house()==4?1408:1152;
                farm.stone=farm.initialStone=village.house()==2||village.house()==7?1344:1024;
                r.record("村社工班受命 · 麦田 36 播种 36 备种 36 林料 "+farm.trees+" 采石额 "+farm.stone);
                changed=true;break;
            }
        }
        return changed;
    }
    private int aboard(){return foodAboard+woodAboard+rockAboard;}
    private void fields(){
        for(int i=0;i<2;i++){
            if(planted[i]>0&&growth[i]<6)growth[i]++;
            if(!working(i))continue;
            if(growth[i]>=6&&wheat+planted[i]<=SPACE){
                // One seed lot and a half per harvested strip. Reject surplus
                // at the field before collection, never truncate a receipt.
                int n=planted[i];cut+=n;wheat+=n;
                seeds+=Math.min(SPACE-seeds,n+n/2);growth[i]=planted[i]=0;
            }
            if(planted[i]==0&&seeds>0){planted[i]=Math.min(STRIP,seeds);seeds-=planted[i];}
        }
        if(working(2)&&wheat>=3&&loaves<SPACE&&++mill>=2){
            int done=Math.min(Math.min(4,SPACE-loaves),wheat/3);
            wheat-=3*done;loaves+=done;baked+=done;mill=0;
        }
    }
    private int unload(Expanse.Realm r,Warehouse.Bay bay,int kind,int count,String reason){
        return bay==null?r.accept(kind,count,reason):r.warehouse.put(r,bay,kind,count,reason);
    }
    int settle(Expanse.Realm r,int turn,Warehouse.Bay bay,String actor){
        if(r.outfarm!=this||unsafe||arrival==0||turn<arrival||!working(5)||due>0||
           (bay==null?loaded:!awaitingLive(r,turn)||bay.at!=receivingBay||bay.closed()))return 0;
        String reason="第 "+turn+" 轮 · "+Crown.of(district/3).places()[1]+" 运单 "+journey+
            (actor.isBlank()?"":" · "+actor);
        int before=aboard(),a=foodAboard,b=woodAboard,c=rockAboard;
        int n=unload(r,bay,1,foodAboard,reason);foodAboard-=n;received+=n;
        n=unload(r,bay,2,woodAboard,reason);woodAboard-=n;logs+=n;
        n=unload(r,bay,3,rockAboard,reason);rockAboard-=n;blocks+=n;
        int moved=before-aboard();r.harvest+=moved;
        if(moved>0)receipt=new Delivery(journey,turn,a-foodAboard,b-woodAboard,c-rockAboard,bay==null?0:bay.at);
        if(aboard()==0){arrival=0;detour=false;}
        releaseClaim();
        return moved;
    }
    boolean roadOpen(IntPredicate blocked){return road(blocked)>=0;}
    private int road(IntPredicate blocked){
        int a=(x+toX)/2,b=(z+toZ)/2;
        if(!blocked.test(Survey.tile(a,b)))return 0;
        // One bypass, a neighbouring parcel transverse to the main road.
        if(Math.abs(toX-x)>Math.abs(toZ-z))b+=64;else a+=64;
        int other=Survey.tile(a,b);
        return other>=0&&!blocked.test(other)?1:-1;
    }
    void step(Expanse.Realm r,int turn,IntPredicate blocked){
        if(!commissioned()||turn<=last)return;
        last=turn;
        int lane=road(blocked);
        if(turn%Expanse.DAY==0)due=Integer.bitCount(active);
        if(due>0){
            if(loaves>=due){loaves-=due;eaten+=due;}
            else if(loaded||unsafe||lane<0||!r.issue(due,0,0,"村社工班补给"))return;
            due=0;
        }
        fields();
        if(turn%Expanse.DAY==0&&working(3)&&trees<initialTrees){
            int n=Math.min(12,initialTrees-trees);trees+=n;regrown+=n;
        }
        if(working(3)&&trees>0&&wood<SPACE){
            int n=Math.min(4,Math.min(trees,SPACE-wood));
            trees-=n;wood+=n;
        }
        if(working(4)&&stone>0&&rock<SPACE){
            int n=Math.min(4,Math.min(stone,SPACE-rock));
            stone-=n;rock+=n;
        }
        if(!working(5)||lane<0){
            releaseClaim();
            if(arrival>=turn)arrival++; // do not travel on a closed road
            return;
        }
        if(arrival!=0){
            if(lane>0&&!detour){arrival++;detour=true;}
            if(turn<arrival||unsafe)return;
            if(loaded){
                if(receivingBay==0||fits(r))return; // Only a real clerk may unload here.
                releaseClaim();
            }else settle(r,turn,null,"");
            if(aboard()==0)return;
            // Do not relabel a partially accepted load. A saturated bay must
            // not hold back unrelated goods on the cart.
        }
        int travel=1+Survey.dist(x,z,toX,toZ)/480+lane;
        int bread=Math.max(0,loaves-6);
        int a=Math.min(bread,Math.max(0,Math.min(12,r.room(1))-foodAboard));
        int b=Math.min(wood,Math.max(0,Math.min(16,r.room(2))-woodAboard));
        int c=Math.min(rock,Math.max(0,Math.min(16,r.room(3))-rockAboard));
        foodAboard+=a;woodAboard+=b;rockAboard+=c;
        if(aboard()==0)return;
        loaves-=a;wood-=b;rock-=c;
        // Additional goods joining a partially rejected cart need a real trip.
        if(arrival==0)journey++;
        if(a+b+c>0){arrival=turn+travel;detour=lane>0;retryAfter=0;}
    }
    boolean valid(int house,int now){
        if(receipt!=null&&(receipt.trip<=0||receipt.trip>journey||receipt.turn<0||receipt.turn>now||
            receipt.bread<0||receipt.bread>Math.min(received,SPACE)||receipt.wood<0||receipt.wood>Math.min(logs,SPACE)||
            receipt.stone<0||receipt.stone>Math.min(blocks,SPACE)||receipt.bread+receipt.wood+receipt.stone==0))return false;
        if(!commissioned())return district==-1&&active==0&&arrival==0&&receipt==null;
        if(house<1||house>7||due<0||due>6||district!=house*3+1||crew==null||crew.length!=6||active<0||active>63||
            Arrays.asList(crew).contains(null)||new HashSet<>(Arrays.asList(crew)).size()!=6||
            growth==null||growth.length!=2||planted==null||planted.length!=2||mill<0||mill>1||
            last<0||last>now||journey<0||arrival<0||(arrival==0)!=(aboard()==0)||detour&&arrival==0)return false;
        for(int i=0;i<2;i++)if(planted[i]<0||planted[i]>STRIP||growth[i]<0||growth[i]>6)return false;
        for(int n:new int[]{wheat,seeds,loaves,wood,rock,foodAboard,woodAboard,rockAboard})
            if(n<0||n>SPACE)return false;
        return trees>=0&&stone>=0&&received>=0&&eaten>=0&&cut>=0&&baked>=0&&blocks>=0&&logs>=0&&
            cut==wheat+3L*baked&&baked==loaves+foodAboard+(long)received+eaten&&
            regrown>=0&&initialTrees+regrown==trees+(long)wood+woodAboard+logs&&initialStone==stone+(long)rock+rockAboard+blocks;
    }
}
