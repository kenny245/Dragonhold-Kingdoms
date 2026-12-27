package realm.kingdoms;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.InflaterInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A city's metadata can be read without loading its buildings. Coordinates are
 * local and rotate once at the point of use. The compressed pages never contain
 * a world, entity or mutable settlement state. */
final class CityPlan {
    record Point(String kind,String id,String profile,String district,BlockPos at,BlockPos stand,int phase){
        BlockPos block(Site site){return site.at(at.getX(),at.getY(),at.getZ());}
        BlockPos feet(Site site){return site.at(stand.getX(),stand.getY(),stand.getZ());}
        String key(Site site){return "1/"+site.key()+"/"+district+"/"+id;}
    }
    record Addition(BlockPos at,BlockState state){}
    private record Slice(int offset,int length){}
    private record Page(String name,int piece){}
    private static final Set<String> INDEX=inventory();
    private static final Map<Integer,CityPlan> MODELS=new ConcurrentHashMap<>();
    // All turns can share column indices. Only the palette rotates.
    private static final Map<Page,Blueprint.Column[]> CACHE=Collections.synchronizedMap(new LinkedHashMap<>(512,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Page,Blueprint.Column[]> e){return size()>384;}
    });
    private static final Map<String,int[][]> LOADING=loading();
    private static Map<String,int[][]> loading(){
        try(var text=Crown.resource("depot_sites.json")){
            return new com.google.gson.Gson().fromJson(text,
                new com.google.gson.reflect.TypeToken<Map<String,int[][]>>(){}.getType());
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    int[][] depots(Point mark){return LOADING.get(name+"/"+mark.id);}
    private final String name;
    private final Map<Integer,Slice> pieces=new HashMap<>();
    private volatile byte[] archive;
    final BlockState[] palette;
    final List<Point> points;
    final List<Blueprint.Post> posts;
    final List<Blueprint.Bed> homes;
    final List<Point> lots,shops;
    private final Map<Point,Integer> traders=new HashMap<>();
    int trader(Point p){return traders.getOrDefault(p,-1);}
    // Everyone with a shop is available on day one. Remaining households
    // arrive in three interleaved waves, without closing an existing lease.
    private final byte[] arrivals;
    private final int[] settlement;
    int homeAt(int index){return settlement[index];}
    boolean arrived(Site site,int lot,Expanse sim){
        var choice=sim.founding;
        return choice==null||choice.house!=site.house()||site.type()!=Site.CAPITAL||
            arrivals[lot]<=choice.population+sim.turn/(2*Expanse.DAY);
    }
    final List<Addition> anchors;
    final List<MarketWorks.Batch> upgrades;
    final List<List<Addition>> additions;
    final Point entrance;
    private static Set<String> inventory(){
        try(var text=Crown.resource("cities/index.txt")){
            return Set.copyOf(text.lines().toList());
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static String name(int house,int type,int variant){
        return house+"-"+type+"-"+(char)('A'+variant-1);
    }
    static boolean exists(int house,int type,int variant){
        return variant>0&&INDEX.contains(name(house,type,variant));
    }
    static CityPlan of(Site site){
        if(!site.districts())throw new IllegalArgumentException("Legacy plan "+site.key());
        return MODELS.computeIfAbsent(site.modelKey(),k->new CityPlan(site));
    }
    static void clear(){MODELS.clear();CACHE.clear();}
    static int cached(){return CACHE.size();}
    private InputStream resource(String ext){
        String path="cities/"+name+ext;
        return Objects.requireNonNull(CityPlan.class.getResourceAsStream(path),path);
    }
    private static BlockPos position(DataInputStream in)throws IOException{
        return new BlockPos(in.readShort(),in.readShort(),in.readShort());
    }
    static List<Point> readPoints(DataInputStream in)throws IOException{
        var markers=new ArrayList<Point>();
        for(int n=in.readUnsignedShort();n>0;n--){
            var point=new Point(in.readUTF(),in.readUTF(),in.readUTF(),in.readUTF(),position(in),position(in),in.readUnsignedByte());
            markers.add(point);
        }
        return List.copyOf(markers);
    }
    Point first(String kind){
        for(var p:points)if(p.kind.equals(kind))return p;
        return null;
    }
    private CityPlan(Site site){
        name=name(site.house(),site.type(),site.variant());
        try(var in=new DataInputStream(new BufferedInputStream(resource(".dki")))){
            if(in.readInt()!=0x444B4331||in.readUnsignedByte()!=site.house()||in.readUnsignedByte()!=site.type()||
               in.readUnsignedByte()!=site.variant())throw new IOException(name);
            palette=new BlockState[in.readUnsignedShort()];
            var style=Architecture.of(site.house(),site.style(),site.type()==Site.CAPITAL);
            for(int k=0;k<palette.length;k++)palette[k]=style.apply(Blueprint.parse(in.readUTF(),site.rotation()));
            points=readPoints(in);
            upgrades=MarketWorks.plan(points,site.rotation(),style);
            entrance=points.stream().filter(p->p.kind.equals("gate")&&p.id.equals("south")).findFirst().orElseThrow();
            lots=points.stream().filter(p->p.kind.equals("home")).toList();
            var beds=new ArrayList<Blueprint.Bed>();
            for(int i=in.readUnsignedByte();i>0;i--)
                beds.add(new Blueprint.Bed(in.readUTF(),in.readShort(),in.readShort(),in.readShort(),in.readShort(),in.readShort(),in.readShort(),in.readShort()));
            homes=List.copyOf(beds);
            if(lots.size()!=homes.size())throw new IOException("Missing addresses "+name);
            shops=points.stream().filter(p->p.kind.equals("shop")).toList();
            for(var shop:shops){
                int selected=-1;
                double distance=101;
                for(int i=0;i<lots.size();i++){
                    double d=shop.at.distSqr(lots.get(i).stand);
                    if(d<distance){distance=d;selected=i;}
                }
                if(selected<0)throw new IOException("No designated household for "+shop.id);
                traders.put(shop,selected);
            }
            arrivals=new byte[homes.size()];
            for(int i=0,wave=0;i<lots.size();i++)if(!traders.containsValue(i))arrivals[i]=(byte)(wave++%3);
            // Priority changes only the iteration order; the lease key, its
            // wave, the settlement budget and the original POI checks stay put.
            settlement=new int[homes.size()];
            int next=0;
            if(site.type()==Site.CAPITAL)
                for(int i=0;i<homes.size();i++)if(traders.containsValue(i))settlement[next++]=i;
            for(int i=0;i<homes.size();i++)if(site.type()!=Site.CAPITAL||!traders.containsValue(i))settlement[next++]=i;
            var patrols=new ArrayList<Blueprint.Post>();
            for(int i=in.readUnsignedByte();i>0;i--)
                patrols.add(new Blueprint.Post(in.readUnsignedByte(),in.readShort(),in.readShort(),in.readShort(),in.readShort(),in.readShort()));
            posts=List.copyOf(patrols);
            for(int i=in.readUnsignedByte();i>0;i--){
                in.readUTF();
                in.skipNBytes(6L*in.readUnsignedShort());
            }
            anchors=tasks(in);
            var yards=new ArrayList<List<Addition>>();
            for(int i=0;i<2;i++)yards.add(tasks(in));
            additions=List.copyOf(yards);
            for(int i=in.readUnsignedShort();i>0;i--){
                int x=in.readByte(),z=in.readByte();
                pieces.put(key(x,z),new Slice(in.readInt(),in.readUnsignedShort()));
            }
            if(in.read()!=-1)throw new IOException("Trailing data "+name);
        }catch(IOException bad){throw new UncheckedIOException(bad);}
    }
    private List<Addition> tasks(DataInputStream in)throws IOException{
        var entries=new ArrayList<Addition>();
        for(int n=in.readUnsignedShort();n>0;n--)entries.add(new Addition(position(in),palette[in.readUnsignedShort()]));
        return List.copyOf(entries);
    }
    private static int key(int x,int z){return x<<16|z&65535;}
    private byte[] data()throws IOException{
        var cached=archive;
        if(cached==null)synchronized(this){
            cached=archive;
            if(cached==null)try(var input=resource(".dks")){archive=cached=input.readAllBytes();}
        }
        return cached;
    }
    private Blueprint.Column[] read(Slice part){
        try(var in=new DataInputStream(new BufferedInputStream(new InflaterInputStream(
                new ByteArrayInputStream(data(),part.offset,part.length))))){
            var tile=new Blueprint.Column[256];
            for(int index;(index=in.read())>=0;)tile[index]=new Blueprint.Column(in);
            return tile;
        }catch(IOException e){throw new UncheckedIOException(name,e);}
    }
    Blueprint.Column column(int x,int z){
        int id=key(x>>4,z>>4);
        var part=pieces.get(id);
        if(part==null)return null;
        var k=new Page(name,id);
        var columns=CACHE.get(k);
        if(columns==null){
            columns=read(part); // No global lock while inflating.
            CACHE.put(k,columns);
        }
        return columns[(x&15)|(z&15)<<4];
    }
}
