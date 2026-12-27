package realm.kingdoms;
import java.util.*;
import java.io.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Locations are pure functions of the overworld. No chunk requests are made to survey a site. */
public record Site(int house,int type,int x,int y,int z,int turn,int variant,boolean districts,int style) {
    public Site{
        if(style<0||style>7)throw new IllegalArgumentException("Unknown building style");
    }
    public Site(int house,int type,int x,int y,int z,int turn,int variant,boolean districts){
        this(house,type,x,y,z,turn,variant,districts,0);
    }
    Site styled(int value){
        if(!districts||house<1||house>7||value==style)return this;
        return new Site(house,type,x,y,z,turn,variant,true,value);
    }
    // Geometry is shared across styles. Decoded block states and anchor
    // expectations are not: their cache key must include the material set.
    int modelKey(){return ((16*key()+(districts?4*variant:0)+turn)*8)+style;}
    public Site(int house,int type,int x,int y,int z,int turn){this(house,type,x,y,z,turn,0,false);}
    public int envelope(){return variant==0?radius():Geography.radiusFor(house,type);}
    public static final int CAPITAL=0,VILLAGE=1,KEEP=2;
    public int key(){return house*3+type;}
    public String label(){return Crown.of(house).places()[type];}
    public String kind(){return house==0?"王城":house>7?"独立领":type==0?"王都":type==1?"村庄":"前哨";}
    public Rotation rotation(){return Rotation.values()[turn];}
    public double d2(double px,double pz){double dx=px-x,dz=pz-z;return dx*dx+dz*dz;}
    public BlockPos at(int a,int b,int c){return new BlockPos(x+dx(a,c),y+b,z+dz(a,c));}
    public int dx(int a,int c){return switch(turn){case 1->-c;case 2->-a;case 3->c;default->a;};}
    public int dz(int a,int c){return switch(turn){case 1->a;case 2->-c;case 3->-a;default->c;};}
    public int radius(){return house==0?303:house>7?45:type==0?60:type==1?39:30;}
    public boolean intersects(BoundingBox box){
        int r=envelope();
        return box.intersects(x-r,z-r,x+r,z+r);
    }
    /** Surface structures claim whole columns. A buried feature must
     * actually reach the planned floor, which can vary even in one tile. */
    public boolean usesGround(BoundingBox box,boolean surface){
        if(!intersects(box))return false;
        var plan=Blueprint.forSite(this);
        int r=envelope();
        for(int a=Math.max(-r,box.minX()-x);a<=Math.min(r,box.maxX()-x);a++)
            for(int b=Math.max(-r,box.minZ()-z);b<=Math.min(r,box.maxZ()-z);b++)
                if(reaches(plan.column(dx(a,-b),-dz(a,-b)),box.maxY(),surface))return true;
        return false;
    }
    /** The sloping apron also cuts down trunks. A crown started there can
     * otherwise hang over the next, ungraded parcel after decoration. */
    public boolean gradedAt(BlockPos at,boolean onSurface){
        if(!districts)return false;
        int a=at.getX()-x,b=at.getZ()-z;
        var col=Blueprint.forSite(this).column(dx(a,-b),-dz(a,-b));
        return reaches(col,at.getY(),onSurface);
    }
    private boolean reaches(Blueprint.Column col,int top,boolean surface){
        return col!=null&&(surface||top>=y+col.heights[0]);
    }
    public int approach(){return house==0?0:house>7?34:type==0?47:type==1?30:21;}
    public BlockPos waypoint(){return districts?CityPlan.of(this).entrance.feet(this):at(0,1,approach());}
    public static final class Atlas {
        private volatile Map<Long,Site> byChunk=new HashMap<>();
        public volatile List<Site> sites;
        public final boolean home;
        private final boolean altered;
        boolean continent,broken;
        boolean reference(){return home&&!altered&&!continent;}
        boolean fresh; // Set by the server only while assigning the initial spawn.
        volatile boolean recording;
        void meetingPoint(Site seat){
            // The orange seat has no building plan and never decorates a chunk.
            var list=new ArrayList<Site>();list.add(seat);
            for(var s:sites)if(s.house()!=0)list.add(s);
            sites=List.copyOf(list);
        }
        // Workers may only notify the server about land being decorated for the first time.
        final java.util.concurrent.ConcurrentLinkedQueue<Integer> growing=new java.util.concurrent.ConcurrentLinkedQueue<>();
        volatile int[] frontier=new int[0];
        public boolean inCharter(int x,int z,int buffer){
            int[] locations=frontier;
            for(int n=0;n<locations.length;n+=2){
                int a=Math.max(0,Math.abs(x-locations[n])-30);
                int b=Math.max(0,Math.abs(z-locations[n+1])-30);
                if(a<=buffer&&b<=buffer&&a*a+b*b<=buffer*buffer)return true;
            }
            return false;
        }
        void wild(int cx,int cz){
            if(!recording||sites.isEmpty())return;
            if(continent){
                int key=Ledger.chunk(cx,cz);
                if(key>=0&&sites.get(0).d2(16*cx+8,16*cz+8)<=12100L*12100)growing.offer(key);
            }else if(Math.max(Math.abs(cx),Math.abs(cz))<256&&
                    Survey.inRange(Math.floorDiv(cx,4)*64+32,Math.floorDiv(cz,4)*64+32))
                growing.offer(Ledger.chunk(cx,cz));
        }
        private Atlas(ServerLevel level){this(level,false);}
        private Atlas(ServerLevel level,boolean first){
            fresh=first;
            boolean recorded=Opening.recorded(level);
            recording=first||recorded;
            long seed=level.getSeed();
            altered=seed==Crown.NORTHWIND&&Opening.altered(level);
            // Keep authored settlement positions in a marked starter. Its
            // newer, altered terrain still requires a fresh frontier survey.
            home=seed==Crown.NORTHWIND&&Opening.generator(level)==Opening.ACTIVE&&
                (!altered||java.nio.file.Files.isRegularFile(BookIO.directory(level).resolve("dragonhold.guard")));
            List<Site> world=new ArrayList<>();
            if(!level.getServer().getWorldData().worldGenOptions().generateStructures()||seed==26751987L&&!recording){
                sites=List.of();
                return;
            }
            var folder=BookIO.directory(level).resolve(Continent.NAME);
            boolean stored=!java.nio.file.Files.notExists(folder,java.nio.file.LinkOption.NOFOLLOW_LINKS);
            continent=stored||first&&Opening.generator(level)==Opening.ACTIVE&&
                java.nio.file.Files.notExists(BookIO.directory(level).resolve("dragonhold.guard"))&&!recorded;
            try{
                if(continent){
                    sites=Continent.open(level,folder,home&&!altered);
                    index();
                    return;
                }
                if(recorded)Opening.verifyLegacyMap(level);
            }catch(IOException|RuntimeException bad){
                sites=List.of();byChunk.clear();broken=true;recording=false;
                com.mojang.logging.LogUtils.getLogger().error("Cannot verify the saved layout. Check {}",folder,bad);
                return;
            }
            try(var lines=Crown.resource("northwind.tsv")){
                for(String s;(s=lines.readLine())!=null;){
                    if(s.isBlank()||s.startsWith("#"))continue;
                    int[] a=Arrays.stream(s.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                    Site position=new Site(a[0],a[1],a[2],a[3],a[4],a[5]);
                    if(!home){
                        if(position.house==0)continue;
                        position=choose(level,position,seed,world);
                    }
                    world.add(position);
                }
            }catch(IOException x){throw new UncheckedIOException(x);}
            sites=List.copyOf(world);
            index();
        }
        // Publish a whole replacement index before teleporting the ruler.
        // A generation worker never observes a partially populated map.
        void style(int house,int style){
            if(house<=0||house>7||style==0)return;
            var next=sites.stream().map(s->s.house==house?s.styled(style):s).toList();
            byChunk=index(next);
            sites=next;
        }
        private void index(){byChunk=index(sites);}
        private static Map<Long,Site> index(List<Site> seats){
            var result=new HashMap<Long,Site>();
            for(Site p:seats)if(p.house!=0){
                int r=p.envelope();
                for(int a=(p.x-r)>>4;a<=((p.x+r)>>4);a++)
                    for(int b=(p.z-r)>>4;b<=((p.z+r)>>4);b++){
                        if(result.put(ChunkPos.asLong(a,b),p)!=null)throw new IllegalStateException("Settlements overlap");
                    }
            }
            return result;
        }
        public Site atChunk(int a,int b){return byChunk.get(ChunkPos.asLong(a,b));}
        public Site nearest(double x,double z){
            Site best=null;double min=Double.POSITIVE_INFINITY;
            for(Site p:sites){
                double d=p.d2(x,z);
                if(d<min){min=d;best=p;}
            }
            return best;
        }
    }
    // Only noise samples for non-authored seeds. The chart is built once per overworld,
    // never per tick, and does not retain the world after shutdown.
    private static Site choose(ServerLevel world,Site base,long seed,List<Site> used){
        ChunkGenerator g=world.getChunkSource().getGenerator();
        Random rng=new Random(seed^0x47027486BD101FL*base.key());
        int r=base.radius()-10;
        double score=Double.MAX_VALUE;
        Site best=null;
        int sea=g.getSeaLevel();
        boolean flat=g instanceof net.minecraft.world.level.levelgen.FlatLevelSource;
        candidates:for(int i=0;i<13;i++){
            int x=base.x+(rng.nextInt(25)-12)*16,z=base.z+(rng.nextInt(25)-12)*16;
            if(used.stream().anyMatch(q->q.d2(x,z)<188*188))continue;
            int lower=320,upper=-64,avg=0;
            double offset=.007*Math.hypot(x-base.x,z-base.z);
            double metric=0;
            for(int n=0;n<5;n++){
                int h=g.getBaseHeight(x+(n==0?0:n%2==0?r:-r),z+(n==0?0:n<3?r:-r),Heightmap.Types.OCEAN_FLOOR_WG,world,world.getChunkSource().randomState())-1;
                lower=Math.min(lower,h);upper=Math.max(upper,h);avg+=h;
                // Extra samples can only widen the range or lower the coast.
                // Reject a losing plot early without changing old atlas ties.
                metric=upper-lower+(flat?0:Math.max(0,sea-1-lower)*1.6)+offset;
                if(metric>=score)continue candidates;
            }
            int y=Math.min(world.getMaxBuildHeight()-68,Math.max(flat?world.getMinBuildHeight()+3:sea,Math.round(avg*.2f)));
            best=new Site(base.house,base.type,x,y,z,base.turn);score=metric;
            if(score<5)break;
        }
        if(best==null){
            int x=base.x,z=base.z;
            while(true){
                boolean ok=true;
                for(Site q:used)if(q.d2(x,z)<188*188){ok=false;break;}
                if(ok)break;
                x+=256;
            }
            best=new Site(base.house,base.type,x,Math.max(g.getSeaLevel(),g.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,world,world.getChunkSource().randomState())-1),z,base.turn);
        }
        return best;
    }
    private static final Map<ServerLevel,Atlas> CACHE=Collections.synchronizedMap(new WeakHashMap<>());
    public static Atlas chart(ServerLevel world){return CACHE.computeIfAbsent(world,Atlas::new);}
    static void birth(ServerLevel world){
        // The initial noise survey must not hold the map shared by other worlds.
        var atlas=CACHE.get(world);
        if(atlas==null){atlas=new Atlas(world,true);CACHE.put(world,atlas);}
        if(!atlas.broken){atlas.fresh=true;atlas.recording=true;}
    }
    public static void clear(){CACHE.clear();Blueprint.clear();CityPlan.clear();}
}
