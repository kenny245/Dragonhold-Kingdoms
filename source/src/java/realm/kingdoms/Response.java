package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.phys.*;
import static realm.kingdoms.GuardOrder.Job.*;
import static realm.kingdoms.Justice.*;

/** A cry is a place to investigate, never a reference to a hidden player. */
final class Response {
    final Court court;
    final Watch watch;
    final ServerLevel world;
    final List<Scene> alarms=new ArrayList<>();
    final Set<Integer> reserve=new HashSet<>();
    final Map<UUID,Long> sent=new HashMap<>();
    final Map<UUID,Long> talked=new HashMap<>();
    private int rotate,paths;
    private long pathTick=OLD;
    static final class Scene {
        UUID culprit;
        int house,gate,deaths,strikes;
        BlockPos noise;
        long ends,began,caseId;
        long evacuated=OLD;
        final Set<UUID> officers=new HashSet<>();
        boolean local,proven,danger,bell,banner;
        final Set<UUID> witnesses=new HashSet<>();
        final Set<UUID> injured=new HashSet<>();
        int reach(){return bell?76:banner?46:danger?29:19;}
    }
    Response(Court c){court=c;world=c.world;watch=c.watch;}
    boolean live(){return !alarms.isEmpty();}
    long sealedUntil(int k){
        long end=0;
        for(Scene s:alarms)if(s.local&&s.gate==k&&s.bell)end=Math.max(end,s.ends);
        return end;
    }
    boolean sealed(int k){return sealedUntil(k)>court.time();}
    boolean paused(Expanse.Town t){
        for(var s:alarms)if(s.ends>court.time()&&s.danger&&
                (s.local&&s.gate==FRONTIER+t.id||Math.abs(s.noise.getX()-t.x)<38&&Math.abs(s.noise.getZ()-t.z)<38))return true;
        return false;
    }
    boolean unsafe(BlockPos p){
        for(var s:alarms)if(s.ends>court.time()&&s.danger&&s.noise.distSqr(p)<28*28)return true;
        return false;
    }
    boolean inCombat(ServerPlayer p){
        for(var r:watch.active.values())if(r.isAlive()&&r.getTarget()==p&&r.distanceToSqr(p)<36*36)return true;
        return false;
    }
    void leave(UUID id){
        sent.remove(id);talked.remove(id);
        for(var r:watch.active.values())if(id.equals(r.order.target))r.order.lost(r,court.time());
    }
    void review(UUID player,int h){
        var f=court.law.peek(player,h);if(f==null||f.debt>0||f.revolt)return;
        for(var r:watch.active.values())if(r.house()==h&&player.equals(r.order.target))r.order.standDown(r,court.time());
        alarms.removeIf(s->player.equals(s.culprit)&&s.house==h);
    }
    void informed(Event e){
        for(Scene s:alarms)if(e.caseId()!=0&&s.caseId==e.caseId()&&e.who().equals(s.culprit)){
            s.proven=true;s.danger|=e.type()!=Type.WARNING;
        }
    }
    void scene(Court.Batch group,Place seat,boolean local,Verdict ruling){
        Testimony t=group.caseFile;long now=court.time();
        boolean confirmed=ruling.filed();
        // Incidents are spatially related, but evidence is never copied from one to another.
        // A subsequent unseen killing cannot borrow an earlier, identified warning.
        Scene s=null,prior=null;
        for(int i=alarms.size()-1;i>=0;i--){
            Scene old=alarms.get(i);
            if(old.house!=t.house||old.gate!=t.gate||old.local!=local||now-old.began>=1000||old.ends<=now||
                    old.noise.distSqr(group.point)>=48*48)continue;
            if(prior==null)prior=old;
            if(confirmed&&old.proven&&t.offender.equals(old.culprit)){s=old;break;}
        }
        if(s==null){
            if(alarms.size()>=24)alarms.remove(0);
            s=new Scene();s.house=t.house;s.gate=t.gate;
            s.culprit=t.eyes.isEmpty()?null:t.offender;s.local=local;s.began=now;
            s.caseId=t.id;
            if(prior!=null){s.strikes=prior.strikes;s.deaths=prior.deaths;s.bell=prior.bell;}
            alarms.add(s);
        }
        s.noise=group.point;s.strikes++;s.deaths+=t.deaths;
        s.proven|=confirmed;
        s.danger|=ruling.danger()||t.heavy||s.strikes>1;
        if(s.witnesses.size()<48)s.witnesses.addAll(t.eyes.keySet());
        s.officers.addAll(group.seen);
        for(var v:group.victims)if(v.isAlive()){
            if(s.injured.size()<32)s.injured.add(v.getUUID());
            if(v instanceof AbstractVillager merchant)court.market.interrupt(merchant);
        }
        boolean wasAlarm=s.bell;
        s.bell|=s.local&&(s.deaths>=2||s.strikes>=4||t.children>0);
        s.ends=now+(s.bell?940:s.danger?480:s.house==0?155:200);
        if(!wasAlarm&&s.bell){
            world.playSound(null,s.noise,SoundEvents.BELL_BLOCK,SoundSource.NEUTRAL,.92f,.82f);
            court.chat(group.player,"§c"+seat.label()+"鸣钟示警！居民避难，市集与工地暂时关闭。");
        }
        if(!s.proven&&s.witnesses.isEmpty()&&!local&&!heard(s)&&group.victims.stream().noneMatch(LivingEntity::isAlive)){alarms.remove(s);return;}
        if(s.danger)for(var r:watch.active.values())if(r.house()==s.house&&r.duty()==Human.CAPTAIN&&
          r.isAlive()&&s.noise.distToCenterSqr(r.position())<=30*30){
            s.banner=true;
            if(s.strikes==1||!wasAlarm&&s.bell){
                world.sendParticles(ParticleTypes.ANGRY_VILLAGER,r.getX(),r.getY()+2.14,r.getZ(),1,0,0,0,0);
                if(!s.bell)court.hint(group.player,"§6旗尉召援！卫士正在集结。",45);
            }
            break;
        }
        if(s.evacuated!=now||!wasAlarm&&s.bell)evacuate(s,true);
    }
    private boolean heard(Scene s){
        for(var u:watch.active.values())if(u.house()==s.house&&u.isAlive()&&s.noise.distToCenterSqr(u.position())<=29*29)return true;
        return false;
    }
    void tick(){
        long now=court.time();
        for(var it=alarms.iterator();it.hasNext();){
            Scene s=it.next();
            if(s.ends<=now){
                it.remove();
                var p=court.player(s.culprit);
                if(p!=null&&s.local){
                    int level=court.law.grade(s.culprit,s.house,s.gate,now);
                    var place=court.map.sites.get(s.gate);
                    if(place!=null) court.hint(p,"§7"+place.label()+(s.bell?"解除封街。":"恢复巡逻。")+
                        (level>=REFUSE?"已有案底，按 J → R 查看。":"市集恢复。"),70);
                }
            }else if(now%40==0&&now-s.evacuated>=20)evacuate(s,false);
        }
        if(now%10==0&&!alarms.isEmpty())interviews(now);
        if(now%20==0&&!court.law.runners.isEmpty())messengers(now);
        assign(now);
    }
    /** Local runners physically move while visible. Their remaining travel is advanced
     * by the persistent ledger, so unloading the route never generates a chunk. */
    private void messengers(long now){
        int budget=4;
        Set<UUID> selected=new HashSet<>();
        for(var t:court.law.runners){
            if(now-t.at<35||budget<=0)continue;
            var gate=court.map.sites.get(t.gate);if(gate==null||gate.house()!=t.house)continue;
            boolean remote=!court.map.contains(gate,t.x,t.z);
            if(!remote)continue;
            for(var id:t.eyes.keySet()){
                if(selected.contains(id)||!(world.getEntity(id) instanceof Mob m)||!m.isAlive()||m.getTarget()!=null)continue;
                if(m instanceof Human r&&r.guard()&&(!r.sortie||r.campaign!=0||r.order.hunting()))continue;
                boolean reached=court.map.contains(gate,m.getBlockX(),m.getBlockZ());
                if(reached&&now-t.at>=120&&court.map.real(gate)){
                    for(var officer:watch.active.values())if(!officer.sortie&&officer.isAlive()&&officer.house()==t.house&&
                        Court.sees(m,officer,6.0)&&court.law.interview(id,t.gate,t.house,now)){court.dirty();break;}
                }
                selected.add(id);budget--;
                double dx=gate.x()+.5-m.getX(),dz=gate.z()+.5-m.getZ();
                double factor=Math.min(1,11/Math.max(1,Math.hypot(dx,dz)));
                int x=(int)Math.floor(m.getX()+dx*factor),z=(int)Math.floor(m.getZ()+dz*factor);
                var next=new BlockPos(x,m.getBlockY(),z);
                if(!Watch.loaded(world,next,8))break;
                if(!Watch.clear(world,next)){
                    next=Frontier.ground(world,x,z);
                    if(next==null||Math.abs(next.getY()-m.getY())>5)break;
                }
                if(m instanceof Human u&&u.crew())u.relay(next,gate.label());
                else if(m instanceof Human r&&r.guard())r.order.assign(r,RELAY,next,now+36);
                else if(m instanceof Human h)
                    h.getNavigation().moveTo(next.getX()+.5,next.getY(),next.getZ()+.5,1.05);
                else if(m instanceof AbstractVillager v&&!v.isTrading()){
                    if(v instanceof Villager citizen)citizen.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                        new WalkTarget(next,.98f,1),38L);
                    v.getNavigation().moveTo(next.getX()+.5,next.getY(),next.getZ()+.5,1.05);
                }
                break;
            }
        }
    }
    private void interviews(long now){
        // An on-duty local guard must actually be able to speak to a survivor.
        for(Scene s:alarms){
            if(!s.local||s.proven||s.witnesses.isEmpty()||now-s.began<24)continue;
            for(var r:watch.active.values()){
                if(!r.isAlive()||r.house()!=s.house||r.sortie||s.noise.distToCenterSqr(r.position())>20*20)continue;
                for(var id:s.witnesses){
                    if(!(world.getEntity(id) instanceof LivingEntity person)||!person.isAlive()||!Court.sees(r,person,5.5))continue;
                    if(court.law.interview(id,s.gate,s.house,now)){court.dirty();return;}
                }
            }
        }
    }
    private void detail(){
        // Keep one or more guards with their towns. A flag officer coordinates on site.
        reserve.clear();
        Map<Integer,List<Human>> grouped=new HashMap<>();
        for(var r:watch.active.values()){
            if(r.sortie||!r.isAlive()||r.house()==Crown.WOLVES)continue;
            var a=court.map.home(r);if(a!=null)grouped.computeIfAbsent(a.key(),k->new ArrayList<>()).add(r);
        }
        for(var group:grouped.values()){
            group.sort(Comparator.comparingInt((Human r)->r.duty()==Human.CAPTAIN?0:r.duty()==Human.RANGER?1:2)
                    .thenComparingInt(r->r.slot));
            for(int i=0;i<group.size()/3;i++)reserve.add(group.get(i).slot);
        }
    }
    private boolean wartime(){
        for(int h=1;h<8;h++)if(Watch.atWar(world,h,Crown.HOME))return true;
        return false;
    }
    void assign(long now){
        if(watch.active.isEmpty())return;
        boolean war=wartime();
        boolean any=!alarms.isEmpty()||!court.law.people.isEmpty()||war;
        if(!any)return;
        if(now%20==0||!alarms.isEmpty()&&alarms.get(alarms.size()-1).began==now)detail();
        for(var r:watch.active.values()){
            if(!r.isAlive()||r.isRemoved()||r.campaign!=0||r.house()==Crown.WOLVES||
                watch.frontier!=null&&watch.frontier.field.away(r))continue;
            var o=r.order;
            Place station=court.map.home(r);
            if(station==null)continue;
            if(r.getTarget()!=null&&!(r.getTarget() instanceof ServerPlayer)&&r.distanceToSqr(r.getTarget())<12*12&&!o.hunting())continue;
            Scene alarm=null;
            for(int i=alarms.size()-1;i>=0;i--){
                var s=alarms.get(i);
                if(s.house!=r.house())continue;
                boolean room=s.noise.distToCenterSqr(r.position())<=s.reach()*s.reach();
                if(!room&&!(s.local&&s.bell&&station.key()==s.gate&&!r.sortie))continue;
                if(!GuardOrder.inside(r,s.noise,r.sortie?77:52)&&!s.bell)continue;
                if(alarm==null||!alarm.danger&&s.danger)alarm=s;
            }
            boolean stay=reserve.contains(r.slot);
            if(alarm!=null&&alarm.danger&&alarm.bell&&!r.sortie)stay|=alarm.noise.distToCenterSqr(r.position())>60*60;
            ServerPlayer suspect=null;
            int strongest=0;
            boolean actualThreat=false,warFoe=false;
            boolean kingdomAtWar=r.house()>0&&r.house()<8&&Watch.atWar(world,r.house(),Crown.HOME);
            // Knowledge permits recognition, never tracking. Every acquisition checks sight again.
            for(var p:world.players()){
                if(!Court.actual(p))continue;
                var id=p.getUUID();
                int level=court.law.grade(id,r.house(),station.key(),now);
                boolean direct=alarm!=null&&id.equals(alarm.culprit)&&
                        (alarm.proven&&alarm.local||alarm.officers.contains(r.getUUID()));
                boolean urgent=direct&&alarm.danger;
                boolean enemyKing=kingdomAtWar&&FieldCommand.wartimeEnemy(r,p);
                if(!direct&&level==CLEAR&&!enemyKing)continue;
                int effective=enemyKing?Math.max(level,WANTED):level;
                int score=urgent?6:direct?Math.max(1,effective):effective;
                if(score<=strongest)continue;
                if(r.sortie&&!direct&&effective<WANTED)continue;
                double range=effective>=WANTED||urgent?31:effective>=EXPEL?22:13;
                if(!Court.sees(r,p,range))continue;
                suspect=p;strongest=score;actualThreat=urgent;warFoe=enemyKing&&level<EXPEL&&!urgent;
            }
            if(suspect!=null){
                var p=suspect;
                boolean rebel=r.house()==0&&court.rebellion();
                boolean hostile=strongest>=EXPEL;
                boolean holding=stay||r.house()==0&&!rebel;
                boolean provoked=r.isProvokedBy(p);
                int engageDist=r.ranged()?(actualThreat||provoked?24:16):(provoked?20:actualThreat?14:9);
                int leash=holding?Math.max(16,engageDist):r.sortie?72:strongest==EXPEL?29:48;
                if(hostile&&(!holding||r.distanceToSqr(p)<=engageDist*engageDist)&&GuardOrder.inside(r,p.blockPosition(),leash)){
                    if(!o.hunting()&&now>=talked.getOrDefault(p.getUUID(),OLD)){
                        var regiment=Component.translatable("dragonkingdoms.atlas.regiment."+Watch.banner(world,r.house()));
                        String warn=rebel?"rebel":strongest==WANTED?"wanted":"expel";
                        var alert=warFoe&&!rebel?regiment.append(" · ").append(Accession.message(StatusNote.Code.BANNER_INTERCEPT)):
                            Component.translatable("dragonkingdoms.war_alarm."+warn,regiment);
                        court.hint(p,alert.withStyle(net.minecraft.ChatFormatting.RED),45);
                        talked.put(p.getUUID(),now+180);
                    }
                    o.pursue(r,p,now,leash,holding,rebel,warFoe);continue;
                }
                if(o.hunting())o.lost(r,now);
                if(holding&&hostile){
                    o.assign(r,COVER,cover(r,alarm),now+60);continue;
                }
                if(!hostile){
                    if(!stay&&now%20==0)o.assign(r,FOLLOW,p.blockPosition(),now+70);
                    if(now>=talked.getOrDefault(p.getUUID(),OLD)){
                        court.hint(p,r.house()==0?"§e陛下，请勿惊扰臣民。":"§e卫兵正在观察你，请收手。",60);
                        talked.put(p.getUUID(),now+260);
                    }
                    continue;
                }
            }
            if(o.hunting())o.lost(r,now);
            if(o.job==SEARCH||o.job==WITHDRAW||o.job==RELAY||r.getTarget()!=null)continue;
            if(alarm!=null){
                boolean protect=stay&&alarm.danger||!GuardOrder.inside(r,alarm.noise,49);
                if(!protect&&alarm.proven&&alarm.danger&&now-alarm.began>210&&o.job!=INQUIRE)continue;
                if(now%20==0||o.job==POST||o.job==FOLLOW)
                    o.assign(r,protect?COVER:INQUIRE,protect?cover(r,alarm):alarm.noise,Math.min(alarm.ends,now+70));
            }else if(r.house()==0&&court.loyalty()<22&&!court.rebellion()&&r.slot%3==0&&o.job!=DISSENT)
                o.assign(r,DISSENT,r.start,now+150);
            else if(o.job==INQUIRE||o.job==COVER)o.standDown(r,now);
        }
    }
    private BlockPos cover(Human r,Scene s){
        if(s!=null&&GuardOrder.inside(r,s.noise,14))return s.noise;
        return r.start;
    }

    boolean frightened(LivingEntity v,Place p){
        for(var a:alarms){
            if(a.ends<=court.time()||a.house!=p.house())continue;
            if(a.injured.contains(v.getUUID())||a.local&&a.bell&&p.key()==a.gate||
                    a.danger&&a.noise.distToCenterSqr(v.position())<=21*21)return true;
        }
        return false;
    }
    private void evacuate(Scene s,boolean fresh){
        if(pathTick!=court.time()){pathTick=court.time();paths=0;}
        if(paths>=24)return;
        s.evacuated=pathTick;
        double radius=s.bell?88:s.danger?26:13;
        // Ordinary incidents never scan the player capital. A bell also reaches
        // residents already loaded across the city, in small rotating cohorts.
        var district=s.bell&&s.gate==0?new AABB(-312,world.getMinBuildHeight(),-312,313,world.getMaxBuildHeight(),313):
                new AABB(s.noise).inflate(radius,30,radius);
        var bodies=world.getEntitiesOfClass(LivingEntity.class,district,e->Court.citizen(e)&&!Human.guard(e));
        final int offset=rotate*13;
        bodies.sort(Comparator.comparingInt((LivingEntity e)->fresh&&e.isBaby()?0:s.injured.contains(e.getUUID())?1:
                fresh?2:Math.floorMod(e.getId()*7919-offset*501,257)));
        int budget=fresh?16:12;
        for(var v:bodies){
            var p=court.map.home(v);
            if(p==null||p.house()!=s.house)continue;
            boolean direct=s.injured.contains(v.getUUID());
            if(!direct&&!v.isBaby()&&!s.danger&&s.noise.distToCenterSqr(v.position())>8*8)continue;
            if(v instanceof AbstractVillager merchant&&(direct||s.danger))court.market.interrupt(merchant);
            if(v.isSleeping()&&!s.danger)continue;
            if(!fresh&&!direct&&!v.isBaby()&&!s.bell&&Math.floorMod(v.getId()+rotate,3)!=0)continue;
            if(budget--<=0||paths>=24)break;
            paths++;
            if(fresh&&(direct||v.isBaby()))
                world.sendParticles(ParticleTypes.SPLASH,v.getX(),v.getY()+1.4,v.getZ(),3,.16,.14,.16,.05);
            if(v.isSleeping())v.stopSleeping();
            BlockPos safe=shelter(v,s.noise,s.danger);
            if(v instanceof Human h)Life.alarm(h,s,safe);
            if(v instanceof Human u&&u.crew()){
                u.hide(safe,s.bell?100:70);continue;
            }
            if(v instanceof Villager a){
                a.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                        new WalkTarget(safe,a.isBaby()?1.05f:.93f,1),75L);
            }
            if(v instanceof Mob m&&Watch.loaded(world,safe,6))
                m.getNavigation().moveTo(safe.getX()+.5,safe.getY(),safe.getZ()+.5,v.isBaby()?1.16:1.02);
        }
        rotate++;
    }
    private BlockPos shelter(LivingEntity v,BlockPos origin,boolean serious){
        if(serious&&Scriptorium.profile(v)!=null){
            var home=v.getBrain().getMemory(MemoryModuleType.HOME);
            if(home.isPresent()){
                BlockPos bed=home.get().pos();
                if(bed.distSqr(origin)>=36&&bed.distToCenterSqr(v.position())<22*22&&Watch.loaded(world,bed,8))
                    for(Direction d:Direction.Plane.HORIZONTAL){
                        var p=bed.relative(d);if(Watch.clear(world,p))return p;
                    }
            }
        }
        double angle=Math.atan2(v.getZ()-origin.getZ()-.5,v.getX()-origin.getX()-.5);
        int range=v.isBaby()?13:serious?10:6;
        BlockPos back=v.blockPosition();
        for(int k=0;k<10;k++){
            int d=range-k/3;
            double a=angle+(k%2==0?1:-1)*.153*k;
            BlockPos p=back.offset((int)Math.round(d*Math.cos(a)),0,(int)Math.round(d*Math.sin(a)));
            if(!Watch.loaded(world,p,7))continue;
            for(int dy:new int[]{0,1,-1})if(Watch.clear(world,p.above(dy)))return p.above(dy);
        }
        return back;
    }
    /** Popular travellers can draw help beyond the normal monster detection radius. */
    void protect(ServerPlayer p,Mob mob){
        int max=2;
        for(var r:watch.active.values()){
            if(r.sortie||r.house()==Crown.WOLVES||r.order.hunting()||r.getTarget()!=null)continue;
            var f=court.law.peek(p.getUUID(),r.house());
            if(f==null||f.standing(court.time())<20||f.debt>0||f.revolt)continue;
            if(r.distanceToSqr(p)>26*26||!GuardOrder.inside(r,mob.blockPosition(),26)||!r.canAttack(mob)||
                    !Court.sees(r,mob,27))continue;
            r.setTarget(mob);
            if(--max<=0)break;
        }
        if(max<2)court.hint(p,"§a卫兵认出了你的功绩，赶来协防。",100);
    }
    /** Reinforcements depart from a known gate on a real sighting. They do not
     * teleport to the player's current position. They use the existing guard pool. */
    void second(){
        long now=court.time();
        if(!watch.wildEnabled()||watch.active.size()>Watch.MAX-3||watch.postBudget==0)return;
        for(var p:world.players()){
            if(!Court.actual(p)||now<sent.getOrDefault(p.getUUID(),OLD))continue;
            for(var r:List.copyOf(watch.active.values())){
                if(!r.isAlive()||r.isRemoved()||r.house()==0||r.house()==Crown.WOLVES||r.campaign!=0||r.order.troop||
                   !r.order.enforcing(p)||!Court.sees(r,p,31))continue;
                var f=court.law.peek(p.getUUID(),r.house());
                if(f==null||f.debt<2||f.nextParty>now)continue;
                Place seat=court.map.home(r);
                if(seat==null||f.grade(seat.key(),now)!=WANTED)continue;
                int base=8200+4*r.house();boolean present=false;
                for(int j=0;j<3;j++)if(watch.active.containsKey(base+j))present=true;
                if(present)continue;
                int count=0;
                for(int i=0;i<24&&count<3&&watch.postBudget>0;i++){
                    double theta=i*2.39996;
                    int dx=(int)Math.round(8*Math.cos(theta)),dz=(int)Math.round(8*Math.sin(theta));
                    BlockPos a=r.start.offset(dx,0,dz);
                    if(!Watch.loaded(world,a,8))continue;
                    if(!Watch.clear(world,a))a=watch.surface(a.getX(),a.getZ());
                    if(a==null||Math.abs(a.getY()-r.start.getY())>5||!Watch.clear(world,a)||
                            a.distToCenterSqr(p.position())<36||Watch.nearDragon(world,a,12)||
                            !world.getEntitiesOfClass(LivingEntity.class,new AABB(a).inflate(.55)).isEmpty())continue;
                    if(watch.spawn(r.house(),count,base+count,a,r.start,true)){
                        var extra=watch.active.get(base+count);
                        extra.order.troop=true;extra.route=true;extra.orderExpiry=now+2000;
                        extra.order.assign(extra,INQUIRE,r.order.aim==null?r.start:r.order.aim,now+240);
                        watch.postBudget--;count++;
                    }
                }
                if(count>0){
                    f.nextParty=now+4800;court.dirty();sent.put(p.getUUID(),now+1200);
                    court.chat(p,"§c"+Crown.of(Watch.banner(world,r.house())).name()+"派出了讨伐队，正在向最后的目击点集结。");
                    return;
                }
            }
        }
    }
    boolean speak(Human r,ServerPlayer p){
        if(r.house()==Crown.WOLVES)return false;
        var home=court.map.home(r);if(home==null)return false;
        var f=court.law.peek(p.getUUID(),r.house());
        String msg=null;
        if(r.house()==0&&court.rebellion())msg="大家已经不认这顶王冠了！请先赈济百姓。";
        else if(r.house()>0&&r.house()<8&&Watch.atWar(world,r.house(),Crown.HOME))msg="两国已经开战，别靠过来！";
        else if(r.order.job==INQUIRE)msg="刚才有人呼救。先查清楚是谁动的手。";
        else if(r.order.job==COVER)msg="我留下保护居民，请让孩子们先走。";
        else if(r.order.job==DISSENT)msg="陛下，民心已失，我们不会听令。";
        else if(f!=null&&f.grade(home.key(),court.time())>=REFUSE)msg="因"+f.cause+"，请立刻离开。J → R 查看处置。";
        else if(r.house()==0&&court.loyalty()<55)msg="陛下，请救助伤员，别再让百姓受苦了。";
        else if(f!=null&&f.standing(court.time())>=20)msg=(r.house()==0?"陛下，":"恩人，")+"我们不会忘记你守护这片土地。";
        if(msg==null)return false;
        p.displayClientMessage(Component.literal("§6"+Crown.of(Watch.banner(world,r.house())).name()+" §7· §f"+msg),true);
        return true;
    }
}
