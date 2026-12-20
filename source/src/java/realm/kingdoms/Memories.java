package realm.kingdoms;

import java.util.*;

/** A personal recollection neither files a case nor proves guilt. Hearsay
 * never carries a suspect, even when the speaker recognised the attacker. */
final class Memories {
    enum Kind { GREETING, REST, ASSIST, GIFT, RESCUE, PRAISE, SCOLD, SOOTHE, ALARM, WARNING, HURT, CHILD, WORK, FALLEN }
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
        long last;
        int familiar, trust, thanks, fear;
        Bond(UUID id){this.id=id;}
    }
    final List<Event> recent=new ArrayList<>();
    final List<Bond> friends=new ArrayList<>();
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
        if(recent.size()==24)recent.remove(0);
        recent.add(new Event(id,now,kind,other,direct));
        if(other==null||kind==Kind.ALARM||kind==Kind.WARNING||kind==Kind.FALLEN)return true;
        var b=find(other);
        if(b==null){
            if(friends.size()==16)friends.remove(0);
            b=new Bond(other);
        }else friends.remove(b);
        friends.add(b);b.last=now;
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
