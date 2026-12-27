package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expanse.*;

/** The 28 bilateral agreements belong to the world, never to the static
 * identity table. Only a pair's effective policy and revision go on the map. */
public final class Diplomacy {
    static final int VERSION=1, COUNT=28;
    public static final int OFFER=DAY, TRADE=6*DAY, TRUCE=3*DAY, COOLDOWN=2*DAY;
    public static final int TRADE_REDUCTION=6, TRUCE_DUTY=5;
    public enum Relation { NORMAL, TRADE, HOSTILE, TRUCE }
    public enum Action {
        OPEN("通商"), RENEW("续约"), END("和平终止"), TRUCE("停战"),
        ACCEPT("接受"), DECLINE("拒绝"), EMBARGO("违约禁运");
        final String text;
        Action(String text){this.text=text;}
        boolean proposal(){return ordinal()<4;}
        boolean applicable(Relation r){
            return switch(this){
                case OPEN->r==Relation.NORMAL;
                case RENEW,END,EMBARGO->r==Relation.TRADE;
                case TRUCE->r==Relation.HOSTILE;
                case ACCEPT,DECLINE->false;
            };
        }
    }
    public enum Reason {
        NONE("尚无交涉"), PENDING("等待答复"), TIMEOUT("提案已过期"), CROWN("签署人更替，须重议"),
        ACCEPTED("本国同意"), REFUSED("本国谢绝"), EXPIRED("条约期满"), BREACH("主动中断通商，双方禁运"),
        CLAIM("旧领由邻国接管，引发争端"), FOOD("粮源告急"), NEAR("两地相近，商旅可通"),
        RELIABLE("此前如期履约"), MERCHANT("君主看重商利"), PEACE("同意和平终止"),
        FATIGUE("久战求和"), MERCY("君主体恤民生"), REST("双方休整"),
        DISTRUST("前约失信，暂不愿再签"), DISTANT("路远，暂难维持商路"),
        BESIEGED("边地有战事，先保库藏"), RESOLVE("争端尚新，暂不愿罢战"),
        REGICIDE("君主遇害，兴兵问罪"), DECLARED("本国正式宣战"), FRONTIER("边境竞争再起");
        public final String text;
        Reason(String text){this.text=text;}
        boolean refusal(){return this==REFUSED||this==DISTRUST||this==DISTANT||this==BESIEGED||this==RESOLVE;}
    }
    public enum Result { OK, READ_ONLY, OUTSIDE, STALE, VACANCY, BUSY, INVALID, COOLING, TOO_EARLY }

    static final class Proposal {
        long id;
        int from,to,author,recipient,revision,offered,expires;
        Action action;
        Reason motive;
        boolean current(Expanse m,Pair p){
            return revision==p.revision&&expires>m.turn&&author==signer(m,from)&&recipient==signer(m,to);
        }
    }
    static final class Pair {
        int low,high,revision,since,until,credit,clashes,last;
        Relation relation;
        int declaration;
        int[] retry=new int[4];
        Reason reason=Reason.NONE;
        Proposal pending;
        Pair(int low,int high){
            this.low=low;this.high=high;
            relation=Crown.foes(low,high)?Relation.HOSTILE:Relation.NORMAL;
        }
        boolean matches(int a,int b){return low==a&&high==b||low==b&&high==a;}
        void mark(int turn,Reason why){
            last=turn;reason=why;
            if(why!=Reason.PENDING)pending=null;
        }
        Result check(Expanse m,int sender,Action action){
            if(sender!=low&&sender!=high)return Result.OUTSIDE;
            if(signer(m,low)<0||signer(m,high)<0)return Result.VACANCY;
            if(action==Action.ACCEPT||action==Action.DECLINE)
                return pending!=null&&pending.to==sender&&pending.current(m,this)?Result.OK:Result.STALE;
            if(pending!=null)return Result.BUSY;
            if(action==null||!action.applicable(relation))return Result.INVALID;
            if(action==Action.RENEW&&m.turn==since)return Result.TOO_EARLY;
            if(action.proposal()&&retry[action.ordinal()]>m.turn)return Result.COOLING;
            return Result.OK;
        }
    }
    /** A signature is over the viewed term, not a client-supplied policy.
     * Authentication supplies the Orange issuer outside this model. */
    public record Order(int other,Action action,int turn,int revision,int monarch,long proposal){}

    /** A unilateral declaration is not a proposal, a trade embargo or a
     * military order. Keep the original proposal ordinal and cooldown table. */
    record Declaration(int other,int turn,int revision,int monarch,long pending){}
    Declaration preview(Expanse m,int other){
        var p=pair(0,other);
        return p==null?null:new Declaration(other,m.turn,p.revision,signer(m,other),p.pending==null?0:p.pending.id);
    }
    Result canDeclare(Expanse m,Declaration signature){
        if(signature==null||pair(0,signature.other)==null)return Result.OUTSIDE;
        if(m.diplomacy!=this||!signature.equals(preview(m,signature.other)))return Result.STALE;
        if(signature.monarch<0)return Result.VACANCY;
        if(signature.pending!=0)return Result.BUSY;
        var p=pair(0,signature.other);
        if(p.relation==Relation.TRUCE)return Result.COOLING;
        return p.relation==Relation.NORMAL||p.relation==Relation.HOSTILE&&!declared(signature.other)?Result.OK:Result.INVALID;
    }
    Result declare(Expanse m,Declaration signature){
        var result=canDeclare(m,signature);
        if(result!=Result.OK)return result;
        var p=pair(0,signature.other);
        change(m,p,Relation.HOSTILE,Reason.DECLARED,Annals.Kind.WAR,"宣战");
        p.declaration=p.revision;
        return Result.OK;
    }
    boolean declared(int other){
        var p=pair(0,other);
        return p!=null&&p.declaration>0&&p.declaration==p.revision&&p.relation==Relation.HOSTILE;
    }

    int version=VERSION;
    long next=1;
    Pair[] pairs=new Pair[COUNT];

    Diplomacy(){
        for(int b=1;b<8;b++)for(int a=0;a<b;a++)pairs[key(a,b)]=new Pair(a,b);
    }
    static Diplomacy legacy(Expanse m){
        var d=new Diplomacy();
        for(var p:d.pairs)p.since=p.last=m.turn;
        for(var war:m.wars){
            var p=d.pair(war.attacker,war.defender);
            p.relation=Relation.HOSTILE;
            p.clashes++;
        }
        return d;
    }
    static int key(int a,int b){
        if(a<0||a>=8||b<0||b>=8||a==b)return -1;
        int high=Math.max(a,b);
        return high*(high-1)/2+Math.min(a,b);
    }
    Pair pair(int a,int b){
        int i=key(a,b);
        return i<0?null:pairs[i];
    }
    Relation relation(int a,int b){
        var p=pair(a,b);
        if(p!=null)return p.relation;
        return valid(a)&&valid(b)&&Crown.foes(a,b)?Relation.HOSTILE:Relation.NORMAL;
    }
    int revision(int a,int b){
        var p=pair(a,b);
        return p==null?0:p.revision;
    }
    private static boolean valid(int h){return h>=0&&h<Crown.ALL.length;}
    boolean permitted(int a,int b,boolean essentials){
        if(!valid(a)||!valid(b)||a==Crown.WOLVES||b==Crown.WOLVES)return false;
        return switch(relation(a,b)){
            case HOSTILE->false;
            case TRUCE->essentials;
            case NORMAL,TRADE->true;
        };
    }
    /** Zero always names the player's office, never a UUID. Only an actual
     * NPC monarch may sign, so a regency suspends new signatures. */
    private static int signer(Expanse m,int h){
        if(m.dead(h))return -1;
        if(h==0)return 0;
        int who=m.realms[h].peers.ruler;
        return who==0?-1:who;
    }
    Result inspect(Expanse m,Order order){
        if(order==null||order.action==null)return Result.INVALID;
        var p=pair(0,order.other);
        if(p==null)return Result.OUTSIDE;
        if(m.diplomacy!=this||m.turn!=order.turn||p.revision!=order.revision||
           m.realms[order.other].peers.ruler!=order.monarch||order.proposal!=(p.pending==null?0:p.pending.id))
            return Result.STALE;
        return p.check(m,Crown.HOME,order.action);
    }
    Result sign(Expanse m,Order order){
        var result=inspect(m,order);
        if(result!=Result.OK)return result;
        var p=pair(0,order.other);
        switch(order.action){
            case ACCEPT->answer(m,p,Reason.ACCEPTED);
            case DECLINE->answer(m,p,Reason.REFUSED);
            case EMBARGO->{
                p.credit=-2;
                change(m,p,Relation.HOSTILE,Reason.BREACH,Annals.Kind.BREACH,m.banner(0)+"违约禁运");
            }
            default->propose(m,0,order.other,order.action,Reason.NONE);
        }
        return Result.OK;
    }
    private void propose(Expanse m,int from,int to,Action action,Reason motive){
        Pair p=pair(from,to);
        var q=new Proposal();
        q.id=next++;q.from=from;q.to=to;q.offered=m.turn;q.expires=m.turn+OFFER;
        q.author=signer(m,from);q.recipient=signer(m,to);
        q.revision=p.revision;q.action=action;q.motive=motive;
        p.pending=q;p.mark(m.turn,Reason.PENDING);
        if(p.low==0)m.note(from,to,0,null,m.banner(from)+"向"+m.banner(to)+"提出"+action.text+"，第 "+q.expires+" 轮到期");
    }
    private void answer(Expanse m,Pair p,Reason why){
        var q=p.pending;
        if(why.refusal()){
            p.retry[q.action.ordinal()]=m.turn+COOLDOWN;
            p.mark(m.turn,why);
            if(p.low==0)m.note(q.to,q.from,0,null,m.banner(q.to)+"谢绝"+m.banner(q.from)+"的"+q.action.text+"提案 · "+why.text);
            return;
        }
        switch(q.action){
            case OPEN->change(m,p,Relation.TRADE,why,Annals.Kind.TRADE,"通商");
            case RENEW->{
                p.credit=Math.min(3,p.credit+1);
                change(m,p,Relation.TRADE,why,Annals.Kind.RENEW,"续订通商");
            }
            case END->change(m,p,Relation.NORMAL,why,Annals.Kind.END,"和平终止通商");
            case TRUCE->{
                change(m,p,Relation.TRUCE,why,Annals.Kind.TRUCE,"停战");
                m.standDown(p.low,p.high);
            }
            default->throw new IllegalStateException("Not a bilateral proposal");
        }
    }
    private void change(Expanse m,Pair p,Relation relation,Reason why,Annals.Kind kind,String text){
        if(p.low==0&&relation!=Relation.HOSTILE)m.realms[p.high].fallenPosts=0;
        p.declaration=0;
        p.relation=relation;p.since=m.turn;p.revision++;p.clashes=0;
        p.until=switch(relation){case TRADE->m.turn+TRADE;case TRUCE->m.turn+TRUCE;default->0;};
        p.mark(m.turn,why);
        if(kind!=null){
            m.annals[p.low].treaty(m.turn,p.high,kind,p.revision,m.realms[p.low].peers.ruler);
            m.annals[p.high].treaty(m.turn,p.low,kind,p.revision,m.realms[p.high].peers.ruler);
        }
        m.note(p.low,p.high,relation==Relation.HOSTILE?4:2,null,m.banner(p.low)+"与"+m.banner(p.high)+" · "+text+
            (p.until>0?"至第 "+p.until+" 轮":"")+" · "+why.text);
    }
    /** A foreign crown reopening an abandoned charter establishes a specific
     * claim. It cannot void a truce, a trade pact or a personal verdict. */
    void resettled(Expanse m,Town t){
        if(m.dead(t.builder)||m.dead(t.occupier))return;
        var p=pair(t.builder,t.occupier);
        if(p!=null&&p.low!=0&&p.relation==Relation.NORMAL)
            change(m,p,Relation.HOSTILE,Reason.CLAIM,null,t.name+"出现领地争端");
    }
    /** Witnessed regicide by Dragonhold's ruler immediately breaks peace and trade. */
    void regicide(Expanse m,int victimHouse){
        if(m.dead(victimHouse))return;
        var p=pair(Crown.HOME,victimHouse);
        if(p==null||declared(victimHouse))return;
        p.credit=-2;
        change(m,p,Relation.HOSTILE,Reason.REGICIDE,Annals.Kind.BREACH,"君主遇害，正式宣战");
        p.declaration=p.revision;
    }
    void campaign(int a,int b){
        var p=pair(a,b);
        if(p!=null)p.clashes=Math.min(255,p.clashes+1);
    }
    void dissolve(Expanse m,int h){
        for(var p:pairs)if(p.low==h||p.high==h){
            p.relation=Relation.NORMAL;p.declaration=p.until=p.clashes=p.credit=0;
            p.since=m.turn;p.revision++;p.mark(m.turn,Reason.CROWN);
        }
    }
    void succession(Expanse m,int house){
        for(var p:pairs)if((p.low==house||p.high==house)&&p.pending!=null&&!p.pending.current(m,p))
            p.mark(m.turn,Reason.CROWN);
    }
    void expire(Expanse m){
        for(var p:pairs){
            if(p.until>0&&m.turn>=p.until){
                p.credit=Math.min(3,p.credit+1);
                change(m,p,Relation.NORMAL,Reason.EXPIRED,Annals.Kind.EXPIRE,
                    p.relation==Relation.TRUCE?"停战期满，恢复常态":"通商期满，恢复常态");
            }else if(p.pending!=null&&p.pending.expires<=m.turn){
                p.retry[p.pending.action.ordinal()]=m.turn+COOLDOWN;
                p.mark(m.turn,Reason.TIMEOUT);
            }
        }
    }
    private static boolean adjacent(Survey geo,Pair pair){
        Survey.Hub one=null,two=null;
        for(var h:geo.hubs)if(h.type()==0){
            if(h.house()==pair.low)one=h;
            if(h.house()==pair.high)two=h;
        }
        return one!=null&&two!=null&&Survey.dist(one.x(),one.z(),two.x(),two.z())<=(geo.continent?6000:2700);
    }
    /** A ruler's assessment uses public business circumstances and their own
     * disposition. Neither the player's warrant nor their reputation is read. */
    private static Reason assess(Expanse m,Survey geo,Pair p,int house,Action action){
        if(action==Action.END)return Reason.PEACE;
        var country=m.realms[house];
        var king=country.peers.find(country.peers.ruler);
        if(country.grain<43||country.low>0)return Reason.FOOD;
        if(action==Action.TRUCE){
            if(p.clashes>=3||country.men<9)return Reason.FATIGUE;
            if(king.mercy()>=king.ambition())return Reason.MERCY;
            return m.turn-p.since<2*DAY?Reason.RESOLVE:Reason.REST;
        }
        if(p.credit<0&&m.turn-p.since<2*DAY&&king.honour()>=3)return Reason.DISTRUST;
        for(var war:m.wars)if(war.defender==house&&king.courage()<=2)return Reason.BESIEGED;
        if(p.credit>0)return Reason.RELIABLE;
        if(adjacent(geo,p))return Reason.NEAR;
        return king.greed()+king.ambition()>=5?Reason.MERCHANT:Reason.DISTANT;
    }
    /** A truce, a live trade pact and the player's own diplomatic choices
     * are never overridden. Friction is occasional, tied to real neighbours
     * or old rivals, with at most two new active NPC fronts per country. */
    private static long cell(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private static boolean localBorder(Expanse m,int a,int b){
        // Town counts are uncapped. Index occupied neighbourhoods once
        // instead of comparing every settlement with every other settlement.
        var where=new HashMap<Long,List<Town>>();
        for(var t:m.towns)if(t.occupier==b&&t.stage>=1)
            where.computeIfAbsent(cell(Math.floorDiv(t.x,1200),Math.floorDiv(t.z,1200)),k->new ArrayList<>()).add(t);
        for(var t:m.towns)if(t.occupier==a&&t.stage>=1){
            int x=Math.floorDiv(t.x,1200),z=Math.floorDiv(t.z,1200);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                var next=where.get(cell(x+dx,z+dz));if(next==null)continue;
                for(var other:next)if(Survey.dist(t.x,t.z,other.x,other.z)<=1200)return true;
            }
        }
        return false;
    }
    private boolean friction(Expanse m,Survey geo,Pair p,int index){
        if(p.low==0||p.pending!=null||p.relation!=Relation.NORMAL||m.turn<8*DAY||
            signer(m,p.low)<0||signer(m,p.high)<0||m.turn-p.since<DAY)return false;
        int pulse=Survey.noise(geo.seed+0x51c3b17L*index+0x7139a1L*(m.turn/DAY),100);
        if(pulse>=32)return false;
        var a=m.realms[p.low];var b=m.realms[p.high];
        boolean readyA=a.grain>=45&&a.men>=10,readyB=b.grain>=45&&b.men>=10;
        if(!readyA&&!readyB)return false;
        int frontsA=0,frontsB=0;
        for(var q:pairs)if(q.low!=0&&q.relation==Relation.HOSTILE){
            if(q.low==p.low||q.high==p.low)frontsA++;
            if(q.low==p.high||q.high==p.high)frontsB++;
        }
        if(frontsA>=2||frontsB>=2)return false;
        boolean old=Crown.foes(m.original(p.low),m.original(p.high)),near=adjacent(geo,p);
        if(!old&&!near)near=localBorder(m,p.low,p.high);
        if(!old&&!near)return false;
        int ambition=Math.max(readyA?a.peers.find(a.peers.ruler).ambition():0,readyB?b.peers.find(b.peers.ruler).ambition():0);
        int chance=(old?17:7)+(near?4:0)+ambition*2-Math.max(0,p.credit)*2;
        if(pulse>=chance)return false;
        change(m,p,Relation.HOSTILE,Reason.FRONTIER,Annals.Kind.FRONTIER,"边境对峙，重燃敌对");
        return true;
    }
    private void consider(Expanse m,Survey geo,int index,boolean allowWar){
        var p=pairs[index];
        if(m.dead(p.low)||m.dead(p.high))return;
        if(p.pending!=null||p.last==m.turn||p.relation==Relation.TRUCE)return;
        int roll=Survey.noise(geo.seed+197L*index+65537L*(m.turn/DAY),12);
        int from=p.low==0||roll%2==0?p.high:p.low,to=from==p.low?p.high:p.low;
        Action action;
        if(p.relation==Relation.HOSTILE){
            if(p.clashes<3&&m.turn-p.since<TRADE&&m.realms[from].grain>=43)return;
            if(p.clashes<3&&roll>=3)return;
            action=Action.TRUCE;
        }else if(p.relation==Relation.TRADE){
            if(p.until-m.turn>OFFER||roll>=6)return;
            action=Action.RENEW;
        }else{
            if(allowWar&&friction(m,geo,p,index))return;
            if(roll>=(p.low==0?1:3))return;
            action=Action.OPEN;
        }
        initiative(m,geo,from,to,action);
    }
    boolean initiative(Expanse m,Survey geo,int from,int to,Action action){
        Pair p=pair(from,to);
        if(m.diplomacy!=this||from==Crown.HOME||p==null||action==null||!action.proposal()||
            p.check(m,from,action)!=Result.OK)return false;
        Reason motive=assess(m,geo,p,from,action);
        if(motive.refusal())return false;
        propose(m,from,to,action,motive);
        return true;
    }
    /** NPC letters get an answer in the next watch. Rotate all pairs once
     * each day, in batches of one or two. No loaded terrain is consulted. */
    void step(Expanse m,Survey geo){step(m,geo,true);}
    void step(Expanse m,Survey geo,boolean allowWar){
        for(var p:pairs){
            var q=p.pending;
            if(q==null)continue;
            if(!q.current(m,p))p.mark(m.turn,Reason.CROWN);
            else if(q.to!=0&&m.turn>q.offered)answer(m,p,assess(m,geo,p,q.to,q.action));
        }
        if(m.turn>=DAY)for(int i=m.turn%DAY;i<COUNT;i+=DAY)consider(m,geo,i,allowWar);
    }
    private boolean valid(Expanse m,Pair p,int index,Set<Long> ids){
        if(p==null||p.low>=p.high||key(p.low,p.high)!=index||p.relation==null||p.reason==null||
           p.revision<0||p.revision==Integer.MAX_VALUE||p.since<0||p.since>m.turn||p.last<p.since||p.last>m.turn||
           p.clashes<0||p.clashes>255||p.clashes>0&&p.relation!=Relation.HOSTILE||
           p.credit< -2||p.credit>3||p.retry.length!=4||
           p.declaration!=0&&(p.low!=0||!declared(p.high))||p.reason==Reason.DECLARED&&!declared(p.high))return false;
        int duration=switch(p.relation){case TRADE->TRADE;case TRUCE->TRUCE;default->0;};
        if(duration==0?p.until!=0:p.until!=p.since+(long)duration||p.until<=m.turn||p.revision==0)return false;
        for(int retry:p.retry)if(retry<0||retry>m.turn+(long)COOLDOWN)return false;
        var q=p.pending;
        if(q==null)return p.reason!=Reason.PENDING;
        return p.reason==Reason.PENDING&&q.id>0&&q.id<next&&ids.add(q.id)&&p.matches(q.from,q.to)&&
            q.action!=null&&q.action.proposal()&&q.action.applicable(p.relation)&&q.motive!=null&&
            q.offered==p.last&&q.offered>=p.since&&q.expires==q.offered+(long)OFFER&&
            q.author>=0&&q.recipient>=0&&q.current(m,p)&&p.retry[q.action.ordinal()]<=q.offered;
    }
    void validate(Expanse m){
        if(version!=VERSION||next<1||next==Long.MAX_VALUE||pairs.length!=COUNT)
            throw new IllegalStateException("Invalid diplomatic register");
        Set<Long> ids=new HashSet<>();
        // 1.2.54 recorded a witnessed regicide as a war before declarations had an id.
        if(m.edition<Expanse.ARMY_EDITION)for(var p:pairs)
            if(p!=null&&p.low==0&&p.reason==Reason.REGICIDE&&p.relation==Relation.HOSTILE)p.declaration=p.revision;
        for(int i=0;i<COUNT;i++)if(!valid(m,pairs[i],i,ids))
            throw new IllegalStateException("Invalid bilateral agreement "+i);
        for(var b:m.wars)if(!m.foes(b.attacker,b.defender))
            throw new IllegalStateException("Campaign despite peace "+b.id);
    }
}
