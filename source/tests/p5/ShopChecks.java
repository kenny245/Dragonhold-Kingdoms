package realm.kingdoms;

import java.util.UUID;
import static realm.kingdoms.Goods.*;

public final class ShopChecks {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var stock=new Stockroom();stock.opening();
        var shop=stock.shops.get(9);
        var bread=get(3,"buy_bread");
        shop.goods.put("bread",2);
        for(int i=0;i<3;i++){
            var q=stock.quote(9,0,new UUID(0,i+1),3,bread,20L*i,false,0);
            check(stock.sellable(9,bread,q.bin().left(),9)==0&&shop.count("bread")==2);
            check(!stock.covers(9,bread,1,11,1));
        }
        long opening=shop.cash;
        check(stock.supply(9,"bread",1)==1&&stock.sellable(9,bread,12,9)==1);
        check(stock.covers(9,bread,1,11,1));stock.settle(9,3,bread,1,11,1);
        check(shop.cash==opening+10&&stock.duties[3]==1&&shop.count("bread")==0);
        check(!stock.covers(9,bread,1,11,1));
        var sell=get(3,"sell_carrot");
        shop.cash=7;
        check(stock.sellable(9,sell,10,7)==1&&stock.covers(9,sell,1,-7,0));
        stock.settle(9,3,sell,1,-7,0);
        check(shop.cash==0&&shop.count("carrot")==8&&!stock.covers(9,sell,1,-7,0));
        check(stock.sellable(9,sell,10,7)==0);
        shop.cash=1000;
        check(stock.supply(9,"carrot",Integer.MAX_VALUE)==Stockroom.CAPACITY-8&&
            stock.sellable(9,sell,10,7)==0&&!stock.covers(9,sell,1,-7,0));
        var old=new Stockroom();
        old.store(new Stockroom.Shelf(new Stockroom.Key(9,3,bread.id()),new Stockroom.Bin(3,2,0,20,false)));
        old.inherit();
        check(old.count(9,"bread")==6&&old.count(9,"wheat")==0&&old.count(21,"bread")==0);
        System.out.println("P5 FIN-02/03 2+1 loaves, two quota changes, new keeper, finite bids, 11=10+1, exact historical shelf PASS");
    }
}
