package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import static realm.kingdoms.MilitaryWire.*;
import net.minecraft.world.entity.EntityType;
import static realm.kingdoms.Army.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Actual watch posts and server pathfinding. No client or player save. */
final class ArmyWorld extends Farm {
    ArmyWorld(Scenario a)throws Exception{super(a);}
    private void mark()throws Exception{
        put(x.watch,"marked",true);
        put(x.watch.chart,"sites",List.of(new Site(0,0,0,70,0,0)));
    }
    void posts()throws Exception{
        x.base();x.prepare(0,0,5);x.prepare(0,108,4);mark();
        var posts=Watch.class.getDeclaredField("INNER");posts.setAccessible(true);
        int[][] list=(int[][])posts.get(null);
        for(var item:list)for(int i=-1;i<=1;i++)for(int k=-1;k<=1;k++)
            x.w.setBlock(new BlockPos(item[1]+i,item[2]-1,item[3]+k),Blocks.STONE.defaultBlockState(),2);
        for(int i=-18;i<=18;i++)for(int z=-2;z<150;z++)
            x.w.setBlock(new BlockPos(i,70,z),Blocks.STONE_BRICKS.defaultBlockState(),2);
        for(int z:new int[]{0,121,0}){
            x.hero.moveTo(.5,71,z+.5,0,0);
            for(int n=0;n<4;n++){x.pass(20);x.dispatch();x.f.checkMarches();}
        }
        var army=x.m.army;
        x.expect(army.roll.size()==10&&army.roll.values().stream().map(g->g.person).distinct().count()==10,
            "ten distinct sentries across streamed posts "+army.roll.size());
        var g=army.roll.get(2);var uuid=g.person;var archer=x.f.field.live(g);
        x.expect(archer!=null&&x.f.field.issue(x.hero,List.of(g),Task.FOLLOW,null,-1,12,0).heard()==1,
            "pick the real archer from the inner posts");
        archer.setHealth(15);
        for(int i=0;i<1020;i++){
            x.hero.moveTo(.5,71,Math.min(134,i*.165)+.5,0,0);
            x.a.tableTime(x.w.getGameTime()+1);
            archer.tick();x.f.field.remember();
            if(i%20==0)x.dispatch();
        }
        x.expect(archer.getZ()>122&&archer.isAlive()&&x.watch.active.get(2)==archer,
            "follow beyond post streaming radius z="+archer.getZ()+" state="+g.state);
        x.hero.moveTo(X,Y,Z,0,0);x.dispatch();x.f.field.remember();
        x.expect(!x.watch.active.containsKey(2),"retired out of sight");
        x.saveAndReturn();mark();
        x.hero.moveTo(.5,71,134.5,0,0);
        for(int i=0;i<4;i++)x.dispatch();
        var back=x.watch.active.get(2);
        x.expect(back!=null&&back.getUUID().equals(uuid)&&back.getHealth()==15&&back.getZ()>122&&
            x.m.army.roll.get(2).order.task==Task.FOLLOW&&x.m.army.roll.size()==10,
            "same officer projected at the last post, no second archer");
        say("P5 palace: all ten original coordinates, follow >120 real blocks, stream out/back, UUID, health and order PASS");
    }
    void restart(String phase)throws Exception{
        if(phase.equals("crownDepart")){
            start();x.town.occupier=x.town.builder=0;x.cRefresh();x.m.realms[0].grain=60;
            var home=new Expedition.Point(Expedition.Kind.TOWN,1,0,x.town.seal,X,Y,Z,x.town.name);
            var road=new Expedition.Point(Expedition.Kind.ROAD,1,0,0,X+Expanse.DAY*2*Expedition.SPEED,Y,Z,"Road");
            for(int i=0;i<4;i++){
                var at=x.at(-3,0,i);
                x.expect(x.watch.spawn(0,1,2008+i,at,at,false),"original guard "+i);
            }
            x.f.field.remember();
            var quote=Expedition.quote(x.m,x.hero.getUUID(),Expedition.Duty.MARCH,home,road,null,
                new ArrayList<>(x.m.army.roll.values()),2008,false,false,true,12,25,0,0);
            var e=Expedition.launch(x.m,quote);
            x.expect(e!=null&&e.depart(x.m),"real expedition");
            x.hero.moveTo(.5,Y,.5,0,0);x.dispatch();
            for(int i=0;i<20;i++){x.m.turn++;Expedition.advance(x.m,true);x.f.field.effects();}
            x.expect(e.spent==4&&e.supply()==16,"paid first day");
        }else{
            x.a.join();x.watch=x.a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
            x.m=x.f.sim;x.town=x.m.town(1);
            var e=x.m.army.mission(1);
            x.expect(e!=null&&e.spent==4&&e.supply()==16&&x.m.realms[0].grain==40,"same travel on boot");
            for(var row:e.members)x.expect(x.m.army.roll.get(row.post).person.equals(row.person),"same person on disk");
            if(phase.equals("crownReturning")){
                x.expect(e.stage==Expedition.Stage.OUTBOUND&&e.signal(x.m,Expedition.Signal.RECALL,null,true)&&
                    e.stage==Expedition.Stage.HOMEBOUND,"new process recalls old column");
            }else{
                x.expect(e.stage==Expedition.Stage.HOMEBOUND,"persisted recall");
                for(int i=0;i<22;i++){x.m.turn++;Expedition.advance(x.m,true);x.f.field.effects();}
                x.expect(e.stage==Expedition.Stage.CLOSED&&e.spent==8&&e.returned==12&&x.m.realms[0].grain==52&&
                    x.m.army.roll.values().stream().noneMatch(Army.Guard::detached),"return after second JVM handoff");
            }
        }
        x.f.ledger.setDirty();x.w.getDataStorage().save();
        say("P5 army restart "+phase+" active="+x.m.army.marches.size()+" grain="+x.m.realms[0].grain+" PASS");
    }
    private MarchWire.Page sign(MarchWire.Page p,MarchWire.Action action){
        var q=new MarchWire.Request(p.id(),p.token(),action,p.options());
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            MarchWire.write(q,buf);
            x.expect(buf.readableBytes()==44&&q.equals(MarchWire.read(buf)),"fixed campaign intent");
            var view=x.f.military.marches.request(x.hero,q);
            x.expect(view!=null,"military desk responded");
            MarchWire.page(view,buf);
            int bytes=buf.readableBytes();
            x.expect(view.equals(MarchWire.decode(buf))&&bytes<MarchWire.MAX_BYTES,"bounded private campaign reply");
            return view;
        }finally{buf.release();}
    }
    private void signatures()throws Exception{
        start();x.town.occupier=x.town.builder=0;x.cRefresh();
        var ground=x.at(-2,0,1);
        x.expect(x.watch.spawn(0,1,2008,ground,ground,false),"an actual guard for the desk");
        var other=new Expanse.Town();
        other.builder=other.occupier=1;other.stage=other.made=2;other.name="Watchford";
        other.x=X+384;other.y=Y;other.z=Z;other.id=2;other.residents=6;
        x.m.towns.add(other);
        int stock=x.m.realms[0].grain;
        var desk=x.f.military.marches;
        var options=new MarchWire.Options(129,130,-1,0,1,-1,Expedition.Duty.SIEGE,12,25,0,4,0);
        var q=new MarchWire.Request(393,0,MarchWire.Action.PREVIEW,options);
        var page=desk.request(x.hero,q);
        x.expect(page.check()==Expedition.Result.DECLARE&&!x.m.foes(0,1)&&x.m.realms[0].grain==stock,"preview leaves peace intact "+page.check());
        var granted=sign(page,MarchWire.Action.DECLARE);
        x.expect(granted.feedback()==Expedition.Result.GRANTED&&granted.check()==Expedition.Result.READY&&
            x.m.foes(0,1)&&x.m.army.marches.isEmpty()&&x.m.realms[0].grain==stock,"declaration does not move troops or food");
        x.expect(sign(page,MarchWire.Action.DECLARE)==granted&&x.m.annals[0].events.size()==1,"declaration replay");
        var near=x.at(0,0,-2);
        x.expect(x.watch.spawn(1,1,10022,near,near,true),"wartime patrol");
        var patrol=x.watch.active.get(10022);
        var old=x.m.diplomacy.pair(0,1);
        var player=x.hero;
        patrol.order.pursue(patrol,player,x.w.getGameTime(),52,false,false,true);
        x.expect(patrol.opponent(player),"war authorizes detention");
        old.relation=Diplomacy.Relation.TRUCE;
        x.expect(!patrol.opponent(player),"war alone cannot license even one arrow after peace");
        old.relation=Diplomacy.Relation.HOSTILE;
        patrol.discard();x.watch.active.remove(10022);
        x.m.realms[0].issue(1,0,0,"unrelated withdrawal");
        var changed=sign(granted,MarchWire.Action.ISSUE);
        x.expect(changed.feedback()==Expedition.Result.STALE&&x.m.army.marches.isEmpty(),"stale military quote cannot spend newer stock");
        x.pass(1);
        var campaign=sign(changed,MarchWire.Action.ISSUE);
        x.expect(campaign.report()!=null&&campaign.report().held()>0&&x.m.army.marches.size()==1,"separate signed muster");
        x.expect(sign(changed,MarchWire.Action.ISSUE)==campaign&&x.m.army.marches.size()==1,"one deployment per signature");
        var canceled=sign(campaign,MarchWire.Action.RECALL);
        x.expect(canceled.report().stage()==Expedition.Stage.CLOSED&&x.m.foes(0,1)&&x.m.realms[0].grain==stock-1,
            "assembly cancellation returns only held food, retains war");
        x.saveAndReturn();
        x.expect(x.m.foes(0,1)&&x.m.army.marches.get(0).stage==Expedition.Stage.CLOSED,"declaration and report reload");
        say("P5 campaign desk: 44 byte request, separate declaration and issue, replay, stale stock, independent recall and NBT PASS");
    }
    private void columnTurn(){
        x.f.field.remember();x.f.field.beforeTurn();
        x.m.turn++;Expedition.advance(x.m,true);x.f.field.effects();
    }
    private void freight()throws Exception{
        start();x.town.occupier=x.town.builder=0;x.cRefresh();
        var stores=x.town.local;stores.grain=30;
        var origin=x.at(-3,0,-3);var destination=x.at(9,0,-3);
        for(var pos:List.of(origin,destination)){
            x.w.setBlock(pos,Mint.GRANARY.get().defaultBlockState(),3);
            stores.warehouse.add(Justice.FRONTIER+1,pos.asLong());
        }
        var bin=stores.warehouse.find(destination.asLong());
        var step=x.at(-2,0,-3);
        x.expect(x.watch.spawn(0,Human.GUARD,2008,step,step,false),"one porter on the roll");
        var guard=x.watch.active.get(2008);x.expect(Life.managed(guard),"identified porter");
        var desk=x.f.military.marches;
        var query=new MarchWire.Request(773,0,MarchWire.Action.PREVIEW,MarchWire.Options.initial(-1,1));
        var places=desk.request(x.hero,query).places().stream().filter(p->p.kind()==Expedition.Kind.DEPOT).toList();
        x.expect(places.size()==2,"real depots on the private map");
        var plan=new MarchWire.Options(places.get(0).id(),places.get(1).id(),-1,0,1,-1,Expedition.Duty.ESCORT,10,25,12,0,0);
        var page=desk.request(x.hero,new MarchWire.Request(773,0,MarchWire.Action.PREVIEW,plan));
        x.expect(page.check()==Expedition.Result.READY&&page.reserved()==14&&page.stock()==30,"actual store quote "+page.check());
        var ack=sign(page,MarchWire.Action.ISSUE);
        x.expect(ack.report()!=null&&ack.report().held()==14,"a single signed consignment");
        var e=x.m.army.mission(ack.report().id());columnTurn();
        x.expect(e.stage==Expedition.Stage.OUTBOUND&&stores.grain==16,"physical collection "+e.stage);
        columnTurn();
        x.expect(e.handed==0&&bin.bins[1]==0,"custody until the physical handoff");
        for(int leg=0;leg<3;leg++){
            var stop=leg==0?destination:origin;
            for(int i=0;i<190&&!Provision.arrived(x.w,guard,stop);i++){
                x.a.tableTime(x.w.getGameTime()+1);guard.tick();
            }
            columnTurn();
            var row=x.m.army.roll.get(2008);
            say("Escort leg "+leg+" "+guard.position()+" -> "+stop+" "+row.state+" "+e.stage+" "+e.result+
                " reached="+e.dockReached+" blocked="+e.dockBlocked+" in bag="+e.supply()+" returned="+e.returned+
                " nav="+guard.getNavigation().getTargetPos()+" stuck="+row.stalls+" grain="+stores.grain);
            if(leg==0)x.expect(e.handed==12&&bin.bins[1]==12&&e.stage==Expedition.Stage.HOMEBOUND,
                "actual intake after navigation, at "+guard.blockPosition()+" "+e.result);
        }
        x.expect(e.stage==Expedition.Stage.CLOSED&&e.returned==2&&stores.grain==30&&bin.bins[1]==12,"delivery and physical return");
        x.saveAndReturn();
        var list=x.m.army.reports;
        x.expect(list.size()==1&&list.get(0).handed==12&&x.town.local.warehouse.find(destination.asLong()).bins[1]==12,
            "escort proof and bay survived NBT");
        say("P5.5 escort: loaded store 30, took 14, actual guard delivered 12, returned 2 and re-read both stores PASS");
    }
    private void authorityAndCare()throws Exception{
        start();x.town.occupier=x.town.builder=0;x.cRefresh();x.hero.moveTo(X+.5,Y,Z+.5,0,0);
        for(int i=0;i<2;i++){
            var at=x.at(i*2-3,0,0);
            x.expect(x.watch.spawn(0,Human.GUARD,2008+i,at,at,false),"escorting guard");
            x.expect(Life.managed(x.watch.active.get(2008+i)),"enrolled man");
        }
        var f=x.f.field;var army=x.m.army;
        var origin=new Expedition.Point(Expedition.Kind.TOWN,1,0,x.town.seal,X,Y,Z,x.town.name);
        var goal=new Expedition.Point(Expedition.Kind.ROAD,1,0,0,X+600,Y,Z,"Far road");
        f.remember();
        var plan=Expedition.quote(x.m,x.hero.getUUID(),Expedition.Duty.MARCH,origin,goal,null,
            new ArrayList<>(army.roll.values()),2008,true,false,true,10,25,0,0);
        var e=Expedition.launch(x.m,plan);
        x.expect(e!=null&&e.depart(x.m)&&e.personal&&f.present(e,x.hero),"king beside a real column");
        var nether=x.a.server.getLevel(net.minecraft.world.level.Level.NETHER);
        var away=new net.minecraftforge.common.util.FakePlayer(nether,x.hero.getGameProfile());
        x.expect(!f.present(e,away)&&!f.present(e,null),"same royal profile in another dimension or offline");
        x.hero.setHealth(0);
        x.expect(!f.present(e,x.hero),"fallen king is absent");
        x.hero.setHealth(20);x.hero.moveTo(X+1000,Y,Z,0,0);
        x.expect(!f.present(e,x.hero),"teleport is not a new destination");
        var captain=x.watch.active.get(2008);var soldier=army.roll.get(2008);
        var before=captain.position();
        columnTurn();x.expect(e.personal&&e.result==Expedition.Result.WAIT,"one watch of waiting");
        columnTurn();x.expect(!e.personal&&e.relayed&&captain.position().equals(before)&&e.supply()==4,
            "deputy resumes with same food and people");
        x.hero.moveTo(X+.5,Y,Z+.5,0,0);
        x.expect(e.signal(x.m,Expedition.Signal.LEAD,null,f.present(e,x.hero))&&e.personal,"return and reclaim");
        x.expect(e.signal(x.m,Expedition.Signal.DELEGATE,null,true),"delegate");
        captain.setHealth(6);columnTurn();
        x.expect(e.relieved&&e.leader==1&&e.result==Expedition.Result.CARE,"wounded leader replaced");
        columnTurn();
        x.expect(e.stage==Expedition.Stage.CLOSED&&soldier.restUntil>x.m.turn&&FieldCommand.step(captain)&&
            !soldier.ready(),"patient takes no new duty");
        x.m.turn=soldier.restUntil;f.pulse();
        x.expect(captain.getHealth()==6,"time alone is no treatment");
        var b=captain.person.body;b.energy=100;b.wants();
        captain.getInventory().addItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD,2));
        for(int i=0;i<2;i++){
            for(int j=0;j<3;j++){x.pass(21);captain.day.dutyMeal(x.watch,captain,x.w.getGameTime());}
            f.pulse();f.pulse();
            x.expect(captain.getHealth()==10+4*i,"one supper, one recovery step "+captain.getHealth());
        }
        army.refresh(x.m);
        x.expect(captain.getInventory().isEmpty()&&soldier.ready()&&soldier.health==14&&soldier.restUntil==0,
            "the same guard may return after care");
        say("P5.5 personal handoff: king absent, Nether profile, fallen, teleport, delegate and retake; two real suppers 6 -> 10 -> 14 PASS");
    }
    void march()throws Exception{
        authorityAndCare();
        freight();
        signatures();
        start();
        x.town.occupier=x.town.builder=0;x.cRefresh();
        var origin=new Expedition.Point(Expedition.Kind.TOWN,1,0,x.town.seal,X,Y,Z,x.town.name);
        var goal=new Expedition.Point(Expedition.Kind.ROAD,1,0,0,X+Expanse.DAY*2*Expedition.SPEED,Y,Z,"Road");
        for(int i=0;i<4;i++){
            var ground=x.at(-4,0,i*2-3);
            x.expect(x.watch.spawn(0,1,2008+i,ground,ground,false),"post "+i);
        }
        x.m.realms[0].grain=60;
        x.f.field.remember();
        var army=x.m.army;
        var q=Expedition.quote(x.m,x.hero.getUUID(),Expedition.Duty.MARCH,origin,goal,null,
            new ArrayList<>(army.roll.values()),2008,false,false,true,12,25,0,0);
        var e=Expedition.launch(x.m,q);
        x.expect(e!=null&&q.food==20&&x.m.realms[0].grain==40&&x.m.realms[0].physical(1)==60,
            "same warehouse protected until provisioning "+q.result);
        var who=e.members.stream().map(row->row.person).toList();
        int id=e.id;
        x.saveAndReturn();
        e=x.m.army.mission(id);
        x.expect(e!=null&&e.held==20&&e.depart(x.m)&&!e.depart(x.m)&&x.m.realms[0].physical(1)==40,"one real collection");
        x.hero.moveTo(.5,Y,.5,0,0);
        for(int i=0;i<20;i++){
            x.m.turn++;Expedition.advance(x.m,true);x.f.field.effects();
        }
        x.saveAndReturn();e=x.m.army.mission(id);
        x.expect(e!=null&&e.spent==4&&e.supply()==16&&e.signal(x.m,Expedition.Signal.RECALL,null,true)&&
            e.stage==Expedition.Stage.HOMEBOUND&&e.left()==4,"same people in transit");
        x.saveAndReturn();e=x.m.army.mission(id);
        for(int i=0;i<22;i++){
            x.m.turn++;Expedition.advance(x.m,true);x.f.field.effects();
        }
        x.expect(e.stage==Expedition.Stage.CLOSED&&e.spent==8&&e.returned==12&&x.m.realms[0].grain==52,"actual ledger after recall "+e.stage+" "+e.spent+" "+e.returned);
        x.saveAndReturn();
        x.expect(x.m.army.reports.get(0).members.stream().map(row->row.person).toList().equals(who)&&
            x.m.army.roll.values().stream().noneMatch(Army.Guard::detached),"four names back after reload");
        say("P5 march: live posts 4, ledger reserve 20, one collection, transit/reverse/rejoin NBT, 8 spent + 12 returned = 52 PASS");
    }
    private void wire(Guard g){
        var desk=x.f.military;
        var p=x.hero;
        var query=Request.view(163,true,0,-1);
        var page=desk.request(p,query);
        var move=new Request(query.id(),page.token(),Action.FIELD,true,0,-1,g.post,0,
            Task.RETREAT.ordinal(),x.at(-4,0,0),0,10);
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{
            MilitaryWire.write(move,b);
            x.expect(b.readableBytes()==42&&move.equals(MilitaryWire.read(b)),"one bounded request");
            var receipt=desk.request(p,move);
            MilitaryWire.writePage(receipt,b);
            int bytes=b.readableBytes();
            x.expect(receipt.equals(MilitaryWire.readPage(b))&&receipt.heard()==1&&g.order.task==Task.RETREAT,"signed response");
            x.expect(desk.request(p,move)==receipt,"exact retry returns same receipt");
            var late=new Request(query.id(),page.token(),Action.FIELD,true,0,-1,g.post,0,
                Task.MOVE.ordinal(),x.at(12,0,0),0,10);
            x.expect(desk.request(p,late).result()==State.STALE&&g.order.task==Task.RETREAT,"stale order cannot override retreat");
            MilitaryWire.write(move,b);b.writeByte(1);
            try{MilitaryWire.read(b);throw new AssertionError("accepted oversized intent");}
            catch(IllegalArgumentException expected){}
            say("P5 field request=42 bytes, two-person receipt="+bytes+" bytes, duplicate and late intent rejected");
        }finally{b.release();}
    }
    private void discipline()throws Exception{
        start();x.town.occupier=x.town.builder=0;x.cRefresh();
        x.hero.moveTo(X+.5,Y,Z+.5,0,0);
        for(int i=0;i<4;i++){
            var at=x.at(i==3?26:1+i*2,0,0);
            x.expect(x.watch.spawn(0,i==0?0:1,2008+i,at,at,false),"watch member "+i);
        }
        var field=x.f.field;var roll=x.m.army.roll;
        var leader=roll.get(2008);var friend=roll.get(2009);var victim=roll.get(2010);
        var captain=field.live(leader);var soldier=field.live(friend);var casualty=field.live(victim);
        var absent=field.live(roll.get(2011));
        for(var h:List.of(captain,soldier,casualty,absent))x.expect(Life.managed(h),"registered guard");
        field.remember();
        var together=List.of(leader,friend);
        var spot=x.at(1,0,0);
        x.expect(field.issue(x.hero,together,Task.FORM,spot,-1,8,2).heard()==2,"captain and shield drill");
        FieldCommand.step(captain);FieldCommand.step(soldier);
        x.pass(201);field.pulse();field.pulse();
        x.expect(leader.training==1&&friend.training==1&&friend.rallied,"two present, one exercise "+leader.state+"/"+friend.state);
        var b=soldier.person.body;
        b.stamina=80;b.wants();
        x.expect(field.issue(x.hero,List.of(friend),Task.MOVE,spot,-1,8,1).reason()==State.TIRED,"fatigue is not a wound");
        b.advance(1200,Body.Effort.REST,true);
        x.expect(!b.tired&&field.eligibility(x.hero,friend,true,false)==State.READY,"fresh enough after rest");
        b.energy=100;b.wants();
        x.expect(field.issue(x.hero,List.of(friend),Task.HOLD,spot,-1,8,1).heard()==1&&
            friend.order.x==soldier.getBlockX(),"a hungry guard holds his own ground");
        b.energy=800;b.wants();
        soldier.setHealth(6);
        var base=x.at(-10,0,0);
        x.expect(field.issue(x.hero,together,Task.RETREAT,base,-1,10,0).heard()==2,"wounded member may evacuate");
        field.pulse();FieldCommand.step(captain);
        x.expect(leader.ward==friend&&leader.state==State.COVERING&&captain.isUsingItem(),"real shield covers wounded neighbour");
        soldier.setHealth(24);
        var name=casualty.person.name;
        x.kill(casualty);
        x.expect(b.shock>=600&&Life.news(soldier,x.hero,x.watch.court).contains(name),"visible loss remembered by name");
        x.expect(absent.person.body.shock==0&&absent.person.memory.recent.stream().noneMatch(e->e.kind==Memories.Kind.FALLEN),
            "absent soldier never inherited a witness statement");
        int shock=b.shock;field.pulse();int steadied=b.shock;field.pulse();
        x.expect(steadied<shock&&b.shock==steadied&&friend.rallied,"one rally per pulse");
        x.expect(field.issue(x.hero,List.of(friend),Task.RELEASE,null,-1,8,1).heard()==1,"disengage");
        FieldCommand.step(soldier);
        x.expect(friend.order==null,"no inherited retreat");
        say("P5.5 discipline: real drill, distinct fatigue, hold, covered withdrawal, local witness, absent control, rally PASS");
    }
    void field()throws Exception{
        discipline();
        start();
        x.town.occupier=x.town.builder=0;x.cRefresh();
        var p=x.hero;p.moveTo(X+.5,Y,Z+.5,0,0);
        var one=x.at(-4,0,0);var two=x.at(-4,0,3);
        x.expect(x.watch.spawn(0,Human.GUARD,2008,one,one,false)&&
            x.watch.spawn(0,Human.RANGER,2009,two,two,false),"two real sentries");
        var guard=x.watch.active.get(2008);var archer=x.watch.active.get(2009);
        for(int i=0;i<5;i++){guard.tick();archer.tick();x.pass(1);}
        var field=x.f.field;var a=x.m.army;
        field.remember();
        var g=a.roll.get(2008);var bow=a.roll.get(2009);
        x.expect(a.roll.size()==2&&field.allowed(p),"live army and owner");
        wire(g);
        var mark=x.at(10,0,0);
        var first=field.issue(p,List.of(g,bow,g),Task.FORM,mark,-1,12,0);
        x.expect(first.heard()==2&&first.requested()==2&&g.order.number==bow.order.number,"unique formation members "+first);
        x.expect(FieldCommand.step(guard)&&!guard.getNavigation().isDone(),"guard starts first path "+g.state+" at "+guard.blockPosition()+" ground="+guard.isOnGround());
        x.expect(FieldCommand.step(archer)&&!archer.getNavigation().isDone(),"archer starts first path "+bow.state);
        var front=guard.getNavigation().getTargetPos();var back=archer.getNavigation().getTargetPos();
        x.expect(front!=null&&back!=null&&front.getZ()>back.getZ(),"bow behind guard "+front+" "+back);
        x.expect(field.issue(p,List.of(bow),Task.FOLLOW,null,-1,8,1).heard()==1&&g.order.task==Task.FORM,
            "unselected company remains");
        var neutral=x.a.add(EntityType.VILLAGER,X,Z+1);
        neutral.moveTo(X+.5,Y,Z+1.5,0,0);
        x.expect(field.issue(p,List.of(g),Task.ATTACK,null,neutral.getId(),12,0).heard()==0&&g.order.task==Task.FORM,
            "no attack on civilian");
        var original=g.order.number;guard.order.assign(guard,GuardOrder.Job.COVER,mark,x.w.getGameTime()+100);
        x.expect(field.issue(p,List.of(g),Task.MOVE,mark,-1,8,1).reason()==State.LAWFUL&&
            !FieldCommand.step(guard)&&g.order.number==original,"court owns movement while on duty");
        guard.order.clear(guard);
        guard.setHealth(5);
        x.expect(field.issue(p,List.of(g),Task.ENGAGE,mark,-1,8,1).reason()==State.WOUNDED,"unfit infantry");
        guard.setHealth(14);var who=g.person;
        archer.arrows=1;FieldCommand.shot(archer);
        x.expect(!archer.ranged(),"empty bow permits melee");
        field.remember();x.saveAndReturn();
        x.watch.postBudget=5;x.f.field.pulse();a=x.m.army;
        g=a.roll.get(2008);bow=a.roll.get(2009);guard=x.f.field.live(g);archer=x.f.field.live(bow);
        x.expect(guard!=null&&g.person.equals(who)&&guard.getHealth()==14&&g.order.number==original&&
            archer!=null&&!archer.ranged()&&a.roll.size()==2,"same command, HP, ammunition and people after NBT reload");
        x.expect(x.f.field.issue(p,List.of(g,bow),Task.RELEASE,null,-1,8,0).heard()==2,"release");
        FieldCommand.step(guard);FieldCommand.step(archer);
        x.expect(g.order==null&&bow.order==null,"returned to original post");
        int wood=x.m.realms[0].wood;
        x.f.field.pulse();x.f.field.pulse();
        x.expect(archer.ranged()&&x.m.realms[0].wood==wood-1,"only one quiver charged");
        x.kill(guard);
        x.expect(a.find(who)==null&&x.watch.book.depleted(2008,x.w.getGameTime()),"dead guard not re-enrolled");
        say("P5 field: two posts, split orders, formation path, justice, neutral, wound, NBT reload, finite arrows, release and death PASS");
    }
}
