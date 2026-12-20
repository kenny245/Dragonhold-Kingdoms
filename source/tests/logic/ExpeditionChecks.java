package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expedition.*;
import static realm.kingdoms.FrontierChecks.copy;

/** The four independent branches in §12.7 share only the initial state.
 * Geography is derived from the travel rate and the effective watch length. */
final class ExpeditionChecks {
    private static final UUID OWNER=new UUID(5,8);
    private static final Point HOME=new Point(Kind.CAPITAL,0,0,0,0,70,0,"Home");
    private static final Point ROAD=new Point(Kind.ROAD,1,0,0,2*Expanse.DAY*SPEED,70,0,"Road");
    private static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
    private static Expanse start(){
        var m=new Expanse();m.realms[0].grain=60;
        for(int i=0;i<10;i++){
            var g=m.army.enlist(new UUID(7,i+1),i,i>=4&&i<7?2:1,0,70,0,24);
            m.army.arrange(g,i<4?1:i<7?2:3,false);g.name="Sentry "+i;
        }
        m.realms[0].men=10;return m;
    }
    private static Plan plan(Expanse m,int count,Duty type,Point to){
        return Expedition.quote(m,OWNER,type,HOME,to,null,m.army.roll.values().stream().limit(count).toList(),
            0,false,false,true,12,25,0,0);
    }
    private static Expedition issue(Expanse m,int count){
        var q=plan(m,count,Duty.MARCH,ROAD);
        require(q.result==Result.READY&&q.food==5*count&&q.days==5,"derived five-day quote "+q.result);
        var march=Expedition.launch(m,q);
        require(march!=null&&Expedition.launch(m,q)==null&&m.realms[0].grain==60-count*5,"unique reservation");
        require(plan(m,count,Duty.MARCH,ROAD).result==Result.OCCUPIED,"no double enlistment");
        return march;
    }
    private static void walk(Expanse m,int watches){
        for(int i=0;i<watches;i++){
            m.turn++;
            Expedition.advance(m,true);
            Expedition.advance(m,true);
        }
    }
    private static void check(Expanse m,int stock,int spent,int returned,int dead,int resting){
        m=copy(m);
        var e=m.army.reports.get(0);
        require(m.army.marches.isEmpty()&&e.stage==Stage.CLOSED,"closed report");
        require(e.spent==spent&&e.returned==returned&&e.supply()==0&&m.realms[0].grain==stock,
            "ration arithmetic "+e.spent+"/"+e.returned+"/"+m.realms[0].grain);
        require(m.army.roll.size()==10-dead&&m.realms[0].loss==dead&&m.realms[0].men==10-dead&&
            m.army.roll.values().stream().filter(g->g.ready()&&!g.detached()).count()==10-dead-resting,"roll balance");
        require(e.members.stream().filter(v->v.fate==Fate.RETURNED).count()==4-dead&&
            e.members.stream().filter(v->v.fate==Fate.FALLEN).count()==dead,"report names");
        System.out.println("P5 ration audit stock="+stock+" eaten="+spent+" returned="+returned+" fallen="+dead+" resting="+resting);
    }
    private static void rations(){
        var m=start();var e=issue(m,4);
        e.signal(m,Signal.RECALL,null,true);walk(m,1);check(m,60,0,20,0,0);
        m=start();e=issue(m,4);
        e.depart(m);walk(m,Expanse.DAY);
        m=copy(m);e=m.army.mission(1);e.signal(m,Signal.RECALL,null,true);
        require(e.stage==Stage.HOMEBOUND&&e.left()==4&&e.supply()==16,"recall starts real return");
        walk(m,Expanse.DAY);check(m,52,8,12,0,0);
        m=start();e=issue(m,4);e.depart(m);
        walk(m,Expanse.DAY*2);
        e.members.get(2).injured=true;e.members.get(2).health=15;m.army.roll.get(2).health=15;
        m=copy(m);walk(m,Expanse.DAY*3);check(m,40,20,0,0,1);
        walk(m,Expanse.DAY);
        require(m.army.roll.get(2).ready()&&m.army.roll.get(2).health==15,"rest does not invent health");
        m=start();e=issue(m,4);e.depart(m);walk(m,Expanse.DAY*2);
        var captain=e.members.get(0).person;e.kill(m,captain,false);e.kill(m,captain,false);
        require(e.leader!=0&&e.relieved&&e.supply()==12,"one succession and no lost pooled rations");
        m=copy(m);walk(m,Expanse.DAY*3);check(m,43,17,3,1,0);
    }
    private static void race(){
        var revoked=start();var pending=issue(revoked,4);
        require(revoked.realms[0].release(pending.ticket())&&revoked.realms[0].issue(60,0,0,"warehouse emptied"),"stock seized");
        revoked=copy(revoked);walk(revoked,1);revoked=copy(revoked);
        require(revoked.realms[0].grain==0&&revoked.army.marches.isEmpty()&&revoked.army.reports.get(0).result==Result.UNSUPPLIED&&
            revoked.army.roll.values().stream().noneMatch(Army.Guard::detached),"revoked before restart releases duty without credit");
        var m=start();var quote=plan(m,7,Duty.MARCH,ROAD);
        require(m.realms[0].issue(26,0,0,"food for civilians")&&Expedition.launch(m,quote)==null&&
            plan(m,7,Duty.MARCH,ROAD).result==Result.NO_FOOD,"civilian withdrawal expires quote");
        m=start();var e=issue(m,7);require(!m.realms[0].issue(26,0,0,"late civilian")&&m.realms[0].grain==25,
            "cannot consume reserved food twice");
        e.depart(m);walk(m,20);e.lost=3;e.signal(m,Signal.RECALL,null,true);
        m.realms[0].accept(1,350,"full store");
        walk(m,20);
        require(e.stage==Stage.HOMEBOUND&&e.supply()==18&&e.left()==0,"warehouse refuses tail, no duplicate men");
        m.realms[0].issue(18,0,0,"make room");walk(m,2);
        require(e.stage==Stage.CLOSED&&e.returned==18&&e.spent==14&&e.lost==3,"one delayed intake");
        m=start();e=issue(m,4);e.depart(m);
        for(int i=0;i<100;i++){
            var g=m.army.roll.get(0);g.seen=m.turn+1;
            int before=g.x;walk(m,1);require(g.x==before,"visible body did not receive remote movement");
            m=copy(m);
        }
        System.out.println("P5 supply race, partial intake, lost rations and 100 observed handoffs pass");
    }
    private static Expanse siege(){
        var m=start();m.turn=2;
        var t=new Expanse.Town();t.x=800;t.z=800;t.id=1;t.name="Border";t.builder=t.occupier=1;
        t.stage=t.made=2;t.residents=8;t.order=49;t.surveyed=true;
        m.towns.add(t);m.realms[1].men=0;
        var town=new Point(Kind.TOWN,1,1,0,t.x,70,t.z,t.name);
        require(plan(m,7,Duty.SIEGE,town).result==Result.DECLARE,"independent declaration gate");
        m.diplomacy.declare(m,m.diplomacy.preview(m,1));
        var q=Expedition.quote(m,OWNER,Duty.SIEGE,HOME,town,null,m.army.roll.values().stream().limit(7).toList(),
            0,false,true,true,12,25,0,0);
        var e=Expedition.launch(m,q);require(e!=null&&e.depart(m),"siege is paid "+q.result);
        walk(m,q.watches);
        require(e.stage==Stage.CONTACT&&m.wars.size()==1&&e.battle!=0&&m.taken==0,"contact precedes change");
        return copy(m);
    }
    private static void combat(){
        var m=siege();int balance=m.realms[0].grain;
        var e=m.army.mission(1);
        e.observed=m.turn+1;
        e.kill(m,e.members.get(2).person,true);walk(m,1);
        require(e.left()==6&&e.members.stream().filter(row->row.injured).count()==0&&m.realms[0].loss==1,
            "no second field casualty");
        m=copy(m);walk(m,19);m=copy(m);
        require(m.taken==1&&m.town(1).occupier==0&&m.town(1).standing()>0&&
            m.army.mission(1).stage==Stage.STATION&&m.realms[0].grain==balance,"only stationed soldiers, no grain prize");
        m=siege();m.standDown(0,1);m=copy(m);
        require(m.wars.isEmpty()&&m.army.mission(1).stage==Stage.HOMEBOUND&&m.town(1).occupier==1,"withdraw retains journey");
        walk(m,20);require(m.army.marches.isEmpty()&&m.taken==0,"no delayed occupation");
        m=siege();int loss=m.realms[0].loss;m.standDown("peaceful");m.standDown("peaceful");
        walk(m,20);require(m.army.marches.isEmpty()&&m.realms[0].loss==loss,"global peace is idempotent");
        System.out.println("P5 siege: one witnessed loss, no remote replay, stationed control, no national grain prize, truce and return pass");
    }
    private static void assignments(){
        var m=start();
        var camp=new Point(Kind.CAMP,30,10,0,240,70,0,"Wolves");
        var patrol=Expedition.quote(m,OWNER,Duty.PATROL,HOME,ROAD,new Point(Kind.RALLY,2,0,0,240,70,0,"Rally"),
            m.army.roll.values().stream().limit(2).toList(),0,false,false,false,8,25,0,0);
        var e=Expedition.launch(m,patrol);e.depart(m);walk(m,1);
        require(!e.passed&&e.x==120,"first waypoint not skipped");
        walk(m,1);require(e.passed&&e.x==240,"first waypoint reached");
        require(e.signal(m,Signal.RECALL,null,false)&&!e.signal(m,Signal.DIVERT,HOME,false),"recall supersedes older destination");
        walk(m,8);require(e.stage==Stage.CLOSED,"patrol turned home");
        var raid=plan(m,4,Duty.RAID,camp);raid.opposition=2;
        e=Expedition.launch(m,raid);e.depart(m);walk(m,20);
        require(m.army.cleared.contains(30)&&m.wars.isEmpty()&&plan(m,4,Duty.RAID,camp).result==Result.INVALID,
            "outlaw raid outside bilateral table, no duplicate prize");
        m=start();
        var t=new Expanse.Town();t.x=800;t.z=800;t.id=1;t.name="Home town";t.builder=t.occupier=0;
        t.stage=t.made=2;t.residents=8;t.order=49;t.surveyed=true;m.towns.add(t);
        var town=new Point(Kind.TOWN,1,0,0,t.x,70,t.z,t.name);
        var garrison=plan(m,3,Duty.GARRISON,town);
        e=Expedition.launch(m,garrison);e.depart(m);walk(m,garrison.watches);
        require(e.stage==Stage.STATION&&t.garrison==3&&e.left()==3,"three real posts supplied");
        var receiver=new Point(Kind.SUPPLY,e.id,0,0,e.x,e.y,e.z,"Garrison");
        var supply=Expedition.quote(m,OWNER,Duty.ESCORT,HOME,receiver,null,
            m.army.roll.values().stream().skip(3).limit(2).toList(),3,false,false,false,8,25,6,0);
        var wagon=Expedition.launch(m,supply);
        require(wagon!=null&&wagon.depart(m),"supply party");
        walk(m,supply.watches-1);
        require(e.received==0&&wagon.handed==0,"not delivered before arrival");
        walk(m,1);
        require(e.received==6&&wagon.handed==6,"physical transfer at rendezvous");
        e.signal(m,Signal.RECALL,null,true);walk(m,supply.watches+1);
        require(t.garrison==0&&m.army.marches.isEmpty()&&m.realms[0].grain==60-e.spent-wagon.spent,"no mirror posts or food");
        m=copy(m);
        var relief=plan(m,2,Duty.RELIEF,town);e=Expedition.launch(m,relief);
        require(e!=null&&e.depart(m),"relief without declaration");
        walk(m,2*relief.watches+Expanse.DAY);
        require(e.result==Result.RESCUE&&e.stage==Stage.CLOSED&&m.wars.isEmpty(),"relief and return no fabricated siege");
        System.out.println("P5 duties: patrol via waypoint, ordered withdrawal, raid, garrison, non-teleport supply escort, relief and release pass");
    }
    private static final Point MILL=new Point(Kind.DEPOT,0,0,0,0,70,0,"Mill");
    private static final Point WARD=new Point(Kind.DEPOT,0,0,0,-360,70,-120,"South Gate");
    private static Expedition relief(Expanse m){
        var stores=m.realms[0];
        var bins=stores.warehouse;
        var source=bins.add(0,MILL.address());bins.add(0,WARD.address());
        var troops=m.army.roll.values().stream().limit(3).toList();
        var q=Expedition.quote(m,OWNER,Duty.ESCORT,MILL,WARD,null,troops,0,false,false,false,10,25,12,0);
        require(q.result==Result.READY&&q.food==18,"three carriers, two days plus twelve loaves");
        var e=Expedition.launch(m,q);
        require(e!=null&&bins.at(stores,source,1)==60&&stores.grain==42&&stores.pendingAt(source.at),
            "reserved at exact source, not yet collected");
        var another=Expedition.quote(m,OWNER,Duty.ESCORT,MILL,WARD,null,m.army.roll.values().stream().skip(3).limit(2).toList(),
            3,false,false,false,10,25,12,0);
        require(another.result==Result.OCCUPIED,"another guard cannot load the bound bay");
        require(e.depart(m)&&bins.at(stores,source,1)==42&&!stores.pendingAt(source.at),"picked up once");
        return e;
    }
    private static void stackedDepots(){
        for(int direction:new int[]{1,-1}){
            var m=start();
            var origin=new Point(Kind.DEPOT,0,0,0,-169,direction>0?13:-19,-29,"Mine");
            var dest=new Point(Kind.DEPOT,0,0,0,-169,direction>0?-19:13,-29,"Other level");
            var r=m.realms[0];r.warehouse.add(0,origin.address());r.warehouse.add(0,dest.address());
            var squad=m.army.roll.values().stream().limit(2).toList();
            for(var g:squad){g.x=g.homeX=origin.x;g.y=g.homeY=origin.y;g.z=g.homeZ=origin.z;}
            var q=Expedition.quote(m,OWNER,Duty.ESCORT,origin,dest,null,squad,0,false,false,false,10,25,8,0);
            require(q.watches==1&&q.food==12&&q.result==Result.READY,"height counts for the ration quote");
            var e=Expedition.launch(m,q);
            require(e!=null&&e.depart(m),"depart from actual upper or lower level");
            e.dockObserved=true;walk(m,1);
            require(e.handed==0,"horizontal overlap cannot deliver while observed");
            m=copy(m);walk(m,5);m=copy(m);
            var result=m.army.reports.get(0);var stores=m.realms[0];
            require(result.handed==8&&result.returned==4&&stores.grain==60&&
                stores.warehouse.find(dest.address()).bins[1]==8,"after re-entry, signed delivery and reverse vertical leg once");
        }
        System.out.println("Mine depots: both vertical routes, held while observed, re-entry + full food balance PASS");
    }
    private static void escort(){
        stackedDepots();
        for(int test=0;test<4;test++){
            var m=start();var e=relief(m);walk(m,1);
            var store=m.realms[0];var target=store.warehouse.find(WARD.address());
            require(e.handed==0&&target.bins[1]==0,"no shipment on the road was counted as delivered");
            if(test==1){
                var who=e.members.get(2).person;
                e.kill(m,who,false);e.kill(m,who,false);
                require(e.lost==4&&e.payload==8&&e.left()==2,"one share lost once");
            }else if(test==2){
                store.warehouse.destroy(store,target);
            }else if(test==3){
                require(store.accept(1,301,"other supply")==301,"seven spaces left");
            }
            m=copy(m);walk(m,12);m=copy(m);
            store=m.realms[0];target=store.warehouse.find(WARD.address());
            e=test==3?m.army.mission(1):m.army.reports.get(0);
            int expected=switch(test){case 1->8;case 2->0;case 3->7;default->12;};
            require(target.bins[1]==expected&&e.handed==expected,"actual bay receipt case "+test);
            require(e.initial==e.spent+e.handed+e.lost+e.returned+e.supply(),"escort balance");
            if(test==3){
                require(e.stage==Stage.HOMEBOUND&&e.supply()==11,"return waits for room");
                store.issue(11,0,0,"open space");walk(m,2);
                require(e.stage==Stage.CLOSED&&e.returned==11&&target.bins[1]==7&&store.grain==350,"no duplicate on delayed return");
            }else{
                require(e.stage==Stage.CLOSED&&store.grain==60-e.lost,"same ledger movement and loss");
            }
        }
        System.out.println("P5.5 civilian granary escort: signed source, confirmed delivery, carrier loss, closed bay and tail pass");
    }
    private static void handover(){
        var m=start();
        var q=plan(m,4,Duty.MARCH,ROAD);q.royal=true;
        var e=Expedition.launch(m,q);
        walk(m,1);
        require(e.stage==Stage.ASSEMBLY&&e.personal&&e.held==20&&e.spent==0,"missing king waits at assembly");
        m=copy(m);e=m.army.mission(1);walk(m,1);
        require(!e.personal&&e.relayed&&e.stage==Stage.OUTBOUND&&e.supply()==20,"deputy can finish assembly");
        walk(m,2);
        require(!e.signal(m,Signal.LEAD,null,false)&&e.signal(m,Signal.LEAD,null,true),"can only resume command in person");
        var leader=m.army.roll.get(0);
        int before=leader.x;
        e.attended=false;
        walk(m,1);
        require(e.personal&&e.result==Result.WAIT&&leader.x==before,"dimension switch is not a teleport");
        walk(m,1);
        require(!e.personal&&leader.x==before+SPEED&&e.initial==20&&e.received==0,"deputy resumes on the same leg");
        var patient=e.members.get(0);patient.health=leader.health=6;patient.injured=true;
        walk(m,1);
        require(e.stage==Stage.HOMEBOUND&&e.relieved&&e.leader!=0&&e.result==Result.CARE,
            "incapacitated leader relieved, no wounded rush");
        m=copy(m);e=m.army.mission(1);walk(m,10);
        require(e.stage==Stage.CLOSED&&m.army.roll.get(0).health==6&&!m.army.roll.get(0).ready(),
            "the same patient returned, no instant cure");
        m=start();e=issue(m,4);e.depart(m);
        var straggler=m.army.roll.get(2);straggler.state=Army.State.TIRED;e.members.get(2).resting=true;
        var hungry=m.army.roll.get(3);hungry.state=Army.State.HUNGRY;walk(m,1);
        require(e.ready()==3&&straggler.x==0&&hungry.x==SPEED/2&&e.x==SPEED,"rest and hunger have different travel costs");
        straggler.state=Army.State.BLOCKED;
        for(int i=0;i<3;i++){straggler.seen=m.turn+1;walk(m,1);}
        require(e.stage==Stage.HOMEBOUND&&e.result==Result.BLOCKED&&e.arrival==0,"no false road arrival");
        System.out.println("P5.5 assembly and field handoff, personal return, fatigue versus hunger, blocked leg, escort of wounded officer pass");
    }
    private static void counter(){
        var m=start();m.turn=35;
        var t=new Expanse.Town();t.x=840;t.z=0;t.id=1;t.name="Captured";t.builder=1;t.occupier=0;
        t.stage=t.made=2;t.residents=8;t.order=49;t.surveyed=true;m.towns.add(t);m.army.captured.add(t.id);
        var town=new Point(Kind.TOWN,1,0,0,t.x,70,t.z,t.name);
        var e=Expedition.launch(m,plan(m,4,Duty.GARRISON,town));e.depart(m);walk(m,7);
        require(e.stage==Stage.STATION&&t.garrison==4,"stationed column actually arrived");
        m.diplomacy.declare(m,m.diplomacy.preview(m,1));
        var b=new Expanse.Battle();b.id=m.nextWar++;b.attacker=1;b.defender=0;b.destination=t.id;
        b.start=m.turn;b.arrival=m.turn+2;b.finish=b.arrival+3;b.force=2;
        m.realms[1].issue(20,0,0,"counter supplies");
        m.wars.add(b);Expedition.retaliation(m,b,t);
        require(b.local==4&&b.posts==4&&b.people[17].equals(e.members.get(0).person),"named garrison protects a captured town");
        walk(m,3);
        require(e.members.get(0).health==17&&m.army.roll.get(0).health==17,"counter injury propagates to origin and garrison");
        m=copy(m);e=m.army.mission(1);b=m.wars.get(0);
        var lost=e.members.get(0).person;
        m.casualty(b,1,0);
        e.kill(m,lost,true);e.kill(m,lost,true);
        require(m.realms[0].loss==1&&b.foes==1&&m.army.find(lost)==null,"local death charged once across two registers");
        e.signal(m,Signal.RECALL,null,true);
        require(b.remaining(1)==0&&b.local==1&&b.foes==1,"living withdrawals leave no phantom defenders");
        m.standDown(0,1);m=copy(m);walk(m,9);
        require(m.taken==0&&m.army.marches.isEmpty()&&m.realms[0].men==9&&m.realms[0].loss==1,
            "no repeated casualty, capture or deployment after truce");
        System.out.println("P5.5 armed counter, actual posted garrison, shared wound and casualty, living withdrawal, truce pass");
    }
    static void run(){rations();race();combat();assignments();escort();handover();counter();}
}
