package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.*;
import static realm.kingdoms.FrontierWorld.put;
import static realm.kingdoms.ForgeCheck.say;

/** Real occupants and a marked capital fixture. The GameTest player is not the world's owner. */
final class RoyalChecks extends Capital {
    RoyalChecks(Scenario a){super(a);}
    private List<Pioneer> court(){
        var everyone=new ArrayList<Pioneer>();
        for(var e:x.w.getAllEntities())if(e instanceof Pioneer p&&p.peer!=0&&!p.isRemoved())everyone.add(p);
        return everyone;
    }
    private Pioneer king(){
        var rulers=court().stream().filter(u->u.role()==Pioneer.KING).toList();
        x.expect(rulers.size()==1,"one visible sovereign, court size "+court().size());
        return rulers.get(0);
    }
    void check()throws Exception{
        build();record();
        var people=people().stream().map(this::trades).toList();
        x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);x.m=x.f.sim;
        var treasury=x.m.realms[0];
        var ledger=BookIO.JSON.toJson(x.m);
        x.f.toggle(x.a.hero,true);
        var report=Chronicle.report(x.a.hero,x.f);
        x.expect(!report.grant()&&!x.m.charter&&BookIO.JSON.toJson(x.m).equals(ledger),"visitor cannot use the royal seal");
        x.expect(!new String(report.data(),StandardCharsets.UTF_8).contains("\"health\""),"no private health in report");
        var view=Chronicle.decode(report.data());
        x.expect(view.realms[0].grain==treasury.grain&&view.realms[0].peers.ruler==0,"orange stores and player throne");
        var ids=new HashSet<UUID>();
        for(var r:view.realms){
            var peers=r.peers;
            x.expect((peers.ruler==0)==(r.id==0),"only home has a player sovereign");
            for(var n:peers.members){
                x.expect(n.house()==r.id&&ids.add(n.identity()),"unique stable person");
                x.expect(view.candidate(r.id,n.id)==(n.id!=peers.ruler),"ruler excluded from candidates");
                x.expect(!view.candidate((r.id+1)%8,n.id),"no cross-realm mandate");
            }
        }
        x.f.audience.pulse();x.f.audience.pulse();
        var king=king();var id=king.getUUID();
        x.expect(x.m.realms[1].peers.ruler==king.peer&&court().size()>1,"same king as register, with candidate");
        x.f.audience.speak(x.a.hero,king);
        x.expect(x.a.hero.messages.stream().anyMatch(s->s.contains("君主")&&s.contains("王廷")),"audience");
        king.setHealth(9);x.f.checkMarches();
        x.a.pos(0,0);x.f.audience.pulse();x.expect(court().isEmpty(),"streamed out");
        near();x.f.audience.pulse();x.expect(id.equals(king().getUUID())&&king().getHealth()==9,"return without replacement");
        x.saveAndReturn();near();x.f.audience.pulse();
        x.expect(id.equals(king().getUUID())&&king().getHealth()==9,"reload without replacement");
        x.expect(people.equals(people().stream().map(this::trades).toList()),"same eight villagers, professions, xp, offer uses");
        var town=new Expanse.Town();town.id=1;town.x=864;town.z=800;town.stage=6;town.residents=15;
        x.m.towns.add(town);
        var safety=BookIO.JSON.toJson(x.m);
        x.f.order(x.a.hero,Decree.request(x.m,town,Decree.Action.APPOINT,8,0));
        x.f.order(x.a.hero,Decree.request(x.m,town,Decree.Action.AID,1,20));
        x.f.order(x.a.hero,Decree.request(x.m,town,Decree.Action.FOCUS,1,0));
        x.expect(safety.equals(BookIO.JSON.toJson(x.m)),"guest cannot appoint, pay or govern");
        say("P3 CP1 guest denied, profiles="+ids.size()+", capital residents="+people.size()+", one king at 9 HP after return and reload");
    }
}
