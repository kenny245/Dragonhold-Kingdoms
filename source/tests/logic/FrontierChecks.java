package realm.kingdoms;

import com.google.gson.Gson;
import java.nio.file.*;
import java.util.*;
import static realm.kingdoms.Expanse.*;

public final class FrontierChecks {
    static final Gson G=new Gson();
    static Survey geo;
    static int tests,pairs;
    static void ok(boolean value,String line){tests++;if(!value)throw new AssertionError(line);}
    static Expanse copy(Expanse x){
        var y=G.fromJson(G.toJson(x),Expanse.class);y.validate();return y;
    }
    static int rank(Town t,int defender){return t.fallen()?0:t.occupier==defender?2:1;}
    static void historic(Path root)throws Exception{
        for(int turn:new int[]{154,500}){
            var m=G.fromJson(Files.readString(root.resolve("before-"+turn+".json")),Expanse.class);
            // These two extracts omit the NBT envelope and edition. They predate the peerage.
            m.edition=FIRST_EDITION;
            m.validate();
            ok(Arrays.stream(m.realms).allMatch(r->r.delivery!=null),"pre-upgrade realms must have a readable delivery report");
            var old=m.wars.stream().filter(b->b.finish==turn).findFirst().orElseThrow();
            ok(m.town(old.destination).name.equals(turn==154?"铁石鸣坡":"赫日枫泉"),"same historical town");
            int lastOrder=-1,lastOutcome=-1;
            for(int n=0;n<=old.force;n++){
                var x=copy(m);var b=x.battle(old.id);b.gone=n;
                int before=x.realms[b.defender].loss;
                // Those saves relied on 8 and 5 units of old automatic income.
                // Compare an unmodified no-supplier replay as well as exactly
                // the original funded defence, delivered by another owner.
                var dry=copy(x);
                dry.advance(geo,k->false,true);
                if(n==2||n==3){
                    var post=dry.town(b.destination);
                    ok(rank(post,b.defender)==2&&post.residents==(turn==154?11:10),"unfunded hold");
                    ok(dry.realms[b.defender].loss-before==(turn==154?5:3)&&
                        dry.realms[b.defender].grain==(turn==154?0:54),"no hidden restoration of siege income");
                }
                Provisioning.consignment(x.realms[b.defender],turn==154?8:5);
                x.advance(geo,k->false,true);
                var t=x.town(b.destination);
                if(n==2||n==3){
                    System.out.printf("round=%d %s attackersLost=%d held=%s residents=%d morale=%d defenderLoss=%d grain=%d%n",
                        turn,t.name,n,rank(t,b.defender)==2,t.residents,t.order,x.realms[b.defender].loss-before,x.realms[b.defender].grain);
                    ok(rank(t,b.defender)==2&&t.residents==(turn==154?11:10),"reference hold");
                    ok(x.realms[b.defender].loss-before==(turn==154?5:3)&&x.realms[b.defender].grain==(turn==154?8:59),"unchanged defence context");
                }
                ok(t.order>=lastOrder&&rank(t,b.defender)>=lastOutcome,"historical defence monotone");
                lastOrder=t.order;lastOutcome=rank(t,b.defender);
            }
        }
    }
    static Expanse situation(int order,int strength,int defenders,int theirLoss,int ownLoss){
        var m=new Expanse();m.turn=13;
        var t=new Town();t.id=1;t.x=992;t.z=800;t.y=65;t.stage=6;t.residents=12;t.order=order;t.name="沙台";
        t.occupier=t.builder=2;t.peace=90;m.towns.add(t);
        var b=new Battle();b.id=9+order;b.attacker=1;b.defender=2;b.force=strength;b.local=defenders;
        b.gone=theirLoss;b.foes=ownLoss;b.destination=1;b.start=8;b.arrival=11;b.finish=14;
        m.wars.add(b);m.realms[1].men=m.realms[2].men=40;
        for(var r:m.realms)r.next=900;
        return m;
    }
    static void monotone(){
        for(int order=2;order<=100;order+=2)for(int force:new int[]{3,9,12,17})
          for(int def:new int[]{2,7,15})for(int casualties=0;casualties<=def;casualties++){
            int morale=-1,outcome=-1,civ=-1;
            for(int loss=0;loss<=force;loss++){
                var m=situation(order,force,def,loss,casualties);
                m.advance(geo,k->false,true);var t=m.town(1);
                ok(t.order>=morale&&rank(t,2)>=outcome&&t.residents>=civ,"extra attacker death hurt defenders");
                ok(m.realms[1].loss<=force&&m.realms[2].loss<=def,"cannot lose more than present");
                ok(!t.fallen()||m.log.stream().noneMatch(l->l.text.contains("失去补给")),"true cause of war damage");
                ok(loss<force||!t.fallen()&&t.occupier==2,"destroyed army cannot sack a town");
                if(loss>0)pairs++;
                outcome=rank(t,2);morale=t.order;civ=t.residents;
            }
        }
        System.out.println("monotone adjacent outcomes "+pairs);
    }
    static void muster(){
        var m=situation(76,10,8,0,0);var b=m.wars.get(0);
        int a=m.realms[1].men;
        for(int i=0;i<3;i++)ok(m.casualty(b,0,i),"vanguard died");
        ok(!m.casualty(b,0,1)&&m.realms[1].men==a-3&&m.realms[1].loss==3,"no double-counting");
        ok(b.line(0,false)==0&&Integer.bitCount(b.line(0,true))==4,"no replacement before gate");
        var restored=copy(m);
        ok(!restored.casualty(b,0,3)&&restored.realms[1].loss==3,"stale object with matching campaign number");
        b=restored.wars.get(0);
        ok(!restored.casualty(b,2,0)&&!restored.casualty(b,-1,1),"unknown sides cannot debit either realm");
        ok((b.line(0,true)&7)==0&&b.remaining(0)==7&&b.rear()==3,"only living rear ranks");
        for(int i=3;i<10;i++)restored.casualty(b,0,i);
        ok(b.line(0,true)==0&&b.line(0,false)==0,"empty field");
        restored.advance(geo,k->false,true);
        ok(restored.realms[1].loss==10&&restored.wars.isEmpty()&&restored.town(1).occupier==2,"no second charge after battle");
        m=situation(68,10,8,2,3);b=m.wars.get(0);b.finish=26;
        m.advance(geo,k->false,false);
        ok(m.withdrawn==1&&m.wars.isEmpty()&&m.realms[1].loss==2&&m.realms[2].loss==3,"suspension settles actual casualties");
        ok(m.lastCost.contains("军费")&&m.realms[1].peace==m.turn+8&&m.town(1).peace==m.turn+8,"terms of withdrawal");
        int loss=m.realms[1].loss;
        ok(!m.casualty(b,0,5)&&m.realms[1].loss==loss,"withdrawn campaign cannot be charged");
        m=copy(m);m.advance(geo,k->false,true);
        ok(m.realms[1].loss==loss&&!m.lastBattle.isEmpty(),"withdrawal survives restart");
        b=new Battle();b.gone=99;b.foes=5;b.force=6;b.local=4;b.normalize();
        ok(b.remaining(0)==0&&b.remaining(1)==0&&b.gone==6&&b.foes==4,"clamp old overcount");
    }
    static void charterLayouts(){
        for(boolean continent:new boolean[]{false,true})for(int h=0;h<=7;h++){
            var m=new Expanse();m.continent=continent;m.turn=10;m.permit(true);
            ok(m.send(geo,m.realms[h],k->false),"departure "+h);
            var t=m.town(1);
            int layout=continent&&h!=0?1:0;
            ok(t.layout==layout,"issued layout "+h);
            t.stage=1;t.residents=4;
            int start=t.tile();
            m.unsuitable(geo,t,"断崖",k->false);
            ok(t.tile()!=start&&t.layout==layout,"same plan after survey "+h);
            if(h!=0)m.occupy(t,h==3?7:3);
            var saved=copy(m).town(1);
            ok(saved.builder==h&&saved.layout==layout&&saved.occupier==t.occupier,"fixed charter after flag and reload "+h);
        }
        System.out.println("SIM-03 old and continental dispatch, relocation, flag and plan restore PASS");
    }
    static void resiting(){
        var m=OldBehaviour.create(geo,1);var t=m.town(1);
        for(var realm:m.realms)realm.next=realm.nextMission=2000;
        while(t.stage!=1)m.advance(geo,k->false,false);
        int rejected=t.tile();String name=t.name;
        var r=m.realms[0];int paid=m.claimed;
        m.unsuitable(geo,t,"私人用地",k->true);
        ok(t.awaitingSite()&&t.zone()==0&&t.tile()==rejected&&t.siteMessage().contains("暂无合适地块"),"honest pending site");
        m=copy(m);t=m.town(1);
        for(int n=0;n<12;n++)m.advance(geo,k->true,false);
        ok(t.reroutes==1&&t.age==0&&t.residents==4&&m.realms[0].launches==1,"no repeated claim");
        var held=copy(m);
        var reserved=geo.seek(m,0,t.id,k->false);
        ok(reserved!=null,"there is a potential alternative");
        int protectedLand=reserved.cell().key();
        m.advance(geo,k->k==protectedLand,false);held.advance(geo,k->true,false);
        ok(!t.frozen&&t.id==1&&t.name.equals(name)&&t.stage==1&&t.residents==4&&t.tile()!=protectedLand&&
            t.tile()!=rejected&&t.reroutes==1&&m.realms[0].launches==1&&m.claimed==paid,"existing charter retargeted");
        r=m.realms[0];var same=held.realms[0];
        ok(r.grain==same.grain&&r.wood==same.wood&&r.stone==same.stone&&r.home==same.home,"no second fee or migration");
        var done=copy(m);var chosen=done.town(1).tile();
        var funding=new Provisioning(done,geo);
        for(int i=0;i<60;i++){funding.deliver(done);done.advance(geo,k->false,false);}
        ok(done.town(1).tile()==chosen&&done.town(1).stage==6&&done.realms[0].launches==1,"stable choice and old paid ranks");
        var many=OldBehaviour.create(geo,1);
        while(many.town(1).stage<1)many.advance(geo,k->false,false);
        many.unsuitable(geo,many.town(1),"断崖",k->true);
        many=copy(many);
        var settled=new Provisioning(many,geo);
        while(many.turn<1000){settled.deliver(many);many.advance(geo,k->false,false);}
        ok(many.realms[0].launches>4&&many.towns.stream().filter(a->a.builder==0&&a.stage==6&&!a.frozen).count()>=4,
            "1000 watches: original team recovers, other teams continue");
        System.out.println("Fix2 original charter resumed, protected alternatives skipped, multiple orange towns at rank 6 PASS");
    }
    static void oldCentre(){
        for(int edge:new int[]{0,1280,1408,1536,2048,3328,4096}){
            var used=new BitSet();
            for(int x=32-edge;x<edge;x+=64)for(int z=32-edge;z<edge;z+=64)used.set(Survey.tile(x,z));
            var m=new Expanse();m.permit(true);
            var home=m.realms[0];
            var before=G.toJson(home);
            var first=m.attempt(geo,home,used::get);
            if(edge>3200){
                ok(first==Launch.NO_SITE&&m.preview(geo,used::get)==Launch.NO_SITE,"no reachable ground");
                ok(before.equals(G.toJson(home)),"no fee or fictitious cooldown");
            }else{
                ok(first==Launch.READY,"first expedition around old centre "+edge);
                var t=m.town(1);
                int d=Survey.dist(t.x,t.z,t.ax,t.az);
                ok((d<=1390)==(edge<1408)&&d<=3200,"local first, distant only when necessary");
                if(edge==0)ok(t.x==-864&&t.z==-352,"unobstructed starter unchanged");
                if(edge==1280)ok(t.x==-32&&t.z==-1312,"last local alternative unchanged");
            }
            var supply=new Provisioning(m,geo);
            while(m.turn<1000){supply.deliver(m);m.advance(geo,used::get,true);}
            m=copy(m);
            ok((edge>3200?m.realms[0].launches==0:m.realms[0].launches>=4)&&m.towns.stream().noneMatch(t->used.get(t.tile())),
                "after 1000 watches and reload, old centre "+edge);
            System.out.println("Old centre ±"+edge+" launches="+m.realms[0].launches+" towns="+m.towns.size());
        }
    }
    static void terrainAlternatives(){
        var a=new Survey.Cell(800,32,130,4,5,13,8,1,2);
        var b=new Survey.Cell(864,32,132,4,5,13,8,1,2);
        var c=new Survey.Cell(928,32,137,4,5,13,8,1,2);
        var valley=new Survey.Cell(800,672,69,4,11,6,5,1,8);
        var land=new Survey(731,List.of(a,b,c,valley),List.of(new Survey.Hub(0,0,0,303,0)));
        land.roaming=true;
        var m=new Expanse();m.permit(true);
        var r=m.realms[0];
        ok(m.send(land,r,k->k!=a.key()),"first survey");
        var t=m.town(1);
        while(t.stage<1)m.advance(land,k->false,false);
        int stock=r.grain+r.wood+r.stone,home=r.home;
        m.unsuitable(land,t,"苔石",k->false);
        ok(t.tile()==b.key(),"first retry stays nearby");
        var island=copy(m);
        m.unsuitable(land,t,"苔石",k->false);
        ok(t.tile()==valley.key()&&t.reroutes==2,"a second failure favours another terrain");
        ok(r.launches==1&&t.residents==4&&r.grain+r.wood+r.stone==stock&&r.home==home,"no new fee or settlers");
        island.unsuitable(land,island.town(1),"苔石",k->k==valley.key());
        ok(island.town(1).tile()==c.key(),"keep a nearby fallback and honour protected land");
        System.out.println("P2.5 nearby retry, different terrain after repeated rejection and island fallback PASS");
    }
    static void camps(){
        var s=new Expanse();s.permit(true);s.send(geo,s.realms[0],x->false);
        while(s.town(1).stage!=1)s.advance(geo,x->false,true);
        var t=s.town(1);t.frozen=t.surveyed=true;t.reason="玩家施工";
        s=copy(s);
        var supply=new Provisioning(s,geo);
        while(s.turn<1000){supply.deliver(s);s.advance(geo,x->false,true);s.validate();}
        ok(s.realms[0].launches>4&&s.town(1).frozen,"saved first camp no longer vetoes the kingdom");
        System.out.println("frozen camp at round 1000 launches "+s.realms[0].launches);
    }
    static Expanse caravan(){
        var m=situation(88,15,9,0,0);m.wars.clear();
        var t=m.town(1);t.builder=t.occupier=0;t.stage=4;t.residents=8;
        var j=new Journey();j.id=1;j.base=1;j.start=8;j.arrival=12;j.finish=15;j.amount=20;j.load=20;
        j.toX=1300;j.toZ=997;j.role=2;m.journeys.add(j);
        m.realms[0].launches=1;m.realms[0].nextMission=90;m.permit(true);
        return m;
    }
    static void expeditions(){
        for(int killed=0;killed<=3;killed++){
            var m=caravan();var j=m.journeys.get(0);m.permit(false);
            for(int i=0;i<Math.min(2,killed);i++){
                ok(j.loss(i,m.turn,0,0,0,1)&&!j.loss(i,m.turn,0,0,0,2),"a courier dies once");
            }
            if(killed==3){
                m=caravan();j=m.journeys.get(0);m.permit(false);
                j.loss(0,13,5,7,8,100);
                ok(!j.reclaim(0,13,333)&&!j.reclaim(1,13,710),"invalid salvage");
                ok(j.reclaim(1,13,165)&&!j.reclaim(1,13,169),"survivor saves the lost half once");
            }
            int prev=m.realms[0].forage;
            m=copy(m);m.advance(geo,k->false,false);
            ok(m.realms[0].forage==prev,"no passive output under pause");
            var village=m.town(1);village.made=2;
            var store=village.local.warehouse.add(Justice.FRONTIER+1,1223);
            int[] wheat=new int[Warehouse.GOODS];wheat[Warehouse.WHEAT]=1;
            var harvest=m.load(village,1,wheat,new UUID(1,1),0);
            ok(harvest!=null&&m.deposit(village,harvest,0,store)&&!m.deposit(village,harvest,0,store)&&
                village.local.warehouse.at(village.local,store,Warehouse.WHEAT)==1,"one physical harvest");
            ok(m.realms[0].forage==prev+1,"production continues under pause");
            ok(killed==2||!m.journeys.isEmpty(),"existing voyage retained");
            m=copy(m);m.advance(geo,k->true,false);int paid=killed==1?10:killed==2?0:20;
            ok(m.realms[0].received==paid&&m.journeys.isEmpty(),"actual deposited amount");
            ok(m.lastDelivery.contains(killed==2?"全队遇难":killed==1?"折损一人":killed==3?"接回遗货":"归来"),"report explains arrival");
            m.permit(true);int next=m.realms[0].next;m.permit(false);m.permit(true);
            ok(next==m.realms[0].next&&next==900,"charter cannot bypass cooldown");
            m.advance(geo,k->false,true);
            ok(m.realms[0].received==paid&&m.realms[0].missions==(paid==0?0:1),"one delivery");
        }
        var shortfall=caravan();shortfall.permit(false);
        var t=shortfall.town(1);var r=shortfall.realms[0];r.grain=0;r.home=47;r.men=30;r.treasury=0;
        t.stage=1;t.residents=14;t.order=77;
        for(int i=0;i<7;i++)shortfall.advance(geo,k->false,false);
        ok(t.grainDebt>0&&t.order<77&&r.launches==1,"paused kingdom still suffers hunger");
        var m=new Expanse();m.permit(true);m.send(geo,m.realms[0],x->false);m.permit(false);
        for(int i=0;i<90;i++)m.advance(geo,x->false,true);
        ok(m.town(1).stage>1&&m.realms[0].launches==1&&m.journeys.stream().noneMatch(j->j.house==0),"settle already departed wave, no new orange departures");
        var resupply=new Provisioning(m,geo);
        m.permit(true);for(int i=0;i<80;i++){resupply.deliver(m);m.advance(geo,x->false,true);}
        ok(m.realms[0].launches>1,"resume normally");
    }
    static void stores(){
        for(int role=1;role<=4;role++){
            var m=caravan();var j=m.journeys.get(0);j.role=role;
            var r=m.realms[0];m.permit(false);
            r.grain=350;r.wood=340;r.stone=330;r.treasury=550;
            // No matter what the capacity is after production, the history and
            // credit must agree with the difference between a full and empty return.
            var other=copy(m);other.journeys.get(0).load=0;
            for(int n=0;n<2;n++){m.advance(geo,k->false,false);other.advance(geo,k->false,false);}
            var ref=other.realms[0];
            int extra=switch(role){case 1->r.grain-ref.grain;case 2->r.wood-ref.wood;case 3->r.stone-ref.stone;default->r.treasury-ref.treasury;};
            ok(r.received==extra&&extra>=0&&extra<=20&&r.delivery.contains("入库 "+extra+j.unit()),"actual warehouse capacity");
            ok(other.realms[0].received==0,"empty pickup paid zero");
            ok(j.signed==extra&&j.carrying()+extra==20&&j.waiting,"unloaded remainder retained");
            m=copy(m);r=m.realms[0];r.spend(role,20,"release space");m.advance(geo,k->false,false);
            ok(r.received==20&&m.journeys.isEmpty(),"reopen accepts unclaimed tail exactly once");
        }
        var m=caravan();var j=m.journeys.get(0);
        j.loss(0,13,5,7,8,100);ok(j.reclaim(1,13,225),"cargo recovered");
        m=copy(m);j=m.journeys.get(0);j.loss(1,13,5,7,8,300);
        m.advance(geo,k->false,true);
        ok(m.realms[0].received==0&&m.realms[0].lostCrews==1&&m.journeys.isEmpty(),"recovered cargo lost before deposit");
    }
    static void localCargo(){
        // Compare the same real capture with and without three unbanked lots.
        // Existing war spoils, national upkeep and the verdict must match.
        boolean captured=false;
        for(int order=100;order>=90&&!captured;order--){
            var m=situation(order,15,2,0,2);var t=m.town(1);t.made=3;
            var control=copy(m);var battle=m.wars.remove(0);
            for(int job=1;job<=3;job++)ok(m.harvested(t,job)!=null,"local cut");
            m.wars.add(battle);
            ok(!m.deposit(t,t.loads[0],2),"siege pause");
            m.advance(geo,k->false,true);control.advance(geo,k->false,true);
            ok(m.lastBattle.equals(control.lastBattle)&&m.lastCost.equals(control.lastCost)&&
                G.toJson(m.realms).equals(G.toJson(control.realms)),"no change to war spoils or casualties");
            if(t.occupier!=1)continue;
            captured=true;
            ok(t.hauls==0&&m.log.stream().filter(l->l.text.contains("待移交")).count()==3,"capture no auto-credit");
            for(int job=1;job<=3;job++){
                var lot=t.loads[job-1];int room=m.realms[1].room(job);
                ok(lot.owner==2&&lot.amount==2&&!m.deposit(t,lot,1)&&!m.deposit(t,lot,2),"old goods held");
                ok(m.handover(t,lot,1)&&!m.handover(t,lot,1)&&m.realms[1].room(job)==room,"single handover");
                ok(m.deposit(t,lot,1)&&!m.deposit(t,lot,1)&&m.realms[1].room(job)==room-2,"one receipt");
            }
            ok(t.hauls==3&&m.realms[1].harvest==6,"three independent jobs");
        }
        ok(captured,"capture fixture");
        var m=situation(90,7,2,0,0);m.wars.clear();var t=m.town(1);t.made=3;
        for(int job=1;job<=3;job++){
            var lot=m.harvested(t,job);
            ok(lot!=null&&m.harvested(t,job)==null,"one lot per lane");
            m.occupy(t,3);m.occupy(t,4);
            var pause=new Battle();pause.destination=t.id;m.wars.add(pause);
            ok(!m.handover(t,lot,4),"siege still suspends work");m.wars.clear();
            ok(!m.handover(t,lot,3)&&m.handover(t,lot,4),"only present crown");
            m.occupy(t,2);
            ok(!m.deposit(t,lot,2)&&m.handover(t,lot,2),"second change after signature");
            var r=m.realms[2];r.receive(job,r.room(job));
            ok(!m.deposit(t,lot,2)&&lot.state==LocalLoad.State.FULL,"full");
            m=copy(m);t=m.town(1);r=m.realms[2];lot=t.loads[job-1];
            r.receive(job,-1);
            ok(!m.deposit(t,lot,2)&&r.room(job)==1,"one free slot held");
            r.receive(job,-1);
            ok(m.deposit(t,lot,2)&&r.room(job)==0,"whole lot deposited");
        }
        for(int n=0;n<20000;n++){
            int job=n%3+1;var stale=t.loads[job-1];var lot=m.harvested(t,job);
            var r=m.realms[2];r.receive(job,-2);
            ok(!m.deposit(t,stale,2)&&m.deposit(t,lot,2)&&!m.deposit(t,lot,2),"old receipt cannot cash next lot");
            if(n%101==0){m=copy(m);t=m.town(1);}
        }
        ok(t.hauls==20003&&m.realms[2].harvest==40006&&t.loads.length==3,"bounded receipts");
        for(int j=1;j<=3;j++)m.harvested(t,j);
        t.order=t.residents=0;m.advance(geo,k->false,false);m=copy(m);t=m.town(1);
        ok(t.fallen()&&Arrays.stream(t.loads).allMatch(l->l.state==LocalLoad.State.LOST),"fallen town loss");
        for(int i=0;i<90&&t.fallen();i++)m.advance(geo,k->false,false);
        ok(!t.fallen()&&t.revival==1,"revival");
        for(var l:t.loads)ok(!m.deposit(t,l,t.occupier)&&!m.handover(t,l,t.occupier),"no revival of cargo");
        ok(t.hauls==20003&&m.harvested(t,1)!=null,"new production after recovery");
        System.out.println("CP3 paired capture, 3 trades, repeated crowns, 20000 receipts, complete loss and revival PASS");
    }
    static void migrations(){
        var initial=new Expanse();initial.realms[1].next=0;
        ok(initial.send(geo,initial.realms[1],k->false),"charter");
        for(var r:initial.realms)r.next=900;
        while(initial.town(1).stage<0)initial.advance(geo,k->false,false);
        var route=initial.town(1);int home=initial.realms[1].home;
        ok(route.residents==4&&route.stage==0,"four households on route");
        for(int mask=0;mask<64;mask++){
            var m=copy(initial);var t=m.town(1);
            ok(!m.migrantDeaths(route,mask)&&!m.migrantDeaths(t,64),"stale or invalid seats");
            ok(m.migrantDeaths(t,mask)==(mask!=0),"confirmed group");
            ok(!m.migrantDeaths(t,mask),"duplicate group");
            m=copy(m);t=m.town(1);
            for(int i=0;i<6;i++)ok(t.marching(i)==((mask&(1<<i))==0),"survivor "+i);
            ok(t.representatives()==3-Integer.bitCount(mask&7)&&t.escorts()==3-Integer.bitCount(mask>>3)&&
                t.residents==4&&m.realms[1].home==home,"field roll separate from census");
            while(m.turn<t.due)m.advance(geo,k->false,false);
            ok(t.stage==1&&t.residents==4&&t.marchLosses()==mask&&m.claimed==1,"four arrived");
            String camp=t.name+"安营";
            ok(!m.migrantDeaths(t,63)&&m.log.stream().filter(l->l.text.contains(camp)&&l.text.contains("4 户落户")).count()==1,
                "closed march");
        }
        var orange=new Expanse();orange.permit(true);
        ok(orange.send(geo,orange.realms[0],k->false),"orange charter");
        for(var r:orange.realms)r.next=900;
        while(orange.town(1).stage<0)orange.advance(geo,k->false,false);
        var town=orange.town(1);int due=town.due;
        ok(orange.migrantDeaths(town,19),"prior deaths on held expedition");
        orange.govern(15,true);
        for(int n=0;n<7;n++)orange.advance(geo,k->false,false);
        orange=copy(orange);town=orange.town(1);
        ok(town.stage==0&&town.marchLosses()==19&&town.due==due+7,"changing dates never resets the party");
        orange.govern(80,false);
        while(orange.turn<town.due)orange.advance(geo,k->false,false);
        ok(town.stage==1&&town.residents==4&&town.marchLosses()==19,"delayed arrival");
        System.out.println("CP4 all 64 casualty sets, duplicate, stale, reload and four arrivals PASS");
    }
    static Expanse heldSite(int made,int stage){
        var m=situation(90,7,2,0,0);m.wars.clear();
        var t=m.town(1);t.made=made;t.stage=stage;t.frozen=t.surveyed=true;
        t.residents=10;t.base=65;t.reason="玩家施工";
        for(var r:m.realms)r.nextMission=900;
        return m;
    }
    static void interruptedWorks(){
        for(int hold:new int[]{PRIVATE,OBSTRUCTED,DRAGON,ALARM,UNLOADED,CREW,SIEGE,UNCERTAIN}){
            var m=heldSite(2,3);var t=m.town(1);
            t.frozen=hold==PRIVATE||hold==UNCERTAIN;t.hold=hold;t.progress=39;t.cursor=2;
            var r=m.realms[2];r.grain=160;r.wood=r.stone=145;
            var fixed=copy(m);fixed.town(1).frozen=true;fixed.town(1).hold=PRIVATE;
            m.danger(t,"龙袭",36);fixed.danger(fixed.town(1),"龙袭",36);
            for(int n=1;n<=28;n++){
                m.advance(geo,k->false,false);fixed.advance(geo,k->false,false);
                if(n==3||n==18){m=copy(m);t=m.town(1);}
                ok(t.age==n&&t.trauma==0&&t.cursor==2&&t.stage==3&&t.made==2&&t.progress==39,"hold "+hold);
                ok(G.toJson(m.realms).equals(G.toJson(fixed.realms)),"only upkeep and normal production");
            }
            t.hold=OPEN;t.frozen=false;
            m.advance(geo,k->false,false);fixed.advance(geo,k->false,false);
            r=m.realms[2];var other=fixed.realms[2];
            ok(t.stage==4&&t.progress==0&&other.grain-r.grain==14&&other.wood-r.wood==36&&other.stone-r.stone==24,"one charge on release");
            t.hold=hold;m=copy(m);
            m.advance(geo,k->false,false);
            ok(m.town(1).stage==4&&m.town(1).progress==0&&m.town(1).cursor==2,"new hold preserves paid work");
        }
        System.out.println("Fix1 eight holds, 28 watches, rollback-free progress and one resumed charge PASS");
    }
    static void settledProduction(){
        var m=heldSite(5,6);var t=m.town(1);m.danger(t,"龙袭",36);
        var clear=copy(m);var control=clear.town(1);control.frozen=false;control.stage=5;
        for(int i=1;i<=6;i++){
            m.advance(geo,k->false,false);clear.advance(geo,k->false,false);
            if(i==3)m=copy(m);
            t=m.town(1);
            ok(t.age==i&&t.trauma==0&&t.order==control.order&&t.residents==control.residents,"held town kept ageing");
            ok(G.toJson(m.realms).equals(G.toJson(clear.realms)),"five operating districts, no early sixth income");
        }
        ok(t.order==66&&t.residents==11&&t.stage==6&&t.made==5&&t.cursor==0&&t.frozen,"one shock, population and held work");
        // Unfinished, unplaced facilities produce nothing. Remote settlements
        // still develop their strategic ranks before the first site survey.
        var first=heldSite(0,5);var camp=heldSite(0,1);
        for(int i=0;i<5;i++){first.advance(geo,k->false,false);camp.advance(geo,k->false,false);}
        ok(first.town(1).age==0&&first.town(1).facilities()==0&&G.toJson(first.realms).equals(G.toJson(camp.realms)),"no site yield");
        var remote=heldSite(0,4);t=remote.town(1);t.surveyed=t.frozen=false;
        ok(t.facilities()==4,"offscreen rank retained");
        var queued=heldSite(2,3);t=queued.town(1);t.progress=39;
        var r=queued.realms[2];r.grain=210;r.wood=200;r.stone=200;
        for(int n=0;n<5;n++)queued.advance(geo,k->false,false);
        ok(t.stage==3&&t.progress==39&&t.age==5,"no paying for the next upgrade during the hold");
        t.frozen=false;queued.advance(geo,k->false,false);
        ok(t.stage==4&&t.progress==0,"resume existing investment");
        var hungry=heldSite(1,2);t=hungry.town(1);
        for(int i=2;i<=7;i++){
            var s=new Town();s.id=i;s.x=992+64*i;s.z=800;s.builder=s.occupier=2;s.stage=s.made=1;
            s.residents=10;s.surveyed=true;s.frozen=true;hungry.towns.add(s);
        }
        r=hungry.realms[2];r.grain=r.treasury=0;r.men=42;int before=t.residents;
        for(int i=0;i<3;i++)hungry.advance(geo,k->false,false);
        ok(t.grainDebt==3&&t.residents==before-1&&t.order==72,"famine still affects a blocked town");
        hungry.danger(t,"龙袭",90);hungry.advance(geo,k->false,false);
        ok(t.fallen()&&t.frozen,"desertion leaves the work order intact");
        var patrol=heldSite(2,6);t=patrol.town(1);patrol.turn=25;
        ok(patrol.realms[2].issue(60,0,0,"controlled demand"),"low supplies create the order");
        patrol.realms[2].nextMission=0;patrol.advance(geo,k->false,false);
        ok(patrol.journeys.isEmpty(),"unbuilt workshop cannot launch a mission");
        t.made=3;patrol.turn=33;patrol.advance(geo,k->false,false);
        ok(patrol.journeys.size()==1&&patrol.journeys.get(0).base==1,"old workshop can launch during blockade");
        var revived=heldSite(5,6);t=revived.town(1);revived.danger(t,"龙袭",120);
        revived.advance(geo,k->false,false);ok(t.fallen(),"abandoned while held");
        for(int n=0;n<75&&t.fallen();n++)revived.advance(geo,k->false,false);
        ok(!t.fallen()&&t.revival==1&&t.made==5&&t.frozen&&t.residents==4,"revive old town, preserve the hold");
        var war=situation(90,7,4,7,1);t=war.town(1);t.frozen=t.surveyed=true;t.made=5;
        war.advance(geo,k->false,true);
        ok(war.wars.isEmpty()&&war.agreed==1&&war.withdrawn==0&&t.age==1,"blocked upgrade does not cancel a siege");
        System.out.println("CP6 held 5/6, one shock, six watches, food, income, growth, exhaustion, no duplicate funding PASS");
    }
    static void tick(Expanse m,int n){
        if(n%173==0)m.permit(!m.charter);
        int before=m.realms[0].launches;
        for(var b:m.wars)if((b.id+n)%3==0){
            int side=n%2;
            for(int i=0;i<b.total(side);i++)if(b.alive(side,i)){m.casualty(b,side,i);break;}
        }
        for(var j:m.journeys)if(j.back(m.turn)&&n%5==0){
            j.loss((n/5)%2,m.turn,j.toX,66,j.toZ,n*1200L);
            if(n%7==0)j.reclaim(1-(n/5)%2,m.turn,n*1200L+60);
        }
        // The new finite economy can finish its first campaign before
        // watch 137. Force one actual in-flight stop in both paired runs.
        boolean pause=n%137==0||m.withdrawn==0&&!m.wars.isEmpty();
        m.advance(geo,k->(k%359)==107,!pause);
        if(!m.charter)ok(m.realms[0].launches==before,"pause prevented every new charter");
        if(n%8==0)m.validate();
    }
    static void endurance(){
        var plain=OldBehaviour.create(geo,1);var saved=copy(plain);
        var liveSupplies=new Provisioning(plain,geo);var savedSupplies=new Provisioning(saved,geo);
        int snapshots=0,peak=0;
        for(int n=1;n<=20000;n++){
            liveSupplies.deliver(plain);savedSupplies.deliver(saved);
            tick(plain,n);tick(saved,n);
            if(n%47==0||n==20000){
                saved=copy(saved);snapshots++;
                String state=G.toJson(plain);
                ok(state.equals(G.toJson(saved)),"divergence after save at "+n);
                peak=Math.max(peak,state.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
                for(var j:saved.journeys)ok(j.survivors()>0&&j.carrying()<=j.amount,"invalid delivery on long run");
                for(var b:saved.wars)ok(b.gone<=b.force&&b.foes<=b.local&&b.chargedA==b.gone&&b.chargedD==b.foes,"invalid losses on long run");
            }
        }
        System.out.printf("P5 long towns=%d wars=%d fought=%d halted=%d%n",plain.towns.size(),plain.wars.size(),plain.fought,plain.withdrawn);
        ok(plain.towns.size()>32&&plain.wars.size()<=2&&plain.log.size()<=100&&plain.withdrawn>0,"bounded long run");
        System.out.printf("ENDURANCE 20000 rounds snapshots=%d peakState=%d towns=%d fought=%d halted=%d paid=%d lost=%d%n",
                snapshots,peak,plain.towns.size(),plain.fought,plain.withdrawn,
                Arrays.stream(plain.realms).mapToInt(x->x.missions).sum(),Arrays.stream(plain.realms).mapToInt(x->x.lostCrews).sum());
    }
    static void mandates(){
        for(int n:new int[]{29,30,31,85})for(boolean rebel:new boolean[]{false,true}){
            var m=new Expanse();m.govern(n,rebel);var r=m.realms[0];var before=G.toJson(r);
            boolean sign=n>=30&&!rebel;
            ok(m.accepts()==sign&&!m.charter&&!m.departures(0),"can sign versus already signed");
            m.permit(true);ok(m.charter==sign,"no unlawful signing");
            if(!sign){ok(!m.send(geo,r,k->false)&&G.toJson(r).equals(before),"rejected order costs nothing");continue;}
            var snap=G.toJson(m);
            ok(m.preview(geo,k->true)==Launch.NO_SITE&&m.preview(geo,k->false)==Launch.READY,"same site eligibility");
            ok(G.toJson(m).equals(snap),"preview is side effect free");
            int grain=r.grain;r.grain=0;
            ok(m.preview(geo,k->false)==Launch.SUPPLIES&&!m.send(geo,r,k->false),"funds change after display");
            r.grain=grain;int home=r.home;r.home=17;
            ok(m.preview(geo,k->false)==Launch.PEOPLE&&!m.send(geo,r,k->false),"short of households");
            r.home=home;r.next=m.turn+1;ok(m.preview(geo,k->false)==Launch.WAIT,"cooldown");
            r.next=m.turn;r.launches=4;ok(m.preview(geo,k->false)==Launch.READY,"fifth charter");r.launches=0;
            m.govern(99,true);ok(m.charter&&!m.accepts()&&m.preview(geo,k->false)==Launch.BLOCKED,"already signed in revolt");
            ok(!m.send(geo,r,k->false),"cannot leave during revolt");m.permit(false);ok(!m.charter,"pause while revolting");
        }
        var m=new Expanse();m.permit(true);var r=m.realms[0];
        ok(m.send(geo,r,k->false),"existing expedition");
        var t=m.town(1);r.next=m.turn;ok(m.preview(geo,k->false)==Launch.PREVIOUS,"first charter pending");
        m.govern(29,false);m.permit(false);int launch=r.launches;
        for(int n=0;n<20;n++)m.advance(geo,k->false,false);
        ok(t.stage>=1&&t.age>0&&r.launches==launch&&!m.charter,"existing route and old town continue at 29");
        var trip=caravan();trip.govern(12,false);trip.permit(false);
        trip.advance(geo,k->false,false);trip.advance(geo,k->false,false);
        ok(trip.realms[0].received==20,"existing shipment still settles");
        System.out.println("CP8 signature, current order, funds, households, fifth charter, site, cooldown, pause and existing routes PASS");
    }
    public static void main(String[] args)throws Exception{
        geo=OldBehaviour.survey();
        PeerageChecks.identities();
        PeerageChecks.counsel();
        PeerageChecks.rule();
        AccountChecks.audit();
        WritChecks.run();
        ThroneChecks.run();
        DynastyChecks.run();
        DiplomaticChecks.run();
        ContinuityChecks.run();
        PolicyChecks.run();
        charterLayouts();oldCentre();historic(Path.of(args[0]));
        monotone();muster();camps();resiting();terrainAlternatives();expeditions();stores();localCargo();migrations();interruptedWorks();settledProduction();mandates();endurance();
        System.out.println("FRONTIER PASS "+tests);
    }
}
