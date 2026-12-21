package realm.kingdoms;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** A face-to-face conversation. An intent contains neither an inventory nor a price.
 * Only the selected *ordinary* item IDs and quantities ever leave the server. */
public final class ParleyWire {
    private ParleyWire(){}
    // The old villager carried an extra synced counter before occupation.
    // Reject mixed entity layouts at login, before a citizen is tracked.
    private static final String PROTOCOL="4";
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
        ResourceLocation.tryParse(Kingdoms.ID+":parley"),()->PROTOCOL,PROTOCOL::equals,PROTOCOL::equals);
    public enum Act { LOOK,CLOSE,WORK,NEWS,CHAT,COMFORT,PRAISE,SCOLD,GIFT,SWAP,HEAL,REWARD,ENLIST,DISMISS,CONFIRM,SHOP,FAMILY,HELP }
    public enum Reply {
        GREET,WORK,NEWS,CHAT,COMFORT,PRAISE,SCOLD,WAIT,GIFT,SWAP,HEAL,REWARD,ENLIST,DISMISS,
        GIVEN,EXCHANGED,HEALED,REWARDED,ENLISTED,DISMISSED,DECLINED,CHANGED,FULL,UNSAFE,
        NO_OFFER,NO_MEDICINE,NO_COIN,NO_AUTHORITY,FORBIDDEN,NO_SHOP,ASLEEP,EXPIRED,AWAY,FROZEN,FAMILY,RELAY,HELP
    }
    public static final int CIVIL=1,GUARD=2,ORDERS=4,TRADE=8,HURT=16;
    public record Intent(Act act,long session,long token,int entity,UUID person,int slot,int count) {
        public Intent {
            require(act!=null&&session!=0&&person!=null&&slot>=0&&slot<36&&count>0&&count<=64);
            require((act==Act.LOOK)==(token==0));
        }
        void write(FriendlyByteBuf b){
            b.writeByte(act.ordinal()).writeLong(session).writeLong(token).writeInt(entity);b.writeUUID(person).writeByte(slot).writeByte(count);
        }
        static Intent read(FriendlyByteBuf b){
            require(b.readableBytes()==39);
            int n=b.readUnsignedByte();require(n<Act.values().length);
            return new Intent(Act.values()[n],b.readLong(),b.readLong(),b.readInt(),b.readUUID(),b.readUnsignedByte(),b.readUnsignedByte());
        }
    }
    public record Page(long session,long token,long from,int entity,UUID person,int flags,int site,String place,
                       Reply reply,String story,int given,int count,int received,long wallet,long receipt) {
        public Page {
            require(session!=0&&token!=0&&person!=null&&flags>=0&&flags<32&&site>=-1&&site<=Justice.LAST_SITE);
            require(place.length()<=48&&story.length()<=200&&given>=0&&received>=0&&count>=0&&count<=64);
            require(wallet>=0&&wallet<=23_040_000&&receipt>=0);
        }
        public boolean has(int flag){return (flags&flag)!=0;}
        public boolean pending(){return reply.ordinal()>=Reply.GIFT.ordinal()&&reply.ordinal()<=Reply.DISMISS.ordinal();}
        void write(FriendlyByteBuf b){
            int start=Inspector.ENABLED?b.writerIndex():0;
            b.writeLong(session).writeLong(token).writeLong(from).writeInt(entity);b.writeUUID(person);
            b.writeByte(flags).writeInt(site);b.writeUtf(place,192);
            b.writeByte(reply.ordinal());b.writeUtf(story,800).writeInt(given).writeByte(count).writeInt(received).writeLong(wallet).writeLong(receipt);
            if(Inspector.ENABLED)Observation.bytes(b.writerIndex()-start);
        }
        static Page read(FriendlyByteBuf b){
            require(b.readableBytes()<=1200);
            long session=b.readLong(),token=b.readLong(),from=b.readLong();
            int entity=b.readInt();UUID person=b.readUUID();
            int flags=b.readUnsignedByte(),site=b.readInt();String place=b.readUtf(48);
            int n=b.readUnsignedByte();require(n<Reply.values().length);
            var page=new Page(session,token,from,entity,person,flags,site,place,Reply.values()[n],b.readUtf(200),
                b.readInt(),b.readUnsignedByte(),b.readInt(),b.readLong(),b.readLong());
            require(!b.isReadable());return page;
        }
    }
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Invalid conversation message");}
    static long token(){
        long value;
        do value=ThreadLocalRandom.current().nextLong();while(value==0);
        return value;
    }
    static void register(){
        BUS.registerMessage(0,Intent.class,Intent::write,Intent::read,(intent,ctx)->{
            var net=ctx.get();var player=net.getSender();
            if(player!=null)net.enqueueWork(()->{if(net.getNetworkManager().isConnected())Parley.handle(player,intent);});
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(1,Page.class,Page::write,Page::read,(page,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->realm.kingdoms.client.Conversation.receive(page)));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        PrivateTrade.register();
    }
    static void send(ServerPlayer p,Page page){BUS.send(PacketDistributor.PLAYER.with(()->p),page);}
    public static void look(int entity,UUID person){
        BUS.sendToServer(new Intent(Act.LOOK,token(),0,entity,person,0,1));
    }
    public static void ask(Page page,Act act,int slot,int count){
        BUS.sendToServer(new Intent(act,page.session,page.token,page.entity,page.person,slot,count));
    }
}
