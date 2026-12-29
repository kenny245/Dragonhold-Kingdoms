package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import static realm.kingdoms.Warehouse.*;

/** Persistent custody and work-in-progress, transient path and standing claims.
 * All transfers share the frontier save with the source and receiving bins. */
final class Harvest {
    int edition=2;
    final Cropland land=new Cropland();
    Map<String,Integer> quarried=new HashMap<>(),empty=new HashMap<>();
    // One unsold lot per selling post. The trade archive has its own commit
    // boundary, so a parcel remains unspendable until the source save is proven.
    static final class Parcel {
        long id;
        int site,units,house;
        UUID keeper;
    }
    List<Parcel> stalls=new ArrayList<>();
    transient long durable;
    Map<UUID,Load> carriers=new HashMap<>();
    long next=1;
    transient final Fields fields=new Fields();
    private record Oven(long ticket,long until){}
    transient final Map<Long,Oven> ovens=new HashMap<>();
    static final int GATHER=0,UNLOAD=1,TAKE=2,BAKE=3,SOW=4;
    private static final int[] SEEDS={SEED,BEET_SEED,CARROT,POTATO};
    private static final String DISPLAY="DragonholdFreight";
    static final class Load {
        int site,house,step,work,cuts,baked;
        long ticket,source,station,target,plant,at;
        UUID carriedFor;
        final int[] goods=new int[GOODS];
        transient long blocked,avoid,lastProgress;
        transient final Map<Long,Long> impassable=new HashMap<>();
        void avoid(long pos,long now){
            avoid=pos;blocked=now+240;impassable.put(pos,blocked);
        }
        transient Vec3 last;
        void loaf(People.Person baker){
            goods[WHEAT]-=3;goods[BREAD]++;baked++;work=0;
            if(baker!=null)baker.practice();
        }
        int amount(){
            int total=0;for(int count:goods)total+=count;
            return total;
        }
        int first(){for(int i:BAYS)if(goods[i]>0)return i;return 0;}
        void aim(BlockPos to){target=to.asLong();last=null;work=0;}
        String note(Human v){return "#"+ticket+" "+v.getName().getString();}
        void reset(){
            step=GATHER;target=source=station=plant=0;last=null;
            cuts=work=baked=0;
        }
    }
    static Harvest read(byte[] bytes){
        var raw=BookIO.json(bytes,1,2,"carriers","quarried","empty","next","stalls");
        if(raw.get("edition").getAsInt()==2){
            var land=BookIO.object(raw.get("land"),"hands","pages","refused","turn");
            for(var page:land.getAsJsonObject("pages").entrySet())
                BookIO.object(page.getValue(),"x","z","y","site","house","road","doors","squares",
                    "crop","before","age","season","since");
        }else if(raw.has("land"))throw new IllegalStateException("Unversioned fields");
        for(var e:raw.getAsJsonObject("carriers").entrySet())
            BookIO.object(e.getValue(),"ticket","site","house","step","goods","work","cuts","baked","source","station","target","plant");
        var book=BookIO.JSON.fromJson(raw,Harvest.class);
        book.land.validate();
        book.edition=2;
        if(book.next<=0||book.carriers.size()>8192||book.quarried.size()>4096||book.empty.size()>65536)
            throw new IllegalStateException("Invalid production book");
        for(int n:book.quarried.values())if(n<1||n>8)throw new IllegalStateException("Unknown quarry reserve");
        for(int kind:book.empty.values())if(Fields.seed(kind)==0)throw new IllegalStateException("Unknown seed");
        for(var load:book.carriers.values()){
            if(load==null||load.site<0||load.site>Justice.LAST_SITE||load.house<0||load.house>7||load.step<0||load.step>SOW||
                load.ticket<=0||load.ticket>=book.next||load.goods.length!=GOODS||load.goods[0]!=0||load.goods[4]!=0)
                throw new IllegalStateException("Unknown production task");
            for(int n:load.goods)if(n<0||n>64)throw new IllegalStateException("Invalid cargo");
        }
        var sites=new HashSet<UUID>();
        for(var p:book.stalls)if(p.id<=0||p.id>=book.next||p.site<0||p.site>Justice.LAST_SITE||!sites.add(p.keeper)||p.keeper==null||
            p.house<0||p.house>=8||p.units<1||p.units>64)throw new IllegalStateException("Invalid bakery shipment");
        book.durable=book.next-1;
        return book;
    }
    boolean delivering(long pos){
        for(var l:carriers.values())if(pos==l.target||pos==l.station||pos==l.source)return true;
        return false;
    }
    void died(Frontier f,LivingEntity v){
        Provision.abandon(f,v);
        if(land.hands.remove(v.getUUID())!=null)f.ledger.setDirty();
        var load=carriers.remove(v.getUUID());
        if(load==null)return;
        for(int i:BAYS)if(load.goods[i]>0)Block.popResource(f.world,v.blockPosition(),new ItemStack(Granary.item(i),load.goods[i]));
        var owner=Provision.owner(f,load.site);
        if(owner!=null)owner.record("#"+load.ticket+" 遗货 "+v.blockPosition().toShortString()+" 共 "+load.amount());
        f.changed();
    }
    void tick(Frontier f){
        if(f.watch.marked)fields.crown();
        for(var t:f.sim.towns)if(t.made>=2&&!t.fallen())fields.charter(f,t);
        land.recover(f);
        fields.survey(f,64);
        if(f.world.getGameTime()%100==0)ovens.values().removeIf(o->o.until<=f.world.getGameTime());
        if(!stalls.isEmpty()&&f.world.getGameTime()%20==0)dispatch(f);
    }
    private void dispatch(Frontier f){
        var book=Commerce.market(f.world).book;
        if(book.failed||book.prepared!=null)return;
        for(var it=stalls.iterator();it.hasNext();){
            var p=it.next();
            if(p.id>durable)continue;
            var dest=book.stock.destination(p.keeper);
            var shop=book.stock.traders.get(dest);
            if(shop==null||shop.received>p.id||shop.received==p.id&&shop.lastBread!=p.units)continue;
            if(shop.received<p.id){
                if(shop.room("bread")<p.units)continue;
                if(book.stock.supply(dest,"bread",p.units)!=p.units)continue;
                shop.received=p.id;shop.lastBread=p.units;
                if(!book.saveOrders())return;
            }
            it.remove();f.changed();
        }
    }
    private void restock(Granary.Address a,Load l,UUID keeper,Human here,int delivered,String note){
        if(delivered<1||l.carriedFor!=null||l.baked==0||a.bay().site!=l.site||a.owner().grain<=1||
                (here!=null?role(here):land.hands.getOrDefault(keeper,0))!=BREAD||
                stalls.stream().anyMatch(p->p.keeper.equals(keeper)))return;
        var book=Commerce.market(a.f().world).book;
        // A distant delivery can never create a licence or a founding balance.
        if(here!=null&&!book.admit(keeper,Life.shop(here),l.site,0,l.house,Goods.FARMER))return;
        var shop=book.stock.traders.get(keeper);
        if(book.failed||shop==null||shop.site!=l.site||shop.count("bread")>=9)return;
        int free=a.store().available(a.owner(),a.bay(),BREAD);
        int n=Math.min(free-1,delivered); // Leave a meal for the household.
        if(n<1)return;
        var parcel=new Parcel();
        parcel.id=next++;parcel.keeper=keeper;parcel.site=l.site;parcel.house=l.house;
        parcel.units=a.store().take(a.owner(),a.bay(),BREAD,n,note+" 交铺 #"+parcel.id,false);
        stalls.add(parcel);
    }
    static TownWork lease(Frontier f,int site){
        var town=site<Justice.FRONTIER?null:f.sim.town(site-Justice.FRONTIER);
        return town!=null&&town.surveyed?town.work:null;
    }
    static boolean mayProduce(Frontier f,int site){
        if(site<Justice.FRONTIER)return true;
        var town=f.sim.town(site-Justice.FRONTIER);
        return town!=null&&!town.work.summary(f.sim.turn)&&!f.watch.court.stopped(town)&&
            !f.watch.court.response.sealed(site)&&!town.fallen()&&f.sim.contest(town.id)==null;
    }
    static int room(Frontier f,int site,int item){
        var work=lease(f,site);
        return work==null?Integer.MAX_VALUE:work.room(f.sim.turn,item);
    }
    static void produced(Frontier f,int site,int item,int units){
        var work=lease(f,site);
        if(work!=null)work.produced(f.sim.turn,item,units);
    }
    /** One delivery path for a live arrival and a checked off-screen journey. */
    int receive(Granary.Address a,Load l,UUID keeper,Human here){
        var f=a.f();var person=f.watch.book.people.get(keeper);
        String name=here!=null?here.getName().getString():person==null?"已登记货件":person.name;
        String note="#"+l.ticket+" "+name;
        int shipped=0;
        for(int id:BAYS)if(l.goods[id]>0){
            int n=a.store().put(a.owner(),a.bay(),id,l.goods[id],note+" 入仓 "+a.pos().toShortString());
            l.goods[id]-=n;shipped+=n;
            if(n>0&&id<=ROCK){
                f.watch.book.people.markets.computeIfAbsent(l.site,k->new Cooperative()).delivered(id,n);
                if(person!=null)person.account.delivered=Math.min(64,person.account.delivered+n);
                f.watch.book.setDirty();
            }
            if(person!=null&&id==WHEAT&&n>0&&l.cuts>0){
                person.account.delivered=Math.min(64,person.account.delivered+(n+2)/3);
                f.watch.book.setDirty();
            }
            if(id==BREAD)restock(a,l,keeper,here,n,note);
        }
        if(shipped>0){
            if(person!=null){
                long event=f.watch.book.people.next();
                person.body.pleased(event,80);
                person.memory.note(event,f.world.getGameTime(),Memories.Kind.WORK,null,true);
                f.watch.book.setDirty();
            }
            var r=f.sim.realms[l.house];
            if(l.cuts>0){r.harvest+=shipped;r.forage+=shipped;}
            f.changed();
        }
        if(l.amount()==0)carriers.remove(keeper);
        return shipped;
    }
    static void putDown(Human v){
        var data=v.getPersistentData();
        if(data.contains(DISPLAY)){
            if(v.getMainHandItem().is(Item.byId(data.getInt(DISPLAY))))v.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            data.remove(DISPLAY);
        }
        data.remove("DragonholdTask");
    }
    private static boolean show(Human v,Item item,String reason){
        var tag=v.getPersistentData();
        tag.putString("DragonholdTask",reason);
        var held=v.getMainHandItem();
        if(!held.isEmpty()&&(!tag.contains(DISPLAY)||!held.is(Item.byId(tag.getInt(DISPLAY)))))return true;
        if(item==null){
            if(tag.contains(DISPLAY)){v.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);tag.remove(DISPLAY);}
        }else if(!held.is(item)){
            tag.putInt(DISPLAY,Item.getId(item));
            v.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));
            v.setDropChance(EquipmentSlot.MAINHAND,0);
        }
        return true;
    }
    private static boolean carry(Human v,Load l,String reason){
        return show(v,l.first()==0?null:Granary.item(l.first()),reason);
    }
    static int role(Human v){
        var p=v.getVillagerData().getProfession();
        if(p==VillagerProfession.FARMER)return BREAD;
        if(p==VillagerProfession.FLETCHER)return WOOD;
        if(p==VillagerProfession.MASON||p==VillagerProfession.TOOLSMITH)return ROCK;
        if(p==VillagerProfession.BUTCHER)return WHEAT;
        return 0;
    }
    private static boolean approach(Frontier f,Human v,Load l,BlockPos pos){
        long now=f.world.getGameTime();
        if(Provision.arrived(f.world,v,pos)){
            v.getNavigation().stop();v.getLookControl().setLookAt(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
            l.last=null;return true;
        }
        if(l.last==null||l.last.distanceToSqr(v.position())>.16){l.last=v.position();l.lastProgress=now;}
        if(now-l.lastProgress>=100){
            l.avoid(pos.asLong(),now);l.last=null;l.target=0;
            var bed=f.ledger.harvest.fields.get(pos);
            if(bed!=null&&v.getUUID().equals(bed.assigned))f.ledger.harvest.fields.release(bed,l.blocked);
            if(l.step==TAKE||l.step==BAKE)l.step=l.amount()>0?UNLOAD:GATHER;
            carry(v,l,"道路受阻，改道或等待通行");v.getNavigation().stop();
        }else Provision.walk(f.world,v,pos);
        return false;
    }
    /** Choose a local pair, not the nearest distant employee. A blocked
     * bakery cannot conscript all the mills on the other side of the city. */
    private boolean bakery(Frontier f,Human v,Expanse.Stores owner,Load l){
        if(owner.room(BREAD)<1||room(f,l.site,BREAD)<1)return false;
        long now=f.world.getGameTime();
        int cost=Integer.MAX_VALUE;
        BlockPos source=null,oven=null;
        for(var bay:owner.warehouse.bays){
            if(bay.broken||bay.site!=l.site||bay.bins[WHEAT]<3||l.impassable.containsKey(bay.at))continue;
            var at=BlockPos.of(bay.at);
            double toStore=at.distSqr(v.blockPosition());
            if(toStore>40*40||!Watch.loaded(f.world,at,1)||!f.world.getBlockState(at).is(Mint.GRANARY.get())||
                f.watch.court.response.unsafe(at))continue;
            for(long key:owner.warehouse.mills){
                var work=BlockPos.of(key);
                var held=ovens.get(key);
                if(held!=null&&held.until>now||l.impassable.containsKey(key))continue;
                double leg=at.distSqr(work);
                if(leg>40*40||Math.abs(at.getY()-work.getY())>6)continue;
                int total=(int)(Math.sqrt(toStore)+Math.sqrt(leg));
                if(total>=cost||!Provision.bench(f.world,work)||f.watch.court.response.unsafe(work))continue;
                cost=total;source=at;oven=work;
            }
        }
        if(oven==null)return false;
        l.step=TAKE;l.aim(source);l.source=l.target;l.station=oven.asLong();
        ovens.put(l.station,new Oven(l.ticket,now+80));
        return true;
    }
    private boolean bake(Frontier f,Human v,Expanse.Stores owner,Load l){
        if(room(f,l.site,BREAD)<1){
            var held=ovens.get(l.station);
            if(held!=null&&held.ticket==l.ticket)ovens.remove(l.station);
            l.target=0;
            if(l.amount()==0)l.reset();
            return l.amount()>0?unload(f,v,owner,l):false;
        }
        var pos=BlockPos.of(l.target);
        long now=f.world.getGameTime();
        var held=ovens.get(l.station);
        if(held!=null&&held.ticket!=l.ticket&&held.until>now||!Provision.bench(f.world,BlockPos.of(l.station))){
            l.step=l.amount()==0?GATHER:UNLOAD;l.target=0;
            return carry(v,l,"加工台不可用，退回余料");
        }
        ovens.put(l.station,new Oven(l.ticket,now+80));
        if(l.step==TAKE){
            show(v,null,"去粮仓领小麦");
            var a=Granary.at(f,pos);
            if(a==null||a.owner()!=owner||a.store().available(owner,a.bay(),WHEAT)<3){ovens.remove(l.station);l.reset();return false;}
            if(!approach(f,v,l,pos))return true;
            int count=Math.min(4,a.store().available(owner,a.bay(),WHEAT)/3)*3;
            l.goods[WHEAT]+=a.store().take(owner,a.bay(),WHEAT,count,l.note(v)+" 领料",false);
            l.step=BAKE;l.aim(BlockPos.of(l.station));
            return carry(v,l,"送麦到加工台");
        }
        carry(v,l,"送麦到加工台");
        if(!approach(f,v,l,pos))return true;
        if(l.goods[WHEAT]<3){l.target=0;l.step=UNLOAD;return true;}
        show(v,Items.WHEAT,"和面烘焙");v.swing(InteractionHand.MAIN_HAND);
        if(++l.work<workTime(v,2))return true;
        l.loaf(v.person);
        produced(f,l.site,BREAD,1);
        owner.record(l.note(v)+" 烘焙 "+l.baked+" · 小麦 -3 面包 +1");
        if(l.goods[WHEAT]<3){l.target=0;l.step=UNLOAD;ovens.remove(l.station);}
        return carry(v,l,l.step==UNLOAD?"送面包去分餐":"继续烘焙");
    }
    private boolean unload(Frontier f,Human v,Expanse.Stores owner,Load l){
        l.step=UNLOAD;
        var a=l.target==0?null:Granary.at(f,BlockPos.of(l.target));
        if(a==null||a.owner()!=owner||!a.open()){
            a=null;
            for(int i:BAYS)if(l.goods[i]>0){
                a=Provision.closest(f,owner,v.blockPosition(),i,true,l.impassable::containsKey);
                if(a!=null)break;
            }
            if(a==null)return carry(v,l,"仓满或断路，保管 "+l.amount()+" 件待运");
            l.aim(a.pos());
        }
        carry(v,l,"运往公仓 "+a.pos().toShortString()+" · "+l.amount()+" 件");
        if(!approach(f,v,l,a.pos()))return true;
        int shipped=receive(a,l,v.getUUID(),v);
        if(shipped>0)v.swing(InteractionHand.MAIN_HAND);
        else l.avoid(a.bay().at,f.world.getGameTime());
        l.target=0;
        if(l.amount()==0)return show(v,null,"已交公仓 "+shipped+" 件");
        return carry(v,l,"已收 "+shipped+" 件，另送余货 "+l.amount()+" 件");
    }
    /** Only a recorded, genuinely empty furrow can call for seed. Empty
     * farmland provided by a player never enters this queue. */
    private boolean reseed(Frontier f,Human v,Expanse.Stores owner,Load l){
        if(empty.isEmpty())return false;
        int mask=0;
        for(var bay:owner.warehouse.bays)if(!bay.broken&&bay.site==l.site)
            for(int id:SEEDS)if(bay.bins[id]>0)mask|=1<<id;
        if(mask==0)return false;
        var b=fields.sow(f,l.site,v,mask);
        if(b==null)return false;
        var a=Provision.closest(f,owner,v.blockPosition(),Fields.seed(b.crop),false,l.impassable::containsKey);
        if(a==null||a.bay().site!=l.site){fields.release(b,f.world.getGameTime()+120);return false;}
        l.step=SOW;l.plant=b.at.asLong();l.source=a.bay().at;l.aim(a.pos());
        return true;
    }
    private boolean sow(Frontier f,Human v,Expanse.Stores owner,Load l){
        var pos=BlockPos.of(l.plant);
        var b=fields.get(pos);
        long now=f.world.getGameTime();
        if(b!=null&&b.site==l.site&&l.target!=0&&empty.getOrDefault(pos.toShortString(),0)==b.crop&&
                (b.assigned==null||v.getUUID().equals(b.assigned))){
            b.assigned=v.getUUID();b.until=now+120;
            int seed=Fields.seed(b.crop);
            if(l.goods[seed]==0){
                var a=Granary.at(f,BlockPos.of(l.source));
                if(a!=null&&a.owner()==owner&&a.bay().site==l.site&&a.open()&&a.store().available(owner,a.bay(),seed)>0){
                    show(v,null,"去公仓领种");
                    if(!approach(f,v,l,a.pos()))return true;
                    l.goods[seed]=a.store().take(owner,a.bay(),seed,1,l.note(v)+" 领种",false);
                    if(l.goods[seed]>0){l.aim(pos);return carry(v,l,"去补种幼苗");}
                }
            }else{
                carry(v,l,"去补种幼苗");
                if(!approach(f,v,l,pos))return true;
                if(Fields.plant(f,v,pos,l.goods)){
                    fields.release(b,now+20);carriers.remove(v.getUUID());
                    return show(v,null,"已补种幼苗");
                }
            }
            fields.release(b,now+160);
        }
        l.plant=l.target=0;
        if(l.amount()>0)return unload(f,v,owner,l);
        l.reset();return false;
    }
    private static int workTime(Human v,int base){
        return v.person!=null?v.person.workTime(base):base;
    }
    private boolean gather(Frontier f,Human v,Expanse.Stores owner,Load l,int job){
        long now=f.world.getGameTime();
        if(l.plant!=0){
            var at=BlockPos.of(l.plant);
            boolean planted=Fields.plant(f,v,at,l.goods);
            l.plant=0;l.target=0;
            return show(v,null,planted?"已补种幼苗":"缺种或受阻，留下补种需求");
        }
        if(l.amount()>0&&(l.cuts>=(job==BREAD?12:1)||l.amount()>=54||f.world.getDayTime()%24000>10700))
            return unload(f,v,owner,l);
        if(l.amount()==0&&l.target==0&&(job==WHEAT||job==BREAD)&&bakery(f,v,owner,l))
            return bake(f,v,owner,l);
        if(job==BREAD&&l.amount()==0&&l.target==0&&reseed(f,v,owner,l))return sow(f,v,owner,l);
        var b=l.target==0?null:fields.get(BlockPos.of(l.target));
        if(b!=null&&(b.assigned!=null&&!v.getUUID().equals(b.assigned)||b.ripe<0))b=null;
        if(b==null){
            if(job==WHEAT){show(v,null,"等候小麦送达");return false;}
            b=fields.assign(f,l.site,job,v);
            if(b==null){
                l.target=0;
                if(l.amount()>0)return unload(f,v,owner,l);
                show(v,null,job==BREAD?"巡田，等作物自然成熟":job==WOOD?"等待核准木料":"寻找可采石面");
                return false;
            }
            l.aim(b.at);
        }
        b.assigned=v.getUUID();b.until=now+120;
        Item tool=job==BREAD?Items.STONE_HOE:job==WOOD?Items.IRON_AXE:Items.IRON_PICKAXE;
        show(v,tool,job==BREAD?"去收"+LABEL[b.crop]:job==WOOD?"采伐许可木料":"前往矿道采石");
        if(!approach(f,v,l,b.at))return true;
        if(++l.work<workTime(v,job==BREAD?1:3)){
            v.swing(InteractionHand.MAIN_HAND);
            return show(v,tool,job==BREAD?"收获"+LABEL[b.crop]:job==WOOD?"采伐":"凿石");
        }
        if(!fields.harvest(f,b,v,l.goods)){
            fields.release(b,now+160);l.target=0;
            return show(v,null,"目标已变或未获许可，换一处");
        }
        l.target=0;l.cuts++;
        if(v.person!=null)v.person.practice();
        if(Fields.seed(b.crop)>0)l.plant=b.at.asLong();
        if(l.cuts==1)owner.record(l.note(v)+" "+LABEL[b.crop]+" 首采 "+b.at.toShortString());
        return carry(v,l,"已收 "+l.amount()+" 件");
    }
    // An actual hand-off at arm's reach. Keep the original ticket, destination
    // and all units together in one ledger. Nothing passes through a player bag.
    Human relay(Frontier f,Human sender){
        var load=carriers.get(sender.getUUID());
        long now=f.world.getGameTime();
        if(load==null||load.step!=UNLOAD||load.amount()==0||load.plant!=0||load.carriedFor!=null||
            sender.person.sentUntil>now||sender.guard()||!sender.resident()||sender.isBaby()||f.world.isNight())return null;
        var at=f.watch.court.map.home(sender);
        if(at==null||at.key()!=load.site||at.house()!=load.house||f.watch.court.response.unsafe(sender.blockPosition()))return null;
        var choices=f.world.getEntitiesOfClass(Human.class,sender.getBoundingBox().inflate(4),
            h->h!=sender&&h.resident()&&!h.guard()&&h.person!=null&&h.person.site==load.site&&Life.fit(h)&&
            h.day.visitor==null&&h.day.meeting==null&&h.day.inn==null&&
            h.person.sentUntil<=now&&h.person.dutyUntil<=now&&h.day.safeAfter<=now&&
            !h.person.body.hungry&&!h.person.body.tired&&h.day.action==Temper.Act.WALK&&
            !f.buildings.occupied(h.getUUID())&&!f.watch.court.response.unsafe(h.blockPosition())&&
            (h.person.family(sender.person)||h.person.memory.trusts(sender.person.id)||h.person.traits().care>=400)&&
            Court.sees(sender,h,4)&&Court.sees(h,sender,4));
        choices.sort(Comparator.comparingDouble(h->h.distanceToSqr(sender)));
        for(var h:choices){
            var previous=carriers.get(h.getUUID());
            if(previous!=null&&(previous.amount()!=0||previous.plant!=0||previous.step!=GATHER||previous.target!=0))continue;
            carriers.remove(sender.getUUID());
            load.carriedFor=sender.getUUID();
            load.impassable.clear();load.avoid=load.blocked=load.lastProgress=load.at=0;load.last=null;
            carriers.put(h.getUUID(),load);
            putDown(sender);carry(h,load,"接手运货 "+load.amount()+" 件");
            long event=f.watch.book.people.next();
            sender.person.memory.note(event,now,Memories.Kind.RELAY,h.getUUID(),true);
            h.person.memory.note(event,now,Memories.Kind.RELAY,sender.getUUID(),true);
            h.day.set(f.watch,h,Temper.Act.WORK,now);h.day.next=0;
            h.swing(InteractionHand.MAIN_HAND);sender.swing(InteractionHand.MAIN_HAND);
            var owner=Provision.owner(f,load.site);
            if(owner!=null)owner.record(load.note(sender)+" → "+h.person.name+" "+load.amount());
            f.watch.book.setDirty();f.changed();
            return h;
        }
        return null;
    }
    // Yield an unfinished walk only. A cut crop, a seed, a delivery and
    // a claim already transferred to another worker keep their own evidence.
    void releaseGather(Frontier f,Human v){
        var id=v.getUUID();var load=carriers.get(id);
        if(load==null||load.step!=GATHER||load.target==0||load.amount()!=0||load.plant!=0)return;
        var bed=fields.get(BlockPos.of(load.target));
        if(bed!=null&&id.equals(bed.assigned))fields.release(bed,0);
        load.reset();v.getNavigation().stop();putDown(v);f.ledger.setDirty();
    }
    boolean work(Frontier f,Human v,int site){
        var owner=Provision.owner(f,site);
        int job=role(v);
        var l=carriers.get(v.getUUID());
        if(owner==null||job==0&&(l==null||l.step!=UNLOAD)||v.isBaby()||v.isSleeping()||!v.isAlive()||v.isRemoved()||
                f.world.isNight()||f.watch.court.response.unsafe(v.blockPosition()))return false;
        boolean produce=mayProduce(f,site);
        if(!produce&&(l==null||l.amount()==0)){releaseGather(f,v);return false;}
        if(site>0&&site<Justice.FRONTIER)for(var place:f.watch.chart.sites)if(place.key()==site)fields.district(place,v.blockPosition());
        if(l==null){
            if(carriers.size()>=8192)return false;
            l=new Load();l.ticket=next++;l.site=site;l.house=f.watch.court.map.sites.get(site).house();
            carriers.put(v.getUUID(),l);
        }
        int house=f.watch.court.map.sites.get(site).house();
        if(l.site!=site||l.house!=house){
            if(l.amount()==0){carriers.remove(v.getUUID());return false;}
            var town=site>=Justice.FRONTIER?f.sim.town(site-Justice.FRONTIER):null;
            if(town==null||l.site!=site||town.occupier!=house||town.paint!=house||!f.sim.canCollect(town))
                return carry(v,l,"归属改变，等候移交");
            // The local store is the same building after a flag change.
            // Accept the old bag only after the new banner is actually up.
            owner.record(l.note(v)+" 移交 "+Expanse.flag(l.house)+" → "+Expanse.flag(house)+" 共 "+l.amount());
            l.house=house;l.reset();l.step=UNLOAD;
        }
        long now=f.world.getGameTime();
        if(now==l.at)return true;
        if(now>=l.blocked)l.avoid=0;
        if(!l.impassable.isEmpty())l.impassable.values().removeIf(until->until<=now);
        l.at=now;f.ledger.setDirty();
        if(!produce){
            // Existing crop bags still travel; a second watch cannot bake or reap in the background.
            if(l.plant!=0){
                Fields.plant(f,v,BlockPos.of(l.plant),l.goods);l.plant=0;
                if(l.amount()==0){carriers.remove(v.getUUID());return show(v,null,"已补种幼苗");}
            }
            if(l.step!=UNLOAD){
                var held=ovens.get(l.station);
                if(held!=null&&held.ticket==l.ticket)ovens.remove(l.station);
                l.target=0;
            }
            return unload(f,v,owner,l);
        }
        return switch(l.step){
            case UNLOAD->unload(f,v,owner,l);
            case TAKE,BAKE->bake(f,v,owner,l);
            case SOW->sow(f,v,owner,l);
            default->gather(f,v,owner,l,job);
        };
    }
}
