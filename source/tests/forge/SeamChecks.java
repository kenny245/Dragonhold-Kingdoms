package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import static realm.kingdoms.ForgeCheck.say;

/** Request actual terrain in a different order for each copy, then compare
 * all fixed columns in a 5 by 5 chunk district in canonical world order.
 * The terrain-only apron and neighbouring wild columns are not part of it. */
final class SeamChecks {
    private static final int RADIUS=2;
    private static void district(WorldChecks x,Site s,String order,MessageDigest digest){
        var model=Blueprint.forSite(s);
        var centre=model.city.shops.stream().filter(p->p.profile().equals("market")).findFirst().orElseThrow();
        var anchor=centre.feet(s);
        var local=new ChunkPos(anchor);
        var visits=new ArrayList<ChunkPos>();
        for(int i=-RADIUS;i<=RADIUS;i++)for(int j=-RADIUS;j<=RADIUS;j++){
            if(order.equals("Left")&&i>=0)continue;
            visits.add(new ChunkPos(local.x+i,local.z+j));
        }
        if(order.equals("Reverse")||order.equals("Joined"))Collections.reverse(visits);
        if(order.equals("Random"))Collections.shuffle(visits,new Random(70589471L+s.house()));
        if(order.equals("Joined"))x.verify(Files.isRegularFile(root().resolve("left.txt")),"missing interrupted half");
        for(var cp:visits)x.w.getChunk(cp.x,cp.z);
        x.finishDecoration();
        if(order.equals("Left")){
            long unvisited=0;
            for(int j=-RADIUS;j<=RADIUS;j++)if(x.w.getChunkSource().getChunkNow(local.x+RADIUS,local.z+j)==null)unvisited++;
            x.verify(unvisited>0,"other side must remain unavailable");
            say("BLD-01 half "+s.label()+" requested="+visits.size()+" incomplete="+unvisited);return;
        }
        var differences=new TreeMap<String,Integer>();
        int hosted=0,doors=0,beds=0,stairs=0,water=0,checks=0;
        int minX=16*(local.x-RADIUS),minZ=16*(local.z-RADIUS),span=16*(RADIUS*2+1);
        for(int a=minX;a<minX+span;a++)for(int b=minZ;b<minZ+span;b++){
            var column=model.column(s.dx(a-s.x(),s.z()-b),-s.dz(a-s.x(),s.z()-b));
            if(column==null||column.margin!=0)continue;
            for(int i=0;i<column.heights.length;i++){
                var pos=new BlockPos(a,s.y()+column.heights[i],b);
                var expected=model.palette[column.states[i]];
                var actual=x.w.getBlockState(pos);
                if(!actual.is(expected.getBlock())){
                    String change=expected.getBlock()+" -> "+actual.getBlock();
                    if(differences.merge(change,1,Integer::sum)<4)say(s.label()+" "+order+" at "+pos+" "+change+
                        " base="+(i==0)+" inChunk="+(a&15)+","+(b&15));
                }
                checks++;
                var type=actual.getBlock();
                if(type instanceof DoorBlock)doors++;
                if(type instanceof BedBlock)beds++;
                if(type instanceof StairBlock)stairs++;
                if(!actual.getFluidState().isEmpty())water++;
                // Ignore only dynamic properties such as age and the leaves distance.
                String key=type instanceof DoorBlock||type instanceof BedBlock||type instanceof StairBlock||
                    type instanceof ChestBlock?actual.toString():net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(type).toString();
                if(type instanceof DoorBlock||type instanceof BedBlock)
                    x.verify(expected==actual,"two-part state "+pos+" "+actual);
                digest.update((pos.asLong()+" "+key+"\n").getBytes(StandardCharsets.UTF_8));
            }
        }
        for(var mark:model.city.points)if(mark.kind().equals("loot")){
            var p=mark.block(s);
            if(p.getX()<minX||p.getX()>=minX+span||p.getZ()<minZ||p.getZ()>=minZ+span)continue;
            var box=(ChestBlockEntity)x.w.getBlockEntity(p);
            var record=box.saveWithFullMetadata();
            String stamp=box.getPersistentData().getString("DragonholdDiscovery");
            x.verify(stamp.equals(mark.key(s))&&record.contains("LootTable"),"chest preserved "+p);
            digest.update((stamp+" "+record.getString("LootTable")+" "+record.getLong("LootTableSeed")+"\n").getBytes(StandardCharsets.UTF_8));
            hosted++;
        }
        x.verify(checks>1000&&Watch.clear(x.w,anchor),"walkable public area");
        say("BLD-01 "+s.label()+" "+order+" verified="+checks+" doors="+doors+" beds="+beds+" stairs="+stairs+
            " water="+water+" discoveries="+hosted);
        x.verify(differences.isEmpty(),"unexpected generated blocks "+differences);
    }
    private static Path root(){return Path.of(System.getProperty("check.sandbox"));}
    static void run(WorldChecks x,String phase)throws Exception{
        var hash=MessageDigest.getInstance("SHA-256");
        String order=phase.substring("worldSeam".length());
        int n=0;
        for(var s:x.watch.chart.sites)if(s.districts()&&s.type()==0&&(s.house()==3||s.house()==7)){
            district(x,s,order,hash);n++;
        }
        x.verify(n==2,"two test cities");
        String signature=HexFormat.of().formatHex(hash.digest());
        Files.writeString(root().resolve(order.equals("Left")?"left.txt":"structure.sha256"),signature);
        x.f.changed();
        say("BLD-01 "+order+" PASS digest="+signature);
    }
}
