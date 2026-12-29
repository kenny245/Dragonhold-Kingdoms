package realm.kingdoms;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;
import static realm.kingdoms.TradeStatus.*;

/**
 * One overworld file contains both market balances and its write-ahead
 * record. The other side of the hand-off is an inventory + monotonic ID
 * saved together in the player's NBT. There is never a durable stock change
 * without a durable receipt, nor an auto-retry of an external service.
 */
final class TradeBook {
    static final int EDITION=9,RECEIPTS=64,TAIL=128,ACCOUNTS=256;
    static final String NAME="dragonkingdoms_market.dat";
    private static final String MARK="DragonholdTrade";
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();

    record Receipt(long id,long turn,int site,int stall,int owner,int origin,String product,
                   int lots,int units,int debit,int tax,int before,int after){
        Receipt {
            if(id<=0||turn<0||site<0||site>Justice.LAST_SITE||stall<0||owner<0||owner>10||origin<0||origin>10||
                lots<1||lots>Goods.MAX_LOTS||units<1||units>6400||debit< -23_040_000||debit>23_040_000||
                tax<0||tax>Math.max(0,debit)||before<0||before>Goods.MAX_LOTS||after<0||after>before)
                throw new IllegalArgumentException("Invalid trade receipt");
            if(product.equals("coffer")){
                if(lots!=1||site!=0||stall!=0||owner!=0||origin!=0||units!=1||debit==0||
                        tax!=0||before!=0||after!=0)throw new IllegalArgumentException("Invalid coffer transfer");
            }else if(product.equals("relief_coin")||product.equals("relief_gem")){
                boolean coin=product.equals("relief_coin");
                boolean legal=false;
                for(int debt=0;debt<=Justice.MAX_DEBT;debt++)
                    if(units==(coin?Justice.coinCost(debt):Justice.gemCost(debt))){legal=true;break;}
                if(!legal||lots!=1||tax!=0||site!=0||stall!=0||owner!=origin||!Justice.realm(owner)||
                    before!=0||after!=0||debit!=(coin?units:0))
                    throw new IllegalArgumentException("Invalid relief receipt");
            }else{
                var line=Goods.get(origin,product);
                if(line==null||units!=line.units(lots)||line.bid()!=(debit<0)||line.limited()!=(debit!=0)||
                    before-after!=(line.limited()?lots:0))throw new IllegalArgumentException("Unknown trade product");
            }
        }
        boolean relief(){return product.startsWith("relief_");}
        boolean coffer(){return product.equals("coffer");}
    }
    record Case(int debt,long stamp,long paid){
        Case {
            if(debt<0||debt>Justice.MAX_DEBT||paid<0||stamp>=paid)throw new IllegalArgumentException("Invalid case");
        }
    }
    record Ticket(UUID player,long previous,Receipt receipt,List<Tray.Edit> edits,Stockroom.Shelf shelf,
                  Case relief,UUID horse,BlockPos bed,CompoundTag depot){
        Ticket {
            if(depot!=null&&!DepotJournal.validLink(depot)||previous<0||previous>=receipt.id||edits.isEmpty()||edits.size()>Wallet.SIZE||
                edits.stream().map(Tray.Edit::slot).distinct().count()!=edits.size()||
                receipt.relief()!=(relief!=null)||(receipt.relief()||receipt.coffer())!=(shelf==null))
                throw new IllegalArgumentException("Invalid trade ticket");
            var line=shelf==null?null:shelf.line();
            if((horse!=null)!=(line!=null&&line.kind()==Goods.Kind.HORSE)||
                (bed!=null)!=(line!=null&&line.kind()==Goods.Kind.REST))
                throw new IllegalArgumentException("Mismatched service");
            if(shelf!=null&&(shelf.key().site()!=receipt.site||!line.id().equals(receipt.product)||
                shelf.bin().origin()!=receipt.origin||shelf.bin().left()!=receipt.before||
                shelf.key().stall()>=0&&shelf.key().stall()!=receipt.stall||shelf.bin().due()<=receipt.turn))
                throw new IllegalArgumentException("Mismatched stock");
        }
        long id(){return receipt.id;}
    }
    final Stockroom stock=new Stockroom();
    TradeNetwork network=new TradeNetwork();
    final Deque<Receipt> recent=new ArrayDeque<>();
    final List<Ticket> pending=new ArrayList<>();
    // Last transaction known to exist in the saved player, by account.
    final Map<UUID,Long> checkpoint=new LinkedHashMap<>();
    final Set<UUID> frozen=new LinkedHashSet<>();
    // An unverified delivery is evidence, never an acknowledged receipt.
    // Keep the disputed lot unavailable without stopping unrelated sales.
    final Map<UUID,Ticket> disputed=new LinkedHashMap<>();
    // A paid receipt proves the debit, not that the entity region made it
    // to disk. Keep that one delivery independently of the inventory tail.
    record Handover(UUID buyer,Receipt receipt){}
    final Map<UUID,Handover> mounts=new LinkedHashMap<>();
    private long onOpening;
    final Path file;
    UUID identity=UUID.randomUUID();
    long sequence,clock,offset;
    boolean externalClock;
    Ticket prepared;
    boolean failed;
    private boolean exists;
    private long written;
    private final Set<UUID> checked=new HashSet<>();
    private int nextReceipt;
    private long checkedAt=Long.MIN_VALUE;

    private static Path archive(ServerLevel world){return BookIO.directory(world).resolve(NAME);}
    static boolean stored(ServerLevel world){return Files.isRegularFile(archive(world),LinkOption.NOFOLLOW_LINKS);}
    TradeBook(ServerLevel world){this(archive(world));}
    TradeBook(Path path){
        file=path;
        if(Files.notExists(file,LinkOption.NOFOLLOW_LINKS)){stock.opening();return;}
        exists=true;
        try{TradeArchive.load(this);written=stock.revision();onOpening=sequence;}
        catch(Exception bad){disable(bad);}
    }
    private void disable(Exception problem){
        failed=true;
        LOG.error("Market isolated. Keep original file {} edition {} turn {} transaction {}",
            file,EDITION,clock,sequence,problem);
    }
    long observedTurn(ServerLevel world){
        var frontier=Watch.border(world);
        if(frontier==null)return Math.max(clock,world.getGameTime()/Expanse.PERIOD);
        return Math.max(clock,(externalClock?0:offset)+frontier.sim.turn);
    }
    long turn(ServerLevel world){
        var frontier=Watch.border(world);
        if(frontier==null){
            externalClock=true;
            clock=Math.max(clock,world.getGameTime()/Expanse.PERIOD);
        }else{
            if(externalClock){offset=Math.max(0,clock-frontier.sim.turn);externalClock=false;}
            clock=Math.max(clock,offset+frontier.sim.turn);
        }
        return clock;
    }
    long next(){return Math.addExact(sequence,1);}
    boolean saveOrders(){return !failed&&(written==stock.revision()||flush());}
    boolean flush(){
        if(failed)return false;
        try{
            TradeArchive.save(this,exists);
            exists=true;written=stock.revision();return true;
        }catch(Exception problem){disable(problem);return false;}
    }
    boolean unresolved(Stockroom.Key key,long turn){
        if(prepared!=null&&prepared.shelf!=null&&prepared.shelf.key().equals(key)&&turn<prepared.shelf.bin().due())return true;
        for(var t:disputed.values())if(t.shelf!=null&&t.shelf.key().equals(key)&&turn<t.shelf.bin().due())return true;
        return false;
    }
    boolean awaitingHorse(UUID buyer,Stockroom.Shelf shelf,int stall){
        if(shelf==null||shelf.line().kind()!=Goods.Kind.HORSE)return false;
        if(mounts.size()>=TAIL)return true;
        for(var handover:mounts.values()){
            var r=handover.receipt;
            if(r.id<=onOpening&&buyer.equals(handover.buyer)&&r.site==shelf.key().site()&&r.stall==stall)
                return true;
        }
        return false;
    }
    // Seeing a saved horse, or witnessing its death, settles the identity
    // without touching stock or issuing a replacement. Unloading is neither.
    void witnessed(UUID horse,UUID owner){
        var item=mounts.get(horse);
        if(item==null||!item.buyer.equals(owner)||failed)return;
        mounts.remove(horse);
        flush();
    }
    private boolean observed(ServerPlayer player){
        return mounts.entrySet().removeIf(entry->{
            var sale=entry.getValue();
            if(sale.receipt.id>onOpening||!sale.buyer.equals(player.getUUID()))return false;
            // Other dimensions may already have loaded this mount before
            // the first player tick. A UUID lookup never requests a chunk.
            for(var level:player.getServer().getAllLevels())
                if(level.getEntity(entry.getKey()) instanceof Horse horse&&sale.buyer.equals(horse.getOwnerUUID()))return true;
            return false;
        });
    }
    boolean held(Stockroom.Shelf shelf){
        if(shelf==null||!shelf.line().limited())return false;
        for(var t:disputed.values())if(t.shelf!=null&&t.shelf.key().equals(shelf.key()))return true;
        return false;
    }
    // A disputed pre-v4 sale still blocks its original stock until resolved.
    boolean held(Stockroom.Shelf shelf,int stall){
        if(held(shelf))return true;
        if(shelf==null||disputed.isEmpty()||shelf.key().keeper()==null)return false;
        var old=Stockroom.legacy(shelf.key().site(),stall,shelf.line());
        var prior=Goods.predecessor(shelf.bin().origin(),shelf.line());
        for(var t:disputed.values())if(t.shelf!=null){
            var key=t.shelf.key();
            if(key.equals(old))return true;
            if(prior!=null&&t.shelf.line()==prior&&
                (shelf.key().keeper().equals(key.keeper())||key.equals(Stockroom.legacy(shelf.key().site(),stall,prior))))return true;
        }
        return false;
    }
    private TradeStatus quarantine(UUID player,String cause){
        if(frozen.size()<ACCOUNTS){
            frozen.add(player);
            if(prepared!=null&&prepared.player.equals(player)){
                disputed.put(player,prepared);
                prepared=null;
            }
        }
        else failed=true;
        LOG.error("Ambiguous trade in {} edition {} turn {} transaction {}. {}. Keep the entire world backup.",
            file,EDITION,clock,sequence,cause);
        flush();return FROZEN;
    }
    private long marker(CompoundTag data){
        if(!data.contains(MARK))return 0;
        var mark=data.getCompound(MARK);
        if(!mark.hasUUID("World")||!identity.equals(mark.getUUID("World"))||!mark.contains("Trade",Tag.TAG_LONG))return -1;
        long id=mark.getLong("Trade");return id>0?id:-1;
    }
    long marker(ServerPlayer player){return marker(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG));}
    private void mark(ServerPlayer player,long id){
        var persistent=player.getPersistentData();
        var data=persistent.getCompound(Player.PERSISTED_NBT_TAG);
        var stamp=new CompoundTag();stamp.putUUID("World",identity);stamp.putLong("Trade",id);
        data.put(MARK,stamp);persistent.put(Player.PERSISTED_NBT_TAG,data);
    }
    private long head(UUID player){
        for(int i=pending.size()-1;i>=0;i--)if(pending.get(i).player.equals(player))return pending.get(i).id();
        return checkpoint.getOrDefault(player,0L);
    }
    boolean current(ServerPlayer p){
        return current(p.getUUID(),p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG));
    }
    boolean current(UUID id,CompoundTag saved){
        return !failed&&!frozen.contains(id)&&prepared==null&&head(id)==marker(saved);
    }
    private boolean paid(Court court,Ticket ticket){
        var f=court.law.peek(ticket.player,ticket.receipt.owner);
        return f!=null&&f.paidAt>=ticket.relief.paid;
    }
    private boolean externalKnown(ServerPlayer p,Ticket t){
        if(t.horse!=null)return p.serverLevel().getEntity(t.horse) instanceof Horse h&&p.getUUID().equals(h.getOwnerUUID());
        return t.bed==null||p.getSleepingPos().filter(t.bed::equals).isPresent();
    }
    private void acknowledge(UUID player,long id){
        if(id>0){
            checkpoint.put(player,id);
            pending.removeIf(t->t.player.equals(player)&&t.id()<=id);
        }
    }
    void leave(UUID player){checked.remove(player);}

    /** Called at entry, before a new menu or payment. Check the entire
     * missing prefix in memory before touching a single live slot. */
    TradeStatus recover(ServerPlayer player,Court court){
        var f=court.watch.frontier;
        return recover(player,court,f==null?null:f.deposits);
    }
    private static boolean unavailable(Ticket ticket){
        var item=ticket.shelf==null?null:MarketGoods.product(ticket.shelf.line());
        return item!=null&&item.optional()&&Delight.item(item)==net.minecraft.world.item.Items.AIR;
    }
    private TradeStatus interrupted(UUID id,long saved,TradeStatus state){
        if(prepared==null)return state;
        if(state==FROZEN)return quarantine(id,"Unconfirmed depot side of preparation");
        // The shared preparation slot is not a committed sale. An older
        // verified player marker and an untouched shop prove that neither
        // side paid. Keep every preceding paid receipt and depot slip.
        if((state==UNAVAILABLE||state==SPACE)&&prepared.player.equals(id)&&
            prepared.horse==null&&prepared.bed==null&&prepared.relief==null&&
            saved<prepared.id()&&prepared.previous==head(id)&&
            (saved==checkpoint.getOrDefault(id,0L)||pending.stream().anyMatch(t->t.player.equals(id)&&t.id()==saved))){
            prepared=null;
            if(!flush())return FROZEN;
        }
        return state;
    }
    TradeStatus recover(ServerPlayer player,Court court,DepotJournal depot){
        UUID id=player.getUUID();
        if(failed||frozen.contains(id))return FROZEN;
        if(prepared!=null&&!prepared.player.equals(id))return CHECKPOINT;
        long saved=marker(player);
        boolean behind=depot!=null&&!depot.settled(player);
        if(checked.contains(id)&&prepared==null&&!behind)
            return head(id)==saved?OK:quarantine(id,"Live player stamp differs");
        if(saved<checkpoint.getOrDefault(id,0L)||saved>sequence)return quarantine(id,"Missing saved receipt");
        var tray=new Tray(player);
        var replay=depot==null?null:depot.new Replay(player,tray);
        if(replay!=null&&!replay.valid())return interrupted(id,saved,replay.conflict());
        if(player.containerMenu instanceof Granary.Menu&&(behind||saved!=head(id)||prepared!=null))return MENU;
        boolean changed=false;
        if(prepared!=null){
            Ticket t=prepared;
            if(saved==t.id()||t.relief!=null&&paid(court,t)){
                if((t.horse!=null||t.bed!=null)&&!externalKnown(player,t))return quarantine(id,"Unverified external delivery");
                if(!covered(t))return quarantine(id,"Unconfirmed physical stock");
                promote(t);changed=true;
            }else if(t.horse!=null||t.bed!=null)return quarantine(id,"Interrupted external service");
        }
        long previous=checkpoint.getOrDefault(id,0L),newStamp=saved;
        boolean found=saved==previous;
        var courtActions=new ArrayList<Ticket>();
        Justice simulation=null;
        for(Ticket t:pending)if(t.player.equals(id)){
            if(t.previous!=previous)return quarantine(id,"Broken trade chain");
            previous=t.id();found|=previous==saved;
            if(previous>saved){
                if(!externalKnown(player,t))return quarantine(id,"Cannot verify delivered horse or room");
                if(replay==null&&t.depot!=null&&t.depot.contains("Depot"))return CHECKPOINT;
                if(replay!=null&&!replay.before(t,identity))return interrupted(id,saved,replay.conflict());
                // Missing optional goods cannot be handed out as air. Retain
                // the pending receipt for a future login with its registry.
                if(unavailable(t))return interrupted(id,saved,UNAVAILABLE);
                if(!tray.replay(t.edits))return quarantine(id,"Player slots differ from receipt");
                newStamp=previous;
            }
            if(t.relief!=null&&!paid(court,t)){
                if(simulation==null)simulation=CourtBook.decode(CourtBook.encode(court.law));
                var f=simulation.peek(id,t.receipt.owner);
                if(f==null||!f.matches(t.relief.debt,t.relief.stamp)||
                    !simulation.pay(id,t.receipt.owner,t.relief.paid,e->{}))return quarantine(id,"Case changed in recovery");
                courtActions.add(t);
            }
        }
        if(!found)return quarantine(id,"Foreign player stamp");
        if(prepared!=null&&unavailable(prepared))return interrupted(id,saved,UNAVAILABLE);
        if(replay!=null&&!(player.containerMenu instanceof Granary.Menu)){
            if(prepared!=null&&!replay.before(prepared,identity))return interrupted(id,saved,replay.conflict());
            var state=replay.finish(newStamp,identity);
            if(state!=OK)return interrupted(id,saved,state);
        }
        if(prepared!=null){
            // This transaction was not committed on either side. Never
            // infer delivery from a matching total alone.
            if(prepared.previous!=previous||!tray.matchesBefore(prepared.edits))return quarantine(id,"Unknown preparation");
        }
        boolean owed=newStamp>saved||behind;
        boolean restore=owed||replay!=null&&replay.relocated;
        if(restore&&(!tray.splitDeliveries()||replay!=null&&!replay.fit())){
            if(owed)return interrupted(id,saved,SPACE);
            // Only a private rearrangement preceded the unpaid quote. Its
            // original items are still in the bag, so no delivery is due.
            restore=false;
        }
        if(prepared!=null){prepared=null;changed=true;}
        // The loaded marker proves durability of the player side only.
        // Keep a repaired case until the next world save also has it.
        if(saved>checkpoint.getOrDefault(id,0L)&&courtActions.isEmpty()){
            acknowledge(id,saved);changed=true;
        }
        if(observed(player))changed=true;
        // Publish cancellation before exposing any rearranged slots. If
        // writing fails, the old quote must still match the player save.
        if(changed&&!flush())return FROZEN;
        if(restore){
            tray.commit(player);
            if(replay!=null)replay.commit();
            if(newStamp>saved)mark(player,newStamp);
        }
        for(Ticket t:courtActions){
            if(!court.law.pay(id,t.receipt.owner,t.relief.paid,court))return quarantine(id,"Cannot apply case");
            court.dirty();
        }
        checked.add(id);return OK;
    }

    /** Verify the disk side before pruning. The integrated owner is loaded
     * from level.dat, which can lag behind the separate playerdata file. */
    void saved(ServerPlayer player,Court court){
        verify(player.getUUID(),player,court);
    }
    // A logout can precede SaveToFile. A removed session alone proves
    // nothing; require the exact head in the file used to restore this UUID.
    private void verify(UUID id,ServerPlayer player,Court court){
        if(failed||prepared!=null||pending.isEmpty()||frozen.contains(id)||head(id)==checkpoint.getOrDefault(id,0L))return;
        var server=court.world.getServer();
        boolean host=player!=null&&BookIO.integratedHost(player);
        // An online host may have resumed in another dimension without
        // reopening this market. Verify the live and level.dat heads below.
        if(player==null&&!BookIO.separateFile(server,id))return;
        Path root=server.getWorldPath(LevelResource.ROOT);
        try{
            var tag=BookIO.savedPlayer(root,id,host);
            if(tag==null)return;
            long saved=marker(tag.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG));
            if(saved!=head(id)||player!=null&&saved!=marker(player))return;
            if(pending.stream().anyMatch(t->t.player.equals(id)&&t.relief!=null)){
                var lawFile=file.resolveSibling(CourtBook.KEY+".dat");
                if(!Files.isRegularFile(lawFile,LinkOption.NOFOLLOW_LINKS))return;
                var law=CourtBook.load(NbtIo.readCompressed(lawFile.toFile()).getCompound("data")).law;
                for(Ticket t:pending)if(t.player.equals(id)&&t.relief!=null){
                    var actual=law.peek(id,t.receipt.owner);
                    if(actual==null||actual.paidAt<t.relief.paid||!paid(court,t))return;
                }
            }
            acknowledge(id,saved);
            flush();
        }catch(Exception problem){LOG.warn("Retaining trade receipts until next verified save in {}",file,problem);}
    }
    // Recover a full tail left by a previous server process. Rotate among
    // distinct writers, reading at most one additional character per tick.
    private void roomFor(ServerPlayer p,Court court){
        saved(p,court);
        var server=court.world.getServer();
        if(pending.size()<TAIL||checkedAt==court.time())return;
        checkedAt=court.time();
        var writers=new LinkedHashSet<UUID>();
        for(var ticket:pending)if(!ticket.player.equals(p.getUUID()))writers.add(ticket.player);
        if(writers.isEmpty())return;
        var id=new ArrayList<>(writers).get(Math.floorMod(nextReceipt++,writers.size()));
        verify(id,server.getPlayerList().getPlayer(id),court);
    }
    boolean admit(UUID keeper,String post,int site,int stall,int origin,int services){
        if(failed||prepared!=null)return false;
        if(post==null||post.isBlank())post="keeper/"+keeper;
        var previous=stock.operator(post);
        if(previous!=null&&!previous.equals(keeper))for(var ticket:disputed.values())
            if(ticket.shelf!=null&&previous.equals(ticket.shelf.key().keeper()))return false;
        return stock.admit(keeper,post,site,stall,origin,services);
    }
    private boolean covered(Ticket t){
        if(t.shelf==null)return !t.receipt.coffer()||stock.guild.coversCash(t.receipt.debit);
        var r=t.receipt;
        var key=t.shelf.key();
        if(key.keeper()!=null&&(!stock.traders.containsKey(key.keeper())||stock.traders.get(key.keeper()).post.isEmpty())&&
            !stock.admit(key.keeper(),"keeper/"+key.keeper(),r.site,r.stall,r.origin,t.shelf.line().services()))return false;
        return stock.covers(key,t.shelf.line(),r.lots,r.debit,r.tax);
    }
    private void promote(Ticket t){
        if(t.receipt.coffer())stock.guild.moveCash(t.receipt.debit);
        if(t.shelf!=null){
            var r=t.receipt;
            stock.settle(t.shelf.key(),r.owner,t.shelf.line(),r.lots,r.debit,r.tax);
        }
        if(t.shelf!=null&&t.shelf.line().limited())stock.store(t.shelf.take(t.receipt.lots));
        if(recent.size()>=RECEIPTS)recent.removeFirst();
        if(t.horse!=null)mounts.put(t.horse,new Handover(t.player,t.receipt));
        recent.addLast(t.receipt);pending.add(t);prepared=null;
    }
    Ticket ticket(ServerPlayer p,Tray tray,Receipt receipt,Stockroom.Shelf shelf,Case relief,UUID horse,BlockPos bed){
        var f=Watch.border(p.serverLevel());
        return new Ticket(p.getUUID(),marker(p),receipt,tray.changes(),shelf,relief,horse,bed,
            f==null?null:f.deposits.link(p));
    }
    /** Preparation, external service and promotion execute on the server
     * thread. A service rejection must have had no externally visible effect. */
    TradeStatus exchange(ServerPlayer p,Court court,Tray tray,Ticket t,Supplier<TradeStatus> service){
        var ready=recover(p,court);
        if(ready!=OK)return ready;
        if(!t.player.equals(p.getUUID())||t.previous!=head(t.player)||t.id()!=next()||
            prepared!=null||!tray.matches(p)||!tray.changes().equals(t.edits))return INVENTORY;
        var f=court.watch.frontier;
        if(f!=null&&!f.deposits.link(p).equals(t.depot))return INVENTORY;
        if(held(t.shelf,t.receipt.stall)||awaitingHorse(t.player,t.shelf,t.receipt.stall))return FROZEN;
        if(!covered(t))return STOCK;
        if(!TradeArchive.fits(t))return UNSUPPORTED;
        if(pending.size()>=TAIL)roomFor(p,court);
        if(failed)return FROZEN;
        if(pending.size()>=TAIL||!checkpoint.containsKey(t.player)&&checkpoint.size()>=ACCOUNTS)return CHECKPOINT;
        checkpoint.putIfAbsent(t.player,0L);
        prepared=t;sequence=t.id();
        if(!flush())return FROZEN;
        try{
            var applied=service.get();
            if(applied!=OK){
                prepared=null;
                return flush()?applied:FROZEN;
            }
            tray.commit(p);
            mark(p,t.id());
            if(f!=null)f.deposits.leave(p.getUUID());
            promote(t);
            return flush()?OK:FROZEN;
        }catch(RuntimeException bad){disable(bad);return FROZEN;}
    }
}
