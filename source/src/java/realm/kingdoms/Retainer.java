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
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.network.protocol.Packet;

/** A post is persistent, its occupant is not. The marshal musters only the currently visible watch.
 * This avoids long-distance tickets and adding foreign ids to the on-disk entity regions. */
public final class Retainer extends PathfinderMob implements Uniform {
    static final int CAPTAIN=0,GUARD=1,RANGER=2;
    private static final EntityDataAccessor<Integer> COLORS=SynchedEntityData.defineId(Retainer.class,EntityDataSerializers.INT);
    final GuardOrder order=new GuardOrder();
    static final String[] RANK={"旗尉","卫士","弓手"};
    BlockPos start=BlockPos.ZERO,end=BlockPos.ZERO;
    int slot=-1,campaign,company,member=-1,convoy,rival=-1;
    boolean sortie,arrived,route;
    Pioneer[] party;
    long orderExpiry,provokedUntil;
    UUID provokedBy;
    int idle,stuck,seek;
    void provoke(ServerPlayer p,long until){provokedBy=p.getUUID();provokedUntil=until;}
    boolean isProvokedBy(Player p){return provokedBy!=null&&provokedBy.equals(p.getUUID())&&level().getGameTime()<=provokedUntil;}
    Retainer(EntityType<? extends Retainer> type,Level level){
        super(type,level);
        setCanPickUpLoot(false);
        setPathfindingMalus(BlockPathTypes.WATER,-1);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE,-1);
        setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE,-1);
        getNavigation().setCanFloat(true);
    }
    public static AttributeSupplier.Builder stats(){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.FOLLOW_RANGE,25)
            .add(Attributes.MOVEMENT_SPEED,.267).add(Attributes.ATTACK_DAMAGE,1)
            .add(Attributes.ARMOR,4).add(Attributes.KNOCKBACK_RESISTANCE,.08);
    }
    @Override protected void defineSynchedData(){
        super.defineSynchedData();entityData.define(COLORS,0);
    }
    public int house(){return entityData.get(COLORS)&15;}
    public int duty(){return (entityData.get(COLORS)>>4)&3;}
    public int visage(){return (entityData.get(COLORS)>>6)&3;}
    public boolean onPatrol(){return sortie;}
    @Override public Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public boolean canBeLeashed(Player p){return false;}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean removeWhenFarAway(double d){return false;}
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public boolean shouldBeSaved(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new Shoot());
        goalSelector.addGoal(2,new MeleeAttackGoal(this,1.10,true){
            @Override public boolean canUse(){return duty()!=RANGER&&getTarget()!=null&&opponent(getTarget())&&super.canUse();}
            @Override public boolean canContinueToUse(){return duty()!=RANGER&&getTarget()!=null&&opponent(getTarget())&&super.canContinueToUse();}
        });
        goalSelector.addGoal(5,new LookAtPlayerGoal(this,Player.class,6f,.04f));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
    }
    void muster(int faction,int role,int number,BlockPos a,BlockPos b,boolean field){
        start=a.immutable();end=b.immutable();slot=number;sortie=field;
        int face=Math.floorMod(number*31+faction*13+(int)(a.asLong()>>16),4);
        entityData.set(COLORS,faction|(role<<4)|(face<<6));
        var c=Crown.of(faction);
        TextColor ink=TextColor.fromRgb(c.contrast());
        setCustomName(Component.literal(c.regiment()+" · "+RANK[role]).withStyle(s->s.withColor(ink)));
        double dx=b.getX()-a.getX(),dz=b.getZ()-a.getZ();
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
        moveTo(a.getX()+.5,a.getY()+.02,a.getZ()+.5,yaw,0);
        setYHeadRot(yaw);setYBodyRot(yaw);
        setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(role==RANGER?Items.BOW:role==GUARD?Items.STONE_SWORD:Items.IRON_SWORD));
        if(role!=RANGER)setItemSlot(EquipmentSlot.OFFHAND,Devices.shield(faction));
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
        return rival>=0&&order.job==GuardOrder.Job.POST&&!Watch.foes(level(),house(),rival);
    }
    void reviewOpponent(){
        if(getTarget() instanceof Retainer former&&!opponent(former)){
            setTarget(null);stopUsingItem();navigation.stop();stuck=0;
        }
    }
    @Override public boolean isAlliedTo(Entity other){
        if(other instanceof Retainer r)return !Watch.foes(level(),house(),r.house());
        if(other instanceof Player p)return house()!=Crown.WOLVES&&!opponent(p);
        return super.isAlliedTo(other);
    }
    private boolean campaignHostile(Player p){
        if(campaign==0||!(p instanceof ServerPlayer sp)||!Court.actual(sp)||distanceToSqr(p)>34*34)return false;
        if(!GuardOrder.inside(this,p.blockPosition(),56)||!Court.sees(this,p,34))return false;
        return Watch.foes(level(),house(),Crown.HOME)||isProvokedBy(p);
    }
    private boolean dynamicThreat(Entity e){
        if(!(e instanceof Mob mob)||e instanceof Retainer||e instanceof Pioneer||e instanceof AbstractVillager||e instanceof AbstractGolem)return false;
        if(e instanceof TamableAnimal ta&&ta.isTame()||e instanceof AbstractHorse h&&h.isTamed())return false;
        if(mob.getTarget()!=null&&Court.citizen(mob.getTarget()))return true;
        var c=Watch.court(level());
        return c!=null&&c.isActiveThreat(e);
    }
    // Guards defend against all hostile creatures (including wild dragons & modded monsters),
    // while strictly protecting tamed creatures, mounts, golems, livestock and bystanders.
    boolean opponent(Entity e){
        if(e==this||!e.isAlive()||e.isRemoved()||e.level()!=level())return false;
        if(e instanceof Retainer r)return Watch.foes(level(),house(),r.house());
        if(e instanceof Player p){
            if(house()!=Crown.WOLVES)return order.permitted(this,p)||campaignHostile(p);
            return !p.isCreative()&&!p.isSpectator()&&Math.max(Math.abs(p.getX()),Math.abs(p.getZ()))>475
                    &&(duty()==RANGER||Math.abs(p.getY()-getY())<=3.5);
        }
        if(house()==Crown.WOLVES)return false;
        if(e instanceof Creeper&&duty()!=RANGER)return false;
        if(!hostileMob(e)&&!dynamicThreat(e))return false;
        if(!sortie)return true;
        // Keep a moving screen around actual migrants; an unrelated monster in
        // the distance, even on the same road, cannot pull the escort away.
        if(convoy==0||party==null||distanceToSqr(e)>(Court.wildDragon(e)?32*32:20*20))return false;
        for(Pioneer civilian:party)if(civilian!=null&&civilian.isAlive()&&!civilian.isRemoved()&&
            civilian.project==convoy&&civilian.house()==house()&&distanceToSqr(civilian)<=24*24){
            int r=Court.wildDragon(e)?28:e instanceof Mob mob&&mob.getTarget()==civilian?14:duty()==CAPTAIN?7:10;
            if(civilian.distanceToSqr(e)<=r*r)return true;
        }
        return false;
    }
    static boolean hostileMob(Entity e){
        if(!(e instanceof Mob mob)||e instanceof Retainer||e instanceof Pioneer||e instanceof AbstractVillager||e instanceof AbstractGolem)return false;
        if(e instanceof TamableAnimal ta&&ta.isTame()||e instanceof AbstractHorse h&&h.isTamed())return false;
        if(Court.wildDragon(e))return true;
        if(e instanceof EnderMan||e instanceof ZombifiedPiglin||e instanceof Piglin){
            LivingEntity t=mob.getTarget();
            return t!=null&&(Court.citizen(t)||t instanceof Player);
        }
        return e instanceof Enemy||e.getType().getCategory()==MobCategory.MONSTER;
    }
    @Override public boolean canAttack(LivingEntity victim){return opponent(victim)&&super.canAttack(victim);}
    @Override public boolean doHurtTarget(Entity victim){return opponent(victim)&&super.doHurtTarget(victim);}
    @Override public void setTarget(LivingEntity t){super.setTarget(t!=null&&opponent(t)?t:null);}
    private boolean nearRoute(Entity e){
        if(e instanceof Player p&&house()!=Crown.WOLVES)return order.permitted(this,p)||campaignHostile(p);
        double leash=Court.wildDragon(e)?44:sortie?53:27;
        return start.distToCenterSqr(e.position())<=leash*leash||end.distToCenterSqr(e.position())<=leash*leash;
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(slot<0)return;
        LivingEntity target=getTarget();
        if(order.hunting()&&(!(target instanceof Player p)||!order.permitted(this,p))){
            order.lost(this,level().getGameTime());target=getTarget();
        }
        double maxDist=target!=null&&Court.wildDragon(target)?38:30;
        if(target!=null&&(!opponent(target)||distanceToSqr(target)>maxDist*maxDist||!nearRoute(target))){
            setTarget(null);navigation.stop();target=null;
        }
        if(target!=null){
            if((tickCount+getId())%35==0){
                if(!getSensing().hasLineOfSight(target))stuck++;else stuck=0;
                if(stuck>=4){setTarget(null);stuck=0;seek=50;navigation.stop();}
            }
            return;
        }
        if(--seek<=0){
            seek=convoy!=0?6+getId()%4:(sortie?13:25)+getId()%8;
            double rad=sortie?23:16;
            double scan=Math.max(rad,28);
            LivingEntity choice=null;
            double best=Double.MAX_VALUE;
            for(var mob:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(scan,16,scan),this::opponent)){
                double limit=Court.wildDragon(mob)?28:rad;
                double check=distanceToSqr(mob);
                if(check<=limit*limit&&check<best&&nearRoute(mob)&&canAttack(mob)&&getSensing().hasLineOfSight(mob)){choice=mob;best=check;}
            }
            if(choice!=null){
                setTarget(choice);navigation.stop();stuck=0;
                if(sortie&&choice instanceof Retainer other)Watch.engaged(this,other);
                return;
            }
        }
        if(order.move(this))return;
        if(--idle>0||!navigation.isDone())return;
        BlockPos dest=arrived?start:end;
        if(dest.distToCenterSqr(position())<3.8){
            arrived=!arrived;
            idle=sortie?14:45+getRandom().nextInt(96);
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
    @Override protected InteractionResult mobInteract(Player p,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().isEmpty()||!isAlive())return InteractionResult.PASS;
        if(!level().isClientSide){
            var law=Watch.court(level());
            if(law!=null&&p instanceof ServerPlayer viewer&&law.response.speak(Retainer.this,viewer))
                return InteractionResult.sidedSuccess(false);
            var c=Crown.of(house());
            String line=house()==0
                ? "「"+c.motto()+"」陛下，"+RANK[duty()]+"正在当值，城中一切安好。"
                : c.name()+" · "+RANK[duty()]+"：「"+c.motto()+"」";
            p.displayClientMessage(Component.literal(line).withStyle(s->s.withColor(TextColor.fromRgb(c.contrast()))),true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private final class Shoot extends Goal {
        int cool,shift;
        private boolean lane(LivingEntity t){
            Vec3 a=getEyePosition(),b=t.getEyePosition().add(0,-.42,0);
            var units=level().getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(.7),
                    e->e!=Retainer.this&&e!=t&&e.isAlive()&&!opponent(e));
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
        @Override public boolean canUse(){return duty()==RANGER&&getTarget()!=null&&opponent(getTarget());}
        @Override public boolean canContinueToUse(){return canUse();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void stop(){stopUsingItem();navigation.stop();}
        @Override public void tick(){
            var t=getTarget();
            if(t==null||!opponent(t))return;
            getLookControl().setLookAt(t,32,25);
            boolean dragon=Court.wildDragon(t);
            double shootRange=dragon?26:15;
            if(distanceToSqr(t)>shootRange*shootRange||!getSensing().hasLineOfSight(t)){
                stopUsingItem();
                if((tickCount+getId())%21==0)navigation.moveTo(t,1.0);
                return;
            }
            if(!lane(t)){reposition(t);return;}
            navigation.stop();
            if(cool>0){cool--;return;}
            if(!isUsingItem())startUsingItem(InteractionHand.MAIN_HAND);
            if(getTicksUsingItem()>=19){
                stopUsingItem();cool=21+getRandom().nextInt(12);
                var arrow=new WatchArrow((ServerLevel)level(),Retainer.this);
                double x=t.getX()-getX(),z=t.getZ()-getZ(),y=t.getY(.51)-arrow.getY();
                arrow.shoot(x,y+Math.hypot(x,z)*(dragon?.11:.15),z,dragon?2.15f:1.58f,dragon?2:3);
                level().addFreshEntity(arrow);
                playSound(SoundEvents.ARROW_SHOOT,.62f,.94f+random.nextFloat()*.13f);
            }
        }
    }
    /** The server projectile keeps vanilla client visuals, cannot harm bystanders or remain in a block. */
    static final class WatchArrow extends Arrow {
        WatchArrow(ServerLevel w,Retainer owner){super(w,owner);pickup=Pickup.DISALLOWED;setBaseDamage(2.25);}
        @Override protected void onHitEntity(EntityHitResult hit){
            if(getOwner() instanceof Retainer r&&r.isAlive()&&r.opponent(hit.getEntity()))super.onHitEntity(hit);
            discard();
        }
        @Override protected void onHitBlock(BlockHitResult hit){discard();}
        @Override public boolean shouldBeSaved(){return false;}
        @Override public void tick(){if(tickCount>76){discard();return;}super.tick();}
    }
}
