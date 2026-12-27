package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import realm.kingdoms.Expanse.*;

/** The ledger owns the one egg and both health pools. Only a witnessed
 * emergency gets a mounted pair, neither of which lives in a chunk file. */
public final class Aerie {
    private static final String MOUNT="DragonholdMilitaryMount",HOUSE="DragonholdAerie",RIDER="DragonholdDragonKnight";
    private static final String ICE="com.github.alexthe666.iceandfire.";
    private static final String PART=ICE+"entity.EntityDragonPart",PARENT="DragonholdMilitaryParent";
    private static final String[] TYPES={"","fire_dragon","ice_dragon","lightning_dragon"};
    private static boolean guarded;
    private final Frontier f;
    private final ServerLevel w;
    private final Flight[] flights=new Flight[8];
    private boolean enabled;
    private int checkedDay=-1;
    private long nextSearch;

    Aerie(Frontier frontier){
        f=frontier;w=f.world;
        enabled=guarded&&ModList.get().isLoaded("iceandfire")&&Accession.eggs();
        for(int k=1;k<=3&&enabled;k++)enabled=type(k)!=null;
    }
    private static EntityType<?> type(int k){
        return ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse("iceandfire:"+TYPES[k]));
    }
    public static boolean dragon(Entity e){
        return e instanceof TamableAnimal&&e.getPersistentData().getInt(HOUSE)>0;
    }
    public static boolean knight(Entity e){
        return e instanceof Human h&&h.slot<0&&h.getPersistentData().getBoolean(RIDER);
    }
    boolean current(LivingEntity body){
        return body instanceof Human h&&h.house()>0&&h.house()<8&&flights[h.house()]!=null&&flights[h.house()].rider==body;
    }
    // IAF does not route all block edits through Forge griefing. Both breath
    // and charged explosions post DragonFireDamageWorldEvent before any edits;
    // individual grief attempts post GenericGriefEvent. Fail closed on API drift.
    static void register(){
        if(!ModList.get().isLoaded("iceandfire"))return;
        var bus=MinecraftForge.EVENT_BUS;
        try{
            for(String key:new String[]{"GenericGriefEvent","DragonFireEvent","DragonFireDamageWorldEvent"}){
                var event=Class.forName(ICE+"api.event."+key,false,Aerie.class.getClassLoader()).asSubclass(LivingEvent.class);
                if(!event.isAnnotationPresent(Cancelable.class))throw new ReflectiveOperationException(key);
                bus.addListener(EventPriority.HIGHEST,false,event,e->{if(dragon(e.getEntity()))e.setCanceled(true);});
            }
            guarded=true;
        }catch(ReflectiveOperationException|ClassCastException|LinkageError incompatible){
            com.mojang.logging.LogUtils.getLogger().warn("Cannot guarantee dragon terrain protection. Aeries suspended.",incompatible);
            return;
        }
        bus.addListener(EventPriority.LOWEST,false,EntityMobGriefingEvent.class,e->{
            if(dragon(e.getEntity()))e.setResult(Event.Result.DENY);
        });
        bus.addListener(EventPriority.HIGHEST,false,LivingDestroyBlockEvent.class,e->{
            if(dragon(e.getEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,ExplosionEvent.Start.class,e->{
            if(dragon(e.getExplosion().getIndirectSourceEntity())||dragon(e.getExplosion().getDirectSourceEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,EntityTravelToDimensionEvent.class,e->{
            if(dragon(e.getEntity())||knight(e.getEntity()))e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST,false,EntityJoinLevelEvent.class,Aerie::part);
    }
    // Ice and Fire tracks wings, head, neck and tail as separate entities.
    // Keep their UUID references and interactions as transient as the mount.
    private static void part(EntityJoinLevelEvent event){
        var part=event.getEntity();
        if(!(event.getLevel() instanceof ServerLevel world)||!part.getClass().getName().equals(PART))return;
        try{
            var id=(UUID)part.getClass().getMethod("getParentId").invoke(part);
            if(id!=null&&dragon(world.getEntity(id))){
                part.getPersistentData().putBoolean(MOUNT,true);
                part.getPersistentData().putUUID(PARENT,id);
            }
        }catch(ReflectiveOperationException|LinkageError incompatible){
            if(guarded)com.mojang.logging.LogUtils.getLogger().warn("Incompatible dragon parts. Aeries suspended.",incompatible);
            guarded=false;
        }
    }

    static Entity body(Entity hit){
        if(hit.level() instanceof ServerLevel world&&hit.getClass().getName().equals(PART)){
            var mark=hit.getPersistentData();
            if(mark.hasUUID(PARENT)){
                var parent=world.getEntity(mark.getUUID(PARENT));
                if(dragon(parent))return parent;
            }
        }
        return hit;
    }
    boolean airborne(){
        if(enabled)for(var flight:flights)if(flight!=null)return true;
        return false;
    }
    void tick(){
        if(!enabled||!f.sim.continent||f.sim.realms[1].guardian==null)return;
        int day=f.sim.turn/Expanse.DAY;
        long now=w.getGameTime();
        boolean search=now>=nextSearch;
        if(search)nextSearch=now+10;
        for(int h=1;h<8;h++){
            var r=f.sim.realms[h];var g=r.guardian;var pair=flights[h];
            if(pair!=null)pair.snapshot(g);
            if(guarded&&day!=checkedDay&&g.tend(f.sim,r,pair!=null))f.changed();
            if(!guarded||!g.ready()||f.sim.dead(h)||w.players().isEmpty()||!f.watch.wildEnabled()){
                withdraw(h);continue;
            }
            if(pair!=null&&(!pair.intact()||!Watch.loaded(w,pair.mount.blockPosition(),16))){
                withdraw(h);continue;
            }
            if(search){
                var enemy=reinforce(h);
                if(enemy==null){withdraw(h);continue;}
                if(pair==null)flights[h]=pair=launch(h,g,enemy,now);
                if(pair!=null)pair.target=enemy;
            }
            if(pair!=null)pair.engage(h,g,now);
        }
        checkedDay=day;
    }
    private void withdraw(int h){
        var pair=flights[h];
        if(pair==null)return;
        flights[h]=null;
        pair.rider.discard();pair.mount.discard();
    }
    private LivingEntity reinforce(int h){
        var m=f.sim;int key=m.capital(h);
        if(m.ownerOf(key)==h&&f.alarms.active(key)){
            for(var site:f.watch.chart.sites)if(site.key()==key){
                // A large district plan can place the palace and the market
                // two hundred blocks apart. Check the place actually threatened.
                var enemy=find(h,-1,f.sieges.at(key));
                if(enemy==null)enemy=find(h,-1,Capitals.court(site));
                if(enemy==null)enemy=find(h,-1,site.at(0,1,0));
                if(enemy!=null)return enemy;
            }
        }
        for(var b:m.wars){
            if(h!=b.attacker&&h!=b.defender||b.force<12||b.local<8||m.turn<b.arrival||
                b.remaining(0)==0||b.remaining(1)==0||!m.combatants(b.attacker,b.defender))continue;
            var t=m.town(b.destination);
            if(t==null||t.occupier!=b.defender||t.made<1||t.fallen())continue;
            var enemy=find(h,h==b.attacker?b.defender:b.attacker,Charter.base(t).at(0,1,0));
            if(enemy!=null)return enemy;
        }
        return null;
    }
    private int banner(LivingEntity unit){
        if(unit instanceof Human guard&&guard.guard())return guard.house();
        return unit instanceof ServerPlayer p&&Court.actual(p)&&f.allowed(p)?0:-1;
    }
    private LivingEntity find(int house,int opponent,BlockPos center){
        if(center==null||!Watch.loaded(w,center,0)||!f.watch.nearby(center,128))return null;
        // The military roll is bounded even at a crowded market. Do not scan
        // the whole entity volume or mistake a nearby civilian for an army.
        double best=84*84;
        LivingEntity target=null;
        for(var unit:f.watch.active.values()){
            if(!unit.isAlive()||!unit.isAddedToWorld()||unit.level()!=w||!unit.guard())continue;
            int other=unit.house();
            if(opponent>=0&&opponent!=other||!f.sim.combatants(house,other))continue;
            double d=center.distToCenterSqr(unit.position());
            if(d<best&&f.watch.nearby(unit.blockPosition(),96)){
                target=unit;best=d;
            }
        }
        if(target==null&&opponent<=0&&f.sim.combatants(house,0))
            for(var p:w.players())if(banner(p)==0&&center.distToCenterSqr(p.position())<best)return p;
        return target;
    }
    private UUID identity(int house,String role){
        return UUID.nameUUIDFromBytes((f.ledger.workforce+"/aerie/"+house+"/"+role).getBytes(StandardCharsets.UTF_8));
    }
    // The collision box is smaller than a dragon at full wingspan. Sample
    // the surrounding roofline, including the next turn, using loaded chunks
    // only. A distant skyline must not create a chunk ticket.
    private int clearance(BlockPos at){
        int floor=w.getMinBuildHeight();
        for(int x=at.getX()-9;x<=at.getX()+9;x+=3)for(int z=at.getZ()-9;z<=at.getZ()+9;z+=3){
            var chunk=w.getChunkSource().getChunkNow(x>>4,z>>4);
            if(chunk==null)return w.getMaxBuildHeight();
            floor=Math.max(floor,chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)+6);
        }
        return floor;
    }
    private Flight launch(int house,Guardian g,LivingEntity enemy,long now){
        UUID dragonId=identity(house,"dragon"),riderId=identity(house,"knight");
        if(w.getEntity(dragonId)!=null||w.getEntity(riderId)!=null)return null;
        var p=enemy.blockPosition().offset(house%2==0?12:-12,0,6);
        if(!Watch.loaded(w,p,18))return null;
        p=p.atY(Math.max(p.getY()+15,clearance(p)));
        if(p.getY()+10>=w.getMaxBuildHeight()||!w.getWorldBorder().isWithinBounds(p))return null;
        var rider=Human.create(w);
        if(rider==null||!(type(g.kind).create(w) instanceof TamableAnimal mount))return null;
        rider.setUUID(riderId);rider.getPersistentData().putBoolean(RIDER,true);
        rider.muster(house,Human.CAPTAIN,-1800-house,p,p,true);
        rider.setNoAi(true);rider.setHealth((float)(rider.getMaxHealth()*g.knight));
        rider.setCustomName(Component.translatable("entity.dragonkingdoms.dragon_knight"));
        mount.setUUID(dragonId);mount.getPersistentData().putInt(HOUSE,house);
        mount.getPersistentData().putBoolean(MOUNT,true);
        mount.setTame(true);mount.setOwnerUUID(riderId);mount.setNoAi(true);mount.setNoGravity(true);
        mount.setCustomName(Component.translatable("entity.dragonkingdoms.guardian_dragon"));
        mount.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
        try{
            var c=mount.getClass();
            c.getMethod("growDragon",int.class).invoke(mount,60);
            c.getMethod("setAgingDisabled",boolean.class).invoke(mount,true);
            c.getMethod("setHunger",int.class).invoke(mount,100);
            c.getMethod("setFlying",boolean.class).invoke(mount,true);
        }catch(ReflectiveOperationException|LinkageError incompatible){
            com.mojang.logging.LogUtils.getLogger().warn("Incompatible dragon mount. Aeries suspended.",incompatible);
            mount.discard();guarded=false;return null;
        }
        mount.refreshDimensions();
        mount.setHealth((float)(mount.getMaxHealth()*g.vitality));
        if(!w.noCollision(mount)||!w.addFreshEntity(mount)||!w.addFreshEntity(rider)||
            !rider.startRiding(mount,true)||mount.getControllingPassenger()!=rider){
            rider.discard();mount.discard();return null;
        }
        return new Flight(mount,rider,now);
    }

    private final class Flight {
        final TamableAnimal mount;
        final Human rider;
        LivingEntity target;
        long strike,probe;
        int roof;
        Flight(TamableAnimal mount,Human rider,long now){this.mount=mount;this.rider=rider;strike=now+30;}
        boolean intact(){return !mount.isRemoved()&&!rider.isRemoved()&&rider.getVehicle()==mount;}
        double health(LivingEntity unit){
            if(unit.getRemovalReason()==Entity.RemovalReason.KILLED||unit.isDeadOrDying()||
                unit==mount&&!unit.isRemoved()&&!Court.dragonAlive(unit))return 0;
            return Math.min(1,unit.getHealth()/(double)unit.getMaxHealth());
        }
        void snapshot(Guardian g){
            double drake=health(mount),soldier=health(rider);
            if(g.vitality==drake&&g.knight==soldier)return;
            g.vitality=drake;g.knight=soldier;g.lost=drake==0||soldier==0;
            f.changed();
        }
        void engage(int house,Guardian g,long now){
            if(!target.isAlive()||target.level()!=w||!f.sim.combatants(house,banner(target)))return;
            double angle=now*.023+house;
            var orbit=target.position().add(12*Math.cos(angle),15+2*Math.sin(angle*.7),12*Math.sin(angle));
            if(now>=probe){
                probe=now+8;
                roof=Math.max(clearance(mount.blockPosition()),clearance(BlockPos.containing(orbit)));
                if(roof+10>=w.getMaxBuildHeight()){withdraw(house);return;}
            }
            var delta=orbit.add(0,Math.max(0,roof-orbit.y),0).subtract(mount.position());
            if(delta.lengthSqr()>64*64){withdraw(house);return;}
            // With NoAI, vanilla travel does not integrate velocity. Move through
            // the normal block-collision path and let the saddle follow immediately.
            var move=mount.getY()+.1<roof?new Vec3(0,Math.min(.52,roof-mount.getY()),0):
                delta.normalize().scale(Math.min(.52,delta.length()*.15));
            mount.setDeltaMovement(Vec3.ZERO);
            if(w.getWorldBorder().isWithinBounds(mount.getBoundingBox().move(move)))mount.move(MoverType.SELF,move);
            float yaw=(float)Math.toDegrees(Math.atan2(mount.getX()-target.getX(),target.getZ()-mount.getZ()));
            mount.setYRot(yaw);mount.setYBodyRot(yaw);mount.setYHeadRot(yaw);
            rider.setYRot(yaw);rider.setYBodyRot(yaw);rider.setYHeadRot(yaw);
            mount.positionRider(rider);
            // A ray and direct combat damage replace destructive elemental projectiles.
            if(now<strike||mount.distanceToSqr(target)>40*40)return;
            strike=now+50;
            var from=mount.getEyePosition();var beam=target.getEyePosition().subtract(from);
            if(!Watch.loaded(w,BlockPos.containing(from.add(beam.scale(.5))),22)||!mount.hasLineOfSight(target))return;
            var particle=switch(g.kind){
                case 1->ParticleTypes.FLAME;case 2->ParticleTypes.SNOWFLAKE;default->ParticleTypes.ELECTRIC_SPARK;
            };
            for(int i=0;i<14;i++){
                var point=from.add(beam.scale(i/14.0));
                w.sendParticles(particle,point.x,point.y,point.z,2,.11,.11,.11,.01);
            }
            w.playSound(null,mount.blockPosition(),SoundEvents.ENDER_DRAGON_SHOOT,SoundSource.HOSTILE,.6f,1.2f);
            target.hurt(w.damageSources().mobAttack(mount),6);
        }
    }
}
