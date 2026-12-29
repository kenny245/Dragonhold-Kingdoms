package realm.kingdoms;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.registries.ForgeRegistries;
import static realm.kingdoms.Commerce.*;
import static realm.kingdoms.TradeStatus.*;

/** One counter session per player per world. A quote binds the seller,
 * policy, unpublished inventory and projected stock, not just a price. */
final class CounterMarket {
    private static final int VALID_TICKS=1200;
    final ServerLevel world;
    final TradeBook book;
    private final Map<UUID,Session> open=new HashMap<>();
    final Map<UUID,Coffer.Session> drawers=new HashMap<>();
    final Set<UUID> seen=new HashSet<>();
    boolean saved;
    long supplyTick=Long.MIN_VALUE;
    record Session(TradeView view,BlockPos pos,Counter counter,Policy policy,long until,Tray tray,List<Stockroom.Shelf> shelves,boolean direct){
        boolean inReach(ServerPlayer p){return reachable(p,pos,counter,direct);}
    }
    private static boolean reachable(ServerPlayer p,BlockPos pos,Counter c,boolean direct){
        if(!direct)return pos.distToCenterSqr(p.position())<=36;
        var seller=c.merchant();
        return seller!=null&&seller.level()==p.level()&&seller.isAlive()&&p.distanceToSqr(seller)<=36;
    }
    record Result(TradeStatus status,TradeView view){}
    private record Profile(int score,int discount){}
    CounterMarket(ServerLevel world){this.world=world;book=new TradeBook(world);}
    Session session(ServerPlayer player){return open.get(player.getUUID());}
    void close(UUID player){
        drawers.remove(player);
        var old=open.remove(player);
        if(old!=null&&old.direct&&old.counter.merchant() instanceof Human h&&player.equals(h.day.visitor))
            h.day.visitor=null;
    }
    void suspend(LivingEntity seller){
        open.values().removeIf(session->session.counter.merchant()==seller);
    }
    void expire(ServerPlayer player){
        var drawer=drawers.get(player.getUUID());
        if(drawer!=null&&world.getGameTime()>=drawer.until())drawers.remove(player.getUUID());
        var session=session(player);
        if(session!=null&&(!session.inReach(player)||world.getGameTime()>=session.until+VALID_TICKS))
            close(player.getUUID());
    }
    private static long token(){
        long n;
        do n=ThreadLocalRandom.current().nextLong();while(n==0);
        return n;
    }
    private static Profile profile(ServerPlayer player,Counter counter,Court court,Policy policy){
        var file=court.law.peek(player.getUUID(),counter.owner());
        int standing=file==null?0:file.standing(court.time());
        int personal=file==null?0:file.trade(counter.site(),court.time());
        return new Profile(standing,policy.adjustment(personal));
    }
    /** Read-only menu eligibility. Do not open the till or issue a quote. */
    boolean canOffer(Court court,ServerPlayer p,LivingEntity seller){
        return access(p,seller.blockPosition(),Counters.personal(court,seller),court,true)==OK;
    }
    private TradeStatus access(ServerPlayer p,BlockPos pos,Counter c,Court court,boolean direct){
        if(p.level()!=world||court==null||court.player(p.getUUID())!=p||!Court.actual(p))return WORLD;
        if(p.containerMenu!=p.inventoryMenu||p.isSleeping())return MENU;
        if(!direct&&!Watch.loaded(world,pos,0))return DISTANCE;
        if(c!=null&&WarAlarm.closed(court.watch,c.site()))return ALARM;
        if(c==null||c.merchant()==null)return CLOSED;
        var seller=c.merchant();
        if(seller instanceof Human h&&h.freight==0&&(!h.resident()||h.guard()||court.map.residence(h)<0))return CLOSED;
        if(!reachable(p,pos,c,direct)||direct&&!p.hasLineOfSight(seller))return DISTANCE;
        if(direct&&!c.equals(Counters.personal(court,seller)))return CHANGED;
        if(seller.level()!=world||seller.isRemoved()||!seller.isAlive()||
            (!direct&&!Counters.inTown(court,c,pos))||
            world.getEntity(seller.getUUID())!=seller)return CLOSED;
        if(seller.isSleeping())return RESTING;
        if(seller.isBaby())return ADULT;
        var place=court.map.sites.get(c.site());
        if(place!=null&&place.house()!=c.owner())return CHANGED;
        if(court.response.sealed(c.site())||place!=null&&court.response.frightened(seller,place))return ALARM;
        if(c.owner()>0&&c.owner()<8&&Watch.foes(world,c.owner(),Crown.HOME))return EMBARGO;
        if(court.law.grade(p.getUUID(),c.owner(),c.site(),court.time())>=Justice.REFUSE)return REFUSAL;
        return OK;
    }
    private boolean shortage(int site,int owner,UUID keeper){
        var economy=Watch.border(world);
        if(economy==null||owner>=8)return false;
        var stores=Provision.owner(economy,site);
        if(stores==null)return false;
        int meals=book.stock.count(site,keeper,"bread");
        if(stores.warehouse.bays.isEmpty())meals+=stores.grain;
        else for(var bay:stores.warehouse.bays)if(bay.site==site)
            meals+=stores.warehouse.at(stores,bay,Warehouse.BREAD);
        return meals<24;
    }
    private int distance(int house){
        int supplier=switch(house){case 1->6;case 3->7;case 5->1;case 6,7->3;default->9;};
        Site a=null,b=null;
        for(var site:Site.chart(world).sites)if(site.type()==Site.CAPITAL){
            if(site.house()==house)a=site;if(site.house()==supplier)b=site;
        }
        return a==null||b==null?4800:(int)Math.ceil(Math.sqrt(a.d2(b.x(),b.z())));
    }
    private Collection<Goods.Line> lines(int site,int origin,long turn){
        var stock=book.stock.entries();
        return Goods.lines(origin,id->{
            var key=new Stockroom.Key(site,Stockroom.SHARED,id);
            var bin=stock.get(key);
            return bin!=null&&turn<bin.due()||book.unresolved(key,turn);
        });
    }
    private List<TradeView.Route> routes(ServerPlayer player,long turn){
        var result=new ArrayList<TradeView.Route>();
        for(var site:Site.chart(world).sites){
            int h=site.house();
            if(site.type()!=Site.CAPITAL||h<1||h>7)continue;
            for(var item:lines(site.key(),h,turn))if(item.kind()==Goods.Kind.ORDER){
                var frontier=Watch.border(world);
                int owner=frontier==null?h:frontier.sim.ownerOf(site.key());
                var shelf=book.stock.quote(site.key(),0,null,h,item,turn,shortage(site.key(),owner,null),distance(h));
                var bin=shelf.bin();var gate=site.waypoint();
                int price=Goods.price(item,0,0,0,bin.shortage(),bin.left()).unit();
                var status=Counters.policy(player,owner).permission(item);
                int left=book.stock.sellable(shelf.key(),item,bin.left(),price);
                if(status==OK&&left==0)status=STOCK;
                result.add(new TradeView.Route(h,gate.getX(),gate.getZ(),item.id(),left,price,
                    bin.opened(),bin.due(),bin.shortage(),status));
            }
        }
        return List.copyOf(result);
    }
    Result chart(ServerPlayer player){
        if(book.failed)return new Result(FROZEN,null);
        long turn=book.turn(world);var news=routes(player,turn);
        if(!book.saveOrders())return new Result(FROZEN,null);
        return new Result(OK,new TradeView(token(),token(),true,0,"","",0,0,0,turn,0,0,0,0,0,OK,0,List.of(),news,List.of(),null));
    }
    private static ItemStack sample(Goods.Line line){
        if(line.item().isEmpty())return ItemStack.EMPTY;
        if(line.id().equals("binding"))return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Enchantments.UNBREAKING,2));
        Item item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(line.item()));
        return item==null?ItemStack.EMPTY:new ItemStack(item);
    }
    private TradeView.Row row(ServerPlayer p,Counter counter,Policy policy,Profile profile,Tray tray,Stockroom.Shelf shelf,long funds,RegionalMarkets.Board market){
        var line=shelf.line();var bin=shelf.bin();
        var status=book.held(shelf,counter.stall())||book.awaitingHorse(p.getUUID(),shelf,counter.stall())?FROZEN:policy.permission(line);
        if(status==OK&&line.standing()>profile.score&&line.standing()>0)status=LEVEL;
        if(status==OK&&bin.left()==0)status=STOCK;
        var repair=line.kind()==Goods.Kind.REPAIR?tray.repair():new Tray.Repair(OK,0,0,0,0);
        var product=MarketGoods.product(line);
        int allowance=bin.left();
        Goods.Price price;
        if(product!=null){
            var town=market.town();
            int units=market.count(product);
            int limit=town.allowance(product,line.bid());
            allowance=book.stock.allowance(shelf,counter.stall(),limit,book.clock);
            price=town.quote(product,units,line.bid(),profile.discount,policy.tariffBasisPoints());
        }else price=Goods.price(line,repair.fee(),profile.discount,policy.tariffBasisPoints(),bin.shortage(),bin.left());
        int left=book.stock.sellable(shelf.key(),line,allowance,price.unit());
        if(status==OK&&left==0)status=STOCK;
        if(product==null&&left!=bin.left()&&line.kind()==Goods.Kind.BUY)
            price=Goods.price(line,repair.fee(),profile.discount,policy.tariffBasisPoints(),bin.shortage(),left);
        var item=sample(line);
        int available=line.kind()==Goods.Kind.CHANGE?tray.amount(new ItemStack(Mint.coin(line.from()))):item.isEmpty()?0:tray.amount(item);
        if(status==OK){
            if(!line.item().isEmpty()&&item.isEmpty())status=UNAVAILABLE;
            else if(line.kind()==Goods.Kind.REPAIR)status=repair.status();
            else if(line.kind()==Goods.Kind.REST)status=Hospitality.room(p,counter.bed());
            else if(line.kind()==Goods.Kind.HORSE)status=Hospitality.space(p,counter.paddock());
            else if(line.kind()==Goods.Kind.CHANGE&&available<(line.from()<line.to()?100:1))status=tray.excluded()>0?ODD:COINS;
            else if(line.bid()&&available<line.count())status=GOODS;
            if(status==OK&&!line.bid()&&funds<price.unit())status=tray.excluded()>0?ODD:MONEY;
        }
        return new TradeView.Row(line.id(),price.unit(),price.tax(),left,available,bin.opened(),bin.due(),bin.shortage(),
            repair.item(),repair.damage(),repair.maximum(),status);
    }
    Result open(ServerPlayer player,BlockPos pos,Counter counter){
        close(player.getUUID());
        return show(player,pos,counter,token(),true,OK,0,false);
    }
    Result openResident(ServerPlayer player,BlockPos pos,Counter counter){
        return show(player,pos,counter,token(),true,OK,0,true);
    }
    private Result show(ServerPlayer p,BlockPos pos,Counter counter,long session,boolean opening,TradeStatus message,int missing,boolean direct){
        var court=Watch.court(world);
        var access=access(p,pos,counter,court,direct);
        if(access!=OK)return new Result(access,null);
        var ready=book.recover(p,court);
        if(ready!=OK)return new Result(ready,null);
        var district=book.network.towns.get(counter.site());
        if(district!=null&&district.owner!=counter.owner()){
            MarketSupply.titles(court.map,book);
            if(book.failed)return new Result(FROZEN,null);
        }
        var keeperId=counter.merchant().getUUID();
        TradeNetwork.Wagon freight=null;
        if(counter.merchant() instanceof Human carrier&&carrier.freight!=0){
            var visit=book.network.visits.get(carrier.tradeOrigin);
            if(visit==null||visit.returning||visit.trip.id!=carrier.freight)return new Result(CLOSED,null);
            freight=visit.trip;
        }else{
            String post=counter.posting()!=null?"posted/"+keeperId:
                Scriptorium.profile(counter.merchant())!=null?Life.shop(counter.merchant()):"keeper/"+keeperId;
            if(!book.admit(keeperId,post,counter.site(),counter.stall(),counter.origin(),counter.services()))return new Result(FROZEN,null);
            MarketSupply.licence(book,counter);
        }
        var tray=new Tray(p);long funds=tray.total(),turn=book.turn(world);
        var policy=Counters.policy(p,counter.owner());
        var profile=profile(p,counter,court,policy);
        int origin=counter.origin(),site=counter.site(),services=counter.services();
        var shelves=new ArrayList<Stockroom.Shelf>();
        var rows=new ArrayList<TradeView.Row>();
        var market=RegionalMarkets.board(court,book,counter,freight==null);
        var catalogue=freight==null?market.lines(lines(site,origin,turn),services):
            List.of(Goods.get(origin,freight.product().id(true)));
        for(var line:catalogue){
            if(!Goods.offered(line,services,site,origin))continue;
            var offer=book.stock.quote(site,counter.stall(),counter.merchant().getUUID(),origin,line,turn,shortage(counter.site(),counter.owner(),counter.merchant().getUUID()),
                line.kind()==Goods.Kind.ORDER?distance(origin):0);
            shelves.add(offer);rows.add(row(p,counter,policy,profile,tray,offer,funds,market));
        }
        var place=court.map.sites.get(site);
        String label=place!=null?place.label():Crown.of(origin).places()[0];
        List<TradeView.Route> news=(services&(FARM|GUILD|INN|BOOKS|Goods.CARTOGRAPHER|Goods.LIBRARIAN|Goods.SCRIBE))!=0?routes(p,turn):List.of();
        if(!book.saveOrders())return new Result(FROZEN,null);
        String keeper=counter.merchant().getName().getString();
        if(freight!=null)keeper=Life.name(counter.merchant())+" · "+
            StatusNote.of(StatusNote.Code.CARAVAN_FACTOR).render(!p.getLanguage().startsWith("zh"));
        if(keeper.length()>64)keeper=keeper.substring(0,63)+"…";
        var shop=book.stock.traders.get(keeperId);
        // Consignment origin travels in the delivery note. Specialty, wood
        // species and pricing all use the destination's market profile.
        if(freight!=null&&(market.town()==null||rows.size()!=1))return new Result(CHANGED,null);
        var notes=freight==null?MarketSupply.news(court,book,shop,rows):List.of(
            new TradeView.Freight(rows.get(0).id(),"consigned",origin,shop.count(freight.product().item()),0));
        var report=new TradeView(session,token(),opening,site,label,keeper,counter.owner(),freight==null?origin:market.town().origin,
            services,turn,funds,tray.excluded(),profile.score,profile.discount,policy.tariffBasisPoints(),message,missing,
            rows,news,notes,market.industry());
        open.put(p.getUUID(),new Session(report,pos.immutable(),counter,policy,court.time()+VALID_TICKS,tray,List.copyOf(shelves),direct));
        // Do not interrupt the keeper until a closeable session exists.
        if(direct)Life.face(counter.merchant(),p);
        return new Result(message,report);
    }

    Result act(ServerPlayer p,TradeView.Request action,Counter current){
        var previous=session(p);
        if(previous==null||previous.view.session()!=action.session())return new Result(MENU,null);
        if(action.choice()==TradeView.CLOSE){close(p.getUUID());return new Result(OK,null);}
        if(previous.view.token()!=action.token())return new Result(EXPIRED,null);
        // Consume the token before any lookup capable of executing a service.
        close(p.getUUID());
        Court court=Watch.court(world);
        if(court!=null&&WarAlarm.closed(court.watch,previous.counter.site()))return new Result(ALARM,null);
        if(!previous.inReach(p))return new Result(DISTANCE,null);
        if(current!=null&&current.merchant()!=null&&current.merchant()!=previous.counter.merchant())
            return new Result(CHANGED,null);
        var status=access(p,previous.pos,current,court,previous.direct);
        if(status!=OK)return new Result(status,null);
        if(action.choice()!=TradeView.REFRESH)status=settle(p,court,previous,current,action.choice(),action.lots());
        if(status==FROZEN||status==RESTED||status==CHECKPOINT)return new Result(status,null);
        return show(p,previous.pos,current,action.session(),false,status,previous.tray.missing(),previous.direct);
    }
    private TradeStatus settle(ServerPlayer p,Court court,Session session,Counter current,int index,int lots){
        var view=session.view;
        if(index<0||index>=session.shelves.size()||lots<1||lots>Goods.MAX_LOTS)return LOTS;
        var previous=view.rows().get(index);long turn=book.turn(world);
        if(court.time()>=session.until||turn>=previous.due())return EXPIRED;
        var policy=Counters.policy(p,current.owner());
        var profile=profile(p,current,court,policy);
        if(current.merchant()!=session.counter.merchant()||!current.equals(session.counter)||
            !session.policy.equals(policy)||profile.score!=view.score()||
            profile.discount!=view.reputation())return CHANGED;
        if(!session.tray.matches(p))return INVENTORY;
        var line=session.shelves.get(index).line();
        if(line.single()&&lots!=1)return LOTS;
        var offer=book.stock.quote(current.site(),current.stall(),current.merchant().getUUID(),current.origin(),line,turn,shortage(current.site(),current.owner(),current.merchant().getUUID()),
            line.kind()==Goods.Kind.ORDER?distance(current.origin()):0);
        var tray=session.tray;
        var market=RegionalMarkets.board(court,book,current,false);
        var product=MarketGoods.product(line);
        if(market.industry()!=view.industry()||product!=null&&!market.products().contains(product))return CHANGED;
        var now=row(p,current,policy,profile,tray,offer,tray.total(),market);
        if(now.reason()!=OK)return now.reason();
        if(!previous.equals(now)||!session.shelves.get(index).equals(offer))return CHANGED;
        if(now.left()<lots||offer.bin().left()<lots)return STOCK;
        int units=line.units(lots);
        int total=Math.multiplyExact(now.unit(),lots),tax=Math.multiplyExact(now.tax(),lots);
        int debit=line.bid()?-total:total;
        var result=switch(line.kind()){
            case BUY->tray.buy(sample(line),units,debit);
            case SELL,ORDER->{
                var accepted=tray.take(sample(line),units);
                yield accepted==OK?tray.pay(debit):accepted;
            }
            case REPAIR->tray.mend(debit);
            case HORSE,REST->tray.pay(debit);
            case CHANGE->tray.exchange(line,lots);
        };
        if(result!=OK)return result;
        if(view.wallet()-tray.total()!=debit)throw new IllegalStateException("Non-conserving market plan");
        int before=offer.bin().left();
        var receipt=new TradeBook.Receipt(book.next(),turn,current.site(),current.stall(),current.owner(),current.origin(),
            line.id(),lots,units,debit,tax,before,line.limited()?before-lots:before);
        Horse horse=line.kind()==Goods.Kind.HORSE?Hospitality.prepare(p,current.paddock()):null;
        if(line.kind()==Goods.Kind.HORSE&&horse==null)return HORSE_SPACE;
        var bed=line.kind()==Goods.Kind.REST?current.bed():null;
        var ticket=book.ticket(p,tray,receipt,offer,null,horse==null?null:horse.getUUID(),bed);
        var committed=book.exchange(p,court,tray,ticket,()->{
            if(horse!=null)return Hospitality.handover(p,current.paddock(),horse);
            if(bed!=null)return Hospitality.stay(p,bed);
            return OK;
        });
        if(committed!=OK)return committed;
        return switch(line.kind()){
            case BUY->BOUGHT;case SELL,ORDER->SOLD;case CHANGE->EXCHANGED;
            case REPAIR->REPAIRED;case REST->RESTED;case HORSE->DELIVERED;
        };
    }
}
