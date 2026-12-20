package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Same probe on the untouched reference map and its converted copy. Only
 * the private test JAR includes this class. Store nanoseconds for every tick. */
@Mod.EventBusSubscriber(modid="dragonkingdoms",value=Dist.CLIENT)
public final class TownVisit {
    static final Minecraft mc=Minecraft.getInstance();
    static final Path dir=Path.of(System.getProperty("dk.sandbox"));
    static final String mode=System.getProperty("dk.stage");
    static final int WARM=2400, LENGTH=12000;
    static final List<Long> ticks=new ArrayList<>(),frames=new ArrayList<>();
    static final double[][] ROUTE={{9.5,71,9.5,0},{-112.5,71,93.5,90},{-250.5,71,124.5,119},{-170.5,13,-26.5,90},{9.5,71,9.5,0}};
    static long last,start,begin;
    static boolean opened;
    static volatile boolean ready,done;
    static volatile int index;
    static int titles;
    static void log(String text){System.out.println("DKP5 "+text);System.out.flush();}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void start(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.START||!ready||done)return;
        begin=System.nanoTime();
        if(index==WARM)start=begin;
        var world=e.getServer().overworld();
        if(world.players().isEmpty())return;
        var p=world.players().get(0);
        if(index==0||index>WARM&&(index-WARM)%2400==0){
            int stage=index==0?0:(index-WARM)/2400;
            var at=ROUTE[stage];
            p.teleportTo(world,at[0],at[1],at[2],(float)at[3],10f);
        }
        if(index%1200==600){
            int people=0,guards=0;
            var ids=new HashSet<UUID>();
            for(var a:world.getAllEntities())if(a.isAlive()){
                var id=ForgeRegistries.ENTITY_TYPES.getKey(a.getType());
                if(a instanceof Villager||id!=null&&id.getNamespace().equals("dragonkingdoms")){
                    if(!ids.add(a.getUUID()))throw new IllegalStateException("Duplicate on-map citizen");
                    people++;
                    if(!(a instanceof Villager))guards++;
                }
            }
            log("tick="+index+" day="+world.getDayTime()+" position="+p.blockPosition()+" population="+people+
                " nonVillager="+guards+" chunks="+world.getChunkSource().getLoadedChunksCount()+" alive="+p.isAlive()+
                " heapMiB="+((Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())>>20));
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void end(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||begin==0||!ready||done)return;
        if(index>=WARM)ticks.add(System.nanoTime()-begin);
        begin=0;index++;
        if(index>=WARM+LENGTH){
            log("elapsed_ms="+(System.nanoTime()-start)/1_000_000);
            done=true;
        }
    }
    @SubscribeEvent public static void draw(TickEvent.RenderTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!ready||index<WARM||done)return;
        long now=System.nanoTime();
        if(last!=0)frames.add(now-last);
        last=now;
    }
    static void write(String name,List<Long> raw)throws Exception{
        var sorted=new ArrayList<>(raw);Collections.sort(sorted);int n=sorted.size();
        if(n==0)throw new IllegalStateException("No "+name+" samples");
        log(name+" n="+n+" median/p95/p99/max microseconds="+sorted.get(n/2)/1000+"/"+sorted.get(n*95/100)/1000+
            "/"+sorted.get(n*99/100)/1000+"/"+sorted.get(n-1)/1000+" above50ms="+sorted.stream().filter(t->t>50000000).count());
        var path=dir.resolve(name+".ns");
        try(var out=Files.newBufferedWriter(path)){for(long value:raw){out.write(Long.toString(value));out.newLine();}}
    }
    @SubscribeEvent public static void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        try{
            if(!opened&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null&&++titles>=10){
                if(!mc.gameDirectory.toPath().toAbsolutePath().normalize().equals(dir)||
                    !dir.getParent().getFileName().toString().equals("visits")||!Files.exists(dir.resolve(".test-only")))
                    throw new IllegalStateException("Disposable copy required");
                opened=true;
                mc.createWorldOpenFlows().loadLevel(mc.screen,"Northwind_Seven_1201");return;
            }
            if(!ready&&opened&&mc.level!=null&&mc.player!=null&&mc.screen==null&&mc.getOverlay()==null){
                log("two-minute warmup");ready=true;return;
            }
            if(!ready||!done)return;
            ready=false;opened=false;
            write("server",ticks);write("frame",frames);
            mc.level.disconnect();mc.clearLevel();
            log("PASS "+mode);mc.stop();
        }catch(Throwable bad){bad.printStackTrace();ready=false;mc.stop();}
    }
}
