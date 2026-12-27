package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import static realm.kingdoms.Army.*;
import static realm.kingdoms.Army.State.*;

/** The only military writer of a sentry's movement intent. A court detail
 * owns the entire turn while active. No command changes the law or the flag. */
final class FieldCommand {
    final Frontier f;
    final ServerLevel world;
    final Army army;
    FieldCommand(Frontier f){this.f=f;world=f.world;army=f.sim.army;}
    boolean allowed(ServerPlayer p){
        return p!=null&&p.level()==world&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&
            world.players().contains(p)&&f.allowed(p)&&!f.watch.court.rebellion();
    }
    boolean detached(int post){
        var g=army.roll.get(post);
        return g!=null&&g.detached();
    }
    boolean away(Human r){
        var g=army.roll.get(r.slot);
        return g!=null&&g.mission>0&&g.person.equals(r.getUUID());
    }
    /** A crown is a combatant at its actual front. A truce immediately
     * invalidates this permission, independent of personal criminal cases. */
    static boolean wartimeEnemy(Human r,ServerPlayer p){
        return r.house()>0&&r.house()<8&&Watch.atWar(r.level(),r.house(),Crown.HOME)
            &&(r.campaign!=0||r.sortie||combatant(r,p));
    }
    static boolean combatant(Human r,net.minecraft.world.entity.player.Player player){
        if(!(player instanceof ServerPlayer p)||!Court.actual(p)||r.house()<=0||r.house()>=8||
            !(r.level() instanceof ServerLevel world))return false;
        var f=Watch.border(world);
        if(f==null||!f.watch.wildEnabled()||!f.sim.diplomacy.declared(r.house())||!f.allowed(p))return false;
        if(!r.sortie&&r.slot>=0&&r.slot<480&&f.sim.ownerOf(r.slot/20)==r.house()&&
            (f.sim.continent||r.slot/20==f.sim.capital(r.house())))return true;
        for(var b:f.sim.wars){
            if(b.marchId==0)continue;
            if(r.campaign==b.id&&b.attacker==r.house()&&b.defender==0)return true;
            if(b.attacker!=0||b.defender!=r.house()||f.sim.turn<b.arrival)continue;
            var e=f.sim.army.mission(b.marchId);
            if(e!=null&&e.personal&&e.actor.equals(p.getUUID())&&
                (r.campaign==b.id||Army.postTown(r.slot)==b.destination))return true;
        }
        return false;
    }
    private boolean occupied(Guard g){
        var town=f.sim.town(g.town());
        return town!=null&&town.detached()&&town.service.post==g.post%8;
    }
    private boolean ours(Guard g){
        if(g.town()==0)return (f.watch.marked||f.sim.homePost(g.post))&&f.sim.ownerOf(g.post/20)==0;
        var t=f.sim.town(g.town());
        return t!=null&&t.occupier==0&&t.made>0;
    }
    boolean enrol(Human r){
        if(!r.guard()||r.resident()||r.house()!=0||r.sortie||r.slot<0||
            !Army.address(r.slot))return true;
        if(r.slot>=10&&!f.sim.homePost(r.slot)&&f.sim.town(Army.postTown(r.slot))==null)return true;
        var g=army.roll.get(r.slot);
        if(g==null){
            g=army.enlist(r.getUUID(),r.slot,r.duty(),r.start.getX(),r.start.getY(),r.start.getZ(),r.getHealth());
            g.patrol=r.end.asLong();
            f.ledger.setDirty();
        }else{
            if(g.role!=r.duty()||occupied(g)||world.getEntity(g.person)!=null)return false;
            r.setUUID(g.person);
            r.setHealth(Math.min(r.getHealth(),g.health));
            if(g.detached()){
                r.start=home(g);r.end=BlockPos.of(g.patrol);
            }
        }
        r.arrows=g.arrows;
        return true;
    }
    // Untracking a chunk removes a guard from the world before the next
    // roster sweep. The stale object can still be alive, without a body record.
    private static boolean inWorld(Human r){
        return r!=null&&r.isAlive()&&!r.isRemoved()&&r.isAddedToWorld();
    }
    Human live(Guard g){
        var r=f.watch.active.get(g.post);
        return inWorld(r)&&r.getUUID().equals(g.person)?r:null;
    }
    private static BlockPos home(Guard g){return new BlockPos(g.homeX,g.homeY,g.homeZ);}
    private static BlockPos last(Guard g){return new BlockPos(g.x,g.y,g.z);}
    private static BlockPos anchor(Order o){return new BlockPos(o.x,o.y,o.z);}
    private void witness(Human fallen){
        long event=0,now=world.getGameTime();
        for(var observer:f.watch.active.values()){
            if(observer.house()!=fallen.house()||observer==fallen||!observer.isAlive()||observer.isSleeping()||
                observer.isRemoved()||!Court.sees(observer,fallen,20)||!Life.managed(observer))continue;
            if(event==0)event=f.watch.book.people.next();
            var p=observer.person;
            if(!p.memory.note(event,now,Memories.Kind.FALLEN,fallen.getUUID(),true))continue;
            p.body.alert(now+1,650);
            p.body.stress=Math.min(1000,p.body.stress+(p.memory.trusts(fallen.getUUID())?180:80));
            f.watch.book.setDirty();
        }
    }
    void deaths(Set<LivingEntity> bodies){
        for(var body:bodies)if(body instanceof Human r&&r.guard()){
            witness(r);
            if(!r.sortie&&r.slot>=0&&r.slot<480&&r.house()>0){
                var siege=army.assaulting(r.slot/20);
                if(siege!=null&&siege.goal.kind==Expedition.Kind.STANDARD&&siege.stage==Expedition.Stage.CONTACT&&
                    siege.goal.owner==r.house()&&siege.opposition>0){
                    siege.opposition--;siege.observed=f.sim.turn+1;f.changed();
                }
            }
            if(r.house()==Crown.WOLVES&&!r.sortie&&r.slot>=0){
                for(var e:army.marches)if(e.duty==Expedition.Duty.RAID&&e.goal.key==r.slot/20&&
                    e.stage==Expedition.Stage.CONTACT&&e.opposition>0){
                    e.opposition--;e.observed=f.sim.turn+1;f.changed();
                }
            }
            if(r.house()!=0){
                var e=counter(r);
                if(e!=null){e.kill(f.sim,r.getUUID(),true);f.changed();}
                continue;
            }
            var g=army.find(r.getUUID());
            if(g==null||f.watch.active.get(r.slot)!=r)continue;
            army.pending.remove(g.person);
            var e=army.mission(g.mission);
            if(e!=null)e.kill(f.sim,g.person,true);
            army.dismiss(g);f.changed();
        }
        army.refresh(f.sim);
    }
    private void remember(Human r,Guard g){
        var post=WarMounts.position(r);
        int x=post.getX(),y=post.getY(),z=post.getZ();
        if(g.x!=x||g.y!=y||g.z!=z||g.health!=r.getHealth()||g.arrows!=r.arrows){
            g.x=x;g.y=y;g.z=z;g.health=r.getHealth();g.arrows=r.arrows;
            f.ledger.setDirty();
        }
        if(g.detached()&&r.person!=null)g.careMeal=r.person.body.lastMeal;
        if(!g.detached()&&g.restUntil<=f.sim.turn&&r.person!=null){
            State status=body(r);
            if(status!=g.state){g.state=status;f.ledger.setDirty();}
        }
        if(g.name.isEmpty()||Math.floorMod(r.tickCount+g.post,200)==0){
            var name=Life.name(r);
            if(name.length()>64)name=name.substring(0,64);
            if(!name.equals(g.name)){g.name=name;f.ledger.setDirty();}
        }
        var mission=army.mission(g.mission);
        if(mission!=null)mission.sync(f.sim,g);
    }
    void remember(){
        for(var r:f.watch.active.values()){
            if(!inWorld(r))continue;
            if(r.house()!=0){
                var e=counter(r);if(e==null)continue;
                var soldier=e.person(r.getUUID());
                if(soldier.health!=r.getHealth()||soldier.arrows!=r.arrows){
                    soldier.injured|=soldier.health>r.getHealth();
                    soldier.health=r.getHealth();soldier.arrows=r.arrows;f.ledger.setDirty();
                }
                continue;
            }
            if(r.sortie)continue;
            var g=army.roll.get(r.slot);
            if(g!=null&&r.getUUID().equals(g.person))remember(r,g);
        }
    }
    private void project(Guard g){
        var pos=last(g);
        if(f.watch.postBudget<=0||!f.near(pos,83)||!Watch.loaded(world,pos,6)||world.getEntity(g.person)!=null||
            army.pending.containsKey(g.person))return;
        // A depot fixes the floor as well as X/Z. Find a free tile beside
        // its block on this level, even when a street runs over the mine.
        if(g.mission!=0&&g.seen<f.sim.turn&&!world.getBlockState(pos).is(Mint.GRANARY.get())){
            var floor=f.watch.surface(g.x,g.z);
            if(floor!=null)pos=floor;
        }
        for(int i=0;i<50;i++){
            var q=i==0?pos:pos.offset((i-1)%7-3,0,(i-1)/7-3);
            if(g.mission!=0&&f.near(q,3))continue;
            if(!Watch.clear(world,q)&&!(f.sim.founding!=null&&WarMounts.canReturn(world,g,q))||
               !world.getEntitiesOfClass(LivingEntity.class,new AABB(q).inflate(.12),
                e->e.isAlive()&&!e.isSpectator()).isEmpty())continue;
            if(f.watch.spawn(0,g.role,g.post,q,BlockPos.of(g.patrol),false))f.watch.postBudget--;
            return;
        }
        g.state=BLOCKED;
    }
    record Tally(int total,int done,int blocked,Guard obstacle,Guard problem){
        static final Tally EMPTY=new Tally(0,0,0,null,null);
        Tally include(Guard g){
            Guard warning=switch(g.state){
                case OUTSIDE,WOUNDED,UNSAFE,LOST,TIRED,LAWFUL,HUNGRY,INVALID,REGROUP,COVERING->g;
                default->problem;
            };
            return new Tally(total+1,done+(g.state==ARRIVED?1:0),blocked+(g.state==BLOCKED?1:0),
                g.state==BLOCKED?g:obstacle,warning);
        }
        Component message(long number){
            if(blocked==0&&problem==null&&done==0)return null;
            var out=blocked>0?
                Component.translatable("dragonkingdoms.army.obstruction",number,done,total,blocked,obstacle.x,obstacle.z):
                Component.translatable("dragonkingdoms.army.receipt",number,done,total,"","");
            if(problem!=null)out.append(" · "+problem.name+" ").append(Component.translatable("dragonkingdoms.army.state."+problem.state));
            return out;
        }
    }
    private Expedition counter(Human r){
        if(r.house()==0||r.house()>=8||!Army.stationSlot(r.slot)&&r.campaign==0)return null;
        for(var e:army.marches)if(e.house==r.house()&&(e.battle==r.campaign||e.stage==Expedition.Stage.STATION)){
            var row=e.person(r.getUUID());
            if(row!=null&&row.serving())return e;
        }
        return null;
    }
    boolean stationEnded(Human r){
        return Army.stationSlot(r.slot)&&counter(r)==null;
    }
    private void station(Expedition e){
        if(!e.counter()||e.stage!=Expedition.Stage.STATION||!e.goal.current(f.sim))return;
        var t=f.sim.town(e.goal.key);
        if(t==null||t.made<=0||!t.surveyed)return;
        var at=Charter.base(t).at(0,1,t.made>=5?23:14);
        if(!f.near(at,83)||!Watch.loaded(world,at,10))return;
        for(int i=0;i<e.members.size()&&f.watch.postBudget>0;i++){
            var row=e.members.get(i);
            int key=Army.stationPost(t.id,i);
            if(!row.serving()||f.watch.active.containsKey(key)||world.getEntity(row.person)!=null)continue;
            var q=at.offset(i%5-2,0,2-i/5);
            if(!Watch.clear(world,q)||f.near(q,3)||!world.getEntitiesOfClass(LivingEntity.class,
                   new AABB(q).inflate(.12),body->body.isAlive()&&!body.isSpectator()).isEmpty())continue;
            if(f.watch.spawn(e.house,row.role,key,q,at,false,r->{
                r.setUUID(row.person);r.arrows=row.arrows;r.setHealth(row.health);
            }))f.watch.postBudget--;
        }
    }
    boolean present(Expedition e,ServerPlayer issuer){
        if(!allowed(issuer)||!issuer.getUUID().equals(e.actor))return false;
        for(var row:e.members)if(row.serving()){
            var g=army.roll.get(row.post);
            var r=g==null?null:live(g);
            if(r!=null&&(r.distanceToSqr(issuer)<=12*12||Court.sees(issuer,r,RANGE)))return true;
        }
        return false;
    }
    // Account for a real unobserved march in the same body used on site.
    // A sentry takes a rest leg when exhausted, instead of receiving two
    // walks (one here and another on return) or a free stamina refill.
    private void travel(Guard g,Expedition e,Expedition.Entry row){
        var person=f.watch.book.people.get(g.person);
        long now=world.getGameTime();
        if(person==null||person.present||!person.living()||person.last>=now)return;
        var body=person.body;
        boolean inCamp=e.stage==Expedition.Stage.STATION||e.stage==Expedition.Stage.CONTACT;
        boolean resting=body.tired||inCamp;
        var effort=resting?body.sleepy?Body.Effort.SLEEP:Body.Effort.REST:Body.Effort.WALK;
        body.advance(now-person.last,effort,e.stage!=Expedition.Stage.CONTACT||!e.attack);
        person.last=now;
        row.resting=body.tired;
        g.state=row.resting?TIRED:body.energy<120?HUNGRY:!row.fit()?WOUNDED:MARCHING;
        f.watch.book.setDirty();
    }
    void beforeTurn(){
        for(var e:army.marches){
            if(e.counter()||e.stage==Expedition.Stage.CLOSED)continue;
            var issuer=world.getServer().getPlayerList().getPlayer(e.actor);
            if(issuer!=null&&!Court.owner(issuer)||f.watch.court.rebellion()){
                e.withdraw(f.sim,Expedition.Result.RIGHTS);continue;
            }
            if(e.personal)e.attended=present(e,issuer);
            var dock=e.dock(f.sim);
            var stop=dock==null?null:new BlockPos(dock.x,dock.y,dock.z);
            e.dockObserved=stop!=null&&f.near(stop,72);
            e.dockReached=false;
            e.dockBlocked=stop!=null&&Watch.loaded(world,stop,0)&&
                (!world.getBlockState(stop).is(Mint.GRANARY.get())||f.watch.court.response.unsafe(stop));
            for(var person:e.members)if(person.serving()){
                var g=army.roll.get(person.post);
                if(g==null)continue;
                var r=live(g);
                if(stop!=null&&r!=null){
                    e.dockObserved=true;
                    if(!e.dockBlocked&&r.order.job==GuardOrder.Job.POST&&r.getTarget()==null&&
                        Provision.arrived(world,r,stop))e.dockReached=true;
                }
                // Keep the near end of a road reserved while its projection
                // waits for a safe space or an execution slot.
                if(f.near(last(g),84)||army.pending.containsKey(g.person))g.seen=f.sim.turn+1;
                g.edge=0;
                if(r!=null)person.resting=g.state==TIRED;
                else if(g.seen<=f.sim.turn){
                    // A distant leg ends at the edge of view. The final
                    // approach belongs to the projected soldier.
                    int edge=Expedition.SPEED;
                    for(var p:world.players())if(Math.abs(p.getY()-g.y)<40){
                        int range=Survey.dist(g.x,g.z,p.getBlockX(),p.getBlockZ());
                        edge=Math.min(edge,Math.max(1,range-70));
                    }
                    g.edge=edge;
                    travel(g,e,person);
                }
            }
        }
    }
    void effects(){
        if(army.pending.isEmpty())return;
        for(var it=army.pending.entrySet().iterator();it.hasNext();){
            var event=it.next();var who=event.getKey();var fact=event.getValue();
            var body=world.getEntity(who);
            if(body instanceof Human r&&r.guard()&&r.isAlive()&&r.slot==fact.post&&fact.health>0){
                if(!Life.managed(r))continue;
                if(fact.receipt>r.person.awayReceipt){
                    for(int i=0;i<fact.meals;i++)Life.meal(r);
                    r.person.awayReceipt=fact.receipt;
                    f.watch.book.setDirty();
                }
            }else if(!Life.away(world,who,fact.health,fact.meals,fact.receipt))continue;
            if(fact.health<=0)f.watch.book.loss(fact.post,world.getGameTime());
            it.remove();f.ledger.setDirty();
        }
    }
    private Order column(Guard g,Expedition e){
        var o=g.route;
        if(o==null)g.route=o=new Order();
        var destination=e.next(f.sim);
        o.issuer=e.actor;o.target=null;o.task=Task.MOVE;o.radius=e.radius;
        o.x=destination.x;o.y=destination.y;o.z=destination.z;
        o.index=Math.max(0,e.members.indexOf(e.person(g.person)));
        if(e.stage==Expedition.Stage.HOMEBOUND){
            o.task=Task.RETREAT;
            if(e.returningToPost()){
                o.x=g.homeX;o.y=g.homeY;o.z=g.homeZ;o.index=0;
            }
        }else if(e.stage==Expedition.Stage.OUTBOUND&&e.personal){
            o.task=Task.FOLLOW;o.target=e.actor;
        }else if(e.stage==Expedition.Stage.CONTACT||e.stage==Expedition.Stage.STATION)
            o.task=e.attack?Task.ENGAGE:Task.HOLD;
        if(e.stage==Expedition.Stage.CONTACT&&e.duty==Expedition.Duty.SIEGE){
            int key=e.goal.kind==Expedition.Kind.TOWN?Justice.FRONTIER+e.goal.key:e.goal.key;
            var at=f.sieges.at(key);
            if(at!=null){o.x=at.getX();o.y=at.getY();o.z=at.getZ();o.radius=BannerSiege.RADIUS;}
        }
        return o;
    }
    private boolean commands(Guard captain,Guard soldier){
        if(captain==soldier)return false;
        if(soldier.mission==0)return captain.mission==0&&captain.group==soldier.group&&captain.leader;
        var e=army.mission(soldier.mission);
        return captain.mission==soldier.mission&&e!=null&&e.members.get(e.leader).person.equals(captain.person);
    }
    private boolean withdrawing(Guard g){
        var e=army.mission(g.mission);
        return e!=null&&e.stage==Expedition.Stage.HOMEBOUND||g.order!=null&&g.order.task==Task.RETREAT;
    }
    /** Once per watch pulse, and only among the bounded local roster. A distant
     * captain cannot calm a witness or escort a man around a closed gate. */
    private void company(){
        long now=world.getGameTime();
        var line=new ArrayList<Guard>();
        for(var g:army.roll.values()){
            g.ward=null;g.rallied=false;
            var r=live(g);
            if(r!=null&&r.order.job==GuardOrder.Job.POST&&Life.managed(r))line.add(g);
        }
        for(var g:line){
            var r=live(g);
            var b=r.person.body;
            if(!g.detached()&&g.restUntil>0&&g.restUntil<=f.sim.turn&&g.atPost()&&r.getTarget()==null&&
                !r.isOnFire()&&b.shock<300&&b.pain<500&&b.energy>=200&&b.lastMeal>g.careMeal){
                // A day of rest plus a meal since returning. A guard with a
                // slight wound already cleared by Army.refresh gets no heal.
                g.careMeal=b.lastMeal;r.heal(4);g.health=r.getHealth();
                Life.capture(f.watch,r);f.ledger.setDirty();
            }
            boolean drilling=g.order!=null&&g.order.task==Task.FORM&&g.state==ARRIVED&&
                now-g.order.issued>=200&&body(r)==READY&&r.getTarget()==null;
            boolean wounded=body(r)==WOUNDED&&withdrawing(g);
            Guard escort=null;
            double nearest=Double.MAX_VALUE;
            for(var ally:line){
                if(ally==g||ally.mission!=g.mission)continue;
                boolean captain=commands(ally,g);
                boolean drill=drilling&&(captain||commands(g,ally))&&ally.order!=null&&ally.order.task==Task.FORM&&ally.state==ARRIVED;
                boolean aid=wounded&&ally.ward==null&&withdrawing(ally)&&(g.mission!=0||g.receipt==ally.receipt);
                if(!captain&&!drill&&!aid)continue;
                var friend=live(ally);
                if(r.distanceToSqr(friend)>144||body(friend)!=READY||!Court.sees(r,friend,12))continue;
                if(captain){
                    g.rallied=true;
                    if(b.shock>0&&friend.getTarget()==null&&!friend.isOnFire()&&now-g.ralliedAt>=20){
                        g.ralliedAt=now;
                        b.shock=Math.max(0,b.shock-24);b.wants();f.watch.book.setDirty();
                    }
                }
                if(drill&&g.drill(now,f.sim.realms[0].government)){
                    r.swing(InteractionHand.MAIN_HAND);f.ledger.setDirty();
                }
                if(aid&&r.distanceToSqr(friend)<nearest){
                    escort=ally;nearest=r.distanceToSqr(friend);
                }
            }
            if(escort!=null)escort.ward=g;
        }
    }
    void pulse(){
        effects();company();
        for(var e:army.marches)station(e);
        var notes=new LinkedHashMap<Long,Tally>();
        var changes=new HashSet<Long>();
        for(var g:List.copyOf(army.roll.values())){
            if(!ours(g)&&g.mission==0){army.dismiss(g);f.ledger.setDirty();continue;}
            var r=live(g);
            if(r==null&&g.detached()&&!occupied(g))project(g);
            if(g.order==null)continue;
            if(r==null&&g.state!=BLOCKED)g.state=REMOTE;
            if(r!=null&&r.order.job!=GuardOrder.Job.POST)g.state=LAWFUL;
            if(g.state!=g.reported&&g.state!=MARCHING&&g.state!=HEARD&&g.state!=ENGAGED){
                g.reported=g.state;changes.add(g.receipt);
            }
            notes.put(g.receipt,notes.getOrDefault(g.receipt,Tally.EMPTY).include(g));
        }
        for(long number:changes){
            var notice=notes.get(number).message(number);
            if(notice!=null)for(var p:world.players())if(allowed(p))p.displayClientMessage(notice,true);
        }
        // A quiver can only be replenished back on the post, with actual stores.
        for(var r:f.watch.active.values())if(r.duty()==Human.RANGER&&r.arrows==0&&!r.sortie&&
            r.house()<8&&!detached(r.slot)&&r.getTarget()==null&&r.start.distToCenterSqr(r.position())<8*8&&
            f.sim.realms[r.house()].issue(0,1,1,"补充箭筒 "+r.slot)){
            ammunition(r,32);
            f.changed();
        }
    }
    static void shot(Human r){
        if(r.arrows>0)ammunition(r,r.arrows-1);
    }
    private static void ammunition(Human r,int count){
        r.arrows=count;
        // Campaigns have their own roll. Ordinary foreign posts only reappear
        // from the census, so preserve zero as well as partial quivers there.
        if(r.source==null)return;
        var court=Watch.court(r.level());
        var f=court.watch.frontier;
        if(r.house()==0&&f!=null){
            var g=f.sim.army.roll.get(r.slot);
            if(g!=null&&r.getUUID().equals(g.person)){g.arrows=count;f.ledger.setDirty();return;}
        }
        if(r.person!=null&&r.person.current(r.ticket)){
            r.person.quiver=count;court.book.setDirty();
        }
    }
    private static int trust(People.Person person,ServerPlayer issuer){
        if(issuer==null)return 0;
        var bond=person.memory.find(issuer.getUUID());
        return bond==null?0:bond.trust;
    }
    int resolve(Guard g,ServerPlayer issuer){
        var person=f.watch.book.people.get(g.person);
        if(person==null)return -1;
        var b=person.body;
        return g.resolve(person.traits().courage,person.traits().duty,f.watch.court.loyalty(),
            trust(person,issuer),b.shock,b.stress,b.pain,f.sim.realms[0].government);
    }
    private static State body(Human r){
        if(!Life.managed(r)||r.isBaby()||r.isSleeping()||!Army.fit(r.duty(),r.getHealth())||r.person.body.pain>=500)return WOUNDED;
        var b=r.person.body;
        if(b.tired||b.stamina<=180)return TIRED;
        if(b.energy<120)return HUNGRY;
        return READY;
    }
    State eligibility(ServerPlayer p,Guard g,boolean near,boolean release){
        if(!ours(g))return CHANGED;
        if(occupied(g))return SUMMONED;
        if(g.restUntil>f.sim.turn&&!release)return WOUNDED;
        var campaign=army.mission(g.mission);
        if(g.mission!=0&&(!near||campaign==null||!campaign.personal||
            !campaign.actor.equals(p.getUUID())||campaign.stage==Expedition.Stage.HOMEBOUND))return AWAY;
        if(!near&&g.town()>0&&f.sim.contest(g.town())!=null)return RESERVE;
        var r=live(g);
        if(r==null)return near?REMOTE:g.ready()?READY:g.state==HUNGRY||g.state==TIRED?g.state:WOUNDED;
        if(r.order.job!=GuardOrder.Job.POST)return LAWFUL;
        if(near&&(r.distanceToSqr(p)>RANGE*RANGE||r.distanceToSqr(p)>12*12&&!Court.sees(p,r,RANGE)))return OUTSIDE;
        var condition=body(r);
        // A hungry sentry may hold, fall back or join a paid supply column.
        // A player cannot repeatedly force a starving soldier to charge.
        return release||condition==HUNGRY?READY:condition;
    }
    boolean safeMark(ServerPlayer p,BlockPos at){
        if(at==null||at.distToCenterSqr(p.position())>RANGE*RANGE||!Watch.loaded(world,at,1)||
           !Watch.clear(world,at)&&!WarMounts.waterMark(world,at))return false;
        var delta=Vec3.atCenterOf(at).subtract(p.getEyePosition());
        for(int i=1;i<=8;i++)if(!Watch.loaded(world,BlockPos.containing(p.getEyePosition().add(delta.scale(i/8.0))),1))return false;
        var hit=world.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(at),ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(at);
    }
    private boolean friendly(LivingEntity who){
        if(who instanceof ServerPlayer p)return allowed(p);
        if(who instanceof Human r&&r.guard())return r.house()==0;
        if(who instanceof Human worker&&worker.crew())return worker.house()==0;
        if(f.watch.court.map.residence(who)<0)return false;
        var place=f.watch.court.map.home(who);
        return place!=null&&place.house()==0;
    }
    record Receipt(long number,int requested,int heard,State reason,String name){}
    Receipt issue(ServerPlayer p,List<Guard> selected,Task task,BlockPos at,int target,int radius,int facing){
        if(!allowed(p)||task==null||radius<3||radius>24||facing<0||facing>=4)
            return new Receipt(0,selected.size(),0,INVALID,"");
        var marked=target>0?world.getEntity(target):null;
        var who=task==Task.FOLLOW?p:marked!=null&&Aerie.body(marked) instanceof LivingEntity other?other:null;
        boolean person=task==Task.ATTACK||task==Task.PROTECT||task==Task.FOLLOW;
        boolean recorded=task==Task.RETREAT&&at!=null&&!selected.isEmpty()&&selected.stream().allMatch(g->
            g.group>0&&army.companies[g.group-1].hasDefence&&army.companies[g.group-1].defence==at.asLong());
        if(person&&(who==null||!who.isAlive()||!Court.sees(p,who,RANGE)||task==Task.PROTECT&&!friendly(who))||
            !person&&task!=Task.RELEASE&&!recorded&&!safeMark(p,at))
            return new Receipt(0,selected.size(),0,INVALID,"");
        var chosen=new ArrayList<>(new LinkedHashSet<>(selected));
        chosen.sort(Comparator.comparingInt(g->g.role));
        int count=0,front=0,back=0;
        long number=army.next;
        State reason=READY;String name="";
        for(var g:chosen){
            if(army.roll.get(g.post)!=g)continue;
            var r=live(g);
            var why=eligibility(p,g,true,task==Task.RELEASE||task==Task.RETREAT);
            if(why==READY&&(task==Task.ATTACK&&(!r.opponent(who)||!f.watch.wildEnabled())||
                task==Task.PROTECT&&r==who))why=INVALID;
            if(why==READY&&task==Task.ATTACK&&r.person.body.energy<120)why=HUNGRY;
            if(why==READY&&!person&&task!=Task.RELEASE&&at!=null&&WarMounts.waterMark(world,at)&&
                    r.branch()!=WarMounts.Branch.MARINE&&r.branch()!=WarMounts.Branch.AMPHITHERE&&
                    r.branch()!=WarMounts.Branch.HIPPOGRYPH)why=INVALID;
            if(why==READY&&(task==Task.ATTACK||task==Task.ENGAGE)){
                boolean giant=who!=null&&who.getMaxHealth()>=80&&Court.sees(r,who,RANGE);
                why=g.accept(task,resolve(g,p),giant,r.person.body.shock,trust(r.person,p),world.getGameTime());
                if(why!=READY)f.ledger.setDirty();
            }
            if(why!=READY){reason=why;name=g.name;continue;}
            if(task==Task.RELEASE&&g.mission>0){
                stop(r);g.order=null;g.retry=0;g.receipt=number;count++;continue;
            }
            var o=new Order();
            o.number=number;o.issuer=p.getUUID();o.task=task;o.facing=facing;o.radius=radius;
            o.issued=world.getGameTime();o.target=person?who.getUUID():null;
            o.index=task==Task.HOLD?0:task==Task.FORM?(g.role==2?back++:front++):count;
            var point=task==Task.RELEASE?home(g):task==Task.HOLD?WarMounts.position(r):person?who.blockPosition():at;
            o.x=point.getX();o.y=point.getY();o.z=point.getZ();
            g.order=o;g.receipt=number;g.state=HEARD;g.retry=0;g.reported=null;g.stalls=0;
            stop(r);r.getLookControl().setLookAt(p,38,26);
            count++;
        }
        if(count>0){army.next++;army.revision++;army.refresh(f.sim);f.changed();}
        return new Receipt(count==0?0:number,chosen.size(),count,reason,name);
    }

    static boolean step(Human r){
        if(!r.guard()||r.slot<0||r.resident()||r.house()!=0||r.sortie||r.order.job!=GuardOrder.Job.POST||
            !(r.level() instanceof ServerLevel world))return false;
        var f=Watch.border(world);
        if(f==null)return false;
        var g=f.sim.army.roll.get(r.slot);
        if(g==null||!r.getUUID().equals(g.person))return false;
        if(!g.detached()){
            if(g.restUntil<=0)return false;
            stop(r);g.state=WOUNDED;return true;
        }
        var mission=f.sim.army.mission(g.mission);
        var command=g.order;
        if(mission!=null&&(command==null||!mission.personal))command=f.field.column(g,mission);
        if(command==null)return false;
        f.field.move(r,g,command);return true;
    }
    private static void stop(Human r){
        WarMounts.halt(r);
        r.setTarget(null);r.stopUsingItem();r.getNavigation().stop();
    }
    private void release(Human r,Guard g,State state){
        stop(r);g.order=null;g.state=state;g.stalls=0;g.retry=0;r.idle=8;
        army.revision++;army.refresh(f.sim);f.ledger.setDirty();
    }
    private LivingEntity threat(Human r,Order o,BlockPos where){
        if(o.task==Task.RETREAT||o.task==Task.RELEASE||!f.watch.wildEnabled())return null;
        int radius=switch(o.task){
            case ENGAGE->o.radius;
            case HOLD,FORM,PROTECT->Math.min(9,o.radius);
            default->4;
        };
        var old=r.getTarget();
        if(old!=null&&r.opponent(old)&&old.distanceToSqr(r)<=24*24&&where.distToCenterSqr(old.position())<=radius*radius&&
            r.getSensing().hasLineOfSight(old))return old;
        if(--r.seek>0)return null;
        r.seek=8+Math.floorMod(r.slot,6);
        LivingEntity best=null;double distance=24*24;
        for(var e:world.getEntitiesOfClass(LivingEntity.class,r.getBoundingBox().inflate(Math.min(24,radius+6),6,Math.min(24,radius+6)),r::opponent)){
            if(where.distToCenterSqr(e.position())>radius*radius||!r.canAttack(e))continue;
            double d=r.distanceToSqr(e);
            if(d<distance&&r.getSensing().hasLineOfSight(e)){best=e;distance=d;}
        }
        return best;
    }
    private void move(Human r,Guard g,Order o){
        long now=world.getGameTime();
        if(g.mission==0&&(!ours(g)||f.watch.court.rebellion())){
            release(r,g,CHANGED);return;
        }
        if(r.isOnFire()||r.isInLava()){stop(r);g.state=UNSAFE;return;}
        var owner=world.getServer().getPlayerList().getPlayer(o.issuer);
        if(g.mission==0&&owner!=null&&owner.level()==world&&!f.allowed(owner)){release(r,g,CHANGED);return;}
        var condition=body(r);
        if(condition!=READY&&condition!=HUNGRY&&o.task!=Task.RETREAT&&o.task!=Task.RELEASE){
            if(g.state!=condition)stop(r);
            g.state=condition;return;
        }
        if(o.task==Task.RETREAT&&g.ward!=null&&cover(r,g,now))return;
        LivingEntity choice=null;
        if(o.target!=null){
            var seen=world.getEntity(o.target);
            if(seen!=null&&(!seen.isAlive()||seen.isRemoved())){
                release(r,g,LOST);return;
            }
            var subject=seen instanceof LivingEntity unit?unit:null;
            if(o.task==Task.ATTACK){
                if(!f.watch.wildEnabled()||subject!=null&&!r.opponent(subject)){
                    release(r,g,INVALID);return;
                }
                if(subject!=null&&Court.sees(r,subject,30)){
                    choice=subject;
                    o.x=subject.getBlockX();o.y=subject.getBlockY();o.z=subject.getBlockZ();
                }else if(anchor(o).distToCenterSqr(r.position())<5){release(r,g,LOST);return;}
            }else{
                if(subject==null||subject.level()!=world||!friendly(subject)||subject.distanceToSqr(r)>64*64){
                    if(g.state!=LOST)stop(r);
                    g.state=LOST;return;
                }
                if(subject.distanceToSqr(r)<=12*12||Court.sees(r,subject,64)){
                    o.x=subject.getBlockX();o.y=subject.getBlockY();o.z=subject.getBlockZ();
                    o.facing=subject.getDirection().get2DDataValue();
                }
            }
        }
        var center=anchor(o);
        if(o.task!=Task.ATTACK)choice=threat(r,o,o.task==Task.MOVE?r.blockPosition():center);
        if(choice!=null){
            var b=r.person.body;
            if(choice.getMaxHealth()>=80&&!b.startled&&(b.alarm==0||now>b.alarm+1800)){
                b.alert(now+1,650);f.watch.book.setDirty();
            }
            if(b.startled&&resolve(g,owner)<(choice.getMaxHealth()>=80?30:12)){
                if(g.state!=REGROUP){stop(r);g.state=REGROUP;}
                brace(r,choice);return;
            }
            if(g.state==REGROUP)r.stopUsingItem();
            if(choice!=r.getTarget()){r.getNavigation().stop();r.setTarget(choice);}
            WarMounts.fight(r,choice);
            g.state=ENGAGED;return;
        }
        if(r.getTarget()!=null||g.state==REGROUP||g.state==COVERING){stop(r);g.retry=0;}
        if(g.retry>now)return;
        g.retry=now+8+Math.floorMod(g.post,5);
        if(o.task==Task.RELEASE&&center.distSqr(WarMounts.position(r))<8){
            release(r,g,READY);return;
        }
        if(g.mission!=0&&g.order==null){
            var mission=army.mission(g.mission);
            var depot=mission==null?null:mission.dock(f.sim);
            if(depot!=null){
                var at=new BlockPos(depot.x,depot.y,depot.z);
                if(at.distToCenterSqr(r.position())<=16*16){
                    if(WarMounts.land(r,at)){g.state=MARCHING;return;}
                    if(Provision.arrived(world,r,at)){
                        r.getNavigation().stop();g.stalls=0;g.state=ARRIVED;
                    }else if(Provision.walk(world,r,at))g.state=MARCHING;
                    else blocked(r,g,now);
                    return;
                }
            }
        }
        var facing=Direction.from2DDataValue(o.facing);
        var goal=stand(r,g,center,facing,o);
        if(goal==null){blocked(r,g,now);return;}
        if(r.enlisted&&r.branch()==WarMounts.Branch.MARKSMAN&&(o.task==Task.FORM||o.task==Task.ENGAGE)&&
           goal.distToCenterSqr(r.position())<10*10)goal=overlook(r,o,goal);
        double pace=condition==WOUNDED?.60:condition==HUNGRY||Life.stamina(r)<300?.76:1.04;
        if(WarMounts.march(r,g,o,goal,pace))return;
        double d=goal.distToCenterSqr(r.position());
        if(d<2.5){
            if(!r.getNavigation().isDone())r.getNavigation().stop();
            g.stalls=0;g.state=ARRIVED;
            r.getLookControl().setLookAt(r.getX()+facing.getStepX()*5,r.getEyeY(),r.getZ()+facing.getStepZ()*5,35,24);
            return;
        }
        // A short straight-line waypoint can land in a fountain even though
        // vanilla navigation can route around it to the actual destination.
        double reach=r.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        if(d>reach*reach){
            double leg=12/Math.sqrt(d);
            var step=BlockPos.containing(r.getX()+(goal.getX()+.5-r.getX())*leg,r.getY(),r.getZ()+(goal.getZ()+.5-r.getZ())*leg);
            goal=floor(step,4);
        }
        if(goal==null||!Watch.loaded(world,goal,10)){blocked(r,g,now);return;}
        var path=r.getNavigation().getTargetPos();
        if(path!=null&&!r.getNavigation().isDone()&&goal.distSqr(path)<3)return;
        if(!r.getNavigation().moveTo(goal.getX()+.5,goal.getY(),goal.getZ()+.5,pace)){
            blocked(r,g,now);return;
        }
        g.state=o.task==Task.RELEASE?RETURNING:MARCHING;g.stalls=0;
    }
    private void brace(Human r,LivingEntity facing){
        r.getLookControl().setLookAt(facing,50,30);
        if(!r.isUsingItem()&&r.getOffhandItem().is(Items.SHIELD))r.startUsingItem(InteractionHand.OFF_HAND);
    }
    private boolean cover(Human r,Guard g,long now){
        var other=g.ward;
        var hurt=live(other);
        if(hurt==null||!withdrawing(other)||other.mission!=g.mission||body(hurt)!=WOUNDED)return false;
        var destination=other.order!=null?anchor(other.order):home(other);
        if(destination.distToCenterSqr(hurt.position())<16||other.state==ARRIVED)return false;
        if(r.getTarget()!=null)stop(r);
        if(r.distanceToSqr(hurt)<10){
            g.state=COVERING;
            WarMounts.halt(r);r.getNavigation().stop();brace(r,hurt);return true;
        }
        if(now<g.retry)return true;
        g.retry=now+12;r.stopUsingItem();
        if(!Watch.loaded(world,hurt.blockPosition(),3)||!WarMounts.rally(r,hurt.blockPosition())&&
           !r.getNavigation().moveTo(hurt,.84))blocked(r,g,now);
        else g.state=COVERING;
        return true;
    }
    // A bowman can take a nearby reachable firing step, never a roof
    // reached by teleport. Cache the search for the life of the order.
    private BlockPos overlook(Human r,Order order,BlockPos goal){
        if(r.onGround()&&r.overlookOrder!=order.number&&WarMounts.corridor(world,r)){
            r.overlookOrder=order.number;r.overlook=null;
            for(int dy=3;dy>=1&&r.overlook==null;dy--)for(var d:Direction.Plane.HORIZONTAL){
                var p=goal.relative(d,dy+1).above(dy);
                if(!Watch.loaded(world,p,4)||!Watch.clear(world,p))continue;
                var path=r.getNavigation().createPath(p,0);
                if(path!=null&&path.canReach()){r.overlook=p;break;}
            }
        }
        var high=r.overlook;
        return high!=null&&high.distSqr(goal)<36&&Watch.loaded(world,high,1)&&Watch.clear(world,high)?high:goal;
    }
    private void blocked(Human r,Guard g,long now){
        WarMounts.halt(r);
        g.state=BLOCKED;g.retry=now+Math.min(80,10+10*++g.stalls);
        r.getNavigation().stop();
    }
    private BlockPos stand(Human r,Guard g,BlockPos center,Direction face,Order o){
        if(o.task==Task.RELEASE||o.task==Task.ATTACK||WarMounts.waterMark(world,center)||center.distToCenterSqr(r.position())>17*17)return center;
        int side=o.index%5;
        side=side==0?0:(1+(side-1)/2)*(side%2==1?2:-2);
        int behind=o.index/5*2;
        if(o.task==Task.FOLLOW||o.task==Task.PROTECT)behind+=3;
        if(o.task==Task.FORM&&g.role==2)behind+=3;
        var open=floor(center.relative(face,-behind).relative(face.getClockWise(),side),2);
        if(open!=null)return open;
        // A blocked shoulder falls back to a file. Avoid asking the entire
        // group to path into the single square occupied by the commander.
        return floor(center.relative(face,-(o.index+1)*2),2);
    }
    private BlockPos floor(BlockPos where,int steps){
        if(!Watch.loaded(world,where,1))return null;
        for(int i=0;i<=steps;i++){
            var high=where.above(i);
            if(Watch.clear(world,high))return high;
            if(i>0&&Watch.clear(world,where.below(i)))return where.below(i);
        }
        return null;
    }
}
