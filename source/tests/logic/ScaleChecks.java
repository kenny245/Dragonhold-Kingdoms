package realm.kingdoms;

import com.google.gson.Gson;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.GZIPOutputStream;

/** Compiles against the public 1.2.2 API and runs unchanged against both JARs.
 * Measure only the strategic watch. No Minecraft classes, graphics or disk IO. */
public final class ScaleChecks {
    // The same harness also runs against the old comparison JAR. Only the
    // P5 entrypoint binds external suppliers to the new stores.
    static java.util.function.BiFunction<Expanse,Survey,Runnable> source=(m,g)->()->{};
    static final Gson G=new Gson();
    private static int[] measure(Expanse m)throws Exception{
        var bytes=G.toJson(m).getBytes(StandardCharsets.UTF_8);
        var target=new ByteArrayOutputStream();
        try(var gzip=new GZIPOutputStream(target)){gzip.write(bytes);}
        return new int[]{bytes.length,target.size()};
    }
    public static void main(String[] args)throws Exception{
        var g=OldBehaviour.survey();
        var warm=OldBehaviour.create(g,1);
        var initial=source.apply(warm,g);
        for(int n=0;n<4000;n++){initial.run();warm.advance(g,k->false,true);}
        measure(warm);
        var m=OldBehaviour.create(g,1);
        var supply=source.apply(m,g);
        long[] batches=new long[200];
        // Optional attribution only. Counter reads happen outside the measured
        // watch loop. On Windows the CPU timer can have coarse tick resolution.
        boolean diagnose="1".equals(System.getenv("DK_SCALE_TIMING"));
        var cpu=diagnose?java.lang.management.ManagementFactory.getThreadMXBean():null;
        var collectors=diagnose?java.lang.management.ManagementFactory.getGarbageCollectorMXBeans():null;
        long cpuTime=0,pauses=0,elapsed=0;
        System.out.println("SCALE initial "+Arrays.toString(measure(m)));
        for(int block=0;block<batches.length;block++){
            long gc=diagnose?collectors.stream().mapToLong(java.lang.management.GarbageCollectorMXBean::getCollectionTime).sum():0;
            long thread=diagnose?cpu.getCurrentThreadCpuTime():0;
            long start=System.nanoTime();
            for(int i=0;i<100;i++){supply.run();m.advance(g,k->false,true);}
            batches[block]=System.nanoTime()-start;
            if(diagnose){
                cpuTime+=cpu.getCurrentThreadCpuTime()-thread;
                pauses+=collectors.stream().mapToLong(java.lang.management.GarbageCollectorMXBean::getCollectionTime).sum()-gc;
                elapsed+=batches[block];
            }
            if(m.turn==100||m.turn==1000||m.turn==5000||m.turn==10000||m.turn==20000){
                m.validate();
                System.out.println("SCALE watch "+m.turn+" towns "+m.towns.size()+" raw/gzip "+Arrays.toString(measure(m)));
            }
        }
        if(diagnose)System.out.printf("TIMING watch loops wall_ms=%d thread_ms=%d collections_ms=%d%n",
            elapsed/1_000_000,cpuTime/1_000_000,pauses);
        if(diagnose)System.out.println("TIMING chronological batches_ns="+Arrays.toString(batches));
        Arrays.sort(batches);
        if(m.towns.size()<32||m.log.size()>100||m.wars.size()>2)throw new AssertionError("frontier size and history bounds");
        // One block is 100 watches. Use the median of 200 such block means.
        System.out.printf(java.util.Locale.ROOT,"SCALE median_us=%.3f p95_us=%.3f fought=%d captured=%d falls=%d revived=%d%n",
            (batches[99]+batches[100])/200000.,batches[189]/100000.,m.fought,m.taken,m.deserted,m.recovered);
    }
}
