package realm.kingdoms;

import java.nio.file.*;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import static realm.kingdoms.ForgeCheck.say;

/** Relative costs for the same seed before and after enabling the frontier.
 * One real chunk trip, plus an accelerated loop of the mod's server callbacks.
 * No wall-clock sleeping or assumptions about actual client FPS. */
final class ProfileCheck {
    final WorldChecks x;
    ProfileCheck(WorldChecks test){x=test;}
    private long files()throws Exception{
        long bytes=0;
        try(var all=Files.walk(Path.of(System.getProperty("check.sandbox"),"court"))){
            for(var file:all.filter(Files::isRegularFile).toList())bytes+=Files.size(file);
        }
        return bytes;
    }
    private void callbacks(int n,String tag)throws Exception{
        var dispatch=Watch.class.getDeclaredMethod("dispatch");dispatch.setAccessible(true);
        int loaded=x.w.getChunkSource().getLoadedChunksCount();
        var times=new long[n];
        for(int tick=0;tick<n;tick++){
            x.clock(1);
            long begin=System.nanoTime();
            x.watch.court.step();
            if(x.f!=null)x.f.step();
            if(tick%20==0)dispatch.invoke(x.watch);
            times[tick]=System.nanoTime()-begin;
        }
        x.verify(x.w.getChunkSource().getLoadedChunksCount()==loaded,"no terrain forced during "+tag);
        Arrays.sort(times);
        say("Profile "+tag+" callbacks="+n+" loaded="+loaded+" mean us="+Arrays.stream(times).sum()/n/1000+
            " p95 us="+times[n*95/100]/1000+" max us="+times[n-1]/1000);
    }
    void run()throws Exception{
        x.server.getPlayerList().getPlayers().add(x.host);
        try{
            callbacks(1600,"first");
            x.server.saveEverything(true,true,false);
            long before=files(),load=System.nanoTime();
            var cp=new ChunkPos(new BlockPos(2752,65,2048));
            x.w.getChunkSource().addRegionTicket(TicketType.START,cp,4,Unit.INSTANCE);
            long max=0;
            for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
                long t=System.nanoTime();
                x.w.getChunk(cp.x+i,cp.z+j);
                max=Math.max(max,System.nanoTime()-t);
            }
            long duration=(System.nanoTime()-load)/1000000;
            say("Profile first 49 chunks ms="+duration+" max getChunk ms="+max/1000000+" initial bytes="+before);
            if(x.f!=null){
                var sim=x.f.sim;
                x.f.toggle(x.host,true);
                var q=x.f.ledger.terrain;
                while(x.f.geo.scouting){
                    if(q.reading!=null)q.reading.join();
                    q.tick(x.w,x.f.geo,x.f.ledger);
                }
                for(int i=0;i<2000;i++)sim.advance(x.f.geo,x.f.ledger::reserved,true);
                x.f.reserve();x.f.changed();x.watch.court.map.refresh();
            }
            callbacks(1600,"late");
            x.w.getDataStorage().save();
            x.server.saveEverything(true,true,false);
            Path book=BookIO.directory(x.w).resolve(Ledger.KEY+".dat");
            say("Profile end bytes="+files()+" ledger="+(Files.isRegularFile(book)?Files.size(book):0)+
                " towns="+(x.f==null?0:x.f.sim.towns.size()));
        }finally{x.server.getPlayerList().getPlayers().remove(x.host);}
    }
}
