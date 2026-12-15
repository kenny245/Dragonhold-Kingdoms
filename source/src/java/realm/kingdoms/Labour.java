package realm.kingdoms;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.Level;
import static realm.kingdoms.Expanse.*;

/** Visible members of a royal expedition. Positions along a route are evaluated only
 * when a player is nearby. Farmers, sawyers and masons make bounded work cycles. */
final class Labour {
    private final Map<Integer,Pioneer> gang=new HashMap<>();
    private final Map<Integer,Integer> retire=new HashMap<>();
    private int idleTime;
    private final Frontier f;
    private final ServerLevel w;
    private int now;
    static final int BUDGET=12;
    // Two builders, three local trades, three migrants and two distant couriers.
    private static final int FIRST_REP=5;
    private static int gangKey(int project,int index){return project*10+index;}
    private static final int[] DELEGATES={Pioneer.PORTER,Pioneer.CARPENTER,Pioneer.FARMHAND};
    Labour(Frontier front){f=front;w=f.world;}
    /** Departures represent census population only. Never evict or erase a saved villager. */
    void depart(){
        if(gang.size()>=BUDGET||gang.containsKey(-1))return;
        for(var p:w.players()){
            var place=f.watch.court.map.at(p.getBlockX(),p.getBlockZ());
            if(place==null||place.house()!=0||p.isSpectator())continue;
            for(int i=0;i<12;i++){
                int x=p.getBlockX()+(int)Math.round(9*Math.cos(i*2.4)),z=p.getBlockZ()+(int)Math.round(9*Math.sin(i*2.4));
                int sign=z>=place.z()?1:-1;
                BlockPos from=Frontier.ground(w,x,z),to=Frontier.ground(w,x,z+sign*19);
                if(from==null||to==null||Math.abs(from.getY()-p.getY())>6||Math.abs(from.getY()-to.getY())>5||
                   !Watch.loaded(w,from,10)||!Watch.loaded(w,to,8)||Watch.nearDragon(w,from,18))continue;
                var u=Kingdoms.PIONEER.get().create(w);if(u==null)return;
                u.hire(0,Pioneer.PORTER,0,from);u.work(to,"携带行李离乡",false);
                u.setCustomName(new net.minecraft.network.chat.TextComponent("离乡的橙旗居民"));
                if(w.addFreshEntity(u))gang.put(-1,u);
                return;
            }
        }
    }
    void clear(){
        for(var it=gang.entrySet().iterator();it.hasNext();){
            var entry=it.next();var u=entry.getValue();
            if(entry.getKey()==-1&&u.tickCount<340)u.updated=u.tickCount;
            if(!u.isAlive()||u.isRemoved()||u.tickCount-u.updated>85||!f.near(u.blockPosition(),106)){
                if(u.isDeadOrDying())retire.put(entry.getKey(),now+55);
                if(!u.isRemoved())u.discard();
                it.remove();
            }
        }
        now++;
    }
    private Pioneer at(Town t,int index,int job,BlockPos desire,boolean fixed){
        return at(t,index,job,desire,fixed,null);
    }
    /** A round trip owns exactly two slots. Never treat a delivered or killed
     * traveller as a missing generic worker. */
    private Pioneer at(Town t,int index,int job,BlockPos desire,boolean fixed,Journey mission){
        int key=gangKey(t.id,index);
        int who=index-8;
        int seat=t.stage==0&&index>=FIRST_REP&&index<FIRST_REP+DELEGATES.length?index-FIRST_REP:-1;
        if(seat>=0&&!t.marching(seat))return null;
        if(mission!=null&&!mission.alive(who))return null;
        if(f.watch.court.response.unsafe(desire)||t.fallen()||!f.near(desire,95)||!Watch.loaded(w,desire,8))return null;
        var u=gang.get(key);
        if(u!=null){
            if(!u.isAlive()||u.isRemoved()||u.house()!=t.occupier||u.role()!=job||
               (mission!=null&&u.journey!=mission.id)||seat>=0&&!t.matches(seat,u.getUUID())||!fixed&&u.distanceToSqr(Vec3.atCenterOf(desire))>48*48){
                u.discard();gang.remove(key);
            }else return u;
        }
        if(gang.size()>=BUDGET||Watch.nearDragon(w,desire,19))return null;
        if(mission==null&&seat<0&&retire.getOrDefault(key,0)>now)return null;
        for(int d=0;d<22;d++){
            int x=desire.getX()+(int)Math.round(Math.cos(d*2.4)*(d/4.0+1));
            int z=desire.getZ()+(int)Math.round(Math.sin(d*2.4)*(d/4.0+1));
            BlockPos spot=fixed?new BlockPos(x,t.base+1,z):Frontier.ground(w,x,z);
            if(spot==null||!Watch.clear(w,spot)||Math.abs(spot.getY()-desire.getY())>8
                ||!w.getEntitiesOfClass(LivingEntity.class,new AABB(spot).inflate(.02)).isEmpty())continue;
            var person=Kingdoms.PIONEER.get().create(w);
            if(person==null)return null;
            person.hire(t.occupier,job,t.id,spot);
            if(seat>=0)restore(t,seat,person);
            if(mission!=null){
                person.journey=mission.id;person.traveller=who;
                if(mission.people==null)mission.people=new UUID[2];
                if(mission.people[who]!=null)person.setUUID(mission.people[who]);
                else mission.people[who]=person.getUUID();
                if(mission.vitality[who]>0)person.setHealth(Math.min(person.getMaxHealth(),mission.vitality[who]));
                f.ledger.setDirty();
            }
            if(w.addFreshEntity(person)){gang.put(key,person);return person;}
        }
        return null;
    }
    private static int guardKey(Town t,int i){return 4000+t.id*4+i;}
    private void restore(Town t,int seat,LivingEntity person){
        if(t.migrantIds[seat]!=null){
            person.setUUID(t.migrantIds[seat]);
            person.setHealth(Math.min(person.getMaxHealth(),t.migrantHealth[seat]));
        }else{
            t.migrantIds[seat]=person.getUUID();t.migrantHealth[seat]=person.getHealth();
            f.ledger.setDirty();
        }
    }
    /** Only the current field actor in this charter's seat can report a
     * death. A scout, replacement worker, distant courier or stale proxy cannot. */
    private LivingEntity member(Town t,int seat){
        if(t.migrantIds[seat]==null)return null;
        LivingEntity person;
        if(seat<3){
            var p=gang.get(gangKey(t.id,FIRST_REP+seat));
            if(p==null||p.project!=t.id||p.journey!=0||p.house()!=t.occupier||p.role()!=DELEGATES[seat])return null;
            person=p;
        }else{
            var r=f.watch.active.get(guardKey(t,seat-3));
            if(r==null||r.convoy!=t.id||r.house()!=t.occupier||r.duty()!=seat-3)return null;
            person=r;
        }
        return t.matches(seat,person.getUUID())?person:null;
    }
    void migrantDeaths(Set<LivingEntity> confirmed){
        for(var t:f.sim.towns)if(t.stage==0){
            int seats=0;
            for(int i=0;i<6;i++){
                var actor=member(t,i);
                if(actor!=null&&confirmed.contains(actor))seats|=1<<i;
            }
            if(seats!=0&&f.sim.migrantDeaths(t,seats))f.changed();
        }
    }
    void remember(){
        for(var t:f.sim.towns)if(t.stage==0)for(int i=0;i<6;i++){
            var actor=member(t,i);
            if(actor!=null&&actor.isAlive()&&!actor.isRemoved()&&t.migrantHealth[i]!=actor.getHealth()){
                t.migrantHealth[i]=actor.getHealth();f.ledger.setDirty();
            }
        }
        for(var lane:f.sim.convoys.lanes)if(lane.moving()){
            var carrier=gang.get(-2-lane.from);
            if(carrier!=null&&carrier.carriage==lane.id()&&carrier.isAlive()&&!carrier.isRemoved()&&lane.health!=carrier.getHealth()){
                lane.health=carrier.getHealth();f.ledger.setDirty();
            }
        }
        if(f.sim.journeys.isEmpty())return;
        for(var person:gang.values())if(person.journey!=0&&person.isAlive()&&!person.isRemoved()){
            Journey j=f.sim.journey(person.journey);
            if(j!=null&&j.alive(person.traveller)&&j.vitality[person.traveller]!=person.getHealth()){
                j.vitality[person.traveller]=person.getHealth();f.ledger.setDirty();
            }
        }
    }
    void recall(){
        for(var it=gang.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            Pioneer p=entry.getValue();
            if(p.carriage!=0){
                var lane=f.sim.convoys.route(p.house());
                if(lane!=null&&lane.moving()&&lane.id()==p.carriage)continue;
            }else if(p.journey!=0){
                var j=f.sim.journey(p.journey);
                if(j!=null&&j.alive(p.traveller))continue;
            }else{
                int seat=entry.getKey()-gangKey(p.project,FIRST_REP);
                if(seat<0||seat>=3)continue;
                var t=f.sim.town(p.project);
                if(t!=null&&(p.role()==Pioneer.SCOUT?t.stage<0:t.matches(seat,p.getUUID())))continue;
            }
            if(p.isAlive())p.discard();
            it.remove();
        }
        for(var it=f.watch.active.values().iterator();it.hasNext();){
            var r=it.next();
            if(r.convoy<=0)continue;
            var t=f.sim.town(r.convoy);
            if(t!=null&&t.matches(3+r.duty(),r.getUUID()))continue;
            if(r.isAlive()){r.setTarget(null);r.discard();}
            it.remove();
        }
    }
    void casualty(Pioneer p){
        if(p.carriage!=0){
            if(f.sim.convoys.lost(p.house(),p.carriage))f.changed();
            return;
        }
        if(p.journey==0)return;
        Journey j=f.sim.journey(p.journey);
        if(j==null||p.house()!=j.house||p.project!=j.base||!j.alive(p.traveller))return;
        if(j.people!=null&&!p.getUUID().equals(j.people[p.traveller]))return;
        if(!j.loss(p.traveller,f.sim.turn,p.getBlockX(),p.getBlockY(),p.getBlockZ(),w.getGameTime()))return;
        var town=f.sim.town(j.base);if(town==null)return;
        if(j.survivors()==0){
            f.sim.realms[j.house].lostCrews++;
            f.sim.freight(j,town,"全队遇难，未交货");
            f.sim.journeys.remove(j);
            f.announce(f.sim.lastDelivery);
        }else{
            f.sim.note(j.house,-1,4,town,town.name+j.mission()+"队折损，余 1 人");
            if(j.claimUntil>0)for(var viewer:w.players())if(viewer.distanceToSqr(p)<40*40)
                f.watch.court.chat(viewer,"货物散落在伤亡处。30 秒内在附近潜行空手右击幸存者，可协助找回。");
        }
        f.changed();
    }
    boolean recover(net.minecraft.server.level.ServerPlayer p,Pioneer u){
        var j=f.sim.journey(u.journey);
        if(j==null||!j.alive(u.traveller)||j.claimUntil<=0||j.salvaged!=0||!p.isShiftKeyDown()||
           !p.getMainHandItem().isEmpty()||p.isSpectator()||p.level!=w||u.level!=w||!u.isAlive()||
           u.project!=j.base||u.house()!=j.house||j.people==null||!u.getUUID().equals(j.people[u.traveller]))return false;
        var pos=new BlockPos(j.cargoX,j.cargoY,j.cargoZ);
        if(p.distanceToSqr(u)>6*6||pos.distToCenterSqr(p.position())>7*7||pos.distToCenterSqr(u.position())>9*9||
           w.getGameTime()>j.claimUntil||!p.hasLineOfSight(u)){
            f.watch.court.hint(p,"§e需在货物散落处、幸存者身旁及时协助。",30);return true;
        }
        if(!j.reclaim(u.traveller,f.sim.turn,w.getGameTime()))return false;
        var town=f.sim.town(j.base);
        f.sim.note(j.house,-1,2,town,j.mission()+"队收回遗货，仍在返程");
        f.watch.court.chat(p,"已把遗货交给幸存者。货物安全抵达后才会入库。");
        f.changed();return true;
    }
    boolean staffed(Town t){
        for(int i=0;i<2;i++){
            var u=gang.get(gangKey(t.id,i));
            if(u!=null&&u.isAlive()&&!u.hiding()&&!u.isRemoved()&&Math.abs(u.getX()-t.x)<45&&Math.abs(u.getZ()-t.z)<45)return true;
        }
        return false;
    }
    void worksite(Town t,BlockPos target,boolean wait){
        int role=(t.made==4||t.made==5)?Pioneer.MINER:Pioneer.CARPENTER;
        var base=Charter.base(t);
        for(int i=0;i<2;i++){
            var staging=base.at(i==0?-1:1,1,0);
            var hand=at(t,i,role,staging,true);
            if(hand==null&&t.made==0&&t.cursor>0){
                // The square at the centre can be several blocks below grade.
                // Start on the laid edge instead of hiring inside the next fill.
                var edge=Charter.plan(t).phases.get(1).get(0);
                hand=at(t,i,role,base.at(edge.x(),1,edge.z()),true);
            }
            if(hand==null)continue;
            if(wait&&hand.getBoundingBox().intersects(new AABB(target).inflate(0,14,0))){
                // Do not countermand a walk out of the construction column.
                var path=hand.getNavigation().getPath();
                if(path!=null&&path.canReach()&&!path.isDone()){
                    var goal=path.getTarget();
                    if(goal.getX()!=target.getX()||goal.getZ()!=target.getZ())hand.work(goal,"让出工位",false);
                }
                continue;
            }
            BlockPos aim=hand.blockPosition();
            for(int k=0;k<8;k++){
                double a=k*.785+Math.PI*i;
                BlockPos pos=new BlockPos(target.getX()+Math.round(2.3*Math.cos(a)),t.base+1,target.getZ()+Math.round(2.3*Math.sin(a)));
                if(Watch.loaded(w,pos,1)&&Watch.clear(w,pos)){aim=pos;break;}
            }
            hand.work(aim,t.name+" · "+WORK[t.made+1]+" "+t.stepPct+"%",!wait);
        }
    }
    void road(Town t){
        if(t.stage>0||t.frozen||t.fallen()||!f.sim.active(t.occupier)||t.occupier==0&&f.sim.rebelling())return;
        float speed=(f.sim.turn-t.turns+f.sim.remainder/(float)PERIOD)/Math.max(1,t.due-t.turns);
        speed=Math.min(1,Math.max(0,speed));
        int x=Math.round(t.ax+(t.x-t.ax)*speed),z=Math.round(t.az+(t.z-t.az)*speed);
        var p=Frontier.ground(w,x,z);
        if(p==null||!f.near(p,85)||f.watch.court.response.unsafe(p))return;
        int count=t.stage==0?3:1;
        Pioneer[] party=new Pioneer[count];
        for(int j=0;j<count;j++){
            var civilian=at(t,FIRST_REP+j,t.stage<0?Pioneer.SCOUT:DELEGATES[j],p,false);
            if(civilian==null)continue;
            party[j]=civilian;
            double length=Math.max(1,Math.hypot(t.x-x,t.z-z));
            int vx=(int)(10*(t.x-x)/length),vz=(int)(10*(t.z-z)/length);
            var toward=Frontier.ground(w,x+vx+(j==1?2:0),z+vz+(j==2?2:0));
            civilian.work(toward==null?p:toward,(t.stage<0?"勘察 ":"押运物资至 ")+t.name,false);
        }
        if(t.stage==0)escort(t,p,party);
    }
    private void escort(Town town,BlockPos origin,Pioneer[] party){
        var watch=f.watch;
        int project=town.id,crest=town.occupier,tx=town.x,tz=town.z;
        if(town.representatives()>0&&Arrays.stream(party).allMatch(Objects::isNull))return;
        if(!watch.wildEnabled()||!f.near(origin,78)
           ||!Watch.loaded(w,origin,17)||Watch.nearDragon(w,origin,33)||
           Math.max(Math.abs(origin.getX()),Math.abs(origin.getZ()))<580)return;
        double distance=Math.max(1,Math.hypot(tx-origin.getX(),tz-origin.getZ()));
        int vx=(int)Math.round((tx-origin.getX())*10/distance),vz=(int)Math.round((tz-origin.getZ())*10/distance);
        for(int i=0;i<3;i++){
            int seat=3+i;
            if(!town.marching(seat))continue;
            int off=(i-1)*3;
            int x=origin.getX()+off*vz/10,z=origin.getZ()-off*vx/10;
            var ground=Frontier.ground(w,x,z);var end=Frontier.ground(w,x+vx,z+vz);
            if(ground==null||end==null)continue;
            int key=guardKey(town,i);
            var unit=watch.active.get(key);
            if(unit==null&&watch.postBudget>0&&watch.active.size()<Watch.MAX){
                if(watch.spawn(crest,i,key,ground,end,true,r->{
                    r.convoy=project;r.route=true;restore(town,seat,r);
                })){
                    unit=watch.active.get(key);watch.postBudget--;
                }
            }
            if(unit!=null){unit.party=party;unit.start=ground;unit.end=end;unit.arrived=false;unit.orderExpiry=w.getGameTime()+65;}
        }
    }
    /** The logical shipment owns all receipts. Entering the window only lends
     * its current identity and health to a short-lived, unlootable courier. */
    private BlockPos alongRoad(int x,int z){
        var site=f.watch.chart.atChunk(x>>4,z>>4);
        if(site!=null&&site.districts()){
            var at=new BlockPos(x,site.waypoint().getY(),z);
            return Watch.loaded(w,at,0)&&Watch.clear(w,at)?at:null;
        }
        return Frontier.ground(w,x,z);
    }
    void mail(Convoys.Lane l){
        if(!l.moving())return;
        int x=l.position(f.sim.turn,f.sim.remainder,true),z=l.position(f.sim.turn,f.sim.remainder,false);
        int key=-2-l.from;
        var actor=gang.get(key);
        if(actor!=null&&(actor.carriage!=l.id()||actor.distanceToSqr(x,actor.getY(),z)>48*48)){
            actor.discard();gang.remove(key);actor=null;
        }
        if(actor==null&&gang.size()>=BUDGET)return;
        var feet=alongRoad(x,z);
        if(feet==null||!f.near(feet,actor==null?82:100)||!Watch.loaded(w,feet,10)||f.watch.court.response.unsafe(feet))return;
        if(actor==null){
            if(Watch.nearDragon(w,feet,19)||!w.getEntitiesOfClass(LivingEntity.class,new AABB(feet).inflate(.15)).isEmpty())return;
            actor=Kingdoms.PIONEER.get().create(w);
            if(actor==null)return;
            actor.hire(l.from,Pioneer.PORTER,0,feet);
            actor.setUUID(new UUID(0x6361726176616E31L,l.id()));
            actor.carriage=l.id();actor.setHealth(l.health);
            actor.setCustomName(new net.minecraft.network.chat.TextComponent(Expanse.flag(l.from)+" · 商盟信使"));
            if(!w.addFreshEntity(actor))return;
            gang.put(key,actor);
        }
        int a=l.position(f.sim.turn,f.sim.remainder+16,true),b=l.position(f.sim.turn,f.sim.remainder+16,false);
        var ahead=alongRoad(a,b);
        actor.work(ahead==null?feet:ahead,"运送行情函至"+Crown.of(l.to).places()[0]+" · 剩 "+(l.due-f.sim.turn)+" 轮",false);
    }
    void caravan(Expanse.Journey mission){
        Town t=f.sim.town(mission.base);if(t==null||t.fallen()||t.occupier!=mission.house||f.watch.court.stopped(t))return;
        double part=mission.fraction(f.sim.turn,f.sim.remainder);
        int x=(int)Math.round(mission.fromX+(mission.toX-mission.fromX)*part);
        int z=(int)Math.round(mission.fromZ+(mission.toZ-mission.fromZ)*part);
        BlockPos a=Frontier.ground(w,x,z);
        if(a==null||!f.near(a,85)||Math.max(Math.abs(x),Math.abs(z))<610)return;
        boolean back=mission.back(f.sim.turn);
        int tx=back?mission.fromX:mission.toX,tz=back?mission.fromZ:mission.toZ;
        var role=mission.role==4?Pioneer.PORTER:mission.role==2?Pioneer.LOGGER:mission.role==3?Pioneer.MINER:Pioneer.FARMHAND;
        double d=Math.max(1,Math.hypot(tx-x,tz-z));
        var ahead=Frontier.ground(w,x+(int)(10*(tx-x)/d),z+(int)(10*(tz-z)/d));
        for(int i=0;i<2;i++){
            var courier=at(t,8+i,i==0?Pioneer.SCOUT:role,a,false,mission);
            if(courier==null)continue;
            if(i==1&&role!=Pioneer.PORTER)courier.equip(back&&mission.carrying()>0);
            if(mission.claimUntil>=w.getGameTime()&&mission.salvaged==0&&back){
                var claim=new BlockPos(mission.cargoX,mission.cargoY,mission.cargoZ);
                if(claim.distToCenterSqr(courier.position())<=11*11&&Watch.loaded(w,claim,6)){
                    w.sendParticles(ParticleTypes.HAPPY_VILLAGER,claim.getX()+.5,claim.getY()+.4,claim.getZ()+.5,4,.34,.2,.34,.01);
                    courier.work(claim,"等候接回遗货 · 潜行空手右击",false);continue;
                }
            }
            courier.work(ahead==null?a:ahead,mission.mission()+"队 · "+(back?"返回":"出发自")+t.name,false);
        }
    }
    private void carry(Town t,Site base,LocalLoad lot,int type){
        boolean transfer=lot.needsTransfer(t.occupier);
        BlockPos handoff=base.at(0,1,4),store=base.at(lot.job==1?-3:3,1,0);
        BlockPos target=transfer?handoff:store;
        // The inner corners of the market stalls are fenced. A new crew
        // approaches the handoff from the open road, not from inside a stall.
        var u=at(t,lot.job+1,type,transfer?base.at(0,1,8):handoff,true);
        if(u==null||u.hiding()||!Watch.loaded(w,target,1)||f.watch.court.response.unsafe(target))return;
        boolean waiting=lot.state==LocalLoad.State.FULL;
        u.equip(!transfer&&!waiting);
        u.work(target,t.name+(transfer?" · 到场交接":waiting?" · 仓满暂存":" · 运回仓库"),false);
        // Hiring a replacement is not a receipt. Return on the assigned job
        // before acknowledging it, even if the worker spawned near the target.
        if(u.assignment!=lot){u.assignment=lot;return;}
        if(transfer){
            if(target.distToCenterSqr(u.position())<6&&Watch.clear(w,target)&&f.sim.handover(t,lot,u.house())){
                f.changed();u.equip(true);
            }
        }else if(target.distToCenterSqr(u.position())<6){
            if(f.sim.deposit(t,lot,u.house())){
                w.sendParticles(ParticleTypes.HAPPY_VILLAGER,u.getX(),u.getY()+1.6,u.getZ(),3,.22,.22,.22,.01);
                u.assignment=null;u.equip(false);f.changed();
            }else if(!waiting&&lot.state==LocalLoad.State.FULL){
                u.equip(false);f.changed();
            }
        }
    }
    void collect(Town t,Charter plan){
        if(w.isNight()||!f.sim.canCollect(t))return;
        Site base=Charter.base(t);
        for(int j=1;j<=(t.made>=3?3:1);j++){
            int type=j==1?Pioneer.FARMHAND:j==2?Pioneer.LOGGER:Pioneer.MINER;
            var lot=t.loads[j-1];
            if(lot.pending()){carry(t,base,lot,type);continue;}
            int round=now+t.id*3+j*4;
            int tick=Math.floorMod(round,32);
            List<Charter.Task> points=j==1?plan.crops:j==2?plan.logs:plan.quarry;
            if(points.isEmpty())continue;
            var task=points.get(Math.floorMod(round/32,points.size()));
            BlockPos pos=base.at(task.x(),task.y(),task.z());
            // Face the quarry from outdoors. The other side backs onto the
            // closed workshop and may strand a new hire inside the building.
            BlockPos aim=base.at(j==1?-2:j==2?4:task.x(),1,j==3?18:task.z());
            var u=at(t,j+1,type,aim,true);
            if(u==null||u.hiding())continue;
            u.work(aim,t.name+(j==1?" · 收割麦田":j==2?" · 整理木材":" · 开采石料"),tick>=9&&tick<=13);
            if(tick<8||tick>16||t.held(pos.getX()-t.x,pos.getZ()-t.z)||f.ledger.claims.at(w,pos))continue;
            // Cut only a marked stack. The working face is replenished from this site's
            // woodland / quarry output. A player edit retires it from production forever.
            if(pos.distToCenterSqr(u.position())>25)continue;
            var s=w.getBlockState(pos);
            boolean success=false;
            if(j==1&&s.getBlock() instanceof CropBlock crop){
                if(crop.isMaxAge(s)){
                    success=w.setBlock(pos,crop.getStateForAge(1),Masonry.FLAGS);
                }else if(tick==12){
                    w.setBlock(pos,crop.getStateForAge(Math.min(crop.getMaxAge(),s.getValue(crop.getAgeProperty())+2)),Masonry.FLAGS);
                }
            }else if(j!=1&&s==task.state()){
                var lower=j==2?Blocks.OAK_SLAB.defaultBlockState():Blocks.COBBLESTONE_SLAB.defaultBlockState();
                success=w.setBlock(pos,lower,Masonry.FLAGS);
            }else if(j!=1&&(j==2?s.is(Blocks.OAK_SLAB):s.is(Blocks.COBBLESTONE_SLAB))){
                w.setBlock(pos,task.state(),Masonry.FLAGS);
            }
            if(success){
                u.assignment=f.sim.harvested(t,j);f.changed();
                u.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                w.sendParticles(ParticleTypes.COMPOSTER,pos.getX()+.5,pos.getY()+1.15,pos.getZ()+.5,6,.2,.16,.2,.04);
            }
        }
    }
}
