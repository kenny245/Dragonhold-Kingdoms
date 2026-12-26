package realm.kingdoms;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import static realm.kingdoms.Warehouse.*;

/** One public transfer, two independently saved participants. The small
 * journal is published before the server releases the click. Only exact,
 * unmodified slots can be replayed. No NBT from private items is recorded. */
final class DepotJournal {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final String MARK="DragonholdDepot";
    private static final int HAND=37;
    private final Frontier f;
    private final Path file;
    private final Set<UUID> disputed=new HashSet<>();
    private final Map<Long,Long> heldBays=new HashMap<>();
    private final Map<UUID,Long> heads=new HashMap<>(),confirmed=new HashMap<>();
    private final ListTag slips=new ListTag();
    // One unfinished gesture per online player, across all their public menus.
    // A durable slip owns its own copy even after the player leaves this world.
    private final Map<UUID,ListTag> gestures=new HashMap<>();
    private long serial;
    private boolean failed;

    DepotJournal(Frontier f){
        this.f=f;file=BookIO.directory(f.world).resolve("dragonkingdoms_depot.dat");
        try{
            if(Files.notExists(file)){
                if(f.ledger.transferred!=0)throw new IOException("Missing depot journal");
                return;
            }
            BookIO.checkEnvelope(file);
            var data=NbtIo.readCompressed(file.toFile());
            if(data.getInt("Edition")!=1||!data.hasUUID("World")||!data.getUUID("World").equals(f.ledger.workforce))
                throw new IOException("Unknown depot journal");
            serial=data.getLong("Next");
            if(serial<0||serial==Long.MAX_VALUE||serial<f.ledger.transferred)throw new IOException("Lost depot receipt");
            for(var value:BookIO.list(data,"Confirmed",Tag.TAG_COMPOUND)){
                var c=(CompoundTag)value;
                var uuid=c.getUUID("Player");long id=c.getLong("Id");
                if(id<=0||id>f.ledger.transferred||confirmed.put(uuid,id)!=null)throw new IOException("Bad depot acknowledgement");
                heads.put(uuid,id);
            }
            long previous=0;
            for(var value:BookIO.list(data,"Slips",Tag.TAG_COMPOUND)){
                var r=(CompoundTag)value;
                long id=r.getLong("Id");
                int kind=r.getInt("Kind"),delta=r.getInt("Delta");
                if(id<=previous||id>serial||!Granary.known(kind)||delta==0||Math.abs((long)delta)>capacity(kind)
                    ||!r.hasUUID("Actor")||r.getIntArray("Before").length!=HAND+1||r.getIntArray("After").length!=HAND+1)
                    throw new IOException("Invalid depot receipt");
                if(!balanced(r.getIntArray("Before"),r.getIntArray("After"),kind,delta))
                    throw new IOException("Unbalanced warehouse change");
                var actor=r.getUUID("Actor");
                if(heads.getOrDefault(actor,0L)!=r.getLong("Prior"))throw new IOException("Missing depot link");
                heads.put(actor,id);slips.add(r);previous=id;
            }
            int held=0;
            for(var value:slips){
                var r=(CompoundTag)value;
                long id=r.getLong("Id"),bay=r.getLong("Bay");
                UUID who=r.getUUID("Actor");
                if(id<=f.ledger.transferred){
                    if(!f.ledger.depotHolds.contains(id))continue;
                }else{
                    if(id!=f.ledger.transferred+1)throw new IOException("Missing warehouse change");
                    var a=Granary.at(f,BlockPos.of(bay));
                    if(a!=null&&!heldBays.containsKey(bay)&&!disputed.contains(who)&&accept(a,r))continue;
                    f.ledger.transferred=id;
                }
                isolate(r);held++;
            }
            if(held!=f.ledger.depotHolds.size())throw new IOException("Unresolved receipt missing");
            if(f.ledger.transferred!=serial)throw new IOException("Missing warehouse change");
        }catch(Exception bad){stop(bad);}
    }
    private void stop(Exception bad){
        failed=true;
        LOG.error("Public transfers paused to preserve {}. Restore the matching save before retrying.",file,bad);
    }
    /** A new world (and the first session after an upgrade) may have no
     * durable warehouse identity yet. Anchor that first click once. */
    private boolean anchor(){
        var ledger=f.ledger;
        var shipments=ledger.harvest.durable;
        var receipts=new HashMap<>(ledger.confirmed);
        try{
            Files.createDirectories(file.getParent());
            var tmp=Files.createTempFile(file.getParent(),"dk-opening-",".pending");
            try{
                ledger.setDirty();ledger.save(tmp.toFile());
                BookIO.checkEnvelope(tmp);
                var before=NbtIo.readCompressed(tmp.toFile()).getCompound("data");
                if(!before.equals(ledger.save(new CompoundTag())))throw new IOException("Incomplete depot opening");
                TradeArchive.publish(tmp,file.resolveSibling(Ledger.KEY+".dat"));
                return true;
            }finally{Files.deleteIfExists(tmp);}
        }catch(Exception bad){
            ledger.harvest.durable=shipments;
            ledger.confirmed.clear();ledger.confirmed.putAll(receipts);
            ledger.setDirty();stop(bad);return false;
        }
    }
    private boolean publish(){
        try{
            var n=new CompoundTag();n.putInt("Edition",1);n.putUUID("World",f.ledger.workforce);
            n.putLong("Next",serial);n.put("Slips",slips);
            var checkpoints=new ListTag();
            confirmed.forEach((uuid,id)->{
                var c=new CompoundTag();c.putUUID("Player",uuid);c.putLong("Id",id);checkpoints.add(c);
            });
            n.put("Confirmed",checkpoints);
            Files.createDirectories(file.getParent());
            var tmp=Files.createTempFile(file.getParent(),"dk-depot-",".pending");
            try{
                NbtIo.writeCompressed(n,tmp.toFile());
                try(var channel=java.nio.channels.FileChannel.open(tmp,StandardOpenOption.WRITE)){channel.force(true);}
                if(!n.equals(NbtIo.readCompressed(tmp.toFile())))throw new IOException("Unreadable depot journal");
                TradeArchive.publish(tmp,file);
            }finally{Files.deleteIfExists(tmp);}
            return true;
        }catch(Exception bad){stop(bad);return false;}
    }
    private boolean accept(Granary.Address a,CompoundTag r){
        int kind=r.getInt("Kind"),delta=r.getInt("Delta");
        // An unrelated delivery at another bay can change the national revision.
        // Only the local item and the commitments actually at risk are prerequisites.
        if(a.house()!=r.getInt("House")||a.bay().site!=r.getInt("Site")||
            a.count(kind)!=r.getInt("Stock")||delta>a.room(kind)||-delta>a.count(kind))return false;
        if(kind<=ROCK&&delta<0&&(a.owner().bound(a.bay().at,kind)!=r.getInt("Bound")||
            (a.owner().amount(kind)<-delta||r.getInt("Free")<-delta)&&a.owner().amount(kind)!=r.getInt("Free")))return false;
        String why="#"+r.getLong("Id")+" "+a.pos().toShortString()+" · "+r.getString("Name");
        int n=delta<0?a.store().take(a.owner(),a.bay(),kind,-delta,why,true):a.store().put(a.owner(),a.bay(),kind,delta,why);
        if(n!=Math.abs(delta))return false;
        f.ledger.transferred=r.getLong("Id");f.changed();
        return true;
    }
    private static int code(ItemStack item){
        if(item.isEmpty())return 0;
        int type=Granary.kind(item);
        return type==0||item.getCount()>64?-1:type*128+item.getCount();
    }
    private static ItemStack stack(int n){
        return n==0?ItemStack.EMPTY:new ItemStack(Granary.item(n/128),n%128);
    }
    private static int slot(int n){return n==36?40:n;} // the off hand, never armour
    static int[] snapshot(ServerPlayer p,ItemStack cursor){
        var a=new int[HAND+1];
        for(int i=0;i<HAND;i++)a[i]=code(p.getInventory().getItem(slot(i)));
        a[HAND]=code(cursor);
        return a;
    }
    static void restore(ServerPlayer p,int[] original,int[] values){
        for(int i=0;i<HAND;i++)if(original[i]!=values[i])
            p.getInventory().setItem(slot(i),stack(values[i]));
        p.getInventory().setChanged();
    }
    private long stamp(CompoundTag data){
        if(!data.contains(MARK))return 0;
        var tag=data.getCompound(MARK);
        return tag.hasUUID("World")&&f.ledger.workforce.equals(tag.getUUID("World"))?tag.getLong("Id"):-1;
    }
    private static CompoundTag data(ServerPlayer p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    private void mark(ServerPlayer p,long id,int cursor){
        if(id<0)return;
        var d=data(p);
        if(id==0&&cursor<=0){d.remove(MARK);return;}
        var tag=new CompoundTag();
        tag.putUUID("World",f.ledger.workforce);tag.putLong("Id",id);
        if(cursor>0)tag.putInt("Hand",cursor);
        d.put(MARK,tag);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,d);
    }
    void leave(UUID id){gestures.remove(id);}
    void moved(ServerPlayer p,int[] before,ItemStack cursor){
        var after=snapshot(p,cursor);
        if(!Arrays.equals(before,after)){
            var id=p.getUUID();
            if(balanced(before,after,0,0)){
                var moves=gestures.computeIfAbsent(id,key->new ListTag());
                if(!moves.isEmpty()&&!balanced(moves.getIntArray(0),before,0,0))moves.clear();
                if(moves.size()==16)moves.remove(1); // keep the last published layout
                moves.add(new IntArrayTag(before));
            }else leave(id);
        }
        mark(p,stamp(data(p)),after[HAND]);
    }
    private void isolate(CompoundTag slip){
        long id=slip.getLong("Id"),at=slip.getLong("Bay");
        disputed.add(slip.getUUID("Actor"));
        if(f.ledger.depotHolds.add(id))f.ledger.setDirty();
        if(heldBays.putIfAbsent(at,id)!=null)return;
        var a=Granary.at(f,BlockPos.of(at));
        if(a!=null){
            // Close exactly as on destruction (including dependent reservations),
            // retaining the contents here instead of spawning any item entity.
            a.store().isolate(a.owner(),a.bay(),id);
            f.ledger.setDirty();
        }
        LOG.error("Preserving disputed depot receipt #{} at {}",id,BlockPos.of(at));
    }
    long heldReceipt(BlockPos at){return heldBays.getOrDefault(at.asLong(),0L);}
    boolean stopped(){return failed;}
    boolean held(long at){return failed||heldBays.containsKey(at);}
    private boolean quarantine(ServerPlayer p){
        if(disputed.add(p.getUUID())){
            LOG.error("Unconfirmed player side of a depot receipt for {}. Preserved {}",p.getUUID(),file);
            long id=stamp(data(p));
            // An unresolved deposit may still be in the old player file.
            for(var value:slips){
                var slip=(CompoundTag)value;
                if(slip.getLong("Id")>id&&slip.getInt("Delta")>0&&p.getUUID().equals(slip.getUUID("Actor")))isolate(slip);
            }
        }
        return false;
    }
    boolean available(Granary.Address a){return heldReceipt(a.pos())==0;}
    boolean ready(ServerPlayer p){
        long id=stamp(data(p));
        return !failed&&!disputed.contains(p.getUUID())&&id>=0&&id<=serial&&heads.getOrDefault(p.getUUID(),0L)==id;
    }
    boolean recover(ServerPlayer p){
        if(failed||disputed.contains(p.getUUID()))return false;
        if(p.containerMenu instanceof Granary.Menu)return ready(p);
        long id=stamp(data(p));
        if(id<confirmed.getOrDefault(p.getUUID(),0L)||id>serial)return quarantine(p);
        var before=snapshot(p,ItemStack.EMPTY);
        var bag=before.clone();
        bag[HAND]=data(p).getCompound(MARK).getInt("Hand");
        if(!plain(bag[HAND]))return quarantine(p);
        if(bag[HAND]==0&&ready(p))return true;
        for(var value:slips){
            var r=(CompoundTag)value;
            if(!p.getUUID().equals(r.getUUID("Actor"))||r.getLong("Id")<=id)continue;
            if(r.getLong("Prior")!=id)return quarantine(p);
            int[] old=r.getIntArray("Before"),next=r.getIntArray("After");
            if(!settle(bag,old,next,r.getList("Moves",Tag.TAG_INT_ARRAY)))return quarantine(p);
            id=r.getLong("Id");
        }
        if(heads.getOrDefault(p.getUUID(),0L)!=id)return quarantine(p);
        // Vanilla does not include a menu cursor in player NBT. Return the
        // proven contents to real slots only if the entire stack fits.
        if(bag[HAND]>0){
            int type=bag[HAND]/128,left=bag[HAND]%128;
            for(int i=0;i<36&&left>0;i++)if(bag[i]==0||bag[i]/128==type){
                int n=Math.min(left,64-bag[i]%128);
                bag[i]=128*type+bag[i]%128+n;left-=n;
            }
            if(left!=0)return false;
        }
        restore(p,before,bag);mark(p,id,0);p.inventoryMenu.broadcastChanges();
        return true;
    }
    // Picking up a stack in one's inventory and then depositing it comprises
    // two clicks. Keep the intervening slot layouts until the next depot change.
    private static boolean plain(int value){
        int id=value/128,n=value%128;
        return value==0||Granary.known(id)&&n>0&&n<=64;
    }
    private static boolean balanced(int[] before,int[] after,int kind,int delta){
        int[] net=new int[SLOTS];
        net[kind]=delta;
        for(int i=0;i<=HAND;i++)if(before[i]!=after[i]){
            int a=before[i],b=after[i];
            if(!plain(a)||!plain(b))return false;
            net[a/128]-=a%128;net[b/128]+=b%128;
        }
        for(int n:net)if(n!=0)return false;
        return true;
    }
    private static boolean settle(int[] bag,int[] old,int[] next,ListTag moves){
        boolean[] affected=new boolean[HAND+1];
        for(int i=0;i<=HAND;i++)affected[i]=old[i]!=next[i];
        for(int j=0;j<moves.size();j++){
            int[] prior=moves.getIntArray(j);
            if(prior.length!=old.length||!balanced(prior,old,0,0))return false;
            for(int i=0;i<=HAND;i++)affected[i]|=old[i]!=prior[i];
        }
        for(int j=-1;j<moves.size();j++){
            int[] start=j<0?old:moves.getIntArray(j);
            boolean match=true;
            for(int i=0;i<=HAND;i++)if(affected[i]&&bag[i]!=start[i]){match=false;break;}
            if(!match)continue;
            for(int i=0;i<=HAND;i++)if(affected[i])bag[i]=next[i];
            return true;
        }
        return false;
    }
    boolean commit(Granary.Address a,ServerPlayer p,int kind,int delta,int[] before,int[] after){
        if(!ready(p)||!available(a)||!balanced(before,after,kind,delta)||delta>a.room(kind)||-delta>a.count(kind))return false;
        if(serial==0&&!anchor())return false;
        var r=new CompoundTag();r.putLong("Id",++serial);r.putLong("Prior",stamp(data(p)));r.putUUID("Actor",p.getUUID());
        r.putString("Name",p.getScoreboardName());r.putLong("Bay",a.bay().at);r.putInt("Site",a.bay().site);
        r.putInt("House",a.house());r.putInt("Stock",a.count(kind));
        r.putInt("Kind",kind);r.putInt("Delta",delta);r.putIntArray("Before",before);r.putIntArray("After",after);
        if(kind<=ROCK){
            r.putInt("Bound",a.owner().bound(a.bay().at,kind));r.putInt("Free",a.owner().amount(kind));
        }
        var moves=gestures.remove(p.getUUID());
        if(moves!=null&&balanced(moves.getIntArray(0),before,0,0))r.put("Moves",moves);
        slips.add(r);
        if(!publish())return false;
        if(!accept(a,r)){stop(new IOException("Warehouse changed during commit"));return false;}
        heads.put(p.getUUID(),serial);mark(p,serial,after[HAND]);
        return true;
    }
    /** Single-player uses level.dat, which can lag behind playerdata. Drop
     * only the part independently confirmed by both saved participants. */
    void saved(ServerPlayer p){
        if(failed||slips.isEmpty()||!heads.containsKey(p.getUUID())||disputed.contains(p.getUUID()))return;
        try{
            var root=p.getServer().getWorldPath(LevelResource.ROOT);
            boolean owner=Court.owner(p);
            var player=owner?root.resolve("level.dat"):root.resolve("playerdata").resolve(p.getUUID()+".dat");
            var ledger=file.resolveSibling(Ledger.KEY+".dat");
            if(!Files.isRegularFile(player)||!Files.isRegularFile(ledger))return;
            var n=NbtIo.readCompressed(player.toFile());
            if(owner)n=n.getCompound("Data").getCompound("Player");
            if(!n.hasUUID("UUID")||!n.getUUID("UUID").equals(p.getUUID()))return;
            long id=stamp(n.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG));
            if(id<=0)return;
            var world=NbtIo.readCompressed(ledger.toFile()).getCompound("data");
            if(!world.hasUUID("Workforce")||!world.getUUID("Workforce").equals(f.ledger.workforce))return;
            long limit=Math.min(id,world.getLong("Transferred"));
            long last=confirmed.getOrDefault(p.getUUID(),0L);
            for(var it=slips.iterator();it.hasNext();){
                var slip=(CompoundTag)it.next();
                if(slip.getLong("Id")<=limit&&slip.getUUID("Actor").equals(p.getUUID())){
                    last=slip.getLong("Id");it.remove();
                }
            }
            if(last>confirmed.getOrDefault(p.getUUID(),0L)){
                confirmed.put(p.getUUID(),last);publish();
            }
        }catch(IOException error){LOG.warn("Keeping depot receipts for the next save",error);}
    }
    int outstanding(){return slips.size();}
    boolean blocked(){return failed||!disputed.isEmpty();}
}
