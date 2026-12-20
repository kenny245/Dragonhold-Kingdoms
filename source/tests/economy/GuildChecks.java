package realm.kingdoms;

import java.util.*;

import static realm.kingdoms.Goods.*;

public final class GuildChecks {
    static int cases;
    static void check(boolean value,String message){
        cases++;
        if(!value)throw new AssertionError(message);
    }
    static long sum(Stockroom s){
        long n=0;
        for(var shop:s.traders.values())n+=shop.cash+(shop.crate==null?0:shop.crate.paid());
        for(var shop:s.grants.values())n+=shop.cash;
        for(var shop:s.shops.values())n+=shop.cash;
        for(var o:s.guild.offices)n+=o.cash+o.moving;
        for(var tax:s.duties)n+=tax;
        return n;
    }
    static void stock(){
        int lines=0;
        for(int h=0;h<=10;h++){
            var s=new Stockroom();s.opening();
            var id=new UUID(h,1);s.admit(id,"shop",h*3,0,h,ALL);
            var shop=s.traders.get(id);
            s.guild.licence(shop,h,ALL,null,null);
            for(var line:Goods.lines(h))if(line.kind()==Kind.BUY){
                shop.cash=1000;shop.goods.put(line.item(),0);
                long total=sum(s);
                int from=Guild.producer(h,line);
                var source=s.grants.get(from);int initial=source.count(line.item());
                check(s.guild.ship(shop,line,from,2,h!=from),"No replenishment "+h+" "+line.id());
                var cargo=shop.crate;
                check(!s.guild.ship(shop,line,from,2,true)&&cargo!=null&&
                        source.count(line.item())==initial-cargo.units()&&shop.count(line.item())==0&&
                        sum(s)==total,"one source, one escrow");
                s.guild.arrive(shop,false,false);
                check(shop.crate.waiting()==1&&shop.crate.remaining()==2,"blocked");
                s.guild.arrive(shop,true,false);
                check(shop.count(line.item())==0&&shop.crate.remaining()==1,"moving");
                s.guild.arrive(shop,true,false);s.guild.arrive(shop,true,false);
                check(shop.count(line.item())==cargo.units()&&shop.crate==null&&sum(s)==total,"one arrival");
                long prior=s.guild.offices[h].cash;
                s.guild.collect(h,true);s.guild.collect(h,false);
                check(s.guild.offices[h].cash==prior&&s.guild.offices[h].moving==cargo.tax()&&sum(s)==total,"unpaid tax");
                s.guild.collect(h,true);s.guild.collect(h,true);
                check(s.guild.offices[h].cash==prior+cargo.tax()&&sum(s)==total,"receipt once");
                lines++;
            }
        }
        System.out.println("Guild imports: "+lines+" physical catalogue rows, one loading, route closure, duty in transit, exact cash PASS");
    }
    static void craft(){
        var s=new Stockroom();s.opening();
        int i=0;
        for(var bill:Guild.BILLS){
            var id=new UUID(1,++i);
            check(s.admit(id,"shop/"+i,0,0,0,bill.role()),"craft keeper");
            var shop=s.traders.get(id);s.guild.licence(shop,0,bill.role(),null,null);
            var product=Goods.get(0,bill.id());
            check(Goods.offered(product,bill.role(),0,0),"occupational output");
            for(var input:bill.inputs().entrySet())
                check(Goods.lines(0).stream().anyMatch(line->line.bid()&&line.item().equals(input.getKey())&&
                    Goods.offered(line,bill.role(),0,0)),"cannot acquire "+input.getKey()+" for "+bill.id());
            shop.goods.put(product.item(),0);
            check(Guild.planned(shop)==null,"no free materials");
            shop.goods.putAll(bill.inputs());
            check(Guild.planned(shop)==bill,"wrong bill "+bill.id());
            check(!s.guild.make(shop,bill,0,false)&&shop.work!=null&&shop.count(product.item())==0,"work needed");
            for(var item:bill.inputs().keySet())check(shop.count(item)==0,"inputs placed with job");
            for(int j=1;j<bill.strokes();j++)check(s.guild.make(shop,bill,0,false)==(j==bill.strokes()-1),"finish once");
            check(shop.count(product.item())==product.count()&&shop.work==null&&Guild.planned(shop)==null,"one real batch");
            shop.goods.putAll(bill.inputs());
            s.guild.make(shop,bill,0,false);s.guild.licence(shop,0,CLERIC,null,null);
            check(shop.work==null,"job change");
            for(var item:bill.inputs().keySet())check(shop.count(item)==bill.inputs().get(item),"unused material returned");
        }
        System.out.println("Workshop: "+i+" v1 bills, occupation filters, hands-on work, interruption and refund PASS");
    }
    static void opening(){
        var s=new Stockroom();s.opening();
        var father=new UUID(2,3);var mother=new UUID(3,2);var child=new UUID(1,1);
        long sum=sum(s);
        s.admit(father,"home/f",0,0,0,FARMER);s.admit(mother,"home/m",0,0,0,ARMORER);
        s.admit(child,"child/"+child,0,0,0,FARMER);
        var shop=s.traders.get(child);
        check(shop.cash==0&&shop.goods.isEmpty(),"a name is not a grant");
        s.guild.licence(shop,0,FARMER,father,mother);
        check(sum(s)==sum&&shop.cash==120&&shop.count("bread")==3&&shop.count("iron_helmet")==0&&
            s.traders.get(father).count("bread")==33&&s.traders.get(father).cash==420&&
            s.traders.get(mother).cash==420,"real family debit, valid line only");
        shop.cash=0;shop.goods.clear();long rest=sum(s);
        for(int i=0;i<4;i++)s.guild.licence(shop,0,i%2==0?FARMER:ARMORER,father,mother);
        check(shop.goods.isEmpty()&&shop.cash==0&&sum(s)==rest,"not a repeatable stake");
        check(!s.guild.ship(shop,Goods.get(0,"buy_iron_helmet"),7,1,true),"cannot import without money");
        var origin=s.grants.get(7);
        shop.cash=200;var product=Goods.get(0,"buy_iron_helmet");
        origin.goods.put(product.item(),0);
        check(!s.guild.ship(shop,product,7,1,true),"exhausted supplier");
        origin.goods.put(product.item(),1);
        for(int test=0;test<2;test++){
            s.guild.licence(shop,0,ARMORER,father,mother);
            long before=sum(s);
            check(s.guild.ship(shop,product,7,1,true),"one shipment");
            if(test==0)for(int k=0;k<Guild.MAX_WAIT;k++)s.guild.arrive(shop,false,false);
            else {s.guild.licence(shop,3,ARMORER,father,mother);s.guild.arrive(shop,true,false);}
            check(sum(s)==before&&origin.count(product.item())==1&&shop.count(product.item())==0&&shop.cash==200&&
                shop.crate==null,"blocked road or ownership change returns goods and escrow");
        }
        System.out.println("Family shop: no childhood stake, real family debit, one licence, failed orders and flag change PASS");
    }
    static void carrier(){
        var s=new Stockroom();s.opening();
        var id=new UUID(4,6);
        check(s.admit(id,"shop/wool",0,0,0,SHEPHERD),"wool trader");
        var shop=s.traders.get(id);var factor=s.grants.get(0);
        // Controlled beginning after prior expenses. A lot of 16 wool costs 2 copper.
        shop.cash=4;
        var line=Goods.get(0,"sell_white_wool");
        var key=new Stockroom.Key(0,Stockroom.PERSONAL,line.id(),id);
        long initial=sum(s);
        s.settle(key,0,line,2,-4,0);
        check(s.guild.backhaul(shop,1)&&sum(s)==initial-4&&shop.cash==0&&shop.count("white_wool")==0&&
                shop.crate.units()==32&&shop.crate.price()==2&&shop.crate.backhaul(),"paid only on arrival");
        s.guild.arrive(shop,false,true);
        check(shop.cash==0&&factor.count("white_wool")==0&&shop.count("white_wool")==32&&sum(s)==initial-4,"return to sender");
        long intact=factor.cash;
        factor.cash=0;
        check(!s.guild.backhaul(shop,1)&&shop.count("white_wool")==32,"no buyer capital");
        factor.cash=intact;
        factor.goods.put("white_wool",Stockroom.CAPACITY);
        check(!s.guild.backhaul(shop,1),"storage full");
        factor.goods.remove("white_wool");
        check(s.guild.backhaul(shop,2),"new contract");
        for(int i=0;i<3;i++)s.guild.arrive(shop,true,false);
        check(shop.cash==2&&factor.count("white_wool")==32&&sum(s)==initial-4&&
              s.sellable(key,line,10,2)==1&&shop.count("white_wool")==0,"bounded purchasing power recovered");
        System.out.println("Cash recovery: 32 wool for 4, return sales for 2, no second pay, released order, empty buyer and full stock PASS");
    }
    public static void main(String[] args){
        stock();craft();opening();carrier();
        System.out.println("P5.1 / P5.4 independent checks "+cases+" PASS");
    }
}
