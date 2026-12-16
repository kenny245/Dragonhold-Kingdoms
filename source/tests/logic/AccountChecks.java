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
    private static void withdraw(Expanse m){
        var t=m.town(1);
        int balance=m.realms[t.occupier].grain;
        ok(Decree.request(m,t,AID,1,10).apply(m,t.occupier).isEmpty(),"send aid");
        var order=Decree.request(m,t,RECALL,0,0);
        ok(order.apply(m,t.occupier).isEmpty()&&!order.apply(m,t.occupier).isEmpty(),"recall only once");
        ok(t.accounts.aid.returned==10&&balance==m.realms[t.occupier].grain,"recall balance");
    }
    private static void news(Expanse m,int turn){
        m.turn=turn;
        var t=m.town(1);
        t.accounts.step(m,t);t.accounts.step(m,t);
    }
    private static void recallAcrossOffices(){
        for(int successor:new int[]{24,0}){
            var m=pair(0);var t=m.town(1);
            ok(Decree.request(m,t,AID,1,10).apply(m,0).isEmpty(),"promise to lord 8");
            ok(Manors.appoint(m,0,t,successor),"change office before recall");
            m=copy(m);t=m.town(1);m.turn=1;
            int balance=m.realms[0].grain;
            var recall=Decree.request(m,t,RECALL,0,0);
            ok(recall.apply(m,0).isEmpty()&&!recall.apply(m,0).isEmpty()&&t.accounts.aid.returned==10&&
                m.realms[0].grain==balance+10,"original dispatch recalled once");
            news(m,1);ok(m.realms[0].peers.find(8).trust==42,"only the dismissal is known");
            m=copy(m);news(m,2);
            var peers=m.realms[0].peers;
            ok(peers.find(8).trust==16&&peers.find(24).trust==52,"recall follows the promised lord "+successor);
        }
        var m=pair(0);var t=m.town(1);
        ok(Manors.appoint(m,0,t,0)&&Decree.request(m,t,AID,1,10).apply(m,0).isEmpty(),"royal district at departure");
        m=copy(m);t=m.town(1);
        ok(Manors.appoint(m,0,t,24)&&Decree.request(m,t,RECALL,0,0).apply(m,0).isEmpty(),"now a fief");
        news(m,2);
        ok(m.realms[0].peers.find(24).trust==52,"no inherited promise to a newly appointed lord");

        m=pair(0);t=m.town(1);
        ok(Decree.request(m,t,AID,1,10).apply(m,0).isEmpty()&&Manors.appoint(m,0,t,24),"handover before receipt");
        news(m,2);
        ok(t.local.grain==40&&m.realms[0].peers.find(24).trust==64&&m.realms[0].peers.find(8).trust==42,
            "actual delivery still helps the receiving lord");

        m=pair(1);t=m.town(1);
        ok(Decree.request(m,t,AID,1,10).apply(m,1).isEmpty()&&Decree.designate(m,1,41).apply(m,1).isEmpty(),
            "former sovereign sponsored the shipment");
        Succession.deaths(m,java.util.List.of(m.realms[1].peers.find(9)));
        int trust=m.realms[1].peers.find(17).trust;
        ok(Decree.request(m,t,RECALL,0,0).apply(m,1).isEmpty()&&t.accounts.aid.donor==9,"successor orders the return");
        m=copy(m);news(m,2);
        var lord=m.realms[1].peers.find(17);
        ok(lord.trust==trust-26&&lord.recall().contains(Peerage.nameOf(41)),"only the act of recall belongs to the successor");
    }
    private static void recalls(){
        var m=pair(0);
        withdraw(m);withdraw(m);
        ok(Manors.appoint(m,0,m.town(1),24),"new beneficiary");
        news(m,1);withdraw(m);
        m=copy(m);news(m,2);
        var p=m.realms[0].peers;
        ok(p.find(8).trust==16&&p.find(24).trust==52,"first notice on time, same arrival counted once");
        m=copy(m);news(m,3);
        p=m.realms[0].peers;
        ok(p.find(8).trust==16&&p.find(24).trust==26,"new lord heard only the second recall");

        m=pair(0);
        for(int i=0;i<10;i++){
            withdraw(m);m=copy(m);news(m,i+1);
            var n=m.realms[0].peers.find(8);
            ok(n.memories.size()==Math.min(i,4)&&n.trust==Math.max(0,52-26*i),"continuous recalls "+i);
            if(i>0)ok(n.memories.get(n.memories.size()-1).turn==i+1,"each new delivery on time");
        }
        m=copy(m);news(m,11);
        var old=G.toJson(m.realms[0].peers);
        m=copy(m);news(m,12);
        ok(old.equals(G.toJson(m.realms[0].peers)),"last news cannot repeat");

        m=pair(1);withdraw(m);
        m.occupy(m.town(1),2);m=copy(m);news(m,2);
        ok(m.realms[1].peers.find(17).trust==26&&m.realms[2].peers.find(18).trust==52,"news follows the former governor across a flag change");
        m=pair(1);withdraw(m);
        ok(Decree.designate(m,1,41).apply(m,1).isEmpty(),"designate");
        Succession.deaths(m,java.util.List.of(m.realms[1].peers.find(9)));
        int trust=m.realms[1].peers.find(17).trust;
        m=copy(m);news(m,2);
        var governor=m.realms[1].peers.find(17);
        ok(governor.trust==trust&&governor.recall().contains(Peerage.nameOf(9)),"successor is not to blame");
        System.out.println("Issue 5 recalls: trust 16/26, consecutive notices at 2..11, one per arrival and author PASS");
    }
    private static void deferrals(){
        var m=pair(0);
        var t=m.town(1);
        var a=t.accounts;
        ok(Decree.request(m,t,WAIVE,0,0).apply(m,0).isEmpty()&&a.exempt==20&&a.next==21,"waiver through day one");
        var later=Decree.request(m,t,DEFER,0,0);
        ok(later.apply(m,0).isEmpty()&&!later.apply(m,0).isEmpty(),"postpone once");
        m=copy(m);t=m.town(1);a=t.accounts;
        ok(a.owed==0&&a.next==41&&a.exempt==20&&Petition.current(m,t)==Petition.NONE,"future rate is not arrears");
        for(int turn=1;turn<41;turn++)news(m,turn);
        ok(t.local.grain==30&&a.owed==0&&!a.collecting()&&m.realms[0].grain==40,"no early collection");
        news(m,41);
        ok(a.owed==10&&Petition.current(m,t)==Petition.APPEAL,"the actual assessment can cause hardship");
        ok(Decree.request(m,t,DEFER,0,0).apply(m,0).isEmpty()&&a.owed==10&&a.next==81,"real arrears unchanged");
        var old=copy(m);
        old.edition=12;old.validate();
        ok(old.town(1).accounts.owed==10,"do not remove a debt after the exemption");
        m=pair(1);t=m.town(1);a=t.accounts;
        t.local.grain=100;news(m,a.next);
        ok(a.owed==0&&a.tax.remaining()==10,"fully paid in transit");
        ok(Decree.request(m,t,DEFER,0,0).apply(m,1).isEmpty()&&a.owed==0,"no second tax for the moving lot");
        m=copy(m);m.occupy(m.town(1),2);
        int grain=m.realms[1].grain;
        news(m,22);news(m,23);
        ok(m.realms[1].grain==grain+10&&m.town(1).accounts.tax.received==10,"original treasury receives it once");
        System.out.println("Issue 5 exempt until 20, due at 41, no advance debt and no second debit in transit PASS");
    }
    static void audit(){
        deferrals();
        recalls();
        recallAcrossOffices();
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
        int trust=r.peers.find(t.lord).trust;
        news(m,m.turn+2);
        ok(r.peers.find(t.lord).trust==trust,"partial receipt counts as help");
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
