package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.FrontierChecks.*;
import static realm.kingdoms.Annals.*;
import static realm.kingdoms.ThroneChecks.*;

/** Exercise the actual succession and account entry points. Never replay a
 * historical line to generate a government decision or a delivery. */
final class DynastyChecks {
    private static void transition(){
        var m=AccountChecks.pair(1);
        var t=m.town(1);
        int lord=t.lord;
        t.accounts.supply(m,t,1,20);
        designate(m,41);kill(m,9);
        var book=m.annals[1];var present=book.latest();
        ok(book.reigns.size()==2&&present.who==41&&present.how==Accession.DESIGNATED&&
            present.dynasty==1&&present.number==2&&book.reigns.get(0).end==0,"single designated succession");
        ok(book.reigns.get(0).name.equals(Peerage.nameOf(9))&&court(m).find(9)==null,"snapshot, no ghost");
        m=copy(m);m.turn=2;t=m.town(1);
        int trust=court(m).find(lord).trust;
        t.accounts.step(m,t);t.accounts.step(m,t);
        var n=court(m).find(lord);
        var news=n.memories.get(n.memories.size()-1);
        ok(n.trust==trust&&news.peer==9&&news.source==Peerage.Source.WAYBILL&&news.office==Peerage.Office.LORD&&
            t.accounts.aid.received==20,"prior promise, current beneficiary and office, no personal transfer");
        Manors.appoint(m,1,t,0);
        ok(n.recall().contains("领主")&&m.fief(lord)==null,"former office stays in memory");
        var elected=AccountChecks.pair(1);
        kill(elected,9);
        present=elected.annals[1].latest();
        ok(present.who==25&&present.opened()&&present.how==Accession.ELECTED&&present.number==1&&
            present.dynasty==2&&court(elected).line.report.contains("推举开朝"),"election founds a new dynasty");
        var affiliated=AccountChecks.pair(1);
        designate(affiliated,25);designate(affiliated,0);kill(affiliated,9);
        present=copy(affiliated).annals[1].latest();
        ok(present.who==25&&present.dynasty==1&&present.number==2&&present.how==Accession.ELECTED,
            "explicit prior affiliation is independent of priority in the ballot");
        var restored=AccountChecks.pair(1);
        designate(restored,17);designate(restored,0);kill(restored,9);
        ok(restored.annals[1].latest().dynasty==2&&court(restored).ruler==25,"unaffiliated house elected");
        ok(Manors.appoint(restored,1,restored.town(2),0),"one original elector remains");
        restored=copy(restored);restored.turn=5;kill(restored,25);
        present=copy(restored).annals[1].latest();
        ok(present.who==17&&present.dynasty==1&&present.began==0&&present.number==2&&present.at==5,
            "affiliation restores original house and reign count after a different dynasty");
    }
    private static void interim(){
        var m=new Expanse();designate(m,17);
        var p=court(m);
        var batch=List.of(p.find(9),p.find(17),p.find(9));
        ok(Succession.deaths(m,batch)&&!Succession.deaths(m,batch),"same tick retirements");
        ok(p.ruler==0&&p.line.until==3&&m.annals[1].reigns.size()==1&&m.annals[1].events.size()==1,
            "no dead heir, no accession for a regent");
        m=copy(m);m.advance(geo,k->true,false);kill(m,court(m).line.regent);
        ok(m.annals[1].events.get(1).kind==Kind.DEPUTY&&court(m).line.until==3,"regent replaced on original calendar");
        var old=copy(m);old.edition=16;old.validate();
        ok(old.annals[1].legacy&&old.annals[1].reigns.isEmpty()&&court(old).line.until==3&&
            old.annals[0].latest().how==Accession.LEGACY,"no invented predecessor on migration");
        for(var test:List.of(m,old)){
            test.advance(geo,k->true,false);test.advance(geo,k->true,false);
            var after=copy(test);
            ok(court(after).ruler!=0&&after.annals[1].latest().at==3&&
                after.annals[1].latest().who==court(after).ruler&&after.annals[1].reigns.size()==(test==old?1:2),
                "one official accession after deadline");
        }
    }
    private static void bounded(){
        var m=new Expanse();
        for(int i=0;i<160;i++){
            m.turn=i*100;
            var peers=court(m);
            int id=peers.ruler;
            kill(m,id);
            m.turn+=3;
            peers.line.step(m,m.realms[1]);
            peers.fillVacancy(1);
            if(i<32)ok(m.expanded(1,i)&&!m.expanded(1,i),"one district opening");
            m=copy(m);
        }
        var book=m.annals[1];
        ok(m.log.size()==100&&book.reigns.size()==12&&book.events.size()==24&&book.periods.size()==4,"fixed bounds");
        long rulers=book.priorReigns+book.periods.stream().mapToLong(x->x.reigns).sum()+book.reigns.size();
        long events=book.priorEvents+book.periods.stream().mapToLong(x->x.events).sum()+book.events.size();
        ok(rulers==161&&events==192&&book.priorEvents>0&&book.latest().who==court(m).ruler,
            "every displaced reign and milestone counted once");
        ok(!m.expanded(1,0)&&!m.expanded(1,31)&&!m.expanded(1,32)&&!m.expanded(8,2),"deduplication survives folding");
        var bad=copy(m);bad.annals[1].latest().who+=8;
        try{bad.validate();throw new AssertionError("wrong incumbent accepted");}
        catch(IllegalStateException expected){}
        System.out.println("GOV-01/03: 161 reigns, 192 milestones, 4 periods, 100 notices, one opening per district PASS");
    }
    static void run(){transition();interim();bounded();}
}
