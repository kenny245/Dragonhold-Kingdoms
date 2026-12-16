package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.Diplomacy.Action.*;
import static realm.kingdoms.Diplomacy.Result.*;
import static realm.kingdoms.FrontierChecks.*;
import static realm.kingdoms.ThroneChecks.*;

final class DiplomaticChecks {
    private static Order desk(Expanse m,int other,Action action){
        var p=m.diplomacy.pair(0,other);
        return new Order(other,action,m.turn,p.revision,m.realms[other].peers.ruler,p.pending==null?0:p.pending.id);
    }
    private static void sign(Expanse m,int other,Action action){
        var order=desk(m,other,action);
        ok(m.diplomacy.sign(m,order)==OK&&m.diplomacy.sign(m,order)!=OK,"one signature "+action);
    }
    private static void next(Expanse m){
        m.turn++;m.diplomacy.expire(m);m.diplomacy.step(m,geo);
    }
    private static void initial(){
        var a=new Expanse();var b=new Expanse();
        var keys=new HashSet<Integer>();
        for(int i=0;i<11;i++)for(int j=0;j<11;j++){
            ok(a.foes(i,j)==Crown.foes(i,j),"traditional foes, not an invented war");
            ok(a.relation(i,j)==a.relation(j,i)&&a.revision(i,j)==0,"symmetric initial policy");
            if(i<j&&j<8)ok(keys.add(Diplomacy.key(i,j))&&a.diplomacy.pair(i,j)==a.diplomacy.pair(j,i),"one share");
            else if(i==j||i>7||j>7)ok(a.diplomacy.pair(i,j)==null,"no treaty with a special faction");
        }
        ok(keys.size()==28&&a.fought==0&&a.wars.isEmpty(),"no implied campaign");
        ok(!a.official(-1,0)&&!a.permitted(9,10,true)&&a.official(0,9),"independents preserved");
        for(int h:new int[]{-1,0,8,9,10,Integer.MIN_VALUE,Integer.MAX_VALUE})
            ok(a.diplomacy.sign(a,new Order(h,OPEN,0,0,0,0))==OUTSIDE,"invalid partner");
        ok(a.diplomacy.sign(b,desk(b,1,OPEN))==STALE,"cross-world signature");
        a.realms[1].grain=10;
        var before=desk(a,1,OPEN);
        sign(a,1,OPEN);
        ok(a.diplomacy.pair(0,1).pending.expires==20&&a.revision(1,0)==0,"20-watch offer");
        a=copy(a);next(a);
        var p=a.diplomacy.pair(1,0);
        ok(a.relation(1,0)==Relation.TRADE&&a.revision(1,0)==1&&a.official(1,0)&&
            p.until==121&&p.reason==Reason.FOOD,"trade has one reason and one term");
        ok(a.diplomacy.sign(a,before)==STALE&&a.diplomacy.sign(a,desk(a,1,RENEW))==TOO_EARLY,"same watch");
        next(a);sign(a,1,RENEW);next(a);
        ok(p.until==123&&p.revision==2&&p.credit==1,"renew from ratification");
        designate(a,41);kill(a,9);
        ok(p.until==123&&p.revision==2&&a.official(0,1),"treaty survives succession");
        sign(a,1,END);next(a);
        ok(p.relation==Relation.NORMAL&&!a.foes(0,1)&&p.until==0,"peaceful end");
        sign(a,1,OPEN);next(a);
        sign(a,1,EMBARGO);
        ok(a.foes(0,1)&&a.foes(1,0)&&!a.official(1,0)&&!a.permitted(0,1,true)&&!a.permitted(0,1,false),
            "withdraw commerce without changing another policy");
        ok(!b.foes(0,1)&&b.official(0,1)&&a.foes(0,10)&&!Crown.foes(0,1),"separate worlds");
        sign(a,1,Action.TRUCE);next(a);
        int until=p.until;
        ok(p.relation==Relation.TRUCE&&!a.foes(0,1)&&a.permitted(0,1,true)&&!a.permitted(0,1,false)&&
            !a.official(0,1)&&p.until==a.turn+60,"civilian goods return first");
        a=copy(a);a.turn=until-1;a.diplomacy.expire(a);
        ok(a.relation(1,0)==Relation.TRUCE,"last truce watch");
        next(a);a=copy(a);
        ok(a.relation(1,0)==Relation.NORMAL&&a.permitted(1,0,false)&&a.official(0,1),"expiry cannot restart war");
        ok(a.annals[0].events.size()==7&&a.annals[1].events.size()==7,"one line per party and effective change");
    }
    private static void signatures(){
        var m=new Expanse();var d=m.diplomacy;var pair=d.pair(0,1);
        m.realms[1].grain=12;
        ok(!d.initiative(m,geo,0,1,OPEN)&&!d.initiative(m,geo,8,1,OPEN),"no synthetic owner or independent");
        ok(d.initiative(m,geo,1,0,OPEN)&&!d.initiative(m,geo,1,0,OPEN),"one outstanding letter");
        long serial=pair.pending.id;
        var old=desk(m,1,ACCEPT);
        sign(m,1,DECLINE);
        ok(pair.retry[OPEN.ordinal()]==40&&!d.initiative(m,geo,1,0,OPEN),"decline cooldown");
        m.turn=39;
        ok(d.sign(m,desk(m,1,OPEN))==COOLING,"both directions observe cooldown");
        m.turn=40;
        ok(d.initiative(m,geo,1,0,OPEN)&&pair.pending.id>serial&&d.sign(m,old)==STALE,"new proposal id");
        m.turn=60;
        ok(d.sign(m,desk(m,1,ACCEPT))==STALE,"exact deadline");
        d.expire(m);ok(pair.pending==null&&pair.reason==Reason.TIMEOUT,"expiry recorded");
        m.turn=100;ok(d.initiative(m,geo,1,0,OPEN),"new invitation");
        old=desk(m,1,ACCEPT);
        designate(m,41);kill(m,9);
        ok(pair.pending==null&&pair.reason==Reason.CROWN&&d.sign(m,old)==STALE,"no inheritance of unsigned offers");
        ok(d.initiative(m,geo,1,0,OPEN),"new sovereign can sign");
        sign(m,1,ACCEPT);int until=pair.until;
        kill(m,41);
        ok(pair.relation==Relation.TRADE&&pair.until==until&&d.sign(m,desk(m,1,END))==VACANCY,
            "effective terms continue while a regent cannot sign");
        m.turn+=3;court(m).line.step(m,m.realms[1]);m.turn=until-1;
        sign(m,1,RENEW);next(m);
        ok(pair.relation==Relation.NORMAL&&pair.pending==null&&pair.reason==Reason.EXPIRED,
            "expiry settles before an unanswered renewal");
        var bad=copy(m);bad.diplomacy.pairs[0].low=7;
        try{bad.validate();throw new AssertionError("noncanonical pair accepted");}catch(IllegalStateException expected){}
    }
    private static void withdrawal(){
        var m=situation(99,10,8,2,1);
        var battle=m.wars.get(0);battle.finish=25;
        var t2=new Expanse.Town();t2.id=2;t2.x=2016;t2.z=800;t2.name="城郊";
        t2.builder=t2.occupier=4;t2.stage=2;t2.residents=4;m.towns.add(t2);
        var other=new Expanse.Battle();other.id=117;other.attacker=3;other.defender=4;
        other.force=5;other.local=5;other.destination=2;other.start=11;other.arrival=20;other.finish=31;
        m.wars.add(other);m.nextWar=118;
        var active=G.toJson(other);
        var cell=new Survey.Cell(1184,800,65,2,8,6,5,5,0);
        var map=new Survey(3,List.of(cell),List.of(new Survey.Hub(1,704,800,60,0),new Survey.Hub(2,1584,800,60,0)));
        var candidate=new Expanse();
        var before=map.seek(candidate,1,0,k->false);
        m.realms[1].grain=m.realms[2].grain=24;
        ok(m.diplomacy.initiative(m,geo,1,2,Action.TRUCE),"ceasefire from actual dispute");
        m=copy(m);next(m);next(m);
        ok(!m.foes(1,2)&&m.wars.size()==1&&active.equals(G.toJson(m.wars.get(0)))&&m.withdrawn==1,
            "only ratifying parties withdraw");
        ok(m.realms[1].loss==2&&m.realms[2].loss==1&&!m.casualty(battle,0,5)&&
            m.realms[1].grain==24&&m.realms[2].grain==24&&m.town(1).occupier==2,"known losses once, no reimbursement, no transfer");
        var saved=copy(m);saved.towns.clear();saved.wars.clear();
        var after=map.seek(saved,1,0,k->false);
        ok(after.score()==before.score()-16,"geographic rivalry removed by truce");
        var source=situation(99,10,8,0,0);source.wars.get(0).attacker=6;source.edition=16;
        var migrated=copy(source);
        ok(!Crown.foes(6,2)&&migrated.foes(6,2)&&migrated.fought==0&&migrated.wars.size()==1,
            "real old task overrides traditional source without inventing another war");
        System.out.println("GOV-02: 28 symmetrical pairs, owner requests, responses, expiry, two worlds, selective withdrawal and survey PASS");
    }
    private static void reach(boolean continent,int distance,boolean expected){
        var m=new Expanse();m.continent=continent;m.turn=31;
        var t=new Expanse.Town();t.id=1;t.x=1024+distance;t.z=800;t.stage=6;t.order=55;
        t.builder=t.occupier=2;t.name="远岭";t.residents=8;t.forest=12;t.rock=12;t.soil=12;t.water=4;
        m.towns.add(t);
        for(var r:m.realms){r.next=500;r.peace=r.id==1?0:500;}
        var hub=new Survey.Hub(1,1024,800,continent?303:60,0);
        var terrain=new Survey(3,List.of(),List.of(hub));
        m.develop(terrain,k->false,true);
        ok(m.wars.size()==(expected?1:0),"range "+distance+" continent="+continent);
        if(expected){
            var b=m.wars.get(0);
            ok(b.arrival-b.start==2+distance/380&&b.finish-b.arrival==3&&b.finish-b.start<=Expanse.DAY,
                "route duration charged using closest departure");
        }
    }
    static void run(){
        initial();signatures();withdrawal();
        reach(false,1470,true);reach(false,1471,false);reach(true,5700,true);reach(true,5701,false);
    }
}
