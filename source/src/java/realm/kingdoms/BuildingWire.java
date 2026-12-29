package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import static realm.kingdoms.Works.*;

/** A small, separate channel. The atlas never carries crew UUIDs, private
 * inventories, survey results or the complete building register. */
public final class BuildingWire {
    private BuildingWire(){}
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
        ResourceLocation.tryParse(Kingdoms.ID+":build"),()->"8","8"::equals,"8"::equals);
    public enum Action { PREVIEW,FILE,LIST,SIGN,PAUSE,RESUME,PRIORITY,CANCEL,REMOVE,ADOPT,POLICY,APPROVE,CLOSE,DISTRICT,AREA,FIND,RETIRE }
    public record Query(long id,long proof,Action action,int order,int site,int value,Draft draft){
        public Query {
            require(id!=0&&order>=0&&order<=1_000_000&&site>=0&&site<=Justice.LAST_SITE&&value>=0&&value<=255);
            Objects.requireNonNull(action);Objects.requireNonNull(draft);
        }
        public static Query build(long id,long token,Draft draft,boolean acceptImpact){
            return new Query(id,token,Action.SIGN,0,0,acceptImpact?1:0,draft);
        }
        public Query signed(long token){return new Query(id,token,action,order,site,value,draft);}
        void write(FriendlyByteBuf b){
            b.writeLong(id).writeLong(proof).writeByte(action.ordinal()).writeInt(order).writeInt(site).writeByte(value);
            writeDraft(b,draft);
        }
        static Query read(FriendlyByteBuf b){
            require(b.readableBytes()==47);
            return new Query(b.readLong(),b.readLong(),readEnum(b,Action.values()),b.readInt(),b.readInt(),
                b.readUnsignedByte(),readDraft(b));
        }
    }
    // Coordinates are a suggestion, never permission to sign an alternative.
    public record Spot(BlockPos at,int turn,int pads,int access,int roads){
        public Spot {require(turn>=0&&turn<4&&pads>=0&&pads<=8&&access>=0&&access<=3&&roads>=0&&roads<=63);}
    }
    static void writeImpact(FriendlyByteBuf b,Fiscal.Impact assessment){
        for(var n:List.of(assessment.reserve(),assessment.before(),assessment.after()))
            b.writeInt(n.grain()).writeInt(n.wood()).writeInt(n.stone());
        b.writeBoolean(assessment.stressed());
    }
    static Fiscal.Need need(FriendlyByteBuf b){return new Fiscal.Need(b.readInt(),b.readInt(),b.readInt());}
    static Fiscal.Impact readImpact(FriendlyByteBuf b){return new Fiscal.Impact(need(b),need(b),need(b),flag(b));}
    private static List<Spot> spots(FriendlyByteBuf b){
        int size=b.readUnsignedByte();require(size<=3);
        var choices=new ArrayList<Spot>(size);
        for(int i=0;i<size;i++){
            var pos=b.readBlockPos();int turn=b.readUnsignedByte(),pads=b.readUnsignedByte(),flags=b.readUnsignedByte();
            choices.add(new Spot(pos,turn,pads,flags&3,flags>>2));
        }
        return choices;
    }
    public record Page(long query,long proof,Action action,Reason result,BlockPos problem,boolean signed,
                Draft draft,int order,int site,int previous,int next,int count,Phase phase,Reason hold,boolean paused,
                int priority,int cursor,int total,int workers,int timber,int rock,int stockFood,int stockWood,int stockStone,
                int heldWood,int heldStone,int active,int blocked,BlockPos depot,
                int policy,int funds,BlockPos center,Reason waiting,long footings,Fiscal.Impact impact,List<Spot> choices) {
        public Page {
            Objects.requireNonNull(impact);choices=List.copyOf(choices);
            require(choices.size()<=3&&(choices.isEmpty()||action==Action.FIND));
            require(Long.bitCount(footings)<=8);
            require(policy>=0&&policy<=255&&funds>=0&&funds<=1024);
            require(site>=-1&&site<=Justice.LAST_SITE);
            require(query!=0&&order>=0&&order<=1_000_000&&previous>=0&&next>=0&&count>=0&&count<=256);
            require(priority>=0&&priority<=2&&cursor>=0&&cursor<=total&&total<=1024&&workers>=0&&workers<=4);
            require(stockFood>=0&&stockFood<=65535&&stockWood>=0&&stockStone>=0&&heldWood>=0&&heldStone>=0&&active>=0&&blocked>=0);
        }
        void write(FriendlyByteBuf b){
            int start=Inspector.ENABLED?b.writerIndex():0;
            b.writeLong(query).writeLong(proof).writeByte(action.ordinal()).writeByte(result.ordinal());
            b.writeBlockPos(problem);b.writeBoolean(signed);writeDraft(b,draft);
            b.writeInt(order).writeInt(site).writeInt(previous).writeInt(next).writeShort(count);
            b.writeByte(phase.ordinal()).writeByte(hold.ordinal()).writeBoolean(paused).writeByte(priority);
            b.writeShort(cursor).writeShort(total).writeByte(workers).writeByte(timber).writeByte(rock);
            b.writeShort(stockFood).writeShort(stockWood).writeShort(stockStone).writeShort(heldWood).writeShort(heldStone);
            b.writeShort(active).writeShort(blocked);b.writeBlockPos(depot);
            b.writeByte(policy).writeShort(funds);b.writeBlockPos(center);b.writeByte(waiting.ordinal()).writeLong(footings);
            writeImpact(b,impact);
            b.writeByte(choices.size());
            for(var point:choices)b.writeBlockPos(point.at).writeByte(point.turn).writeByte(point.pads).writeByte(point.access|(point.roads<<2));
            if(Inspector.ENABLED)Observation.bytes(b.writerIndex()-start);
        }
        static Page read(FriendlyByteBuf b){
            require(b.readableBytes()<=192);
            var p=new Page(b.readLong(),b.readLong(),readEnum(b,Action.values()),readEnum(b,Reason.values()),
                b.readBlockPos(),flag(b),readDraft(b),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readUnsignedShort(),
                readEnum(b,Phase.values()),readEnum(b,Reason.values()),flag(b),b.readUnsignedByte(),
                b.readUnsignedShort(),b.readUnsignedShort(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),
                b.readUnsignedShort(),b.readUnsignedShort(),b.readUnsignedShort(),b.readUnsignedShort(),b.readUnsignedShort(),
                b.readUnsignedShort(),b.readUnsignedShort(),b.readBlockPos(),
                b.readUnsignedByte(),b.readUnsignedShort(),b.readBlockPos(),readEnum(b,Reason.values()),b.readLong(),readImpact(b),spots(b));
            require(!b.isReadable());return p;
        }
    }
    private static void require(boolean test){if(!test)throw new IllegalArgumentException("Invalid building message");}
    private static boolean flag(FriendlyByteBuf b){int n=b.readUnsignedByte();require(n<=1);return n!=0;}
    private static <T> T readEnum(FriendlyByteBuf b,T[] values){int n=b.readUnsignedByte();require(n<values.length);return values[n];}
    private static void writeDraft(FriendlyByteBuf b,Draft d){
        b.writeByte(d.kind().ordinal()).writeInt(d.x()).writeInt(d.y()).writeInt(d.z()).writeByte(d.turn())
            .writeByte(d.hands()).writeShort(d.budget()).writeInt(d.parent());
    }
    private static Draft readDraft(FriendlyByteBuf b){
        return new Draft(readEnum(b,Kind.values()),b.readInt(),b.readInt(),b.readInt(),b.readUnsignedByte(),
            b.readUnsignedByte(),b.readUnsignedShort(),b.readInt());
    }
    static void register(){
        BUS.registerMessage(0,Query.class,Query::write,Query::read,(q,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                if(!net.getNetworkManager().isConnected())return;
                var f=Watch.border(p.serverLevel());
                if(f==null)return;
                var answer=f.buildings.desk.handle(p,q);
                if(answer!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),answer);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(1,Page.class,Page::write,Page::read,(page,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->realm.kingdoms.client.Planner.receive(page)));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void send(Query query){BUS.sendToServer(query);}
}
