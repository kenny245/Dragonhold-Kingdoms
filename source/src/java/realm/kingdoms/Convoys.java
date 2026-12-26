package realm.kingdoms;

import java.util.*;

/** The guild pays for a limited number of market bulletins, independently of
 * Crown granaries, local harvests and individual shop offers. One courier
 * represents the consignment. Arrival updates the last public report once. */
public final class Convoys {
    public final List<Lane> lanes=new ArrayList<>();
    private static final int[] PARTNERS={0,5,6,7,1,2,4,3};

    public static final class Lane {
        public int from,to,x,z,viaX,viaZ,endX,endZ,distance,sent,due,delivered,received,departures;
        public boolean relay;
        public int lost,revoked,cycle,allowance=1,sourceTurn,need,report,halted;
        float health=20;
        public boolean moving(){return sent>0&&due>0;}
        // The route and receipt keep the geographical gate even when its
        // present ruler differs from the original house on the atlas.
        long id(){return ((long)sent<<3)|from;}
        static int origin(long carriage){return (int)(carriage&7);}
        int sender(Expanse m){return m.ownerOf(from*3);}
        public int duration(){return (distance+599)/600+(relay?1:0);}
        public int position(int turn,int remainder,boolean east){
            double f=Math.max(0,Math.min(1,(turn-sent+remainder/(double)Expanse.PERIOD)/duration()));
            int a=east?x:z,b=east?viaX:viaZ,c=east?endX:endZ;
            if(!relay)return a+(int)Math.round((c-a)*f);
            int first=Survey.dist(x,z,viaX,viaZ);
            int blocks=(int)(f*duration()*600);
            if(blocks<first)return a+(int)((long)(b-a)*blocks/first);
            if(blocks<first+600)return b;
            return b+(int)((long)(c-b)*Math.min(distance-first,blocks-first-600)/(distance-first));
        }
        void validate(int now){
            int total=relay?Survey.dist(x,z,viaX,viaZ)+Survey.dist(viaX,viaZ,endX,endZ):Survey.dist(x,z,endX,endZ);
            if(from<1||from>7||to!=PARTNERS[from]||distance!=total||total<1||total>60000||
               !LandGrid.inside(x,z)||!LandGrid.inside(endX,endZ)||relay&&(!LandGrid.inside(viaX,viaZ)||
               (viaX==x&&viaZ==z)||(viaX==endX&&viaZ==endZ))||sent<0||sent>now||due<0||
               due!=0&&(sent==0||due<=now||due!=sent+duration())||received<0||received>now||
               lost<0||revoked<0||delivered<0||departures<0||departures!=(long)lost+revoked+delivered+(moving()?1:0)||
               cycle<0||cycle>now/20||allowance<0||allowance>1||
               need<0||need>3||report<0||report>3||sourceTurn<0||sourceTurn>received||
               !Float.isFinite(health)||health<0||health>20||moving()&&health==0)
                throw new IllegalStateException("Invalid trade carriage "+from);
        }
    }

    // Only a complete route may be advertised. Its length freezes at departure.
    void connect(int house,int[][] gates){
        int other=PARTNERS[house];
        int[] a=gates[house],b=gates[other];
        if(a==null||b==null)return;
        Lane l=new Lane();l.from=house;l.to=other;
        l.x=a[0];l.z=a[1];l.endX=b[0];l.endZ=b[1];
        l.relay=(house==3||house==7)&&gates[9]!=null;
        if(l.relay){
            l.viaX=gates[9][0];l.viaZ=gates[9][1];
            l.distance=Survey.dist(l.x,l.z,l.viaX,l.viaZ)+Survey.dist(l.viaX,l.viaZ,l.endX,l.endZ);
        }else l.distance=Survey.dist(l.x,l.z,l.endX,l.endZ);
        l.validate(0);
        lanes.add(l);
    }
    void validate(int now){
        if(lanes==null||lanes.size()>7)throw new IllegalStateException("Invalid trade routes");
        int seen=0;
        for(var l:lanes){
            l.validate(now);
            if((seen&(1<<l.from))!=0)throw new IllegalStateException("Duplicate route");
            seen|=1<<l.from;
        }
    }
    Lane route(int h){
        for(var l:lanes)if(l.from==h)return l;
        return null;
    }
    void step(Expanse m){
        for(var l:lanes)advance(m,l,m.official(l.sender(m),m.ownerOf(l.to*3)));
    }
    // A change of ruler invalidates letters already signed at either gate.
    void recall(Expanse m,int capital){
        for(var l:lanes)if(l.from*3==capital||l.to*3==capital)advance(m,l,false);
    }
    static void advance(Expanse m,Lane l,boolean permitted){
        if(m.turn/20>l.cycle){
            l.cycle=m.turn/20;
            l.allowance=1; // one departure permit per day, no catch-up credit
        }
        l.halted=permitted?0:1;
        if(!permitted){
            if(l.moving()){l.due=0;l.revoked++;}
            return;
        }
        if(l.moving()&&m.turn>=l.due){
            l.received=l.due;l.sourceTurn=l.sent;l.report=l.need;
            l.delivered++;l.due=0;
        }
        if(!l.moving()&&l.allowance>0&&m.turn%20==l.from*2){
            var r=m.realms[l.sender(m)];
            l.need=r.grain<80?1:r.wood<45?2:r.stone<42?3:0;
            l.departures++;l.sent=m.turn;l.due=m.turn+l.duration();
            l.allowance--;l.health=20;
        }
    }
    boolean lost(int h,long id){
        var l=route(h);
        if(l==null||!l.moving()||l.id()!=id)return false;
        l.lost++;l.health=0;l.due=0;
        return true;
    }
}
