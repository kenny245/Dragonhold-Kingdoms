package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Expedition.*;

/** Replay the actual ledger, expedition, household and plot-search code, without Forge. */
public final class KingdomChecks {
    static final Gson gson=new Gson();
    static void ok(boolean value,String why){if(!value)throw new AssertionError(why);}
    static Expanse reload(Expanse m){
        m.validate();
        var copy=gson.fromJson(gson.toJson(m),Expanse.class);
        copy.validate();return copy;
    }
    static Town add(Expanse m,int h,int rank){
        var t=new Town(h,false);
        t.id=m.towns.size()+1;t.x=900+260*t.id;t.z=960;t.y=67;
        t.name="Hold "+t.id;t.stage=rank;t.residents=8;t.soil=t.rock=t.forest=32;
        m.towns.add(t);m.realms[h].launches++;
        return t;
    }
    static void declare(Expanse m,int h){
        ok(m.diplomacy.declare(m,m.diplomacy.preview(m,h))==Diplomacy.Result.OK,"war");
    }
    static Expanse realm(int house,Government government){
        var m=new Expanse();
        m.found(new Founding(house,0,government.ordinal(),0,1,1));
        return m;
    }
    static void governments(Survey geo){
        var old=reload(new Expanse());
        ok(old.founding==null&&old.realms[0].government==null&&old.realms[0].costAt(1,2)==20,"legacy neutrality");
        for(int physical=0;physical<8;physical++){
            var m=reload(realm(physical,Government.FEUDAL));
            for(int h=0;h<8;h++){
                int key=m.capital(h);
                var point=new Point(Kind.CAPITAL,key,h,0,0,70,0,"Palace");
                ok(m.ownerOf(key)==h&&!m.held(key)&&point.current(m)&&m.realms[h].government!=null,"capital "+physical+"/"+h);
                if(key!=h*3)ok(!new Point(Kind.CAPITAL,h*3,h,0,0,70,0,"Wrong flag").valid(m),"stale palace address");
            }
            if(physical==0)continue;
            declare(m,physical);
            ok(!m.losePost(physical,physical*60)&&m.losePost(physical,0),"no loss charged to player's own capital");
            ok(m.captureCapital(physical)&&m.held(0)&&!m.held(physical*3)&&!m.departures(physical),"capture swapped capital");
            reload(m);
        }
        var m=realm(3,Government.FEUDAL);
        var r=m.realms[0];var t=add(m,0,2);
        ok(r.garrisonLimit(t)==6&&r.military(8)==9,"feudal town and field strength");
        t.lord=1;ok(r.garrisonLimit(t)==7,"one extra seat in a vassal town");t.lord=0;
        var from=new Point(Kind.CAPITAL,m.capital(0),0,0,0,70,0,"Capital");
        var to=new Point(Kind.TOWN,t.id,0,t.seal,t.x,70,t.z,t.name);
        var actor=new UUID(1,70);
        var guards=new ArrayList<Army.Guard>();
        for(int i=0;i<7;i++)guards.add(m.army.enlist(new UUID(70,i+1),180+i,1,0,70,0,24));
        var q=Expedition.quote(m,actor,Duty.GARRISON,from,to,null,guards,-1,false,true,false,12,25,0,0);
        ok(q.result==Result.OVER_LIMIT,"too many stationed guards");
        q=Expedition.quote(m,actor,Duty.GARRISON,from,to,null,guards.subList(0,6),-1,false,true,false,12,25,0,0);
        int food=r.grain;
        var march=Expedition.launch(m,q);
        ok(march!=null&&march.left()==6&&r.grain==food-q.food&&r.held(1)==q.food,"real garrison with an actual reservation");
        q=Expedition.quote(m,actor,Duty.GARRISON,from,to,null,guards.subList(6,7),-1,false,true,false,12,25,0,0);
        ok(q.result==Result.OVER_LIMIT,"assembling garrison occupies its seats");
        march.withdraw(m,Result.CANCELED);Expedition.prune(m);
        ok(r.grain==food&&r.held(1)==0&&guards.stream().noneMatch(Army.Guard::detached),"garrison recall releases each soldier and meal");
        m=realm(0,Government.MILITARIST);r=m.realms[0];m.permit(true);r.next=100;
        ok(r.standingLimit(0)==18&&r.standingLimit(18)==54&&r.garrisonLimit(t)==4,"standing and local limits");
        var guard=new Army.Guard();
        ok(!guard.drill(899,r.government)&&guard.drill(900,r.government)&&!guard.drill(901,r.government),"one shortened drill");
        int morale=guard.resolve(300,300,60,0,30,0,0);
        ok(guard.resolve(300,300,60,0,30,0,0,r.government)==morale+8,"discipline");
        int grain=r.grain,cash=r.treasury;m.turn=1;r.men=17;
        m.advance(geo,k->true,false);
        ok(r.men==18&&r.grain==grain-2&&r.treasury==cash-1&&r.levy==1,"extra recruit is paid");
        m=realm(0,Government.PIONEER);r=m.realms[0];t=add(m,0,-1);
        t.residents=0;t.due=1;r.grain=18;r.wood=16;r.stone=5;
        ok(!r.fund(1)&&r.need(1)==3,"pioneer cannot create the missing stone");
        r.stone=6;
        ok(r.fund(1)&&r.costAt(1,1)==12&&r.costAt(1,2)==16&&r.costAt(1,3)==6&&r.stewardInterval()==4,"camp terms");
        m.advance(geo,k->true,false);
        ok(t.stage==0&&t.residents==4&&r.grain==6&&r.wood==0&&r.stone==0,"one discounted payment at departure");
        m=realm(0,Government.PIONEER);r=m.realms[0];t=add(m,0,1);
        m.advance(geo,k->true,false);
        ok(t.progress==15&&r.costAt(2,1)==8&&r.costAt(2,2)==16&&r.costAt(2,3)==6,"faster work, unchanged upgrade bill");
        m=realm(3,Government.MERCHANT_REPUBLIC);
        ok(reload(m).realms[0].freightLimit()==24&&old.realms[0].freightLimit()==18,"larger funded caravans");
        var yard=new Outworks.Yard();
        yard.house=3;yard.number=1;yard.seen=0;yard.total=1;
        m.turn=yard.earliest();m.outworks.plans.add(yard);
        int ownWood=m.realms[0].wood,ownStone=m.realms[0].stone,otherWood=m.realms[3].wood,otherStone=m.realms[3].stone;
        m.outworks.step(m);m.outworks.step(m);
        ok(yard.paid==m.turn&&m.realms[0].wood==ownWood-yard.wood()&&m.realms[0].stone==ownStone-yard.stone()&&
            m.realms[3].wood==otherWood&&m.realms[3].stone==otherStone,"only the new sovereign pays for capital extensions");
        System.out.println("Governments: mapped seats, garrison orders, paid enlistment, discipline, camp costs and charter progress PASS");
    }
    static void succession(Survey geo){
        var m=new Expanse();m.edition=21;
        m=reload(m);
        var r=m.realms[1];
        int old=r.peers.ruler;
        ok(!m.captureCapital(0)&&!m.captureCapital(1)&&!m.captureCapital(10),"peace and wolves");
        Succession.deaths(m,List.copyOf(r.peers.members));
        for(int i=0;i<5;i++)m.advance(geo,x->true,true);
        ok(!m.dead(1)&&r.peers.ruler!=0&&r.peers.ruler!=old,"regicide alone does not end a realm");
        reload(m);
    }
    static void posts(){
        var m=new Expanse();
        ok(!m.losePost(1,60),"no claims in peace");
        declare(m,1);
        ok(!m.losePost(1,80)&&!m.losePost(2,60)&&m.losePost(1,67)&&!m.losePost(1,67),"post identity");
        m=reload(m);
        ok(m.postDown(1,67)&&!m.postDown(1,66),"confirmed post survives reload");
        m.realms[1].fallenPosts=0;
        ok(!m.postDown(1,67),"new siege starts clean");
    }
    static void siege(){
        for(int h=1;h<=7;h++){
            var m=realm(h,Government.FEUDAL);m.continent=true;declare(m,h);
            var from=new Point(Kind.CAPITAL,m.capital(0),0,0,2100,70,0,"Palace");
            var to=new Point(Kind.CAPITAL,0,h,0,0,70,0,"Rally ground");
            var g=m.army.enlist(new UUID(150,h),60*h,1,2100,70,0,24);
            m.army.arrange(g,1,false);
            var q=Expedition.quote(m,new UUID(151,h),Duty.SIEGE,from,to,null,List.of(g),g.post,false,false,true,12,25,0,0);
            ok(q.result==Result.READY&&q.opposition==Army.PALACE,"rally strength, not a vacant flag");
            var column=Expedition.launch(m,q);ok(column!=null&&column.depart(m),"single attacker");
            for(int i=0;i<65;i++){
                m.turn++;Expedition.advance(m,true);m.reconcile(true);
                if(i==3)m=reload(m);
            }
            ok(m.controlsHome(h)&&m.army.reports.stream().noneMatch(e->e.result==Result.VICTORY),"no undefended swap "+h);
            reload(m);
        }
        for(int h=1;h<=7;h++){
            var m=new Expanse();declare(m,h);
            var from=new Point(Kind.CAPITAL,0,0,0,0,70,0,"Royal seat");
            var to=new Point(Kind.CAPITAL,h*3,h,0,240,70,0,"Capital");
            for(int i=0;i<7;i++){
                var g=m.army.enlist(new UUID(91,i+1),i,1,0,70,0,24);
                m.army.arrange(g,1,false);g.name="Guard "+i;
            }
            var q=Expedition.quote(m,new UUID(5,8),Duty.SIEGE,from,to,null,m.army.roll.values().stream().toList(),
                0,false,false,true,12,25,0,8);
            ok(q.result==Result.READY,"capital order "+q.result);
            var march=Expedition.launch(m,q);ok(march!=null&&march.depart(m),"departure");
            ok(m.army.besieging(h)!=null&&!m.army.targeted(h*3),"town and capital IDs are separate");
            for(int i=0;i<32;i++){
                m.turn++;Expedition.advance(m,true);m.reconcile(true);
                if(i==3)m=reload(m);
                m.validate();
            }
            ok(m.dead(h)&&!to.current(m)&&m.army.cleared.isEmpty()&&
                m.army.reports.stream().anyMatch(e->e.result==Result.VICTORY),"captured "+h);
            reload(m);
        }
    }
    // Real orders, rations and survivors. Leave the flag watched for several
    // strategic watches, then try both the battle and the remote return path.
    static void standards(Survey geo){
        for(boolean onsite:new boolean[]{false,true}){
            var m=realm(3,Government.FEUDAL);m.continent=true;
            declare(m,1);
            var from=new Point(Kind.CAPITAL,9,0,0,0,70,0,"Palace");
            var goal=new Point(Kind.STANDARD,4,1,0,120,70,0,"Village");
            for(int i=0;i<7;i++)m.army.enlist(new UUID(141,i+1),180+i,1,0,70,0,24);
            var actor=new UUID(141,0);
            int grain=m.realms[0].grain;
            var selected=new ArrayList<>(m.army.roll.values());
            var offer=Expedition.quote(m,actor,Duty.SIEGE,from,goal,null,selected,180,false,false,true,10,10,0,4);
            var march=Expedition.launch(m,offer);
            ok(march!=null&&march.depart(m)&&m.army.assaulting(4)==march&&m.army.besieging(1)==null,
                "market standard mission independent of the palace");
            int id=march.id;
            ok(Expedition.quote(m,actor,Duty.SIEGE,from,goal,null,selected,180,false,false,true,10,10,0,4).result==Result.OCCUPIED,
                "no duplicate column");
            if(onsite){
                m.observedSquares.add(4);
                for(int i=0;i<7;i++){m.turn++;Expedition.advance(m,true);}
                ok(march.opposition==4&&march.stage==Stage.CONTACT&&march.ready()==7&&m.ownerOf(4)==1,
                    "no virtual kills or occupation while the standard is loaded");
                ok(m.militaryTitle(4,1,0)&&!m.militaryTitle(4,1,0)&&march.stage==Stage.HOMEBOUND,
                    "one award recalls one real column");
                m.observedSquares.clear();
                m.army.capital=from;
                ok(m.militaryTitle(9,0,1)&&m.militaryTitle(9,1,0)&&!from.current(m),
                    "a restored home must not validate the old signing seal");
            }
            for(int i=0;i<25;i++){
                m.turn++;Expedition.advance(m,true);
                if(i==1)m=reload(m);
            }
            ok(m.ownerOf(4)==0&&m.ownerOf(3)==1&&m.taken==(onsite?3:1)&&!m.held(3)&&m.army.cleared.isEmpty()&&
                m.army.marches.isEmpty()&&m.army.reports.size()==1,"no camp or palace victory for a village");
            if(onsite)ok(m.army.capital.current(m)&&!from.current(m),"survivors can return under the renewed seal");
            var record=m.army.reports.get(0);
            ok(record.id==id&&record.result==Result.VICTORY&&record.supply()==0&&record.held==0&&
                m.realms[0].grain==grain-record.spent-record.lost&&m.army.roll.values().stream().noneMatch(Army.Guard::detached),
                "survivors and unused supplies returned exactly once");
            ok(m.militaryTitle(4,0,1)&&!goal.current(m)&&!goal.current(reload(m)),"old bid invalid even after recapture");
        }
        var m=realm(0,Government.FEUDAL);m.continent=true;
        m.diplomacy.pair(1,2).relation=Diplomacy.Relation.HOSTILE;
        Outfarm.appoint(m,new UUID(150,1),geo.hubs);
        ok(m.controlsFarm(1)&&m.militaryTitle(4,1,2)&&!m.controlsFarm(1)&&m.controlsHome(1),"outfarm title required");
        ok(m.militaryTitle(4,2,1)&&m.controlsFarm(1)&&m.militaryTitle(3,1,2)&&!m.controlsHome(1)&&
            !m.controlsFarm(1)&&!m.departures(1)&&!m.dead(1)&&!m.held(3),"foreign occupation is not extinction");
        m=reload(m);
        ok(m.militaryTitle(3,2,1)&&m.controlsHome(1)&&m.controlsFarm(1)&&m.departures(1),"restore home and production");
        declare(m,1);m.permit(true);
        ok(m.militaryTitle(0,0,1)&&!m.departures(0)&&!m.controlsHome(0),"player cannot muster from a lost palace");
        ok(m.militaryTitle(0,1,0)&&m.departures(0)&&m.controlsHome(0),"player can recover the palace");
        reload(m);
        System.out.println("Standards: persistent quote revision, real or remote victory, no double combat, third-party control PASS");
    }
    static void thirdParty(){
        for(int h=0;h<8;h++){
            var unhappy=realm(h,Government.FEUDAL);unhappy.turn=2;unhappy.govern(20,false);
            unhappy.develop(new Survey(3,List.of(),List.of()),k->true,false);
            ok(unhappy.emigrants==1&&unhappy.log.stream().anyMatch(l->l.text.contains(Crown.of(unhappy.original(0)).places()[0])),
                "actual capital in migration report "+h);
        }
        for(boolean declared:new boolean[]{false,true})for(boolean collapse:new boolean[]{false,true}){
            var m=realm(0,Government.FEUDAL);m.continent=true;
            m.diplomacy.pair(1,2).relation=Diplomacy.Relation.HOSTILE;
            declare(m,2);if(declared)declare(m,1);
            ok(m.militaryTitle(3,1,2),"foreign capital occupation");
            m=reload(m);
            ok(collapse?m.militaryTitle(6,2,0):m.militaryTitle(3,2,0),"foreign occupation ended");
            for(int tick=0;tick<600;tick++){m.turn++;m.reconcile(true);}
            m=reload(m);
            ok(m.dead(2)==collapse&&m.controlsHome(1)!=declared&&m.dead(1)==declared&&m.held(3)==declared&&
                m.ownerOf(3)==(declared?0:1),"correct successor, no imaginary war or stranded crown");
        }
        var m=realm(0,Government.FEUDAL);m.continent=true;declare(m,1);declare(m,2);
        var town=add(m,1,2);
        m.diplomacy.pair(1,2).relation=Diplomacy.Relation.HOSTILE;
        ok(m.militaryTitle(3,1,2)&&m.militaryTitle(3,2,0)&&!m.dead(1)&&m.realms[1].exile==town.id,"third-country exile");
        ok(m.militaryTitle(3,0,1)&&m.realms[1].exile==0&&m.controlsHome(1),"restoration");
        m.titles.put(3,0); // stale third-party inheritance in the earlier development writer
        m=reload(m);ok(m.held(3)&&m.realms[1].exile==town.id,"seatless ledger recovers");
        System.out.println("Third-party handovers: neutrality, declaration, exile, dissolution and reload PASS");
    }
    static void crowns(Survey geo,int games){
        thirdParty();
        int moved=0,restored=0,extinct=0,blocked=0;
        for(int seed=0;seed<games;seed++){
            int h=1+seed%7;
            var rng=new Random(seed*65537L+79);var m=new Expanse();declare(m,h);
            int n=seed%5;
            for(int i=0;i<n;i++)add(m,h,1+rng.nextInt(5));
            if(n==0)add(m,h,0);
            var r=m.realms[h];
            int cash=r.treasury,food=r.grain;
            ok(m.captureCapital(h)&&!m.captureCapital(h),"single capture");
            ok(r.grain==food&&r.treasury==cash&&m.held(h*3),"no duplicate victory grant");
            if(n>0){
                ok(r.exile>0&&!m.dead(h)&&!m.departures(h),"exile");moved++;
                int mode=rng.nextInt(3);
                if(mode>0){
                    var t=m.town(r.exile);t.stage=Math.max(2,t.stage);
                    for(int i=0;i<3*DAY;i++){m.turn++;r.defended=mode==1;m.reconcile(true);}
                    if(mode==2){
                        ok(!m.held(h*3)&&r.exile==0&&r.grain==food-12&&r.treasury==cash-6&&
                            !m.dead(h)&&m.captureCapital(h),"funded restoration");restored++;
                    }else{ok(m.held(h*3)&&r.grain==food,"defended");blocked++;}
                }
                for(int i=0;i<n;i++){
                    var t=m.town(r.exile);ok(m.besiegeable(t),"no inaccessible holdout");
                    m.occupy(t,0);m.reconcile(true);
                    ok(m.dead(h)==(i==n-1),"last holding");
                }
            }
            ok(m.dead(h)&&m.held(h*3+1)&&m.held(h*3+2)&&!m.foes(h,0)&&!m.official(h,0)&&
               !m.active(h)&&r.peers.ruler==0&&r.peers.members.isEmpty()&&!m.diplomacy.declared(h),"dissolution");
            long notices=m.annals[h].events.stream().filter(e->e.kind==Annals.Kind.EXTINCTION).count();
            ok(notices==1&&!m.captureCapital(h),"one terminal event");extinct++;
            m=reload(m);
            int launches=m.realms[h].launches;
            for(int i=0;i<64;i++)m.advance(geo,x->true,true);
            ok(m.dead(h)&&m.realms[h].launches==launches&&m.realms[h].peers.members.isEmpty()&&
                m.realms[h].men==0&&m.diplomacy.canDeclare(m,m.diplomacy.preview(m,h))!=Diplomacy.Result.OK,"no resurrection");
            m.validate();
        }
        System.out.printf("Crown replays=%d exiles=%d restorations=%d defended=%d dissolutions=%d%n",games,moved,restored,blocked,extinct);
    }
    static void plots(){
        for(int depth:new int[]{7,9}){
            long mask=0;
            for(int dx=0;dx<63/depth;dx++)for(int dz=0;dz<depth;dz++){
                long bit=PlotSearch.bit(dx,dz,depth);ok((mask&bit)==0,"footing alias");mask|=bit;
            }
            ok(Long.bitCount(mask)==63,"all footing positions accessible");
        }
        ok(PlotSearch.overlap(0,6,7,13)&&!PlotSearch.overlap(0,6,8,14)&&
            !PlotSearch.overlap(8,14,0,6),"foundation clearance");

        for(int h=0;h<=10;h++)for(var line:Goods.lines(h))if(line.kind()==Goods.Kind.BUY)
            ok(line.equals(Goods.retail(h,line.item())),"retail lookup "+h+" "+line.id());
        var set=new HashSet<PlotSearch.Choice>();
        var result=PlotSearch.find(10,71,-32,3,(x,y,z,f)->{
            ok(Math.abs(x-10)<=15&&Math.abs(y-71)<=1&&Math.abs(z+32)<=15,"outside radius");
            ok(set.add(new PlotSearch.Choice(x,y,z,f)),"duplicate");return false;
        });
        ok(result==null&&set.size()==132,"bounded probe");
        var hit=PlotSearch.find(4,65,-5,3,(x,y,z,f)->x==7&&y==64&&z==-5);
        ok(hit!=null&&hit.y()==64&&hit.x()==7,"shallow shift");

        var m=realm(0,Government.PIONEER);m.continent=true;m.turn=1;
        var map=new Survey(1,List.of(),List.of(new Survey.Hub(0,0,0,303,0),new Survey.Hub(1,6100,0,303,0)));
        var point=new Survey.Cell(-442,-72,70,4,8,5,8,0,7);
        ok(!map.available(-442,-72)&&map.seek(m,0,0,id->false)==null&&
            map.exact(m,-442,-72,id->false)==null,"old survey and autonomous gate unchanged");
        ok(!map.fitsCamp(-335,-72)&&map.fitsCamp(-336,-72),"immutable city bounds");
        int other=Survey.tile(-474,-104);
        ok(other!=point.key()&&map.exact(m,-442,-72,id->id==other,point)==null,"off-centre private tile");
        ok(map.exact(m,-442,-72,id->false,new Survey.Cell(-442,-72,70,11,8,5,8,0,7))==null,"slope limit");
        ok(m.pin(map,id->false,-442,-72,3,2,false,point)==Launch.READY&&m.towns.isEmpty(),"read-only local preview");
        ok(m.pin(map,id->false,-442,-72,3,2,true,point)==Launch.READY&&m.town(1).tile()==point.key()&&
            m.town(1).x==-442&&m.town(1).azimuth==2&&map.cells.isEmpty(),"independent precise survey");
        ok(map.exact(m,-442,-72,id->false,point)==null,"occupied tile");
        var second=new Survey.Cell(-506,-72,70,4,8,5,8,0,7);
        ok(map.exact(m,-506,-72,id->false,second)!=null,"non-overlapping neighbouring cell");
        set.clear();
        ok(PlotSearch.camp(0,0,2,(x,z)->{
            ok(set.add(new PlotSearch.Choice(x,0,z,2)),"distinct camp sites");return Integer.MIN_VALUE;
        })==null&&set.size()==49,"bounded camp advisor");
    }
    static final Cooperative.Capacity FULL=new Cooperative.Capacity(4,2,2,2);
    static final Cooperative.Capacity NONE=new Cooperative.Capacity(0,0,0,0);
    static void receipts(){
        var stock=new Stores();var w=stock.warehouse;
        var dock=new PublicDock(stock,0,120,false);
        ok(dock.deliver(1,20)==0,"missing address");
        w.add(0,1);stock.grain=20;
        ok(stock.reserve("orders",5,0,0),"reserve food");
        ok(dock.emergency(6)==3&&stock.grain==12&&stock.release("orders")&&stock.grain==17,"protected food");
        ok(new PublicDock(stock,0,20,true).emergency(1)==0,"sealed");
        ok(new PublicDock(stock,1,20,false).deliver(2,20)==0,"wrong district");
        var people=new People();var market=new Cooperative();people.markets.put(0,market);
        var a=people.register(new UUID(0,1),"worker1",0,1);
        var b=people.register(new UUID(0,2),"worker2",0,1);
        var child=people.register(new UUID(0,3),"child",0,1);
        a.partner=b.id;b.partner=a.id;child.first=a.id;child.second=b.id;child.adult=Long.MAX_VALUE;
        a.account.role=1;a.account.delivered=6;
        market.step(people,people.at(0),1,1200,true,FULL,dock);
        ok(market.produced==0&&a.account.earned>0&&a.account.delivered==0,"one shift for physical receipts");
        long coins=a.account.cash+b.account.cash;int pantry=a.account.pantry+b.account.pantry;
        long ticket=a.arrive();
        ok(people.death(a,ticket,1210)&&!people.death(a,ticket,1211),"one estate per identity");
        ok(b.account.cash==coins&&b.account.pantry==pantry&&a.account.cash==0,"spousal estate");
        ok(people.death(b,b.arrive(),1212)&&child.account.cash==coins+9,"child estate");
        ok(people.death(child,child.arrive(),1213)&&market.reclaimed==coins+9,"escheat");
        market.step(people,people.at(0),2,2400,true,FULL,dock);
        ok(market.produced==0,"no workers");
        var again=gson.fromJson(gson.toJson(people),People.class);again.rebuild();
        ok(again.at(0).isEmpty()&&again.markets.get(0).relief+market.till==90,"estate reload");
    }
    static void resources(){
        var p=new People();var s=new Stores();s.warehouse.add(0,1);
        var m=new Cooperative();p.markets.put(0,m);
        for(int i=0;i<30;i++)p.register(new UUID(1,i),"crew/"+i,0,1);
        var jobs=new Cooperative.Capacity(0,0,1,1);
        var newForest=new Cooperative();newForest.capacity(jobs,1,true);
        ok(newForest.timber==36&&newForest.restored==0,"no first-day regrowth bonus");
        for(int t=1;t<=600;t++){
            var capacity=t<=20||t==501?NONE:jobs;
            m.step(p,p.at(0),t,t*1200L,true,capacity,new PublicDock(s,0,30,false));
            if(t==20)ok(m.produced+m.cut+m.extracted==0,"no facility");
            if(t==480)ok(m.ore==0&&m.extracted==240,"finite ore");
            if(t==500){p=gson.fromJson(gson.toJson(p),People.class);p.rebuild();m=p.markets.get(0);}
            ok(m.logged<=12&&m.mined<=12&&m.valid()&&s.valid(),"capacity and physical stock");
        }
        ok(m.ore==0&&s.stone==240&&m.produced==0&&m.restored>0&&m.cut==s.wood,"no ore reset");
        m.capacity(new Cooperative.Capacity(0,0,1,2),601,true);
        ok(m.ore==240,"added mine");
        int wood=s.wood;s.receive(2,s.room(2));s.receive(3,s.room(3));
        long cut=m.cut,stone=m.extracted;
        for(int t=601;t<=620;t++)m.step(p,p.at(0),t,t*1200L,true,jobs,new PublicDock(s,0,30,false));
        ok(wood>0&&cut==m.cut&&stone==m.extracted&&m.valid(),"full warehouse doesn't consume reserves");
    }
    static void stress(int runs){
        long[] hours=new long[3],late=new long[3],maxCash=new long[3],depleted=new long[3];
        for(int seed=0;seed<runs;seed++){
            int mode=seed%3;var random=new Random(seed+307);
            var p=new People();var m=new Cooperative();p.markets.put(0,m);
            var s=new Stores();s.grain=60;s.warehouse.add(0,1);
            int count=12+random.nextInt(49);
            for(int i=0;i<count;i++){
                var person=p.register(new UUID(random.nextLong(),random.nextLong()),"resident/"+i,0,1);
                person.account.role=i%7<3?i%7+1:0;
                if(i%5==4){person.adult=Long.MAX_VALUE;person.first=p.at(0).get(i-1).id;}
                person.skill=i%3==1?24:0;
            }
            long eaten=0;
            for(int t=1;t<=600;t++){
                long now=1200L*t;
                boolean sealed=mode==1&&t>120&&t<=320;
                var capacity=mode==2&&t<=240?new Cooperative.Capacity(0,1,1,1):FULL;
                for(var v:p.at(0))v.body.advance(1200,t%20>=12?Body.Effort.SLEEP:t%20<4?Body.Effort.WORK:Body.Effort.IDLE,true);
                var dock=new PublicDock(s,0,count,sealed);
                m.step(p,p.at(0),t,now,!sealed,capacity,dock);
                long copper=m.till+m.relief,food=m.bread+s.grain;
                for(var v:p.at(0)){
                    if(v.body.hungry&&Cooperative.serve(p,v,now))eaten++;
                    if(v.body.energy==0){hours[mode]++;if(t>500)late[mode]++;}
                    copper+=v.account.cash;
                    maxCash[mode]=Math.max(maxCash[mode],v.account.cash);
                }
                for(var v:p.at(0))food+=v.account.pantry;
                ok(m.valid()&&s.valid()&&s.grain>=PublicDock.FLOOR&&copper==30*count&&food+eaten==60+m.produced&&
                    m.cut==s.wood&&m.extracted==s.stone,"reconciliation seed="+seed+" turn="+t);
                if(t==300&&seed%10==0){
                    p=gson.fromJson(gson.toJson(p),People.class);p.rebuild();m=p.markets.get(0);
                    s=gson.fromJson(gson.toJson(s),Stores.class);
                }
            }
            if(m.till==0)depleted[mode]++;
        }
        for(int i=0;i<3;i++)System.out.printf("Real warehouse mode=%d zeroEnergyWatches=%d finalFiveDays=%d maxCash=%d emptyTills=%d%n",i,hours[i],late[i],maxCash[i],depleted[i]);
        ok(hours[0]==0&&hours[1]>0&&hours[2]>0&&maxCash[0]>24,"meaningful shocks and paid labour");
        ok(late[0]+late[1]+late[2]==0,"recovery");
    }
    static void settledContinent(Survey geo){
        int falls=0,holdings=0;
        for(int seed=0;seed<10;seed++){
            var m=new Expanse();m.continent=true;
            Outfarm.appoint(m,new UUID(98,seed+1),geo.hubs);
            for(int i=0;i<180+seed*35;i++)m.advance(geo,x->false,true);
            m=reload(m);
            for(int j=0;j<7;j++){
                int h=(j+seed)%7+1;
                var p=m.diplomacy.pair(0,h);
                if(p.pending!=null)p.mark(m.turn,Diplomacy.Reason.CROWN);
                if(!m.diplomacy.declared(h))m.diplomacy.regicide(m,h);
                ok(m.captureCapital(h),"developed capital");
                while(!m.dead(h)){
                    var t=m.town(m.realms[h].exile);
                    ok(m.besiegeable(t),"developed refuge");
                    var b=m.contest(t.id);
                    if(b!=null)m.standDown(b.attacker,b.defender);
                    m.occupy(t,0);m.reconcile(true);holdings++;
                }
                m=reload(m);falls++;
            }
            for(int i=0;i<200;i++){
                m.advance(geo,x->false,true);
                m.validate();
            }
            for(int h=1;h<=7;h++)ok(m.dead(h)&&m.count(h)==0&&m.realms[h].peers.ruler==0,"stays extinct");
            ok(m.journeys.stream().noneMatch(j->j.house>0)&&m.wars.isEmpty(),"no orphan wars or merchants");
        }
        System.out.println("Established continents=10 fallen kingdoms="+falls+" transferred holdings="+holdings);
    }
    static void physical(){
        int zero=0,low=0,empty=0;
        for(int seed=0;seed<20;seed++){
            var p=new People();var m=new Cooperative();p.markets.put(0,m);
            var s=new Stores();s.grain=60;var bay=s.warehouse.add(0,1);
            int n=28+seed;
            for(int i=0;i<n;i++)p.register(new UUID(2,i+1),"field/"+i,0,1).account.role=1;
            long receipts=0,eaten=0;
            for(int t=1;t<=600;t++){
                long now=t*1200L;
                for(var v:p.at(0)){
                    v.body.advance(1200,t%20>=12?Body.Effort.SLEEP:Body.Effort.WORK,true);
                    if(Math.floorMod(v.id.hashCode(),20)==t%20){
                        int sent=s.warehouse.put(s,bay,1,6,"physical bread");
                        receipts+=sent;m.delivered(1,sent);v.account.delivered+=sent;
                    }
                }
                m.step(p,p.at(0),t,now,true,FULL,new PublicDock(s,0,n,false));
                long accounted=s.grain+m.bread;
                for(var v:p.at(0)){
                    if(v.body.hungry&&Cooperative.serve(p,v,now))eaten++;
                    if(v.body.energy==0)zero++;
                    if(v.body.energy<=200&&s.grain>100)low++;
                    accounted+=v.account.pantry;
                }
                ok(accounted+eaten==60+m.produced+receipts,"two sources of food");
            }
            if(m.till==0)empty++;
        }
        ok(zero==0&&low==0&&empty==0,"physical co-op supply");
        System.out.printf("Physical-only shifts zeroEnergy=%d lowWithSurplus=%d emptyTills=%d%n",zero,low,empty);
    }
    static void stewardTests(int runs){
        var player=new UUID(1,42);
        var legacy=gson.toJsonTree(new Expanse()).getAsJsonObject();
        legacy.remove("steward");legacy.addProperty("edition",22);
        var m=gson.fromJson(legacy,Expanse.class);m.validate();
        var order=m.steward;
        ok(order.mode==0&&!order.running&&order.issuer==null,"old world opts out");
        ok(!order.configure(player,false,0,1,3,31,48)&&!order.configure(player,true,0,1,0,31,48)&&
           !order.configure(player,true,0,1,3,256,48)&&!order.configure(player,true,0,1,3,1,1000),"reject unauthorized settings");
        ok(order.configure(player,true,0,1,1,1,24),"away");
        ok(!order.configure(player,true,0,2,3,1,144),"stale edit");
        for(int i=0;i<199;i++)ok(!order.tick(player,true,false),"boundary debounce");
        ok(order.tick(player,true,false)&&!order.tick(player,true,true),"away then home");
        var stores=m.realms[0];
        var bay=stores.warehouse.add(0,777L);
        ok(stores.reserve("build/7",0,12,5)&&stores.bind("build/7",bay),"prepaid batch");
        int available=stores.wood;
        ok(!stores.collectBuilding("build/7",778L,12,5)&&!stores.collectBuilding("build/7",777L,10,5),"wrong pickup");
        bay.broken=true;
        ok(!stores.collectBuilding("build/7",777L,12,5),"depot lost");
        bay.broken=false;
        ok(stores.collectBuilding("build/7",777L,12,5)&&!stores.collectBuilding("build/7",777L,12,5)&&
           stores.wood==available&&stores.held(2)==0&&order.used==0,"one prepaid handoff");
        var t=add(m,0,1);
        ok(Stewardship.paidRank(m,t),"funded stage");
        t.made=1;t.surveyed=true;
        ok(!Stewardship.paidRank(m,t)&&Stewardship.autonomous(m,t),"civil town");
        t.autonomy=2;ok(!Stewardship.autonomous(m,t),"manual rule");
        t.autonomy=0;t.lord=1;ok(!Stewardship.autonomous(m,t),"vassal");
        t.lord=0;t.occupier=1;t.stage=2;ok(!Stewardship.paidRank(m,t)&&!Stewardship.autonomous(m,t),"lost town");
        int builds=0,refused=0;
        int[] timber={12,10,16,16,18,14,12,18},stone={5,8,12,8,10,8,6,14},limits={24,48,96,144};
        for(int seed=0;seed<runs;seed++){
            var rnd=new Random(seed*1879L);
            var sim=new Expanse();var s=sim.steward;
            int scope=1+rnd.nextInt(3),mask=1+rnd.nextInt(255),limit=limits[rnd.nextInt(4)];
            ok(s.configure(player,true,0,2,scope,mask,limit),"configure");
            ok(!s.tick(new UUID(7,8),true,false)&&!s.tick(null,false,false)&&!s.tick(player,false,false),"no proxy");
            ok(s.tick(player,true,true),"always");
            int next=1;
            for(int day=0;day<4;day++){
                sim.turn=day*20+1;
                var r=sim.realms[0];
                ok(r.reserve("other",1,1,1),"reserve");
                int cost=0;
                for(int i=0;i<16;i++){
                    if(i==8){
                        int used=s.spentToday(sim.turn);
                        ok(s.configure(player,false,s.revision,0,scope,mask,limit)&&!s.running,"stop");
                        ok(s.configure(player,true,s.revision,2,scope,mask,limit)&&s.tick(player,true,false)&&
                           s.spentToday(sim.turn)==used,"toggle cannot reset");
                    }
                    int k=rnd.nextInt(8);boolean capital=rnd.nextBoolean();
                    int w=timber[k],b=stone[k],wood=r.wood,rock=r.stone,food=r.grain;
                    boolean expected=(scope&(capital?1:2))!=0&&(mask&(1<<k))!=0&&cost+w+b<=limit&&
                        wood>=w+12&&rock>=b+8&&food>=14;
                    var kind=Stewardship.Task.values()[k];
                    boolean signed=s.fund(sim,kind,capital,w,b,next,73,-4);
                    ok(expected==signed,"independent purchase oracle");
                    if(signed){
                        ok(!s.fund(sim,kind,capital,w,b,next,73,-4),"duplicate debit");
                        cost+=w+b;builds++;next++;
                    }else refused++;
                    ok(s.spentToday(sim.turn)==cost&&r.wood==wood-(signed?w:0)&&r.stone==rock-(signed?b:0)&&
                       r.grain==food-(signed?2:0)&&r.held(1)==1&&r.held(2)==1&&r.held(3)==1,"conservation");
                }
                ok(r.collect("other","planned"),"other reservations intact");
                r.accept(2,32,"delivery");r.accept(3,26,"delivery");r.accept(1,8,"delivery");
                sim.turn+=19;ok(s.spentToday(sim.turn)==cost,"last watch");
                if(day==1&&seed%10==0){
                    sim=reload(sim);s=sim.steward;
                    ok(!s.running&&s.tick(player,true,false)&&s.spentToday(sim.turn)==cost,"reload");
                }
            }
            ok(s.valid(sim.turn)&&s.started==next-1,"ledger");
        }
        System.out.printf("Steward replays=%d days=%d funded=%d declined=%d%n",runs,runs*4,builds,refused);
    }
    static void dispatches(int runs){
        var m=new Expanse();var feed=new CourtPost.Feed();var in=new CourtPost.Inbox();
        var home=add(m,0,2);var foreign=add(m,1,2);
        m.note(0,-1,4,home,"旧消息");foreign.grainDebt=1;
        in.receive(feed.poll(m,id->false));
        ok(in.open().isEmpty()&&in.history().isEmpty()&&!in.tick(),"no historical or foreign pop-up");
        m.note(1,-1,4,foreign,"foreign");m.note(0,1,3,foreign,"war");
        ok(feed.poll(m,id->false)==null,"domestic events only");
        m.note(0,-1,1,home,"营建完工");in.receive(feed.poll(m,id->false));
        ok(in.tick()&&in.visible().kind()==CourtPost.Kind.WORKS,"construction bulletin");
        home.grainDebt=2;in.receive(feed.poll(m,id->false));
        ok(in.tick()&&in.visible().kind()==CourtPost.Kind.HUNGER,"urgent interrupts routine");
        home.grainDebt=0;in.receive(feed.poll(m,id->false));
        ok(in.visible()==null&&!in.tick(),"withdraw before timeout");
        home.lord=1;home.waiting=2;home.local.grain=110;
        in.receive(feed.poll(m,id->false));ok(in.tick()&&in.visible().kind()==CourtPost.Kind.TIMBER,"timber");
        home.local.wood=110;
        in.receive(feed.poll(m,id->false));ok(in.tick()&&in.visible().kind()==CourtPost.Kind.STONE,"stone");
        home.accounts.owed=10;home.local.grain=5;home.writ=new Writ(Decree.request(m,home,Decree.Action.DEMAND,0,50));
        home.writ.state=Writ.State.PETITION;
        m.note(0,-1,0,home,"duplicate reply");in.receive(feed.poll(m,id->false));
        ok(in.history().size()==1&&in.tick()&&in.extra()==1&&in.visible().kind()==CourtPost.Kind.WRIT&&
            in.visible().stamp()==m.turn+5&&in.open().get(1).kind()==CourtPost.Kind.APPEAL,"one card for simultaneous requests");
        for(int k=0;k<3;k++){m.turn++;in.receive(feed.poll(m,id->false));ok(!in.tick(),"no replay on countdown");}
        ok(in.turn()==3&&CourtPost.hearing(m,home),"live deadline");
        home.occupier=1;in.receive(feed.poll(m,id->false));
        ok(in.open().isEmpty()&&in.visible()==null&&!CourtPost.hearing(m,home),"ownership change withdraws");
        in.mode(CourtPost.Mode.URGENT);m.note(0,-1,2,null,"treasury");in.receive(feed.poll(m,id->false));
        ok(!in.tick()&&in.history().size()==2,"filter preserves history");
        in.receive(feed.poll(m,id->id==0));ok(in.tick()&&in.visible().kind()==CourtPost.Kind.ALARM,"bell");
        in.mode(CourtPost.Mode.OFF);m.govern(19,true);in.receive(feed.poll(m,id->false));
        ok(!in.tick()&&in.visible()==null&&in.open().get(0).kind()==CourtPost.Kind.REVOLT,"mute");
        in.mode(CourtPost.Mode.ALL);m.govern(16,false);in.receive(feed.poll(m,id->false));
        ok(in.tick()&&in.visible().kind()==CourtPost.Kind.LOW,"loyalty");
        for(int i=0;i<CourtPost.Inbox.DURATION;i++)ok(!in.tick(),"only one chime");
        ok(in.visible()==null,"automatic dismissal");
        m.govern(80,false);
        for(int i=0;i<150;i++)m.note(0,-1,1,null,"完工"+i);
        in.receive(feed.poll(m,id->false));
        ok(in.history().size()==24&&in.history().get(0).detail().equals("完工149")&&in.tick()&&in.extra()==23,"bounded report burst");
        in.reset();feed.reset();in.receive(feed.poll(m,id->false));
        ok(in.history().isEmpty()&&!in.tick(),"logout clears mail");
        int cards=0;
        for(int seed=0;seed<runs;seed++){
            var random=new Random(90123L+seed);var world=new Expanse();var queue=new CourtPost.Inbox();
            var source=new CourtPost.Feed();int n=1+random.nextInt(32);
            for(int i=0;i<n;i++)add(world,0,2);
            var town=world.towns.get(random.nextInt(n));
            for(int phase=0;phase<8;phase++){
                world.turn+=1;town.grainDebt=phase%2==0?1:0;
                var packet=source.poll(world,id->false);
                ok(packet!=null,"transition");queue.receive(packet);
                for(int j=0;j<4;j++)ok(source.poll(world,id->false)==null,"idle polling");
                if(phase%2==0){
                    ok(queue.tick()&&queue.visible().town()==town.id&&queue.open().size()==1,"right town");
                    cards++;
                    for(int j=0;j<random.nextInt(18)+1;j++)ok(!queue.tick(),"stable request");
                }else ok(!queue.tick()&&queue.visible()==null&&queue.open().isEmpty(),"resolved");
            }
        }
        System.out.printf("Court mail replays=%d distinct petitions=%d repeated notifications=0%n",runs,cards);
    }
    // These fixtures isolate dispatches from construction time and production.
    // The long-running FrontierChecks also exercise the unmodified economy.
    static void expansion(int runs){
        var cells=new ArrayList<Survey.Cell>();
        for(int row=0;row<16;row++)for(int col=0;col<20;col++)
            cells.add(new Survey.Cell(928+256*col,32+256*row,70,1,8,8,8,0,0));
        var hubs=List.of(new Survey.Hub(0,0,0,303,0),new Survey.Hub(1,6400,0,303,0));
        var geo=new Survey(136,cells,hubs);
        var m=new Expanse();m.continent=true;
        var names=new HashSet<String>();var used=new HashSet<Integer>();
        for(int n=1;n<=cells.size();n++){
            var r=m.realms[0];var c=cells.get(n-1);
            m.turn=r.next;
            if(n==5||n==33){
                ok(m.pin(geo,k->true,c.x(),c.z(),1,0,true)==Launch.NO_SITE,"protected pin");
                ok(m.pin(geo,k->false,c.x(),c.z(),1,0,false)==Launch.READY&&m.towns.size()==n-1,"preview after reload");
            }
            ok(m.pin(geo,k->false,c.x(),c.z(),1,0,true)==Launch.READY,"pin "+n);
            var t=m.town(n);
            ok(t.pinned&&names.add(t.name)&&r.launches==n&&!m.charter,"identity "+n);
            for(int i=0;i<5;i++){
                int post=Army.townPost(n,i);
                ok(used.add(post)&&Army.postTown(post)==n&&Army.serviceTown(post)==0&&
                    !Army.stationSlot(post)&&(n>32||post==2000+8*n+i),"guard address");
            }
            int loan=Army.servicePost(n);
            ok(used.add(loan)&&Army.serviceTown(loan)==n&&Army.postTown(loan)==0&&!Army.stationSlot(loan),"loan address");
            for(int i=0;i<Expedition.SIZE;i++){
                int st=Army.stationPost(n,i);
                ok(used.add(st)&&Army.stationSlot(st)&&Army.postTown(st)==0&&Army.serviceTown(st)==0&&!Army.address(st),"station address");
            }
            for(int i=0;i<3;i++){
                int esc=Army.escortPost(n,i);
                ok(used.add(esc)&&!Army.stationSlot(esc)&&Army.postTown(esc)==0&&Army.serviceTown(esc)==0&&!Army.address(esc),"escort address");
            }
            t.stage=3;t.residents=6;
            if(n==4||n==32||n==128||n==256||n==cells.size())m=reload(m);
        }
        ok(m.town(320).id==320&&m.town(1).id==1&&m.log.size()==100,"large save");
        m.turn=m.realms[0].next;m.permit(true);
        ok(m.preview(geo,k->false)==Launch.NO_SITE,"all land actually occupied");
        var mail=CourtPost.pending(m,k->true);
        ok(mail.size()>=320&&mail.stream().anyMatch(x->x.town()==320),"large court batch");
        for(int seed=0;seed<runs;seed++){
            // Eight owners with four paid charters each, choosing a fifth on a
            // fresh survey. Blocked tiles and the previous column still matter.
            var sim=new Expanse();sim.continent=true;sim.permit(true);
            var land=new Survey(seed,cells,List.of(new Survey.Hub(0,0,0,303,0),
                new Survey.Hub(1,6400,0,303,0)));
            for(int i=0;i<32;i++){
                var t=new Town(i%8,true);t.id=i+1;t.stage=3;t.residents=5;
                var site=cells.get(i);t.x=site.x();t.z=site.z();t.name="Old "+t.id;
                sim.towns.add(t);sim.realms[t.builder].launches++;
            }
            var owner=sim.realms[seed%8];sim.turn=100;
            ok(sim.attempt(land,owner,k->true)==Launch.NO_SITE,"no land");
            sim.turn=owner.next;
            ok(sim.send(land,owner,k->false)&&owner.launches==5&&sim.town(33).builder==owner.id,"fifth automatic");
            ok(sim.attempt(land,owner,k->false)==Launch.WAIT,"cooldown retained");
            sim.turn=owner.next;
            ok(sim.attempt(land,owner,k->false)==Launch.PREVIOUS,"unsettled column");
        }
        byte[] bytes=gson.toJson(m).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var frames=new AtlasFrames();byte[] result=null;
        ok(bytes.length>AtlasFrames.FRAME,"multiple frames required");
        for(int p=0;p<bytes.length;p+=AtlasFrames.FRAME){
            result=frames.accept(bytes.length,p,AtlasFrames.pack(bytes,p));
            ok((result!=null)==(p+AtlasFrames.FRAME>=bytes.length),"atomic map update");
        }
        ok(Arrays.equals(result,bytes),"snapshot intact");
        try{frames.accept(bytes.length,AtlasFrames.FRAME,AtlasFrames.pack(bytes,AtlasFrames.FRAME));
            throw new AssertionError("orphan frame");}catch(IllegalArgumentException expected){}
        System.out.println("Expansion replays="+runs+" fifth and #33, pinned="+m.towns.size()+
            " reloads=5, unique posts="+used.size()+", framed bytes="+bytes.length);
    }

    static void fiscal(Survey geo){
        var m=new Expanse();var r=m.realms[0];var f=r.fiscal;
        ok(r.reserve("one",3,4,2)&&r.release("one"),"released pledge");
        ok(r.reserve("two",3,4,2)&&r.collect("two","pickup")&&!r.collect("two","pickup"),"collect once");
        ok(r.accept(1,2,"paid")==2&&r.issue(0,2,0,"work"),"income and expense");
        f.close(DAY);
        ok(f.samples()==1&&f.net(1)==-1&&f.net(2)==-6&&f.net(3)==-2,"signed receipts only");
        for(int d=2;d<=5;d++)f.close(d*DAY);
        ok(f.net(2)==-6&&f.samples()==5,"five full days");
        f.close(6*DAY);
        ok(f.net(2)==0&&f.samples()==5&&f.valid(6*DAY),"drop oldest day");
        m.turn=121;r.grain=10;f.plan(m,r);
        var mail=new CourtPost.Feed();
        ok(mail.poll(m,k->false).open().stream().anyMatch(l->l.kind()==CourtPost.Kind.SHORTAGE)&&
            mail.poll(m,k->false)==null,"one crisis notice");
        r.grain=24;
        for(int i=0;i<3;i++){m.turn++;f.plan(m,r);ok(f.stressed(),"premature recovery");}
        m.turn++;f.plan(m,r);ok(!f.stressed()&&!f.canStart(m,r),"restored but not fully funded");
        m.permit(true);
        var cell=new Survey.Cell(928,32,70,1,8,8,8,0,0);
        var map=new Survey(136,List.of(cell),List.of(new Survey.Hub(0,0,0,303,0),new Survey.Hub(1,6400,0,303,0)));
        ok(m.preview(map,k->false)==Launch.FISCAL,"automated budget");
        ok(m.pin(map,k->false,928,32,1,0,true)==Launch.READY,"manual risk");
        ok(f.free(m,r,2)==r.wood-f.timber-20,"unpaid charter cost");
        var old=gson.toJsonTree(m).getAsJsonObject();old.addProperty("edition",23);
        for(var entry:old.getAsJsonArray("realms"))entry.getAsJsonObject().remove("fiscal");
        for(var entry:old.getAsJsonArray("towns"))entry.getAsJsonObject().remove("work");
        var migrated=reload(gson.fromJson(old,Expanse.class));
        ok(migrated.realms[0].grain==24&&migrated.realms[0].fiscal.samples()==0&&
            migrated.town(1).work.ore==240&&migrated.town(1).pinned,"upgrade in place");

        m=new Expanse();r=m.realms[0];var t=add(m,0,3);
        t.order=100;t.claimed=true;t.residents=10;
        m.turn=4;t.work.step(m,t,k->true);
        ok(t.work.shifts==0,"no road");
        t.work.present=true;t.work.step(m,t,k->false);
        ok(t.work.shifts==0,"no production through a loaded gate");
        t.work.present=false;t.work.step(m,t,k->false);t.work.step(m,t,k->false);
        ok(t.work.shifts==1&&t.work.ore<240&&r.grain>80,"one harvest per shift");
        for(int i=5;i<=1500;i++){
            m.turn=i;r.grain=r.wood=r.stone=0;t.work.step(m,t,k->false);
        }
        ok(t.work.ore==0&&t.work.valid(m.turn),"finite quarry");
        var co=new Cooperative();
        t.work.transfer(co,m.turn);t.work.transfer(co,m.turn);
        co.capacity(new Cooperative.Capacity(1,1,1,1),m.turn,true);
        ok(co.valid()&&co.ore==0&&co.extracted==240&&co.cut==t.work.cut,"same lease on materialisation");
        long ran=t.work.shifts;m.turn=1504;t.work.step(m,t,k->false);
        ok(t.work.shifts==ran,"one-way handoff");
        m=new Expanse();cart(m,geo);
        var home=add(m,1,6);var hungry=add(m,1,3);
        home.order=100;home.local.grain=110;home.lord=m.realms[1].peers.members.get(0).id;
        hungry.lord=m.realms[1].peers.members.get(1).id;
        m.turn=DAY+1;Manors.relay(m,k->true);
        ok(!hungry.accounts.supplying(),"no aid on a closed route");
        Manors.relay(m,k->false);Manors.relay(m,k->false);
        ok(home.local.grain==100&&hungry.accounts.supplying()&&hungry.local.grain==0,"one real cargo");
        m.turn+=2;hungry.accounts.step(m,hungry);
        ok(!hungry.accounts.supplying()&&hungry.local.grain==10,"relief received");
        // 12 forts previously asked for 50 soldiers every other watch.
        // The roster is limited to 45, so those hires could never arrive.
        m=new Expanse();m.turn=1;r=m.realms[0];
        for(int i=0;i<12;i++){var fort=add(m,0,6);fort.order=100;fort.residents=15;}
        r.men=45;r.treasury=42;
        m.advance(geo,k->true,false);
        ok(r.men==45&&r.levy==0&&r.treasury==42,"no pay for discarded recruits");
        r.men=20;r.treasury=8;m.turn=3;m.advance(geo,k->true,false);
        ok(r.levy==0&&r.treasury==8,"guard expansion cannot spend the relief reserve");
        m=new Expanse();r=m.realms[0];var market=add(m,0,4);
        market.order=100;market.claimed=true;market.residents=10;r.treasury=0;
        m.turn=4;market.work.step(m,market,k->true);
        ok(r.treasury==0,"no market without a road");
        market.work.step(m,market,k->false);market.work.step(m,market,k->false);
        ok(r.treasury==1&&market.work.foodToday==market.work.harvest+2&&r.grain==80+market.work.harvest,
            "sell two actual surplus, never also deposit them");
        market.commission=5;
        ok(r.fiscal.free(m,r,2)==r.wood-r.fiscal.timber-42,"signed defensive works take priority");
        System.out.println("Fiscal: pay, market, signed works, rolling accounts, manual charter, recovery, edition 23, finite mine, handover, backhaul, relief PASS");
    }

    private static void cart(Expanse m,Survey geo){
        Outfarm.appoint(m,new UUID(11,158),geo.hubs);
        var r=m.realms[1];var cart=r.outfarm;
        cart.step(r,1,k->false);
        r.wood+=r.room(2);int wood=r.wood;r.grain=0;
        for(int i=2;i<=80;i++)cart.step(r,i,k->false);
        ok(cart.valid(1,80)&&r.wood==wood&&cart.woodAboard>0&&cart.received>0,"full wood bay must not block bread");
    }

    public static void main(String[] args)throws Exception{
        var geo=OutfarmChecks.mainland();
        governments(geo);
        standards(geo);
        fiscal(geo);
        expansion(args.length==0?1000:Integer.parseInt(args[0]));
        dispatches(args.length==0?1000:Integer.parseInt(args[0]));
        stewardTests(args.length==0?1000:Integer.parseInt(args[0]));
        receipts();physical();resources();stress(args.length==0?30:Integer.parseInt(args[0]));
        plots();succession(geo);posts();siege();settledContinent(geo);crowns(geo,args.length==0?120:Integer.parseInt(args[0]));
    }
}
