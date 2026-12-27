package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Army.*;

/** A movement has its own number and manifest. Only a siege needs an
 * Expanse.Battle. Every move and every ration is advanced at most once
 * per effective watch, including across a save at the edge of a fight. */
public final class Expedition {
    public static final int SIZE=17, SPEED=120, REPORTS=16, MAX_ACTIVE=12;
    public enum Duty { PATROL, RAID, RELIEF, ESCORT, GARRISON, MARCH, SIEGE, WITHDRAW }
    public enum Kind { CAPITAL, TOWN, CAMP, ROAD, SUPPLY, RALLY, BARRACKS, DEPOT, STANDARD }
    public enum Stage { ASSEMBLY, OUTBOUND, CONTACT, HOMEBOUND, STATION, CLOSED }
    public enum Fate { SERVING, POSTED, RETURNED, FALLEN, UNKNOWN }
    public enum Signal { RECALL, LEAD, DELEGATE, DIVERT }
    public enum Result {
        READY, INVALID, UNSEEN, PROTECTED, RIGHTS, TRUCE, TRADE, LETTER, DECLARE, STALE,
        OCCUPIED, OVER_LIMIT, NO_TROOPS, NO_LEADER, NO_FOOD, BLOCKED, WAIT, RECALL, CANCELED,
        CHANGED, PEACE, DEFEAT, GRANTED, ARRIVED, ESCORTED, VICTORY, RAIDED, FULL, WOUNDED,
        UNSUPPLIED, UNCONFIRMED, RESCUE, FALLBACK, TOO_FAR, PICKUP, DELIVERED, PARTIAL, INTERCEPTED, CARE, RESTING, NEED_SUPPLY
    }
    /** A location is always tagged. A camp is never a treaty party,
     * a waypoint is never a town, and a field army is not a building. */
    static final class Point {
        Kind kind;
        int key,owner,seal,x,y,z;
        String name;
        Point(Kind kind,int key,int owner,int seal,int x,int y,int z,String name){
            this.kind=kind;this.key=key;this.owner=owner;this.seal=seal;
            this.x=x;this.y=y;this.z=z;this.name=name;
        }
        int distance(Point q){return distance(q.x,q.y,q.z);}
        int distance(int ox,int oy,int oz){return leg(x,y,z,ox,oy,oz);}
        // BlockPos.asLong, also used by the game-independent Warehouse register.
        long address(){return ((long)x&0x3ffffff)<<38|((long)z&0x3ffffff)<<12|(y&0xfff);}
        Stores depot(Expanse m){return key==0?m.realms[0]:m.town(key).local;}
        int district(){return kind==Kind.DEPOT||kind==Kind.TOWN?key:0;}
        int available(Expanse m){
            if(kind==Kind.DEPOT&&!current(m))return 0;
            var owner=warehouse(m,this);
            if(kind!=Kind.DEPOT)return owner.grain;
            return Math.min(owner.grain,owner.warehouse.at(owner,owner.warehouse.find(address()),Warehouse.BREAD));
        }
        int unload(Expanse m,int units,String purpose){
            if(kind!=Kind.DEPOT||!current(m))return 0;
            var owner=depot(m);
            return owner.warehouse.put(owner,owner.warehouse.find(address()),Warehouse.BREAD,units,purpose);
        }
        boolean matches(Point p){
            return p!=null&&kind==p.kind&&key==p.key&&owner==p.owner&&seal==p.seal&&x==p.x&&y==p.y&&z==p.z;
        }
        boolean valid(Expanse m){
            if(kind==null||name==null||name.length()>96||Math.abs((long)x)>30000000||Math.abs((long)z)>30000000||
                y< -2048||y>2047||seal<0)return false;
            return switch(kind){
                case CAPITAL->owner>=0&&owner<8&&key==m.capital(owner);
                case TOWN->m.town(key)!=null&&owner>=0&&owner<8;
                case STANDARD->m.continent&&Expanse.permanent(key)&&owner>=0&&owner<8;
                case CAMP->owner==Crown.WOLVES&&key/3==Crown.WOLVES&&key<=32;
                case ROAD,RALLY,BARRACKS->owner==0&&key>=0;
                case SUPPLY->owner==0&&key>0;
                case DEPOT->owner==0&&(key==0||m.town(key)!=null);
            };
        }
        boolean current(Expanse m){
            if(!valid(m))return false;
            if(kind==Kind.CAPITAL)return m.controlsHome(owner)&&seal==m.realms[owner].sovereigntyRevision;
            if(kind==Kind.STANDARD)return m.ownerOf(key)==owner&&seal==m.titleSeals[key];
            if(kind==Kind.TOWN){
                var town=m.town(key);
                return town.occupier==owner&&town.seal==seal&&!town.fallen()&&town.stage>0&&!town.awaitingSite();
            }
            if(kind==Kind.DEPOT){
                var town=m.town(key);
                if(town!=null&&(town.occupier!=0||town.lord!=0||town.fallen()||town.seal!=seal))return false;
                var bay=depot(m).warehouse.find(address());
                return bay!=null&&!bay.closed()&&(key!=0||m.ownerOf(bay.site)==0);
            }
            if(kind==Kind.CAMP)return !m.army.cleared.contains(key);
            if(kind==Kind.SUPPLY){
                var convoy=m.army.mission(key);
                return convoy!=null&&!convoy.counter()&&convoy.stage!=Stage.HOMEBOUND&&convoy.stage!=Stage.CLOSED;
            }
            return true;
        }
    }
    static final class Entry {
        UUID person;
        String name;
        int post,role,group,arrows;
        float health;
        Fate fate=Fate.SERVING;
        boolean injured,resting;
        int confirmed;
        Entry(Guard g){
            person=g.person;name=g.name;post=g.post;role=g.role;group=g.group;
            health=g.health;arrows=g.arrows;
        }
        Entry(UUID id,int number,int role){
            person=id;name="#"+(number+1);post=-1;this.role=role;
            health=role==0?32:24;arrows=role==2?32:0;
        }
        boolean serving(){return fate==Fate.SERVING||fate==Fate.POSTED;}
        boolean fit(){return serving()&&Army.fit(role,health);}
        boolean fighting(){return fit()&&!resting;}
        boolean valid(){
            return person!=null&&name!=null&&name.length()<=64&&role>=0&&role<3&&group>=0&&group<=GROUPS&&
                arrows>=0&&arrows<=32&&fate!=null&&Float.isFinite(health)&&health>=0&&health<=32&&
                (health==0)==(fate==Fate.FALLEN);
        }
    }
    /** This quote never crosses the wire or survives a restart. The same
     * roster and store version must still be available on confirmation. */
    static final class Plan {
        Duty duty;
        Point from,to,via;
        List<UUID> people=List.of();
        UUID leader,actor;
        int turn,roster,relation,days,food,payload,watches,radius,threshold,opposition;
        long stock;
        boolean royal,station,attack;
        Result result=Result.READY;
        Plan reject(Result why){result=why;return this;}
        boolean matches(Plan p){
            return p!=null&&result==p.result&&duty==p.duty&&from.matches(p.from)&&to.matches(p.to)&&
                (via==null?p.via==null:via.matches(p.via))&&people.equals(p.people)&&Objects.equals(leader,p.leader)&&
                Objects.equals(actor,p.actor)&&turn==p.turn&&roster==p.roster&&relation==p.relation&&days==p.days&&
                stock==p.stock&&food==p.food&&payload==p.payload&&watches==p.watches&&radius==p.radius&&
                threshold==p.threshold&&opposition==p.opposition&&royal==p.royal&&station==p.station&&attack==p.attack;
        }
    }
    /** A march needs both horizontal and vertical progress. Stacked mine
     * depots are distinct stops even when the atlas draws one point. */
    private static int leg(int x,int y,int z,int tx,int ty,int tz){
        return Math.max(Survey.dist(x,z,tx,tz),Math.abs(y-ty));
    }
    static int travel(int distance){return (distance+SPEED-1)/SPEED;}
    static Stores warehouse(Expanse m,Point from){
        if(from.kind==Kind.DEPOT)return from.depot(m);
        if(from.kind==Kind.TOWN&&from.current(m))return m.stores(m.town(from.key));
        return m.realms[from.owner];
    }
    /** A grant or revocation can change the current supply office. Follow
     * the original reservation, not a new official's available balance. */
    private Stores reservedAt(Expanse m){
        if(held<=0)return null;
        var town=m.town(origin.district());
        if(town!=null&&town.local.reservedRations(ticket(),held))return town.local;
        var royal=m.realms[house];
        return royal.reservedRations(ticket(),held)?royal:null;
    }
    // Count actual soldiers, including those already en route. The standing
    // order does not issue a free second copy of an existing soldier.
    private static boolean roomForStation(Expanse m,Point point,int count,Expedition self){
        if(point.kind!=Kind.TOWN)return true;
        var realm=m.realms[0];
        if(realm.government==null)return true;
        var town=m.town(point.key);
        if(town==null)return false;
        for(var other:m.army.marches)
            if(other!=self&&other.house==0&&other.station&&other.stage!=Stage.HOMEBOUND&&other.stage!=Stage.CLOSED&&
               other.result!=Result.FALLBACK&&other.goal.kind==Kind.TOWN&&other.goal.key==point.key&&other.goal.current(m))
                count+=other.left();
        return count<=realm.garrisonLimit(town);
    }
    static Plan quote(Expanse m,UUID actor,Duty duty,Point from,Point to,Point via,List<Guard> selected,
                      int leaderPost,boolean royal,boolean station,boolean fight,int radius,int retreat,int payload,int opposition){
        var q=new Plan();q.actor=actor;q.duty=duty;q.from=from;q.to=to;q.via=via;q.turn=m.turn;q.roster=m.army.revision;
        q.royal=royal;q.station=station||duty==Duty.GARRISON;q.attack=fight;q.radius=radius;q.threshold=retreat;
        q.opposition=opposition;
        if(actor==null||duty==null||from==null||to==null||!from.current(m)||from.owner!=0||
            from.kind!=Kind.CAPITAL&&from.kind!=Kind.TOWN&&from.kind!=Kind.DEPOT||!to.current(m)||via!=null&&!via.current(m)||
            radius<3||radius>24||retreat<0||retreat>90||payload<0||payload>128||opposition<0||opposition>20)
            return q.reject(Result.INVALID);
        var stores=warehouse(m,from);q.stock=stores.revision();
        q.relation=m.revision(0,to.owner);
        q.watches=via==null?travel(from.distance(to)):travel(from.distance(via))+travel(via.distance(to));
        q.days=Math.max(1,(2*q.watches+DAY+DAY-1)/DAY);
        q.payload=duty==Duty.ESCORT?payload:0;
        q.people=selected.stream().map(g->g.person).distinct().toList();
        q.food=q.people.size()*q.days+q.payload;
        if((from.kind==Kind.DEPOT||to.kind==Kind.DEPOT)&&duty!=Duty.ESCORT)return q.reject(Result.INVALID);
        if((duty==Duty.SIEGE||duty==Duty.RAID)&&!fight)return q.reject(Result.RIGHTS);
        if(duty==Duty.SIEGE){
            if(to.kind==Kind.CAPITAL&&to.key==0)q.opposition=Integer.bitCount(m.rallyPosts(to.owner));
            if(to.owner<=0||to.kind!=Kind.CAPITAL&&to.kind!=Kind.STANDARD&&(to.kind!=Kind.TOWN||!m.besiegeable(m.town(to.key))))
                return q.reject(Result.PROTECTED);
            var pair=m.diplomacy.pair(0,to.owner);
            if(pair.pending!=null)return q.reject(Result.LETTER);
            if(pair.relation==Diplomacy.Relation.TRUCE)return q.reject(Result.TRUCE);
            if(pair.relation==Diplomacy.Relation.TRADE)return q.reject(Result.TRADE);
            if(!m.diplomacy.declared(to.owner))return q.reject(Result.DECLARE);
            if(to.kind!=Kind.TOWN?m.army.assaulting(to.key)!=null:m.contest(to.key)!=null||m.wars.size()>=2||m.army.targeted(to.key))return q.reject(Result.OCCUPIED);
        }else if(duty==Duty.RAID){
            if(to.kind!=Kind.CAMP||!m.foes(0,to.owner)||m.army.raiding(to.key))return q.reject(Result.INVALID);
        }else if(duty==Duty.ESCORT){
            if(to.kind!=Kind.SUPPLY&&to.kind!=Kind.DEPOT||q.payload==0)return q.reject(Result.INVALID);
            if(to.kind==Kind.DEPOT&&(from.kind!=Kind.DEPOT||to.address()==from.address()))return q.reject(Result.PICKUP);
            if(to.kind==Kind.DEPOT&&to.depot(m)!=stores&&to.depot(m).room(Warehouse.BREAD)==0)return q.reject(Result.FULL);
            if(from.kind==Kind.DEPOT&&stores.pendingAt(from.address()))return q.reject(Result.OCCUPIED);
        }else if(duty==Duty.WITHDRAW||to.owner!=0||to.kind==Kind.CAMP||to.kind==Kind.SUPPLY||
            (duty==Duty.RELIEF||duty==Duty.GARRISON)&&to.kind!=Kind.TOWN&&to.kind!=Kind.BARRACKS)
            return q.reject(Result.PROTECTED);
        if(via!=null&&(via.owner!=0||via.kind==Kind.SUPPLY||via.kind==Kind.DEPOT))return q.reject(Result.INVALID);
        if(q.station&&to.kind!=Kind.TOWN&&to.kind!=Kind.BARRACKS)return q.reject(Result.INVALID);
        if(selected.size()!=q.people.size()||selected.isEmpty())return q.reject(Result.NO_TROOPS);
        if(selected.size()>SIZE||m.army.marches.size()>=MAX_ACTIVE||
           q.station&&!roomForStation(m,to,selected.size(),null))return q.reject(Result.OVER_LIMIT);
        for(var g:selected){
            if(g!=m.army.roll.get(g.post)||g.detached()||!g.ready()||g.town()!=from.district())
                return q.reject(Result.OCCUPIED);
            if(g.post==leaderPost||leaderPost<0&&(q.leader==null||g.leader))q.leader=g.person;
        }
        if(q.leader==null)return q.reject(Result.NO_LEADER);
        if(from.available(m)<q.food)return q.reject(Result.NO_FOOD);
        return q;
    }
    int id,battle,house,turn,last,opened,finished,days,elapsed,watches,x,y,z,leader,threshold,radius,opposition;
    int initial,held,spent,handed,lost,returned,received,payload,completed,contact,starved,defence;
    int sent,due,sequence,arrival,observed=-1,absent,blocked;
    UUID actor;
    Duty duty;
    Stage stage=Stage.ASSEMBLY;
    Point origin,goal,via,diversion,change;
    Signal order;
    Result result=Result.READY;
    boolean personal,station,attack,passed,homeVia,relieved,relayed;
    transient boolean dockObserved,dockReached,dockBlocked,attended;
    List<Entry> members=new ArrayList<>();
    String ticket(){return "march-"+id;}
    boolean counter(){return house!=0;}
    boolean underway(){return stage!=Stage.CLOSED&&stage!=Stage.STATION;}
    int supply(){return initial+received-held-spent-handed-lost-returned;}
    int left(){int n=0;for(var row:members)if(row.serving())n++;return n;}
    int ready(){int n=0;for(var row:members)if(row.fighting())n++;return n;}
    int departed(){return members.size();}
    Entry person(UUID who){
        for(var row:members)if(row.person.equals(who))return row;
        return null;
    }
    static Expedition launch(Expanse m,Plan q){
        if(q==null||q.result!=Result.READY||m.turn!=q.turn||m.army.revision!=q.roster||
            !q.from.current(m)||!q.to.current(m)||q.relation!=m.revision(0,q.to.owner))return null;
        var depot=warehouse(m,q.from);
        if(q.stock!=depot.revision()||q.station&&!roomForStation(m,q.to,q.people.size(),null))return null;
        var a=m.army;
        var e=new Expedition();
        e.id=a.nextMarch;e.actor=q.actor;e.duty=q.duty;e.origin=q.from;e.goal=q.to;e.via=q.via;
        e.turn=e.last=m.turn;e.days=q.days;e.watches=q.watches;e.opposition=q.opposition;
        e.x=q.from.x;e.y=q.from.y;e.z=q.from.z;e.personal=q.royal;e.station=q.station;
        e.attack=q.attack;e.threshold=q.threshold;e.radius=q.radius;e.payload=q.payload;
        for(var uuid:q.people){
            var g=a.find(uuid);
            if(g==null||g.detached()||!g.ready())return null;
            if(uuid.equals(q.leader))e.leader=e.members.size();
            e.members.add(new Entry(g));
        }
        if(!depot.reserve(e.ticket(),q.food,0,0))return null;
        if(q.from.kind==Kind.DEPOT&&!depot.bind(e.ticket(),depot.warehouse.find(q.from.address()))){
            depot.release(e.ticket());return null;
        }
        e.initial=e.held=q.food;
        for(var row:e.members){var g=a.roll.get(row.post);g.mission=e.id;g.state=State.HEARD;g.retry=0;}
        a.marches.add(e);a.nextMarch++;a.revision++;a.refresh(m);
        return e;
    }
    private Guard guard(Expanse m,Entry entry){
        var g=m.army.roll.get(entry.post);
        return g!=null&&g.person.equals(entry.person)&&g.mission==id?g:null;
    }
    boolean depart(Expanse m){
        if(stage!=Stage.ASSEMBLY||held<=0||!origin.current(m)||dockBlocked||dockObserved&&!dockReached)return false;
        var store=reservedAt(m);
        if(store==null){withdraw(m,Result.UNSUPPLIED);return false;}
        if(!store.collect(ticket(),"点兵领粮")){result=Result.BLOCKED;return false;}
        opened=m.turn;held=0;stage=Stage.OUTBOUND;result=Result.READY;return true;
    }
    private void retire(Expanse m,Entry entry,Fate fate){
        var g=guard(m,entry);
        entry.confirmed=m.turn;entry.fate=fate;
        if(g==null)return;
        if(fate==Fate.FALLEN){
            m.army.dismiss(g);return;
        }
        g.order=null;g.retry=0;
        if(fate==Fate.RETURNED){
            g.mission=0;
            if(entry.injured)g.restUntil=m.turn+DAY;
            g.state=Army.fit(g.role,g.health)&&!entry.injured?State.READY:State.WOUNDED;
        }else if(fate==Fate.POSTED)g.state=State.ARRIVED;
    }
    void kill(Expanse m,UUID who,boolean witnessed){
        var entry=person(who);
        if(entry==null||!entry.serving())return;
        int slot=members.indexOf(entry);
        // Crates are shared out among living carriers. Pooled daily rations
        // stay with the column, and the last casualty loses the remaining pack.
        if(stage!=Stage.ASSEMBLY&&payload>0){
            int share=Math.min(supply(),(payload+left()-1)/left());
            payload-=share;lost+=share;
        }
        entry.health=0;
        var b=m.battle(battle);
        if(b!=null)m.casualty(b,0,slot);
        else{
            var defence=defending(m);
            int seat=defender(defence,who);
            if(seat>=0)m.casualty(defence,1,seat);
            else Expanse.debit(m.realms[house],1);
        }
        if(!witnessed&&!counter())m.army.effect(who,0,0,entry.post);
        retire(m,entry,Fate.FALLEN);
        if(slot==leader)successor(m);
        m.army.revision++;
        if(left()==0)withdraw(m,Result.DEFEAT);
    }
    private boolean successor(Expanse m){
        if(members.get(leader).fit())return true;
        for(int i=0;i<members.size();i++)if(members.get(i).fit()){
            leader=i;relieved=true;sequence++;return true;
        }
        if(stage!=Stage.HOMEBOUND&&stage!=Stage.CLOSED)withdraw(m,Result.WOUNDED);
        return false;
    }

    void sync(Expanse m,Guard g){
        var row=person(g.person);if(row==null||!row.serving())return;
        if(g.health<row.health||!Army.fit(g.role,g.health))row.injured=true;
        row.health=g.health;row.arrows=g.arrows;
        g.seen=m.turn+1;observed=m.turn+1;
        if(row==members.get(leader)){x=g.x;y=g.y;z=g.z;}
        var b=m.battle(battle);
        if(b!=null)b.vitality[members.indexOf(row)]=row.health;
        else if((b=defending(m))!=null){
            int seat=defender(b,g.person);
            if(seat>=0){
                b.vitality[b.seat(1,seat)]=row.health;
                b.lastWitness=m.turn+1;
            }
        }
    }
    private Battle defending(Expanse m){
        if(stage!=Stage.STATION||house!=0||goal.kind!=Kind.TOWN||result==Result.FALLBACK)return null;
        var battle=m.contest(goal.key);
        return battle!=null&&battle.defender==0&&battle.marchId!=0?battle:null;
    }
    private static int defender(Battle b,UUID who){
        if(b!=null)for(int i=0;i<b.posts;i++)if(who.equals(b.people[b.seat(1,i)]))return i;
        return -1;
    }
    private void leaveGarrison(Expanse m){
        var b=defending(m);
        if(b==null)return;
        // No foreign battle projection uses these seats. Compact the living
        // departures only, preserving all previously charged casualties.
        int kept=0,mask=0;
        for(int i=0;i<b.local;i++){
            int old=b.seat(1,i);
            boolean dead=!b.alive(1,i);
            if(!dead&&person(b.people[old])!=null)continue;
            int to=b.seat(1,kept);
            if(dead)mask|=1<<kept;
            b.people[to]=b.people[old];b.vitality[to]=b.vitality[old];
            if(b.lastAt!=null)b.lastAt[to]=b.lastAt[old];
            kept++;
        }
        for(int i=kept;i<b.local;i++){
            int slot=b.seat(1,i);
            b.people[slot]=null;b.vitality[slot]=0;
            if(b.lastAt!=null)b.lastAt[slot]=0;
        }
        b.local=b.posts=kept;b.deadMask[1]=mask;
    }
    boolean signal(Expanse m,Signal next,Point point,boolean local){
        if(next==null||counter()||stage==Stage.CLOSED||stage==Stage.HOMEBOUND||
            order==Signal.RECALL||next!=Signal.RECALL&&stage==Stage.STATION)return false;
        if(next==Signal.LEAD&&!local)return false;
        if(next==Signal.DIVERT&&(point==null||!point.current(m)||point.owner!=0||point.kind==Kind.SUPPLY||point.kind==Kind.DEPOT||
            stage!=Stage.OUTBOUND||travel(point.distance(x,y,z))+travel(point.distance(goal))+
                travel(goal.distance(origin))>supply()*DAY/Math.max(1,left())))return false;
        sent=m.turn;due=m.turn+(local||stage==Stage.ASSEMBLY?0:Math.max(1,Survey.dist(x,z,origin.x,origin.z)/1200));
        order=next;change=point;sequence++;
        if(due<=m.turn)deliver(m);
        return true;
    }
    private void deliver(Expanse m){
        if(order==null||due>m.turn)return;
        var intent=order;order=null;
        if(intent==Signal.RECALL){withdraw(m,stage==Stage.ASSEMBLY?Result.CANCELED:Result.RECALL);return;}
        if(intent==Signal.DIVERT&&stage==Stage.OUTBOUND&&change!=null&&change.current(m)){
            diversion=change;change=null;blocked=0;
        }
        if(intent==Signal.LEAD||intent==Signal.DELEGATE){
            personal=intent==Signal.LEAD;absent=0;attended=personal;
            clearLocal(m);
        }
    }
    private void clearLocal(Expanse m){
        for(var e:members){
            var g=guard(m,e);if(g!=null){g.order=null;g.retry=0;}
        }
        m.army.revision++;
    }
    private void detachBattle(Expanse m){
        var b=m.battle(battle);
        if(b!=null&&b.marchId==id)m.wars.remove(b);
    }
    void withdraw(Expanse m,Result reason){
        if(stage==Stage.CLOSED||stage==Stage.HOMEBOUND)return;
        leaveGarrison(m);
        order=null;change=diversion=null;personal=false;
        clearLocal(m);result=reason;detachBattle(m);
        if(held>0){
            var depot=reservedAt(m);
            if(depot==null){
                // A forced withdrawal can legitimately revoke the ticket
                // before this desk runs. The column never possessed that food.
                initial-=held;result=Result.UNSUPPLIED;
            }else{
                if(!depot.release(ticket())){result=Result.UNCONFIRMED;return;}
                returned+=held;
            }
            held=0;
        }
        boolean inCamp=stage==Stage.ASSEMBLY;
        stage=Stage.HOMEBOUND;homeVia=via!=null&&passed;
        for(var row:members)if(row.fate==Fate.POSTED)row.fate=Fate.SERVING;
        if(left()==0){lost+=supply();payload=0;close(m);return;}
        if(inCamp){
            for(var row:members)if(row.serving())retire(m,row,Fate.RETURNED);
            close(m);
        }
    }
    private void close(Expanse m){
        if(stage==Stage.CLOSED)return;
        int loose=supply();
        if(loose>0)returned+=warehouse(m,origin).accept(1,loose,"军需归仓 #"+id);
        if(supply()>0){result=Result.FULL;return;}
        if(held!=0||left()!=0)return;
        finished=m.turn;stage=Stage.CLOSED;
        m.army.revision++;
    }
    private void post(Expanse m){
        if(ready()==0){withdraw(m,Result.WOUNDED);return;}
        if(!counter()&&result!=Result.FALLBACK&&!roomForStation(m,goal,left(),this)){
            withdraw(m,Result.OVER_LIMIT);return;
        }
        stage=Stage.STATION;personal=false;
        for(var row:members)if(row.serving())retire(m,row,Fate.POSTED);
        clearLocal(m);
    }
    private void feed(Expanse m){
        if(elapsed<=0||elapsed%DAY!=0)return;
        int hungry=0;
        for(var e:members)if(e.serving()){
            if(supply()<=payload){hungry++;continue;}
            spent++;
            if(!counter())m.army.effect(e.person,e.health,1,e.post);
        }
        if(hungry>0){
            starved++;
            if(stage==Stage.OUTBOUND||stage==Stage.CONTACT)withdraw(m,Result.UNSUPPLIED);
            else if(stage==Stage.STATION&&result!=Result.FALLBACK)result=Result.NEED_SUPPLY;
        }
    }
    Point next(Expanse m){
        if(stage==Stage.STATION&&result==Result.FALLBACK)return origin;
        if(stage==Stage.ASSEMBLY)return origin;
        if(stage==Stage.HOMEBOUND)return homeVia?via:origin;
        if(stage==Stage.OUTBOUND){
            if(diversion!=null)return diversion;
            if(!passed&&via!=null)return via;
            if(goal.kind==Kind.SUPPLY){
                var target=m.army.mission(goal.key);
                if(target!=null)return new Point(Kind.SUPPLY,target.id,0,0,target.x,target.y,target.z,goal.name);
            }
        }
        return goal;
    }
    boolean returningToPost(){
        return stage==Stage.HOMEBOUND&&!homeVia&&result!=Result.FALLBACK&&(origin.kind!=Kind.DEPOT||supply()==0);
    }
    Point dock(Expanse m){
        if(returningToPost())return null;
        var point=next(m);
        return point.kind==Kind.DEPOT?point:null;
    }
    private int pace(Guard g){
        int speed=Army.fit(g.role,g.health)?SPEED:SPEED/2;
        if(g.state==State.TIRED)return 0;
        if(starved>0||g.state==State.HUNGRY)speed/=2;
        return speed;
    }
    /** No body that owned part of this interval also gets a remote leg.
     * A column can wait for its last, physically blocked member. */
    private boolean march(Expanse m,Point destination){
        int reached=0;
        boolean handoff=destination.kind==Kind.DEPOT&&!returningToPost();
        if(handoff&&dockBlocked){result=Result.BLOCKED;return false;}
        for(var e:members)if(e.serving()){
            var g=guard(m,e);
            if(g==null){result=Result.UNCONFIRMED;continue;}
            boolean house=returningToPost()&&origin.current(m);
            int tx=house?g.homeX:destination.x,tz=house?g.homeZ:destination.z,ty=house?g.homeY:destination.y;
            int dist=leg(g.x,g.y,g.z,tx,ty,tz);
            if(g.seen<m.turn&&dist>0){
                int step=pace(g);
                if(g.edge>0)step=Math.min(step,g.edge);
                if(personal&&stage==Stage.OUTBOUND){
                    // Stragglers follow the last known captain, never the
                    // king's teleport destination or an unseen future leg.
                    tx=x;ty=y;tz=z;
                    dist=leg(g.x,g.y,g.z,tx,ty,tz);
                    step=Math.min(step,Math.max(0,dist-60));
                }
                if(handoff&&dockObserved)step=Math.min(step,Math.max(0,dist-32));
                double part=Math.min(1,step/(double)Math.max(1,dist));
                g.x+=(int)Math.round((tx-g.x)*part);g.z+=(int)Math.round((tz-g.z)*part);
                g.y+=(int)Math.round((ty-g.y)*part);
                dist=personal&&stage==Stage.OUTBOUND?destination.distance(g.x,g.y,g.z):leg(g.x,g.y,g.z,tx,ty,tz);
                if(g.state!=State.TIRED&&g.state!=State.HUNGRY)g.state=State.MARCHING;
            }
            if(e==members.get(leader)){x=g.x;y=g.y;z=g.z;}
            if(dist<=(g.seen>=m.turn?9:0)&&(!handoff||Math.abs(g.y-ty)<=4))reached++;
        }
        return reached==left()&&(!handoff||!dockObserved||dockReached);
    }
    // Only a returning force can recognise a recaptured palace. Old quotes,
    // uncollected provisions and outbound attacks keep their original seal.
    private static Point homeSeat(Expanse m,Point at){
        if(at==null||at.kind!=Kind.CAPITAL||!at.valid(m)||!m.controlsHome(at.owner))return at;
        int now=m.realms[at.owner].sovereigntyRevision;
        return at.seal==now?at:new Point(at.kind,at.key,at.owner,now,at.x,at.y,at.z,at.name);
    }
    private void home(Expanse m){
        if(left()==0){close(m);return;}
        origin=homeSeat(m,origin);
        m.army.capital=homeSeat(m,m.army.capital);
        if(!origin.current(m)){
            if(origin.kind==Kind.DEPOT&&origin.key==0){
                // The former capital cannot take delivery behind enemy lines.
                // Divert to an intact branch or keep the convoy's own cargo.
                var bay=m.realms[0].warehouse.primary();
                if(bay!=null)origin=new Point(Kind.DEPOT,0,0,0,Warehouse.px(bay.at),Warehouse.py(bay.at),
                    Warehouse.pz(bay.at),origin.name);
                else if(m.army.capital!=null&&m.army.capital.current(m))origin=m.army.capital;
                else{result=Result.UNCONFIRMED;return;}
                homeVia=false;result=Result.CHANGED;
            }else if(origin.kind==Kind.TOWN||origin.kind==Kind.DEPOT){
                // Use the known royal seat, never invent another company.
                Point seat=m.army.capital;
                if(seat==null||!seat.current(m)){result=Result.UNCONFIRMED;return;}
                origin=seat;homeVia=false;result=Result.FALLBACK;
            }else{result=Result.UNCONFIRMED;return;}
        }
        var point=next(m);
        if(!march(m,point))return;
        if(homeVia){homeVia=false;return;}
        if(result==Result.FALLBACK){post(m);return;}
        if(origin.kind==Kind.DEPOT&&supply()>0){
            returned+=origin.unload(m,supply(),"运粮队归仓 #"+id);
            payload=Math.min(payload,supply());
            if(supply()>0)result=Result.FULL;
            return;
        }
        for(var e:members)if(e.serving())retire(m,e,Fate.RETURNED);
        close(m);
    }
    private void arrive(Expanse m){
        if(diversion!=null){diversion=null;return;}
        if(via!=null&&!passed){passed=true;return;}
        arrival=m.turn;stage=Stage.CONTACT;result=Result.ARRIVED;
        if(duty==Duty.ESCORT){
            if(goal.kind==Kind.DEPOT){
                int received=goal.unload(m,Math.min(payload,supply()),"护粮入仓 #"+id);
                handed+=received;payload-=received;
                withdraw(m,payload>0?received>0?Result.PARTIAL:Result.FULL:lost>0?Result.INTERCEPTED:Result.DELIVERED);
                return;
            }
            var target=m.army.mission(goal.key);
            if(target==null||target.stage==Stage.HOMEBOUND||target.stage==Stage.CLOSED||
                Survey.dist(x,z,target.x,target.z)>12){withdraw(m,Result.CHANGED);return;}
            int crates=Math.min(payload,supply());
            target.received+=crates;handed+=crates;payload=0;
            if(crates>0&&target.result==Result.NEED_SUPPLY)target.result=Result.ESCORTED;
            withdraw(m,lost>0?Result.INTERCEPTED:crates>0?Result.ESCORTED:Result.UNSUPPLIED);return;
        }
        if(duty==Duty.GARRISON){result=Result.GRANTED;post(m);return;}
        if(duty==Duty.SIEGE&&goal.kind==Kind.TOWN){
            if(m.contest(goal.key)!=null||m.wars.size()>=2){withdraw(m,Result.OCCUPIED);return;}
            var t=m.town(goal.key);
            var b=new Battle();b.id=m.nextWar++;b.marchId=id;b.attacker=0;b.defender=t.occupier;b.destination=t.id;
            b.x=origin.x;b.z=origin.z;b.start=m.turn-1;b.arrival=m.turn;b.finish=m.turn+DAY;
            b.force=members.size();b.local=m.realms[b.defender].defenders(t);
            b.people=new UUID[32];b.lastAt=new long[32];
            for(int i=0;i<members.size();i++){
                var e=members.get(i);b.people[i]=e.person;b.vitality[i]=e.health;
                if(!e.serving())b.loss(0,i);
            }
            b.chargedA=b.gone;b.provisions=initial;
            battle=b.id;m.wars.add(b);m.fought++;m.diplomacy.campaign(0,t.occupier);
            m.note(0,b.defender,3,t,m.banner(0)+"抵达"+t.name+"，围城 #"+b.id);
        }
    }

    private static void hitDefender(Expanse m,UUID who,float hp){
        var g=m.army.find(who);
        if(g==null)return;
        var service=m.army.mission(g.mission);
        if(hp==0){
            if(service!=null)service.kill(m,who,false);
            else{m.army.effect(who,0,0,g.post);m.army.dismiss(g);}
            return;
        }
        if(service!=null){
            var row=service.person(who);row.health=hp;row.injured=true;
        }
        g.health=hp;m.army.effect(who,hp,0,g.post);
    }
    private void fight(Expanse m,Battle b){
        if(observed>=m.turn||b!=null&&b.lastWitness>=m.turn||fightingAtFlag(m))return;
        if(duty==Duty.SIEGE&&goal.kind==Kind.CAPITAL&&goal.key==0)
            opposition=Integer.bitCount(m.rallyPosts(goal.owner));
        int enemy=b==null?opposition:b.remaining(1);
        if(enemy<=0||ready()==0)return;
        int power=0;
        for(var row:members)if(row.fighting()){
            int strike=row.role==2&&row.arrows==0?1:row.role==0?4:3;
            if(row.role==2&&row.arrows>0){
                row.arrows--;
                var shooter=guard(m,row);if(shooter!=null)shooter.arrows=row.arrows;
            }
            power+=strike;
        }
        power=Math.round(m.realms[house].military(power));
        if(b==null){
            defence+=power;
            while(opposition>0&&defence>=24){
                defence-=24;opposition--;
                if(duty==Duty.SIEGE&&goal.kind==Kind.CAPITAL){
                    for(int i=0;i<20;i++)if(m.losePost(goal.owner,goal.key*20+i))break;
                }
            }
        }else{
            int i=0;while(i<b.local&&!b.alive(1,i))i++;
            if(i<b.local){
                int index=b.seat(1,i);
                float hp=b.vitality[index]>0?b.vitality[index]:i==0?32:24;
                hp-=power;
                if(hp<=0){
                    m.casualty(b,1,i);
                    if(b.defender==0&&b.people[index]!=null)hitDefender(m,b.people[index],0);
                }else{
                    b.vitality[index]=hp;
                    if(b.defender==0&&b.people[index]!=null)hitDefender(m,b.people[index],hp);
                }
            }
        }
        // Only the current field round can inflict this wound. No end-of-
        // battle casualty roll is stacked on witnessed or remote injuries.
        int start=Math.floorMod(contact+id,members.size());
        for(int i=0;i<members.size();i++){
            int index=(i+start)%members.size();
            var row=members.get(index);
            if(!row.serving())continue;
            int incoming=enemy*2;
            if(goal.owner>=0&&goal.owner<8)incoming=Math.round(m.realms[goal.owner].military(incoming));
            row.health=Math.max(0,row.health-Math.max(1,incoming-(row.role==0?3:row.role==1?2:0)));
            row.injured=true;
            if(row.health==0){kill(m,row.person,false);break;}
            if(b!=null)b.vitality[index]=row.health;
            var g=guard(m,row);
            if(g!=null){g.health=row.health;m.army.effect(g.person,g.health,0,g.post);}
            break;
        }
    }
    // Both a witnessed occupation and its remote counterpart close the same
    // battle and move the same members into the destination garrison.
    void claimTown(Expanse m,Expanse.Town t){
        detachBattle(m);m.occupy(t,house);
        t.paint=-2;t.order=Math.min(42,t.order);t.peace=m.turn+39;t.progress=0;
        m.taken++;m.army.captured.add(t.id);result=Result.VICTORY;
        m.note(house,goal.owner,3,t,t.name+"易帜，"+m.banner(house)+"接防");
        goal=new Point(Kind.TOWN,t.id,house,t.seal,goal.x,goal.y,goal.z,t.name);
        if(counter())station=true;
        if(station)post(m);else withdraw(m,result);
    }
    private boolean fightingAtFlag(Expanse m){
        return duty==Duty.SIEGE&&m.atStandard(goal.kind==Kind.TOWN?Justice.FRONTIER+goal.key:goal.key);
    }
    private void contact(Expanse m){
        contact++;
        if(duty==Duty.SIEGE||duty==Duty.RAID){
            var b=m.battle(battle);
            if(duty==Duty.SIEGE&&goal.kind==Kind.TOWN&&(b==null||b.marchId!=id)){withdraw(m,Result.CHANGED);return;}
            if(duty==Duty.RAID&&opposition>0&&!attack){withdraw(m,Result.BLOCKED);return;}
            fight(m,b);
            if(stage!=Stage.CONTACT)return;
            int remaining=b==null?opposition:b.remaining(1);
            if(ready()==0||ready()*100<members.size()*threshold){withdraw(m,Result.DEFEAT);return;}
            if(fightingAtFlag(m)){
                if(contact>=DAY)withdraw(m,Result.DEFEAT);
                return;
            }
            if(remaining==0&&contact>=3){
                if(duty==Duty.SIEGE&&goal.kind==Kind.CAPITAL){
                    if(!goal.current(m)||!m.diplomacy.declared(goal.owner)){withdraw(m,Result.CHANGED);return;}
                    withdraw(m,Result.VICTORY);
                    m.captureCapital(goal.owner);
                    return;
                }
                if(duty==Duty.SIEGE&&goal.kind==Kind.STANDARD){
                    if(!goal.current(m)||!m.militaryTitle(goal.key,goal.owner,house))withdraw(m,Result.CHANGED);
                    else{
                        if(stage==Stage.CONTACT)withdraw(m,Result.VICTORY);
                        m.announcements.add(new Bulletin(m.ownerOf(goal.key),StatusNote.Code.BANNER_CAPTURED,goal.key,""));
                    }
                    return;
                }
                if(b==null){
                    if(!m.army.cleared.add(goal.key)){withdraw(m,Result.CHANGED);return;}
                    result=Result.RAIDED;
                    m.note(0,-1,3,null,goal.name+"讨伐完成，敌营解除");
                }else{
                    var t=m.town(goal.key);
                    if(!goal.current(m)||!m.diplomacy.declared(house+goal.owner)){withdraw(m,Result.CHANGED);return;}
                    claimTown(m,t);return;
                }
                if(station)post(m);else withdraw(m,result);
                return;
            }
            if(contact>=DAY)withdraw(m,Result.DEFEAT);
            return;
        }
        if(duty==Duty.RELIEF&&goal.kind==Kind.TOWN){
            var contest=m.contest(goal.key);
            if(contest!=null&&contest.defender==0){
                if(observed<m.turn&&contest.lastWitness<m.turn&&contest.remaining(0)>0){
                    int i=0;while(i<contest.force&&!contest.alive(0,i))i++;
                    if(i<contest.force){
                        int n=contest.seat(0,i);
                        float hp=contest.vitality[n]>0?contest.vitality[n]:24;
                        hp-=Math.max(1,m.realms[house].military(ready()*2));
                        if(hp<=0)m.casualty(contest,0,i);else contest.vitality[n]=hp;
                    }
                }
                if(contact<DAY)return;
                withdraw(m,Result.BLOCKED);return;
            }
            result=Result.RESCUE;
        }
        if(contact>=DAY){
            completed=m.turn;
            if(station)post(m);else withdraw(m,result);
        }
    }
    private boolean stopped(Expanse m){
        boolean obstruction=dockBlocked;
        for(var row:members)if(row.serving()){
            var g=guard(m,row);
            if(g!=null&&g.state==State.BLOCKED&&g.seen>=m.turn){obstruction=true;break;}
        }
        if(!obstruction){blocked=0;return false;}
        result=Result.BLOCKED;
        // A delegated captain can wait for a gate to open but not abandon
        // the same men at a blocked road indefinitely.
        if(!personal&&++blocked>=3)withdraw(m,Result.BLOCKED);
        return true;
    }
    private void tick(Expanse m,boolean allowed){
        if(last>=m.turn||stage==Stage.CLOSED)return;
        last=m.turn;
        if(stage==Stage.STATION){
            if(result!=Result.FALLBACK&&!goal.current(m))withdraw(m,Result.CHANGED);
            else{
                deliver(m);
                if(stage==Stage.STATION){elapsed++;feed(m);}
            }
            return;
        }
        if(!allowed&&stage!=Stage.HOMEBOUND)withdraw(m,Result.PEACE);
        if(stage!=Stage.HOMEBOUND&&stage!=Stage.CLOSED&&(!goal.current(m)||
            duty==Duty.SIEGE&&!m.diplomacy.declared(house+goal.owner)))withdraw(m,Result.CHANGED);
        deliver(m);
        if(stage==Stage.CLOSED)return;
        if(stage==Stage.ASSEMBLY){
            if(reservedAt(m)==null){withdraw(m,Result.UNSUPPLIED);return;}
            if(!origin.current(m)){withdraw(m,Result.CHANGED);return;}
        }else if(left()>0){elapsed++;feed(m);}
        if(!successor(m)&&stage!=Stage.HOMEBOUND)return;
        if(counter()){counterStep(m);return;}
        if(stage==Stage.HOMEBOUND){home(m);return;}
        if(personal){
            if(attended)absent=0;
            else if(++absent<2){result=Result.WAIT;return;}
            else{
                personal=false;absent=0;relayed=true;sequence++;
                clearLocal(m);
            }
        }
        if((stage==Stage.ASSEMBLY||stage==Stage.OUTBOUND)&&stopped(m))return;
        if(stage==Stage.ASSEMBLY){
            if(march(m,origin))depart(m);
            else if(result!=Result.BLOCKED)result=Result.WAIT;
            return;
        }
        if(stage==Stage.OUTBOUND){
            if(members.stream().anyMatch(row->row.serving()&&!row.fit())){withdraw(m,Result.CARE);return;}
            if(ready()==0){result=Result.RESTING;return;}
            if(!next(m).current(m)){withdraw(m,Result.CHANGED);return;}
            if(result==Result.WAIT||result==Result.RESTING||result==Result.BLOCKED)result=Result.READY;
            if(!personal&&ready()*100<members.size()*threshold){withdraw(m,Result.DEFEAT);return;}
            int home=travel(origin.distance(x,y,z));
            if((supply()-payload)*DAY<left()*(home+elapsed%DAY+DAY))result=Result.NEED_SUPPLY;
            if(march(m,next(m)))arrive(m);
        }else if(stage==Stage.CONTACT)contact(m);
    }
    /** NPCs have the old economic levy seats. Convert the actual mustered
     * people and paid packet into one manifest without charging it again. */
    static void retaliation(Expanse m,Battle b,Town t){
        var e=new Expedition();var army=m.army;
        e.id=army.nextMarch++;e.house=b.attacker;e.battle=b.id;e.turn=e.last=e.opened=m.turn;e.duty=Duty.SIEGE;
        e.origin=new Point(Kind.CAPITAL,m.capital(e.house),e.house,m.realms[e.house].sovereigntyRevision,b.x,64,b.z,m.banner(b.attacker));
        e.goal=new Point(Kind.TOWN,t.id,t.occupier,t.seal,t.x,t.surveyed?t.base+1:t.y+1,t.z,t.name);
        e.x=b.x;e.z=b.z;e.y=64;e.attack=true;e.radius=12;e.threshold=25;
        e.stage=Stage.OUTBOUND;e.watches=b.arrival-b.start;e.initial=20;
        b.marchId=e.id;b.people=new UUID[32];b.lastAt=new long[32];
        for(int i=0;i<b.force;i++){
            int role=i==0?0:1+(i-1)%2;
            UUID id=new UUID(((long)b.id<<32)|b.attacker,0x436f756e74657200L+i);
            b.people[i]=id;b.vitality[i]=role==0?32:24;
            e.members.add(new Entry(id,i,role));
        }
        int n=0;
        for(int i=0;i<5;i++){
            var g=army.roll.get(Army.townPost(t.id,i));
            if(g==null||g.detached()||!g.ready()||t.detached()&&i==t.service.post)continue;
            int seat=b.seat(1,n++);
            b.people[seat]=g.person;b.vitality[seat]=g.health;
        }
        for(var unit:army.marches)if(unit.stage==Stage.STATION&&unit.house==0&&unit.goal.kind==Kind.TOWN&&
            unit.goal.key==t.id&&unit.goal.current(m)&&unit.result!=Result.FALLBACK){
            for(var row:unit.members)if(row.fighting()&&n<15){
                int seat=b.seat(1,n++);
                b.people[seat]=row.person;b.vitality[seat]=row.health;
            }
        }
        b.posts=b.local=n;
        army.marches.add(e);
    }
    private void counterStep(Expanse m){
        if(stage==Stage.HOMEBOUND){
            int dist=Survey.dist(x,z,origin.x,origin.z);
            if(dist>380){
                x+=(int)Math.round(380.0*(origin.x-x)/dist);z+=(int)Math.round(380.0*(origin.z-z)/dist);
                return;
            }
            x=origin.x;z=origin.z;
            for(var row:members)if(row.serving())retire(m,row,Fate.RETURNED);
            close(m);return;
        }
        var b=m.battle(battle);
        if(b==null){withdraw(m,Result.CHANGED);return;}
        for(int i=0;i<members.size();i++){
            var row=members.get(i);
            if(!b.alive(0,i)&&row.serving()){row.health=0;retire(m,row,Fate.FALLEN);}
            else if(row.serving()&&b.vitality[i]>0){row.health=b.vitality[i];if(row.health<24)row.injured=true;}
        }
        if(left()==0){withdraw(m,Result.DEFEAT);return;}
        if(stage==Stage.OUTBOUND){
            x=b.march(m.turn,origin.x,goal.x);z=b.march(m.turn,origin.z,goal.z);
            if(m.turn>=b.arrival){stage=Stage.CONTACT;arrival=m.turn;}
        }else if(stage==Stage.CONTACT)contact(m);
    }
    static void advance(Expanse m,boolean allowed){
        var a=m.army;
        if(a.marches.isEmpty()){if(!a.roll.isEmpty())a.refresh(m);return;}
        for(var e:List.copyOf(a.marches))e.tick(m,allowed);
        prune(m);
    }
    static void prune(Expanse m){
        var a=m.army;
        for(var it=a.marches.iterator();it.hasNext();){
            var e=it.next();if(e.stage!=Stage.CLOSED)continue;
            it.remove();a.reports.add(e);
            if(a.reports.size()>REPORTS)a.reports.remove(0);
        }
        a.refresh(m);
    }
    void validate(Expanse m,Set<UUID> active,boolean report){
        if(opposition<0||opposition>20||id<=0||id>=m.army.nextMarch||battle<0||turn<0||turn>last||last>m.turn||house<0||house>=8||
            !counter()&&actor==null||duty==null||stage==null||result==null||origin==null||goal==null||
            !origin.valid(m)||!goal.valid(m)||via!=null&&!via.valid(m)||diversion!=null&&!diversion.valid(m)||
            change!=null&&!change.valid(m)||report&&stage!=Stage.CLOSED||initial<0||held<0||spent<0||
            received<0||lost<0||handed<0||returned<0||supply()<0||stage==Stage.CLOSED&&(supply()!=0||held!=0||left()!=0)||
            (long)initial+received!=(long)held+spent+handed+lost+returned+supply()||
            duty==Duty.SIEGE&&goal.kind!=Kind.TOWN&&goal.kind!=Kind.CAPITAL&&goal.kind!=Kind.STANDARD||duty==Duty.RAID&&goal.kind!=Kind.CAMP||
            duty==Duty.ESCORT&&goal.kind!=Kind.SUPPLY&&goal.kind!=Kind.DEPOT||
            (origin.kind==Kind.DEPOT||goal.kind==Kind.DEPOT)&&duty!=Duty.ESCORT||
            payload<0||payload>128||blocked<0||duty==Duty.SIEGE&&goal.kind==Kind.TOWN&&stage==Stage.CONTACT&&
                (m.battle(battle)==null||m.battle(battle).marchId!=id)||
            stage==Stage.ASSEMBLY&&(held!=initial||held<=0)||
            stage!=Stage.ASSEMBLY&&held!=0||
            members==null||members.isEmpty()||members.size()>SIZE||leader<0||leader>=members.size()||
            radius<3||radius>24||threshold<0||threshold>90||sent<0||due<sent||order!=null&&sequence<=0)
            throw new IllegalStateException("Invalid expedition "+id);
        var unique=new HashSet<UUID>();
        for(var row:members){
            if(row==null||!row.valid()||!unique.add(row.person)||row.serving()&&(!active.add(row.person)||
                !counter()&&guard(m,row)==null))throw new IllegalStateException("Conflicting expedition seat "+id);
        }
    }
}
