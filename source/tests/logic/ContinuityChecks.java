package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.FrontierChecks.*;
import static realm.kingdoms.Decree.Action.*;

/** Two copies follow the same decisions. Only the right copy crosses the save boundary. */
final class ContinuityChecks {
    private int changes,grants,revocations,regencies,royalDeaths,couriers,reads,peak;
    private final Set<Integer> departed=new HashSet<>();

    private void govern(Expanse m){
        int turn=m.turn;
        if(turn<120)return;
        var home=m.realms[0];
        if(turn%47==0){
            int h=1+(turn/47)%7;
            var peers=m.realms[h].peers;
            var king=peers.find(peers.ruler);
            if(king!=null){
                var batch=new ArrayList<Peerage.Noble>();batch.add(king);
                if(turn%5==0&&peers.line.heir!=0)batch.add(peers.find(peers.line.heir));
                if(turn%29==0)batch=new ArrayList<>(peers.members);
                for(var n:batch)ok(departed.add(n.id),"no revived predecessors");
                ok(Succession.deaths(m,batch),"confirmed batch");
                if(peers.ruler==0)regencies++;
                royalDeaths++;
            }
        }
        if(turn%11!=0)return;
        var towns=m.towns.stream().filter(t->t.occupier==0&&t.stage>0).toList();
        if(towns.isEmpty())return;
        // As the atlas grows, target occupied seats for the transfer exercise.
        var seats=towns.stream().filter(t->t.lord!=0).toList();
        // Both a revocation and a transfer require an incumbent.
        var pool=(turn/11)%9<=1&&!seats.isEmpty()?seats:towns;
        var t=pool.get((turn/11)%pool.size());
        var free=home.peers.members.stream().filter(n->m.candidate(0,n.id)).toList();
        if(t.lord==0&&!free.isEmpty()){
            if(Decree.request(m,t,APPOINT,free.get(0).id,0).apply(m,0).isEmpty())grants++;
        }else if(t.lord!=0){
            int phase=(turn/11)%9;
            if(phase==0){
                if(Decree.request(m,t,APPOINT,0,0).apply(m,0).isEmpty())revocations++;
            }else if(phase==1&&!free.isEmpty()){
                int previous=t.lord;
                if(Decree.request(m,t,APPOINT,free.get(0).id,0).apply(m,0).isEmpty()){
                    changes++;ok(m.fief(previous)==null,"previous lord has no seat");
                }
            }else if(phase==3)Decree.request(m,t,DEMAND,0,50).apply(m,0);
            else if(phase==4)Decree.request(m,t,FOCUS,Development.FARM.ordinal(),0).apply(m,0);
            else if(phase==5)Decree.request(m,t,WAIVE,0,0).apply(m,0);
            else if(phase==6)Decree.request(m,t,RATE,0,20).apply(m,0);
            else if(phase==7&&towns.size()>1)
                Decree.request(m,t,SUPPORT,towns.get((towns.indexOf(t)+1)%towns.size()).id,20).apply(m,0);
            else if(Decree.request(m,t,AID,1,20).apply(m,0).isEmpty())couriers++;
        }
    }
    private Provisioning supply;
    private void one(Expanse m){
        if(supply==null)supply=new Provisioning(m,geo,64);
        supply.deliver(m);
        govern(m);m.advance(geo,k->k%53==8,true);
        for(var t:m.towns){
            if(t.builder==0&&t.occupier>0)throw new AssertionError("lost protected land");
            if(t.lord!=0&&m.fief(t.lord)!=t)throw new AssertionError("two offices");
            if(!t.accounts.valid(m,t)||!t.local.valid())throw new AssertionError("invalid public balance");
        }
        for(var r:m.realms){
            if(!r.valid())throw new AssertionError("royal capacity");
            var p=r.peers;
            if(r.id>0&&(p.ruler==0)!=(p.line.until>m.turn))throw new AssertionError("overdue regency");
            if(departed.contains(p.ruler))throw new AssertionError("resurrected identity");
        }
    }
    static void run(){
        var a=new ContinuityChecks();var b=new ContinuityChecks();
        var live=OldBehaviour.create(geo,1);var stored=copy(live);
        for(int i=1;i<=20000;i++){
            a.one(live);b.one(stored);
            if(i%47==1||i%71==0||i==20000){
                String expected=G.toJson(live);stored=copy(stored);a.reads++;
                ok(expected.equals(G.toJson(stored)),"political divergence at "+i);
                a.peak=Math.max(a.peak,expected.getBytes(StandardCharsets.UTF_8).length);
            }
        }
        System.out.printf("P5 stress grants=%d changes=%d revocations=%d deaths=%d regencies=%d aid=%d towns=%d%n",
            a.grants,a.changes,a.revocations,a.royalDeaths,a.regencies,a.couriers,live.towns.size());
        ok(a.grants>10&&a.changes>10&&a.revocations>10&&a.royalDeaths>300&&a.regencies>10&&a.couriers>0,
            "long scenario exercised all mandates");
        ok(live.towns.size()>32&&live.log.size()<=100,"expanded atlas");
        System.out.printf("P3 CP8 20000 watches, reads %d, peak %d, grants %d, swaps %d, revocations %d, deaths %d, regencies %d, supplies %d%n",
            a.reads,a.peak,a.grants,a.changes,a.revocations,a.royalDeaths,a.regencies,a.couriers);
    }
}
