package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.storage.ServerLevelData;
import static realm.kingdoms.ForgeCheck.ok;
import static realm.kingdoms.WarMounts.Branch.*;

/** Drive real server tick/rideTick and field movement in a separate, flat fixture.
 * GameTestServer has no monarch. Orders are inserted at the same boundary
 * as an already authorised order restored from the expedition ledger. */
final class MountChecks {
    private static final BlockPos BASE=new BlockPos(724,65,172);
    private final Watch watch;
    private final ServerLevel w;
    private final java.lang.reflect.Field ticks;
    private PersistentEntitySectionManager<?> entities;
    private long time;
    private MountChecks(Watch watch)throws Exception{
        this.watch=watch;w=watch.world;
        ticks=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");
        ticks.setAccessible(true);
        time=Math.max(26000,w.getGameTime());
    }
    private void arena()throws Exception{
        var manager=Arrays.stream(ServerLevel.class.getDeclaredFields()).filter(f->f.getType()==PersistentEntitySectionManager.class)
            .findFirst().orElseThrow();
        manager.setAccessible(true);
        var store=entities=(PersistentEntitySectionManager<?>)manager.get(w);
        var center=new ChunkPos(BASE);
        w.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.START,center,6,net.minecraft.util.Unit.INSTANCE);
        // Include the complete FOLLOW_RANGE + 8 search window on both sides.
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)w.getChunk(center.x+x,center.z+z);
        for(int x=-1;x<=2;x++)for(int z=-1;z<=2;z++){
            var cp=new ChunkPos(center.x+x,center.z+z);
            store.updateChunkStatus(cp,Visibility.TICKING);
            long end=System.nanoTime()+5_000_000_000L;
            w.getServer().managedBlock(()->{
                store.tick();return store.areEntitiesLoaded(cp.toLong())||System.nanoTime()>end;
            });
        }
        for(int x=-7;x<=29;x++)for(int z=-5;z<=31;z++){
            var p=BASE.offset(x,-1,z);
            w.setBlock(p,z>=7&&z<=13?Blocks.WATER.defaultBlockState():Blocks.STONE.defaultBlockState(),Masonry.FLAGS);
            if(z>=7&&z<=13)w.setBlock(p.below(),Blocks.STONE.defaultBlockState(),Masonry.FLAGS);
            if(x==9&&z>=15)for(int y=1;y<=3;y++)w.setBlock(p.above(y),Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
        }
    }
    private void step(Human r,int count)throws Exception{
        for(int i=0;i<count;i++){
            ((ServerLevelData)w.getLevelData()).setGameTime(++time);
            ticks.setInt(w.getServer(),(int)time);
            int previous=r.tickCount;
            w.tickNonPassenger(r.getRootVehicle());
            ok(r.tickCount==previous+1,"each real passenger ticks exactly once at "+r.blockPosition());
        }
    }
    private Human post(int slot,int role,int z){
        var p=BASE.south(z);
        ok(watch.spawn(0,role,slot,p,p.east(14),false),"muster "+slot);
        var r=watch.active.get(slot);
        ok(r!=null&&watch.frontier.sim.army.roll.get(slot).person.equals(r.getUUID()),"one guard identity");
        return r;
    }
    private Army.Guard order(Human r,Army.Task task,BlockPos p){
        var army=watch.frontier.sim.army;
        var guard=army.roll.get(r.slot);
        var o=new Army.Order();
        o.number=army.next++;o.issuer=new UUID(92,150);
        o.task=task;o.x=p.getX();o.y=p.getY();o.z=p.getZ();o.radius=8;o.issued=time;
        guard.receipt=o.number;guard.retry=0;guard.order=o;
        guard.state=Army.State.HEARD;
        return guard;
    }
    private void attack(Human rider,Entity vehicle)throws Exception{
        var target=EntityType.HUSK.create(w);
        var at=rider.start.east(7);
        target.setNoAi(true);target.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        ok(w.addFreshEntity(target),"target placed");
        int arrows=rider.arrows;
        var g=order(rider,Army.Task.ATTACK,at);
        g.order.target=target.getUUID();
        float before=target.getHealth();
        for(int i=0;i<110&&target.getHealth()==before;i++){
            step(rider,1);
            for(var arrow:w.getEntitiesOfClass(Human.WatchArrow.class,rider.getBoundingBox().inflate(28)))
                if(!arrow.isRemoved()&&arrow.getOwner()==rider)w.tickNonPassenger(arrow);
        }
        ok(target.getHealth()<before&&rider.getVehicle()==vehicle,"commanded attack "+rider.branch()+
            " at "+rider.position()+" state="+g.state+" target="+rider.getTarget()+" arrows="+rider.arrows);
        if(rider.duty()==Human.RANGER)ok(rider.arrows<arrows&&g.arrows==rider.arrows,"one charged quiver");
        target.discard();rider.setTarget(null);
        System.out.println("CHECK field attack "+rider.branch()+" damage="+(before-target.getHealth()));
    }
    private void unload(Human rider,Entity body)throws Exception{
        var cp=body.chunkPosition();
        var expected=rider.getUUID();var identity=body.getUUID();
        entities.updateChunkStatus(cp,Visibility.HIDDEN);
        long until=System.nanoTime()+3_000_000_000L;
        w.getServer().managedBlock(()->body.isRemoved()&&rider.isRemoved()||System.nanoTime()>=until);
        ok(body.isRemoved()&&rider.isRemoved(),"both transient entities retired off the section iterator");
        entities.updateChunkStatus(cp,Visibility.TICKING);
        ok(w.getEntity(expected)==null&&w.getEntity(identity)==null,"no orphan after retracking");
    }
    private void coast()throws Exception{
        var r=post(203,Human.GUARD,6);
        r.idle=0;
        step(r,42);
        var boat=r.getVehicle();
        ok(boat!=null&&r.branch()==MARINE&&r.getX()>BASE.getX()+4,"shore patrol "+r.position());
        var beach=BASE.offset(14,0,4);
        order(r,Army.Task.MOVE,beach);
        for(int i=0;i<120&&r.isPassenger();i++){
            // The vehicle may put the rider ashore during its own tick,
            // before the level visits the passenger list.
            ((ServerLevelData)w.getLevelData()).setGameTime(++time);
            ticks.setInt(w.getServer(),(int)time);
            w.tickNonPassenger(boat);
        }
        ok(boat.isRemoved()&&!r.isPassenger()&&Watch.clear(w,r.blockPosition()),"landing "+r.position());
        step(r,34);
        ok(beach.distToCenterSqr(r.position())<5,"left the water under the original field order "+r.position());
        r.discard();watch.active.remove(r.slot);
        System.out.println("CHECK shore patrol, ordered landing and on-foot approach");
    }
    private void highGuard()throws Exception{
        var r=post(224,Human.RANGER,1);
        var goal=r.start.east(6);
        var high=goal.west(2);
        w.setBlock(high,Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
        ok(WarMounts.corridor(w,r)&&Watch.clear(w,high.above()),"complete loaded platform");
        var order=order(r,Army.Task.ENGAGE,goal);
        step(r,90);
        ok(r.branch()==MARKSMAN&&r.getVehicle()==null&&high.above().equals(r.overlook)&&
            r.getBlockY()==66&&order.state==Army.State.ARRIVED,"reachable high ground "+r.position()+" "+r.overlook);
        r.discard();watch.active.remove(r.slot);
        System.out.println("CHECK foot archer reached elevated firing position");
    }
    private void ride(int slot,int role,int z,String expected)throws Exception{
        var r=post(slot,role,z);
        var id=r.getUUID();
        var goal=r.start.east(17);
        var g=order(r,Army.Task.FORM,goal);
        int group=g.group;
        step(r,120);
        var vehicle=r.getVehicle();
        String at=" "+r.position()+" "+g.state;
        if(expected==null){
            ok(vehicle==null&&r.branch()==MARKSMAN&&r.ranged(),"vanilla high guard"+at);
        }else{
            ok(vehicle!=null&&WarMounts.marked(vehicle)&&vehicle.hasPassenger(r)&&
               BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).toString().equals(expected),"vehicle "+expected+at+" actual="+vehicle);
            ok(!vehicle.shouldBeSaved()&&!vehicle.save(new CompoundTag())&&!vehicle.saveAsPassenger(new CompoundTag()),
                "excluded from sector and passenger writes");
            ok(r.getX()>BASE.getX()+13,"formation movement "+expected+at);
            if(z>=15)ok(vehicle.getY()>67,"flight over wall"+at);
            var foe=Human.create(w);foe.muster(2,Human.RANGER,120,BASE,BASE,false);
            ok(foe.opponent(vehicle)&&!r.opponent(vehicle)&&WarMounts.rider(vehicle)==r,"identified combat mount");
            var pet=EntityType.HORSE.create(w);pet.setTamed(true);
            ok(!foe.opponent(pet)&&!r.opponent(pet),"private animal protected");
            var spare=EntityType.COW.create(w);
            ok(spare!=null&&!spare.startRiding(vehicle,true)&&vehicle.getPassengers().size()==1,"no extra rider");
            order(r,Army.Task.RETREAT,r.start);step(r,122);
            ok(r.getX()<BASE.getX()+4&&r.getVehicle()==vehicle,"ordered retreat "+expected+" "+r.position()+" "+g.state);
            watch.frontier.field.remember();
            var anchor=new BlockPos(g.x,g.y,g.z);
            ok(z==10?WarMounts.waterMark(w,anchor):Watch.clear(w,anchor),"restorable post floor "+anchor);
            attack(r,vehicle);
        }
        ok(g.group==group&&g.post==r.slot&&g.person.equals(id)&&w.getEntity(id)==r,"same rider and formation");
        if(z==0)unload(r,vehicle);
        else{
            if(z==10){
                r.stopRiding();
                ok(vehicle.isRemoved()&&r.isAlive()&&!r.isPassenger(),"no abandoned marine mount");
            }
            r.discard();
        }
        ok(vehicle==null||vehicle.isRemoved()&&!vehicle.isVehicle(),"retire temporary vehicle "+expected);
        watch.active.remove(r.slot);
        System.out.println("CHECK "+(expected==null?"foot archer":expected)+at+" post "+slot+" retained");
    }
    static void run(ServerLevel w,boolean ice)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var live=Watch.class.getDeclaredField("live");live.setAccessible(true);
        var prior=live.get(null);
        var watch=ctor.newInstance(w);
        try{
            var ledger=new Ledger();
            ledger.sim.found(new Expanse.Founding(3,0,2,0,1,1));
            watch.frontier=new Frontier(watch,w,ledger);
            live.set(null,watch);
            var proof=new MountChecks(watch);proof.arena();
            ok(WarMounts.ice()==ice,"optional mounts");
            ok(WarMounts.branch(180,1,ice)==SHIELD&&WarMounts.branch(183,1,ice)==PIKE,"infantry branches");
            var m=ledger.sim;
            ok(m.diplomacy.declare(m,m.diplomacy.preview(m,2))==Diplomacy.Result.OK,"wartime");
            proof.ride(181,Human.GUARD,0,"minecraft:horse");
            proof.ride(182,Human.GUARD,10,ice?"iceandfire:hippocampus":"minecraft:boat");
            proof.ride(185,Human.RANGER,19,ice?"iceandfire:hippogryph":null);
            proof.ride(202,Human.RANGER,26,ice?"iceandfire:amphithere":null);
            proof.coast();
            proof.highGuard();
            var horse=EntityType.HORSE.create(w);
            ok(horse!=null&&!WarMounts.marked(horse)&&horse.shouldBeSaved()&&horse.save(new CompoundTag()),"ordinary mount untouched");
            var restored=Ledger.read(ledger.save(new CompoundTag()));
            ok(restored.sim.army.roll.size()==6,"six durable guards, no extra soldiers");
            var shield=proof.post(180,Human.GUARD,0);
            var enemy=EntityType.HUSK.create(w);enemy.moveTo(BASE.getX()+7,BASE.getY(),BASE.getZ(),0,0);
            WarMounts.enlist(shield,watch);WarMounts.fight(shield,enemy);
            ok(shield.isUsingItem(),"shields up");
            shield.setTarget(null);shield.order.assign(shield,GuardOrder.Job.COVER,BASE.east(15),proof.time+200);
            proof.step(shield,15);
            ok(!shield.isUsingItem()&&shield.order.job==GuardOrder.Job.COVER,"shield lowered before rally");
            shield.discard();watch.active.remove(shield.slot);
        }finally{
            w.getChunkSource().removeRegionTicket(net.minecraft.server.level.TicketType.START,new ChunkPos(BASE),6,net.minecraft.util.Unit.INSTANCE);
            live.set(null,prior);
        }
    }
}
