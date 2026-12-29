package realm.kingdoms;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** Durable, revocable authority. Only new civilian projects can draw against it.
 * The job register owns the delivered cargo and its cursor, even across a reload. */
public final class Stewardship {
    public static final int OFF=0, AWAY=1, ALWAYS=2;
    public static final int CAPITAL=1, TOWNS=2, BOTH=3;
    public static final int WAIT=0, SEARCH=1, FUNDS=2, STOCK=3, BUSY=4, BLOCKED=5, DONE=6, SAFE=7, LABOUR=8, FULL=9, SAVING=10, LIMITED=11, ATTENDANT=12;
    // Stable save/wire order independent of Works.Kind and of the localization.
    public enum Task { CROFT, WOODLOT, QUARRY, GRANARY, MILL, HOME, MARKET, SMITH }
    public static final int ALL=(1<<Task.values().length)-1;
    public static final int LEGACY=0, CIVIL=1, EXPAND=2;
    public int goal;
    // A one-watch offset keeps turn zero distinct from no earmark.
    static final int SURVEYING=LandGrid.TILES+LandGrid.PARCELS+1;
    int holdTurn,holdCooldown,holdWood,holdStone,holdParcel;
    // A retired delegated order identifies one district and one facility.
    record Rebuild(int order,long seal){}
    List<Rebuild> rebuild=new ArrayList<>();
    public int mode, scope=BOTH, mask=31, budget=48, revision;
    public int day=-1, used, started, completed, ranks, lastId, lastX, lastZ;
    UUID issuer;
    public transient boolean running;
    public transient int status;
    private transient int absent;

    private static boolean options(int mode,int scope,int mask,int budget){
        return mode>=OFF&&mode<=ALWAYS&&scope>=CAPITAL&&scope<=BOTH&&mask>=0&&mask<=ALL&&
                (budget==24||budget==48||budget==96||budget==144);
    }
    boolean valid(int turn){
        if(goal<LEGACY||goal>EXPAND||holdTurn<0||holdTurn>(long)turn+1||
           holdCooldown<0||holdCooldown>(long)turn+Expanse.DAY+1||
           holdWood<0||holdWood>340||holdStone<0||holdStone>330||
           holdParcel<0||holdParcel>SURVEYING||
           rebuild==null||rebuild.size()>256)return false;
        if(holdTurn>0&&(goal!=EXPAND||holdParcel==0||(long)holdTurn+Expanse.DAY!=holdCooldown))return false;
        for(var grant:rebuild)if(grant==null||grant.order<1||grant.order>1_000_000||issuer==null)return false;
        return options(mode,scope,mask,budget)&&(mode==OFF)==(issuer==null)&&revision>=0&&
            day>=-1&&day<=dayOf(turn)&&used>=0&&used<=144&&(day>=0||used==0)&&
            started>=0&&completed>=0&&completed<=started&&ranks>=0&&lastId>=0&&lastId<=1_000_000&&
            Math.abs((long)lastX)<30_000_000&&Math.abs((long)lastZ)<30_000_000;
    }
    boolean configure(UUID actor,boolean eligible,int expected,int mode,int scope,int mask,int budget){
        return configure(actor,eligible,expected,mode,scope,mask,budget,goal);
    }
    boolean configure(UUID actor,boolean eligible,int expected,int mode,int scope,int mask,int budget,int goal){
        if(actor==null||expected!=revision||revision==Integer.MAX_VALUE||!options(mode,scope,mask,budget)||
           goal<LEGACY||goal>EXPAND||mode!=OFF&&!eligible)return false;
        if(this.goal!=goal||mode==OFF){
            holdTurn=0;
            if(this.goal!=goal)holdParcel=0;
        }
        if(mode==OFF||!actor.equals(issuer))rebuild.clear();
        this.goal=goal;
        issuer=mode==OFF?null:actor;
        this.mode=mode;this.scope=scope;this.mask=mask;this.budget=budget;
        revision++;reset();return true;
    }
    void reset(){absent=0;running=false;status=WAIT;}
    // One call per server tick. Losing authority or returning home is immediate.
    boolean tick(UUID online,boolean eligible,boolean home){
        if(mode==OFF||!eligible||issuer==null||!issuer.equals(online)){reset();return false;}
        absent=home?0:Math.min(200,absent+1);
        return running=mode==ALWAYS||absent>=200;
    }
    boolean readyToSave(Expanse m){
        var r=m.realms[0];
        if(goal!=EXPAND||!running||!m.charter||!m.controlsHome(0)||!m.accepts()||r.home<18||
           m.turn<r.next||r.fiscal.stressed())return false;
        for(var war:m.wars)if(war.attacker==0||war.defender==0)return false;
        for(int other=1;other<8;other++)if(m.diplomacy.declared(other))return false;
        for(var town:m.towns)if(town.builder==0&&!town.fallen()&&!town.frozen&&!town.invalidWork()&&
            (town.stage<2||town.stage<3&&town.lord==0&&town.permitsRank()))return false;
        return true;
    }
    // 0 means no suitable parcel. The last value denotes an active survey.
    // A protected watch is not an order: no stock or pledges are touched.
    boolean review(Expanse m,int parcel){
        var r=m.realms[0];int now=m.turn+1;
        if(holdTurn>0&&now>=holdCooldown){
            holdTurn=0;holdWood=r.wood;holdStone=r.stone;holdParcel=parcel;
            return true;
        }
        if(parcel==0||!readyToSave(m)){
            boolean changed=holdTurn!=0;
            holdTurn=0;return changed;
        }
        if(holdTurn>0||now<holdCooldown||now>Integer.MAX_VALUE-Expanse.DAY)return false;
        if(holdParcel==parcel&&r.wood<=holdWood&&r.stone<=holdStone)return false;
        holdTurn=now;holdCooldown=now+Expanse.DAY;holdWood=r.wood;holdStone=r.stone;holdParcel=parcel;
        return true;
    }
    boolean softHoldActive(Expanse m){
        return holdTurn>0&&m.turn+1<holdCooldown&&readyToSave(m);
    }
    boolean protects(Expanse m,int food,int wood,int stone){
        if(!softHoldActive(m))return false;
        var r=m.realms[0];
        return !r.fiscal.assess(m,r,food,wood,stone).canStartAfter();
    }
    static int dayOf(int turn){return Math.max(0,turn-1)/Expanse.DAY;}
    public int spentToday(int turn){return day==dayOf(turn)?used:0;}
    public int remaining(int turn){return Math.max(0,budget-spentToday(turn));}
    boolean covers(boolean capital){return (scope&(capital?CAPITAL:TOWNS))!=0;}
    boolean permits(Task task){return task!=null&&(mask&(1<<task.ordinal()))!=0;}
    static boolean paidRank(Expanse m,Expanse.Town t){
        return t!=null&&t.occupier==0&&t.lord==0&&!t.fallen()&&!t.awaitingSite()&&!t.invalidWork()&&
                t.stage>t.made&&t.stage>0&&m.contest(t.id)==null;
    }
    static boolean autonomous(Expanse m,Expanse.Town t){
        return t!=null&&t.occupier==0&&t.lord==0&&!t.fallen()&&!t.awaitingSite()&&!t.invalidWork()&&
               t.autonomy==0&&t.surveyed&&t.made>0&&t.stage==t.made&&t.residents>=3&&m.contest(t.id)==null;
    }
    int check(Expanse m,Task task,boolean capital,int timber,int rock){
        if(!running||!m.accepts()||!covers(capital)||!permits(task)||timber<=0||rock<=0||timber>144||rock>144)return SAFE;
        if(timber+rock>remaining(m.turn))return FUNDS;
        var r=m.realms[0];
        if(capital&&r.home<12)return LABOUR;
        if(r.wood-timber<12||r.stone-rock<8||r.grain<14)return STOCK;
        if(!r.fiscal.optional(m,r,2,timber,rock))return STOCK;
        return protects(m,2,timber,rock)?SAVING:WAIT;
    }
    boolean fund(Expanse m,Task task,boolean capital,int timber,int rock,int id,int x,int z){
        if(id<=lastId||id>1_000_000||check(m,task,capital,timber,rock)!=WAIT)return false;
        if(!m.realms[0].issue(2,timber,rock,"托管营建 #"+id))return false;
        used=spentToday(m.turn)+timber+rock;day=dayOf(m.turn);
        started++;lastId=id;lastX=x;lastZ=z;return true;
    }
}
