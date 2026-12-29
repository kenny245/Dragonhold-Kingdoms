package realm.kingdoms;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import static realm.kingdoms.TradeStatus.*;

/** The royal coffer has collection windows at the capital's public granaries.
 * It never spends shop float, uncollected duties or the old operating gold. */
public final class Coffer {
    private Coffer(){}
    private static final int LIMIT=23_040_000;
    record Balance(long cash,long due,long moving,int loads,int source,long received,int bread){}
    static Balance balance(ServerLevel world){
        return balance(world,Commerce.market(world).book);
    }
    static Balance balance(ServerLevel world,TradeBook book){
        var court=Watch.court(world);
        if(court==null||book==null||book.failed)return new Balance(0,0,0,0,-1,0,0);
        var stock=book.stock;var office=stock.guild.offices[0];
        long turn=book.observedTurn(world);int loads=0,bread=0;
        for(var entry:stock.traders.entrySet()){
            var shop=entry.getValue();
            if(shop.owner!=0||shop.site<0)continue;
            var town=court.map.sites.get(shop.site);
            if(town==null||town.house()!=0)continue;
            if(shop.crate!=null&&shop.crate.buyer()==0)loads++;
            if(shop.count("bread")<3||MarketSupply.blocked(court,shop.site)||book.prepared!=null||
                !MarketSupply.licensed(court,entry.getKey(),shop)||MarketSupply.disputed(book,entry.getKey(),shop))continue;
            var region=court.watch.frontier==null?null:book.network.towns.get(shop.site);
            var line=Goods.get(shop.origin,region==null?"buy_bread":"ask_bread");
            if(!Goods.offered(line,shop.services,shop.site,shop.origin))continue;
            var q=stock.project(shop.site,shop.stall,entry.getKey(),shop.origin,line,turn,false,0);
            int left=region==null?q.bin().left():stock.allowance(q,shop.stall,
                MarketGoods.product(line).lots(region.industry,region.origin,false),turn);
            if(!book.held(q,shop.stall))bread+=line.count()*stock.sellable(q.key(),line,left,0);
        }
        return new Balance(office.cash,stock.duties[0],office.moving,loads,office.source,office.received,bread);
    }

    record Session(Granary.Address address,long nonce,long until,Tray tray,long cash){}
    private static boolean authorised(Granary.Address at,ServerPlayer p){
        return at!=null&&at.bay().site==at.f().sim.capital(0)&&at.authorised(p)&&at.reachable(p)&&Court.actual(p)&&
            p.getUUID().equals(at.f().watch.court.book.ruler)&&p.containerMenu==p.inventoryMenu&&!p.isSleeping();
    }
    static void open(Granary.Address at,ServerPlayer p){
        var page=begin(at,p);
        if(page!=null)send(p,page);
    }
    static Page begin(Granary.Address at,ServerPlayer p){
        if(!authorised(at,p))return null;
        var market=Commerce.market(at.f().world);
        market.close(p.getUUID());
        var status=market.book.recover(p,at.f().watch.court);
        if(status!=OK){p.displayClientMessage(Commerce.recoveryMessage(p,status),false);return null;}
        return present(market,p,at,0,0,OK);
    }
    private static Page present(CounterMarket m,ServerPlayer p,Granary.Address at,long old,int moved,TradeStatus status){
        long nonce;
        do nonce=ThreadLocalRandom.current().nextLong();while(nonce==0||nonce==old);
        var b=balance(m.world);
        var tray=new Tray(p);
        m.drawers.put(p.getUUID(),new Session(at,nonce,m.world.getGameTime()+1200,tray,b.cash));
        return new Page(nonce,old,at.pos(),tray.total(),b.cash,b.due,b.moving,b.source,b.received,moved,status);
    }
    private static TradeStatus transfer(TradeBook book,Court court,ServerPlayer p,Session session,int amount){
        var at=session.address;
        if(at.f()!=court.watch.frontier||!authorised(at,p)||at.f().world!=court.world)return CLOSED;
        var now=Granary.at(at.f(),at.pos());
        if(now==null||now.bay()!=at.bay())return CHANGED;
        if(court.time()>=session.until)return EXPIRED;
        var ready=book.recover(p,court);
        if(ready!=OK)return ready;
        for(var ticket:book.disputed.values())if(ticket.receipt().coffer())return FROZEN;
        var guild=book.stock.guild;
        if(guild.offices[0].cash!=session.cash)return CHANGED;
        if(!guild.coversCash(amount))return MONEY;
        var tray=session.tray;
        if(!tray.matches(p))return INVENTORY;
        var debit=tray.pay(amount);
        if(debit!=OK)return debit;
        var receipt=new TradeBook.Receipt(book.next(),book.turn(court.world),0,0,0,0,
            "coffer",1,1,amount,0,0,0);
        return book.exchange(p,court,tray,book.ticket(p,tray,receipt,null,null,null,null),()->OK);
    }
    static Page act(CounterMarket market,ServerPlayer p,Order order){
        var session=market.drawers.get(p.getUUID());
        if(session==null||session.nonce!=order.nonce)return null;
        market.drawers.remove(p.getUUID());
        if(order.amount==0)return null;
        var c=Watch.court(market.world);
        var status=c==null?WORLD:transfer(market.book,c,p,session,order.amount);
        if(status==WORLD||status==CLOSED||status==EXPIRED||status==FROZEN||status==CHECKPOINT||
                status==CHANGED&&!authorised(session.address,p)){
            return new Page(0,session.nonce,session.address.pos(),0,0,0,0,-1,0,0,status);
        }
        return present(market,p,session.address,session.nonce,status==OK?order.amount:0,status);
    }
    record Order(long nonce,int amount){
        Order {
            if(nonce==0||amount< -LIMIT||amount>LIMIT)throw new IllegalArgumentException("Bad transfer request");
        }
        void write(FriendlyByteBuf b){b.writeLong(nonce).writeInt(amount);}
        static Order read(FriendlyByteBuf b){
            if(b.readableBytes()!=12)throw new IllegalArgumentException("Invalid transfer size");
            return new Order(b.readLong(),b.readInt());
        }
    }
    public record Page(long nonce,long previous,BlockPos at,long wallet,long cash,long due,long moving,
                       int source,long received,int moved,TradeStatus status){
        public Page {
            if(nonce==previous||wallet<0||wallet>LIMIT||cash<0||due<0||moving<0||
                    source< -1||source>10||received<0||moved< -LIMIT||moved>LIMIT)
                throw new IllegalArgumentException("Invalid coffer");
        }
        void write(FriendlyByteBuf b){
            b.writeLong(nonce).writeLong(previous);b.writeBlockPos(at);b.writeLong(wallet).writeLong(cash)
             .writeLong(due).writeLong(moving).writeByte(source).writeLong(received).writeInt(moved).writeByte(status.ordinal());
        }
        static Page read(FriendlyByteBuf b){
            if(b.readableBytes()!=70)throw new IllegalArgumentException("Invalid coffer report");
            long nonce=b.readLong(),previous=b.readLong();var at=b.readBlockPos();
            long wallet=b.readLong(),cash=b.readLong(),due=b.readLong(),moving=b.readLong();
            int source=b.readByte();long received=b.readLong();int moved=b.readInt(),why=b.readUnsignedByte();
            if(why>=TradeStatus.values().length)throw new IllegalArgumentException("Invalid transfer status");
            return new Page(nonce,previous,at,wallet,cash,due,moving,source,received,moved,TradeStatus.values()[why]);
        }
        public void order(int amount){TradeView.BUS.sendToServer(new Order(nonce,amount));}
    }
    private static void send(ServerPlayer p,Page page){TradeView.BUS.send(PacketDistributor.PLAYER.with(()->p),page);}
    static void register(){
        TradeView.BUS.registerMessage(2,Order.class,Order::write,Order::read,(order,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                var world=p.serverLevel();
                if(net.getNetworkManager().isConnected()&&Watch.court(world)!=null){
                    var page=act(Commerce.market(world),p,order);
                    if(page!=null)send(p,page);
                }
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        TradeView.BUS.registerMessage(3,Page.class,Page::write,Page::read,(page,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->realm.kingdoms.client.CoinDesk.receive(page)));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
