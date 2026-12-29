package realm.kingdoms;

import static realm.kingdoms.Expanse.*;

/** One ledger per treasury. A reserved unit remains in physical stock but
 * isn't available. Only collection is spending. Neither a pledge nor a
 * shipment en route is income. */
public final class Fiscal {
    public enum State { PROSPEROUS, STABLE, TIGHT, CRISIS }
    public State state=State.STABLE;
    public int since;
    private int healthy,days,head;
    private long[] history=new long[5*6],today=new long[6];
    private long[] income=new long[3],expense=new long[3];
    public int food=18,timber=8,rock=6;
    public boolean grant;
    public int samples(){return days;}
    public long net(int item){return income[item-1]-expense[item-1];}
    void post(int item,int delta){
        if(item>=1&&item<=3&&delta!=0)today[(item-1)*2+(delta<0?1:0)]+=Math.abs((long)delta);
    }
    void close(int turn){
        if(turn%DAY!=0)return;
        for(int i=0;i<6;i++){
            int index=head*6+i;
            var sum=i%2==0?income:expense;
            sum[i/2]+=today[i]-history[index];
            history[index]=today[i];today[i]=0;
        }
        head=(head+1)%5;days=Math.min(days+1,5);
    }
    private int shortfall(int item,int max){
        return days==0?0:(int)Math.min(max,Math.max(0,-net(item)+days-1)/days);
    }
    private State gauge(Realm r){
        if(r.grain<12)return State.CRISIS;
        if(r.grain<food||r.wood<timber||r.stone<rock)return State.TIGHT;
        return r.grain>=120&&r.wood>=100&&r.stone>=80?State.PROSPEROUS:State.STABLE;
    }
    void plan(Expanse m,Realm r){
        // Keep a day's recent net shortfall, bounded so a single capital
        // purchase cannot make the next recovery unaffordable.
        food=18+shortfall(1,36);timber=8+shortfall(2,20);rock=6+shortfall(3,12);
        var wanted=gauge(r);
        if(wanted==state)healthy=0;
        else if(wanted.ordinal()>state.ordinal()||++healthy>=4){
            state=wanted;since=m.turn;healthy=0;
        }
        // Bank the next grant for two council cycles in three. An eligible
        // but isolated kingdom must still be able to develop a new quarry.
        grant=r.id>0&&Math.floorMod(m.turn-r.id,3*DAY)<2*DAY&&Manors.prospect(m,r);
    }
    public boolean stressed(){return state==State.TIGHT||state==State.CRISIS;}
    private int floor(int job){
        return switch(job){
            case 1->grant?Math.max(food+30,90):food;
            case 2->grant?Math.max(timber+40,80):timber;
            case 3->grant?Math.max(rock+19,50):rock;
            default->throw new IllegalArgumentException();
        };
    }
    // A scouted but unpaid town still needs its camp. Automatic colonies
    // also need a working farm and sawmill. Existing prepaid ranks are free.
    private static int pending(Expanse m,Realm r,int job,Town except){
        int sum=0;
        for(var t:m.towns){
            if(t==except||t.occupier!=r.id||t.lord!=0||t.frozen||t.invalidWork())continue;
            if(t.stage>=3){
                if(r.id==0&&t.stage<6&&t.commission==t.stage+1)sum+=Expanse.price(t.commission,job);
                continue;
            }
            if(t.stage<0)sum+=r.costAt(1,job);
            if(t.pinned&&!t.permitsRank())continue;
            if(t.pinned&&t.stage<1)continue;
            for(int k=Math.max(2,t.stage+1);k<=(t.pinned?t.stage+1:3);k++)sum+=Expanse.price(k,job);
        }
        return sum;
    }
    public int free(Expanse m,Realm r,int job){
        return Math.max(0,r.amount(job)-floor(job)-pending(m,r,job,null));
    }
    public record Need(int grain,int wood,int stone){
        public static final Need ZERO=new Need(0,0,0);
        public Need{
            if(grain<0||wood<0||stone<0)throw new IllegalArgumentException("Negative shortfall");
        }
        public boolean met(){return grain==0&&wood==0&&stone==0;}
    }
    public record Impact(Need reserve,Need before,Need after,boolean stressed){
        public static final Impact EMPTY=new Impact(Need.ZERO,Need.ZERO,Need.ZERO,false);
        public boolean canStartBefore(){return !stressed&&before.met();}
        public boolean canStartAfter(){return !stressed&&after.met();}
        public boolean conflict(){return canStartBefore()&&!canStartAfter();}
    }
    private int margin(Expanse m,Realm r,int item){
        // The balance has already excluded bound materials. Prepaid ranks are
        // excluded by pending(). Do not subtract either obligation twice.
        return r.amount(item)-floor(item)-pending(m,r,item,null)-
            r.costAt(1,item)-Expanse.price(2,item)-Expanse.price(3,item);
    }
    public Impact assess(Expanse m,Realm r,int grain,int wood,int stone){
        int a=margin(m,r,1),b=margin(m,r,2),c=margin(m,r,3);
        var reserve=new Need(Math.max(0,food-r.grain),Math.max(0,timber-r.wood),Math.max(0,rock-r.stone));
        return new Impact(reserve,new Need(Math.max(0,-a),Math.max(0,-b),Math.max(0,-c)),
            new Need(Math.max(0,grain-a),Math.max(0,wood-b),Math.max(0,stone-c)),stressed());
    }
    public boolean canStart(Expanse m,Realm r){
        if(stressed())return false;
        for(int job=1;job<=3;job++)
            if(margin(m,r,job)<0)return false;
        return true;
    }
    boolean optional(Expanse m,Realm r,int grain,int wood,int stone){
        return !stressed()&&free(m,r,1)>=grain&&free(m,r,2)>=wood&&free(m,r,3)>=stone;
    }
    boolean canGrant(Expanse m,Realm r,Town t){
        return !stressed()&&r.grain-pending(m,r,1,t)>=food+Manors.endowment(t,1)&&
            r.wood-pending(m,r,2,t)>=timber+Manors.endowment(t,2)&&
            r.stone-pending(m,r,3,t)>=rock+Manors.endowment(t,3);
    }
    boolean improve(Expanse m,Town t,int rank){
        if(t.occupier==0&&t.commission==rank)return true;
        var s=m.stores(t);
        // Productive infrastructure is how a poor district recovers.
        if(rank<=3)return s.grain>=Expanse.price(rank,1)+12;
        if(t.lord!=0)return s.grain>=Expanse.price(rank,1)+(rank==4?12:Math.min(48,t.provision()));
        var r=m.realms[t.occupier];
        if(stressed()||rank==6&&state!=State.PROSPEROUS)return false;
        // A new castle may not consume the working capital for the next
        // productive district. A signed commission still takes precedence.
        int buffer=rank==6?2:rank==5?1:0;
        // Preserve a rebuilding expedition while hostile armies can take the
        // very towns producing our next supplies. Staffed walls come first.
        if(rank==6&&r.id==0)for(int h=1;h<m.realms.length;h++)
            if(m.diplomacy.declared(h)){buffer+=2;break;}
        return optional(m,r,Expanse.price(rank,1)+16*buffer,
            Expanse.price(rank,2)+30*buffer,Expanse.price(rank,3)+13*buffer);
    }
    boolean valid(int turn){
        if(state==null||since<0||since>turn||healthy<0||healthy>3||days<0||days>5||head<0||head>=5||
           food<18||food>54||timber<8||timber>28||rock<6||rock>18||
           history==null||history.length!=30||today==null||today.length!=6||
           income==null||income.length!=3||expense==null||expense.length!=3)return false;
        for(int i=0;i<6;i++){
            if(today[i]<0||today[i]>1L<<48)return false;
            long sum=0;
            for(int n=i;n<30;n+=6){
                if(history[n]<0||history[n]>1L<<48)return false;
                sum+=history[n];
            }
            if(sum!=(i%2==0?income:expense)[i/2])return false;
        }
        return true;
    }
}
