package realm.kingdoms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;

/** The public destinations of a visited site. Both historical and district
 * plans provide stand positions, without loading terrain or requesting NPCs. */
public final class StreetGuide {
    private StreetGuide(){}
    public record Stop(String id,String kind,String profile,String district,BlockPos feet,BlockPos block){
        public boolean entrance(){return kind.equals("gate");}
        public boolean counter(){return kind.equals("shop");}
        public boolean original(){return counter()&&profile.equals("counter");}
        private int order(){
            if(entrance())return id.equals("south")?0:6;
            if(kind.equals("court"))return 3;
            if(!counter())return 7;
            return switch(profile){
                case "market","counter"->1;
                case "inn"->2;
                case "guild"->4;
                default->5;
            };
        }
    }
    public static int radius(Site site){return site.districts()?site.envelope():site.radius();}
    public static List<Stop> stops(Site site){
        if(site.house()==0)return List.of();
        if(!site.districts())return original(site);
        var visible=new ArrayList<Stop>();
        for(var p:CityPlan.of(site).points){
            if(p.phase()!=0&&!p.kind().equals("extension"))continue;
            switch(p.kind()){
                case "gate","court","shop","landmark","relief","delivery","dock","extension"->
                    visible.add(new Stop(p.id(),p.kind(),p.profile(),p.district(),p.feet(site),p.block(site)));
            }
        }
        visible.sort(Comparator.comparingInt(Stop::order).thenComparing(Stop::kind).thenComparing(Stop::id));
        return List.copyOf(visible);
    }
    public static BlockPos entrance(Site site,Stop counter){
        if(!site.districts()||!counter.counter())return null;
        BlockPos best=null;double distance=24*24;
        for(var p:CityPlan.of(site).points)if(p.kind().equals("door")&&p.district().equals(counter.district())){
            var at=p.feet(site);double d=at.distSqr(counter.feet());
            if(d<distance){best=at;distance=d;}
        }
        return best;
    }
    // A gate can stand well inside a projecting quay or an approach road.
    // Look from the outer edge in, decoding just the last intersected tile.
    public static int apron(Site site,BlockPos start,net.minecraft.core.Direction out){
        var plan=Blueprint.forSite(site);
        int a=start.getX()-site.x(),b=start.getZ()-site.z();
        int x=site.dx(a,-b),z=-site.dz(a,-b);
        int u=site.dx(out.getStepX(),-out.getStepZ()),v=-site.dz(out.getStepX(),-out.getStepZ());
        for(int t=radius(site)-u*x-v*z;t>=0;t--)for(int w=-4;w<=4;w+=4){
            if(plan.column(x+t*u-w*v,z+t*v+w*u)!=null)return t;
        }
        return -1;
    }
    public static List<Stop> gates(Site site){
        if(site.house()==0)return List.of();
        if(site.districts())return stops(site).stream().filter(Stop::entrance).toList();
        var gate=site.waypoint();
        return List.of(new Stop("south","gate","cart","approach",gate,gate));
    }
    private static List<Stop> original(Site site){
        var visible=new ArrayList<>(gates(site));
        var plan=Blueprint.forSite(site);
        for(var b:plan.beds){
            int y=b.floor()+1;
            var column=plan.column(b.jobX(),b.jobZ());
            String key="";
            for(int i=0;i<column.heights.length;i++)if(column.heights[i]==y)
                key=plan.palette[column.states[i]].getBlock().getDescriptionId();
            visible.add(new Stop(Integer.toString(visible.size()),"shop","counter",key,
                site.at(b.x(),y,b.z()),site.at(b.jobX(),y,b.jobZ())));
        }
        return List.copyOf(visible);
    }
    /** Public stops only. This circuit can be followed in either direction. */
    public static List<Stop> circuit(List<Stop> stops){
        var result=new ArrayList<Stop>();
        for(var s:stops)if(s.order()<=4)result.add(s);
        // In small settlements the local bookshop or smithy can also
        // provide staple goods. Include that counter if it is the only one.
        if(result.size()==1)stops.stream().filter(Stop::counter).findFirst().ifPresent(result::add);
        if(result.size()>=2)result.add(result.get(0));
        return List.copyOf(result);
    }
}
