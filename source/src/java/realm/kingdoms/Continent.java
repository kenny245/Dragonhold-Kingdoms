package realm.kingdoms;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerLevel;

/** Fixed once, before the first new chunks are decorated. Existing worlds
 * without a manifest use the release's original chart for their whole life. */
final class Continent {
    static final String NAME="dragonkingdoms_continent";
    private Continent(){}

    static Geography plan(long seed,boolean north,ChunkGenerator g,LevelHeightAccessor height,net.minecraft.world.level.levelgen.RandomState state){
        var initial=north?new net.minecraft.core.BlockPos(0,86,-56):state.sampler().findSpawnPosition();
        int x=initial.getX(),z=initial.getZ();
        if(Math.abs(x)>2048||Math.abs(z)>2048)x=z=0;
        var biomes=new BiomeManager((a,b,c)->g.getBiomeSource().getNoiseBiome(a,b,c,state.sampler()),BiomeManager.obfuscateSeed(seed));
        var sampler=new Geography.Ground(){
            public int height(int a,int b){
                return g.getBaseHeight(a,b,Heightmap.Types.OCEAN_FLOOR_WG,height,state)-1;
            }
            public boolean water(int a,int b,int surface){
                var column=g.getBaseColumn(a,b,height,state);
                return column.getBlock(surface).is(net.minecraft.world.level.block.Blocks.WATER)&&
                    column.getBlock(surface+1).isAir()&&column.getBlock(surface+2).isAir();
            }
            public boolean freezes(int a,int b,int surface){
                // Frozen oceans can grow packed ice even in warm patches.
                var pos=new net.minecraft.core.BlockPos(a,surface,b);
                var biome=biomes.getBiome(pos);
                return biome.is(Biomes.FROZEN_OCEAN)||biome.is(Biomes.DEEP_FROZEN_OCEAN)||
                    biome.value().coldEnoughToSnow(pos);
            }
        };
        int sx=x,sz=z,y=north?86:sampler.height(x,z),sea=g.getSeaLevel();
        for(int i=1;!north&&y<sea&&i<=96;i++){
            int a=x+(int)Math.round(Math.cos(i*2.4)*i*3),b=z+(int)Math.round(Math.sin(i*2.4)*i*3);
            if(Math.abs(a)>2200||Math.abs(b)>2200)continue;
            int h=sampler.height(a,b);
            if(h>=sea){sx=a;sz=b;y=h;}
        }
        return new Geography(seed,new Geography.Plot(0,0,sx,Math.max(sea,y),sz,0,0),sea,sampler);
    }

    private static String generator(ChunkGenerator g){
        var biomes=g.getBiomeSource().possibleBiomes().stream()
            .map(b->b.unwrapKey().map(k->k.location().toString()).orElse("?")).sorted().toList();
        return g.getClass().getName()+":"+g.getSeaLevel()+":"+biomes.hashCode();
    }

    static List<Site> open(ServerLevel w,Path folder,boolean north)throws IOException{
        var g=w.getChunkSource().getGenerator();
        Path file=folder.resolve("plan.dat");
        if(Files.notExists(folder,LinkOption.NOFOLLOW_LINKS)){
            long begin=System.nanoTime();
            var geo=plan(w.getSeed(),north,g,LevelHeightAccessor.create(w.getMinBuildHeight(),w.getHeight()),w.getChunkSource().randomState());
            var tag=new CompoundTag();
            tag.putLong("Seed",w.getSeed());
            tag.putInt("Version",Geography.VERSION);
            // A capital that used an earlier plan must not grow a replacement
            // after further countries ship. Zero means the legacy template.
            long districts=0;
            for(var p:geo.sites)if(CityPlan.exists(p.house(),p.type(),p.variant()))districts|=1L<<p.key();
            tag.putLong("Districts",districts);
            tag.putInt("Format",2);
            tag.putString("Generator",generator(g));
            int[] records=new int[geo.sites.size()*7];int i=0;
            for(var p:geo.sites){
                records[i++]=p.house();records[i++]=p.type();records[i++]=p.x();
                records[i++]=p.y();records[i++]=p.z();records[i++]=p.turn();records[i++]=p.variant();
            }
            tag.putIntArray("Sites",records);
            // The directory is the generation boundary. Even interruption before
            // the move leaves a protected world, never a new random plan.
            Files.createDirectories(folder);
            Path tmp=folder.resolve("pending.dat");
            NbtIo.writeCompressed(tag,tmp.toFile());
            if(!tag.equals(NbtIo.readCompressed(tmp.toFile())))throw new IOException("incomplete map");
            Files.move(tmp,file);
            com.mojang.logging.LogUtils.getLogger().info("Continent {} sites, {} terrain samples, {} ms",
                    geo.sites.size(),geo.probes,(System.nanoTime()-begin)/1_000_000);
        }
        BookIO.checkEnvelope(file);
        var tag=NbtIo.readCompressed(file.toFile());
        BookIO.require(tag,Tag.TAG_LONG,"Seed");
        BookIO.require(tag,Tag.TAG_INT,"Version");
        BookIO.require(tag,Tag.TAG_STRING,"Generator");
        BookIO.require(tag,Tag.TAG_INT_ARRAY,"Sites");
        int version=tag.getInt("Version");
        if(version<1||version>Geography.VERSION||w.getSeed()!=tag.getLong("Seed")||
                !generator(g).equals(tag.getString("Generator")))throw new IOException("different generator, seed or layout: "+tag.getString("Generator")+" vs "+generator(g));
        if(tag.contains("Format")||tag.contains("Districts")){
            BookIO.require(tag,Tag.TAG_INT,"Format");
            BookIO.require(tag,Tag.TAG_LONG,"Districts");
            if(tag.getInt("Format")!=2)throw new IOException("unknown district format");
        }
        long districts=tag.getLong("Districts");
        int[] rows=tag.getIntArray("Sites");
        if(rows.length==0||rows.length>7*(version==1?25:Geography.MAX_SITES)||rows.length%7!=0)throw new IOException("invalid map size");
        List<Site> result=new ArrayList<>();
        int last=-1;
        for(int i=0;i<rows.length;i+=7){
            boolean built=(districts&(1L<<(rows[i]*3+rows[i+1])))!=0;
            var site=new Site(rows[i],rows[i+1],rows[i+2],rows[i+3],rows[i+4],rows[i+5],rows[i+6],built);
            if(built&&!CityPlan.exists(site.house(),site.type(),site.variant()))throw new IOException("missing plan "+site);
            districts&=~(1L<<site.key());
            int h=site.house();
            if(h<0||h>=Crown.ALL.length||site.type()<0||site.type()>=Crown.of(h).places().length||
               version==1&&h>=8&&site.type()!=0||site.key()<=last||i==0&&h!=0||site.variant()<(i==0?0:1)||site.variant()>(i==0?0:h==7?3:2)||
               !LandGrid.inside(site.x(),site.z())||site.turn()<0||site.turn()>3||site.y()< -64||site.y()>319)
                throw new IOException("invalid site "+site);
            for(var other:result){
                if(version>=2&&site.type()==0&&h<=7&&other.type()==0&&other.house()<=7&&
                    Geography.distance(site.x(),site.z(),other.x(),other.z())<Geography.MIN_CAPITAL_GAP)
                    throw new IOException("overlapping capital hinterlands");
                int clearance=site.envelope()+other.envelope()+32;
                if(Math.abs(site.x()-other.x())<=clearance&&Math.abs(site.z()-other.z())<=clearance)
                    throw new IOException("two sites share a reservation");
            }
            last=site.key();
            result.add(built&&h>=1&&h<=7?site.styled(Accession.style(w,h)):site);
        }
        if(districts!=0)throw new IOException("district without a site");
        return List.copyOf(result);
    }
}
