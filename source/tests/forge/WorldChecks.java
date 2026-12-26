package realm.kingdoms;

import java.util.*;
import java.nio.file.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Unit;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;
import net.minecraftforge.common.util.FakePlayer;
import static realm.kingdoms.ForgeCheck.say;

/** Real noise, decoration, settlements and save files. The test only loads chunks
 * along an explicit visit. World time is advanced without waiting in real time. */
final class WorldChecks {
    static GameTestServer server(LevelStorageSource.LevelStorageAccess access,PackRepository packs,
            List<GameTestBatch> tests,String phase)throws Exception{
        long seed=switch(phase){
            case "worldFresh","worldDeparted","worldBuilt","worldLegacy","worldLegacyBack" -> Crown.NORTHWIND;
            default -> Long.getLong("check.seed",42L);
        };
        return NoiseWorld.open(access,packs,tests,seed);
    }
    static class Guest extends FakePlayer {
        List<String> messages=new ArrayList<>();
        boolean viewing;
        @Override public boolean isSpectator(){return viewing||super.isSpectator();}
        Guest(ServerLevel w){super(w,new GameProfile(new UUID(45,781),"CourtGuest"));}
        @Override public net.minecraft.world.phys.Vec3 position(){return new net.minecraft.world.phys.Vec3(getX(),getY(),getZ());}
        @Override public BlockPos blockPosition(){return BlockPos.containing(getX(),getY(),getZ());}
        @Override public void displayClientMessage(Component message,boolean status){if(messages!=null)messages.add(message.getString());}
    }
    final GameTestServer server;
    final java.lang.reflect.Field gameTick;
    final ServerLevel w;
    final Guest host;
    final Watch watch;
    final Frontier f;
    int checked;
    WorldChecks(GameTestServer server,ServerLevel w)throws Exception{
        this.server=server;this.w=w;
        gameTick=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");
        gameTick.setAccessible(true);
        var start=w.getSharedSpawnPos();
        host=new Guest(w);host.moveTo(start.getX()+.5,86,start.getZ()+.5,0,0);
        w.addNewPlayer(host);
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        watch=ctor.newInstance(w);
        var live=Watch.class.getDeclaredField("live");live.setAccessible(true);live.set(null,watch);
        f=watch.frontier;
    }
    void verify(boolean ok,String why){
        if(!ok)throw new AssertionError(why);
        checked++;
    }
    void clock(int n){
        // Vanilla mob goal selection alternates on server ticks.
        long stamp=w.getGameTime()+n;
        try{gameTick.setInt(server,(int)stamp);}catch(IllegalAccessException failure){throw new AssertionError(failure);}
        ((ServerLevelData)w.getLevelData()).setGameTime(stamp);
    }
    void settle(int turns){
        for(int i=0;i<turns;i++){
            clock(Expanse.PERIOD);
            f.sim.advance(f.geo,f.ledger::reserved,true);
            f.reserve();f.changed();watch.court.map.refresh();
        }
    }
    // A synchronous terrain read need not have run the entity callbacks.
    // Pump the server queue before accelerating the actor under observation.
    void awaitEntity(String actor,java.util.function.BooleanSupplier ready){
        if(ready.getAsBoolean())return;
        say("Waiting for entity callbacks: "+actor);
        long limit=System.nanoTime()+10_000_000_000L;
        server.managedBlock(()->{
            if(ready.getAsBoolean()||System.nanoTime()>limit)return true;
            w.getChunkSource().pollTask();return false;
        });
        verify(ready.getAsBoolean(),actor+" did not become visible");
    }
    static final int TOWN_RADIUS=3;
    void visit(Expanse.Town town){
        var cp=new ChunkPos(new BlockPos(town.x,town.y,town.z));
        w.getChunkSource().addRegionTicket(TicketType.START,cp,TOWN_RADIUS+1,Unit.INSTANCE);
        for(int x=-TOWN_RADIUS;x<=TOWN_RADIUS;x++)for(int z=-TOWN_RADIUS;z<=TOWN_RADIUS;z++)w.getChunk(cp.x+x,cp.z+z);
        host.moveTo(town.x+33.5,town.y+12,town.z+.5,0,0);
        Integer id;while((id=watch.chart.growing.poll())!=null)f.ledger.growth(id);
        verify(f.works.safeCell(town),"loaded footprint");
        say("Visit "+town.name+" "+town.x+","+town.y+","+town.z+" fresh="+f.ledger.newPlot(town)+" wild="+f.ledger.wild.cardinality());
    }
    void finishDecoration(){
        // WorldGenRegion queues POI updates via MinecraftServer.execute.
        // A blocking getChunk loop alone does not run these server tasks.
        var done=new java.util.concurrent.atomic.AtomicBoolean();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(),()->done.set(true)));
        long until=System.nanoTime()+9_000_000_000L;
        server.managedBlock(()->done.get()||System.nanoTime()>until);
        verify(done.get(),"queued decoration callbacks");
    }
    private Map<BlockPos,BlockState> surfaceEvidence(Expanse.Town t){
        var marked=new HashMap<BlockPos,BlockState>();
        int min=512,max=-128,wet=0,far=0,tall=0;
        var unfamiliar=new TreeMap<String,Integer>();
        var base=Charter.base(t);
        for(var task:Charter.plan(t).surfaces){
            int x=t.x+base.dx(task.x(),task.z()),z=t.z+base.dz(task.x(),task.z());
            int surface=f.works.top(x,z);
            if(!f.works.withinReach(new BlockPos(x,surface,z),surface,t.y))far++;
            else if(surface>t.y+49)tall++;
            if(w.getBlockState(new BlockPos(x,surface,z)).is(net.minecraft.world.level.block.Blocks.WATER))wet++;
            while(surface>=t.y-11){
                var state=w.getBlockState(new BlockPos(x,surface,z));
                if(Masonry.cover(state)){surface--;continue;}
                if(!Masonry.filler(state)){
                    unfamiliar.merge(state.getBlock().toString(),1,Integer::sum);
                    marked.put(new BlockPos(x,surface,z),state);
                }
                break;
            }
            min=Math.min(min,surface);max=Math.max(max,surface);
        }
        say("Ground "+min+".."+max+" wet="+wet+" cliffs="+far+" tall="+tall+" non-soil="+unfamiliar);
        return marked;
    }
    void moveWorkers(Expanse.Town t){
        var area=new net.minecraft.world.phys.AABB(new BlockPos(t.x,t.y,t.z)).inflate(38);
        for(var mob:w.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,area))
            if(mob.isAlive()&&!mob.isPassenger()&&!mob.isRemoved())w.tickNonPassenger(mob);
    }
    private List<Human> farmers(Expanse.Town t){
        var area=new net.minecraft.world.phys.AABB(new BlockPos(t.x,t.base,t.z)).inflate(38);
        return w.getEntitiesOfClass(Human.class,area,
            p->p.project==t.id&&p.role()==Human.FARMHAND&&p.journey==0&&p.isAlive());
    }
    private void farmReport(Expanse.Town t,int tick){
        var lot=t.loads[0];
        say("Farm tick="+tick+" grain="+lot.state+" units="+lot.amount+" total receipts="+t.hauls+
            " farmers="+farmers(t).stream().map(p->p.getId()+" at "+p.blockPosition().toShortString()+
                " age="+p.tickCount+" shelter="+p.hiding()+" carrying="+(p.assignment==lot)+
                " pathDone="+p.getNavigation().isDone()).toList());
    }
    void build(Expanse.Town t,boolean interrupt){
        for(int attempt=0;attempt<6;attempt++){
            visit(t);
            int key=t.tile();boolean sawCrew=false;
            var realm=f.sim.realms[t.builder];
            int stage=t.stage,people=t.residents,launches=realm.launches,home=realm.home;
            int grain=realm.grain,wood=realm.wood,stone=realm.stone;
            int facing=t.azimuth,locked=t.surveyed?facing:-1,loaded=w.getChunkSource().getLoadedChunksCount();
            Map<BlockPos,BlockState> marked=Map.of();
            if(!t.surveyed){
                var biome=w.getBiome(new BlockPos(t.x,t.y,t.z)).unwrapKey().orElseThrow().location();
                say("Inspection "+(attempt+1)+" "+biome+" slope="+t.slope+" water="+t.water+" score="+t.score);
                marked=surfaceEvidence(t);
            }
            for(int tick=0;tick<3500&&t.tile()==key&&t.made<t.stage&&!t.frozen;tick++){
                clock(1);
                f.buildNext(w.getGameTime());
                if(t.tile()==key){
                    if(locked>=0)verify(t.azimuth==locked,"cannot turn after the first approval");
                    else if(!t.surveyed)verify(t.azimuth==facing&&t.virgin(),"no early turn or partial earthwork");
                    else{
                        locked=t.azimuth;
                        verify(loaded==w.getChunkSource().getLoadedChunksCount(),"inspection never loads other chunks");
                    }
                }
                if(t.made==0&&t.cursor>0&&!sawCrew){
                    var builders=new ArrayList<String>();
                    for(var body:w.getAllEntities())if(body instanceof Human p&&p.crew()&&p.project==t.id&&p.peer==0)
                        builders.add(p.blockPosition().toShortString());
                    if(!builders.isEmpty()){sawCrew=true;say("Crew cursor="+t.cursor+" grade="+t.base+" feet="+builders);}
                }
                if(t.hold==Expanse.OBSTRUCTED||tick%4==0)moveWorkers(t);
                if(tick%20==0)f.workers.clear();
                if(interrupt&&t.made==1&&t.cursor>0){
                    say("Interrupted construction at "+t.x+","+t.z+" age="+t.age+" made="+t.made+" cursor="+t.cursor);
                    f.changed();
                    return;
                }
            }
            say("Work "+t.name+" stage="+t.stage+" made="+t.made+" cursor="+t.cursor+" hold="+t.hold+" reason="+t.reason);
            for(var block:marked.entrySet())
                verify(w.getBlockState(block.getKey())==block.getValue(),"protected column changed at "+block.getKey());
            if(locked>=0&&locked!=facing)say("Turned "+facing+" -> "+locked+" retained blocks="+marked.size());
            verify(t.stage==stage&&t.residents==people&&realm.launches==launches&&realm.home==home&&
                realm.grain==grain&&realm.wood==wood&&realm.stone==stone,"same paid charter and supplies");
            if(t.tile()!=key){
                verify(t.virgin()&&f.sim.rejected.contains(key),"relocate only before the first write");
                if(!host.messages.isEmpty())say("Reroute "+host.messages.get(host.messages.size()-1));
            }else{
                if(t.made<t.stage){
                    var task=Charter.plan(t).phases.get(t.made+1).get(t.cursor);
                    var at=Charter.base(t).at(task.x(),task.y(),task.z());
                    var box=new net.minecraft.world.phys.AABB(at).inflate(.25,task.ground()?12:1,.25);
                    var nearby=w.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,box).stream()
                        .map(e->e.getType().toString()+" "+e.blockPosition()).toList();
                    say("Work paused at "+at+" task="+task+" nearby="+nearby);
                }
                break;
            }
        }
        verify(!interrupt&&t.made>=3&&t.surveyed,"terrain produced a working town");
        for(int j=0;j<5;j++){
            watch.settleBudget=2;
            f.pulse();
        }
        verify(t.households>0,"settled households");
        // A district that has just been loaded cannot collect twice during
        // the same watch. Enter physical production through the real handoff.
        int site=Justice.FRONTIER+t.id;
        w.setDayTime(1000);
        if(t.work.summary(f.sim.turn)){
            verify(!Harvest.mayProduce(f,site)&&farmers(t).isEmpty(),"no second harvest on arrival");
            say("Summary watch "+f.sim.turn+" excluded physical production");
            clock(Expanse.PERIOD);f.economyWatch(w.getGameTime());f.reserve();watch.court.map.refresh();
            verify(t.work.present&&!t.work.summary(f.sim.turn),"new watch belongs to the occupied town");
        }
        verify(Harvest.mayProduce(f,site)&&f.sim.canCollect(t),"physical shift available");
        var depot=Provision.border(f,t);
        verify(depot!=null&&depot.open(),"local granary open");
        int wheat=depot.count(Warehouse.WHEAT),seeds=depot.count(Warehouse.SEED);
        int royal=f.sim.realms[t.occupier].grain;
        say("Physical watch "+f.sim.turn+" depot="+depot.pos()+" wheat="+wheat+" seeds="+seeds);
        var plan=Charter.plan(t);
        for(var item:plan.crops){
            var crop=(net.minecraft.world.level.block.CropBlock)item.state().getBlock();
            var at=Charter.base(t).at(item.x(),item.y(),item.z());
            w.setBlock(at,crop.getStateForAge(crop.getMaxAge()),Masonry.FLAGS);
        }
        int receipts=t.hauls;
        var last=t.loads[0].state;
        Human farmer=null;
        Expanse.LocalLoad carried=null;
        for(int tick=0;tick<3200&&(carried==null||carried.pending());tick++){
            clock(1);moveWorkers(t);
            if(tick%20==0){f.workers.clear();f.workers.collect(t,plan);f.causeway.build(t);}
            if(tick==0)awaitEntity("farmer",()->farmers(t).stream().anyMatch(p->w.isPositionEntityTicking(p.blockPosition())));
            if(tick%20==0&&t.loads[0].pending()){
                var hands=farmers(t).stream().filter(p->p.assignment==t.loads[0]).toList();
                verify(hands.size()==1&&(farmer==null||farmer==hands.get(0))&&(carried==null||carried==t.loads[0]),
                    "one farmer carrying the original grain lot");
                farmer=hands.get(0);carried=t.loads[0];
            }
            if(tick==0||last!=t.loads[0].state||tick==3199)farmReport(t,tick);
            last=t.loads[0].state;
        }
        var grain=t.loads[0];
        int grainIn=depot.count(Warehouse.WHEAT)-wheat,seedIn=depot.count(Warehouse.SEED)-seeds;
        say("Registered "+t.households+" households, wheat +"+grainIn+" seeds +"+seedIn+
            " replanted="+grain.planted+" signed="+grain.signed+" road="+t.lane+" total receipts="+t.hauls);
        verify(farmer!=null&&farmer.assignment==null&&farmers(t).contains(farmer)&&carried==grain,
            "same farmer unloaded the original grain lot");
        verify(grainIn>0&&seedIn>=0&&grainIn+seedIn==grain.signed&&grain.amount==grain.signed+grain.planted&&
            t.hauls>receipts&&grain.state==Expanse.LocalLoad.State.RECEIVED&&grain.aboard()==0&&
            grain.owner==t.occupier&&farmer.getUUID().equals(grain.carrier)&&f.sim.realms[t.occupier].grain==royal,
            "account for every drop without minting royal rations");
        verify(!f.sim.deposit(t,grain,t.occupier,depot.bay())&&depot.count(Warehouse.WHEAT)==wheat+grainIn&&
            depot.count(Warehouse.SEED)==seeds+seedIn,"physical grain receipt only once");
        host.moveTo(.5,86,-56.5,0,0);
        settle(1);
        f.ledger.setDirty();
    }
    void sample(int ticks){
        int loaded=w.getChunkSource().getLoadedChunksCount();
        var times=new ArrayList<Long>();
        var q=f.ledger.terrain;
        long started=System.nanoTime();
        for(int i=0;i<ticks&&f.geo.scouting;i++){
            // Only the accelerated fixture waits. The real server defers a
            // busy probe and goes on running its court, troops and builders.
            if(q.reading!=null)q.reading.join();
            long begin=System.nanoTime();
            q.tick(w,f.geo,f.ledger);
            times.add(System.nanoTime()-begin);
        }
        verify(!times.isEmpty(),"survey advanced");
        verify(w.getChunkSource().getLoadedChunksCount()==loaded,"survey never loaded a chunk");
        Collections.sort(times);
        var cells=f.geo.cells;
        int lo=0,hi=0,shore=0,river=0;
        for(var c:cells){
            verify(c.y()>=63&&c.slope()<=10,"dry and buildable");
            if(c.y()<=66)lo++;
            if(c.y()>=90)hi++;
            if(c.water()>0)shore++;
            if(c.biome()==1)river++;
        }
        say("Survey cursor="+q.cursor+" cells="+cells.size()+" low/high/water/river="+lo+"/"+hi+"/"+shore+"/"+river+
            " loaded="+loaded+" slices="+times.size()+" p95 us="+times.get(times.size()*95/100)/1000+
            " max us="+times.get(times.size()-1)/1000+" server ms="+times.stream().mapToLong(v->v).sum()/1000000+
            " elapsed ms="+(System.nanoTime()-started)/1000000);
        if(ticks==80&&f.geo.scouting){
            var early=new Expanse();
            early.advance(f.geo,f.ledger::reserved,true);
            int nearby=early.towns.size();
            early.permit(true);
            var first=early.attempt(f.geo,early.realms[0],f.ledger::reserved);
            say("Opening at 80 survey slices, foreign="+nearby+" orange="+first);
        }
        var tag=f.ledger.save(new net.minecraft.nbt.CompoundTag());
        var copy=Ledger.read(tag);
        var restored=copy.terrain;
        verify(restored.reading==null,"no live task carried by a save");
        verify(restored.cursor==q.cursor&&restored.observations.equals(cells)&&restored.seat.equals(q.seat),"exact terrain restore");
        if(!restored.complete()){
            var scratch=new Survey(w.getSeed(),restored.observations,f.geo.hubs);
            for(int i=0;i<1024&&restored.reading==null&&!restored.complete();i++)restored.tick(w,scratch,copy);
            verify(restored.reading!=null,"interrupted survey resumes");
            int id=restored.activeTile(),cursor=restored.cursor;
            var value=restored.reading;
            restored.reading=new java.util.concurrent.CompletableFuture<>();
            restored.tick(w,scratch,copy);
            verify(restored.cursor==cursor&&!restored.reading.isDone(),"a late result never stalls or advances the journal");
            restored.reading=value;
            copy.occupied.set(id);
            restored.reading.join();restored.tick(w,scratch,copy);
            verify(restored.cursor>cursor&&scratch.cells.stream().noneMatch(cell->cell.key()==id),
                "protected during probe: no late publication");
            restored.detach();
            verify(restored.reading==null,"disconnect isolates a pending task");
        }
        tag.getCompound("Terrain").putInt("Cursor",-1);
        try{Ledger.read(tag);throw new AssertionError("corrupt journal accepted");}
        catch(IllegalStateException expected){verify(expected.getMessage().contains("terrain"),"diagnostic journal");}
    }
    void capital(){capital(1);}
    void capital(int house){
        var place=watch.chart.sites.stream().filter(s->s.house()==house&&s.type()==0).findFirst().orElseThrow();
        var city=Blueprint.forSite(place).city;
        var court=city==null?place.at(0,2,0):city.first("court").feet(place);
        if(city!=null){
            var stall=city.shops.stream().filter(p->p.profile().equals("market")).findFirst().orElseThrow();
            CityChecks.load(this,stall.feet(place),2);
            var guard=city.posts.get(0);
            CityChecks.load(this,place.at(guard.x(),guard.floor()+1,guard.z()),1);
            CityChecks.load(this,place.at(guard.toX(),guard.floor()+1,guard.toZ()),1);
        }
        CityChecks.load(this,court,city==null?4:2);
        var status=watch.landmarks.inspect(place);
        say("Fixed site "+place+" gate="+place.waypoint()+" "+status+" court="+court);
        verify(status.valid()&&status.houses()>0&&status.posts()>0,"foreign fixed site and functioning buildings");
        int enrolled=0,slot=0;
        for(var bed:Blueprint.forSite(place).beds)if(watch.book.house(w,place,bed,slot++))enrolled++;
        say("Actual fixed-site households="+enrolled);
        verify(enrolled>0,"residents took real beds and jobs after decoration");
        f.audience.pulse();
        var ruler=f.sim.realms[house].peers.find(f.sim.realms[house].peers.ruler);
        boolean immediate=w.getEntity(ruler.identity())!=null;
        if(!immediate)awaitEntity("monarch",()->w.getEntity(ruler.identity())!=null);
        var unit=w.getEntity(ruler.identity());
        say("Monarch visible on first pulse="+immediate+" after callbacks="+(unit!=null)+" ruler="+ruler.id);
        verify(unit instanceof Human p&&p.crew()&&p.house()==house&&p.peer==ruler.id&&p.isAlive(),"monarch at the atlas location");
    }
    void candidates(){
        var seat=f.ledger.terrain.seat;
        host.moveTo(seat.x()+.5,seat.y()+1,seat.z()+.5,0,0);
        f.audience.pulse();
        Set<UUID> first=new HashSet<>();
        for(var unit:w.getAllEntities())if(unit instanceof Human p&&p.crew()&&p.house()==0&&p.peer>0&&p.isAlive())first.add(p.getUUID());
        verify(!first.isEmpty(),"orange candidates on actual dry ground");
        host.moveTo(seat.x()+180,seat.y()+1,seat.z(),0,0);f.audience.pulse();
        host.moveTo(seat.x()+.5,seat.y()+1,seat.z()+.5,0,0);f.audience.pulse();
        Set<UUID> after=new HashSet<>();
        for(var unit:w.getAllEntities())if(unit instanceof Human p&&p.crew()&&p.house()==0&&p.peer>0&&p.isAlive())after.add(p.getUUID());
        verify(first.equals(after),"same candidates after returning");
    }
    private void seaTest(Expanse.Town t){
        var g=w.getChunkSource().getGenerator();
        int x=0,z=0,bottom=1000;
        for(int key=0;key<16384;key+=7){
            x=(key%128)*64-4064;z=(key/128)*64-4064;
            if(!f.geo.available(x,z)||f.ledger.reserved(key))continue;
            bottom=g.getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,w,w.getChunkSource().randomState())-1;
            if(bottom<48)break;
        }
        verify(bottom<48,"deep water present");
        int launches=f.sim.realms[0].launches,households=f.sim.realms[0].home;
        int grain=f.sim.realms[0].grain,wood=f.sim.realms[0].wood,stone=f.sim.realms[0].stone;
        int residents=t.residents,stage=t.stage;
        // Deliberately direct a paid but unbuilt charter at a deep basin.
        // This is a fault-injection case, not an ordinary generator decision.
        t.x=x;t.z=z;t.y=64;
        visit(t);
        int old=t.tile();
        for(int i=0;i<100&&old==t.tile()&&!t.frozen;i++)f.buildNext(w.getGameTime());
        verify(old!=t.tile()&&!t.surveyed&&t.made==0&&t.cursor==0,"relocated before any earthwork");
        var realm=f.sim.realms[0];
        verify(t.residents==residents&&t.stage==stage&&launches==realm.launches&&households==realm.home&&
            grain==realm.grain&&wood==realm.wood&&stone==realm.stone,"no double payment");
        say("Sea test "+x+","+z+" bottom="+bottom+" -> "+t.x+","+t.z+" paid rank="+stage+" unduplicated");
    }
    private void signForTerrain(String land){
        var all=new ArrayList<>(f.geo.cells);
        var g=w.getChunkSource().getGenerator();
        // Restrict the first orange choice for the terrain matrix only.
        // The real eligibility checks, ranking and funding remain in effect.
        f.geo.cells.removeIf(c->!switch(land){
            case "coast" -> c.y()<=66&&c.water()>0;
            case "high" -> c.y()>=95;
            case "river" -> {
                boolean river=false;
                for(int x=-2;x<=2&&!river;x++)for(int z=-2;z<=2;z++)
                    if(g.getBiomeSource().getNoiseBiome((c.x()>>2)+x*8,16,(c.z()>>2)+z*8,w.getChunkSource().randomState().sampler()).is(net.minecraft.world.level.biome.Biomes.RIVER)){
                        river=true;break;
                    }
                yield river;
            }
            case "sea" -> true;
            default -> throw new IllegalArgumentException(land);
        });
        say("Terrain case "+land+" candidate count="+f.geo.cells.size());
        f.toggle(host,true);f.toggle(host,true);
        f.geo.cells.clear();f.geo.cells.addAll(all);
    }
    private void longRun(){
        var test=Ledger.read(f.ledger.save(new net.minecraft.nbt.CompoundTag()));
        int existing=w.getChunkSource().getLoadedChunksCount();
        long start=System.nanoTime();
        for(int n=1;n<=20000;n++){
            test.sim.advance(f.geo,test::reserved,true);
            if(n%500==0)test=Ledger.read(test.save(new net.minecraft.nbt.CompoundTag()));
        }
        var m=test.sim;
        say("Long run turns=20000 ms="+(System.nanoTime()-start)/1000000+" towns="+m.towns.size()+
            " fought="+(m.nextWar-1)+" changes="+m.taken+" deserted="+m.deserted+" recovered="+m.recovered);
        verify(existing==w.getChunkSource().getLoadedChunksCount()&&m.towns.size()<=32,"no remote terrain forcing");
        verify(m.taken>0&&m.deserted>0&&m.recovered>0&&m.towns.stream().noneMatch(t->t.builder==0&&t.occupier>0),
            "wars, reflag, revival and orange protection");
    }
    private void random(String phase)throws Exception{
        verify(w.getSeed()==Long.getLong("check.seed",42L),"keep selected seed");
        verify(f!=null&&f.allowed(host)&&f.ledger.terrain!=null,"frontier for default noise "+watch.opening);
        var atlas=watch.chart;
        var seat=f.ledger.terrain.seat;
        verify(!atlas.home&&!watch.marked&&MapChecks.complete(atlas.sites)&&atlas.sites.get(0).equals(seat),"orange and all fixed sites");
        say("Seat "+seat+" initial spawn="+w.getSharedSpawnPos());
        var m=f.sim;var orange=m.realms[0];
        if(phase.equals("worldTerrain")){candidates();capital();}
        if(phase.equals("worldSurvey")){
            verify(atlas.fresh&&f.geo.scouting&&m.turn==0,"starting a new survey");
            sample(80);
            verify(f.geo.scouting,"survey in progress");
            return;
        }
        if(phase.equals("worldVoyage")||phase.equals("worldTerrain")){
            if(phase.equals("worldVoyage"))
                verify(!atlas.fresh&&f.ledger.terrain.cursor>0&&m.turn==0,"resume survey");
            if(phase.equals("worldTerrain"))sample(80);
            sample(100000);
            verify(!f.geo.scouting&&!f.geo.cells.isEmpty(),"survey complete");
            int loaded=w.getChunkSource().getLoadedChunksCount();
            settle(16);
            verify(orange.launches==0&&m.towns.stream().map(t->t.builder).distinct().count()==7,"all seven depart independently");
            verify(m.towns.stream().anyMatch(t->t.stage>=1)&&w.getChunkSource().getLoadedChunksCount()==loaded,"remote settlements");
            if(phase.equals("worldTerrain"))signForTerrain(System.getProperty("check.land","sea"));
            else {f.toggle(host,true);f.toggle(host,true);}
            verify(orange.launches==1&&m.charter,"one orange departure");
            orange.peers.members.get(0).remember(m.turn,Peerage.Deed.AID,0);
            f.changed();
            if(phase.equals("worldVoyage"))return;
        }
        verify(!f.geo.scouting&&orange.peers.members.get(0).memories.size()==1&&m.charter,"charter and peer");
        var t=m.towns.stream().filter(a->a.builder==0).findFirst().orElseThrow();
        if(phase.equals("worldTerrain")||phase.equals("worldBuild")){
            verify(t.stage<1&&m.turn==16,"in transit");
            settle(74);
            verify(t.stage>=3&&t.occupier==0,"orange protected");
            if(phase.equals("worldTerrain")&&System.getProperty("check.land","sea").equals("sea"))seaTest(t);
            build(t,phase.equals("worldBuild"));
        }else if(phase.equals("worldFinish")){
            verify(t.made==1&&t.cursor>0,"partial building reopened");
            build(t,false);
        }else if(phase.equals("worldReturn")){
            verify(t.surveyed&&t.made>=3&&t.households>0&&t.hauls>0,"deliveries and settlement after return");
            visit(t);
            var seen=Chronicle.decode(Chronicle.view(m)).town(t.id);
            verify(t.x==seen.x&&t.z==seen.z&&t.base==seen.base,"report matches town");
            var home=Charter.plan(t).homes.get(0);
            verify(Landmarks.house(w,Charter.base(t),home.home()),"real home matches coordinates");
            longRun();
        }else throw new IllegalArgumentException(phase);
        say(phase+" PASS "+checked+" turn="+m.turn+" launches="+orange.launches+" towns="+m.towns.size()+
            " royal="+orange.peers.members.get(0).identity());
    }
    private void slope(){
        verify(w.getSeed()==-7046029254386353131L,"replay seed");
        var t=new Expanse.Town();
        t.id=1;t.occupier=t.builder=0;t.stage=6;t.residents=10;
        t.x=-1120;t.y=64;t.z=-32;t.azimuth=2;t.name="橙湾溪亭";
        f.sim.permit(true);f.sim.turn=90;f.sim.towns.add(t);f.reserve();
        clock(108002);
        build(t,false);
        verify(t.made==6,"crew reached all six construction phases");
    }
    void run(String phase)throws Exception{
        if(phase.startsWith("worldBorder")){BorderChecks.run(this,phase);return;}
        if(Set.of("worldGrain","worldIron","worldLamp").contains(phase)){new TownTrade(this).run(phase);return;}
        if(phase.startsWith("worldWorkshop")){WorkshopChecks.run(this,phase);return;}
        if(phase.startsWith("worldDuty")){WorkdayChecks.run(this,phase);return;}
        if(phase.startsWith("worldSeam")){SeamChecks.run(this,phase);return;}
        if(phase.startsWith("worldWoodland")){SurfaceChecks.workshop(this,phase);return;}
        if(phase.startsWith("worldSurface")){SurfaceChecks.run(this,phase.equals("worldSurfaceBefore"));return;}
        if(phase.startsWith("worldSpacing")){VillageContacts.run(this,phase);return;}
        if(phase.startsWith("worldRevisit")){RevisitChecks.run(this,phase);return;}
        if(phase.startsWith("worldMarket")){MarketFate.run(this,phase);return;}
        if(phase.startsWith("worldCircuit")){CircuitChecks.run(this,phase);return;}
        if(phase.startsWith("worldSupply")){SupplyChecks.run(this,phase);return;}
        if(phase.startsWith("worldServices")){ServiceChecks.run(this,phase);return;}
        if(phase.startsWith("worldYard")){YardChecks.run(this,phase);return;}
        if(phase.startsWith("worldRoute")){RouteChecks.run(this,phase);return;}
        if(phase.startsWith("worldTreaty")){new TreatyTrade(this).run(phase);return;}
        if(phase.equals("worldCampaigns")){ContinentalCampaigns.run(this);return;}
        if(phase.startsWith("worldCity")){CityChecks.run(this,phase);return;}
        if(phase.startsWith("worldMap")||phase.equals("worldGrid")){MapChecks.run(this,phase);return;}
        if(phase.equals("worldBaseline")){BaselineAtlas.visit(this);return;}
        if(phase.startsWith("worldBranch")){BranchWorld.run(this,phase);return;}
        if(phase.equals("worldSlope")){slope();return;}
        if(phase.equals("worldSlices")){SliceChecks.run(this);return;}
        if(phase.equals("worldProfile")){new ProfileCheck(this).run();return;}
        if(phase.startsWith("worldMod")||Set.of("worldFlat","worldNoStructures","worldLarge","worldSingle").contains(phase)){
            new TerrainMods(this).run(phase);return;
        }
        if(phase.startsWith("worldExisting")){new ExistingWorld(this).run(phase);return;}
        if(w.getSeed()!=Crown.NORTHWIND){random(phase);return;}
        verify(w.getSeed()==Crown.NORTHWIND&&MapChecks.complete(watch.chart.sites),"seed and atlas preserved");
        boolean legacy=phase.startsWith("worldLegacy");
        verify(watch.marked==legacy&&Files.exists(BookIO.directory(w).resolve("dragonhold.guard"))==legacy,"legacy marker");
        verify(f!=null&&f.allowed(host),"enabled for host");
        verify(watch.court.map.sites.containsKey(0)&&((watch.court.map.at(0,-56)!=null)==legacy),"seat and village claims");
        var m=f.sim;
        var orange=m.realms[0];
        var royal=orange.peers.members.get(0);
        if(phase.equals("worldFresh")||phase.equals("worldLegacy")){
            verify((legacy||watch.chart.fresh)&&!m.charter&&m.towns.isEmpty(),"fresh and unsigned");
            if(!legacy){
                watch.chart.fresh=false;
                verify(Opening.check(w,watch.chart,false)==Opening.ASK,"same seed alone cannot activate an old world");
                watch.chart.fresh=true;
            }
            if(watch.chart.continent)sample(100000);
            int loaded=w.getChunkSource().getLoadedChunksCount();
            settle(16);
            verify(m.towns.stream().anyMatch(t->t.stage>=1)&&orange.launches==0&&
                m.towns.stream().map(t->t.builder).distinct().count()==7,"seven autonomous neighbours");
            verify(loaded==w.getChunkSource().getLoadedChunksCount(),"no remote generation");
            say("Remote turn "+m.turn+" towns="+m.towns.size()+" loaded chunks="+loaded);
            f.toggle(host,true);f.toggle(host,true);
            verify(orange.launches==1&&m.charter,"one expedition");
            royal.remember(m.turn,Peerage.Deed.AID,0);
            f.changed();
        }else{
            verify(!watch.chart.fresh&&m.charter&&orange.launches>=1&&royal.memories.size()==1,"restored charter and memory");
            var t=m.towns.stream().filter(a->a.builder==0).findFirst().orElseThrow();
            if(phase.equals("worldLegacyBack")){
                verify(t.stage<1&&m.turn==16&&orange.launches==1,"legacy court and expedition continue");
                settle(10);
                verify(t.stage>=1&&orange.launches==1,"no duplicated expedition");
            }else if(phase.equals("worldDeparted")){
                verify(t.stage<1&&m.turn==16,"reopened in transit");
                settle(74);
                verify(t.stage>=3&&t.occupier==0,"operating orange town");
                build(t,false);
            }else{
                verify(t.made>=3&&t.hauls>0&&t.households>0,"built town, census and deposit persisted");
                visit(t);
                var home=Charter.plan(t).homes.get(0);
                verify(Landmarks.house(w,Charter.base(t),home.home()),"buildings still match map position");
            }
        }
        say(phase+" PASS "+checked+" turn="+m.turn+" towns="+m.towns.size()+" royal="+royal.identity());
    }
}
