package realm.kingdoms.client;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import realm.kingdoms.Site;
import realm.kingdoms.StreetGuide;
import realm.kingdoms.StreetGuide.Stop;

/** Client observations, discarded with the atlas. A dry shore is evidence of
 * land, never a promise that every block between the gate and shore is clear. */
final class GateSurvey {
    enum State { UNCONFIRMED, DRY_CONFIRMED, WATER_FRONT, BLOCKED }
    record Reading(State front,BlockPos shore){
        boolean dry(){return shore!=null;}
        String key(){
            if(front==State.BLOCKED)return "gate.blocked";
            if(front==State.DRY_CONFIRMED)return "gate.dry";
            if(dry())return "gate.bank";
            return front==State.WATER_FRONT?"gate.wet":"gate.unknown";
        }
    }
    private record Axis(BlockPos start,Direction direction){}
    private static final Reading UNKNOWN=new Reading(State.UNCONFIRMED,null);
    private static final int[] RANGES={8,20,40}, ALONG={0,16,-16};
    private final Map<Axis,Integer> edges=new HashMap<>();
    private final Map<Stop,Reading> reports=new HashMap<>();
    private final Site site;
    private int next;
    GateSurvey(Site site){this.site=site;}
    Reading get(Stop stop){return reports.getOrDefault(stop,UNKNOWN);}
    void refresh(Level level,int tick,List<Stop> stops){
        if(tick<next&&next-tick<=20)return;
        next=tick+20;
        update(stops,gate->{
            var p=gate.feet();
            return !loaded(level,p)?UNKNOWN:!ShopTrail.free(level,p)?
                new Reading(State.BLOCKED,null):assess(gate,q->surface(level,q));
        });
    }
    void update(List<Stop> stops,Function<Stop,Reading> read){
        for(var gate:stops)if(gate.entrance())reports.put(gate,read.apply(gate));
    }
    // ClientLevel.hasChunk returns true even for an empty cache slot in 1.20.1.
    // getChunkNow reads with load=false on both sides.
    static boolean loaded(Level level,BlockPos at){
        return level.hasChunkAt(at)&&level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)!=null;
    }
    static State surface(Level level,BlockPos at){
        if(!level.hasChunkAt(at))return State.UNCONFIRMED;
        var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        if(chunk==null)return State.UNCONFIRMED;
        // Only use a heightmap included in the chunk packet. Look beneath
        // leaves without making the client prime a server-only heightmap.
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,at.getX()&15,at.getZ()&15);
        int low=Math.max(level.getMinBuildHeight(),y-15);
        for(;y>=low;y--){
            var state=chunk.getBlockState(at.atY(y));
            if(!state.getFluidState().isEmpty())return State.WATER_FRONT;
            if(state.blocksMotion()&&!(state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock))
                return State.DRY_CONFIRMED;
        }
        return State.UNCONFIRMED;
    }
    private Reading survey(Axis axis,Function<BlockPos,State> sample,boolean lateral){
        int edge=edges.computeIfAbsent(axis,a->StreetGuide.apron(site,a.start,a.direction));
        if(edge<0||lateral&&edge>128)return UNKNOWN;
        var head=axis.start.relative(axis.direction,edge);
        boolean missing=false;
        for(int range:RANGES){
            int water=0;
            for(int side=-4;side<=4;side+=4){
                var p=head.relative(axis.direction,range).relative(axis.direction.getClockWise(),side);
                var state=sample.apply(p);
                if(state==State.UNCONFIRMED)missing=true;
                if(state==State.WATER_FRONT)water++;
            }
            // Water already in view cannot become dry because a more
            // distant chunk is missing. Land still requires a full survey.
            if(water>=2)return new Reading(State.WATER_FRONT,null);
        }
        return missing?UNKNOWN:new Reading(State.DRY_CONFIRMED,head.relative(axis.direction,8));
    }
    Reading assess(Stop stop,Function<BlockPos,State> sample){
        Direction out=site.rotation().rotate(switch(stop.id()){
            case "west"->Direction.WEST;
            case "east"->Direction.EAST;
            case "north","sand_rear"->Direction.NORTH;
            default->Direction.SOUTH;
        });
        var p=stop.feet();
        var front=survey(new Axis(p,out),sample,false);
        if(front.front!=State.WATER_FRONT)return front;
        // Follow the two shoulders and the edge of a quay, never recommend
        // crossing the shipping channel from the opposite gallery.
        for(var side:List.of(out.getClockWise(),out.getCounterClockWise())){
            if(side==out.getClockWise()?stop.id().equals("east_bank"):
                    stop.id().equals("water_west")||stop.id().equals("cart_west"))continue;
            var shoulder=survey(new Axis(p.relative(side,16),out),sample,true);
            if(shoulder.dry())return new Reading(front.front,shoulder.shore);
            for(int offset:ALONG){
                var bank=survey(new Axis(p.relative(out,offset),side),sample,true);
                if(bank.dry())return new Reading(front.front,bank.shore);
            }
        }
        return front;
    }
}
