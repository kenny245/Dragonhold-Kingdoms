package realm.kingdoms;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.world.level.ChunkPos;

/** This diagnostic runs on the same seven gates as the collision test.
 * Keep all output away from the decoration workers. A page read can also
 * happen outside feature placement, e.g. in a surface protection check. */
public final class SliceChecks {
    private record Sample(String page,ChunkPos chunk,long ns,Thread worker) {}
    private static final Queue<Sample> samples=new ConcurrentLinkedQueue<>();
    private static final ThreadLocal<long[]> clocks=ThreadLocal.withInitial(()->new long[2]);

    public static void begin(int clock){clocks.get()[clock]=System.nanoTime();}
    public static void page(String name){record(0,name,null);}
    public static void placed(ChunkPos pos){record(1,null,pos);}
    private static void record(int clock,String page,ChunkPos chunk){
        long elapsed=System.nanoTime()-clocks.get()[clock];
        samples.add(new Sample(page,chunk,elapsed,Thread.currentThread()));
    }
    static void run(WorldChecks x)throws Exception{
        ArrivalChecks.run(x,false);
        var main=Thread.currentThread();
        Set<Integer> houses=new TreeSet<>();
        Set<String> plans=new TreeSet<>();
        for(var s:List.copyOf(samples)){
            String id=s.page,action="read";
            var cp=s.chunk;
            if(cp!=null){
                var site=x.watch.chart.atChunk(cp.x,cp.z);
                if(site==null||!site.districts()||site.type()!=0)continue;
                houses.add(site.house());
                id=site.house()+"-0-"+(char)('A'+site.variant()-1);
                action="place";
            }else plans.add(id);
            ForgeCheck.say("SLICE "+action+" "+id+" "+(cp==null?"- -":cp.x+" "+cp.z)+
                " "+(s.worker==main?"server":"worker")+" "+s.ns);
        }
        for(int h=1;h<=7;h++){
            int house=h;
            x.verify(houses.contains(h)&&plans.stream().anyMatch(p->p.startsWith(house+"-0-")),
                "missing slice samples for capital "+h);
        }
        ForgeCheck.say("GEO-03 slice timings PASS houses="+houses+" plans="+plans+" cache="+CityPlan.cached());
    }
}
