package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.People.Person;

/** Local mutual bakery. Balances are claims on this bakery in copper units,
 * never a second copy of a keeper's till or of the royal coffer. */
final class Cooperative {
    int bread,price=3;
    final long[] intake=new long[4];
    long till,relief,sales,payroll,aid,produced,exported;
    long last=-1;
    static final class Account {
        long cash;
        int pantry,role,delivered,earned,worked;
        long inherited;
        long income,spent;
        boolean joined;
    }
    interface Dock {
        int deliver(int item,int amount);
        int emergency(int amount);
        default int replenish(int amount,int people){return 0;}
    }
    // A remote crew leases land outside the world cells harvested by Fields.
    // Only facilities in service grant daily slots. One new shaft grants
    // one finite reserve, never renewed by loading or toggling a building.
    record Capacity(int farms,int mills,int forests,int quarries){
        Capacity {
            if((farms|mills|forests|quarries)<0||Math.max(Math.max(farms,mills),Math.max(forests,quarries))>2048)
                throw new IllegalArgumentException("Bad district capacity");
        }
    }
    // Only newly verified physical loaves can enter this queue. Co-op
    // exports never replenish it. Old receipts cannot be claimed on upgrade.
    int waitingLoaves;
    long transferred;
    void delivered(int item,int amount){
        if(item<1||item>3||amount<=0)return;
        intake[item]+=amount;
        if(item==1)waitingLoaves=Math.min(350,waitingLoaves+amount);
    }
    long day=-1;
    int baked,logged,mined,timber,ore,forestRights,mineRights;
    long restored,cut,extracted;
    long reclaimed,benefits;
    void capacity(Capacity c,long turn,boolean open){
        long today=(turn-1)/20;
        if(today!=day){
            day=today;baked=logged=mined=0;
            if(open&&c.forests>0){
                int existing=Math.min(forestRights,c.forests);
                int gain=Math.max(0,Math.min(6*existing,36*existing-timber));
                timber+=gain;restored+=gain;
            }
        }
        if(c.forests>forestRights){
            timber+=36*(c.forests-forestRights);forestRights=c.forests;
        }
        if(c.quarries>mineRights){
            ore+=240*(c.quarries-mineRights);mineRights=c.quarries;
        }
    }
    boolean valid(){
        return waitingLoaves>=0&&waitingLoaves<=350&&transferred>=0&&last>=-1&&day>=-1&&bread>=0&&price>=1&&price<=5&&till>=0&&relief>=0&&
            forestRights>=0&&forestRights<=2048&&mineRights>=0&&mineRights<=2048&&
            timber>=0&&ore>=0&&cut>=0&&extracted>=0&&restored>=0&&
            timber+cut==36L*forestRights+restored&&ore+extracted==240L*mineRights&&
            baked>=0&&logged>=0&&mined>=0&&intake!=null&&intake.length==4;
    }
    private int trade(Dock dock,int job,int asked,Capacity c){
        int n=job==2?Math.min(timber,c.forests*12-logged):Math.min(ore,c.quarries*12-mined);
        if(n<=0||asked<=0)return 0;
        n=dock.deliver(job,Math.min(n,asked));
        if(job==2){logged+=n;timber-=n;cut+=n;}
        else{mined+=n;ore-=n;extracted+=n;}
        intake[job]+=n;
        return n;
    }
    private int bake(int units,Capacity c,int population){
        int limit=Math.min(c.farms*48,c.mills*96);
        int n=Math.max(0,Math.min(units,Math.min(limit-baked,population*5-bread)));
        bread+=n;produced+=n;baked+=n;return n;
    }
    private void shift(Person p,int population,long turn,Capacity c,Dock dock,int actual){
        var a=p.account;
        int role=a.role;
        boolean baker=role==1||role==5;
        // A physical receipt consumes the same labour allowance, including
        // delivery before a profession change or a chunk boundary.
        int quota=baker?6:role==0?3:2;
        int units=Math.max(0,quota-actual);
        int done=0;
        if(role==2||role==3)done=trade(dock,role,units,c);
        else if(role==0&&(bread>=population*2||c.farms==0||c.mills==0)&&units>0){
            int first=2+Math.floorMod(turn/20+p.id.hashCode(),2);
            done=trade(dock,first,1,c);
            if(done==0)done=trade(dock,5-first,1,c);
        }
        if(done<units&&(baker||role==0||bread<population))
            done+=bake(units-done,c,population);
        settle(p,population,done,actual);
    }
    private void settle(Person p,int population,int made,int actual){
        var a=p.account;
        a.worked=made+actual;a.earned=0;
        if(a.worked>0)pay(a,Math.min(8,2+a.worked+(actual>0?1:0)+(p.skill>=24?1:0)),population);
    }
    void estate(People people,Person lost){
        var a=lost.account;
        if(!a.joined)return;
        var heir=kin(people,lost,lost.partner);
        if(heir==null)for(var child:people.at(lost.site))
            if(child.living()&&lost.parentOf(child)&&child.account.joined){heir=child;break;}
        if(heir!=null){
            heir.account.cash+=a.cash;heir.account.inherited+=a.cash;
            heir.account.pantry+=a.pantry;
        }else{relief+=a.cash;bread+=a.pantry;reclaimed+=a.cash;}
        a.cash=0;a.pantry=0;
    }
    private void enrol(Account a){
        if(a.joined)return;
        // One founding stake per registered resident, including old saves.
        a.joined=true;a.cash=9;till+=18;relief+=3;
    }
    private void pay(Account a,int wage,int workers){
        // Available sales finance the next shift. No cap on personal savings.
        long floatTarget=Math.max(1,workers*3L);
        long rate=till>=floatTarget*2?wage:till>=floatTarget?(wage+1)/2:1;
        int n=(int)Math.min(till,rate);
        a.earned=n;
        a.cash+=n;a.income+=n;till-=n;payroll+=n;
    }
    private void buy(Account a,int request){
        int n=(int)Math.min(bread,Math.min(request,a.cash/price));
        if(n<=0)return;
        int cost=n*price,tax=cost/6;
        bread-=n;a.pantry+=n;a.cash-=cost;a.spent+=cost;
        till+=cost-tax;relief+=tax;sales+=cost;
    }
    private static Person kin(People people,Person p,UUID id){
        var k=people.get(id);
        return k!=null&&k.living()&&k.site==p.site&&k.account.joined?k:null;
    }
    static Account pantry(People people,Person p,long now){
        Person head=p;
        if(p.adult>now){
            var parent=kin(people,p,p.first);
            if(parent==null)parent=kin(people,p,p.second);
            if(parent!=null&&parent.dutyUntil<=now)head=parent;
        }
        var spouse=kin(people,head,head.partner);
        if(spouse!=null&&spouse.dutyUntil<=now&&spouse.id.compareTo(head.id)<0)head=spouse;
        return head.account;
    }
    static boolean serve(People people,Person p,long now){
        var a=p.account.pantry>0?p.account:pantry(people,p,now);
        if(a.pantry<=0)return false;
        if(!p.body.meal(people.next()))return false;
        a.pantry--;return true;
    }
    static boolean diner(Person p,long now){return p.living()&&!p.source.startsWith("outfarm/")&&p.dutyUntil<=now;}
    // One twentieth of a day's roster per watch. A reload cannot replay wages.
    void step(People people,List<Person> town,long turn,long now,boolean open,Capacity c,Dock dock){
        step(people,town,turn,now,open,open,c,dock);
    }
    void step(People people,List<Person> town,long turn,long now,boolean open,boolean shifts,Capacity c,Dock dock){
        if(last>=turn)return;
        last=turn;capacity(c,turn,open);
        var families=new LinkedHashMap<Account,List<Person>>();
        int population=0;
        
        for(var p:town){
            if(!diner(p,now))continue;
            enrol(p.account);population++;
        }
        if(population==0)return;
        for(var p:town){
            if(!p.living()||!p.account.joined||p.dutyUntil>now)continue;
            var head=pantry(people,p,now);
            families.computeIfAbsent(head,k->new ArrayList<>()).add(p);
            var a=p.account;
            if(Math.floorMod(p.id.hashCode(),20)!=turn%20)continue;
            int actual=a.delivered;
            // Receipts, wage and the paid watch live in the same census.
            // Mode changes, illness or blockade cannot void completed work.
            if(open&&shifts&&p.adult<=now&&p.body.pain<500&&p.sentUntil<=now)
                shift(p,population,turn,c,dock,actual);
            else settle(p,population,0,actual);
            a.delivered=0;
        }
        // Loaves checked in at the public door must be available to
        // households even if every baker has used up the day's shift.
        if(open&&waitingLoaves>0&&bread<population*2){
            int asked=Math.min(waitingLoaves,Math.min(population*2-bread,Math.min(12,(population+4)/5)));
            int supplied=dock.replenish(asked,population);
            waitingLoaves-=supplied;transferred+=supplied;bread+=supplied;
        }
        price=bread<population?5:bread<population*3?3:2;
        // Cover empty households before discretionary reserves. Under blockade
        // the mutual sells its remaining stock at the normal staple price.
        if(!open)price=Math.min(price,3);
        var orders=new ArrayList<>(families.entrySet());
        orders.sort(Comparator.<Map.Entry<Account,List<Person>>>comparingInt(row->row.getKey().pantry*100/row.getValue().size())
            .thenComparingInt(row->{
                int least=Integer.MAX_VALUE;
                for(var member:row.getValue())least=Math.min(least,member.body.energy);
                return least;
            }));
        for(var row:orders){
            var head=row.getKey();var members=row.getValue();
            int size=members.size();
            if(head.pantry<size*2){
                int target=bread<population?size:size*3;
                for(var p:members)buyInto(head,p.account,target);
                if(head.pantry<size&&bread>0){
                    if(relief>=price){
                        head.pantry++;bread--;relief-=price;till+=price;aid++;
                    }else if(head.pantry==0&&(!open||till>population*3L)){
                        // Unsold bread is preferable to starvation while cash
                        // accumulates in the till after a shortage.
                        benefits++;
                        // In-kind emergency ration from unsold stock.
                        bread--;head.pantry++;aid++;
                    }
                }
            }
            if(head.pantry==0&&members.stream().anyMatch(p->p.body.energy<=200))
                head.pantry+=dock.emergency(1);
        }
        if(open&&bread>population*3){
            int given=dock.deliver(1,Math.min(bread-population*3,Math.max(1,population/40)));
            bread-=given;exported+=given;intake[1]+=given;
        }
        // Redistribute unused levy for next payroll, holding a relief reserve.
        long surplus=Math.max(0,relief-population*4L);
        relief-=surplus;till+=surplus;
    }
    private void buyInto(Account head,Account payer,int target){
        int before=payer.pantry;
        buy(payer,target-head.pantry);
        if(head!=payer){head.pantry+=payer.pantry-before;payer.pantry=before;}
    }
}
