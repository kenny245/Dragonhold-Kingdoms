package realm.kingdoms;

import java.util.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import static realm.kingdoms.Warehouse.*;

/** A shared, rebuildable map of signed plots. Only the named crop belongs to
 * the plot. A missing block is replantable only after our own successful cut. */
final class Fields {
    static final class Bed {
        final int site,crop;
        final BlockPos at;
        long ripe=-1,retry,until;
        UUID assigned;
        Bed(int site,BlockPos at,int crop){this.site=site;this.at=at;this.crop=crop;}
    }
    private final List<Bed> beds=new ArrayList<>();
    private final Map<Long,Bed> byPos=new HashMap<>();
    private final Map<Integer,List<Bed>> plots=new HashMap<>();
    private final Set<Bed> gaps=new LinkedHashSet<>();
    private final Set<Integer> surveyed=new HashSet<>();
    // Capture routes only around known public fields, not every visited chunk.
    private final Map<Long,Bed> bounds=new HashMap<>();
    private final Map<Long,List<Bed>> strips=new HashMap<>();
    private final Map<Integer,Set<Long>> fieldChunks=new HashMap<>();
    Bed nearby(long chunk){return bounds.get(chunk);}
    List<Bed> strip(long chunk){return strips.getOrDefault(chunk,List.of());}
    private int cursor;
    private static int kind(BlockState s){
        if(s.is(Blocks.WHEAT))return WHEAT;
        if(s.is(Blocks.CARROTS))return CARROT;
        if(s.is(Blocks.POTATOES))return POTATO;
        if(s.is(Blocks.BEETROOTS))return BEET;
        if(s.is(Blocks.MELON))return MELON;
        if(s.is(Blocks.PUMPKIN))return PUMPKIN;
        if(s.is(Blocks.SUGAR_CANE))return CANE;
        if(s.is(Blocks.SWEET_BERRY_BUSH))return BERRY;
        if(s.is(Blocks.OAK_LOG)||s.is(Blocks.SPRUCE_LOG))return WOOD;
        return 0;
    }
    static int seed(int crop){
        return switch(crop){case WHEAT->SEED;case CARROT,POTATO->crop;case BEET->BEET_SEED;default->0;};
    }
    static Block crop(int code){
        return switch(code){
            case WHEAT->Blocks.WHEAT;case CARROT->Blocks.CARROTS;case POTATO->Blocks.POTATOES;
            case BEET->Blocks.BEETROOTS;default->Blocks.AIR;
        };
    }
    Bed get(BlockPos at){return byPos.get(at.asLong());}
    void add(int site,BlockPos at,int crop){
        if(crop==0||byPos.containsKey(at.asLong()))return;
        var bed=new Bed(site,at.immutable(),crop);
        beds.add(bed);byPos.put(at.asLong(),bed);
        plots.computeIfAbsent(site,k->new ArrayList<>()).add(bed);
        if(seed(crop)==0)return;
        int x=at.getX()>>4,z=at.getZ()>>4;
        long key=net.minecraft.world.level.ChunkPos.asLong(x,z);
        fieldChunks.computeIfAbsent(site,k->new LinkedHashSet<>()).add(key);
        var row=strips.computeIfAbsent(key,k->new ArrayList<>());
        if(row.isEmpty()){
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)
                bounds.putIfAbsent(net.minecraft.world.level.ChunkPos.asLong(x+dx,z+dz),bed);
            bounds.put(key,bed);
        }
        row.add(bed);
    }
    private void polders(int x,int z,int rows,int depth,int crop){
        for(int row=0;row<rows;row++)for(int dx=0;dx<8;dx++)for(int i=0;i<depth;i++){
            if((crop==MELON||crop==PUMPKIN)&&dx%2==0)continue;
            add(0,new BlockPos(x+9*row+dx,71,z+i),crop);
        }
    }
    private void inner(int x,int z,int width,int depth,int crop){
        for(int dx=x+1;dx<x+width;dx++)for(int dz=z+1;dz<z+depth;dz++){
            if(Math.floorMod(dx,8)==3&&Math.floorMod(dz,8)==3)continue;
            add(0,new BlockPos(dx,71,dz),crop);
        }
    }
    /** Relative to the authored, signed Northwind starter. Never inferred
     * from a seed or from a nearby vanilla village. */
    void crown(){
        if(!surveyed.add(0))return;
        polders(-305,75,5,18,WHEAT);polders(-305,98,5,19,WHEAT);
        polders(-305,134,5,18,WHEAT);polders(-305,157,5,18,POTATO);
        polders(-305,179,5,18,CARROT);polders(-246,75,4,18,CARROT);
        polders(-246,98,4,19,BEET);polders(-246,168,3,20,PUMPKIN);polders(-218,168,3,20,MELON);
        inner(-137,86,24,15,WHEAT);inner(-109,86,22,14,CARROT);
        inner(-135,104,21,15,BEET);inner(-101,121,18,14,POTATO);
        for(int z:new int[]{191,195,199})for(int side:new int[]{-1,1})for(int x=-246;x<=-195;x++)
            add(0,new BlockPos(x,72,z+side),CANE);
        for(int x=0;x<4;x++)for(int z=106;z<114;z++)add(0,new BlockPos(-207+3*x,71,z),BERRY);
        for(int side:new int[]{-1,1})for(int x=82;x<92;x++)add(0,new BlockPos(side*x,72,141),CANE);
        for(int x=85;x<94;x+=2)for(int z=128;z<136;z+=2)add(0,new BlockPos(x,71,z),BERRY);
        for(int y:new int[]{13,-19,-51})for(int side:new int[]{-1,1}){
            // The exposed lower western gallery borders a void.
            if(y==-51&&side<0)continue;
            for(int z=-29;z<=-25;z++)add(0,new BlockPos(-160+18*side,y+1,z),ROCK);
        }
        for(int[] tree:new int[][]{{-295,67,20},{-264,69,27},{-209,66,-75},{-293,69,-13},
                {-288,68,14},{-281,69,-57},{-260,70,-16},{-239,70,-13},{-232,71,-34},
                {-223,68,-21},{-209,66,-57},{-203,70,-40}})
            for(int dy=0;dy<3;dy++)add(0,new BlockPos(tree[0],tree[1]+dy,tree[2]),WOOD);
    }
    // ChunkEvent.Load runs before the full-chunk future completes. Rebuild
    // the plot index from the charter alone, without querying the level.
    boolean indexCharter(Expanse.Town town){
        int site=Justice.FRONTIER+town.id;
        if(town.made<2||!surveyed.add(site))return false;
        var base=Charter.base(town);
        for(var p:Charter.plan(town).crops)add(site,base.at(p.x(),p.y(),p.z()),kind(p.state()));
        return true;
    }
    void charter(Frontier f,Expanse.Town town){
        if(!indexCharter(town))return;
        // Newly built farms are immediately usable. On reload the normal
        // bounded survey observes the crop states after Cropland.apply.
        for(var b:plots.getOrDefault(Justice.FRONTIER+town.id,List.of()))
            if(available(f,b))b.ripe=f.world.getGameTime();
    }
    /** Decode only the blueprint columns in the current chunk. No terrain
     * query or whole-city search is performed for other workers. */
    private final Set<Long> mapped=new HashSet<>();
    void district(Site site,BlockPos from){
        if(site.house()==0)return;
        var plan=Blueprint.forSite(site);
        if(Arrays.stream(plan.palette).noneMatch(s->s.getBlock() instanceof CropBlock))return;
        for(int cx=(from.getX()>>4)-1;cx<=(from.getX()>>4)+1;cx++)
            for(int cz=(from.getZ()>>4)-1;cz<=(from.getZ()>>4)+1;cz++)index(site,plan,cx,cz);
    }
    private void index(Site site,Blueprint plan,int cx,int cz){
        if(!mapped.add(BlockPos.asLong(cx,site.key(),cz)))return;
        waiting.remove(ChunkPos.asLong(cx,cz));
        for(int u=cx*16;u<cx*16+16;u++)for(int v=cz*16;v<cz*16+16;v++){
            int dx=u-site.x(),dz=v-site.z();
            var col=plan.column(site.dx(dx,-dz),-site.dz(dx,-dz));
            if(col==null)continue;
            for(int i=1;i<col.states.length;i++)if(plan.palette[col.states[i]].getBlock() instanceof CropBlock)
                add(site.key(),new BlockPos(u,site.y()+col.heights[i],v),kind(plan.palette[col.states[i]]));
        }
    }
    boolean available(Frontier f,Bed b){
        var w=f.world;
        if(!Watch.loaded(w,b.at,1))return false;
        var s=w.getBlockState(b.at);
        if(b.crop==ROCK){
            int side=b.at.getX()<-160?-1:1;
            var marker=new BlockPos(-160+16*side,b.at.getY()+2,-27);
            if(!Watch.loaded(w,marker,0)||!w.getBlockState(marker).is(Blocks.SHROOMLIGHT))return false;
            if(!(s.is(Blocks.STONE)||s.is(Blocks.TUFF)||s.is(Blocks.STONE_BRICKS)||s.is(Blocks.CRACKED_STONE_BRICKS)||
                s.is(Blocks.DEEPSLATE_TILES)||s.is(Blocks.DEEPSLATE_BRICKS)||s.is(Blocks.CRACKED_DEEPSLATE_BRICKS)||
                s.is(Blocks.POLISHED_DEEPSLATE)))return false;
            var back=w.getBlockState(b.at.offset(side,0,0));
            if(!back.is(Blocks.STONE)&&!back.is(Blocks.DEEPSLATE)&&!back.is(Blocks.ANDESITE))return false;
            return f.ledger.harvest.quarried.getOrDefault(b.at.toShortString(),0)<8;
        }
        if(kind(s)!=b.crop)return false;
        if(s.getBlock() instanceof CropBlock plant)return plant.isMaxAge(s)&&w.getBlockState(b.at.below()).is(Blocks.FARMLAND);
        if(b.crop==CANE)return w.getBlockState(b.at.below()).is(Blocks.SUGAR_CANE);
        if(b.crop==BERRY)return s.getValue(SweetBerryBushBlock.AGE)==3;
        return true;
    }
    // Static local bounds come from the shipped plans. They locate candidate
    // columns only and cannot grant production or request a chunk.
    private static final Map<String,int[][]> CROP_TILES=tiles();
    private static Map<String,int[][]> tiles(){
        try(var reader=Crown.resource("crop_tiles.json")){
            return new com.google.gson.Gson().fromJson(reader,
                new com.google.gson.reflect.TypeToken<Map<String,int[][]>>(){}.getType());
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    static Set<Long> footprint(Site site){
        String name=site.house()+"-"+site.type()+"-"+(site.districts()?(char)('A'+site.variant()-1):'L');
        var tiles=CROP_TILES.get(name);
        if(tiles==null||tiles.length==0)return Set.of();
        var result=new LinkedHashSet<Long>();
        for(var tile:tiles){
            var a=site.at(tile[0],0,tile[1]);var b=site.at(tile[2],0,tile[3]);
            for(int x=Math.min(a.getX(),b.getX())>>4;x<=(Math.max(a.getX(),b.getX())>>4);x++)
                for(int z=Math.min(a.getZ(),b.getZ())>>4;z<=(Math.max(a.getZ(),b.getZ())>>4);z++)
                    result.add(ChunkPos.asLong(x,z));
        }
        return result;
    }
    private final Map<Long,Site> waiting=new HashMap<>();
    private void occupied(Frontier f,Site site){
        if(!surveyed.add(site.key()))return;
        for(long key:footprint(site)){
            int x=ChunkPos.getX(key),z=ChunkPos.getZ(key);
            if(mapped.contains(BlockPos.asLong(x,site.key(),z)))continue;
            if(f.world.getChunkSource().getChunkNow(x,z)==null)waiting.put(key,site);
            else index(site,Blueprint.forSite(site),x,z);
        }
    }
    // Chunk load can precede the full-chunk future. Read blueprint data only.
    void arriving(ChunkPos pos){
        if(waiting.isEmpty())return;
        var site=waiting.remove(pos.toLong());
        if(site!=null)index(site,Blueprint.forSite(site),pos.x,pos.z);
    }
    boolean cultivated(Frontier f,int site){
        if(hasCrops(f,site))return true;
        if(site<=0||!Expanse.permanent(site)||f.sim.ownerOf(site)==f.sim.original(site/3))return false;
        int count=beds.size();
        for(var place:f.watch.chart.sites)if(place.key()==site){occupied(f,place);break;}
        return count!=beds.size()&&hasCrops(f,site);
    }
    private boolean hasCrops(Frontier f,int site){
        // A blueprint is not evidence that a plot still exists. Check only
        // resident chunks or the saved survey of an unloaded district.
        for(long key:fieldChunks.getOrDefault(site,Set.of())){
            var chunk=f.world.getChunkSource().getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
            if(chunk==null)continue;
            for(var bed:strip(key))if(bed.site==site&&chunk.getBlockState(bed.at.below()).is(Blocks.FARMLAND)&&
                (kind(chunk.getBlockState(bed.at))==bed.crop||gaps.contains(bed)))return true;
        }
        for(var page:f.ledger.harvest.land.pages.values())if(page.site==site&&page.squares.length>0&&!page.live&&
            !Watch.loaded(f.world,page.pos(0),0))return true;
        return false;
    }
    void survey(Frontier f,int quota){
        long now=f.world.getGameTime();
        int limit=Math.min(quota,beds.size());
        for(int i=0;i<limit;i++){
            var b=beds.get(cursor++%beds.size());
            if(cursor>=beds.size())cursor=0;
            if(!available(f,b))b.ripe=-1;
            else if(b.ripe<0)b.ripe=now;
            if(b.until<=now)b.assigned=null;
            if(seed(b.crop)!=0){
                if(vacant(f,b))gaps.add(b);else gaps.remove(b);
            }
        }
    }
    private boolean vacant(Frontier f,Bed b){
        return !f.ledger.harvest.empty.isEmpty()&&Watch.loaded(f.world,b.at,1)&&f.world.isEmptyBlock(b.at)&&
            f.world.getBlockState(b.at.below()).is(Blocks.FARMLAND)&&!f.ledger.claims.at(f.world,b.at)&&
            f.ledger.harvest.empty.getOrDefault(b.at.toShortString(),0)==b.crop;
    }
    Bed sow(Frontier f,int site,Mob worker,int seeds){
        long now=f.world.getGameTime();
        Bed best=null;double cost=128*128;
        for(var b:gaps){
            if(b.site!=site||(seeds&1<<seed(b.crop))==0||b.retry>now||
                    b.until>now&&b.assigned!=null&&!b.assigned.equals(worker.getUUID()))continue;
            double d=b.at.distToCenterSqr(worker.position());
            if(d<cost&&vacant(f,b)&&!f.watch.court.response.unsafe(b.at)){best=b;cost=d;}
        }
        if(best!=null){best.assigned=worker.getUUID();best.until=now+120;}
        return best;
    }
    Bed assign(Frontier f,int site,int job,Mob v){
        var region=plots.get(site);
        if(region==null)return null;
        long now=f.world.getGameTime();
        Bed best=null;
        double score=Double.MAX_VALUE;
        for(var b:region){
            if(b.ripe<0||b.retry>now||b.until>now&&b.assigned!=null&&!v.getUUID().equals(b.assigned)||
                    (job==WOOD?b.crop!=WOOD:job==ROCK?b.crop!=ROCK:b.crop<=ROCK))continue;
            if(Math.abs(b.at.getY()-v.getY())>8)continue;
            double d=b.at.distToCenterSqr(v.position());
            if(d>128*128)continue;
            // The cost saturates, so an old row can outrank a closer new one.
            double rank=Math.sqrt(d)-Math.min(120,(now-b.ripe)/120.0)+(b.crop==WHEAT?-8:0);
            if(rank>=score||!Watch.loaded(f.world,b.at,1))continue;
            if(!available(f,b)){b.ripe=-1;continue;}
            best=b;score=rank;
        }
        if(best!=null){best.assigned=v.getUUID();best.until=now+120;}
        return best;
    }
    void release(Bed b,long retry){
        b.assigned=null;b.until=0;b.retry=retry;
    }
    /** No drop is published until the authorised server-side block change
     * has succeeded. Unknown / tagged drops leave as ordinary world items. */
    boolean harvest(Frontier f,Bed b,Mob v,int[] cargo){
        var w=f.world;var p=b.at;
        if(!Provision.arrived(w,v,p)||!available(f,b)||f.ledger.claims.at(w,p)||
                b.assigned!=null&&!v.getUUID().equals(b.assigned)||cargo[b.crop]>48)return false;
        if(!Harvest.mayProduce(f,b.site)||Harvest.room(f,b.site,b.crop)<1)return false;
        int already=cargo[b.crop];
        var old=w.getBlockState(p);
        boolean allowed=ForgeEventFactory.getMobGriefingEvent(w,v)&&old.canEntityDestroy(w,p,v)&&
            ForgeEventFactory.onEntityDestroyBlock(v,p,old);
        if(seed(b.crop)!=0)f.ledger.harvest.land.permission(p,allowed);
        if(!allowed||w.getBlockState(p)!=old)return false;
        var tool=b.crop==ROCK?Items.IRON_PICKAXE:b.crop==WOOD?Items.IRON_AXE:Items.STONE_HOE;
        var drops=new ArrayList<ItemStack>();
        if(b.crop==ROCK){
            // Stone is dressed at this finite, surveyed face. Do not open
            // the shaft lining onto a cave, or rebuild the display wall.
            f.ledger.harvest.quarried.merge(p.toShortString(),1,Integer::sum);
            drops.add(new ItemStack(Items.COBBLESTONE));
        }else{
            var next=Blocks.AIR.defaultBlockState();
            if(b.crop==BERRY){
                next=old.setValue(SweetBerryBushBlock.AGE,1);
                drops.add(new ItemStack(Items.SWEET_BERRIES,2+w.random.nextInt(2)));
            }else drops.addAll(Block.getDrops(old,w,p,null,v,new ItemStack(tool)));
            if(drops.isEmpty()||b.crop==WOOD&&drops.stream().filter(s->kind(s,b.crop)==WOOD).mapToInt(ItemStack::getCount).sum()>Harvest.room(f,b.site,WOOD)||
                w.getBlockState(p)!=old||!w.setBlock(p,next,3))return false;
            if(seed(b.crop)!=0){
                f.ledger.harvest.empty.put(p.toShortString(),b.crop);
                f.ledger.harvest.land.changed(f,p,b.crop,-1);
            }
        }
        for(var stack:drops){
            int kind=kind(stack,b.crop);
            if(kind==0||stack.getCount()>64-cargo[kind])Block.popResource(w,p,stack);
            else cargo[kind]+=stack.getCount();
        }
        if(b.crop==WOOD||b.crop==ROCK)Harvest.produced(f,b.site,b.crop,cargo[b.crop]-already);
        b.ripe=-1;
        release(b,w.getGameTime()+20);
        v.swing(InteractionHand.MAIN_HAND);
        w.levelEvent(2001,p,Block.getId(old));
        f.ledger.setDirty();
        return true;
    }
    private static int kind(ItemStack stack,int crop){
        int kind=Granary.kind(stack);
        return kind==0&&crop==WOOD&&stack.is(Items.SPRUCE_LOG)&&!stack.hasTag()?WOOD:kind;
    }
    static boolean plant(Frontier f,Mob worker,BlockPos pos,int[] carried){
        var w=f.world;
        int kind=f.ledger.harvest.empty.getOrDefault(pos.toShortString(),0);
        int seed=seed(kind);
        if(seed==0||carried[seed]<=0||!Provision.arrived(w,worker,pos)||!w.isEmptyBlock(pos)||
            !w.getBlockState(pos.below()).is(Blocks.FARMLAND)||f.ledger.claims.at(w,pos)||
            !ForgeEventFactory.getMobGriefingEvent(w,worker))return false;
        var state=crop(kind).defaultBlockState();
        if(!state.canSurvive(w,pos))return false;
        var before=BlockSnapshot.create(w.dimension(),w,pos);
        if(!w.setBlock(pos,state,3))return false;
        if(ForgeEventFactory.onBlockPlace(worker,before,Direction.UP)||w.getBlockState(pos)!=state){
            if(w.getBlockState(pos)==state)before.restore(true,false);
            f.ledger.harvest.land.permission(pos,false);
            return false;
        }
        f.ledger.harvest.empty.remove(pos.toShortString());
        f.ledger.harvest.land.permission(pos,true);
        f.ledger.harvest.land.changed(f,pos,kind,0);
        carried[seed]--;
        worker.swing(InteractionHand.MAIN_HAND);f.ledger.setDirty();
        return true;
    }
}
