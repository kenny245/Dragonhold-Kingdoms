package realm.kingdoms.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Client test fixture. Invoke tick from ClientTickEvent.END, outside screens.
 * Movement exclusively uses vanilla forward/sprint/jump keys and relative camera turns.
 * No player position, velocity, terrain, inventory, server chunks or packets are written.
 */
public final class SurvivalWalk {
    public enum State { IDLE, WALKING, ARRIVED, BLOCKED }

    // Feet are in sixteenths, including carpets, snow, farm paths and slabs.
    static final int AIR=0, WATER=-1, WALL=-2, UNKNOWN=-3, STAIR=17;
    static final int BODY=29, RISE=18, DROP=64;
    static final int[] DX={0,1,0,-1,1,1,-1,-1}, DZ={-1,0,1,0,-1,1,1,-1};

    interface Terrain {
        int cell(int x, int y, int z);
    }
    record Point(int x, int h, int z, boolean wet, boolean stair) {
        double height() { return h/16.0; }
        double range(double px,double pz) { return Math.hypot(x+.5-px,z+.5-pz); }
        long column() { return key(x,z); }
    }
    static long key(int x,int z) { return ((long)x << 32) ^ (z & 0xffffffffL); }

    /** Per search, never shared between worlds. ClientLevel.hasChunk is unconditional on 1.18.2. */
    static final class Ground implements Terrain {
        final ClientLevel level;
        final Map<Long,Integer> cells=new HashMap<>();
        final Map<Long,Boolean> chunks=new HashMap<>();
        Ground(ClientLevel level) { this.level=level; }
        boolean loaded(int x,int z) {
            int cx=x>>4, cz=z>>4;
            return chunks.computeIfAbsent(key(cx,cz),
                k -> level.getChunkSource().getChunk(cx,cz,ChunkStatus.FULL,false)!=null);
        }
        public int cell(int x,int y,int z) {
            long id=BlockPos.asLong(x,y,z);
            Integer cached=cells.get(id);
            if(cached!=null) return cached;
            int result=read(x,y,z);
            cells.put(id,result);
            return result;
        }
        int read(int x,int y,int z) {
            if(level.isOutsideBuildHeight(y)) return WALL;
            if(!loaded(x,z)) return UNKNOWN;
            BlockPos pos=new BlockPos(x,y,z);
            BlockState s=level.getBlockState(pos);
            if(s.isAir() || s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock&&!s.is(Blocks.IRON_DOOR)) return AIR;
            if(s.getFluidState().is(FluidTags.LAVA) || s.is(Blocks.MAGMA_BLOCK)
                    || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.CAMPFIRE)
                    || s.is(Blocks.SOUL_CAMPFIRE) || s.is(Blocks.CACTUS)
                    || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.SWEET_BERRY_BUSH)
                    || s.is(Blocks.COBWEB) || s.is(Blocks.BUBBLE_COLUMN)
                    || s.is(BlockTags.FENCES) || s.is(BlockTags.WALLS)
                    || s.is(BlockTags.DOORS) || s.getBlock() instanceof IronBarsBlock) return WALL;
            VoxelShape shape=s.getCollisionShape(level,pos);
            if(shape.isEmpty()) return s.getFluidState().is(FluidTags.WATER) ? WATER : AIR;
            if(s.is(BlockTags.STAIRS)) return STAIR;
            double h=shape.max(Direction.Axis.Y);
            if(h>1.001 || shape.min(Direction.Axis.Y)>.6) return WALL;
            // A narrow post or torch cannot serve as a landing.
            if(shape.max(Direction.Axis.X)-shape.min(Direction.Axis.X)<.49 ||
               shape.max(Direction.Axis.Z)-shape.min(Direction.Axis.Z)<.49) return WALL;
            return Math.max(1,(int)Math.round(h*16));
        }
    }

    /** One actual support surface with body and transition clearance. */
    static Point stand(Terrain g,int x,int z,int from,boolean swimming) {
        // A full block above the waterline can exceed a normal surface jump.
        // Plan a landing at water level instead of bouncing at a high bank.
        int max=from+(swimming?5:RISE);
        for(int y=max>>4;y>=((from-DROP)>>4)-1;y--) {
            int v=g.cell(x,y,z);
            if(v==UNKNOWN) return null;
            if(v==AIR || v==WALL) continue;
            int h=(y<<4)+(v==WATER || v==STAIR?16:v);
            if(h>max || h<from-DROP) continue;
            boolean ok=true;
            for(int i=y+1;i<=((Math.max(from,h)+BODY-1)>>4);i++) {
                if(g.cell(x,i,z)!=AIR) { ok=false; break; }
            }
            if(ok) return new Point(x,h,z,v==WATER,v==STAIR);
        }
        return null;
    }

    static boolean overhead(Terrain g,Point a,Point b) {
        if(b.h-a.h<=9 || b.stair || a.wet) return true;
        // A ceiling clips the apex. A three-block corridor still leaves
        // headroom to ascend one ordinary block.
        for(int y=(a.h+15)>>4;y<=((b.h+BODY-1)>>4);y++)
            if(g.cell(a.x,y,a.z)!=AIR) return false;
        return true;
    }

    record Visit(Point p,double cost,double rank,Visit previous,int order) {}

    /** Hold the side of a contour until a route gets past the obstruction.
     * Aiming toward the distant destination each time can send the player back
     * along the same cliff as soon as the goal starts getting farther away. */
    static final class Bypass {
        double fx,fz;
        int x,z,side;
        void start(Point a,int gx,int gz,int sign) {
            if(side!=0) return;
            double len=Math.max(1,Math.hypot(gx-a.x,gz-a.z));
            x=a.x; z=a.z; fx=(gx-x)/len; fz=(gz-z)/len; side=sign;
        }
        double ahead(double dx,double dz) { return fx*dx+fz*dz; }
        double along(double dx,double dz) { return side*(fz*dx-fx*dz); }
        void update(double px,double pz) {
            if(side!=0 && ahead(px-x,pz-z)>18) side=0;
        }
    }

    /** A bounded rolling path. Closed roads lead to a fresh contour search with a wider radius. */
    static final class Search {
        final Terrain g;
        final Point start;
        final int gx,gy,gz,radius,vertical,range,limit;
        final double initial;
        final Map<Long,Integer> avoided, recent;
        final int now, detour;
        final Bypass bypass;
        final PriorityQueue<Visit> open = new PriorityQueue<>(
            Comparator.comparingDouble(Visit::rank).thenComparingInt(Visit::order));
        final Map<Point,Double> costs = new HashMap<>();
        int expanded,serial;
        Visit best, flank, finish, retreat, bypassCandidate;
        double retreatRank=Double.MAX_VALUE, bypassRank=Double.MAX_VALUE;
        double bestRank=Double.MAX_VALUE, flankRank=Double.MAX_VALUE;
        boolean done;
        Search(Terrain g,Point start,int gx,int gy,int gz,int radius,int vertical,
               Map<Long,Integer> avoided,Map<Long,Integer> recent,int now,int detour,Bypass bypass) {
            this.g=g; this.start=start; this.gx=gx; this.gy=gy; this.gz=gz;
            this.radius=radius; this.vertical=vertical; this.avoided=avoided;
            this.recent=recent; this.now=now; this.bypass=bypass;
            if(detour!=0) bypass.start(start,gx,gz,detour);
            this.detour=bypass.side;
            initial=distance(start);
            range=this.detour==0?46:76;
            limit=this.detour==0?4800:12500;
            open.add(new Visit(start,0,initial,null,serial++));
            costs.put(start,0.0);
        }
        double distance(Point v) { return Math.hypot((double)gx-v.x,(double)gz-v.z); }
        double heightCost(Point v) {
            return Math.max(0,Math.abs(v.height()-gy)-vertical-.6);
        }
        boolean atGoal(Point v) { return distance(v)<=radius && heightCost(v)==0; }

        double penalty(Point v) {
            long k=v.column();
            int age=now-recent.getOrDefault(k,-100000);
            return (avoided.getOrDefault(k,0)>now ? 24:0)
                +(age<300 ? 3.5 : age<1500 ? 1.25:0);
        }
        void consider(Visit v) {
            Point n=v.p;
            double d=distance(n), off=Math.hypot(n.x-start.x,n.z-start.z);
            double h=heightCost(n);
            double score=d+.14*v.cost+Math.min(1,24.0/(d+1))*h+penalty(n);
            if(score<bestRank) { best=v; bestRank=score; }
            if(off>Math.min(range*.58,28)) {
                double ahead=bypass.ahead(n.x-start.x,n.z-start.z);
                double along=bypass.along(n.x-start.x,n.z-start.z);
                double s=detour==0 ? score-.27*off
                    : .17*v.cost-1.6*ahead-.78*along+penalty(n);
                if(s<flankRank) { flank=v; flankRank=s; }
                if(detour!=0) {
                    // In a concave bay, the local exit can be behind the player.
                    // Do not undo the last leg merely because its start was closer.
                    double exitProgress=bypass.ahead(n.x-bypass.x,n.z-bypass.z);
                    if(along>10 || exitProgress>18) {
                        double through=.11*v.cost-.42*ahead-1.25*along+penalty(n);
                        if(exitProgress>18) through=.07*v.cost+d-initial-.55*exitProgress-240;
                        if(through<bypassRank) { bypassRank=through; bypassCandidate=v; }
                    }
                    double back=.09*v.cost+ahead-1.8*along+penalty(n);
                    if(ahead<-8 && back<retreatRank) { retreatRank=back; retreat=v; }
                }
            }
        }
        void terminate() {
            done=true;
            if(finish==null) {
                double gain=best==null?-1:initial-distance(best.p);
                if(bypassCandidate!=null) finish=bypassCandidate;
                else if(retreat!=null) finish=retreat;
                else if(detour!=0 && flank!=null) finish=flank;
                else if(best!=null && (gain>=3 || (gain>.5 && initial<12))) finish=best;
                else if(flank!=null) finish=flank;
                else if(best!=null && gain>.01) finish=best;
            }
        }

        void advance(long budgetNanos) {
            long deadline=System.nanoTime()+budgetNanos;
            for(int n=0;n<480;n++) {
                if(n>0 && n%16==0 && System.nanoTime()>=deadline) return;
                if(expanded>=limit || open.isEmpty()) { terminate(); return; }
                Visit v=open.poll();
                Point a=v.p;
                if(v.cost>costs.get(a)) continue;
                expanded++;
                if(atGoal(a)) { finish=v; terminate(); return; }
                if(!a.equals(start)) consider(v);
                if(Math.hypot(a.x-start.x,a.z-start.z)>=range) {
                    if(detour==0 && initial-distance(a)>range*.65 && initial>range+4) {
                        finish=v; terminate(); return;
                    }
                    continue;
                }
                Point[] sides=new Point[4];
                for(int i=0;i<8;i++) {
                    int dx=DX[i], dz=DZ[i];
                    Point xSide=null,zSide=null;
                    if(i>=4) {
                        xSide=sides[dx>0?1:3]; zSide=sides[dz>0?2:0];
                        if(xSide==null || zSide==null) continue;
                    }
                    Point b=stand(g,a.x+dx,a.z+dz,a.h,a.wet);
                    if(b==null || !overhead(g,a,b)) continue;
                    if(i<4) sides[i]=b;
                    else if(Math.abs(xSide.h-b.h)>9 || Math.abs(zSide.h-b.h)>9
                          || Math.abs(a.h-b.h)>9) continue;
                    double increase=(i>=4?1.41421356:1)*(b.wet?1.48:1);
                    if(b.h>a.h+9 && !b.stair) increase+=.84;
                    if(a.h>b.h+15) increase+=.48;
                    if(a.h>b.h+32&&!b.wet)increase+=6;
                    if(a.h>b.h+48&&!b.wet)increase+=12;
                    if(a.wet!=b.wet) increase+=.55;
                    if(v.previous!=null && (a.x-v.previous.p.x!=dx || a.z-v.previous.p.z!=dz))
                        increase+=.13;
                    double cost=v.cost+increase+penalty(b);
                    if(cost+.00001>=costs.getOrDefault(b,Double.MAX_VALUE)) continue;
                    costs.put(b,cost);
                    double d=distance(b);
                    double rank=cost+1.25*d+Math.min(1,30/(d+1))*heightCost(b);
                    if(detour!=0 && initial>range*.6) {
                        double ahead=bypass.ahead(b.x-start.x,b.z-start.z);
                        double along=bypass.along(b.x-start.x,b.z-start.z);
                        rank=cost-1.18*ahead-.95*along;
                    }
                    open.add(new Visit(b,cost,rank,v,serial++));
                }
            }
        }
        List<Point> path() {
            ArrayDeque<Point> out=new ArrayDeque<>();
            for(Visit v=finish;v!=null && v.previous!=null;v=v.previous) out.addFirst(v.p);
            return List.copyOf(out);
        }
    }

    private final Path log;
    private State state=State.IDLE;
    private String leg="", reason="";
    private BlockPos goal;
    private int radius,vertical,ticks,lastProgress,waitingSince,detour,failures,nextPlan;
    private int waterTicks,stalls,planCount,jumps,atStep,lastLog;
    private long startNanos;
    private double x,y,z,actual,spatial,remaining,bestDistance,stepBest;
    private boolean sampled,held,wet;
    private final Map<Long,Integer> penalties=new HashMap<>();
    private final Map<Long,Integer> recent=new HashMap<>();
    private final ArrayDeque<Point> path=new ArrayDeque<>();
    private Search search;
    private final Bypass bypass=new Bypass();
    private Point nearest;

    public SurvivalWalk(Path logFile) {
        log=logFile.toAbsolutePath();
        try {
            Files.createDirectories(log.getParent());
            if(!Files.exists(log) || Files.size(log)==0)
                Files.writeString(log,"leg,event,tick,wall_ms,x,y,z,horizontal_m,spatial_m,remaining_m,water_ticks,jump_inputs,plans,stalls,detail\n",
                    StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
    public State state() { return state; }
    public String reason() { return reason; }
    public int ticks() { return ticks; }
    public int waterTicks() { return waterTicks; }
    public double distance() { return actual; }
    public double spatialDistance() { return spatial; }
    public double remaining() { return remaining; }
    public void start(String leg, BlockPos goal, int horizontalRadius) {
        start(leg,goal,horizontalRadius,Integer.MAX_VALUE);
    }
    public void start(String leg, BlockPos goal, int horizontalRadius, int verticalTolerance) {
        if(horizontalRadius<0 || verticalTolerance<0)
            throw new IllegalArgumentException("negative arrival radius");
        if(state==State.WALKING) throw new IllegalStateException("stop the current leg first");
        this.goal=goal.immutable(); this.leg=leg;
        radius=horizontalRadius; vertical=verticalTolerance;
        ticks=lastProgress=waitingSince=detour=failures=nextPlan=0;
        waterTicks=stalls=planCount=jumps=atStep=lastLog=0;
        actual=spatial=0;
        remaining=bestDistance=stepBest=Double.POSITIVE_INFINITY;
        sampled=held=wet=false; nearest=null;
        bypass.side=0;
        path.clear(); penalties.clear(); recent.clear(); search=null;
        startNanos=System.nanoTime();
        state=State.WALKING; reason="starting";
    }
    private static String quote(String value) {
        return "\""+value.replace("\"","\"\"").replace('\n',' ').replace('\r',' ')+"\"";
    }
    private void record(String event,String detail) {
        String line=String.format(Locale.ROOT,
            "%s,%s,%d,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%d,%d,%d,%d,%s%n",
            quote(leg),event,ticks,(System.nanoTime()-startNanos)/1000000,
            x,y,z,actual,spatial,remaining,waterTicks,jumps,planCount,stalls,quote(detail));
        try { Files.writeString(log,line,StandardOpenOption.CREATE,StandardOpenOption.APPEND); }
        catch(IOException e) { throw new UncheckedIOException(e); }
        lastLog=ticks;
    }
    private void keys(Minecraft mc,boolean forward,boolean sprint,boolean jump) {
        mc.options.keyUp.setDown(forward);
        if(mc.options.toggleSprint) {
            if(mc.options.keySprint.isDown()!=sprint) mc.options.keySprint.setDown(true);
        } else mc.options.keySprint.setDown(sprint);
        mc.options.keyJump.setDown(jump);
        held=forward || sprint || jump;
    }
    private State end(Minecraft mc,State result,String detail) {
        keys(mc,false,false,false);
        state=result; reason=detail; path.clear(); search=null;
        record(result.name(),detail);
        return state;
    }
    public void stop(Minecraft mc) {
        if(state==State.WALKING) end(mc,State.IDLE,"stopped by caller");
        else if(held) keys(mc,false,false,false);
    }
    private State waitAt(Minecraft mc,String detail) {
        keys(mc,false,false,wet);
        if(!reason.equals(detail)) { reason=detail; record("WAIT",detail); }
        return state;
    }
    private double verticalGap(double height) {
        return Math.max(0,Math.abs(height-goal.getY())-vertical-.65);
    }

    private void retry(Minecraft mc,String why,Point bad) {
        if(bad!=null) penalties.put(bad.column(),ticks+800);
        path.clear(); search=null;
        nextPlan=ticks+3;
        atStep=ticks;
        stepBest=Double.POSITIVE_INFINITY;
        reason=why;
        stalls++;
        if(++failures>=2 && bypass.side==0) detour=detour<=0?1:-1;
        if(failures==6 && bypass.side!=0) bypass.side*=-1;
        keys(mc,false,false,wet);
        record("REPLAN",why+(bad==null?"":" "+bad));
    }

    private Point root(Ground ground,LocalPlayer player) {
        int bx=Mth.floor(x), bz=Mth.floor(z), h=(int)Math.round(y*16);
        if(!ground.loaded(bx,bz)) return null;
        if(wet) {
            // Surface feet are slightly below the waterline.
            int sy=Mth.floor(y);
            for(int i=sy+1;i>=sy-1;i--) {
                if(ground.cell(bx,i,bz)==WATER && ground.cell(bx,i+1,bz)==AIR)
                    return new Point(bx,(i+1)*16,bz,true,false);
            }
        }
        Point a=stand(ground,bx,bz,h,wet);
        if(a!=null && Math.abs(a.h-h)<20) return a;
        // The player's centre can be over the edge of a slab when the feet are still supported.
        if(player.isOnGround() || wet) return new Point(bx,h,bz,wet,false);
        return null;
    }

    private State plan(Minecraft mc,LocalPlayer player) {
        if(ticks<nextPlan) return waitAt(mc,"settling");
        if(search==null) {
            if((!player.isOnGround() && !wet)) return waitAt(mc,"waiting for landing");
            Ground ground=new Ground(mc.level);
            Point a=root(ground,player);
            if(a==null) return waitAt(mc,"waiting for loaded support");
            if(remaining<radius+1.5 && verticalGap(y)==0) {
                path.add(new Point(goal.getX(),a.h,goal.getZ(),a.wet,a.stair));
                return state;
            }
            penalties.values().removeIf(until -> until<ticks);
            recent.values().removeIf(when -> when<ticks-1600);
            if(detour!=0 && nearest!=null) bypass.start(nearest,goal.getX(),goal.getZ(),detour);
            search=new Search(ground,a,goal.getX(),goal.getY(),goal.getZ(),radius,vertical,
                    penalties,recent,ticks,detour,bypass);
            planCount++;
        }
        search.advance(3500000L);
        if(!search.done) return waitAt(mc,"searching loaded terrain");
        path.addAll(search.path());
        int examined=search.expanded;
        search=null;
        if(path.isEmpty()) {
            if(waitingSince==0) waitingSince=ticks;
            if(ticks-waitingSince>220)
                return end(mc,State.BLOCKED,"no traversable surface in loaded area ("+examined+" explored)");
            nextPlan=ticks+10;
            if(++failures>2) detour=detour<=0?1:-1;
            return waitAt(mc,"no local route, examined="+examined);
        }
        waitingSince=0; atStep=ticks; stepBest=Double.POSITIVE_INFINITY;
        reason="following "+path.size()+" cells";
        record("PLAN",reason+" via "+path.peekLast()+" explored="+examined);
        return state;
    }

    public State tick(Minecraft mc) {
        if(state!=State.WALKING) return state;
        try { return advance(mc); }
        catch(RuntimeException e) {
            keys(mc,false,false,false);
            reason=e.toString(); state=State.BLOCKED;
            throw e;
        }
    }

    private State advance(Minecraft mc) {
        LocalPlayer player=mc.player;
        if(player==null || mc.level==null) return end(mc,State.BLOCKED,"client world absent");
        if(!player.isAlive() || player.isSpectator() || player.isCreative()
                || player.getAbilities().flying || player.isPassenger())
            return end(mc,State.BLOCKED,"requires living survival player on foot");
        if(mc.screen!=null || mc.isPaused() || mc.getOverlay()!=null) {
            keys(mc,false,false,false);
            return state;
        }
        ticks++;
        double px=player.getX(), py=player.getY(), pz=player.getZ();
        if(sampled) {
            double delta=Math.hypot(px-x,pz-z);
            if(delta>6 || Math.abs(py-y)>7)
                return end(mc,State.BLOCKED,"position discontinuity at "+px+","+py+","+pz);
            actual+=delta;
            spatial+=Math.hypot(delta,py-y);
        }
        x=px; y=py; z=pz;
        wet=player.isInWater();
        if(wet) waterTicks++;
        remaining=Math.hypot(x-goal.getX()-.5,z-goal.getZ()-.5);
        if(!sampled) {
            sampled=true;
            record("START","goal="+goal+" horizontal="+radius+" vertical="+vertical);
        }
        if(player.isInLava() || player.isOnFire())
            return end(mc,State.BLOCKED,"unsafe terrain");
        boolean atSurface=player.isOnGround() || wet && !player.isUnderWater();
        if(remaining<=Math.max(.35,radius) && verticalGap(y)==0 && atSurface)
            return end(mc,State.ARRIVED,"goal reached on foot");
        double progress=remaining+Math.min(1,24/(remaining+1))*verticalGap(y);
        if(progress<bestDistance-.7) {
            bestDistance=progress; lastProgress=ticks; failures=0; detour=0; bypass.side=0;
            nearest=new Point(Mth.floor(x),(int)Math.round(y*16),Mth.floor(z),wet,false);
        }
        if(failures>=18 || ticks-lastProgress>(bypass.side==0?2400:4800))
            return end(mc,State.BLOCKED,"no net progress; last condition: "+reason);
        if(bypass.side!=0) {
            bypass.update(x-.5,z-.5);
            if(bypass.side==0) { detour=0; bestDistance=progress; lastProgress=ticks; nearest=null; }
        }
        if(ticks-lastProgress>350 && detour==0) detour=1;
        if(ticks-lastLog>=40) record("SAMPLE",wet?"water":player.isOnGround()?"ground":"air");
        if(wet && (player.isUnderWater() || player.getAirSupply()<120)) {
            // Surface by holding the ordinary jump key before choosing a shore.
            player.turn(0,Math.max(-20,Math.min(20,-20-player.getXRot()))/.15);
            if(player.getAirSupply()<30) return end(mc,State.BLOCKED,"unable to reach surface");
            return waitAt(mc,"surfacing");
        }
        if(path.isEmpty()) {
            State result=plan(mc,player);
            if(result!=State.WALKING || path.isEmpty()) return result;
        }
        recent.put(key(Mth.floor(x),Mth.floor(z)),ticks);
        while(!path.isEmpty()) {
            Point a=path.peekFirst();
            double limit=path.size()==1?.32:wet?.58:.43;
            if(a.range(x,z)>limit || Math.abs(y-a.height())>(a.wet?1.8:1.12)) break;
            path.removeFirst();
            atStep=ticks; stepBest=Double.POSITIVE_INFINITY;
        }
        if(path.isEmpty()) {
            keys(mc,false,false,wet);
            return state;
        }
        Point next=path.peekFirst();
        double range=next.range(x,z);
        double err=range+Math.abs(y-next.height())*.4;
        if(err<stepBest-.075) { atStep=ticks; stepBest=err; }
        if(range>3.3 || ticks-atStep>(wet?44:22)) {
            retry(mc,player.horizontalCollision?"collision":"step stalled or overshot",next);
            return state;
        }
        BlockPos door=new BlockPos(next.x,next.height(),next.z);
        var entry=mc.level.getBlockState(door);
        if(entry.getBlock() instanceof net.minecraft.world.level.block.DoorBlock&&!entry.is(Blocks.IRON_DOOR)
            &&!entry.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)&&range<2.5){
            keys(mc,false,false,false);
            var eye=player.getEyePosition();
            player.setYRot((float)Math.toDegrees(Math.atan2(eye.x-next.x-.5,next.z+.5-eye.z)));
            player.setXRot((float)Math.toDegrees(Math.atan2(eye.y-door.getY()-1.4,range)));
            if(ticks%8==0&&player.pick(mc.gameMode.getPickRange(),1,false) instanceof net.minecraft.world.phys.BlockHitResult hit&&
              (hit.getBlockPos().equals(door)||hit.getBlockPos().equals(door.above()))){
                var hand=player.getMainHandItem().isEmpty()?net.minecraft.world.InteractionHand.MAIN_HAND:net.minecraft.world.InteractionHand.OFF_HAND;
                if(player.getItemInHand(hand).isEmpty()){
                    mc.gameMode.useItemOn(player,mc.level,hand,hit);
                    record("DOOR",door.toShortString());
                }
            }
            return state;
        }
        Point aim=next;
        int straight=0, sx=0, sz=0;
        for(Point n:path) {
            if(n==next) continue;
            int dx=n.x-aim.x, dz=n.z-aim.z;
            if(straight>0 && (dx!=sx || dz!=sz)) break;
            if(n.wet!=next.wet || Math.abs(n.h-next.h)>9) break;
            if(straight==0 && range>.42) {
                double dot=dx*(aim.x+.5-x)+dz*(aim.z+.5-z);
                if(dot<.94*range*Math.hypot(dx,dz)) break;
            }
            sx=dx; sz=dz; aim=n;
            if(++straight==3) break;
        }
        double dx=aim.x+.5-x, dz=aim.z+.5-z;
        float heading=(float)Math.toDegrees(Math.atan2(-dx,dz));
        float yaw=Mth.wrapDegrees(heading-player.getYRot());
        double pitch=wet?-12:next.height()>y+.35?-10:next.height()<y-.7?19:8;
        player.turn(Math.max(-55,Math.min(55,yaw))/.15,
                    Math.max(-18,Math.min(18,pitch-player.getXRot()))/.15);
        boolean forward=Math.abs(yaw)<75;
        boolean jump=wet || (forward && player.isOnGround() && range<1.35
                 && ((next.height()>y+.60 && !next.stair) || player.horizontalCollision));
        if(jump && !wet) jumps++;
        boolean sprint=forward && straight>=2 && !wet && !jump && Math.abs(yaw)<23
                && remaining>5 && player.getFoodData().getFoodLevel()>7;
        keys(mc,forward,sprint,jump);
        return state;
    }
}
