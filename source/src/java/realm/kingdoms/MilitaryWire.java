package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import static realm.kingdoms.Army.*;

/** Private, bounded roll snapshots. The atlas and trading channels never
 * carry individual orders, reserve figures or position evidence. */
public final class MilitaryWire {
    static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
        ResourceLocation.tryParse(Kingdoms.ID+":military"),()->"6","6"::equals,"6"::equals);
    public static final int ROWS=8;
    private static final int LIMIT=12288;
    public enum Action { VIEW, CLOSE, FIELD, GROUP, PROMOTE, RALLY, BASE, DRAFT, DISMISS }
    public record Request(long id,long token,Action action,boolean nearby,int page,int target,int post,
                          int groups,int value,BlockPos mark,int facing,int radius){
        public static Request view(long id,boolean nearby,int page,int target){
            return new Request(id,0,Action.VIEW,nearby,page,target,-1,0,0,BlockPos.ZERO,0,WATCH_RADIUS);
        }
    }
    public record Member(int post,int entity,String name,int role,int group,boolean leader,int health,int arrows,
                         int x,int z,Task order,State state,State eligibility,long receipt,int mission,
                         int training,int resolve,boolean rallied,State refusal,int refusalResolve){}
    public record Squad(int total,int available,int nearby,long rally,long base,boolean setRally,boolean setBase){}
    // National strength and the roll of named guards have different scopes.
    // Every named guard occupies exactly one bucket. Proximity is a filter.
    public record Strength(int strategic,int total,int available,int holding,int returning,int tasked){
        static final Strength EMPTY=new Strength(0,0,0,0,0,0);
        public Strength {
            require(strategic>=0&&total>=0&&total<=Army.ROSTER&&available>=0&&holding>=0&&returning>=0&&tasked>=0
                &&(long)available+holding+returning+tasked<=total);
        }
        public int busy(){return holding+returning+tasked;}
        public int unavailable(){return total-available-busy();}
        void write(FriendlyByteBuf b){
            b.writeInt(strategic).writeInt(total).writeInt(available).writeInt(holding).writeInt(returning).writeInt(tasked);
        }
        static Strength read(FriendlyByteBuf b){
            return new Strength(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt());
        }
    }
    public record Page(long id,long token,int turn,int page,int pages,Strength strength,int food,
                       int focus,boolean draft,List<Member> members,List<Squad> groups,
                       State result,long number,int requested,int heard,String name){
        public int total(){return strength.total();}
        public int available(){return strength.available();}
        public int busy(){return strength.busy();}
    }
    static void register(){
        MarchWire.register(BUS);
        BUS.registerMessage(0,Request.class,MilitaryWire::write,MilitaryWire::read,(q,ctx)->{
            var net=ctx.get();var player=net.getSender();
            if(player!=null)net.enqueueWork(()->{
                var f=Watch.border(player.serverLevel());
                if(f==null)return;
                Page page=f.military.request(player,q);
                if(page!=null)BUS.send(PacketDistributor.PLAYER.with(()->player),page);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(1,Page.class,MilitaryWire::writePage,MilitaryWire::readPage,(page,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->realm.kingdoms.client.WarRoom.receive(page)));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void send(Request q){BUS.sendToServer(q);}
    public static void close(long id){
        send(new Request(id,0,Action.CLOSE,false,0,-1,-1,0,0,BlockPos.ZERO,0,0));
    }
    private static void require(boolean ok){
        if(!ok)throw new IllegalArgumentException("Invalid military message");
    }
    private static int count(FriendlyByteBuf b,int max){
        int n=b.readUnsignedByte();require(n<=max);return n;
    }
    private static int wide(FriendlyByteBuf b,int max){
        int value=b.readInt();require(value>=0&&value<=max);return value;
    }
    private static boolean flag(FriendlyByteBuf b){return count(b,1)==1;}
    private static <T> T value(FriendlyByteBuf b,T[] values){return values[count(b,values.length-1)];}
    static void write(Request q,FriendlyByteBuf b){
        b.writeLong(q.id).writeLong(q.token).writeByte(q.action.ordinal()).writeBoolean(q.nearby)
            .writeInt(q.page).writeInt(q.target).writeInt(q.post).writeByte(q.groups).writeInt(q.value);
        b.writeBlockPos(q.mark);b.writeByte(q.facing).writeByte(q.radius);
    }
    static Request read(FriendlyByteBuf b){
        require(b.readableBytes()==45);
        var q=new Request(b.readLong(),b.readLong(),value(b,Action.values()),flag(b),wide(b,Army.ROSTER),b.readInt(),b.readInt(),
            b.readUnsignedByte(),b.readInt(),b.readBlockPos(),count(b,3),count(b,24));
        require(q.id!=0&&q.target>=-1&&Army.address(q.post)&&q.value>=0&&q.value<=255);
        return q;
    }
    static void writePage(Page p,FriendlyByteBuf b){
        int start=b.writerIndex();
        require(p.members.size()<=Watch.MAX&&p.groups.size()==GROUPS);
        b.writeLong(p.id).writeLong(p.token).writeInt(p.turn).writeInt(p.page).writeInt(p.pages);
        p.strength.write(b);
        b.writeInt(p.food)
            .writeInt(p.focus).writeBoolean(p.draft).writeByte(p.members.size());
        for(var m:p.members){
            b.writeInt(m.post).writeInt(m.entity);b.writeUtf(m.name,192);
            b.writeByte(m.role).writeByte(m.group).writeBoolean(m.leader).writeByte(m.health).writeByte(m.arrows)
            .writeInt(m.x).writeInt(m.z).writeByte(m.order==null?0:m.order.ordinal()+1)
            .writeByte(m.state.ordinal()).writeByte(m.eligibility.ordinal()).writeLong(m.receipt).writeInt(m.mission)
            .writeByte(m.training).writeByte(m.resolve+1).writeBoolean(m.rallied).writeByte(m.refusal.ordinal()).writeByte(m.refusalResolve);
        }
        for(var s:p.groups)b.writeInt(s.total).writeInt(s.available).writeInt(s.nearby)
            .writeLong(s.rally).writeLong(s.base).writeBoolean(s.setRally).writeBoolean(s.setBase);
        b.writeByte(p.result.ordinal()).writeLong(p.number).writeInt(p.requested).writeInt(p.heard);b.writeUtf(p.name,192);
        require(b.writerIndex()-start<=LIMIT);
        if(Inspector.ENABLED)Observation.bytes(b.writerIndex()-start);
    }
    static Page readPage(FriendlyByteBuf b){
        require(b.readableBytes()<=LIMIT);
        long id=b.readLong(),token=b.readLong();int turn=b.readInt(),page=wide(b,Army.ROSTER),pages=wide(b,Army.ROSTER);
        var strength=Strength.read(b);
        int total=strength.total(),food=b.readInt(),focus=b.readInt();
        boolean draft=flag(b);
        int n=count(b,Watch.MAX);
        var members=new ArrayList<Member>(n);
        for(int i=0;i<n;i++){
            int post=b.readInt(),entity=b.readInt();String name=b.readUtf(64);
            int role=count(b,2),group=count(b,GROUPS);boolean leader=flag(b);
            int hp=count(b,32),arrows=count(b,32),x=b.readInt(),z=b.readInt(),order=count(b,Task.values().length);
            members.add(new Member(post,entity,name,role,group,leader,hp,arrows,x,z,
                order==0?null:Task.values()[order-1],value(b,State.values()),value(b,State.values()),b.readLong(),b.readInt(),
                count(b,10),count(b,101)-1,flag(b),value(b,State.values()),count(b,100)));
        }
        var groups=new ArrayList<Squad>();
        for(int i=0;i<GROUPS;i++){
            int size=wide(b,total);
            groups.add(new Squad(size,wide(b,size),wide(b,size),b.readLong(),b.readLong(),flag(b),flag(b)));
        }
        var result=value(b,State.values());
        long number=b.readLong();int requested=wide(b,Army.ROSTER),heard=wide(b,requested);String name=b.readUtf(64);
        require(id!=0&&token!=0&&turn>=0&&page<pages&&food>=0&&b.readableBytes()==0);
        return new Page(id,token,turn,page,pages,strength,food,focus,draft,
            List.copyOf(members),List.copyOf(groups),result,number,requested,heard,name);
    }
}
