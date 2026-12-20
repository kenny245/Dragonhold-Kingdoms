package realm.kingdoms;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.npc.Villager;

/** Disposable visitor instrumentation. Heap collection never takes place in
 * a timed walk, flight or frame series. Counts use only available chunks. */
final class Observations {
    static boolean legacy(){return Boolean.getBoolean("check.legacy");}
    static volatile boolean complete;
    static void snapshot(Minecraft mc,String id,int r,boolean collect){
        complete=false;
        var server=Objects.requireNonNull(mc.getSingleplayerServer());
        UUID person=mc.player.getUUID();
        server.execute(()->{
            try{
                var w=server.overworld();var player=Objects.requireNonNull(server.getPlayerList().getPlayer(person));
                int total=0,civilian=0,guard=0,worker=0,blockEntities=0,nearby=0;
                for(var e:w.getAllEntities()){
                    total++;
                    if(e instanceof Villager||e instanceof Human h&&h.resident()&&!h.guard())civilian++;
                    if(Human.guard(e))guard++;
                    if(Human.crew(e))worker++;
                }
                var chunks=w.getChunkSource();
                var cp=player.chunkPosition();
                for(int x=cp.x-r;x<=cp.x+r;x++)for(int z=cp.z-r;z<=cp.z+r;z++){
                    var terrain=chunks.getChunkNow(x,z);if(terrain==null)continue;
                    nearby++;blockEntities+=terrain.getBlockEntities().size();
                }
                var f=Watch.border(w);
                int n=0,cursor=0;
                if(f!=null)for(var t:f.sim.towns)if(t.made<t.stage){n++;cursor+=t.cursor;}
                String extra=f==null?"inactive":legacy()?"legacy":extra(f,cp);
                var jvm=Runtime.getRuntime();
                long initial=jvm.totalMemory()-jvm.freeMemory();
                if(collect)System.gc();
                long after=jvm.totalMemory()-jvm.freeMemory();
                long collections=0,ms=0;
                for(var c:ManagementFactory.getGarbageCollectorMXBeans()){
                    collections+=c.getCollectionCount();ms+=c.getCollectionTime();
                }
                Tour.log("OBS "+id+" game="+w.getGameTime()+" turn="+(f==null?-1:f.sim.turn)+" loaded="+chunks.getLoadedChunksCount()+
                    " nearby="+nearby+" tiles="+blockEntities+" entities="+total+" residents="+civilian+" patrol="+guard+" workers="+worker+
                    " construction="+n+" cursor="+cursor+" "+extra+" heap="+initial+" collected="+collect+" used="+after+
                    " gcCount="+collections+" gcMillis="+ms);
                complete=true;
            }catch(Throwable e){Tour.error=e.toString();e.printStackTrace();}
        });
    }
    static String extra(Frontier f,net.minecraft.world.level.ChunkPos cp){
        var site=f.watch.chart.atChunk(cp.x,cp.z);
        String district="";
        if(site!=null&&site.districts()){
            int lots=CityPlan.of(site).homes.size(),known=0,visible=0;
            for(int slot=0;slot<lots;slot++){
                var id=f.watch.book.tenant(site,slot);
                if(id==null)continue;
                known++;
                var actor=f.world.getEntity(id);
                if(Scriptorium.profile(actor)!=null&&actor.isAlive())visible++;
            }
            var realm=f.sim.realms[site.house()];
            district=" site="+site.key()+" designed="+lots+" leased="+known+" present="+visible+
                " homeland="+realm.home+" population="+f.sim.people(site.house());
        }
        int todo=0;
        for(var y:f.sim.outworks.plans)if(y.paid>=0&&!y.open())todo++;
        return "cached="+CityPlan.cached()+" notices="+f.watch.chart.growing.size()+" yards="+todo+
            " reports="+Chronicle.view(f.sim).length+" lanes="+f.sim.convoys.lanes.stream().filter(p->p.moving()).count()+district;
    }
    static void fund(Minecraft mc){
        if(Tour.campaign())throw new AssertionError("campaign contains no budget");
        var server=Objects.requireNonNull(mc.getSingleplayerServer());
        var uuid=mc.player.getUUID();
        server.execute(()->{
            var owner=Objects.requireNonNull(server.getPlayerList().getPlayer(uuid));
            if(!owner.getInventory().isEmpty()){Tour.error="expect an empty fixture purse";return;}
            owner.getInventory().add(new net.minecraft.world.item.ItemStack(Mint.GOLD.get()));
            Tour.log("controlled services: 1 gold at start");
        });
    }
}
