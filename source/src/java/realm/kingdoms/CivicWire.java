package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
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
        ResourceLocation.tryParse(Kingdoms.ID+":civic"),()->"6","6"::equals,"6"::equals);
    private static final Map<ServerPlayer,Query> pending=new WeakHashMap<>();
    // Coalesce fast tab/page changes. Always answer the latest page rather
    // than leaving the client waiting for its next 100-tick retry.
    static void flush(){
        if(pending.isEmpty())return;
        for(var it=pending.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            var p=entry.getKey();var q=entry.getValue();it.remove();
            if(p==null||p.isRemoved()||p.hasDisconnected())continue;
            var answer=read(p,q);
            if(answer!=null)BUS.send(PacketDistributor.PLAYER.with(()->p),answer);
        }
    }
    public static final int SIZE=6;
    public enum Book { OVERVIEW,PEOPLE,STORES,RECEIPTS,PAYMENTS }
    public record Query(long id,Book book,int site,int group,int index){
        public Query {
            require(id!=0&&site>=-1&&site<=Justice.LAST_SITE&&group>=0&&group<=5&&index>=0&&index<4096);
        }
        void write(FriendlyByteBuf b){b.writeLong(id).writeByte(book.ordinal()).writeInt(site).writeByte(group).writeShort(index);}
        static Query read(FriendlyByteBuf b){
            require(b.readableBytes()==16);long id=b.readLong();int n=b.readUnsignedByte();require(n<Book.values().length);
            return new Query(id,Book.values()[n],b.readInt(),b.readUnsignedByte(),b.readUnsignedShort());
        }
    }
    public record Row(String name,String job,BlockPos where,int entity,int group,int status,int first,int second,int third,int extra){
        public Row {
            require(name.length()<=120&&job.length()<=56&&group>=0&&group<=5&&status>=0&&status<=4);
        }
    }
    public record Flow(int field,int wheat,int mill,int bread,long cash,long due,long moving,int loads,int source,long received,
                       int turn,int budget,boolean verified,long prepaid,long incoming,MilitaryWire.Strength strength){
        static final Flow EMPTY=new Flow(0,0,0,0,0,0,0,0,-1,0,0,0,false,0,0,MilitaryWire.Strength.EMPTY);
        public Flow {
            require(field>=0&&wheat>=0&&mill>=0&&bread>=0&&cash>=0&&due>=0&&moving>=0&&loads>=0&&
                source>=-1&&source<=10&&received>=0&&turn>=0&&budget>=0&&prepaid>=0&&incoming>=0);
        }
        static Flow tally(Frontier f,ServerPlayer player){
            var r=f.sim.realms[0];var market=Coffer.balance(f.world,Commerce.existing(f.world));
            int field=0,mill=0,wheat=0;
            for(var bay:r.warehouse.bays)if(!bay.broken)wheat+=r.warehouse.at(r,bay,Warehouse.WHEAT);
            for(var cargo:f.ledger.harvest.carriers.values())if(cargo.house==0){
                if(cargo.step==Harvest.BAKE)mill+=cargo.goods[Warehouse.WHEAT];
                else field+=cargo.goods[Warehouse.WHEAT];
            }
            var book=Commerce.existing(f.world);
            long paid=0,owed=0;
            boolean valid=book!=null&&!book.failed;
            if(valid)for(var d:book.network.docks.values())if(d.owner()==0){
                if(d.units()>0)paid+=d.price();else owed+=d.price();
            }
            return new Flow(field,wheat,mill,market.bread(),market.cash(),market.due(),market.moving(),
                market.loads(),market.source(),market.received(),f.sim.turn,r.treasury,valid,paid,owed,f.military.strength(player));
        }
        void write(FriendlyByteBuf b){
            b.writeInt(field).writeInt(wheat).writeInt(mill).writeInt(bread);
            b.writeLong(cash).writeLong(due).writeLong(moving).writeInt(loads).writeByte(source).writeLong(received);
            b.writeInt(turn).writeInt(budget).writeBoolean(verified).writeLong(prepaid).writeLong(incoming);
            strength.write(b);
        }
        static Flow read(FriendlyByteBuf b){
            return new Flow(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readLong(),b.readLong(),b.readLong(),
                b.readInt(),b.readByte(),b.readLong(),b.readInt(),b.readInt(),b.readBoolean(),b.readLong(),b.readLong(),
                MilitaryWire.Strength.read(b));
        }
    }
    /** One server turn, including the full cost of the next party. A client
     * must not combine the balances here with an older frontier broadcast. */
    public record Treasury(int grain,int wood,int stone,long purse,Fiscal.State state,int days,
                           long meals,long timber,long rock,Fiscal.Need floor,Fiscal.Need free,Fiscal.Impact impact){
        static final Treasury EMPTY=new Treasury(0,0,0,0,Fiscal.State.STABLE,0,0,0,0,Fiscal.Need.ZERO,Fiscal.Need.ZERO,Fiscal.Impact.EMPTY);
        public Treasury {require(grain>=0&&wood>=0&&stone>=0&&purse>=0&&days>=0&&days<=5);}
        static Treasury tally(Frontier f,ServerPlayer p){
            var m=f.sim;var r=m.realms[0];var a=r.fiscal;
            return new Treasury(r.grain,r.wood,r.stone,new Tray(p).total(),a.state,a.samples(),
                a.net(1),a.net(2),a.net(3),new Fiscal.Need(a.food,a.timber,a.rock),
                new Fiscal.Need(a.free(m,r,1),a.free(m,r,2),a.free(m,r,3)),a.assess(m,r,0,0,0));
        }
        void write(FriendlyByteBuf b){
            b.writeInt(grain).writeInt(wood).writeInt(stone).writeLong(purse);b.writeEnum(state).writeByte(days);
            b.writeLong(meals).writeLong(timber).writeLong(rock);
            for(var n:List.of(floor,free))b.writeInt(n.grain()).writeInt(n.wood()).writeInt(n.stone());
            BuildingWire.writeImpact(b,impact);
        }
        static Treasury read(FriendlyByteBuf b){
            return new Treasury(b.readInt(),b.readInt(),b.readInt(),b.readLong(),b.readEnum(Fiscal.State.class),b.readUnsignedByte(),
                b.readLong(),b.readLong(),b.readLong(),BuildingWire.need(b),BuildingWire.need(b),BuildingWire.readImpact(b));
        }
    }
    public record Cart(int number,int turn,int food,int wood,int stone,BlockPos bay,int village){
        static final Cart EMPTY=new Cart(0,0,0,0,0,BlockPos.ZERO,-1);
        public Cart {
            require(number>=0&&turn>=0&&food>=0&&wood>=0&&stone>=0);
            require(number==0?village==-1:village>=4&&village<=22&&village%3==1);
        }
        void write(FriendlyByteBuf b){
            b.writeInt(number).writeInt(turn).writeInt(food).writeInt(wood).writeInt(stone);b.writeBlockPos(bay).writeByte(village);
        }
        static Cart read(FriendlyByteBuf b){return new Cart(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readBlockPos(),b.readByte());}
    }
    public record Completion(int order,Works.Kind kind,BlockPos where,boolean trading){
        public Completion {require(order>0&&!kind.town());}
    }
    public record Escort(String name,BlockPos where,int distance,Army.State status){
        public Escort {require(!name.isBlank()&&name.length()<=64&&distance>=0&&distance<=Army.RANGE);}
    }
    public record Summary(Treasury accounts,boolean charter,boolean frozen,boolean alarm,int petitions,int wars,
                          int mode,int goal,int revision,int status,Cart waiting,Cart delivery,BlockPos depot,StatusNote supply,
                          List<Works.Kind> suggested,List<Completion> recent,List<Escort> escorts,BlockPos barracks){
        public static final Summary EMPTY=new Summary(Treasury.EMPTY,false,false,false,0,0,0,0,0,0,
            Cart.EMPTY,Cart.EMPTY,BlockPos.ZERO,StatusNote.EMPTY,List.of(),List.of(),List.of(),BlockPos.ZERO);
        public Summary {
            require(petitions>=0&&wars>=0&&mode>=0&&mode<=Stewardship.ALWAYS&&goal>=0&&goal<=Stewardship.EXPAND&&
                revision>=0&&status>=0&&status<=Stewardship.ATTENDANT);
            require(suggested.size()<=3&&suggested.stream().noneMatch(Works.Kind::town)&&recent.size()<=3);
            require(escorts.size()<=3);
            suggested=List.copyOf(suggested);recent=List.copyOf(recent);escorts=List.copyOf(escorts);
        }
        private static List<Completion> completed(Frontier f,ServerPlayer p){
            var recent=new ArrayList<Completion>();
            var orders=f.buildings.book.orders;
            for(int i=orders.size()-1;i>=0&&recent.size()<3;i--){
                var o=orders.get(i);
                if(o.phase!=Works.Phase.OPEN||o.tampered||!f.buildings.authority(o)||
                    !f.buildings.plots.usable(o))continue;
                var counter=ShopGuide.project(f.watch,p,o);
                recent.add(new Completion(o.id,o.kind,o.plan().stand,counter!=null&&counter.available()&&counter.stock().offers(null)));
            }
            return recent;
        }
        static Summary tally(Frontier f,ServerPlayer p){
            var m=f.sim;var r=m.realms[0];int capital=m.capital(0);
            var farm=r.outfarm;var s=m.steward;
            int urgent=0,wars=0;
            boolean alarm=f.alarms.active(capital);
            for(var town:m.towns)if(town.occupier==0&&town.stage>=1){
                if(CourtPost.hearing(m,town))urgent++;
                if(f.alarms.active(Justice.FRONTIER+town.id))alarm=true;
            }
            for(var w:m.wars)if(w.attacker==0||w.defender==0)wars++;
            boolean frozen=f.deposits.stopped()||r.warehouse.inherited;
            var needs=f.manager.needs(0,false).stream().map(Steward::kindFor).distinct().filter(k->
                f.buildings.book.orders.stream().noneMatch(o->o.site==0&&o.active()&&o.kind==k)).limit(3).toList();
            var supply=Granary.supplyPreview(f,p,null);
            var waiting=farm.awaitingLive(r,m.turn)&&!frozen&&!f.deposits.held(farm.receivingBay)?
                new Cart(farm.journey,farm.arrival,farm.foodAboard,farm.woodAboard,farm.rockAboard,BlockPos.of(farm.receivingBay),farm.district):Cart.EMPTY;
            var last=farm.receipt;
            var delivered=last==null?Cart.EMPTY:new Cart(last.trip(),last.turn(),last.bread(),last.wood(),last.stone(),BlockPos.of(last.bay()),farm.district);
            return new Summary(Treasury.tally(f,p),m.charter,frozen,alarm,urgent,wars,s.mode,s.goal,s.revision,s.status,
                waiting,delivered,supply.depot(),supply.note(),needs,completed(f,p),f.military.escorts(p),f.military.barracks(p));
        }
        void write(FriendlyByteBuf b){
            accounts.write(b);b.writeBoolean(charter).writeBoolean(frozen).writeBoolean(alarm);
            b.writeInt(petitions).writeInt(wars).writeByte(mode).writeByte(goal).writeInt(revision).writeByte(status);
            waiting.write(b);delivery.write(b);b.writeBlockPos(depot);
            b.writeEnum(supply.code()).writeInt(supply.a()).writeInt(supply.b()).writeByte(suggested.size());
            for(var kind:suggested)b.writeEnum(kind);
            b.writeByte(recent.size());
            for(var o:recent){b.writeInt(o.order);b.writeEnum(o.kind);b.writeBlockPos(o.where).writeBoolean(o.trading);}
            b.writeBlockPos(barracks).writeByte(escorts.size());
            for(var g:escorts){b.writeUtf(g.name,64).writeBlockPos(g.where).writeByte(g.distance);b.writeEnum(g.status);}
        }
        static Summary read(FriendlyByteBuf b){
            var accounts=Treasury.read(b);boolean charter=flag(b),frozen=flag(b),alarm=flag(b);
            int petitions=b.readInt(),wars=b.readInt(),mode=b.readUnsignedByte(),goal=b.readUnsignedByte(),rev=b.readInt(),status=b.readUnsignedByte();
            var waiting=Cart.read(b);var delivery=Cart.read(b);var depot=b.readBlockPos();
            var supply=StatusNote.of(b.readEnum(StatusNote.Code.class),b.readInt(),b.readInt());
            int size=b.readUnsignedByte();require(size<=3);
            var types=new ArrayList<Works.Kind>();
            for(int i=0;i<size;i++)types.add(b.readEnum(Works.Kind.class));
            size=b.readUnsignedByte();require(size<=3);
            var completed=new ArrayList<Completion>();
            for(int i=0;i<size;i++)completed.add(new Completion(b.readInt(),b.readEnum(Works.Kind.class),b.readBlockPos(),flag(b)));
            var barracks=b.readBlockPos();size=b.readUnsignedByte();require(size<=3);
            var escorts=new ArrayList<Escort>(size);
            for(int i=0;i<size;i++)escorts.add(new Escort(b.readUtf(64),b.readBlockPos(),b.readUnsignedByte(),b.readEnum(Army.State.class)));
            return new Summary(accounts,charter,frozen,alarm,petitions,wars,mode,goal,rev,status,waiting,delivery,depot,
                supply,types,completed,escorts,barracks);
        }
    }
    private static boolean flag(FriendlyByteBuf b){int n=b.readUnsignedByte();require(n<=1);return n!=0;}
    public record Page(long id,boolean allowed,int total,int active,int blocked,int grain,int wood,int stone,int residents,int young,Flow flow,Summary summary,List<Row> rows){
        public Page {
            require(id!=0&&total>=0&&total<=24576&&active>=0&&active<=256&&blocked>=0&&blocked<=active&&
                grain>=0&&stone>=0&&wood>=0&&residents>=0&&residents<=65535&&young>=0&&young<=residents&&rows.size()<=SIZE);
            require(allowed||Flow.EMPTY.equals(flow)&&Summary.EMPTY.equals(summary)&&grain==0&&wood==0&&stone==0&&active==0&&residents==0);
            rows=List.copyOf(rows);
        }
        void write(FriendlyByteBuf b){
            int start=Inspector.ENABLED?b.writerIndex():0;
            b.writeLong(id).writeBoolean(allowed).writeShort(total).writeShort(active).writeShort(blocked);
            b.writeShort(grain).writeShort(wood).writeShort(stone).writeShort(residents).writeShort(young);flow.write(b);
            b.writeBoolean(!Summary.EMPTY.equals(summary));if(!Summary.EMPTY.equals(summary))summary.write(b);
            b.writeByte(rows.size());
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
            var flow=Flow.read(b);var summary=flag(b)?Summary.read(b):Summary.EMPTY;
            int count=b.readUnsignedByte();require(count<=SIZE);
            var rows=new ArrayList<Row>();
            for(int i=0;i<count;i++)rows.add(new Row(b.readUtf(120),b.readUtf(56),b.readBlockPos(),b.readInt(),
                b.readUnsignedByte(),b.readUnsignedByte(),b.readInt(),b.readInt(),b.readInt(),b.readInt()));
            require(!b.isReadable());return new Page(id,allowed!=0,total,active,blocked,grain,wood,stone,residents,young,flow,summary,rows);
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
        if(v instanceof Human p&&p.crew())return p.crewKey();
        var profile=Scriptorium.profile(v);
        if(profile!=null)return "entity.minecraft.villager."+BuiltInRegistries.VILLAGER_PROFESSION.getKey(profile.getProfession()).getPath();
        return "dragonkingdoms.talk.resident";
    }
    private static List<LivingEntity> people(Court c,ServerPlayer p,Query q,boolean owner){
        var centre=owner?c.map.sites.get(q.site):null;
        if(centre!=null&&centre.house()!=0)return List.of();
        AABB area=centre==null?p.getBoundingBox().inflate(owner?112:32,40,owner?112:32):
            new AABB(centre.x()-308,c.world.getMinBuildHeight(),centre.z()-308,
                centre.x()+308,c.world.getMaxBuildHeight(),centre.z()+308);
        var list=c.world.getEntitiesOfClass(LivingEntity.class,area,v->{
            if(!(v instanceof Human h)||!h.isAlive()||h.person==null||!h.person.current(h.ticket)||
                q.group!=0&&group(v)!=q.group)return false;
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
            for(var person:c.watch.book.people.at(f.sim.capital(0))){
                if(!person.living()||person.source.startsWith("outfarm/"))continue;
                residents++;
                if(person.adult>c.time())young++;
            }
            for(var o:f.buildings.book.orders)if(o.active()){
                active++;if(o.blocked(f.world.getGameTime()))blocked++;
            }
            var r=f.sim.realms[0];
            grain=r.held(1);wood=r.held(2);stone=r.held(3);
            if(q.book==Book.PAYMENTS){
                var book=Commerce.existing(f.world);
                if(book!=null&&!book.failed)for(var d:book.network.docks.values()){
                    if(d.owner()!=0)continue;
                    if(total++<begin||rows.size()>=SIZE)continue;
                    var product=MarketGoods.BY_SLOT.get(d.slot());
                    var item=product==null?null:Delight.item(product);
                    String key=item==null||item==net.minecraft.world.item.Items.AIR?"":item.getDescriptionId();
                    rows.add(new Row("#"+d.id(),shortName(key,56),BlockPos.of(d.bay()),-1,0,0,
                        d.site(),d.units(),d.price(),d.slot()));
                }
            }else if(q.book==Book.RECEIPTS){
                var history=r.history();total=history.size();
                for(int i=begin;i<Math.min(total,begin+SIZE);i++)
                    rows.add(new Row(shortName(history.get(total-i-1),120),"",BlockPos.ZERO,-1,0,0,0,0,0,0));
            }else if(q.book==Book.STORES){
                var store=r.warehouse;total=store.bays.size();
                for(int i=begin;i<Math.min(total,begin+SIZE);i++){
                    var bay=store.bays.get(i);var pos=BlockPos.of(bay.at);
                    rows.add(new Row("","",pos,-1,0,bay.custody!=null||bay.locked()?3:bay.broken?1:!Watch.loaded(c.world,pos,0)?2:0,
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
        var flow=owner&&q.book!=Book.PEOPLE?Flow.tally(f,p):Flow.EMPTY;
        var summary=owner&&q.book!=Book.PEOPLE?Summary.tally(f,p):Summary.EMPTY;
        return new Page(q.id,owner,total,active,blocked,grain,wood,stone,residents,young,flow,summary,rows);
    }
    public enum DepotAct { RECEIVE, SUPPLY }
    public record DepotRequest(int menu,long token,DepotAct action){
        public DepotRequest{require(menu>=0&&token!=0&&action!=null);}
        void write(FriendlyByteBuf b){b.writeVarInt(menu);b.writeLong(token);b.writeEnum(action);}
        static DepotRequest read(FriendlyByteBuf b){
            var request=new DepotRequest(b.readVarInt(),b.readLong(),b.readEnum(DepotAct.class));
            require(!b.isReadable());return request;
        }
    }
    public static void request(DepotRequest request){BUS.sendToServer(request);}
    static void register(){
        BUS.registerMessage(2,DepotRequest.class,DepotRequest::write,DepotRequest::read,(q,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                if(net.getNetworkManager().isConnected()&&p.containerMenu instanceof Granary.Menu menu)
                    menu.authorize(p,q);
            });
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        BUS.registerMessage(0,Query.class,Query::write,Query::read,(q,ctx)->{
            var net=ctx.get();var p=net.getSender();
            if(p!=null)net.enqueueWork(()->{
                if(!net.getNetworkManager().isConnected())return;
                pending.put(p,q);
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
