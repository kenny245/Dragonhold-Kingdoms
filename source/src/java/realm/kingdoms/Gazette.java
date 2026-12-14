package realm.kingdoms;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** A read-only, bounded snapshot, sent on joining, crossing a new banner or a fight.
 * Only site coordinates are sent. Nothing about the terrain seed or player identities travels. */
public record Gazette(boolean north,List<Site> chart,long known,int battles,long tick,String headline,String restriction) {
    @SuppressWarnings("removal")
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Kingdoms.ID,"atlas"),()->"2","2"::equals,"2"::equals);
    public static volatile Gazette client;
    static void register(){
        CHANNEL.registerMessage(0,Gazette.class,Gazette::encode,Gazette::decode,(message,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->client=message);
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void send(ServerPlayer target,Site.Atlas map,Census book,String restriction){
        CHANNEL.send(PacketDistributor.PLAYER.with(()->target),
                new Gazette(map.home,map.sites,book.visited(),book.count(),book.time(),book.bulletin(),restriction));
    }
    private void encode(FriendlyByteBuf out){
        out.writeBoolean(north);
        out.writeByte(chart.size());
        for(Site s:chart){
            out.writeByte(s.house());out.writeByte(s.type());
            out.writeInt(s.x());out.writeShort(s.y());out.writeInt(s.z());out.writeByte(s.turn());
        }
        out.writeLong(known);out.writeVarInt(battles);out.writeLong(tick);out.writeUtf(headline,256);out.writeUtf(restriction,256);
    }
    private static Gazette decode(FriendlyByteBuf in){
        boolean useMap=in.readBoolean();int n=in.readUnsignedByte();
        if(n>25)throw new IllegalArgumentException("Bad chart length");
        ArrayList<Site> cols=new ArrayList<>(n);
        for(int j=0;j<n;j++){
            var s=new Site(in.readUnsignedByte(),in.readUnsignedByte(),in.readInt(),in.readShort(),in.readInt(),in.readUnsignedByte());
            if(s.house()>=Crown.ALL.length||s.type()>=Crown.of(s.house()).places().length||s.turn()>3)
                throw new IllegalArgumentException("Bad chart key");
            cols.add(s);
        }
        return new Gazette(useMap,List.copyOf(cols),in.readLong(),in.readVarInt(),in.readLong(),in.readUtf(256),in.readUtf(256));
    }
    public boolean known(Site s){return (known&(1L<<s.key()))!=0;}
    public Site find(int key){
        for(Site s:chart)if(s.key()==key)return s;
        return null;
    }
}
