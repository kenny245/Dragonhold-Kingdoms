package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.network.chat.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.network.protocol.Packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** One registered entity. Switching duty never replaces the body. */
public final class Human extends HumanBase implements Uniform {
    private static final int WATCH=512, CREW=1024, FREIGHT=2048, FACTOR=4096;
    People.Person person;
    long ticket;
    String source;
    private boolean reserve;
    WarMounts column;
    boolean enlisted;
    int remount,boarding;
    long overlookOrder;
    BlockPos overlook;
    private static final WarMounts.Branch[] BRANCHES=WarMounts.Branch.values();
    void assignBranch(WarMounts.Branch arm){
        entityData.set(COLORS,(entityData.get(COLORS)&~(7<<13))|((arm.ordinal()+1)<<13));
    }
    public WarMounts.Branch branch(){
        int code=entityData.get(COLORS)>>13&7;
        return code==0?(duty()==RANGER?WarMounts.Branch.MARKSMAN:WarMounts.Branch.SHIELD):BRANCHES[code-1];
    }
    private Component civilianName;
    final Routine day=new Routine();
    void localWatch(int nation,boolean serve){
        if(reserve==serve)return;
        getNavigation().stop();setTarget(null);
        reserve=serve;
        if(serve){
            civilianName=getCustomName();
            start=end=blockPosition().immutable();seek=0;
            entityData.set(COLORS,WATCH|nation|(GUARD<<4)|((getUUID().hashCode()&3)<<6));
            setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STONE_SWORD));
            setDropChance(EquipmentSlot.MAINHAND,0);
        }else{
            order.clear(this);entityData.set(COLORS,0);
            setCustomName(civilianName);civilianName=null;
            setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
    }
    static Human create(ServerLevel world){
        return Kingdoms.HUMAN.get().create(world);
    }
    public boolean guard(){return (entityData.get(COLORS)&WATCH)!=0;}
    public boolean crew(){return (entityData.get(COLORS)&CREW)!=0;}
    public static boolean guard(Entity e){return e instanceof Human h&&h.guard();}
    public static boolean crew(Entity e){return e instanceof Human h&&h.crew();}
    boolean resident(){return !crew()&&(!guard()||reserve);}
    static final int CAPTAIN=0,GUARD=1,RANGER=2;
    private static final EntityDataAccessor<Integer> COLORS=SynchedEntityData.defineId(Human.class,EntityDataSerializers.INT);
    final GuardOrder order=new GuardOrder();
    static final String[] RANK={"旗尉","卫士","弓手"};
    BlockPos start=BlockPos.ZERO,end=BlockPos.ZERO;
    int slot=-1,campaign,company,member=-1,convoy,rival=-1;
    boolean sortie,arrived,route;
    Human[] party;
    long orderExpiry,provokedUntil;
    private UUID provokedBy;
    void provoke(ServerPlayer p,long until){provokedBy=p.getUUID();provokedUntil=until;}
    boolean isProvokedBy(Player p){return p.getUUID().equals(provokedBy)&&level().getGameTime()<=provokedUntil;}
    private boolean fieldEnemy(Player p){
        if(FieldCommand.combatant(this,p))return true;
        return campaign!=0&&p instanceof ServerPlayer sp&&Court.actual(sp)&&GuardOrder.inside(this,p.blockPosition(),56)
            &&Court.sees(this,p,34)&&(Watch.atWar(level(),house(),Crown.HOME)||isProvokedBy(p));
    }
    int idle,stuck,seek;
    private int skipped,retry;
    int arrows=32;
    boolean ranged(){return duty()==RANGER&&arrows>0;}
    Human(EntityType<? extends Human> type,Level level){
        super(type,level);
        setCanPickUpLoot(false);
        setPathfindingMalus(BlockPathTypes.WATER,-1);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE,-1);
        setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE,-1);
        getNavigation().setCanFloat(true);
        if(getNavigation() instanceof GroundPathNavigation ground)
            ground.setCanOpenDoors(true);
    }
    public static AttributeSupplier.Builder stats(){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.FOLLOW_RANGE,32)
            .add(Attributes.MOVEMENT_SPEED,.267).add(Attributes.ATTACK_DAMAGE,1)
            .add(Attributes.ARMOR,0).add(Attributes.KNOCKBACK_RESISTANCE,0);
    }
    @Override protected void defineSynchedData(){
        super.defineSynchedData();entityData.define(COLORS,0);
    }
    void uniform(){
        if(guard())entityData.set(COLORS,(entityData.get(COLORS)&~192)|((getUUID().hashCode()&3)<<6));
    }
    public int house(){return entityData.get(COLORS)&15;}
    public int duty(){return guard()?(entityData.get(COLORS)>>4)&3:-1;}
    public int visage(){return (entityData.get(COLORS)>>6)&3;}
    public boolean onPatrol(){return sortie;}
    @Override public Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public boolean canBeLeashed(Player p){return false;}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean removeWhenFarAway(double d){return false;}
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public boolean shouldBeSaved(){return resident()&&super.shouldBeSaved();}
    @Override protected PathNavigation createNavigation(Level world){
        return new StreetNavigation(this,world);
    }
    static final class StreetNavigation extends GroundPathNavigation {
        StreetNavigation(Human h,Level world){super(h,world);}
        boolean ready(){return canUpdatePath();}
        @Override public void stop(){
            super.stop();
            // Vanilla clears the path but can still recreate it on a later
            // tick after rapid block changes, even after a job was paused.
            hasDelayedRecomputation=false;
        }
        @Override protected PathFinder createPathFinder(int limit){
            nodeEvaluator=new MarketLife.Walker();
            nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator,limit);
        }
        // Same eight-block navigation margin as vanilla's multi-goal
        // overload, but bounded by the corridor actually loaded.
        net.minecraft.world.level.pathfinder.Path approach(Set<BlockPos> stands,int range){
            return createPath(stands,8,false,0,range);
        }
    }
    @Override public boolean isPushable(){
        return resident()&&!guard()&&!isSleeping()&&day!=null&&day.visitor==null&&super.isPushable();
    }
    void civilGoals(boolean enabled){
        goalSelector.setControlFlag(Goal.Flag.MOVE,enabled);
        goalSelector.setControlFlag(Goal.Flag.LOOK,enabled);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new Shoot());
        goalSelector.addGoal(2,new MeleeAttackGoal(this,1.10,true){
            @Override public boolean canUse(){return column==null&&!ranged()&&getTarget()!=null&&opponent(getTarget())&&super.canUse();}
            @Override public boolean canContinueToUse(){return column==null&&!ranged()&&getTarget()!=null&&opponent(getTarget())&&super.canContinueToUse();}
            @Override protected double getAttackReachSqr(LivingEntity target){
                var arm=branch();
                return arm==WarMounts.Branch.PIKE||arm==WarMounts.Branch.MARINE?9:super.getAttackReachSqr(target);
            }
        });
        goalSelector.addGoal(3,new OpenDoorGoal(this,true));
        goalSelector.addGoal(5,new LookAtPlayerGoal(this,Player.class,6f,.04f));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
    }
    void muster(int faction,int role,int number,BlockPos a,BlockPos b,boolean field){
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(24);
        getAttribute(Attributes.ARMOR).setBaseValue(4);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.08);
        setHealth(24);
        start=a.immutable();end=b.immutable();slot=number;sortie=field;
        int face=Math.floorMod(number*31+faction*13+(int)(a.asLong()>>16),4);
        entityData.set(COLORS,WATCH|faction|(role<<4)|(face<<6));
        int banner=Watch.banner(level(),faction);
        var c=Crown.of(banner);
        TextColor ink=TextColor.fromRgb(c.contrast());
        setCustomName(Component.translatable("dragonkingdoms.atlas.regiment."+banner).append(" · ")
            .append(Component.translatable("dragonkingdoms.army.role."+role)).withStyle(s->s.withColor(ink)));
        double dx=b.getX()-a.getX(),dz=b.getZ()-a.getZ();
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
        moveTo(a.getX()+.5,a.getY()+.02,a.getZ()+.5,yaw,0);
        setYHeadRot(yaw);setYBodyRot(yaw);
        setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(role==RANGER?Items.BOW:role==GUARD?Items.STONE_SWORD:Items.IRON_SWORD));
        if(role!=RANGER)setItemSlot(EquipmentSlot.OFFHAND,Devices.shield(banner));
        setDropChance(EquipmentSlot.MAINHAND,0);setDropChance(EquipmentSlot.OFFHAND,0);
        if(role==CAPTAIN){
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(32);
            getAttribute(Attributes.ARMOR).setBaseValue(7);setHealth(32);
        }
        idle=field?10+number%7:20+Math.floorMod(number*13,70);
        seek=Math.floorMod(number,13);
    }
    /** A paired field patrol disperses after peace. Personal writs, fixed
     * posts and migration escorts have their own duties and lifetimes. */
    boolean dismissedPatrol(){
        return rival>=0&&order.job==GuardOrder.Job.POST&&!Watch.atWar(level(),house(),rival);
    }
    void reviewOpponent(){
        if((Human.guard(getTarget())||getTarget() instanceof Player)&&!opponent(getTarget())){
            setTarget(null);stopUsingItem();navigation.stop();stuck=0;
        }
    }
    @Override public boolean isAlliedTo(Entity other){
        if(!guard())return super.isAlliedTo(other);
        if(other instanceof Human r&&r.guard())return !Watch.atWar(level(),house(),r.house());
        if(other instanceof Player p)return house()!=Crown.WOLVES&&!opponent(p);
        return super.isAlliedTo(other);
    }
    // One predicate for acquisition, pursuit, melee and arrows in flight.
    boolean opponent(Entity e){
        if(!guard()||!isAlive()||isRemoved()||isSleeping()||isBaby()||person!=null&&!person.current(ticket)||
            e==null||e==this||!e.isAlive()||e.isRemoved()||e.level()!=level())return false;
        if(e instanceof Human r&&r.guard())return Watch.atWar(level(),house(),r.house());
        if(e instanceof Player p)return house()!=Crown.WOLVES?order.permitted(this,p)||fieldEnemy(p):!p.isCreative()&&!p.isSpectator()
                &&Math.max(Math.abs(p.getX()),Math.abs(p.getZ()))>475&&(ranged()||Math.abs(p.getY()-getY())<=3.5);
        var mount=Aerie.body(e);
        var rider=WarMounts.rider(mount);
        if(rider!=null)return rider!=this&&Watch.atWar(level(),house(),rider.house());
        if(house()==Crown.WOLVES||!(e instanceof Mob threat)||protectedAnimal(e)||super.isAlliedTo(e))return false;
        // The archer handles a live fuse without bringing it into the crowd.
        if(e instanceof Creeper&&!ranged())return false;
        var court=Watch.court(level());
        // Neither a recent attack nor a stale target makes a carcass fightable.
        boolean dragon=Court.wildDragon(threat);
        if(dragon&&!Court.dragonAlive(threat))return false;
        if(!dragon&&!hostileOther(threat)&&(court==null||!court.attacked(e,house()))){
            var victim=threat.getTarget();
            if(court==null||!Court.citizen(victim))return false;
            var home=court.map.home(victim);
            if(home==null||home.house()!=house())return false;
        }
        if(!sortie||convoy==0)return true;
        // Keep a moving screen around actual migrants; an unrelated monster in
        // the distance, even on the same road, cannot pull the escort away.
        if(party==null||distanceToSqr(e)>(dragon?32*32:20*20))return false;
        for(Human civilian:party)if(civilian!=null&&civilian.isAlive()&&!civilian.isRemoved()&&
            civilian.project==convoy&&civilian.house()==house()&&distanceToSqr(civilian)<=24*24){
            int r=dragon?28:threat.getTarget()==civilian?14:duty()==CAPTAIN?7:10;
            if(civilian.distanceToSqr(e)<=r*r)return true;
        }
        return false;
    }
    private static boolean protectedAnimal(Entity e){
        return Court.citizen(e)||e instanceof AbstractGolem||e instanceof TamableAnimal pet&&pet.isTame()
            ||e instanceof AbstractHorse horse&&horse.isTamed();
    }
    static boolean hostileMob(Entity e){
        if(!(e instanceof Mob m)||protectedAnimal(e))return false;
        return Court.wildDragon(m)?Court.dragonAlive(m):hostileOther(m);
    }
    private static boolean hostileOther(Mob m){
        if(m instanceof NeutralMob||m instanceof Piglin)
            return Court.citizen(m.getTarget())||m.getTarget() instanceof Player;
        return m instanceof net.minecraft.world.entity.monster.Enemy||m.getType().getCategory()==MobCategory.MONSTER;
    }
    @Override public boolean canAttack(LivingEntity victim){return opponent(victim)&&super.canAttack(victim);}
    @Override public boolean doHurtTarget(Entity victim){return opponent(victim)&&hasLineOfSight(victim)&&super.doHurtTarget(victim);}
    @Override public void setTarget(LivingEntity t){super.setTarget(t!=null&&opponent(t)?t:null);}
    private static boolean aerialTarget(Entity e){
        return Court.wildDragon(e)||Aerie.dragon(e)||Aerie.knight(e);
    }
    private boolean nearRoute(Entity e){
        if(e instanceof Player p&&house()!=Crown.WOLVES)return order.permitted(this,p)||fieldEnemy(p);
        double leash=aerialTarget(e)?44:sortie?53:27;
        return start.distToCenterSqr(e.position())<=leash*leash||end.distToCenterSqr(e.position())<=leash*leash||
            WarAlarm.holds(this,e.blockPosition(),(int)leash);
    }
    @Override protected void customServerAiStep(){
        var court=Watch.court(level());
        if(court==null||!Life.tick(court.watch,this))return;
        if(crew()){
            if(freight!=0&&day.visitor!=null&&day.visitUntil>level().getGameTime()){
                var player=court.player(day.visitor);
                if(player!=null&&distanceToSqr(player)<=36){
                    getLookControl().setLookAt(player,30,25);updated=tickCount;return;
                }
                day.visitor=null;
            }
            crewStep();return;
        }
        if(!guard())return;
        WarMounts.enlist(this,court.watch);
        LivingEntity target=getTarget();
        if(order.hunting()&&(!(target instanceof Player p)||!order.permitted(this,p))){
            order.lost(this,level().getGameTime());target=getTarget();
        }
        if(FieldCommand.step(this))return;
        if(target!=null&&(!opponent(target)||distanceToSqr(target)>(aerialTarget(target)?38*38:30*30)||!nearRoute(target))){
            setTarget(null);navigation.stop();target=null;
        }
        if(target!=null){
            WarMounts.fight(this,target);
            if((tickCount+getId())%35==0&&!order.hunting()&&column==null){
                var path=navigation.getPath();
                boolean hitting=ranged()?distanceToSqr(target)<=rangeSquared(target):
                    getLastHurtMob()==target&&tickCount-getLastHurtMobTimestamp()<=35;
                boolean blocked=!getSensing().hasLineOfSight(target)||
                    !hitting&&(navigation.isDone()||path!=null&&!path.canReach());
                stuck=blocked?stuck+1:0;
                if(stuck>=4){
                    // A visible flyer or a mob behind a fence cannot monopolize a post.
                    skipped=target.getId();retry=tickCount+60;
                    setTarget(null);navigation.stop();target=null;seek=0;
                }
            }
            // Actual harm resets seek, allowing a fresh rescue to interrupt a chase.
            if(target!=null&&(seek>0||target instanceof Player||court.attacked(target,house())))return;
        }
        if(--seek<=0){
            seek=8+Math.floorMod(getId(),6);
            double rad=sortie?23:22;
            LivingEntity choice=null;
            double d=Double.MAX_VALUE;
            boolean defending=target!=null;
            int height=ranged()&&court.watch.frontier!=null&&court.watch.frontier.aerie.airborne()?28:16;
            for(var mob:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(28,height,28),this::opponent)){
                if(mob.getId()==skipped&&tickCount<retry)continue;
                double check=distanceToSqr(mob);
                boolean urgent=court.attacked(mob,house());
                if(check>(aerialTarget(mob)?28*28:rad*rad)||defending&&!urgent||urgent==defending&&check>=d)continue;
                if(nearRoute(mob)&&canAttack(mob)&&getSensing().hasLineOfSight(mob)){
                    choice=mob;d=check;defending=urgent;
                }
            }
            if(choice!=null){
                setTarget(choice);navigation.stop();stuck=0;
                WarMounts.fight(this,choice);
                if(sortie&&choice instanceof Human other&&other.guard())Watch.engaged(this,other);
                return;
            }
            if(target!=null)return;
        }
        if(enlisted&&branch()==WarMounts.Branch.SHIELD&&isUsingItem())stopUsingItem();
        if(order.move(this)){
            if(column!=null&&order.aim!=null&&order.job!=GuardOrder.Job.POST)WarMounts.rally(this,order.aim);
            return;
        }
        if(WarMounts.patrol(this))return;
        if(--idle>0||!navigation.isDone())return;
        BlockPos dest=arrived?start:end;
        if(dest.distToCenterSqr(position())<3.8){
            arrived=!arrived;
            idle=sortie?14:level().isNight()?20+getRandom().nextInt(35):45+getRandom().nextInt(96);
            return;
        }
        // Split long walks into short legs, never search across unloaded terrain.
        double dx=dest.getX()+.5-getX(),dz=dest.getZ()+.5-getZ();
        double f=Math.min(1,14/Math.max(.1,Math.hypot(dx,dz)));
        var next=BlockPos.containing(getX()+dx*f,dest.getY(),getZ()+dz*f);
        idle=sortie?27:54;
        if(!Watch.loaded((ServerLevel)level(),next,12))return;
        if(!navigation.moveTo(next.getX()+.5,next.getY(),next.getZ()+.5,sortie?.94:.62)){
            arrived=!arrived;idle+=55;
        }
    }
    @Override public InteractionResult mobInteract(Player p,InteractionHand hand){
        if(crew())return crewTalk(p,hand);
        if(!guard())return InteractionResult.sidedSuccess(level().isClientSide);
        if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().isEmpty()||!isAlive())return InteractionResult.PASS;
        if(!level().isClientSide){
            var law=Watch.court(level());
            if(law!=null&&p instanceof ServerPlayer viewer&&law.response.speak(Human.this,viewer))
                return InteractionResult.sidedSuccess(false);
            var c=Crown.of(Watch.banner(level(),house()));
            String line=house()==0
                ? "「"+c.motto()+"」陛下，"+RANK[duty()]+"正在当值，城中一切安好。"
                : c.name()+" · "+RANK[duty()]+"：「"+c.motto()+"」";
            p.displayClientMessage(Component.literal(line).withStyle(s->s.withColor(TextColor.fromRgb(c.contrast()))),true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private int rangeSquared(LivingEntity t){
        return aerialTarget(t)?26*26:order.hunting()?24*24:
            enlisted&&branch()==WarMounts.Branch.MARKSMAN?21*21:15*15;
    }
    private final class Shoot extends Goal {
        int cool,shift;
        private boolean lane(LivingEntity t){
            Vec3 a=getEyePosition(),b=t.getEyePosition().add(0,-.42,0);
            var units=level().getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(.7),
                    e->e!=Human.this&&e!=getVehicle()&&e!=t&&e.isAlive()&&!opponent(e));
            for(var e:units)if(e.getBoundingBox().inflate(.43).clip(a,b).isPresent())return false;
            return true;
        }
        private void reposition(LivingEntity t){
            stopUsingItem();
            if(--shift>0)return;
            shift=14;
            var delta=t.position().subtract(position()).normalize();
            int sign=(tickCount/14+getId())%2==0?1:-1;
            for(int side:new int[]{sign,-sign}){
                BlockPos b=BlockPos.containing(getX()-delta.z*3*side,getY(),getZ()+delta.x*3*side);
                ServerLevel w=(ServerLevel)level();
                if(!Watch.loaded(w,b,5)||!Watch.clear(w,b))continue;
                if(navigation.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,1.04))return;
            }
        }
        Shoot(){setFlags(EnumSet.of(Goal.Flag.MOVE,Goal.Flag.LOOK));}
        @Override public boolean canUse(){return ranged()&&getTarget()!=null&&opponent(getTarget());}
        @Override public boolean canContinueToUse(){return canUse();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void stop(){stopUsingItem();navigation.stop();}
        @Override public void tick(){
            var t=getTarget();
            if(t==null||!opponent(t))return;
            getLookControl().setLookAt(t,32,25);
            if(distanceToSqr(t)>rangeSquared(t)||!getSensing().hasLineOfSight(t)){
                stopUsingItem();
                if(column==null&&(tickCount+getId())%21==0)navigation.moveTo(t,1.0);
                return;
            }
            if(!lane(t)){reposition(t);return;}
            navigation.stop();
            if(cool>0){cool--;return;}
            if(!isUsingItem())startUsingItem(InteractionHand.MAIN_HAND);
            if(getTicksUsingItem()>=19){
                stopUsingItem();cool=21+getRandom().nextInt(12);
                var arrow=new WatchArrow((ServerLevel)level(),Human.this);
                double x=t.getX()-getX(),z=t.getZ()-getZ(),y=t.getY(.51)-arrow.getY();
                boolean dragon=aerialTarget(t);
                if(Aerie.dragon(t)||Aerie.knight(t)){
                    // Predict a short arc from the last physical step. No lead
                    // on a teleport, spawn or section jump.
                    double ahead=Math.min(12,distanceTo(t)/2.15);
                    if(t.distanceToSqr(t.xo,t.yo,t.zo)<1){
                        x+=(t.getX()-t.xo)*ahead;z+=(t.getZ()-t.zo)*ahead;
                        y+=(t.getY()-t.yo)*ahead;
                    }
                }
                if(!aimArrow(arrow,x,y,z,dragon))return;
                if(!level().addFreshEntity(arrow))return;
                FieldCommand.shot(Human.this);
                playSound(SoundEvents.ARROW_SHOOT,.62f,.94f+random.nextFloat()*.13f);
            }
        }
    }
    static boolean aimArrow(Projectile arrow,double dx,double dy,double dz,boolean dragon){
        double vx=dx,vy=dy+Math.hypot(dx,dz)*(dragon?.11:.15),vz=dz;
        double len=Math.sqrt(vx*vx+vy*vy+vz*vz);
        if(!Double.isFinite(len)||!(len>1.0E-4)){
            arrow.discard();
            return false;
        }
        arrow.shoot(vx,vy,vz,dragon?2.15f:1.58f,dragon?2:3);
        if(!Float.isFinite(arrow.getYRot())||!Float.isFinite(arrow.getXRot())){
            arrow.discard();
            return false;
        }
        return true;
    }
    /** The server projectile keeps vanilla client visuals, cannot harm bystanders or remain in a block. */
    static final class WatchArrow extends Arrow {
        WatchArrow(ServerLevel w,Human owner){super(w,owner);pickup=Pickup.DISALLOWED;setBaseDamage(2.25);}
        @Override protected void onHitEntity(EntityHitResult hit){
            var target=Aerie.body(hit.getEntity());
            if(getOwner() instanceof Human r&&r.guard()&&r.isAlive()&&r.opponent(target))
                super.onHitEntity(target==hit.getEntity()?hit:new EntityHitResult(target,hit.getLocation()));
            discard();
        }
        @Override protected void onHitBlock(BlockHitResult hit){discard();}
        @Override public boolean shouldBeSaved(){return false;}
        @Override public void tick(){if(tickCount>76){discard();return;}super.tick();}
    }

    // The same entity can execute a court reception, local job or journey.
    public static final int SCOUT=0,PORTER=1,CARPENTER=2,MINER=3,FARMHAND=4,LOGGER=5,NOBLE=6,KING=7;
    static final String[] ROLES={"斥候","移民领队","木匠","石工","田工","樵夫","贵族","君主"};
    private BlockPos destination;
    private int pause,refuge;
    private int work;
    int project,journey,traveller=-1;
    int peer;
    long carriage;
    long freight;
    boolean factor,tagged;
    int tradeOrigin;
    StatusNote.Code tripState=StatusNote.Code.CARAVAN_TRAVEL;
    Expanse.LocalLoad assignment; // temporary work order, never the inventory
    int updated;
    private String dispatch="";
    String assignmentText(){return dispatch;}
    public int role(){return crew()?(entityData.get(COLORS)>>4)&7:-1;}
    void caravanRole(boolean leader){
        factor=leader;
        entityData.set(COLORS,(entityData.get(COLORS)&~FACTOR)|FREIGHT|(leader?FACTOR:0));
    }
    public String crewKey(){
        int flags=entityData.get(COLORS);
        return (flags&FREIGHT)==0?"dragonkingdoms.talk.pioneer."+role():
            (flags&FACTOR)!=0?"dragonkingdoms.market.factor":"dragonkingdoms.market.porter";
    }
    String crewTitle(){
        return freight==0?ROLES[role()]:StatusNote.of(factor?StatusNote.Code.CARAVAN_FACTOR:StatusNote.Code.CARAVAN_PORTER).server();
    }
    void hire(int crown,int profession,int id,BlockPos spawn){
        entityData.set(COLORS,CREW|crown|(profession<<4));
        project=id;
        if(profession==NOBLE||profession==KING)goalSelector.addGoal(1,new LookAtPlayerGoal(this,Player.class,6,1));
        moveTo(spawn.getX()+.5,spawn.getY()+.02,spawn.getZ()+.5,0,0);
        setCustomName(Component.translatable("dragonkingdoms.atlas.badge."+Watch.banner(level(),crown)).append(" · ")
            .append(Component.translatable("dragonkingdoms.talk.pioneer."+profession)));
        equip(false);
    }
    void equip(boolean carrying){
        Item item=carrying?switch(role()){
            case LOGGER->Items.OAK_LOG;
            case MINER->Items.COBBLESTONE;
            default->Items.WHEAT;
        }:switch(role()){
            case SCOUT->Items.MAP;
            case NOBLE->Items.WRITABLE_BOOK;
            case KING->Items.GOLDEN_APPLE;
            case CARPENTER->Items.OAK_PLANKS;
            case FARMHAND->Items.STONE_HOE;
            case PORTER->Items.CHEST;
            case MINER->Items.IRON_PICKAXE;
            default->Items.IRON_AXE;
        };
        if(!getMainHandItem().is(item)){
            setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(item));setDropChance(EquipmentSlot.MAINHAND,0);
        }
    }
    boolean hiding(){return tickCount<refuge;}
    void hide(BlockPos at,int ticks){
        updated=tickCount;refuge=tickCount+ticks;work=0;
        dispatch="寻找庇护，暂停作业";destination=at.immutable();pause=0;
    }
    void relay(BlockPos destination,String name){
        hide(destination,38);
        dispatch="正在赶往"+name+"报信";
    }
    void work(BlockPos at,String job,boolean swing){
        if(hiding()){updated=tickCount;return;}
        updated=tickCount;dispatch=job;
        destination=at.immutable();
        if(swing){
            work=8;
            if(!swinging)swing(InteractionHand.MAIN_HAND);
        }
    }
    private void crewStep(){
        if(hiding())updated=tickCount;
        if(tickCount-updated>140){discard();return;}
        if(destination==null)return;
        if(work>0)work--;
        double d=destination.distToCenterSqr(position());
        if(d<10*10&&(peer==0||d>=3))getLookControl().setLookAt(destination.getX()+.5,destination.getY()+.7,destination.getZ()+.5,37,30);
        if(--pause>0)return;
        pause=18+getId()%9;
        if(d<3.0){navigation.stop();return;}
        var server=(ServerLevel)level();
        double frac=Math.min(1,12/Math.max(1,Math.sqrt(d)));
        int x=(int)Math.floor(getX()+(destination.getX()+.5-getX())*frac);
        int z=(int)Math.floor(getZ()+(destination.getZ()+.5-getZ())*frac);
        var at=new BlockPos(x,destination.getY(),z);
        if(!Watch.loaded(server,at,11))return;
        int floor=destination.getY();
        if(!Watch.clear(server,at)){
            BlockPos surf=Frontier.ground(server,x,z);
            if(surf!=null&&Math.abs(surf.getY()-getY())<6)floor=surf.getY();
        }
        navigation.moveTo(x+.5,floor,z+.5,hiding()?1.18:role()<=PORTER?1.13:.89);
    }
    private InteractionResult crewTalk(Player p,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if((role()==NOBLE||role()==KING)&&!p.isShiftKeyDown()){
            if(level().isClientSide){
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->realm.kingdoms.client.Council.openFor(house(),getUUID()));
                return InteractionResult.SUCCESS;
            }
            if(peer!=0&&p instanceof ServerPlayer viewer){
                Frontier f=Watch.border(viewer.serverLevel());
                if(f!=null)f.audience.speak(viewer,this);
            }
            return InteractionResult.SUCCESS;
        }
        if(!level().isClientSide&&p instanceof ServerPlayer viewer&&journey!=0&&p.isShiftKeyDown()){
            Frontier service=Watch.border(viewer.serverLevel());
            if(service!=null&&service.workers.recover(viewer,this))return InteractionResult.SUCCESS;
        }
        if(!level().isClientSide)p.displayClientMessage(Component.literal("§6"+getName().getString()+"  §f"+dispatch),true);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** A crash can leave a pre-death body in an older entity region.
     * Check unbound bodies outside AI (including NoAI). Removing a stale
     * projection never files a second death or drops its old inventory. */
    private boolean staleBody(){
        if(person!=null||!isAlive()||!(level() instanceof ServerLevel world))return false;
        var court=Watch.court(world.getServer().overworld());
        if(court==null)return false;
        var record=court.watch.book.people.get(getUUID());
        if(record==null||record.living())return false;
        discard();return true;
    }
    @Override public void tick(){
        if(!staleBody())super.tick();
        WarMounts.check(this);
    }
    @Override public boolean hurt(DamageSource cause,float amount){
        if(staleBody())return false;
        if(cause.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)&&resident()&&!guard()&&!isPassenger()&&!isVehicle()&&
            level() instanceof ServerLevel server&&Streets.escapeWall(server,this))return false;
        float before=getHealth();
        boolean result=super.hurt(cause,amount);
        if(result&&before>getHealth()&&!level().isClientSide)Life.hurt(this,cause,before-getHealth());
        return result;
    }
    @Override public void removeVehicle(){
        super.removeVehicle();
        WarMounts.check(this);
    }
    @Override public void onRemovedFromWorld(){
        WarMounts.leave(this);
        Life.depart(this);
        super.onRemovedFromWorld();
    }
    @Override public boolean wantsToPickUp(ItemStack stack){return false;}
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(reserve){
            tag.putBoolean("DragonholdReserve",true);
            // A patrol title is presentation, not a change of identity.
            if(civilianName==null)tag.remove("CustomName");
            else tag.putString("CustomName",Component.Serializer.toJson(civilianName));
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        if(tag.getBoolean("DragonholdReserve"))setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        setCanPickUpLoot(false);
    }
}
