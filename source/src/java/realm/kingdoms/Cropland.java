package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import static realm.kingdoms.Warehouse.*;

/** One signed farming layer per chunk. Captured on the server thread from
 * the chunk itself. Neither a distant harvest nor a route asks for terrain. */
final class Cropland {
    static final class Page {
        int x,z,y,site,house;
        // Four 64-bit words describe the traversable columns of a field.
        long[] road=new long[4];
        List<Long> doors=new ArrayList<>();
        // Only surveyed crops, in column order. Age -1 denotes a cut furrow.
        int[] squares,crop,before,age,season;
        // The block observed at departure may be a newly sown crop even if
        // an older, not yet verified chunk could still contain the ripe plant.
        int[] departure;
        long since;
        transient boolean live,verified;
        long key(){return ChunkPos.asLong(x,z);}
        BlockPos pos(int n){return new BlockPos(x*16+(squares[n]&15),y,z*16+(squares[n]>>4));}
        boolean clear(int square){return (road[square>>6]&(1L<<(square&63)))!=0;}
        boolean valid(){
            if(x< -1900000||x>1900000||z< -1900000||z>1900000||y< -63||y>318||site<0||site>Justice.LAST_SITE||
                house<0||house>=8||road.length!=4||doors.size()>192||since<0)return false;
            for(long encoded:doors){
                var at=BlockPos.of(encoded);
                if((at.getX()>>4)!=x||(at.getZ()>>4)!=z||at.getY()!=y)return false;
            }
            int n=squares.length;
            if(n>256||n!=crop.length||n!=before.length||n!=age.length||n!=season.length||departure!=null&&departure.length!=n)return false;
            for(int i=0;i<n;i++){
                if(squares[i]<0||squares[i]>=256||i>0&&squares[i]<=squares[i-1]||Fields.seed(crop[i])==0||
                        season[i]<0||before[i]< -1||age[i]< -1||Math.max(before[i],age[i])>max(crop[i])||
                        departure!=null&&(departure[i]< -1||departure[i]>max(crop[i])))return false;
            }
            return true;
        }
    }
    final Map<String,Page> pages=new LinkedHashMap<>();
    final Map<UUID,Integer> hands=new LinkedHashMap<>();
    private final Set<Long> refused=new HashSet<>();
    int turn;
    private transient boolean ready;
    transient boolean dirty;
    private transient final Map<Long,Page> away=new HashMap<>();
    private transient final Map<Long,FarmRoute> routes=new HashMap<>();
    void validate(){
        if(turn<0||pages.size()>4096||hands.size()>8192||refused.size()>65536)
            throw new IllegalStateException("Invalid field register");
        for(var row:pages.entrySet())if(!row.getKey().equals(Long.toString(row.getValue().key()))||!row.getValue().valid())
            throw new IllegalStateException("Invalid field snapshot "+row.getKey());
        for(var job:hands.values())if(job!=0&&job!=BREAD&&job!=WHEAT)
            throw new IllegalStateException("Invalid farm duty");
    }
    void permission(BlockPos p,boolean allowed){
        if(allowed)refused.remove(p.asLong());else refused.add(p.asLong());
    }
    void remember(Frontier f,Human h){
        UUID id=h.getUUID();
        var reason=h.getRemovalReason();
        // Changing dimension or being taken away is not a normal unload.
        // Keep the actual cargo but revoke the off-screen work permission.
        boolean local=reason==null||reason==net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK;
        int job=Harvest.role(h);
        if(job!=BREAD&&job!=WHEAT)job=0; // A helper may only finish an existing delivery.
        var bag=f.ledger.harvest.carriers.get(id);
        if(local&&!h.isBaby()&&!h.isPassenger()&&!h.isVehicle()&&!h.isLeashed()&&
                (job!=0||bag!=null&&bag.step==Harvest.UNLOAD&&bag.amount()>0)){
            if(!hands.containsKey(id)&&hands.size()>=8192)return;
            if(!Objects.equals(hands.put(id,job),job))f.ledger.setDirty();
        }else if(hands.remove(id)!=null)f.ledger.setDirty();
    }
    private static int column(BlockPos p){return (p.getX()&15)|((p.getZ()&15)<<4);}
    static int max(int crop){return crop==BEET?3:7;}
    private static int age(BlockState state,int kind){
        if(state.isAir())return -1;
        var crop=(CropBlock)Fields.crop(kind);
        for(int age=0;age<=crop.getMaxAge();age++)if(state==crop.getStateForAge(age))return age;
        return -2; // Another plant, container, building, etc.
    }
    private boolean allowed(Frontier f,BlockPos pos){
        var claims=f.ledger.claims;
        return !refused.contains(pos.asLong())&&!claims.protectedAt(pos)&&!claims.protectedAt(pos.below());
    }
    private static boolean floor(LevelChunk c,BlockPos p){
        var soil=c.getBlockState(p.below());
        if(!soil.is(Blocks.FARMLAND)&&!soil.is(Blocks.DIRT_PATH))return Watch.clear(c,p);
        for(var at:List.of(p,p.above())){
            var b=c.getBlockState(at);
            if(!b.getCollisionShape(c,at).isEmpty()||!b.getFluidState().isEmpty()||b.is(Blocks.SWEET_BERRY_BUSH))return false;
        }
        return true;
    }
    private static void door(Page page,LevelChunk c,long address,boolean warehouse){
        var p=BlockPos.of(address);
        if(p.getY()!=page.y||p.getX()>>4!=page.x||p.getZ()>>4!=page.z)return;
        var s=c.getBlockState(p);
        if(warehouse?s.is(Mint.GRANARY.get()):s.is(Blocks.CRAFTING_TABLE)||s.is(Blocks.SMOKER))page.doors.add(address);
    }
    /** Mirror the two separate on-site actions in the same save as the
     * bag. A ledger written ahead of its chunk can then finish the block
     * change without paying a second harvest. */
    void changed(Frontier f,BlockPos p,int kind,int stage){
        var key=Long.toString(ChunkPos.asLong(p.getX()>>4,p.getZ()>>4));
        var row=pages.get(key);
        int index=row==null?-1:Arrays.binarySearch(row.squares,column(p));
        if(index<0){
            var c=f.world.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
            if(c==null)return;
            capture(f,c);
            row=pages.get(key);
            if(row==null||(index=Arrays.binarySearch(row.squares,column(p)))<0)return;
        }
        if(row.y!=p.getY()||row.crop[index]!=kind)return;
        if(row.before[index]==row.age[index])row.before[index]=stage<0?max(kind):-1;
        row.age[index]=stage;
        if(stage<0)row.season[index]++;
    }
    void capture(Frontier f,LevelChunk c){
        var harvest=f.ledger.harvest;
        long key=c.getPos().toLong();
        var base=harvest.fields.nearby(key);
        var old=pages.get(Long.toString(key));
        // A late save/unload notification can refer to a chunk that already
        // surrendered its fields. Only a real load can resume local work.
        if(base==null||old!=null&&!old.live||old==null&&pages.size()>=4096)return;
        var place=f.watch.court.map.sites.get(base.site);
        var owner=Provision.owner(f,base.site);
        if(place==null||owner==null)return;
        var row=new Page();
        row.x=c.getPos().x;row.z=c.getPos().z;row.y=base.at.getY();
        row.site=base.site;row.house=place.house();row.since=f.world.getGameTime();
        for(int i=0;i<256;i++){
            var at=new BlockPos(row.x*16+(i&15),row.y,row.z*16+(i>>4));
            if(floor(c,at))row.road[i>>6]|=1L<<(i&63);
        }
        var stock=owner.warehouse;
        for(var b:stock.bays)if(!b.broken&&b.site==base.site)door(row,c,b.at,true);
        for(var p:stock.mills)door(row,c,p,false);
        var beds=harvest.fields.strip(key);
        if(!beds.isEmpty())beds.sort(Comparator.comparingInt(b->column(b.at)));
        int n=beds.size(),used=0;
        int[] squares=new int[n],kinds=new int[n],stages=new int[n],seasons=new int[n],prior=new int[n];
        for(var b:beds){
            var p=b.at;
            if(b.site!=base.site||p.getY()!=row.y||!allowed(f,p)||!row.clear(column(p)))continue;
            var soil=c.getBlockState(p.below());
            if(!soil.is(Blocks.FARMLAND)||soil.getValue(FarmBlock.MOISTURE)==0||
                    c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ())>p.getY())continue;
            int state=age(c.getBlockState(p),b.crop);
            if(state<0&&(state!= -1||harvest.empty.getOrDefault(p.toShortString(),0)!=b.crop))continue;
            squares[used]=column(p);kinds[used]=b.crop;prior[used]=stages[used]=state;
            if(old!=null&&old.site==row.site&&old.y==row.y){
                int j=Arrays.binarySearch(old.squares,squares[used]);
                if(j>=0&&old.crop[j]==b.crop){
                    seasons[used]=old.season[j];
                    // An attempted chunk save is not evidence of a later
                    // successful read. Keep the last unconfirmed preimage.
                    if(old.before[j]!=old.age[j])prior[used]=old.before[j];
                }
            }
            used++;
        }
        row.squares=Arrays.copyOf(squares,used);row.crop=Arrays.copyOf(kinds,used);
        row.before=Arrays.copyOf(prior,used);row.age=Arrays.copyOf(stages,used);row.season=Arrays.copyOf(seasons,used);
        if(!Arrays.equals(row.before,row.age))row.departure=row.age.clone();
        row.live=row.verified=true;
        pages.put(Long.toString(key),row);dirty=true;
        away.remove(key);routes.clear();
        f.ledger.setDirty();
    }
    /** On entry project a remote result only over its own unchanged source.
     * The result itself is also a valid preimage after a save interrupted
     * between chunk and ledger. No goods are issued by this code path. */
    void apply(Frontier f,LevelChunk c){
        long key=c.getPos().toLong();
        var row=pages.get(Long.toString(key));
        if(row==null||row.live)return;
        row.live=true;away.remove(key);routes.clear();
        // A siege suspends new work. It does not undo the last season
        // on an unchanged plot still held by the same house.
        boolean usable=registered(f,row)&&authorized(f,row,false);
        int conflicts=0;
        for(int i=0;i<row.age.length;i++){
            int left=row.departure==null?row.before[i]:row.departure[i];
            if(row.before[i]==row.age[i]&&left==row.age[i])continue;
            var p=row.pos(i);
            int current=age(c.getBlockState(p),row.crop[i]);
            if(current==row.age[i]){
                row.before[i]=current;
                if(row.departure!=null)row.departure[i]=current;
                continue;
            }
            if(!usable||(current!=row.before[i]&&current!=left)||
                    !c.getBlockState(p.below()).is(Blocks.FARMLAND)||!allowed(f,p)){
                permission(p,false);conflicts++;continue;
            }
            var next=row.age[i]<0?Blocks.AIR.defaultBlockState():((CropBlock)Fields.crop(row.crop[i])).getStateForAge(row.age[i]);
            c.setBlockState(p,next,false);
            if(c.getBlockState(p)!=next){permission(p,false);conflicts++;continue;}
            // A returning player may already have the earlier chunk image.
            f.world.getChunkSource().blockChanged(p);
            if(row.age[i]<0)f.ledger.harvest.empty.put(p.toShortString(),row.crop[i]);
            else f.ledger.harvest.empty.remove(p.toShortString());
        }
        if(conflicts>0){
            f.sim.realms[row.house].record("田界有变 "+row.x+","+row.z+" · 保留原状 "+conflicts+" 格");
            f.ledger.setDirty();
        }
    }
    /** A spawn chunk can already be present before Watch is constructed. */
    void recover(Frontier f){
        if(ready)return;
        ready=true;
        for(var row:pages.values()){
            var c=f.world.getChunkSource().getChunkNow(row.x,row.z);
            if(c!=null)apply(f,c);
        }
    }

    private boolean registered(Frontier f,Page row){
        if(row.verified||row.squares.length==0)return true;
        var fields=f.ledger.harvest.fields;
        if(fields.strip(row.key()).isEmpty()){
            if(row.site==0&&f.watch.marked)fields.crown();
            else if(row.site>=Justice.FRONTIER){
                var town=f.sim.town(row.site-Justice.FRONTIER);
                if(town!=null&&!town.fallen())fields.indexCharter(town);
            }else{
                var site=f.watch.chart.atChunk(row.x,row.z);
                if(site!=null&&site.key()==row.site)fields.district(site,row.pos(0));
            }
        }
        for(int i=0;i<row.squares.length;i++){
            var b=fields.get(row.pos(i));
            if(b==null||b.site!=row.site||b.crop!=row.crop[i])return false;
        }
        row.verified=true;
        return true;
    }
    private boolean authorized(Frontier f,Page row,boolean newWork){
        var place=f.watch.court.map.sites.get(row.site);
        if(place==null||place.house()!=row.house||row.site==0&&!f.watch.marked)return false;
        if(row.site<Justice.FRONTIER)return true;
        var town=f.sim.town(row.site-Justice.FRONTIER);
        return town!=null&&town.occupier==row.house&&town.paint==row.house&&
            (newWork?f.sim.canCollect(town):f.sim.hasFarm(town));
    }
    boolean door(long address){
        var p=BlockPos.of(address);
        var row=away.get(ChunkPos.asLong(p.getX()>>4,p.getZ()>>4));
        return row!=null&&row.doors.contains(address);
    }
    FarmRoute route(Warehouse.Bay bay){
        if(bay.broken||!door(bay.at))return null;
        return routes.computeIfAbsent(bay.at,k->new FarmRoute(bay,away));
    }
    /** Each turn is either owned by the level or the field register. A
     * calendar change cannot accelerate labour, growing or a missed delivery. */
    void step(Frontier f){
        if(turn>=f.sim.turn)return;
        turn=f.sim.turn;
        long now=f.world.getGameTime();
        boolean grow=f.world.getGameRules().getInt(GameRules.RULE_RANDOMTICKING)>0;
        for(var row:pages.values()){
            var chunk=f.world.getChunkSource().getChunkNow(row.x,row.z);
            if(chunk!=null){apply(f,chunk);continue;}
            row.live=false;
            if(!authorized(f,row,true)||!registered(f,row)||f.watch.court.response.sealed(row.site)){
                if(away.remove(row.key())!=null)routes.clear();
                row.since=now;continue;
            }
            if(away.put(row.key(),row)==null)routes.clear();
            if(now-row.since<Expanse.PERIOD)continue;
            row.since=now;
            if(grow)for(int n=0;n<row.age.length;n++)
                if(row.age[n]>=0&&row.age[n]<max(row.crop[n]))row.age[n]++;
        }
        if(away.isEmpty())return;
        var production=f.ledger.harvest;
        var workers=new ArrayList<>(hands.keySet());
        // Rotate the opening shift so a baker or reaper is not always last.
        Collections.rotate(workers,turn);
        Set<Long> ovens=new HashSet<>();
        for(UUID id:workers){
            var who=f.watch.book.people.get(id);
            if(who==null||!who.living()||who.present||who.last>=now||who.position==0||who.site<0||
                    f.world.getEntity(id)!=null||who.adult>now||who.sentUntil>now||who.dutyUntil>now)continue;
            var here=BlockPos.of(who.position);
            var row=away.get(ChunkPos.asLong(here.getX()>>4,here.getZ()>>4));
            if(row==null||row.site!=who.site||f.watch.court.response.unsafe(here))continue;
            var owner=Provision.owner(f,who.site);
            if(owner==null)continue;
            var load=production.carriers.get(id);
            if(load!=null&&(load.house!=row.house||load.site!=row.site||load.at>=now))continue;
            int job=hands.get(id);
            if(job==0&&(load==null||load.step!=Harvest.UNLOAD||load.amount()==0)){
                hands.remove(id);continue;
            }
            boolean produce=Harvest.mayProduce(f,row.site);
            if(produce||load!=null&&load.amount()>0)
                new FarmShift(f,owner,who,row.house,job).work(load,ovens,produce);
        }
    }
}
