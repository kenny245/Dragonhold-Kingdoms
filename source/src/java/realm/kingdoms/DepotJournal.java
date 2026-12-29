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
            BookIO.require(data,Tag.TAG_INT,"Edition");
            BookIO.require(data,Tag.TAG_LONG,"Next");
            int edition=data.getInt("Edition");
            if(edition<1||edition>3||!data.hasUUID("World")||!data.getUUID("World").equals(f.ledger.workforce))
                throw new IOException("Unknown depot journal");
            serial=data.getLong("Next");
            if(serial<0||serial==Long.MAX_VALUE||serial<f.ledger.transferred)throw new IOException("Lost depot receipt");
            var acknowledgements=new HashSet<Long>();
            for(var value:BookIO.list(data,"Confirmed",Tag.TAG_COMPOUND)){
                var c=(CompoundTag)value;
                BookIO.require(c,Tag.TAG_LONG,"Id");
                var uuid=c.getUUID("Player");long id=c.getLong("Id");
                if(id<=0||id>f.ledger.transferred||!acknowledgements.add(id)||confirmed.put(uuid,id)!=null)throw new IOException("Bad depot acknowledgement");
                heads.put(uuid,id);
            }
            long previous=0,cursor=f.ledger.transferred;
            var pending=new HashMap<Long,CompoundTag>();
            for(var value:BookIO.list(data,"Slips",Tag.TAG_COMPOUND)){
                var r=(CompoundTag)value;
                BookIO.require(r,Tag.TAG_LONG,"Id","Prior","Bay");
                BookIO.require(r,Tag.TAG_INT,"Kind","Delta","Site","House","Stock");
                BookIO.require(r,Tag.TAG_INT_ARRAY,"Before","After");
                long id=r.getLong("Id");
                if(acknowledgements.contains(id))throw new IOException("Duplicate depot acknowledgement");
                if(id>f.ledger.transferred){
                    if(id!=cursor+1)throw new IOException("Gap in outstanding depot receipts");
                    cursor=id;
                }
                int kind=r.getInt("Kind"),delta=r.getInt("Delta");
                if(kind<=ROCK)BookIO.require(r,Tag.TAG_INT,"Bound","Free");
                if(id<=previous||id>serial||!Granary.known(kind)||delta==0||Math.abs((long)delta)>capacity(kind)
                    ||!r.hasUUID("Actor")||r.getIntArray("Before").length!=HAND+1||r.getIntArray("After").length!=HAND+1)
                    throw new IOException("Invalid depot receipt");
                // Earlier journals may carry forward a genuine v1 slip.
                // Mark its provenance when upgrading so a truncated v3 link
                // cannot silently take the old direct-deposit path.
                if(!r.contains("Trade")){
                    if(r.contains("Return")||r.contains("Market")||edition==3&&
                        (!r.contains("Legacy",Tag.TAG_BYTE)||r.getByte("Legacy")!=1))
                        throw new IOException("Incomplete depot trade link");
                    r.putBoolean("Legacy",true);
                }else if(edition==1||r.contains("Legacy")||!r.contains("Trade",Tag.TAG_LONG)||r.getLong("Trade")<0||
                    r.getLong("Trade")>0&&!r.hasUUID("Market")||!r.contains("Return",Tag.TAG_INT)||
                    r.getInt("Return")<0||r.getInt("Return")>Math.max(0,-delta)||
                    r.getLong("Trade")==0&&r.contains("Market"))throw new IOException("Bad depot link");
                if(edition==3){
                    if(!r.contains("Protected",Tag.TAG_BYTE)||r.getByte("Protected")<0||r.getByte("Protected")>1)
                        throw new IOException("Missing depot withdrawal policy");
                    if(r.getBoolean("Protected")&&(!r.contains("Trade")||r.getInt("Return")!=0||r.getInt("House")!=0||
                       kind!=BREAD||!supplyChange(r.getIntArray("Before"),r.getIntArray("After"),-delta)))
                        throw new IOException("Invalid travel ration receipt");
                }else{
                    if(r.contains("Protected"))throw new IOException("Mislabeled depot journal");
                    r.putBoolean("Protected",false);
                }
                if(!balanced(r.getIntArray("Before"),r.getIntArray("After"),kind,delta))
                    throw new IOException("Unbalanced warehouse change");
                var actor=r.getUUID("Actor");
                if(heads.getOrDefault(actor,0L)!=r.getLong("Prior"))throw new IOException("Missing depot link");
                heads.put(actor,id);slips.add(r);pending.put(id,r);previous=id;
            }
            // Verify the complete suffix before releasing even one confirmed
            // donation or debiting an outstanding player withdrawal.
            if(cursor!=serial||serial!=0&&!heads.containsValue(serial)||!pending.keySet().containsAll(f.ledger.depotHolds))
                throw new IOException("Missing depot receipt or hold");
            for(var r:f.sim.realms)verify(r.warehouse,pending);
            for(var t:f.sim.towns)verify(t.local.warehouse,pending);
            // The journal is pruned before staged stock becomes available.
            // A cut between the two writes resumes by the confirmed sender id.
            // A later withdrawal may already have spent the confirmed
            // goods, even when the frontier still shows them as pending.
            release();
            int held=0;
            for(var value:slips){
                var r=(CompoundTag)value;
                long id=r.getLong("Id"),bay=r.getLong("Bay");
                UUID who=r.getUUID("Actor");
                if(id<=f.ledger.transferred){
                    if(!f.ledger.depotHolds.contains(id))continue;
                }else{
                    var a=Granary.at(f,BlockPos.of(bay));
                    boolean privateReturn=r.getInt("Return")>0&&r.getInt("Return")==-r.getInt("Delta");
                    if(a!=null&&(!heldBays.containsKey(bay)||privateReturn)&&!disputed.contains(who)&&accept(a,r))continue;
                    f.ledger.transferred=id;
                }
                isolate(r);held++;
            }
            if(held!=f.ledger.depotHolds.size())throw new IOException("Unresolved receipt missing");
            protectDisputes();
            if(f.ledger.transferred!=serial)throw new IOException("Missing warehouse change");
        }catch(Exception bad){
            f.ledger.journalUnavailable=true;
            stop(bad);
        }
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
            var n=new CompoundTag();n.putInt("Edition",3);n.putUUID("World",f.ledger.workforce);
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
    private void verify(Warehouse store,Map<Long,CompoundTag> pending)throws IOException{
        for(var b:store.bays)if(b.disputed!=null){
            var r=pending.get(b.disputed);
            if(r==null||!r.getBoolean("Protected")||r.getLong("Bay")!=b.at||r.getInt("Site")!=b.site||
                !f.ledger.depotHolds.contains(b.disputed)||store!=f.sim.realms[0].warehouse)
                throw new IOException("Unmatched protected stock");
        }
        for(var lot:store.inbox){
            if(lot.id()>f.ledger.transferred||!Granary.known(lot.kind()))throw new IOException("Invalid staged stock");
            if(lot.id()<=confirmed.getOrDefault(lot.sender(),0L))continue;
            var r=pending.remove(lot.id());
            if(r==null||!r.contains("Trade")||!lot.sender().equals(r.getUUID("Actor"))||
                lot.bay()!=r.getLong("Bay")||lot.kind()!=r.getInt("Kind")||lot.count()>r.getInt("Delta"))
                throw new IOException("Missing or inconsistent inbound parcel");
        }
    }
    // Confirmation may have arrived while a foreign army controlled the
    // address. The original inbound ticket remains there until recovery.
    void resume(){
        if(failed||confirmed.isEmpty())return;
        for(var r:f.sim.realms)if(!r.warehouse.inbox.isEmpty()&&r.warehouse.release(r,confirmed))f.changed();
        for(var t:f.sim.towns)if(!t.local.warehouse.inbox.isEmpty()&&t.local.warehouse.release(t.local,confirmed))f.changed();
    }
    void release(){
        for(var r:f.sim.realms)if(r.warehouse.release(r,confirmed,f.ledger.oldDepots!=0))f.changed();
        for(var t:f.sim.towns)if(t.local.warehouse.release(t.local,confirmed))f.changed();
    }
    private boolean accept(Granary.Address a,CompoundTag r){
        int kind=r.getInt("Kind"),delta=r.getInt("Delta"),returned=r.getInt("Return");
        var actor=r.getUUID("Actor");long id=r.getLong("Id");
        var owner=a.owner();var bay=a.bay();var store=a.store();
        int spend=Math.max(0,-delta-returned);
        // V2 separates private returns from public withdrawals. A meal or
        // routing since the last save may change the gross count, but must
        // never change which construction pledges this withdrawal revokes.
        int current=store.at(owner,bay,kind),original=r.getInt("Stock");
        int mine=store.waiting(bay,kind,actor);
        if(a.house()!=r.getInt("House")||bay.site!=r.getInt("Site")||
            !r.contains("Trade")&&current+mine!=original||delta>a.room(kind)||spend>current||
            returned>mine||spend>0&&returned!=mine||original< -delta)return false;
        boolean protectedStock=r.getBoolean("Protected");
        if(protectedStock){
            // Replay the committed amount, never today's entitlement. Do not
            // partially withdraw or release a newer pledge on a disputed bay.
            if(kind!=BREAD||returned!=0||owner!=f.sim.realms[0]||spend<=0||
                store.available(owner,bay,kind)<spend)return false;
        }else if(kind<=ROCK&&spend>0){
            int bound=owner.bound(bay.at,kind),before=original-returned;
            if(bound!=r.getInt("Bound")||before!=current&&Math.min(before,current)-spend<bound||
                (owner.amount(kind)<spend||r.getInt("Free")<spend)&&owner.amount(kind)!=r.getInt("Free"))return false;
        }
        String why="#"+id+" "+a.pos().toShortString()+" · "+r.getString("Name");
        if(spend>0&&store.take(owner,bay,kind,spend,why,!protectedStock)!=spend)return false;
        if(returned>0)store.stage(owner,bay,actor,id,kind,-returned);
        if(delta>0){
            if(r.contains("Trade"))store.stage(owner,bay,actor,id,kind,delta);
            else if(store.put(owner,bay,kind,delta,why)!=delta)return false; // v1
        }
        // The old journal put signed v1 deposits straight into the national
        // balance. Keep only the net proven units at this address, including
        // any subsequent withdrawals. V2 counts on confirmed release.
        if(f.ledger.oldDepots!=0&&kind<=ROCK&&owner instanceof Expanse.Realm&&bay==store.primary()){
            if(!r.contains("Trade")&&delta>0)bay.replay(kind,delta);
            else if(spend>0&&bay.replayed!=null)bay.replay(kind,-spend);
        }
        f.ledger.transferred=id;f.changed();
        return true;
    }
    private static int code(ItemStack item){
        if(item.isEmpty())return 0;
        int type=Granary.kind(item);
        return type==0||item.getCount()>64||!Tray.recordedSize(item,item.getCount())?-1:type*128+item.getCount();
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
    // Retain the last published layout and the two latest save boundaries.
    // Keep the previous one too in case the integrated level.dat write lags.
    void pin(ServerPlayer p){
        var moves=gestures.get(p.getUUID());
        if(moves==null||moves.isEmpty())return;
        var layout=snapshot(p,p.containerMenu instanceof Granary.Menu?p.containerMenu.getCarried():ItemStack.EMPTY);
        if(!balanced(moves.getIntArray(0),layout,0,0))return;
        if(moves.size()>1&&Arrays.equals(moves.getIntArray(1),layout))return;
        if(moves.size()==16)moves.remove(3);
        moves.add(1,new IntArrayTag(layout));
    }
    void moved(ServerPlayer p,int[] before,ItemStack cursor){
        var after=snapshot(p,cursor);
        if(!Arrays.equals(before,after)){
            var id=p.getUUID();
            if(balanced(before,after,0,0)){
                var moves=gestures.computeIfAbsent(id,key->new ListTag());
                if(!moves.isEmpty()&&!balanced(moves.getIntArray(0),before,0,0))moves.clear();
                if(moves.size()==16)moves.remove(3);
                moves.add(new IntArrayTag(before));
            }else leave(id);
        }
        mark(p,stamp(data(p)),after[HAND]);
    }
    private void isolate(CompoundTag slip){
        long id=slip.getLong("Id"),at=slip.getLong("Bay");
        disputed.add(slip.getUUID("Actor"));
        if(f.ledger.depotHolds.add(id))f.ledger.setDirty();
        if(slip.contains("Trade")&&slip.getInt("Delta")+slip.getInt("Return")>=0){
            LOG.error("Preserving disputed inbound parcel #{} at {}",id,BlockPos.of(at));
            return;
        }
        heldBays.putIfAbsent(at,id);
        // Settle the whole prefix before switching the primary. A later
        // ordinary withdrawal may need full isolation at this same address.
        if(slip.getBoolean("Protected")){
            // Never destroy a bay or force-cancel orders for a protected debit.
            LOG.error("Preserving disputed protected receipt #{} at {}",id,BlockPos.of(at));
            return;
        }
        var a=Granary.at(f,BlockPos.of(at));
        if(a!=null){
            // Close exactly as on destruction (including dependent reservations),
            // retaining the contents here instead of spawning any item entity.
            a.store().isolate(a.owner(),a.bay(),id);
            f.ledger.setDirty();
        }
        LOG.error("Preserving disputed depot receipt #{} at {}",id,BlockPos.of(at));
    }
    private void protectDisputes(){
        if(heldBays.isEmpty())return;
        var r=f.sim.realms[0];
        for(var value:slips){
            var slip=(CompoundTag)value;
            long id=slip.getLong("Id");
            if(!slip.getBoolean("Protected")||!f.ledger.depotHolds.contains(id))continue;
            var b=r.warehouse.find(slip.getLong("Bay"));
            if(b!=null&&!b.broken&&b.disputed==null&&b.site==slip.getInt("Site")){
                r.warehouse.protect(r,b,id);
                f.ledger.setDirty();
            }
        }
    }
    long heldReceipt(BlockPos at){return heldBays.getOrDefault(at.asLong(),0L);}
    boolean stopped(){return failed;}
    boolean held(long at){return failed||heldBays.containsKey(at);}
    private void quarantine(ServerPlayer p){
        if(disputed.add(p.getUUID())){
            LOG.error("Unconfirmed player side of a depot receipt for {}. Preserved {}",p.getUUID(),file);
            long id=stamp(data(p));
            // An unresolved deposit may still be in the old player file.
            for(var value:slips){
                var slip=(CompoundTag)value;
                if(slip.getLong("Id")>id&&(slip.getBoolean("Protected")||
                    !slip.contains("Trade")&&slip.getInt("Delta")>0)&&
                    p.getUUID().equals(slip.getUUID("Actor")))isolate(slip); // v2 parcels are already unavailable
            }
            protectDisputes();
        }
    }
    boolean available(Granary.Address a){return !a.bay().closed()&&heldReceipt(a.pos())==0;}
    boolean ready(ServerPlayer p){
        long id=stamp(data(p));
        return !failed&&!disputed.contains(p.getUUID())&&id>=0&&id<=serial&&heads.getOrDefault(p.getUUID(),0L)==id;
    }
    TradeStatus status(ServerPlayer p){
        if(p.containerMenu instanceof Granary.Menu)return ready(p)?TradeStatus.OK:TradeStatus.FROZEN;
        return Commerce.market(f.world).book.recover(p,f.watch.court,this);
    }
    boolean recover(ServerPlayer p){return status(p)==TradeStatus.OK;}
    boolean settled(ServerPlayer p){
        return ready(p)&&(p.containerMenu instanceof Granary.Menu||!data(p).getCompound(MARK).contains("Hand"));
    }
    // A trade fences all preceding depot slips. Record a balanced cursor
    // placement between the last withdrawal and this sale, without private NBT.
    CompoundTag link(ServerPlayer p){
        var tag=new CompoundTag();long id=stamp(data(p));
        if(id>0){tag.putUUID("World",f.ledger.workforce);tag.putLong("Depot",id);}
        var moves=gestures.get(p.getUUID());
        if(moves!=null){
            var before=snapshot(p,ItemStack.EMPTY);
            if(balanced(moves.getIntArray(0),before,0,0)){
                tag.put("Moves",moves.copy());tag.putIntArray("Before",before);
            }
        }
        return tag;
    }
    static boolean validLink(CompoundTag tag){
        if(tag.contains("Depot")&&(!tag.hasUUID("World")||!tag.contains("Depot",Tag.TAG_LONG)||tag.getLong("Depot")<=0))return false;
        if(!tag.contains("Moves"))return !tag.contains("Before");
        var moves=tag.getList("Moves",Tag.TAG_INT_ARRAY);
        var end=tag.getIntArray("Before");
        if(end.length!=HAND+1||end[HAND]!=0||moves.isEmpty()||moves.size()>16)return false;
        for(int i=0;i<moves.size();i++){
            var start=moves.getIntArray(i);
            if(start.length!=end.length||!balanced(start,end,0,0))return false;
        }
        return true;
    }
    /** Merge both receipt chains on a private tray. Nothing reaches a live
     * slot or a player marker until both complete prefixes have passed. */
    final class Replay {
        final ServerPlayer player;
        final Tray tray;
        final int[] bag;
        long id;
        int index;
        Replay(ServerPlayer player,Tray tray){
            this.player=player;this.tray=tray;
            id=stamp(data(player));
            bag=snapshot(player,ItemStack.EMPTY);
            bag[HAND]=data(player).getCompound(MARK).getInt("Hand");
        }
        boolean valid(){
            return !failed&&!disputed.contains(player.getUUID())&&id>=confirmed.getOrDefault(player.getUUID(),0L)&&
                id<=serial&&plain(bag[HAND]);
        }
        private boolean unavailable;
        boolean relocated;
        // A removed optional item is not a conflicting slot. Test only
        // touched cells: an unrelated, unchanged missing stack is irrelevant.
        private boolean missing(int[] from,int[] to){
            for(int i=0;i<to.length;i++)if(from[i]!=to[i]&&(missingItem(from[i])||missingItem(to[i])))return true;
            return false;
        }
        private boolean apply(int[] old,int[] next,ListTag moves,boolean protectedRation){
            unavailable=missing(old,next);
            for(int j=0;j<moves.size()&&!unavailable;j++){
                var prior=moves.getIntArray(j);
                if(prior.length!=old.length)return false;
                unavailable=missing(prior,old);
            }
            if(unavailable)return false;
            for(int i=0;i<Wallet.SIZE;i++)bag[i]=code(tray.slot(i));
            // Earlier market tickets may already have edited the private tray.
            if(protectedRation&&bread(bag)!=bread(old))return false;
            int[] prior=bag.clone();
            if(!settle(bag,old,next,moves))return false;
            relocated|=!Arrays.equals(prior,bag);
            for(int i=0;i<Wallet.SIZE;i++)if(prior[i]!=bag[i]){
                if(!availableItem(bag[i]))return false;
                tray.slot(i,stack(bag[i]));
            }
            return true;
        }
        boolean through(long limit,long trade,UUID market){
            if(limit<id)return false;
            while(id<limit&&index<slips.size()){
                var r=(CompoundTag)slips.get(index++);
                if(!player.getUUID().equals(r.getUUID("Actor"))||r.getLong("Id")<=id)continue;
                if(r.getLong("Prior")!=id||r.getLong("Id")>limit||r.contains("Trade")&&
                    (r.getLong("Trade")!=trade||trade>0&&!market.equals(r.getUUID("Market"))))return false;
                if(!apply(r.getIntArray("Before"),r.getIntArray("After"),r.getList("Moves",Tag.TAG_INT_ARRAY),
                    r.getBoolean("Protected")))return false;
                id=r.getLong("Id");
            }
            return id==limit;
        }
        boolean before(TradeBook.Ticket ticket,UUID market){
            var tag=ticket.depot();
            if(tag==null){
                // A v1 slip has no commercial link. Consume only the exact
                // older slot transitions needed to reach a v7/v8 ticket.
                // Independent edits commute. A conflicting tail still aborts
                // the entire private tray before either marker is changed.
                for(int i=index;i<slips.size()&&(!tray.matchesBefore(ticket.edits())||bag[HAND]!=0);i++){
                    var slip=(CompoundTag)slips.get(i);
                    if(!player.getUUID().equals(slip.getUUID("Actor"))||slip.getLong("Id")<=id)continue;
                    if(slip.contains("Trade")||!through(slip.getLong("Id"),ticket.previous(),market))return false;
                }
                return bag[HAND]==0;
            }
            if(tag.contains("Depot")&&!f.ledger.workforce.equals(tag.getUUID("World")))return false;
            if(!through(tag.getLong("Depot"),ticket.previous(),market))return false;
            if(tag.contains("Moves")){
                var end=tag.getIntArray("Before");
                if(!apply(end,end,tag.getList("Moves",Tag.TAG_INT_ARRAY),false))return false;
            }
            return bag[HAND]==0;
        }
        TradeStatus finish(long trade,UUID market){
            if(!through(heads.getOrDefault(player.getUUID(),0L),trade,market)||!availableItem(bag[36])||
                !availableItem(bag[HAND]))return conflict();
            return TradeStatus.OK;
        }
        // Preserve the recorded slot layout until any unfinished quotation
        // has been checked. Overflow may need that same empty payment slot.
        boolean fit(){
            if(bag[36]>0&&bag[36]!=code(player.getInventory().getItem(40))){
                var off=stack(bag[36]);int extra=off.getCount()-off.getMaxStackSize();
                if(extra>0){
                    if(!tray.fit(off,extra))return false;
                    bag[36]-=extra;
                }
            }
            return bag[HAND]==0||tray.fit(stack(bag[HAND]),bag[HAND]%128);
        }
        TradeStatus conflict(){
            if(unavailable||missingItem(bag[HAND])||missingItem(bag[36]))return TradeStatus.UNAVAILABLE;
            quarantine(player);return TradeStatus.FROZEN;
        }
        void commit(){
            // A later sale can consume a saved cursor without advancing the
            // depot id. Always settle that cursor and the off-hand together.
            if(bag[36]!=code(player.getInventory().getItem(40)))player.getInventory().setItem(40,stack(bag[36]));
            mark(player,id,0);player.inventoryMenu.broadcastChanges();
        }
    }
    private static boolean missingItem(int code){
        if(code<=0)return false;
        var product=MarketGoods.BY_SLOT.get(code/128);
        return product!=null&&product.optional()&&Delight.item(product)==net.minecraft.world.item.Items.AIR;
    }
    private static boolean availableItem(int value){
        return value<=0||plain(value)&&!stack(value).isEmpty();
    }
    // Picking up a stack in one's inventory and then depositing it comprises
    // two clicks. Keep the intervening slot layouts until the next depot change.
    private static boolean plain(int value){
        int id=value/128,n=value%128;
        if(value==0)return true;
        if(!Granary.known(id)||n<1||n>64)return false;
        var stack=new ItemStack(Granary.item(id));
        return stack.isEmpty()||Tray.recordedSize(stack,n); // retain receipts while an optional item is absent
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
    private static int bread(int[] cells){
        int n=0;
        for(int cell:cells)if(cell/128==BREAD)n+=cell%128;
        return n;
    }
    private static boolean supplyChange(int[] before,int[] after,int quantity){
        if(quantity<1||quantity>Granary.TRAVEL_TARGET||before[HAND]!=0||after[HAND]!=0||before[36]!=after[36])return false;
        int have=before[36]/128==BREAD?before[36]%128:0,added=0;
        for(int i=0;i<Wallet.SIZE;i++){
            int old=before[i],next=after[i];
            if(old/128==BREAD)have+=old%128;
            if(old==next)continue;
            if(old!=0&&old/128!=BREAD||next/128!=BREAD||next%128<=old%128)return false;
            added+=next%128-old%128;
        }
        return added==quantity&&have+added<=Granary.TRAVEL_TARGET;
    }
    boolean commitProtectedSupply(Granary.Address a,ServerPlayer p,Granary.Supplies expected){
        int count=expected.grant();
        if(count<=0||!(p.containerMenu instanceof Granary.Menu menu)||!menu.getCarried().isEmpty()||
            !menu.stillValid(p)||!menu.serves(a)||!expected.equals(Granary.supplyPreview(f,p,a)))return false;
        int[] before=snapshot(p,ItemStack.EMPTY),after=before.clone();
        int slot=-1;
        for(int i=0;i<Wallet.SIZE;i++){
            if(before[i]/128==BREAD){slot=i;break;}
            if(slot<0&&before[i]==0)slot=i;
        }
        if(slot<0)return false;
        after[slot]=BREAD*128+before[slot]%128+count;
        if(!supplyChange(before,after,count)||!record(a,p,BREAD,-count,before,after,true))return false;
        // Nothing on the player side changes until publication and actual debit.
        restore(p,before,after);
        return true;
    }
    boolean commit(Granary.Address a,ServerPlayer p,int kind,int delta,int[] before,int[] after){
        return record(a,p,kind,delta,before,after,false);
    }
    private boolean record(Granary.Address a,ServerPlayer p,int kind,int delta,int[] before,int[] after,boolean protectedStock){
        var book=Commerce.market(f.world).book;
        if(protectedStock&&(a.store().waiting(a.bay(),kind,p.getUUID())>0||
            a.store().available(a.owner(),a.bay(),kind)<-delta))return false;
        if(!ready(p)||!available(a)||!balanced(before,after,kind,delta)||delta>a.room(kind)||
            -delta>a.onHand(kind,p.getUUID())||!book.current(p))return false;
        if(serial==0&&!anchor())return false;
        var r=new CompoundTag();r.putLong("Id",++serial);r.putLong("Prior",stamp(data(p)));r.putUUID("Actor",p.getUUID());
        r.putString("Name",p.getScoreboardName());r.putLong("Bay",a.bay().at);r.putInt("Site",a.bay().site);
        long trade=book.marker(p);
        r.putLong("Trade",trade);
        if(trade>0)r.putUUID("Market",book.identity);
        r.putBoolean("Protected",protectedStock);
        r.putInt("Return",protectedStock?0:Math.min(Math.max(0,-delta),a.store().waiting(a.bay(),kind,p.getUUID())));
        r.putInt("House",a.house());r.putInt("Stock",a.onHand(kind,p.getUUID()));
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
        if(delta<0)a.report(p,-delta-r.getInt("Return"));
        return true;
    }
    /** Single-player uses level.dat, which can lag behind playerdata. Drop
     * only the part independently confirmed by both saved participants. */
    void saved(ServerPlayer p){
        if(failed||slips.isEmpty())return;
        var book=Commerce.market(f.world).book;
        if(book.current(p))verify(p.getUUID(),p,book);
    }
    private int nextReceipt;
    void savedOffline(TradeBook book){
        var server=f.world.getServer();
        if(failed||slips.isEmpty())return;
        // Count distinct offline senders, not their outstanding receipts.
        // Retry at most one file per world save, including LAN guests.
        var offline=new ArrayList<UUID>();
        for(var id:heads.keySet())if(!Objects.equals(heads.get(id),confirmed.get(id))&&!disputed.contains(id)&&
            server.getPlayerList().getPlayer(id)==null&&BookIO.separateFile(server,id))offline.add(id);
        if(!offline.isEmpty())verify(offline.get(Math.floorMod(nextReceipt++,offline.size())),null,book);
    }
    private void verify(UUID actor,ServerPlayer p,TradeBook book){
        if(!heads.containsKey(actor)||disputed.contains(actor)||Objects.equals(heads.get(actor),confirmed.get(actor)))return;
        try{
            var root=f.world.getServer().getWorldPath(LevelResource.ROOT);
            var ledger=file.resolveSibling(Ledger.KEY+".dat");
            if(!Files.isRegularFile(ledger))return;
            var n=BookIO.savedPlayer(root,actor,p!=null&&BookIO.integratedHost(p));
            if(n==null)return;
            var saved=n.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG);
            long id=stamp(saved);
            if(id<=0||id!=heads.get(actor)||p!=null&&id!=stamp(data(p))||!book.current(actor,saved))return;
            var world=NbtIo.readCompressed(ledger.toFile()).getCompound("data");
            if(!world.hasUUID("Workforce")||!world.getUUID("Workforce").equals(f.ledger.workforce))return;
            long limit=Math.min(id,world.getLong("Transferred"));
            if(limit!=id)return;
            long last=confirmed.getOrDefault(actor,0L);
            for(var it=slips.iterator();it.hasNext();){
                var slip=(CompoundTag)it.next();
                if(slip.getLong("Id")<=limit&&slip.getUUID("Actor").equals(actor)){
                    last=slip.getLong("Id");it.remove();
                }
            }
            if(last>confirmed.getOrDefault(actor,0L)){
                confirmed.put(actor,last);if(publish())release();
            }
        }catch(IOException error){LOG.warn("Keeping depot receipts for the next save",error);}
    }
    int outstanding(){return slips.size();}
    boolean blocked(){return failed||!disputed.isEmpty();}
}
