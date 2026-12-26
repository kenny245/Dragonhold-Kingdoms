package realm.kingdoms;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import com.google.gson.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import static realm.kingdoms.ForgeCheck.say;

/** Headless physical gate checks. The visitor is initially staged just outside
 * each gate. Movement after staging uses collisions, not a navigability flag. */
final class ArrivalChecks {
    private static boolean tidal(WorldChecks x,Site site){
        var docks=CityPlan.of(site).points.stream().filter(p->p.kind().equals("dock")).toList();
        if(site.variant()==2){
            x.verify(docks.isEmpty(),"no marked sea passage inland");
            return false;
        }
        x.verify(docks.stream().anyMatch(p->p.profile().equals("inlet")),"harbour opening");
        var shoulder=site.at(7,1,292);
        CityChecks.load(x,shoulder,2);
        x.verify(Watch.clear(x.w,shoulder),"clear quay");
        // The last water gate failure was inside the city, 120 blocks
        // beyond a passable centre line at the mouth. Check the full route.
        for(int z=2;z<=308;z++){
            int span=z>=292&&z<=303?6:2;
            for(int i=-span;i<=span;i++){
                var pos=site.at(i,-1,z);
                x.verify(x.w.getFluidState(pos).is(FluidTags.WATER),"wet entrance "+pos+" found "+x.w.getBlockState(pos));
                for(int j=1;j<=2;j++){
                    var above=pos.above(j);
                    x.verify(x.w.getBlockState(above).getCollisionShape(x.w,above).isEmpty(),"headroom "+above);
                }
            }
        }
        var mouth=site.at(0,-1,308);
        say("GEO-04 physical shore 1606 authored columns and 25 natural cells, two clear above at "+
            mouth+" biome="+x.w.getBiome(mouth).unwrapKey().map(k->k.location().toString()).orElse("?"));
        return true;
    }
    private static void protects(WorldChecks x,String name,java.util.function.Consumer<JsonObject> damage)throws Exception{
        var tag=x.f.ledger.save(new CompoundTag());
        var root=JsonParser.parseString(new String(tag.getByteArray("History"),StandardCharsets.UTF_8)).getAsJsonObject();
        damage.accept(root);
        tag.putByteArray("History",root.toString().getBytes(StandardCharsets.UTF_8));
        var path=Files.createTempDirectory(Path.of(System.getProperty("check.sandbox")),"missing-"+name);
        var file=path.resolve(Ledger.KEY+".dat");
        var wrapped=new CompoundTag();wrapped.putInt("DataVersion",2975);wrapped.put("data",tag);
        NbtIo.writeCompressed(wrapped,file.toFile());
        var bytes=Files.readAllBytes(file);
        for(int i=0;i<2;i++){
            var db=new DimensionDataStorage(path.toFile(),DataFixers.getDataFixer());
            var invalid=BookIO.open(db,path,Ledger.KEY,n->Ledger.read(n,x.watch.chart.sites),Ledger::new);
            x.verify(invalid==null,"refuse "+name);
            db.save();
            x.verify(Arrays.equals(bytes,Files.readAllBytes(file)),"preserve "+name);
        }
    }
    private static void records(WorldChecks x)throws Exception{
        var source=x.f.ledger.save(new CompoundTag());
        var copy=Ledger.read(source,x.watch.chart.sites);
        x.verify(copy.sim.convoys.lanes.size()==7&&copy.sim.outworks.plans.size()>=4,"complete roster");
        protects(x,"route",o->o.getAsJsonObject("convoys").getAsJsonArray("lanes").remove(0));
        protects(x,"bothPermits",o->{
            var list=o.getAsJsonObject("outworks").getAsJsonArray("plans");
            list.remove(0);list.remove(0);
        });
        protects(x,"permits",o->o.remove("outworks"));
        protects(x,"cursor",o->o.getAsJsonObject("outworks").getAsJsonArray("plans").get(0).getAsJsonObject().remove("cursor"));
        protects(x,"signature",o->o.getAsJsonObject("outworks").getAsJsonArray("plans").get(0).getAsJsonObject().remove("signature"));
        say("MIG-02 five truncated registers rejected twice, original files preserved");
    }
    /** Check real blocks after decoration, including both independent flights. */
    static void ridge(WorldChecks x)throws Exception{
        Site fort=x.watch.chart.sites.stream().filter(p->p.house()==7&&p.type()==0).findFirst().orElseThrow();
        x.verify(fort.variant()==1,"expected cliff site "+fort);
        int hits=0;
        var g=x.w.getChunkSource().getGenerator();
        for(int side=-192;side<=192;side+=32){
            int[] heights=new int[4];int i=0;
            for(int depth:new int[]{204,0,-112,-204}){
                var pos=fort.at(side,0,depth);
                heights[i++]=g.getBaseHeight(pos.getX(),pos.getZ(),net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,x.w,x.w.getChunkSource().randomState())-1;
            }
            if(heights[3]-heights[0]>=32&&heights[3]-heights[1]>=11&&heights[2]-heights[1]>=5)hits++;
        }
        say("Ridge terrain "+fort+" original profile hits="+hits+"/13");
        CityChecks.load(x,fort.at(0,19,-39),4);
        for(int side:new int[]{-37,37})for(int d=0;d<=77;d++){
            int h=d<=19?(d*18+9)/19:d<=39?18:18+((d-39)*20+10)/38;
            passage(x,fort.at(side,h+1,-d));
        }
        for(int a=-64;a<=64;a++)passage(x,fort.at(a,19,-23));
        var shop=new TownTrade(x);
        shop.select(fort,"royal");
        var entry=fort.at(0,1,160);
        CityChecks.load(x,entry,1);
        passage(x,entry);
        var levels=new ArrayList<Integer>();
        for(int d=160;d<=174;d++){
            var p=fort.at(0,0,d);
            levels.add(x.w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                p.getX(),p.getZ()));
        }
        say("Ridge "+fort+" flights=2x78 gallery=129 workshop="+shop.pos+" south edge="+levels);
    }
    private static void passage(WorldChecks x,BlockPos feet){
        var level=x.w;
        x.verify(!level.getBlockState(feet.below()).getCollisionShape(level,feet.below()).isEmpty(),"support "+feet);
        for(int n=0;n<2;n++){
            var p=feet.above(n);
            x.verify(level.getBlockState(p).getCollisionShape(level,p).isEmpty()&&level.getFluidState(p).isEmpty(),
                "dry clearance "+p+" "+level.getBlockState(p));
        }
    }
    static void run(WorldChecks x,boolean pilot)throws Exception{
        if(pilot)records(x);
        var cities=x.watch.chart.sites.stream().filter(p->p.type()==0&&p.house()>0&&p.house()<=7&&
            (!pilot||p.house()==3||p.house()==7)).toList();
        x.verify(cities.size()==(pilot?2:7),"mapped capitals");
        x.verify(x.watch.chart.continent&&x.f.sim.continent,"new world");
        for(var site:cities){
            x.verify(site.districts(),"expected full city "+site);
            var mid=site.waypoint();
            int dx=site.dx(0,-1),dz=site.dz(0,-1);
            var entry=mid.offset(-dx*3,0,-dz*3);
            var end=mid.offset(dx*3,0,dz*3);
            CityChecks.load(x,mid,1);
            var host=x.host;
            host.moveTo(entry.getX()+.5,entry.getY(),entry.getZ()+.5,180+90*site.turn(),0);
            x.verify(x.w.noCollision(host),"entrance start "+site+" "+entry);
            for(int i=0;i<30;i++){
                host.move(MoverType.SELF,new Vec3(.2*dx,-.1,.2*dz));
                x.verify(host.isAlive()&&Math.abs(host.getY()-mid.getY())<=1.1&&!host.isInLava(),"entrance in use "+site);
            }
            var status=x.watch.landmarks.inspect(site);
            say("GEO-03 arrival "+x.w.getSeed()+" "+site+" start="+entry+" through="+mid+
                " target="+end+" actual="+host.blockPosition()+" "+status);
            x.verify(end.distToCenterSqr(host.position())<1.5&&status.valid(),"physical entrance "+site+" "+host.position());
            x.watch.book.discover(site);x.f.sim.outworks.visit(site.house(),x.f.sim.turn);
            x.w.getChunkSource().removeRegionTicket(TicketType.START,new ChunkPos(mid),2,Unit.INSTANCE);
            if(site.house()==5)tidal(x,site);
        }
        x.f.changed();
        say("GEO-03 "+x.w.getSeed()+" gates PASS cities="+cities.size()+" checks="+x.checked+" loaded="+
            x.w.getChunkSource().getLoadedChunksCount()+" cached="+CityPlan.cached());
    }
}
