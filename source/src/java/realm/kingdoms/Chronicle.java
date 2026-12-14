package realm.kingdoms;
import java.util.*;
import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** The client gets a read-only report, never the survey seed, player UUIDs or land protection bits.
 * Client -> server has a single boolean and is restricted to the integrated world's owner. */
public final class Chronicle {
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryParse(Kingdoms.ID+":frontier"),()->"1","1"::equals,"1"::equals);
    public static volatile Expanse current;
    public static boolean owner;
    private static final Gson VIEW=new GsonBuilder().addSerializationExclusionStrategy(new ExclusionStrategy(){
        public boolean shouldSkipClass(Class<?> ignored){return false;}
        public boolean shouldSkipField(FieldAttributes f){
            return switch(f.getName()){case "preserve","rejected","clock","spent","cursor","effects","people","vitality","lastAt","nextFamily","claimUntil","cargoX","cargoY","cargoZ","migrantIds","migrantHealth"->true;default->false;};
        }
    }).create();
    private record Report(boolean grant,byte[] data){}
    private record Permit(boolean granted){}
    static void register(){
        BUS.registerMessage(0,Report.class,(p,buf)->{buf.writeBoolean(p.grant);buf.writeByteArray(p.data);},
             buf->new Report(buf.readBoolean(),buf.readByteArray(140000)),(p,ctx)->{
                 var net=ctx.get();
                 net.enqueueWork(()->{
                     Expanse exp=VIEW.fromJson(new String(p.data,StandardCharsets.UTF_8),Expanse.class);
                     if(exp.realms.length!=8||exp.towns.size()>Expanse.LIMIT||exp.log.size()>100||exp.wars.size()>2)return;
                     current=exp;owner=p.grant;
                 });
                 net.setPacketHandled(true);
             },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        BUS.registerMessage(1,Permit.class,(p,buf)->buf.writeBoolean(p.granted),
             buf->new Permit(buf.readBoolean()),(p,ctx)->{
                var net=ctx.get();ServerPlayer sender=net.getSender();
                if(sender!=null)net.enqueueWork(()->{
                    Frontier f=Watch.border(sender.getLevel());
                    if(f!=null&&f.allowed(sender))f.toggle(sender,p.granted);
                });
                net.setPacketHandled(true);
             },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    static byte[] view(Expanse sim){return VIEW.toJson(sim).getBytes(StandardCharsets.UTF_8);}
    static void send(ServerPlayer player,Frontier f){
        byte[] payload=view(f.sim);
        BUS.send(PacketDistributor.PLAYER.with(()->player),new Report(f.allowed(player),payload));
    }
    public static void seal(boolean value){if(owner&&current!=null)BUS.sendToServer(new Permit(value));}
}
