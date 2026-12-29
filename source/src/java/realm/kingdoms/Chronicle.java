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
 * Requests carry the displayed decision, never an issuer or a balance. */
public final class Chronicle {
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryParse(Kingdoms.ID+":frontier"),()->"24","24"::equals,"24"::equals);
    // Mail is connection-scoped. Do not clear it when the atlas unloads in another dimension.
    public static final CourtPost.Inbox mail=new CourtPost.Inbox();
    public static volatile Expanse current;
    public static boolean owner;
    public static Expanse.Launch launch=Expanse.Launch.UNSIGNED;
    // The live signing decision is derived from the court. It is omitted
    // from the save, and is the only transient field sent to the charter desk.
    private static final Gson VIEW=new GsonBuilder().excludeFieldsWithModifiers(java.lang.reflect.Modifier.STATIC)
        .addSerializationExclusionStrategy(new ExclusionStrategy(){
        public boolean shouldSkipClass(Class<?> ignored){return false;}
        public boolean shouldSkipField(FieldAttributes f){
            // A yard's progress is public. Its plan fingerprint and a town's
            // internal work queue are never displayed.
            if(f.getDeclaringClass()==Outworks.Yard.class)return f.getName().equals("signature");
            if(f.getDeclaringClass()==Convoys.Lane.class&&(f.getName().equals("health")||f.getName().equals("need")))return true;
            if(f.getDeclaringClass()==Stewardship.class)return switch(f.getName()){
                    case "issuer","absent","rebuild","holdTurn","holdCooldown","holdParcel","holdWood","holdStone"->true;
                    default->false;
                };
            if(f.getDeclaringClass()==Expanse.class&&(f.getName().equals("annals")||f.getName().equals("army")))return true;
            if(f.getDeclaringClass()==Expanse.LocalLoad.class&&Set.of("cargo","carrier","replant").contains(f.getName()))return true;
            if(f.getDeclaringClass()==Expanse.Town.class&&f.getName().equals("work"))return true;
            if(f.getDeclaringClass()==Fiscal.class&&Set.of("history","today","head","healthy","grant").contains(f.getName()))return true;
            if(f.getDeclaringClass()==Expanse.Realm.class&&f.getName().equals("outfarm"))return true;
            if(f.getDeclaringClass()==Expanse.Guardian.class)return false;
            if(f.getDeclaringClass()==Expanse.Stores.class&&Set.of("receipts","reserved","collection","warehouse","serial").contains(f.getName()))return true;
            if(f.getDeclaringClass()==Diplomacy.class)return !f.getName().equals("pairs");
            if(f.getDeclaringClass()==Diplomacy.Pair.class)
                return !f.getName().equals("relation")&&!f.getName().equals("revision");
            if(f.getDeclaringClass()==Peerage.Noble.class&&f.getName().equals("legacyMemories"))return true;
            if(f.getDeclaringClass()==Accounts.class&&f.getName().equals("brokenPromises"))return true;
            if(f.getDeclaringClass()==Accounts.Shipment.class&&f.getName().equals("promisedTo"))return true;
            if(f.getDeclaringClass()==Peerage.Noble.class&&f.getName().equals("health"))return true;
            if(f.getDeclaringClass()==Service.class&&(f.getName().equals("person")||f.getName().equals("health")))return true;
            if(f.hasModifier(java.lang.reflect.Modifier.TRANSIENT))return f.getDeclaredClass()!=Mandate.class;
            return switch(f.getName()){case "preserve","rejected","clock","spent","cursor","effects","people","vitality","lastAt","nextFamily","claimUntil","cargoX","cargoY","cargoZ","migrantIds","migrantHealth"->true;default->false;};
        }
    }).create();
    private static final AtlasFrames incoming=new AtlasFrames();
    public static void resetAtlas(){incoming.reset();current=null;}
    record Report(boolean grant,Expanse.Launch launch,byte[] data,int size,int offset){
        static Report frame(boolean grant,Expanse.Launch launch,byte[] snapshot,int offset){
            return new Report(grant,launch,AtlasFrames.pack(snapshot,offset),snapshot.length,offset);
        }
        void write(FriendlyByteBuf buf){
            buf.writeBoolean(grant);buf.writeEnum(launch);buf.writeInt(size);buf.writeInt(offset);buf.writeByteArray(data);
        }
        static Report read(FriendlyByteBuf buf){
            boolean grant=buf.readBoolean();var launch=buf.readEnum(Expanse.Launch.class);
            int size=buf.readInt(),offset=buf.readInt();
            return new Report(grant,launch,buf.readByteArray(AtlasFrames.PACKED),size,offset);
        }
    }
    private record Permit(boolean granted){}
    static void write(Decree p,FriendlyByteBuf b){
        b.writeEnum(p.action());b.writeInt(p.town());b.writeInt(p.choice());
        b.writeInt(p.amount());b.writeInt(p.turn());b.writeInt(p.seal());
    }
    static Decree read(FriendlyByteBuf b){
        return new Decree(b.readEnum(Decree.Action.class),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt());
    }
    static void register(){
        BUS.registerMessage(0,Report.class,Report::write,Report::read,(p,ctx)->{
                 var net=ctx.get();
                 net.enqueueWork(()->{
                     if(!net.getNetworkManager().isConnected())return;
                     byte[] snapshot=incoming.accept(p.size,p.offset,p.data);
                     if(snapshot==null)return;
                     Expanse exp=decode(snapshot);
                     if(exp.realms.length!=8||exp.towns.size()>LandGrid.PARCELS||exp.log.size()>100||exp.wars.size()>2)return;
                     owner=p.grant;launch=p.launch;current=exp;
                 });
                 net.setPacketHandled(true);
             },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        BUS.registerMessage(1,Permit.class,(p,buf)->buf.writeBoolean(p.granted),
             buf->new Permit(buf.readBoolean()),(p,ctx)->{
                var net=ctx.get();ServerPlayer sender=net.getSender();
                if(sender!=null)net.enqueueWork(()->{
                    Frontier f=Watch.border(sender.serverLevel());
                    if(f!=null)f.toggle(sender,p.granted);
                });
                net.setPacketHandled(true);
             },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(2,Decree.class,Chronicle::write,Chronicle::read,(p,ctx)->{
            var net=ctx.get();var sender=net.getSender();
            if(sender!=null)net.enqueueWork(()->{
                Frontier f=Watch.border(sender.serverLevel());
                if(f!=null)f.order(sender,p);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(3,Delegation.class,(p,buf)->{
            buf.writeInt(p.revision);buf.writeByte(p.mode);buf.writeByte(p.scope);buf.writeInt(p.mask);buf.writeInt(p.budget);
            buf.writeByte(p.goal).writeInt(p.rebuild).writeLong(p.seal);
        },buf->{
            if(buf.readableBytes()!=27)throw new IllegalArgumentException("Invalid mandate");
            return new Delegation(buf.readInt(),buf.readUnsignedByte(),buf.readUnsignedByte(),buf.readInt(),
                buf.readInt(),buf.readUnsignedByte(),buf.readInt(),buf.readLong());
        },(p,ctx)->{
            var net=ctx.get();var sender=net.getSender();
            if(sender!=null)net.enqueueWork(()->{
                Frontier f=Watch.border(sender.serverLevel());
                if(f!=null&&net.getNetworkManager().isConnected())f.manager.configure(sender,p.revision,p.mode,p.scope,p.mask,p.budget,p.goal,p.rebuild,p.seal);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(4,CourtPost.Batch.class,Chronicle::writeMail,Chronicle::readMail,(p,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->{
                if(net.getNetworkManager().isConnected())mail.receive(p);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        BUS.registerMessage(5,Accession.Invite.class,Chronicle::writeInvite,Chronicle::invitation,(p,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->{if(net.getNetworkManager().isConnected())Accession.receive(p);});
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        BUS.registerMessage(6,Accession.Choice.class,(p,b)->{
            b.writeLong(p.ticket());b.writeByte(p.house());b.writeByte(p.egg());b.writeByte(p.government());
            b.writeByte(p.style());b.writeByte(p.population());b.writeByte(p.wealth());
        },b->new Accession.Choice(b.readLong(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),
            b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte()),(p,ctx)->{
            var net=ctx.get();var sender=net.getSender();
            if(sender!=null)net.enqueueWork(()->Accession.sign(sender,p));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(7,Accession.Query.class,(q,b)->b.writeLong(q.ticket()),b->new Accession.Query(b.readLong()),(q,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->Accession.query(p,q.ticket()));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    static void writeInvite(Accession.Invite p,FriendlyByteBuf b){
        b.writeLong(p.ticket());b.writeBoolean(p.ice());b.writeByte(p.mask());b.writeEnum(p.problem());
        var c=p.signed();
        b.writeBoolean(c!=null);
        if(c!=null)b.writeByte(c.house).writeByte(c.egg).writeByte(c.government).writeByte(c.style).writeByte(c.population).writeByte(c.wealth);
    }
    static Accession.Invite invitation(FriendlyByteBuf b){
        long ticket=b.readLong();boolean ice=b.readBoolean();int mask=b.readUnsignedByte();
        var status=b.readEnum(StatusNote.Code.class);
        var c=b.readBoolean()?new Expanse.Founding(b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),
            b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte()):null;
        if(c!=null&&!c.valid())throw new IllegalArgumentException("Invalid signed terms");
        return new Accession.Invite(ticket,ice,mask,status,c);
    }
    static void check(Accession.Query q){BUS.sendToServer(q);}
    static void prompt(ServerPlayer p,Accession.Invite q){BUS.send(PacketDistributor.PLAYER.with(()->p),q);}
    static void elect(Accession.Choice q){BUS.sendToServer(q);}
    private static void writeMail(CourtPost.Batch packet,FriendlyByteBuf buf){
        buf.writeVarInt(packet.turn());
        for(var group:List.of(packet.open(),packet.recent())){
            buf.writeVarInt(group.size());
            for(var l:group){
                buf.writeEnum(l.kind());buf.writeVarInt(l.town());buf.writeVarInt(l.stamp());
                buf.writeUtf(l.place());buf.writeUtf(l.detail());
            }
        }
    }
    private static List<CourtPost.Letter> letters(FriendlyByteBuf buf,int limit){
        int count=buf.readVarInt();
        if(count<0||count>limit||count>buf.readableBytes()/5)throw new IllegalArgumentException("Too many dispatches");
        var result=new ArrayList<CourtPost.Letter>(count);
        for(int i=0;i<count;i++){
            var kind=buf.readEnum(CourtPost.Kind.class);
            int town=buf.readVarInt(),stamp=buf.readVarInt();
            if(town<0||town>LandGrid.PARCELS||stamp<0)throw new IllegalArgumentException("Invalid dispatch");
            result.add(new CourtPost.Letter(kind,town,stamp,buf.readUtf(48),buf.readUtf(CourtPost.MAX_TEXT)));
        }
        return result;
    }
    private static CourtPost.Batch readMail(FriendlyByteBuf buf){
        return new CourtPost.Batch(buf.readVarInt(),letters(buf,CourtPost.MAX_OPEN),letters(buf,CourtPost.RECENT));
    }
    static void deliver(ServerPlayer player,CourtPost.Batch batch){
        BUS.send(PacketDistributor.PLAYER.with(()->player),batch);
    }
    static Expanse decode(byte[] data){
        var report=VIEW.fromJson(new String(data,StandardCharsets.UTF_8),Expanse.class);
        var pairs=report.diplomacy.pairs;
        if(pairs.length!=Diplomacy.COUNT)throw new IllegalArgumentException("Incomplete relations");
        for(var p:pairs)if(p==null||p.relation==null||p.revision<0)throw new IllegalArgumentException("Invalid relation");
        return report;
    }
    private static final Gson PUBLIC=VIEW.newBuilder().addSerializationExclusionStrategy(new ExclusionStrategy(){
        @Override public boolean shouldSkipClass(Class<?> type){return type==Fiscal.class;}
        @Override public boolean shouldSkipField(FieldAttributes f){return f.getDeclaredClass()==Fiscal.class||f.getDeclaringClass()==Stewardship.class;}
    }).create();
    static byte[] view(Expanse sim){return VIEW.toJson(sim).getBytes(StandardCharsets.UTF_8);}
    record Snapshot(boolean grant,Expanse.Launch launch,byte[] data){}
    static Snapshot report(ServerPlayer player,Frontier f){
        boolean allowed=f.allowed(player);
        var status=allowed?f.sim.preview(f.geo,f.ledger::reserved):Expanse.Launch.UNSIGNED;
        return new Snapshot(allowed,status,allowed?view(f.sim):PUBLIC.toJson(f.sim).getBytes(StandardCharsets.UTF_8));
    }
    static void send(ServerPlayer player,Frontier f){
        var snapshot=report(player,f);
        var recipient=PacketDistributor.PLAYER.with(()->player);
        for(int offset=0;offset<snapshot.data.length;offset+=AtlasFrames.FRAME)
            BUS.send(recipient,Report.frame(snapshot.grant,snapshot.launch,snapshot.data,offset));
    }
    private record Delegation(int revision,int mode,int scope,int mask,int budget,int goal,int rebuild,long seal){
        Delegation{
            if(revision<0||goal<0||goal>Stewardship.EXPAND||rebuild<0||rebuild>1_000_000)
                throw new IllegalArgumentException("Invalid mandate");
        }
    }
    public static void delegate(int revision,int mode,int scope,int mask,int budget,int goal){
        if(owner&&current!=null)BUS.sendToServer(new Delegation(revision,mode,scope,mask,budget,goal,0,current.authoritySeal(0)));
    }
    public static void rebuild(int revision,int order,long authority){
        if(owner&&current!=null&&order>0)BUS.sendToServer(new Delegation(revision,0,0,0,0,0,order,authority));
    }
    public static void seal(boolean value){if(owner&&current!=null)BUS.sendToServer(new Permit(value));}
    public static void issue(Decree order){if(owner&&current!=null)BUS.sendToServer(order);}
}
