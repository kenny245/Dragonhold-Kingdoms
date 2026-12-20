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
        float health;
        int mission;
        boolean leader;
        Order order;
        State state=State.READY;
        long receipt;
        transient long retry,checked;
        transient State reported;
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
    }
}
