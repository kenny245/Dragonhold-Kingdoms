package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.entity.ai.village.poi.PoiType;

/** Several independent physical landmarks, never a single indestructible registry brick.
 * Sample only loaded chunks. Functional beds and patrol routes are assessed separately. */
final class Landmarks {
    record Anchor(BlockPos at,Block block){}
    record Status(boolean valid,int houses,int posts,int damagedHomes,int damagedPosts,boolean partial){
        String warning(){
            if(!valid)return "建筑受损，暂缓入住和补岗";
            if(damagedHomes==0&&damagedPosts==0)return "";
            return (damagedHomes==0?"":damagedHomes+" 户缺床或工位 ")+(damagedPosts==0?"":damagedPosts+" 处哨位受阻");
        }
    }
    private final ServerLevel w;
    private final Map<Site,List<Anchor>> model=new HashMap<>();
    private final Map<Integer,Status> recent=new HashMap<>();
    Landmarks(ServerLevel world){w=world;}
    List<Anchor> anchors(Site p){
        return model.computeIfAbsent(p,site->{
            var plan=Blueprint.forSite(site);
            if(plan.city!=null)return plan.city.anchors.stream().map(a->new Anchor(
                    site.at(a.at().getX(),a.at().getY(),a.at().getZ()),a.state().getBlock())).toList();
            Map<Integer,Anchor> parts=new LinkedHashMap<>();
            int radius=Math.min(34,site.radius()-3),step=Math.max(4,(radius+1)/2);
            // One masonry or architectural sample from each of sixteen sectors.
            // Never match a patch of virgin stone, dirt or trees in an old save.
            for(int z=-radius;z<radius;z++)for(int x=-radius;x<radius;x++){
                int key=((x+radius)/step)+4*((z+radius)/step);
                if(parts.containsKey(key))continue;
                var col=plan.column(x,z);
                if(col==null||col.margin!=0)continue;
                for(int i=0;i<col.states.length;i++){
                    if(col.heights[i]<1||col.heights[i]>14)continue;
                    var state=plan.palette[col.states[i]];
                    if(!state.getMaterial().isSolid()||state.hasBlockEntity()||Masonry.filler(state)||Masonry.cover(state))continue;
                    parts.put(key,new Anchor(site.at(x,col.heights[i],z),state.getBlock()));break;
                }
            }
            return List.copyOf(parts.values());
        });
    }
    static boolean house(ServerLevel w,Site p,Blueprint.Bed b){
        BlockPos at=p.at(b.bedX(),b.floor()+1,b.bedZ()),job=p.at(b.jobX(),b.floor()+1,b.jobZ());
        if(!Watch.loaded(w,at,1)||!Watch.loaded(w,job,0))return false;
        BlockState head=w.getBlockState(at),desk=w.getBlockState(job);
        if(!(head.getBlock() instanceof BedBlock)||head.getValue(BedBlock.PART)!=BedPart.HEAD)return false;
        var facing=head.getValue(BedBlock.FACING);
        var foot=w.getBlockState(at.relative(facing.getOpposite()));
        if(!foot.is(head.getBlock())||foot.getValue(BedBlock.PART)!=BedPart.FOOT||foot.getValue(BedBlock.FACING)!=facing)return false;
        return workstation(b,desk);
    }
    static boolean workstation(Blueprint.Bed b,BlockState desk){
        var type=Scriptorium.profession(b.job(),desk.getBlock());
        return type!=null&&PoiType.forState(desk).orElse(null)==type.getJobPoiType();
    }
    static boolean post(ServerLevel w,BlockPos a,BlockPos b){
        return Watch.loaded(w,a,1)&&Watch.loaded(w,b,1)&&Watch.clear(w,a)&&Watch.clear(w,b);
    }
    Status inspect(Site p){
        int hits=0,tested=0,homes=0,posts=0,lost=0,blocked=0;
        var plan=Blueprint.forSite(p);
        var relic=p.at(0,-1,0);
        boolean marker=Watch.loaded(w,relic,0)&&w.getBlockState(relic).is(Blocks.CHISELED_POLISHED_BLACKSTONE);
        var list=anchors(p);
        for(var anchor:list)if(Watch.loaded(w,anchor.at,0)){
            tested++;
            if(w.getBlockState(anchor.at).is(anchor.block))hits++;
        }
        for(var b:plan.beds){
            var at=p.at(b.bedX(),b.floor()+1,b.bedZ());var job=p.at(b.jobX(),b.floor()+1,b.jobZ());
            if(!Watch.loaded(w,at,1)||!Watch.loaded(w,job,0))continue;
            if(house(w,p,b))homes++;else lost++;
        }
        for(var duty:plan.posts){
            var a=p.at(duty.x(),duty.floor()+1,duty.z());var b=p.at(duty.toX(),duty.floor()+1,duty.toZ());
            if(!Watch.loaded(w,a,1)||!Watch.loaded(w,b,1))continue;
            if(post(w,a,b))posts++;else blocked++;
        }
        boolean partial=tested<list.size()||homes+lost<plan.beds.size()||posts+blocked<plan.posts.size();
        boolean real=hits>=3||homes>=2||hits>=1&&homes>=1||marker&&(hits+homes>0||tested<3);
        var result=new Status(real,homes,posts,lost,blocked,partial);
        if(!real&&partial&&recent.containsKey(p.key()))return recent.get(p.key());
        recent.put(p.key(),result);
        return result;
    }
    Status status(Site p){
        var prior=recent.get(p.key());
        return prior==null?inspect(p):prior;
    }
}