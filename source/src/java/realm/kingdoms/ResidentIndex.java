package realm.kingdoms;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.nbt.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Pre-1.2.1 census bits have no UUID and do not distinguish a dead villager from a traveller.
 * On a legacy save only, read the existing entity-region headers and entity tags once.
 * Never open a level chunk or create, edit or lock a region. A failed or racing scan is
 * inconclusive: unknown houses stay reserved. Only identity and home evidence leaves the worker.
 */
final class ResidentIndex {
    private FutureTask<Snapshot> pending;
    private boolean attempted;
    // A legacy resident can die between the disk snapshot and its adoption
    // on the server. The confirmed death supersedes that stale live UUID.
    private final Map<UUID,Long> deaths=new HashMap<>();
    void death(UUID id,long now){if(checking())deaths.putIfAbsent(id,now);}
    Long deathTime(UUID id){return deaths.get(id);}
    static final int STRIDE=12;
    static boolean fixed(int k){return k>=3*STRIDE&&k<512;}
    static int site(CompoundTag data){
        return data.contains("DragonholdSite",Tag.TAG_INT)?data.getInt("DragonholdSite"):-1;
    }
    static int slot(LivingEntity v){
        var data=v.getPersistentData();
        if(data.contains("DragonholdLot"))return -1;
        if(data.contains("DragonholdSettler",Tag.TAG_INT)){
            int k=data.getInt("DragonholdSettler");
            return border(k)?k:-1;
        }
        if(data.contains("DragonholdHome",Tag.TAG_INT)){
            int k=data.getInt("DragonholdHome");
            return fixed(k)&&k/STRIDE==site(data)?k:-1;
        }
        return -1;
    }
    /** Release 1.2.0 only wrote the site number on a fixed villager. Match
     * the original overworld memories against that site's rotated blueprint.
     * A current position, display name or profession is never proof of identity. */
    record Hint(int key,int explicit,BlockPos bed,BlockPos work){
        int resolve(Site place,List<Blueprint.Bed> beds){
            if(key!=place.key())return -1;
            int start=key*STRIDE;
            if(explicit!=-1)return explicit>=start&&explicit<start+beds.size()?explicit:-1;
            if(bed==null&&work==null)return -1;
            int found=-1;
            for(int i=0;i<beds.size();i++){
                var b=beds.get(i);
                if(bed!=null&&!bed.equals(place.at(b.bedX(),b.floor()+1,b.bedZ())))continue;
                if(work!=null&&!work.equals(place.at(b.jobX(),b.floor()+1,b.jobZ())))continue;
                if(found>=0)return -1;
                found=start+i;
            }
            return found;
        }
    }
    static final class Snapshot {
        final Map<Integer,UUID> settlers=new HashMap<>();
        final Map<UUID,Hint> fixed=new HashMap<>();
        final Set<Integer> disputed=new HashSet<>();
        final Set<UUID> archived=new HashSet<>();
        void include(UUID id,CompoundTag data,BlockPos home,BlockPos job,boolean loaded){
            if(data.contains("DragonholdLot"))return;
            int key=site(data);
            if(key<3||key>511/STRIDE)return;
            int slot=data.contains("DragonholdHome",Tag.TAG_INT)?data.getInt("DragonholdHome"):-1;
            if(data.contains("DragonholdHome")&&!ResidentIndex.fixed(slot)){disputed.add(key);return;}
            if(!loaded)archived.add(id);
            var hint=new Hint(key,slot,home,job);
            var old=fixed.put(id,hint);
            if(old!=null&&!old.equals(hint)&&(!loaded||old.key!=key)){
                disputed.add(key);disputed.add(old.key);
            }
        }
        void loaded(LivingEntity v){
            var data=v.getPersistentData();
            if(site(data)<3)return;
            var brain=v.getBrain();
            include(v.getUUID(),data,overworld(brain.getMemory(MemoryModuleType.HOME)),
                overworld(brain.getMemory(MemoryModuleType.JOB_SITE)),true);
        }
    }
    private static BlockPos overworld(Optional<GlobalPos> value){
        return value.filter(p->p.dimension()==Level.OVERWORLD).map(GlobalPos::pos).orElse(null);
    }
    private static BlockPos memory(CompoundTag memories,String type){
        var tag=memories.getCompound(type).getCompound("value");
        if(!"minecraft:overworld".equals(tag.getString("dimension")))return null;
        int[] pos=tag.getIntArray("pos");
        return pos.length==3?new BlockPos(pos[0],pos[1],pos[2]):null;
    }
    static final int SLOT_END=512+8*(LandGrid.PARCELS+1);
    static boolean border(int k){return k>=520&&k<SLOT_END&&(k-512)%8<6;}
    boolean checking(){return !attempted||pending!=null;}
    void cancel(){if(pending!=null)pending.cancel(true);}
    void check(ServerLevel world,Census book){
        if(!attempted){
            attempted=true;
            if(!book.unknown()){deaths.clear();return;}
            Set<Path> folders=new LinkedHashSet<>();
            var root=world.getServer().getWorldPath(LevelResource.ROOT);
            for(var key:List.of(Level.OVERWORLD,Level.NETHER,Level.END))
                folders.add(DimensionType.getStorageFolder(key,root).resolve("entities"));
            for(var dim:world.getServer().getAllLevels())
                folders.add(DimensionType.getStorageFolder(dim.dimension(),root).resolve("entities"));
            pending=new FutureTask<>(()->scan(folders));
            var reader=new Thread(pending,"Dragonhold legacy census");
            reader.setDaemon(true);reader.setPriority(Thread.MIN_PRIORITY);reader.start();
        }
        if(pending==null||!pending.isDone())return;
        try{
            var old=pending.get();
            var loaded=new ArrayList<LivingEntity>();
            var unresolved=new HashSet<Integer>();
            for(var dim:world.getServer().getAllLevels())
                for(var e:dim.getAllEntities())if(e instanceof LivingEntity v&&v.isAlive()&&
                    (v.getType()==net.minecraft.world.entity.EntityType.VILLAGER||v instanceof Human)){
                    int k=slot(v);
                    if(border(k)&&!v.getUUID().equals(old.settlers.get(k)))unresolved.add(k);
                    old.loaded(v);
                    if(site(v.getPersistentData())>=3)loaded.add(v);
                }
            book.completeIndex(old.settlers,unresolved);
            for(Site place:Site.chart(world).sites)if(place.house()!=0)
                book.completeSite(place,old,world.getGameTime());
            // A site-only 1.2.0 record regains the fixed slot only after
            // the archived identity agrees with the original bed or job.
            for(var v:loaded)book.residence(v);
        }catch(InterruptedException ex){Thread.currentThread().interrupt();}
        catch(ExecutionException|CancellationException ex){book.unverified=true;}
        finally{pending=null;deaths.clear();}
    }
    private static void readEntity(CompoundTag tag,Snapshot matches,int level)throws IOException{
        if(level>32)throw new IOException("Nested passengers");
        var data=tag.getCompound("ForgeData");
        String type=tag.getString("id");
        if((type.equals("minecraft:villager")||type.equals("dragonkingdoms:human"))&&
                (!tag.contains("Health")||tag.getFloat("Health")>0)){
            int slot=data.getInt("DragonholdSettler");
            if(border(slot)){
                if(!tag.hasUUID("UUID"))throw new IOException("Missing settler identity");
                var id=tag.getUUID("UUID");
                var prior=matches.settlers.putIfAbsent(slot,id);
                if(prior!=null&&!prior.equals(id))throw new IOException("Conflicting settler identities");
            }else if(data.contains("DragonholdSite")||data.contains("DragonholdHome")){
                if(site(data)<3||!tag.hasUUID("UUID"))throw new IOException("Unidentified fixed resident");
                var memories=tag.getCompound("Brain").getCompound("memories");
                matches.include(tag.getUUID("UUID"),data,memory(memories,"minecraft:home"),
                    memory(memories,"minecraft:job_site"),false);
            }
        }
        var passengers=tag.contains("Passengers")?BookIO.list(tag,"Passengers",Tag.TAG_COMPOUND):new ListTag();
        for(int i=0;i<passengers.size();i++)readEntity(passengers.getCompound(i),matches,level+1);
    }
    static Snapshot scan(Collection<Path> folders)throws IOException{
        var found=new Snapshot();
        for(Path folder:folders){
            if(Files.notExists(folder))continue;
            if(!Files.isDirectory(folder,LinkOption.NOFOLLOW_LINKS))throw new IOException("Unknown entity location");
            try(var files=Files.newDirectoryStream(folder,"r.*.*.mca")){
                for(var path:files)read(path,found);
            }
        }
        return found;
    }
    private static void read(Path path,Snapshot matches)throws IOException{
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Unknown entity file");
        var stamp=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        // The vanilla IO worker touches zero-length region files even on a read miss.
        if(stamp.size()==0)return;
        if(stamp.size()<8192)throw new IOException("Truncated entity header");
        try(RandomAccessFile file=new RandomAccessFile(path.toFile(),"r")){
            // One header read per region avoids thousands of small disk operations.
            byte[] header=new byte[4096];file.readFully(header);
            int[] offsets=new int[1024];
            java.nio.ByteBuffer.wrap(header).asIntBuffer().get(offsets);
            for(int entry:offsets){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                if(entry==0)continue;
                long sector=(entry>>>8)*4096L;
                if(sector<8192||sector+5>file.length())throw new EOFException();
                file.seek(sector);int size=file.readInt()-1;int codec=file.readUnsignedByte();
                if(size<1||size>1044480||size+5>(entry&255)*4096||sector+5+size>file.length())
                    throw new IOException("Unknown entity storage");
                byte[] raw=new byte[size];file.readFully(raw);
                var bytes=new ByteArrayInputStream(raw);
                try(var in=new DataInputStream(new BufferedInputStream(switch(codec){
                    case 1->new GZIPInputStream(bytes);
                    case 2->new InflaterInputStream(bytes);
                    case 3->bytes;
                    default->throw new IOException("External entity record");
                }))){
                    var root=NbtIo.read(in,new NbtAccounter(16L*1024*1024));
                    if(!root.contains("Entities",Tag.TAG_LIST))throw new IOException("Unknown entities");
                    var entities=BookIO.list(root,"Entities",Tag.TAG_COMPOUND);
                    for(int i=0;i<entities.size();i++)readEntity(entities.getCompound(i),matches,0);
                }
            }
        }
        var current=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(stamp.size()!=current.size()||!stamp.lastModifiedTime().equals(current.lastModifiedTime()))
            throw new IOException("Entity data changed during survey");
    }
}
