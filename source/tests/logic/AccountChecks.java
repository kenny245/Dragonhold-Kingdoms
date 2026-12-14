package realm.kingdoms;

import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Decree.Action.*;
import static realm.kingdoms.FrontierChecks.*;

/** Same starting balance, both arrival orders. No economy production between transfers. */
final class AccountChecks {
    static Expanse pair(int house){
        var m=new Expanse();
        var r=m.realms[house];r.wood=120;r.grain=100;
        for(int i=1;i<=2;i++){
            var t=new Town();t.id=i;t.occupier=t.builder=house;t.x=864+320*i;t.z=800;
            t.name=i==1?"河谷":"山城";t.residents=15;t.order=60;t.stage=6;m.towns.add(t);
            var n=r.peers.members.get(house==0?i-1:i);
            ok(Manors.appoint(m,house,t,n.id),"fief "+i);
        }
        return m;
    }
    static void audit(){
        for(int first:new int[]{1,2})for(int job=1;job<=4;job++){
            var m=pair(0);var r=m.realms[0];
            r.receive(job,20-r.amount(job));
            var t=m.town(first);var other=m.town(3-first);
            int balance=t.local.amount(job);
            var a=Decree.request(m,t,AID,job,20);
            var b=Decree.request(m,other,AID,job,20);
            ok(a.apply(m,0).isEmpty()&&!a.apply(m,0).isEmpty()&&!b.apply(m,0).isEmpty(),"one allocation only");
            ok(r.amount(job)==0&&t.local.amount(job)==balance&&!other.accounts.supplying(),"only debited");
            m=copy(m);t=m.town(first);r=m.realms[0];m.turn=1;t.accounts.step(m,t);
            ok(t.local.amount(job)==balance&&t.accounts.aid.remaining()==20,"in transit");
            m=copy(m);t=m.town(first);m.turn=2;t.accounts.step(m,t);t.accounts.step(m,t);
            ok(t.local.amount(job)==balance+20&&t.accounts.aid.received==20&&!t.accounts.supplying(),"only one receipt");
            ok(copy(m).realms[0].amount(job)==0,"no new supply");
        }
        var m=pair(0);var t=m.town(1);var a=t.accounts;var r=m.realms[0];
        t.local.grain=100;
        ok(Decree.request(m,t,RATE,0,50).apply(m,0).isEmpty(),"new rate");
        m.turn=a.next;a.step(m,t);
        ok(a.owed==30&&t.local.grain==80&&a.tax.remaining()==20&&r.grain==40,"only the surplus");
        ok(Decree.request(m,t,DEFER,0,0).apply(m,0).isEmpty()&&a.owed==30&&a.next>m.turn+DAY,"defer balance");
        ok(Decree.request(m,t,WAIVE,0,0).apply(m,0).isEmpty()&&a.owed==0&&t.local.grain==80,"waive only unsent");
        m=copy(m);t=m.town(1);a=t.accounts;m.turn+=2;
        a.step(m,t);a.step(m,t);
        ok(m.realms[0].grain==60&&a.tax.received==20,"exemption never cancels paid tribute");
        t.local.grain=180;m.turn=a.exempt;a.step(m,t);
        ok(t.local.grain==180,"no tax in exempt period");

        m=pair(0);t=m.town(1);r=m.realms[0];r.wood=40;t.local.wood=335;
        Decree.request(m,t,AID,2,20).apply(m,0);
        m.turn=2;t.accounts.step(m,t);var cargo=t.accounts.aid;
        ok(cargo.received==5&&cargo.remaining()==15&&t.local.wood==340,"full store preserves remainder");
        m=copy(m);t=m.town(1);r=m.realms[0];t.accounts.step(m,t);
        var recall=Decree.request(m,t,RECALL,0,0);
        ok(recall.apply(m,0).isEmpty()&&!recall.apply(m,0).isEmpty()&&r.wood==35&&t.local.wood==340,"return only the remainder");
        ok(t.accounts.aid.received==5&&t.accounts.aid.returned==15&&t.accounts.aid.lost==0,"return receipt");
        ok(Decree.request(m,t,AID,1,-10).apply(m,0).length()>0&&!Decree.request(m,t,AID,20,10).apply(m,0).isEmpty(),"unsupported amounts and kinds");

        m=pair(1);t=m.town(1);r=m.realms[1];r.grain=100;t.local.grain=140;
        m.turn=t.accounts.next;t.accounts.step(m,t);
        ok(t.accounts.collecting(),"tax on the road");
        Decree.request(m,t,AID,1,20).apply(m,1);
        m.occupy(t,2);
        ok(t.accounts.aid.returned==20&&r.grain==100&&t.lord==0,"lost destination");
        m=copy(m);t=m.town(1);m.turn+=2;t.accounts.step(m,t);
        ok(m.realms[1].grain==110&&t.accounts.tax.received==10,"outbound tax follows original flag");
        copy(m);
        System.out.println("P3 CP4 both races x four goods, tax 50 -> 20/30, remission, recall 5/15 and conquest PASS");
    }
}
