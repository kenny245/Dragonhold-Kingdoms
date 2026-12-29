package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import static realm.kingdoms.TradeStatus.*;

/** Kingdom shops are opened by their registered keepers. The player's
 * opt-in cartography desk can still employ a vanilla cartographer. */
final class Commerce {
    static final int FARM=Goods.FARM,SMITH=Goods.SMITH,INN=Goods.INN,STABLE=Goods.STABLE,BOOKS=Goods.BOOKS,
        GUILD=Goods.GUILD,JEWEL=Goods.JEWEL,WORKSHOP=Goods.WORKSHOP,EXCHANGE=Goods.EXCHANGE;
    static final int RELIEF=Reputation.COIN_COST;
    record Counter(int site,int stall,int origin,int owner,int services,LivingEntity merchant,
                   BlockPos bed,BlockPos paddock,long revision,HomeCounter.Posting posting){
        Counter(int site,int stall,int origin,int owner,int services,LivingEntity merchant,
                BlockPos bed,BlockPos paddock,long revision){
            this(site,stall,origin,owner,services,merchant,bed,paddock,revision,null);
        }
        Counter {
            if(site<0||site>Justice.LAST_SITE||stall<0||origin<0||origin>10||owner<0||owner>10||services<1||services>Goods.ALL)
                throw new IllegalArgumentException("Invalid shop location");
            if(bed!=null)bed=bed.immutable();
            if(paddock!=null)paddock=paddock.immutable();
        }
    }
    record Policy(int tariffBasisPoints,boolean goods,boolean official,boolean trade,long revision){
        Policy {
            if(tariffBasisPoints<0||tariffBasisPoints>10_000)throw new IllegalArgumentException("Invalid tariff");
        }
        // A trade pact adds six percentage points to a regular retail
        // discount. It cannot cancel a judicial surcharge or exceed 20%.
        int adjustment(int personal){
            return trade&&personal<=0?Math.max(-20,personal-Diplomacy.TRADE_REDUCTION):personal;
        }
        TradeStatus permission(Goods.Line line){
            if(line.kind()==Goods.Kind.CHANGE)return OK;
            if(!goods)return EMBARGO;
            if(!official&&line.kind()==Goods.Kind.ORDER)return OFFICIAL;
            if(!official&&line.luxury())return LUXURY;
            return OK;
        }
    }
    private static CounterMarket current;
    static TradeBook existing(ServerLevel world){return current!=null&&current.world==world?current.book:null;}
    static CounterMarket market(ServerLevel world){
        if(current==null||current.world!=world){
            current=new CounterMarket(world);
            var court=Watch.court(world);
            if(court!=null)MarketSupply.titles(court.map,current.book);
        }
        return current;
    }
    static void suspend(Human seller){
        if(current!=null&&current.world==seller.level())current.suspend(seller);
    }
    static void interrupt(ServerPlayer player,int site,boolean linked){
        if(current==null||current.world!=player.level())return;
        var session=current.session(player);
        if(session==null||session.counter().site()!=site)return;
        current.close(player.getUUID());
        if(linked)TradeView.end(session.view().session(),ALARM).send(player);
    }
    static void register(){
        TradeView.register();
        var bus=MinecraftForge.EVENT_BUS;
        ShopSites.register(bus);
        bus.addListener(EventPriority.HIGH,false,PlayerInteractEvent.RightClickBlock.class,Commerce::open);
        bus.addListener(EventPriority.LOWEST,false,TickEvent.PlayerTickEvent.class,Commerce::tick);
        bus.addListener(EventPriority.NORMAL,false,PlayerEvent.PlayerLoggedOutEvent.class,Commerce::logout);
        bus.addListener(EventPriority.NORMAL,false,PlayerEvent.PlayerChangedDimensionEvent.class,Commerce::close);
        bus.addListener(EventPriority.NORMAL,false,PlayerEvent.Clone.class,Commerce::close);
        bus.addListener(EventPriority.NORMAL,false,PlayerEvent.SaveToFile.class,e->{
            if(e.getEntity() instanceof ServerPlayer p&&!BookIO.integratedHost(p)){
                var world=p.getServer().overworld();
                var f=Watch.border(world);
                if(f!=null)f.deposits.pin(p);
                var court=Watch.court(world);
                if(court!=null&&current!=null&&current.world==world){
                    current.book.saved(p,court);
                    if(f!=null)f.deposits.saved(p);
                }
            }
        });
        bus.addListener(EventPriority.NORMAL,false,LevelEvent.Save.class,e->{
            if(e.getLevel() instanceof ServerLevel world){
                PrivateTrade.saved(world);
                var f=Watch.border(world);
                if(f!=null)for(var player:world.players())if(BookIO.integratedHost(player))f.deposits.pin(player);
            }
            if(current!=null&&current.world==e.getLevel()){current.book.saveOrders();current.saved=true;}
        });
        bus.addListener(EventPriority.LOWEST,false,EntityJoinLevelEvent.class,e->{
            if(e.loadedFromDisk()&&e.getEntity() instanceof Horse horse)witness(horse);
        });
        bus.addListener(EventPriority.LOWEST,false,LivingDeathEvent.class,e->{
            if(e.getEntity() instanceof Horse horse)witness(horse);
        });
        bus.addListener(EventPriority.NORMAL,false,ServerStoppedEvent.class,e->{
            if(current!=null&&current.world.getServer()==e.getServer())current=null;
        });
    }
    // A paid mount can load and die in another dimension before its owner
    // ever ticks in the overworld. Record the identities while they are known.
    private static void witness(Horse horse){
        if(!(horse.level() instanceof ServerLevel level))return;
        var owner=horse.getOwnerUUID();
        if(owner==null)return;
        var id=horse.getUUID();
        var server=level.getServer();
        server.execute(()->{
            if(server.isStopped()||server.getLevel(level.dimension())!=level)return;
            var world=server.overworld();
            if(world==null||current!=null&&current.world!=world)return;
            if(current!=null||TradeBook.stored(world))market(world).book.witnessed(id,owner);
        });
    }
    private static void close(PlayerEvent event){
        if(current!=null&&event.getEntity() instanceof ServerPlayer p)current.close(p.getUUID());
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(current==null||!(e.getEntity() instanceof ServerPlayer p))return;
        var id=p.getUUID();current.close(id);current.seen.remove(id);current.book.leave(id);
    }
    static Component recoveryMessage(ServerPlayer p,TradeStatus state){
        if(state==SPACE){
            var f=Watch.border(p.serverLevel());
            if(f!=null&&!f.deposits.settled(p))return Component.translatable("dragonkingdoms.depot.hold");
        }
        if(state==UNAVAILABLE)return Component.literal(StatusNote.of(StatusNote.Code.DEPOT_MISSING)
            .render(!p.getLanguage().startsWith("zh")));
        return state.message();
    }
    private static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var court=Watch.court(p.level());if(court==null)return;
        var m=market(court.world);var id=p.getUUID();
        if(m.seen.add(id)){
            var result=m.book.recover(p,court);
            if(result!=OK)p.displayClientMessage(recoveryMessage(p,result),false);
            else if(court.watch.frontier!=null)court.watch.frontier.deposits.saved(p);
        }
        long now=court.time();
        if(now%40==0&&m.supplyTick!=now){
            m.supplyTick=now;
            MarketSupply.step(court,m.book);
        }
        if(m.saved){
            m.saved=false;
            var f=court.watch.frontier;
            for(var other:m.world.getServer().getPlayerList().getPlayers()){
                m.book.saved(other,court);
                if(f!=null)f.deposits.saved(other);
            }
            if(f!=null)f.deposits.savedOffline(m.book);
        }
        if(!Court.actual(p)||p.containerMenu!=p.inventoryMenu||p.isSleeping())m.close(id);
        else m.expire(p);
    }
    static boolean resident(Court court,PlayerInteractEvent.EntityInteract event,ServerPlayer p,LivingEntity seller){
        int key=court.map.residence(seller);
        if(key<0&&!(seller instanceof Human h&&h.freight!=0))return false;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
        if(event.getHand()!=InteractionHand.MAIN_HAND)return true;
        if(!Court.actual(p)){p.displayClientMessage(WORLD.message(),true);return true;}
        if(seller.getType()==EntityType.VILLAGER)court.watch.migrationHint(p);
        if(!p.isShiftKeyDown()&&offer(court,p,seller))return true;
        if(Life.managed(seller))Parley.open(court,p,seller);
        else if(!p.isShiftKeyDown())p.displayClientMessage(Component.translatable("dragonkingdoms.market.no_shop"),true);
        return true;
    }
    static boolean offer(Court court,ServerPlayer p,LivingEntity seller){
        var market=market(p.serverLevel());
        market.close(p.getUUID());
        if(WarAlarm.limited(court,seller)){
            p.displayClientMessage(WarAlarm.closed(),true);return true;
        }
        var counter=Counters.personal(court,seller);
        if(counter==null)return false;
        deliver(p,market.openResident(p,seller.blockPosition(),counter));
        return true;
    }
    private static void open(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getEntity() instanceof ServerPlayer p)||
            p.isShiftKeyDown()||p.level().dimension()!=net.minecraft.world.level.Level.OVERWORLD)return;
        BlockPos pos=event.getPos().immutable();
        if(pos.distToCenterSqr(p.position())>36||!Watch.loaded(p.serverLevel(),pos,0))return;
        Counter counter=Counters.find(p,pos);
        if(counter==null)return;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
        if(event.getHand()!=InteractionHand.MAIN_HAND)return;
        var seller=counter.merchant();
        if(WarAlarm.closed(Watch.running(p.serverLevel()),counter.site())){
            p.displayClientMessage(WarAlarm.closed(),true);return;
        }
        var here=Watch.running(p.serverLevel());
        if(here!=null){
            ShopGuide guide=null;
            if(counter.site()>Justice.FRONTIER)guide=ShopGuide.frontier(here,counter.site(),p,pos,true);
            else for(var site:here.chart.sites)if(site.key()==counter.site()){
                guide=ShopGuide.nearby(here,site,p,pos,true);break;
            }
            var entry=guide==null?null:guide.at(pos);
            if(entry!=null){
                guide.send(p);
                if(!entry.available()){
                    p.displayClientMessage(Component.translatable("dragonkingdoms.atlas."+entry.key()),true);return;
                }
                here.trackMerchant(p,pos);
                var location=entry.location();
                p.displayClientMessage(Component.translatable("dragonkingdoms.market.keeper",entry.name(),
                    location.getX(),location.getY(),location.getZ()),true);
                return;
            }
        }
        if(here==null||seller==null||seller.isInvisibleTo(p)||seller.isSleeping()||
            here.court.response.sealed(counter.site())||counter.owner()>0&&counter.owner()<8&&
            Watch.foes(p.serverLevel(),counter.owner(),0)||
            here.court.law.grade(p.getUUID(),counter.owner(),counter.site(),here.court.time())>=Justice.REFUSE){
            p.displayClientMessage(CLOSED.message(),true);return;
        }
        if(counter.site()!=0||here.court.map.residence(seller)==0){
            if(!Counters.inTown(Watch.court(p.level()),counter,pos))
                p.displayClientMessage(CLOSED.message(),true);
            else p.displayClientMessage(Component.translatable("dragonkingdoms.market.keeper",
                seller.getDisplayName(),seller.getBlockX(),seller.getBlockY(),seller.getBlockZ()),true);
            return;
        }
        var result=market(p.serverLevel()).open(p,pos,counter);
        deliver(p,result);
    }
    static void chart(ServerPlayer p){
        if(!Court.actual(p)||Watch.court(p.level())==null){p.displayClientMessage(WORLD.message(),true);return;}
        deliver(p,market(p.serverLevel()).chart(p));
    }
    private static void deliver(ServerPlayer p,CounterMarket.Result result){
        if(result==null)return;
        if(result.view()!=null)result.view().send(p);
        else if(result.status()!=OK)p.displayClientMessage(recoveryMessage(p,result.status()),false);
    }
    static void handle(ServerPlayer p,TradeView.Request action){
        var market=current;
        if(market==null||market.world!=p.level())return;
        var session=market.session(p);
        if(action.choice()==TradeView.CLOSE){
            if(session!=null&&session.view().session()==action.session())market.close(p.getUUID());
            return;
        }
        if(session==null||session.view().session()!=action.session()){TradeView.end(action.session(),MENU).send(p);return;}
        if(action.token()!=session.view().token()){p.displayClientMessage(EXPIRED.message(),false);return;}
        if(WarAlarm.closed(Watch.running(p.serverLevel()),session.counter().site())){
            interrupt(p,session.counter().site(),true);return;
        }
        if(action.choice()==TradeView.TALK){
            var seller=session.counter().merchant();
            if(seller instanceof Human){
                TradeStatus why;
                if(!seller.isAlive()||seller.isRemoved())why=CLOSED;
                else if(!session.inReach(p)||!p.hasLineOfSight(seller)||seller.isInvisibleTo(p))why=DISTANCE;
                else if(market.world.getGameTime()>=session.until())why=EXPIRED;
                else if(Parley.fromShop(p,seller,action.session()))return;
                else why=MENU;
                market.close(p.getUUID());
                TradeView.end(action.session(),why).send(p);return;
            }
            // An opt-in vanilla cartographer has a counter but no kingdom
            // conversation. Revalidate the counter without spending anything.
            action=new TradeView.Request(action.session(),action.token(),TradeView.REFRESH,0);
        }
        var pos=session.pos();
        Counter active=null;
        if(session.inReach(p)){
            if(session.direct()){
                var court=Watch.court(p.level());
                if(court!=null)active=Counters.personal(court,session.counter().merchant());
            }else active=Counters.find(p,pos);
        }
        var result=market.act(p,action,active);
        if(result.view()==null)TradeView.end(action.session(),result.status()).send(p);
        else deliver(p,result);
    }

    /** Both restitution methods submit the same statutory case. They
     * deliberately never call the shop, availability or diplomacy checks. */
    static TradeStatus relief(Court court,ServerPlayer p,int house,boolean coin){
        var book=market(court.world).book;
        var result=book.recover(p,court);if(result!=OK)return result;
        var file=court.law.peek(p.getUUID(),house);
        if(file==null||!court.nearTownForRelief(p,house)||!court.law.canPay(p.getUUID(),house,court.time()))return CHANGED;
        int gems=Justice.gemCost(file.debt),coins=Justice.coinCost(file.debt);
        var tray=new Tray(p);
        var debit=coin?tray.pay(coins):tray.takeEmeralds(gems);
        if(debit!=OK)return debit;
        var receipt=new TradeBook.Receipt(book.next(),book.turn(court.world),0,0,house,house,
            coin?"relief_coin":"relief_gem",1,coin?coins:gems,coin?coins:0,0,0,0);
        var claim=new TradeBook.Case(file.debt,file.quoteStamp(),court.time());
        var ticket=book.ticket(p,tray,receipt,null,claim,null,null);
        return book.exchange(p,court,tray,ticket,()->{
            if(!court.law.pay(p.getUUID(),house,claim.paid(),court))return CHANGED;
            court.dirty();return OK;
        });
    }
}
