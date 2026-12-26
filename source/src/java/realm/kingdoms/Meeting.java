package realm.kingdoms;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import static realm.kingdoms.Memories.Kind.*;
import static realm.kingdoms.Temper.Act;

/** A single short reservation shared by both parties. No benefit on invitation.
 * Separation, alarms, conflicting duties or expiry release both people. */
final class Meeting {
    private final Human a,b;
    private final long expiry;
    private long near;
    private Meeting(Human a,Human b,long now){
        this.a=a;this.b=b;expiry=now+200;
        a.day.meeting=b.day.meeting=this;
    }
    private static boolean free(Human h,long now){
        if(!h.resident()||h.guard()||!h.isAlive()||h.isRemoved()||h.isSleeping()||h.person==null||
            !h.person.current(h.ticket)||h.day.visitor!=null&&h.day.visitUntil>now||h.day.safeAfter>now||h.person.sentUntil>now)return false;
        var d=h.day;
        return !h.person.body.startled&&d.eating==0&&d.action!=Act.BUILD&&d.action!=Act.COVER&&d.action!=Act.WORK;
    }
    static boolean invite(Watch w,Human h,long now){
        if(now<h.day.greetAt||h.day.meeting!=null||!free(h,now)||h.day.coarse||w.markets.onDuty(h))return false;
        var who=h.person;
        h.day.greetAt=now+110+Math.floorMod(h.getId(),80);
        Human next=null;
        int best=Integer.MIN_VALUE;
        for(var other:w.world.getEntitiesOfClass(Human.class,h.getBoundingBox().inflate(9,2,9),
                o->o!=h&&!o.day.coarse&&!w.markets.onDuty(o)&&o.day.meeting==null&&o.day.greetAt<=now&&free(o,now)&&o.person.site==who.site)){
            if(!Court.sees(h,other,9)||!Court.sees(other,h,9))continue;
            var neighbour=other.person;
            boolean family=who.family(neighbour);
            boolean friend=who.memory.trusts(neighbour.id);
            boolean need=who.body.hungry||neighbour.body.hungry||who.body.stress>300||neighbour.body.stress>300;
            int score=who.traits().rate(Act.TALK,who.body,false,false,friend,0);
            int willing=neighbour.traits().rate(Act.TALK,neighbour.body,false,false,
                    neighbour.memory.trusts(who.id),0);
            if(!family&&!friend&&!need&&(score<10500||willing<9000))continue;
            score+=family?16000:friend?5000:who.traits().curiosity*4;
            if(need)score+=neighbour.traits().care*8;
            score-=(int)(h.distanceToSqr(other)*100);
            if(score>best){next=other;best=score;}
        }
        if(next==null)return false;
        new Meeting(h,next,now);
        h.day.stop(w,h);next.day.stop(w,next);
        return true;
    }
    void cancel(long now){
        if(a.day.meeting==this){a.day.meeting=null;a.day.greetAt=now+320;}
        if(b.day.meeting==this){b.day.meeting=null;b.day.greetAt=now+320;}
    }
    boolean step(Watch w,Human me,long now){
        var peer=me==a?b:a;
        if(now>=expiry||!free(a,now)||!free(b,now)||!Court.sees(me,peer,11)){
            cancel(now);return false;
        }
        me.getLookControl().setLookAt(peer,35,25);
        if(me.distanceToSqr(peer)>7){
            near=0;
            if(me.getNavigation().isDone())w.streets.walk(w,me,peer.blockPosition(),.8,1);
            return true;
        }
        me.day.set(w,me,Act.TALK,now);
        me.getNavigation().stop();
        if(near==0)near=now;
        if(now-near<45||me!=a||peer.day.action!=Act.TALK)return true;
        finish(w,now);cancel(now);
        return true;
    }
    private static boolean share(Human giver,Human taker){
        var bag=giver.getInventory();
        if(!taker.person.body.hungry||bag.countItem(Items.BREAD)<(giver.person.body.hungry?2:1)||
                !taker.getInventory().canAddItem(new ItemStack(Items.BREAD)))return false;
        var bread=bag.removeItemType(Items.BREAD,1);
        if(bread.isEmpty())return false;
        var left=taker.getInventory().addItem(bread);
        if(!left.isEmpty()){bag.addItem(left);return false;}
        taker.day.askAfter=0;
        giver.swing(InteractionHand.MAIN_HAND);
        return true;
    }
    private static void hear(Human from,Human to,long now){
        var news=from.person.memory.danger(now);
        if(news!=null&&news.firsthand&&to.person.memory.note(news.id,now,WARNING,null,false))
            to.person.body.alert(news.at+1,350);
    }
    private void finish(Watch w,long now){
        var first=a.person;var second=b.person;
        hear(a,b,now);hear(b,a,now);
        var kind=GREETING;
        boolean helped=share(a,b);
        if(helped||share(b,a))kind=ASSIST;
        else if(first.body.stress>200||second.body.stress>200){
            kind=SOOTHE;
            first.body.stress=Math.max(0,first.body.stress-40);
            second.body.stress=Math.max(0,second.body.stress-40);
        // Both parties already welcomed the other on a previous occasion.
        // Today's second, completed conversation is also required.
        }else if(first.memory.acquainted(second.id)&&second.memory.acquainted(first.id)&&
                 (Households.birth(w,a,b)||Households.birth(w,b,a)))kind=CHILD;
        else if(a.day.action==Act.TALK&&b.day.action==Act.TALK&&
            (first.body.tired||second.body.tired))kind=REST;
        long serial=w.book.people.next();
        first.memory.note(serial,now,helped?GAVE:kind,second.id,true);
        second.memory.note(serial,now,kind==ASSIST&&!helped?GAVE:kind,first.id,true);
        for(var h:new Human[]{a,b}){
            h.person.body.lonely=Math.max(0,h.person.body.lonely-160);
            if(kind==ASSIST)h.person.body.pleased(serial,120);
            if(kind==REST)h.day.restUntil=now+120;
            h.swing(InteractionHand.MAIN_HAND);
        }
        w.book.setDirty();
    }
}
