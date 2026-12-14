package realm.kingdoms;

import static realm.kingdoms.FrontierChecks.copy;
import static realm.kingdoms.FrontierChecks.ok;
import static realm.kingdoms.Peerage.*;
import static realm.kingdoms.Peerage.Answer.*;
import static realm.kingdoms.Peerage.Deed.*;

final class PeerageChecks {
    private static Reply ask(Noble n){return n.answer(50,100,80,60,0,false);}
    static void counsel(){
        var m=new Expanse();
        var a=m.realms[0].peers.members.get(0);
        var b=m.realms[0].peers.members.get(1);
        var early=ask(a);
        ok(early.answer()==PART&&early.amount()==20&&ask(b).answer()==REVIEW,"same supply, different reasons");
        for(int i=0;i<100;i++)ok(ask(a).equals(early),"no reroll");
        var honoured=copy(m);var defaulted=copy(m);
        honoured.realms[0].peers.find(a.id).remember(0,KEPT,0);
        defaulted.realms[0].peers.find(a.id).remember(0,BROKEN,0);
        var kept=copy(honoured).realms[0].peers.find(a.id);
        var broken=copy(defaulted).realms[0].peers.find(a.id);
        ok(ask(kept).answer()==PART&&ask(broken).answer()==REVIEW,"same person, changed consent");
        ok(kept.traits().equals(broken.traits())&&kept.identity().equals(broken.identity()),"stable disposition");
        ok(kept.trust>broken.trust&&kept.fear<broken.fear&&kept.loyalty>broken.loyalty,"separate attitudes");
        ok(kept.recall().contains("践约")&&broken.recall().contains("失信")&&a.memories.isEmpty(),"personal memories");
        int before=b.affinity(a.id);
        b.remember(0,NEIGHBOUR,a.id);
        ok(copy(m).realms[0].peers.find(b.id).affinity(a.id)>before&&b.affinity(a.id)!=a.affinity(b.id),"directed relationship");
        ok(b.answer(50,100,80,60,a.id,false).answer()==PART&&ask(b).answer()==REVIEW,"help the known neighbour");
        ok(ask(a).answer()!=a.answer(50,100,80,10,0,false).answer(),"local morale matters");
        for(int i=0;i<10000;i++)a.remember(0,i%2==0?AID:PRESSURE,0);
        ok(copy(m).realms[0].peers.find(a.id).memories.size()==4,"bounded memories");
        System.out.println("P3 CP2 "+a.name()+" "+early+" / "+b.name()+" "+ask(b)+
            " kept="+ask(kept).answer()+" broken="+ask(broken).answer()+" after 10000 memories="+a.memories.size());
    }
    static void identities(){
        var m=new Expanse();
        var t=new Expanse.Town();
        t.id=1;t.builder=t.occupier=1;t.x=864;t.z=800;t.stage=3;t.residents=7;t.name="河谷";
        m.towns.add(t);
        var peers=m.realms[1].peers;
        var king=peers.find(peers.ruler);
        var n=peers.members.get(1);
        ok(!m.candidate(1,king.id)&&m.candidate(1,n.id)&&!m.candidate(0,n.id),"only own unlanded peers");
        t.lord=n.id;
        ok(m.fief(n.id)==t&&!m.candidate(1,n.id),"one office");
        var loaded=copy(m);
        var successor=loaded.realms[1].peers.find(n.id);
        ok(successor.name().equals(n.name())&&successor.identity().equals(n.identity()),"same person after save");
        ok(!loaded.died(n)&&loaded.died(successor)&&!loaded.died(successor),"ignore retired and repeated bodies");
        var land=loaded.town(1);
        ok(land.lord==0&&land.occupier==1&&land.residents==7&&loaded.realms[1].peers.ruler==king.id,"crown resumes, resident rights intact");
        m.occupy(t,2);
        ok(t.lord==0&&m.fief(n.id)==null&&m.candidate(1,n.id),"true capture ends original mandate");
        copy(m);
        System.out.println("P3 CP1 land, persons, stale bodies, death and reflag PASS");
    }
}
