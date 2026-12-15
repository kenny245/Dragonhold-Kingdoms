package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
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
    TerrainMods(WorldChecks test){this.test=test;w=test.w;watch=test.watch;}
    private boolean matches(Survey.Cell p){
        var g=w.getChunkSource().getGenerator();
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            if(!g.getNoiseBiome((p.x()>>2)+x,p.y()>>2,(p.z()>>2)+z).unwrapKey().orElseThrow()
                .location().getNamespace().equals(profile))return false;
        return true;
    }
    private void materials(){
        test.verify(Masonry.cover(Blocks.MOSS_CARPET.defaultBlockState()),"natural woodland cover");
        test.verify(!Masonry.cover(Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true))&&
                    !Masonry.cover(Blocks.WHEAT.defaultBlockState())&&!Masonry.cover(Blocks.CHEST.defaultBlockState())&&
                    !Masonry.cover(Blocks.OAK_STAIRS.defaultBlockState())&&!Masonry.filler(Blocks.DIRT_PATH.defaultBlockState()),
                    "player leaves, crops, inventory and village structures stay protected");
        if(profile.equals("biomesoplenty")){
            var branch=Registry.BLOCK.get(ResourceLocation.tryParse("biomesoplenty:dead_branch"));
            test.verify(branch!=Blocks.AIR&&Masonry.cover(branch.defaultBlockState()),"tagged dead branch");
        }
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
        test.verify(ModList.get().isLoaded(profile)&&w.getSeed()==Long.getLong("check.seed",42L),"mod and seed");
        test.verify(f!=null&&!watch.chart.reference()&&watch.chart.sites.size()==25&&f.ledger.terrain!=null,"local survey");
        materials();
        var m=f.sim;
        if(phase.equals("worldModTour")){
            test.candidates();test.capital();
            test.sample(4800);
            while(f.geo.scouting&&f.geo.cells.stream().filter(this::matches).count()<50)test.sample(2400);
            test.settle(16);
            test.verify(m.realms[0].launches==0&&m.towns.stream().filter(t->t.builder>0).map(t->t.builder)
                .distinct().count()==7,"neighbours develop at a distance");
            var all=new ArrayList<>(f.geo.cells);
            f.geo.cells.removeIf(c->!matches(c));
            say("Deliberately selecting a "+profile+" plot from "+f.geo.cells.size()+" of "+all.size());
            try{
                f.toggle(test.host,true);f.toggle(test.host,true);
                test.verify(m.realms[0].launches==1,"orange dispatch");
                test.settle(74);
                var t=m.towns.stream().filter(a->a.builder==0).findFirst().orElseThrow();
                test.build(t,false);
            }finally{f.geo.cells.clear();f.geo.cells.addAll(all);}
        }
        var t=m.towns.stream().filter(a->a.builder==0).findFirst().orElseThrow();
        test.visit(t);
        var real=w.getBiome(new BlockPos(t.x,t.base,t.z)).unwrapKey().orElseThrow().location();
        var map=Chronicle.decode(Chronicle.view(m)).town(t.id);
        say("Mod site "+profile+" biome="+real+" position="+t.x+","+t.base+","+t.z+" rank="+t.made+
            " households="+t.households+" road="+t.lane+" grain receipt="+t.loads[0].state+
            " total receipts="+t.hauls+" turn="+m.turn);
        test.verify(real.getNamespace().equals(profile),"physical settlement in mod biome");
        test.verify(t.surveyed&&t.made>=3&&t.hauls>0&&t.households>0&&t.x==map.x&&t.z==map.z&&t.base==map.base,"map and operations");
        test.verify(t.loads[0].state==Expanse.LocalLoad.State.RECEIVED&&t.loads[0].amount==2&&
            t.loads[0].owner==t.occupier,"grain receipt at the mapped town");
        test.verify(Landmarks.house(w,Charter.base(t),Charter.plan(t).homes.get(0).home()),"registered bed and work site");
        say(phase+" "+profile+" PASS "+test.checked);
    }
}
