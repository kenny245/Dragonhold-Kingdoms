package realm.kingdoms;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import static realm.kingdoms.ParleyWire.*;

/** Private handovers never open a shop shelf or a work consignment. Both
 * inventories are planned on copies. Publish the unique decision before
 * changing either side. A loaded receipt marker travels with each owner. */
final class PrivateTrade {
    private PrivateTrade(){}
    static final String MARK="DragonholdHandover";
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final int MAX=8*1024*1024;
    private static ServerLevel active;
    private static Journal journal;
    static void register(){
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,false,PlayerEvent.PlayerLoggedInEvent.class,e->{
            if(e.getEntity() instanceof ServerPlayer p)recover(p);
        });
        bus.addListener(EventPriority.NORMAL,false,ServerStoppedEvent.class,e->{
            if(active!=null&&active.getServer()==e.getServer()){active=null;journal=null;}
        });
    }
    private static Journal ledger(LivingEntity v){
        var world=v.getServer().overworld();
        if(active!=world){active=world;journal=new Journal(BookIO.directory(world).resolve("dragonkingdoms_handovers.dat"));}
        return journal;
    }
    static boolean recover(LivingEntity v){return ledger(v).recover(v);}
    private static Container inventory(LivingEntity v){return v instanceof ServerPlayer p?p.getInventory():Life.pack(v);}
    // Do not treat appearance, equipment, seed stores or consigned goods as
    // personal barter. An adult offers one spare snack, never their last one.
    private static boolean food(ItemStack s){
        return s.is(Items.BREAD)||s.is(Items.APPLE)||s.is(Items.COOKED_BEEF)||s.is(Items.BAKED_POTATO)
            ||s.is(Items.COOKED_CHICKEN)||s.is(Items.COOKED_PORKCHOP)||s.is(Items.COOKED_MUTTON)
            ||s.is(Items.COOKED_COD)||s.is(Items.COOKED_SALMON)||s.is(Items.COOKIE)||s.is(Items.PUMPKIN_PIE);
    }
    private static boolean plain(ItemStack s){
        return !s.isEmpty()&&!s.hasTag()&&s.getCount()<=s.getMaxStackSize()
            &&ItemStack.isSameItemSameTags(s,new ItemStack(s.getItem()));
    }
    static boolean gift(ItemStack s){
        return plain(s)&&(food(s)||s.is(Items.GOLDEN_APPLE)||s.is(Items.WHEAT_SEEDS)||s.is(Items.POPPY)||
            s.is(Items.DANDELION)||s.is(Items.EMERALD)||Mint.standard(s));
    }
    record Offer(Reply reply,Plan plan){}
    record Plan(Act act,int slot,int count,int given,int received,List<Tray.Edit> player,List<Tray.Edit> person,float health){
        boolean matches(ServerPlayer p,LivingEntity v){
            return before(p.getInventory(),player)&&before(inventory(v),person)&&(act!=Act.HEAL||v.getHealth()==health);
        }
    }
    static Offer offer(ServerPlayer p,LivingEntity v,Act act,int slot,int count){
        if(slot<0||slot>=Wallet.SIZE||count<1||count>64)return new Offer(Reply.CHANGED,null);
        var self=p.getInventory();var other=inventory(v);
        if(other==null)return new Offer(Reply.DECLINED,null);
        var item=self.getItem(slot);
        if(act==Act.HEAL&&(!item.is(Items.GOLDEN_APPLE)||!plain(item)||v.getHealth()>=v.getMaxHealth()))return new Offer(Reply.NO_MEDICINE,null);
        if(act==Act.REWARD&&!Mint.standard(item))return new Offer(Reply.NO_COIN,null);
        if(!gift(item)||item.getCount()<count)return new Offer(Reply.DECLINED,null);
        if(act==Act.HEAL)count=1;
        var mine=copy(self,Wallet.SIZE);var theirs=copy(other,other.getContainerSize());
        var parcel=mine[slot].split(count);int received=0;
        if(act==Act.SWAP){
            if(v.isBaby()||!food(item))return new Offer(Reply.NO_OFFER,null);
            ItemStack answer=ItemStack.EMPTY;
            for(var s:theirs)if(plain(s)&&food(s)&&s.getCount()>1&&!s.is(item.getItem())){
                answer=s.split(1);break;
            }
            if(answer.isEmpty())return new Offer(Reply.NO_OFFER,null);
            received=Item.getId(answer.getItem());
            if(!put(mine,answer))return new Offer(Reply.FULL,null);
        }
        if(act!=Act.HEAL&&!put(theirs,parcel))return new Offer(Reply.FULL,null);
        return new Offer(Reply.valueOf(act.name()),new Plan(act,slot,count,Item.getId(item.getItem()),received,
            edits(self,mine),edits(other,theirs),v.getHealth()));
    }
    static long commit(ServerPlayer p,LivingEntity v,Plan plan){
        if(!plan.matches(p,v))return 0;
        float health=0;
        if(plan.act==Act.HEAL){
            float delta=net.minecraftforge.event.ForgeEventFactory.onLivingHeal(v,6);
            if(!Float.isFinite(delta)||delta<=0||!plan.matches(p,v)||!v.isAlive())return -1;
            health=Math.min(v.getMaxHealth(),v.getHealth()+delta);
        }
        return ledger(p).commit(p,v,plan,health);
    }
    private static ItemStack[] copy(Container bag,int size){
        var result=new ItemStack[size];
        for(int i=0;i<size;i++)result[i]=bag.getItem(i).copy();
        return result;
    }
    private static boolean put(ItemStack[] items,ItemStack parcel){
        for(var s:items)if(!s.isEmpty()&&ItemStack.isSameItemSameTags(s,parcel)&&s.getCount()<s.getMaxStackSize()){
            int n=Math.min(parcel.getCount(),s.getMaxStackSize()-s.getCount());s.grow(n);parcel.shrink(n);
            if(parcel.isEmpty())return true;
        }
        for(int i=0;i<items.length;i++)if(items[i].isEmpty()){items[i]=parcel;return true;}
        return false;
    }
    private static CompoundTag data(ItemStack s){return (s.isEmpty()?ItemStack.EMPTY:s).save(new CompoundTag());}
    private static List<Tray.Edit> edits(Container bag,ItemStack[] items){
        var result=new ArrayList<Tray.Edit>();
        for(int i=0;i<items.length;i++)if(!ItemStack.matches(bag.getItem(i),items[i]))
            result.add(new Tray.Edit(i,data(bag.getItem(i)),data(items[i])));
        return List.copyOf(result);
    }
    private static boolean before(Container bag,List<Tray.Edit> edits){
        if(bag==null)return false;
        for(var e:edits)if(e.slot()>=bag.getContainerSize()||!data(bag.getItem(e.slot())).equals(e.before()))return false;
        return true;
    }
    private static CompoundTag stamps(LivingEntity v){
        var n=v.getPersistentData();
        if(!(v instanceof Player))return n;
        return n.getCompound(Player.PERSISTED_NBT_TAG);
    }
    static long remembered(LivingEntity v,ServerPlayer p){
        var n=stamps(v).getCompound(MARK);
        return n.hasUUID("From")&&n.getUUID("From").equals(p.getUUID())?n.getLong("Gift"):0;
    }
    static final class Journal {
        private final Path path;
        private final List<CompoundTag> receipts=new ArrayList<>();
        private final Map<UUID,Long> durable=new HashMap<>();
        private final Set<UUID> disputed=new HashSet<>();
        private final Set<UUID> recipients=new HashSet<>();
        private long next;
        private UUID world=UUID.randomUUID();
        private boolean failed,stored;
        Journal(Path path){
            this.path=path;
            if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS))return;
            stored=true;
            try{
                if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>MAX)throw new IOException("Invalid handover file");
                var data=decode(Files.readAllBytes(path));
                world=data.getUUID("World");next=data.getLong("Sequence");
                long last=0;
                for(var row:BookIO.list(data,"Receipts",Tag.TAG_COMPOUND)){
                    var r=(CompoundTag)row;long id=r.getLong("Id");
                    if(id<=last||id>next||!r.hasUUID("Player")||!r.hasUUID("Person")||
                       r.getUUID("Player").equals(r.getUUID("Person")))throw new IOException("Invalid handover identity");
                    BookIO.require(r,Tag.TAG_LONG,"At","PlayerPrevious","PersonPrevious");
                    Act act=Act.valueOf(r.getString("Act"));
                    if(act!=Act.GIFT&&act!=Act.SWAP&&act!=Act.REWARD&&act!=Act.HEAL)
                        throw new IOException("Unknown handover action");
                    if(read(r,"Player").isEmpty()||read(r,"Person").isEmpty()!=(act==Act.HEAL))throw new IOException("Invalid handover pair");
                    receipts.add(r);recipients.add(r.getUUID("Person"));last=id;
                }
                if(next<0||next==Long.MAX_VALUE||receipts.size()>2048||last!=next)throw new IOException("Invalid handover sequence");
            }catch(Exception bad){disabled(bad);}
        }
        private void disabled(Exception bad){
            failed=true;LOG.error("Private handovers isolated. Keep the original {}",path,bad);
        }
        private static CompoundTag decode(byte[] bytes)throws IOException{
            if(bytes.length<=4||bytes.length>MAX)throw new IOException("Bad handover size");
            var crc=new CRC32();crc.update(bytes,0,bytes.length-4);
            var in=new DataInputStream(new ByteArrayInputStream(bytes));
            var n=NbtIo.read(in,new NbtAccounter(MAX*4L));
            if(in.readInt()!=(int)crc.getValue()||in.available()!=0||n.getInt("Edition")!=1||!n.hasUUID("World"))
                throw new IOException("Unknown or damaged handover ledger");
            BookIO.require(n,Tag.TAG_LONG,"Sequence");return n;
        }
        private boolean save(){
            try{
                var tag=new CompoundTag();tag.putInt("Edition",1);tag.putUUID("World",world);tag.putLong("Sequence",next);
                var list=new ListTag();list.addAll(receipts);tag.put("Receipts",list);
                var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);NbtIo.write(tag,out);
                var crc=new CRC32();crc.update(bytes.toByteArray());out.writeInt((int)crc.getValue());
                if(!tag.equals(decode(bytes.toByteArray())))throw new IOException("Handover did not round trip");
                if(stored?!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS):!Files.notExists(path,LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("Handover file replaced");
                Files.createDirectories(path.getParent());
                var temp=Files.createTempFile(path.getParent(),"dk-handover-",".pending");
                try{
                    try(var stream=FileChannel.open(temp,StandardOpenOption.WRITE)){
                        var buffer=ByteBuffer.wrap(bytes.toByteArray());
                        while(buffer.hasRemaining())stream.write(buffer);
                        stream.force(true);
                    }
                    TradeArchive.publish(temp,path);
                }finally{Files.deleteIfExists(temp);}
                stored=true;return true;
            }catch(Exception bad){disabled(bad);return false;}
        }
        private long marker(LivingEntity v){
            var data=stamps(v);
            if(!data.contains(MARK))return 0;
            var n=data.getCompound(MARK);
            if(!n.hasUUID("World")||!n.getUUID("World").equals(world)||n.getLong("Id")<=0)return -1;
            return n.getLong("Id");
        }
        private static List<Tray.Edit> read(CompoundTag r,String who){
            var edits=new ArrayList<Tray.Edit>();
            for(var row:BookIO.list(r,who+"Slots",Tag.TAG_COMPOUND)){
                var n=(CompoundTag)row;
                var e=new Tray.Edit(n.getInt("Slot"),n.getCompound("Before"),n.getCompound("After"));
                if(edits.size()>=Wallet.SIZE||edits.stream().anyMatch(s->s.slot()==e.slot()))throw new IllegalArgumentException("Duplicate edit");
                for(var tag:List.of(e.before(),e.after())){
                    var s=ItemStack.of(tag.copy());
                    if(!data(s).equals(tag)||!s.isEmpty()&&!gift(s))throw new IllegalArgumentException("Invalid private goods");
                }
                edits.add(e);
            }
            return edits;
        }
        private void add(CompoundTag r,String who,LivingEntity v,List<Tray.Edit> edits){
            r.putUUID(who,v.getUUID());r.putLong(who+"Previous",marker(v));
            var list=new ListTag();
            for(var e:edits){
                var tag=new CompoundTag();tag.putInt("Slot",e.slot());tag.put("Before",e.before());tag.put("After",e.after());list.add(tag);
            }
            r.put(who+"Slots",list);
        }
        private boolean isolate(LivingEntity v,long receipt){
            disputed.add(v.getUUID());
            LOG.error("Handover {} conflicts with actor {}. No replacement goods were issued. Preserve {}",receipt,v.getUUID(),path);
            return false;
        }
        boolean recover(LivingEntity v){
            if(failed||disputed.contains(v.getUUID()))return false;
            long stamp=marker(v);
            if(stamp<0||stamp>next)return isolate(v,stamp);
            if(stamp==0&&v instanceof Human&&!recipients.contains(v.getUUID()))return true;
            durable.putIfAbsent(v.getUUID(),stamp);
            var who=v instanceof ServerPlayer?"Player":"Person";
            for(var r:receipts)if(v.getUUID().equals(r.getUUID(who))){
                if(r.getLong("Id")>stamp){
                    if(r.getLong(who+"Previous")!=stamp||!apply(v,r))return isolate(v,r.getLong("Id"));
                    stamp=r.getLong("Id");
                }else if(v instanceof Human h)remember(h,r);
            }
            return true;
        }
        private static void remember(Human h,CompoundTag r){
            var kind=Act.valueOf(r.getString("Act"));
            if(kind==Act.SWAP)return;
            var c=Watch.court(h.getServer().overworld());
            if(c!=null)Life.handover(c.watch,h,r.getUUID("Player"),r.getLong("Id"),r.getLong("At"),kind==Act.HEAL);
        }
        private boolean apply(LivingEntity v,CompoundTag r){
            boolean player=v instanceof ServerPlayer;
            var edits=read(r,player?"Player":"Person");
            var bag=inventory(v);
            if(!before(bag,edits))return false;
            var act=Act.valueOf(r.getString("Act"));
            if(!player&&act==Act.HEAL){
                if(v.getHealth()!=r.getFloat("BeforeHealth"))return false;
                v.setHealth(r.getFloat("AfterHealth"));
            }
            for(var e:edits)bag.setItem(e.slot(),ItemStack.of(e.after().copy()));
            bag.setChanged();
            var n=stamps(v).getCompound(MARK);n.putUUID("World",world);n.putLong("Id",r.getLong("Id"));
            if(!player&&act!=Act.SWAP){
                n.putUUID("From",r.getUUID("Player"));n.putLong("Gift",r.getLong("Id"));
            }
            var data=stamps(v);data.put(MARK,n);
            if(player)v.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);
            if(v instanceof ServerPlayer p)p.inventoryMenu.broadcastChanges();
            else if(v instanceof Human h){
                remember(h,r);
                // A swap has no social credit, but must still checkpoint
                // its edited slots and receipt before the role disappears.
                var c=Watch.court(h.getServer().overworld());
                if(c!=null)Life.capture(c.watch,h);
            }
            return true;
        }
        long commit(ServerPlayer p,LivingEntity v,Plan plan,float health){
            if(!recover(p)||!recover(v)||!plan.matches(p,v))return 0;
            if(receipts.size()>=128)receipts.removeIf(r->r.getLong("Id")<=next-64&&
                durable.getOrDefault(r.getUUID("Player"),0L)>=r.getLong("Id")&&
                durable.getOrDefault(r.getUUID("Person"),0L)>=r.getLong("Id"));
            if(receipts.size()>=2048)return 0;
            var r=new CompoundTag();r.putLong("Id",++next);r.putString("Act",plan.act.name());
            r.putLong("At",v.level().getGameTime());
            add(r,"Player",p,plan.player);add(r,"Person",v,plan.person);
            if(plan.act==Act.HEAL){r.putFloat("BeforeHealth",plan.health);r.putFloat("AfterHealth",health);}
            // A just-mutated in-memory actor cannot prove that a save
            // already contains this handover. Pin the pre-commit stamp.
            durable.putIfAbsent(v.getUUID(),marker(v));
            receipts.add(r);recipients.add(v.getUUID());
            if(!save())return 0;
            if(!apply(p,r)||!apply(v,r)){isolate(p,next);isolate(v,next);return 0;}
            return next;
        }
    }
}
