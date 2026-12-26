package realm.kingdoms;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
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
    private static final Session LEGACY=new Session(null,null,null);
    static final class Session {
        final UUID charter;
        UUID player;
        volatile Founding choice;
        long ticket,reminder;
        Vec3 pin;
        boolean done;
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
            throw new IllegalStateException("Unreadable founding record. Keep the world and its original charter together.",ex);
        }
    }
    static Session decode(CompoundTag tag,long seed){
        BookIO.require(tag,Tag.TAG_LONG,"Seed");
        BookIO.require(tag,Tag.TAG_INT,"Version");
        BookIO.require(tag,Tag.TAG_BYTE,"Signed");
        if(tag.getInt("Version")!=1||tag.getLong("Seed")!=seed||!tag.hasUUID("Charter"))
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
        return s!=LEGACY&&!s.done&&(s.player==null||s.player.equals(p.getUUID()));
    }
    static void bind(IEventBus bus){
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
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&protectedPlayer(p)){
                var s=session(p.serverLevel());s.pin=null;s.ticket=0;s.reminder=0;
                if(s.choice==null)s.player=null;
            }
        });
    }
    private static int options(ServerLevel w){
        int mask=0;
        for(var site:Site.chart(w).sites)if(site.type()==0&&site.house()<8&&(site.house()==0||site.districts()))
            mask|=1<<site.house();
        return mask;
    }
    private static void freeze(Session s,ServerPlayer p){
        if(s.pin==null)s.pin=p.position();
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        if(p.distanceToSqr(s.pin)>.015625)p.connection.teleport(s.pin.x,s.pin.y,s.pin.z,p.getYRot(),p.getXRot());
    }
    static boolean waiting(ServerLevel w){
        var s=session(w);
        if(s==LEGACY||s.choice!=null)return false;
        for(var p:w.players()){
            if(p.isSpectator()||!p.isAlive())continue;
            if(s.player==null&&(w.getServer().isDedicatedServer()||Court.owner(p)))s.player=p.getUUID();
            if(!p.getUUID().equals(s.player))continue;
            freeze(s,p);
            if(s.ticket==0||p.tickCount>=s.reminder){
                if(s.ticket==0)do{s.ticket=w.random.nextLong();}while(s.ticket==0);
                Chronicle.prompt(p,new Invite(s.ticket,eggs(),options(w),StatusNote.Code.NONE));
                s.reminder=p.tickCount+60L;
            }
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
    public record Invite(long ticket,boolean ice,int mask,StatusNote.Code problem){}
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
        if(current!=null&&current.ticket==ticket)invitation=new Invite(ticket,current.ice,current.mask,StatusNote.Code.NONE);
        Chronicle.elect(new Choice(ticket,house,egg,government,style,population,wealth));
    }
    static boolean accepts(Session s,UUID id,Choice q,int mask,boolean ice){
        return s!=LEGACY&&s.choice==null&&s.ticket!=0&&s.ticket==q.ticket&&id.equals(s.player)&&
             new Founding(q.house,q.egg,q.government,q.style,q.population,q.wealth).valid()&&
             (mask&(1<<q.house))!=0&&(ice||q.egg==0);
    }
    private static void refuse(ServerPlayer p,Session s,StatusNote.Code code){
        Chronicle.prompt(p,new Invite(s.ticket,eggs(),options(p.serverLevel()),code));
    }
    static void sign(ServerPlayer p,Choice q){
        var w=p.serverLevel();
        if(w.dimension()!=Level.OVERWORLD||w.getServer().getPlayerList().getPlayer(p.getUUID())!=p||
           !p.isAlive()||p.isSpectator()||!Court.owner(p))return;
        var s=session(w);
        if(s==LEGACY||s.choice!=null||s.ticket!=q.ticket||!p.getUUID().equals(s.player))return;
        boolean ice=eggs();
        if(!accepts(s,p.getUUID(),q,options(w),ice)){refuse(p,s,FOUND_INVALID);return;}
        if(p.containerMenu!=p.inventoryMenu||!p.containerMenu.getCarried().isEmpty()||free(p)<(ice?4:3)){refuse(p,s,FOUND_NO_ROOM);return;}
        int egg=!ice?0:q.egg==0?1+w.random.nextInt(3):q.egg;
        var chosen=new Founding(q.house,egg,q.government,q.style,q.population,q.wealth);
        try{write(w,s.charter,s.player,chosen);}
        catch(IOException ex){refuse(p,s,FOUND_SAVE);return;}
        s.choice=chosen;
        if(q.style!=0)Site.chart(w).style(q.house,q.style);
    }
    private static int free(ServerPlayer p){
        int n=0;for(var it:p.getInventory().items)if(it.isEmpty())n++;
        return n;
    }
    private static BlockPos landing(ServerLevel w,Site site){
        var gate=site.waypoint();
        if(site.districts()){
            var court=CityPlan.of(site).first("court");
            if(court!=null)gate=court.feet(site);
        }
        // Never place a block, relocate a resident or force a permanent ticket.
        for(int pass=0;pass<2;pass++){
            var anchor=pass==0?gate:site.waypoint();
            for(int r=0;r<=10;r++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
                var pos=anchor.offset(dx,0,dz);
                if(!w.getWorldBorder().isWithinBounds(pos))continue;
                if(site.house()==0)pos=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
                if(Watch.clear(w,pos)&&w.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(pos).expandTowards(0,1,0)).isEmpty())return pos;
            }
        }
        return null;
    }
    private static boolean checkpoint(ServerLevel world,ServerPlayer p,UUID charter){
        var server=world.getServer();
        try{
            var bag=p.getInventory().save(new ListTag());
            server.saveEverything(true,true,false);
            var root=BookIO.directory(world).getParent();
            boolean host=server.isSingleplayerOwner(p.getGameProfile());
            var path=host?root.resolve("level.dat"):root.resolve("playerdata").resolve(p.getUUID()+".dat");
            var saved=NbtIo.readCompressed(path.toFile());
            if(host)saved=saved.getCompound("Data").getCompound("Player");
            return verifies(saved,p.getUUID(),charter,bag);
        }catch(IOException|RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().error("Failed to commit the starting supplies",failure);
            return false;
        }
    }
    static boolean verifies(CompoundTag saved,UUID who,UUID charter,ListTag bag){
        var tags=saved.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG);
        return saved.hasUUID("UUID")&&who.equals(saved.getUUID("UUID"))&&tags.hasUUID(MARK)&&charter.equals(tags.getUUID(MARK))
            &&bag.equals(saved.getList("Inventory",Tag.TAG_COMPOUND));
    }
    static boolean arrive(Watch watch){
        var w=watch.world;
        var s=session(w);
        if(s==LEGACY||s.done||s.choice==null)return false;
        var p=w.getServer().getPlayerList().getPlayer(s.player);
        if(p==null||p.level()!=w)return false;
        var persisted=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if(persisted.hasUUID(MARK)&&s.charter.equals(persisted.getUUID(MARK))){
            s.done=true;Chronicle.prompt(p,new Invite(0,false,0,StatusNote.Code.NONE));return false;
        }
        var c=s.choice;
        if(watch.frontier==null||watch.court==null||!c.same(watch.frontier.sim.founding)){
            p.connection.disconnect(message(FOUND_SAVE));return true;
        }
        var capital=watch.chart.sites.stream().filter(v->v.type()==0&&v.house()==c.house).findFirst().orElseThrow();
        BlockPos pos=landing(w,capital);
        if(pos==null){p.connection.disconnect(message(FOUND_UNSAFE));return true;}
        Item royal=egg(c.egg);
        if(c.egg!=0&&royal==Items.AIR){p.connection.disconnect(message(FOUND_EGG_MISSING));return true;}
        if(p.containerMenu!=p.inventoryMenu||!p.containerMenu.getCarried().isEmpty()||free(p)<(c.egg==0?3:4)){
            freeze(s,p);
            if(s.ticket==0||p.tickCount>=s.reminder){
                if(s.ticket==0)s.ticket=1;
                refuse(p,s,FOUND_NO_ROOM);s.reminder=p.tickCount+60L;
            }
            return true;
        }
        p.stopRiding();
        p.teleportTo(w,pos.getX()+.5,pos.getY()+.01,pos.getZ()+.5,180+90*capital.turn(),0);
        p.setRespawnPosition(Level.OVERWORLD,pos,p.getYRot(),true,false);
        p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
        var bag=p.getInventory();
        for(var stack:List.of(new ItemStack(Items.BREAD,6+3*c.wealth),new ItemStack(Items.OAK_LOG,4+4*c.wealth),
                new ItemStack(Mint.coin(Wallet.SILVER),1+c.wealth)))bag.setItem(bag.getFreeSlot(),stack);
        if(c.egg!=0)bag.setItem(bag.getFreeSlot(),new ItemStack(royal));
        persisted.putUUID(MARK,s.charter);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
        bag.setChanged();
        watch.court.recognize(p);watch.frontier.changed();
        // The player must not be able to place the egg until both the marker
        // and all starting stacks are present in the actual restoration source.
        if(!checkpoint(w,p,s.charter)){
            p.connection.disconnect(message(FOUND_SAVE));return true;
        }
        p.inventoryMenu.broadcastChanges();
        s.done=true;Chronicle.prompt(p,new Invite(0,false,0,StatusNote.Code.NONE));
        p.displayClientMessage(Component.translatable("dragonkingdoms.founded",
            Component.translatable("dragonkingdoms.atlas.realm."+c.house),
            Component.translatable("dragonkingdoms.rule."+c.government)),false);
        return false;
    }
}
