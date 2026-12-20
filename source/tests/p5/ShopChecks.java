package realm.kingdoms;

import java.util.UUID;
import static realm.kingdoms.Goods.*;

public final class ShopChecks {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var stock=new Stockroom();stock.opening();
        var a=new UUID(1,0);var b=new UUID(0,1); // colliding UUID hashes
        check(stock.admit(a,"home/40",9,2,3,FARMER));
        check(stock.admit(b,"home/41",9,2,3,FARMER));
        var shop=stock.traders.get(a);
        var second=stock.traders.get(b);
        var breadKey=new Stockroom.Key(9,Stockroom.PERSONAL,"buy_bread",a);
        var bidKey=new Stockroom.Key(9,Stockroom.PERSONAL,"sell_carrot",a);
        check(shop!=second&&shop.cash==second.cash&&shop.count("bread")==36&&second.count("bread")==36);
        long bank=stock.grants.get(3).cash;
        int starter=stock.grants.get(3).count("bread");
        check(stock.admit(a,"home/40",9,99,3,FARMER)&&stock.grants.get(3).cash==bank&&stock.grants.get(3).count("bread")==starter);
        var bread=get(3,"buy_bread");
        shop.goods.put("bread",2);
        for(int i=0;i<3;i++){
            var q=stock.quote(9,0,a,3,bread,20L*i,false,0);
            check(stock.sellable(breadKey,bread,q.bin().left(),9)==0&&shop.count("bread")==2);
            check(!stock.covers(breadKey,bread,1,11,1));
        }
        long opening=shop.cash;
        check(stock.supply(a,"bread",1)==1&&stock.sellable(breadKey,bread,12,9)==1);
        check(stock.covers(breadKey,bread,1,11,1));stock.settle(breadKey,3,bread,1,11,1);
        check(shop.cash==opening+10&&stock.duties[3]==1&&shop.count("bread")==0);
        check(!stock.covers(breadKey,bread,1,11,1));
        var sell=get(3,"sell_carrot");
        shop.cash=7;
        check(stock.sellable(bidKey,sell,10,7)==1&&stock.covers(bidKey,sell,1,-7,0));
        stock.settle(bidKey,3,sell,1,-7,0);
        check(shop.cash==0&&shop.count("carrot")==8&&!stock.covers(bidKey,sell,1,-7,0));
        check(stock.sellable(bidKey,sell,10,7)==0);
        shop.cash=1000;
        check(stock.supply(a,"carrot",Integer.MAX_VALUE)==Stockroom.CAPACITY-8&&
            stock.sellable(bidKey,sell,10,7)==0&&!stock.covers(bidKey,sell,1,-7,0));
        check(second.cash==Stockroom.STAKE&&second.count("bread")==36&&second.count("carrot")==0);
        check(stock.admit(a,"home/40",9,200,3,FARMER)&&shop.count("bread")==0);
        UUID heir=new UUID(2,3);
        check(stock.admit(heir,"home/40",9,2,3,FARMER)&&stock.traders.get(heir)==shop);
        check(stock.grants.get(3).cash==bank&&stock.grants.get(3).count("bread")==starter);
        check(!stock.admit(a,"home/40",9,2,3,FARMER));
        check(stock.admit(new UUID(2,4),"child/family",9,3,3,FARMER)&&stock.grants.get(3).cash==bank);
        var alternate=stock.quote(9,0,b,3,bread,40,false,0);
        stock.store(alternate.take(3));
        check(stock.quote(10,2,b,3,bread,42,false,0).bin().left()==9);
        var old=new Stockroom();
        old.store(new Stockroom.Shelf(new Stockroom.Key(9,3,bread.id()),new Stockroom.Bin(3,2,0,20,false)));
        old.inherit();
        check(old.count(9,null,"bread")==6&&old.count(9,null,"wheat")==0&&old.count(21,null,"bread")==0);
        var sparse=new Stockroom();
        sparse.store(new Stockroom.Shelf(breadKey,new Stockroom.Bin(3,2,0,20,false)));
        sparse.inherit();
        check(sparse.admit(a,"home/40",9,0,3,FARMER)&&sparse.admit(b,"home/41",9,0,3,FARMER));
        check(sparse.traders.get(a).count("bread")==6&&sparse.traders.get(b).count("bread")==36);
        check(sparse.traders.get(a).cash==Stockroom.STAKE&&sparse.traders.get(b).cash==Stockroom.STAKE);
        var late=sparse.quote(9,2,a,3,bread,4000,false,0);
        check(sparse.sellable(late.key(),bread,late.bin().left(),9)==2);
        System.out.println("P5 merchant cash and goods isolated, successor inherits actual stock; sparse v4 exact 6 vs 36 PASS");
        System.out.println("P5 FIN-02/03 2+1 loaves, two quota changes, new keeper, finite bids, 11=10+1, exact historical shelf PASS");
    }
}
