package realm.kingdoms;

import java.util.UUID;
import static realm.kingdoms.Expanse.*;

/** Explicit upstream inputs for tests whose subject is a late-game state.
 * Three finite player shipments supply Orange; the other seven use the same
 * named, land-backed rural crews as a live Ledger. Never refill a fixture. */
final class Provisioning {
    private static final UUID WORLD=new UUID(42,71629);
    private final Stores[] cargo;
    private final int[] issued=new int[4];
    private int last=-1;
    Provisioning(Expanse m,Survey land){
        this(m,land,3);
    }
    Provisioning(Expanse m,Survey land,int loads){
        Outfarm.appoint(m,WORLD,land.hubs);
        cargo=new Stores[loads];
        for(int i=0;i<cargo.length;i++){
            var crate=cargo[i]=new Stores();var rack=crate.warehouse.add(0,1000+i);
            for(int item=1;item<=3;item++)if(crate.warehouse.put(crate,rack,item,300,"test consignment")!=300)
                throw new AssertionError("bad manifest");
        }
    }
    void deliver(Expanse m){
        if(m.turn==last||last>=0&&m.turn-last<DAY)return;
        last=m.turn;
        var owner=m.realms[0];
        for(int item=1;item<=3;item++){
            int missing=Math.min(120,owner.room(item));
            int before=owner.amount(item);
            for(int i=0;i<cargo.length&&missing>0;i++){
                var crate=cargo[i];
                int n=crate.warehouse.take(crate,crate.warehouse.bays.get(0),item,missing,"loaded",false);
                if(n!=owner.accept(item,n,"player supply "+i))throw new AssertionError("unbalanced receipt");
                issued[item]+=n;missing-=n;
            }
            int left=0;for(var crate:cargo)left+=crate.amount(item);
            if(issued[item]+left!=300*cargo.length||before>owner.amount(item)||issued[item]>300*cargo.length)
                throw new AssertionError("supply not conserved");
        }
    }
    static void consignment(Stores receiver,int units){
        var source=new Stores();
        var rack=source.warehouse.add(0,782);
        if(source.warehouse.put(source,rack,1,units,"fixture bread")!=units||
            source.warehouse.take(source,rack,1,units,"dispatch",false)!=units||
            receiver.accept(1,units,"external delivery")!=units||!source.empty())throw new AssertionError("lost delivery");
    }
    static void withoutSupply(Survey land){
        var sim=new Expanse();sim.permit(true);
        var r=sim.realms[0];
        if(!sim.send(land,r,k->false))throw new AssertionError("missing first charter");
        int firstShortage=0;
        for(int i=0;i<500;i++){
            int grain=r.grain,wood=r.wood,rock=r.stone,gold=r.treasury;
            sim.advance(land,k->true,false);
            var town=sim.town(1);
            if(town.stalls>0&&firstShortage==0){
                firstShortage=town.waiting;
                if(firstShortage!=r.need(town.stage+1)||firstShortage<1||firstShortage>3)
                    throw new AssertionError("initial material requirement not reported");
            }
            if(r.grain>grain||r.wood>wood||r.stone>rock||r.treasury>gold||
                r.received!=0||r.harvest!=0||r.forage!=0)throw new AssertionError("idle production "+i);
        }
        var t=sim.town(1);
        if(t.stage!=3||firstShortage!=2||!t.fallen()||t.order!=0||r.grain!=0||t.stalls==0)throw new AssertionError("missing cost explanation: "+r.balance()+" waiting="+t.waiting+" stage="+t.stage+" need="+r.need(t.stage+1)+" stalls="+t.stalls+" order="+t.order+" fallen="+t.fallen());
        System.out.println("P5 unfunded 500 watches: stage="+t.stage+" missing="+Accounts.GOODS[firstShortage]+" abandoned="+t.fallen()+
            " stalls="+t.stalls+" "+r.balance()+" no positive entries");
    }
}
