package realm.kingdoms;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;

/** Admission is complete when the first verified ledger appears. There is no
 * second marker to become inconsistent with its roster, supplies or claims. */
final class Enrollment {
    private Enrollment(){}
    static Ledger commit(ServerLevel w,Site.Atlas atlas)throws IOException{
        Path dir=BookIO.directory(w),book=dir.resolve(Ledger.KEY+".dat");
        Files.createDirectories(dir);
        if(!Files.notExists(book,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Frontier ledger already present");
        var ledger=new Ledger();
        if(!atlas.reference())ledger.terrain=Terrain.start(w,atlas);
        existing(dir.resolveSibling("region"),ledger);
        Path pending=Files.createTempFile(dir,Ledger.KEY+"-",".pending");
        try{
            ledger.setDirty();ledger.save(pending.toFile());
            var stored=NbtIo.readCompressed(pending.toFile()).getCompound("data");
            if(!stored.equals(ledger.save(new CompoundTag())))throw new IOException("Incomplete frontier ledger");
            Ledger.read(stored);
            // Same directory, no replace. A failed write or cancelled retry
            // cannot install an empty ledger over a pre-existing account.
            Files.move(pending,book);
        }finally{Files.deleteIfExists(pending);}
        w.getDataStorage().set(Ledger.KEY,ledger);
        return ledger;
    }

    /** Only read the 4 KiB offset table of each region intersecting the atlas.
     * A present chunk reserves its entire four-by-four candidate. This is an
     * early exclusion, never permission to build: all 16 first-decoration
     * events are still required on site, including unsaved or partial regions. */
    private static void existing(Path dir,Ledger ledger){
        var header=ByteBuffer.allocate(4096);
        for(int rx=-8;rx<8;rx++)for(int rz=-8;rz<8;rz++){
            Path file=dir.resolve("r."+rx+"."+rz+".mca");
            if(Files.notExists(file,LinkOption.NOFOLLOW_LINKS))continue;
            try(var input=FileChannel.open(file,StandardOpenOption.READ)){
                header.clear();
                while(header.hasRemaining())
                    if(input.read(header)<=0)throw new IOException("Incomplete offset table "+file.getFileName());
            }catch(IOException unavailable){
                // A partial or locked region cannot authorise construction.
                // Other regions can still host new towns.
                com.mojang.logging.LogUtils.getLogger().warn("Skipping unavailable region {}",file.getFileName());
                for(int x=0;x<8;x++)for(int z=0;z<8;z++)reserve(ledger,rx*8+x,rz*8+z);
                continue;
            }
            header.flip();
            for(int i=0;i<1024;i++)if(header.getInt()!=0)
                reserve(ledger,rx*8+i%32/4,rz*8+i/128);
        }
    }
    private static void reserve(Ledger ledger,int tx,int tz){
        int x=tx*64+32,z=tz*64+32;
        if(Survey.inRange(x,z))ledger.occupied.set(Survey.tile(x,z));
    }
}
