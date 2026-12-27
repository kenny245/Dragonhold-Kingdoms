package realm.kingdoms;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** One short-lived mount per real military projection. Rank, post, orders,
 * provisions and casualties remain the rider's. No player animal is adopted. */
public final class WarMounts extends Goal {
    public enum Branch { SHIELD, PIKE, CAVALRY, MARINE, AMPHITHERE, HIPPOGRYPH, MARKSMAN }
    private static final String MARK="DragonholdMilitaryMount",KNIGHT="DragonholdDragonKnight";
    private static final int[] SIDES={0,1,-1,2,-2};
    private static final Direction[] CARDINAL={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};

    private static EntityType<?> animal(String path){
        if(!ModList.get().isLoaded("iceandfire"))return null;
        return ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse("iceandfire:"+path));
    }
    public static boolean ice(){
        return animal("amphithere")!=null&&animal("hippogryph")!=null;
    }
    public static Branch branch(int post,int role,boolean ice){
        if(post<0)return role==Human.RANGER?Branch.MARKSMAN:Branch.SHIELD;
        int seat=Army.postTown(post)>0?post%8:post<1000?post%20:post%8;
        if(role==Human.RANGER){
            if(!ice)return Branch.MARKSMAN;
            if(Army.districtPost(post)&&post/20%3!=0)
                return seat==4?Branch.MARKSMAN:post/20%3==1?Branch.AMPHITHERE:Branch.HIPPOGRYPH;
            return switch(seat){
                case 1,4,6->Branch.AMPHITHERE;
                case 2,5,7->Branch.HIPPOGRYPH;
                default->Branch.MARKSMAN;
            };
        }
        if(Army.districtPost(post)&&post/20%3==1)
            return switch(seat){case 0->Branch.SHIELD;case 1->Branch.PIKE;default->Branch.MARINE;};
        return switch(seat){
            case 1,6->Branch.CAVALRY;
            case 2,5->Branch.MARINE;
            case 3,7,9->Branch.PIKE;
            default->Branch.SHIELD;
        };
    }
    public static Branch branch(Human rider){return rider.branch();}
    static boolean marked(Entity vehicle){
        return vehicle!=null&&(vehicle instanceof TamableAnimal||vehicle instanceof Horse||vehicle instanceof Boat||
               vehicle.getClass().getName().equals("com.github.alexthe666.iceandfire.entity.EntityDragonPart"))&&
               vehicle.getPersistentData().getBoolean(MARK);
    }
    // A taming tag is not a uniform. Only a live, registered rider may
    // identify a military target. Disconnected mounts remain protected.
    static Human rider(Entity body){
        if(!(body.getFirstPassenger() instanceof Human h)||!h.guard()||!h.isAlive()||h.isRemoved()||
            h.getVehicle()!=body||!marked(body))return null;
        var c=Watch.court(body.level());
        if(c==null)return null;
        if(h.column!=null&&h.column.vehicle==body&&h.column.linked()&&c.watch.active.get(h.slot)==h)return h;
        return Aerie.knight(h)&&Aerie.dragon(body)&&c.watch.frontier!=null&&
            c.watch.frontier.aerie.current(h)&&Court.dragonAlive((LivingEntity)body)?h:null;
    }
    static void bind(IEventBus bus){
        bus.addListener(EventPriority.HIGHEST,false,EntityJoinLevelEvent.class,e->{
            if(e.loadedFromDisk()&&marked(e.getEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,EntityMountEvent.class,e->{
            if(!e.isMounting()||e.getLevel().isClientSide)return;
            var vehicle=e.getEntityBeingMounted();
            var rider=e.getEntityMounting();
            if(marked(rider)){e.setCanceled(true);return;}
            if(!marked(vehicle)){
                if(rider instanceof Human h&&h.enlisted)e.setCanceled(true);
                return;
            }
            if(!(rider instanceof Human h)||!h.guard()||
                    !(h.column!=null&&h.column.vehicle==vehicle||h.getPersistentData().getBoolean(KNIGHT)&&
                        vehicle.getPersistentData().contains("DragonholdAerie")))e.setCanceled(true);
        });
        bus.addListener((EntityLeaveLevelEvent e)->{
            var body=e.getEntity();
            if(!body.isRemoved()&&body.getFirstPassenger() instanceof Human h&&h.column!=null&&h.column.vehicle==body)
                h.column.untrack();
        });
        bus.addListener(EventPriority.HIGHEST,false,PlayerInteractEvent.EntityInteract.class,e->{
            if(marked(e.getTarget())){e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);}
        });
        bus.addListener(EventPriority.HIGHEST,false,PlayerInteractEvent.EntityInteractSpecific.class,e->{
            if(marked(e.getTarget())){e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);}
        });
        bus.addListener(EventPriority.HIGHEST,false,EntityTravelToDimensionEvent.class,e->{
            if(marked(e.getEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,LivingDropsEvent.class,e->{
            if(marked(e.getEntity())){e.getDrops().clear();e.setCanceled(true);}
        });
        bus.addListener(EventPriority.HIGHEST,false,LivingExperienceDropEvent.class,e->{
            if(marked(e.getEntity()))e.setCanceled(true);
        });
    }

    private final Human rider;
    private final ServerLevel level;
    private final Entity vehicle;
    private final boolean air,sea;
    private final Method fly;
    private BlockPos aim;
    private BlockPos port,buoy;
    private int expires,reroute,strike;
    private boolean charging,retiring,landing;
    private double pace;

    private WarMounts(Human rider,Entity vehicle,Method fly){
        this.rider=rider;this.level=(ServerLevel)rider.level();this.vehicle=vehicle;
        air=fly!=null;sea=rider.branch()==Branch.MARINE;
        this.fly=fly;
    }
    static void enlist(Human rider,Watch watch){
        if(rider.enlisted||rider.slot<0||rider.house()>=8||rider.resident()||rider.convoy!=0||
           watch.active.get(rider.slot)!=rider||watch.frontier==null||watch.frontier.sim.founding==null||
           rider.getPersistentData().getBoolean(KNIGHT)||rider.order.troop)return;
        if(!(Army.address(rider.slot)||rider.campaign!=0||Army.stationSlot(rider.slot)||
           rider.sortie&&rider.slot>=10000))return;
        var arm=branch(rider.slot,rider.duty(),ice());
        rider.enlisted=true;rider.assignBranch(arm);
        if(arm==Branch.PIKE||arm==Branch.MARINE){
            rider.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.TRIDENT));
            rider.setDropChance(EquipmentSlot.MAINHAND,0);
        }
    }
    private static boolean flying(Branch arm){return arm==Branch.AMPHITHERE||arm==Branch.HIPPOGRYPH;}
    private static boolean water(LevelReader level,BlockPos pos){
        return level.getFluidState(pos).is(FluidTags.WATER)&&level.getBlockState(pos).getCollisionShape(level,pos).isEmpty();
    }
    static boolean waterMark(ServerLevel w,BlockPos at){
        return Watch.loaded(w,at,1)&&surface(w,at);
    }
    private static boolean surface(ServerLevel w,BlockPos at){
        return water(w,at.below())&&w.getBlockState(at).isAir()&&w.getBlockState(at.above()).isAir();
    }
    private static BlockPos pool(ServerLevel w,BlockPos at){
        if(!Watch.loaded(w,at,1))return null;
        for(int offset:SIDES){
            var p=at.above(offset);
            if(surface(w,p)){
                boolean wide=true;
                for(var side:CARDINAL)if(!water(w,p.below().relative(side))){wide=false;break;}
                if(wide)return p;
            }
        }
        return null;
    }
    private static BlockPos shore(ServerLevel w,BlockPos from,BlockPos to,boolean patrol){
        var delta=to.subtract(from);
        double size=Math.max(1,Math.hypot(delta.getX(),delta.getZ()));
        for(int i=0;i<=Math.min(12,size);i++){
            var p=pool(w,from.offset((int)Math.round(delta.getX()*i/size),0,(int)Math.round(delta.getZ()*i/size)));
            if(p!=null)return p;
        }
        if(patrol)for(int n=2;n<=12;n+=2)for(var direction:CARDINAL){
            var p=pool(w,from.relative(direction,n));if(p!=null)return p;
        }
        return null;
    }
    private static boolean launch(Human r,BlockPos target,boolean patrol){
        if(r.column!=null)return true;
        if(!r.enlisted||r.isPassenger()||r.isVehicle()||r.tickCount<r.remount||!r.isAlive())return false;
        var w=(ServerLevel)r.level();
        Branch arm=r.branch();
        boolean sea=arm==Branch.MARINE,air=flying(arm);
        if(!sea&&!air&&arm!=Branch.CAVALRY)return false;
        r.remount=r.tickCount+40;
        var start=r.blockPosition();
        var at=sea?shore(w,start,target,patrol):start;
        if(at==null||!Watch.loaded(w,at,3))return false;
        if(sea&&at.distToCenterSqr(r.position())>12){
            // Approach an actual shore. Never board through a wall.
            if(!corridor(w,r))return false;
            BlockPos shore=null;
            for(var d:CARDINAL)for(int n=2;n<=3;n++){
                var land=at.relative(d,n);
                if(Watch.clear(w,land)&&(shore==null||r.distanceToSqr(Vec3.atCenterOf(land))<r.distanceToSqr(Vec3.atCenterOf(shore))))shore=land;
            }
            if(shore!=null&&r.getNavigation().moveTo(shore.getX()+.5,shore.getY(),shore.getZ()+.5,1))
                r.remount=r.boarding=r.tickCount+18;
            return false;
        }
        if(sea&&!visible(w,r,at))return false;
        if(air&&(r.arrows==0||!w.canSeeSky(at.above(3))))return false;
        Entity body;
        Method setFlying=null;
        if(arm==Branch.CAVALRY){
            var horse=EntityType.HORSE.create(w);if(horse==null)return false;
            horse.setTamed(true);body=horse;
        }else{
            String key=sea?"hippocampus":arm==Branch.HIPPOGRYPH?"hippogryph":"amphithere";
            var type=animal(key);
            body=type==null?null:type.create(w);
            if(body instanceof TamableAnimal beast){
                beast.setTame(true);beast.setOwnerUUID(r.getUUID());
                if(air)try{
                    setFlying=body.getClass().getMethod("setFlying",boolean.class);
                    setFlying.invoke(body,true);beast.setNoGravity(true);
                }catch(ReflectiveOperationException ex){r.assignBranch(Branch.MARKSMAN);return false;}
            }else if(sea)body=new Launch(w);
            else{r.assignBranch(Branch.MARKSMAN);return false;}
        }
        body.moveTo(at.getX()+.5,at.getY()+(sea?-.18:.04),at.getZ()+.5,r.getYRot(),0);
        var space=body.getBoundingBox().expandTowards(0,1.85,0);
        if(!w.getWorldBorder().isWithinBounds(space)||w.getBlockCollisions(body,space).iterator().hasNext()||
                !w.getEntitiesOfClass(LivingEntity.class,space,e->e!=r&&e.isAlive()&&!e.isSpectator()).isEmpty())return false;
        body.getPersistentData().putBoolean(MARK,true);
        var pilot=new WarMounts(r,body,setFlying);
        if(body instanceof Mob mob){
            mob.removeFreeWill();mob.setCanPickUpLoot(false);mob.setPersistenceRequired();
            mob.goalSelector.addGoal(0,pilot);
        }else if(body instanceof Launch launch)launch.pilot=pilot;
        if(!w.addFreshEntity(body))return false;
        r.getNavigation().stop();r.column=pilot;
        if(!r.startRiding(body,true)){pilot.retire();return false;}
        if(sea){
            pilot.port=at;pilot.buoy=pilot.channel(at,target);
        }
        return true;
    }
    private static boolean visible(ServerLevel w,Human r,BlockPos target){
        var ray=new ClipContext(r.getEyePosition(),Vec3.atCenterOf(target).add(0,.4,0),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,r);
        return w.clip(ray).getType()==HitResult.Type.MISS;
    }
    static boolean corridor(ServerLevel w,Mob walker){
        int range=Mth.ceil(walker.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE));
        return Watch.loaded(w,walker.blockPosition(),range+8);
    }
    private BlockPos channel(BlockPos start,BlockPos target){
        var best=start;
        for(var face:CARDINAL){
            var p=start;
            for(int n=1;n<=12;n++){
                var q=p.relative(face);
                if(!waterMark(level,q))break;
                p=q;
            }
            if(start.distSqr(p)>start.distSqr(best)||start.distSqr(p)==start.distSqr(best)&&
                    p.distSqr(target)<best.distSqr(target))best=p;
        }
        return best;
    }
    // Boat has no GoalSelector. Its private pilot uses the same order as the
    // rider. A fall or a hit must never turn this vehicle into free planks.
    private static final class Launch extends Boat {
        WarMounts pilot;
        Launch(ServerLevel level){super(EntityType.BOAT,level);}
        @Override public void tick(){pilot.tick();if(!isRemoved())super.tick();}
        @Override public boolean hurt(DamageSource source,float amount){return false;}
        @Override protected void checkFallDamage(double dy,boolean floor,BlockState state,BlockPos pos){}
    }
    @Override public boolean canUse(){return true;}
    @Override public boolean canContinueToUse(){return true;}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    private void retire(){
        if(rider.column==this){
            rider.column=null;rider.remount=rider.tickCount+100;
            if(rider.getVehicle()==vehicle)rider.removeVehicle();
        }
        if(!vehicle.isRemoved())vehicle.discard();
    }
    private boolean linked(){
        return rider.column==this&&rider.isAlive()&&!rider.isRemoved()&&rider.getVehicle()==vehicle&&
            rider.guard()&&!rider.resident()&&vehicle.isAlive()&&!vehicle.isRemoved()&&
            rider.level()==level&&vehicle.level()==level;
    }
    // Forge also calls onRemovedFromWorld while it is iterating a hidden
    // section. Defer removal until after that traversal and drop both views:
    // neither the pilot nor its mount belongs in an entity-region file.
    private void untrack(){
        if(retiring)return;
        retiring=true;
        var server=level.getServer();
        server.tell(new TickTask(server.getTickCount(),()->{
            if(rider.column!=this)return;
            retire();
            if(rider.isAlive()&&!rider.isRemoved())rider.discard();
        }));
    }
    static void leave(Human r){
        if(r.column==null)return;
        if(r.isRemoved())r.column.retire();else r.column.untrack();
    }
    static BlockPos position(Human r){
        var p=r.column;
        if(p==null)return r.blockPosition();
        var foot=p.vehicle.blockPosition();
        if(p.sea)return foot.atY(p.port.getY());
        if(p.air){
            var ground=Frontier.ground(p.level,foot.getX(),foot.getZ());
            if(ground!=null)return ground;
        }
        return foot;
    }
    static boolean canReturn(ServerLevel w,Army.Guard g,BlockPos point){
        var type=branch(g.post,g.role,ice());
        if(type==Branch.MARINE)return waterMark(w,point);
        return flying(type)&&g.arrows>0&&w.canSeeSky(point)&&w.getBlockState(point).isAir()&&w.getBlockState(point.above()).isAir();
    }
    static void check(Human r){
        if(r.column!=null&&!r.column.linked())r.column.retire();
    }
    static void halt(Human r){
        if(r.column==null)return;
        var p=r.column;
        p.aim=null;p.charging=false;p.reroute=0;
        if(p.vehicle instanceof Mob mob)mob.getNavigation().stop();
        p.vehicle.setDeltaMovement(Vec3.ZERO);
    }
    private void direct(BlockPos pos,double speed,boolean attack){
        aim=pos.immutable();pace=speed;charging=attack;landing=false;expires=vehicle.tickCount+30;
    }
    private double distance(BlockPos at){
        double x=at.getX()+.5-vehicle.getX(),z=at.getZ()+.5-vehicle.getZ();
        return x*x+z*z;
    }
    private boolean shoreline(BlockPos land){
        if(!sea||waterMark(level,land)||!Watch.loaded(level,land,2)||!Watch.clear(level,land)||
                distance(land)>8||Math.abs(land.getY()-vehicle.getY())>2.1)return false;
        var stand=new AABB(land).expandTowards(0,.85,0).deflate(.13,0,.13);
        if(!level.getWorldBorder().isWithinBounds(stand)||!visible(level,rider,land)||
           !level.getEntities(rider,stand,e->e!=vehicle&&e.isAlive()&&!e.isSpectator()).isEmpty())return false;
        retire();rider.moveTo(land.getX()+.5,land.getY()+.02,land.getZ()+.5,rider.getYRot(),0);
        rider.fallDistance=0;
        return true;
    }
    // A wide boat can touch the bank at a shallow angle while the point
    // straight ahead is still water. Look only on the near side, within reach.
    private boolean beach(){
        if(waterMark(level,aim))return false;
        var center=vehicle.blockPosition().atY(port.getY());
        for(int n=1;n<=2;n++)for(var face:CARDINAL){
            var land=center.relative(face,n);
            if(land.distSqr(aim)<center.distSqr(aim)&&shoreline(land))return true;
        }
        return false;
    }
    // The last metres to a depot always use the existing on-foot delivery
    // check. Hovering over a roof is never evidence of a physical hand-off.
    static boolean land(Human r,BlockPos target){
        var pilot=r.column;
        if(pilot==null)return false;
        if(pilot.sea){
            if(pilot.shoreline(target))return false;
            pilot.direct(target,.9,false);return true;
        }
        var at=pilot.vehicle.blockPosition();
        if(pilot.air){
            var floor=Frontier.ground(pilot.level,at.getX(),at.getZ());
            if(floor==null||Math.abs(floor.getY()-target.getY())>2){
                pilot.direct(target,.8,false);return true;
            }
            if(pilot.vehicle.getY()-floor.getY()>1.25){
                pilot.direct(floor,.65,false);pilot.landing=true;return true;
            }
        }
        pilot.retire();return false;
    }
    // An already approved destination supplied by the field / alarm owner.
    static boolean rally(Human r,BlockPos target){
        if(!launch(r,target,false))return false;
        if(r.column.shoreline(target))return false;
        r.column.direct(target,1.1,false);return true;
    }
    static boolean march(Human r,Army.Guard g,Army.Order o,BlockPos target,double speed){
        if(!launch(r,target,false)){
            if(r.tickCount<r.boarding){g.state=Army.State.MARCHING;return true;}
            return false;
        }
        var unit=r.column;
        if(unit.shoreline(target))return false;
        if(!Watch.loaded(unit.level,target,3)){
            halt(r);g.state=Army.State.BLOCKED;return true;
        }
        unit.direct(target,speed,false);
        boolean there=unit.distance(target)<=2.25&&(unit.air||Math.abs(target.getY()-unit.vehicle.getY())<2);
        g.stalls=0;
        g.state=there?Army.State.ARRIVED:o.task==Army.Task.RELEASE?Army.State.RETURNING:Army.State.MARCHING;
        return true;
    }
    static boolean patrol(Human r){
        if(!r.enlisted||r.order.job!=GuardOrder.Job.POST)return false;
        var target=r.arrived?r.start:r.end;
        if(!launch(r,target,true))return false;
        var unit=r.column;
        if(unit.sea)target=r.arrived?unit.port:unit.buoy;
        if(r.idle>0){r.idle--;return true;}
        if(unit.distance(target)<3){
            r.arrived=!r.arrived;
            r.idle=r.sortie?8:24+r.getRandom().nextInt(25);
            unit.direct(target,0,false);return true;
        }
        unit.direct(target,r.sortie?1:.74,false);
        return true;
    }
    static void fight(Human r,LivingEntity enemy){
        if(!r.enlisted||!r.opponent(enemy))return;
        if(r.branch()==Branch.SHIELD&&r.getOffhandItem().is(Items.SHIELD)){
            double gap=r.distanceToSqr(enemy);
            if(gap>8&&gap<11*11){
                r.getLookControl().setLookAt(enemy,45,30);
                if(!r.isUsingItem())r.startUsingItem(InteractionHand.OFF_HAND);
            }else if(r.isBlocking())r.stopUsingItem();
            return;
        }
        if(!launch(r,enemy.blockPosition(),false))return;
        var unit=r.column;
        double distance=r.distanceToSqr(enemy);
        if(unit.air&&!r.ranged()){
            unit.direct(enemy.blockPosition(),.7,false);return;
        }
        unit.direct(enemy.blockPosition(),r.ranged()&&distance<10*10?0:1.30,true);
        if(r.ranged()||distance>11||r.tickCount<unit.strike||!r.hasLineOfSight(enemy))return;
        r.getLookControl().setLookAt(enemy,40,30);
        r.swing(InteractionHand.MAIN_HAND);
        unit.strike=r.tickCount+22;
        if(r.doHurtTarget(enemy)&&!unit.sea&&unit.vehicle.getDeltaMovement().horizontalDistanceSqr()>.05)
            enemy.knockback(.7,r.getX()-enemy.getX(),r.getZ()-enemy.getZ());
    }
    @Override public void tick(){
        if(!linked()){retire();return;}
        if(aim==null||vehicle.tickCount>expires||!Watch.loaded(level,vehicle.blockPosition(),3)){
            halt(rider);return;
        }
        if(vehicle instanceof Mob mob&&mob.getTarget()!=null)mob.setTarget(null);
        if(air||sea)steer();
        else{
            var nav=((Mob)vehicle).getNavigation();
            if(pace==0||distance(aim)<(charging?3.25:1.1)){nav.stop();return;}
            if(vehicle.tickCount<reroute)return;
            reroute=vehicle.tickCount+12;
            var pos=Vec3.atBottomCenterOf(aim);
            var delta=pos.subtract(vehicle.position());
            if(delta.lengthSqr()>16*16)pos=vehicle.position().add(delta.normalize().scale(16));
            if(Watch.loaded(level,BlockPos.containing(pos),8)&&corridor(level,(Mob)vehicle))
                nav.moveTo(pos.x,pos.y,pos.z,pace*(charging?1.6:1.25));
            else nav.stop();
        }
    }
    // A real living mount still uses vanilla movement and collision. Check
    // headroom for its passenger and climb at walls, never write world blocks.
    private void steer(){
        double x=aim.getX()+.5-vehicle.getX(),z=aim.getZ()+.5-vehicle.getZ();
        double d=Math.hypot(x,z);
        double speed=pace==0||d<1.05?0:Math.min(d,pace*(air?.39:.31));
        double vx=x/Math.max(1,d)*speed,vz=z/Math.max(1,d)*speed;
        if(d>1)vehicle.setYRot(Mth.approachDegrees(vehicle.getYRot(),(float)Math.toDegrees(Math.atan2(-x,z)),24));
        var box=vehicle.getBoundingBox().expandTowards(0,1.8,0);
        double dy=0;
        if(air){
            if(vehicle.tickCount%12==0)try{fly.invoke(vehicle,true);}catch(ReflectiveOperationException ex){retire();return;}
            boolean blocked=level.getBlockCollisions(vehicle,box.move(vx*4,0,vz*4)).iterator().hasNext();
            var target=rider.getTarget();
            boolean duel=charging&&target!=null&&target.isPassenger();
            double altitude=duel?target.getVehicle().getY():aim.getY()+(!landing&&rider.ranged()?5:0);
            if(blocked&&vehicle.getY()<altitude+13){altitude=vehicle.getY()+1;vx=0;vz=0;}
            dy=Mth.clamp((altitude-vehicle.getY())*.27,-.35,.36);
            if(dy<0&&level.getBlockCollisions(vehicle,box.move(vx*4,-.8,vz*4)).iterator().hasNext())dy=0;
            if(!rider.ranged()&&vehicle.onGround()){retire();return;}
            vehicle.setNoGravity(true);
        }else{
            var ahead=BlockPos.containing(vehicle.getX()+vx*4,port.getY(),vehicle.getZ()+vz*4);
            if(!waterMark(level,ahead)){
                if(shoreline(ahead))return;
                vx=0;vz=0;
                if(!charging)rider.arrived=!rider.arrived;
            }
            if(vehicle instanceof Launch boat)boat.setPaddleState(speed>0,speed>0);
            else dy=Mth.clamp((port.getY()-.20-vehicle.getY())*.28,-.14,.14);
        }
        var move=new Vec3(vx,dy,vz);
        if(!level.getWorldBorder().isWithinBounds(box.move(move))||
           level.getBlockCollisions(vehicle,box.move(move)).iterator().hasNext()){
            if(sea&&beach())return;
            move=Vec3.ZERO;
        }
        vehicle.setDeltaMovement(move);
        vehicle.fallDistance=0;
    }
}
