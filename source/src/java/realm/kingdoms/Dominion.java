package realm.kingdoms;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/** Borders are claims, not hostility radii or a licence to take another's
 * warehouse. The saved chart and the occupation ledger are the sole owners of
 * the geometry. Only cells touched by a changed grant are rasterised. */
public final class Dominion implements Survey.Ground {
    public static final int RADIUS=2000,CORE=500,OUTPOST=96;
    private static final int SHIFT=6,SIZE=1<<SHIFT,MASK=SIZE-1;
    private final Long2ObjectOpenHashMap<Cell> cells=new Long2ObjectOpenHashMap<>();
    private final Site[] seats=new Site[8];
    private final Map<Integer,Area> installed=new HashMap<>();
    private final Expanse model;
    private final List<Site> chart;
    public record Area(int site,int owner,int x,int z,int half){
        public boolean includes(int a,int b){
            return a>=x-half&&a<x+half&&b>=z-half&&b<z+half;
        }
        int rank(){return half==CORE?0:site;}
    }
    public static boolean within(int cx,int cz,int x,int z){
        long dx=(long)x-cx,dz=(long)z-cz;
        return Math.abs(dx)<=RADIUS&&Math.abs(dz)<=RADIUS&&dx*dx+dz*dz<=RADIUS*RADIUS;
    }
    private static final Comparator<Area> ORDER=Comparator.comparingInt(Area::rank).thenComparingInt(Area::site);
    private static final class Cell {
        final List<Area> grants=new ArrayList<>(1);
        byte[] mixed;
        int get(int x,int z){
            if(mixed!=null)return mixed[(z&MASK)*SIZE+(x&MASK)]-1;
            var a=grants.get(0);
            return a.includes(x,z)?a.owner:-1;
        }
        void paint(int x,int z){
            if(grants.size()<2){mixed=null;return;}
            grants.sort(ORDER);
            if(mixed==null)mixed=new byte[SIZE*SIZE];else Arrays.fill(mixed,(byte)0);
            for(var a:grants){
                int low=Math.max(0,a.x-a.half-x),high=Math.min(SIZE,a.x+a.half-x);
                int start=Math.max(0,a.z-a.half-z),end=Math.min(SIZE,a.z+a.half-z);
                for(int row=start;row<end;row++)
                    Arrays.fill(mixed,row*SIZE+low,row*SIZE+high,(byte)(a.owner+1));
            }
        }
    }
    Dominion(Expanse m,List<Site> sites){
        model=m;chart=sites;
        if(!m.continent)return;
        for(var s:sites)if(s.house()<8&&s.type()==Site.CAPITAL)seats[m.original(s.house())]=s;
        refresh();
    }
    public boolean claims(int owner,int x,int z){
        if(owner<0||owner>=seats.length)return false;
        var capital=seats[owner];
        return capital!=null&&within(capital.x(),capital.z(),x,z);
    }
    /** One primitive lookup and a membership read. No ticket, entity scan,
     * allocation or block access, including on edges, holes and intersections. */
    public int owner(int x,int z){
        var cell=cells.get(ChunkPos.asLong(x>>SHIFT,z>>SHIFT));
        return cell==null?-1:cell.get(x,z);
    }
    public boolean owns(int country,int x,int z){return country>=0&&owner(x,z)==country;}
    boolean covers(int country,int x,int z,int maxX,int maxZ){
        return all(country,x,z,maxX,maxZ,false);
    }
    @Override public boolean camp(int country,int x,int z){
        return permitted(country,x-32,z-32,x+31,z+31);
    }
    boolean permitted(int country,int x,int z,int maxX,int maxZ){
        return all(country,x,z,maxX,maxZ,true);
    }
    private boolean all(int country,int x,int z,int maxX,int maxZ,boolean vacant){
        if(maxX<x||maxZ<z||country< -1||country>=8)return false;
        for(int a=x>>SHIFT;a<=maxX>>SHIFT;a++)for(int b=z>>SHIFT;b<=maxZ>>SHIFT;b++){
            Cell c=cells.get(ChunkPos.asLong(a,b));
            if(c==null){if(!vacant&&country!=-1)return false;continue;}
            int x0=Math.max(x,a*SIZE),x1=Math.min(maxX,a*SIZE+MASK);
            int z0=Math.max(z,b*SIZE),z1=Math.min(maxZ,b*SIZE+MASK);
            if(c.mixed==null){
                var single=c.grants.get(0);
                if(single.owner==country&&(vacant||single.includes(x0,z0)&&single.includes(x1,z1)))continue;
                if(country!=-1&&!vacant||x1>=single.x-single.half&&x0<single.x+single.half&&
                   z1>=single.z-single.half&&z0<single.z+single.half)return false;
            }else{
                for(int row=z0&MASK;row<=(z1&MASK);row++)for(int col=x0&MASK;col<=(x1&MASK);col++){
                    int actual=c.mixed[row*SIZE+col]-1;
                    if(actual!=country&&(!vacant||actual!=-1))return false;
                }
            }
        }
        return true;
    }
    private void touch(Area a,boolean add){
        for(int i=(a.x-a.half)>>SHIFT;i<=(a.x+a.half-1)>>SHIFT;i++)
            for(int j=(a.z-a.half)>>SHIFT;j<=(a.z+a.half-1)>>SHIFT;j++){
                long key=ChunkPos.asLong(i,j);
                var c=cells.get(key);
                if(c==null){c=new Cell();cells.put(key,c);}
                if(add)c.grants.add(a);else c.grants.remove(a);
                if(c.grants.isEmpty())cells.remove(key);
                else c.paint(i*SIZE,j*SIZE);
            }
    }
    private void install(int key,Area a){
        var old=installed.get(key);
        if(Objects.equals(a,old))return;
        if(old!=null){installed.remove(key);touch(old,false);}
        if(a!=null){installed.put(key,a);touch(a,true);}
    }
    private static Area grant(Expanse m,Site original,Expanse.Town town){
        if(town.fallen()||town.stage<1||town.pinned&&town.made<1||town.facilities()<1||town.awaitingSite()||town.invalidWork())return null;
        boolean foreign=town.occupier!=town.builder||town.everTaken;
        if(!foreign&&(original==null||!within(original.x(),original.z(),town.x,town.z)))return null;
        return new Area(Justice.FRONTIER+town.id,town.occupier,town.x,town.z,OUTPOST);
    }
    private static Area fixed(Expanse m,Site s){
        int ruler=m.ownerOf(s.key());
        if(s.type()==Site.CAPITAL)return new Area(s.key(),ruler,s.x(),s.z(),CORE);
        return ruler!=m.original(s.house())||m.titles.containsKey(s.key())?
            new Area(s.key(),ruler,s.x(),s.z(),OUTPOST):null;
    }
    @Override public void update(Expanse.Town t){
        if(model.continent)install(Justice.FRONTIER+t.id,grant(model,seats[t.builder],t));
    }
    @Override public void refresh(){
        if(!model.continent)return;
        for(var s:chart)if(s.house()<8)install(s.key(),fixed(model,s));
        // A parcel's id is never recycled. Abandoned grants are removed by update.
        for(var t:model.towns)update(t);
    }
    public static List<Area> areas(Expanse m,List<Site> sites){
        if(m==null||!m.continent||sites==null)return List.of();
        var result=new ArrayList<Area>();
        Site[] roots=new Site[8];
        for(var s:sites)if(s.house()<8){
            if(s.type()==Site.CAPITAL)roots[m.original(s.house())]=s;
            var a=fixed(m,s);if(a!=null)result.add(a);
        }
        for(var t:m.towns){var a=grant(m,roots[t.builder],t);if(a!=null)result.add(a);}
        result.sort(ORDER);return List.copyOf(result);
    }
    public static int ownerAt(List<Area> areas,int x,int z){
        for(int i=areas.size()-1;i>=0;i--)if(areas.get(i).includes(x,z))return areas.get(i).owner;
        return -1;
    }
    private static Dominion at(net.minecraft.world.level.ServerLevelAccessor level,MobSpawnType why){
        if(why!=MobSpawnType.NATURAL||!(level instanceof ServerLevel w)||w.dimension()!=Level.OVERWORLD)return null;
        var f=Watch.border(w);
        return f==null?null:f.dominion;
    }
    static void placement(MobSpawnEvent.SpawnPlacementCheck event){
        if(event.getEntityType().getCategory()!=MobCategory.MONSTER)return;
        var d=at(event.getLevel(),event.getSpawnType());
        var pos=event.getPos();
        if(d!=null&&d.owner(pos.getX(),pos.getZ())>=0)event.setResult(Event.Result.DENY);
    }
    static void finalizeSpawn(MobSpawnEvent.FinalizeSpawn event){
        if(!(event.getEntity() instanceof Enemy)&&event.getEntity().getType().getCategory()!=MobCategory.MONSTER)return;
        var d=at(event.getLevel(),event.getSpawnType());
        if(d!=null&&d.owner((int)Math.floor(event.getX()),(int)Math.floor(event.getZ()))>=0)event.setSpawnCancelled(true);
    }
    static void bind(IEventBus events){
        events.addListener(EventPriority.LOWEST,false,MobSpawnEvent.SpawnPlacementCheck.class,Dominion::placement);
        events.addListener(EventPriority.LOWEST,false,MobSpawnEvent.FinalizeSpawn.class,Dominion::finalizeSpawn);
    }
}
