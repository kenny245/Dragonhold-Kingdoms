package realm.kingdoms;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.RoyalPages.*;

/** Request/response only. No subscription to history and no global current
 * page. A reply goes to the requesting screen if it is still visible. */
public final class RoyalWire {
    private RoyalWire(){}
    static final int LIMIT=4096;
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
        ResourceLocation.tryParse(Kingdoms.ID+":royal"),()->"4","4"::equals,"4"::equals);
    record Signature(long id,long token,Action action){}
    private record Close(long id){}

    static void register(){
        BUS.registerMessage(0,Query.class,RoyalWire::query,RoyalWire::open,(q,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                var f=Watch.border(p.serverLevel());
                if(f!=null)send(p,f.royal.open(p,q));
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(1,Signature.class,RoyalWire::sign,RoyalWire::signature,(s,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                var f=Watch.border(p.serverLevel());
                if(f!=null)f.royal.queue(p,s);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(2,Close.class,(c,b)->b.writeLong(c.id),b->{
            require(b.readableBytes()==8);return new Close(b.readLong());
        },(c,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                var f=Watch.border(p.serverLevel());
                if(f!=null)f.royal.close(p,c.id);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(3,Page.class,RoyalWire::write,RoyalWire::read,(page,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->realm.kingdoms.client.RoyalBook.receive(page)));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void send(ServerPlayer p,Page page){
        if(page!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),page);
    }
    public static void request(Query q){BUS.sendToServer(q);}
    public static void submit(Page page,Action action){
        BUS.sendToServer(new Signature(page.query().id(),page.token(),action));
    }
    public static void close(long id){BUS.sendToServer(new Close(id));}

    private static void require(boolean ok){
        if(!ok)throw new IllegalArgumentException("Invalid royal message");
    }
    private static boolean flag(FriendlyByteBuf b){
        int value=b.readUnsignedByte();require(value<2);return value==1;
    }
    private static int count(FriendlyByteBuf b,int max){
        int value=b.readUnsignedByte();require(value<=max);return value;
    }
    private static int number(FriendlyByteBuf b){
        int n=b.readInt();require(n>=0);return n;
    }
    private static long total(FriendlyByteBuf b){
        long n=b.readLong();require(n>=0);return n;
    }
    private static <E extends Enum<E>> E value(FriendlyByteBuf b,E[] values){
        return values[count(b,values.length-1)];
    }
    private static void name(FriendlyByteBuf b,String text){
        require(text.length()<=32);
        b.writeUtf(text,96);
    }
    private static String name(FriendlyByteBuf b){
        String text=b.readUtf(32);
        require(text.codePoints().noneMatch(c->Character.isISOControl(c)||c==167));
        return text;
    }
    static void query(Query q,FriendlyByteBuf b){
        b.writeLong(q.id()).writeByte(q.section().ordinal()).writeByte(q.house()).writeByte(q.partner())
            .writeInt(q.dynasty()).writeByte(q.page());
    }
    private static Query query(FriendlyByteBuf b){
        return new Query(b.readLong(),value(b,Section.values()),b.readUnsignedByte(),b.readUnsignedByte(),
            b.readInt(),b.readUnsignedByte());
    }
    static Query open(FriendlyByteBuf b){
        require(b.readableBytes()==16);return query(b);
    }
    static void sign(Signature s,FriendlyByteBuf b){
        b.writeLong(s.id).writeLong(s.token).writeByte(s.action.ordinal());
    }
    static Signature signature(FriendlyByteBuf b){
        require(b.readableBytes()==17);
        var s=new Signature(b.readLong(),b.readLong(),value(b,Action.values()));
        require(s.id!=0&&s.token!=0);
        return s;
    }
    static void write(Page page,FriendlyByteBuf b){
        int start=b.writerIndex();
        query(page.query(),b);
        b.writeLong(page.token()).writeInt(page.turn()).writeBoolean(page.owner()).writeBoolean(page.result()!=null);
        if(page.result()!=null)b.writeByte(page.result().ordinal());
        if(page.content() instanceof Throne r){
            b.writeBoolean(r.legacy()).writeInt(r.dynasty()).writeInt(r.began()).writeInt(r.number()).writeInt(r.start());
            b.writeBoolean(r.how()!=null);
            if(r.how()!=null)b.writeByte(r.how().ordinal());
            name(b,r.holder());name(b,r.former());b.writeInt(r.until());name(b,r.heir());
            b.writeByte(r.loyalty()).writeByte(r.voters()).writeByte(r.eligible());
        }else if(page.content() instanceof Treaties t){
            require(t.links().size()==7&&t.actions().size()==Action.values().length&&t.retry().size()==4);
            for(var link:t.links())b.writeByte(link.partner()).writeByte(link.relation().ordinal()).writeInt(link.until())
                .writeBoolean(link.waiting()).writeBoolean(link.incoming());
            b.writeInt(t.revision()).writeInt(t.since()).writeInt(t.last()).writeByte(t.reason().ordinal());
            b.writeBoolean(t.letter()!=null);
            if(t.letter()!=null){
                var l=t.letter();
                b.writeByte(l.term().ordinal()).writeByte(l.from()).writeInt(l.expires()).writeByte(l.motive().ordinal());
            }
            for(var result:t.actions())b.writeByte(result.ordinal());
            for(int when:t.retry())b.writeInt(when);
        }else if(page.content() instanceof History h){
            require(h.pages()<=Annals.EVENTS/ROWS&&h.dynasties().size()<=Annals.EVENTS&&h.rulers().size()+h.events().size()<=ROWS);
            b.writeBoolean(h.legacy()).writeByte(h.pages()).writeByte(h.dynasties().size());
            for(int dynasty:h.dynasties())b.writeInt(dynasty);
            b.writeByte(h.rulers().size());
            for(var r:h.rulers()){
                b.writeInt(r.dynasty()).writeInt(r.number()).writeInt(r.at()).writeInt(r.end());
                name(b,r.name());b.writeByte(r.how().ordinal());
            }
            b.writeByte(h.events().size());
            for(var e:h.events()){
                b.writeInt(e.dynasty()).writeInt(e.at()).writeInt(e.site()).writeByte(e.other());
                name(b,e.name());
                b.writeInt(e.value()).writeByte(e.kind().ordinal()).writeBoolean(e.active());
            }
        }else if(page.content() instanceof Digest d){
            require(d.periods().size()<=Annals.PERIODS);
            b.writeBoolean(d.legacy()).writeByte(d.periods().size());
            for(var p:d.periods())b.writeInt(p.first()).writeLong(p.reigns()).writeLong(p.events());
            b.writeLong(d.olderReigns()).writeLong(d.olderEvents());
        }else throw new IllegalArgumentException("Missing royal page");
        require(b.writerIndex()-start<=LIMIT);
    }
    static Page read(FriendlyByteBuf b){
        require(b.readableBytes()<=LIMIT);
        var q=query(b);
        long token=b.readLong();
        int turn=number(b);
        boolean owner=flag(b);
        Result result=flag(b)?value(b,Result.values()):null;
        Content content=switch(q.section()){
            case THRONE->new Throne(flag(b),number(b),number(b),number(b),number(b),
                flag(b)?value(b,Annals.Accession.values()):null,name(b),name(b),number(b),name(b),
                count(b,100),count(b,Peerage.STAFF+1),count(b,Peerage.STAFF+1));
            case TREATIES->treaties(q,b);
            case REIGNS,EVENTS->history(q,b);
            case DIGEST->{
                boolean legacy=flag(b);int n=count(b,Annals.PERIODS);
                var rows=new ArrayList<Interval>();
                for(int i=0;i<n;i++)rows.add(new Interval(number(b),total(b),total(b)));
                yield new Digest(legacy,List.copyOf(rows),total(b),total(b));
            }
        };
        require(token!=0&&b.readableBytes()==0);
        return new Page(q,token,turn,owner,result,content);
    }
    private static Treaties treaties(Query q,FriendlyByteBuf b){
        var links=new ArrayList<Link>();
        for(int h=0;h<8;h++)if(h!=q.house()){
            require(b.readUnsignedByte()==h);
            links.add(new Link(h,value(b,Relation.values()),number(b),flag(b),flag(b)));
        }
        int revision=number(b),since=number(b),last=number(b);
        var reason=value(b,Reason.values());
        Letter letter=null;
        if(flag(b)){
            letter=new Letter(value(b,Action.values()),count(b,7),number(b),value(b,Reason.values()));
            require(letter.term().proposal()&&(letter.from()==q.house()||letter.from()==q.partner()));
        }
        var actions=new ArrayList<Result>();var retry=new ArrayList<Integer>();
        for(var action:Action.values())actions.add(value(b,Result.values()));
        for(int i=0;i<4;i++)retry.add(number(b));
        return new Treaties(List.copyOf(links),revision,since,last,reason,letter,List.copyOf(actions),List.copyOf(retry));
    }
    private static History history(Query q,FriendlyByteBuf b){
        boolean legacy=flag(b);
        int pages=count(b,Annals.EVENTS/ROWS),n=count(b,Annals.EVENTS);
        require(pages>0);
        var dynasties=new LinkedHashSet<Integer>();
        for(int i=0;i<n;i++)require(dynasties.add(number(b)));
        int rulers=count(b,q.section()==Section.REIGNS?ROWS:0);
        var list=new ArrayList<Ruler>();
        for(int i=0;i<rulers;i++){
            var r=new Ruler(number(b),number(b),number(b),b.readInt(),name(b),value(b,Annals.Accession.values()));
            require(r.end()==-1||r.end()>=r.at());
            list.add(r);
        }
        int events=count(b,q.section()==Section.EVENTS?ROWS:0);
        var lines=new ArrayList<Milestone>();
        for(int i=0;i<events;i++){
            var e=new Milestone(number(b),number(b),number(b),b.readByte(),name(b),number(b),
                value(b,Annals.Kind.values()),flag(b));
            require(e.site()<=LandGrid.PARCELS&&e.other()>=-1&&e.other()<8&&e.other()!=q.house());
            lines.add(e);
        }
        return new History(legacy,List.copyOf(dynasties),pages,List.copyOf(list),List.copyOf(lines));
    }
}
