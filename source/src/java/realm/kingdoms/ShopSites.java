package realm.kingdoms;

import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** A registered merchant can walk farther than the server's view distance.
 * Remember only verified public fixtures, never a merchant, price or permission.
 * Live blocks always take precedence. No chunk tickets or remote block reads. */
final class ShopSites {
    enum Part { DESK, STAND, JOB }
    private final Map<Part,Set<Long>> intact=new EnumMap<>(Part.class);
    ShopSites(){for(var part:Part.values())intact.put(part,new HashSet<>());}
    boolean known(Part part,BlockPos at){return intact.get(part).contains(at.asLong());}
    void read(CompoundTag tag){
        for(var part:Part.values())for(long at:tag.getLongArray(part.name()))intact.get(part).add(at);
    }
    void write(CompoundTag tag){
        var data=new CompoundTag();
        intact.forEach((part,positions)->{
            if(!positions.isEmpty())data.putLongArray(part.name(),positions.stream().mapToLong(Long::longValue).sorted().toArray());
        });
        if(!data.isEmpty())tag.put("ShopSites",data);
    }
    static void register(IEventBus bus){
        bus.addListener(ShopSites::saved);
        bus.addListener(ShopSites::unloaded);
        bus.addListener(ShopSites::afterSave);
    }
    // Vanilla saves the census before the chunks. Flush changes made by the
    // chunk save callbacks in this same save cycle, including server shutdown.
    private static void afterSave(LevelEvent.Save e){
        if(!(e.getLevel() instanceof ServerLevel world))return;
        var court=Watch.court(world);
        if(court!=null&&court.watch.book.isDirty())
            court.watch.book.save(BookIO.directory(world).resolve(Census.KEY+".dat").toFile());
    }
    private static void saved(ChunkDataEvent.Save e){observe(e);}
    private static void unloaded(ChunkEvent.Unload e){observe(e);}
    private static void observe(ChunkEvent e){
        if(!(e.getChunk() instanceof LevelChunk chunk)||!(chunk.getLevel() instanceof ServerLevel world)||
            !world.getServer().isSameThread())return;
        var court=Watch.court(world);
        if(court!=null)capture(court.watch,chunk);
    }
    private static void record(Watch w,Part part,BlockPos at,boolean valid){
        var points=w.book.shops.intact.get(part);
        if(valid?points.add(at.asLong()):points.remove(at.asLong()))w.book.setDirty();
    }
    private static boolean here(LevelChunk c,BlockPos p){
        return c.getPos().x==(p.getX()>>4)&&c.getPos().z==(p.getZ()>>4);
    }
    private static void job(Watch w,LevelChunk c,Site site,Blueprint.Bed home){
        var at=Counters.job(site,home);
        if(here(c,at))record(w,Part.JOB,at,Landmarks.workstation(home,c.getBlockState(at)));
    }
    private static void stand(Watch w,LevelChunk c,BlockPos pos){
        if(here(c,pos))record(w,Part.STAND,pos,Watch.clear(c,pos));
    }
    static void captureStand(Watch w,LevelChunk c,Site site,CityPlan.Point mark){
        var pos=mark.feet(site);
        if(here(c,pos))record(w,Part.STAND,pos,Watch.clear(c,pos)||Counters.depotSide(w,site,mark,c)!=null);
    }
    private static void capture(Watch w,LevelChunk c){
        var cp=c.getPos();
        if(w.marked)w.court.map.homeShops.forEach((pos,id)->{
            if(here(c,pos)&&w.world.getEntity(id) instanceof LivingEntity v&&Scriptorium.profile(v)!=null)
                record(w,Part.JOB,pos,HomeCounter.workplace(v,c.getBlockState(pos)));
        });
        var site=w.chart.atChunk(cp.x,cp.z);
        if(site!=null){
            var plan=Blueprint.forSite(site);
            if(plan.city==null){
                for(var home:plan.beds)job(w,c,site,home);
                return;
            }
            for(var mark:plan.city.shops)if(mark.phase()==0){
                var at=mark.block(site);
                if(here(c,at))record(w,Part.DESK,at,Counters.counterBlock(plan,mark,c.getBlockState(at)));
                captureStand(w,c,site,mark);
                int i=plan.city.trader(mark);
                if(i>=0)job(w,c,site,plan.city.homes.get(i));
            }
        }else if(w.frontier!=null)for(var t:w.frontier.sim.towns){
            if(!t.surveyed||t.made<2||t.fallen()||Math.abs(cp.getMiddleBlockX()-t.x)>38||
                Math.abs(cp.getMiddleBlockZ()-t.z)>38)continue;
            var base=Charter.base(t);var plan=Charter.plan(t);
            for(var entry:plan.homes)if(entry.rank()<=t.made)job(w,c,base,entry.home());
            for(var shop:plan.shops)if(shop.point().phase()<=t.made){
                var at=shop.point().block(base);
                if(here(c,at))record(w,Part.DESK,at,c.getBlockState(at).is(shop.state().getBlock()));
                stand(w,c,shop.point().feet(base));
            }
        }
    }
}
