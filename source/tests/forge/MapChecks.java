package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.LevelHeightAccessor;
import static realm.kingdoms.ForgeCheck.say;

final class MapChecks {
    // Keep the old 25 mandatory locations distinct from optional wayside stops.
    static boolean complete(List<Site> sites){
        return sites.stream().filter(s->s.house()<8||s.type()==0).count()==25;
    }
    private static void spacing(WorldChecks x,Geography plan,long seed){
        int nearest=Integer.MAX_VALUE;
        for(var a:plan.sites)for(var b:plan.sites)if(a.key()<b.key()){
            x.verify(!Geography.overlap(a,b),"overlapping reservations "+seed);
            if(a.type()==0&&a.house()<=7&&b.type()==0&&b.house()<=7)
                nearest=Math.min(nearest,Geography.distance(a.x(),a.z(),b.x(),b.z()));
        }
        x.verify(nearest>=5000,"close capitals "+seed+" "+nearest);
        say("Nearest "+seed+" gap="+nearest+" sites="+plan.sites.size());
    }

    static void run(WorldChecks x,String phase)throws Exception{
        if(phase.equals("worldMapRidgeNew")){
            ArrivalChecks.run(x,false);
            ArrivalChecks.ridge(x);
            return;
        }
        if(phase.equals("worldMapRidge")||phase.equals("worldMapRidgeBack")){
            if(phase.endsWith("Back")){
                x.verify(x.watch.chart.sites.size()==25,"keep the old charter map");
                SupplyChecks.run(x,"worldSupplyBack9");
            }else{
                ArrivalChecks.ridge(x);
                SupplyChecks.run(x,"worldSupply9");
            }
            return;
        }
        if(phase.equals("worldMapGates")||phase.equals("worldMapPilot")){
            ArrivalChecks.run(x,phase.endsWith("Pilot"));return;
        }
        var world=x.w;
        var atlas=x.watch.chart;
        if(phase.startsWith("worldMapMissing")){
            // The entire subdirectory was omitted from this copy. Never expose
            // a legacy chunk owner to TownFeature, even before a player tick.
            var folder=BookIO.directory(world).resolve(Continent.NAME);
            x.verify(Opening.recorded(world)&&java.nio.file.Files.notExists(folder),"incomplete continental backup");
            var duplicate=atlas.sites.stream().filter(s->s.house()==3&&s.type()==0).findFirst().orElse(null);
            x.verify(atlas.broken&&atlas.sites.isEmpty()&&atlas.atChunk(56,-102)==null,
                "lost mainland plan published a second capital: "+duplicate);
            Watch.accept(x.host);
            x.verify(x.watch.opening==Opening.DAMAGED&&x.watch.frontier==null&&x.watch.court==null&&
                !atlas.recording&&java.nio.file.Files.notExists(folder),"no new planning or admission on a missing map");
            say("MIG-02 "+phase+" PASS missing mainland directory, no replacement sites");
            return;
        }
        if(phase.equals("worldMapOld")){
            var expected=java.nio.file.Path.of(System.getProperty("check.sandbox"),"legacy.txt");
            x.verify(!atlas.continent&&x.f!=null&&!x.f.sim.continent,"do not migrate original layout");
            StringBuilder actual=new StringBuilder();
            for(var s:atlas.sites){
                actual.append("Atlas ").append(s.key()).append(" ").append(s.label()).append(" ").append(s.x())
                    .append(" ").append(s.y()).append(" ").append(s.z()).append(" ").append(s.turn()).append('\n');
                x.verify(s.variant()==0,"no second capital");
            }
            x.verify(actual.toString().trim().equals(java.nio.file.Files.readString(expected).trim()),"all 25 original sites");
            x.f.changed();
            say("MIG-01 world "+x.w.getSeed()+" original locations, edition="+x.f.sim.edition);
            return;
        }
        x.verify(atlas.continent&&x.f!=null&&x.f.sim.continent,"new continental layout");
        var source=world.getChunkSource();
        int count=source.getLoadedChunksCount();
        if(phase.equals("worldGrid")){
            var range=LevelHeightAccessor.create(world.getMinBuildHeight(),world.getHeight());
            var generator=source.getGenerator();
            int[] successes=new int[33];
            int complete=0,measured=0;
            // A failed seed can be repeated without changing the random stream.
            String only=System.getenv("DK_GRID_ONLY");
            var selected=only==null||only.isBlank()?Set.of():Set.of(only.split(","));
            var rng=new SplittableRandom(0x4d41494e4c414e44L);
            for(int i=0;i<100;i++){
                long seed=switch(i){
                    case 0 -> Crown.NORTHWIND;
                    case 1 -> 42;
                    case 2 -> 0;
                    case 3 -> -7046029254386353131L;
                    case 4 -> 3856929709908450773L;
                    default ->rng.nextLong();
                };
                if(!selected.isEmpty()&&!selected.contains(String.valueOf(i)))continue;
                measured++;
                long start=System.nanoTime();
                var noise=(net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator)generator;
                var state=net.minecraft.world.level.levelgen.RandomState.create(noise.generatorSettings().value(),
                    world.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.NOISE).asLookup(),seed);
                var plan=Continent.plan(seed,seed==Crown.NORTHWIND,noise,range,state);
                long ms=(System.nanoTime()-start)/1000000;
                for(var p:plan.sites)successes[p.key()]++;
                if(plan.sites.stream().filter(p->p.house()<8||p.type()==0).count()==25)complete++;
                spacing(x,plan,seed);
                say("GEO sample "+i+" seed="+seed+" probes="+plan.probes+" ms="+ms+
                    " sites="+plan.sites+" scores="+plan.decisions);
            }
            say("GEO-03 required "+complete+"/"+measured+" chunks="+count+" -> "+source.getLoadedChunksCount()+" successes="+Arrays.toString(successes));
            x.verify(count==source.getLoadedChunksCount(),"planner never requests chunks");
            x.verify(complete==measured&&measured==(selected.isEmpty()?100:selected.size()),"all required sites on the selected worlds");
            return;
        }
        x.verify(complete(atlas.sites),"all original reservations");
        var set=new HashSet<Long>();
        for(var p:atlas.sites){
            say("Location "+p);
            if(p.house()==0)continue;
            int r=p.envelope();
            for(int a=(p.x()-r)>>4;a<=((p.x()+r)>>4);a++)for(int b=(p.z()-r)>>4;b<=((p.z()+r)>>4);b++){
                x.verify(atlas.atChunk(a,b)==p&&set.add(net.minecraft.world.level.ChunkPos.asLong(a,b)),"no shared reservation");
            }
        }
        var data=x.f.ledger;
        var path=java.nio.file.Path.of(System.getProperty("check.sandbox"),"locations.txt");
        if(phase.equals("worldMap")){
            x.verify(atlas.fresh,"fresh");
            java.nio.file.Files.writeString(path,atlas.sites.toString());
            x.sample(320);
            data.growth(Ledger.chunk(-257,512));
            data.growth(Ledger.chunk(-256,255));
            data.claims.note(new BlockPos(-4097,67,8192),Blocks.GRASS_BLOCK.defaultBlockState(),false);
            data.sim.rejected.add(Survey.tile(-4097,8192));
            x.f.changed();
        }else{
            x.verify(!atlas.fresh&&java.nio.file.Files.readString(path).equals(atlas.sites.toString()),"same layout after restart");
            x.verify(data.fresh(-257,512)&&data.fresh(-256,255)&&!data.fresh(255,511),"no alias at old edge");
            x.verify(data.claims.any(Survey.tile(-4097,8192))&&data.sim.rejected.contains(Survey.tile(-4097,8192)),"private edits and rejected parcels");
            int cursor=data.terrain.cursor;
            x.sample(320);
            x.verify(data.terrain.cursor>cursor,"resume survey");
            var tag=data.save(new CompoundTag());
            tag.getList("FirstPages",Tag.TAG_COMPOUND).getCompound(0).putInt("At",999);
            try{Ledger.read(tag);throw new AssertionError("wrong protection page accepted");}
            catch(IllegalStateException expected){x.verify(expected.getMessage().contains("page"),"refuse corrupt page");}
        }
        x.verify(count==source.getLoadedChunksCount(),"no remote loading");
        say("GEO "+phase+" PASS chunk reservations="+set.size()+" checked="+x.checked+" loaded="+count);
    }
}
