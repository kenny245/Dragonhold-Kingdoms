package realm.kingdoms;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import static realm.kingdoms.Expedition.*;

/** A sand-table page contains only one report or proposed column and a
 * page of public destinations. No world state is accepted from the UI. */
public final class MarchWire {
    public static final int MARKS=10, MAX_BYTES=12288;
    // Coordinates 0..32 are fixed places. Keep rallies and barracks below
    // the first frontier site. Supply missions follow the entire survey grid.
    public static final int SUPPLY_BASE=Justice.LAST_SITE+1;
    public static final int PERSONAL=1, STATION=2, ENGAGE=4;
    public enum Action { PREVIEW, DECLARE, ISSUE, RECALL, LEAD, DELEGATE, DIVERT, CLOSE }
    public record Options(int source,int target,int via,int mission,int groups,int leader,Duty duty,
                          int radius,int retreat,int payload,int flags,int page){
        public static Options initial(int site,int group){
            return new Options(-1,site,-1,0,group,-1,Duty.MARCH,12,25,12,ENGAGE,0);
        }
        public boolean has(int bit){return (flags&bit)!=0;}
    }
    public record Request(long id,long token,Action action,Options options){}
    public record Place(int id,Kind kind,int owner,int x,int z,String name,int known,boolean supply){}
    public record Soldier(int post,String name,int role,int group,int health,int arrows,boolean leader,
                          boolean hurt,Fate fate,int turn){}
    public record Report(int id,int battle,Duty duty,Stage stage,Result result,String objective,int turn,int last,
                         int x,int z,int issued,int held,int eaten,int lost,int given,int received,int returned,
                         int left,boolean personal,boolean present,int sent,int due,Signal signal,boolean succession){}
    public record Page(long id,long token,int turn,Options options,Result check,Result feedback,
                       Place from,Place to,Place via,int pages,List<Place> places,List<Integer> groups,
                       int free,int count,int reserved,int stock,int travel,int leave,int risk,int relation,
                       List<Integer> missions,Report report,List<Soldier> people){}
    static void register(SimpleChannel bus){
        bus.registerMessage(2,Request.class,MarchWire::write,MarchWire::read,(q,ctx)->{
            var net=ctx.get();var player=net.getSender();
            if(player!=null)net.enqueueWork(()->{
                var f=Watch.border(player.serverLevel());
                if(f==null)return;
                var page=f.military.marches.request(player,q);
                if(page!=null)bus.send(PacketDistributor.PLAYER.with(()->player),page);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        bus.registerMessage(3,Page.class,MarchWire::page,MarchWire::decode,(page,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->realm.kingdoms.client.SandTable.receive(page)));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void send(Request q){MilitaryWire.BUS.sendToServer(q);}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Invalid expedition page");}
    private static int count(FriendlyByteBuf b,int max){
        int n=b.readUnsignedByte();require(n<=max);return n;
    }
    private static int wide(FriendlyByteBuf b,int max){
        int value=b.readInt();require(value>=0&&value<=max);return value;
    }
    private static boolean flag(FriendlyByteBuf b){return count(b,1)==1;}
    private static <T> T item(FriendlyByteBuf b,T[] values){return values[count(b,values.length-1)];}
    private static void settings(Options q,FriendlyByteBuf b){
        b.writeInt(q.source).writeInt(q.target).writeInt(q.via).writeInt(q.mission).writeInt(q.leader)
            .writeByte(q.groups).writeByte(q.duty.ordinal()).writeByte(q.radius).writeByte(q.retreat)
            .writeByte(q.payload).writeByte(q.flags).writeInt(q.page);
    }
    private static Options settings(FriendlyByteBuf b){
        int from=b.readInt(),to=b.readInt(),via=b.readInt(),mission=b.readInt(),leader=b.readInt();
        var q=new Options(from,to,via,mission,b.readUnsignedByte(),leader,item(b,Duty.values()),count(b,24),
            count(b,90),count(b,128),count(b,7),wide(b,Integer.MAX_VALUE/MARKS));
        require(from>=-1&&to>=-1&&via>=-1&&mission>=0&&Army.address(leader)&&q.radius>=3);
        return q;
    }
    static void write(Request q,FriendlyByteBuf b){
        b.writeLong(q.id).writeLong(q.token).writeByte(q.action.ordinal());settings(q.options,b);
    }
    static Request read(FriendlyByteBuf b){
        require(b.readableBytes()==47);
        var q=new Request(b.readLong(),b.readLong(),item(b,Action.values()),settings(b));
        require(q.id!=0&&b.readableBytes()==0);return q;
    }
    private static void marker(Place p,FriendlyByteBuf b){
        b.writeBoolean(p!=null);if(p==null)return;
        b.writeInt(p.id).writeByte(p.kind.ordinal()).writeByte(p.owner).writeInt(p.x).writeInt(p.z);
        b.writeUtf(p.name,288);b.writeInt(p.known).writeBoolean(p.supply);
    }
    private static Place marker(FriendlyByteBuf b){
        if(!flag(b))return null;
        return new Place(b.readInt(),item(b,Kind.values()),count(b,10),b.readInt(),b.readInt(),b.readUtf(96),b.readInt(),flag(b));
    }
    static void page(Page p,FriendlyByteBuf b){
        int start=b.writerIndex();
        require(p.people.size()<=SIZE&&p.groups.size()==Army.GROUPS&&p.places.size()<=MARKS&&p.missions.size()<=MAX_ACTIVE+REPORTS);
        b.writeLong(p.id).writeLong(p.token).writeInt(p.turn);settings(p.options,b);
        b.writeByte(p.check.ordinal()).writeByte(p.feedback.ordinal());
        marker(p.from,b);marker(p.to,b);marker(p.via,b);
        b.writeInt(p.pages).writeByte(p.places.size());
        for(var location:p.places)marker(location,b);
        for(int n:p.groups)b.writeInt(n);
        b.writeInt(p.free).writeInt(p.count).writeInt(p.reserved).writeInt(p.stock).writeInt(p.travel)
            .writeInt(p.leave).writeInt(p.risk).writeInt(p.relation).writeByte(p.missions.size());
        for(int id:p.missions)b.writeInt(id);
        var r=p.report;
        b.writeBoolean(r!=null);
        if(r!=null){
            b.writeInt(r.id).writeInt(r.battle).writeByte(r.duty.ordinal()).writeByte(r.stage.ordinal()).writeByte(r.result.ordinal());
            b.writeUtf(r.objective,288);
            b.writeInt(r.turn).writeInt(r.last).writeInt(r.x).writeInt(r.z).writeInt(r.issued).writeInt(r.held)
                .writeInt(r.eaten).writeInt(r.lost).writeInt(r.given).writeInt(r.received).writeInt(r.returned)
                .writeInt(r.left).writeBoolean(r.personal).writeBoolean(r.present).writeInt(r.sent).writeInt(r.due)
                .writeByte(r.signal==null?0:1+r.signal.ordinal()).writeBoolean(r.succession);
        }
        b.writeByte(p.people.size());
        for(var row:p.people){
            b.writeInt(row.post);b.writeUtf(row.name,192);
            b.writeByte(row.role).writeByte(row.group).writeByte(row.health).writeByte(row.arrows)
                .writeBoolean(row.leader).writeBoolean(row.hurt).writeByte(row.fate.ordinal()).writeInt(row.turn);
        }
        require(b.writerIndex()-start<=MAX_BYTES);
        if(Inspector.ENABLED)Observation.bytes(b.writerIndex()-start);
    }
    static Page decode(FriendlyByteBuf b){
        require(b.readableBytes()<=MAX_BYTES);
        long id=b.readLong(),token=b.readLong();int turn=b.readInt();var options=settings(b);
        var check=item(b,Result.values());var status=item(b,Result.values());
        var from=marker(b);var to=marker(b);var via=marker(b);
        int pages=wide(b,Integer.MAX_VALUE/MARKS),n=count(b,MARKS);
        var places=new ArrayList<Place>();for(int i=0;i<n;i++)places.add(Objects.requireNonNull(marker(b)));
        var groups=new ArrayList<Integer>();for(int i=0;i<Army.GROUPS;i++)groups.add(wide(b,Army.ROSTER));
        int free=b.readInt(),size=b.readInt(),reserved=b.readInt(),stock=b.readInt(),travel=b.readInt(),
            leave=b.readInt(),risk=b.readInt(),relation=b.readInt();
        var missions=new ArrayList<Integer>();int k=count(b,MAX_ACTIVE+REPORTS);
        for(int i=0;i<k;i++)missions.add(b.readInt());
        Report r=null;
        if(flag(b)){
            int serial=b.readInt(),battle=b.readInt();
            var duty=item(b,Duty.values());var stage=item(b,Stage.values());var result=item(b,Result.values());
            String name=b.readUtf(96);
            int start=b.readInt(),last=b.readInt(),x=b.readInt(),z=b.readInt(),issued=b.readInt(),held=b.readInt(),
                eaten=b.readInt(),lost=b.readInt(),given=b.readInt(),received=b.readInt(),returned=b.readInt(),left=b.readInt();
            boolean personal=flag(b),present=flag(b);
            int sent=b.readInt(),due=b.readInt(),signal=count(b,Signal.values().length);
            r=new Report(serial,battle,duty,stage,result,name,start,last,x,z,issued,held,eaten,lost,given,received,returned,
                left,personal,present,sent,due,signal==0?null:Signal.values()[signal-1],flag(b));
        }
        var rows=new ArrayList<Soldier>();int seats=count(b,SIZE);
        for(int i=0;i<seats;i++)rows.add(new Soldier(b.readInt(),b.readUtf(64),count(b,2),count(b,Army.GROUPS),
            count(b,32),count(b,32),flag(b),flag(b),item(b,Fate.values()),b.readInt()));
        require(id!=0&&token!=0&&turn>=0&&pages>=1&&options.page<pages&&b.readableBytes()==0);
        return new Page(id,token,turn,options,check,status,from,to,via,pages,List.copyOf(places),List.copyOf(groups),
            free,size,reserved,stock,travel,leave,risk,relation,List.copyOf(missions),r,List.copyOf(rows));
    }
}
