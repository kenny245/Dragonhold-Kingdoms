package realm.kingdoms;

import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.*;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.ForgeRegistries;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.ForgeCheck.ok;

/** Exercise the registered dragons and real Forge hooks in the isolated server. */
final class AerieChecks {
    private static final BlockPos SEAT=new BlockPos(980,65,295);
    private static final int H=1,ENEMY=2;
    private static void arena(ServerLevel w,boolean extended)throws Exception{
        var field=Arrays.stream(ServerLevel.class.getDeclaredFields()).filter(f->f.getType()==PersistentEntitySectionManager.class)
            .findFirst().orElseThrow();field.setAccessible(true);
        var manager=(PersistentEntitySectionManager<?>)field.get(w);
        var base=new ChunkPos(SEAT);
        int radius=extended?5:2;
        for(int x=-radius;x<=(extended?7:2);x++)for(int z=-radius;z<=radius;z++){
            var chunk=new ChunkPos(base.x+x,base.z+z);
            w.getChunk(chunk.x,chunk.z);
            manager.updateChunkStatus(chunk,Visibility.TICKING);
            long until=System.nanoTime()+5_000_000_000L;
            w.getServer().managedBlock(()->{
                manager.tick();return manager.areEntitiesLoaded(chunk.toLong())||System.nanoTime()>until;
            });
            ok(manager.areEntitiesLoaded(chunk.toLong()),"aerie fixture chunk");
        }
        for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++)
            w.setBlock(SEAT.offset(x,-1,z),Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
    }
    private static List<TamableAnimal> dragons(ServerLevel w){
        return w.getEntitiesOfClass(TamableAnimal.class,new AABB(SEAT).inflate(72),Aerie::dragon);
    }
    private static List<Entity> parts(ServerLevel w){
        return w.getEntities((Entity)null,new AABB(SEAT).inflate(72),
            e->e.getClass().getName().equals("com.github.alexthe666.iceandfire.entity.EntityDragonPart"));
    }
    private static void step(Frontier f,int ticks){
        for(int i=0;i<ticks;i++){
            ((ServerLevelData)f.world.getLevelData()).setGameTime(f.world.getGameTime()+1);
            for(var mount:dragons(f.world))f.world.tickNonPassenger(mount);
            f.aerie.tick();
        }
    }
    private static Frontier reload(Frontier f){
        var data=Ledger.read(f.ledger.save(new CompoundTag()),f.watch.chart.sites);
        return f.watch.frontier=new Frontier(f.watch,f.world,data);
    }
    private static void safety(ServerLevel w,TamableAnimal dragon)throws Exception{
        var wall=SEAT.offset(-4,1,0);
        var plank=Blocks.OAK_PLANKS.defaultBlockState();
        w.setBlock(wall,plank,Masonry.FLAGS);
        boolean grief=w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        ok(grief&&!ForgeEventFactory.getMobGriefingEvent(w,dragon),"only the military dragon loses grief rights");
        var base=Class.forName("com.github.alexthe666.iceandfire.entity.EntityDragonBase");
        var blast=Class.forName("com.github.alexthe666.iceandfire.entity.IafDragonDestructionManager");
        base.getMethod("breakBlock",BlockPos.class).invoke(dragon,wall);
        ok(w.getBlockState(wall)==plank,"individual IAF block break");
        for(String action:List.of("destroyAreaBreath","destroyAreaCharge")){
            blast.getMethod(action,Level.class,BlockPos.class,base).invoke(null,w,wall,dragon);
            ok(w.getBlockState(wall)==plank&&w.isEmptyBlock(wall.above()),"IAF "+action);
        }
        w.explode(dragon,wall.getX()+.5,wall.getY()+.5,wall.getZ()+.5,4,true,Level.ExplosionInteraction.TNT);
        ok(w.getBlockState(wall)==plank&&w.isEmptyBlock(wall.above()),"explosion with fire");
        var pet=(TamableAnimal)ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse("iceandfire:fire_dragon")).create(w);
        pet.setTame(true);pet.setOwnerUUID(UUID.randomUUID());
        ok(!Aerie.dragon(pet)&&ForgeEventFactory.getMobGriefingEvent(w,pet)&&pet.shouldBeSaved()&&
            grief==w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING),"no global or personal dragon changes");
        pet.discard();
    }
    private static void alert(Frontier f,boolean raised){
        int key=f.sim.capital(H);
        if(raised)f.alarms.sample(key,H,true,SEAT,SEAT,f.world.getGameTime());
        else f.alarms.restored(key);
    }
    // One isolated sortie per species. Track actual health, not just a
    // counter in the controller. A truce interrupts the third breath.
    private static void elements(Frontier f)throws Exception{
        var w=f.world;var g=f.sim.realms[H].guardian;int original=g.kind;
        var treaty=f.sim.diplomacy.pair(H,ENEMY);var relation=treaty.relation;
        for(int kind=1;kind<=3;kind++){
            g.kind=kind;
            var guard=Human.create(w);guard.muster(ENEMY,Human.GUARD,125,SEAT,SEAT,true);
            guard.setNoAi(true);ok(w.addFreshEntity(guard),"exposed guard");f.watch.active.put(guard.slot,guard);
            alert(f,true);
            for(int i=0;i<=10&&dragons(w).isEmpty();i++)step(f,1);
            var mount=dragons(w).get(0);var rider=mount.getControllingPassenger();
            var breathing=mount.getClass().getMethod("isBreathingFire");
            String damage=List.of("","dragon_fire","dragon_ice","dragon_lightning").get(kind);
            var hits=new ArrayList<Integer>();boolean attacking=false,rested=false;
            for(int tick=1;tick<=140;tick++){
                if(tick==125)treaty.relation=Diplomacy.Relation.TRUCE;
                var last=mount.position();float hp=guard.getHealth();
                w.tickNonPassenger(guard);step(f,1);
                if(tick==125)ok(mount.isRemoved()&&rider.isRemoved(),"no stale target after a truce between searches");
                if(tick<125){
                    ok(rider.getVehicle()==mount&&mount.isNoAi()&&mount.getTarget()==null&&
                        last.distanceToSqr(mount.position())<=.521*.521,"one controlled flight step and native saddle");
                    boolean exhaling=(boolean)breathing.invoke(mount);
                    if(tick<30&&exhaling)attacking=true;
                    if(tick>=40&&tick<50&&!exhaling)rested=true;
                    if(tick==124)ok(exhaling,"third breath before truce");
                }
                if(guard.getHealth()<hp){
                    hits.add(tick);
                    var source=guard.getLastDamageSource();
                    ok(source!=null&&source.getEntity()==mount&&source.getMsgId().equals(damage)&&
                        hp-guard.getHealth()<=6.001,"one native hit from the active dragon: "+source);
                }
            }
            System.out.println("CHECK "+damage+" hit ticks="+hits+" truce=125");
            ok(attacking&&rested&&hits.equals(List.of(30,80))&&guard.isAlive()&&dragons(w).isEmpty()&&
                rider.isRemoved()&&parts(w).isEmpty(),"two single hits, no delayed or friendly hit after peace");
            alert(f,false);guard.discard();f.watch.active.remove(guard.slot);
            treaty.relation=relation;
        }
        g.kind=original;
    }
    private static void cover(Frontier f){
        var w=f.world;
        var inside=Human.create(w);var other=Human.create(w);var outside=Human.create(w);
        var street=SEAT.west(6);
        inside.muster(ENEMY,Human.GUARD,125,SEAT,SEAT,true);
        other.muster(ENEMY,Human.GUARD,127,SEAT.east(),SEAT.east(),true);
        outside.muster(ENEMY,Human.GUARD,126,street,street,true);
        var wall=Blocks.OAK_PLANKS.defaultBlockState();
        var roof=BlockPos.betweenClosed(SEAT.offset(-3,3,-3),SEAT.offset(3,3,3));
        for(var pos:roof){
            ok(w.isEmptyBlock(pos),"clear before adding cover");
            w.setBlock(pos,wall,Masonry.FLAGS);
        }
        var guards=List.of(inside,other,outside);
        try{
            for(var guard:guards){
                guard.setNoAi(true);ok(w.addFreshEntity(guard),"three attackers");
                f.watch.active.put(guard.slot,guard);
            }
            alert(f,true);step(f,150);
            ok(inside.getHealth()==inside.getMaxHealth()&&other.getHealth()==other.getMaxHealth()&&
                outside.getHealth()<outside.getMaxHealth(),"two covered soldiers cannot mask an exposed one");
            for(var pos:roof)ok(w.getBlockState(pos)==wall,"roof survived the engagement");
            other.discard();f.watch.active.remove(other.slot);
            outside.setHealth(outside.getMaxHealth());outside.invulnerableTime=0;
            step(f,100);
            ok(inside.getHealth()==inside.getMaxHealth()&&outside.getHealth()<outside.getMaxHealth(),"one covered soldier");
            outside.discard();f.watch.active.remove(outside.slot);
            step(f,60);
            ok(inside.getHealth()==inside.getMaxHealth(),"never hit through the last roof");
            for(var pos:roof)w.setBlock(pos,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            step(f,100);
            ok(inside.getHealth()<inside.getMaxHealth(),"retarget when cover is gone");
        }finally{
            alert(f,false);step(f,11);
            for(var pos:roof)w.setBlock(pos,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            for(var guard:guards){guard.discard();f.watch.active.remove(guard.slot);}
        }
        System.out.println("CHECK mixed exposure with two, one and no sheltered attackers");
    }
    private static Object field(Object on,String name)throws ReflectiveOperationException{
        var member=on.getClass().getDeclaredField(name);member.setAccessible(true);return member.get(on);
    }
    private static Human invader(Frontier f,int slot,BlockPos at){
        var guard=Human.create(f.world);guard.muster(ENEMY,Human.GUARD,slot,at,at,true);
        guard.setNoAi(true);ok(f.world.addFreshEntity(guard),"attacker");f.watch.active.put(slot,guard);
        return guard;
    }
    private static Object deploy(Frontier f)throws Exception{
        var slots=(Object[])field(f.aerie,"flights");
        alert(f,true);
        for(int i=0;i<=10&&slots[H]==null;i++)step(f,1);
        ok(slots[H]!=null,"one active flight");
        return slots[H];
    }
    private static void dismiss(Frontier f,Human... guards){
        alert(f,false);step(f,11);
        for(var guard:guards)if(guard!=null){guard.discard();f.watch.active.remove(guard.slot);}
    }
    private static void ruler(Frontier f,FakePlayer witness)throws Exception{
        var treaty=f.sim.diplomacy.pair(0,H);
        var prior=treaty.relation;int revision=treaty.revision,declared=treaty.declaration;
        treaty.relation=Diplomacy.Relation.HOSTILE;treaty.revision=treaty.declaration=1;
        var inside=invader(f,125,SEAT);Human later=null;
        var roof=BlockPos.betweenClosed(SEAT.offset(-3,3,-3),SEAT.offset(3,3,3));
        witness.moveTo(SEAT.getX()-5.5,SEAT.getY(),SEAT.getZ()+.5,0,0);
        try{
            ok(f.allowed(witness)&&Court.actual(witness)&&f.sim.combatants(H,0),"admitted hostile ruler");
            for(var p:roof)f.world.setBlock(p,Blocks.OAK_PLANKS.defaultBlockState(),Masonry.FLAGS);
            var flight=deploy(f);
            for(int i=0;i<120&&field(flight,"aiming")!=witness;i++)step(f,1);
            ok(field(flight,"aiming")==witness,"a soldier under cover cannot shield a ruler");
            later=invader(f,126,SEAT.east(9));
            step(f,11);
            ok(field(flight,"aiming")==witness,"new arrivals cannot reset an authorized wind-up");
            witness.setGameMode(GameType.CREATIVE);step(f,1);
            ok(!Court.actual(witness)&&field(flight,"aiming")!=witness&&field(flight,"target")==later,
                "immediately release an ineligible sovereign");
            System.out.println("CHECK sovereign selected despite cover, lock retained until eligibility ends");
        }finally{
            witness.setGameMode(GameType.SURVIVAL);
            dismiss(f,inside,later);
            for(var p:roof)f.world.setBlock(p,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            treaty.relation=prior;treaty.revision=revision;treaty.declaration=declared;
        }
    }
    private static void manoeuvres(Frontier f)throws Exception{
        var w=f.world;
        var first=invader(f,125,SEAT);
        deploy(f);step(f,30);
        ok(first.getHealth()<first.getMaxHealth(),"first attack connected");
        var next=invader(f,126,SEAT.east(3));
        first.discard();f.watch.active.remove(first.slot);
        int elapsed=0;
        while(elapsed<85&&next.getHealth()==next.getMaxHealth()){step(f,1);elapsed++;}
        ok(elapsed>=50&&next.getHealth()<next.getMaxHealth(),"no second hit during recovery after retargeting");
        dismiss(f,next);
        var near=invader(f,125,SEAT);var far=invader(f,126,SEAT.east(62));
        int chunks=w.getChunkSource().getLoadedChunksCount();
        var flight=deploy(f);var mount=(TamableAnimal)field(flight,"mount");var rider=mount.getControllingPassenger();
        near.discard();f.watch.active.remove(near.slot);
        for(int tick=0;tick<200&&far.getHealth()==far.getMaxHealth();tick++){
            var before=mount.position();step(f,1);
            ok(!mount.isRemoved()&&mount.getControllingPassenger()==rider&&
                mount.position().distanceToSqr(before)<=.521*.521,"continuous flight to a distant field unit");
        }
        ok(far.getHealth()<far.getMaxHealth()&&w.getChunkSource().getLoadedChunksCount()==chunks,
            "same pair closes the gap on loaded terrain");
        dismiss(f,far);
        var turn=invader(f,125,SEAT);
        flight=deploy(f);mount=(TamableAnimal)field(flight,"mount");
        step(f,5);
        double yaw=Math.toRadians(mount.getYRot());
        turn.moveTo(mount.getX()+34*Math.sin(yaw),SEAT.getY(),mount.getZ()-34*Math.cos(yaw),0,0);
        step(f,1);
        var mouth=(net.minecraft.world.phys.Vec3)mount.getClass().getMethod("getHeadPosition").invoke(mount);
        ok(mount.distanceTo(turn)<40&&mouth.distanceTo(turn.getEyePosition())>40&&
            Watch.loaded(w,BlockPos.containing(mouth.lerp(turn.getEyePosition(),.5)),22)&&mount.hasLineOfSight(turn),
            "exposed but out of mouth range");
        ok(((Map<?,?>)field(flight,"screened")).isEmpty()&&(long)field(flight,"nextRun")<=w.getGameTime(),
            "distance is not cover or a spent attack");
        dismiss(f,turn);
        var runner=invader(f,125,SEAT);
        flight=deploy(f);mount=(TamableAnimal)field(flight,"mount");
        var origin=runner.position();var across=mount.position().subtract(origin).multiply(1,0,1).normalize();
        for(int i=1;i<=22;i++){
            var at=origin.add(across.scale(i*.6));runner.moveTo(at.x,at.y,at.z,0,0);step(f,1);
        }
        ok(field(flight,"aiming")==null&&(long)field(flight,"nextRun")<=w.getGameTime()&&
            runner.getHealth()==runner.getMaxHealth(),"crossing directly beneath the mount interrupts, no hit or full cooldown");
        step(f,50);
        ok(runner.getHealth()<runner.getMaxHealth(),"realign and complete the next attack");
        dismiss(f,runner);
        System.out.println("CHECK range, interrupted run, continuous distant intercept and loaded chunks");
    }
    private static void pitchedBattle(Frontier f){
        var w=f.world;
        // Separate kingdom, rider and encounter. No capital warning this time.
        var guard=Human.create(w);guard.muster(H,Human.GUARD,65,SEAT,SEAT,true);
        guard.setNoAi(true);ok(w.addFreshEntity(guard),"marcher");f.watch.active.put(guard.slot,guard);
        var t=new Town(ENEMY,true);t.id=1;t.made=t.stage=1;t.surveyed=true;
        t.x=SEAT.getX();t.base=t.y=SEAT.getY()-1;t.z=SEAT.getZ();f.sim.towns.add(t);
        var battle=new Battle();battle.id=1;battle.attacker=H;battle.defender=ENEMY;
        battle.destination=t.id;battle.force=12;battle.local=8;battle.arrival=f.sim.turn+1;
        battle.finish=battle.arrival+4;f.sim.wars.add(battle);
        step(f,11);ok(dragons(w).isEmpty(),"troops still on the road");
        battle.force=11;f.sim.turn++;step(f,11);ok(dragons(w).isEmpty(),"small engagement");
        battle.force=12;step(f,11);
        ok(dragons(w).size()==1,"a major engagement after arrival");
        var rider=dragons(w).get(0).getControllingPassenger();
        ok(Aerie.knight(rider)&&rider.hurt(w.damageSources().generic(),10000),"lethal rider hit");
        step(f,12);var g=f.sim.realms[ENEMY].guardian;
        ok(g.lost&&g.knight==0&&g.vitality>0&&dragons(w).isEmpty(),"no replacement knight or abandoned mount");
        guard.discard();
    }
    private static void airDefence(Frontier f,TamableAnimal mount)throws Exception{
        var w=f.world;
        var clock=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");clock.setAccessible(true);
        int original=clock.getInt(w.getServer());
        var archer=Human.create(w);archer.muster(ENEMY,Human.RANGER,120,SEAT.east(3),SEAT.east(3),false);
        archer.arrows=20;
        ok(w.addFreshEntity(archer),"defender");f.watch.active.put(archer.slot,archer);WarMounts.enlist(archer,f.watch);
        try{
            step(f,6);
            var knight=mount.getControllingPassenger();
            var part=parts(w).stream().filter(p->Aerie.body(p)==mount).findFirst().orElseThrow();
            ok(archer.opponent(knight)&&archer.opponent(mount)&&archer.opponent(part)&&
                archer.canAttack(mount)&&WarMounts.rider(mount)==knight,"military targets include dragon and parts");
            var before=mount.getHealth();
            var relation=f.sim.diplomacy.pair(H,ENEMY);
            var friend=new Human.WatchArrow(w,archer);friend.setDeltaMovement(0,2,0);
            relation.relation=Diplomacy.Relation.TRUCE;
            friend.onHitEntity(new net.minecraft.world.phys.EntityHitResult(part));
            ok(!archer.opponent(mount)&&!archer.opponent(part)&&mount.getHealth()==before,"truce applies to arrows in flight");
            relation.relation=Diplomacy.Relation.HOSTILE;
            var arrow=new Human.WatchArrow(w,archer);arrow.setDeltaMovement(0,2,0);
            arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(part));
            ok(mount.getHealth()<before,"wing hit reaches active dragon "+mount.getHealth()+"/"+before);
            var hp=mount.getHealth();
            int tracking=0,shots=0;
            for(int i=0;i<140&&archer.isAlive()&&mount.isAlive();i++){
                step(f,1);clock.setInt(w.getServer(),(int)w.getGameTime());
                w.tickNonPassenger(archer);
                if(archer.getTarget()==mount||archer.getTarget()==knight)tracking++;
                for(var shot:w.getEntitiesOfClass(Human.WatchArrow.class,new AABB(SEAT).inflate(70))){
                    if(shot.tickCount==0)shots++;
                    w.tickNonPassenger(shot);
                }
            }
            ok(archer.isAlive()&&tracking>0&&archer.arrows<20&&shots>0,"real airborne acquisition and shots: "+tracking+"/"+shots);
            System.out.println("CHECK defending archer tracked="+tracking+" ticks shots="+shots+
                " natural damage="+(hp-mount.getHealth())+" part hit="+(before-hp)+" truce protected");
        }finally{
            clock.setInt(w.getServer(),original);
            f.watch.active.remove(archer.slot);archer.discard();
            for(var shot:w.getEntitiesOfClass(Human.WatchArrow.class,new AABB(SEAT).inflate(70)))shot.discard();
        }
    }
    static void run(ServerLevel w,boolean ice)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var live=Watch.class.getDeclaredField("live");live.setAccessible(true);
        var prior=live.get(null);var watch=ctor.newInstance(w);var old=watch.chart.sites;
        boolean continent=watch.chart.continent;long clock=w.getGameTime();
        var difficulty=w.getDifficulty();boolean spawning=w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
        boolean host="crownRider".equals(System.getProperty("check.phase"));
        var witness=new FakePlayer(w,host?new GameProfile(new UUID(45,781),"CourtGuest"):
            new GameProfile(new UUID(150,654),"AerieTester"));
        try{
            var plain=new Expanse();plain.found(new Founding(0,0,0,1,1,1));
            ok(Arrays.stream(plain.realms).allMatch(r->r.guardian==null),"no royal clutch without founding eggs");
            watch.chart.sites=List.of(new Site(0,0,0,64,0,0),new Site(H,0,SEAT.getX(),64,SEAT.getZ(),0));
            watch.chart.continent=true;
            var data=new Ledger();data.sim.continent=true;data.terrain=Terrain.start(w,watch.chart);
            // Also load this save without IAF. No costs, replacement egg or deployment are permitted.
            data.sim.found(new Founding(0,2,0,1,1,1),w.getSeed());
            var f=watch.frontier=new Frontier(watch,w,data);live.set(null,watch);
            var r=f.sim.realms[H];var g=r.guardian;
            ok(f.sim.realms[0].guardian==null&&Arrays.stream(f.sim.realms).filter(n->n.guardian!=null).count()==7,"player already collected");
            int food=r.grain,wood=r.wood,coins=r.treasury;
            r.treasury=11;f.sim.turn=DAY;f.aerie.tick();
            ok(g.age==0&&r.wood==wood,"poor kingdom cannot feed an egg");
            r.treasury=coins;f.sim.turn=2*DAY;f.aerie.tick();f.aerie.tick();
            if(!ice){
                ok(g.age==0&&r.wood==wood&&r.grain==food&&dragons(w).isEmpty(),"absent IAF suspended");
                ok(reload(f).sim.realms[H].guardian.age==0,"absent IAF retains the save");
                System.out.println("CHECK royal egg register preserved without Ice and Fire, zero spending");return;
            }
            ok(g.age==1&&r.wood==wood-1,"one paid day, no catch-up");
            for(int i=2;i<=Guardian.READY;i++){f.sim.turn=(i+1)*DAY;f.aerie.tick();}
            ok(g.ready()&&r.grain==food-2*(Guardian.READY-Guardian.HATCH)&&r.wood==wood-Guardian.HATCH&&r.treasury==coins,
                "incubation and training use only available stocks");
            f.sim.turn+=DAY;f.aerie.tick();
            ok(r.grain==food-2*(Guardian.READY-Guardian.HATCH)&&g.lastDay==f.sim.turn/DAY,
                "no costs when fully trained and unwounded");
            arena(w,host);
            w.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,w.getServer());
            ok(watch.wildEnabled(),"wartime fixture");
            witness.moveTo(SEAT.getX()+5,65,SEAT.getZ()+3,0,0);w.addNewPlayer(witness);
            if(host){
                ruler(f,witness);manoeuvres(f);return;
            }
            elements(f);
            cover(f);
            var guard=Human.create(w);guard.muster(ENEMY,Human.GUARD,125,SEAT,SEAT,true);
            guard.setNoAi(true);ok(w.addFreshEntity(guard),"attacker");watch.active.put(guard.slot,guard);
            step(f,11);ok(dragons(w).isEmpty(),"ordinary skirmish cannot deploy");
            var eave=SEAT.offset(-15,17,6);
            var priorRoof=w.getBlockState(eave);
            w.setBlock(eave,Blocks.SPRUCE_PLANKS.defaultBlockState(),Masonry.FLAGS);
            int loaded=w.getChunkSource().getLoadedChunksCount();
            alert(f,true);step(f,12);
            ok(dragons(w).size()==1,"one dragon at an imperilled capital, kind="+g.kind+" alert="+f.alarms.active(3)+
                " loaded="+Watch.loaded(w,SEAT,18)+" enemy="+guard.isAddedToWorld()+" hostile="+f.sim.combatants(H,ENEMY));
            var mount=dragons(w).get(0);var id=mount.getUUID();
            ok(mount.getY()>=eave.getY()+4&&w.getBlockState(eave).is(Blocks.SPRUCE_PLANKS)&&
                w.getChunkSource().getLoadedChunksCount()==loaded,"wings clear the adjacent roof without loading terrain");
            w.setBlock(eave,priorRoof,Masonry.FLAGS);
            var rider=mount.getControllingPassenger();
            ok(Aerie.knight(rider)&&f.aerie.current(rider)&&!watch.retired(rider)&&!mount.shouldBeSaved()&&!rider.shouldBeSaved()&&
                !mount.saveAsPassenger(new CompoundTag()),"knight rides in the saddle, no duplicate chunk save");
            ok(!Watch.nearDragon(w,SEAT,42),"not a dragon raid");
            var start=mount.position();float initial=guard.getHealth();
            safety(w,mount);
            mount.setTarget(witness);ok(mount.getTarget()==null,"no uncontrolled attacks");
            step(f,42);
            ok(guard.getHealth()<initial&&mount.position().distanceToSqr(start)>2&&rider.getVehicle()==mount&&dragons(w).size()==1,
                "real movement and damage hp="+guard.getHealth()+" displacement="+mount.position().distanceToSqr(start));
            ok(!parts(w).isEmpty()&&parts(w).stream().allMatch(p->WarMounts.marked(p)&&!p.shouldBeSaved()),
                "multipart wings and head cannot remain in the save, parts="+parts(w).size());
            ok(mount.hurt(w.damageSources().generic(),8),"military dragon can be injured");step(f,1);
            double previous=g.vitality;
            ok(previous>0&&previous<1,"health observed");
            var publicState=Chronicle.decode(Chronicle.view(f.sim)).realms[H].guardian;
            ok(publicState.vitality==previous&&publicState.knight==g.knight,"snapshot health is not the default");
            mount.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);step(f,1);
            ok(!g.lost&&rider.isRemoved()&&parts(w).isEmpty(),"chunk unload is not a casualty");
            step(f,11);
            ok(dragons(w).size()==1&&dragons(w).get(0).getUUID().equals(id)&&Math.abs(g.vitality-previous)<.0001,
                "one returning wounded dragon");
            alert(f,false);step(f,11);
            ok(dragons(w).isEmpty()&&rider.isRemoved(),"stand down");
            f=reload(f);g=f.sim.realms[H].guardian;
            alert(f,true);step(f,1);
            ok(dragons(w).size()==1&&dragons(w).get(0).getUUID().equals(id)&&Math.abs(g.vitality-previous)<.0001,
                "same dragon and wounds after reload");
            mount=dragons(w).get(0);
            airDefence(f,mount);
            ok(mount.hurt(w.damageSources().generic(),10000),"lethal hit");
            step(f,2);
            ok(g.lost&&dragons(w).isEmpty(),"a harvestable body is a permanent loss");
            f=reload(f);alert(f,true);step(f,12);
            ok(f.sim.realms[H].guardian.lost&&dragons(w).isEmpty(),"no second egg or revival");
            guard.discard();watch.active.remove(guard.slot);
            pitchedBattle(f);
            System.out.println("CHECK Aerie paid rearing, capital and pitched battle, IAF saddle/breath/charge/grief, fire explosion, multipart unload, UUID and permanent losses");
        }finally{
            if(witness.isAddedToWorld())w.removePlayerImmediately(witness,Entity.RemovalReason.DISCARDED);
            if(ice){
                w.getServer().setDifficulty(difficulty,true);
                w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(spawning,w.getServer());
            }
            ((ServerLevelData)w.getLevelData()).setGameTime(clock);
            watch.chart.sites=old;watch.chart.continent=continent;live.set(null,prior);
        }
    }
}
