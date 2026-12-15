package realm.kingdoms;

import java.util.*;
import java.math.*;
import static realm.kingdoms.Goods.*;

final class GoodsChecks {
    static long checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("goods check "+checks);}
    static void invalid(Runnable run){try{run.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){}}
    static int reference(Line line,int base,int rep,int duty,boolean scarce,int left){
        int pressure=(line.food()&&scarce?10:0)+(line.kind()==Kind.BUY&&left*4<line.limit()?5:0);
        var n=BigDecimal.valueOf(base);
        for(int factor:new int[]{line.percent(),100+pressure,100+rep,10000+duty})n=n.multiply(BigDecimal.valueOf(factor));
        return n.movePointLeft(10).setScale(0,RoundingMode.CEILING).intValueExact();
    }
    record Route(int from,int to,String item,int lots,int margin){int net(){return lots*margin;}}
    static void pricing(){
        List<Route> routes=new ArrayList<>();
        for(int h=0;h<=10;h++){
            int coverage=0;boolean common=false;
            for(var line:lines(h)){
                coverage|=line.services();
                if(line.kind()==Kind.SELL&&(line.services()&FARM)!=0&&line.standing()==0)common=true;
                if(line.kind()==Kind.CHANGE)continue;
                for(int rep:new int[]{-20,-18,-12,-6,0,12,24})for(int duty:new int[]{0,125,500,1000,10000})
                    for(boolean hungry:new boolean[]{false,true})for(int n=0;n<=line.limit();n++){
                        Price value=price(line,27,rep,duty,hungry,n);
                        check(value.unit()>0&&value.tax()>=0&&value.tax()<value.unit());
                        if(line.bid())check(value.tax()==0&&value.unit()==line.base()+(line.kind()==Kind.ORDER&&hungry&&line.food()?2:0));
                        else {
                            int base=line.kind()==Kind.REPAIR?27:line.base();
                            check(value.unit()==reference(line,base,rep,duty,hungry,n));
                            check(value.unit()-value.tax()==reference(line,base,rep,0,hungry,n));
                        }
                    }
                if(line.kind()!=Kind.BUY)continue;
                int best=price(line,0,-20,0,false,line.limit()).unit();
                for(int peer=0;peer<=10;peer++)for(var bid:lines(peer))if(bid.bid()&&line.item().equals(bid.item())){
                    int ceiling=price(bid,0,0,0,true,bid.limit()).unit();
                    if(peer==h)check(best*bid.count()>ceiling*line.count());
                    else if(peer>=1&&peer<=7&&h>=1&&h<=7&&line.count()==bid.count()){
                        int normal=price(line,0,0,0,false,line.limit()).unit();
                        int offer=price(bid,0,0,0,false,bid.limit()).unit();
                        if(offer>normal)routes.add(new Route(h,peer,line.item(),Math.min(line.limit(),bid.limit()),offer-normal));
                    }
                }
                // Include single-stick trades and glass -> panes with a
                // maximally discounted villager. One emerald per output.
                int outputs=switch(line.item()){
                    case "spruce_log"->8*line.count();
                    case "glass"->(16*line.count()+5)/6;
                    default->line.count();
                };
                Line jewels=get(h,"sell_emerald");
                check(best*jewels.count()>outputs*jewels.base());
            }
            check(common&&coverage==ALL);
        }
        routes.sort(Comparator.comparingInt(Route::net).reversed());
        for(int i=0;i<3;i++)System.out.println("Neutral restocked route "+routes.get(i)+" copper "+routes.get(i).net());
        // Local forging an iron pickaxe costs at least three iron. Repaired
        // resale cannot profit from this loop. Broken or named tools fail
        // the in-game exact input check, tested separately with Forge.
        check(get(3,"sell_iron_pickaxe").base()*4<get(3,"order_iron_ingot").base()*3);
        for(int h=0;h<=10;h++)check(get(h,"buy_emerald")==null);
    }
    static void route(){
        var book=new Stockroom();
        var kelp=get(9,"sell_kelp");
        check(kelp.bid()&&kelp.count()==8&&kelp.limit()==10&&kelp.base()==8);
        var sea=new Stockroom();
        var last=sea.quote(27,1,9,kelp,1,false,0);
        sea.store(last.take(10));
        check(sea.quote(27,2,9,kelp,19,false,0).bin().left()==0);
        check(sea.quote(27,2,9,kelp,20,false,0).bin().left()==10);
        Line wheat=get(3,"buy_wheat"),order=get(7,"order_wheat"),light=get(7,"sample");
        var stall=book.quote(9,3,3,wheat,1,false,0);
        var request=book.quote(21,4,7,order,1,false,8700);
        check(stall.bin().left()==10&&request.bin().left()==10);
        check(request.bin().due()==187&&request.key().stall()==-1);
        int[] purse=new int[36];purse[0]=65;
        int grain=wheat.units(10);
        int cost=price(wheat,0,0,0,false,10).total(10);
        purse=Wallet.settle(purse,cost,3);book.store(stall.take(10));
        check(cost==80&&grain==160&&Wallet.total(purse)==20);
        check(book.quote(9,3,3,wheat,3,false,0).bin().left()==0);
        check(book.quote(9,4,3,wheat,3,false,0).bin().left()==10);
        var reloaded=new Stockroom();
        book.entries().forEach((k,v)->reloaded.store(new Stockroom.Shelf(k,v)));
        for(int n:new int[]{6,4}){
            var arrival=reloaded.quote(21,6,7,order,80,true,8700);
            check(!arrival.bin().shortage());
            int tender=price(order,0,0,0,arrival.bin().shortage(),arrival.bin().left()).total(n);
            grain-=order.units(n);purse=Wallet.settle(purse,-tender,0);
            reloaded.store(arrival.take(n));
            check(grain==(n==6?64:0)&&Wallet.total(purse)==(n==6?98:150));
        }
        var spent=reloaded.quote(21,55,7,order,186,true,100);
        check(spent.bin().left()==0&&spent.bin().due()==187);
        invalid(()->spent.take(1));
        check(light.item().equals(LAMP));
        purse=Wallet.settle(purse,price(light,0,0,0,false,6).total(1),1);
        check(Wallet.total(purse)==105);
        var renewed=reloaded.quote(21,4,7,order,187,true,8700);
        check(renewed.bin().left()==10&&renewed.bin().shortage()&&renewed.bin().opened()==187);
        System.out.println("Route 100 -> 20 (+160 wheat) -> 98 (64 wheat) -> 150 -> 105 (+1 chandelier)");
        invalid(()->wheat.units(0));invalid(()->wheat.units(-1));invalid(()->wheat.units(65));
        invalid(()->price(wheat,0,-21,0,false,1));invalid(()->price(wheat,0,0,Integer.MAX_VALUE,false,1));
        invalid(()->reloaded.quote(9,-1,3,wheat,0,false,0));
        invalid(()->new Stockroom.Shelf(stall.key(),new Stockroom.Bin(3,20,0,20,false)));
        invalid(()->new Stockroom.Shelf(new Stockroom.Key(9,0,"garbage"),stall.bin()));
        invalid(()->new Stockroom.Shelf(new Stockroom.Key(9,0,order.id()),request.bin()));
    }
    static void longRun(){
        var book=new Stockroom();
        var random=new Random(0x43210);
        var item=get(1,"buy_spruce_log");var gem=get(1,"sell_emerald");
        int stock=item.limit(),budget=gem.limit(),maxEarned=0,revenue=0,total=0;
        for(int turn=0;turn<=20_000;turn++){
            if(turn%20==0){
                stock=Math.min(item.limit(),stock+item.refill());
                budget=gem.limit();maxEarned=Math.max(maxEarned,revenue);total+=revenue;revenue=0;
            }
            if(random.nextInt(6)==0){
                var q=book.quote(3,20,1,item,turn,false,0);
                check(q.bin().left()==stock);
                int n=random.nextInt(1,5);
                if(stock>=n){book.store(q.take(n));stock-=n;}
            }
            var bid=book.quote(3,random.nextInt(24),1,gem,turn,false,0);
            check(bid.bin().left()==budget);
            if(budget>0){book.store(bid.take(1));budget--;revenue++;}
        }
        check(book.quote(3,20,1,item,2_000_000_000L,false,0).bin().left()==item.limit());
        check(book.entries().size()==2&&maxEarned==8&&total==8_000);
        System.out.printf("20,000 watches, emerald intake limited to %d copper/period across 24 stalls, %d total in 1,000 periods%n",maxEarned,total);
    }
    public static void main(String[] args){
        pricing();route();longRun();
        System.out.printf("ECO-02 %,d assertions%n",checks);
    }
}
