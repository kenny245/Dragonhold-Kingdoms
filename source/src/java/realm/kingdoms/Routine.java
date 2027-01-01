package realm.kingdoms;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import static realm.kingdoms.Temper.Act.*;

/** A short-lived plan. The person, injuries, cargo and accepted jobs survive
 * an interruption, but an old path or a seat reservation never does. */
final class Routine {
    Temper.Act action=WALK, interrupted=WALK;
    BlockPos spot, danger, inn, handoff;
    HaulPath haul;
    int trip, eating, stepDirection, centering;
    long next, began, routeAt, safeAfter, askAfter, visitUntil, sleepAfter;
    UUID visitor;
    Meeting meeting;
    long greetAt,restUntil,familyAfter,companyCheck,receiveAfter;
    boolean companyNear;
    // Resident-only distance hysteresis. Physics, combat, the actual entity
    // and the census epoch stay live. No NoAI flag ever enters entity NBT.
    boolean coarse;
    long checkRange,summaryAt,outing=Long.MIN_VALUE;
    int retries;
    double distance;
    BlockPos gather,lastAim;
    WarAlarm.Alert warning;
    BlockPos refuge;
    long musterAt;
    void leaveAlarm(Watch w,Human h){
        stop(w,h);
        warning=null;refuge=gather=lastAim=null;
        retries=0;next=musterAt=0;
    }
    void advanceSummary(Watch w,Human h,long now){
        var p=h.person;var b=p.body;
        if(now<=p.last)return;
        int time=Math.floorMod(w.world.getDayTime(),24000);
        boolean resting=inn!=null?time>=300&&time<4400:time>=13200&&time<23000;
        b.advance(now-p.last,resting||b.sleepy?Body.Effort.SLEEP:b.tired?Body.Effort.REST:Body.Effort.IDLE,true);
        long previous=p.last;p.last=now;
        if(b.hungry&&p.account.joined)Cooperative.serve(w.book.people,p,now);
        if(previous/1200!=now/1200)p.memory.fade(now);
        p.position=h.blockPosition().asLong();p.health=h.getHealth();
        w.book.setDirty();
    }
    void wake(Watch w,Human h,long now){
        if(!coarse)return;
        advanceSummary(w,h,now);
        coarse=false;h.person.distant=false;h.civilGoals(true);
        next=routeAt=0;gather=lastAim=null;retries=0;
    }
    boolean light(Watch w,Human h,long now){
        if(!h.resident()||h.guard()||h.isPassenger()||h.hurtTime>0||h.isOnFire()||
            h.isInWaterOrBubble()||h.getTarget()!=null||visitor!=null&&now<visitUntil||
            h.person.dutyUntil>now||h.person.sentUntil>now||now<safeAfter||h.person.body.startled){
            wake(w,h,now);return false;
        }
        if(now>=checkRange){
            var rules=MarketLife.RULES;
            checkRange=now+rules.distanceTicks()-Math.floorMod(now+h.getId(),rules.distanceTicks());
            boolean near=w.nearby(h.blockPosition(),coarse?rules.fullRadius():rules.sleepRadius());
            if(near)wake(w,h,now);
            else if(!coarse){
                if(meeting!=null)meeting.cancel(now);
                stop(w,h);visitor=null;
                h.civilGoals(false);
                h.person.distant=coarse=true;summaryAt=now;
            }
        }
        if(coarse&&now>=summaryAt){
            advanceSummary(w,h,now);
            summaryAt=now+MarketLife.RULES.summaryTicks();
        }
        return coarse;
    }
    Body.Effort doing(Human h){
        if(h.isSleeping()||action==SLEEP&&h.person!=null&&h.person.home!=0&&
                BlockPos.of(h.person.home).distToCenterSqr(h.position())<=12)return Body.Effort.SLEEP;
        if(h.getTarget()!=null)return Body.Effort.SPRINT;
        if(action==COVER&&!h.guard())return warning!=null&&h.getNavigation().isDone()?Body.Effort.REST:Body.Effort.SPRINT;
        if(!h.getNavigation().isDone())return Body.Effort.WALK;
        if(h.crew()&&h.swinging||action==WORK&&h.swinging)return Body.Effort.WORK;
        if(h.crew()&&h.getTarget()==null&&h.hurtTime==0&&h.level().getGameTime()>=safeAfter){
            // Off-shift rest is physiological, not a fake bed POI. A moving
            // worker or one actually using a tool has already returned above.
            if(h.level().isNight())return Body.Effort.SLEEP;
            if(h.peer!=0){
                long now=h.level().getGameTime();
                if(now>=companyCheck){
                    companyCheck=now+160+Math.floorMod(h.getId(),47);
                    companyNear=!h.level().getEntitiesOfClass(Human.class,h.getBoundingBox().inflate(8,3,8),
                        v->v!=h&&v.isAlive()&&v.house()==h.house()&&h.hasLineOfSight(v)).isEmpty();
                }
                if(companyNear&&Math.floorMod(now/200+h.getId(),4)==0)return Body.Effort.TALK;
            }
        }
        if(h.guard()||h.crew())return Body.Effort.REST;
        return switch(action){
            case TALK,HELP -> Body.Effort.TALK;
            case REST,EAT -> Body.Effort.REST;
            default -> Body.Effort.IDLE;
        };
    }
    void stop(Watch w,Human h){
        w.streets.release(h);
        h.getNavigation().stop();
        eating=stepDirection=0;routeAt=0;
    }
    void set(Watch w,Human h,Temper.Act nextAction,long now){
        if(action==nextAction)return;
        if(nextAction==TALK)interrupted=action;
        if(action==WORK){Harvest.putDown(h);Provision.abandon(w.frontier,h);}
        stop(w,h);began=now;action=nextAction;
    }
    void alarm(Human h,BlockPos from,long until){
        if(h.level() instanceof net.minecraft.server.level.ServerLevel w)Provision.abandon(Watch.border(w),h);
        danger=from;safeAfter=Math.max(safeAfter,until);
        next=0;visitor=null;eating=0;
        if(h.isSleeping())h.stopSleeping();
    }
    private void avoid(Watch w,Human h,long now){
        if(h.isSleeping())h.stopSleeping();
        set(w,h,COVER,now);
        if(!h.getNavigation().isDone())return;
        if(danger!=null){
            var p=h.blockPosition();
            double d=Math.max(1,Math.sqrt(p.distSqr(danger)));
            var away=p.offset((int)((p.getX()-danger.getX())*11/d),0,(int)((p.getZ()-danger.getZ())*11/d));
            if(w.streets.walk(w,h,away,1.15,3))return;
        }
        w.streets.walk(w,h,Streets.address(h,true),1.05,2);
    }
    private boolean receive(Watch w,Human h,long now){
        if(visitor==null)return false;
        var player=w.court.player(visitor);
        if(now>=visitUntil||player==null||!player.isAlive()||player.distanceToSqr(h)>36||!h.hasLineOfSight(player)){
            visitor=null;return false;
        }
        set(w,h,TALK,now);
        h.getLookControl().setLookAt(player,30,25);
        return true;
    }
    private static final Item[] FOOD={Items.BREAD,Items.BAKED_POTATO,Items.COOKED_BEEF,Items.CARROT,Items.APPLE};
    private Item meal(Human h){
        for(var item:FOOD)if(h.getInventory().countItem(item)>0)return item;
        return null;
    }
    void dine(Watch w,Human h,long now){
        var item=meal(h);
        if(item==null){
            if(h.resident()&&!h.guard()&&w.frontier!=null){
                if(!Cooperative.serve(w.book.people,h.person,now)){
                    askAfter=now+240+Math.floorMod(h.getUUID().hashCode(),180);
                    if(!h.person.memory.recent(Memories.Kind.HUNGER,now-2400))
                        h.person.memory.note(w.book.people.next(),now,Memories.Kind.HUNGER,null,true);
                }else{
                    h.swing(InteractionHand.MAIN_HAND);
                    h.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT,.5f,1.1f);
                }
                w.book.setDirty();return;
            }
            var bread=new ItemStack(Items.BREAD);
            if(h.getInventory().canAddItem(bread)&&Provision.hasMeal(w.world,h)&&now-began<800){
                if(Provision.takeMeal(w.world,h)){
                    var left=h.getInventory().addItem(bread);
                    if(!left.isEmpty())h.spawnAtLocation(left);
                }
            }else{
                askAfter=now+300;
                var memory=h.person.memory;
                if(!memory.recent(Memories.Kind.HUNGER,now-2400))
                    memory.note(w.book.people.next(),now,Memories.Kind.HUNGER,null,true);
            }
            return;
        }
        if(eating++==0){
            h.swing(InteractionHand.MAIN_HAND);return;
        }
        w.world.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(item)),
            h.getX(),h.getEyeY()-.23,h.getZ(),5,.13,.09,.13,.03);
        if(eating<3)return;
        eating=0;
        if(!h.getInventory().removeItemType(item,1).isEmpty()){
            Life.meal(h);
            h.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT,.5f,1.1f);
        }
    }
    // A dispatched guard may finish a real meal in the pack, but never
    // deserts a post or double-draws the rations issued by an expedition.
    void dutyMeal(Watch w,Human h,long now){
        if(h.getTarget()!=null||now<safeAfter||h.hurtTime>0){eating=0;return;}
        if(!h.person.body.hungry||now<next)return;
        next=now+20;
        if(meal(h)!=null)dine(w,h,now);
        else if(w.frontier!=null&&Provision.dutyRation(w,h)){
            // Once-only: the store debit happened first. Even if the entity
            // unloads before the next bite, recover this same loaf in its bag.
            var left=h.getInventory().addItem(new ItemStack(Items.BREAD));
            if(!left.isEmpty())h.spawnAtLocation(left);
            Life.capture(w,h);
        }
    }
    private boolean bedtime(Watch w,Human h,long now){
        var bed=Streets.address(h,true);
        if(bed==null)return false;
        // The address survives streaming. Only the local leg needs terrain
        // now. Never inspect or sleep in the bed until its chunk is present.
        if(!Watch.loaded(w.world,bed,1))
            return !h.getNavigation().isDone()||w.streets.walk(w,h,bed,.8,2);
        if(h.person.home!=0){
            // Night workers have a rest point, children share a room, neither takes another person's bed.
            if(bed.distToCenterSqr(h.position())>12){
                return !h.getNavigation().isDone()||w.streets.walk(w,h,bed,.8,2);
            }
            return true;
        }
        var state=w.world.getBlockState(bed);
        if(!(state.getBlock() instanceof BedBlock)||state.getValue(BedBlock.PART)!=BedPart.HEAD||state.getValue(BedBlock.OCCUPIED))
            return false;
        if(bed.distToCenterSqr(h.position())<4.5){
            h.startSleeping(bed);return true;
        }
        return !h.getNavigation().isDone()||w.streets.walk(w,h,bed,.8,1);
    }
    private Temper.Act choose(Human h,long now,boolean shift,boolean night){
        var b=h.person.body;
        if(now<safeAfter||b.startled)return COVER;
        if(now>=askAfter&&(b.hungry||eating>0||b.energy<425&&h.person.memory.recent(Memories.Kind.HUNGER,now-24000)))
            return EAT;
        if((night||b.sleepy)&&now>=sleepAfter)return SLEEP;
        if(b.tired||b.pain>=500||night||now<restUntil)return REST;
        if(h.person.sentUntil>now)return BUILD;
        if(h.isBaby())return WALK;
        var traits=h.person.traits();
        var best=WALK;
        int score=traits.rate(best,b,shift,night,false,0);
        if(shift){
            int work=traits.rate(WORK,b,true,night,false,0);
            if(work>score){best=WORK;score=work;}
        }
        if(action==best||now-began>260||action==COVER||action==EAT||action==SLEEP||action==BUILD||action==TALK)return best;
        int current=traits.rate(action,b,shift,night,false,0);
        return Temper.change(current,score,now-began)?best:action;
    }
    // A work address can outlive its assignment. Apply the same interruption
    // rules before the first step as on each subsequent tick.
    boolean canAdjust(Human h,long now){
        return h.person.sentUntil>now&&!h.isSleeping()&&visitor==null&&now>=safeAfter&&
            !h.person.body.startled&&h.getTarget()==null;
    }
    void step(Watch w,Human h,long now){
        if(w.frontier!=null&&w.frontier.alarms.shelter(h,now))return;
        if(centering>0){
            if(!canAdjust(h,now)||!w.streets.finishStep(w,h,now))centering=0;
            else centering--;
            if(centering==0){
                handoff=null;
                if(action!=BUILD)w.streets.release(h);
            }
        }
        if(now<next)return;
        if(h.resident())h.person.account.role=Harvest.role(h);
        if(Inspector.ENABLED)Observation.street(h,now);
        int salt=h.getUUID().hashCode();
        next=now+15+Math.floorMod(salt,9);
        int time=Math.floorMod(w.world.getDayTime()+Math.floorMod(salt,1901)-950,24000);
        // An innkeeper's original night shift survives the villager brain handoff.
        boolean reception=inn!=null&&(w.world.isNight()||w.world.isThundering());
        boolean night=inn==null?time>=13200&&time<23000:!reception&&time>=300&&time<4400;
        boolean shift=time>=1150&&time<5300||time>=6800&&time<10100;
        var b=h.person.body;
        if(h.isSleeping()){
            if(reception||now<safeAfter||!night&&!b.sleepy||!h.getSleepingPos().map(p->w.world.getBlockState(p).getBlock() instanceof BedBlock).orElse(false))
                h.stopSleeping();
            else return;
        }
        if(now>=safeAfter&&Math.floorMod(h.tickCount/20+salt,3)==0){
            for(var m:w.world.getEntitiesOfClass(Mob.class,h.getBoundingBox().inflate(10,5,10),
                    v->v!=h&&v.isAlive()&&(v.getTarget()==h
                            ? !Court.isDragon(v)||Court.dragonAlive(v) : Human.hostileMob(v)))){
                if(!Court.sees(h,m,10))continue;
                b.alert(now+1,650);alarm(h,m.blockPosition(),now+130);break;
            }
        }
        if(w.court.response.unsafe(h.blockPosition()))safeAfter=Math.max(safeAfter,now+45);
        if(now<safeAfter||b.startled){
            if(meeting!=null)meeting.cancel(now);
            avoid(w,h,now);return;
        }
        if(receive(w,h,now)){
            if(meeting!=null)meeting.cancel(now);
            return;
        }
        if(reception){
            if(meeting!=null)meeting.cancel(now);
            set(w,h,WORK,now);
            if(inn.distToCenterSqr(h.position())>16&&h.getNavigation().isDone())
                w.streets.walk(w,h,inn,.8,2);
            else if(b.hungry&&meal(h)!=null)dine(w,h,now);
            return;
        }
        if(meeting!=null&&meeting.step(w,h,now))return;
        boolean delivering=false;
        if(!night&&w.frontier!=null){
            var job=w.frontier.ledger.harvest.carriers.get(h.getUUID());
            delivering=job!=null&&(job.step==Harvest.UNLOAD||job.step==Harvest.BAKE||
                job.step==Harvest.TAKE||job.step==Harvest.SOW||job.plant!=0);
            if(delivering)shift=true;
        }
        if(!delivering&&!night&&w.frontier!=null&&Provision.receiveOutfarm(w.frontier,h,now))return;
        if(!delivering&&!night&&w.markets.schedule(h,now))return;
        if(!shift&&!night&&!b.sleepy&&Meeting.invite(w,h,now))return;
        var selected=choose(h,now,shift,night);
        if(delivering&&selected==WALK&&!h.isBaby())selected=WORK;
        if(Inspector.ENABLED)Observation.choice(h,shift,night,delivering,selected,now);
        set(w,h,selected,now);
        double speed=b.energy<200||b.pain>=280?.57:.76;
        switch(action){
            case EAT -> dine(w,h,now);
            case SLEEP -> {
                if(!bedtime(w,h,now)){
                    sleepAfter=now+260;set(w,h,REST,now);
                }
            }
            case BUILD -> {
                var at=BlockPos.of(h.person.assigned);
                double distance=at.distToCenterSqr(h.position());
                if(h.getNavigation().isDone()){
                    // Use the very same reach and sight test as collection.
                    // Being close to a neighbouring gate is not a delivery.
                    boolean depot=distance<=400&&Watch.loaded(w.world,at,2)&&w.world.getBlockState(at).is(Mint.GRANARY.get());
                    // A worker who just stepped clear must not be recalled
                    // before Works retries the occupied cell.
                    if(depot ? !Provision.arrived(w.world,h,at) : distance>Works.WORK_REACH_SQR)
                        w.streets.haul(w,h,at,speed,depot);
                }
            }
            case WORK -> {
                if(MarketSupply.work(w,h)||Provision.work(w.world,h))return;
                var post=Streets.address(h,false);
                if(post!=null&&post.distToCenterSqr(h.position())>8&&h.getNavigation().isDone())
                    w.streets.walk(w,h,post,speed,2);
                else if(post==null||now-began>200)stroll(w,h,now,speed);
            }
            case WALK -> {
                if(!Households.visit(w,h,now,shift,time>=10100&&time<13200))stroll(w,h,now,h.isBaby()?.96:speed);
            }
            default -> {}
        }
    }
    private void stroll(Watch w,Human h,long now,double speed){
        if(!h.getNavigation().isDone()||now<routeAt)return;
        if(w.streets.walk(w,h,null,speed,0))routeAt=now+95+Math.floorMod(h.getId()*7+trip,118);
    }
}
