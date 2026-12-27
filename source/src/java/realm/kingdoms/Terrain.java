package realm.kingdoms;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.Util;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;

/** The server owns the journal. No level/chunk references
 * enter the journal. Only completed observations are durable. An interrupted
 * grid square restarts before it can be offered to a realm. */
final class Terrain {
    private static final int TILES=128*128;
    private static final int[] X={0,-21,21,-21,21,0,-21,21,0},Z={0,-21,21,21,-21,-21,0,0,21};
    private final int[] order;
    private final int[] centres;
    private final int[] heights=new int[X.length];
    final ArrayList<Survey.Cell> observations=new ArrayList<>();
    final Site seat;
    final long seed;
    int cursor;
    CompletableFuture<Integer> reading;
    private boolean reported;
    int activeTile(){return order[cursor];}
    private int samples,low,high,wet;

    private Terrain(long seed,Site seat,int[] centres){
        this.seed=seed;this.seat=seat;this.centres=centres;
        if(wide()){
            order=window(seed,centres);
            return;
        }
        order=new int[TILES];
        // A fixed permutation spreads the first few candidates over all eight
        // realms. A coastal nation never waits on a blocked mountain pass.
        Random mix=new Random(seed^0xe1491f627ea2946aL);
        for(int i=0;i<TILES;i++){
            int j=mix.nextInt(i+1);
            order[i]=order[j];order[j]=i;
        }
        // Leave most early probes widely distributed, with one in three
        // around the orange seat for a host who signs immediately.
        for(int i=0,next=96;i<96;i+=3){
            while(next<TILES){
                int id=order[next++],x=x(id),z=z(id);
                int d=Survey.dist(x,z,seat.x(),seat.z());
                if(!Survey.inRange(x,z)||d<450||d>1300)continue;
                order[next-1]=order[i];order[i]=id;
                break;
            }
        }
    }
    boolean wide(){return centres.length>0;}

    // Visit a strip near every realm before the next ring. Rebuild this exact
    // order from the frozen origins on reload, never from a mutable colony.
    static int[] window(long seed,int[] centres){
        var rng=new Random(seed^0x5928f348e9c3L);
        var list=new LinkedHashSet<Integer>();
        for(int i=0;i<768;i++){
            for(int a=0;a<centres.length;a+=2){
                double angle=rng.nextDouble()*2*Math.PI;
                int d=i<96?785+rng.nextInt(480):475+rng.nextInt(2580);
                int x=centres[a]+(int)Math.round(Math.cos(angle)*d);
                int z=centres[a+1]+(int)Math.round(Math.sin(angle)*d);
                if(LandGrid.inside(x,z)&&Survey.dist(x,z,centres[0],centres[1])<=Geography.REACH)
                    list.add(LandGrid.tile(x,z));
            }
        }
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    static Terrain start(ServerLevel w,Site.Atlas chart){
        if(chart.continent){
            var capitals=chart.sites.stream().filter(p->p.house()<8&&p.type()==0).toList();
            int[] centres=new int[capitals.size()*2];
            int i=0;
            for(var p:capitals){centres[i++]=p.x();centres[i++]=p.z();}
            return new Terrain(w.getSeed(),capitals.get(0),centres);
        }
        if(chart.home)return new Terrain(w.getSeed(),chart.sites.get(0),new int[0]);
        // Keep the original spawn and player-built homes intact. Use a nearby
        // dry, already-loaded meeting point when a beach spawn lies in water.
        var spawn=w.getSharedSpawnPos();
        Site chosen=null;
        for(int i=0;i<240;i++){
            int radius=i==0?0:2+i/3;
            int x=spawn.getX()+(int)Math.round(Math.cos(i*2.4)*radius);
            int z=spawn.getZ()+(int)Math.round(Math.sin(i*2.4)*radius);
            if(Math.max(Math.abs(x),Math.abs(z))>2200||chart.atChunk(x>>4,z>>4)!=null)continue;
            var p=Frontier.ground(w,x,z);
            if(p!=null){chosen=new Site(0,0,x,p.getY()-1,z,0);break;}
        }
        if(chosen==null){
            // A moved spawn can be far outside the atlas. Probe only noise at
            // the centre, never generate terrain to find a ceremonial seat.
            var g=w.getChunkSource().getGenerator();
            for(int i=0;i<80;i++){
                int x=(int)Math.round(Math.cos(i*2.4)*i*9),z=(int)Math.round(Math.sin(i*2.4)*i*9);
                if(chart.atChunk(x>>4,z>>4)!=null)continue;
                int y=height(w,g,w.getChunkSource().randomState(),x,z);
                if(y>=g.getSeaLevel()){chosen=new Site(0,0,x,y,z,0);break;}
            }
            if(chosen==null)chosen=new Site(0,0,0,g.getSeaLevel(),0,0);
        }
        return new Terrain(w.getSeed(),chosen,new int[0]);
    }
    private static int height(LevelHeightAccessor w,ChunkGenerator g,RandomState state,int x,int z){
        return g.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,w,state)-1;
    }
    private static int climate(ChunkGenerator g,RandomState state,int x,int y,int z){
        var b=g.getBiomeSource().getNoiseBiome(x>>2,y>>2,z>>2,state.sampler());
        if(b.is(BiomeTags.IS_OCEAN)||b.is(BiomeTags.IS_RIVER)||b.is(Biomes.SWAMP)||b.is(Biomes.MANGROVE_SWAMP))return 1;
        if(b.is(BiomeTags.IS_TAIGA))return 2;
        if(b.is(BiomeTags.IS_FOREST)||b.is(BiomeTags.IS_JUNGLE))return 3;
        if(b.is(Biomes.DESERT)||b.is(BiomeTags.IS_BEACH))return 4;
        if(b.is(Biomes.SNOWY_PLAINS)||b.is(Biomes.ICE_SPIKES)||b.is(Biomes.SNOWY_SLOPES)||b.is(Biomes.GROVE))return 5;
        if(b.is(BiomeTags.IS_BADLANDS))return 6;
        if(b.is(BiomeTags.IS_SAVANNA))return 7;
        if(b.is(Biomes.PLAINS)||b.is(Biomes.SUNFLOWER_PLAINS))return 8;
        if(b.is(BiomeTags.IS_HILL)||b.is(BiomeTags.IS_MOUNTAIN))return 9;
        return 0;
    }
    private static int x(int id){return LandGrid.x(id);}
    private static int z(int id){return LandGrid.z(id);}
    boolean complete(){return cursor==order.length;}
    /** Only the generator, an immutable height description and this column
     * enter the vanilla worker pool. No completion callback writes game state.
     * A late result after shutdown has no route back into another world. */
    private static CompletableFuture<Integer> request(ChunkGenerator generator,LevelHeightAccessor range,RandomState state,int x,int z){
        return CompletableFuture.supplyAsync(()->height(range,generator,state,x,z),Util.backgroundExecutor());
    }
    boolean matches(Site.Atlas atlas){
        if(!wide())return !atlas.continent;
        int n=0;
        for(var p:atlas.sites)if(p.type()==0&&p.house()<8)
            if(n+1>=centres.length||centres[n++]!=p.x()||centres[n++]!=p.z())return false;
        return n==centres.length&&atlas.sites.get(0).equals(seat);
    }
    void detach(){
        if(reading!=null)reading.cancel(false);
        reading=null;samples=0;
    }
    void tick(ServerLevel w,Survey map,Ledger ledger){
        if(complete()||reading!=null&&!reading.isDone())return;
        var g=w.getChunkSource().getGenerator();
        int start=cursor;
        if(reading!=null){
            int id=activeTile();
            var done=reading;reading=null;
            if(ledger.occupied.get(id)){samples=0;cursor++;}
            else try{
                observe(map,g,w.getChunkSource().randomState(),id,done.getNow(Integer.MIN_VALUE));
            }catch(CompletionException failure){
                if(failure.getCause() instanceof Error fatal)throw fatal;
                if(!reported){
                    com.mojang.logging.LogUtils.getLogger().warn("Skipping unreadable terrain at {},{}",x(id),z(id),failure);
                    reported=true;
                }
                samples=0;cursor++;
            }
        }
        // At most one column in flight per overworld. Skip only a bounded
        // number of unavailable plots even in a completely explored save.
        for(int i=0;i<16&&!complete();i++){
            int id=activeTile(),x=x(id),z=z(id);
            if(samples==0&&(!map.available(x,z)||ledger.occupied.get(id))){cursor++;continue;}
            if(Masonry.loadedObstruction(w,x+X[samples],z+Z[samples])){samples=0;cursor++;continue;}
            var range=LevelHeightAccessor.create(w.getMinBuildHeight(),w.getHeight());
            reading=request(g,range,w.getChunkSource().randomState(),x+X[samples],z+Z[samples]);
            break;
        }
        if(start!=cursor)ledger.setDirty();
        map.scouting=!complete();
    }
    private void observe(Survey map,ChunkGenerator g,RandomState state,int id,int h){
        int sea=g.getSeaLevel(),x=x(id),z=z(id);
        if(samples==0){low=Integer.MAX_VALUE;high=Integer.MIN_VALUE;wet=0;}
        heights[samples++]=h;
        low=Math.min(h,low);high=Math.max(h,high);
        if(h<sea)wet++;
        if(h<sea-2||h>252||high-low>10||wet>1){samples=0;cursor++;return;}
        if(samples<heights.length)return;
        Arrays.sort(heights);
        var cell=survey(g,state,x,z,heights[heights.length/2],high-low,wet,low);
        observations.add(cell);map.cells.add(cell);
        samples=0;cursor++;
    }
    // Sample a player-selected site now. Never inject it into the background
    // journal: those cells use grid centres and have their own saved cursor.
    record Sample(Survey.Cell cell,Works.Check issue){}
    static Survey.Cell local(Masonry site,int x,int z){return sample(site,x,z).cell;}
    static Sample sample(Masonry site,int x,int z){
        int[] heights=new int[X.length];
        var source=site.w.getChunkSource();
        var generator=source.getGenerator();int sea=generator.getSeaLevel();
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE,wet=0;
        for(int i=0;i<X.length;i++){
            var probe=site.campSurface(x+X[i],z+Z[i]);
            if(!probe.ok())return new Sample(null,probe);
            int h=probe.pos().getY();
            if(h<sea-2||h>252||h<sea&&++wet>1)
                return new Sample(null,new Works.Check(Works.Reason.CAMP_ALTITUDE,probe.pos()));
            low=Math.min(low,h);high=Math.max(high,h);
            if(high-low>10)return new Sample(null,new Works.Check(Works.Reason.CAMP_SLOPE,probe.pos()));
            heights[i]=h;
        }
        Arrays.sort(heights);
        return new Sample(survey(generator,source.randomState(),x,z,heights[heights.length/2],high-low,wet,low),null);
    }
    private static Survey.Cell survey(ChunkGenerator g,RandomState state,int x,int z,int y,int slope,int wet,int low){
        int sea=g.getSeaLevel();
        int terrain=climate(g,state,x,y,z);
        int water=wet*2+(terrain==1?3:low<=sea+1?1:0);
        int soil=Math.min(14,3+(terrain==7||terrain==8?8:terrain==3||terrain==2?3:0)+Math.min(water,3));
        int wood=terrain==2||terrain==3?13:terrain==7||terrain==8?6:3;
        int rock=Math.min(14,4+(terrain==5||terrain==6||terrain==9?6:0)+slope/3+(y-sea)/19);
        return new Survey.Cell(x,z,y,slope,soil,wood,rock,water,terrain);
    }
    CompoundTag save(){
        var n=new CompoundTag();
        n.putInt("Edition",wide()?2:1);
        if(wide())n.putIntArray("Origins",centres);n.putLong("Seed",seed);n.putInt("Cursor",cursor);
        n.putIntArray("Seat",new int[]{seat.x(),seat.y(),seat.z()});
        int[] data=new int[observations.size()*8];
        int i=0;
        for(var p:observations){
            data[i++]=p.key();data[i++]=p.y();data[i++]=p.slope();data[i++]=p.soil();
            data[i++]=p.forest();data[i++]=p.rock();data[i++]=p.water();data[i++]=p.biome();
        }
        n.putIntArray("Cells",data);
        return n;
    }
    static Terrain read(CompoundTag n){
        BookIO.require(n,Tag.TAG_INT,"Edition","Cursor");
        BookIO.require(n,Tag.TAG_LONG,"Seed");
        BookIO.require(n,Tag.TAG_INT_ARRAY,"Seat","Cells");
        int[] seat=n.getIntArray("Seat"),data=n.getIntArray("Cells");
        int end=n.getInt("Cursor");
        int version=n.getInt("Edition");
        int[] centres=new int[0];
        if(version==2){
            BookIO.require(n,Tag.TAG_INT_ARRAY,"Origins");
            centres=n.getIntArray("Origins");
            if(centres.length<2||centres.length>16||centres.length%2!=0||seat.length!=3||
               centres[0]!=seat[0]||centres[1]!=seat[2])throw new IllegalStateException("Invalid terrain origins");
            for(int coord:centres)if(coord< -14500||coord>14500)throw new IllegalStateException("Invalid terrain origin");
        }
        if(version<1||version>2||end<0||end>TILES||seat.length!=3||data.length%8!=0||data.length>end*8||
           seat[0]<-2200||seat[0]>2200||seat[2]<-2200||seat[2]>2200||seat[1]<-64||seat[1]>319)
            throw new IllegalStateException("Invalid terrain journal");
        var result=new Terrain(n.getLong("Seed"),new Site(0,0,seat[0],seat[1],seat[2],0),centres);
        if(end>result.order.length)throw new IllegalStateException("Invalid terrain cursor");
        result.cursor=end;
        var available=new BitSet(TILES);
        for(int i=0;i<end;i++)available.set(result.order[i]);
        for(int i=0;i<data.length;i+=8){
            int id=data[i];
            if(!LandGrid.valid(id)||!available.get(id)||!result.wide()&&!Survey.inRange(x(id),z(id))||data[i+1]<63||data[i+1]>252||
               data[i+2]>10||data[i+7]>=Expanse.CLIMATES.length)
                throw new IllegalStateException("Invalid observation");
            for(int k=2;k<8;k++)if(data[i+k]<0||data[i+k]>14)throw new IllegalStateException("Invalid resource");
            available.clear(id);
            result.observations.add(new Survey.Cell(x(id),z(id),data[i+1],data[i+2],data[i+3],
                data[i+4],data[i+5],data[i+6],data[i+7]));
        }
        return result;
    }
}
