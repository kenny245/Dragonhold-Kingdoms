package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Goods.*;

/** ECO-02: local kingdom retail -> processing -> villager -> kingdom bid.
 * Separate from production pricing and from self-sustaining vanilla trades.
 * No farms, mining, outside materials or price changes to village offers. */
final class BarterChecks {
    private static int checks;
    private static void check(boolean ok,String detail){
        checks++;if(!ok)throw new AssertionError(detail);
    }
    private static int neutral(int origin,String id,int lots){
        var line=get(origin,id);
        return price(line,0,0,0,false,line.limit()).total(lots);
    }
    private static void previousLoops(){
        // Reproduce the old positive margins using the actual 1.18.2 batches.
        int sticks=get(1,"buy_spruce_log").units(1)*4/2*4;
        int bricks=sticks/32*10;
        check(bricks==20&&neutral(1,"order_brick",bricks/8)-neutral(1,"buy_spruce_log",1)==18,"sticks / mason");
        int panes=get(6,"buy_glass").units(4)/6*16;
        int apples=Math.min(6,panes/11)*4;
        check(apples==24&&neutral(6,"sell_apple",apples/4)-neutral(6,"buy_glass",4)==30,"panes / farmer");
        // One cured farmer takes 14 wheat. Two uncursed enchanted picks
        // combined in a crafting grid yield one plain full-durability pick.
        int picks=get(3,"buy_wheat").units(2)/14/2;
        check(picks==1&&neutral(3,"sell_iron_pickaxe",picks)-neutral(3,"buy_wheat",2)==2,"tool repair");
        // Deep discounts: 36 boots smelt to 36 nuggets, using 24 planks
        // or 24 bookshelves as fuel. 18 planks craft the 36 required sticks.
        check(get(4,"buy_spruce_log").units(2)*4>=18+24&&
            neutral(4,"sell_iron_ingot",1)-neutral(4,"buy_spruce_log",2)==1,"local salvage");
        check(get(3,"buy_wheat").units(4)>=36+24&&
            neutral(3,"order_iron_ingot",1)-neutral(3,"buy_wheat",4)==4,"ordered salvage");
    }

    // An upper bound with the best discount, allowing partial lots and
    // ignoring caps and fuel costs. Each modeled round trip must lose
    // value before rounding. Review new items against 1.18.2 trades and
    // recipes instead of silently assuming they cannot be processed.
    private record Ratio(int out,int in){}
    private static Ratio emeralds(Line product){
        return switch(product.item()){
            case "spruce_log"->new Ratio(8,1); // 1 log -> 4 planks -> 8 sticks
            case "bookshelf"->new Ratio(3,1); // three books after breaking the shelf
            case "glass"->new Ratio(16,6);     // 6 glass -> 16 panes
            case "baked_potato","fishing_rod","shears","blue_carpet","arrow","bow",
                "map","writable_book","redstone","glowstone_dust","stone_bricks","bricks","cooked_chicken",
                "leather_boots","iron_helmet","shield","iron_sword","iron_axe",
                "bread","cooked_beef","iron_pickaxe","iron_shovel","saddle","lead","book","enchanted_book",
                "amethyst_shard","quartz_pillar","leather","wheat","honey_bottle","fern","cooked_cod",
                "ink_sac","terracotta","brick","orange_dye","raw_iron","iron_ingot","coal","blackstone"->new Ratio(1,1);
            default->{
                if(!Set.of("sample","masterwork","chart").contains(product.id()))
                    throw new AssertionError("Review new local supply "+product.id());
                yield new Ratio(0,1);
            }
        };
    }
    private static Ratio proceeds(int h,Line bid){
        return switch(bid.item()){
            case "emerald","paper","white_wool"->new Ratio(1,1); // also allow wandering trader cane
            case "kelp"->new Ratio(1,2); // A wandering trader can reduce the three-emerald price to two.
            case "brick"->new Ratio(10,1);
            case "apple"->new Ratio(4,1);
            case "iron_pickaxe"->new Ratio(1,2);
            case "iron_ingot"->new Ratio(1,9);
            case "iron_hoe"->{
                // No 1.18.2 villager supplies iron hoes, sticks, logs,
                // planks or bamboo. Smelting armor alone cannot craft a hoe.
                for(var line:lines(h))if(line.kind()==Kind.BUY)
                    check(!line.item().matches(".*_(log|wood|planks)|stick|bamboo|iron_hoe"),"hoe material "+line.id());
                yield new Ratio(0,1);
            }
            // No uncolored terracotta from a mason, no raw metal from a
            // furnace, and butchers only buy berries. Growing is external.
            case "potato","cod","salmon","mutton","feather","flint","ink_sac","glow_ink_sac","rotten_flesh",
                "spider_eye","clay_ball","beef","porkchop","rabbit_hide","raw_copper",
                "raw_iron","terracotta","sweet_berries","oak_log","spruce_log","wheat","leather",
                "cobblestone","stone","carrot","gold_ingot","diamond"->new Ratio(0,1);
            default->throw new AssertionError("Review new local bid "+bid.id());
        };
    }
    private static void allStalls(){
        for(int h=0;h<=10;h++){
            for(var bid:lines(h))if(bid.bid()){
                var result=proceeds(h,bid);
                int ceiling=price(bid,0,24,10000,true,bid.limit()).unit();
                for(var product:lines(h))if(product.kind()==Kind.BUY){
                    int floor=price(product,0,-20,0,false,product.limit()).unit();
                    var gems=emeralds(product);
                    long paid=(long)floor*gems.in*result.in*bid.count();
                    long earned=(long)product.count()*gems.out*result.out*ceiling;
                    check(paid>earned,"Local route "+h+" "+product.id()+" -> "+bid.id());
                }
            }
        }
    }
    private static Collection<Line> menu(int h,Stockroom book,long turn){
        return lines(h,id->{
            var bin=book.entries().get(new Stockroom.Key(h*3,Stockroom.SHARED,id));
            return bin!=null&&turn<bin.due();
        });
    }
    private static Stockroom.Shelf oldShelf(int h,Line line,boolean shortage){
        return new Stockroom.Shelf(Stockroom.legacy(h*3,0,line),
            new Stockroom.Bin(h,line.limit(),0,20,shortage));
    }
    private static void mixedTerms(){
        var book=new Stockroom();
        var older=get(3,"order_iron_ingot");var former=get(3,"sell_iron_pickaxe");
        var order=book.quote(9,2,new UUID(0,1),3,older,7,true,8700);
        book.store(order.take(6));
        book.store(oldShelf(3,former,false).take(1));
        var early=menu(3,book,19);
        check(early.contains(older)&&!early.contains(former)&&!early.contains(get(3,"sell_iron_hoe")),"first period");
        var next=menu(3,book,20);
        check(next.contains(older)&&next.contains(get(3,"sell_iron_hoe")),"order spans ordinary restock");
        var last=book.quote(9,4,new UUID(0,1),3,older,order.bin().due()-1,false,0);
        check(last.equals(order.take(6)),"remaining four promised lots");
        book.store(last.take(4));
        check(menu(3,book,order.bin().due()).equals(lines(3)),"all old terms expired");
        check(book.entries().get(order.key()).left()==0,"old order stays spent");
    }
    private static void rollover(int h,String prior,String replacement,int count,int cost,int cap){
        var old=get(h,prior);var current=get(h,replacement);
        check(old.bid()&&old.kind()==current.kind()&&old.limit()==cap&&old.base()==cost&&old.count()==count,prior);
        check(old.item().equals(prior.substring(prior.indexOf('_')+1))&&old.units(cap)==cap*count,prior+" receipt");
        check(!lines(h).contains(old)&&lines(h).contains(current)&&lines(h,id->false).equals(lines(h)),prior+" fresh world");
        var disputed=lines(h,prior::equals);
        check(!disputed.contains(current)&&disputed.contains(old)==(old.kind()==Kind.ORDER),prior+" unresolved");
        for(boolean shortage:new boolean[]{false,true})for(int used:new int[]{1,cap}){
            var source=new Stockroom();
            var before=old.kind()==Kind.ORDER?source.quote(h*3,4,null,h,old,7,shortage,8700):oldShelf(h,old,shortage);
            source.store(before.take(used));
            var book=new Stockroom();
            source.entries().forEach((key,bin)->book.store(new Stockroom.Shelf(key,bin)));
            long due=before.bin().due();
            var open=menu(h,book,due-1);
            check(open.stream().filter(b->b.kind()==Kind.ORDER).count()==1,prior+" order count");
            check(!open.contains(current)&&open.contains(old)==(old.kind()==Kind.ORDER),prior+" second allowance");
            var kept=book.quote(h*3,9,new UUID(0,1),h,old,due-1,!shortage,1);
            check(kept.bin().equals(before.take(used).bin())&&price(old,0,-20,10000,kept.bin().shortage(),cap-used).unit()==cost,
                prior+" original terms");
            for(long turn:new long[]{due,due+1,2000000}){
                var rows=menu(h,book,turn);
                check(!rows.contains(old)&&rows.contains(current)&&rows.stream().filter(l->l.kind()==Kind.ORDER).count()==1,
                    prior+" retired at "+turn);
            }
            var next=book.quote(h*3,7,new UUID(0,1),h,current,due,!shortage,1);
            check(next.bin().left()==current.limit()&&next.bin().opened()==due,replacement+" start");
            book.store(next.take(1));
            check(book.quote(h*3,9,new UUID(0,1),h,current,due+1,shortage,8700).equals(next.take(1)),replacement+" follows seller");
            check(book.entries().size()==2&&book.entries().get(before.key()).equals(kept.bin()),prior+" unchanged");
        }
    }
    public static void main(String[] args){
        previousLoops();allStalls();mixedTerms();
        rollover(1,"order_brick","order_terracotta",8,16,10);
        rollover(3,"order_iron_ingot","order_raw_iron",4,36,10);
        rollover(3,"sell_iron_pickaxe","sell_iron_hoe",1,18,3);
        rollover(4,"sell_iron_ingot","sell_raw_iron",4,33,6);
        rollover(6,"sell_apple","sell_sweet_berries",4,13,6);
        System.out.printf("ECO-02 %,d barter and CP4/5 rollover assertions; five former loops covered%n",checks);
    }
}
