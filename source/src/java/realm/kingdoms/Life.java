package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.SimpleContainer;

/** Server-side handoff between the census and a body genuinely present in the level. */
final class Life {
    /** The historic farm roster owns the assignment. Its six workers are
     * named people in the same census, never another six economic households. */
    static void outlying(Watch w){
        for(var r:w.frontier.sim.realms){
            var farm=r.outfarm;
            if(!farm.commissioned())continue;
            for(int n=0;n<farm.crew.length;n++){
                var id=farm.crew[n];
                var who=w.book.people.get(id);
                if(who==null){
                    who=w.book.people.register(id,farm.source(n),farm.district,w.world.getGameTime());
                    if(who!=null){
                        who.name=Census.freshName(id);who.health=20;
                        who.position=new BlockPos(farm.x,70,farm.z).asLong();
                        w.book.setDirty();
                    }
                }
                if(who==null||!who.living()||!who.source.equals(farm.source(n))){
                    farm.active&=~(1<<n);w.frontier.ledger.setDirty();
                }
            }
        }
    }
    static void recall(Watch w,Human h,String post){
        h.source=post;
        var current=w.book.people.posted(post);
        if(current!=null){
            h.setUUID(current.id);
            if(h.duty()==Human.RANGER&&current.quiver!=null)h.arrows=current.quiver;
        }
    }
    private static People.Person identify(Watch w,Human h){
        var index=w.book.people;
        var known=index.get(h.getUUID());
        if(known!=null){
            // A detached garrison post and an off-map work crew are not
            // vacancies that an on-disk civilian body may take over.
            if(!known.living()||known.source.startsWith("outfarm/")||(known.site>=0)!=h.resident())return null;
            return known;
        }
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
        if(h.resident())who.account.role=Harvest.role(h);
        if(h.resident())Harvest.putDown(h); // The last shipment may have arrived while away.
        if(who.name.isEmpty()){
            who.name=h.getName().getString();
            if(!h.resident()&&h.peer==0&&h.freight==0)who.name=Census.freshName(h.getUUID())+" · "+who.name;
        }
        if(!h.resident()&&h.peer==0)h.setCustomName(net.minecraft.network.chat.Component.literal(who.name));
        h.uniform();
        if(!h.resident()&&who.health>0){
            // A campaign can lower a soldier's health away from the player.
            // Never undo that damage by restoring an earlier, healthier check-in.
            h.setHealth(Math.min(who.health,h.getHealth()));
            restore(h,who);
        }
        if(who.last>0)who.body.advance(w.world.getGameTime()-who.last,Body.Effort.IDLE,true);
        who.last=w.world.getGameTime();
        who.memory.fade(who.last);
        if(who.adult>0&&h.isBaby())h.setAge((int)Math.max(-Households.CHILDHOOD,Math.min(0,who.last-who.adult)));
        who.health=h.getHealth();
        // Joining is the first point at which the old posting has restored
        // its own bag and the current owner/lease has been proved.
        PrivateTrade.recover(h);
        if(h.resident()&&!h.guard()&&who.dutyUntil>who.last)beginWatch(w,h);
        if(h.resident())h.day.inn=Counters.nightDesk(w,h);
        h.day.next=who.last+Math.floorMod(h.getId(),19);
        w.book.setDirty();
        return true;
    }
    private static boolean lastHolder(Watch w,Human h){
        var who=h.person;
        return !who.present&&who.epoch==h.ticket&&who.living()&&w.book.people.get(h.getUUID())==who;
    }
    private static boolean attached(Watch w,Human h){
        var who=h.person;
        if(who==null)return join(w,h);
        if(who.current(h.ticket))return true;
        // Tracking may resume before this body is serialized and recreated.
        // Only the last lease holder can check back in. join also requires the
        // world to expose this exact entity for the registered UUID.
        return lastHolder(w,h)&&join(w,h);
    }
    static boolean tick(Watch w,Human h){
        if(!attached(w,h))return false;
        long now=w.world.getGameTime();
        var who=h.person;
        if(h.day.light(w,h,now))return false;
        if(now>who.last){
            who.body.advance(now-who.last,h.day.doing(h),now>=h.day.safeAfter&&h.getTarget()==null);
            who.last=now;
        }
        if(h.tickCount%100==Math.floorMod(h.getId(),100)){
            if(now/1200!=(now-100)/1200)who.memory.fade(now);
            capture(w,h);
        }
        if(h.resident()){
            if(h.guard()&&who.dutyUntil<=now)h.localWatch(0,false);
            else if(!h.guard()&&who.dutyUntil>now)beginWatch(w,h);
            if(!h.guard())h.day.step(w,h,now);
        }
        if(h.crew()&&w.frontier!=null)w.frontier.alarms.crew(h,now);
        if(h.guard()||h.crew())h.day.dutyMeal(w,h,now);
        return true;
    }
    // Residents retain the original on-disk entity NBT. Transient duties
    // retain only real belongings and effects, never generated uniform items.
    private static void restore(Human h,People.Person who){
        if(who.belongings==null)return;
        try{
            var bag=TagParser.parseTag(who.belongings);
            if(bag.contains("Slots")){
                var slots=BookIO.list(bag,"Slots",Tag.TAG_COMPOUND);
                if(slots.size()!=h.getInventory().getContainerSize())throw new IllegalStateException("Invalid private bag "+who.id);
                for(int i=0;i<slots.size();i++)h.getInventory().setItem(i,net.minecraft.world.item.ItemStack.of(slots.getCompound(i)));
            }else h.getInventory().fromTag(bag.getList("Items",Tag.TAG_COMPOUND));
            if(bag.contains(PrivateTrade.MARK)){
                BookIO.require(bag,Tag.TAG_COMPOUND,PrivateTrade.MARK);
                h.getPersistentData().put(PrivateTrade.MARK,bag.getCompound(PrivateTrade.MARK).copy());
            }
            if(bag.contains("ChatUntil"))h.getPersistentData().putLong("DragonholdChatNext",bag.getLong("ChatUntil"));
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
        if(h.day.coarse)h.day.advanceSummary(w,h,w.world.getGameTime());
        who.health=h.getHealth();
        who.last=w.world.getGameTime();
        who.position=h.blockPosition().asLong();
        if(h.resident()&&w.frontier!=null)w.frontier.ledger.harvest.land.remember(w.frontier,h);
        if(!h.resident()){
            var data=h.getPersistentData();
            long chat=data.getLong("DragonholdChatNext");
            if(h.getInventory().isEmpty()&&h.getActiveEffects().isEmpty()&&h.getAbsorptionAmount()==0&&
                !data.contains(PrivateTrade.MARK)&&chat<=who.last)
                who.belongings=null;
            else{
                var bag=new CompoundTag();
                // Vanilla's compact list omits empty slots and may merge
                // stacks. A receipt binds each slot, including empty ones.
                var slots=new ListTag();
                for(int i=0;i<h.getInventory().getContainerSize();i++)slots.add(h.getInventory().getItem(i).save(new CompoundTag()));
                bag.put("Slots",slots);
                if(data.contains(PrivateTrade.MARK))bag.put(PrivateTrade.MARK,data.getCompound(PrivateTrade.MARK).copy());
                if(chat>who.last)bag.putLong("ChatUntil",chat);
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
        if(c!=null){
            Provision.abandon(c.watch.frontier,h);
            if(h.day.meeting!=null)h.day.meeting.cancel(c.time());
            c.watch.streets.release(h);capture(c.watch,h);
        }
        h.person.leave(h.ticket);
    }
    static void died(Watch w,Human h,long now){
        Provision.abandon(w.frontier,h);
        var person=h.person;
        if(person==null){
            person=identify(w,h);
            if(person==null||person.present)return;
            h.person=person;h.ticket=person.arrive();
        }else if(lastHolder(w,h)&&w.world.getEntity(h.getUUID())==h){
            // A confirmed death may precede the first AI tick after re-entry.
            // Retire the existing inventory without restoring an old loadout.
            h.ticket=person.arrive();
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
        return c!=null&&attached(c.watch,h);
    }
    /** A holder changes, a leased shop does not. Never infer a right to
     * a predecessor's goods from a name or an unverified position tag. */
    static String shop(LivingEntity v){
        var court=Watch.court(v.level());
        if(court==null)return "";
        var home=court.map;
        int site=home.residence(v);
        if(site<0)return "";
        if(v instanceof Human h&&h.person!=null){
            String origin=h.person.source;
            if(origin.startsWith("district/")||origin.startsWith("child/"))return origin;
        }
        if(site==0)return "royal/"+v.getUUID();
        var data=v.getPersistentData();
        if(data.contains("DragonholdLot"))return "lot/"+data.getString("DragonholdLot");
        int slot=ResidentIndex.slot(v);
        return slot<0?"":"home/"+slot;
    }
    static SimpleContainer pack(LivingEntity e){return e instanceof Human h?h.getInventory():null;}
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
            var known=source instanceof LivingEntity v&&Court.sees(h,v,22)?v.getUUID():null;
            h.person.memory.note(-now-1,now,Memories.Kind.HURT,known,known!=null);
            h.person.body.alert(now+1,650);
            h.day.alarm(h,source.blockPosition(),now+140);
        }
        capture(w,h);
    }
    static void alarm(Human h,Response.Scene scene,BlockPos safe){
        if(!managed(h))return;
        boolean hit=scene.injured.contains(h.getUUID());
        boolean seen=scene.witnesses.contains(h.getUUID());
        h.person.memory.note(-scene.began-1,scene.began,Memories.Kind.ALARM,seen?scene.culprit:null,seen);
        h.person.body.alert(scene.began+1,hit||seen?650:350);
        h.day.alarm(h,scene.noise,h.level().getGameTime()+100);
        h.day.set(Watch.court(h.level()).watch,h,Temper.Act.COVER,h.level().getGameTime());
    }
    static void face(LivingEntity e,ServerPlayer player){
        if(!(e instanceof Human h)||!managed(h)||h.guard()||h.crew()&&h.freight==0)return;
        Provision.abandon(Watch.court(e.level()).watch.frontier,h);
        h.day.wake(Watch.court(e.level()).watch,h,h.level().getGameTime());
        h.day.visitor=player.getUUID();h.day.visitUntil=h.level().getGameTime()+1200;
        h.day.next=0;
        h.getNavigation().stop();
    }
    static boolean assign(LivingEntity e,BlockPos at,int ticks){
        return dispatch(e,at,ticks,false);
    }
    static void keepCargo(Human carrier,int ticks,boolean paused){
        var who=carrier.person;
        // A delayed work slice should not turn a live delivery into a
        // stop order. Only a pause or a lapsed assignment needs a hold.
        var at=paused||who.sentUntil<=carrier.level().getGameTime()?carrier.blockPosition():BlockPos.of(who.assigned);
        dispatch(carrier,at,ticks,true);
    }
    private static boolean dispatch(LivingEntity e,BlockPos at,int ticks,boolean waiting){
        if(ticks<=0)return false;
        // Custody continues while an existing carrier recovers. Only a
        // fresh assignment requires someone fit to work.
        if(waiting ? !managed(e)||e.isBaby() : !fit(e))return false;
        var h=(Human)e;
        if(h.guard()||h.crew())return false;
        var w=Watch.court(e.level()).watch;
        var who=h.person;
        if(!waiting&&WarAlarm.closed(w,who.site))return false;
        if(who.sentUntil<=e.level().getGameTime()||who.assigned!=at.asLong())Provision.abandon(w.frontier,h);
        if(who.assigned!=at.asLong()){
            // Both pause and resume respect an ongoing meal, sleep or retreat.
            if(!h.isSleeping()&&switch(h.day.action){
                case BUILD,WORK,WALK -> true;
                case EAT,SLEEP,REST,COVER -> false;
                default -> !waiting;
            }){
                h.day.stop(w,h);h.day.next=0;
            }
            h.day.haul=null;who.assigned=at.asLong();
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
        h.person.sentUntil=h.person.assigned=0;h.day.haul=null;
        if(h.day.action==Temper.Act.BUILD)h.day.stop(w,h);
        else if(h.day.centering>0)w.streets.release(h);
        w.book.setDirty();
    }
    private static void beginWatch(Watch w,Human h){
        Provision.abandon(w.frontier,h);
        var place=w.court.map.sites.get(h.person.site);
        if(place==null)return;
        if(h.day.meeting!=null)h.day.meeting.cancel(w.world.getGameTime());
        h.day.stop(w,h);h.day.visitor=null;
        Commerce.suspend(h);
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
            if(!fit(e)||h.guard()||h.person.sentUntil>e.level().getGameTime()||
                    !w.court.map.sites.containsKey(h.person.site))return false;
            Harvest.putDown(h);
            if(!h.getMainHandItem().isEmpty())return false;
            h.person.dutyUntil=e.level().getGameTime()+ticks;
            beginWatch(w,h);
        }
        w.book.setDirty();
        return true;
    }

    static void social(LivingEntity e,ServerPlayer p,int tone){
        record(e,p,tone<0?Memories.Kind.SCOLD:tone==0?Memories.Kind.SOOTHE:Memories.Kind.PRAISE);
    }
    static void gift(LivingEntity e,ServerPlayer p){record(e,p,Memories.Kind.GIFT);}
    static void rescue(LivingEntity e,ServerPlayer p){record(e,p,Memories.Kind.RESCUE);}
    static void record(LivingEntity e,ServerPlayer p,Memories.Kind kind){
        if(!managed(e))return;
        var w=Watch.court(e.level()).watch;
        remember(w,(Human)e,p.getUUID(),w.world.getGameTime(),kind);
    }
    static void handover(Watch w,Human h,java.util.UUID giver,long receipt,long at,boolean healed){
        if(h.person==null||!h.person.current(h.ticket)||receipt<=h.person.handover)return;
        h.person.handover=receipt;
        remember(w,h,giver,at,healed?Memories.Kind.RESCUE:Memories.Kind.GIFT);
    }
    private static void remember(Watch w,Human h,java.util.UUID giver,long at,Memories.Kind kind){
        var who=h.person;
        long serial=w.book.people.next();
        if(!who.memory.note(serial,at,kind,giver,true))return;
        if(kind==Memories.Kind.SOOTHE)who.body.stress=Math.max(0,who.body.stress-40);
        if(kind==Memories.Kind.RESCUE)who.body.pain=Math.max(0,who.body.pain-160);
        if(kind!=Memories.Kind.SCOLD)who.body.pleased(serial,kind==Memories.Kind.RESCUE?160:80);
        capture(w,h);
    }
    static String work(Human h,ServerPlayer p,Court c,boolean trade){
        boolean zh=p.getLanguage().startsWith("zh");
        if(h.isBaby()){
            var teacher=c.watch.book.people.get(h.person.teacher);
            return teacher==null?(zh?"我还没跟师傅学过，今天不用出工。":"I haven't started training yet."):
                zh?"我跟着"+teacher.name+"看了 "+h.person.lessons+" 回，等长大了自己试试。":
                    "I've watched "+teacher.name+" at work "+h.person.lessons+" times. I'll try it when I grow up.";
        }
        if(h.guard()||h.crew()||h.person.sentUntil>c.time())return story(h,p);
        var doing=h.day.action==Temper.Act.TALK?h.day.interrupted:h.day.action;
        if(doing==Temper.Act.REST||doing==Temper.Act.EAT||doing==Temper.Act.COVER)return story(h,p);
        var batch=c.watch.frontier==null?null:c.watch.frontier.ledger.harvest.carriers.get(h.getUUID());
        if(batch!=null){
            String contents=batch.amount()==0?"":zh?"我带着 "+batch.amount()+" 件公货。":"I am carrying "+batch.amount()+" goods. ";
            if(batch.blocked>c.time())return contents+(zh?"路不通，等我换条路。":"My route was blocked. I need another way.");
            if(batch.step==Harvest.UNLOAD){
                if(batch.target==0)return contents+(zh?"正找有空位的仓库。":"I need a store with space.");
                var at=BlockPos.of(batch.target);
                return contents+(zh?"要送到公仓 ":"My delivery goes to ")+at.toShortString();
            }
            if(batch.step==Harvest.TAKE)return zh?"去粮仓领麦子，三份就能烤一块面包。":"I need three wheat from the store for each loaf.";
            if(batch.step==Harvest.BAKE)return contents+(zh?"这一批已烤好 "+batch.baked+" 块面包。":"I have baked "+batch.baked+" loaves in this batch.");
            if(batch.step==Harvest.SOW){
                if(batch.amount()==0)return (zh?"地里缺种子，我去公仓领一份。":"A row needs replanting. I'm picking up seed at ")+BlockPos.of(batch.source).toShortString();
                return (zh?"领到种子了，我去补上这块空地。":"I've got the seed for this gap. ")+BlockPos.of(batch.plant).toShortString();
            }
            if(batch.plant!=0)return contents+(zh?"刚收完一株，还得补种。":"I have just harvested a crop and need to replant.");
            if(batch.target!=0)return contents+(zh?"下一处活在 ":"Next stop ")+BlockPos.of(batch.target).toShortString();
            if(batch.amount()>0)return contents+(zh?"装满就交仓。":"I will deliver when I have a full load.");
        }
        var shop=Commerce.market(c.world).book.stock.traders.get(h.getUUID());
        if(shop!=null&&shop.crate!=null&&shop.crate.depot()!=0)
            return (zh?"商行的车到了，得去这里收货。":"My order is waiting at the depot. ")+BlockPos.of(shop.crate.depot()).toShortString();
        var post=Households.bench(c.watch,h);
        if(shop!=null&&shop.work!=null){
            if(post==null)return zh?"料已经备好了，还得找张能用的工台。":"The materials are ready. I need a working bench to finish the job.";
            return (zh?"这批料已开工，我得回去接着做。":"I've started a batch. I'll finish it at ")+post.toShortString();
        }
        if(batch!=null&&h.getVillagerData().getProfession()==net.minecraft.world.entity.npc.VillagerProfession.BUTCHER)
            return zh?"这炉还没开。得凑齐三份麦子，炉边也要腾出地方。":"The oven needs three wheat and room to work. I haven't started a batch yet.";
        if(post!=null)return (h.person.skill>=24?(zh?"这门手艺我熟。":"I've had plenty of practice. "):"")+
            (zh?"我的工位在 ":"I work at ")+post.toShortString()+(zh?"。":".")+
            (trade?(zh?"路上碰到我也能买卖。":" We can trade out here too."):"");
        return story(h,p);
    }
    static String help(Human h,ServerPlayer p,Court c,boolean handed){
        boolean zh=p.getLanguage().startsWith("zh");
        var who=h.person;
        if(handed){
            var events=who.memory.recent;
            var neighbour=c.watch.book.people.get(events.get(events.size()-1).other);
            if(neighbour!=null)return zh?neighbour.name+"接了我这趟货。还得等仓里收下。":
                neighbour.name+" took my load. The store still needs to receive it.";
        }
        if(who.body.hungry)return zh?"能分我一口吃的吗？选「递东西」，给我一块面包就好。":
            "Could you spare a loaf? Choose Give in the exchange menu.";
        if(h.getHealth()<h.getMaxHealth()*.7f)return zh?"我受了伤。手边有金苹果吗？":"I'm wounded. Do you have a golden apple?";
        var load=c.watch.frontier==null?null:c.watch.frontier.ledger.harvest.carriers.get(who.id);
        if(load!=null&&load.step==Harvest.UNLOAD&&load.amount()>0){
            if(load.carriedFor!=null)return zh?"这趟货是我接来的，得亲自送到。":"I took this load for a neighbour. I must finish the trip myself.";
            return zh?"还没有人能接手。能帮我看看去公仓的路吗？":"No one can take this load. Could you check the way to the store?";
        }
        return zh?"这会儿我忙得过来。等我往公仓送货时，可以帮我问问身边有没有人愿意接手。":
            "I'm fine for now. When I'm carrying a load, you can ask a nearby neighbour to lend a hand.";
    }
    static String news(Human h,ServerPlayer p,Court c){
        var who=h.person;
        boolean zh=p.getLanguage().startsWith("zh");
        var recent=who.memory.recent;
        for(int i=recent.size()-1;i>=0;i--){
            var event=recent.get(i);
            if(event.at<c.time()-48000)break;
            switch(event.kind){
                case FALLEN -> {
                    var fallen=c.watch.book.people.get(event.other);
                    if(fallen!=null&&!fallen.living()&&!fallen.name.isBlank())
                        return zh?"我亲眼看见"+fallen.name+"倒下了。换防时总会想起那天。":
                            "I saw "+fallen.name+" fall. I still think of that watch.";
                }
                case ALARM,WARNING,HURT -> {
                    if(!event.firsthand||event.other==null)return zh?"听到了警报，没看清是谁。":"I heard the alarm. I did not see who was responsible.";
                    return zh?"我亲眼见到有人动手。那条路还得当心。":"I saw an attack. Take care on that road.";
                }
                case RESCUE,GIFT,ASSIST -> {
                    if(p.getUUID().equals(event.other))return zh?"上回你来帮忙的事，我还记着。":"I remember when you stopped to help me.";
                    return zh?"前阵子有人帮了我一把。":"Someone gave me a hand recently.";
                }
                case COLLECT -> {return zh?"我去仓门口取过货了，货款已经交给商行。":"I collected a delivery and the guild got paid.";}
                case GAVE -> {return zh?"见人饿了，就分了块面包。":"I shared my bread with a hungry neighbour.";}
                case RELAY -> {return zh?"刚才跟人交接了一趟货，得送到仓里才算完。":"We handed over a load. It still has to reach the store.";}
                case TEACH,LESSON -> {return Households.family(c.watch,h,zh);}
                case HUNGER -> {return zh?"上次想吃饭，没能领到口粮。":"I had trouble finding a meal last time.";}
                case WORK -> {return zh?"上一趟货已经交仓，仓里有收据。":"My last delivery was received. The store has the receipt.";}
                case CHILD -> {return zh?"家里添了孩子，得多备些吃的。":"There is a new child in our family. We need meals to spare.";}
                case SOOTHE -> {return zh?"有人陪我说了会儿话，心里踏实多了。":"A quiet conversation helped me settle down.";}
                default -> {}
            }
        }
        return zh?"这两天没碰到什么大事。":"I have nothing unusual to report.";
    }
    static String chat(Human h,ServerPlayer p,Court c,boolean trade){
        var who=h.person;
        if(who.body.hungry||who.body.pain>=200||who.body.startled||who.sentUntil>c.time()||
           h.guard()||h.crew()||h.freight!=0)return story(h,p);
        // Use the resident's own recollections, not kingdom-wide rumours.
        for(var event:who.memory.recent){
            if(event.at<c.time()-48000)continue;
            switch(event.kind){
                case WORK,RELAY,COLLECT,FALLEN,WARNING,HURT,CHILD,GIFT,RESCUE,ASSIST,GAVE,TEACH,LESSON->{
                    return news(h,p,c);
                }
                default->{}
            }
        }
        return work(h,p,c,trade);
    }

    static String story(LivingEntity e,ServerPlayer p){
        if(!managed(e))return "";
        var h=(Human)e;var who=h.person;var b=who.body;
        boolean zh=p.getLanguage().startsWith("zh");
        var bond=who.memory.find(p.getUUID());
        String first="";
        if(bond!=null){
            if(bond.fear>bond.trust)first=zh?"我还记得上次的事。 ":"I remember what happened. ";
            else if(bond.thanks>0)first=zh?"还记得你帮过我。 ":"I remember your help. ";
            else if(bond.familiar>0)first=zh?"又见面了。 ":"Good to see you again. ";
        }
        String line;
        if(b.startled||h.day.action==Temper.Act.COVER)line=zh?"先找个安全的地方。":"I need shelter.";
        else if(b.pain>=200)line=zh?"伤口还疼，得歇一下。":"I need time to recover from this wound.";
        else if(b.hungry)line=zh?"我还没吃饭，有一块面包吗？":"I missed a meal. Can you spare some bread?";
        else if(h.guard())line=h.resident()?(zh?"在这里临时值勤，换班后回去。":"I am on temporary watch."):
            (zh?"我负责这段路的安全。":"I keep watch on this road.");
        else if(h.isBaby())line=zh?"我想去找家里人。":"I am looking for my family.";
        else if(h.freight!=0)line=StatusNote.of(h.tripState).render(!zh);
        else if(h.crew())line=zh?h.assignmentText():"I am on assignment.";
        else if(Watch.court(h.level()).watch.markets.selling(h))line=StatusNote.of(StatusNote.Code.STALL_TRADING).render(!zh);
        else if(h.day.gather!=null&&h.day.action==Temper.Act.WALK)line=StatusNote.of(StatusNote.Code.SQUARE_VISIT).render(!zh);
        else if(h.day.action==Temper.Act.BUILD||who.sentUntil>e.level().getGameTime())line=zh?"工地那边还等着我。":"I am expected at the building site.";
        else if(b.tired||b.sleepy)line=zh?"得歇一歇，等会儿再干活。":"A short rest and I can get back to work.";
        else if(h.day.action==Temper.Act.WORK||h.day.action==Temper.Act.TALK&&h.day.interrupted==Temper.Act.WORK)
            line=zh?"手里还有活。您想问点什么？":"I am still working. What would you like to know?";
        else line=zh?"我出来走走，看看街上有谁。":"I am out for a walk to see who is about.";
        if(h.resident()&&who.account.joined){
            var a=who.account;
            var people=Watch.court(h.level()).watch.book.people;
            int meals=Cooperative.pantry(people,who,who.last).pantry;
            line+=zh?" 家中余粮 "+meals+" 份，我有 "+a.cash+" 铜。":" Home meals "+meals+", my balance "+a.cash+" copper.";
        }
        return first+line;
    }
    /** The military ledger owns supplies and the battle. Only transfer the
     * already established result to a person after their local body has left. */
    static boolean away(net.minecraft.server.level.ServerLevel world,java.util.UUID id,float hp,int meals,long receipt){
        var c=Watch.court(world);
        if(c==null||world.getEntity(id)!=null)return false;
        var index=c.watch.book.people;
        var who=index.get(id);
        if(who==null)who=index.register(id,"army/"+id,-1,c.time());
        if(who==null||who.present)return false;
        if(!who.living()||receipt<=who.awayReceipt)return true;
        who.body.advance(c.time()-who.last,Body.Effort.WALK,true);
        who.last=c.time();who.awayReceipt=receipt;
        if(who.health>hp)who.body.hurt(who.health-hp,24);
        who.health=hp;
        for(int i=0;i<meals&&who.body.energy<1000;i++)who.body.meal(index.next());
        if(hp<=0)index.death(who,who.arrive(),c.time());
        c.watch.book.setDirty();
        return true;
    }
}
