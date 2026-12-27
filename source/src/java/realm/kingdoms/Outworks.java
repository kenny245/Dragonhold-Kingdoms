package realm.kingdoms;

import java.util.*;

/** A permit belongs to a city and a reserved plot. The town cap, coronations,
 * private money and stock of existing merchants are deliberately independent. */
public final class Outworks {
    public enum Hold { CLEAR, LAND, OCCUPIED, PEOPLE, ALARM, UNREADABLE, PLAN }
    public static final class Yard {
        public int house,number,total,x,y,z;
        public int seen=-1,paid=-1,done=-1,cursor;
        long signature;
        public Hold hold=Hold.CLEAR;
        public int blockedX,blockedY,blockedZ;
        public int wood(){return number==1?12:8;}
        public int stone(){return number==1?6:4;}
        public int earliest(){return seen+(number==1?10:30);}
        public boolean open(){return done>=0;}
        public boolean ready(int turn){return paid>=0&&turn>=paid+3&&!open();}
        void validate(int turn){
            if(house<1||house>7||number<1||number>2||total<1||total>8192||!LandGrid.inside(x,z)||y< -63||y>318||
                seen< -1||seen>turn||paid< -1||paid>turn||done< -1||done>turn||
                paid>=0&&(seen<0||paid<earliest())||done>=0&&(paid<0||done<paid+3)||
                cursor<0||cursor>total||cursor>0&&paid<0||open()!=(cursor==total)||hold==null)
                throw new IllegalStateException("Invalid work at "+house+"/"+number);
        }
    }
    public List<Yard> plans=new ArrayList<>();
    public Yard get(int house,int n){
        for(var y:plans)if(y.house==house&&y.number==n)return y;
        return null;
    }
    boolean finished(int house,int n){
        var y=get(house,n);return y!=null&&y.open();
    }
    boolean visit(int h,int turn){
        boolean changed=false;
        for(var y:plans)if(y.house==h&&y.seen<0){y.seen=turn;changed=true;}
        return changed;
    }
    void step(Expanse m){
        int busy=0;
        for(var y:plans){
            if(m.held(y.house*3)||y.seen<0||y.open()||y.hold!=Hold.CLEAR)continue;
            int city=1<<y.house;
            if((busy&city)!=0)continue;
            if(y.paid<0){
                if(m.turn<y.earliest())continue;
                var r=m.realms[m.ownerOf(y.house*3)];
                if(!r.fiscal.optional(m,r,0,y.wood(),y.stone()))continue;
                r.issue(0,y.wood(),y.stone(),"王都扩建 "+y.number);y.paid=m.turn;
            }
            busy|=city;
        }
    }
    void validate(int turn){
        if(plans==null||plans.size()>14)throw new IllegalStateException("Outworks count");
        int[] slots=new int[8];
        for(var y:plans){
            y.validate(turn);
            if((slots[y.house]&y.number)!=0)throw new IllegalStateException("Duplicate yard");
            slots[y.house]|=y.number;
        }
        for(int pair:slots)if(pair!=0&&pair!=3)throw new IllegalStateException("Incomplete outworks");
    }
}
