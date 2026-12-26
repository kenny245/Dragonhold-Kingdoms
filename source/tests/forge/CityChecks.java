package realm.kingdoms;

import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.entity.*;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import static realm.kingdoms.ForgeCheck.say;

/** Read the actual Forge registry, rotated states, chunk clipping and on-disk leases. */
final class CityChecks {
    private static final Path ROOT=Path.of(System.getProperty("check.sandbox"));
    private static BlockState expected(Blueprint plan,BlockPos q){
        var col=plan.column(q.getX(),q.getZ());
        if(col!=null)for(int i=0;i<col.heights.length;i++)if(col.heights[i]==q.getY())return plan.palette[col.states[i]];
        return Blocks.AIR.defaultBlockState();
    }

    static void assets()throws Exception{
        int n=0,markers=0;
        try(var index=Crown.resource("cities/index.txt")){
            for(var key:index.lines().toList()){
                String[] parts=key.split("-");
                for(int r=0;r<4;r++){
                    var p=new Site(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),-8137,71,-4129,r,parts[2].charAt(0)-64,true);
                    var b=Blueprint.forSite(p);
                    var c=b.city;
                    if(c.homes.isEmpty()||c.lots.size()!=c.homes.size()||!c.entrance.feet(p).equals(p.waypoint()))throw new AssertionError(key);
                    for(var m:c.points){
                        var at=m.block(p);
                        int x=at.getX()-p.x(),z=at.getZ()-p.z();
                        if(p.dx(x,-z)!=m.at().getX()||-p.dz(x,-z)!=m.at().getZ())throw new AssertionError(m);
                        if(m.kind().equals("loot")&&!expected(b,m.at()).is(Blocks.CHEST))throw new AssertionError(m);
                        if(m.kind().equals("home")){
                            var state=expected(b,m.at());
                            var paired=at.relative(state.getValue(net.minecraft.world.level.block.BedBlock.FACING).getOpposite());
                            int a=paired.getX()-p.x(),d=paired.getZ()-p.z();
                            var foot=expected(b,new BlockPos(p.dx(a,-d),m.at().getY(),-p.dz(a,-d)));
                            if(!foot.is(state.getBlock())||foot.getValue(net.minecraft.world.level.block.BedBlock.PART)!=
                                    net.minecraft.world.level.block.state.properties.BedPart.FOOT)throw new AssertionError("bed "+m);
                        }
                        markers++;
                    }
                    n++;
                }
                say("City assets "+key+" all turns, four floor divisions");
            }
        }
        if(n!=43*4||CityPlan.cached()>384)throw new AssertionError("missing designs or unbounded cache");
        say("BLD-01 city assets PASS plans="+n+" points="+markers+" cached="+CityPlan.cached());
    }

    static void load(WorldChecks x,BlockPos at,int radius){
        var cp=new ChunkPos(at);
        var chunks=x.w.getChunkSource();
        long start=System.nanoTime();
        chunks.addRegionTicket(TicketType.START,cp,radius+1,Unit.INSTANCE);
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++)x.w.getChunk(cp.x+dx,cp.z+dz);
        x.finishDecoration();
        x.host.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        say("City window "+at.toShortString()+" radius="+radius+" ms="+(System.nanoTime()-start)/1_000_000+
                " loaded="+chunks.getLoadedChunksCount()+" cached="+CityPlan.cached());
    }
    // GameTestServer is executing a synchronous scenario. Vanilla retrieves the
    // persisted residents only when its entity manager processes the disk queue.
    static void restore(WorldChecks x,BlockPos at,UUID expected)throws Exception{
        restore(x,x.w,at,expected);
    }
    static void restore(WorldChecks x,ServerLevel level,BlockPos at,UUID expected)throws Exception{
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(PersistentEntitySectionManager<?>)field.get(level);
            manager.updateChunkStatus(new ChunkPos(at),Visibility.TICKING);
            x.awaitEntity("tenant "+expected,()->{
                manager.tick();
                return expected==null?manager.areEntitiesLoaded(new ChunkPos(at).toLong()):level.getEntity(expected)!=null;
            });
        }
    }
    /** New generated streets must be clear all the way up. A late spring or
     * boulder at a chunk seam may be invisible at each counter's feet. */
    static void inspectSky(WorldChecks x,Site p,BlockPos origin){
        int lava=0,rocks=0,checked=0,top=0,cuts=0;
        var plan=Blueprint.forSite(p);
        var g=x.w.getChunkSource().getGenerator();
        var pos=new BlockPos.MutableBlockPos();
        for(int sx=-46;sx<=46;sx++)for(int sz=-46;sz<=46;sz++){
            int a=origin.getX()+sx,b=origin.getZ()+sz;
            var column=plan.column(p.dx(a-p.x(),p.z()-b),-p.dz(a-p.x(),p.z()-b));
            if(column==null||column.margin!=0||!x.w.hasChunk(a>>4,b>>4))continue;
            int roof=p.y()+column.heights[column.heights.length-1];
            int end=x.w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,a,b);
            for(int h=p.y()+column.heights[0];h<end;h++){
                var state=x.w.getBlockState(pos.set(a,h,b));
                if(state.is(Blocks.LAVA)){if(lava++<5)say("Hot column "+pos.toShortString());}
                if(h>roof&&state.is(Blocks.MOSSY_COBBLESTONE)){if(rocks++<5)say("Unplanned rock "+pos.toShortString());}
            }
            checked++;
            if((sx%9==0)&&(sz%9==0)){
                int natural=g.getBaseHeight(a,b,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,x.w,x.w.getChunkSource().randomState())-1;
                top=Math.max(top,natural);cuts=Math.max(cuts,natural-column.heights[0]-p.y());
            }
        }
        say("Street audit "+p.label()+" columns="+checked+" maxNatural="+top+" maxCut="+cuts+" lava="+lava+" rocks="+rocks);
        x.verify(checked>500&&lava==0&&rocks==0,"clear city streets");
    }
    private static List<String> market(WorldChecks x,Site p,boolean reopening)throws Exception{
        var b=Blueprint.forSite(p);
        var c=b.city;
        var centre=c.points.stream().filter(m->m.kind().equals("shop")&&m.profile().equals("market")).findFirst().orElseThrow();
        load(x,centre.feet(p),3);
        inspectSky(x,p,centre.feet(p));
        var status=x.watch.landmarks.inspect(p);
        say("Market "+p.label()+" turn="+p.turn()+" form="+p.variant()+" "+status);
        x.verify(status.valid()&&status.houses()>0,"market identified, jobs active");
        int enrolled=0;
        var shop=centre.block(p);
        x.verify(x.w.getBlockState(shop).is(expected(b,centre.at()).getBlock()),"counter at marker "+shop);
        var position=centre.feet(p);
        x.verify(Watch.clear(x.w,position),"market access "+position);
        var roster=new ArrayList<String>();
        var near=new ArrayList<UUID>();
        for(int i=0;i<c.homes.size();i++){
            var home=c.homes.get(i);
            var address=c.lots.get(i).feet(p);
            // Reload the actual home of each enrolled tenant. Newly ticking
            // chunks around the edge need not match the first visit's margin.
            if(!reopening&&x.watch.book.house(x.w,p,home,i))enrolled++;
            var uuid=x.watch.book.tenant(p,i);
            if(uuid==null)continue;
            if(address.distSqr(shop)<=12*12)near.add(uuid);
            if(reopening){
                x.w.getChunk(address.getX()>>4,address.getZ()>>4);
                restore(x,address,uuid);
            }else x.awaitEntity("tenant",()->x.w.getEntity(uuid)!=null);
            var v=(Human)x.w.getEntity(uuid);
            x.verify(v.getPersistentData().getString("DragonholdLot").equals(c.lots.get(i).key(p)),"street address");
            if(!reopening){
                v.setVillagerXp(23);
                v.getInventory().setItem(7,new ItemStack(Items.EMERALD,2));
            }
            roster.add(c.lots.get(i).key(p)+" "+v.getUUID()+" "+v.getVillagerXp()+" "+
                    v.getInventory().getItem(7).getCount());
            x.verify(!x.watch.book.house(x.w,p,home,i),"no second tenant");
        }
        say("City leases "+p.key()+" new="+enrolled+" occupants="+roster.size()+" local merchants="+near.size());
        x.verify(!roster.isEmpty()&&!near.isEmpty()&&(reopening?enrolled==0:enrolled>0),"same living merchants");
        say("Counter "+shop.toShortString()+" block="+x.w.getBlockState(shop));
        return roster;
    }
    static void canopy(WorldChecks x){
        var city=x.watch.chart.sites.stream().filter(s->s.house()==3&&s.type()==0).findFirst().orElseThrow();
        // From seed 42's south gate, an isolated leaf appeared at (682,81,-3819)
        // six columns in from both chunk edges. Reproduce the northbound visit.
        x.verify(city.districts(),"continental grain market");
        var spot=city.at(34,13,109);
        load(x,city.waypoint(),2);load(x,spot,3);
        var plan=Blueprint.forSite(city);
        int examined=0,leaves=0;
        for(int a=0;a<=76;a++)for(int b=66;b<=146;b++){
            var col=plan.column(a,b);
            if(col==null||col.margin!=0)continue;
            int top=col.heights[col.heights.length-1]+1;
            var pos=city.at(a,top,b);
            if(!Watch.loaded(x.w,pos,0))continue;
            examined++;
            int end=x.w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,pos.getX(),pos.getZ());
            for(int y=pos.getY();y<end;y++){
                var here=pos.atY(y);
                var state=x.w.getBlockState(here);
                if(state.is(net.minecraft.tags.BlockTags.LEAVES)||state.is(Blocks.VINE))
                    if(leaves++<6)say("Canopy "+here+" "+state);
            }
        }
        say("BLD-01 canopy "+city+" plotted="+examined+" unplanned foliage="+leaves+" near "+spot);
        x.verify(examined>=3000&&leaves==0&&x.w.getBlockState(spot).isAir(),"clear southern approach");
        say("BLD-01 canopy PASS");
    }
    static void run(WorldChecks x,String phase)throws Exception{
        if(phase.equals("worldCitySky")){canopy(x);return;}
        var result=new ArrayList<String>();
        boolean again=phase.equals("worldCityReopen");
        for(int h:again?new int[]{7,3}:new int[]{3,7}){
            var p=x.watch.chart.sites.stream().filter(s->s.house()==h&&s.type()==0).findFirst().orElseThrow();
            x.verify(p.districts(),"districts "+h);
            result.addAll(market(x,p,again));
        }
        Collections.sort(result);
        Path file=ROOT.resolve("leases.txt");
        if(again){
            var original=Files.readAllLines(file);
            if(!original.equals(result))say("Saved "+original+" vs reopened "+result);
            x.verify(original.equals(result),"same leases, experience and offers");
        }
        else Files.write(file,result);
        var tag=x.watch.book.save(new CompoundTag());
        var copy=Census.read(tag);
        x.verify(copy.save(new CompoundTag()).equals(tag),"district save");
        tag.remove("Lots");
        try{Census.read(tag);throw new AssertionError("truncated list accepted");}
        catch(IllegalStateException correct){x.verify(correct.getMessage().contains("Lots"),"protection signal");}
        x.f.changed();
        say("BLD-02/03 "+phase+" PASS occupants="+result.size()+" checks="+x.checked);
    }
}
