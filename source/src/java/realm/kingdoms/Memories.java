package realm.kingdoms;

import java.util.*;

/** A personal recollection neither files a case nor proves guilt. Hearsay
 * never carries a suspect, even when the speaker recognised the attacker. */
final class Memories {
    enum Kind { GREETING, REST, ASSIST, GIFT, RESCUE, PRAISE, SCOLD, SOOTHE, ALARM, WARNING, HURT, CHILD, WORK, LESSON, TEACH, RELAY, HUNGER, GAVE, FALLEN, COLLECT }
    static final class Event {
        long id,at;
        Kind kind;
        UUID other;
        boolean firsthand;
        Event(long id,long at,Kind what,UUID who,boolean direct){
            this.id=id;this.at=at;this.kind=what;this.other=who;firsthand=direct;
        }
    }
    static final class Bond {
        UUID id;
        long last,faded;
        void fade(long now){
            // No calendar time elapses while the game is stopped. Remember the actual meeting date.
            long from=Math.max(faded,last+48000);
            if(now-from<24000)return;
            int days=(int)Math.min(100,(now-from)/24000);
            faded=from+days*24000L;
            familiar=Math.max(0,familiar-days);
            trust-=Integer.signum(trust)*Math.min(Math.abs(trust),days);
            thanks=Math.max(0,thanks-days);fear=Math.max(0,fear-days);
        }
        int familiar, trust, thanks, fear;
        Bond(UUID id){this.id=id;}
    }
    final List<Event> recent=new ArrayList<>();
    final List<Bond> friends=new ArrayList<>();
    void fade(long now){for(var b:friends)b.fade(now);}
    boolean recent(Kind kind,long after){
        for(int i=recent.size()-1;i>=0;i--){
            var e=recent.get(i);
            if(e.at<after)break;
            if(e.kind==kind)return true;
        }
        return false;
    }
    Bond find(UUID id){
        for(var b:friends)if(b.id.equals(id))return b;
        return null;
    }
    boolean acquainted(UUID who){
        var b=find(who);
        return b!=null&&b.familiar>0&&b.trust>0&&b.fear==0;
    }
    boolean trusts(UUID who){
        var b=find(who);
        return b!=null&&b.trust>=2&&b.fear<b.trust;
    }
    boolean note(long id,long now,Kind kind,UUID other,boolean direct){
        if(!direct)other=null;
        for(var e:recent)if(e.id==id){
            if(direct&&!e.firsthand){e.other=other;e.firsthand=true;e.kind=kind;}
            return false;
        }
        var b=other==null?null:find(other);
        // Repeated passing greetings cannot displace a rescue or farm trust.
        if(kind==Kind.GREETING&&b!=null&&now-b.last<600)return false;
        if(recent.size()==24){
            int remove=0;
            for(int i=0;i<recent.size();i++){
                var e=recent.get(i);
                if(e.kind==Kind.GREETING||e.kind==Kind.REST||e.at<now-48000){remove=i;break;}
            }
            recent.remove(remove);
        }
        recent.add(new Event(id,now,kind,other,direct));
        if(other==null||kind==Kind.ALARM||kind==Kind.WARNING||kind==Kind.FALLEN)return true;
        if(b==null){
            if(friends.size()==16){
                int remove=0;
                for(int i=0;i<friends.size();i++)if(friends.get(i).thanks==0&&friends.get(i).fear==0){remove=i;break;}
                friends.remove(remove);
            }
            b=new Bond(other);
        }else friends.remove(b);
        friends.add(b);b.fade(now);b.last=now;
        b.familiar=Math.min(100,b.familiar+1);
        int change=switch(kind){
            case RESCUE,ASSIST -> 5;
            case GIFT,SOOTHE -> 2;
            case SCOLD -> -2;
            case HURT -> -6;
            default -> 1;
        };
        b.trust=Math.max(-100,Math.min(100,b.trust+change));
        if(kind==Kind.ASSIST||kind==Kind.RESCUE||kind==Kind.GIFT)b.thanks=Math.min(100,b.thanks+change);
        b.fear=Math.max(0,Math.min(100,b.fear-change));
        return true;
    }
    Event danger(long now){
        for(int i=recent.size()-1;i>=0;i--){
            var e=recent.get(i);
            if((e.kind==Kind.ALARM||e.kind==Kind.WARNING||e.kind==Kind.HURT)&&now-e.at<600)return e;
        }
        return null;
    }
}
