package realm.kingdoms.client;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Test-only walking harness for an isolated integrated survival client.
 * The caller places the player near start() BEFORE the first tick. Call tick once
 * per client tick (END), and stop in the harness's cleanup path. Never runs on a
 * public server. Movement is forward/jump key input and player view angles only.
 */
public final class Walk {
    private record Point(BlockPos pos, String motion, String flags, int via, String label) {
        boolean has(String flag) { return flags.contains(flag); }
    }
    private final List<Point> points = new ArrayList<>();
    private final BufferedWriter log;
    private final String name;
    private ClientLevel level;
    private LocalPlayer owner;
    private int cursor, activeTicks, idleTicks, lastTickId = Integer.MIN_VALUE;
    private int doorTick = -1000, jumps, doors, stalls, attempts, unloaded, lastVia = -1;
    private double meters, horizontal, rise, closest = Double.POSITIVE_INFINITY;
    private Vec3 lastPosition;
    private int narrowest=10, narrowCell=-1, sprintTicks;
    private long started;
    private boolean finished, success;
    private String status = "ready";

    public Walk(Path route, Path report, BlockPos origin, int turn) throws IOException {
        if (turn < 0 || turn > 3) throw new IOException("turn must be 0..3");
        List<String> lines = Files.readAllLines(route, StandardCharsets.UTF_8);
        if (lines.size() < 3 || lines.size() > 100001) throw new IOException("Invalid walk length");
        String[] header = lines.get(0).split("\t", -1);
        if (header.length != 6 || !header[0].equals("#WALK1")) throw new IOException("Invalid WALK1 header");
        name = String.join("/", header[1], header[2], header[3], header[4]);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (int i=1; i<lines.size(); i++) {
                String row = lines.get(i);
                digest.update((row+"\n").getBytes(StandardCharsets.UTF_8));
                String[] a = row.split("\t", -1);
                if (a.length != 7) throw new IOException("Bad row " + i);
                int x=Integer.parseInt(a[0]), y=Integer.parseInt(a[1]), z=Integer.parseInt(a[2]);
                if (x < -4096 || x > 4096 || y < -512 || y > 512 || z < -4096 || z > 4096)
                    throw new IOException("Unreasonable route offset at " + i);
                for (int j=0; j<turn; j++) {
                    int old = x;
                    x = -z;
                    z = old;
                }
                Point q = new Point(origin.offset(x,y,z),a[3],a[4],Integer.parseInt(a[5]),a[6]);
                if (i==1 && !q.motion.equals("START")) throw new IOException("No starting cell");
                if (i>1) checkStep(points.get(i-2),q,i);
                points.add(q);
            }
            if (!HexFormat.of().formatHex(digest.digest()).equals(header[5]))
                throw new IOException("Route has changed since export");
        } catch (NoSuchAlgorithmException | NumberFormatException ex) {
            throw new IOException("Invalid WALK1 data",ex);
        }
        if (route.toAbsolutePath().normalize().equals(report.toAbsolutePath().normalize()))
            throw new IOException("Separate report and input paths required");
        Files.createDirectories(report.toAbsolutePath().getParent());
        log = Files.newBufferedWriter(report,StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        log.write("# WALK1 "+name+" origin="+origin.toShortString()+" turn="+turn+
                " steps="+steps()+" sha256="+header[5]+"\n");
        log.write("#event\ttick\tms\tcell\tvia\tx\ty\tz\tmetersXZ\tmetersXYZ\trise\tgoalXYZ\tmotion\tfeatures\tmarker\tdetail\n");
        log.flush();
    }

    private static void checkStep(Point a, Point b, int line) throws IOException {
        int d=Math.abs(b.pos.getX()-a.pos.getX())+Math.abs(b.pos.getZ()-a.pos.getZ());
        int h=b.pos.getY()-a.pos.getY();
        boolean ok=switch (b.motion) {
            case "FLAT" -> d==1 && h==0;
            case "STEP" -> d==1 && Math.abs(h)==1;
            case "JUMP" -> d==1 && h==1;
            case "DROP" -> d==1 && h==-1;
            case "UP" -> d==0 && h==1 && a.has("ladder");
            case "DOWN" -> d==0 && h==-1 && a.has("ladder");
            default -> false;
        };
        if (!ok) throw new IOException("Discontinuous trace at "+line+" "+a+" -> "+b);
    }

    public BlockPos start() { return points.get(0).pos; }
    public BlockPos goal() { return points.get(points.size()-1).pos; }
    public int steps() { return points.size()-1; }
    public int currentStep() { return cursor; }
    public int lastVia() { return lastVia; }
    public boolean success() { return success; }
    public boolean done() { return finished; }
    public String status() { return status; }
    public double distance() { return horizontal; }
    public int ticks() { return activeTicks; }
    /** Count of clear columns on the same level, capped at a nine-column sample. */
    public int narrowestColumns() { return narrowCell<0 ? 0 : narrowest; }
    public BlockPos narrowestAt() { return narrowCell<0 ? null : points.get(narrowCell).pos; }
    private long milliseconds() { return started==0 ? 0 : (System.nanoTime()-started)/1000000L; }
    private Point target() { return points.get(cursor); }
    private static boolean loaded(ClientLevel level, BlockPos pos) {
        // ClientLevel.hasChunk reports true even for missing data on 1.18.2.
        return level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }

    // Observe only the prefix through the first interior waypoint. Do not
    // request any chunks or query the server's plan before the cold visit.
    public boolean clearThrough(ClientLevel view, int via) {
        for (Point p : points) {
            if (!clearColumn(view,p.pos)) return false;
            if (p.via==via) return true;
        }
        return false;
    }
    private static boolean clearColumn(ClientLevel level, BlockPos q) {
        if (!loaded(level,q)) return false;
        BlockState under=level.getBlockState(q.below()), feet=level.getBlockState(q);
        return !under.getCollisionShape(level,q.below()).isEmpty() && feet.getFluidState().isEmpty() &&
               (feet.getBlock() instanceof CarpetBlock || feet.getCollisionShape(level,q).isEmpty()) &&
               level.getBlockState(q.above()).getCollisionShape(level,q.above()).isEmpty();
    }

    private int sampleWidth() {
        BlockPos b=target().pos, a=points.get(cursor>0?cursor-1:1).pos;
        int sx=b.getZ()-a.getZ(), sz=a.getX()-b.getX();
        int width=1;
        if (sx!=0 || sz!=0) {
            for (int side=-1; side<=1; side+=2) {
                for (int d=1; d<=4; d++) {
                    if (!clearColumn(level,b.offset(sx*d*side,0,sz*d*side))) break;
                    width++;
                }
            }
        }
        if (width<narrowest) { narrowest=width; narrowCell=cursor; }
        return width;
    }

    private void line(String event, String detail) {
        Point t=target();
        Vec3 at = owner==null ? Vec3.ZERO : owner.position();
        try {
            log.write(String.format(Locale.ROOT,
                "%s\t%d\t%d\t%d\t%d\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%s\t%s\t%s\t%s\t%s%n",
                event,activeTicks,milliseconds(),cursor,t.via,at.x,at.y,at.z,horizontal,meters,
                rise,t.pos.toShortString(),t.motion,t.flags,t.label,detail.replace('\n',' ').replace('\t',' ')));
            if (!event.equals("cell") || cursor%32==0) log.flush();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private void release(Minecraft mc) {
        if (owner!=null && mc.options!=null) {
            mc.options.keyUp.setDown(false);
            mc.options.keyJump.setDown(false);
        }
    }

    private boolean end(Minecraft mc, boolean won, String reason) {
        if (finished) return true;
        finished=true;
        release(mc);
        status=String.format(Locale.ROOT,
                "%s %s %d/%d via=%d ticks=%d elapsed=%dms ground=%.2fm total=%.2fm ascent=%.2fm doors=%d jumps=%d stalls=%d sprintTicks=%d minColumns=%d at=%s %s",
                won?"OK":"FAIL",name,cursor,steps(),lastVia,activeTicks,milliseconds(),horizontal,
                meters,rise,doors,jumps,stalls,sprintTicks,narrowestColumns(),
                narrowCell<0?"none":narrowestAt().toShortString(),reason);
        try {
            line(won?"finish":"fail",status);
            success=won;
        } catch (UncheckedIOException e) {
            success=false;
            status="FAIL writing report: "+e;
        } finally {
            try { log.close(); }
            catch (IOException e) { success=false; status="FAIL closing report: "+e; }
        }
        return true;
    }

    public void stop(Minecraft mc) { end(mc,false,"stopped by client harness"); }

    /** Returns true for either terminal outcome. Check success() before recording a pass. */
    public boolean tick(Minecraft mc) {
        if (finished) return true;
        try {
            return advance(mc);
        } catch (RuntimeException ex) {
            return end(mc,false,ex.toString());
        }
    }

    private boolean advance(Minecraft mc) {
        LocalPlayer p=mc.player;
        if (mc.level==null || p==null || mc.gameMode==null)
            return end(mc,false,"no local world");
        if (!mc.hasSingleplayerServer() || !mc.isLocalServer())
            return end(mc,false,"requires isolated integrated client");
        if (mc.gameMode.getPlayerMode()!=GameType.SURVIVAL || p.getAbilities().flying ||
                p.isPassenger() || p.isFallFlying() || !p.isAlive())
            return end(mc,false,"requires living survival player on foot");
        if (owner!=null && (p!=owner || mc.level!=level))
            return end(mc,false,"world or player changed");
        if (mc.isPaused() || mc.screen!=null) {
            release(mc);
            if (++idleTicks>400) return end(mc,false,"client remains paused or in a screen");
            return false;
        }
        idleTicks=0;
        if (p.tickCount==lastTickId) return false;
        lastTickId=p.tickCount;
        Vec3 pos=p.position();
        if (owner==null) {
            owner=p;
            level=mc.level;
            started=System.nanoTime();
            lastPosition=pos;
            Vec3 diff=pos.subtract(Vec3.atBottomCenterOf(start()));
            if (diff.horizontalDistance()>1.5 || Math.abs(diff.y)>1.1)
                return end(mc,false,"start mismatch: expected "+start().toShortString());
            line("begin","local survival; observed travel only");
        }
        Vec3 displacement=pos.subtract(lastPosition);
        if (displacement.lengthSqr()>4)
            return end(mc,false,"unexpected displacement "+displacement);
        meters+=displacement.length();
        horizontal+=displacement.horizontalDistance();
        rise+=Math.max(0,displacement.y);
        lastPosition=pos;
        activeTicks++;
        if (p.isSprinting()) sprintTicks++;
        if (activeTicks>steps()*90+1200) return end(mc,false,"walk time limit");
        if (!loaded(level,target().pos)) {
            release(mc);
            if (unloaded++==0) line("waiting","target chunk not available");
            if (unloaded>400) return end(mc,false,"target remained unavailable");
            return false;
        }
        unloaded=0;
        Point t=target();
        double dx=t.pos.getX()+.5-pos.x, dz=t.pos.getZ()+.5-pos.z;
        double h=Math.hypot(dx,dz), dy=t.pos.getY()-pos.y;
        if (h>2.65 || Math.abs(dy)>2.1) return end(mc,false,"left trace "+inspect());
        boolean turn=turnHere();
        double tolerance=t.has("ladder")?.46:turn?.19:.34;
        double vertical=t.has("stairs") || t.has("slab")?.66:t.has("ladder")?.38:.29;
        if (h<=tolerance && Math.abs(dy)<=vertical && (cursor<steps() || p.isOnGround() || p.onClimbable())) {
            if (t.via>=0) lastVia=t.via;
            line(t.via>=0?"via":"cell",(p.isOnGround()?"ground":"moving")+
                    " width="+sampleWidth()+" sprint="+p.isSprinting());
            if (cursor==steps()) return end(mc,true,"all cells reached");
            cursor++;
            closest=Double.POSITIVE_INFINITY;
            attempts=0;
            if (turn) {
                release(mc);
                return false;
            }
            t=target();
            if (!loaded(level,t.pos)) { release(mc); return false; }
            dx=t.pos.getX()+.5-pos.x;
            dz=t.pos.getZ()+.5-pos.z;
            h=Math.hypot(dx,dz);
            dy=t.pos.getY()-pos.y;
        }
        double distance=h+Math.abs(dy)*.5;
        if (distance<closest-.025) { closest=distance; attempts=0; }
        else attempts++;
        if (attempts==30 || attempts==90) {
            if (attempts==30) stalls++;
            line("stall","age="+attempts+" "+inspect());
        }
        if (attempts>=180) return end(mc,false,"stuck; "+inspect());
        if (activeTicks%20==1)
            status=String.format(Locale.ROOT,"WALK %s %d/%d via=%d ticks=%d %.2fm goal=%s",
                    name,cursor,steps(),lastVia,activeTicks,horizontal,t.pos.toShortString());
        if (t.has("door")) {
            if (door(mc,t)) return finished;
            // Aim for the middle of the real opening, off the hinged side.
            VoxelShape shape=level.getBlockState(t.pos).getCollisionShape(level,t.pos);
            if (!shape.isEmpty()) {
                AABB panel=shape.bounds();
                if (panel.getXsize()<.5) dx+=(panel.minX>.5?-1:1)*panel.getXsize()*.5;
                if (panel.getZsize()<.5) dz+=(panel.minZ>.5?-1:1)*panel.getZsize()*.5;
                h=Math.hypot(dx,dz);
            }
        }
        // Back up toward the last verified cell if a mob or a corner blocks the line.
        if (cursor>0 && (attempts>=45 && attempts<51 || attempts>=110 && attempts<116)) {
            BlockPos prev=points.get(cursor-1).pos;
            double ax=prev.getX()+.5-pos.x, az=prev.getZ()+.5-pos.z;
            aim(p,ax,0,az);
            keys(mc,Math.hypot(ax,az)>.16,false);
            return false;
        }
        if (t.motion.equals("UP") || t.motion.equals("DOWN")) {
            BlockState ladder=level.getBlockState(t.pos);
            if (!(ladder.getBlock() instanceof LadderBlock)) ladder=level.getBlockState(t.pos.below());
            if (ladder.getBlock() instanceof LadderBlock) {
                Direction d=ladder.getValue(LadderBlock.FACING).getOpposite();
                aim(p,d.getStepX(),dy*.4,d.getStepZ());
            }
            boolean ascending=t.motion.equals("UP");
            keys(mc,ascending,ascending);
            return false;
        }
        Vec3 speed=p.getDeltaMovement();
        boolean jumping=t.motion.equals("JUMP") && p.isOnGround() && dy>.45 && h<1.5;
        if (jumping) { jumps++; line("jump","single marked step"); }
        // Compensate a small part of the player's existing inertia at tight turns.
        double dot=(dx*speed.x+dz*speed.z)/Math.max(.01,h);
        boolean coast=turnHere() && h<.47 && h<Math.max(0,dot)*2.1+.09;
        aim(p,dx-speed.x*.83,0,dz-speed.z*.83);
        keys(mc, jumping || !coast && h>.085,jumping);
        return false;
    }

    private boolean turnHere() {
        if (cursor==0 || cursor==steps()) return true;
        BlockPos a=points.get(cursor-1).pos, b=target().pos, c=points.get(cursor+1).pos;
        return a.getX()+c.getX()!=2*b.getX() || a.getZ()+c.getZ()!=2*b.getZ();
    }

    private static void keys(Minecraft mc, boolean walk, boolean jump) {
        mc.options.keyUp.setDown(walk);
        mc.options.keyJump.setDown(jump);
    }

    private static void aim(LocalPlayer player, double x, double y, double z) {
        double dxz=Math.hypot(x,z);
        if (dxz>.001) player.setYRot((float)Math.toDegrees(Math.atan2(-x,z)));
        player.setXRot((float)-Math.toDegrees(Math.atan2(y,dxz)));
    }

    private boolean door(Minecraft mc, Point target) {
        BlockState state=level.getBlockState(target.pos);
        if (!(state.getBlock() instanceof DoorBlock) || state.is(Blocks.IRON_DOOR))
            return end(mc,false,"expected wooden door; "+inspect());
        if (state.getValue(DoorBlock.OPEN)) return false;
        release(mc);
        Vec3 eye=owner.getEyePosition();
        aim(owner,target.pos.getX()+.5-eye.x,target.pos.getY()+1.35-eye.y,target.pos.getZ()+.5-eye.z);
        if (activeTicks-doorTick<8) return true;
        HitResult result=owner.pick(mc.gameMode.getPickRange(),1,false);
        if (!(result instanceof BlockHitResult hit) || result.getType()!=HitResult.Type.BLOCK ||
                !(hit.getBlockPos().equals(target.pos) || hit.getBlockPos().equals(target.pos.above())))
            return true;
        InteractionHand hand=owner.getMainHandItem().isEmpty()?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        if (!owner.getItemInHand(hand).isEmpty())
            return end(mc,false,"door interaction requires one empty hand");
        // Use the same targeted interaction as a survival right-click, never write a door state.
        InteractionResult action=mc.gameMode.useItemOn(owner,level,hand,hit);
        doorTick=activeTicks;
        doors++;
        line("door","hit="+hit.getBlockPos().toShortString()+" hand="+hand+" result="+action);
        return true;
    }

    private String inspect() {
        BlockPos q=target().pos;
        return "at="+owner.blockPosition().toShortString()+" target="+q.toShortString()+
                " floor="+level.getBlockState(q.below())+" feet="+level.getBlockState(q)+
                " head="+level.getBlockState(q.above())+" collision="+owner.horizontalCollision+
                " wet="+owner.isInWater()+" onGround="+owner.isOnGround();
    }
}
