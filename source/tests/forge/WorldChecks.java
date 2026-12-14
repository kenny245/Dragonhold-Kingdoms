package realm.kingdoms;

import java.util.*;
import java.nio.file.*;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.*;
import net.minecraft.Util;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.WorldStem;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Unit;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.storage.*;
import net.minecraftforge.common.util.FakePlayer;
import static realm.kingdoms.ForgeCheck.say;

/** Real noise, decoration, settlements and save files. The test only loads chunks
 * along an explicit visit. World time is advanced without waiting in real time. */
final class WorldChecks {
    static GameTestServer server(LevelStorageSource.LevelStorageAccess access,PackRepository packs,
            List<GameTestBatch> tests,String phase)throws Exception{
        boolean saved=Files.exists(access.getLevelPath(LevelResource.LEVEL_DATA_FILE));
        var setup=new WorldStem.InitConfig(packs,Commands.CommandSelection.DEDICATED,4,false);
        WorldStem.WorldDataSupplier fresh=(resources,config)->{
            var registries=RegistryAccess.builtinCopy();
            RegistryOps.createAndLoad(JsonOps.INSTANCE,registries,resources);
            var lookup=registries.freeze();
            var gen=WorldGenSettings.makeDefault(lookup).withSeed(false,OptionalLong.of(Crown.NORTHWIND));
            var settings=new LevelSettings("Frontier check",GameType.SURVIVAL,false,Difficulty.NORMAL,false,new GameRules(),config);
            return Pair.of(new PrimaryLevelData(settings,gen,Lifecycle.stable()),lookup);
        };
        var stem=WorldStem.load(setup,saved?WorldStem.DataPackConfigSupplier.loadFromWorld(access):()->DataPackConfig.DEFAULT,
                saved?WorldStem.WorldDataSupplier.loadFromWorld(access):fresh,Util.backgroundExecutor(),Runnable::run).get();
        stem.updateGlobals();
        say("Noise world "+phase+" from disk="+saved);
        return new GameTestServer(Thread.currentThread(),access,packs,stem,tests,new BlockPos(0,80,-56));
    }
    private static class Guest extends FakePlayer {
        List<String> messages=new ArrayList<>();
        Guest(ServerLevel w){super(w,new GameProfile(new UUID(45,781),"CourtGuest"));}
        @Override public net.minecraft.world.phys.Vec3 position(){return new net.minecraft.world.phys.Vec3(getX(),getY(),getZ());}
        @Override public BlockPos blockPosition(){return new BlockPos(getX(),getY(),getZ());}
        @Override public void displayClientMessage(Component message,boolean status){if(messages!=null)messages.add(message.getString());}
    }
    final GameTestServer server;
    final ServerLevel w;
    final Guest host;
    final Watch watch;
    final Frontier f;
    int checked;
    WorldChecks(GameTestServer server,ServerLevel w)throws Exception{
        this.server=server;this.w=w;
        host=new Guest(w);host.moveTo(.5,86,-56.5,0,0);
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
    private void clock(int n){((ServerLevelData)w.getLevelData()).setGameTime(w.getGameTime()+n);}
    private void settle(int turns){
        for(int i=0;i<turns;i++){
            clock(Expanse.PERIOD);
            f.sim.advance(f.geo,f.ledger::reserved,true);
            f.reserve();f.changed();watch.court.map.refresh();
        }
    }
    private void visit(Expanse.Town town){
        var cp=new ChunkPos(new BlockPos(town.x,town.y,town.z));
        w.getChunkSource().addRegionTicket(TicketType.START,cp,4,Unit.INSTANCE);
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)w.getChunk(cp.x+x,cp.z+z);
        host.moveTo(town.x+33.5,town.y+12,town.z+.5,0,0);
        Integer id;while((id=watch.chart.growing.poll())!=null)f.ledger.wild.set(id);
        verify(f.works.safeCell(town),"loaded footprint");
        say("Visit "+town.name+" "+town.x+","+town.y+","+town.z+" fresh="+f.ledger.newPlot(town)+" wild="+f.ledger.wild.cardinality());
    }
    private void moveWorkers(Expanse.Town t){
        var area=new net.minecraft.world.phys.AABB(new BlockPos(t.x,t.y,t.z)).inflate(38);
        for(var mob:w.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,area))
            if(mob.isAlive()&&!mob.isPassenger()&&!mob.isRemoved())w.tickNonPassenger(mob);
    }
    private void build(Expanse.Town t){
        for(int attempt=0;attempt<6;attempt++){
            visit(t);
            int key=t.tile();
            for(int tick=0;tick<3500&&t.tile()==key&&t.made<t.stage&&!t.frozen;tick++){
                clock(1);
                f.buildNext(w.getGameTime());
                if(t.hold==Expanse.OBSTRUCTED||tick%4==0)moveWorkers(t);
                if(tick%20==0)f.workers.clear();
            }
            say("Work "+t.name+" stage="+t.stage+" made="+t.made+" cursor="+t.cursor+" hold="+t.hold+" reason="+t.reason);
            if(t.tile()==key)break;
        }
        verify(t.made>=3&&t.surveyed,"terrain produced a working town");
        for(int j=0;j<5;j++){
            watch.settleBudget=2;
            f.pulse();
        }
        verify(t.households>0,"settled households");
        // Hold storage space open and ripen the field. Workers must still
        // cut the crop, carry it to the warehouse and register the receipt.
        var r=f.sim.realms[t.occupier];
        r.grain=80;r.wood=80;r.stone=80;
        w.setDayTime(1000);
        var plan=Charter.plan(t);
        for(var item:plan.crops){
            var crop=(net.minecraft.world.level.block.CropBlock)item.state().getBlock();
            var at=Charter.base(t).at(item.x(),item.y(),item.z());
            w.setBlock(at,crop.getStateForAge(crop.getMaxAge()),Masonry.FLAGS);
        }
        for(int tick=0;tick<3200&&r.grain==80;tick++){
            clock(1);moveWorkers(t);
            if(tick%20==0){f.workers.clear();f.workers.collect(t,plan);f.causeway.build(t);}
        }
        say("Registered "+t.households+" households, grain 80 -> "+r.grain+" road="+t.lane+" receipts="+t.hauls);
        verify(r.grain==82&&t.hauls>0&&!f.sim.deposit(t,t.loads[0],t.occupier),"physical receipt only once");
        host.moveTo(.5,86,-56.5,0,0);
        settle(1);
        f.ledger.setDirty();
    }
    void run(String phase)throws Exception{
        verify(w.getSeed()==Crown.NORTHWIND&&watch.chart.sites.size()==25,"seed and atlas preserved");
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
                verify(!Opening.restriction(w,watch.chart,false).isEmpty(),"same seed alone cannot activate an old world");
                watch.chart.fresh=true;
            }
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
                build(t);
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
