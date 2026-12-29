package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import static realm.kingdoms.ForgeCheck.*;

/** Use the public starter's own seed and generator. No region file, player
 * data, account settings or inventory is required for a chart comparison. */
final class ChartChecks {
    static long seed(Path folder)throws Exception{
        return NbtIo.readCompressed(folder.resolve(Continent.NAME).resolve("plan.dat").toFile()).getLong("Seed");
    }
    static void check(ServerLevel level,Path folder)throws Exception{
        int chunks=level.getChunkSource().getLoadedChunksCount();
        var dir=folder.resolve(Continent.NAME);var input=dir.resolve("plan.dat");
        var tag=NbtIo.readCompressed(input.toFile());
        var original=Continent.open(level,dir,true);
        ok(original.size()==31&&tag.getInt("Version")==2&&tag.getInt("Format")==2,"published geography 2");
        var data=NbtIo.readCompressed(folder.resolve(Ledger.KEY+".dat").toFile()).getCompound("data");
        var ledger=Ledger.read(data,original);
        var seats=original.stream().filter(s->s.type()==0&&s.house()>0&&s.house()<=7).toList();
        for(var s:seats){
            var stop=StreetGuide.gates(s).get(0);
            var lane=ledger.sim.convoys.route(s.house());
            ok(stop.feet().equals(s.waypoint())&&lane.x==stop.feet().getX()&&lane.z==stop.feet().getZ(),"historic gate "+s.key());
        }
        ok(seats.size()==7,"seven historic capitals");
        // Compatibility probes use new files. The chart inside the release
        // stays unchanged and every decoded endpoint is compared to it.
        for(int v:new int[]{1,3}){
            var test=tag.copy();test.putInt("Version",v);
            var rows=tag.getIntArray("Sites").clone();int n=0;long mask=0;
            for(int i=0;i<rows.length;i+=7){
                if(v==1&&rows[i]>=8&&rows[i+1]!=0)continue;
                mask|=1L<<(rows[i]*3+rows[i+1]);System.arraycopy(rows,i,rows,n,7);n+=7;
            }
            test.putLong("Districts",tag.getLong("Districts")&mask);
            test.putIntArray("Sites",Arrays.copyOf(rows,n));
            var trial=Files.createDirectory(folder.resolve("chart-"+v));var file=trial.resolve("plan.dat");
            NbtIo.writeCompressed(test,file.toFile());
            var read=Continent.open(level,trial,true);
            ok(read.size()==n/7&&original.containsAll(read)&&test.equals(NbtIo.readCompressed(file.toFile())),"unchanged version "+v);
        }
        ok(chunks==level.getChunkSource().getLoadedChunksCount(),"opening a chart never loads terrain");
        info("GEO-01 Northwind_Seven_151, public chart v2, seven convoy endpoints, v1/v3 fixtures and zero chunk delta");
    }
}
