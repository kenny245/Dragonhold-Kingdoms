package realm.kingdoms;

import java.util.*;
import com.google.gson.Gson;
import static realm.kingdoms.Expanse.Launch.*;

/** New player charters and legacy autonomous towns on the same survey. */
final class PlanChecks {
    private static int checks;
    private static void ok(boolean b){if(!b)throw new AssertionError("Plan check "+(checks+1));checks++;}
    public static void main(String[] args){
        var geo=new Survey(42,List.of(new Survey.Cell(-800,32,68,0,8,8,8,1,3),
            new Survey.Cell(-1056,32,68,0,8,8,8,1,3)),List.of(new Survey.Hub(0,0,0,303,0)));
        var gson=new Gson();
        for(int direction=0;direction<4;direction++)for(int purpose=1;purpose<=3;purpose++){
            var m=new Expanse();var r=m.realms[0];int x=-802,z=26;
            r.next=0;int old=r.wood;
            var before=gson.toJson(m);
            ok(m.pin(geo,k->false,x,z,purpose,direction,false)==READY);
            ok(m.pin(geo,k->true,x,z,purpose,direction,false)==NO_SITE);
            ok(m.pin(geo,k->false,900,z,purpose,direction,false)==NO_SITE);
            ok(before.equals(gson.toJson(m)));
            m.govern(10,false);ok(m.pin(geo,k->false,x,z,purpose,direction,true)==BLOCKED);
            m.govern(80,false);r.wood=0;ok(m.pin(geo,k->false,x,z,purpose,direction,true)==SUPPLIES);
            r.wood=old;ok(m.pin(geo,k->false,x,z,purpose,direction,true)==READY);
            ok(!m.charter&&r.launches==1&&m.towns.size()==1);
            var t=m.town(1);ok(t.pinned&&t.purpose==purpose&&t.x==x&&t.z==z&&t.azimuth==direction);
            t.stage=1;t.residents=4;t.claimed=true;
            m.unsuitable(geo,t,"private",k->false);ok(t.frozen&&!t.awaitingSite()&&t.reroutes==0&&t.x==x);
            var saved=gson.fromJson(gson.toJson(m),Expanse.class);saved.validate();var after=saved.town(1);
            ok(after.pinned&&after.frozen&&after.x==x&&after.z==z&&after.azimuth==direction);
            ok(!after.permitsRank());after.autonomy=1;after.allowance=after.nextBill();
            ok(!after.permitsRank());after.permittedRanks=4;ok(after.permitsRank());
            after.allowance--;ok(!after.permitsRank());after.commission=2;ok(after.permitsRank());
            after.commission=0;after.stage=4;after.allowance=1024;after.permittedRanks=28;
            ok(!after.permitsRank());after.autonomy=0;ok(after.permitsRank());
        }
        ok(new Expanse.Town().autonomy==0);
        System.out.println("BLD-01/03/06/07 targeted charters, refusal, reload and approval checks="+checks);
    }
}
