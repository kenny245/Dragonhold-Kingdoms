package realm.kingdoms;

import java.util.*;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.Army.State.*;
import static realm.kingdoms.ForgeCheck.*;

final class EscortChecks {
    static void run(ForgeCheck t){
        var f=t.f;var army=f.sim.army;var p=t.king;var pos=t.dock.north(3);
        p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        int post=t.seat.key()*20;
        for(int i=0;i<4;i++){
            var tile=pos.east(i+2);
            ok(t.watch.spawn(0,1,post+i,tile,tile,false),"create garrison");
            var h=t.watch.active.get(post+i);
            ok(h!=null&&h.guard()&&Life.managed(h)&&army.roll.get(post+i).person.equals(h.getUUID()),"service identity");
            h.person.body.energy=h.person.body.stamina=960;h.person.body.wants();
        }
        var identity=army.roll.get(post).person;
        var guard=t.watch.active.get(post);var member=army.roll.get(post);
        int before=army.roll.size();long next=army.next;
        var summary=f.military.escorts(p);
        ok(summary.size()==3&&summary.get(0).where().equals(guard.blockPosition())&&
            summary.stream().allMatch(e->e.status()==READY&&!e.name().isBlank()),"three nearest named escorts "+summary);
        for(int i=1;i<4;i++)t.watch.active.get(post+i).setInvisible(true);
        guard.setHealth(2);status(f,p,WOUNDED);
        guard.setHealth(guard.getMaxHealth());guard.person.body.energy=64;status(f,p,HUNGRY);
        guard.person.body.energy=920;member.restUntil=f.sim.turn+3;status(f,p,WOUNDED);member.restUntil=0;
        member.state=BLOCKED;status(f,p,BLOCKED);
        member.state=RETURNING;status(f,p,RETURNING);
        member.order=new Army.Order();member.order.task=Army.Task.HOLD;member.state=ARRIVED;
        status(f,p,RESERVE);
        member.order=null;member.state=READY;
        t.w.setBlock(pos.east().above(),Blocks.STONE.defaultBlockState(),2);
        ok(f.military.escorts(p).isEmpty(),"guard behind a wall");
        t.w.setBlock(pos.east().above(),Blocks.AIR.defaultBlockState(),2);
        var player=t.watch.court.book.ruler;t.watch.court.book.ruler=UUID.randomUUID();
        ok(f.military.escorts(p).isEmpty(),"visitor");t.watch.court.book.ruler=player;
        guard.moveTo(pos.getX()+50.5,pos.getY(),pos.getZ()+.5,0,0);
        ok(f.military.escorts(p).isEmpty(),"outside the command range");
        var old=guard.getUUID();guard.moveTo(pos.getX()+2.5,pos.getY(),pos.getZ()+.5,0,0);
        t.watch.active.put(post,t.clerk);
        ok(f.military.escorts(p).isEmpty(),"another person cannot inherit a post on screen");
        t.watch.active.put(post,guard);
        ok(next==army.next&&army.roll.size()==before&&identity.equals(old)&&member.person.equals(identity)&&
            member.order==null&&f.military.escorts(p).size()==1,"no commands or recruitment while looking");
        info("GUARD-01 three named guards, distance, sight, household, vacancy, injury, hunger, hold, return, blockage and identity");
    }
    static void status(Frontier f,net.minecraft.server.level.ServerPlayer p,Army.State status){
        var list=f.military.escorts(p);
        ok(list.size()==1&&list.get(0).status()==status,status+" reason "+list);
    }
}
