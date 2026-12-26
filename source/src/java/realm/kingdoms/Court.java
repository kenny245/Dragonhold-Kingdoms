package realm.kingdoms;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;
import realm.kingdoms.Reputation.Advice;
import realm.kingdoms.Reputation.Recovery;
import static realm.kingdoms.Justice.*;

/** One coordinator per active overworld. The damage event captures evidence before
 * death; the end-of-tick settlement waits for totems and cancelled deaths. */
final class Court implements Justice.Sink {
    final Watch watch;
    final ServerLevel world;
    final Territory map;
    final CourtBook book;
    final Justice law;
    final Response response;
    final Market market;
    // Keep the event itself until tick end. Later Forge listeners may still
    // cancel it, and a living entity may be rescued before settlement.
    private final Map<LivingEntity,LivingDeathEvent> deaths=new IdentityHashMap<>();
    private final List<Blow> blows=new ArrayList<>();
    private final Map<UUID,Hand> hands=new HashMap<>();
    private final Map<UUID,Threat> threats=new HashMap<>();
    private final List<LivingDamageEvent> assaults=new ArrayList<>();
    private record Retaliation(UUID victim,long expires){}
    private final Map<UUID,Retaliation> defence=new HashMap<>();
    private final Map<UUID,Long> lastFought=new HashMap<>();
    private final Map<UUID,Long> wounded=new HashMap<>();
    private final Map<UUID,Long> lastHint=new HashMap<>();
    private final Map<UUID,Long> ahead=new HashMap<>();
    final Map<UUID,Long> lastDelivery=new HashMap<>();
    private long handId;
    long quietSince=-1;
    private boolean update=true;
    private long nextNotice=Long.MAX_VALUE;
    void refreshAt(long at){if(at>time())nextNotice=Math.min(nextNotice,at);}
    record Hand(long at,long action,boolean helping){}
    record Threat(int house,int key,long until,boolean dragon){}
    record HitKey(UUID player,int flag,int seat,long action,boolean identified){}
    record Blow(ServerPlayer player,LivingEntity victim,DamageSource damage,float before,float amount,
                Place gate,BlockPos point,List<LivingEntity> eyes,Hand hand,int monarch,
                Map<Integer,Peerage.Office> offices){}
    static final class Batch {
        final Testimony caseFile;
        final BlockPos point;
        final ServerPlayer player;
        final ArrayList<LivingEntity> victims=new ArrayList<>();
        final Set<UUID> seen=new HashSet<>();
        Map<Integer,Peerage.Office> offices=Map.of();
        Batch(Testimony t,Blow hit){caseFile=t;point=hit.point;player=hit.player;}
    }
    Court(Watch watch,CourtBook register){
        this.watch=watch;world=watch.world;map=new Territory(watch);
        book=Objects.requireNonNull(register);law=book.law;
        response=new Response(this);market=new Market(this);
        for(var p:world.players())recognize(p);
    }
    static void register(){
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,false,AttackEntityEvent.class,e->{
            var c=Watch.court(e.getEntity().level());
            if(c!=null&&e.getEntity() instanceof ServerPlayer p&&actual(p)){
                boolean friendly=c.intruder(e.getTarget())!=null||e.getTarget() instanceof Human r&&r.guard()&&r.house()==Crown.WOLVES;
                c.hands.put(p.getUUID(),new Hand(c.time(),++c.handId,friendly));
            }
        });
        // The same feudal drill bonus as an unobserved battle. Damage is dealt by
        // a soldier (including a fired arrow), never by his player's own weapon.
        bus.addListener(EventPriority.NORMAL,false,LivingHurtEvent.class,e->{
            if(!(e.getSource().getEntity() instanceof Human h)||!h.guard()||h.house()<0||h.house()>=8||
                !(h.level() instanceof ServerLevel w))return;
            var f=Watch.border(w);
            if(f!=null)e.setAmount(f.sim.realms[h.house()].military(e.getAmount()));
        });
        bus.addListener(EventPriority.LOWEST,false,LivingDamageEvent.class,e->{
            LivingEntity v=e.getEntity();
            if(!(v.level() instanceof ServerLevel w))return;
            var c=Watch.court(w);
            if(c==null||e.getAmount()<=0||!Float.isFinite(e.getAmount()))return;
            if(citizen(v)&&e.getSource().getEntity() instanceof LivingEntity mob&&!(mob instanceof net.minecraft.world.entity.player.Player)&&!citizen(mob)&&attacker(e.getSource())==null)
                c.assaults.add(e);
            else c.damage(v,e.getSource(),e.getAmount());
        });
        bus.addListener(EventPriority.LOWEST,false,LivingDeathEvent.class,e->{
            var v=e.getEntity();if(!(v.level() instanceof ServerLevel w))return;
            // Only residents take their home record across dimensions.
            // Keep interactions, combat reports and alerts local to the overworld.
            var main=w.getServer().overworld();
            if(w!=main&&!(Scriptorium.profile(v)!=null&&(ResidentIndex.slot(v)>=0||
                ResidentIndex.site(v.getPersistentData())>=3)))return;
            var c=Watch.court(main);
            if(c==null||c.watch.retired(v))return;
            // A duplicate that is cancelled later must not replace a valid
            // notification. A cancelled attempt can still be followed by a death.
            var prior=c.deaths.get(v);
            if(prior!=null&&!prior.isCanceled())return;
            c.deaths.put(v,e);
            if(w!=main)return;
            // Covers a lethal effect that did not take the usual damage path.
            if(attacker(e.getSource())!=null&&citizen(v)&&c.blows.stream().noneMatch(b->b.victim==v&&b.damage==e.getSource()))
                c.damage(v,e.getSource(),Math.max(v.getMaxHealth(),1));
        });
        bus.addListener(EventPriority.HIGH,false,PlayerInteractEvent.EntityInteract.class,e->{
            if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getTarget() instanceof LivingEntity v)||!citizen(v))return;
            var c=Watch.court(p.level());
            if(c!=null&&!p.isSpectator()&&p.isAlive()&&!p.isRemoved())c.interact(e,p,v);
        });
        bus.addListener(EventPriority.LOWEST,false,PlayerContainerEvent.Open.class,e->{
            if(e.getEntity() instanceof ServerPlayer p){
                var c=Watch.court(p.level());if(c!=null)c.market.open(p,e.getContainer());
            }
        });
        bus.addListener(EventPriority.LOWEST,false,PlayerContainerEvent.Close.class,e->{
            if(e.getEntity() instanceof ServerPlayer p){
                var c=Watch.court(p.level());if(c!=null)c.market.close(p.getUUID());
            }
        });
    }
    static boolean actual(ServerPlayer p){
        return !p.isSpectator()&&!p.isCreative()&&p.isAlive()&&!p.isRemoved()&&p.level().dimension()==Level.OVERWORLD;
    }
    static ServerPlayer attacker(DamageSource ds){
        return attributed(ds,null);
    }
    static ServerPlayer attributed(DamageSource ds,boolean[] indirect){
        if("thorns".equals(ds.getMsgId()))return null;
        Entity source=ds.getEntity();
        Entity direct=ds.getDirectEntity();
        if(source instanceof ServerPlayer p){
            if(!actual(p))return null;
            if(direct==p||direct instanceof Projectile shot&&shot.getOwner()==p){
                if(indirect!=null)indirect[0]=false;
                return p;
            }
            if(direct instanceof PrimedTnt||direct instanceof AreaEffectCloud){
                if(indirect!=null)indirect[0]=true;
                return p;
            }
        }
        if(source instanceof TamableAnimal pet&&pet.isTame()&&pet.getOwner() instanceof ServerPlayer p&&actual(p)){
            if(indirect!=null)indirect[0]=true;
            return p;
        }
        if(direct instanceof Projectile shot&&shot.getOwner() instanceof TamableAnimal pet&&pet.isTame()&&pet.getOwner() instanceof ServerPlayer p&&actual(p)){
            if(indirect!=null)indirect[0]=true;
            return p;
        }
        if(direct instanceof PrimedTnt tnt&&tnt.getOwner() instanceof ServerPlayer p&&actual(p)){
            if(indirect!=null)indirect[0]=true;
            return p;
        }
        if(direct instanceof AreaEffectCloud cloud&&cloud.getOwner() instanceof ServerPlayer p&&actual(p)){
            if(indirect!=null)indirect[0]=true;
            return p;
        }
        return null;
    }
    static boolean isDragon(Entity e){
        var id=ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return id!=null&&id.getNamespace().equals("iceandfire")&&id.getPath().endsWith("_dragon");
    }
    // Ice and Fire keeps harvestable bodies alive, even at full health for
    // world-generated skeletons. Resolve the optional API only on actual dragons.
    private static final ClassValue<Method> MOB_DEAD=new ClassValue<>(){
        @Override protected Method computeValue(Class<?> type){
            try{return type.getMethod("isMobDead");}
            catch(NoSuchMethodException|LinkageError unavailable){return null;}
        }
    };
    static boolean dragonAlive(LivingEntity dragon){
        if(dragon.isRemoved()||!dragon.isAlive()||dragon.isDeadOrDying())return false;
        var dead=MOB_DEAD.get(dragon.getClass());
        if(dead==null)return true;
        try{return !Boolean.TRUE.equals(dead.invoke(dragon));}
        catch(ReflectiveOperationException unavailable){return true;}
    }
    static boolean citizen(Entity e){return e instanceof Human||e instanceof AbstractVillager;}
    static String job(LivingEntity e){
        return e instanceof Human r&&r.guard()?(r.duty()==0?"旗尉":r.duty()==2?"弓手":"卫士"):
                e instanceof Human p&&p.crew()?p.crewTitle():e.isBaby()?"幼童":e instanceof WanderingTrader?"商人":"居民";
    }
    static boolean wildDragon(Entity e){
        if(e instanceof TamableAnimal a&&a.isTame())return false;
        return isDragon(e);
    }
    long time(){return world.getGameTime();}
    ServerPlayer player(UUID uuid){
        for(var p:world.players())if(p.getUUID().equals(uuid))return p;
        return null;
    }
    void dirty(){update=true;book.setDirty();}
    void logout(ServerPlayer p){
        UUID id=p.getUUID();market.close(id);response.leave(id);
        lastHint.remove(id);ahead.remove(id);lastDelivery.remove(id);hands.remove(id);
        quietSince=-1;
    }
    static boolean sees(LivingEntity eye,LivingEntity person,double radius){
        if(eye==person)return true;
        double d=eye.distanceToSqr(person);
        double limit=radius;
        if(person.isInvisible()){
            int armor=0;
            for(var piece:person.getArmorSlots())if(!piece.isEmpty())armor++;
            boolean armed=!person.getMainHandItem().isEmpty()||!person.getOffhandItem().isEmpty();
            boolean swinging=person.swinging||person.getLastHurtMob()!=null&&person.tickCount-person.getLastHurtMobTimestamp()<=20;
            limit=Math.min(radius,2.8+armor*2.5+(armed?2.5:0)+(swinging?4.0:0));
        }
        if(d>limit*limit)return false;
        return eye.hasLineOfSight(person);
    }
    /** Only someone already hurting or targeting a protected subject qualifies.
     * Merely standing near a battle or killing unrelated wildlife earns nothing. */
    Threat intruder(Entity e){
        if(!(e instanceof Mob mob))return null;
        var known=threats.get(e.getUUID());
        if(known!=null&&known.until>=time()){
            if(!(e instanceof Human r&&r.guard())||Watch.foes(world,r.house(),known.house))return known;
            threats.remove(e.getUUID());
        }
        LivingEntity v=mob.getTarget();
        if(v==null||!citizen(v)||v.distanceToSqr(e)>32*32)return null;
        var site=map.home(v);
        if(site==null||!validThreat(e,site))return null;
        return new Threat(site.house(),site.key(),time()+160,wildDragon(e));
    }
    boolean attacked(Entity mob,int house){
        var known=threats.get(mob.getUUID());
        return known!=null&&known.house==house&&known.until>=time();
    }
    // At tick end the damage event is final. Even a normally peaceful animal
    // can become a local threat, without declaring its owner or species guilty.
    private void defend(){
        for(var event:assaults){
            if(event.isCanceled()||event.getAmount()<=0)continue;
            var victim=event.getEntity();
            var source=event.getSource().getEntity();
            var home=map.home(victim);
            if(source==null||home==null||source==victim||home.house()==Crown.WOLVES)continue;
            threats.put(source.getUUID(),new Threat(home.house(),home.key(),time()+600,wildDragon(source)));
            for(var r:world.getEntitiesOfClass(Human.class,victim.getBoundingBox().inflate(26),
                    h->h.guard()&&h.house()==home.house()&&h.distanceToSqr(victim)<26*26))r.seek=0;
        }
        assaults.clear();
    }
    boolean validThreat(Entity mob,Place target){
        if(mob instanceof Human r&&r.guard())return Watch.foes(world,r.house(),target.house());
        // Evidence at death can still establish a rescue after combat has ended.
        return wildDragon(mob)||Human.hostileMob(mob)||attacked(mob,target.house());
    }
    private void damage(LivingEntity v,DamageSource source,float amount){
        Entity culprit=source.getEntity();long now=time();
        if(v instanceof ServerPlayer p&&actual(p)){
            lastFought.put(p.getUUID(),now);
            if(culprit instanceof Human r&&r.guard()&&r.house()!=Crown.WOLVES&&!r.order.enforcing(p)){
                defence.put(r.getUUID(),new Retaliation(p.getUUID(),now+200));
            }
            if(culprit instanceof Mob mob&&Human.hostileMob(mob))response.protect(p,mob);
            return;
        }
        if(!citizen(v)||v instanceof Human r&&r.guard()&&r.house()==Crown.WOLVES)return;
        var home=map.home(v);
        if(home==null)return;
        if(culprit!=null&&attacker(source)==null&&validThreat(culprit,home)){
            threats.put(culprit.getUUID(),new Threat(home.house(),home.key(),now+600,wildDragon(culprit)));
            return;
        }
        boolean[] indirect=new boolean[1];
        var p=attributed(source,indirect);
        if(p==null||p.level()!=world)return;
        lastFought.put(p.getUUID(),now);
        var answer=defence.get(v.getUUID());
        boolean serious=isSerious(amount,v.getHealth(),v.getMaxHealth())||v.getHealth()-amount<=0;
        if(v instanceof Human r&&r.guard()&&(answer!=null&&p.getUUID().equals(answer.victim)&&answer.expires>now&&!serious||
                r.sortie&&intruder(r)!=null&&!r.order.enforcing(p)))return;
        // Passive brush from an un-ridden tamed pet/dragon is forgiven unless lethal or serious.
        Entity proxy=source.getEntity();
        if(indirect[0]&&proxy instanceof TamableAnimal&&p.getVehicle()!=proxy&&!serious)return;
        if(v instanceof Human r&&r.guard()){
            // Wartime combat creates neither a personal case nor a post-truce grudge.
            if(r.house()>0&&r.house()<8&&Watch.foes(world,r.house(),Crown.HOME)
                &&(r.campaign!=0||r.sortie||FieldCommand.combatant(r,p)))return;
            r.provoke(p,now+240);
        }
        wounded.put(v.getUUID(),now+3L*MINUTE);
        if(citizen(v))v.getPersistentData().putLong("DragonholdHurtUntil",now+3L*MINUTE);
        var h=hands.get(p.getUUID());
        if(h==null||h.at!=now||source.getDirectEntity()!=p)h=new Hand(now,++handId,false);
        // Capture sight BEFORE a fatal hit removes a villager, including ranged or dragon attacks.
        LivingEntity visibleActor=indirect[0]&&proxy instanceof LivingEntity le&&isDragon(le)?le:p;
        double sightRange=visibleActor!=p?44:34;
        List<LivingEntity> eyes=new ArrayList<>();
        if(sees(v,p,34)||visibleActor!=p&&sees(v,visibleActor,sightRange))eyes.add(v);
        for(LivingEntity e:world.getEntitiesOfClass(LivingEntity.class,v.getBoundingBox().inflate(27,12,27),Court::citizen)){
            if(e==v||!e.isAlive()||e.isSleeping()||e instanceof Human u&&u.guard()&&u.house()!=home.house())continue;
            Place colleague=map.home(e);
            if(colleague==null||colleague.house()!=home.house())continue;
            if(eyes.size()>=24&&!Human.guard(e))continue;
            if(sees(e,v,27)&&(sees(e,p,34)||visibleActor!=p&&sees(e,visibleActor,sightRange)))eyes.add(e);
        }
        // Snapshot the office before the death batch can replace its holder.
        int monarch=v instanceof Human u&&u.crew()&&u.peer!=0&&watch.frontier!=null&&watch.frontier.audience.current(u)&&
            watch.frontier.sim.realms[u.house()].peers.ruler==u.peer?u.peer:0;
        // A direct witness may inherit the throne in this very death batch.
        // Capture the office held when the attack was seen, before succession.
        Map<Integer,Peerage.Office> offices=Map.of();
        if(monarch!=0){
            var m=watch.frontier.sim;
            offices=new HashMap<>();
            for(var peer:m.realms[home.house()].peers.members)offices.put(peer.id,Peerage.Office.of(m,peer));
        }
        blows.add(new Blow(p,v,source,v.getHealth(),amount,home,v.blockPosition().immutable(),eyes,h,monarch,offices));
    }
    private void deathEvidence(LivingEntity v,DamageSource source){
        UUID uid=v.getUUID();
        if(law.silence(uid))dirty();
        if(v instanceof Human p&&p.crew()&&p.role()==Human.SCOUT&&attacker(source)==null&&realm(p.house()))book.missing(p.house(),time());
        if(citizen(v)&&!Human.guard(v))return;
        ServerPlayer rescuer=attacker(source);if(rescuer==null)return;
        var threat=intruder(v);
        if(threat==null)return;
        if(v instanceof Human r&&r.guard()&&!r.sortie&&r.house()!=Crown.WOLVES)return;
        if(threat.dragon&&!wildDragon(v))return;
        if(law.help(rescuer.getUUID(),threat.house,uid,threat.dragon?Help.DRAGON:Help.DEFENCE,time(),this))dirty();
        threats.remove(uid);
    }
    private void settle(){
        if(!deaths.isEmpty()){
            deaths.entrySet().removeIf(pair->{
                var v=pair.getKey();
                return pair.getValue().isCanceled()||!v.isDeadOrDying()||
                    v.isRemoved()&&v.getRemovalReason()!=Entity.RemovalReason.KILLED||
                    watch.retired(v);
            });
            // Commit physical losses before any witness selection or verdict.
            if(watch.frontier!=null)for(var v:deaths.keySet())
                watch.frontier.ledger.harvest.died(watch.frontier,v);
            watch.recordDeaths(deaths);
            deaths.forEach((body,event)->deathEvidence(body,event.getSource()));
        }
        if(!blows.isEmpty()){
            var groups=new LinkedHashMap<HitKey,Batch>();
            for(Blow b:blows){
                var v=b.victim;var death=deaths.get(v);
                boolean fatal=death!=null&&death.getSource()==b.damage;
                if(!fatal&&v.getHealth()>=b.before)continue;
                var who=b.player.getUUID();
                boolean identified=b.eyes.stream().anyMatch(e->e.isAlive()&&!e.isRemoved());
                var key=new HitKey(who,b.gate.house(),b.gate.key(),b.hand.action,identified);
                var group=groups.computeIfAbsent(key,q->new Batch(new Testimony(who,b.gate,b.point.getX(),b.point.getZ(),job(v),time()),b));
                var a=group.caseFile;
                boolean graze=b.hand.helping&&b.amount<=2.0f&&!fatal;
                a.add(fatal,!Human.guard(v),v.isBaby(),!graze&&isSerious(b.amount,b.before,v.getMaxHealth()));
                a.defending|=b.hand.helping;
                if(fatal||b.amount>=6)a.subject=job(v);
                if(fatal&&b.monarch!=0){a.monarch=b.monarch;group.offices=b.offices;}
                if(v instanceof Human p&&p.crew()&&p.peer==0)a.worker=true;
                group.victims.add(v);
                for(var eye:b.eyes)if(eye.isAlive()&&!eye.isRemoved()){
                    boolean guard=Human.guard(eye);
                    a.tell(eye.getUUID(),guard);
                    if(guard)group.seen.add(eye.getUUID());
                }
            }
            for(Batch group:groups.values())process(group);
            // Commit one tactical pass per tick, including multi-target area damage.
            if(!groups.isEmpty()&&time()%5!=0)response.assign(time());
            blows.clear();
        }
        deaths.clear();
    }
    private void process(Batch batch){
        var a=batch.caseFile;
        Place site=map.sites.get(a.gate);
        if(site==null)return;
        boolean local=map.contains(site,a.x,a.z)&&map.real(site);
        if(a.monarch!=0&&watch.frontier!=null&&!a.eyes.isEmpty()){
            var f=watch.frontier;
            for(var n:f.sim.realms[a.house].peers.members)if(a.eyes.containsKey(n.identity())){
                n.witness(f.sim.turn,a.monarch,batch.offices.getOrDefault(n.id,Peerage.Office.UNKNOWN));f.changed();
            }
        }
        if(a.deaths>0&&a.eyes.isEmpty()&&batch.victims.stream().anyMatch(v->v instanceof Human u&&u.crew()&&u.role()==Human.SCOUT))
            book.missing(a.house,time());
        var ruling=law.report(a,site,local,map.sites.values(),this);
        if(a.id!=0)dirty();
        response.scene(batch,site,local,ruling);
        if(!ruling.filed()&&a.voices()>0)hint(batch.player,"§e有人认出了你，正赶往"+a.label+"报信。",90);
        else if(!ruling.filed()&&a.voices()==0&&local)hint(batch.player,"§e传来呼救声。卫兵正在查明情况。",120);
    }

    void chat(ServerPlayer p,String text){
        if(p!=null)p.displayClientMessage(Component.literal("§6◆ §e王国纪事 §8· §f"+text),false);
    }
    void hint(ServerPlayer p,String text,int cooldown){hint(p,Component.literal(text),cooldown);}
    void hint(ServerPlayer p,Component text,int cooldown){
        if(p==null||!actual(p)||time()<lastHint.getOrDefault(p.getUUID(),OLD))return;
        p.displayClientMessage(text,true);
        lastHint.put(p.getUUID(),time()+cooldown);
    }
    @Override public void send(Event e){
        var p=player(e.who());
        if(e.monarch()!=0&&watch.frontier!=null&&(e.type()==Type.WARRANT||e.type()==Type.ARRIVAL)){
            var f=watch.frontier;
            f.sim.realms[e.house()].peers.news(f.sim,e);
            f.sim.diplomacy.regicide(f.sim,e.house());
            f.changed();
        }
        if(e.type()==Type.WARRANT||e.type()==Type.ASSAULT||e.type()==Type.WARNING)
            response.informed(e);
        if(e.type()==Type.RELIEF||e.type()==Type.RECONCILED)response.review(e.who(),e.house());
        if(p!=null){
            if(e.type()==Type.ASSAULT&&time()<ahead.getOrDefault(e.who(),OLD))return;
            if(e.type()==Type.ASSAULT)ahead.put(e.who(),time()+70);
            String text="§7"+Crown.of(Watch.banner(world,e.house())).name()+" §8· §f"+e.text();
            if(e.type()==Type.DEFENCE)hint(p,text,30);else chat(p,text);
        }
        if(e.type()==Type.INSURGENCY||e.type()==Type.RECONCILED||e.type()==Type.HIGHER){
            var f=watch.frontier;
            if(f!=null){f.sim.note(0,-1,4,null,e.text().split("。")[0]);f.changed();}
        }
    }
    private void interact(PlayerInteractEvent.EntityInteract ev,ServerPlayer p,LivingEntity target){
        var place=map.home(target);
        if(!target.isAlive())return;
        if(place==null||!actual(p)){
            if(Commerce.resident(this,ev,p,target))return;
            if(actual(p)&&target instanceof Human h)talk(ev,p,h);
            return;
        }
        if(ev.getHand()==InteractionHand.MAIN_HAND&&p.isShiftKeyDown()&&watch.frontier!=null&&place.house()==0){
            var f=watch.frontier;
            if(target instanceof Human u&&u.crew()&&u.peer!=0&&f.audience.donate(p,u)){
                ev.setCanceled(true);ev.setCancellationResult(InteractionResult.SUCCESS);return;
            }
            if(Scriptorium.profile(target)!=null&&!Human.guard(target)&&!Human.crew(target)&&p.getMainHandItem().isEmpty()&&f.allowed(p)&&!response.frightened(target,place)){
                var t=f.sim.town(place.key()-FRONTIER);
                if(t!=null&&Petition.current(f.sim,t)==Petition.APPEAL){
                    chat(p,"「陛下，"+t.name+"征粮太重，百姓快吃不上饭了！」（右键领主，或按 J 在总览点「请愿与王令」处理）");
                    ev.setCanceled(true);ev.setCancellationResult(InteractionResult.SUCCESS);return;
                }
            }
        }
        if(p.isShiftKeyDown()&&p.getItemInHand(ev.getHand()).is(Items.BREAD)&&
                !(target instanceof Human r&&r.guard()&&r.house()==Crown.WOLVES)&&target.getHealth()<=target.getMaxHealth()-4){
            ev.setCanceled(true);ev.setCancellationResult(InteractionResult.SUCCESS);
            if(wounded.getOrDefault(target.getUUID(),OLD)>time()||target.getPersistentData().getLong("DragonholdHurtUntil")>time()||
                    time()-lastFought.getOrDefault(p.getUUID(),OLD)<80){
                hint(p,"§7刚动过手，伤员还在发抖，稍等片刻再递面包吧。",25);return;
            }
            float old=target.getHealth();target.heal(6);
            if(target.getHealth()<=old)return;
            p.getItemInHand(ev.getHand()).shrink(1);
            Life.rescue(target,p);
            world.sendParticles(ParticleTypes.HEART,target.getX(),target.getY()+1.7,target.getZ(),3,.25,.12,.25,.015);
            if(law.help(p.getUUID(),place.house(),target.getUUID(),Help.CARE,time(),this)){
                dirty();
                if(target instanceof Human u&&u.crew()&&u.peer!=0&&u.house()==Crown.HOME&&
                    watch.frontier!=null&&watch.frontier.allowed(p))watch.frontier.audience.aided(u);
            }
            else hint(p,"§a递上了面包，伤员缓过气来了！",25);
            return;
        }
        if(Commerce.resident(this,ev,p,target))return;
        if(target instanceof Human h)talk(ev,p,h);
        else if(target instanceof AbstractVillager v)market.meet(ev,p,v,place);
    }
    private void talk(PlayerInteractEvent.EntityInteract ev,ServerPlayer p,Human h){
        // The existing direct audience and recovery actions keep their gestures.
        if(h.crew()&&p.getMainHandItem().isEmpty()&&(h.peer!=0&&!p.isShiftKeyDown()||
                h.journey!=0&&p.isShiftKeyDown()))return;
        ev.setCanceled(true);ev.setCancellationResult(InteractionResult.SUCCESS);
        if(ev.getHand()!=InteractionHand.MAIN_HAND)return;
        if(h.guard()&&!p.isShiftKeyDown()&&response.speak(h,p))return;
        Parley.open(this,p,h);
    }
    private long calmAt(ServerPlayer p){return lastFought.getOrDefault(p.getUUID(),OLD)+PEACE_TICKS;}
    boolean atPeace(ServerPlayer p){
        return time()>=calmAt(p)&&!response.inCombat(p);
    }
    static boolean owner(ServerPlayer p){
        var server=p.getServer();
        return server!=null&&(server.isDedicatedServer()?Accession.ruler(p):server.isSingleplayerOwner(p.getGameProfile()));
    }
    static boolean canSettle(ServerPlayer p,int h){
        var server=p.getServer();
        if(server==null)return false;
        return h>0||server.isDedicatedServer()||owner(p);
    }
    /** Restitution must be dispatched from near a peaceful town (friendly/neutral, not at war or sealed). */
    boolean nearTownForRelief(ServerPlayer p,int targetHouse){
        long now=time();
        int px=p.getBlockX(),pz=p.getBlockZ();
        for(var site:map.sites.values()){
            if(!map.real(site)||response.sealed(site.key()))continue;
            if(site.house()>0&&site.house()<8&&Watch.foes(world,site.house(),Crown.HOME))continue;
            int baseR=map.radii.getOrDefault(site.key(),42);
            boolean revoltOutskirt=targetHouse==0&&site.house()==0&&rebellion();
            int reach=baseR+(revoltOutskirt?84:48);
            long dx=px-site.x(),dz=pz-site.z();
            boolean close=site.key()==0?Math.max(Math.abs(dx),Math.abs(dz))<=reach:dx*dx+dz*dz<=(long)reach*reach;
            if(!close)continue;
            if(revoltOutskirt||law.grade(p.getUUID(),site.house(),site.key(),now)<EXPEL)return true;
        }
        return false;
    }
    // A price is valid for the specific incident and the most recent payment.
    // Replaying an old quote after its cooldown cannot pay a second instalment.
    void pay(ServerPlayer p,int h,int quotedDebt,long stamp){pay(p,h,quotedDebt,stamp,false);}
    void pay(ServerPlayer p,int h,int quotedDebt,long stamp,boolean coin){
        if(!canSettle(p,h)||p.level()!=world||!realm(h))return;
        var ready=Commerce.market(world).book.recover(p,this);
        if(ready!=TradeStatus.OK){p.displayClientMessage(Commerce.recoveryMessage(p,ready),false);return;}
        var f=law.peek(p.getUUID(),h);
        if(f==null||!f.matches(quotedDebt,stamp)){
            p.displayClientMessage(Component.translatable("dragonkingdoms.relief.changed"),false);update=true;return;
        }
        relief(p,h,coin);
    }
    record Payment(boolean allowed,boolean coins,Recovery advice,TradeStatus coinStatus){
        static Payment denied(Advice reason){return denied(reason,0);}
        static Payment denied(Advice reason,long seconds){
            return new Payment(false,false,new Recovery(reason,seconds),TradeStatus.UNAVAILABLE);
        }
    }
    Payment payment(ServerPlayer p,int h){
        if(!actual(p)||p.level()!=world||!realm(h))return Payment.denied(Advice.SURVIVAL);
        if(!atPeace(p)){
            long end=calmAt(p);refreshAt(end);
            return end>time()?Payment.denied(Advice.COMBAT,Recovery.seconds(end,time())):Payment.denied(Advice.PURSUIT);
        }
        if(!nearTownForRelief(p,h))return Payment.denied(Advice.TOWN);
        switch(law.relief(p.getUUID(),h,time())){
            case NONE: return Payment.denied(Advice.CLEAR);
            case TESTIMONY: return Payment.denied(Advice.TESTIMONY);
            case COOLDOWN:
                long due=law.peek(p.getUUID(),h).readyAt();refreshAt(due);
                return Payment.denied(Advice.COOLDOWN,Recovery.seconds(due,time()));
            case READY: break;
        }
        var f=law.peek(p.getUUID(),h);
        int gemsNeeded=Justice.gemCost(f==null?0:f.debt);
        int coinsNeeded=Justice.coinCost(f==null?0:f.debt);
        var tray=new Tray(p);
        int count=tray.emeralds();
        var status=tray.pay(coinsNeeded);
        var need=count<gemsNeeded?new Recovery(Advice.EMERALDS,count):new Recovery(Advice.DONATE);
        return new Payment(count>=gemsNeeded,status==TradeStatus.OK,need,status);
    }
    void relief(ServerPlayer p,int h){relief(p,h,false);}
    private void relief(ServerPlayer p,int h,boolean coin){
        var decision=payment(p,h);
        if(!(coin?decision.coins:decision.allowed)){
            if(coin&&decision.coinStatus!=TradeStatus.UNAVAILABLE)p.displayClientMessage(decision.coinStatus.message(),false);
            else if(decision.advice.kind()==Advice.EMERALDS){
                var f=law.peek(p.getUUID(),h);
                p.displayClientMessage(Component.translatable("dragonkingdoms.relief.denied",
                    Component.translatable("dragonkingdoms.relief.advice.emeralds",Justice.gemCost(f==null?0:f.debt),decision.advice.value())),false);
            }else p.displayClientMessage(Component.translatable("dragonkingdoms.relief.denied",decision.advice.message()),false);
            update=true;return;
        }
        var result=Commerce.relief(this,p,h,coin);
        if(result!=TradeStatus.OK){p.displayClientMessage(result.message(),false);update=true;}
    }
    Justice.File sovereign(){
        return book.ruler==null?null:law.peek(book.ruler,0);
    }
    int loyalty(){
        var f=sovereign();return f==null?72:f.loyalty;
    }
    boolean rebellion(){
        var f=sovereign();return f!=null&&f.revolt;
    }
    boolean stopped(Expanse.Town t){return response.paused(t)||t.occupier==0&&rebellion();}
    void step(){
        long now=time();
        if(now%20==0&&map.refresh())update=true;
        if(!assaults.isEmpty())defend();
        if(!deaths.isEmpty()||!blows.isEmpty())settle();
        if(!world.players().isEmpty()&&now%5==0){
            if(law.advance(now,map.sites.values(),this))dirty();
            response.tick();
        }
        if(now%120==0){
            threats.values().removeIf(q->q.until<=now);
            wounded.values().removeIf(t->t<=now);defence.values().removeIf(t->t.expires<=now);
            lastFought.values().removeIf(t->now-t>600);
            if(law.forward(map.sites.values(),now))dirty();
        }
        if(watch.frontier!=null)watch.frontier.govern();
        if(now>=nextNotice){nextNotice=Long.MAX_VALUE;sync(true);}
        else if(update&&now%10==0)sync(false);
    }
    void recognize(ServerPlayer p){
        if(!p.getUUID().equals(book.ruler)&&owner(p)){
            book.ruler=p.getUUID();dirty();
        }
    }
    void second(){
        long now=time();
        market.clean();
        book.review(now);response.second();
        for(ServerPlayer p:world.players()){
            if(!owner(p))continue;
            recognize(p);
            var local=map.at(p.getBlockX(),p.getBlockZ());
            if(actual(p)&&local!=null&&local.house()==0&&atPeace(p)&&!response.sealed(local.key())){
                if(quietSince<0)quietSince=now;
                if(now-quietSince>=MINUTE&&law.stability(p.getUUID(),now,this)){dirty();quietSince=now;}
            }else quietSince=-1;
        }
        sync(false);
    }
    private void sync(boolean boundary){
        for(var p:world.players()){
            long since=time()-lastDelivery.getOrDefault(p.getUUID(),OLD);
            if(!boundary&&!update&&since<((nextNotice!=Long.MAX_VALUE||response.live()||!law.runners.isEmpty()||!law.letters.isEmpty())?20:80))continue;
            if(!boundary&&since<10)continue;
            Reputation.send(this,p);lastDelivery.put(p.getUUID(),time());
        }
        update=false;
    }
}
