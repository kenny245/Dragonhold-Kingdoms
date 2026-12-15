package realm.kingdoms.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Synthetic single-player survival fixture, called only from ClientTickEvent.END.
 * No attacks are issued through the game mode, packets, commands, or a server API.
 * The only harvesting input is the actual attack key while looking at an eligible oak log.
 */
public class Gather {
    static final int GOAL=48, RANGE=80;
    enum Stage { SEEK, WALK, AIM, CUT, PICKUP, DONE }
    enum Way { EDGE, TRUNK, DROP }
    enum Tile { SOIL, OAK, LEAF, OTHER, UNSAFE, UNKNOWN }
    enum Verdict { OK, UNLOADED, NO_SOIL, NO_TRUNK, NO_CROWN, ARTIFICIAL, PROTECTED }
    record Area(int x,int z,int radius) {
        boolean inside(int a,int b) {
            return Math.abs((long)x-a)<=radius && Math.abs((long)z-b)<=radius;
        }
    }
    interface Sample { Tile at(int x,int y,int z); }
    static final class Tree {
        final BlockPos root;
        final int height;
        int removed, sides, visits;
        boolean entered;
        Tree(BlockPos root,int height) { this.root=root; this.height=height; }
        int offset() { return next(removed,height); }
        BlockPos nextLog() { return root.above(offset()); }
    }

    // Clear the eye-height log, then the stump. The player can stand under
    // the rest of a short, straight trunk to reach it without breaking foliage.
    static int next(int mask,int height) {
        if((mask&2)==0) return 1;
        if((mask&1)==0) return 0;
        for(int y=2;y<height;y++) if((mask&(1<<y))==0) return y;
        return -1;
    }

    /** Match a grounded, short oak with a living crown and no worked blocks nearby.
     * Only the exact preselected column can become an attack target.
     */
    static Verdict verify(Sample s,int height,int removed) {
        if(height<4 || height>6 || s.at(0,-1,0)!=Tile.SOIL) return Verdict.NO_SOIL;
        for(int i=0;i<height;i++) {
            if((removed&(1<<i))==0 && s.at(0,i,0)!=Tile.OAK) return Verdict.NO_TRUNK;
        }
        if(s.at(0,height,0)!=Tile.LEAF) return Verdict.NO_CROWN;
        int crown=0;
        for(int a=-2;a<=2;a++) for(int b=-2;b<=2;b++)
            for(int j=height-2;j<=height+1;j++) if(s.at(a,j,b)==Tile.LEAF) crown++;
        if(crown<16) return Verdict.NO_CROWN;
        for(int x=-5;x<=5;x++) for(int z=-5;z<=5;z++) for(int y=-1;y<=height+2;y++) {
            Tile block=s.at(x,y,z);
            if(block==Tile.UNKNOWN) return Verdict.UNLOADED;
            if(block==Tile.UNSAFE) return Verdict.ARTIFICIAL;
        }
        return Verdict.OK;
    }

    static boolean oak(BlockState s) {
        return s.is(Blocks.OAK_LOG) && s.getValue(RotatedPillarBlock.AXIS)==Direction.Axis.Y;
    }
    static Tile classify(BlockState s) {
        if(s==null) return Tile.UNKNOWN;
        if(s.isAir()) return Tile.OTHER;
        if(s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.ROOTED_DIRT)
            || s.is(Blocks.PODZOL) || s.is(Blocks.COARSE_DIRT)) return Tile.SOIL;
        if(oak(s)) return Tile.OAK;
        if(s.is(BlockTags.LEAVES)) {
            if(!s.hasProperty(LeavesBlock.PERSISTENT) || s.getValue(LeavesBlock.PERSISTENT))
                return Tile.UNSAFE;
            return s.is(Blocks.OAK_LEAVES) ? Tile.LEAF:Tile.OTHER;
        }
        if((s.is(Blocks.BIRCH_LOG) || s.is(Blocks.SPRUCE_LOG) || s.is(Blocks.DARK_OAK_LOG))
                && s.getValue(RotatedPillarBlock.AXIS)==Direction.Axis.Y) return Tile.OTHER;
        if(s.is(Blocks.GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN)
            || s.is(Blocks.LARGE_FERN) || s.is(BlockTags.FLOWERS) || s.is(Blocks.SEAGRASS)
            || s.is(Blocks.TALL_SEAGRASS) || s.is(Blocks.WATER) || s.is(Blocks.CLAY)
            || s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SAND)
            || s.is(Blocks.GRAVEL) || s.is(Blocks.DIORITE) || s.is(Blocks.GRANITE)
            || s.is(Blocks.ANDESITE) || s.is(Blocks.STONE) || s.is(Blocks.MOSS_BLOCK)
            || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM)
            || s.is(Blocks.OAK_SAPLING) || s.is(Blocks.BIRCH_SAPLING)
            || s.is(Blocks.VINE) || s.is(Blocks.SUGAR_CANE)) return Tile.OTHER;
        // Includes planks, paths, furnishings, horizontal beams, persistent leaves,
        // bee nests, player equipment, hazards and unrecognised mod blocks.
        return Tile.UNSAFE;
    }

    private final Path log;
    private final SurvivalWalk walk;
    private final Predicate<BlockPos> permitted;
    private final List<Area> excluded=new ArrayList<>();
    private final Map<Long,Integer> cooldown=new HashMap<>();
    private final int[] rejected=new int[Verdict.values().length];
    private Stage stage=Stage.SEEK;
    private String detail="not started";
    private boolean success, held, swimming;
    private int tick,started,lastGain,logs,prior=-1,lastRecord,waterTicks;
    private int ring,offset,failed,occluded,attempts,waiting,heldTicks,stable;
    private long startNanos;
    private Tree tree;
    private Way way;
    private BlockPos origin,standAt,expected;
    private Vec3 aim;
    private ClientLevel level;
    private LocalPlayer player;

    public Gather(Path log) { this(log, pos -> true); }

    public Gather(Path log,Predicate<BlockPos> allowed) {
        this.log=log.toAbsolutePath();
        this.permitted=java.util.Objects.requireNonNull(allowed);
        this.walk=new SurvivalWalk(this.log.resolveSibling(this.log.getFileName()+".walk.csv"));
        try {
            Files.createDirectories(this.log.getParent());
            if(!Files.exists(this.log) || Files.size(this.log)==0)
                Files.writeString(this.log,"event,tick,wall_ms,x,y,z,logs,root_x,root_y,root_z,reason\n",
                                     StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch(IOException e) { throw new UncheckedIOException(e); }
        startNanos=System.nanoTime();
    }
    public Gather exclude(BlockPos center,int radius) {
        if(radius<0 || radius>1000000) throw new IllegalArgumentException("invalid reserve radius");
        excluded.add(new Area(center.getX(),center.getZ(),radius+6));
        return this;
    }
    public boolean success() { return success; }
    public String status() { return stage+" "+logs+"/"+GOAL+" oak_log "+detail; }
    private boolean allowed(BlockPos pos) {
        for(Area site:excluded) if(site.inside(pos.getX(),pos.getZ())) return false;
        return permitted.test(pos);
    }
    private void event(String name,String why) {
        detail=why;
        String line=String.format(Locale.ROOT,"%s,%d,%d,%.3f,%.3f,%.3f,%d,%s,\"%s\"%n",
            name,tick,(System.nanoTime()-startNanos)/1000000L,
            player==null?0:player.getX(),player==null?0:player.getY(),player==null?0:player.getZ(),logs,
            tree==null?",,":tree.root.getX()+","+tree.root.getY()+","+tree.root.getZ(),
            why.replace('"','\'').replace('\n',' ').replace('\r',' '));
        try { Files.writeString(log,line,StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
        catch(IOException e) { throw new UncheckedIOException(e); }
        lastRecord=tick;
    }

    private LevelChunk loaded(int x,int z) {
        return level.getChunkSource().getChunk(x>>4,z>>4,ChunkStatus.FULL,false);
    }
    private BlockState read(BlockPos pos) {
        LevelChunk chunk=loaded(pos.getX(),pos.getZ());
        return chunk==null || level.isOutsideBuildHeight(pos) ? null:chunk.getBlockState(pos);
    }
    private Verdict checkTree(Tree t) {
        for(int dy=0;dy<t.height;dy++) if(!allowed(t.root.above(dy))) return Verdict.PROTECTED;
        BlockState top=read(t.root.above(t.height));
        if(classify(top)!=Tile.LEAF || top.getValue(LeavesBlock.DISTANCE)!=1) return Verdict.NO_CROWN;
        return verify((dx,dy,dz)->classify(read(t.root.offset(dx,dy,dz))),t.height,t.removed);
    }

    private Tree probe(int x,int z) {
        if(cooldown.getOrDefault(SurvivalWalk.key(x,z),0)>tick) return null;
        LevelChunk c=loaded(x,z);
        if(c==null || !c.hasPrimedHeightmap(Heightmap.Types.MOTION_BLOCKING)) {
            rejected[Verdict.UNLOADED.ordinal()]++;
            return null;
        }
        int y=c.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z);
        if(Math.abs(y-player.getY())>36) return null;
        BlockPos pos=new BlockPos(x,y,z);
        for(int i=0;i<12;i++,pos=pos.below()) {
            BlockState b=c.getBlockState(pos);
            if(oak(b)) {
                int height=1;
                while(height<7 && oak(c.getBlockState(pos.below()))) { pos=pos.below(); height++; }
                if(height<4 || height>6) return null;
                Tree candidate=new Tree(pos,height);
                Verdict v=checkTree(candidate);
                rejected[v.ordinal()]++;
                if(v==Verdict.OK) return candidate;
                return null;
            }
            if(!b.isAir() && !b.is(BlockTags.LEAVES) && !b.is(Blocks.SNOW)) return null;
        }
        return null;
    }

    static int[] ringPoint(int r,int i) {
        if(r==0) return new int[]{0,0};
        int u=i%(r*2)-r;
        return switch(i/(2*r)) {
            case 0 -> new int[]{u,-r};
            case 1 -> new int[]{r,u};
            case 2 -> new int[]{-u,r};
            default -> new int[]{-r,-u};
        };
    }

    private void releaseAttack(Minecraft mc) {
        if(held) mc.options.keyAttack.setDown(false);
        held=false; heldTicks=0;
    }
    private void release(Minecraft mc) {
        releaseAttack(mc);
        walk.stop(mc);
        if(swimming) { mc.options.keyJump.setDown(false); swimming=false; }
    }
    private void finish(Minecraft mc,boolean ok,String why) {
        release(mc); stage=Stage.DONE; success=ok;
        event(ok?"COMPLETE":"STOP",why);
    }
    public void stop(Minecraft mc) {
        if(stage!=Stage.DONE) finish(mc,false,"stopped by caller");
    }

    private void restart(Minecraft mc,String why) {
        release(mc);
        if(tree!=null) cooldown.put(SurvivalWalk.key(tree.root.getX(),tree.root.getZ()),tick+1800);
        event("NEXT",why);
        stage=Stage.SEEK; tree=null; origin=null; standAt=expected=null;
        ring=offset=attempts=waiting=stable=0;
    }
    private void move(Minecraft mc,BlockPos feet,Way why) {
        release(mc);
        standAt=feet; way=why; stage=Stage.WALK; started=tick;
        walk.start("oak_"+why+"_"+tick,feet,0,1);
        event("WALK",why+" "+feet.toShortString());
    }

    private void seek(Minecraft mc) {
        if(origin==null) {
            origin=player.blockPosition().immutable();
            cooldown.values().removeIf(expiry->expiry<=tick);
            java.util.Arrays.fill(rejected,0);
            event("SCAN","looking for oak within "+RANGE+" blocks");
        }
        long deadline=System.nanoTime()+2_500_000L;
        for(int j=0;j<256 && ring<=RANGE;j++) {
            int[] point=ringPoint(ring,offset++);
            if(offset>=(ring==0?1:ring*8)) { ring++; offset=0; }
            Tree found=probe(origin.getX()+point[0],origin.getZ()+point[1]);
            if(found!=null) {
                tree=found;
                event("TREE","natural crown and soil; height "+tree.height);
                approach(mc);
                return;
            }
            if(j%8==7 && System.nanoTime()>=deadline) return;
        }
        if(ring>RANGE) {
            StringBuilder note=new StringBuilder("no accessible natural oak within "+RANGE);
            for(Verdict v:Verdict.values()) {
                int n=rejected[v.ordinal()];
                if(n>0) note.append(' ').append(v).append('=').append(n);
            }
            note.append(" failed walks=").append(failed).append(" occlusions=").append(occluded);
            if(rejected[Verdict.UNLOADED.ordinal()]>0 && ++waiting<3) {
                origin=null; ring=offset=0;
                event("RESCAN",note.toString());
            } else finish(mc,false,note.toString());
        }
    }

    private boolean clearRay(Vec3 eye, Vec3 point, BlockPos logPos) {
        HitResult ray=level.clip(new ClipContext(eye,point,ClipContext.Block.OUTLINE,
                                                 ClipContext.Fluid.NONE,player));
        return hits(ray,logPos);
    }
    private static boolean hits(HitResult result,BlockPos logPos) {
        return result instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK
                && h.getBlockPos().equals(logPos);
    }
    private void approach(Minecraft mc) {
        if(++tree.visits>5 || tree.offset()<0) {
            pickup(mc,"approach limit or cleared trunk");
            return;
        }
        BlockPos root=tree.root;
        SurvivalWalk.Ground g=new SurvivalWalk.Ground(level);
        BlockPos target=tree.nextLog();
        int chosen=-1;
        BlockPos feet=null;
        double best=Double.POSITIVE_INFINITY;
        for(int i=0;i<16;i++) {
            if((tree.sides&(1<<i))!=0) continue;
            int dx=SurvivalWalk.DX[i%8]*(i<8?1:2);
            int dz=SurvivalWalk.DZ[i%8]*(i<8?1:2);
            SurvivalWalk.Point a=SurvivalWalk.stand(g,root.getX()+dx,root.getZ()+dz,root.getY()*16,false);
            if(a==null || a.wet() || Math.abs(a.height()-root.getY())>1) continue;
            BlockPos pos=new BlockPos(a.x(),Math.round((float)a.height()),a.z());
            if(!allowed(pos)) continue;
            Vec3 eye=new Vec3(a.x()+.5,a.height()+1.62,a.z()+.5);
            Vec3 centre=Vec3.atCenterOf(target);
            if(eye.distanceTo(centre)>4.45 || !clearRay(eye,centre,target)) continue;
            double score=a.range(player.getX(),player.getZ())+Math.abs(a.height()-root.getY())*2
                        +(i>=8?4:0)+(i%8>=4?.7:0);
            if(score<best) { best=score; chosen=i; feet=pos; }
        }
        if(chosen<0) {
            occluded++;
            pickup(mc,"no dry, visible approach");
            return;
        }
        tree.sides|=1<<chosen;
        move(mc,feet,Way.EDGE);
    }

    private void walking(Minecraft mc) {
        if(!allowed(tree.root) || !allowed(standAt)) {
            restart(mc,"entered forbidden plot");
            return;
        }
        SurvivalWalk.State result=walk.tick(mc);
        if(result==SurvivalWalk.State.ARRIVED) {
            if(way==Way.DROP) {
                stage=Stage.PICKUP;
                started=tick;
            } else {
                if(way==Way.TRUNK) tree.entered=true;
                aimNext(mc);
            }
        } else if(result!=SurvivalWalk.State.WALKING || walk.ticks()>(way==Way.EDGE?750:100)) {
            String why=result==SurvivalWalk.State.BLOCKED?walk.reason():"local approach timed out";
            failed++;
            release(mc);
            event("WALK_FAILED",why);
            if(way==Way.DROP) restart(mc,"could not reach loose logs");
            else if(tree.visits<3) approach(mc);
            else pickup(mc,"unreachable trunk");
        }
    }

    private void aimNext(Minecraft mc) {
        releaseAttack(mc);
        if(tree.offset()<0) { pickup(mc,"trunk cleared"); return; }
        Verdict v=checkTree(tree);
        if(v!=Verdict.OK) { restart(mc,"tree changed "+v); return; }
        if(!tree.entered && (tree.removed&3)==3) {
            // Stand on the original soil. The headroom comes only from our two verified cuts.
            BlockState base=read(tree.root), above=read(tree.root.above());
            if(base!=null && above!=null && base.isAir() && above.isAir()) {
                move(mc,tree.root,Way.TRUNK);
                return;
            }
        }
        expected=tree.nextLog(); aim=null; stable=0; started=tick; stage=Stage.AIM;
        event("AIM",expected.toShortString());
    }

    private Vec3 visiblePoint(Minecraft mc) {
        Vec3 eye=player.getEyePosition(), center=Vec3.atCenterOf(expected);
        for(double dy:new double[]{0,-.32,.32}) {
            Vec3 point=center.add(0,dy,0);
            if(eye.distanceTo(point)<mc.gameMode.getPickRange()-.05 && clearRay(eye,point,expected))
                return point;
        }
        return null;
    }
    private void aim(Minecraft mc) {
        if(!player.isOnGround() || player.isInWater() || player.getDeltaMovement().horizontalDistanceSqr()>.003) {
            stable=0;
            if(tick-started>35) approach(mc);
            return;
        }
        if(tick-started<4) return;
        if(aim==null) aim=visiblePoint(mc);
        if(aim==null || tick-started>55) {
            occluded++;
            event("OCCLUDED","try another face "+expected.toShortString());
            approach(mc);
            return;
        }
        Vec3 to=aim.subtract(player.getEyePosition());
        double horiz=Math.hypot(to.x,to.z);
        float yaw=horiz<.005?player.getYRot():(float)Math.toDegrees(Math.atan2(-to.x,to.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(to.y,horiz));
        float dy=Mth.wrapDegrees(yaw-player.getYRot()), dp=pitch-player.getXRot();
        if(Math.abs(dy)>.5 || Math.abs(dp)>.5) {
            player.turn(Mth.clamp(dy,-45,45)/.15,Mth.clamp(dp,-30,30)/.15);
            stable=0;
            return;
        }
        if(onTarget(mc)) {
            if(++stable>=2) {
                if(checkTree(tree)!=Verdict.OK) { restart(mc,"plot changed before cut"); return; }
                stage=Stage.CUT; started=tick;
                event("HOLD","crosshair on oak "+expected.toShortString());
                cut(mc);
            }
        } else stable=0;
    }

    private boolean onTarget(Minecraft mc) {
        if(!allowed(expected) || !player.isOnGround() || player.isInWater() ||
           player.getDeltaMovement().horizontalDistanceSqr()>.003) return false;
        BlockState state=read(expected);
        return state!=null && oak(state) && hits(mc.hitResult,expected)
            && hits(player.pick(mc.gameMode.getPickRange(),1,false),expected);
    }

    private void cut(Minecraft mc) {
        BlockState current=read(expected);
        if(current==null || !allowed(expected)) {
            restart(mc,"chunk unloaded or protection changed");
        } else if(current.isAir() && held) {
            releaseAttack(mc);
            tree.removed |= 1<<tree.offset();
            event("CUT","client block removed, inventory remains authoritative");
            aimNext(mc);
        } else if(!oak(current)) {
            restart(mc,"block changed without our cut");
        } else if(!onTarget(mc)) {
            releaseAttack(mc);
            if(++occluded>40 && tick-lastGain>1200) finish(mc,false,"lost focus or persistent obstruction");
            else aimNext(mc);
        } else if(heldTicks>=140) {
            releaseAttack(mc);
            failed++;
            pickup(mc,"no break after 140 attack ticks");
        } else if(heldTicks%20==0 && checkTree(tree)!=Verdict.OK) {
            restart(mc,"natural-tree checks changed");
        } else {
            mc.options.keyAttack.setDown(true);
            held=true;
            heldTicks++;
        }
    }

    private static boolean plainLog(ItemStack stack) { return stack.is(Items.OAK_LOG) && !stack.hasTag(); }
    private int count() {
        int result=0;
        for(ItemStack stack:player.getInventory().items) if(plainLog(stack)) result+=stack.getCount();
        return result;
    }
    private void pickup(Minecraft mc,String cause) {
        release(mc);
        if(tree.removed==0) { restart(mc,cause); return; }
        event("COLLECT",cause);
        started=tick; stage=Stage.PICKUP;
    }
    private void collect(Minecraft mc) {
        if(tick-started<14) return; // allow vanilla item spawn and pickup delay
        BlockPos base=tree.root;
        ItemEntity best=null;
        double nearest=Double.POSITIVE_INFINITY;
        for(ItemEntity item:level.getEntitiesOfClass(ItemEntity.class,
                new AABB(base).inflate(3.75,tree.height+1,3.75))) {
            if(!item.isAlive() || !plainLog(item.getItem()) || !allowed(item.blockPosition())) continue;
            double gap=player.distanceToSqr(item);
            if(gap<nearest) { best=item; nearest=gap; }
        }
        if(best==null && tick-started<22) return;
        if(best==null || attempts>=3 || tick-started>75) {
            restart(mc,best==null?"no loose oak left in reach":"drop remained obstructed");
            return;
        }
        if(Math.abs(best.getY()-base.getY())>1.85) return; // a falling item or a high canopy
        BlockPos b=best.blockPosition();
        SurvivalWalk.Point foot=SurvivalWalk.stand(new SurvivalWalk.Ground(level),
            b.getX(),b.getZ(),(int)Math.round(best.getY()*16),false);
        if(foot==null || foot.wet() || Math.abs(foot.height()-base.getY())>1) return;
        if(nearest<.6) return; // normal pickup will resolve without synthetic inventory calls
        attempts++;
        move(mc,new BlockPos(foot.x(),Math.round((float)foot.height()),foot.z()),Way.DROP);
    }

    /** True means terminal. Check success() and status() before starting the next leg.
     * Recreate the fixture after stop/reload. Existing plain logs are counted on every tick.
     */
    public boolean tick(Minecraft mc) {
        if(stage==Stage.DONE) return true;
        try {
            update(mc);
        } catch(RuntimeException ex) {
            release(mc);
            stage=Stage.DONE; success=false; detail=ex.toString();
            throw ex;
        }
        return stage==Stage.DONE;
    }
    private void update(Minecraft mc) {
        if(mc.level==null || mc.player==null || mc.gameMode==null || !mc.hasSingleplayerServer()) {
            finish(mc,false,"requires loaded isolated single-player world"); return;
        }
        if(level!=null && (mc.level!=level || mc.player!=player)) {
            finish(mc,false,"level or player changed, restart fixture"); return;
        }
        level=mc.level; player=mc.player;
        if(!player.isAlive() || player.isCreative() || player.isSpectator() || player.isPassenger()
             || player.getAbilities().flying || mc.getCameraEntity()!=player) {
            finish(mc,false,"requires living survival player in control"); return;
        }
        if(mc.screen!=null || mc.getOverlay()!=null || mc.isPaused() || player.isUsingItem()) {
            if(stage==Stage.WALK) { walk.stop(mc); stage=Stage.SEEK; origin=null; tree=null; ring=offset=0; }
            release(mc);
            if(stage==Stage.CUT) { stage=Stage.AIM; started=tick; stable=0; aim=null; }
            detail="paused by UI";
            return;
        }
        tick++;
        logs=count();
        if(logs!=prior) {
            if(logs>prior) lastGain=tick;
            event(prior<0?"START":"INVENTORY","untagged oak_log "+logs);
            prior=logs;
        }
        if(logs>=GOAL) { finish(mc,true,"48 ordinary oak_log present"); return; }
        if(logs==0 && player.getInventory().getFreeSlot()<0) {
            finish(mc,false,"no free inventory slot"); return;
        }
        if(player.isOnFire() || player.isInLava()) { finish(mc,false,"unsafe position"); return; }
        if(tick-lastGain>3200 || tick>30000) {
            finish(mc,false,"no pickup progress or time limit: "+detail); return;
        }
        if((stage==Stage.CUT || stage==Stage.AIM) && !mc.mouseHandler.isMouseGrabbed()) {
            finish(mc,false,"vanilla attack requires a captured cursor"); return;
        }
        if(stage!=Stage.WALK && player.isInWater()) {
            releaseAttack(mc);
            if(!swimming) event("WATER","surfacing before gathering");
            swimming=true;
            mc.options.keyJump.setDown(true);
            if(++waterTicks>420 || player.getAirSupply()<40) {
                finish(mc,false,"no reachable dry shore"); return;
            }
            if(player.isUnderWater()) return;
            if(stage==Stage.AIM || stage==Stage.CUT) { approach(mc); return; }
        } else if(swimming) {
            mc.options.keyJump.setDown(false); swimming=false; waterTicks=0;
        }
        if(tick-lastRecord>=100) event("SAMPLE",stage+" "+(stage==Stage.WALK?walk.reason():detail));
        switch(stage) {
            case SEEK -> seek(mc);
            case WALK -> walking(mc);
            case AIM -> aim(mc);
            case CUT -> cut(mc);
            case PICKUP -> collect(mc);
            case DONE -> {}
        }
    }
}
