package realm.kingdoms;

import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Decree.Action.*;
import static realm.kingdoms.FrontierChecks.*;
import static realm.kingdoms.Peerage.Answer;

final class WritChecks {
    private static void act(Expanse m,Decree.Action action,int choice,int amount){
        var order=Decree.request(m,m.town(1),action,choice,amount);
        String result=order.apply(m,0);
        ok(result.isEmpty(),action+" "+result);
        ok(!order.apply(m,0).isEmpty(),"spent request "+action);
    }
    private static Expanse appeal(){
        var m=AccountChecks.pair(0);var t=m.town(1);
        t.local.grain=100;t.soil=5;t.water=5;
        act(m,DEMAND,0,50);
        ok(t.writ.state==Writ.State.SENT&&t.local.grain==100,"posted, no debit");
        m.advance(geo,k->true,false);
        ok(t.writ.reply==Answer.PART&&t.writ.proposed==20&&t.local.grain==100&&!t.accounts.collecting(),"20 proposed, not yet paid");
        return copy(m);
    }
    private static void decisions(){
        var original=appeal();
        var accept=copy(original);var t=accept.town(1);
        int trust=accept.realms[0].peers.find(t.lord).trust;
        act(accept,ALLOW,0,0);
        ok(t.local.grain==80&&t.accounts.owed==30&&t.accounts.tax.remaining()==20&&t.writ.completed==0,"part sent");
        ok(accept.realms[0].peers.find(t.lord).trust>trust&&Petition.current(accept,t)==Petition.APPEAL,"credit and hardship known");
        var support=copy(accept);var common=support.town(1);
        act(support,GRANT,Petition.APPEAL.ordinal(),0);
        ok(common.accounts.owed==0&&common.order>t.order&&Petition.current(support,common)==Petition.NONE,"ruling for commoners");
        var against=copy(accept);
        act(against,DENY,Petition.APPEAL.ordinal(),0);
        ok(against.town(1).accounts.owed==30&&against.town(1).order<t.order&&
            against.realms[0].peers.find(t.lord).trust>support.realms[0].peers.find(t.lord).trust,"opposing verdict changes relations");
        int royal=accept.realms[0].grain;
        accept=copy(accept);t=accept.town(1);accept.turn+=2;t.accounts.step(accept,t);t.accounts.step(accept,t);
        ok(t.writ.completed==20&&t.accounts.owed==30&&accept.realms[0].grain==royal+20,"receipt after save");
        var force=copy(original);t=force.town(1);act(force,INSIST,0,0);
        ok(t.local.grain==50&&t.rationAppeal&&t.order==original.town(1).order-10&&t.accounts.owed==0&&t.accounts.tax.remaining()==50,"insist at a cost");
        ok(force.realms[0].peers.find(t.lord).trust<trust&&Petition.current(force,t)==Petition.APPEAL,"injury to trust and public appeal");
        var gift=copy(original);t=gift.town(1);var stale=Decree.request(gift,t,ALLOW,0,0);
        gift.realms[0].grain=50;act(gift,AID,1,50);
        gift.turn+=2;t.accounts.step(gift,t);
        ok(!stale.apply(gift,0).isEmpty()&&t.writ.state==Writ.State.CLOSED&&!t.accounts.collecting()&&t.local.grain==150,"withdraw resolved request");
        var silent=copy(original);t=silent.town(1);silent.turn+=4;t.writ.step(silent,t);
        ok(t.accounts.owed==30&&t.accounts.tax.amount==20,"unattended counter-offer");
        var revolt=copy(original);revolt.govern(10,true);
        act(revolt,ALLOW,0,0);
        ok(revolt.town(1).writ.state==Writ.State.CLOSED&&revolt.town(1).local.grain==100,"rebellion before dispatch blocks collection");
        var dismissed=copy(original);t=dismissed.town(1);
        act(dismissed,APPOINT,24,0);
        ok(t.writ.state==Writ.State.CLOSED&&t.local.grain==100,"old incumbent has no authority");
        var refusal=copy(original);t=refusal.town(1);var noble=refusal.realms[0].peers.find(t.lord);
        noble.loyalty=5;noble.trust=10;
        act(refusal,INSIST,0,0);
        ok(t.writ.reply==Answer.DEFY&&t.defiantUntil>refusal.turn&&!t.accounts.collecting(),"open defiance");
        ok(!Decree.request(refusal,t,DEMAND,0,50).apply(refusal,0).isEmpty(),"moratorium");
        refusal.turn=t.defiantUntil;act(refusal,DEMAND,0,50);
        refusal.turn++;t.writ.step(refusal,t);
        ok(t.writ.reply==Answer.REFUSE,"credible refusal");
        System.out.println("P3 CP5 100/80/50 proposed 20; grant 20+30, insist 50 with -10 order, relief closes stale plea, both appeals and defiance PASS");
    }
    private static void rations(){
        var m=appeal();act(m,INSIST,0,0);
        var t=m.town(1);
        m.turn+=2;t.accounts.step(m,t);
        ok(t.writ.completed==50&&t.accounts.owed==0,"forced assessment paid");
        m=copy(m);
        act(m,FOCUS,Development.FARM.ordinal(),0);
        m=copy(m);t=m.town(1);
        ok(t.local.grain==50&&t.provision()==80&&Petition.current(m,t)==Petition.APPEAL,"unresolved during new writ");
        for(var verdict:new Decree.Action[]{GRANT,DENY}){
            var ruled=copy(m);
            act(ruled,RATE,0,0); // No new assessment when the review interval expires.
            act(ruled,verdict,Petition.APPEAL.ordinal(),0);
            ruled=copy(ruled);ruled.turn+=DAY;
            var town=ruled.town(1);town.accounts.step(ruled,town);
            ok(!town.rationAppeal&&Petition.current(ruled,town)==Petition.NONE,"no rehearing after "+verdict);
        }
        act(m,AID,1,20);m.turn+=2;t.accounts.step(m,t);
        ok(t.local.grain==70&&Petition.current(m,t)==Petition.APPEAL,"partial relief leaves shortfall");
        act(m,AID,1,10);m.turn+=2;
        var stale=Decree.request(m,t,GRANT,Petition.APPEAL.ordinal(),0);
        t.accounts.step(m,t);
        ok(t.local.grain==80&&Petition.current(m,t)==Petition.NONE&&!stale.apply(m,0).isEmpty(),"sufficient relief defeats obsolete judgement");
        m=copy(m);t=m.town(1);t.local.grain--;
        ok(Petition.current(m,t)==Petition.NONE,"a new shortage is not a historic levy");
        System.out.println("Issue 5 ration appeal: 50/80 under new farm order, 70/80 pending, 80/80 settled PASS");
    }
    private static void peers(){
        var m=AccountChecks.pair(0);var t=m.town(1);var other=m.town(2);
        t.local.grain=120;
        act(m,SUPPORT,2,20);m.turn++;t.writ.step(m,t);
        ok(t.local.grain==100&&other.local.grain==30&&other.accounts.supplying(),"local supplier");
        var n=m.realms[0].peers.find(other.lord);
        int bond=n.affinity(t.lord);
        m=copy(m);m.turn+=2;t=m.town(1);other=m.town(2);other.accounts.step(m,other);
        ok(other.local.grain==50&&t.writ.completed==20&&m.realms[0].peers.find(other.lord).affinity(t.lord)>bond,"receipt and friendship");
        var cancelled=AccountChecks.pair(0);
        act(cancelled,AID,1,20);act(cancelled,RECALL,0,0);
        var lord=cancelled.realms[0].peers.find(8);
        ok(lord.memories.isEmpty(),"no instant news");
        cancelled=copy(cancelled);cancelled.turn+=2;cancelled.town(1).accounts.step(cancelled,cancelled.town(1));
        ok(cancelled.realms[0].peers.find(8).trust<lord.trust,"broken promise reaches the beneficiary");
        var poor=AccountChecks.pair(0);t=poor.town(1);t.local.grain=0;act(poor,DEMAND,0,50);poor.turn++;t.writ.step(poor,t);
        ok(t.writ.reply==Answer.DEFER,"no grain");
        act(poor,ALLOW,0,0);ok(t.accounts.owed==50&&!t.accounts.collecting(),"no fictitious dispatch");
    }
    private static void tasks(){
        for(var focus:Development.values())if(focus!=Development.AUTO){
            var m=AccountChecks.pair(0);var t=m.town(1);t.local.grain=110;t.order=70;
            t.surveyed=true;t.made=1;
            act(m,FOCUS,focus.ordinal(),0);m.turn++;t.writ.step(m,t);
            ok(t.focus==focus,"direction accepted");
            String money=t.local.balance();
            for(int i=0;i<10;i++)Development.work(m,t);
            ok(money.equals(t.local.balance())&&t.progressLocal==0,"cannot spend against unbuilt rank");
            t.made=focus.rank;Development.work(m,t);Development.work(m,t);
            ok(money.equals(t.local.balance())&&t.progressLocal==2,"work precedes credit");
            m=copy(m);t=m.town(1);Development.work(m,t);
            if(focus==Development.FARM||focus==Development.TRADE){
                ok(money.equals(t.local.balance())&&t.progressLocal==0&&!t.lastJob.isEmpty(),"a request is not a receipt "+focus);
                var source=new Stores();
                if(focus==Development.FARM){
                    var shelf=source.warehouse.add(0,333);
                    ok(source.warehouse.put(source,shelf,Warehouse.BREAD,4,"fixture bakery")==4,"real food");
                    int load=source.warehouse.take(source,shelf,Warehouse.BREAD,4,"dispatch",false);
                    ok(load==4&&t.local.accept(1,load,"farm delivery")==4&&source.empty()&&t.local.grain==114,"confirmed food once");
                }else{
                    ok(source.accept(4,6,"buyer budget")==6,"real buyer");
                    int before=t.local.treasury;
                    ok(t.local.issue(4,0,0,"shipment")&&source.accept(1,4,"received")==4,"goods moved");
                    source.spend(4,6,"payment");
                    ok(t.local.accept(4,6,"sale")==6&&t.local.treasury==before+6&&source.treasury==0&&
                        t.local.grain+source.grain==110,"both ends settle");
                }
            }
            ok(!money.equals(t.local.balance())&&t.progressLocal==0&&!t.lastJob.isEmpty(),"one receipt "+focus);
        }
        System.out.println("P3 CP5 neighbour relief, rescinded promise, farm, trade and local defences PASS");
    }
    static void run(){decisions();rations();peers();tasks();}
}
