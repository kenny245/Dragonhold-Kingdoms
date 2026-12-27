package realm.kingdoms;

import java.util.Comparator;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.Commerce.*;

/** Established keepers sell by profession. Only additional tables need a framed route chart. */
public final class HomeCounter {
    static boolean inside(Site seat,BlockPos pos){
        return Math.max(Math.abs((long)pos.getX()-seat.x()),Math.abs((long)pos.getZ()-seat.z()))<=seat.envelope();
    }
    private static ItemFrame marker(Level world,Site seat,BlockPos pos){
        if(seat==null||seat.key()!=0||world.dimension()!=Level.OVERWORLD||!inside(seat,pos)||
            !world.getBlockState(pos).is(Blocks.CARTOGRAPHY_TABLE))return null;
        return world.getEntitiesOfClass(ItemFrame.class,new AABB(pos).inflate(.125),f->
            (f.getType()==EntityType.ITEM_FRAME||f.getType()==EntityType.GLOW_ITEM_FRAME)&&
            f.isAlive()&&f.getPos().relative(f.getDirection().getOpposite()).equals(pos)&&
            f.getItem().is(Mint.CHART.get())).stream().min(Comparator.comparingInt(ItemFrame::getId)).orElse(null);
    }
    public static boolean marked(Level world,Site seat,BlockPos pos){return marker(world,seat,pos)!=null;}

    // Session-only references. A new work station at the same coordinates
    // compares equal by position in vanilla. Rehanging even the same chart
    // also replaces the stack held by the frame. Both require a fresh quote.
    record Posting(ItemStack chart,PoiRecord station){
        @Override public boolean equals(Object other){
            return other instanceof Posting p&&chart==p.chart&&station==p.station;
        }
        @Override public int hashCode(){return 31*System.identityHashCode(chart)+System.identityHashCode(station);}
    }
    static boolean workplace(LivingEntity v,BlockState state){
        return PoiTypes.forState(state).filter(Scriptorium.profile(v).getProfession().heldJobSite()).isPresent();
    }
    static int ruler(Watch watch){
        return watch.frontier==null?0:watch.frontier.sim.ownerOf(0);
    }
    static Counter find(Watch watch,Site seat,BlockPos pos){
        var world=watch.world;
        boolean loaded=Watch.loaded(world,pos,0);
        var id=watch.court.map.homeShops.get(pos);
        if(id!=null&&world.getEntity(id) instanceof LivingEntity v&&worksHere(v,seat,GlobalPos.of(Level.OVERWORLD,pos))){
            boolean ready=loaded?workplace(v,world.getBlockState(pos)):
                watch.book.shops.known(ShopSites.Part.JOB,pos);
            int role=Scriptorium.trade(Scriptorium.profile(v).getProfession());
            if(ready&&role!=0)return new Counter(0,0,0,ruler(watch),role,v,null,null,0);
        }
        if(!loaded)return null;
        var frame=marker(world,seat,pos);
        if(frame==null)return null;
        var station=world.getPoiManager().getInChunk(t->t.is(PoiTypes.CARTOGRAPHER),new ChunkPos(pos),
            PoiManager.Occupancy.IS_OCCUPIED).filter(p->p.getPos().equals(pos)).findFirst().orElse(null);
        LivingEntity merchant=null;
        if(station!=null){
            var job=GlobalPos.of(Level.OVERWORLD,pos);
            int r=seat.envelope();
            var bounds=new AABB(seat.x()-r,world.getMinBuildHeight(),seat.z()-r,
                seat.x()+r+1,world.getMaxBuildHeight(),seat.z()+r+1);
            var workers=world.getEntitiesOfClass(AgeableMob.class,bounds,v->
                worksHere(v,seat,job)&&Scriptorium.profile(v).getProfession()==VillagerProfession.CARTOGRAPHER);
            if(workers.size()==1)merchant=workers.get(0);
        }
        return new Counter(0,0,0,ruler(watch),Goods.CARTOGRAPHER,merchant,null,null,frame.getId(),new Posting(frame.getItem(),station));
    }
    private static boolean worksHere(LivingEntity v,Site seat,GlobalPos job){
        if(v instanceof Human h&&(!h.resident()||h.guard()))return false;
        if(v.getType()!=EntityType.VILLAGER&&!(v instanceof Human)||!v.isAlive()||v instanceof Villager trader&&trader.isTrading()||
            !job.equals(v.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null)))return false;
        if(ResidentIndex.slot(v)>=0||ResidentIndex.site(v.getPersistentData())>0)return false;
        return inside(seat,v.blockPosition());
    }
}
