package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import static realm.kingdoms.ForgeCheck.say;

/** Old static records do not contain per-house UUIDs. Exercise both disk
 * and live dimensions without granting any chunk tickets to the index. */
final class CapitalTravel extends Capital {
    CapitalTravel(Scenario a){super(a);}
    private void verify()throws Exception{
        build();record();
        var residents=people();
        var original=x.watch.book.save(new CompoundTag());original.remove("Residents");
        Path root=Path.of(System.getProperty("check.sandbox")).resolve("moved");
        Path main=Files.createDirectories(root.resolve("entities"));
        Path nether=Files.createDirectories(root.resolve("DIM-1/entities"));
        var home=new ListTag();var away=new ListTag();
        for(int i=0;i<8;i++){
            var v=residents.get(i);v.getPersistentData().remove("DragonholdHome");
            var n=new CompoundTag();v.save(n);
            if(i==0){
                var boat=new CompoundTag();boat.putString("id","minecraft:boat");
                var nested=new ListTag();nested.add(n);boat.put("Passengers",nested);away.add(boat);
            }else home.add(n);
        }
        region(main,home);region(nether,away);
        int chunks=x.w.getChunkSource().getLoadedChunksCount();
        var snapshot=ResidentIndex.scan(List.of(main,nether));
        var book=Census.read(original);
        book.completeSite(fort,snapshot,51000);
        x.expect(!book.unknown(),"all anchors identified on disk");
        var stored=book.save(new CompoundTag()).getList("Residents",Tag.TAG_COMPOUND);
        var ids=new HashSet<UUID>();for(int i=0;i<stored.size();i++)ids.add(stored.getCompound(i).getUUID("Resident"));
        x.expect(ids.size()==8&&ids.contains(residents.get(0).getUUID()),"nested nether traveller reserved");
        x.expect(x.w.getChunkSource().getLoadedChunksCount()==chunks,"offline index loaded no chunks");
        var partial=new ResidentIndex.Snapshot();
        for(var resident:residents.subList(1,8))partial.loaded(resident);
        var uncertain=Census.read(original);uncertain.completeSite(fort,partial,51000);
        x.expect(uncertain.unknown()&&uncertain.save(new CompoundTag()).getList("Residents",Tag.TAG_COMPOUND).size()==7,
            "a partial live set cannot prove a vacancy");
        var first=residents.get(0).getUUID();
        snapshot.fixed.put(new UUID(1800,9),snapshot.fixed.get(first));
        var conflict=Census.read(original);conflict.completeSite(fort,snapshot,51000);
        x.expect(conflict.unknown()&&conflict.save(new CompoundTag()).getList("Residents",Tag.TAG_COMPOUND).isEmpty(),
            "duplicate claim left original site unresolved");

        // Put the very same UUID into a second live level. Another survivor
        // is in a distant overworld chunk and six residents remain at home.
        var other=x.a.server.getLevel(Level.NETHER);
        x.expect(other!=null,"test server nether");
        other.getChunk(0,0);
        var n=new CompoundTag();residents.get(0).save(n);residents.get(0).discard();
        var shifted=(net.minecraft.world.entity.LivingEntity)residents.get(0).getType().create(other);shifted.load(n);shifted.moveTo(3,70,3,0,0);
        x.expect(other.addFreshEntity(shifted)&&shifted.getUUID().equals(first),"live dimension transfer");
        residents.get(1).moveTo(4,70,4,0,0);
        if(other.getEntity(first)==null){
            var hidden=Census.read(original);activate(hidden);
            x.expect(hidden.unknown()&&hidden.fixedStatus(fort,50000).contains("身份")&&people().size()==7,
                "hidden traveller cannot become a vacancy");
            original=hidden.save(new CompoundTag());
        }
        // The synchronous GameTest fixture has no normal chunk tick loop.
        // Integrate the Nether section before simulating a transfer into it.
        for(var field:net.minecraft.server.level.ServerLevel.class.getDeclaredFields())
            if(field.getType()==net.minecraft.world.level.entity.PersistentEntitySectionManager.class){
                field.setAccessible(true);
                var manager=(net.minecraft.world.level.entity.PersistentEntitySectionManager<?>)field.get(other);
                manager.updateChunkStatus(new ChunkPos(0,0),net.minecraft.world.level.entity.Visibility.TICKING);
                manager.tick();
            }
        x.expect(other.getEntity(first)==shifted,"Nether section now visible");
        var c=Census.read(original);activate(c);
        x.expect(!c.unverified&&!c.unknown()&&people().size()==7&&shifted.isAlive(),"both living absentees retained");
        var live=new HashSet<Integer>();
        for(var v:people())live.add(ResidentIndex.slot(v));live.add(ResidentIndex.slot(shifted));
        say("CP5 traveller loaded="+(other.getEntity(first)==shifted)+" tags="+shifted.getPersistentData().getAllKeys()+" slots="+live+" nether="+ResidentIndex.slot(shifted)+" status="+c.fixedStatus(fort,50000));
        x.expect(live.size()==8&&!live.contains(-1),"eight bound slots, no replacement");
        unchanged();
        say("CP5 offline passenger and active nether traveller, distant overworld resident, conflicting IDs, no duplicate PASS");
    }
    private void activate(Census c)throws Exception{
        x.w.getDataStorage().set(Census.KEY,c);
        x.a.join();x.watch=x.a.watch;near();
        x.dispatch();
        var pending=ResidentIndex.class.getDeclaredField("pending");pending.setAccessible(true);
        var task=(FutureTask<?>)pending.get(c.index);
        if(task!=null)task.get(45,TimeUnit.SECONDS);
        c.index.check(x.w,c);pulse(50000);
    }
    private static void region(Path folder,ListTag entities)throws Exception{
        var root=new CompoundTag();root.put("Entities",entities);
        try(var file=new RegionFile(folder.resolve("r.1.1.mca"),folder,true);
            var data=file.getChunkDataOutputStream(new ChunkPos(35,40))){NbtIo.write(root,data);}
    }
    static void run(Scenario a)throws Exception{new CapitalTravel(a).verify();}
}
