package realm.kingdoms;

import java.util.*;
import net.minecraft.world.item.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Temper.Act;

/** No beds, food, loaded granary, terrain updates or NPC helpers.
 * Tick a single live settler for three full days, not a wall clock skip. */
final class LeanSeason {
    static void run(Scenario s)throws Exception{
        s.reset();
        var h=s.add(Kingdoms.HUMAN.get(),1,1);
        var pop=s.watch.book.people;
        var who=pop.register(h.getUUID(),"district/lean/0",3,s.w.getGameTime());
        s.ok(Life.managed(h)&&who==h.person,"one resident");
        var id=h.getUUID();var hp=h.getHealth();var start=s.w.getGameTime();
        var actions=new EnumMap<Act,Integer>(Act.class);
        int lastWork=0,firstAsk=-1;
        for(int i=1;i<=72000;i++){
            s.tableTime(start+i);s.w.setDayTime(i);
            s.w.tickNonPassenger(h);
            actions.merge(h.day.action,1,Integer::sum);
            if(h.day.action==Act.WORK)lastWork=i;
            if(firstAsk<0&&h.day.askAfter>start+i)firstAsk=i;
        }
        s.ok(who.body.hungry&&who.body.energy==0&&who.id.equals(id)&&who.living()&&h.isAlive()&&
            hp==h.getHealth()&&h.getInventory().isEmpty(),"no invented meals, damage or replacement");
        s.ok(firstAsk>0&&lastWork>48000&&actions.containsKey(Act.WALK)&&actions.containsKey(Act.REST),
            "backoff and light work remain possible "+actions);
        var emptyEnergy=who.body.energy;
        var remainder=h.getInventory().addItem(new ItemStack(Items.BREAD,2));
        s.ok(remainder.isEmpty()&&who.body.energy==emptyEnergy,"delivery is not consumption");
        int recovered=0;
        for(int i=1;i<=1000;i++){
            s.tableTime(start+72000+i);s.w.setDayTime(3300+i);
            s.w.tickNonPassenger(h);
            if(!who.body.hungry&&who.body.energy>=600&&h.day.action==Act.WORK){recovered=i;break;}
        }
        s.ok(recovered>0&&h.getInventory().isEmpty()&&h.getUUID().equals(id)&&who.current(h.ticket),
            "two meals and work resumed, elapsed "+recovered+" energy "+who.body.energy+" "+h.day.action);
        say("BIO-04 72000 ticks first hunger="+firstAsk+" last work="+lastWork+" choices="+actions+
            " recovery ticks="+recovered+" energy="+who.body.energy+" health="+h.getHealth());
    }
}
