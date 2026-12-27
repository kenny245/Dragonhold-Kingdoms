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
    static void saved(ServerLevel world){
        if(active==world&&journal!=null&&!journal.failed)journal.saved(world);
    }
    static final class Journal {
        private final Path path;
        private final List<CompoundTag> receipts=new ArrayList<>();
        private final Map<UUID,Long> durable=new HashMap<>();
        private final Set<UUID> disputed=new HashSet<>();
        private long next;
        private UUID world=UUID.randomUUID();
        private boolean failed,stored;
        // Only the hot tail is rewritten on a normal handover. Older, still
        // unacknowledged decisions live in immutable pages named by the index.
        // A crash before publishing the index leaves the previous root valid.
        private record Page(UUID key,long last,Map<UUID,Long> heads,Map<UUID,Long> social){
            boolean settled(Map<UUID,Long> durable){
                for(var e:heads.entrySet())if(durable.getOrDefault(e.getKey(),0L)<e.getValue())return false;
                return true;
            }
        }
        private final List<Page> pages=new ArrayList<>();
        private final Map<UUID,Long> heads=new LinkedHashMap<>();
        private final Set<UUID> players=new HashSet<>();
        private final HandoverCheckpoint checkpoint=new HandoverCheckpoint();
        private void saved(ServerLevel level){
            checkpoint.collect(durable);
            if(!pages.isEmpty()||receipts.size()>=64)checkpoint.schedule(level,world,heads,durable,players);
        }
        private long openedAt;
        private Path page(UUID key){return path.resolveSibling(path.getFileName()+"."+key+".page");}
        private static CompoundTag load(Path file)throws IOException{
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>MAX)
                throw new IOException("Invalid handover file "+file.getFileName());
            return decode(Files.readAllBytes(file));
        }
        private ListTag rows(UUID key,long end)throws IOException{
            var tag=load(page(key));
            if(!world.equals(tag.getUUID("World"))||!key.equals(tag.getUUID("Key"))||
                    tag.getLong("Sequence")!=end||tag.getInt("Edition")!=2)
                throw new IOException("Mismatched handover page");
            return BookIO.list(tag,"Receipts",Tag.TAG_COMPOUND);
        }
        private void index(Map<UUID,Long> entries,CompoundTag r){
            players.add(r.getUUID("Player"));
            entries.put(r.getUUID("Player"),r.getLong("Id"));
            entries.put(r.getUUID("Person"),r.getLong("Id"));
        }
        private void credit(Map<UUID,Long> social,CompoundTag r){
            if(!r.getString("Act").equals("SWAP"))social.put(r.getUUID("Person"),r.getLong("Id"));
        }
        Journal(Path path){
            this.path=path;
            if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS))return;
            stored=true;
            try{
                var data=load(path);
                world=data.getUUID("World");openedAt=next=data.getLong("Sequence");
                if(next<0||next==Long.MAX_VALUE||data.contains("Key"))throw new IOException("Invalid handover sequence");
                long last=0;
                if(data.getInt("Edition")==2){
                    for(var item:BookIO.list(data,"Pages",Tag.TAG_COMPOUND)){
                        var ref=(CompoundTag)item;
                        var key=ref.getUUID("Key");long end=ref.getLong("Last");
                        var entries=new HashMap<UUID,Long>();var social=new HashMap<UUID,Long>();
                        var list=rows(key,end);
                        if(list.isEmpty()||list.size()>128)throw new IOException("Invalid handover page");
                        for(var row:list){
                            var r=(CompoundTag)row;
                            last=validate(r,last);index(entries,r);credit(social,r);
                        }
                        if(last!=end)throw new IOException("Invalid page end");
                        pages.add(new Page(key,end,entries,social));
                    }
                }
                for(var row:BookIO.list(data,"Receipts",Tag.TAG_COMPOUND)){
                    var r=(CompoundTag)row;
                    last=validate(r,last);receipts.add(r);
                }
                if(receipts.size()>2048||last!=next)throw new IOException("Invalid handover sequence");
            }catch(Exception bad){disabled(bad);}
        }
        private long validate(CompoundTag r,long last)throws IOException{
            long id=r.getLong("Id");
            if(id<=last||id>next||!r.hasUUID("Player")||!r.hasUUID("Person")||
                    r.getUUID("Player").equals(r.getUUID("Person")))throw new IOException("Invalid handover identity");
            BookIO.require(r,Tag.TAG_LONG,"At","PlayerPrevious","PersonPrevious");
            Act act=Act.valueOf(r.getString("Act"));
            if(act!=Act.GIFT&&act!=Act.SWAP&&act!=Act.REWARD&&act!=Act.HEAL)
                throw new IOException("Unknown handover action");
            if(read(r,"Player").isEmpty()||read(r,"Person").isEmpty()!=(act==Act.HEAL))throw new IOException("Invalid handover pair");
            index(heads,r);return id;
        }
        private void disabled(Exception bad){
            failed=true;LOG.error("Private handovers isolated. Keep the original {}",path,bad);
        }
        private static CompoundTag decode(byte[] bytes)throws IOException{
            if(bytes.length<=4||bytes.length>MAX)throw new IOException("Bad handover size");
            var crc=new CRC32();crc.update(bytes,0,bytes.length-4);
            var in=new DataInputStream(new ByteArrayInputStream(bytes));
            var n=NbtIo.read(in,new NbtAccounter(MAX*4L));
            if(in.readInt()!=(int)crc.getValue()||in.available()!=0||(n.getInt("Edition")!=1&&n.getInt("Edition")!=2)||!n.hasUUID("World"))
                throw new IOException("Unknown or damaged handover ledger");
            BookIO.require(n,Tag.TAG_LONG,"Sequence");return n;
        }
        private CompoundTag document(List<CompoundTag> items,long end){
            var tag=new CompoundTag();
            tag.putInt("Edition",2);tag.putUUID("World",world);tag.putLong("Sequence",end);
            var list=new ListTag();list.addAll(items);tag.put("Receipts",list);
            return tag;
        }
        private void publish(Path target,CompoundTag tag,boolean replace)throws IOException{
            var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);NbtIo.write(tag,out);
            var crc=new CRC32();crc.update(bytes.toByteArray());out.writeInt((int)crc.getValue());
            if(!tag.equals(decode(bytes.toByteArray())))throw new IOException("Handover did not round trip");
            if(replace?!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS):!Files.notExists(target,LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Handover file replaced");
            Files.createDirectories(target.getParent());
            var temp=Files.createTempFile(target.getParent(),"dk-handover-",".pending");
            try{
                try(var stream=FileChannel.open(temp,StandardOpenOption.WRITE)){
                    var buffer=ByteBuffer.wrap(bytes.toByteArray());
                    while(buffer.hasRemaining())stream.write(buffer);
                    stream.force(true);
                }
                TradeArchive.publish(temp,target);
            }finally{Files.deleteIfExists(temp);}
        }
        private void seal()throws IOException{
            var chunk=receipts.subList(0,128);
            var key=UUID.randomUUID();
            long end=chunk.get(chunk.size()-1).getLong("Id");
            var tag=document(chunk,end);
            tag.putUUID("Key",key);
            publish(page(key),tag,false);
            var entries=new HashMap<UUID,Long>();
            var social=new HashMap<UUID,Long>();
            for(var row:chunk){index(entries,row);credit(social,row);}
            pages.add(new Page(key,end,entries,social));
            chunk.clear();
        }
        private boolean save(){
            var retired=new ArrayList<Page>();
            try{
                checkpoint.collect(durable);
                if(receipts.size()>=128){
                    receipts.removeIf(r->r.getLong("Id")<=next-64&&
                        durable.getOrDefault(r.getUUID("Player"),0L)>=r.getLong("Id")&&
                        durable.getOrDefault(r.getUUID("Person"),0L)>=r.getLong("Id"));
                    for(var p:pages)if(p.settled(durable))retired.add(p);
                    pages.removeAll(retired);
                }
                // Includes the first write to a full 1.3.2 ledger.
                while(receipts.size()>=192)seal();
                var root=document(receipts,next);
                var refs=new ListTag();
                for(var p:pages){
                    var ref=new CompoundTag();ref.putUUID("Key",p.key);ref.putLong("Last",p.last);refs.add(ref);
                }
                root.put("Pages",refs);
                publish(path,root,stored);stored=true;
            }catch(Exception bad){disabled(bad);return false;}
            // Only the published index can retire a page. A leftover file is
            // harmless and must never be discovered by directory enumeration.
            for(var p:retired)try{Files.deleteIfExists(page(p.key));}
            catch(IOException e){LOG.warn("Unused handover page retained {}",p.key,e);}
            return true;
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
            var id=v.getUUID();
            if(failed||disputed.contains(id))return false;
            long stamp=marker(v);
            if(stamp<0||stamp>next)return isolate(v,stamp);
            if(!heads.containsKey(id))return true;
            // A first read can only vouch for an ID predating this journal
            // instance. A subsequent in-memory receipt is never a disk proof.
            if(stamp<=openedAt)durable.putIfAbsent(id,stamp);
            String who=v instanceof ServerPlayer?"Player":"Person";
            try{
                for(var p:pages){
                    long end=p.heads.getOrDefault(id,0L);
                    if(end==0||end<=stamp&&(!(v instanceof Human h)||h.person==null||h.person.handover>=p.social.getOrDefault(id,0L)))continue;
                    for(var item:rows(p.key,p.last)){
                        stamp=replay(v,(CompoundTag)item,who,stamp);
                        if(stamp<0)return false;
                    }
                }
                for(var r:receipts){
                    stamp=replay(v,r,who,stamp);
                    if(stamp<0)return false;
                }
                return true;
            }catch(Exception bad){disabled(bad);return false;}
        }
        private long replay(LivingEntity v,CompoundTag r,String who,long stamp){
            if(!v.getUUID().equals(r.getUUID(who)))return stamp;
            long id=r.getLong("Id");
            if(id>stamp){
                if(r.getLong(who+"Previous")!=stamp||!apply(v,r)){isolate(v,id);return -1;}
                return id;
            }
            if(v instanceof Human h)remember(h,r);
            return stamp;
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
            if(next>=Long.MAX_VALUE-1)return 0;
            var r=new CompoundTag();r.putLong("Id",++next);r.putString("Act",plan.act.name());
            r.putLong("At",v.level().getGameTime());
            add(r,"Player",p,plan.player);add(r,"Person",v,plan.person);
            if(plan.act==Act.HEAL){r.putFloat("BeforeHealth",plan.health);r.putFloat("AfterHealth",health);}
            receipts.add(r);index(heads,r);
            if(!save())return 0;
            if(!apply(p,r)||!apply(v,r)){isolate(p,next);isolate(v,next);return 0;}
            return next;
        }
    }
}
