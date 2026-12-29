package realm.kingdoms;

import static realm.kingdoms.FrontierChecks.copy;
import static realm.kingdoms.FrontierChecks.ok;
import static realm.kingdoms.Peerage.*;
import static realm.kingdoms.Peerage.Answer.*;
import static realm.kingdoms.Peerage.Deed.*;

final class PeerageChecks {
    static void rule(){
        var m=FrontierChecks.heldSite(3,3);var t=m.town(1);
        var r=m.realms[2];var first=r.peers.members.get(1);var second=r.peers.members.get(2);
        t.frozen=false;t.progress=39;t.soil=9;t.water=7;t.waiting=2;
        r.grain=150;r.wood=r.stone=145;
        ok(!Manors.appoint(m,0,t,8)&&!Manors.appoint(m,2,t,r.peers.ruler),"country and throne protected");
        var full=copy(m);var waiting=full.town(1);
        var bay=waiting.local.warehouse.add(Justice.FRONTIER+waiting.id,65L);
        var sender=new java.util.UUID(0,91);
        for(int batch=1;batch<=5;batch++)waiting.local.warehouse.stage(waiting.local,bay,sender,batch,Warehouse.BREAD,64);
        waiting.local.warehouse.stage(waiting.local,bay,sender,6,Warehouse.BREAD,24);
        String prior=FrontierChecks.G.toJson(full);
        ok(!Manors.appoint(full,2,waiting,first.id)&&prior.equals(FrontierChecks.G.toJson(full)),
            "a private delivery occupies space but cannot finance the grant or erase crown stores");
        ok(Manors.appoint(m,2,t,first.id)&&!Manors.appoint(m,2,t,first.id),"once only");
        ok(r.grain==120&&r.wood==105&&r.stone==126&&t.local.grain==30&&t.waiting==0&&Petition.current(m,t)==Petition.NONE,"endowment clears stale royal wait");
        t.local.stone=60;
        var held=copy(m);held.town(1).frozen=true;
        m.advance(FrontierChecks.geo,k->false,false);held.advance(FrontierChecks.geo,k->false,false);
        var other=held.town(1).local;
        ok(t.stage==4&&other.grain-t.local.grain==14&&other.wood-t.local.wood==36&&other.stone-t.local.stone==24,"local paid upgrade");
        ok(r.balance().equals(held.realms[2].balance()),"no royal debit or duplicate income");
        var load=m.harvested(t,1);var before=t.local.balance();int crown=r.grain,grain=t.local.grain;
        ok(Manors.appoint(m,2,t,second.id)&&before.equals(t.local.balance())&&m.fief(first.id)==null,"swap keeps local goods");
        ok(!load.needsTransfer(2)&&m.deposit(t,load,2)&&!m.deposit(t,load,2)&&r.grain==crown&&t.local.grain==grain+2,"local receive after succession");
        r.grain=349;grain=t.local.grain;
        ok(Manors.appoint(m,2,t,0)&&r.grain==350&&t.local.grain==grain-1,"no discarded overflow");
        m=copy(m);t=m.town(1);r=m.realms[2];r.grain-=grain;
        Manors.remit(m,t);ok(t.local.grain==0&&r.grain==349&&m.stores(t)==r,"recovered on capacity");
        r.grain=0;String saved=FrontierChecks.G.toJson(m);
        ok(!Manors.appoint(m,2,t,first.id)&&saved.equals(FrontierChecks.G.toJson(m)),"insufficient funding");
        var fort=FrontierChecks.heldSite(5,6);var local=fort.town(1);
        var host=fort.realms[2];host.men=14;host.grain=130;host.wood=140;host.stone=110;
        var active=copy(fort);
        ok(Manors.appoint(fort,2,local,first.id),"completed local fort");
        fort.advance(FrontierChecks.geo,k->false,false);active.advance(FrontierChecks.geo,k->false,false);
        ok(host.men==15&&host.men==active.realms[2].men,"fort still supports the national roster after a grant");
        ok(local.local.wood==40,"one timber for maintenance, no future castle income");
        var world=OldBehaviour.create(FrontierChecks.geo,1);
        var supply=new Provisioning(world,FrontierChecks.geo);
        // Schedule a pause in dispatches after six days to give the
        // council a quiet period to build its reserves before testing grants.
        for(int i=0;i<1000;i++){
            if(i==120)for(var realm:world.realms)realm.next=1001;
            supply.deliver(world);world.advance(FrontierChecks.geo,k->false,true);
        }
        world.validate();
        long count=world.towns.stream().filter(s->s.lord!=0).count();
        ok(count>0&&world.towns.stream().noneMatch(s->s.builder==0&&s.lord!=0),"only neighbours appoint automatically");
        ok(world.towns.stream().noneMatch(s->s.name.contains("林森")||s.name.contains("森林")),"no redundant forest town names");
        System.out.println("P3 CP3 single local payment 14/36/24, estate overflow conserved; NPC estates after 1000="+count);
    }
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
        ok(!Succession.deaths(loaded,java.util.List.of(n))&&Succession.deaths(loaded,java.util.List.of(successor))&&
            !Succession.deaths(loaded,java.util.List.of(successor)),"ignore retired and repeated bodies");
        var land=loaded.town(1);
        ok(land.lord==0&&land.occupier==1&&land.residents==7&&loaded.realms[1].peers.ruler==king.id,"crown resumes, resident rights intact");
        m.occupy(t,2);
        ok(t.lord==0&&m.fief(n.id)==null&&m.candidate(1,n.id),"true capture ends original mandate");
        copy(m);
        System.out.println("P3 CP1 land, persons, stale bodies, death and reflag PASS");
    }
}
