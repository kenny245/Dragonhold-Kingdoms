package realm.kingdoms;

import java.util.Arrays;
import static realm.kingdoms.ForgeCheck.say;

/** Measure a cold, bounded crossing independently of the initial spawn cost.
 * Also used for the 1.2.3 writer. Do not call P4-only APIs in this fixture. */
final class BaselineAtlas {
    static void visit(WorldChecks test){
        var world=test.w;
        var atlas=test.watch.chart;
        test.verify(atlas.sites.size()==25,"eight realms and three independent sites");
        for(var p:atlas.sites)say("Atlas "+p.key()+" "+p.label()+" "+p.x()+" "+p.y()+" "+p.z()+" "+p.turn());
        Site site=atlas.sites.stream().filter(p->p.house()==3&&p.type()==0).findFirst().orElseThrow();
        var pos=site.waypoint();
        int x=pos.getX()>>4,z=pos.getZ()>>4;
        var chunks=world.getChunkSource();
        int before=chunks.getLoadedChunksCount();
        test.verify(!world.hasChunk(x,z),"unvisited capital");
        long[] times=new long[49];
        long start=System.nanoTime();
        int n=0;
        for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
            long t=System.nanoTime();
            world.getChunk(x+i,z+j);
            times[n++]=(System.nanoTime()-t)/1000;
        }
        test.finishDecoration();
        long ms=(System.nanoTime()-start)/1_000_000;
        say("Cold gate samples us "+Arrays.toString(times));
        Arrays.sort(times);
        say("Cold gate "+site.label()+" at="+pos.toShortString()+" loaded="+before+" -> "+chunks.getLoadedChunksCount()+
                " elapsedMs="+ms+" p95us="+times[46]+" maxUs="+times[48]);
        test.verify(test.f!=null,"signed-in world");
        test.f.changed();
    }
}
