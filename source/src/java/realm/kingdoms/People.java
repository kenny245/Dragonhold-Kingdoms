package realm.kingdoms;

import java.util.*;

/** The census owns names and lives. A posting may acquire a new occupant,
 * but its former occupant's health and memories never pass to a successor. */
final class People {
    int edition=1;
    final Map<Integer,Cooperative> markets=new LinkedHashMap<>();
    Set<Integer> districts(){return residents.keySet();}
    private long sequence;
    private final List<Person> records=new ArrayList<>();
    private transient final Map<UUID,Person> byId=new HashMap<>();
    private transient final Map<String,Person> posts=new HashMap<>();
    private transient final Map<Integer,List<Person>> residents=new HashMap<>();
    private transient final Map<String,Long> losses=new HashMap<>();

    static final class Person {
        UUID id;
        String source, name="";
        int site=-1;
        long epoch, last, position, died=-1, handover;
        String belongings;
        Body body=new Body();
        Cooperative.Account account=new Cooperative.Account();
        Memories memory=new Memories();
        long sentUntil, assigned, dutyUntil, home, station, nextFamily, adult, awayReceipt;
        int workplace;
        UUID first,second,partner,teacher;
        int lessons;
        long studyAfter;
        boolean family(Person other){return other.id.equals(partner)||related(other);}
        boolean parentOf(Person child){return id.equals(child.first)||id.equals(child.second);}
        boolean related(Person other){
            return parentOf(other)||other.parentOf(this)||
                first!=null&&(first.equals(other.first)||first.equals(other.second))||
                second!=null&&(second.equals(other.first)||second.equals(other.second));
        }
        int skill;
        void practice(){skill=Math.min(1000,skill+1);}
        int workTime(int base){
            return Math.max(1,base+(body.pain>=250||body.tired?1:0)-(skill>=24?Math.max(1,base/5):0));
        }
        Integer quiver; // Fixed posts outside the campaign roster.
        transient Temper traits;
        Temper traits(){if(traits==null)traits=new Temper(id);return traits;}
        float health;
        transient boolean present,distant;

        boolean living(){return died<0;}
        boolean current(long ticket){return living()&&present&&epoch==ticket;}
        long arrive(){
            if(!living()||present)return 0;
            present=true;distant=false;
            return ++epoch;
        }
        boolean leave(long ticket){
            if(!current(ticket))return false;
            present=false;distant=false;
            return true;
        }
    }
    // Only recorded lineage counts. Neighbours sharing an address are not relatives.
    boolean closeKin(Person a,Person b){
        if(a==b||a.related(b))return true;
        for(UUID id:new UUID[]{a.first,a.second}){
            var parent=get(id);
            if(parent==null)continue;
            if(parent.related(b))return true;
            for(UUID other:new UUID[]{b.first,b.second}){
                var elder=get(other);
                if(elder!=null&&parent.related(elder))return true;
            }
        }
        for(UUID id:new UUID[]{b.first,b.second}){
            var parent=get(id);
            if(parent!=null&&parent.related(a))return true;
        }
        return false;
    }
    boolean together(Person a,Person b){
        var old=get(a.partner);
        return old==null||!old.living()||old==b;
    }
    Person get(UUID id){return byId.get(id);}
    Person posted(String key){return posts.get(key);}
    List<Person> at(int site){return residents.getOrDefault(site,List.of());}
    boolean vacant(String source,long now){return !posts.containsKey(source)&&now>=losses.getOrDefault(source,0L);}
    int count(){return byId.size();}
    Iterable<Person> records(){return Collections.unmodifiableList(records);}
    long next(){return ++sequence;}
    private void index(Person who){
        if(who.account==null||who.account.cash<0||who.account.pantry<0||who.account.delivered<0||
            who.account.income<0||who.account.spent<0||who.id==null||who.body==null||who.memory==null||who.source==null||who.source.isBlank()||who.epoch<0||who.last<0||
            who.died< -1||who.handover<0||who.skill<0||who.skill>1000||
            who.lessons<0||who.lessons>8||who.studyAfter<0||who.id.equals(who.partner)||
            who.id.equals(who.first)||who.id.equals(who.second)||who.quiver!=null&&(who.quiver<0||who.quiver>32)||
            !Float.isFinite(who.health)||who.health<0||byId.putIfAbsent(who.id,who)!=null)
            throw new IllegalStateException("Invalid or duplicate person "+who.id);
        if(!who.living()){losses.merge(who.source,who.died+12000,Math::max);return;}
        if(posts.putIfAbsent(who.source,who)!=null)throw new IllegalStateException("Duplicate duty "+who.source);
        if(who.site>=0)residents.computeIfAbsent(who.site,k->new ArrayList<>()).add(who);
    }
    void rebuild(){
        if(edition!=1||records==null||sequence<0)throw new IllegalStateException("Unsupported population register");
        for(var m:markets.values())if(m==null||!m.valid())
            throw new IllegalStateException("Invalid cooperative balance");
        byId.clear();posts.clear();residents.clear();losses.clear();
        for(var who:records)index(who);
    }
    /** Only call after checking the real owner in the relevant roster. */
    Person register(UUID id,String source,int site,long now){
        var known=get(id);
        if(known!=null)return known.living()&&known.site==site&&known.source.equals(source)?known:null;
        if(posted(source)!=null)return null;
        var who=new Person();
        who.id=id;who.source=source;who.site=site;who.last=now;
        who.body.energy=690+Math.floorMod(id.hashCode(),260);
        who.body.fatigue=45+Math.floorMod(id.hashCode()/13,180);
        who.body.lonely=160+Math.floorMod(id.hashCode()/101,520);
        index(who);records.add(who);
        return who;
    }
    boolean death(Person who,long ticket,long now){
        if(!who.leave(ticket))return false;
        who.health=0;who.died=now;
        var market=markets.get(who.site);
        if(market!=null)market.estate(this,who);
        posts.remove(who.source,who);losses.put(who.source,now+12000);
        if(who.site>=0)residents.get(who.site).remove(who);
        return true;
    }
}
