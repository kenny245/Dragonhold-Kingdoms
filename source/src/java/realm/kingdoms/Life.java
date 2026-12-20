package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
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
        who.health=h.getHealth();
        w.book.setDirty();
        return true;
    }
    static boolean tick(Watch w,Human h){
        if(h.person==null&&!join(w,h))return false;
        if(!h.person.current(h.ticket))return false;
        if(h.tickCount%100==Math.floorMod(h.getId(),100))capture(w,h);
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
        if(c!=null)capture(c.watch,h);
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
}
