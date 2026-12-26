package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.MarketGoods.*;
import static realm.kingdoms.RegionalChecks.ok;

public final class MarketIntegrityChecks {
    private static void quota(){
        var s=new Stockroom();s.opening();var id=new UUID(6,1);
        ok(s.admit(id,"fixture",19,2,6,Goods.FARM),"licensed legacy merchant");
        var old=Goods.get(6,"buy_terracotta");var ask=Goods.get(6,"ask_terracotta");
        var shelf=s.quote(19,2,id,6,old,5,false,0);
        s.store(shelf.take(old.limit()-2));
        var migrated=s.quote(19,2,id,6,ask,5,false,0);
        ok(migrated.bin().left()==4&&s.allowance(migrated,2,8,5)==4,"2 x 8 becomes 4 x 4");
        s.store(migrated.take(3));
        var moved=s.quote(19,7,id,6,ask,6,false,0);
        ok(s.allowance(moved,7,8,6)==1&&s.quote(19,2,id,6,old,6,false,0).bin().left()==2,
            "one regional budget, original ID untouched");
        var legacy=s.quote(19,2,id,6,Goods.get(6,"sell_carrot"),6,false,0);
        s.store(legacy.take(legacy.bin().left()));
        ok(s.quote(19,2,id,6,Goods.get(6,"bid_carrot"),6,false,0).bin().left()==0,"sold out bid");
        var refill=s.quote(19,2,id,6,ask,20,false,0);
        ok(s.allowance(refill,2,8,20)==8,"normal allowance next period");
    }
    private static void crafts(int country,String raw,int inputs,String made,int outputs){
        var town=new TradeNetwork.Town();town.site=country*3+1;town.origin=country;town.industry=profile(country,1);
        var a=BY_ITEM.get(raw);var b=BY_ITEM.get(made);
        int[] margin=new int[3];
        for(int i=0;i<3;i++){
            int bought=i==0?inputs*a.lot():town.target(a)*i;
            int sold=i==2?0:town.target(b);
            int cost=town.quote(a,bought,false,0,0).unit()*inputs;
            int payout=town.quote(b,sold,true,0,0).unit()*outputs;
            margin[i]=payout-cost;
            ok(payout>0&&cost>0&&payout<=2*cost,"bounded handwork return");
        }
        ok(margin[0]<0&&margin[1]>0&&margin[1]<margin[2],"crafting remains worth doing when in demand");
        System.out.println("Crafted "+made+" margins (short, target, surplus inputs) "+Arrays.toString(margin));
    }
    private static void fuel(){
        var s=new Stockroom();s.opening();
        var n=new TradeNetwork();var t=n.admit(s,7,2,2,22,50,Industry.AGRICULTURE,12);
        var desk=s.shops.get(t.site);
        t.quarry=0;t.quarried=t.depth;
        var charcoal=BY_ITEM.get("charcoal");var fish=BY_ITEM.get("cooked_cod");
        var oak=BY_ITEM.get("oak_log");
        n.produce(s,t,0,true,List.of(charcoal));
        ok(desk.count("charcoal")==0&&t.worked==0,"no logs, no charcoal");
        n.produce(s,t,1,true,List.of(oak,charcoal));
        ok(t.logged==4&&desk.count("oak_log")==0&&desk.count("charcoal")==3&&t.worked==2,
            "four harvested logs, three charcoal, two shifts");
        n.produce(s,t,2,true,List.of(fish));
        ok(t.fished==4&&desk.count("charcoal")==2&&desk.count("cooked_cod")+t.meals==4,"charcoal substitutes one fuel");
        long meals=t.meals,catchCount=t.fished,served=0;
        desk.goods.remove("cooked_cod");
        for(int day=3;day<303;day++){
            n.produce(s,t,day,true,List.of(oak,charcoal,fish));
            served+=desk.count("cooked_cod");desk.goods.remove("cooked_cod");
        }
        ok(served+t.meals-meals==t.fished-catchCount&&served>1000&&t.quarry==0&&desk.count("coal")==0,"renewable food after mine exhaustion");
        ok(t.grove+t.logged==96+t.regrown&&t.river+t.fished==120+t.spawned,"natural resources conserved");
        n.validate(s,6100);
        System.out.println("Fuel: 300 days with zero mine reserves, logged="+t.logged+" fish="+t.fished+" charcoal remaining="+desk.count("charcoal"));
    }
    private static void licences(){
        var s=new Stockroom();s.opening();var network=new TradeNetwork();
        for(int country:new int[]{6,4}){
            boolean selling=country==6;
            int site=country*3+1;
            var t=network.admit(s,site,country,country,120,140,profile(country,1),14);
            var desk=s.shops.get(site);var keeper=new UUID(660,country);
            ok(s.admit(keeper,"farm/"+country,site,1,country,Goods.FARM),"regional farm desk");
            var shop=s.traders.get(keeper);
            var p=BY_ITEM.get(selling?"terracotta":"raw_iron");int units=p.lot();
            ok(Goods.offered(LINES.get(p.id(selling)),Goods.FARM,site,country)&&
                !Goods.offered(LINES.get(p.id(!selling)),Goods.FARM,site,country),"one-way historical licence");
            shop.goods.put(p.item(),selling?0:units);
            desk.goods.put(p.item(),selling?units:0);
            long coins=shop.cash+desk.cash;
            network.counter(s,t,shop,List.of(p),network.inventory(s,t));
            ok(shop.count(p.item())==(selling?units:0)&&desk.count(p.item())==(selling?0:units)&&
                shop.cash+desk.cash==coins,"regional restock and buyback "+p.item());
        }
    }
    private static void consignments(){
        var s=new Stockroom();s.opening();var n=new TradeNetwork();
        var from=n.admit(s,4,1,1,0,0,profile(1,1),16);
        var first=n.admit(s,10,3,3,220,0,profile(3,1),16);
        var second=n.admit(s,13,4,4,-220,0,profile(4,1),16);
        var p=BY_ITEM.get("spruce_log");var line=Goods.get(1,p.id(true));
        s.shops.get(4).goods.put(p.item(),130);
        long turn=0;UUID identity=null;
        for(var target:List.of(first,second)){
            var offer=n.best(s,from,List.of(target),List.of(p),
                Map.of(4,n.inventory(s,from),target.site,n.inventory(s,target)),o->false);
            var trip=n.depart(s,offer,turn);
            ok(trip!=null&&n.advance(s,trip,trip.due,true),"real profitable delivery");
            n.present(s,trip,trip.due);
            ok(identity==null||identity.equals(from.merchant),"same merchant");
            identity=from.merchant;
            var quote=s.quote(target.site,0,identity,1,line,trip.due,false,0);
            int limit=s.allowance(quote,0,p.lots(target.industry,target.origin,false),trip.due);
            int left=s.sellable(quote.key(),line,limit,10);
            ok(left==6&&left*p.lot()==trip.units&&!target.local(p),"full new consignment");
            s.settle(quote.key(),target.owner,line,left,left*10,0);s.store(quote.take(left));
            ok(s.quote(target.site,0,identity,1,line,trip.due,false,0).bin().left()==0,"no duplicate sale");
            var visit=n.visits.get(from.site);
            n.close(s,visit,visit.until);n.returnHome(s,visit);turn=12;
        }
        ok(s.shops.get(4).count(p.item())==130-12*p.lot(),"origin paid for both consignments");
    }
    public static void main(String[] args){
        quota();fuel();consignments();licences();
        crafts(5,"sand",2,"sandstone",1);
        crafts(7,"iron_ingot",3,"iron_bars",4);
        System.out.println("Cross-period quotas, two same-period consignments and regional margins PASS");
    }
}
