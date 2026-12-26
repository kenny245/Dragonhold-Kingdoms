package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Goods.*;
import static realm.kingdoms.Stockroom.*;

/** One market ledger owns both ends of wholesale sales, unfinished orders
 * and coin. There is no second copy of a shop's goods in the town ledger. */
final class Guild {
    private final Stockroom stock;
    static final int WAGONS=3,MAX_WAIT=20;
    final Office[] offices=new Office[11];
    long lastRun;
    Guild(Stockroom stock){
        this.stock=stock;
        Arrays.setAll(offices,h->new Office());
    }

    // A graduating household may take one goods lot per occupational line,
    // never the founding allowance. Relatives keep their last lot and 120 copper.
    void licence(Shop shop,int owner,int services,UUID first,UUID second){
        if(shop.owner!=owner||shop.services!=services){
            shop.owner=owner;shop.services=services;stock.changed();
            if(shop.work!=null&&(shop.work.recipe.role&services)==0){
                shop.work.recipe.inputs.forEach((k,n)->shop.goods.merge(k,n,Integer::sum));
                shop.work=null;
            }
        }
        if(shop.established||!shop.post.startsWith("child/")||first==null||second==null||first.equals(second))return;
        var reserve=stock.grants.get(shop.origin);
        var family=new ArrayList<Shop>();
        for(var id:List.of(first,second)){
            var parent=stock.traders.get(id);
            if(parent!=null&&parent!=shop&&parent.site==shop.site)family.add(parent);
        }
        family.add(reserve);
        for(var from:family){
            long ready=from==reserve?from.cash:Math.min(60,Math.max(0,from.cash-120));
            long give=Math.min(ready,Math.max(0,120-shop.cash));
            from.cash-=give;shop.cash+=give;
            for(var line:Goods.lines(shop.origin))if(line.kind()==Kind.BUY&&
                    (line.services()&services&~FACILITIES)!=0&&shop.count(line.item())==0&&
                    from.count(line.item())>=line.count()*(from==reserve?1:2)){
                from.goods.merge(line.item(),-line.count(),Integer::sum);
                shop.goods.put(line.item(),line.count());
            }
        }
        shop.established=true;stock.changed();
    }

    /** The v1 workshop bills are in shop units, not stacks or sales limits.
     * One attendance at a matching workstation supplies one stroke of work. */
    record Recipe(String id,int role,int strokes,Map<String,Integer> inputs){
        boolean ready(Shop shop){
            if((shop.services&role)==0)return false;
            for(var input:inputs.entrySet())if(shop.count(input.getKey())<input.getValue())return false;
            return true;
        }
    }
    static final List<Recipe> BILLS=List.of(
        new Recipe("buy_iron_pickaxe",TOOLSMITH,13,Map.of("raw_iron",3)),
        new Recipe("buy_iron_shovel",TOOLSMITH,8,Map.of("raw_iron",1)),
        new Recipe("buy_iron_sword",WEAPONSMITH,10,Map.of("raw_iron",2)),
        new Recipe("buy_iron_axe",WEAPONSMITH,13,Map.of("raw_iron",3)),
        new Recipe("buy_iron_helmet",ARMORER,15,Map.of("raw_iron",5)),
        new Recipe("buy_shield",ARMORER,12,Map.of("raw_iron",1,"raw_copper",2)),
        new Recipe("buy_stone_bricks",MASON,9,Map.of("cobblestone",8)),
        new Recipe("buy_bricks",MASON,10,Map.of("clay_ball",16)),
        new Recipe("buy_baked_potato",FARMER,6,Map.of("potato",4)),
        new Recipe("buy_cooked_cod",FISHERMAN,6,Map.of("cod",4)),
        new Recipe("buy_cooked_beef",BUTCHER,6,Map.of("beef",2)),
        new Recipe("buy_leather_boots",LEATHERWORKER,10,Map.of("leather",4)),
        new Recipe("buy_arrow",FLETCHER,8,Map.of("flint",2,"feather",2,"oak_log",1)),
        new Recipe("buy_book",LIBRARIAN,7,Map.of("paper",6,"ink_sac",1)),
        new Recipe("buy_map",CARTOGRAPHER,9,Map.of("paper",8,"feather",1)),
        new Recipe("buy_writable_book",SCRIBE,9,Map.of("paper",3,"glow_ink_sac",1))
    );
    record Batch(Recipe recipe,int effort){
        Batch {
            if(effort<1||effort>=recipe.strokes*10)throw new IllegalArgumentException("Bad workshop progress");
        }
    }
    static Recipe planned(Shop shop){
        if(shop.work!=null)return shop.work.recipe;
        Recipe best=null;
        int most=-1;
        for(var bill:BILLS)if(bill.ready(shop)){
            var line=Goods.get(shop.origin,bill.id);
            int shortage=line.limit()-shop.count(line.item())/line.count();
            if(shortage>most&&shop.room(line.item())>=line.count()){
                best=bill;most=shortage;
            }
        }
        return best;
    }
    boolean make(Shop shop,Recipe bill,int skill,boolean hurt){
        if(bill==null||bill!=planned(shop))return false;
        var line=Goods.get(shop.origin,bill.id);
        if(shop.room(line.item())<line.count())return false;
        if(shop.work==null)bill.inputs.forEach((k,n)->shop.goods.merge(k,-n,Integer::sum));
        int effort=(shop.work==null?0:shop.work.effort)+(hurt?6:10)+Math.min(5,Math.max(0,skill)/100);
        stock.changed();
        if(effort<bill.strokes*10){shop.work=new Batch(bill,effort);return false;}
        shop.goods.merge(line.item(),line.count(),Integer::sum);shop.work=null;
        return true;
    }

    /** A paid crate holds both the quantity in transit and the price in
     * escrow. No debit of stock, purse or duty spans two save files. */
    record Crate(int supplier,int buyer,String item,int units,int price,int tax,int remaining,int waiting,boolean backhaul,long depot){
        Crate {
            if(supplier<0||supplier>10||buyer<0||buyer>10||item.isEmpty()||item.length()>96||
                units<1||units>64||price<1||price>100000||tax<0||tax>price||backhaul&&tax!=0||
                remaining<0||remaining>200000||waiting<0||waiting>=MAX_WAIT||
                (remaining==0)!=(depot!=0)||backhaul&&depot!=0)
                throw new IllegalArgumentException("Invalid delivery");
        }
        int paid(){return price+tax;}
    }
    static final class Office {
        long cash,moving,received;
        int from=-1,source=-1;
        final long[] owed=new long[11];
    }

    // A sale never mints a second copy of the included tariff.
    void assess(int owner,int supplier,int amount){
        if(amount==0)return;
        var office=offices[owner];
        office.owed[supplier]=Math.addExact(office.owed[supplier],amount);
        stock.duties[owner]=Math.addExact(stock.duties[owner],amount);
        stock.changed();
    }
    void collect(int owner,boolean open){
        if(!open)return;
        var office=offices[owner];
        if(office.moving>0){
            office.cash=Math.addExact(office.cash,office.moving);
            office.source=office.from;office.received=office.moving;
            office.moving=0;office.from=-1;
            stock.changed();
        }
        if(stock.duties[owner]==0)return;
        for(int offset=1;offset<=11;offset++){
            int source=(office.source+offset)%11;
            if(office.owed[source]==0)continue;
            office.from=source;office.moving=office.owed[source];
            office.owed[source]=0;stock.duties[owner]-=office.moving;
            stock.changed();return;
        }
    }
    boolean coversCash(int amount){
        return amount!=0&&amount>=-23_040_000&&amount<=23_040_000&&
            offices[0].cash+amount>=0&&offices[0].cash+amount<=(1L<<48);
    }
    void moveCash(int amount){
        if(!coversCash(amount))throw new IllegalStateException("Cannot settle this purse");
        offices[0].cash+=amount;stock.changed();
    }

    // The first choice is a producer's region. Its finite charter store
    // also supplies new shops. A regional exclusive always keeps its origin.
    static int producer(int origin,Line line){
        if(line.id().equals("sample")||line.id().equals("masterwork"))return origin;
        return switch(line.item()){
            case "bread","baked_potato","wheat","cooked_beef","cooked_chicken"->3;
            case "book","bookshelf","map","dragonkingdoms:route_chart","writable_book","enchanted_book"->2;
            case "leather","leather_boots","saddle","lead","spruce_log"->1;
            case "arrow","bow","fern","honey_bottle"->4;
            case "fishing_rod","cooked_cod","ink_sac"->5;
            case "stone_bricks","bricks","glass","brick","terracotta","orange_dye","quartz_pillar"->6;
            case "shears","iron_pickaxe","iron_axe","iron_sword","iron_shovel","iron_helmet","shield",
                 "raw_iron","iron_ingot","coal","blackstone"->7;
            default->9;
        };
    }
    static boolean needs(Shop shop,Line line){
        return line.kind()==Kind.BUY&&Goods.offered(line,shop.services,shop.site,shop.origin)&&
            shop.count(line.item())<line.count()*Math.min(2,line.limit())&&shop.room(line.item())>=line.count()&&
            (shop.work==null||!line.id().equals(shop.work.recipe.id));
    }
    static int price(Line line){
        return Math.max(1,(line.base()*line.percent()+199)/200);
    }
    static int duty(int price,boolean taxable,boolean merchantRepublic){
        if(!taxable)return 0;
        int divisor=merchantRepublic?25:20;
        return (price+divisor-1)/divisor;
    }
    boolean ship(Shop shop,Line line,int supplier,int watches,boolean taxable){
        return ship(shop,line,supplier,watches,taxable,false);
    }
    boolean ship(Shop shop,Line line,int supplier,int watches,boolean taxable,boolean merchantRepublic){
        if(shop.crate!=null||watches<1||!needs(shop,line))return false;
        var seller=stock.grants.get(supplier);
        int units=line.count(),unit=price(line);
        int lots=Math.min(Math.min(64/units,line.refill()),
            Math.min(seller.count(line.item())/units,shop.room(line.item())/units));
        for(int n=lots;n>0;n--){
            int price=n*unit;
            int duty=duty(price,taxable,merchantRepublic);
            if(shop.cash<price+duty)continue;
            shop.crate=new Crate(supplier,shop.owner,line.item(),units*n,price,duty,watches,0,false,0);
            shop.cash-=price+duty;seller.goods.merge(line.item(),-units*n,Integer::sum);
            stock.changed();return true;
        }
        return false;
    }
    /** A cash-strapped shop can send its own purchased inputs back to
     * the regional factor. Never touch public orders or retail-only lines.
     * The factor pays less than a player's bid and has finite space and cash. */
    boolean backhaul(Shop shop,int watches){return backhaul(shop,watches,shop.origin);}
    boolean backhaul(Shop shop,int watches,int nativeOwner){
        if(shop.crate!=null||watches<1||shop.cash>=60||shop.owner!=nativeOwner)return false;
        var factor=stock.grants.get(shop.origin);
        for(var line:Goods.lines(shop.origin)){
            if(line.kind()!=Kind.SELL||!Goods.offered(line,shop.services,shop.site,shop.origin))continue;
            int count=line.count(),bid=line.base()*3/4;
            if(bid==0)continue;
            int lots=Math.min(64/count,Math.min(shop.count(line.item()),factor.room(line.item()))/count);
            lots=(int)Math.min(lots,factor.cash/bid);
            if(lots<=0)continue;
            shop.crate=new Crate(shop.origin,shop.owner,line.item(),lots*count,lots*bid,0,watches,0,true,0);
            shop.goods.merge(line.item(),-lots*count,Integer::sum);factor.cash-=lots*bid;
            stock.changed();return true;
        }
        return false;
    }
    void hold(Shop shop,long depot){
        var c=shop.crate;
        shop.crate=new Crate(c.supplier,c.buyer,c.item,c.units,c.price,c.tax,0,0,false,depot);
        stock.changed();
    }
    void arrive(Shop shop,boolean clear,boolean lost){
        var c=shop.crate;
        if(c==null)return;
        var factor=stock.grants.get(c.supplier);
        var seller=c.backhaul?shop:factor;
        var buyer=c.backhaul?factor:shop;
        if(c.backhaul&&factor.room(c.item)<c.units)lost=true;
        stock.changed();
        if(lost||shop.owner!=c.buyer||!clear&&c.waiting+1>=MAX_WAIT){
            seller.goods.merge(c.item,c.units,Integer::sum);buyer.cash+=c.paid();shop.crate=null;
        }else if(!clear||c.remaining>1){
            shop.crate=new Crate(c.supplier,c.buyer,c.item,c.units,c.price,c.tax,
                clear?c.remaining-1:c.remaining,clear?0:c.waiting+1,c.backhaul,c.depot);
        }else{
            shop.crate=null;
            buyer.goods.merge(c.item,c.units,Integer::sum);seller.cash+=c.price;
            assess(c.buyer,c.supplier,c.tax);
        }
    }
}
