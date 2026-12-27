package realm.kingdoms;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** The bounded chart carries no seed or identities. Its only reply is
 * confirmation of initial admission. The server rechecks the sender. */
public record Gazette(boolean north,List<Site> chart,long known,int battles,long tick,String headline,String restriction,boolean canJoin) {
    @SuppressWarnings("removal")
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Kingdoms.ID,"atlas"),()->"8","8"::equals,"8"::equals);
    public static volatile Gazette client;
    private record Accept(){}
    public void confirm(){
        if(canJoin&&client!=null&&client.canJoin())CHANNEL.sendToServer(new Accept());
    }
    static void register(){
        CHANNEL.registerMessage(0,Gazette.class,Gazette::encode,Gazette::decode,(message,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->{if(context.getNetworkManager().isConnected())client=message;});
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1,Accept.class,(p,b)->{},b->new Accept(),(message,ctx)->{
            var context=ctx.get();var sender=context.getSender();
            if(sender!=null)context.enqueueWork(()->Watch.accept(sender));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    static void send(ServerPlayer target,Site.Atlas map,Census book,String restriction,boolean canJoin){
        CHANNEL.send(PacketDistributor.PLAYER.with(()->target),
                new Gazette(map.reference(),map.sites,book.visited(),book.count(),book.time(),book.bulletin(),restriction,canJoin));
    }
    private void encode(FriendlyByteBuf out){
        out.writeBoolean(north);
        out.writeByte(chart.size());
        for(Site s:chart){
            out.writeByte(s.house());out.writeByte(s.type());
            out.writeInt(s.x());out.writeShort(s.y());out.writeInt(s.z());out.writeByte(s.turn());out.writeByte(s.variant());out.writeBoolean(s.districts());out.writeByte(s.style());
        }
        out.writeLong(known);out.writeVarInt(battles);out.writeLong(tick);out.writeUtf(headline,256);out.writeUtf(restriction,256);out.writeBoolean(canJoin);
    }
    private static Gazette decode(FriendlyByteBuf in){
        boolean useMap=in.readBoolean();int n=in.readUnsignedByte();
        if(n>Geography.MAX_SITES)throw new IllegalArgumentException("Bad chart length");
        ArrayList<Site> cols=new ArrayList<>(n);
        for(int j=0;j<n;j++){
            var s=new Site(in.readUnsignedByte(),in.readUnsignedByte(),in.readInt(),in.readShort(),in.readInt(),in.readUnsignedByte(),in.readUnsignedByte(),in.readBoolean(),in.readUnsignedByte());
            if(s.house()>=Crown.ALL.length||s.type()>=Crown.of(s.house()).places().length||s.turn()>3||s.variant()>3||s.style()>7||s.districts()&&!CityPlan.exists(s.house(),s.type(),s.variant()))
                throw new IllegalArgumentException("Bad chart key");
            cols.add(s);
        }
        return new Gazette(useMap,List.copyOf(cols),in.readLong(),in.readVarInt(),in.readLong(),in.readUtf(256),in.readUtf(256),in.readBoolean());
    }
    public String restrictionKey(){
        for(var state:Opening.values())if(state.message.equals(restriction))return state.name().toLowerCase(Locale.ROOT);
        return "";
    }
    public boolean wide(){return chart.size()>1&&chart.get(1).variant()>0;}
    public boolean known(Site s){return (known&(1L<<s.key()))!=0;}
    public Site find(int key){
        for(Site s:chart)if(s.key()==key)return s;
        return null;
    }
}
