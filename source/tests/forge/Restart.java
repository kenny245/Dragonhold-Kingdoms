package realm.kingdoms;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import static realm.kingdoms.Justice.*;
final class Restart {
    static void verify(ServerLevel w,boolean second){
        OldWorld.read(w);
        var c=CourtBook.get(w);
        var me=new UUID(101,42);
        var witness=new UUID(70,23);
        var a=new Place(3,1,100,100,"寒枝堡");
        var b=new Place(4,1,550,100,"松脂村");
        var d=new Place(15,5,700,800,"碧潮港");
        var places=List.of(a,b,d);
        var j=c.law;
        if(!second){
            if(!j.people.isEmpty()||!j.letters.isEmpty()||!j.runners.isEmpty())throw new AssertionError("unexpected history");
            var t=new Testimony(me,a,100,100,"商人",5000).add(true,true,false,true);
            t.tell(witness,true);t.tell(UUID.randomUUID(),true);
            j.report(t,a,true,places,e->{});
            t=new Testimony(me,d,935,782,"斥候",5001).add(true,true,false,true);
            t.tell(witness,false);j.report(t,d,false,places,e->{});
            c.welcome.add(me);c.ruler=me;c.missing(3,2200);c.setDirty();w.getDataStorage().save();
            ForgeCheck.say("upgraded world saved local act, pending carrier and outbound warrant");
        }else{
            if(!me.equals(c.ruler)||!c.welcome.contains(me)||c.missing[3]!=1||
               j.grade(me,1,3,5005)!=WANTED||j.grade(me,1,4,5005)!=CLEAR||j.peek(me,1).debt!=1||
               j.peek(me,5)!=null||!j.knownCourier(witness)||j.waiting(me,5)!=1)throw new AssertionError("restart lost state");
            j.advance(19000,places,e->{});
            if(j.grade(me,1,4,19000)!=WANTED||j.grade(me,5,15,19000)!=WANTED||j.peek(me,1).debt!=1||
               j.peek(me,5).debt!=1||j.peek(me,5).dead!=1||!j.runners.isEmpty()||!j.letters.isEmpty())
                throw new AssertionError("late deliveries not applied once");
            ForgeCheck.say("second upgraded process recovered verified cases and delivered both notices exactly once");
        }
    }
}