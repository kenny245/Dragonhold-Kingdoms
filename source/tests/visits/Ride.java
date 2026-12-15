package realm.kingdoms;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;

/** A horse or boat is staged only at the start of the controlled trial.
 * All motion then comes from the mounted player's normal forward input. */
final class Ride {
    final Minecraft mc;
    final Site s;
    final boolean boat;
    final int start,stop,side;
    final BlockPos where,goal;
    final float yaw;
    UUID animal;
    boolean first,passed;
    double furthest;
    int stagnant,ticks;
    Ride(Minecraft mc,Site s,boolean boat,int x,int y,int z,int end){
        this.mc=mc;this.s=s;this.boat=boat;
        side=x;start=z;stop=end;
        where=s.at(x,y,z);goal=s.at(x,y,end);
        yaw=180+90*s.turn();
        if(end>=z||Tour.campaign())throw new IllegalArgumentException("controlled approaches only");
    }
    void place(){
        var server=mc.getSingleplayerServer();
        UUID who=mc.player.getUUID();
        server.execute(()->{
            try{
                var w=server.overworld();var p=Objects.requireNonNull(server.getPlayerList().getPlayer(who));
                Entity vehicle;
                if(boat){
                    Tour.expect(w.getFluidState(where.below()).is(FluidTags.WATER),"no actual outside water");
                    vehicle=new Boat(w,where.getX()+.5,where.getY(),where.getZ()+.5);
                }else{
                    var h=Objects.requireNonNull(EntityType.HORSE.create(w));
                    h.moveTo(where,yaw,0);
                    h.finalizeSpawn(w,w.getCurrentDifficultyAt(where),MobSpawnType.EVENT,null,null);
                    h.setAge(0);h.setTamed(true);h.setOwnerUUID(who);h.equipSaddle(SoundSource.NEUTRAL);
                    Tour.expect(h.isSaddled(),"saddle");
                    vehicle=h;
                }
                vehicle.moveTo(where,yaw,0);
                animal=vehicle.getUUID();
                Tour.expect(w.addFreshEntity(vehicle)&&p.startRiding(vehicle,true),"mounting");
                Tour.log("staged "+vehicle.getType()+" from="+where+" to="+goal);
            }catch(Throwable problem){Tour.error=problem.toString();problem.printStackTrace();}
        });
    }
    private void dismount(){
        var server=mc.getSingleplayerServer();
        UUID who=mc.player.getUUID();
        server.execute(()->{
            var player=server.getPlayerList().getPlayer(who);
            var v=server.overworld().getEntity(animal);
            if(player!=null)player.stopRiding();
            if(v!=null)v.discard();
        });
    }
    boolean tick()throws Exception{
        var p=mc.player;
        var mount=p.getVehicle();
        if(mount==null&&!first)return false;
        if(mount==null||!mount.getUUID().equals(animal))throw new AssertionError("lost vehicle");
        if(!first){
            Tour.log("mounted "+p.blockPosition());
            first=true;
            Tour.ticks.clear();Tour.frameTimes.clear();Tour.began=System.nanoTime();
        }
        p.setYRot(yaw);p.setXRot(boat?-4:12);
        if(++ticks<20)return false;
        double moved=(p.getX()-where.getX()-.5)*s.dx(0,-1)+(p.getZ()-where.getZ()-.5)*s.dz(0,-1);
        double offset=(p.getX()-where.getX()-.5)*s.dx(1,0)+(p.getZ()-where.getZ()-.5)*s.dz(1,0);
        if(moved>furthest+.15){furthest=moved;stagnant=0;}else stagnant++;
        if(ticks==20)Tour.shot(Tour.name+"-aboard");
        if(ticks%100==0)Tour.log("mounted "+p.blockPosition()+" moved="+moved+" offset="+offset);
        if(moved>=start-stop-.5||stagnant>70||Math.abs(offset)>5||ticks>4000){
            mc.options.keyUp.setDown(false);
            passed=moved>=start-stop-.5&&Math.abs(offset)<5;
            Tour.shot(Tour.name+(passed?"-arrived":"-blocked"));
            Tour.log("ride end "+Tour.name+" passed="+passed+" moved="+moved+" offset="+offset+" ticks="+ticks+" position="+p.position());
            dismount();
            return true;
        }
        mc.options.keyUp.setDown(true);
        return false;
    }
}
