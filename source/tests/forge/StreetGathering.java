package realm.kingdoms;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;

/** Compose an assembly guide from a confirmed worker, the same temporary
 * site assignment, a face-to-face handoff and release. No extra game types. */
final class StreetGathering {
    static void run(Scenario s)throws Exception{
        s.reset();
        var w=s.w;var watch=s.watch;
        w.setDayTime(3600);
        var group=new ArrayList<Human>();
        for(int i=0;i<20;i++){
            var h=s.add(Kingdoms.HUMAN.get(),-5+i%5,i/5*2-4);
            watch.book.people.register(h.getUUID(),"district/guide/"+i,3,w.getGameTime());
            s.ok(Life.managed(h),"enrolled "+i);
            group.add(h);
        }
        for(int i=0;i<5;i++){
            s.tableTime(w.getGameTime()+1);
            for(var h:group)w.tickNonPassenger(h);
        }
        var fourth=new BlockPos(6,Scenario.Y,4);
        for(int j=0;j<2;j++)w.setBlock(fourth.above(j),Blocks.STONE.defaultBlockState(),2);
        int admitted=0;
        for(int i=0;i<group.size();i++){
            s.tableTime(w.getGameTime()+1);
            var h=group.get(i);h.day.stop(watch,h);
            if(watch.streets.walk(watch,h,new BlockPos(6,Scenario.Y,i%4*2-2),.75,0))admitted++;
        }
        s.ok(admitted==3,"20 applicants, three of four open seats, grants="+admitted);
        var vacancy=group.get(0).day.spot;
        group.get(0).discard();
        s.tableTime(w.getGameTime()+50);
        s.ok(watch.streets.walk(watch,group.get(8),vacancy,.75,0),"departing occupant released the seat");
        for(int j=1;j>=0;j--)w.removeBlock(fourth.above(j),false);
        s.ok(watch.streets.walk(watch,group.get(11),fourth,.75,0),"fourth place usable after clearing");
        for(int i=0;i<group.size();i++)if(i!=1&&i!=2&&!group.get(i).isRemoved())group.get(i).discard();
        var guide=group.get(1);var neighbour=group.get(2);
        guide.day.stop(watch,guide);neighbour.day.stop(watch,neighbour);
        guide.day.greetAt=neighbour.day.greetAt=0;
        guide.day.action=neighbour.day.action=Temper.Act.WALK;
        guide.person.body.lonely=neighbour.person.body.lonely=800;
        long now=w.getGameTime();
        s.ok(Meeting.invite(watch,guide,now)&&!Meeting.invite(watch,neighbour,now),"one reservation");
        var previous=guide.person.memory.recent.size();
        neighbour.day.alarm(neighbour,guide.blockPosition(),now+100);
        s.ok(!guide.day.meeting.step(watch,guide,now+1)&&guide.day.meeting==null&&neighbour.day.meeting==null&&
            guide.person.memory.recent.size()==previous,"alarm aborts both halves before credit");
        neighbour.discard();
        var id=guide.getUUID();var before=guide.person;long epoch=guide.ticket;
        var destination=new BlockPos(13,Scenario.Y,-2);
        s.pos(-4,-2);
        Life.face(guide,s.hero);
        s.ok(guide.day.visitor.equals(s.hero.getUUID()),"guide met visitor");
        guide.day.visitor=null;
        s.ok(Life.assign(guide,destination,750),"guide accepted destination");
        int elapsed=0;
        while(destination.distToCenterSqr(guide.position())>9&&elapsed++<600){
            s.tableTime(w.getGameTime()+1);w.tickNonPassenger(guide);
            if(elapsed%20==0)s.pos(guide.getBlockX()-1,guide.getBlockZ()+1);
        }
        s.ok(elapsed>0&&elapsed<600&&s.hero.distanceToSqr(guide)<36,"guide and follower reached site "+guide.position());
        Life.release(guide);
        s.ok(guide.person==before&&id.equals(guide.getUUID())&&guide.ticket==epoch&&guide.person.sentUntil==0&&
            Counters.personal(s.c,guide)!=null,"same farmer and business remain");
        say("HUM-05 / AI-03 / AI-04: 20 applicants for 4 places, blocked and released seats, alarm cancellation, guide led visitor in "+elapsed+" ticks");
    }
}
