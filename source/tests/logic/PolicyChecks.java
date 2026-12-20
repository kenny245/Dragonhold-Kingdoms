package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Decree.Action.*;
import static realm.kingdoms.FrontierChecks.*;

/** A decision can reserve or redirect stock, never mint it. Production, trade
 * and consumption happen in advance(), outside each balance comparison. */
final class PolicyChecks {
    private static int[] balance(Expanse m){
        int[] count=new int[5];
        for(var r:m.realms)for(int i=1;i<=4;i++)count[i]+=r.amount(i);
        for(var t:m.towns){
            for(int i=1;i<=4;i++)count[i]+=t.local.amount(i);
            var a=t.accounts;
            if(a.tax!=null)count[1]+=a.tax.remaining();
            if(a.aid!=null)count[a.aid.job]+=a.aid.remaining();
        }
        return count;
    }
    private static Decree choose(Expanse m,Town t,Peerage peers,Random random){
        var n=peers.members.get(random.nextInt(peers.members.size()));
        var types=Decree.Action.values();
        var type=types[random.nextInt(types.length)];
        if(t.writ!=null&&t.writ.state==Writ.State.PETITION&&random.nextBoolean())type=random.nextBoolean()?INSIST:ALLOW;
        if(random.nextInt(15)==0)type=APPOINT;
        int choice=switch(type){
            case APPOINT->random.nextInt(4)==0?0:n.id;
            case AID->random.nextInt(4)+1;
            case SUPPORT->random.nextInt(m.towns.size())+1;
            case FOCUS->random.nextInt(4);
            case GRANT,DENY->Petition.current(m,t).ordinal();
            default->0;
        };
        int amount=switch(type){
            case DEMAND->50;
            case SUPPORT->20;
            case RATE,AID->new int[]{0,10,20,50}[random.nextInt(4)];
            default->0;
        };
        return type==NOMINATE?Decree.designate(m,t.occupier,n.id):Decree.request(m,t,type,choice,amount);
    }
    static void run(){
        int accepted=0,refused=0,lost=0;
        var covered=EnumSet.noneOf(Decree.Action.class);
        for(int seed=7901;seed<7905;seed++){
            var random=new Random(seed);var m=OldBehaviour.create(geo,1);
            var supply=new Provisioning(m,geo);
            for(int step=0;step<8000;step++){
                supply.deliver(m);
                m.advance(geo,k->false,true);
                // This mixed fixture includes completed, surveyed towns so a
                // summons can be issued. No guard may depart without a live post.
                if(step==150)for(var site:m.towns)if(site.facilities()==6){
                    site.surveyed=true;site.made=6;site.base=site.y;
                }
                for(int i=0;i<4;i++){
                    var t=m.towns.get(random.nextInt(m.towns.size()));
                    if(t.fallen()||t.stage<1)continue;
                    var peers=m.realms[t.occupier].peers;
                    if(peers.members.isEmpty())continue;
                    var d=choose(m,t,peers,random);
                    var before=balance(m);
                    if(d.apply(m,t.occupier).isEmpty()){
                        accepted++;covered.add(d.action());
                        ok(!d.apply(m,t.occupier).isEmpty(),"accepted stale "+d);
                    }else refused++;
                    ok(Arrays.equals(before,balance(m)),"ledger imbalance "+d);
                }
                if(step%15==0){
                    var peers=m.realms[random.nextInt(8)].peers;
                    if(!peers.members.isEmpty()){
                        Succession.deaths(m,List.of(peers.members.get(random.nextInt(peers.members.size()))));lost++;
                    }
                }
                if(step%4==0){
                    m.validate();
                    ok(m.towns.stream().noneMatch(Town::detached),"no physical muster in a rules replay");
                }
                if(step%43==0)m=copy(m);
            }
        }
        ok(covered.size()==Decree.Action.values().length,"untested order "+EnumSet.complementOf(covered));
        System.out.printf("P3 CP8 all %d actions, accepted=%d refused=%d deaths=%d. Replay and funds PASS%n",
            covered.size(),accepted,refused,lost);
    }
}
