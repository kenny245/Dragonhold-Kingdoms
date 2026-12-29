package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/** Public wayfinding for a nearby district. This never quotes stock, creates
 * a till, forces a chunk, or sends a resident UUID. */
public record ShopGuide(int site,List<Entry> shops,BlockPos follow) {
    public enum State { OPEN, AWAY, RESTING, VACANT, BLOCKED, ALARM, OFF_SHIFT, RESTRICTED, UNKNOWN }
    public enum StockState { UNCONFIRMED, OUT_OF_STOCK, IN_STOCK }
    public enum Category {
        FOOD, MATERIALS, TOOLS;
        public int bit(){return 1<<ordinal();}
    }
    public record Stock(StockState state,int mask,boolean incoming){
        public static final Stock UNKNOWN=new Stock(StockState.UNCONFIRMED,0,false);
        public Stock {
            if(mask<0||mask>=1<<Category.values().length||mask!=0&&state!=StockState.IN_STOCK||
                state==StockState.UNCONFIRMED&&incoming)throw new IllegalArgumentException("Invalid shelf report");
        }
        public boolean offers(Category category){
            return state==StockState.IN_STOCK&&(category==null||(mask&category.bit())!=0);
        }
        public String key(){
            return switch(state){
                case UNCONFIRMED->"shop.unverified";
                case IN_STOCK->"shop.stock";
                case OUT_OF_STOCK->incoming?"shop.transit":"shop.empty";
            };
        }
    }
    public record Entry(BlockPos desk,BlockPos stand,State state,String name,int entity,BlockPos location,Stock stock){
        public Entry(BlockPos desk,BlockPos stand,State state,String name,int entity,BlockPos location){
            this(desk,stand,state,name,entity,location,Stock.UNKNOWN);
        }
        public Entry {
            boolean active=state==State.OPEN||state==State.AWAY;
            if(active!=(location!=null)||active!=(entity>=0)||!active&&(!name.isEmpty()||!Stock.UNKNOWN.equals(stock)))
                throw new IllegalArgumentException("Unconfirmed keeper information");
        }
        public boolean available(){return state==State.OPEN||state==State.AWAY;}
        public String key(){return "shop."+state.name().toLowerCase(Locale.ROOT);}
    }
    public ShopGuide {
        shops=List.copyOf(shops);
        if(site<0||site>Justice.LAST_SITE||site>0&&site<3||site>=33&&site<=Justice.FRONTIER||shops.size()>32)throw new IllegalArgumentException("Invalid market district");
    }
    public static volatile ShopGuide incoming;
    public Entry at(BlockPos desk){
        for(var shop:shops)if(shop.desk.equals(desk))return shop;
        return null;
    }
    static ShopGuide nearby(Watch w,Site site,ServerPlayer viewer,BlockPos requested,boolean click){
        if(viewer.isSpectator()||viewer.level()!=w.world)return null;
        if(site.house()==0?!HomeCounter.inside(site,viewer.blockPosition()):
            site.d2(viewer.getX(),viewer.getZ())>Math.pow(site.envelope()+15,2))return null;
        var entries=new ArrayList<Entry>();
        if(site.districts()&&site.house()>0&&site.house()<=7){
            var plan=CityPlan.of(site);
            for(var shop:plan.shops)if(shop.phase()==0)
                entries.add(Counters.describe(w,site,plan,shop,viewer,shop.block(site).equals(requested)));
        }else if(site.house()==Crown.CHAPEL||site.house()==Crown.MARKET){
            for(var stop:StreetGuide.stops(site)){
                if(entries.size()>=32)break;
                var desk=stop.block();
                if(!stop.counter()||!Watch.loaded(w.world,desk,2))continue;
                var counter=Counters.fixed(w,site,desk);
                if(counter==null)continue;
                BlockPos stand=stop.feet();
                if(!Watch.loaded(w.world,stand,1)||!Watch.clear(w.world,stand)){
                    for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL)
                        if(Watch.clear(w.world,desk.relative(direction))){stand=desk.relative(direction);break;}
                }
                entries.add(Counters.describeLocal(w,viewer,site.key(),desk,stand,counter));
            }
        }
        return includeProjects(w,site.key(),viewer,requested,click,entries);
    }
    // A legal jurisdiction is narrower than the district where works can
    // be signed. Resolve the public guide separately, once per refresh.
    static ShopGuide outlying(Watch w,ServerPlayer viewer,BlockPos requested){
        if(w.frontier==null||viewer.isSpectator()||viewer.level()!=w.world)return null;
        double best=Double.POSITIVE_INFINITY;int site=-1;
        for(var t:w.frontier.sim.towns){
            double dx=t.x-viewer.getX(),dz=t.z-viewer.getZ();
            if(Math.abs(dx)>112||Math.abs(dz)>112||t.made<1||!t.surveyed||t.fallen())continue;
            double distance=dx*dx+dz*dz;
            if(distance<best){best=distance;site=Justice.FRONTIER+t.id;}
        }
        return site<0?null:frontier(w,site,viewer,requested,false);
    }
    static ShopGuide frontier(Watch w,int key,ServerPlayer viewer,BlockPos requested,boolean click){
        if(w.frontier==null||key<=Justice.FRONTIER||viewer.isSpectator()||viewer.level()!=w.world)return null;
        var t=w.frontier.sim.town(key-Justice.FRONTIER);
        if(t==null||!t.surveyed||t.made<1||t.fallen()||Math.abs(t.x-viewer.getX())>112||Math.abs(t.z-viewer.getZ())>112)return null;
        var site=Charter.base(t);var plan=Charter.plan(t);var entries=new ArrayList<Entry>();
        for(var shop:plan.shops)if(t.made>=2&&shop.point().phase()<=t.made){
            var desk=shop.point().block(site);
            if(!Watch.loaded(w.world,desk,1))continue;
            var counter=Counters.findResident(w,desk);
            entries.add(Counters.describeLocal(w,viewer,key,desk,shop.point().feet(site),counter));
        }
        return includeProjects(w,key,viewer,requested,click,entries);
    }
    static Entry project(Watch w,ServerPlayer viewer,Works.Order o){
        if(w.frontier==null||o.kind!=Works.Kind.MARKET&&o.kind!=Works.Kind.SMITH||
            o.phase!=Works.Phase.OPEN||o.tampered)return null;
        var desk=o.plan().facility;
        if(!Watch.loaded(w.world,desk,1)||desk.distToCenterSqr(viewer.position())>112*112)return null;
        var counter=Counters.project(w,o);
        return Counters.describeLocal(w,viewer,o.district(w.frontier.sim),desk,o.plan().stand,counter);
    }
    private static ShopGuide includeProjects(Watch w,int key,ServerPlayer viewer,BlockPos requested,boolean click,List<Entry> entries){
        if(w.frontier!=null)for(var o:w.frontier.buildings.book.orders){
            if(entries.size()>=32)break;
            if(o.district(w.frontier.sim)!=key)continue;
            var extra=project(w,viewer,o);
            if(extra!=null)entries.add(extra);
        }
        var guide=new ShopGuide(key,entries,null);
        var wanted=guide.at(requested);
        return click&&wanted!=null&&wanted.available()?new ShopGuide(key,entries,requested):guide;
    }
    void send(ServerPlayer player){TradeView.BUS.send(PacketDistributor.PLAYER.with(()->player),this);}
    void write(FriendlyByteBuf b){
        b.writeVarInt(site).writeByte(shops.size());
        for(var e:shops){
            b.writeBlockPos(e.desk).writeBlockPos(e.stand).writeEnum(e.state).writeUtf(e.name,96);
            b.writeInt(e.entity);
            if(e.entity>=0){b.writeBlockPos(e.location);b.writeEnum(e.stock.state).writeByte(e.stock.mask|(e.stock.incoming?8:0));}
        }
        b.writeNullable(follow,FriendlyByteBuf::writeBlockPos);
    }
    static ShopGuide read(FriendlyByteBuf b){
        if(b.readableBytes()>12288)throw new IllegalArgumentException("Guide exceeds district limit");
        int site=b.readVarInt(),n=b.readUnsignedByte();
        if(n>32)throw new IllegalArgumentException("Too many counters");
        var shops=new ArrayList<Entry>(n);
        for(int i=0;i<n;i++){
            var desk=b.readBlockPos();var stand=b.readBlockPos();var state=b.readEnum(State.class);
            String name=b.readUtf(96);int entity=b.readInt();
            if(entity<0)shops.add(new Entry(desk,stand,state,name,entity,null));
            else{
                var pos=b.readBlockPos();var status=b.readEnum(StockState.class);int bits=b.readUnsignedByte();
                if(bits>15)throw new IllegalArgumentException("Invalid stock flags");
                shops.add(new Entry(desk,stand,state,name,entity,pos,new Stock(status,bits&7,(bits&8)!=0)));
            }
        }
        return new ShopGuide(site,shops,b.readNullable(FriendlyByteBuf::readBlockPos));
    }
}
