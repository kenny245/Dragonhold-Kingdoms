package realm.kingdoms;

import com.google.gson.Gson;
import java.util.List;
import static realm.kingdoms.Expanse.*;

public final class SupplyChecks {
    private static void check(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
    private static final Survey EMPTY=new Survey(42L,List.of(),List.of(new Survey.Hub(0,0,0,287,0)));
    private static void idle(boolean permit){
        var sim=new Expanse();
        sim.permit(permit);
        for(int i=1;i<=400;i++){
            var r=sim.realms[0];
            int food=r.grain,money=r.treasury;
            sim.advance(EMPTY,x->true,false);
            check(r.grain<=food&&r.wood==76&&r.stone==45&&r.treasury<=money,"unearned production");
            check(sim.towns.isEmpty()&&r.harvest==0&&r.received==0&&r.forage==0,"unearned deposit");
            if(i==10||i==160||i==400){
                System.out.println("FIN-01 seed 42 permit="+permit+" turn="+i+" "+r.balance()+" men="+r.men);
                var gson=new Gson();
                sim=gson.fromJson(gson.toJson(sim),Expanse.class);sim.validate();
            }
        }
    }
    private static void shipment(boolean blocked,boolean funded,boolean supplied){
        var sim=new Expanse();sim.permit(true);
        var town=new Town();
        town.id=1;town.stage=town.made=3;town.name="dock";town.x=1010;town.z=1470;
        town.residents=4;town.surveyed=true;town.frozen=true;
        sim.towns.add(town);
        var order=new Journey();
        order.id=1;order.house=0;order.supplier=1;order.role=1;order.amount=15;
        order.base=1;order.start=0;order.arrival=1;order.finish=2;
        order.fromX=1010;order.fromZ=1470;order.toX=2010;order.toZ=2470;
        sim.journeys.add(order);
        var buyer=sim.realms[0];var seller=sim.realms[1];
        // Isolate the shipment from ordinary recruitment and household costs.
        buyer.home=seller.home=44;buyer.men=seller.men=20;
        buyer.grain=20;buyer.treasury=funded?12:0;
        seller.grain=supplied?63:48;
        int from=buyer.grain,to=seller.grain,budget=buyer.treasury,funds=seller.treasury;
        boolean buy=!blocked&&funded&&supplied;
        sim.advance(EMPTY,x->blocked,false);
        check(order.load==(buy?15:0)&&buyer.grain==from&&seller.grain==to-order.load,
            "loading, cargo "+order.load+" buyer "+buyer.grain+" seller "+seller.grain+" relation "+sim.relation(0,1));
        check(buyer.treasury==budget-order.load/3&&seller.treasury==funds+order.load/3,"payment");
        if(buy){
            buyer.accept(1,330,"controlled fill");
            sim.advance(EMPTY,x->false,false);
            check(sim.journeys.size()==1&&order.waiting&&buyer.received==0,"must not clip");
            buyer.issue(330,0,0,"controlled withdrawal");
        }
        sim.advance(EMPTY,x->false,false);
        check(sim.journeys.isEmpty()&&buyer.received==order.load&&buyer.grain==from+order.load,"delivery");
    }
    public static void main(String[] args){
        idle(false);idle(true);
        shipment(false,true,true);shipment(true,true,true);shipment(false,false,true);shipment(false,true,false);
        System.out.println("FIN-04 scarce supplier, road veto, exhausted budget, loaded units and full destination PASS");
    }
}
