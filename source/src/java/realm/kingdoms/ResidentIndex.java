package realm.kingdoms;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Pre-1.2.1 census bits have no UUID and do not distinguish a dead villager from a traveller.
 * On a legacy save only, read the existing entity-region headers and entity tags once.
 * Never open a level chunk or create, edit or lock a region. A failed or racing scan is
 * inconclusive: unknown houses stay reserved. Only the index of settler IDs leaves the worker.
 */
final class ResidentIndex {
    private FutureTask<Map<Integer,UUID>> pending;
    private boolean attempted;
    static int slot(Villager v){
        var data=v.getPersistentData();
        if(data.contains("DragonholdSettler"))return data.getInt("DragonholdSettler");
        if(data.contains("DragonholdHome"))return data.getInt("DragonholdHome");
        return -1;
    }
    static boolean border(int k){return k>=520&&k<512+8*(Expanse.LIMIT+1)&&(k-512)%8<6;}
    void cancel(){if(pending!=null)pending.cancel(true);}
    void check(ServerLevel world,Census book){
        if(!attempted){
            attempted=true;
            if(!book.unknown())return;
            List<Path> folders=new ArrayList<>();
            var root=world.getServer().getWorldPath(LevelResource.ROOT);
            for(var dim:world.getServer().getAllLevels())
                folders.add(DimensionType.getStorageFolder(dim.dimension(),root).resolve("entities"));
            pending=new FutureTask<>(()->scan(folders));
            var reader=new Thread(pending,"Dragonhold legacy census");
            reader.setDaemon(true);reader.setPriority(Thread.MIN_PRIORITY);reader.start();
        }
        if(pending==null||!pending.isDone())return;
        try{
            var old=pending.get();
            for(var dim:world.getServer().getAllLevels())
                for(var e:dim.getAllEntities())if(e instanceof Villager v&&v.isAlive())book.adopt(v);
            book.completeIndex(old);
        }catch(InterruptedException ex){Thread.currentThread().interrupt();}
        catch(ExecutionException|CancellationException ex){book.unverified=true;}
        finally{pending=null;}
    }
    private static void readEntity(CompoundTag tag,Map<Integer,UUID> matches,int level)throws IOException{
        if(level>32)throw new IOException("Nested passengers");
        int slot=tag.getCompound("ForgeData").getInt("DragonholdSettler");
        if(border(slot)&&(!tag.contains("Health")||tag.getFloat("Health")>0)){
            if(!tag.hasUUID("UUID"))throw new IOException("Missing settler identity");
            matches.put(slot,tag.getUUID("UUID"));
        }
        var passengers=tag.getList("Passengers",Tag.TAG_COMPOUND);
        for(int i=0;i<passengers.size();i++)readEntity(passengers.getCompound(i),matches,level+1);
    }
    static Map<Integer,UUID> scan(List<Path> folders)throws IOException{
        Map<Integer,UUID> found=new HashMap<>();
        for(Path folder:folders){
            if(Files.notExists(folder))continue;
            if(!Files.isDirectory(folder,LinkOption.NOFOLLOW_LINKS))throw new IOException("Unknown entity location");
            try(var files=Files.newDirectoryStream(folder,"r.*.*.mca")){
                for(var path:files)read(path,found);
            }
        }
        return found;
    }
    private static void read(Path path,Map<Integer,UUID> matches)throws IOException{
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
                    var entities=root.getList("Entities",Tag.TAG_COMPOUND);
                    for(int i=0;i<entities.size();i++)readEntity(entities.getCompound(i),matches,0);
                }
            }
        }
        var current=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(stamp.size()!=current.size()||!stamp.lastModifiedTime().equals(current.lastModifiedTime()))
            throw new IOException("Entity data changed during survey");
    }
}
