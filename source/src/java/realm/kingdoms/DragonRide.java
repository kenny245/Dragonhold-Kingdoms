package realm.kingdoms;

import java.lang.reflect.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.ForgeRegistries;

/** Ice and Fire owns the saddle, pose and elemental effects. Only the
 * server-side Flight chooses an enemy and applies damage. */
final class DragonRide {
    private static final String ICE="com.github.alexthe666.iceandfire.";
    private final TamableAnimal dragon;
    private final Method flying,hovering,pitch,head,breathing,animate,frame;
    private final Field charge;
    private final Method lightning,bolt;
    private final Constructor<?> breath;
    private final SimpleChannel network;
    final SoundEvent roar,exhale;
    final DamageSource damage;

    DragonRide(TamableAnimal dragon,int kind)throws ReflectiveOperationException{
        this.dragon=dragon;
        var c=dragon.getClass();
        flying=c.getMethod("setFlying",boolean.class);
        hovering=c.getMethod("setHovering",boolean.class);
        pitch=c.getMethod("setDragonPitch",float.class);
        head=c.getMethod("getHeadPosition");
        breathing=c.getMethod("setBreathingFire",boolean.class);
        charge=c.getField("ANIMATION_FIRECHARGE");
        animate=c.getMethod("setAnimation",charge.getType());
        frame=c.getMethod("setAnimationTick",int.class);
        if(kind==3){
            lightning=c.getMethod("setHasLightningTarget",boolean.class);
            bolt=c.getMethod("setLightningTargetVec",float.class,float.class,float.class);
            network=null;breath=null;
        }else{
            lightning=bolt=null;
            var type=Class.forName(ICE+"message.MessageDragonSyncFire");
            breath=type.getConstructor(int.class,double.class,double.class,double.class,int.class);
            var channel=Class.forName(ICE+"IceAndFire").getField("NETWORK_WRAPPER").get(null);
            if(!(channel instanceof SimpleChannel bus))throw new ReflectiveOperationException("IAF breath channel");
            network=bus;
        }
        c.getMethod("growDragon",int.class).invoke(dragon,60);
        c.getMethod("setAgingDisabled",boolean.class).invoke(dragon,true);
        c.getMethod("setHunger",int.class).invoke(dragon,100);
        flying.invoke(dragon,true);
        roar=(SoundEvent)c.getMethod("getRoarSound").invoke(dragon);
        String element=kind==1?"Fire":kind==2?"Ice":"Lightning";
        exhale=ForgeRegistries.SOUND_EVENTS.getValue(ResourceLocation.tryParse(
            "iceandfire:"+element.toLowerCase(java.util.Locale.ROOT)+"dragon_breath"));
        var hit=Class.forName(ICE+"misc.IafDamageRegistry")
            .getMethod("causeDragon"+element+"Damage",Entity.class).invoke(null,dragon);
        if(!(hit instanceof DamageSource source))throw new ReflectiveOperationException("IAF damage source");
        damage=source;
    }

    void pose(boolean hover,float tilt)throws ReflectiveOperationException{
        flying.invoke(dragon,!hover);
        hovering.invoke(dragon,hover);
        pitch.invoke(dragon,tilt);
    }

    Vec3 mouth()throws ReflectiveOperationException{
        if(head.invoke(dragon) instanceof Vec3 point&&Double.isFinite(point.lengthSqr()))return point;
        throw new ReflectiveOperationException("IAF head position");
    }

    void begin()throws ReflectiveOperationException{
        // Citadel broadcasts the animation at frame zero. IAF may replace
        // the shared Animation object when another species spawns.
        animate.invoke(dragon,charge.get(null));
        frame.invoke(dragon,0);
        breathing.invoke(dragon,true);
    }

    void end()throws ReflectiveOperationException{
        breathing.invoke(dragon,false);
        if(lightning!=null)lightning.invoke(dragon,false);
    }

    void stream(Vec3 aim,int age)throws ReflectiveOperationException{
        breathing.invoke(dragon,true);
        if(lightning!=null){
            bolt.invoke(dragon,(float)aim.x,(float)aim.y,(float)aim.z);
            lightning.invoke(dragon,true);
        }else if(age%2==0){
            // The native client-only stream (type 0), never a fireball or
            // a server stimulateFire call that could grief or hit twice.
            network.send(PacketDistributor.TRACKING_ENTITY.with(()->dragon),
                breath.newInstance(dragon.getId(),aim.x,aim.y,aim.z,0));
        }
    }
}
