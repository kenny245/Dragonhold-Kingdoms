package realm.kingdoms;

import com.google.gson.Gson;
import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static realm.kingdoms.Goods.*;

/** Immutable, side-neutral catalogue. Stable depot numbers and line IDs survive
 * both a change of price and removal of the optional mod. */
public final class MarketGoods {
    private MarketGoods(){}
    public enum Industry { MINING, TIMBER_MASONRY, AGRICULTURE, FISHERY_RIVER, FRONTIER_GARRISON }
    enum Group { CORE, MINERALS, TIMBER, MASONRY, FOOD, KITCHEN }
    enum Source { QUARRY, GROVE, FIELD, RIVER, RANCH }
    record Rates(int low,int high,int elasticity,int local,int shortage,int bid,int step,int spread){}
    record Config(Rates price,Industry[][] towns,String[][] wood,Map<Industry,List<Industry>> demand,List<Product> products){}
    record Product(int slot,String item,Group group,int lot,int value,int target,Industry industry,
                   int yield,Source source,Map<String,Integer> inputs,String role,String tag){
        Product {
            inputs=inputs==null?Map.of():Map.copyOf(inputs);
            role=role==null?"":role;
            if(slot<1||slot==4||slot>=128||lot<1||lot>64||value<4||value>10000||target<1||target>32||
                yield<1||yield>64||industry==null||group==null||source==null&&inputs.isEmpty()||
                !item.matches("(farmersdelight:)?[a-z_]{1,36}")||inputs.values().stream().anyMatch(n->n<=0||n>64))
                throw new IllegalArgumentException("Invalid market good "+item);
        }
        String id(boolean buy){return (buy?"ask_":"bid_")+item.replace("farmersdelight:","fd_");}
        int services(){
            return switch(group){
                case CORE->switch(item){
                    case "cobblestone"->WORKSHOP|MASON|GUILD|FARM;
                    case "oak_log"->WORKSHOP|FLETCHER|GUILD|FARM|TOOLSMITH;
                    default->FARM|INN|FARMER|GUILD;
                };
                case MINERALS->switch(role){
                    case "fuel"->FLETCHER|SMITH|TOOLSMITH|ARMORER|WEAPONSMITH|WORKSHOP|GUILD;
                    case "hide"->LEATHERWORKER|BUTCHER|STABLE|GUILD;
                    case "wool"->SHEPHERD|FLETCHER|GUILD;
                    default->SMITH|ARMORER|TOOLSMITH|WEAPONSMITH|GUILD|
                        (item.equals("flint")?FLETCHER:0)|(item.equals("redstone")?CLERIC:0);
                };
                case TIMBER->WORKSHOP|MASON|FLETCHER|GUILD;
                case MASONRY->WORKSHOP|MASON|GUILD|(industry==Industry.FRONTIER_GARRISON?SMITH:0);
                case FOOD->INN|FARM|GUILD|switch(role){
                    case "butcher"->BUTCHER;case "fish"->FISHERMAN;default->FARMER;
                };
                case KITCHEN->INN|GUILD|(role.equals("crop")?FARMER|FARM:0);
            };
        }
        int licences(int origin,boolean bid){
            return services()|HISTORICAL[origin][bid?1:0][slot];
        }
        boolean edible(){return group==Group.FOOD||group==Group.KITCHEN||
            group==Group.CORE&&slot!=2&&slot!=3&&slot!=13;}
        boolean optional(){return item.startsWith("farmersdelight:");}
        boolean wood(){return role.equals("log")||role.equals("plank")||slot==2;}
        boolean localWood(int country){
            for(String species:CONFIG.wood[country])if(item.startsWith(species+"_"))return true;
            return false;
        }
        boolean local(Industry kind,int country){return wood()?localWood(country):industry==kind;}
        boolean needed(Industry kind){return CONFIG.demand.get(kind).contains(industry);}
        int goal(Industry kind,int country){
            return lot*target*(local(kind,country)?2:1);
        }
        int lots(Industry kind,int country,boolean bid){
            return bid ? needed(kind)?16:local(kind,country)?4:8 : local(kind,country)?16:8;
        }
    }
    // Inherited directions are fixed by the old national catalogue. Share
    // the same masks between counter replenishment and the actual quotes.
    private static final int[][][] HISTORICAL=new int[11][2][128];
    static final Config CONFIG;
    static final Map<String,Product> BY_ITEM;
    static final Map<Integer,Product> BY_SLOT;
    static final Map<String,Line> LINES;
    static final Map<String,Integer> STAGE;
    static final int LAST_STAGE;
    private static int stage(Product p,Map<String,Integer> levels,Set<String> path){
        Integer known=levels.get(p.item);
        if(known!=null)return known;
        if(!path.add(p.item))throw new IllegalArgumentException("Cyclic market recipe "+p.item);
        int level=0;
        for(String ingredient:p.inputs.keySet())
            level=Math.max(level,1+stage(BY_ITEM.get(ingredient),levels,path));
        path.remove(p.item);levels.put(p.item,level);
        return level;
    }
    static {
        try(var in=new InputStreamReader(Objects.requireNonNull(MarketGoods.class.getResourceAsStream(
                "/data/dragonkingdoms/market/goods.json")),UTF_8)){
            CONFIG=new Gson().fromJson(in,Config.class);
        }catch(IOException bad){throw new UncheckedIOException(bad);}
        var items=new LinkedHashMap<String,Product>();
        var slots=new HashMap<Integer,Product>();
        var lines=new HashMap<String,Line>();
        for(var p:CONFIG.products){
            if(items.put(p.item,p)!=null||slots.put(p.slot,p)!=null)
                throw new IllegalArgumentException("Repeated market item "+p.item);
            for(boolean buy:new boolean[]{true,false}){
                String id=p.id(buy);
                var line=new Line(id,p.services(),buy?Kind.BUY:Kind.SELL,p.item,p.lot,p.value,100,16,16,0);
                if(lines.put(id,line)!=null)throw new IllegalArgumentException("Repeated market line "+id);
            }
        }
        for(var p:items.values())if(!items.keySet().containsAll(p.inputs.keySet()))
            throw new IllegalArgumentException("Missing recipe input "+p.item);
        var rate=CONFIG.price;
        if(rate.step<1||rate.step>4||rate.spread<=rate.bid||rate.spread>100||rate.bid<1||rate.bid>78||rate.low<40||rate.low>=100||
            rate.high<=100||rate.high>200||rate.elasticity<1||rate.elasticity>80||
            rate.local<0||rate.local>40||rate.shortage<0||rate.shortage>40||
            CONFIG.towns.length!=8||CONFIG.wood.length!=8||CONFIG.products.size()>100)
            throw new IllegalArgumentException("Bad market configuration");
        for(var i:Industry.values())Objects.requireNonNull(CONFIG.demand.get(i));
        for(var a:CONFIG.towns)if(a.length!=3)throw new IllegalArgumentException("Incomplete industry table");
        for(var forest:CONFIG.wood){
            if(forest.length==0)throw new IllegalArgumentException("Missing regional timber");
            for(String species:forest)if(!items.containsKey(species+"_log")||!items.containsKey(species+"_planks"))
                throw new IllegalArgumentException("Unknown regional timber "+species);
        }
        BY_ITEM=Collections.unmodifiableMap(items);BY_SLOT=Map.copyOf(slots);LINES=Map.copyOf(lines);
        for(int h=0;h<HISTORICAL.length;h++)for(var old:Goods.lines(h)){
            var product=items.get(old.item());
            if(product!=null&&(old.kind()==Kind.BUY||old.kind()==Kind.SELL))
                HISTORICAL[h][old.bid()?1:0][product.slot]|=old.services();
        }
        var levels=new HashMap<String,Integer>();
        for(var product:items.values())stage(product,levels,new HashSet<>());
        STAGE=Map.copyOf(levels);LAST_STAGE=Collections.max(levels.values());
    }
    static Industry profile(int house,int type){return CONFIG.towns[house][type];}
    public static boolean specialty(Line line,Industry industry,int origin){
        var p=product(line);
        return p!=null&&industry!=null&&origin<8&&p.local(industry,origin);
    }
    public static boolean demand(Line line,Industry industry){
        var p=product(line);
        return p!=null&&industry!=null&&p.needed(industry);
    }
    static Product product(Line line){return LINES.containsKey(line.id())?BY_ITEM.get(line.item()):null;}
    static int index(Product p,Industry kind,int country,int available){
        var r=CONFIG.price;
        int goal=p.goal(kind,country);
        long ratio=(long)(goal-Math.max(0,available))*r.elasticity/goal;
        int bias=p.local(kind,country)?-r.local:p.needed(kind)?r.shortage:0;
        return (int)Math.max(r.low,Math.min(r.high,100+bias+ratio));
    }
    static int mid(Product p,int index){
        int step=CONFIG.price.step;
        return Math.max(step,((p.value*index+50*step)/(100*step))*step);
    }
    // Even a whole shelf bought at the glut price must cost more than
    // its post-sale bid. Keep the spread local so trade between towns pays.
    static Price price(Product p,int index,int normal,boolean bid,int reputation,int tariff,int floor){
        int step=CONFIG.price.step,base=mid(p,index);
        int intake=Math.max(step,(base*CONFIG.price.bid/(100*step))*step);
        int split=Math.max(step,(mid(p,normal)*CONFIG.price.spread/(100*step))*step);
        if(bid)return new Price(Math.min(intake,split),0);
        int retail=Math.max(Math.max(floor,split+step),((base*(100+reputation)+100*step-1)/(100*step))*step);
        int duty=(int)(((long)retail*tariff+9999)/10000);
        return new Price(retail+duty,duty);
    }
}
