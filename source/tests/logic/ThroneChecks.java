package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.FrontierChecks.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Decree.Action.*;
import static realm.kingdoms.Peerage.*;

final class ThroneChecks {
    static Peerage court(Expanse m){return m.realms[1].peers;}
    static void designate(Expanse m,int id){
        var request=Decree.designate(m,1,id);
        ok(request.apply(m,1).isEmpty()&&!request.apply(m,1).isEmpty(),"fresh designation only");
    }
    static void kill(Expanse m,int id){
        var n=court(m).find(id);
        ok(Succession.deaths(m,List.of(n,n))&&!Succession.deaths(m,List.of(n)),"one death, one consequence");
    }
    private static void handover(){
        var m=AccountChecks.pair(1);var r=m.realms[1];var a=m.town(1);var b=m.town(2);
        a.local.grain=150;r.grain=100;
        m.turn=a.accounts.next;a.accounts.step(m,a);
        ok(Decree.request(m,b,AID,1,20).apply(m,1).isEmpty(),"simultaneous aid");
        var campaign=new Battle();campaign.id=1;campaign.attacker=2;campaign.defender=1;campaign.destination=1;
        campaign.force=6;campaign.local=5;campaign.start=19;campaign.arrival=22;campaign.finish=28;m.wars.add(campaign);m.nextWar=2;
        m.casualty(campaign,1,1);var war=G.toJson(campaign);String land=G.toJson(m.towns);
        designate(m,41);
        var old=r.peers.find(b.lord);
        old.remember(m.turn,Deed.BROKEN,9);
        int before=old.trust;
        var twin=copy(m);twin.realms[1].peers.find(b.lord).trust=98;
        kill(m,9);kill(twin,9);
        ok(r.peers.ruler==41&&r.peers.line.heir==0&&r.peers.line.until==0,"immediate succession");
        ok(G.toJson(m.towns).equals(land)&&G.toJson(campaign).equals(war)&&r.grain==80,"same lots, debts, army, war and stores");
        ok(old.trust!=before&&old.trust==court(twin).find(b.lord).trust&&old.memories.get(0).deed==Deed.BROKEN,
            "personal attitudes reassessed, bad experience retained");
        ok(old.recall().contains("旧王")&&court(twin).find(b.lord).recall().contains("悼念"),"different opinions of the same predecessor");
        int trust=old.trust;
        m=copy(m);a=m.town(1);b=m.town(2);r=m.realms[1];
        m.turn+=2;
        for(int i=0;i<2;i++){a.accounts.step(m,a);b.accounts.step(m,b);}
        ok(r.grain==90&&a.accounts.tax.received==10&&b.accounts.aid.received==20&&b.local.grain==50,"each waybill once");
        ok(r.peers.find(b.lord).trust==trust&&r.peers.find(b.lord).recall().contains(Peerage.nameOf(9)),"credit names the prior king");
        ok(G.toJson(m.wars.get(0)).equals(war),"no strategic losses on accession");
        System.out.println("P3 CP6 designated 41, charged war unchanged, tax 10 and relief 20 once, loyalty reassessed");
    }
    private static void votes(){
        var m=AccountChecks.pair(1);
        kill(m,9);
        ok(court(m).ruler==25&&m.fief(25)==null&&m.town(2).lord!=0&&m.town(1).lord==17,"majority and successor steward");
        var split=AccountChecks.pair(1);
        ok(Manors.appoint(split,1,split.town(2),33),"two rival electors");
        kill(split,9);
        ok(court(split).ruler==0&&court(split).line.until==3&&court(split).line.report.contains("未过半"),"split ballot");
        int deputy=court(split).line.regent;
        split=copy(split);split.advance(geo,k->true,false);kill(split,deputy);
        ok(court(split).line.until==3&&court(split).line.regent!=deputy,"regent death never restarts term");
        split=copy(split);split.advance(geo,k->true,false);split.advance(geo,k->true,false);
        ok(court(split).ruler!=0&&split.town(1).age==3&&court(split).line.until==0,"interregnum ends, daily upkeep continued");
        var empty=new Expanse();var peers=court(empty);
        Succession.deaths(empty,List.copyOf(peers.members));
        ok(peers.line.regent==0&&peers.line.until==3,"empty council");
        for(int i=0;i<3;i++){empty=copy(empty);empty.advance(geo,k->true,false);}
        ok(court(empty).ruler==65&&court(empty).members.size()==1,"a new identity ends a vacancy");
        var player=AccountChecks.pair(0);
        var house=player.realms[0];
        Decree.designate(player,0,8).apply(player,0);
        player.town(1).defiantUntil=20;house.peers.line.review(player,house);
        ok(house.peers.line.heir==0&&house.peers.line.report.contains("抗命"),"disqualification visible");
        ok(!Decree.designate(player,0,9).apply(player,0).isEmpty(),"no foreign heir");
        System.out.println("P3 CP6 majority, tie, regent dies, empty court, invalidation PASS");
    }
    private static void combinations(){
        for(int mask=1;mask<128;mask+=2){
            var m=AccountChecks.pair(1);designate(m,17);var other=copy(m);
            for(var model:List.of(m,other)){
                var batch=new ArrayList<Noble>();var peers=court(model);
                for(int i=0;i<7;i++)if((mask&1<<i)!=0)batch.add(peers.members.get(i));
                if(model==other)Collections.reverse(batch);
                Succession.deaths(model,batch);model.validate();
                for(int n=0;n<3;n++)model.advance(geo,k->true,false);
                int king=peers.ruler;
                ok(king!=0&&peers.find(king)!=null&&batch.stream().noneMatch(n->n.id==king),"one live king "+mask);
                ok(model.log.stream().filter(l->l.a==1&&l.text.contains("即位")).count()==1,"one accession "+mask);
            }
            ok(G.toJson(m).equals(G.toJson(other)),"death order independent "+mask);
        }
        System.out.println("P3 CP6 64 simultaneous casualty sets, both orders, same sole ruler PASS");
    }
    static void run(){handover();votes();combinations();}
}
