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
    private static void republic(){
        var s=new Stockroom();s.opening();var n=new TradeNetwork();
        var seller=n.admit(s,4,1,0,0,0,profile(1,1),16);
        var buyer=n.admit(s,10,3,3,1200,0,profile(3,1),16);
        var logs=BY_ITEM.get("spruce_log");
        var a=s.shops.get(seller.site);var b=s.shops.get(buyer.site);
        a.goods.put(logs.item(),130);
        var counts=Map.of(4,n.inventory(s,seller),10,n.inventory(s,buyer));
        var ordinary=n.best(s,seller,List.of(buyer),List.of(logs),counts,h->true);
        ok(ordinary!=null&&ordinary.tax()==(ordinary.price()+19)/20&&seller.transit(1200)==6&&!seller.canDispatch(3),"ordinary routes");
        seller.merchantRepublic=buyer.merchantRepublic=true;
        ok(seller.canDispatch(3)&&!seller.canDispatch(4)&&seller.transit(1200)==4,"only one additional departure");
        for(var p:CONFIG.products()){
            int bid=p.lots(seller.industry,seller.origin,true);
            ok(seller.allowance(p,true)==Math.min(16,bid+bid/4)&&
                seller.allowance(p,false)==p.lots(seller.industry,seller.origin,false),"bid ceiling without new stock");
        }
        var route=n.best(s,seller,List.of(buyer),List.of(logs),counts,h->true);
        ok(route!=null&&route.tax()==(route.price()+24)/25&&Guild.duty(100,true,true)==4&&
            n.best(s,seller,List.of(buyer),List.of(logs),counts,h->false).tax()==0,"reduced import duty, pact still free");
        long coins=a.cash+b.cash;
        var w=n.depart(s,route,0);
        ok(w!=null&&w.due==4&&a.cash+b.cash+w.cost()==coins&&a.count(logs.item())+w.units==130,"escrow, no bonus cargo");
        ok(n.advance(s,w,4,true)&&a.cash+b.cash+s.duties[3]==coins&&s.duties[3]==route.tax()&&
            a.count(logs.item())+b.count(logs.item())==130&&s.guild.offices[3].owed[1]==route.tax()&&
            s.guild.offices[3].owed[0]==0,"one duty with the actual geographic source");
        var id=new UUID(56,1);
        ok(s.admit(id,"mapped",4,0,1,Goods.GUILD),"physical home shop");
        var shop=s.traders.get(id);
        s.guild.licence(shop,0,Goods.GUILD,null,null);
        var bid=Goods.get(1,logs.id(false));
        var shelf=s.quote(4,0,id,1,bid,5,false,0);
        int limit=s.allowance(shelf,0,seller.allowance(logs,true),5);
        int unit=seller.quote(logs,seller.target(logs),true,0,0).unit();
        long till=shop.cash;int stock=shop.count(logs.item());
        ok(limit>logs.lots(seller.industry,seller.origin,true)&&s.sellable(shelf.key(),bid,limit,unit)==limit,"higher funded quota");
        s.settle(shelf.key(),0,bid,limit,-unit*limit,0);s.store(shelf.take(limit));
        ok(shop.goods.get(logs.item())==stock+logs.lot()*limit&&shop.cash==till-unit*limit&&
            s.allowance(s.quote(4,2,id,1,bid,6,false,0),2,seller.allowance(logs,true),6)==0,"no second market allowance at a new desk");
        System.out.println("Merchant republic: allowance, dispatch, transit and real duty settlement PASS");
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
        quota();fuel();consignments();licences();republic();
        crafts(5,"sand",2,"sandstone",1);
        crafts(7,"iron_ingot",3,"iron_bars",4);
        System.out.println("Cross-period quotas, two same-period consignments and regional margins PASS");
    }
}
