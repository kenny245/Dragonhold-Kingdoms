package realm.kingdoms;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** A bounded counter snapshot, independent of the atlas protocol. Neither
 * credentials, raw item NBT nor personal and remote inventories are sent. */
public record TradeView(long session,long token,boolean opening,int site,String label,String keeper,int owner,int origin,
                        int services,long turn,long wallet,int excluded,int score,int reputation,int tariff,
                        TradeStatus status,int missing,List<Row> rows,List<Route> routes,List<Freight> freight,MarketGoods.Industry industry){
    static final int MAX_ROWS=240,MAX_BYTES=40960;
    static final int CLOSE=-1,REFRESH=-2,TALK=-3;
    public record Row(String id,int unit,int tax,int left,int available,long opened,long due,boolean shortage,
                      int repairItem,int damage,int maximum,TradeStatus reason){
        public Row {
            if(unit<0||unit>1_000_000||tax<0||tax>unit||left<0||left>64||available<0||available>2304||
                opened<0||due<=opened||repairItem<0||repairItem>1_000_000||damage<0||damage>maximum||maximum>100_000)
                throw new IllegalArgumentException("Invalid shop row");
        }
    }
    // A supply note is informative. A wagon moving one step must not
    // invalidate an otherwise unchanged purchase confirmation.
    public record Freight(String id,String reason,int source,int units,int watches){
        public Freight {
            if(source<0||source>10||units<0||units>64||watches<0||watches>200000||
                    !Set.of("making","coming","pickup","delayed","empty","cash","blocked","waiting","backhaul","caravan","halted","consigned").contains(reason))
                throw new IllegalArgumentException("Invalid supply note");
        }
    }
    public record Route(int house,int x,int z,String id,int left,int price,long opened,long due,
                        boolean shortage,TradeStatus reason){
        public Route {
            if(house<1||house>7||Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000||
                Goods.get(house,id)==null||Goods.get(house,id).kind()!=Goods.Kind.ORDER||
                left<0||left>64||price<=0||price>1_000_000||opened<0||due<=opened)throw new IllegalArgumentException("Invalid route");
        }
    }
    record Request(long session,long token,int choice,int lots){
        Request {
            if(session==0||token==0||choice<TALK||choice>=MAX_ROWS||
                (choice>=0?(lots<1||lots>Goods.MAX_LOTS):lots!=0))throw new IllegalArgumentException("Invalid shop choice");
        }
        void write(FriendlyByteBuf b){b.writeLong(session);b.writeLong(token);b.writeShort(choice);b.writeByte(lots);}
        static Request read(FriendlyByteBuf b){
            if(b.readableBytes()!=19)throw new IllegalArgumentException("Invalid choice length");
            return new Request(b.readLong(),b.readLong(),b.readShort(),b.readUnsignedByte());
        }
    }
    public TradeView {
        if(session==0||token==0||site<0||site>Justice.LAST_SITE||owner<0||owner>10||origin<0||origin>10||
            label.length()>40||keeper.length()>64||services<0||services>Goods.ALL||turn<0||turn>=Long.MAX_VALUE/2||
            wallet<0||wallet>23_040_000||excluded<0||excluded>Wallet.SIZE||score< -100||score>100||
            reputation< -20||reputation>24||tariff<0||tariff>10_000||rows.size()>MAX_ROWS||routes.size()>7||
            missing<0||missing>8192||missing>0&&status!=TradeStatus.SPACE)
            throw new IllegalArgumentException("Invalid market snapshot");
        var ids=new HashSet<String>();
        for(var row:rows){
            var line=Goods.get(origin,row.id);
            if(line==null||!Goods.offered(line,services,site,origin)||!ids.add(row.id)||row.left>line.limit())
                throw new IllegalArgumentException("Invalid market item");
        }
        if(routes.stream().map(Route::house).distinct().count()!=routes.size())throw new IllegalArgumentException("Duplicate route");
        for(var load:freight)if(!ids.remove(load.id))throw new IllegalArgumentException("Unexpected supply note");
        rows=List.copyOf(rows);routes=List.copyOf(routes);freight=List.copyOf(freight);
    }
    public boolean chart(){return services==0&&opening;}
    public boolean ended(){return services==0&&!opening;}
    static TradeView end(long session,TradeStatus reason){
        return new TradeView(session,session,false,0,"","",0,0,0,0,0,0,0,0,0,reason,0,List.of(),List.of(),List.of(),null);
    }
    public void buy(int index,int lots){BUS.sendToServer(new Request(session,token,index,lots));}
    public void refresh(){if(!chart())BUS.sendToServer(new Request(session,token,REFRESH,0));}
    public void talk(){if(!chart())BUS.sendToServer(new Request(session,token,TALK,0));}
    public void close(){if(!chart())BUS.sendToServer(new Request(session,token,CLOSE,0));}
    static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
        ResourceLocation.tryParse(Kingdoms.ID+":trade"),()->"11","11"::equals,"11"::equals);
    public static volatile TradeView incoming;
    static void register(){
        Coffer.register();
        BUS.registerMessage(4,ShopGuide.class,ShopGuide::write,ShopGuide::read,(guide,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->{
                if(!net.getNetworkManager().isConnected())return;
                // A periodic update must not consume the click that selected a keeper.
                var old=ShopGuide.incoming;
                ShopGuide.incoming=old!=null&&old.site()==guide.site()&&old.follow()!=null&&guide.follow()==null?
                    new ShopGuide(guide.site(),guide.shops(),old.follow()):guide;
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        BUS.registerMessage(0,TradeView.class,TradeView::write,TradeView::read,(report,context)->{
            var net=context.get();
            net.enqueueWork(()->{if(net.getNetworkManager().isConnected())incoming=report;});
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        BUS.registerMessage(1,Request.class,Request::write,Request::read,(order,context)->{
            var net=context.get();var player=net.getSender();
            if(player!=null)net.enqueueWork(()->{if(net.getNetworkManager().isConnected())Commerce.handle(player,order);});
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    void send(ServerPlayer player){BUS.send(PacketDistributor.PLAYER.with(()->player),this);}
    private static TradeStatus status(FriendlyByteBuf b){
        int n=b.readUnsignedByte();var values=TradeStatus.values();
        if(n>=values.length)throw new IllegalArgumentException("Unknown market status");
        return values[n];
    }
    private static boolean flag(FriendlyByteBuf b){
        int value=b.readUnsignedByte();if(value>1)throw new IllegalArgumentException("Invalid flag");return value==1;
    }
    void write(FriendlyByteBuf b){
        int start=b.writerIndex();
        b.writeLong(session);b.writeLong(token);b.writeBoolean(opening);
        b.writeInt(site);b.writeUtf(label,40);b.writeUtf(keeper,64);b.writeByte(owner);b.writeByte(origin);b.writeInt(services);
        b.writeLong(turn);b.writeLong(wallet);b.writeByte(excluded);b.writeByte(score);b.writeByte(reputation);
        b.writeShort(tariff);b.writeByte(status.ordinal());b.writeShort(missing);b.writeByte(industry==null?0:industry.ordinal()+1);b.writeByte(rows.size());
        for(var r:rows){
            b.writeUtf(r.id,48);b.writeInt(r.unit);b.writeInt(r.tax);b.writeByte(r.left);b.writeShort(r.available);
            b.writeLong(r.opened);b.writeLong(r.due);b.writeBoolean(r.shortage);
            b.writeInt(r.repairItem);b.writeInt(r.damage);b.writeInt(r.maximum);b.writeByte(r.reason.ordinal());
        }
        b.writeByte(routes.size());
        for(var n:routes){
            b.writeByte(n.house);b.writeInt(n.x);b.writeInt(n.z);b.writeUtf(n.id,48);b.writeByte(n.left);
            b.writeInt(n.price);b.writeLong(n.opened);b.writeLong(n.due);b.writeBoolean(n.shortage);b.writeByte(n.reason.ordinal());
        }
        b.writeByte(freight.size());
        for(var n:freight){
            b.writeUtf(n.id,48);b.writeUtf(n.reason,12);b.writeByte(n.source);b.writeByte(n.units);b.writeInt(n.watches);
        }
        if(b.writerIndex()-start>MAX_BYTES)throw new IllegalArgumentException("Shop packet too large");
        if(Inspector.ENABLED)Observation.bytes(b.writerIndex()-start);
    }
    static TradeView read(FriendlyByteBuf b){
        if(b.readableBytes()>MAX_BYTES)throw new IllegalArgumentException("Shop packet too large");
        long session=b.readLong(),token=b.readLong();boolean opening=flag(b);
        int site=b.readInt();String label=b.readUtf(40),keeper=b.readUtf(64);
        int owner=b.readUnsignedByte(),origin=b.readUnsignedByte(),services=b.readInt();
        long turn=b.readLong(),wallet=b.readLong();
        int ignored=b.readUnsignedByte(),score=b.readByte(),reputation=b.readByte(),tariff=b.readUnsignedShort();
        var state=status(b);int missing=b.readUnsignedShort();
        int kind=b.readUnsignedByte();
        if(kind>MarketGoods.Industry.values().length)throw new IllegalArgumentException("Unknown industry");
        var industry=kind==0?null:MarketGoods.Industry.values()[kind-1];
        int count=b.readUnsignedByte();if(count>MAX_ROWS)throw new IllegalArgumentException("Too many quotes");
        var rows=new ArrayList<Row>();
        for(int i=0;i<count;i++)rows.add(new Row(b.readUtf(48),b.readInt(),b.readInt(),b.readUnsignedByte(),b.readUnsignedShort(),
            b.readLong(),b.readLong(),flag(b),b.readInt(),b.readInt(),b.readInt(),status(b)));
        count=b.readUnsignedByte();if(count>7)throw new IllegalArgumentException("Too many routes");
        var routes=new ArrayList<Route>();
        for(int i=0;i<count;i++)routes.add(new Route(b.readUnsignedByte(),b.readInt(),b.readInt(),b.readUtf(48),
            b.readUnsignedByte(),b.readInt(),b.readLong(),b.readLong(),flag(b),status(b)));
        count=b.readUnsignedByte();if(count>rows.size())throw new IllegalArgumentException("Too many supply notes");
        var freight=new ArrayList<Freight>();
        for(int i=0;i<count;i++)freight.add(new Freight(b.readUtf(48),b.readUtf(12),b.readUnsignedByte(),b.readUnsignedByte(),b.readInt()));
        if(b.readableBytes()!=0)throw new IllegalArgumentException("Trailing shop data");
        return new TradeView(session,token,opening,site,label,keeper,owner,origin,services,turn,wallet,ignored,score,reputation,tariff,state,missing,rows,routes,freight,industry);
    }
}
