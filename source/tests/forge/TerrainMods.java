package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.block.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fml.ModList;
import static realm.kingdoms.ForgeCheck.say;

/** Verify a real mod biome appears both in the generator and at the destination.
 * Merely discovering a mod JAR is insufficient. */
final class TerrainMods {
    final WorldChecks test;
    final ServerLevel w;
    final Watch watch;
    final String profile=System.getProperty("check.profile");
    final String route=System.getProperty("check.land","");
    final boolean targeted=!route.equals("ordinary");
    TerrainMods(WorldChecks test){this.test=test;w=test.w;watch=test.watch;}
    private boolean matches(Survey.Cell p){
        var g=w.getChunkSource().getGenerator();
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(!g.getBiomeSource().getNoiseBiome((p.x()>>2)+x,p.y()>>2,(p.z()>>2)+z,w.getChunkSource().randomState().sampler()).unwrapKey().orElseThrow()
                .location().getNamespace().equals(profile))return false;
        return true;
    }
    private void materials(){
        test.verify(Masonry.cover(Blocks.MOSS_CARPET.defaultBlockState()),"natural woodland cover");
        test.verify(!Masonry.cover(Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true))&&
                    !Masonry.cover(Blocks.WHEAT.defaultBlockState())&&!Masonry.cover(Blocks.CHEST.defaultBlockState())&&
                    !Masonry.cover(Blocks.OAK_STAIRS.defaultBlockState())&&!Masonry.filler(Blocks.DIRT_PATH.defaultBlockState())&&
                    !Masonry.cover(Blocks.PUMPKIN.defaultBlockState())&&!Masonry.cover(Blocks.REDSTONE_WIRE.defaultBlockState())&&
                    !Masonry.cover(Blocks.STONE_SLAB.defaultBlockState())&&!Masonry.filler(Blocks.STONE_SLAB.defaultBlockState()),
                    "player leaves, crops, inventory and village structures stay protected");
        if(profile.equals("biomesoplenty")){
            var branch=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("biomesoplenty:dead_branch"));
            test.verify(branch!=Blocks.AIR&&Masonry.cover(branch.defaultBlockState()),"tagged dead branch");
            var petal=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("biomesoplenty:huge_clover_petal"));
            test.verify(petal!=Blocks.AIR&&Masonry.cover(petal.defaultBlockState()),"clover from the natural canopy");
            // The same block under a player edit still vetoes a write.
            var marker=w.getSharedSpawnPos().atY(w.getMaxBuildHeight()-2);
            var old=w.getBlockState(marker);
            var ledger=watch.frontier.ledger;
            test.verify(old.isAir()&&!ledger.claims.at(w,marker),"empty marker in the isolated test world");
            try{
                Frontier.touched(w,marker,old,false);
                test.verify(w.setBlock(marker,petal.defaultBlockState(),Masonry.FLAGS)&&ledger.claims.at(w,marker),
                    "player-placed clover stays protected");
            }finally{w.setBlock(marker,old,Masonry.FLAGS);}
            test.verify(!ledger.claims.at(w,marker),"restoring the marker releases its claim");
        }
        if(profile.equals("regions_unexplored")){
            var moss=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("regions_unexplored:mossy_stone"));
            test.verify(moss!=Blocks.AIR&&!Masonry.cover(moss.defaultBlockState())&&!Masonry.filler(moss.defaultBlockState()),
                "stonework remains protected");
        }
    }
    // The compatibility run challenges the normal allocator with only the
    // pack's biomes. DK_TEST_LAND=ordinary also exercises unrestricted play.
    private void plots(String step,Runnable action){
        var cells=watch.frontier.geo.cells;
        if(!targeted){
            say(step+" unrestricted choices="+cells.size());
            action.run();return;
        }
        var all=new ArrayList<>(cells);
        cells.removeIf(c->!matches(c));
        say(step+" "+profile+" choices="+cells.size()+" of "+all.size());
        try{action.run();}finally{cells.clear();cells.addAll(all);}
    }
    private void journey(Expanse.Town town,int turns){
        var f=watch.frontier;
        var m=f.sim;
        int start=m.turn;
        test.settle(town.due-start);
        test.verify(town.stage==0&&town.residents==4&&m.realms[0].launches==1,"one departing company");
        var seat=f.ledger.terrain.seat;
        test.host.moveTo(town.ax+9.5,seat.y()+1,town.az+.5,0,0);
        // The first point on the route can be impassable. Sample the normal
        // 20-tick dispatches within the first accelerated round, stopping at
        // the first actual hire. Never retry or replace a registered actor.
        int startTick=m.remainder;
        for(;m.remainder<Expanse.PERIOD;m.remainder+=20){
            f.workers.road(town);
            if(Arrays.stream(town.migrantIds,0,3).anyMatch(Objects::nonNull))break;
        }
        int observed=m.remainder;
        m.remainder=startTick;
        var party=Arrays.stream(town.migrantIds,0,3).toList();
        say("Orange charter "+town.id+" at "+town.ax+","+town.az+" toward "+town.x+","+town.z+
            " paid for "+town.residents+" households, tick="+observed+" delegates="+party);
        test.verify(party.stream().noneMatch(Objects::isNull)&&new HashSet<>(party).size()==3,"three representatives at departure");
        test.awaitEntity("settlers",()->party.stream().allMatch(id->w.getEntity(id) instanceof Human p&&p.crew()&&
            p.project==town.id&&p.house()==0&&p.isAlive()));
        test.settle(town.due-m.turn);
        f.workers.recall();
        test.verify(town.stage==1&&town.claimed&&town.residents==4&&Arrays.stream(town.migrantIds).allMatch(Objects::isNull),
            "single arrival and retired delegates");
        test.settle(start+turns-m.turn);
    }
    private Map<Integer,UUID> residents(Expanse.Town t)throws Exception{
        var families=new LinkedHashMap<Integer,UUID>();
        var homes=Charter.plan(t).homes;
        var base=Charter.base(t);
        for(int i=0;i<homes.size();i++)if(homes.get(i).rank()<=t.made){
            var id=watch.book.household(t.id,i);
            test.verify(id!=null&&Landmarks.house(w,base,homes.get(i).home()),"registered bed and work site");
            families.put(512+t.id*8+i,id);
        }
        test.verify(families.size()==t.households&&new HashSet<>(families.values()).size()==families.size(),
            "unique household in every finished home");
        // Residents may walk out of their home's chunk. Process the vanilla
        // entity queue once for the visited window, never generate terrain.
        int loaded=w.getChunkSource().getLoadedChunksCount();
        long pending=families.values().stream().filter(id->w.getEntity(id)==null).count();
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(PersistentEntitySectionManager<?>)field.get(w);
            int radius=WorldChecks.TOWN_RADIUS;
            for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                var cp=new ChunkPos((t.x>>4)+dx,(t.z>>4)+dz);
                if(w.getChunkSource().getChunkNow(cp.x,cp.z)!=null)manager.updateChunkStatus(cp,Visibility.TICKING);
            }
            test.awaitEntity("town households",()->{
                manager.tick();
                return families.values().stream().allMatch(id->w.getEntity(id)!=null);
            });
            break;
        }
        test.verify(w.getChunkSource().getLoadedChunksCount()==loaded,"resident check never loads a new chunk");
        var seen=new HashSet<Integer>();
        for(var entity:w.getAllEntities())if(entity instanceof Human v&&v.isAlive()){
            int slot=ResidentIndex.slot(v);
            if(families.containsKey(slot))test.verify(families.get(slot).equals(v.getUUID())&&seen.add(slot),"original settler "+slot);
        }
        test.verify(seen.equals(families.keySet()),"every signed household alive and present");
        say("Confirmed "+seen.size()+" living households, initially unseen="+pending);
        return families;
    }
    private void unsupported(String phase)throws Exception{
        var expected=switch(phase){
            case "worldFlat"->Opening.FLAT;
            case "worldSingle"->Opening.ONE_BIOME;
            case "worldNoStructures"->Opening.NO_STRUCTURES;
            case "worldLarge"->Opening.GENERATOR;
            default->throw new IllegalArgumentException(phase);
        };
        test.verify(watch.opening==expected&&watch.frontier==null&&watch.court!=null,"remaining systems safe");
        var dispatch=Watch.class.getDeclaredMethod("dispatch");dispatch.setAccessible(true);
        dispatch.invoke(watch);dispatch.invoke(watch);
        Watch.accept(test.host);
        test.verify(watch.frontier==null&&!Opening.recorded(w)&&!watch.chart.recording,"inactive after request");
        test.verify(watch.chart.sites.size()==(expected==Opening.NO_STRUCTURES?0:24),"remaining fixed atlas");
        test.verify(test.host.messages.stream().anyMatch(s->s.contains(expected.message)),"player-facing reason");
        say("Unsupported "+phase+" sites="+watch.chart.sites.size()+" "+expected.message);
    }
    void run(String phase)throws Exception{
        if(!phase.startsWith("worldMod")){unsupported(phase);return;}
        var g=w.getChunkSource().getGenerator();
        var f=watch.frontier;
        long variants=g.getBiomeSource().possibleBiomes().stream().filter(h->h.unwrapKey().orElseThrow()
            .location().getNamespace().equals(profile)).count();
        say("Mod "+profile+" loaded="+ModList.get().isLoaded(profile)+" biomes="+variants+
            " generator="+g.getClass().getSimpleName()+" reference="+watch.chart.reference()+" status="+watch.opening);
        test.verify(ModList.get().isLoaded(profile)&&variants>0&&w.getSeed()==Long.getLong("check.seed",42L),"mod, biomes and seed");
        test.verify(f!=null&&watch.chart.continent&&!watch.chart.reference()&&MapChecks.complete(watch.chart.sites)&&f.ledger.terrain!=null,"local survey");
        materials();
        var m=f.sim;
        if(phase.equals("worldModTour")){
            test.candidates();test.capital();
            test.sample(4800);
            while(targeted&&f.geo.scouting&&f.geo.cells.stream().filter(this::matches).count()<50)test.sample(2400);
            test.settle(16);
            test.verify(m.realms[0].launches==0&&m.towns.stream().filter(t->t.builder>0).map(t->t.builder)
                .distinct().count()==7,"neighbours develop at a distance");
            int turns=74;
            plots("Departure",()->{
                f.toggle(test.host,true);f.toggle(test.host,true);
                test.verify(m.realms[0].launches==1,"orange dispatch");
                journey(m.towns.stream().filter(t->t.builder==0).findFirst().orElseThrow(),turns);
            });
            // Accelerated economic rounds do not run terrain ticks. Give the
            // existing queue the same travel time. "opening" reproduces the
            // earlier fixture that suspended scouting immediately after signing.
            if(f.geo.scouting&&!route.equals("opening"))test.sample(turns*Expanse.PERIOD);
            var first=m.towns.stream().filter(t->t.builder==0).findFirst().orElseThrow();
            int paid=first.stage;
            plots("Inspection of charter "+first.id,()->test.build(first,false));
            test.verify(first.made==paid,"completed all paid phases");
        }
        var t=m.towns.stream().filter(a->a.builder==0).findFirst().orElseThrow();
        test.visit(t);
        var real=w.getBiome(new BlockPos(t.x,t.base,t.z)).unwrapKey().orElseThrow().location();
        var map=Chronicle.decode(Chronicle.view(m)).town(t.id);
        say("Mod site "+profile+" biome="+real+" position="+t.x+","+t.base+","+t.z+" rank="+t.made+
            " households="+t.households+" road="+t.lane+" grain receipt="+t.loads[0].state+
            " total receipts="+t.hauls+" turn="+m.turn);
        if(targeted)test.verify(real.getNamespace().equals(profile),"physical settlement in mod biome");
        test.verify(t.surveyed&&t.made>=3&&t.hauls>0&&t.households>0&&t.x==map.x&&t.z==map.z&&t.base==map.base&&t.azimuth==map.azimuth,"map and operations");
        test.verify(t.loads[0].state==Expanse.LocalLoad.State.RECEIVED&&t.loads[0].amount==2&&
            t.loads[0].owner==t.occupier,"grain receipt at the mapped town");
        var families=residents(t);
        var ruler=m.realms[1].peers.find(m.realms[1].peers.ruler);
        var realm=m.realms[t.occupier];
        var lot=t.loads[0];
        int grain=realm.grain,receipts=t.hauls;
        test.verify(!m.deposit(t,lot,t.occupier)&&realm.grain==grain&&t.hauls==receipts,"cannot repay the original receipt");
        var state=List.of(real,ruler.identity(),m.turn,t.id,t.x,t.base,t.z,t.azimuth,t.stage,t.made,t.households,t.residents,
            t.lane,t.reroutes,realm.launches,grain,receipts,lot.job,lot.source,lot.owner,lot.state,lot.amount,families).toString();
        Path record=Path.of(System.getProperty("check.sandbox")).resolve("mod-town.expected");
        if(phase.equals("worldModTour"))Files.writeString(record,state,StandardOpenOption.CREATE_NEW);
        else test.verify(Files.readString(record).equals(state),"same monarch, charter, supplies and signed receipt after restart");
        say("Revisit "+profile+" ruler="+ruler.identity()+" charter="+t.id+" facing="+t.azimuth+" stock="+grain+" hauls="+receipts+" reroutes="+t.reroutes);
        say(phase+" "+profile+" PASS "+test.checked);
    }
}
