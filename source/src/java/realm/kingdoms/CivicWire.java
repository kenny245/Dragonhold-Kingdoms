package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Public rolls and proprietor-only reports. All reads are on demand.
 * Neither names nor local entity numbers grant a right to act remotely. */
public final class CivicWire {
    private CivicWire(){}
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
        ResourceLocation.tryParse(Kingdoms.ID+":civic"),()->"3","3"::equals,"3"::equals);
    private static final Map<ServerPlayer,Long> opened=new WeakHashMap<>();
    public static final int SIZE=6;
    public enum Book { OVERVIEW,PEOPLE,STORES,RECEIPTS }
    public record Query(long id,Book book,int site,int group,int index){
        public Query {
            require(id!=0&&site>=-1&&site<=255&&group>=0&&group<=5&&index>=0&&index<4096);
        }
        void write(FriendlyByteBuf b){b.writeLong(id).writeByte(book.ordinal()).writeShort(site).writeByte(group).writeShort(index);}
        static Query read(FriendlyByteBuf b){
            require(b.readableBytes()==14);long id=b.readLong();int n=b.readUnsignedByte();require(n<Book.values().length);
            return new Query(id,Book.values()[n],b.readShort(),b.readUnsignedByte(),b.readUnsignedShort());
        }
    }
    public record Row(String name,String job,BlockPos where,int entity,int group,int status,int first,int second,int third,int extra){
        public Row {
            require(name.length()<=120&&job.length()<=56&&group>=0&&group<=5&&status>=0&&status<=4);
        }
    }
    public record Flow(int field,int wheat,int mill,int bread,long cash,long due,long moving,int loads,int source,long received){
        static final Flow EMPTY=new Flow(0,0,0,0,0,0,0,0,-1,0);
        public Flow {
            require(field>=0&&wheat>=0&&mill>=0&&bread>=0&&cash>=0&&due>=0&&moving>=0&&loads>=0&&
                source>=-1&&source<=10&&received>=0);
        }
        static Flow tally(Frontier f){
            var r=f.sim.realms[0];var market=Coffer.balance(f.world);
            int field=0,mill=0,wheat=0;
            for(var bay:r.warehouse.bays)if(!bay.broken)wheat+=r.warehouse.at(r,bay,Warehouse.WHEAT);
            for(var cargo:f.ledger.harvest.carriers.values())if(cargo.house==0){
                if(cargo.step==Harvest.BAKE)mill+=cargo.goods[Warehouse.WHEAT];
                else field+=cargo.goods[Warehouse.WHEAT];
            }
            return new Flow(field,wheat,mill,market.bread(),market.cash(),market.due(),market.moving(),
                market.loads(),market.source(),market.received());
        }
        void write(FriendlyByteBuf b){
            b.writeInt(field).writeInt(wheat).writeInt(mill).writeInt(bread);
            b.writeLong(cash).writeLong(due).writeLong(moving).writeInt(loads).writeByte(source).writeLong(received);
        }
        static Flow read(FriendlyByteBuf b){
            return new Flow(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readLong(),b.readLong(),b.readLong(),
                b.readInt(),b.readByte(),b.readLong());
        }
    }
    public record Page(long id,boolean allowed,int total,int active,int blocked,int grain,int wood,int stone,int residents,int young,Flow flow,List<Row> rows){
        public Page {
            require(id!=0&&total>=0&&total<=24576&&active>=0&&active<=256&&blocked>=0&&blocked<=active&&
                grain>=0&&stone>=0&&wood>=0&&residents>=0&&residents<=65535&&young>=0&&young<=residents&&rows.size()<=SIZE);
            require(allowed||Flow.EMPTY.equals(flow));
            rows=List.copyOf(rows);
        }
        void write(FriendlyByteBuf b){
            int start=Inspector.ENABLED?b.writerIndex():0;
            b.writeLong(id).writeBoolean(allowed).writeShort(total).writeShort(active).writeShort(blocked);
            b.writeShort(grain).writeShort(wood).writeShort(stone).writeShort(residents).writeShort(young);flow.write(b);b.writeByte(rows.size());
            for(var r:rows){
                b.writeUtf(r.name,480);b.writeUtf(r.job,224);b.writeBlockPos(r.where);
                b.writeInt(r.entity).writeByte(r.group).writeByte(r.status);
                b.writeInt(r.first).writeInt(r.second).writeInt(r.third).writeInt(r.extra);
            }
            if(Inspector.ENABLED)Observation.bytes(b.writerIndex()-start);
        }
        static Page read(FriendlyByteBuf b){
            require(b.readableBytes()<=5120);
            long id=b.readLong();int allowed=b.readUnsignedByte();require(allowed<=1);
            int total=b.readUnsignedShort(),active=b.readUnsignedShort(),blocked=b.readUnsignedShort();
            int grain=b.readUnsignedShort(),wood=b.readUnsignedShort(),stone=b.readUnsignedShort();
            int residents=b.readUnsignedShort(),young=b.readUnsignedShort();
            var flow=Flow.read(b);
            int count=b.readUnsignedByte();require(count<=SIZE);
            var rows=new ArrayList<Row>();
            for(int i=0;i<count;i++)rows.add(new Row(b.readUtf(120),b.readUtf(56),b.readBlockPos(),b.readInt(),
                b.readUnsignedByte(),b.readUnsignedByte(),b.readInt(),b.readInt(),b.readInt(),b.readInt()));
            require(!b.isReadable());return new Page(id,allowed!=0,total,active,blocked,grain,wood,stone,residents,young,flow,rows);
        }
    }
    private static void require(boolean value){if(!value)throw new IllegalArgumentException("Invalid civic report");}
    private static String shortName(String name,int limit){
        String s=name.replaceAll("[\\p{Cntrl}§]"," ");
        if(s.length()<=limit)return s;
        return s.substring(0,Character.isHighSurrogate(s.charAt(limit-2))?limit-2:limit-1)+"…";
    }
    private static int group(LivingEntity v){
        if(v.isBaby())return 5;
        if(Human.guard(v))return 3;
        if(v instanceof Human p&&p.crew())return p.peer!=0?4:2;
        return 1;
    }
    private static String role(LivingEntity v){
        if(v.isBaby())return "dragonkingdoms.talk.child";
        if(v instanceof Human r&&r.guard())return "dragonkingdoms.talk.guard."+r.duty();
        if(v instanceof Human p&&p.crew())return "dragonkingdoms.talk.pioneer."+p.role();
        if(v instanceof Villager a)return "entity.minecraft.villager."+BuiltInRegistries.VILLAGER_PROFESSION.getKey(a.getVillagerData().getProfession()).getPath();
        return "dragonkingdoms.talk.resident";
    }
    private static List<LivingEntity> people(Court c,ServerPlayer p,Query q,boolean owner){
        var centre=owner?c.map.sites.get(q.site):null;
        if(centre!=null&&centre.house()!=0)return List.of();
        AABB area=centre==null?p.getBoundingBox().inflate(owner?112:32,40,owner?112:32):
            new AABB(centre.x()-308,c.world.getMinBuildHeight(),centre.z()-308,
                centre.x()+308,c.world.getMaxBuildHeight(),centre.z()+308);
        var list=c.world.getEntitiesOfClass(LivingEntity.class,area,v->{
            if(!v.isAlive()||!Life.managed(v)||q.group!=0&&group(v)!=q.group)return false;
            var home=c.map.home(v);
            if(q.site>=0&&(home==null||home.key()!=q.site))return false;
            if(owner&&home!=null&&home.house()==0)return true;
            return p.distanceToSqr(v)<=32*32&&!v.isInvisibleTo(p)&&p.hasLineOfSight(v);
        });
        list.sort(Comparator.comparingInt(CivicWire::group).thenComparing(LivingEntity::getUUID));
        return list;
    }
    static Page read(ServerPlayer p,Query q){
        var c=Watch.court(p.level());
        if(c==null||!p.isAlive()||p.isRemoved()||c.player(p.getUUID())!=p)return null;
        var f=c.watch.frontier;
        boolean owner=f!=null&&f.allowed(p)&&p.getUUID().equals(c.book.ruler);
        int active=0,blocked=0,begin=q.index*SIZE,total=0,grain=0,wood=0,stone=0;
        var rows=new ArrayList<Row>();
        int residents=0,young=0;
        if(owner){
            // Count confirmed living citizens independently of the currently
            // loaded people list. A visitor or a projected patrol is not a resident.
            for(var person:c.watch.book.people.at(0)){
                residents++;
                if(person.adult>c.time())young++;
            }
            for(var o:f.buildings.book.orders)if(o.active()){
                active++;if(o.paused||o.why!=Works.Reason.OK)blocked++;
            }
            var r=f.sim.realms[0];
            grain=r.held(1);wood=r.held(2);stone=r.held(3);
            if(q.book==Book.RECEIPTS){
                var history=r.history();total=history.size();
                for(int i=begin;i<Math.min(total,begin+SIZE);i++)
                    rows.add(new Row(shortName(history.get(total-i-1),120),"",BlockPos.ZERO,-1,0,0,0,0,0,0));
            }else if(q.book==Book.STORES){
                var store=r.warehouse;total=store.bays.size();
                for(int i=begin;i<Math.min(total,begin+SIZE);i++){
                    var bay=store.bays.get(i);var pos=BlockPos.of(bay.at);
                    rows.add(new Row("","",pos,-1,0,bay.custody!=null?3:bay.broken?1:!Watch.loaded(c.world,pos,0)?2:0,
                        store.at(r,bay,1),store.at(r,bay,2),store.at(r,bay,3),store.at(r,bay,Warehouse.WHEAT)));
                }
            }
        }
        if(q.book==Book.PEOPLE){
            var visible=people(c,p,q,owner);total=Math.min(24576,visible.size());
            for(int i=begin;i<Math.min(total,begin+SIZE);i++){
                var v=visible.get(i);var home=c.map.home(v);
                int state=v.isSleeping()?1:v.getHealth()<v.getMaxHealth()?2:f!=null&&f.buildings.occupied(v.getUUID())?3:
                    v instanceof Human h&&h.guard()&&h.resident()?4:0;
                rows.add(new Row(shortName(v.getDisplayName().getString(),64),shortName(role(v),56),v.blockPosition(),
                    v.getId(),group(v),state,home==null?-1:home.key(),0,0,0));
            }
        }
        var flow=owner&&q.book!=Book.PEOPLE?Flow.tally(f):Flow.EMPTY;
        return new Page(q.id,owner,total,active,blocked,grain,wood,stone,residents,young,flow,rows);
    }
    static void register(){
        BUS.registerMessage(0,Query.class,Query::write,Query::read,(q,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                if(!net.getNetworkManager().isConnected())return;
                long now=p.level().getGameTime();if(Objects.equals(opened.put(p,now),now))return;
                var answer=read(p,q);
                if(answer!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),answer);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(1,Page.class,Page::write,Page::read,(page,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                ()->()->realm.kingdoms.client.Regency.receive(page)));
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void request(Query query){BUS.sendToServer(query);}
}
