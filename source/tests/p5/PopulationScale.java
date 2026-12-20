package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.zip.GZIPOutputStream;

/** CPU-only census profile. No extrapolation to chunk generation or rendering. */
public final class PopulationScale {
    public static void main(String[] args)throws IOException{
        for(int total:new int[]{1000,5000}){
            var book=new People();
            var data=new ArrayList<People.Person>();
            for(int i=0;i<total;i++){
                var p=book.register(new UUID(24680L,i),"lot/"+i,i%32,1);
                p.name="Citizen "+i;p.health=20;
                for(int j=0;j<30;j++)
                    p.memory.note(book.next(),j,Memories.Kind.GREETING,new UUID(97,j),true);
                data.add(p);
            }
            long[] times=new long[100];
            for(int turn=0;turn<100;turn++){
                long begin=System.nanoTime();
                for(var p:data){
                    long ticket=p.arrive();
                    if(ticket!=turn+1||p.arrive()!=0||book.death(p,ticket-1,turn+1))
                        throw new AssertionError("lease collision");
                    p.body.advance(20,Body.Effort.WALK,true);
                    if(!p.leave(ticket)||p.present||p.memory.friends.size()>16||p.memory.recent.size()>24)
                        throw new AssertionError("unbounded or stale state");
                }
                times[turn]=System.nanoTime()-begin;
            }
            var gson=new Gson();
            var text=gson.toJson(book);
            var zipped=new ByteArrayOutputStream();
            try(var out=new GZIPOutputStream(zipped)){out.write(text.getBytes(StandardCharsets.UTF_8));}
            var again=gson.fromJson(text,People.class);again.rebuild();
            if(again.count()!=total)throw new AssertionError("lost population");
            for(var p:data){
                var stored=again.get(p.id);
                if(stored.epoch!=100||stored.present||stored.health!=20||!stored.living()||
                    stored.body.stamina!=800||stored.body.quarters!=0||stored.memory.recent.size()!=24)
                    throw new AssertionError("lost property");
            }
            Arrays.sort(times);
            System.out.printf(Locale.ROOT,"population=%d cycles=100 p50=%.3fms p95=%.3fms p99=%.3fms peak=%.3fms raw=%d gzip=%d delta=0%n",
                total,times[49]/1e6,times[94]/1e6,times[98]/1e6,times[99]/1e6,text.length(),zipped.size());
        }
    }
}
