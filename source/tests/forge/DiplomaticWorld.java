package realm.kingdoms;

import java.util.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameRules;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.RoyalPages.*;

/** Three fresh JVMs on the same temporary world. A real field casualty and
 * a personal warrant precede a diplomatic withdrawal. No private worlds. */
final class DiplomaticWorld {
    private final FrontierWorld x;
    private final Scenario a;
    private long sequence=1;
    DiplomaticWorld(Scenario a){this.a=a;x=new FrontierWorld(a);}
    void check(boolean ok,String message){x.expect(ok,message);}
    private void sign(Action action){
        var desk=x.f.royal;
        var page=desk.open(x.hero,new Query(sequence++,Section.TREATIES,0,1,ALL,0));
        check(page!=null&&page.owner()&&((Treaties)page.content()).actions().get(action.ordinal())==Result.OK,
            "offered action "+action);
        var signature=new RoyalWire.Signature(page.query().id(),page.token(),action);
        check(desk.queue(x.hero,signature)&&!desk.queue(x.hero,signature),"one pending signature");
        var accepted=desk.decide(x.hero);
        check(accepted.result()==Result.OK&&!desk.queue(x.hero,signature),"one processed signature");
    }
    private void warrant(){
        var id=x.hero.getUUID();
        var testimony=new Justice.Testimony(id,Scenario.capital,0,0,"居民",a.c.time()).add(true,true,false,true);
        testimony.tell(new UUID(51,52),true);
        a.law.report(testimony,Scenario.capital,true,a.c.map.sites.values(),a.c);
        a.c.dirty();
        check(x.m.relation(0,1)==Relation.TRADE,"personal offence does not cause embargo");
        wanted();
    }
    private void wanted(){
        var id=x.hero.getUUID();
        check(a.law.grade(id,1,3,a.c.time())==Justice.WANTED&&a.law.peek(id,1).debt==1,"original personal warrant");
    }
    private void advance(){
        x.m.clock=x.w.getGameTime();x.m.remainder=Expanse.PERIOD-1;
        a.tableTime(x.m.clock+1);x.f.step();
    }
    // The same isolated kingdom exhausts the 100-entry recent log before either
    // real save. All 36 handovers go through the ordinary designation and
    // confirmed retirement paths. No historical entry mutates the realm.
    private void earlierReigns(){
        var m=x.m;var p=m.realms[7].peers;
        for(int i=0;i<36;i++){
            m.turn=i+1;
            int successor=p.members.stream().filter(n->n.id!=p.ruler).findFirst().orElseThrow().id;
            check(Decree.designate(m,7,successor).apply(m,7).isEmpty(),"old nomination");
            check(Succession.deaths(m,List.of(p.find(p.ruler)))&&p.ruler==successor,"one actual throne update");
            p.fillVacancy(7);
            if(i<32)check(m.expanded(7,i),"first district receipt");
        }
        m.turn=50;checkHistory();
    }
    private void checkHistory(){
        var m=x.m;var book=m.annals[7];
        long count=book.priorReigns+book.periods.stream().mapToLong(p->p.reigns).sum()+book.reigns.size();
        check(m.log.size()==100&&count==37&&book.reigns.size()==12&&book.events.size()==24&&
            book.latest().who==m.realms[7].peers.ruler&&book.latest().number==37,"bounded history on disk");
        check(!m.expanded(7,0)&&!m.expanded(7,31),"no district replay after folding");
        var old=book.reigns.get(0);
        check(m.realms[7].peers.find(old.who)==null&&old.name.equals(Peerage.nameOf(old.who)),"retired monarch stays readable");
        say("GOV-03 watch "+m.turn+" known rulers="+count+" surviving snapshots="+book.reigns.size()+
            " milestones="+book.events.size()+" recent="+m.log.size());
    }
    private void start()throws Exception{
        x.base();x.terrain();earlierReigns();
        x.town.made=x.town.stage=2;x.cRefresh();
        x.m.realms[1].grain=12;
        sign(Action.OPEN);
        advance();
        check(x.m.relation(1,0)==Relation.TRADE&&x.m.official(0,1),"open trading route");
        warrant();
        var b=x.war();
        x.deploy(b);
        check(x.unit(0).size()==3,"real advance party");
        x.kill(x.unit(0).get(0));
        check(b.gone==1&&b.chargedA==1&&x.m.realms[2].loss==1,"one physical debit");
        x.m.realms[1].grain=x.m.realms[2].grain=12;
        check(x.m.diplomacy.initiative(x.m,x.f.geo,1,2,Action.TRUCE),"letter while underway");
        check(x.m.turn==51&&x.m.foes(1,2)&&x.m.wars.size()==1,"unsigned truce does not stop party");
        say("GOV-02 watch 51 actual loss=1, issued truce, separate Orange trade and warrant");
    }
    private void resume()throws Exception{
        a.join();x.watch=a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
        x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();
        x.hero.moveTo(X-14+.5,Y+1,Z+.5,0,0);
        a.tableTime(10600);a.server.setDifficulty(Difficulty.NORMAL,true);
        x.w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,a.server);
        wanted();checkHistory();
    }
    private Human sentry(int role,int slot,int dx,int dz,boolean patrol){
        var from=x.at(dx,0,dz);
        check(x.watch.spawn(1,role,slot,from,from.offset(0,0,4),patrol),"guard "+slot);
        return x.watch.active.get(slot);
    }
    private void peace(){
        var m=x.m;var b=m.battle(9);
        check(m.turn==51&&m.foes(1,2)&&m.diplomacy.pair(2,1).pending!=null&&m.official(0,1),"unfinished proposal reload");
        x.deploy(b);check(x.unit(0).size()==2,"no replenishment on restart");
        var invader=x.unit(0).get(0);
        var post=sentry(1,2008,-6,6,false);
        var patrol=sentry(0,10201,-5,5,true);patrol.rival=2;
        var officer=sentry(1,10123,-13,3,true);officer.rival=2;
        officer.order.pursue(officer,x.hero,x.w.getGameTime(),52,false,false,false);
        post.setTarget(invader);invader.setTarget(post);
        check(post.getTarget()==invader&&!post.isAlliedTo(invader)&&officer.getTarget()==x.hero,"separate opponents");
        check(post.hurt(DamageSource.mobAttack(invader),2)&&a.c.intruder(invader)!=null,"cached tactical threat");
        advance();
        check(m.turn==52&&!m.foes(1,2)&&m.relation(2,1)==Relation.TRUCE&&m.withdrawn==1&&m.wars.isEmpty(),"truce effective");
        check(m.realms[2].loss==1&&!m.casualty(b,0,1)&&m.town(1).occupier==1,"debit once, no occupation");
        check(x.unit(0).isEmpty()&&invader.isRemoved()&&patrol.isRemoved()&&!post.isRemoved()&&
            post.getTarget()==null&&post.isAlliedTo(invader)&&a.c.intruder(invader)==null,"old field orders and threat invalidated");
        check(!officer.isRemoved()&&officer.getTarget()==x.hero&&officer.order.enforcing(x.hero),"writ is independent");
        x.deploy(b);check(x.unit(0).isEmpty(),"stale deployment rejected");
        wanted();
        check(x.visible().relation(1,2)==Relation.TRUCE&&m.official(0,1),"map and unrelated campaign");
        m.realms[1].grain=38;x.town.accounts.supply(m,x.town,1,20);
        sign(Action.EMBARGO);
        check(m.foes(0,1)&&!m.permitted(0,1,true)&&!m.official(0,1),"owner breach while on commercial terms");
        sign(Action.TRUCE);advance();wanted();
        check(m.relation(0,1)==Relation.TRUCE&&m.permitted(0,1,true)&&!m.permitted(0,1,false)&&
            x.town.accounts.aid.remaining()==20,"essentials reopen, one watch still due");
        say("GOV-02 watch 53 field party withdrawn, former opponents cleared, warrant and old aid outstanding");
    }
    private void reopen(){
        var m=x.m;var t=x.town;
        check(m.turn==53&&m.relation(1,0)==Relation.TRUCE&&m.relation(1,2)==Relation.TRUCE&&
            m.withdrawn==1&&m.wars.isEmpty()&&m.realms[2].loss==1,"both truces on disk");
        check(t.accounts.aid.received==0,"no early payment");
        advance();t.accounts.step(m,t);
        check(t.accounts.aid.received==20&&t.relief==1,"one old payment");
        while(m.turn<113)m.advance(x.f.geo,k->true,true);
        wanted();
        check(m.official(0,1)&&m.relation(0,1)==Relation.NORMAL&&!m.foes(1,2)&&m.withdrawn==1&&
            m.realms[2].loss==1&&t.accounts.aid.received==20,"expiry and persisted personal debt");
        say("GOV-02 watch 113 normal trade, warrant debt=1, aid=20 once, one campaign withdrawal PASS");
    }
    static void run(Scenario a,String phase)throws Exception{
        var test=new DiplomaticWorld(a);var x=test.x;
        x.prepare(X,Z,4);
        a.server.setDifficulty(Difficulty.NORMAL,true);
        a.server.getPlayerList().addPlayer(a.hero);
        try{
            if(phase.equals("crownPact"))test.start();
            else{
                test.resume();
                if(phase.equals("crownTruce"))test.peace();else test.reopen();
            }
            x.f.changed();a.c.dirty();x.w.getDataStorage().save();
        }finally{a.server.getPlayerList().removePlayer(a.hero);}
    }
}
