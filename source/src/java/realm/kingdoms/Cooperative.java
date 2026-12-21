package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.People.Person;

/** Local mutual bakery. Balances are claims on this bakery in copper units,
 * never a second copy of a keeper's till or of the royal coffer. */
final class Cooperative {
    int bread,price=3;
    long till,relief,sales,payroll,aid,produced,exported;
    long last=-1;
    static final class Account {
        int cash,pantry,role,delivered;
        long income,spent;
        boolean joined;
    }
    interface Dock {
        int deliver(int item,int amount);
        int emergency(int amount);
    }
    private void enrol(Account a){
        if(a.joined)return;
        // One founding stake per registered resident, including old saves.
        a.joined=true;a.cash=9;till+=18;relief+=3;
    }
    private void pay(Account a,int wage){
        int n=(int)Math.min(till,Math.min(wage,Math.max(0,24-a.cash)));
        a.cash+=n;a.income+=n;till-=n;payroll+=n;
    }
    private void buy(Account a,int request){
        int n=Math.min(bread,Math.min(request,a.cash/price));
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
    // One twentieth of a day's roster per watch. A reload cannot replay wages.
    void step(People people,List<Person> town,long turn,long now,boolean open,Dock dock){
        if(last>=turn)return;
        last=turn;
        var families=new LinkedHashMap<Account,List<Person>>();
        int population=0;
        for(var p:town){
            if(!p.living()||p.source.startsWith("outfarm/")||p.dutyUntil>now)continue;
            enrol(p.account);population++;
        }
        if(population==0)return;
        for(var p:town){
            if(!p.living()||!p.account.joined||p.dutyUntil>now)continue;
            var head=pantry(people,p,now);
            families.computeIfAbsent(head,k->new ArrayList<>()).add(p);
            var a=p.account;
            if(Math.floorMod(p.id.hashCode(),20)!=turn%20)continue;
            int actual=a.delivered;a.delivered=0;
            if(!open||p.adult>now||p.body.pain>=500||p.sentUntil>now)continue;
            // Subsistence plots and trade guilds employ the remaining adults.
            // Count delivered physical cargo against the day's leased quota.
            int role=a.role;
            int quota=role==1||role==5?6:2;
            int units=Math.max(0,quota-actual);
            if(role==2||role==3){
                if(units>0)dock.deliver(role,units);
            }else{
                int made=Math.min(units,Math.max(0,population*5-bread));
                bread+=made;produced+=made;
            }
            pay(a,actual>0?8:6);
        }
        price=bread<population?5:bread<population*3?3:2;
        for(var row:families.entrySet()){
            var head=row.getKey();var members=row.getValue();
            int size=members.size();
            if(head.pantry<size*2){
                for(var p:members)buyInto(head,p.account,size*3);
                if(head.pantry<size&&bread>0&&relief>=price){
                    head.pantry++;bread--;relief-=price;till+=price;aid++;
                }
            }
            if(head.pantry==0&&members.stream().anyMatch(p->p.body.energy<=200))
                head.pantry+=dock.emergency(1);
        }
        if(open&&bread>population*3){
            int given=dock.deliver(1,Math.min(bread-population*3,Math.max(1,population/40)));
            bread-=given;exported+=given;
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
