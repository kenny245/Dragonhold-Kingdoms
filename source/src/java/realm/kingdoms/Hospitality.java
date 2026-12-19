package realm.kingdoms;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.TradeStatus.*;

/** Real guest beds and one owned horse. Both checks operate on the
 * explicitly authored service point, without requesting distant chunks. */
final class Hospitality {
    static TradeStatus room(ServerPlayer p,BlockPos bed){
        ServerLevel w=p.serverLevel();
        if(bed==null||bed.distToCenterSqr(p.position())>48*48||!Watch.loaded(w,bed,2))return NO_ROOM;
        var state=w.getBlockState(bed);
        if(!(state.getBlock() instanceof BedBlock)||state.getValue(BedBlock.PART)!=BedPart.HEAD)return NO_ROOM;
        var direction=state.getValue(BedBlock.FACING);
        var foot=bed.relative(direction.getOpposite());
        var other=w.getBlockState(foot);
        if(!other.is(state.getBlock())||other.getValue(BedBlock.PART)!=BedPart.FOOT||
            other.getValue(BedBlock.FACING)!=direction)return NO_ROOM;
        if(state.getValue(BedBlock.OCCUPIED)||other.getValue(BedBlock.OCCUPIED))return OCCUPIED;
        var poi=w.getPoiManager();
        if(poi.existsAtPosition(PoiTypes.HOME,bed)&&poi.getFreeTickets(bed)==0)return OCCUPIED;
        for(var v:w.getEntitiesOfClass(Villager.class,new AABB(bed).inflate(32))){
            var home=v.getBrain().getMemory(MemoryModuleType.HOME);
            if(home.isPresent()&&home.get().dimension()==w.dimension()&&home.get().pos().equals(bed))return OCCUPIED;
        }
        if(!w.isNight()&&!w.isThundering())return DAY;
        if(p.isSleeping()||p.isPassenger()||p.isVehicle()||!p.isAlive()||p.isOnFire()||
            !w.getBlockState(foot.above()).isAir()||!w.getBlockState(bed.above()).isAir()||
            !w.getEntitiesOfClass(Monster.class,new AABB(bed).inflate(8,5,8),m->m.isPreventingPlayerRest(p)).isEmpty())
            return DANGER;
        return OK;
    }
    static TradeStatus stay(ServerPlayer p,BlockPos bed){
        var status=room(p,bed);
        if(status!=OK)return status;
        // startSleepInBed would also set the player's permanent spawn.
        // This is a guest stay. Reuse the actual sleep pose/bed/night cycle.
        p.startSleeping(bed);
        if(!p.isSleeping()||!p.getSleepingPos().filter(bed::equals).isPresent())return NO_ROOM;
        p.serverLevel().updateSleepingPlayerList();
        return OK;
    }
    static TradeStatus space(ServerPlayer p,BlockPos paddock){
        ServerLevel w=p.serverLevel();
        if(paddock==null||paddock.distToCenterSqr(p.position())>48*48||!Watch.loaded(w,paddock,2))return HORSE_SPACE;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var foot=paddock.offset(x,0,z);
            if(!w.getWorldBorder().isWithinBounds(foot)||!Watch.clear(w,foot)||!w.getBlockState(foot.above(2)).isAir())return HORSE_SPACE;
        }
        var box=EntityType.HORSE.getAABB(paddock.getX()+.5,paddock.getY(),paddock.getZ()+.5);
        if(!w.noCollision(box)||!w.getEntitiesOfClass(LivingEntity.class,box.inflate(.25)).isEmpty())return HORSE_SPACE;
        if(!w.getEntitiesOfClass(Monster.class,box.inflate(6),m->m.isPreventingPlayerRest(p)).isEmpty())return DANGER;
        return OK;
    }
    static Horse prepare(ServerPlayer p,BlockPos paddock){
        var w=p.serverLevel();
        Horse horse=EntityType.HORSE.create(w);
        if(horse==null)return null;
        horse.moveTo(paddock,0,0);
        horse.finalizeSpawn(w,w.getCurrentDifficultyAt(paddock),MobSpawnType.EVENT,null,null);
        horse.setAge(0);horse.setTamed(true);horse.setOwnerUUID(p.getUUID());horse.setPersistenceRequired();
        horse.setHealth(horse.getMaxHealth());
        return horse;
    }
    static TradeStatus handover(ServerPlayer p,BlockPos paddock,Horse horse){
        var status=space(p,paddock);
        if(status!=OK)return status;
        return horse!=null&&p.serverLevel().addFreshEntity(horse)?OK:HORSE_SPACE;
    }
}
