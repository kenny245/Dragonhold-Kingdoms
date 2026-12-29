package realm.kingdoms;

import java.util.*;
import java.util.function.Predicate;

/**
 * Merchant-side catalogue. Identifiers, never list offsets, are saved.
 * Keepers carry their own goods alongside the services of their assigned shop.
 * The price table is independent of Minecraft registries and player data.
 */
public final class Goods {
    public static final int FARM=1,SMITH=2,INN=4,STABLE=8,BOOKS=16,GUILD=32,JEWEL=64,WORKSHOP=128,EXCHANGE=256;
    // Low bits come from the building. A staffed counter adds one occupation.
    public static final int FACILITIES=511;
    static final int FARMER=1<<9,FISHERMAN=1<<10,SHEPHERD=1<<11,FLETCHER=1<<12,
        LIBRARIAN=1<<13,CARTOGRAPHER=1<<14,CLERIC=1<<15,MASON=1<<16,BUTCHER=1<<17,
        LEATHERWORKER=1<<18,TOOLSMITH=1<<19,WEAPONSMITH=1<<20,ARMORER=1<<21,SCRIBE=1<<22;
    public static final int ALL=(SCRIBE<<1)-1,MAX_LOTS=64,MAX_SPLIT=Wallet.SIZE*Wallet.STACK/100;
    static int profession(String job){
        return switch(job){
            case "farmer"->FARMER;case "fisherman"->FISHERMAN;case "shepherd"->SHEPHERD;
            case "fletcher"->FLETCHER;case "librarian"->LIBRARIAN;case "cartographer"->CARTOGRAPHER;
            case "cleric"->CLERIC;case "mason"->MASON;case "butcher"->BUTCHER;
            case "leatherworker"->LEATHERWORKER;case "toolsmith"->TOOLSMITH;
            case "weaponsmith"->WEAPONSMITH;case "armorer"->ARMORER;case "scribe"->SCRIBE;
            default->0;
        };
    }
    // Old professions keep precisely the direction they offered in this
    // country. Only the regional line can quote the fungible article now.
    static Line predecessor(int origin,Line line){
        if(!line.id.startsWith("ask_")&&!line.id.startsWith("bid_"))return null;
        return TABLE.get(origin).get((line.bid()?"sell_":"buy_")+line.item);
    }
    public static int services(Line line,int origin){
        if(!line.id.startsWith("ask_")&&!line.id.startsWith("bid_"))return line.services;
        return MarketGoods.product(line).licences(origin,line.bid());
    }
    static boolean offered(Line line,int services,int site,int origin){
        return (services(line,origin)&services)!=0&&(line.kind()!=Kind.ORDER||site==origin*3);
    }
    public enum Kind { BUY, SELL, ORDER, REPAIR, REST, HORSE, CHANGE }
    static final String LAMP="dragonkingdoms:iron_chandelier";
    private static final String[][] LOCAL={
        {},{"beam_cap","frost_shingle"},{"star_tile","astral_window"},{"wheat_tile","arcade_trim"},
        {"bough_screen","resin_lamp"},{"copper_frame","tide_paving"},{"clay_mosaic","clay_lattice"},
        {"iron_chandelier","forged_panel"}};

    public record Line(String id,int services,Kind kind,String item,int count,int base,int percent,int limit,int refill,int standing){
        public Line {
            if(!id.matches("[a-z_]{1,48}")||services<=0||services>ALL||count<1||count>64||
                base<0||base>100_000||percent<1||percent>200||limit<1||limit>MAX_LOTS||refill<1||refill>limit||
                standing<0||standing>100)throw new IllegalArgumentException("Invalid goods "+id);
        }
        public boolean bid(){return kind==Kind.ORDER||kind==Kind.SELL;}
        boolean luxury(){return standing>0||(services&(WORKSHOP|JEWEL))!=0&&!id.startsWith("ask_")&&!id.startsWith("bid_");}
        boolean food(){return item.equals("wheat")||item.equals("bread")||item.equals("cooked_beef");}
        public boolean limited(){return kind!=Kind.CHANGE;}
        public boolean single(){return kind==Kind.HORSE||kind==Kind.REPAIR||kind==Kind.REST;}
        int units(int lots){
            if(lots<1||lots>MAX_LOTS||single()&&lots>1)throw new IllegalArgumentException("Invalid lot count");
            return Math.multiplyExact(lots,kind==Kind.CHANGE&&from()>to()?100:count);
        }
        public int from(){
            return switch(id){
                case "mint_silver"->Wallet.COPPER;
                case "mint_gold","split_silver"->Wallet.SILVER;
                case "split_gold"->Wallet.GOLD;
                default->throw new IllegalArgumentException("Unknown exchange");
            };
        }
        public int to(){return from()+(id.startsWith("split_")?-1:1);}
    }

    // These bids were reachable through local villager trades and crafting.
    // Keep their original IDs and terms for saved shelves, tickets and receipts.
    private static final Map<String,String> PREVIOUS=Map.of(
        "order_terracotta","order_brick",
        "order_raw_iron","order_iron_ingot",
        "sell_iron_hoe","sell_iron_pickaxe",
        "sell_raw_iron","sell_iron_ingot",
        "sell_sweet_berries","sell_apple");
    private static final List<Map<String,Line>> TABLE;
    private static final List<List<Line>> CURRENT;
    static {
        var all=new ArrayList<Map<String,Line>>();
        var current=new ArrayList<List<Line>>();
        for(int i=0;i<=10;i++){
            var rows=build(i);
            all.add(rows);
            var live=new LinkedHashMap<>(rows);
            PREVIOUS.forEach((id,old)->{if(rows.containsKey(id))live.remove(old);});
            current.add(List.copyOf(live.values()));
        }
        TABLE=List.copyOf(all);
        CURRENT=List.copyOf(current);
    }
    static Collection<Line> lines(int origin){return CURRENT.get(origin);}
    static Line retail(int origin,String item){
        var regular=get(origin,"buy_"+item);
        if(regular!=null)return regular;
        // Regional samples, masterworks, charts and bindings have their own IDs.
        for(var line:lines(origin))if(line.kind==Kind.BUY&&line.item.equals(item))return line;
        return null;
    }
    static Collection<Line> lines(int origin,Predicate<String> stillOpen){
        var result=new ArrayList<Line>();
        for(var line:lines(origin)){
            String old=PREVIOUS.get(line.id);
            if(old==null||!stillOpen.test(old))result.add(line);
            // Honor published orders even when sold out. Ordinary bids can
            // close immediately, but never grant a second budget mid-period.
            else if(line.kind==Kind.ORDER)result.add(get(origin,old));
        }
        return result;
    }
    public static Line get(int origin,String id){
        if(id.startsWith("ask_")||id.startsWith("bid_"))return MarketGoods.LINES.get(id);
        return TABLE.get(origin).get(id);
    }
    private final Map<String,Line> rows=new LinkedHashMap<>();
    private void add(Line line){
        if(rows.putIfAbsent(line.id,line)!=null)throw new IllegalArgumentException("Duplicate goods "+line.id);
    }
    private void offer(int service,String item,int count,int base,int region,int cap,int refill){
        add(new Line("buy_"+item,service,Kind.BUY,item,count,base,region,cap,refill,0));
    }
    private void take(int service,String item,int count,int unit,int cap){
        add(new Line("sell_"+item,service,Kind.SELL,item,count,unit,100,cap,cap,0));
    }
    private void order(String item,int count,int price){
        add(new Line("order_"+item,GUILD|FARM,Kind.ORDER,item,count,price,100,10,10,0));
    }
    private void service(int service,String id,Kind kind,int cost,int cap){
        add(new Line(id,service,kind,"",1,cost,100,cap,cap,0));
    }
    private static Map<String,Line> build(int h){
        var table=new Goods();
        // Common first deliveries require no rank, currency, claims or quest.
        table.take(FARM|GUILD|MASON,"cobblestone",16,h==4?9:6,12);
        table.take(FARM|FLETCHER|TOOLSMITH,"oak_log",8,h==5||h==6?22:16,8);
        table.take(FARM|FARMER,"carrot",8,h==5?10:7,10);
        table.offer(FARM|INN|FARMER,"bread",3,9,h==3?80:100,12,6);
        table.offer(INN|BUTCHER,"cooked_beef",2,13,100,8,4);
        table.service(INN,"guest_room",Kind.REST,8,4);
        table.offer(SMITH|TOOLSMITH,"iron_pickaxe",1,65,h==7?80:100,4,2);
        table.offer(SMITH|TOOLSMITH,"iron_shovel",1,32,h==7?80:100,4,2);
        table.service(SMITH|TOOLSMITH|WEAPONSMITH|ARMORER,"repair",Kind.REPAIR,1,12);
        table.offer(STABLE|LEATHERWORKER,"saddle",1,95,100,4,2);
        table.offer(STABLE,"lead",2,25,100,4,2);
        table.service(STABLE,"horse",Kind.HORSE,280,2);
        table.offer(BOOKS|LIBRARIAN|SCRIBE,"book",2,11,h==2?80:100,8,4);
        table.add(new Line("chart",BOOKS|CARTOGRAPHER|SCRIBE,Kind.BUY,"dragonkingdoms:route_chart",1,16,100,6,3,0));
        if(h==2)table.add(new Line("binding",BOOKS|LIBRARIAN,Kind.BUY,"enchanted_book",1,155,100,1,1,20));
        table.take(JEWEL,"emerald",8,1,8);
        table.take(JEWEL,"diamond",1,68,3);
        table.offer(JEWEL,"amethyst_shard",3,25,100,8,4);
        if(h>=1&&h<=7){
            table.add(new Line("sample",WORKSHOP|JEWEL,Kind.BUY,"dragonkingdoms:"+LOCAL[h][0],1,45,100,6,3,0));
            table.add(new Line("masterwork",WORKSHOP,Kind.BUY,"dragonkingdoms:"+LOCAL[h][1],2,72,100,4,2,10));
        }
        table.offer(WORKSHOP,"quartz_pillar",4,34,100,8,4);
        // Use one item ID and one regional price even when both the profession and the building sell it.
        table.take(FARMER,"potato",8,6,10);
        table.offer(FARMER,"baked_potato",4,10,100,10,5);
        table.take(FISHERMAN,"cod",4,9,8);
        table.take(FISHERMAN,"salmon",4,11,8);
        table.offer(FISHERMAN|(h==5?FARM:0),"cooked_cod",4,12,h==5?80:100,12,6);
        table.offer(FISHERMAN,"fishing_rod",1,32,100,4,2);
        table.take(SHEPHERD,"white_wool",16,2,8);
        table.take(SHEPHERD,"mutton",4,10,8);
        table.offer(SHEPHERD,"shears",1,35,100,4,2);
        table.offer(SHEPHERD,"blue_carpet",6,14,100,8,4);
        table.take(FLETCHER|CARTOGRAPHER,"feather",8,7,8);
        table.take(FLETCHER|WEAPONSMITH,"flint",8,10,8);
        table.offer(FLETCHER,"arrow",8,16,100,10,5);
        table.offer(FLETCHER,"bow",1,38,100,4,2);
        table.take(LIBRARIAN|CARTOGRAPHER|SCRIBE,"paper",24,4,12);
        table.take(LIBRARIAN,"ink_sac",8,4,6);
        table.offer(LIBRARIAN,"bookshelf",1,26,100,6,3);
        table.offer(CARTOGRAPHER,"map",1,15,100,6,3);
        table.take(SCRIBE,"glow_ink_sac",4,14,6);
        table.offer(SCRIBE,"writable_book",1,25,100,5,3);
        table.take(CLERIC,"rotten_flesh",16,6,10);
        table.take(CLERIC,"spider_eye",4,9,8);
        table.offer(CLERIC,"redstone",4,16,100,8,4);
        table.offer(CLERIC,"glowstone_dust",4,22,100,6,3);
        table.take(MASON,"clay_ball",12,9,8);
        table.offer(MASON,"stone_bricks",8,14,100,12,6);
        table.offer(MASON,"bricks",4,15,100,8,4);
        table.take(BUTCHER,"beef",4,12,8);
        table.take(BUTCHER,"porkchop",4,10,8);
        table.offer(BUTCHER,"cooked_chicken",3,15,100,8,4);
        table.take(LEATHERWORKER|(h==7?FARM:0),"leather",4,h==7?24:10,8);
        table.take(LEATHERWORKER,"rabbit_hide",8,9,6);
        table.offer(LEATHERWORKER,"leather_boots",1,36,100,4,2);
        table.take(TOOLSMITH|WEAPONSMITH|ARMORER|(h==4?FARM:0),"raw_iron",4,h==4?33:20,6);
        table.take(ARMORER,"raw_copper",8,12,8);
        table.offer(ARMORER,"iron_helmet",1,88,100,4,2);
        table.offer(ARMORER,"shield",1,48,100,4,2);
        table.offer(WEAPONSMITH,"iron_sword",1,55,100,4,2);
        table.offer(WEAPONSMITH,"iron_axe",1,68,100,4,2);
        switch(h){
            case 1->{
                table.take(FARM,"wheat",16,11,8);table.order("brick",8,16);
                table.order("terracotta",8,16);
                table.offer(FARM,"spruce_log",8,18,75,10,5);
                table.offer(FARM,"leather",4,19,80,8,4);
            }
            case 2->{table.order("paper",8,10);table.take(JEWEL,"gold_ingot",2,23,6);}
            case 3->{
                table.offer(FARM,"wheat",16,10,80,10,10);
                table.order("iron_ingot",4,36);table.take(SMITH|FARM,"iron_pickaxe",1,18,3);
                table.order("raw_iron",4,36);table.take(SMITH|FARM,"iron_hoe",1,18,3);
            }
            case 4->{
                table.order("stone",16,12);table.take(FARM,"iron_ingot",4,33,6);
                table.offer(FARM,"honey_bottle",2,18,80,8,4);table.offer(FARM,"fern",4,7,100,8,4);
                table.offer(FARM,"spruce_log",8,18,85,8,4);
            }
            case 5->{
                table.order("spruce_log",8,23);table.take(FARM,"wheat",16,10,8);
                table.offer(FARM,"ink_sac",4,9,100,6,3);
            }
            case 6->{
                table.order("wheat",16,12);table.take(FARM,"apple",4,13,6);
                table.take(FARM,"sweet_berries",4,13,6);table.offer(FARM,"terracotta",8,13,75,10,5);
                table.offer(FARM,"brick",8,13,75,10,5);table.offer(FARM,"glass",8,15,75,8,4);
                table.offer(FARM,"orange_dye",4,8,75,8,4);
            }
            case 7->{
                table.order("wheat",16,13);
                table.offer(SMITH|FARM,"raw_iron",4,32,80,10,5);
                table.offer(SMITH|FARM,"iron_ingot",4,32,80,10,5);
                table.offer(SMITH,"coal",8,15,90,8,4);table.offer(FARM,"blackstone",16,18,85,8,4);
            }
            case 8->table.offer(FARM,"honey_bottle",2,16,95,6,3);
            case 9->{
                // Shoreline starts can have kelp but no trees on the way to the market.
                table.take(FARM|FISHERMAN,"kelp",8,8,10);
                table.offer(FARM,"wheat",16,10,115,10,6);
            }
            case 10->table.offer(FARM,"leather",4,20,100,6,3);
        }
        for(String change:List.of("mint_silver","split_silver","mint_gold","split_gold"))
            table.service(EXCHANGE|CARTOGRAPHER|CLERIC,change,Kind.CHANGE,0,MAX_LOTS);
        // Cross-check every possible local rival, including the hall and
        // shops that are never simultaneously visible in a single menu.
        for(Line bid:table.rows.values())if(bid.bid())for(Line retail:table.rows.values())
            if(retail.kind==Kind.BUY&&bid.item.equals(retail.item)){
                int floor=retailPrice(retail,retail.base,-20,0,false,retail.limit);
                int ceiling=bid.base+(bid.kind==Kind.ORDER&&bid.food()?2:0);
                if((long)ceiling*retail.count>=(long)floor*bid.count)throw new IllegalArgumentException("Local spread "+bid.id);
            }
        return Collections.unmodifiableMap(table.rows);
    }

    record Price(int unit,int tax) {
        int total(int lots){
            if(lots<1||lots>MAX_LOTS)throw new IllegalArgumentException("Lots");
            return Math.multiplyExact(unit,lots);
        }
    }
    static Price price(Line line,int repair,int standingPercent,int tariff,boolean shortage,int remaining){
        if(standingPercent< -20||standingPercent>24||tariff<0||tariff>10_000||
            remaining<0||remaining>line.limit||repair<0||repair>100_000)throw new IllegalArgumentException("Price inputs");
        if(line.kind==Kind.CHANGE)return new Price(0,0);
        if(line.bid()){
            int base=line.base+(line.kind==Kind.ORDER&&shortage&&line.food()?2:0);
            int unit=Math.toIntExact(Math.multiplyExact((long)base,line.percent)/100);
            return new Price(unit,0); // Published bids stay fixed, no stacked discounts.
        }
        int base=line.kind==Kind.REPAIR?repair:line.base;
        int exempt=retailPrice(line,base,standingPercent,0,shortage,remaining);
        int actual=retailPrice(line,base,standingPercent,tariff,shortage,remaining);
        return new Price(actual,actual-exempt);
    }
    private static int retailPrice(Line line,int base,int percent,int tariff,boolean shortage,int remaining){
        int demand=(line.food()&&shortage?10:0)+(line.kind==Kind.BUY&&remaining*4<line.limit?5:0);
        // One ceiling after all four factors. "Tax" is the difference with
        // the same fully rounded quote without the tariff.
        long n=Math.multiplyExact((long)base,line.percent);
        n=Math.multiplyExact(n,100+demand);
        n=Math.multiplyExact(n,100+percent);
        n=Math.multiplyExact(n,10_000+tariff);
        return Math.toIntExact(Math.addExact(n,9_999_999_999L)/10_000_000_000L);
    }
}
