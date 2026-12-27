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
    public record Entry(BlockPos desk,BlockPos stand,State state,String name,int entity,BlockPos location){
        public Entry {
            boolean active=state==State.OPEN||state==State.AWAY;
            if(active!=(location!=null)||active!=(entity>=0)||!active&&!name.isEmpty())
                throw new IllegalArgumentException("Unconfirmed keeper information");
        }
        public boolean available(){return state==State.OPEN||state==State.AWAY;}
        public String key(){return "shop."+state.name().toLowerCase(Locale.ROOT);}
    }
    public ShopGuide {
        shops=List.copyOf(shops);
        if(site<3||site>=24||shops.size()>32)throw new IllegalArgumentException("Invalid market district");
    }
    public static volatile ShopGuide incoming;
    public Entry at(BlockPos desk){
        for(var shop:shops)if(shop.desk.equals(desk))return shop;
        return null;
    }
    static ShopGuide nearby(Watch w,Site site,ServerPlayer viewer,BlockPos requested,boolean click){
        if(!site.districts()||site.house()<1||site.house()>7||viewer.isSpectator()||
            viewer.level()!=w.world||site.d2(viewer.getX(),viewer.getZ())>Math.pow(site.envelope()+15,2))return null;
        var plan=CityPlan.of(site);
        var entries=new ArrayList<Entry>();
        for(var shop:plan.shops)if(shop.phase()==0)entries.add(Counters.describe(w,site,plan,shop,viewer,shop.block(site).equals(requested)));
        var guide=new ShopGuide(site.key(),entries,null);
        var wanted=guide.at(requested);
        return click&&wanted!=null&&wanted.available()?new ShopGuide(site.key(),entries,requested):guide;
    }
    void send(ServerPlayer player){TradeView.BUS.send(PacketDistributor.PLAYER.with(()->player),this);}
    void write(FriendlyByteBuf b){
        b.writeByte(site).writeByte(shops.size());
        for(var e:shops){
            b.writeBlockPos(e.desk).writeBlockPos(e.stand).writeEnum(e.state).writeUtf(e.name,96);
            b.writeInt(e.entity);
            if(e.entity>=0)b.writeBlockPos(e.location);
        }
        b.writeNullable(follow,FriendlyByteBuf::writeBlockPos);
    }
    static ShopGuide read(FriendlyByteBuf b){
        int site=b.readUnsignedByte(),n=b.readUnsignedByte();
        if(n>32)throw new IllegalArgumentException("Too many counters");
        var shops=new ArrayList<Entry>(n);
        for(int i=0;i<n;i++){
            var desk=b.readBlockPos();var stand=b.readBlockPos();var state=b.readEnum(State.class);
            String name=b.readUtf(96);int entity=b.readInt();
            shops.add(new Entry(desk,stand,state,name,entity,entity<0?null:b.readBlockPos()));
        }
        return new ShopGuide(site,shops,b.readNullable(FriendlyByteBuf::readBlockPos));
    }
}
