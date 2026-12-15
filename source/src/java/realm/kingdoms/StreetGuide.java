package realm.kingdoms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Public destinations of a published district plan. Read only the index,
 * never a chunk or a list of containers, dwellings or future stages. */
public final class StreetGuide {
    private StreetGuide(){}
    public record Stop(String id,String kind,String profile,String district,BlockPos feet) {
        public boolean entrance(){return kind.equals("gate");}
        private int order(){
            if(entrance())return id.equals("south")?0:6;
            if(kind.equals("court"))return 3;
            if(!kind.equals("shop"))return 7;
            return switch(profile){
                case "market"->1;
                case "inn"->2;
                case "guild"->4;
                default->5;
            };
        }
    }
    public static List<Stop> stops(Site site){
        if(!site.districts())return List.of();
        var visible=new ArrayList<Stop>();
        for(var p:CityPlan.of(site).points){
            if(p.phase()!=0)continue;
            switch(p.kind()){
                case "gate","court","shop","landmark","relief","delivery","dock"->
                    visible.add(new Stop(p.id(),p.kind(),p.profile(),p.district(),p.feet(site)));
            }
        }
        visible.sort(Comparator.comparingInt(Stop::order).thenComparing(Stop::kind).thenComparing(Stop::id));
        return List.copyOf(visible);
    }

    /** Public stops only. This circuit can be followed in either direction. */
    public static List<Stop> circuit(List<Stop> stops){
        var result=new ArrayList<Stop>();
        for(var s:stops)if(s.order()<=4)result.add(s);
        if(result.size()>=2)result.add(result.get(0));
        return List.copyOf(result);
    }
}
