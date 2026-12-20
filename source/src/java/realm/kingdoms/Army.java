package realm.kingdoms;

import java.util.*;

/** One service record per standing post, not a second population. A command
 * belongs to a person. The next occupant never inherits it, even on reload. */
public final class Army {
    public static final int GROUPS=8, RANGE=48, WATCH_RADIUS=12;
    public enum Task { FOLLOW, HOLD, MOVE, ATTACK, PROTECT, FORM, ENGAGE, RETREAT, RELEASE }
    public enum State {
        READY, HEARD, MARCHING, ARRIVED, BLOCKED, TIRED, WOUNDED, OUTSIDE, LAWFUL, SUMMONED,
        LOST, INVALID, UNSAFE, CHANGED, REMOTE, ENGAGED, RETURNING, RESERVE, AWAY, DEAD, HUNGRY,
        STALE, DENIED, BUSY
    }
    static final class Order {
        long number;
        UUID issuer,target;
        Task task;
        int x,y,z,facing,radius,index;
        long issued;
        boolean valid(long next){
            return issuer!=null&&number>0&&number<next&&task!=null&&issued>=0&&index>=0&&index<256&&
                facing>=0&&facing<4&&radius>=3&&radius<=24&&
                (task!=Task.ATTACK&&task!=Task.PROTECT&&task!=Task.FOLLOW||target!=null);
        }
    }
    static final class Guard {
        UUID person;
        String name="";
        int post,role,group,homeX,homeY,homeZ,x,y,z,arrows;
        long patrol;
        int seen=-1,restUntil;
        float health;
        int mission;
        boolean leader;
        Order order;
        State state=State.READY;
        long receipt;
        transient long retry,checked;
        transient State reported;
        transient Order route;
        transient int stalls;
        boolean detached(){return order!=null||mission!=0;}
        int town(){return post>=2000?(post-2000)/8:0;}
        boolean atPost(){return (long)(x-homeX)*(x-homeX)+(long)(z-homeZ)*(z-homeZ)<=24*24;}
        boolean ready(){return health>8&&state!=State.WOUNDED&&state!=State.TIRED&&state!=State.HUNGRY;}
        boolean valid(Expanse sim,long serial){
            return person!=null&&name!=null&&name.length()<=64&&post>=0&&(post<10||
                post>=2008&&post<2008+8*Expanse.LIMIT&&post%8<5&&sim.town(town())!=null)&&
                role>=0&&role<=2&&group>=0&&group<=GROUPS&&(!leader||group>0)&&
                Float.isFinite(health)&&health>0&&health<=32&&arrows>=0&&arrows<=32&&
                mission>=0&&state!=null&&receipt>=0&&receipt<serial&&(order==null||order.valid(serial)&&receipt==order.number);
        }
    }
    static final class Company {
        long assembly,defence;
        boolean hasAssembly,hasDefence;
    }
    int version=1,revision;
    long next=1;
    final Map<Integer,Guard> roll=new LinkedHashMap<>();
    final Company[] companies=new Company[GROUPS];
    int nextMarch=1;
    Expedition.Point capital;
    final List<Expedition> marches=new ArrayList<>(),reports=new ArrayList<>();
    final Set<Integer> cleared=new LinkedHashSet<>(),captured=new LinkedHashSet<>();
    static final class Effect {
        long receipt;
        int meals,post;
        float health;
    }
    final Map<UUID,Effect> pending=new LinkedHashMap<>();
    void effect(UUID who,float health,int meals,int post){
        var e=pending.computeIfAbsent(who,k->new Effect());
        e.health=health;e.meals+=meals;e.post=post;e.receipt=next++;
    }
    Expedition mission(int id){
        if(id>0)for(var e:marches)if(e.id==id)return e;
        return null;
    }
    boolean targeted(int town){
        for(var e:marches)if(e.duty==Expedition.Duty.SIEGE&&e.goal.key==town&&e.underway()&&
            e.stage!=Expedition.Stage.HOMEBOUND)return true;
        return false;
    }
    boolean raiding(int key){
        for(var e:marches)if(e.duty==Expedition.Duty.RAID&&e.goal.key==key&&e.underway())return true;
        return false;
    }
    int mobilized(int house){
        int count=0;
        for(var e:marches)if(e.house==house)count+=e.left();
        return count;
    }
    void refresh(Expanse sim){
        for(var town:sim.towns){
            town.fieldLoss=0;town.garrison=0;town.fieldControl=captured.contains(town.id);
        }
        for(var g:roll.values()){
            if(g.restUntil>0&&g.restUntil<=sim.turn&&g.health>8){
                g.restUntil=0;if(g.state==State.WOUNDED)g.state=State.READY;
            }
            if(g.town()>0&&g.detached()){
                var t=sim.town(g.town());if(t!=null&&t.occupier==0)t.fieldLoss++;
            }
        }
        for(var e:marches)if(e.stage==Expedition.Stage.STATION&&e.result!=Expedition.Result.FALLBACK&&e.goal.kind==Expedition.Kind.TOWN){
            var t=sim.town(e.goal.key);if(t!=null&&t.occupier==e.house)t.garrison+=e.ready();
        }
    }
    void validateMissions(Expanse sim){
        if(nextMarch<1||nextMarch==Integer.MAX_VALUE||marches.size()>Expedition.MAX_ACTIVE||
            reports.size()>Expedition.REPORTS||pending.size()>256||capital!=null&&
            (!capital.valid(sim)||capital.kind!=Expedition.Kind.CAPITAL||capital.owner!=0))
            throw new IllegalStateException("Invalid expedition book");
        var unique=new HashSet<Integer>();
        var active=new HashSet<UUID>();
        for(var e:marches){
            if(e==null||!unique.add(e.id))throw new IllegalStateException("Duplicate expedition");
            e.validate(sim,active,false);
        }
        for(var e:reports){
            if(e==null||!unique.add(e.id))throw new IllegalStateException("Duplicate expedition report");
            e.validate(sim,active,true);
        }
        for(var g:roll.values())if(g.mission!=0&&(mission(g.mission)==null||!active.contains(g.person)))
            throw new IllegalStateException("Unassigned expedition guard");
        for(var b:sim.wars)if(b.marchId!=0){
            var e=mission(b.marchId);
            if(e==null||e.battle!=b.id||e.house!=b.attacker||e.goal.key!=b.destination||e.goal.owner!=b.defender||
                b.people==null||b.force!=e.members.size())throw new IllegalStateException("Unassigned siege");
            for(int i=0;i<b.force;i++)if(!e.members.get(i).person.equals(b.people[i]))
                throw new IllegalStateException("Mismatched siege participant");
        }
        for(var e:pending.values())if(e==null||e.receipt<=0||e.receipt>=next||e.meals<0||
            !Float.isFinite(e.health)||e.health<0||e.health>32)throw new IllegalStateException("Invalid return receipt");
        for(var n:cleared)if(n<30||n>32)throw new IllegalStateException("Invalid camp");
        for(var n:captured)if(sim.town(n)==null)throw new IllegalStateException("Invalid garrison");
        refresh(sim);
    }
    Army(){Arrays.setAll(companies,i->new Company());}
    Guard find(UUID who){
        for(var g:roll.values())if(g.person.equals(who))return g;
        return null;
    }
    Guard enlist(UUID person,int post,int role,int x,int y,int z,float health){
        var prior=roll.get(post);
        if(prior!=null)return prior;
        var g=new Guard();
        g.person=person;g.post=post;g.role=role;g.health=health;
        g.homeX=g.x=x;g.homeY=g.y=y;g.homeZ=g.z=z;
        g.group=role==2?2:1;
        // The existing garrison comes with its own bow and first quiver.
        if(role==2)g.arrows=32;
        roll.put(post,g);appointIfVacant(g.group);revision++;
        return g;
    }
    void dismiss(Guard g){
        if(!roll.remove(g.post,g))return;
        appointIfVacant(g.group);revision++;
    }
    private void appointIfVacant(int group){
        if(group==0)return;
        Guard choice=null;
        for(var g:roll.values())if(g.group==group){
            if(g.leader)return;
            if(g.ready()&&(choice==null||g.role<choice.role))choice=g;
        }
        if(choice!=null)choice.leader=true;
    }
    /** Moving a row is also how a player splits or merges companies.
     * 0 removes membership, it never aliases the royal office. */
    boolean arrange(Guard guard,int group,boolean promote){
        if(guard==null||roll.get(guard.post)!=guard||group<0||group>GROUPS||guard.detached()||
            promote&&(group==0||!guard.ready()))return false;
        int old=guard.group;
        if(group==old&&!promote)return false;
        if(promote){
            for(var g:roll.values())if(g.group==group&&g.leader&&g.mission!=0)return false;
            for(var g:roll.values())if(g.group==group)g.leader=false;
        }
        guard.group=group;guard.leader=promote;
        appointIfVacant(old);appointIfVacant(group);revision++;
        return true;
    }
    void validate(Expanse sim){
        if(version!=1||revision<0||next<=0||next==Long.MAX_VALUE||roll.size()>10+5*Expanse.LIMIT||
            companies.length!=GROUPS||Arrays.asList(companies).contains(null))
            throw new IllegalStateException("Invalid military register");
        var persons=new HashSet<UUID>();
        var leaders=new HashSet<Integer>();
        for(var row:roll.entrySet()){
            var g=row.getValue();
            if(g==null||row.getKey()!=g.post||!g.valid(sim,next)||!persons.add(g.person)||g.leader&&!leaders.add(g.group))
                throw new IllegalStateException("Invalid military post "+row.getKey());
        }
        validateMissions(sim);
    }
}
