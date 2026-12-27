package realm.kingdoms;
import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import java.util.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Budgeted physical jobs on the main thread. All reads and writes stay in already loaded chunks.
 * No rollback or reconstruction of a completed house, even if it has since been edited or destroyed. */
final class Masonry {
    static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    final Frontier front;
    final ServerLevel w;
    final Map<Integer,Check> checks=new HashMap<>();
    int delay;
    private static final int REPORT_PERIOD=2400;
    private record Report(long at,int count,String latest){}
    private final Map<Integer,Report> reports=new HashMap<>();
    void reports(long now){
        if(now%20!=0)return;
        for(var it=reports.entrySet().iterator();it.hasNext();){
            var e=it.next();var r=e.getValue();
            if(now>=r.at()&&now-r.at()<REPORT_PERIOD)continue;
            if(r.count()==0){it.remove();continue;}
            front.announce("勘址汇总（"+r.count()+"次变更），最新："+r.latest());
            e.setValue(new Report(now,0,""));
        }
    }
    private void report(int id,String message){
        long now=w.getGameTime();var prior=reports.get(id);
        if(prior==null||now<prior.at()){
            front.announce(message);reports.put(id,new Report(now,0,""));return;
        }
        reports.put(id,new Report(prior.at(),prior.count()+1,message));
    }
    static final int INSPECTION_COLUMNS=93;
    private static final int[] TURNS={0,1,3,2};
    private static class Check {
        int orientation,index,wet;
        Works.Check problem;
        String stop(Works.Reason reason,BlockPos at,String message){
            problem=new Works.Check(reason,at.immutable());return message;
        }
        int min=400,max=-100;
    }
    Masonry(Frontier f){front=f;w=f.world;}
    static boolean filler(BlockState b){
        var k=b.getBlock();
        return k==GRASS_BLOCK||k==DIRT||k==COARSE_DIRT||k==PODZOL||k==SAND||k==RED_SAND||k==STONE||k==ANDESITE
            ||k==GRANITE||k==DIORITE||k==GRAVEL||k==SANDSTONE||k==RED_SANDSTONE||k==TERRACOTTA||k==ROOTED_DIRT
            ||k==CLAY||k==TUFF||k==CALCITE||k==MOSS_BLOCK||k==SNOW_BLOCK||k==MYCELIUM||k==ORANGE_TERRACOTTA
            ||k==BROWN_TERRACOTTA||k==RED_TERRACOTTA||k==YELLOW_TERRACOTTA||k==WHITE_TERRACOTTA||k==LIGHT_GRAY_TERRACOTTA
            ||k==COAL_ORE||k==IRON_ORE||k==COPPER_ORE||k==DRIPSTONE_BLOCK||GroundCover.mineral(b);
    }
    static boolean cover(BlockState b){
        if(b.isAir())return true;
        if(GroundCover.protectedSurface(b))return false;
        var k=b.getBlock();
        if(b.is(BlockTags.LOGS)&&BuiltInRegistries.BLOCK.getKey(k).getNamespace().equals("minecraft"))return true;
        if(k instanceof LeavesBlock)return !b.getValue(LeavesBlock.PERSISTENT);
        if(k instanceof CropBlock||b.is(BlockTags.CROPS))return false;
        if(k instanceof BushBlock||b.is(BlockTags.FLOWERS)||k instanceof BaseCoralPlantTypeBlock&&b.getFluidState().isEmpty())return true;
        return k==COCOA||k==VINE||k==TALL_GRASS||k==GRASS||k==SNOW||k==BAMBOO||k==CACTUS||k==LILY_PAD||k==SUGAR_CANE
            ||k==MUSHROOM_STEM||k==RED_MUSHROOM_BLOCK||k==BROWN_MUSHROOM_BLOCK||k==SEAGRASS||k==TALL_SEAGRASS
            ||k==WATER||k==KELP||k==KELP_PLANT||k==DEAD_BUSH||k==FERN||GroundCover.growth(b);
    }
    int top(int x,int z){
        var c=w.getChunkSource().getChunkNow(x>>4,z>>4);
        return c==null?-1000:c.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
    }
    // A redwood canopy can rise well above the ordinary clearance band.
    // Only natural treetops qualify. The full column, claims and ground
    // still have to pass inspection, again immediately before each write.
    boolean withinReach(BlockPos at,int height,int expected){
        if(height<expected-11||height>expected+96)return false;
        if(height<=expected+49)return true;
        var state=w.getBlockState(at.atY(height));
        if(state.is(SNOW))state=w.getBlockState(at.atY(height-1));
        return (state.is(BlockTags.LEAVES)||state.is(BlockTags.LOGS))&&cover(state);
    }
    private int soil(BlockPos p,int top,int expected){
        BlockPos.MutableBlockPos q=p.mutable();
        for(int h=top;h>=expected-11;h--){
            var b=w.getBlockState(q.setY(h));
            if(cover(b))continue;
            if(!filler(b))return -1000;
            return h;
        }
        return -1000;
    }
    private String rejectedGround(Check check,BlockPos p,int top,int expected){
        int water=0;
        var q=p.mutable();
        for(int y=top;y>=expected-11;y--){
            var s=w.getBlockState(q.setY(y));
            if(s.is(WATER)&&++water>3)return check.stop(Works.Reason.CAMP_WATER,q,"深水");
            if(!cover(s))return check.stop(GroundCover.protectedSurface(s)?Works.Reason.PROTECTED:Works.Reason.GROUND,q,GroundCover.obstruction(s));
        }
        return water>0?check.stop(Works.Reason.CAMP_WATER,p,"深水"):check.stop(Works.Reason.GROUND,p,"未探到坚实地基");
    }
    // An explicit camp uses live soil, not the tree canopy or a client-supplied y.
    // The complete, sliced foundation inspection still runs before construction.
    Works.Check campSurface(int x,int z){
        int y=top(x,z);
        var cursor=new BlockPos.MutableBlockPos(x,y,z);
        int water=0;
        if(y<w.getMaxBuildHeight())for(int h=y;h>=Math.max(w.getMinBuildHeight(),y-48);h--){
            var state=w.getBlockState(cursor.setY(h));
            if(state.is(WATER)&&++water>3)return new Works.Check(Works.Reason.CAMP_WATER,cursor.immutable());
            if(!cover(state))return new Works.Check(filler(state)?Works.Reason.OK:
                GroundCover.protectedSurface(state)?Works.Reason.PROTECTED:Works.Reason.GROUND,cursor.immutable());
        }
        return new Works.Check(Works.Reason.GROUND,cursor.immutable());
    }
    // Coarse rejection for an already loaded column. No new terrain tickets.
    static boolean loadedObstruction(ServerLevel world,int x,int z){
        var chunk=world.getChunkSource().getChunkNow(x>>4,z>>4);
        if(chunk==null)return false;
        int top=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
        var q=new BlockPos.MutableBlockPos(x,top,z);
        for(int h=top;h>=Math.max(world.getMinBuildHeight(),top-48);h--){
            var b=chunk.getBlockState(q.setY(h));
            if(!cover(b))return !filler(b);
        }
        return false;
    }
    boolean safeCell(Expanse.Town t){
        // Four by four whole chunks, one extra safe ring for lighting and neighbour updates.
        return Watch.loaded(w,new BlockPos(t.x,t.y,t.z),36);
    }
    private void fail(Expanse.Town t,String cause){
        checks.remove(t.id);
        String message=front.sim.unsuitable(front.geo,t,cause,front.ledger::reserved);
        if(message==null)return;
        front.reserve();front.watch.court.map.refresh();front.changed();
        if(t.pinned)return;
        report(t.id,t.awaitingSite()?message:"原址遇到"+cause+"，"+message);
    }
    private boolean canTurn(Expanse.Town t){
        return !t.pinned&&front.sim.continent&&t.virgin()&&!t.fallen()&&t.preserve.length==0&&!front.ledger.reserved(t.tile());
    }
    // Each facing gets a fresh, sliced inspection of the very same charter.
    // The town's saved direction changes only after every column has passed.
    private boolean blocked(Expanse.Town t,Check check,String cause){
        if(check.orientation+1<TURNS.length&&canTurn(t)){
            var next=new Check();
            next.orientation=check.orientation+1;
            checks.put(t.id,next);
        }else fail(t,cause);
        return false;
    }
    private static int foundation(Check check,int y){
        return Math.max(64,Math.max(y+1,check.max-3));
    }
    // Exactly the same column, grade, water and foundation rules at the
    // architect's desk and on site. Approval never advances the real cursor.
    private String inspectGround(Check check,Site origin,int y,Charter plan,int budget){
        int stop=Math.min(plan.surfaces.size(),check.index+budget);
        while(check.index<stop){
            var job=plan.surfaces.get(check.index++);
            int x=origin.x()+origin.dx(job.x(),job.z()),z=origin.z()+origin.dz(job.x(),job.z());
            var pos=new BlockPos(x,y,z);
            int height=top(x,z);
            if(!withinReach(pos,height,y))return check.stop(Works.Reason.CAMP_SLOPE,pos.atY(height),"高差过大");
            int ground=soil(pos,height,y);
            if(ground<y-10||ground>y+10)return ground!=-1000?check.stop(Works.Reason.CAMP_SLOPE,pos.atY(ground),"陡坡"):rejectedGround(check,pos,height,y);
            check.min=Math.min(check.min,ground);check.max=Math.max(check.max,ground);
            if(w.getBlockState(pos.atY(height)).is(WATER))check.wet++;
            if(check.wet>plan.surfaces.size()*3/10)return check.stop(Works.Reason.CAMP_WATER,pos,"水面过宽");
        }
        return check.index==plan.surfaces.size()&&foundation(check,y)-check.min>13?check.stop(Works.Reason.CAMP_SLOPE,origin.at(0,0,0),"地基过高"):null;
    }
    final class CampSurvey {
        // One request can examine several rough sites. A partially checked
        // plan never qualifies, even when the last probe uses the budget.
        private int remaining=8192;
        Works.Check inspect(Survey.Cell cell,Works.Draft d){
            var at=new BlockPos(cell.x(),cell.y(),cell.z());
            if(remaining<=0)return new Works.Check(Works.Reason.SURVEY_LIMIT,at);
            var test=new Expanse.Town(0,true);
            test.azimuth=d.turn();test.purpose=d.kind().purpose();
            if(front.sim.founding!=null)test.palette(front.sim.founding.palette());
            var plan=Charter.plan(test);
            var origin=new Site(0,0,cell.x(),cell.y(),cell.z(),test.azimuth);
            var check=new Check();
            var failure=inspectGround(check,origin,cell.y(),plan,remaining);
            remaining-=check.index;
            if(failure!=null)return check.problem;
            return new Works.Check(check.index==plan.surfaces.size()?Works.Reason.OK:Works.Reason.SURVEY_LIMIT,at);
        }
    }
    private boolean inspect(Expanse.Town t,Charter plan){
        if(!front.ledger.newPlot(t)){
            // The server may still be draining this visit's decoration events.
            if(front.watch.chart.growing.isEmpty())fail(t,"旧地或私人用地");
            return false;
        }
        var check=checks.computeIfAbsent(t.id,k->new Check());
        if(check.orientation!=0&&!canTurn(t)){
            checks.remove(t.id);return false;
        }
        var origin=new Site(t.builder,0,t.x,t.base,t.z,(t.azimuth+TURNS[check.orientation])&3);
        var failure=inspectGround(check,origin,t.y,plan,INSPECTION_COLUMNS);
        if(failure!=null)return blocked(t,check,failure);
        if(check.index<plan.surfaces.size())return false;
        t.azimuth=origin.turn();t.surveyed=true;t.base=foundation(check,t.y);
        t.firstRound=t.fallen()?0:front.sim.turn;
        if(t.fallen())t.advanceTo=t.stage;
        checks.remove(t.id);
        t.firstVisit=front.sim.turn;
        front.sim.note(t.occupier,-1,1,t,t.name+"完成实地勘验，工匠进场");
        front.changed();return true;
    }
    void freeze(Expanse.Town t,BlockPos at,String why){
        boolean unknown=front.ledger.claims.uncertain(at);
        if(unknown)why=Expanse.UNCERTAIN_REASON;
        int cause=unknown?Expanse.UNCERTAIN:Expanse.PRIVATE;
        if(t.frozen&&why.equals(t.reason)&&t.hold==cause&&at.equals(new BlockPos(t.frozenX,t.frozenY,t.frozenZ)))return;
        boolean first=!t.frozen;
        t.frozen=true;front.hold(t,cause);t.reason=why;t.reasonCode=StatusNote.fromLegacyFreezeReason(why).code();t.frozenX=at.getX();t.frozenY=at.getY();t.frozenZ=at.getZ();
        if(first)front.sim.note(t.occupier,-1,4,t,t.name+"因"+why+"保留现状");
        front.changed();
    }
    private boolean busy(BlockPos at,int lo,int hi,boolean probe){
        var test=new AABB(at.getX()+.01,lo,at.getZ()+.01,at.getX()+.99,hi+1.0,at.getZ()+.99);
        var occupants=w.getEntitiesOfClass(LivingEntity.class,test,e->!e.isSpectator()&&e.isAlive());
        if(!probe&&w.getGameTime()%20==0)for(var e:occupants)
            if(e instanceof Mob mob&&!mob.isPassenger()&&!mob.isVehicle()&&!(mob instanceof TamableAnimal)&&!mob.isLeashed())
                moveAside(mob,at);
        return !occupants.isEmpty();
    }
    private void decorate(Expanse.Town t,BlockPos at,Charter.Task task){
        var be=w.getBlockEntity(at);
        if(be instanceof BannerBlockEntity banner){
            banner.load(Devices.heraldry(t.fallen()?7:front.sim.original(t.occupier)));
        }else if(be instanceof SignBlockEntity sign){
            String[] lines={"◇  拓 境  ◇",t.name,t.fallen()?"无主荒镇":Crown.of(front.sim.original(t.occupier)).name(),"建于第 "+(1+t.founded/Expanse.DAY)+" 日"};
            var text=sign.getFrontText();
            for(int i=0;i<lines.length;i++)text=text.setMessage(i,Component.literal(lines[i]));
            sign.setText(text,true);
        }else if(be instanceof ChestBlockEntity chest){
            if(t.layout==0)chest.setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.VILLAGE_PLAINS_HOUSE,w.getSeed()^at.asLong());
            else{
                var mark=Charter.plan(t).loot.get(task);
                if(mark!=null&&mark.phase()==t.made+1)Discovery.assign(chest,w.getSeed(),t.builder,
                    "border/"+t.id+"/"+t.layout+"/"+mark.district()+"/"+mark.id(),mark.profile());
            }
        }
        if(be!=null){be.setChanged();var s=w.getBlockState(at);w.sendBlockUpdated(at,s,s,Block.UPDATE_CLIENTS);}
    }
    void recolor(Expanse.Town t,Charter plan){
        int id=t.fallen()?-1:t.occupier;
        if((t.paint==id&&t.erosion==(t.fallen()||t.scorched?1:0))||!t.surveyed||t.made<1)return;
        if(!front.dominion.camp(t.fallen()?t.builder:id,t.x,t.z))return;
        Site origin=Charter.base(t);
        for(var job:plan.emblems){
            var at=origin.at(job.x(),job.y(),job.z());
            if(t.held(at.getX()-t.x,at.getZ()-t.z)||front.ledger.claims.at(w,at))continue;
            var state=w.getBlockState(at);
            if(state.getBlock() instanceof WallBannerBlock){
                var banner=BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("minecraft:"+(t.fallen()?"gray":Crown.of(front.sim.original(id)).dye())+"_wall_banner"));
                if(!(banner instanceof WallBannerBlock))continue;
                if(state.getBlock()!=banner)w.setBlock(at,banner.withPropertiesOf(state),FLAGS);
                decorate(t,at,job);
            }else if(state.getBlock() instanceof SignBlock)decorate(t,at,job);
        }
        for(var task:plan.standards){
            if(!task.state().is(BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("minecraft:"+Crown.of(t.builder).dye()+"_wool"))))continue;
            var at=origin.at(task.x(),task.y(),task.z());
            if(t.held(at.getX()-t.x,at.getZ()-t.z)||front.ledger.claims.at(w,at))continue;
            if(w.getBlockState(at).is(BlockTags.WOOL)){
                var color=t.fallen()?"gray":Crown.of(front.sim.original(t.occupier)).dye();
                var block=BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("minecraft:"+color+"_wool"));
                if(!block.defaultBlockState().isAir()&&!w.getBlockState(at).is(block))w.setBlock(at,block.defaultBlockState(),FLAGS);
            }
        }
        boolean worn=t.fallen()||t.scorched;
        for(var task:plan.tracery){
            var at=origin.at(task.x(),task.y(),task.z());
            if(t.held(at.getX()-t.x,at.getZ()-t.z)||front.ledger.claims.at(w,at))continue;
            var aged=task.state().is(DEEPSLATE_BRICKS)?CRACKED_DEEPSLATE_BRICKS:CRACKED_STONE_BRICKS;
            if(worn&&w.getBlockState(at)==task.state())w.setBlock(at,aged.defaultBlockState(),FLAGS);
            else if(!worn&&t.erosion!=0&&w.getBlockState(at).is(aged))w.setBlock(at,task.state(),FLAGS);
        }
        t.erosion=worn?1:0;t.paint=id;front.ledger.setDirty();
    }
    private BlockState flag(Expanse.Town t,BlockState intended){
        if(intended.getBlock() instanceof WallBannerBlock&&t.occupier>=0&&front.sim.original(t.occupier)!=t.builder){
            var b=BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("minecraft:"+Crown.of(front.sim.original(t.occupier)).dye()+"_wall_banner"));
            if(b instanceof WallBannerBlock)return b.withPropertiesOf(intended);
        }
        return intended;
    }
    private static final int WAIT=-1,STOP=-2;
    /** No permissive replacement rule. Only virgin soil and plants, or the one
     * sub-floor of an irrigation channel, can be changed. */
    private final Map<Integer,Long> review=new HashMap<>();
    private boolean ready(Expanse.Town t){
        if(t.invalidWork())return false;
        if(Charter.validCursor(t))return true;
        front.hold(t,Expanse.INVALID_WORK);
        return false;
    }
    boolean reopen(Expanse.Town t,Charter plan,long now){
        if(!ready(t))return false;
        if(!t.frozen)return true;
        if(t.pinned&&!t.surveyed){
            if(now<review.getOrDefault(t.id,0L))return false;
            review.put(t.id,now+200);
            t.frozen=false;t.reason="";t.reasonCode=null;return true;
        }
        if(!t.surveyed||t.base<0||t.made<0||t.made>=6||now<review.getOrDefault(t.id,0L))return false;
        review.put(t.id,now+40);
        var tasks=plan.phases.get(t.made+1);
        var task=tasks.get(t.cursor);
        var at=Charter.base(t).at(task.x(),task.y(),task.z());
        int status=place(t,task,at,true);
        if(status==STOP)return false;
        t.frozen=false;t.reason="";t.reasonCode=null;t.frozenX=t.frozenY=t.frozenZ=0;
        front.hold(t,status==WAIT?Expanse.OBSTRUCTED:Expanse.OPEN);
        front.sim.note(t.occupier,-1,1,t,t.name+"已复核现场，继续施工");
        front.changed();return true;
    }
    private boolean conflict(Expanse.Town t,BlockPos at,int lo,int hi){
        if(front.ledger.claims.obstructs(w,at,lo,hi))return true;
        // Older saves only recorded a whole column. Re-test what remains in the
        // write interval. Do not remove legacy timber or an authored block entity.
        if(t.held(at.getX()-t.x,at.getZ()-t.z)){
            for(int h=lo;h<=hi;h++){
                BlockState state=w.getBlockState(at.atY(h));
                if(state.is(BlockTags.LOGS)||state.hasBlockEntity())return true;
            }
        }
        return false;
    }
    int place(Expanse.Town t,Charter.Task task,BlockPos at){
        return place(t,task,at,false);
    }
    private int place(Expanse.Town t,Charter.Task task,BlockPos at,boolean probe){
        if(conflict(t,at,at.getY(),at.getY())){freeze(t,at,"玩家施工");return STOP;}
        var next=flag(t,task.state());
        var old=w.getBlockState(at);
        if(old==next&&!task.ground())return 0;
        // A solid cap blocks vanilla access to either half of a chest. Use
        // the same check for the initial job and its non-writing retry.
        if(!task.ground()&&next.isRedstoneConductor(w,at)){
            var below=at.below();
            var box=w.getBlockState(below);
            if(box.getBlock() instanceof ChestBlock||box.is(ENDER_CHEST)){
                freeze(t,below,"箱盖上方需留空");return STOP;
            }
        }
        if(task.ground()){
            int top=top(at.getX(),at.getZ());
            if(!withinReach(at,top,t.y)){freeze(t,at,"地形变化");return STOP;}
            int floor=soil(at,top,t.y);
            if(floor<t.y-11||floor>t.y+10){freeze(t,at,"地形变化");return STOP;}
            int y=t.base;
            if(conflict(t,at,Math.min(y,floor+1),Math.max(y,top))){freeze(t,at,"玩家施工");return STOP;}
            for(int check=y;check<=top;check++){
                var b=w.getBlockState(at.atY(check));
                if(!filler(b)&&!cover(b)){freeze(t,at,"已有建筑");return STOP;}
            }
            if(y>floor&&busy(at,floor+1,y,probe))return WAIT;
            if(y<floor&&busy(at,floor,floor+1,probe))return WAIT;
            if(probe)return 0;
            int work=0;
            for(int h=top;h>y;h--){
                var p=at.atY(h);
                if(!w.getBlockState(p).isAir()){w.setBlock(p,AIR.defaultBlockState(),FLAGS);work++;}
            }
            var fill=(t.biome==4?SANDSTONE:COBBLESTONE).defaultBlockState();
            for(int h=floor+1;h<y;h++){
                w.setBlock(at.atY(h),h==y-1&&next.is(GRASS_BLOCK)?DIRT.defaultBlockState():fill,FLAGS);work++;
            }
            if(w.getBlockState(at)!=next){w.setBlock(at,next,FLAGS);work++;}
            return work;
        }
        if(old.hasBlockEntity()||!cover(old)&&!(task.y()==0&&(old.is(STONE_BRICKS)||old.is(SANDSTONE)))){
            freeze(t,at,"已有建筑");return STOP;
        }
        if(!next.getCollisionShape(w,at).isEmpty()&&busy(at,at.getY(),at.getY(),probe))return WAIT;
        if(probe)return 0;
        if(w.setBlock(at,next,FLAGS)&&next.hasBlockEntity())decorate(t,at,task);
        return 1;
    }
    private void moveAside(Mob mob,BlockPos place){
        // A clear square on a raised foundation may be unreachable. Let
        // vanilla choose among the same exits with one path search.
        Set<BlockPos> exits=new LinkedHashSet<>();
        for(int k=0;k<12;k++){
            double yaw=k*Math.PI/6;
            var p=Frontier.ground(w,place.getX()+(int)Math.round(4*Math.cos(yaw)),place.getZ()+(int)Math.round(4*Math.sin(yaw)));
            if(p!=null&&Watch.loaded(w,p,8)&&Math.abs(mob.getY()-p.getY())<=3)exits.add(p);
        }
        if(exits.isEmpty())return;
        var path=mob.getNavigation().createPath(exits,0);
        if(path!=null&&path.canReach())mob.getNavigation().moveTo(path,.86);
    }
    void advance(Expanse.Town t,Charter plan){
        if(!ready(t)||t.frozen||t.stage<=t.made||t.stage<=0||!t.fallen()&&!front.sim.active(t.occupier)||!safeCell(t))return;
        if(front.sim.continent&&!front.dominion.camp(t.fallen()?t.builder:t.occupier,t.x,t.z)){
            checks.remove(t.id);front.hold(t,Expanse.SIEGE);return;
        }
        if(!t.surveyed){
            if(!inspect(t,plan))return;
            plan=Charter.plan(t);
        }
        if(t.base<0||t.made>=6)return;
        Site site=Charter.base(t);
        if(delay>0){delay--;return;}
        var todo=plan.phases.get(t.made+1);
        // When the traveller has been away for a season, restore prior simulation
        // work more quickly. Construction in front of a viewer is still sliced.
        boolean remote=front.manager.working(t);
        boolean fast=remote||t.made<t.advanceTo||t.stage-t.made>1;
        if(!fast&&!t.fallen()&&(t.made!=0||t.cursor>=18)&&!front.workers.staffed(t)){
            if(t.hold!=Expanse.OBSTRUCTED)front.hold(t,Expanse.CREW);
            if(w.getGameTime()%10==0)front.workers.worksite(t,site.at(1,1,0),false);
            return;
        }
        int max=fast?118:switch(t.made){case 0,1->2;case 2->3;case 4->7;default->5;};
        // Affect the ordinary staffed slice only. Retain the time and unit ceilings below.
        if(!fast&&!t.fallen())max=front.sim.realms[t.occupier].construction(max);
        int points=0,units=0,cur=t.cursor;
        long budget=System.nanoTime()+1_800_000L;
        BlockPos target=null;
        while(t.cursor<todo.size()&&points<max&&units<(fast?90:12)){
            var action=todo.get(t.cursor);
            if(units>0&&System.nanoTime()>=budget)break;
            var pos=site.at(action.x(),action.y(),action.z());
            int used=place(t,action,pos);
            if(used==STOP)break;
            if(used==WAIT){
                front.hold(t,Expanse.OBSTRUCTED);
                t.blockedAt=t.cursor;
                if(!remote&&!t.fallen()&&w.getGameTime()%24==0)front.workers.worksite(t,pos,true);
                break;
            }
            if(used>0)target=pos;
            front.hold(t,Expanse.OPEN);t.blockedAt=-1;
            t.cursor++;units++;points+=used;
        }
        if(!remote&&!t.frozen&&!t.fallen()&&target!=null&&(w.getGameTime()%4==0||cur==0)){
            front.workers.worksite(t,target,false);
            if(w.getGameTime()%12==0){
                w.sendParticles(ParticleTypes.POOF,target.getX()+.5,target.getY()+1.12,target.getZ()+.5,3,.24,.1,.24,.014);
                w.playSound(null,target,t.made==4?SoundEvents.STONE_PLACE:SoundEvents.WOOD_PLACE,SoundSource.BLOCKS,.48f,1.05f);
            }
        }
        if(t.cursor==cur)return;
        t.spent+=points;t.stepPct=100*t.cursor/todo.size();
        front.ledger.setDirty();
        if(t.cursor>=todo.size()){
            t.made++;t.cursor=0;t.stepPct=0;t.paint=-2;
            if(t.made==1)front.dominion.update(t);
            front.sieges.update(t);
            delay=12;
            if(!t.fallen()){
                front.sim.note(t.occupier,-1,1,t,t.name+" · "+Expanse.RANK[t.made]+"完工");
                if(t.made==4||t.made==6)front.sim.annals[t.occupier].town(front.sim.turn,t,
                    t.made==4?Annals.Kind.TOWN:Annals.Kind.CASTLE,-1);
            }
            front.changed();
        }
    }
}
