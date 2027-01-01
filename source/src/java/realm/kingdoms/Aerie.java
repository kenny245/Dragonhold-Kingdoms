package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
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
    /** Local render offset only. Never sent to the server or used to decide a hit. */
    public interface Saddle {
        void dragonhold$mouth(Vec3 offset);
    }
    public static boolean ridden(TamableAnimal mount){
        return mount.isAlive()&&!mount.isDeadOrDying()&&mount.getFirstPassenger() instanceof Human rider&&rider.isAlive()&&rider.guard()&&
            rider.getUUID().equals(mount.getOwnerUUID());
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
        }catch(ReflectiveOperationException|ClassCastException|LinkageError incompatible){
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
            if(search||pair!=null&&!valid(h,pair.target)){
                var enemy=reinforce(h);
                if(enemy==null){withdraw(h);continue;}
                if(pair==null)flights[h]=pair=launch(h,g,enemy,now);
                if(pair!=null)pair.target=enemy;
            }
            if(pair!=null)try{
                pair.engage(h,now);
            }catch(ReflectiveOperationException|ClassCastException|LinkageError incompatible){
                com.mojang.logging.LogUtils.getLogger().warn("Incompatible dragon controls. Aeries suspended.",incompatible);
                guarded=false;withdraw(h);
            }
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
        var threats=new Threats(h);
        if(m.ownerOf(key)==h&&f.alarms.active(key)){
            for(var site:f.watch.chart.sites)if(site.key()==key){
                // A large district plan can place the palace and the market
                // two hundred blocks apart. Check the place actually threatened.
                if(threats.at(-1,f.sieges.at(key))||threats.at(-1,Capitals.court(site))||
                    threats.at(-1,site.at(0,1,0)))return threats.first;
            }
        }
        for(var b:m.wars){
            if(h!=b.attacker&&h!=b.defender||b.force<12||b.local<8||m.turn<b.arrival||
                b.remaining(0)==0||b.remaining(1)==0||!m.combatants(b.attacker,b.defender))continue;
            var t=m.town(b.destination);
            if(t==null||t.occupier!=b.defender||t.made<1||t.fallen())continue;
            if(threats.at(h==b.attacker?b.defender:b.attacker,Charter.base(t).at(0,1,0)))return threats.first;
        }
        return threats.first!=null?threats.first:threats.fallback;
    }
    private int banner(LivingEntity unit){
        if(unit instanceof Human guard&&guard.guard())return guard.house();
        return unit instanceof ServerPlayer p&&Court.actual(p)&&f.allowed(p)?0:-1;
    }
    private boolean valid(int house,LivingEntity target){
        return target.isAlive()&&target.level()==w&&w.getEntity(target.getId())==target&&
            (!(target instanceof Human unit)||f.watch.active.get(unit.slot)==unit)&&f.sim.combatants(house,banner(target));
    }
    private record Cover(BlockPos position,long until){}
    // Search the bounded military roll, retaining the existing priority of
    // the capital and its guards. A legal wind-up also survives a new arrival.
    private final class Threats {
        final int house;
        final Flight flight;
        final LivingEntity locked;
        final long now=w.getGameTime();
        LivingEntity first,fallback;
        long earliest=Long.MAX_VALUE;
        Threats(int house){
            this.house=house;flight=flights[house];
            locked=flight!=null&&flight.aiming!=null&&valid(house,flight.aiming)?flight.aiming:null;
        }
        boolean at(int opponent,BlockPos center){
            if(center==null||!Watch.loaded(w,center,0)||!f.watch.nearby(center,128))return false;
            if(locked!=null&&(opponent<0||opponent==banner(locked))&&center.distToCenterSqr(locked.position())<84*84&&
                f.watch.nearby(locked.blockPosition(),96)){
                first=locked;return true;
            }
            if(first!=null)return false;
            double best=84*84;
            for(var unit:f.watch.active.values()){
                if(!unit.isAlive()||!unit.isAddedToWorld()||unit.level()!=w||!unit.guard())continue;
                int other=unit.house();
                if(opponent>=0&&opponent!=other||!f.sim.combatants(house,other))continue;
                double d=center.distToCenterSqr(unit.position());
                if(d>=best||!f.watch.nearby(unit.blockPosition(),96)||w.getEntity(unit.getId())!=unit||defer(unit))continue;
                first=unit;best=d;
            }
            if(first==null&&opponent<=0&&f.sim.combatants(house,0)){
                for(var p:w.players())if(banner(p)==0&&center.distToCenterSqr(p.position())<best&&!defer(p)){
                    first=p;break;
                }
            }
            return first!=null&&locked==null;
        }
        // If everyone is under cover, keep flying and recheck the oldest
        // obstruction. Only the selected target incurs a sight ray.
        private boolean defer(LivingEntity unit){
            if(flight==null)return false;
            var cover=flight.screened.get(unit.getUUID());
            if(cover==null||cover.until<=now||cover.position.distSqr(unit.blockPosition())>9)return false;
            if(cover.until<earliest){earliest=cover.until;fallback=unit;}
            return true;
        }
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
        DragonRide ride;
        try{
            ride=new DragonRide(mount,g.kind);
        }catch(ReflectiveOperationException|ClassCastException|LinkageError incompatible){
            com.mojang.logging.LogUtils.getLogger().warn("Incompatible dragon mount. Aeries suspended.",incompatible);
            rider.discard();mount.discard();guarded=false;return null;
        }
        mount.refreshDimensions();
        mount.setHealth((float)(mount.getMaxHealth()*g.vitality));
        var flight=new Flight(mount,rider,ride,enemy,now);
        if(!w.noCollision(mount)||!w.addFreshEntity(mount)||!w.addFreshEntity(rider)||
            !rider.startRiding(mount,true)||mount.getControllingPassenger()!=rider){
            rider.discard();mount.discard();return null;
        }
        if(ride.roar!=null)w.playSound(null,p,ride.roar,SoundSource.HOSTILE,1.3f,1);
        return flight;
    }

    private final class Flight {
        private static final int HIT_FRAME=24,STRIKE_INTERVAL=50;
        final TamableAnimal mount;
        final Human rider;
        final DragonRide ride;
        LivingEntity target,aiming;
        // Keep UUIDs, never references to previously screened entities.
        final LinkedHashMap<UUID,Cover> screened=new LinkedHashMap<>();
        long nextRun,started,probe;
        float heading,tilt,gaze;
        Vec3 velocity=Vec3.ZERO;
        int roof;
        Flight(TamableAnimal mount,Human rider,DragonRide ride,LivingEntity enemy,long now){
            this.mount=mount;this.rider=rider;this.ride=ride;
            target=enemy;heading=bearing();nextRun=now+6;
            gaze=elevation(target.position().subtract(mount.position()));
            face(mount,heading);face(rider,heading);
        }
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
        private float bearing(){
            return (float)Math.toDegrees(Math.atan2(mount.getX()-target.getX(),target.getZ()-mount.getZ()));
        }
        private float elevation(Vec3 delta){
            return (float)Math.toDegrees(Math.atan2(-delta.y,Math.max(1,delta.horizontalDistance())));
        }
        private boolean fly(int house,long now)throws ReflectiveOperationException{
            // Bank past the target between runs. Slow down and turn into the
            // approach before breathing, instead of sliding around it broadside.
            var delta=target.position().subtract(mount.position());
            double distance=delta.horizontalDistance();
            float look=bearing();
            boolean approach=aiming!=null||now+7>=nextRun;
            float bank=approach?0:(float)Mth.clamp((25-distance)*9,0,140);
            heading=Mth.approachDegrees(heading,look+(house%2==0?bank:-bank),10);
            double speed=approach?Mth.clamp((distance-11)*.075,0,.45):.48;
            double radians=Math.toRadians(heading);
            var forward=new Vec3(-Math.sin(radians),0,Math.cos(radians));
            if(now>=probe){
                probe=now+8;
                var ahead=mount.position().add(forward.scale(5));
                roof=Math.max(clearance(mount.blockPosition()),clearance(BlockPos.containing(ahead)));
            }
            double altitude=Math.max(roof,target.getY()+(approach?12:18));
            // A valid enemy can be at the other end of the same city.
            // Cross the loaded corridor with the same mount and rider.
            if(altitude+10>=w.getMaxBuildHeight())return false;
            double climb=Mth.clamp((altitude-mount.getY())*.18,-.34,.42);
            velocity=velocity.lerp(forward.scale(speed).add(0,climb,0),.28);
            if(mount.getY()+.1<roof)velocity=new Vec3(0,Math.min(.52,roof-mount.getY()),0);
            if(velocity.lengthSqr()>.52*.52)velocity=velocity.normalize().scale(.52);
            // NoAI suppresses vanilla travel. Integrate exactly once, keeping
            // normal collision checks and the native rider attachment.
            mount.setDeltaMovement(Vec3.ZERO);
            if(w.getWorldBorder().isWithinBounds(mount.getBoundingBox().move(velocity)))mount.move(MoverType.SELF,velocity);
            // IAF copies the controlling passenger's view into the dragon
            // and separately animates the body pitch. Keep looking at the
            // enemy on a climb instead of snapping the neck up and down.
            gaze=Mth.approach(gaze,elevation(delta),3);
            float pitch=approach?gaze:(float)Math.toDegrees(Math.atan2(-velocity.y,.48));
            tilt=Mth.approach(tilt,Mth.clamp(pitch,-28,34),2.6f);
            float neck=Mth.approachDegrees(heading,look,30);
            face(mount,neck);face(rider,neck);
            ride.pose(approach&&velocity.horizontalDistance()<.12&&Math.abs(climb)<.16,tilt);
            mount.positionRider(rider);
            return true;
        }
        private void face(LivingEntity body,float neck){
            body.setYRot(heading);body.setYBodyRot(heading);body.setYHeadRot(neck);body.setXRot(gaze);
        }
        private void cease()throws ReflectiveOperationException{
            if(aiming!=null){ride.end();aiming=null;}
        }
        private void obstructed(long now)throws ReflectiveOperationException{
            var id=target.getUUID();
            screened.remove(id);
            if(screened.size()>=Watch.MAX+1)screened.remove(screened.keySet().iterator().next());
            // Allow time for a full rotation. If everyone is under cover,
            // Threats immediately makes the oldest one eligible again.
            screened.put(id,new Cover(target.blockPosition(),now+20L*(Watch.MAX+1)));
            cease();nextRun=Math.max(nextRun,now+18);
        }
        void engage(int house,long now)throws ReflectiveOperationException{
            if(!valid(house,target)){cease();return;}
            if(aiming!=target||now-started>=32)cease();
            if(!fly(house,now)){withdraw(house);return;}
            if(aiming==null&&now<nextRun)return;
            if(mount.distanceToSqr(target)>40*40){cease();return;}
            Vec3 mouth=ride.mouth(),to=target.getEyePosition();
            if(mouth.distanceToSqr(to)>40*40||!Watch.loaded(w,BlockPos.containing(mouth.lerp(to,.5)),22)){
                cease();return;
            }
            if(w.clip(new ClipContext(mouth,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mount)).getType()!=HitResult.Type.MISS){
                obstructed(now);return;
            }
            float angle=Math.abs(Mth.wrapDegrees(heading-bearing()));
            if(aiming==null){
                if(angle>55)return;
                screened.remove(target.getUUID());aiming=target;started=now;
                ride.begin();
            }
            int age=(int)(now-started);
            if(age<16)return;
            if(angle>35){cease();return;}
            if(age==16&&ride.exhale!=null)w.playSound(null,BlockPos.containing(mouth),ride.exhale,SoundSource.HOSTILE,1,1);
            ride.stream(to,age);
            if(age==HIT_FRAME&&now>=nextRun){
                // A cancelled wind-up does not spend the whole cooldown.
                // 26 ticks plus the next 24-tick wind-up keep strikes 50 ticks apart.
                nextRun=now+STRIKE_INTERVAL-HIT_FRAME;
                rider.swing(InteractionHand.MAIN_HAND,true);
                target.hurt(ride.damage,6);
            }
        }
    }
}
