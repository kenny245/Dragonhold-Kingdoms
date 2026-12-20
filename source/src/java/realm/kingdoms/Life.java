package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.SimpleContainer;

/** Server-side handoff between the census and a body genuinely present in the level. */
final class Life {
    static void recall(Watch w,Human h,String post){
        h.source=post;
        var current=w.book.people.posted(post);
        if(current!=null)h.setUUID(current.id);
    }
    private static People.Person identify(Watch w,Human h){
        var index=w.book.people;
        var known=index.get(h.getUUID());
        if(known!=null)return known.living()?known:null;
        int key=h.resident()?w.court.map.residence(h):-1;
        if(h.resident()&&key<0)return null;
        String source=h.source;
        if(source==null)source=(h.resident()?"resident/":h.peer>0?"peer/":h.guard()?"army/":"worker/")+h.getUUID();
        return index.register(h.getUUID(),source,key,w.world.getGameTime());
    }
    static boolean join(Watch w,Human h){
        if(w.world.getEntity(h.getUUID())!=h||h.isRemoved())return false;
        var who=identify(w,h);
        if(who==null)return false;
        long ticket=who.arrive();
        if(ticket==0)return false;
        h.person=who;h.ticket=ticket;
        if(who.name.isEmpty())who.name=h.getName().getString();
        if(!h.resident()&&who.health>0){
            // A campaign can lower a soldier's health away from the player.
            // Never undo that damage by restoring an earlier, healthier check-in.
            h.setHealth(Math.min(who.health,h.getHealth()));
            restore(h,who);
        }
        if(who.last>0)who.body.advance(w.world.getGameTime()-who.last,Body.Effort.IDLE,true);
        who.last=w.world.getGameTime();
        if(who.adult>0&&h.isBaby())h.setAge((int)Math.max(-Households.CHILDHOOD,Math.min(0,who.last-who.adult)));
        who.health=h.getHealth();
        h.day.next=who.last+Math.floorMod(h.getId(),19);
        w.book.setDirty();
        return true;
    }
    static boolean tick(Watch w,Human h){
        if(h.person==null&&!join(w,h))return false;
        if(!h.person.current(h.ticket))return false;
        long now=w.world.getGameTime();
        var who=h.person;
        if(now>who.last){
            who.body.advance(now-who.last,h.day.doing(h),now>=h.day.safeAfter&&h.getTarget()==null);
            who.last=now;
        }
        if(h.tickCount%100==Math.floorMod(h.getId(),100))capture(w,h);
        if(h.resident()){
            if(h.guard()&&who.dutyUntil<=now)h.localWatch(0,false);
            else if(!h.guard()&&who.dutyUntil>now)beginWatch(w,h);
            if(!h.guard())h.day.step(w,h,now);
        }
        return true;
    }
    // Residents retain the original on-disk entity NBT. Transient duties
    // retain only real belongings and effects, never generated uniform items.
    private static void restore(Human h,People.Person who){
        if(who.belongings==null)return;
        try{
            var bag=TagParser.parseTag(who.belongings);
            h.getInventory().fromTag(bag.getList("Items",Tag.TAG_COMPOUND));
            var effects=bag.getList("Effects",Tag.TAG_COMPOUND);
            for(int n=0;n<effects.size();n++){
                var effect=MobEffectInstance.load(effects.getCompound(n));
                if(effect!=null)h.addEffect(effect);
            }
            h.setAbsorptionAmount(bag.getFloat("Absorption"));
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException error){
            throw new IllegalStateException("Invalid personal record "+who.id,error);
        }
    }
    static void capture(Watch w,Human h){
        var who=h.person;
        if(who==null||!who.current(h.ticket)||h.isDeadOrDying())return;
        who.health=h.getHealth();
        who.last=w.world.getGameTime();
        who.position=h.blockPosition().asLong();
        if(!h.resident()){
            if(h.getInventory().isEmpty()&&h.getActiveEffects().isEmpty()&&h.getAbsorptionAmount()==0)
                who.belongings=null;
            else{
                var bag=new CompoundTag();
                bag.put("Items",h.getInventory().createTag());
                var effects=new ListTag();
                for(var effect:h.getActiveEffects())effects.add(effect.save(new CompoundTag()));
                bag.put("Effects",effects);bag.putFloat("Absorption",h.getAbsorptionAmount());
                who.belongings=bag.toString();
            }
        }
        w.book.setDirty();
    }
    static void depart(Human h){
        if(h.person==null||!h.person.current(h.ticket)||h.isDeadOrDying())return;
        var c=Watch.court(h.level());
        if(c!=null){c.watch.streets.release(h);capture(c.watch,h);}
        h.person.leave(h.ticket);
    }
    static void died(Watch w,Human h,long now){
        var person=h.person;
        if(person==null){
            person=identify(w,h);
            if(person==null||person.present)return;
            h.person=person;h.ticket=person.arrive();
        }
        if(!w.book.people.death(person,h.ticket,now))return;
        w.streets.release(h);
        person.belongings=null;
        for(var stack:h.getInventory().removeAllItems())h.spawnAtLocation(stack);
        w.book.setDirty();
    }
    static boolean managed(LivingEntity e){
        if(!(e instanceof Human h)||!h.isAlive()||h.isRemoved())return false;
        var c=Watch.court(h.level());
        return c!=null&&(h.person==null?join(c.watch,h):h.person.current(h.ticket));
    }
    static SimpleContainer pack(LivingEntity e){return ((Villager)e).getInventory();}
    static String name(LivingEntity e){
        return e instanceof Human h&&h.person!=null?h.person.name:e.getName().getString();
    }

    static boolean fit(LivingEntity e){
        return managed(e)&&!e.isBaby()&&!e.isSleeping()&&e.getHealth()>e.getMaxHealth()*.45f&&
            pain(e)<500&&stamina(e)>180;
    }
    static int energy(LivingEntity e){return managed(e)?((Human)e).person.body.energy:0;}
    static int stamina(LivingEntity e){return managed(e)?((Human)e).person.body.stamina:0;}
    static int pain(LivingEntity e){return managed(e)?((Human)e).person.body.pain:0;}
    static void meal(LivingEntity e){
        if(!managed(e))return;
        var w=Watch.court(e.level()).watch;
        ((Human)e).person.body.meal(w.book.people.next());
        w.book.setDirty();
    }
    static void hurt(Human h,DamageSource cause,float amount){
        if(!managed(h))return;
        var w=Watch.court(h.level()).watch;
        long now=w.world.getGameTime();
        h.person.body.hurt(amount,h.getMaxHealth());
        var source=cause.getEntity();
        if(source!=null){
            h.person.body.alert(now+1,650);
            h.day.alarm(h,source.blockPosition(),now+140);
        }
        capture(w,h);
    }
    static void alarm(Human h,Response.Scene scene,BlockPos safe){
        if(!managed(h))return;
        boolean hit=scene.injured.contains(h.getUUID());
        h.person.body.alert(scene.began+1,hit?650:350);
        h.day.alarm(h,scene.noise,h.level().getGameTime()+100);
        h.day.set(Watch.court(h.level()).watch,h,Temper.Act.COVER,h.level().getGameTime());
    }
    static void face(LivingEntity e,ServerPlayer player){
        if(!(e instanceof Human h)||!managed(h)||h.guard()||h.crew())return;
        h.day.visitor=player.getUUID();h.day.visitUntil=h.level().getGameTime()+240;
        h.day.next=0;
        h.getNavigation().stop();
    }
    static boolean assign(LivingEntity e,BlockPos at,int ticks){
        if(!fit(e)||ticks<=0)return false;
        var h=(Human)e;
        if(h.guard()||h.crew())return false;
        var w=Watch.court(e.level()).watch;
        var who=h.person;
        if(who.assigned!=at.asLong()){
            h.day.stop(w,h);h.day.next=0;
            who.assigned=at.asLong();
        }
        who.sentUntil=e.level().getGameTime()+ticks;
        w.book.setDirty();
        return true;
    }
    static void release(LivingEntity e){
        if(!managed(e))return;
        var h=(Human)e;
        if(h.person.sentUntil==0)return;
        var w=Watch.court(e.level()).watch;
        h.person.sentUntil=h.person.assigned=0;
        if(h.day.action==Temper.Act.BUILD)h.day.stop(w,h);
        w.book.setDirty();
    }
    private static void beginWatch(Watch w,Human h){
        var place=w.court.map.sites.get(h.person.site);
        if(place==null)return;
        h.day.stop(w,h);h.day.visitor=null;
        h.localWatch(place.house(),true);
    }
    static boolean enlist(LivingEntity e,int ticks){
        if(!managed(e)||ticks<0)return false;
        var h=(Human)e;
        if(!h.resident())return false;
        var w=Watch.court(e.level()).watch;
        if(ticks==0){
            if(!h.guard())return false;
            h.localWatch(0,false);h.person.dutyUntil=0;
        }else{
            if(!fit(e)||h.guard()||!h.getMainHandItem().isEmpty()||h.person.sentUntil>e.level().getGameTime()||
                    !w.court.map.sites.containsKey(h.person.site))return false;
            h.person.dutyUntil=e.level().getGameTime()+ticks;
            beginWatch(w,h);
        }
        w.book.setDirty();
        return true;
    }
}
