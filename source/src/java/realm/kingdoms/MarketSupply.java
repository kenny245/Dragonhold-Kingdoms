package realm.kingdoms;

import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import static realm.kingdoms.Stockroom.*;

/** Keep market logistics out of the quota clock. All route decisions use
 * registered places, posted people and the existing diplomacy and alarm rules. */
final class MarketSupply {
    private MarketSupply(){}
    static void licence(TradeBook book,Commerce.Counter counter){
        var person=counter.merchant() instanceof Human h?h.person:null;
        var shop=book.stock.traders.get(counter.merchant().getUUID());
        if(disputed(book,counter.merchant().getUUID(),shop))return;
        if(shop.stall!=counter.stall()){shop.stall=counter.stall();book.stock.changed();}
        recall(book.stock,shop,counter.owner());
        book.stock.guild.licence(shop,counter.owner(),counter.services(),
            person==null?null:person.first,person==null?null:person.second);
    }
    // The purchaser on a prepaid crate is immutable. Return its price and
    // cargo to the old parties before changing the licence, even on a direct visit.
    private static void recall(Stockroom stock,Shop shop,int ruler){
        if(shop.crate!=null&&shop.crate.buyer()!=ruler)stock.guild.arrive(shop,false,true);
    }
    private static boolean align(TradeBook book,UUID id,Shop shop,Justice.Place place){
        if(shop.post.startsWith("caravan/"))return false;
        if(place!=null&&(place.house()!=shop.owner||shop.crate!=null&&place.house()!=shop.crate.buyer())){
            if(disputed(book,id,shop))return false;
            recall(book.stock,shop,place.house());
            book.stock.guild.licence(shop,place.house(),shop.services,null,null);
        }
        return true;
    }
    // Match the whole existing market at the moment the civil register changes,
    // before the first new quote. No founding grant, production or clock advance.
    static void titles(Territory map,TradeBook book){
        if(book==null||book.failed||book.prepared!=null||map.watch.frontier==null)return;
        var stock=book.stock;long before=stock.revision();
        for(var entry:stock.traders.entrySet()){
            var shop=entry.getValue();
            align(book,entry.getKey(),shop,map.sites.get(shop.site));
        }
        for(var town:book.network.towns.values()){
            var place=map.sites.get(town.site);
            if(place==null||place.house()<0||place.house()>7)continue;
            if(town.owner!=place.house()){town.owner=place.house();stock.changed();}
            town.merchantRepublic=map.watch.frontier.sim.realms[town.owner].government==Expanse.Government.MERCHANT_REPUBLIC;
        }
        // A visitor already delivered to the destination. Close its
        // consignment under the original contract before reporting another sale.
        for(var visit:book.network.visits.values()){
            var trip=visit.trip;
            var destination=map.sites.get(trip.to);
            if(visit.returning||trip.health>0&&destination!=null&&destination.house()==trip.buyer)continue;
            var id=book.network.towns.get(trip.from).merchant;
            if(!disputed(book,id,stock.traders.get(id)))book.network.close(stock,visit,book.clock);
        }
        if(stock.revision()!=before)book.saveOrders();
    }
    static boolean work(Watch w,Human h){
        if(h.person==null||h.isBaby()||h.guard()||!h.resident()||!h.person.current(h.ticket))return false;
        var book=Commerce.market(w.world).book;
        if(book.failed||book.prepared!=null)return false;
        var id=h.getUUID();var shop=book.stock.traders.get(id);
        if(h.person.first!=null&&(shop==null||!shop.established)){
            var counter=Counters.personal(w.court,h);
            if(counter==null||!book.admit(id,Life.shop(h),counter.site(),counter.stall(),counter.origin(),counter.services()))return false;
            licence(book,counter);
            shop=book.stock.traders.get(id);
        }
        if(shop==null||shop.services==0||w.court.response.sealed(shop.site)||WarAlarm.closed(w,shop.site)||disputed(book,id,shop))return false;
        var place=w.court.map.sites.get(shop.site);
        if(place==null||place.house()!=shop.owner)return false;
        if(w.frontier!=null){
            var publicTask=w.frontier.ledger.harvest.carriers.get(id);
            if(publicTask!=null&&(publicTask.amount()!=0||publicTask.step!=Harvest.GATHER||
                publicTask.target!=0||publicTask.plant!=0))return false;
        }
        var load=shop.crate;
        if(load!=null&&load.depot()!=0&&w.frontier!=null&&licensed(w.court,id,shop)&&
            route(w.court,shop,load.supplier(),product(shop,load))){
            var a=Granary.at(w.frontier,BlockPos.of(load.depot()));
            if(a!=null&&a.house()==load.buyer()&&a.bay().site==shop.site&&a.open()&&
                !w.court.response.unsafe(a.pos())&&h.person.site==shop.site&&a.pos().distSqr(h.blockPosition())<=48*48){
                if(!Provision.arrived(w.world,h,a.pos()))return Provision.walk(w.world,h,a.pos());
                book.stock.guild.arrive(shop,true,false);
                if(book.saveOrders()){
                    h.swing(InteractionHand.MAIN_HAND);
                    h.person.memory.note(w.book.people.next(),w.court.time(),Memories.Kind.COLLECT,null,true);
                    w.book.setDirty();
                }
                return true;
            }
        }
        var bill=Guild.planned(shop);
        if(bill==null||bill.role()!=Scriptorium.trade(h.getVillagerData().getProfession()))return false;
        var desk=Households.bench(w,h);
        if(desk==null||w.court.response.unsafe(desk))return false;
        if(!Provision.arrived(w.world,h,desk)){
            if(!h.getNavigation().isDone())return true;
            return Provision.walk(w.world,h,desk);
        }
        h.getNavigation().stop();h.getLookControl().setLookAt(desk.getX()+.5,desk.getY()+.5,desk.getZ()+.5);
        Harvest.putDown(h);h.swing(InteractionHand.MAIN_HAND);
        if(book.stock.guild.make(shop,bill,h.person.skill,h.person.body.pain>=280)){
            h.person.practice();w.book.setDirty();
        }
        return true;
    }

    static boolean blocked(Court court,int site){
        if(court.response.sealed(site)||WarAlarm.closed(court.watch,site))return true;
        if(site<Justice.FRONTIER)return false;
        var f=court.watch.frontier;
        var town=f==null?null:f.sim.town(site-Justice.FRONTIER);
        return town==null||town.fallen()||court.stopped(town)||f.sim.contest(town.id)!=null;
    }
    private static boolean route(Court court,Shop shop,int source,Goods.Line line){
        var f=court.watch.frontier;
        var from=court.map.sites.get(source*3);
        if(from==null||blocked(court,source*3)||blocked(court,shop.site))return false;
        return f==null?!Crown.foes(shop.owner,source):f.sim.permitted(shop.owner,from.house(),!line.luxury());
    }
    private static Goods.Line product(Shop shop,Guild.Crate c){
        var kind=c.backhaul()?Goods.Kind.SELL:Goods.Kind.BUY;
        for(var line:Goods.lines(shop.origin))if(line.kind()==kind&&line.item().equals(c.item()))return line;
        throw new IllegalStateException("Unknown cargo");
    }
    static boolean licensed(Court court,UUID id,Shop shop){
        if(shop.services==0||shop.post.startsWith("caravan/"))return false;
        var person=court.watch.book.people.get(id);
        if(person!=null)return person.living()&&person.site==shop.site&&
            person.dutyUntil<=court.time()&&person.adult<=court.time();
        // A privately posted chart, unlike a permanent household, only
        // authorises a new purchase while its actual proprietor is present.
        if(!(court.world.getEntity(id) instanceof LivingEntity keeper)||Scriptorium.profile(keeper)==null)return false;
        if(!shop.post.startsWith("posted/"))return court.map.residence(keeper)==shop.site;
        var desk=Counters.assigned(court.watch,shop.site,keeper);
        if(desk==null||!Watch.loaded(court.world,desk,1))return false;
        var counter=Counters.findResident(court.watch,desk);
        return counter!=null&&counter.merchant()==keeper&&counter.posting()!=null;
    }
    static boolean disputed(TradeBook book,UUID id,Shop shop){
        for(var t:book.disputed.values())if(t.shelf()!=null){
            var key=t.shelf().key();
            if(key.keeper()==null?key.site()==shop.site:id.equals(key.keeper()))return true;
        }
        return false;
    }
    private static boolean taxRoute(Court c,int h){
        var f=c.watch.frontier;
        int capital=f==null?h*3:f.sim.capital(h);
        if(!c.map.sites.containsKey(capital)||c.response.sealed(capital)||f!=null&&f.sim.ownerOf(capital)!=h)return false;
        // The Crown cannot spend collections while every royal branch is closed.
        return h!=0||f!=null&&f.sim.realms[0].warehouse.bays.stream().anyMatch(b->b.site==capital&&!b.closed());
    }
    /** When the wagon and its keeper meet within one market district,
     * leave the paid lot at its public dock until the keeper walks up.
     * An unloading zone is never a second, spendable copy of the lot. */
    private static long landing(Court c,UUID id,Shop shop){
        var f=c.watch.frontier;
        if(f==null||!(c.world.getEntity(id) instanceof Human h)||h.person==null||!h.resident()||
            !h.person.current(h.ticket)||h.person.site!=shop.site)return 0;
        var owner=Provision.owner(f,shop.site);
        if(owner==null)return 0;
        var a=Provision.closest(f,owner,h.blockPosition(),0,false,0);
        return a!=null&&a.bay().site==shop.site&&a.house()==shop.owner&&a.pos().distSqr(h.blockPosition())<=32*32&&
            Math.abs(a.pos().getY()-h.getBlockY())<=4?a.bay().at:0;
    }
    static void step(Court c,TradeBook book){
        if(book.failed||book.prepared!=null)return;
        if(c.watch.frontier!=null)RegionalMarkets.clear(c.watch.frontier,book);
        if(book.failed)return;
        var stock=book.stock;var guild=stock.guild;
        long turn=book.turn(c.world);
        if(turn<=guild.lastRun)return;
        guild.lastRun=turn;
        long before=stock.revision();
        if(turn/Stockroom.PERIOD>0&&turn%Stockroom.PERIOD==0)stock.expireRegional(turn);
        int[] wagons=new int[11];
        for(int h=0;h<wagons.length;h++)guild.collect(h,taxRoute(c,h));
        for(var entry:stock.traders.entrySet()){
            var shop=entry.getValue();
            var town=c.map.sites.get(shop.site);var id=entry.getKey();
            if(!align(book,id,shop,town))continue;
            var crate=shop.crate;
            if(crate==null)continue;
            var person=c.watch.book.people.get(id);
            boolean lost=town==null||person!=null&&!person.living();
            boolean clear=!lost&&route(c,shop,crate.supplier(),product(shop,crate))&&!disputed(book,id,shop);
            long dock=clear&&!crate.backhaul()&&crate.remaining()==1?landing(c,id,shop):0;
            if(dock!=0)guild.hold(shop,dock);
            else guild.arrive(shop,clear&&crate.depot()==0,lost);
            if(shop.crate!=null)wagons[shop.crate.supplier()]++;
        }
        for(var entry:stock.traders.entrySet()){
            var shop=entry.getValue();var town=c.map.sites.get(shop.site);
            if(shop.crate!=null||town==null||town.house()!=shop.owner||!licensed(c,entry.getKey(),shop)||
                disputed(book,entry.getKey(),shop)||blocked(c,shop.site))continue;
            var local=c.map.sites.get(shop.origin*3);
            if(local!=null&&wagons[shop.origin]<Guild.WAGONS&&!blocked(c,local.key())&&
                    guild.backhaul(shop,1+local.distance(town.x(),town.z())/280,
                        c.watch.frontier==null?shop.origin:c.watch.frontier.sim.original(shop.origin))){
                wagons[shop.origin]++;continue;
            }
            for(var line:Goods.lines(shop.origin)){
                if(!Guild.needs(shop,line))continue;
                int best=Guild.producer(shop.origin,line);
                if(order(c,stock,shop,line,best,town,wagons)||
                        best!=shop.origin&&order(c,stock,shop,line,shop.origin,town,wagons))break;
            }
        }
        RegionalMarkets.step(c,book,turn);
        if(stock.revision()!=before&&!book.saveOrders())return;
        if(c.watch.frontier!=null)RegionalMarkets.clear(c.watch.frontier,book);
    }
    private static boolean order(Court c,Stockroom stock,Shop shop,Goods.Line line,int source,Justice.Place town,int[] wagons){
        if(wagons[source]>=Guild.WAGONS||stock.grants.get(source).count(line.item())<line.count()||
                !route(c,shop,source,line))return false;
        var from=c.map.sites.get(source*3);
        int duration=1+from.distance(town.x(),town.z())/280;
        var f=c.watch.frontier;
        boolean taxable=from.house()!=shop.owner&&(f==null||f.sim.relation(from.house(),shop.owner)!=Diplomacy.Relation.TRADE);
        boolean republic=f!=null&&shop.owner<8&&f.sim.realms[shop.owner].government==Expanse.Government.MERCHANT_REPUBLIC;
        if(!stock.guild.ship(shop,line,source,duration,taxable,republic))return false;
        wagons[source]++;return true;
    }
    static List<TradeView.Freight> news(Court court,TradeBook book,Shop shop,List<TradeView.Row> rows){
        var stock=book.stock;
        var list=new ArrayList<TradeView.Freight>();
        for(var row:rows){
            var line=Goods.get(shop.origin,row.id());
            if(line==null)continue;
            var product=MarketGoods.product(line);
            if(product!=null){
                if(!line.bid())for(var w:book.network.wagons)if(w.to==shop.site&&w.slot==product.slot())
                    list.add(new TradeView.Freight(row.id(),w.wait>0?"halted":"caravan",book.network.towns.get(w.from).origin,w.units,
                        (int)Math.max(0,w.due-book.clock)));
                continue;
            }
            var crate=shop.crate;
            if(line.kind()==Goods.Kind.SELL&&crate!=null&&crate.backhaul()&&shop.cash<row.unit())
                list.add(new TradeView.Freight(row.id(),"backhaul",crate.supplier(),crate.units(),crate.remaining()));
            if(line.kind()!=Goods.Kind.BUY)continue;
            if(crate!=null&&!crate.backhaul()&&line.item().equals(crate.item()))
                list.add(new TradeView.Freight(row.id(),crate.depot()!=0?"pickup":crate.waiting()>0?"delayed":"coming",crate.supplier(),crate.units(),crate.remaining()));
            else if(shop.work!=null&&shop.work.recipe().id().equals(row.id()))
                list.add(new TradeView.Freight(row.id(),"making",shop.origin,line.count(),0));
            else if(row.left()==0&&shop.count(line.item())<line.count()){
                int partner=Guild.producer(shop.origin,line);
                boolean remote=stock.grants.get(partner).count(line.item())>=line.count();
                boolean local=stock.grants.get(shop.origin).count(line.item())>=line.count();
                String reason=shop.cash<Guild.price(line)?"cash":!remote&&!local?"empty":
                    !(remote&&route(court,shop,partner,line)||local&&route(court,shop,shop.origin,line))?"blocked":"waiting";
                list.add(new TradeView.Freight(row.id(),reason,shop.origin,0,0));
            }
        }
        return List.copyOf(list);
    }
}
