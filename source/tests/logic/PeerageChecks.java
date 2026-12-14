package realm.kingdoms;

import static realm.kingdoms.FrontierChecks.copy;
import static realm.kingdoms.FrontierChecks.ok;

final class PeerageChecks {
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
