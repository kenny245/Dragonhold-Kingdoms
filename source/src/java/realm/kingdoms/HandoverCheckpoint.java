package realm.kingdoms;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;

/**
 * A save event merely schedules verification. Only acknowledge a marker
 * read back from the file that will restore that specific actor. The worker
 * receives immutable addresses, never a world, entity or live inventory.
 */
final class HandoverCheckpoint {
    private enum Kind { OWNER, PLAYER, RESIDENT, POST }
    private record Probe(UUID id,long limit,Kind kind,ChunkPos chunk){}
    private CompletableFuture<Map<UUID,Long>> pending;
    private int offset;

    void schedule(ServerLevel level,UUID book,Map<UUID,Long> heads,Map<UUID,Long> confirmed){
        if(pending!=null||heads.isEmpty())return;
        var probes=new ArrayList<Probe>();
        var ids=new ArrayList<>(heads.keySet());
        for(int i=0;i<ids.size()&&probes.size()<64;i++){
            offset=Math.floorMod(offset,ids.size());
            var id=ids.get(offset++);
            long limit=heads.get(id);
            if(confirmed.getOrDefault(id,0L)>=limit)continue;
            var p=level.getServer().getPlayerList().getPlayer(id);
            if(p!=null)probes.add(new Probe(id,limit,Court.owner(p)?Kind.OWNER:Kind.PLAYER,null));
            else if(level.getEntity(id) instanceof Human h&&h.isAlive())
                probes.add(new Probe(id,limit,h.resident()?Kind.RESIDENT:Kind.POST,h.chunkPosition()));
        }
        if(probes.isEmpty())return;
        Path root=BookIO.directory(level).getParent();
        pending=CompletableFuture.supplyAsync(()->verify(root,book,probes));
    }
    void collect(Map<UUID,Long> confirmed){
        if(pending==null||!pending.isDone())return;
        if(!pending.isCompletedExceptionally())
            pending.join().forEach((id,n)->confirmed.merge(id,n,Math::max));
        pending=null;
    }
    private static Map<UUID,Long> verify(Path root,UUID book,List<Probe> probes){
        var result=new HashMap<UUID,Long>();
        Map<UUID,String> bags=null;
        for(var probe:probes)try{
            CompoundTag data;
            if(probe.kind==Kind.POST){
                if(bags==null){
                    bags=new HashMap<>();
                    var file=root.resolve("data").resolve(Census.KEY+".dat");
                    if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))continue;
                    var bytes=NbtIo.readCompressed(file.toFile()).getCompound("data").getByteArray("People");
                    var people=BookIO.JSON.fromJson(BookIO.json(bytes,1,"records","sequence"),People.class);
                    people.rebuild();
                    for(var candidate:probes)if(candidate.kind==Kind.POST){
                        var person=people.get(candidate.id);
                        if(person!=null&&person.living()&&person.site<0&&person.belongings!=null)
                            bags.put(candidate.id,person.belongings);
                    }
                }
                String bag=bags.get(probe.id);
                if(bag==null)continue;
                data=TagParser.parseTag(bag);
            }else if(probe.kind==Kind.RESIDENT){
                data=resident(root,probe);
                if(data==null)continue;
            }else{
                boolean owner=probe.kind==Kind.OWNER;
                var file=owner?root.resolve("level.dat"):root.resolve("playerdata").resolve(probe.id+".dat");
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))continue;
                var tag=NbtIo.readCompressed(file.toFile());
                if(owner)tag=tag.getCompound("Data").getCompound("Player");
                if(!tag.hasUUID("UUID")||!probe.id.equals(tag.getUUID("UUID")))continue;
                data=tag.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG);
            }
            var mark=data.getCompound(PrivateTrade.MARK);
            long stamp=mark.getLong("Id");
            if(stamp>0&&stamp<=probe.limit&&mark.hasUUID("World")&&book.equals(mark.getUUID("World")))
                result.put(probe.id,stamp);
        }catch(Exception uncertain){
            // Missing, racing or unreadable actor data never authorizes pruning.
        }
        return result;
    }
    // Probe just the indexed entity chunk. Do not open a Minecraft RegionFile
    // (even a read miss can create one). Skip external storage and passengers.
    private static CompoundTag resident(Path root,Probe probe)throws IOException{
        int x=probe.chunk.x,z=probe.chunk.z;
        var file=root.resolve("entities").resolve("r."+(x>>5)+"."+(z>>5)+".mca");
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return null;
        try(var in=new RandomAccessFile(file.toFile(),"r")){
            int at=((x&31)+(z&31)*32)*4;
            in.seek(at);int entry=in.readInt();
            long sector=(entry>>>8)*4096L;
            if(sector<8192||sector+5>in.length())return null;
            in.seek(sector);int size=in.readInt()-1,codec=in.readUnsignedByte();
            if(size<1||size>1044480||size+5>(entry&255)*4096||sector+5+size>in.length())return null;
            byte[] raw=new byte[size];in.readFully(raw);
            in.seek(at);if(in.readInt()!=entry)return null;
            var input=new ByteArrayInputStream(raw);
            try(var stream=new DataInputStream(new BufferedInputStream(switch(codec){
                case 1->new GZIPInputStream(input);
                case 2->new InflaterInputStream(input);
                case 3->input;
                default->throw new IOException("Unsupported entity storage");
            }))){
                var chunk=NbtIo.read(stream,new NbtAccounter(16L*1024*1024));
                if(stream.read()!=-1||!Arrays.equals(chunk.getIntArray("Position"),new int[]{x,z}))return null;
                for(var row:BookIO.list(chunk,"Entities",Tag.TAG_COMPOUND)){
                    var tag=(CompoundTag)row;
                    if("dragonkingdoms:human".equals(tag.getString("id"))&&tag.hasUUID("UUID")&&
                        probe.id.equals(tag.getUUID("UUID")))return tag.getCompound("ForgeData");
                }
            }
        }
        return null;
    }
}
