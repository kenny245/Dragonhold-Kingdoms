package realm.kingdoms;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.*;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.*;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BiomeLoadingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import static net.minecraft.world.level.block.Blocks.*;

/** Runs only in decoration of new chunks. Buildings touch the central chunk.
 * The vanilla feature border may receive pruning in adjacent non-live protochunks.
 * No retrogen or load-time edits, including on an older Realm save. */
public final class TownFeature extends Feature<NoneFeatureConfiguration> {
    public static final DeferredRegister<Feature<?>> REG=DeferredRegister.create(ForgeRegistries.FEATURES,Kingdoms.ID);
    private static final RegistryObject<TownFeature> TOWN=REG.register("marches",TownFeature::new);
    private static Holder<PlacedFeature> feature;
    // The neighbour can finish in a later session. Keep the 256 successful
    // column bits with the unfinished chunk, never with a playable chunk.
    private static final String EDGE="DragonholdConstruction";
    private static final int MAX_BUILT_CHUNKS=4096;
    private record BuiltEntry(WeakReference<ProtoChunk> owner,long[] words){}
    private static final ConcurrentHashMap<Long,BuiltEntry> builtColumns=new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<Long> builtOrder=new ConcurrentLinkedQueue<>();
    public TownFeature(){super(NoneFeatureConfiguration.CODEC);}
    static boolean canWrite(WorldGenLevel level,BlockPos pos){
        return !(level instanceof net.minecraft.server.level.WorldGenRegion region)||region.ensureCanWrite(pos);
    }
    static void recordBuilt(ProtoChunk chunk,long[] words){
        if(words==null||words.length==0||words.length>4)return;
        long key=chunk.getPos().toLong();
        var entry=new BuiltEntry(new WeakReference<>(chunk),Arrays.copyOf(words,words.length));
        if(builtColumns.put(key,entry)==null)builtOrder.add(key);
        int budget=64;
        while(builtColumns.size()>MAX_BUILT_CHUNKS&&budget-->0){
            Long oldest=builtOrder.poll();
            if(oldest==null)break;
            if(oldest==key){builtOrder.add(oldest);continue;}
            builtColumns.remove(oldest);
        }
    }
    static long[] builtSnapshot(ProtoChunk chunk){
        long key=chunk.getPos().toLong();
        var entry=builtColumns.get(key);
        if(entry==null)return null;
        ProtoChunk owner=entry.owner().get();
        if(owner==chunk)return entry.words();
        if(owner==null)builtColumns.remove(key,entry);
        return null;
    }
    static void dropBuilt(ProtoChunk chunk){
        long key=chunk.getPos().toLong();
        var entry=builtColumns.get(key);
        if(entry!=null){
            ProtoChunk owner=entry.owner().get();
            if(owner==chunk||owner==null)builtColumns.remove(key,entry);
        }
    }
    public static void listen(){
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,BiomeLoadingEvent.class,TownFeature::add);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,ChunkDataEvent.Save.class,e->{
            if(e.getChunk() instanceof ProtoChunk chunk&&!(chunk instanceof ImposterProtoChunk)){
                var built=builtSnapshot(chunk);
                if(built!=null)e.getData().putLongArray(EDGE,built.clone());
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,ChunkDataEvent.Load.class,e->{
            if(e.getChunk() instanceof ProtoChunk chunk&&!(chunk instanceof ImposterProtoChunk)&&e.getData().contains(EDGE)){
                var bits=e.getData().getLongArray(EDGE);
                if(bits.length>0&&bits.length<=4)recordBuilt(chunk,bits);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,ChunkEvent.Unload.class,e->{
            if(e.getChunk() instanceof ProtoChunk chunk&&!(chunk instanceof ImposterProtoChunk))dropBuilt(chunk);
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,WorldEvent.Unload.class,e->{
            if(e.getWorld() instanceof net.minecraft.server.level.ServerLevel sl&&sl.dimension()==Level.OVERWORLD){
                builtColumns.clear();builtOrder.clear();
            }
        });
    }
    private static synchronized void add(BiomeLoadingEvent e){
        if(!TOWN.isPresent())return;
        if(feature==null)feature=Holder.direct(new PlacedFeature(Holder.direct(new ConfiguredFeature<>(TOWN.get(),NoneFeatureConfiguration.INSTANCE)),List.of()));
        net.minecraft.world.level.biome.BiomeGenerationSettings.Builder builder=e.getGeneration();
        builder.addFeature(GenerationStep.Decoration.TOP_LAYER_MODIFICATION,feature);
    }
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c){
        WorldGenLevel region=c.level();
        if(!(region instanceof net.minecraft.server.level.WorldGenRegion gen)||region.getLevel().dimension()!=Level.OVERWORLD)return false;
        ChunkPos cp=gen.getCenter();
        var atlas=Site.chart(region.getLevel());
        Site p=atlas.atChunk(cp.x,cp.z);
        if(p==null){atlas.wild(cp.x,cp.z);return false;}
        var plan=Blueprint.forSite(p);
        int x0=cp.getMinBlockX(),z0=cp.getMinBlockZ();
        var built=new BitSet(256);
        for(int z=z0;z<z0+16;z++)for(int x=x0;x<x0+16;x++){
            int a=x-p.x(),b=z-p.z();
            var col=plan.column(p.dx(a,-b),-p.dz(a,-b));
            if(col!=null&&write(region,p,x,z,col,plan.palette)){
                built.set((z&15)*16+(x&15));
                if(p.house()>=8)Discovery.rest(region,p,x,z,FLAGS);
            }
        }
        if(!built.isEmpty()){
            // A carved hillside can lose the last block of a whole light
            // section. The original emitters still appear in ProtoChunk's
            // construction list and would be sent to a nonexistent light layer.
            if(gen.getChunk(cp.x,cp.z) instanceof ProtoChunk chunk&&!(chunk instanceof ImposterProtoChunk)){
                recordBuilt(chunk,built.toLongArray());
                if(p.districts()){
                    var emitters=((realm.kingdoms.mixin.GenerationLights)chunk).dragonkingdoms$getLights();
                    emitters.removeIf(at->chunk.getBlockState(at).isAir());
                }
            }
        }
        // An unbuilt parcel beside a street can itself be the source of a tree.
        if(!built.isEmpty()||p.districts())finishEdges(region,atlas,p,plan,cp);
        return !built.isEmpty();
    }
    // A later neighbour can grow a tree over a street or put an ore vein
    // through its stonework. Use only successful writes in new protochunks.
    private static void finishEdges(WorldGenLevel gen,Site.Atlas atlas,Site p,Blueprint plan,ChunkPos cp){
        var pos=new BlockPos.MutableBlockPos();
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
            if(i==0&&j==0)continue;
            int cx=cp.x+i,cz=cp.z+j;
            if(atlas.atChunk(cx,cz)!=p||!(gen.getChunk(cx,cz) instanceof ProtoChunk chunk)||
                    chunk instanceof ImposterProtoChunk)continue;
            var words=builtSnapshot(chunk);
            if(words==null)continue;
            var built=BitSet.valueOf(words);
            // Ore disks can reach the far half of a neighbouring chunk.
            // Visit only columns previously written by this same plan.
            int width=p.districts()?16:5;
            int minX=16*cx+(i<0?16-width:0),maxX=16*cx+(i>0?width-1:15);
            int minZ=16*cz+(j<0?16-width:0),maxZ=16*cz+(j>0?width-1:15);
            for(int index=built.nextSetBit(0);index>=0;index=built.nextSetBit(index+1)){
                int x=16*cx+(index&15),z=16*cz+(index>>4);
                if(x<minX||x>maxX||z<minZ||z>maxZ)continue;
                var col=plan.column(p.dx(x-p.x(),p.z()-z),-p.dz(x-p.x(),p.z()-z));
                if(col==null||col.margin!=0)continue;
                int top=Math.min(p.districts()?120:24,chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-p.y());
                int cursor=0;
                for(int y=col.heights[0];y<=top;y++){
                    pos.set(x,p.y()+y,z);
                    var s=chunk.getBlockState(pos);
                    if(cursor<col.heights.length&&col.heights[cursor]==y){
                        var placed=plan.palette[col.states[cursor++]];
                        if(p.districts()&&!s.is(placed.getBlock())&&placed.is(BlockTags.BASE_STONE_OVERWORLD)&&
                           !s.hasBlockEntity()&&Registry.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft")&&
                           s.getMaterial().isSolid()&&gen.ensureCanWrite(pos))gen.setBlock(pos.immutable(),placed,FLAGS);
                        continue;
                    }
                    if(s.isAir())continue;
                    if((s.getBlock() instanceof LeavesBlock&&!s.getValue(LeavesBlock.PERSISTENT)||
                       s.is(Blocks.GRASS)||s.is(Blocks.TALL_GRASS)||s.is(Blocks.FERN)||s.is(Blocks.LARGE_FERN)||
                       s.is(Blocks.SWEET_BERRY_BUSH)||s.is(BlockTags.LOGS)||s.is(Blocks.VINE)||
                       p.districts()&&(s.is(MOSSY_COBBLESTONE)||s.is(Blocks.POINTED_DRIPSTONE)))&&
                       (Registry.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft")||GroundCover.growth(s))&&!s.hasBlockEntity()
                       &&gen.ensureCanWrite(pos))gen.setBlock(pos.immutable(),AIR.defaultBlockState(),FLAGS);
                }
            }
        }
    }
    private static boolean plant(BlockState b){
        return b.is(BlockTags.LOGS)||b.is(BlockTags.LEAVES)||b.is(BlockTags.FLOWERS)||b.is(VINE)||b.is(Blocks.BAMBOO)||
            b.is(CACTUS)||b.is(MUSHROOM_STEM)||b.is(RED_MUSHROOM_BLOCK)||b.is(BROWN_MUSHROOM_BLOCK)||
            b.is(SNOW)||b.is(SUGAR_CANE)||b.isAir()||!b.getMaterial().isSolid()||!b.getFluidState().isEmpty()||GroundCover.growth(b);
    }
    private static boolean reserved(BlockState s){
        if(s.isAir())return false;
        if(s.hasBlockEntity())return true;
        var id=Registry.BLOCK.getKey(s.getBlock());
        if(id.getNamespace().equals("minecraft")||GroundCover.mineral(s)||GroundCover.growth(s))return false;
        // Wild lilies are surface vegetation. Treat them like vanilla flowers, not
        // like a roost: one flower should not cut a hole through a tower or doorway.
        if(id.getNamespace().equals("iceandfire")&&switch(id.getPath()){
            case "fire_lily","frost_lily","lightning_lily" -> true;
            default -> false;
        })return false;
        return true;
    }
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    private boolean write(WorldGenLevel level,Site p,int x,int z,Blueprint.Column col,BlockState[] palette){
        // The WG heightmap can pre-date vegetation. Read the live surface as well.
        int top=Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z),level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z))-1;
        int surface=top;
        var work=new BlockPos.MutableBlockPos(x,top,z);
        if(!canWrite(level,work))return false;
        while(surface>level.getMinBuildHeight()+1&&surface>p.y()-50&&plant(level.getBlockState(work.setY(surface))))surface--;
        double factor=col.margin*.01;
        int baseY=p.y()+col.heights[0];
        int y=baseY+(int)Math.round((surface-baseY)*factor);
        // The blend can sit below a neighbouring river. Three rows of the
        // eight-percent apron form the low bank before natural water resumes.
        if(p.districts()&&col.margin>0&&col.margin<=24){
            y=Math.max(y,Math.min(level.getSeaLevel()-1,baseY+col.margin/8));
        }
        int datum=y-col.heights[0];
        int begin=Math.min(surface,y);
        int roof=datum+col.heights[col.heights.length-1];
        if(y<=level.getMinBuildHeight()+2||roof>=level.getMaxBuildHeight()||
            (!p.districts()&&(y+54>=level.getMaxBuildHeight()||top>y+65)))return false;
        // Do not carve through foreign nests, treasure chests or mod machines.
        for(int check=y;check<=top;check++){
            var state=level.getBlockState(work.setY(check));
            // This is a first-decoration column, never a visited chunk. An isolated
            // natural lava spring must leave with the hillside. Retaining one column
            // while excavating all of its neighbours releases it into the street.
            if(reserved(state))return false;
        }
        BlockState base=palette[col.states[0]];
        boolean inland=p.districts()&&p.type()==0&&p.variant()==2;
        boolean sand=p.house()==9||!inland&&(p.house()==5||p.house()==6);
        if(col.margin>0){
            if(surface==y&&col.margin>65)return false;
            if(surface<62&&y<63&&col.margin>30)return false;
            if(col.margin>40)base=(sand?SAND:GRASS_BLOCK).defaultBlockState();
        }
        // Fill down to the first solid face. A retaining band avoids floating houses above shallow ravines.
        int bottom=Math.max(level.getMinBuildHeight()+1,Math.min(begin,y-3));
        for(int h=bottom;h<y;h++){
            work.setY(h);
            var old=level.getBlockState(work);
            if(reserved(old))continue;
            if(h<surface&&h<y-1&&old.getMaterial().isSolid())continue;
            var fill=(sand?SANDSTONE:p.house()==7?DEEPSLATE:h<y-4?STONE:DIRT).defaultBlockState();
            if(h==p.y()-1&&x==p.x()&&z==p.z())fill=CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
            if(old!=fill&&canWrite(level,work))level.setBlock(work.immutable(),fill,FLAGS);
        }
        int cursor=0,last=Math.max(top,roof);
        for(int h=y;h<=last;h++){
            boolean explicit=cursor<col.heights.length&&h-datum==col.heights[cursor];
            BlockState state=explicit?(cursor==0?base:palette[col.states[cursor]]):AIR.defaultBlockState();
            if(explicit)cursor++;
            work.setY(h);
            if(level.getBlockState(work)==state)continue;
            BlockPos at=work.immutable();
            if(!canWrite(level,at))continue;
            level.setBlock(at,state,FLAGS);
            if(state.hasBlockEntity())details(level,p,at);
        }
        return true;
    }
    private void details(WorldGenLevel level,Site p,BlockPos at){
        BlockEntity entity=level.getBlockEntity(at);
        if(entity instanceof BannerBlockEntity banner){
            banner.load(Devices.heraldry(p.house()));
        }else if(entity instanceof SignBlockEntity sign){
            String[] lines={"◆",p.label(),Crown.of(p.house()).name(),"━  "+Crown.of(p.house()).badge()+"  ━"};
            for(int i=0;i<4;i++)sign.setMessage(i,new TextComponent(lines[i]));
        }else if(entity instanceof ChestBlockEntity chest){
            if(p.districts()){Discovery.city(chest,p,level.getSeed());return;}
            if(p.variant()!=0&&p.house()==Crown.CHAPEL){
                Discovery.assign(chest,level.getSeed(),p.house(),"1/"+p.key()+"/abbey/"+at.asLong(),"local");return;
            }
            var loot=p.type()==2?BuiltInLootTables.VILLAGE_ARMORER:p.house()==8?BuiltInLootTables.VILLAGE_TEMPLE:
                p.house()==5?BuiltInLootTables.VILLAGE_FISHER:BuiltInLootTables.VILLAGE_PLAINS_HOUSE;
            chest.setLootTable(loot,level.getSeed()^at.asLong());
        }
    }
}
