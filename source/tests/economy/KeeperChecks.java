package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Goods.*;

/** Exercise the same catalogue filter and stock keys used for server quotes. */
final class KeeperChecks {
    private static final UUID A=new UUID(0,1), B=new UUID(1,0); // same hash, different keepers
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static final Set<Set<String>> menus=new HashSet<>();
    private static void shop(String job,String product,String bid){
        int role=profession(job);
        Set<String> ids=new HashSet<>();
        for(var item:lines(0))if(offered(item,role,0,0))ids.add(item.id());
        check(ids.contains(product)&&ids.contains(bid),job+" missing speciality "+ids);
        check(menus.add(ids),job+" duplicates another job's catalogue");
        check(ids.contains("chart")==Set.of("scribe","cartographer").contains(job),job+" chart");
        check(ids.contains("repair")==Set.of("armorer","weaponsmith","toolsmith").contains(job),job+" repair");
        check(ids.contains("mint_silver")==Set.of("cleric","cartographer").contains(job),job+" exchange");
        for(int h=0;h<=10;h++){
            int count=0;
            for(var line:lines(h))if(offered(line,role|FACILITIES,h*3,h))count++;
            check(count<=40,"Too many rows in "+h+" for "+job);
        }
        for(String id:List.of(product,bid)){
            var line=get(0,id);
            var stock=new Stockroom();
            var first=stock.quote(0,0,A,0,line,0,false,0);
            stock.store(first.take(line.limit()));
            var second=stock.quote(0,0,B,0,line,4,false,0);
            check(second.bin().left()==line.limit(),job+" another keeper's "+id);
            stock.store(second.take(1));
            check(stock.entries().size()==2,"private keys");
            check(stock.quote(0,32,A,0,line,19,false,0).bin().left()==0,"same keeper, moved counter");
            check(stock.quote(0,0,B,0,line,19,false,0).bin().left()==line.limit()-1,"second keeper");
            check(stock.quote(0,0,A,0,line,20,false,0).bin().left()==line.refill(),"individual refill");
        }
    }
    public static void main(String[] args){
        check(A.hashCode()==B.hashCode(),"test collision");
        shop("farmer","buy_bread","sell_carrot");
        shop("fisherman","buy_fishing_rod","sell_cod");
        shop("shepherd","buy_shears","sell_white_wool");
        shop("fletcher","buy_arrow","sell_feather");
        shop("librarian","buy_bookshelf","sell_ink_sac");
        shop("cartographer","chart","sell_paper");
        shop("cleric","buy_redstone","sell_rotten_flesh");
        shop("mason","buy_stone_bricks","sell_cobblestone");
        shop("butcher","buy_cooked_beef","sell_beef");
        shop("leatherworker","buy_leather_boots","sell_rabbit_hide");
        shop("toolsmith","buy_iron_pickaxe","sell_oak_log");
        shop("weaponsmith","buy_iron_sword","sell_flint");
        shop("armorer","buy_iron_helmet","sell_raw_copper");
        shop("scribe","buy_writable_book","sell_glow_ink_sac");
        check(profession("none")==0&&profession("nitwit")==0,"unassigned role");
        var order=get(7,"order_wheat");
        var book=new Stockroom();
        var lot=book.quote(21,2,A,7,order,1,false,1200);
        book.store(lot.take(4));
        check(book.quote(21,7,B,7,order,2,false,1200).equals(lot.take(4)),"duplicate order");
        System.out.println("14 distinct menus, 28 isolated sale/purchase limits, UUID collision, moved desks, refill and public order passed");
    }
}
