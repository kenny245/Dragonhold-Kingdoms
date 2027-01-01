package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;

/** These transactions are shared by civilian meals, field armies and site crews. */
public final class StoresChecks {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        founding();
        warehouses();
        pinned();
        seal();
        deposits();
        assignments();
        succession();
        autoRouting();
        reroutePledge();
        netReceipts();
        exactWithdrawal();
        lockedMovement();
        var s=new Expanse.Stores();
        check(s.accept(1,12,"seed")==12&&s.accept(2,20,"seed")==20&&s.accept(3,16,"seed")==16);
        check(s.reserve("east",8,8,1)&&s.reserve("east",8,8,1));
        check(!s.reserve("east",1,1,1)&&!s.reserve("west",8,1,0));
        check(s.physical(1)==12&&s.grain==4&&s.held(1)==8&&s.room(1)==338);
        check(!s.issue(-1,0,0,"forged")&&!s.issue(1,1,16,"overdraw"));
        check(s.grain==4&&s.wood==12&&s.stone==15&&s.revision()==4);
        check(s.issue(4,0,0,"campaign")&&!s.issue(1,0,0,"meal"));
        var gson=new Gson();
        s=gson.fromJson(gson.toJson(s),Expanse.Stores.class);
        check(s.valid()&&s.physical(1)==8&&s.grain==0);
        check(s.accept(1,Integer.MAX_VALUE,"supply")==342);
        check(s.accept(1,1,"full")==0&&s.release("east")&&!s.release("east")&&s.grain==350);
        check(s.reserve("bridge",5,19,7)&&s.collect("bridge","work")&&!s.collect("bridge","work"));
        check(s.grain==345&&s.wood==1&&s.stone==9&&s.held(1)==0&&s.valid());
        for(int i=0;i<20000;i++)check(s.issue(1,0,0,"in transit")&&s.accept(1,1,"delivered")==1);
        check(s.grain==345&&s.history().size()==24&&s.revision()==40009);
        System.out.println("P5 Stores reservation, insufficient stock, partial intake, saved custody, replay and 20,000 handoffs PASS");
    }
    private static void deposits(){
        var s=new Expanse.Stores();var store=s.warehouse;
        var a=store.add(0,1);var b=store.add(0,2);
        var first=new java.util.UUID(140,1);var second=new java.util.UUID(140,2);
        store.stage(s,a,first,1,1,41);store.stage(s,b,second,2,1,9);
        store.stage(s,b,second,3,26,7);
        check(s.room(1)==300&&s.grain==0&&store.available(s,a,1)==0&&s.valid());
        check(store.waiting(a,1,second)==0&&!s.issue(1,0,0,"not yet public"));
        check(s.accept(1,350,"fill")==300&&s.room(1)==0);
        store.stage(s,a,first,4,1,-3);
        check(s.room(1)==3&&store.waiting(a,1,first)==38);
        check(store.release(s,java.util.Map.of(first,4L))&&s.grain==338&&s.room(1)==3);
        check(!store.release(s,java.util.Map.of(first,4L))&&store.waiting(b,1,second)==9);
        int[] drops=store.destroy(s,b);
        check(java.util.Arrays.stream(drops).sum()==0&&s.valid());
        var gson=new Gson();s=gson.fromJson(gson.toJson(s),Expanse.Stores.class);store=s.warehouse;
        check(store.release(s,java.util.Map.of(second,3L))&&s.grain==347&&store.primary().raw(26)==7&&s.valid());
        check(store.inbox.isEmpty()&&!store.release(s,java.util.Map.of(second,3L)));
        System.out.println("Pending deposits: two senders, capacity, partial return, destroyed bay and confirmed release once PASS");
    }
    // Count base stocks exactly once (including holds), physical merchandise
    // at every address, and unconfirmed parcels still outside the public bins.
    private static int[] inventory(Expanse m){
        int[] totals=new int[Warehouse.SLOTS];
        for(var r:m.realms){
            check(r.valid());
            for(int k=1;k<=3;k++)totals[k]+=r.physical(k);
            for(var b:r.warehouse.bays){
                for(int k=5;k<totals.length;k++)totals[k]+=b.raw(k);
                if(b.seized)for(int k:Warehouse.BAYS)check(r.warehouse.available(r,b,k)==0);
            }
            for(var p:r.warehouse.inbox)totals[p.kind()]+=p.count();
        }
        return totals;
    }
    private static void assignments(){
        var gson=new Gson();
        for(int lost:new int[]{3,4}){
            var m=new Expanse();m.continent=true;var r=m.realms[1];var stock=r.warehouse;
            int food=r.grain;
            stock.add(3,3100);var local=stock.add(4,4100);
            check(stock.put(r,local,Warehouse.BREAD,120,"village delivery")==120);
            check(m.transfer(lost,1,2));
            m=gson.fromJson(gson.toJson(m),Expanse.class);m.validate();
            check(m.diplomacy.declare(m,m.diplomacy.preview(m,1))==Diplomacy.Result.OK);
            if(lost==3)check(m.diplomacy.declare(m,m.diplomacy.preview(m,2))==Diplomacy.Result.OK);
            check(m.militaryTitle(3,lost==3?2:1,0)&&m.dead(1));
            if(lost==4)check(m.transfer(4,2,0));
            m=gson.fromJson(gson.toJson(m),Expanse.class);m.validate();
            r=m.realms[1];stock=r.warehouse;local=stock.find(4100);
            if(stock.available(r,local,Warehouse.BREAD)!=120||stock.civil(r,Warehouse.BREAD)!=food)
                throw new AssertionError("first lost "+lost+" local="+stock.available(r,local,1)+" civil="+stock.civil(r,1));
            check(stock.take(r,local,1,120,"receipt",false)==120&&r.physical(1)==food);
        }
        System.out.println("Physical allocations survive both occupation orders, restart, dissolution and final withdrawal PASS");
    }
    private static void succession(){
        var gson=new Gson();var donor=new UUID(15,1);
        for(int seed=0;seed<32;seed++){
            var random=new Random(724+seed);
            var m=new Expanse();m.continent=true;
            m.found(new Expanse.Founding(seed%8,0,seed/8,0,1,1));
            long id=0;
            for(var r:m.realms){
                int home=m.capital(r.id);var stock=r.warehouse;
                for(int i=0;i<(home==0?1:3);i++){
                    var b=stock.add(home+i,200+home+i);
                    if(i!=0&&random.nextBoolean())stock.outstation(r,b,false);
                    for(int k:new int[]{1,2,3,5,7,19,32})stock.put(r,b,k,1+random.nextInt(18),"stock");
                    stock.stage(r,b,donor,++id,random.nextBoolean()?1:19,7);
                }
                check(r.reserve("build/1",0,5,2)&&r.bind("build/1",stock.primary()));
            }
            int[] expected=inventory(m);
            for(int h=1;h<8;h++){
                int home=m.capital(h);
                if(h<7&&random.nextBoolean()&&home!=0)check(m.transfer(home+1,h,h+1));
                check(m.diplomacy.declare(m,m.diplomacy.preview(m,h))==Diplomacy.Result.OK);
                check(m.militaryTitle(home,h,0)&&m.dead(h));
                for(var r:m.realms){
                    r.warehouse.release(r,Map.of(donor,id));
                    check(!r.warehouse.release(r,Map.of(donor,id)));
                }
                var r=m.realms[h];var stock=r.warehouse;
                check(stock.inherited&&stock.primary()==null&&r.pendingAt(200+home));
                if(random.nextBoolean())check(r.release("build/1"));
                else{
                    check(r.collect("build/1","work"));
                    expected[2]-=5;expected[3]-=2;
                }
                for(int k=1;k<=3;k++)expected[k]-=stock.administer(r,k,random.nextInt(15),"civil");
                m.validate();check(Arrays.equals(expected,inventory(m)));
                m=gson.fromJson(gson.toJson(m),Expanse.class);
                m.validate();check(Arrays.equals(expected,inventory(m)));
            }
            for(var r:m.realms)check(r.warehouse.inbox.isEmpty());
        }
        System.out.println("Succession: 8 seats x 4 governments, 224 handovers and reloads, no duplicate goods or lost parcels PASS");
    }
    private static void seal(){
        var s=new Expanse.Stores();
        var bay=s.warehouse.add(0,1);var other=s.warehouse.add(0,2);
        check(s.warehouse.put(s,bay,1,12,"bread")==12&&s.warehouse.put(s,bay,5,12,"wheat")==12);
        check(s.warehouse.put(s,other,1,5,"reserve")==5&&s.reserve("busy",8,0,0)&&s.bind("busy",bay));
        check(s.reserve("ready",4,0,0)&&s.bind("ready",other));
        s.warehouse.isolate(s,bay,17);
        check(s.valid()&&bay.broken&&bay.custody[1]==12&&bay.custody[5]==12&&s.physical(1)==5);
        check(!s.collect("busy","must not ship")&&s.collect("ready","other depot still ships"));
        check(!s.issue(2,0,0,"sealed rations")&&s.issue(1,0,0,"last available ration"));
        var gson=new Gson();
        s=gson.fromJson(gson.toJson(s),Expanse.Stores.class);
        bay=s.warehouse.find(1);other=s.warehouse.find(2);
        s.warehouse.isolate(s,bay,18);
        check(s.valid()&&bay.custody[1]==12&&bay.custody[5]==12&&s.grain==0);
        check(s.warehouse.put(s,bay,1,8,"locked")==0&&s.warehouse.take(s,bay,5,8,"mill",false)==0);
        check(s.warehouse.take(s,bay,1,8,"force",true)==0&&java.util.Arrays.stream(s.warehouse.destroy(s,bay)).sum()==0);
        check(s.warehouse.put(s,other,5,4,"new shipment")==4&&s.warehouse.take(s,other,5,4,"mill",false)==4);
        System.out.println("Sealed goods: 12 bread + 12 wheat retained, only the healthy branch ships; reload and break PASS");
    }
    private static void founding(){
        var r=new Expanse.Realm(0);
        int[] shares={34,14,12,4,2,2,2,2,2,2,2,1,1};
        long[] sites=new long[shares.length];
        for(int i=0;i<shares.length;i++){
            sites[i]=100+i;
            var bay=r.warehouse.add(0,sites[i]);
            r.warehouse.allot(r,bay,shares[i]);
            check(r.physical(1)==80&&r.valid());
        }
        for(int i=0;i<shares.length;i++){
            var bay=r.warehouse.find(sites[i]);
            check(r.warehouse.at(r,bay,1)==shares[i]&&r.warehouse.allot(r,bay,shares[i])==0);
        }
        var m=r.warehouse.find(sites[2]);
        check(r.warehouse.destroy(r,m)[1]==12&&r.grain==68);
        r.warehouse.bays.remove(m);
        check(r.warehouse.allot(r,r.warehouse.add(0,sites[2]),12)==0&&r.grain==68&&r.valid());
        var newStore=r.warehouse.add(0,5555);
        check(r.warehouse.at(r,newStore,1)==0&&r.grain==68);
        System.out.println("P5 founding 34 market + 14 outer + 12 inner + 4 inn + 2 smith + 12 mine + 2 timber = 80, no re-grant PASS");
    }
    private static void pinned(){
        var s=new Expanse.Stores();var store=s.warehouse;
        var a=store.add(0,1L);var b=store.add(0,2L);var c=store.add(0,3L);
        for(var bay:java.util.List.of(a,b,c))check(store.put(s,bay,1,10,"arrival")==10);
        check(s.reserve("A",8,0,0)&&s.bind("A",a));
        check(s.reserve("C",9,0,0)&&s.bind("C",c));
        check(store.take(s,c,1,3,"local meal",false)==1);
        check(store.take(s,c,1,1,"meal",false)==0&&s.canCollect("C",c));
        check(s.issue(5,0,0,"levy")&&store.at(s,a,1)==8&&store.at(s,b,1)==7&&store.at(s,c,1)==9);
        check(store.take(s,c,1,2,"theft",true)==2&&!s.collect("C","stale")&&s.canCollect("A",a));
        check(store.at(s,c,1)==7&&s.grain==14&&s.held(1)==8);
        check(s.reserve("open",13,0,0)&&store.take(s,b,1,6,"theft",true)==6);
        check(!s.collect("open","stale")&&s.canCollect("A",a));
        check(s.collect("A","deliver")&&store.at(s,a,1)==0&&s.grain==8&&s.valid());
        System.out.println("WH-02 bound bays: local meals, levies, targeted release and final delivery PASS");
    }
    private static void warehouses(){
        var s=new Expanse.Stores();
        var a=s.warehouse.add(0,1L);var b=s.warehouse.add(0,2L);
        check(s.warehouse.put(s,a,1,12,"arrival")==12);
        check(s.warehouse.put(s,b,1,7,"arrival")==7);
        check(s.grain==19&&s.warehouse.at(s,b,1)==7&&s.warehouse.at(s,a,1)==12);
        check(s.reserve("project",15,0,0));
        check(s.warehouse.take(s,b,1,5,"meal",false)==4&&s.held(1)==15);
        check(s.warehouse.take(s,b,1,4,"requisition",true)==3&&!s.collect("project","stale"));
        check(s.grain==12&&s.warehouse.at(s,b,1)==0&&s.warehouse.at(s,a,1)==12);
        check(s.warehouse.put(s,b,1,8,"arrival")==8&&s.issue(15,0,0,"dispatch"));
        check(s.warehouse.at(s,a,1)==0&&s.warehouse.at(s,b,1)==5);
        int wheat=Warehouse.WHEAT;
        check(s.warehouse.put(s,a,wheat,377,"occupied")==377);
        check(s.warehouse.put(s,a,wheat,12,"first")==7);
        var gson=new Gson();
        s=gson.fromJson(gson.toJson(s),Expanse.Stores.class);
        a=s.warehouse.find(1L);b=s.warehouse.find(2L);
        check(s.valid()&&s.warehouse.take(s,a,wheat,377,"release",false)==377);
        check(s.warehouse.put(s,a,wheat,5,"second")==5&&s.warehouse.at(s,a,wheat)==12);
        check(s.warehouse.destroy(s,a)[wheat]==12&&s.warehouse.at(s,b,1)==5&&s.valid());
        check(s.warehouse.destroy(s,a)[wheat]==0&&s.warehouse.add(0,1L)==null);
        check(s.warehouse.destroy(s,b)[1]==5&&s.grain==0&&s.valid());
        System.out.println("WH-02/04 partial 7+5, restart, two locations, reserved stock and single destruction PASS");
    }
    private static long packPos(int x,int y,int z){
        return ((long)x&0x3ffffffL)<<38|((long)z&0x3ffffffL)<<12|(y&0xfffL);
    }
    private static void lockedMovement(){
        var m=new Expanse();var r=m.realms[0];r.grain=180;r.wood=r.stone=0;
        var main=r.warehouse.add(0,71L);var second=r.warehouse.add(0,72L);
        second.bins[Warehouse.BREAD]=60;
        check(r.reserve("locked",30,0,0)&&r.bind("locked",main));
        r.warehouse.protect(r,main,1);
        check(r.grain==60&&r.valid()&&main.raw(Warehouse.BREAD)==120);
        var t=new Expanse.Town(0,false);
        t.id=1;t.stage=t.made=2;t.residents=8;t.surveyed=true;t.x=750;m.towns.add(t);
        t.local.warehouse.add(Justice.FRONTIER+1,packPos(t.x,70,0));
        Warehouse.accounting(m,()->{
            check(Warehouse.routeKingdom(m,pos->pos==main.at));
            check(r.grain==40&&t.local.grain==20&&r.valid()&&main.raw(Warehouse.BREAD)==120);
            Manors.remit(m,t);
            check(r.grain==60&&t.local.grain==0&&!r.issue(61,0,0,"overdraft"));
            Warehouse.routeKingdom(m,pos->pos==main.at);
        });
        check(r.valid()&&r.grain==40&&main.raw(Warehouse.BREAD)==120&&r.bound(main.at,Warehouse.BREAD)==30&&
            r.physical(Warehouse.BREAD)+t.local.physical(Warehouse.BREAD)==180);
        System.out.println("Frozen primary + open branch: exact transfer, escrow and paid order remain separate PASS");
    }
    private static void exactWithdrawal(){
        // The journal checks spend <= physical count before a forced
        // withdrawal. Cancel only enough eligible pledges to take it in full.
        int samples=0;
        for(int kind=1;kind<=3;kind++)for(int bound=0;bound<=40;bound+=5)
            for(int loose=0;loose<=40-bound;loose+=5)for(int spend:new int[]{1,20,30,40}){
                var owner=new Expanse.Stores();var stock=owner.warehouse;
                var here=stock.add(0,73);var other=stock.add(0,75);
                check(stock.put(owner,here,kind,40,"opening")==40&&stock.put(owner,other,kind,5,"remote")==5);
                for(String ticket:new String[]{"remote","bound","loose"}){
                    int n=ticket.equals("remote")?5:ticket.equals("bound")?bound:loose;
                    if(n==0)continue;
                    check(owner.reserve(ticket,kind==1?n:0,kind==2?n:0,kind==3?n:0));
                    if(!ticket.equals("loose"))check(owner.bind(ticket,ticket.equals("bound")?here:other));
                }
                check(stock.take(owner,here,kind,spend,"public debit",true)==spend&&stock.at(owner,here,kind)==40-spend);
                check(stock.at(owner,other,kind)==5&&owner.bound(other.at,kind)==5&&owner.valid());
                samples++;
            }
        System.out.println("Exact debit and untouched remote pledges PASS "+samples);
    }
    private static void netReceipts(){
        var sim=new Expanse();var r=sim.realms[0];
        r.grain=r.wood=r.stone=180;r.warehouse.add(0,packPos(0,71,0));
        for(int i=1;i<=14;i++){
            var t=new Expanse.Town(0,false);
            t.id=i;t.name="Town "+i;t.stage=t.made=2;t.residents=8;t.surveyed=true;t.x=800*i;
            t.local.warehouse.add(Justice.FRONTIER+i,packPos(t.x,71,0));sim.towns.add(t);
        }
        Warehouse.routeKingdom(sim,p->false);
        var nodes=Warehouse.kingdomNodes(sim);
        long[] initial=nodes.stream().mapToLong(Expanse.Stores::revision).toArray();
        for(int turn=1;turn<=120;turn++){
            sim.turn=turn;
            Warehouse.accounting(sim,()->{
                Warehouse.routeKingdom(sim,p->false);
                r.fiscal.close(sim.turn);
                for(var t:sim.towns)Manors.remit(sim,t);
                check(r.grain==180&&r.wood==180&&r.stone==180);
                Warehouse.routeKingdom(sim,p->false);
            });
            for(int item=1;item<=3;item++){
                int total=0;
                for(int i=0;i<nodes.size();i++){
                    var store=nodes.get(i);
                    check(store.valid()&&store.revision()==initial[i]);
                    total+=store.physical(item);
                }
                long opening=turn<Expanse.DAY||turn>=6*Expanse.DAY?0:r.amount(item)-180;
                check(total==180&&r.fiscal.net(item)==opening);
            }
        }
        var town=sim.town(1);int wood=town.local.wood;
        Warehouse.accounting(sim,()->{
            check(town.local.issue(0,wood,0,"real construction"));
            Warehouse.routeKingdom(sim,p->false);
        });
        check(r.revision()>initial[0]&&town.local.revision()>initial[1]+1);
        check(nodes.stream().mapToInt(s->s.physical(Warehouse.WOOD)).sum()==180-wood);
        System.out.println("14 towns and 120 watches: no duplicate transfer receipts, real work and net moves retained");
    }
    private static void reroutePledge(){
        var frozen=new Expanse.Stores();
        var sealed=frozen.warehouse.add(0,66L);
        var open=frozen.warehouse.add(0,67L);
        check(frozen.warehouse.put(frozen,sealed,3,6,"only stone")==6);
        frozen.warehouse.protect(frozen,sealed,1);
        check(frozen.valid()&&frozen.stone==0&&frozen.held(3)==6&&frozen.physical(3)==6&&
            frozen.warehouse.at(frozen,open,3)==0&&!frozen.reserve("build/42",0,0,6));
        check(!frozen.warehouse.canGather(frozen,open,new int[]{0,0,6},at->at==sealed.at));
        check(!frozen.warehouse.canGather(frozen,open,new int[]{0,0,6},at->false));
        var old=new Expanse.Stores();
        var guarded=old.warehouse.add(0,68L);
        check(old.warehouse.put(old,guarded,3,6,"pledged stone")==6&&old.reserve("keep",0,0,6)&&old.bind("keep",guarded));
        old.warehouse.protect(old,guarded,2);
        check(old.release("keep")&&old.stone==0&&old.physical(3)==6&&old.held(3)==6&&old.valid());
        var limits=new Expanse.Stores();
        for(int item=1;item<=3;item++)check(limits.room(item)<=Warehouse.capacity(item));
        System.out.println("Protected six: free="+frozen.stone+" held="+frozen.held(3)+
            "; account caps "+limits.room(2)+"/"+limits.room(3)+" fit bays "+Warehouse.capacity(2)+"/"+Warehouse.capacity(3));
        var s=new Expanse.Stores();
        var w=s.warehouse;
        var main=w.add(0,71L);var next=w.add(0,72L);var third=w.add(0,73L);
        check(w.put(s,main,2,12,"timber")==12&&w.put(s,main,3,10,"stone")==10);
        var expected=new int[]{0,10,8};
        var untouched=new Gson().toJson(s);
        check(w.canGather(s,next,expected,n->false)&&!w.canGather(s,next,expected,n->n==main.at));
        check(!w.canGather(s,next,expected,n->n==next.at)&&new Gson().toJson(s).equals(untouched));
        check(s.reserve("other",0,2,2)&&s.bind("other",main));
        check(s.reserve("move",0,10,8)&&s.bind("move",main)&&s.wood==0&&s.stone==0);
        var gson=new Gson();
        var start=gson.toJson(s);
        check(!w.gather(s,next,"move",n->n==main.at)&&start.equals(gson.toJson(s)));
        check(!w.gather(s,next,"move",n->n==next.at)&&start.equals(gson.toJson(s)));
        check(w.gather(s,next,"move",n->false)&&s.valid()&&s.canCollect("other",main));
        check(w.at(s,main,2)==2&&w.at(s,main,3)==2&&w.at(s,next,2)==10&&w.at(s,next,3)==8);
        check(s.bound(main.at,3)==2&&s.bound(next.at,3)==8&&s.physical(2)==12&&s.physical(3)==10);
        check(!w.gather(s,next,"move",n->false)&&w.gather(s,third,"move",n->false));
        check(w.gather(s,main,"move",n->false)&&s.bound(main.at,3)==10&&s.valid());
        var restored=gson.fromJson(gson.toJson(s),Expanse.Stores.class);
        check(restored.valid()&&restored.collect("move","delivery")&&!restored.collect("move","duplicate"));
        check(restored.release("other")&&restored.stone==2&&restored.wood==2&&restored.valid());
        check(s.release("move")&&s.release("other"));
        check(w.put(s,third,3,1,"locked stone")==1&&s.reserve("partial",0,12,11));
        var pending=gson.toJson(s);
        check(!w.gather(s,next,"partial",n->n==third.at)&&pending.equals(gson.toJson(s)));
        check(w.gather(s,next,"partial",n->false)&&s.collect("partial","final")&&s.valid());
        check(s.wood==0&&s.stone==0&&s.held(2)==0&&s.held(3)==0);
        System.out.println("Exact-stock reroute: other claims, both lock directions, partial failure, reload and single collection PASS");
    }
    private static void autoRouting(){
        var sim=new Expanse();
        var cap=sim.realms[0];
        // Pack/unpack negative coordinates (including deep mines) identically to BlockPos.asLong
        long minePos=packPos(-169,-19,-29);
        check(Warehouse.px(minePos)==-169&&Warehouse.py(minePos)==-19&&Warehouse.pz(minePos)==-29);
        long millBayPos=packPos(-111,71,101),millPos=packPos(-111,71,103);
        long millBay2Pos=packPos(-228,71,141),mill2Pos=packPos(-229,71,154);
        var b0=cap.warehouse.add(0,packPos(-21,71,22));
        var b1=cap.warehouse.add(0,millBayPos);
        var b2=cap.warehouse.add(0,millBay2Pos);
        var b3=cap.warehouse.add(0,minePos);
        cap.warehouse.mills.add(millPos);
        cap.warehouse.mills.add(mill2Pos);
        check(!cap.warehouse.isMillBay(b0)&&cap.warehouse.isMillBay(b1)&&cap.warehouse.isMillBay(b2)&&!cap.warehouse.isMillBay(b3));
        // Put wheat in non-mill bays (mine & market)
        check(cap.warehouse.put(cap,b3,Warehouse.WHEAT,15,"mine wheat")==15);
        check(cap.warehouse.put(cap,b0,Warehouse.WHEAT,9,"market wheat")==9);
        // Add two active player frontier towns (one under active siege to prove unconditional routing)
        var t1=new Expanse.Town(0,false);t1.id=1;t1.name="East";t1.stage=t1.made=2;t1.residents=8;t1.order=80;t1.x=800;t1.z=0;
        var t2=new Expanse.Town(0,false);t2.id=2;t2.name="Sieged";t2.stage=t2.made=3;t2.residents=6;t2.order=70;t2.x=0;t2.z=800;
        long t1BayPos=packPos(800,71,0);
        long t2BayPos=packPos(0,71,800);
        var tb1=t1.local.warehouse.add(Justice.FRONTIER+1,t1BayPos);
        var tb2=t2.local.warehouse.add(Justice.FRONTIER+2,t2BayPos);
        check(t1.local.warehouse.put(t1.local,tb1,Warehouse.WHEAT,6,"town wheat")==6);
        sim.towns.add(t1);sim.towns.add(t2);
        var siege=new Expanse.Battle();siege.destination=2;siege.attacker=1;siege.defender=0;sim.wars.add(siege);
        // Snapshot exact totals before routing
        int breadBefore=cap.physical(1)+t1.local.physical(1)+t2.local.physical(1);
        int woodBefore=cap.physical(2)+t1.local.physical(2)+t2.local.physical(2);
        int stoneBefore=cap.physical(3)+t1.local.physical(3)+t2.local.physical(3);
        int wheatBefore=30;
        check(Warehouse.routeKingdom(sim,pos->false));
        // Strict conservation of all four resources
        check(cap.physical(1)+t1.local.physical(1)+t2.local.physical(1)==breadBefore);
        check(cap.physical(2)+t1.local.physical(2)+t2.local.physical(2)==woodBefore);
        check(cap.physical(3)+t1.local.physical(3)+t2.local.physical(3)==stoneBefore);
        int wheatAfter=b0.bins[5]+b1.bins[5]+b2.bins[5]+b3.bins[5]+tb1.bins[5]+tb2.bins[5];
        check(wheatAfter==wheatBefore&&b0.bins[5]==0&&b3.bins[5]==0&&tb1.bins[5]==0&&b1.bins[5]==15&&b2.bins[5]==15);
        // Both frontier towns (including besieged town) received bread/wood/stone and every capital bay has bread
        check(t1.local.grain>0&&t2.local.grain>0&&t1.local.wood>0&&t2.local.stone>0);
        for(var b:cap.warehouse.bays)check(cap.warehouse.at(cap,b,1)>0&&cap.warehouse.at(cap,b,2)>0&&cap.warehouse.at(cap,b,3)>0);
        check(cap.valid()&&t1.local.valid()&&t2.local.valid());
        // On-demand builder gather even when wood/stone are distributed thin across bays
        check(cap.reserve("build/99",0,24,14));
        check(!cap.canCollect("build/99",b3));
        check(cap.warehouse.gather(cap,b3,"build/99",pos->false));
        check(cap.canCollect("build/99",b3)&&cap.bind("build/99",b3));
        // Subsequent rebalance must NEVER steal bound materials from b3
        Warehouse.routeKingdom(sim,pos->false);
        check(cap.canCollect("build/99",b3)&&cap.collect("build/99","build"));
        check(cap.physical(2)+t1.local.physical(2)+t2.local.physical(2)==woodBefore-24);
        check(cap.physical(3)+t1.local.physical(3)+t2.local.physical(3)==stoneBefore-14);
        // Locked bay (DepotJournal hold) is untouched by intra-settlement balance
        int lockedBread=cap.warehouse.at(cap,b3,1);
        check(cap.warehouse.put(cap,b0,1,20,"deposit")==20);
        Warehouse.routeKingdom(sim,pos->pos==minePos);
        check(cap.warehouse.at(cap,b3,1)==lockedBread&&cap.valid());
        // Cross-kingdom isolation: foreign realm & foreign-occupied town bays are NEVER touched or drained
        var foreign=sim.realms[1];
        long fCapPos=packPos(5000,70,5000),fMillBayPos=packPos(5005,70,5000),fMillPos=packPos(5006,70,5000);
        var fb0=foreign.warehouse.add(3,fCapPos);
        var fb1=foreign.warehouse.add(3,fMillBayPos);
        foreign.warehouse.mills.add(fMillPos);
        check(foreign.warehouse.put(foreign,fb0,Warehouse.WHEAT,18,"foreign wheat")==18);
        var tForeign=new Expanse.Town(1,false);tForeign.id=3;tForeign.name="ForeignHold";
        tForeign.stage=tForeign.made=3;tForeign.residents=8;tForeign.order=80;tForeign.x=5200;tForeign.z=5000;
        var ftb=tForeign.local.warehouse.add(Justice.FRONTIER+3,packPos(5200,70,5000));
        check(tForeign.local.warehouse.put(tForeign.local,ftb,Warehouse.BREAD,41,"foreign bread")==41);
        check(tForeign.local.warehouse.put(tForeign.local,ftb,Warehouse.WOOD,177,"foreign wood")==177);
        check(tForeign.local.warehouse.put(tForeign.local,ftb,Warehouse.ROCK,304,"foreign stone")==304);
        check(tForeign.local.warehouse.put(tForeign.local,ftb,Warehouse.WHEAT,12,"foreign town wheat")==12);
        sim.towns.add(tForeign);
        // Drain player capital completely to stress-test whether routeKingdom could ever pull from foreign stores
        check(cap.issue(cap.grain,cap.wood,cap.stone,"drain capital"));
        int fCapBread=foreign.grain,fCapWood=foreign.wood,fCapStone=foreign.stone,fCapWheat=fb0.bins[Warehouse.WHEAT]+fb1.bins[Warehouse.WHEAT];
        long fCapRev=foreign.revision(),fTownRev=tForeign.local.revision();
        Warehouse.routeKingdom(sim,pos->false);
        check(foreign.grain==fCapBread&&foreign.wood==fCapWood&&foreign.stone==fCapStone);
        check(fb0.bins[Warehouse.WHEAT]==18&&fb1.bins[Warehouse.WHEAT]==0&&fCapWheat==18&&foreign.revision()==fCapRev);
        check(tForeign.local.grain==41&&tForeign.local.wood==177&&tForeign.local.stone==304);
        check(ftb.bins[Warehouse.WHEAT]==12&&tForeign.local.revision()==fTownRev);
        int[] totals=Warehouse.kingdomTotals(sim);
        check(totals[0]==cap.grain+t1.local.grain+t2.local.grain&&totals[4]==2);
        check(foreign.valid()&&tForeign.local.valid());
        var all=java.util.List.of(b0,b1,b2,b3,tb1,tb2);
        for(var p:MarketGoods.CONFIG.products())if(p.slot()>=Warehouse.GOODS){
            int k=p.slot();
            check(cap.warehouse.put(cap,b0,k,85,"local consignment")==85);
            check(foreign.warehouse.put(foreign,fb0,k,23,"foreign consignment")==23);
            check(Warehouse.routeKingdom(sim,pos->pos==minePos));
            check(b3.raw(k)==0&&tb1.raw(k)==17&&tb2.raw(k)==17);
            check(fb0.raw(k)==23&&ftb.raw(k)==0&&all.stream().mapToInt(b->b.raw(k)).sum()==85);
        }
        check(Warehouse.routeKingdom(sim,pos->false));
        for(var p:MarketGoods.CONFIG.products())if(p.slot()>=Warehouse.GOODS){
            int k=p.slot();
            check(b3.raw(k)>=14&&fb0.raw(k)==23&&all.stream().mapToInt(b->b.raw(k)).sum()==85);
        }
        check(cap.valid()&&t1.local.valid()&&t2.local.valid());
        System.out.println("Regional goods: all depot codes, locked bay and foreign isolation PASS");
        System.out.println("Auto-routing: strict conservation, unconditional kingdom distribution, cross-kingdom isolation, mill wheat routing, on-demand builder gather & locked bay safety PASS");
    }
}
