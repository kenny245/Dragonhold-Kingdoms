package realm.kingdoms;

import java.util.*;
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
    void march()throws Exception{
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
    void field()throws Exception{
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
