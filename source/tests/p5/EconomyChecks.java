package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;

public final class EconomyChecks {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static class Dock implements Cooperative.Dock {
        int available,food=60,wood,stone,aid;
        public int emergency(int n){if(food<=12||available==0)return 0;available--;food--;aid++;return 1;}
        public int deliver(int item,int n){
            if(item==1)food+=n;else if(item==2)wood+=n;else stone+=n;
            return n;
        }
    }
    public static void main(String[] args){
        int games=args.length==0?100:Integer.parseInt(args[0]);
        var gson=new Gson();
        long[] missed=new long[2],meals=new long[2],paid=new long[2],days=new long[2];
        int[] empty=new int[2];
        for(int seed=0;seed<games;seed++){
            int scenario=seed%2;
            var rng=new Random(seed);
            var people=new People();var dock=new Dock();
            var market=new Cooperative();people.markets.put(0,market);
            int size=12+rng.nextInt(49);
            for(int i=0;i<size;i++){
                var p=people.register(new UUID(rng.nextLong(),rng.nextLong()),"test/"+i,0,1);
                p.account.role=i%6<3?i%6+1:0;
                if(i%5==1){
                    var spouse=people.at(0).get(i-1);
                    p.partner=spouse.id;spouse.partner=p.id;
                }
                if(i%5==2){
                    p.first=people.at(0).get(i-2).id;p.adult=Long.MAX_VALUE;
                }
            }
            long eaten=0;
            for(int t=1;t<=600;t++){
                long now=t*1200L;
                boolean open=scenario==0||t<201||t>260;
                var town=people.at(0);dock.available=Math.max(1,size/20);
                for(var p:town){
                    if(p.account.role!=0&&rng.nextInt(100)==0)p.account.delivered+=2;
                    p.body.advance(1200,t%20>=12?Body.Effort.SLEEP:t%20<4?Body.Effort.WORK:Body.Effort.IDLE,true);
                }
                market.step(people,town,t,now,open,new Cooperative.Capacity(4,2,2,2),dock);
                market.step(people,town,t,now,open,new Cooperative.Capacity(4,2,2,2),dock);
                long copper=market.till+market.relief,food=market.bread;
                for(var p:town){
                    if(p.body.hungry){
                        if(Cooperative.serve(people,p,now)){meals[scenario]++;eaten++;}
                        else if(p.body.energy==0)missed[scenario]++;
                    }
                    var a=p.account;
                    check(a.cash>=0&&a.pantry>=0&&a.cash==9+a.income-a.spent);
                    copper+=a.cash;
                }
                check(market.valid());
                check(copper==30*size&&market.till>=0&&market.relief>=0);
                for(var p:town)food+=p.account.pantry;
                check(food+eaten+market.exported==market.produced+dock.aid);
                if(t==300&&seed%10<2){
                    people=gson.fromJson(gson.toJson(people),People.class);people.rebuild();
                    market=people.markets.get(0);check(market.last==t);
                }
            }
            check(dock.wood>0&&dock.stone>0);
            if(market.till==0)empty[scenario]++;
            paid[scenario]+=market.sales;days[scenario]+=30L*size;
        }
        check(missed[0]==0&&empty[0]==0);
        for(int i=0;i<2;i++)System.out.printf("blockade=%s personDays=%d meals=%d zeroEnergyWatches=%d sales=%d emptyTills=%d%n",
            i==1,days[i],meals[i],missed[i],paid[i],empty[i]);
    }
}
