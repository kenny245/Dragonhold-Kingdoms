package realm.kingdoms;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import realm.kingdoms.Expanse.Founding;
import static realm.kingdoms.StatusNote.Code.*;

/** The survey, a signed choice, and the recipient's inventory can be saved at
 * different times. A signed choice can be resumed, but never rerolled. */
public final class Accession {
    private Accession(){}
    private static final String FILE="dragonkingdoms_accession.dat",MARK="DragonholdAccession";
    private static final Map<ServerLevel,Session> SESSIONS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Session LEGACY=new Session(null,null,null),DAMAGED=new Session(null,null,null);
    private static final TicketType<ChunkPos> ARRIVAL=TicketType.create("dragonhold_arrival",
        Comparator.comparingLong((ChunkPos pos)->pos.toLong()),140);
    static final class Session {
        final UUID charter;
        UUID player;
        volatile Founding choice;
        long ticket,reminder;
        final Map<UUID,Vec3> pins=new HashMap<>();
        boolean done,failed;
        StatusNote.Code phase=NONE;
        long nextQuery;
        ChunkPos lease;
        int loading;
        boolean fallback;
        Iterator<BlockPos.MutableBlockPos> search;
        BlockPos landing;
        Session(UUID id,UUID owner,Founding c){charter=id;player=owner;choice=c;}
    }
    private static Path path(ServerLevel w){return BookIO.directory(w).resolve(FILE);}
    private static Session session(ServerLevel w){return SESSIONS.computeIfAbsent(w,Accession::read);}
    private static Session read(ServerLevel w){
        Path file=path(w);
        if(Files.notExists(file,LinkOption.NOFOLLOW_LINKS))return LEGACY;
        try{
            BookIO.checkEnvelope(file);
            CompoundTag tag=NbtIo.readCompressed(file.toFile());
            return decode(tag,w.getSeed());
        }catch(IOException|RuntimeException ex){
            com.mojang.logging.LogUtils.getLogger().error("Dragonhold paused: unreadable founding record. Restore the matching charter.",ex);
            return DAMAGED;
        }
    }
    static Session decode(CompoundTag tag,long seed){
        BookIO.require(tag,Tag.TAG_LONG,"Seed");
        BookIO.require(tag,Tag.TAG_INT,"Version");
        BookIO.require(tag,Tag.TAG_BYTE,"Signed");
        if(tag.getInt("Version")!=1||tag.getLong("Seed")!=seed||!tag.hasUUID("Charter")||(tag.getByte("Signed")&~1)!=0)
            throw new IllegalArgumentException("Wrong world charter");
        var id=tag.getUUID("Charter");
        if(!tag.getBoolean("Signed")){
            if(tag.contains("Choice")||tag.hasUUID("Ruler"))throw new IllegalArgumentException("Inconsistent signature");
            return new Session(id,null,null);
        }
        int[] a=tag.getIntArray("Choice");
        if(!tag.hasUUID("Ruler")||a.length!=6)throw new IllegalArgumentException("Missing founding terms");
        var c=new Founding(a[0],a[1],a[2],a[3],a[4],a[5]);
        if(!c.valid())throw new IllegalArgumentException("Invalid founding terms");
        return new Session(id,tag.getUUID("Ruler"),c);
    }
    static CompoundTag encode(long seed,UUID id,UUID issuer,Founding c){
        var tag=new CompoundTag();
        tag.putLong("Seed",seed);tag.putInt("Version",1);tag.putUUID("Charter",id);
        tag.putBoolean("Signed",c!=null);
        if(c!=null){
            tag.putUUID("Ruler",issuer);
            tag.putIntArray("Choice",new int[]{c.house,c.egg,c.government,c.style,c.population,c.wealth});
        }
        return tag;
    }
    private static void write(ServerLevel w,UUID id,UUID issuer,Founding c)throws IOException{
        var folder=BookIO.directory(w);
        Files.createDirectories(folder);
        var expected=encode(w.getSeed(),id,issuer,c);
        var file=Files.createTempFile(folder,"accession-",".tmp");
        try{
            NbtIo.writeCompressed(expected,file.toFile());
            if(!expected.equals(NbtIo.readCompressed(file.toFile())))throw new IOException("Incomplete accession");
            TradeArchive.publish(file,path(w));
        }finally{Files.deleteIfExists(file);}
    }
    static void begin(ServerLevel w){
        var chart=Site.chart(w);
        if(!chart.fresh||!chart.continent||Opening.generator(w)!=Opening.ACTIVE||Opening.recorded(w)||
            !Files.notExists(path(w),LinkOption.NOFOLLOW_LINKS)||!Files.notExists(BookIO.directory(w).resolve("dragonhold.guard")))return;
        var id=UUID.randomUUID();
        try{
            write(w,id,null,null);
            SESSIONS.put(w,new Session(id,null,null));
        }catch(IOException ex){throw new IllegalStateException("Cannot issue the first charter",ex);}
    }
    static void clear(){SESSIONS.clear();}
    static boolean approved(ServerLevel world){return session(world).choice!=null;}
    static int style(ServerLevel w,int physical){
        var c=session(w).choice;
        return c!=null&&c.house==physical?c.style:0;
    }
    static boolean seed(ServerLevel world,Ledger ledger){
        var c=session(world).choice;
        if(c==null)return ledger.sim.founding==null;
        if(ledger.sim.founding!=null)return c.same(ledger.sim.founding);
        if(Opening.recorded(world)||ledger.sim.turn!=0||!ledger.sim.towns.isEmpty())return false;
        // The player may have left before the initial survey was attached.
        if(ledger.terrain==null)ledger.terrain=Terrain.start(world,Site.chart(world));
        ledger.sim.found(c,world.getSeed());
        ledger.sim.continent=true;
        ledger.setDirty();
        return true;
    }
    static boolean ruler(ServerPlayer p){
        return p.getUUID().equals(session(p.serverLevel().getServer().overworld()).player);
    }
    private static boolean protectedPlayer(Entity entity){
        if(!(entity instanceof ServerPlayer p)||p.level().dimension()!=Level.OVERWORLD)return false;
        var s=session(p.serverLevel());
        return protects(s,p.getUUID());
    }
    static boolean protects(Session s,UUID id){
        return s!=LEGACY&&s!=DAMAGED&&!s.done&&(s.choice==null||id.equals(s.player));
    }
    static void bind(IEventBus bus){
        bus.addListener(EventPriority.LOWEST,false,EggCare::placed);
        bus.addListener(EventPriority.HIGHEST,false,LivingAttackEvent.class,e->{
            if(protectedPlayer(e.getEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,LivingChangeTargetEvent.class,e->{
            if(protectedPlayer(e.getNewTarget()))e.setNewTarget(null);
        });
        bus.addListener(EventPriority.HIGHEST,false,PlayerInteractEvent.class,e->{
            if(e.isCancelable()&&protectedPlayer(e.getEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,AttackEntityEvent.class,e->{
            if(protectedPlayer(e.getEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,MobSpawnEvent.FinalizeSpawn.class,e->{
            if(e.getSpawnType()!=MobSpawnType.NATURAL||!(e.getEntity() instanceof Enemy)||
                    !(e.getLevel() instanceof ServerLevel w)||w.dimension()!=Level.OVERWORLD)return;
            var s=SESSIONS.get(w);
            if(s==null||s==LEGACY||s.done)return;
            for(var p:w.players())if(protectedPlayer(p)&&p.distanceToSqr(e.getX(),e.getY(),e.getZ())<128*128){
                e.setSpawnCancelled(true);return;
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->leave(e,true));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->leave(e,false));
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->leave(e,false));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&session(p.serverLevel().getServer().overworld())==DAMAGED)
                p.displayClientMessage(message(FOUND_DAMAGED),false);
        });
    }
    private static void leave(PlayerEvent event,boolean logout){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var w=p.serverLevel().getServer().overworld();
        var s=SESSIONS.get(w);
        if(s!=null&&s!=LEGACY&&s!=DAMAGED&&!s.done)reset(w,s,p.getUUID(),logout||p.level()!=w);
    }
    static void reset(ServerLevel w,Session s,UUID who,boolean relinquish){
        s.pins.remove(who);
        if(!who.equals(s.player))return;
        release(w,s);
        s.ticket=0;s.reminder=0;s.nextQuery=0;
        s.loading=0;s.failed=false;s.fallback=false;s.phase=NONE;
        if(relinquish&&s.choice==null)s.player=null;
    }
    private static int options(ServerLevel w){
        int mask=0;
        for(var site:Site.chart(w).sites)if(site.type()==0&&site.house()<8&&(site.house()==0||site.districts()))
            mask|=1<<site.house();
        return mask;
    }
    private static void freeze(Session s,ServerPlayer p){
        var pin=s.pins.computeIfAbsent(p.getUUID(),id->p.position());
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        if(p.distanceToSqr(pin)>.015625)p.connection.teleport(pin.x,pin.y,pin.z,p.getYRot(),p.getXRot());
    }
    static boolean waiting(ServerLevel w){
        var s=session(w);
        if(s==DAMAGED)return true;
        if(s==LEGACY||s.done||s.choice!=null)return false;
        for(var p:w.players()){
            if(p.isSpectator()||!p.isAlive())continue;
            if(s.player==null&&(w.getServer().isDedicatedServer()||Court.owner(p)))s.player=p.getUUID();
            freeze(s,p);
            if(!p.getUUID().equals(s.player))continue;
            if(s.ticket==0)s.ticket=newTicket(w);
            if(w.getGameTime()>=s.reminder)send(p,s);
        }
        return true;
    }
    public static Item egg(int kind){
        if(kind<1||kind>3||!ModList.get().isLoaded("iceandfire"))return Items.AIR;
        String key=switch(kind){case 1->"red";case 2->"blue";default->"electric";};
        Item item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse("iceandfire:dragonegg_"+key));
        return item==null?Items.AIR:item;
    }
    static boolean eggs(){return egg(1)!=Items.AIR&&egg(2)!=Items.AIR&&egg(3)!=Items.AIR;}
    public record Invite(long ticket,boolean ice,int mask,StatusNote.Code problem,Founding signed){
        public boolean locked(){return signed!=null;}
    }
    record Query(long ticket){}
    private static long newTicket(ServerLevel w){
        long ticket;do{ticket=w.random.nextLong();}while(ticket==0);return ticket;
    }
    private static void send(ServerPlayer p,Session s){
        Chronicle.prompt(p,s.done?new Invite(0,false,0,NONE,null):
            new Invite(s.ticket,eggs(),options(p.serverLevel()),s.phase,s.choice));
        s.reminder=p.serverLevel().getGameTime()+60L;
    }
    private static void update(ServerPlayer p,Session s,StatusNote.Code code){
        if(s.phase==code&&p.serverLevel().getGameTime()<s.reminder)return;
        s.phase=code;send(p,s);
    }
    static void query(ServerPlayer p,long ticket){
        var w=p.serverLevel();
        if(w.dimension()!=Level.OVERWORLD||ticket==0||w.getServer().getPlayerList().getPlayer(p.getUUID())!=p)return;
        var s=session(w);
        if(s.ticket!=ticket||!p.getUUID().equals(s.player)||w.getGameTime()<s.nextQuery||s.failed)return;
        s.nextQuery=w.getGameTime()+20L;
        send(p,s);
    }
    public static void check(long ticket){Chronicle.check(new Query(ticket));}
    record Choice(long ticket,int house,int egg,int government,int style,int population,int wealth){}
    public static volatile Invite invitation;
    public static Component problem(){
        var msg=invitation;
        return msg==null||msg.problem()==StatusNote.Code.NONE?null:message(msg.problem());
    }
    public static Component message(StatusNote.Code code){
        return Component.translatable("dragonkingdoms.status."+code.name().toLowerCase(Locale.ROOT));
    }
    public static void choose(long ticket,int house,int egg,int government,int style,int population,int wealth){
        var current=invitation;
        if(current!=null&&current.ticket==ticket){
            if(current.locked()){check(ticket);return;}
            invitation=new Invite(ticket,current.ice,current.mask,NONE,null);
        }
        Chronicle.elect(new Choice(ticket,house,egg,government,style,population,wealth));
    }
    static boolean accepts(Session s,UUID id,Choice q,int mask,boolean ice){
        return s!=LEGACY&&s.choice==null&&s.ticket!=0&&s.ticket==q.ticket&&id.equals(s.player)&&
             new Founding(q.house,q.egg,q.government,q.style,q.population,q.wealth).valid()&&
             (mask&(1<<q.house))!=0&&(ice||q.egg==0);
    }
    private static void refuse(ServerPlayer p,Session s,StatusNote.Code code){
        // Refusals belong to one submission. The recurring invitation must
        // never unlock a later, already-in-flight attempt with an old error.
        s.phase=code;send(p,s);s.phase=NONE;
    }
    static void receive(Invite packet){
        var current=invitation;
        if(current!=null&&current.ticket==packet.ticket&&current.problem!=NONE&&!packet.locked()&&packet.problem==NONE)return;
        invitation=packet;
    }
    private static boolean room(ServerPlayer p,boolean ice){
        return p.containerMenu==p.inventoryMenu&&p.containerMenu.getCarried().isEmpty()&&free(p)>=(ice?4:3);
    }
    static void sign(ServerPlayer p,Choice q){
        var w=p.serverLevel();
        if(w.dimension()!=Level.OVERWORLD||w.getServer().getPlayerList().getPlayer(p.getUUID())!=p||
           !p.isAlive()||p.isSpectator()||!Court.owner(p))return;
        var s=session(w);
        if(s==LEGACY||s.ticket!=q.ticket||!p.getUUID().equals(s.player)||s.failed)return;
        if(s.choice!=null){query(p,q.ticket);return;}
        if(w.noSave){refuse(p,s,FOUND_DISABLED);return;}
        boolean ice=eggs();
        if(!accepts(s,p.getUUID(),q,options(w),ice)){refuse(p,s,FOUND_INVALID);return;}
        if(!room(p,ice)){refuse(p,s,FOUND_NO_ROOM);return;}
        int egg=!ice?0:q.egg==0?1+w.random.nextInt(3):q.egg;
        var chosen=new Founding(q.house,egg,q.government,q.style,q.population,q.wealth);
        try{write(w,s.charter,s.player,chosen);}
        catch(IOException ex){refuse(p,s,FOUND_SAVE);return;}
        s.choice=chosen;s.pins.clear();
        if(q.style!=0)Site.chart(w).style(q.house,q.style);
        update(p,s,FOUND_ACCEPTED);
    }
    private static int free(ServerPlayer p){
        int n=0;for(var it:p.getInventory().items)if(it.isEmpty())n++;
        return n;
    }
    private static void release(ServerLevel w,Session s){
        if(s.lease!=null)w.getChunkSource().removeRegionTicket(ARRIVAL,s.lease,2,s.lease);
        s.lease=null;s.search=null;s.landing=null;
    }
    private static void complete(ServerPlayer p,Session s){
        release(p.serverLevel(),s);
        s.done=true;s.pins.clear();send(p,s);
    }
    private static boolean abort(ServerPlayer p,Session s,StatusNote.Code code){
        release(p.serverLevel(),s);
        s.failed=true;
        p.connection.disconnect(message(code));
        return true;
    }
    private static Site capital(ServerLevel w,Founding c){
        for(var site:Site.chart(w).sites)if(site.type()==0&&site.house()==c.house)return site;
        return null;
    }
    // Tickets request work, they never wait for it. Inspect only already loaded
    // chunks, spreading a blocked landing search over successive server ticks.
    private static boolean prepare(ServerLevel w,ServerPlayer player,Session s){
        var site=capital(w,s.choice);
        if(site==null)return abort(player,s,FOUND_SAVE);
        if(++s.loading>2400)return abort(player,s,FOUND_DELAY);
        if(s.lease==null){
            var anchor=site.waypoint();
            if(!s.fallback&&site.districts()){
                var court=CityPlan.of(site).first("court");
                if(court!=null)anchor=court.feet(site);
            }
            s.lease=new ChunkPos(anchor);
            s.search=BlockPos.spiralAround(anchor,10,Direction.EAST,Direction.SOUTH).iterator();
            w.getChunkSource().addRegionTicket(ARRIVAL,s.lease,2,s.lease);
            return true;
        }
        if(s.loading%60==0)w.getChunkSource().addRegionTicket(ARRIVAL,s.lease,2,s.lease);
        if(!Watch.loaded(w,s.lease.getMiddleBlockPosition(0),17))return true;
        for(int budget=32;budget>0&&s.search.hasNext();budget--){
            BlockPos pos=s.search.next().immutable();
            if(!w.getWorldBorder().isWithinBounds(pos))continue;
            if(site.house()==0)pos=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
            if(safe(w,pos)){
                s.landing=pos;return false;
            }
        }
        if(s.search.hasNext())return true;
        if(s.fallback||!site.districts())return abort(player,s,FOUND_UNSAFE);
        s.fallback=true;release(w,s);return true;
    }
    private static boolean safe(ServerLevel w,BlockPos pos){
        return w.getWorldBorder().isWithinBounds(pos)&&Watch.loaded(w,pos,1)&&Watch.clear(w,pos)&&
            w.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(pos).expandTowards(0,1,0)).isEmpty();
    }
    private static boolean checkpoint(ServerLevel world,ServerPlayer p,Session s,BlockPos pos){
        var server=world.getServer();
        try{
            var bag=p.getInventory().save(new ListTag());
            // Flush=false still writes players, level.dat and SavedData. A full
            // flush blocks on unrelated spawn-region generation at high view distance.
            if(!server.saveEverything(true,false,false))return false;
            var root=BookIO.directory(world).getParent();
            var saved=BookIO.savedPlayer(root,p.getUUID(),BookIO.integratedHost(p));
            if(saved==null||!verifies(saved,p.getUUID(),s.charter,bag)||!atLanding(saved,pos))return false;
            return recorded(world,s);
        }catch(IOException|RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().error("Failed to save the starting supplies",failure);
            return false;
        }
    }
    private static boolean recorded(ServerLevel world,Session s){
        try{
            var charter=decode(NbtIo.readCompressed(path(world).toFile()),world.getSeed());
            if(!s.charter.equals(charter.charter)||!s.player.equals(charter.player)||!s.choice.same(charter.choice))return false;
            var book=NbtIo.readCompressed(BookIO.directory(world).resolve(Ledger.KEY+".dat").toFile());
            var history=book.getCompound("data").getByteArray("History");
            var json=com.google.gson.JsonParser.parseString(new String(history,java.nio.charset.StandardCharsets.UTF_8));
            return s.choice.same(BookIO.JSON.fromJson(json.getAsJsonObject().get("founding"),Founding.class));
        }catch(IOException|RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().error("Failed to commit the starting supplies",failure);
            return false;
        }
    }
    static boolean atLanding(CompoundTag saved,BlockPos pos){
        var xyz=saved.getList("Pos",Tag.TAG_DOUBLE);
        return saved.getString("Dimension").equals("minecraft:overworld")&&xyz.size()==3&&
            Math.abs(xyz.getDouble(0)-pos.getX()-.5)<.001&&Math.abs(xyz.getDouble(1)-pos.getY()-.01)<.001&&
            Math.abs(xyz.getDouble(2)-pos.getZ()-.5)<.001;
    }
    static boolean verifies(CompoundTag saved,UUID who,UUID charter,ListTag bag){
        var tags=saved.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG);
        return saved.hasUUID("UUID")&&who.equals(saved.getUUID("UUID"))&&tags.hasUUID(MARK)&&charter.equals(tags.getUUID(MARK))
            &&bag.equals(saved.getList("Inventory",Tag.TAG_COMPOUND));
    }
    private static boolean receipt(ServerPlayer p,Session s){
        var tag=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return tag.hasUUID(MARK)&&s.charter.equals(tag.getUUID(MARK));
    }
    // A signed world's clock must not depend on the ruler remaining online.
    // Only a solitary recipient waits for their delivery before simulation.
    static boolean arrive(Watch watch){
        var w=watch.world;
        var s=session(w);
        if(s==LEGACY||s==DAMAGED||s.done||s.choice==null)return false;
        var p=w.getServer().getPlayerList().getPlayer(s.player);
        if(p==null||p.level()!=w||!p.isAlive()){
            release(w,s);return false;
        }
        if(s.failed)return true;
        var c=s.choice;
        if(watch.frontier==null||watch.court==null||!c.same(watch.frontier.sim.founding))
            return abort(p,s,FOUND_SAVE);
        if(receipt(p,s)){
            // A normal returning player may already have spent the grant.
            // Require the matching durable founding, never mint a replacement.
            if(!recorded(w,s))return abort(p,s,FOUND_SAVE);
            complete(p,s);return false;
        }
        freeze(s,p);
        if(s.ticket==0)s.ticket=newTicket(w);
        if(w.noSave){release(w,s);update(p,s,FOUND_DISABLED);return true;}
        if(!room(p,c.egg!=0)){release(w,s);update(p,s,FOUND_NO_ROOM);return true;}
        Item royal=egg(c.egg);
        if(c.egg!=0&&royal==Items.AIR)return abort(p,s,FOUND_EGG_MISSING);
        if(s.landing!=null&&!safe(w,s.landing))s.landing=null;
        if(s.landing==null){
            update(p,s,FOUND_PREPARING);
            if(prepare(w,p,s))return true;
            update(p,s,FOUND_CHECKING);return true;
        }
        var capital=capital(w,c);
        var pos=s.landing;
        watch.court.recognize(p);watch.frontier.changed();
        if(!deliver(p,s,pos,180+90*capital.turn(),royal))return abort(p,s,FOUND_SAVE);
        p.inventoryMenu.broadcastChanges();
        complete(p,s);
        p.displayClientMessage(Component.translatable("dragonkingdoms.founded",
            Component.translatable("dragonkingdoms.atlas.realm."+c.house),
            Component.translatable("dragonkingdoms.rule."+c.government)),false);
        return false;
    }
    // The disconnect path may itself save the current player. Undo the entire
    // tentative player handoff first if persistence or read-back failed.
    record Prior(Vec3 location,float yaw,float pitch,net.minecraft.resources.ResourceKey<Level> dimension,
                 BlockPos spawn,float angle,boolean forced,ListTag inventory,CompoundTag personal){
        Prior(ServerPlayer p){
            this(p.position(),p.getYRot(),p.getXRot(),p.getRespawnDimension(),p.getRespawnPosition(),
                p.getRespawnAngle(),p.isRespawnForced(),p.getInventory().save(new ListTag()),
                p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).copy());
        }
        void restore(ServerPlayer p){
            p.getInventory().load(inventory);p.getInventory().setChanged();
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG,personal);
            p.setRespawnPosition(dimension,spawn,angle,forced,false);
            p.teleportTo(p.serverLevel(),location.x,location.y,location.z,yaw,pitch);
            p.inventoryMenu.broadcastChanges();
        }
    }
    static boolean deliver(ServerPlayer p,Session s,BlockPos pos,float facing,Item royal){
        var w=p.serverLevel();
        var c=s.choice;
        if(w.noSave||receipt(p,s)||!room(p,c.egg!=0))return false;
        var before=new Prior(p);boolean committed=false;
        try{
            var persisted=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            p.stopRiding();
            p.teleportTo(w,pos.getX()+.5,pos.getY()+.01,pos.getZ()+.5,facing,0);
            p.setRespawnPosition(Level.OVERWORLD,pos,p.getYRot(),true,false);
            p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
            var bag=p.getInventory();
            for(var stack:List.of(new ItemStack(Items.BREAD,6+3*c.wealth),new ItemStack(Items.OAK_LOG,4+4*c.wealth),
                    new ItemStack(Mint.coin(Wallet.SILVER),1+c.wealth)))bag.setItem(bag.getFreeSlot(),stack);
            if(c.egg!=0)bag.setItem(bag.getFreeSlot(),new ItemStack(royal));
            persisted.putUUID(MARK,s.charter);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
            bag.setChanged();
            committed=checkpoint(w,p,s,pos);
            return committed;
        }finally{
            if(!committed)before.restore(p);
        }
    }
}
