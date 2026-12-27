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
    private final Map<Integer,Human> gang=new HashMap<>();
    private final Map<Integer,Integer> retire=new HashMap<>();
    private int idleTime;
    private final Frontier f;
    private final ServerLevel w;
    private int now;
    static final int BUDGET=12;
    // Two builders, three local trades, three migrants and two distant couriers.
    private static final int FIRST_REP=5;
    private static int gangKey(int project,int index){return project*10+index;}
    private static final int[] DELEGATES={Human.PORTER,Human.CARPENTER,Human.FARMHAND};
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
                var u=Human.create(w);if(u==null)return;
                u.hire(0,Human.PORTER,0,from);u.work(to,"携带行李离乡",false);
                u.setCustomName(net.minecraft.network.chat.Component.translatable("dragonkingdoms.frontier.emigrant",
                    net.minecraft.network.chat.Component.translatable("dragonkingdoms.atlas.realm."+f.sim.original(0))));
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
    private Human at(Town t,int index,int job,BlockPos desire,boolean fixed){
        return at(t,index,job,desire,fixed,null);
    }
    /** A round trip owns exactly two slots. Never treat a delivered or killed
     * traveller as a missing generic worker. */
    private Human at(Town t,int index,int job,BlockPos desire,boolean fixed,Journey mission){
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
            var person=Human.create(w);
            if(person==null)return null;
            person.hire(t.occupier,job,t.id,spot);
            if(seat>=0)restore(t,seat,person);
            else if(mission==null&&index<FIRST_REP)Life.recall(f.watch,person,"job/"+t.id+"/"+index);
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
    private static int guardKey(Town t,int i){return Army.escortPost(t.id,i);}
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
            Human p=entry.getValue();
            if(p.carriage!=0){
                var lane=f.sim.convoys.route(Convoys.Lane.origin(p.carriage));
                if(lane!=null&&lane.moving()&&lane.id()==p.carriage&&p.house()==lane.sender(f.sim))continue;
            }else if(p.journey!=0){
                var j=f.sim.journey(p.journey);
                if(j!=null&&j.alive(p.traveller))continue;
            }else{
                int seat=entry.getKey()-gangKey(p.project,FIRST_REP);
                if(seat<0||seat>=3)continue;
                var t=f.sim.town(p.project);
                if(t!=null&&(p.role()==Human.SCOUT?t.stage<0:t.matches(seat,p.getUUID())))continue;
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
    void casualty(Human p){
        var lot=p.assignment;
        if(lot!=null&&lot.pending()&&lot.cargo!=null&&p.getUUID().equals(lot.carrier)){
            for(int i:Warehouse.BAYS)if(lot.cargo[i]>0)Block.popResource(w,p.blockPosition(),
                new net.minecraft.world.item.ItemStack(Granary.item(i),lot.cargo[i]));
            lot.state=LocalLoad.State.LOST;p.assignment=null;f.changed();
        }
        if(p.carriage!=0){
            if(f.sim.convoys.lost(Convoys.Lane.origin(p.carriage),p.carriage))f.changed();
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
    boolean recover(net.minecraft.server.level.ServerPlayer p,Human u){
        var j=f.sim.journey(u.journey);
        if(j==null||!j.alive(u.traveller)||j.claimUntil<=0||j.salvaged!=0||!p.isShiftKeyDown()||
           !p.getMainHandItem().isEmpty()||p.isSpectator()||p.level()!=w||u.level()!=w||!u.isAlive()||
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
        int role=(t.made==4||t.made==5)?Human.MINER:Human.CARPENTER;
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
                BlockPos pos=BlockPos.containing(target.getX()+Math.round(2.3*Math.cos(a)),t.base+1,target.getZ()+Math.round(2.3*Math.sin(a)));
                if(Watch.loaded(w,pos,1)&&Watch.clear(w,pos)){aim=pos;break;}
            }
            hand.work(aim,t.name+" · "+WORK[t.made+1]+" "+t.stepPct+"%",!wait);
        }
    }
    private BlockPos roadGround(int x,int z){
        var p=Frontier.ground(w,x,z);
        if(p!=null)return p;
        for(int d=1;d<=8;d++){
            int dx=(int)Math.round(Math.cos(d*2.4)*(d/2.0+1));
            int dz=(int)Math.round(Math.sin(d*2.4)*(d/2.0+1));
            p=Frontier.ground(w,x+dx,z+dz);
            if(p!=null)return p;
        }
        return null;
    }
    void road(Town t){
        if(t.stage>0||t.frozen||t.fallen()||!f.sim.active(t.occupier)||t.occupier==0&&f.sim.rebelling())return;
        float speed=(f.sim.turn-t.turns+f.sim.remainder/(float)PERIOD)/Math.max(1,t.due-t.turns);
        speed=Math.min(1,Math.max(0,speed));
        int x=Math.round(t.ax+(t.x-t.ax)*speed),z=Math.round(t.az+(t.z-t.az)*speed);
        var p=roadGround(x,z);
        if(p==null||!f.near(p,85)||f.watch.court.response.unsafe(p))return;
        int count=t.stage==0?3:1;
        Human[] party=new Human[count];
        for(int j=0;j<count;j++){
            var civilian=at(t,FIRST_REP+j,t.stage<0?Human.SCOUT:DELEGATES[j],p,false);
            if(civilian==null)continue;
            party[j]=civilian;
            double length=Math.max(1,Math.hypot(t.x-x,t.z-z));
            int vx=(int)(10*(t.x-x)/length),vz=(int)(10*(t.z-z)/length);
            var toward=Frontier.ground(w,x+vx+(j==1?2:0),z+vz+(j==2?2:0));
            civilian.work(toward==null?p:toward,(t.stage<0?"勘察 ":"押运物资至 ")+t.name,false);
        }
        if(t.stage==0)escort(t,p,party);
    }
    private void escort(Town town,BlockPos origin,Human[] party){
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
        return roadGround(x,z);
    }
    void mail(Convoys.Lane l){
        if(!l.moving())return;
        int x=l.position(f.sim.turn,f.sim.remainder,true),z=l.position(f.sim.turn,f.sim.remainder,false);
        int key=-2-l.from,issuer=l.sender(f.sim);
        var actor=gang.get(key);
        if(actor!=null&&(actor.carriage!=l.id()||actor.house()!=issuer||actor.distanceToSqr(x,actor.getY(),z)>48*48)){
            actor.discard();gang.remove(key);actor=null;
        }
        if(actor==null&&gang.size()>=BUDGET)return;
        var feet=alongRoad(x,z);
        if(feet==null||!f.near(feet,actor==null?82:100)||!Watch.loaded(w,feet,10)||f.watch.court.response.unsafe(feet))return;
        if(actor==null){
            if(Watch.nearDragon(w,feet,19)||!w.getEntitiesOfClass(LivingEntity.class,new AABB(feet).inflate(.15)).isEmpty())return;
            actor=Human.create(w);
            if(actor==null)return;
            actor.hire(issuer,Human.PORTER,0,feet);
            actor.setUUID(new UUID(0x6361726176616E31L,l.id()));
            actor.carriage=l.id();actor.setHealth(l.health);
            actor.setCustomName(net.minecraft.network.chat.Component.literal(f.sim.banner(issuer)+" · 商盟信使"));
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
        BlockPos a=roadGround(x,z);
        if(a==null||!f.near(a,85)||Math.max(Math.abs(x),Math.abs(z))<610)return;
        boolean back=mission.back(f.sim.turn);
        int tx=back?mission.fromX:mission.toX,tz=back?mission.fromZ:mission.toZ;
        var role=mission.role==4?Human.PORTER:mission.role==2?Human.LOGGER:mission.role==3?Human.MINER:Human.FARMHAND;
        double d=Math.max(1,Math.hypot(tx-x,tz-z));
        var ahead=Frontier.ground(w,x+(int)(10*(tx-x)/d),z+(int)(10*(tz-z)/d));
        for(int i=0;i<2;i++){
            var courier=at(t,8+i,i==0?Human.SCOUT:role,a,false,mission);
            if(courier==null)continue;
            if(i==1&&role!=Human.PORTER)courier.equip(back&&mission.carrying()>0);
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
        var bay=lot.cargo==null?null:Provision.border(f,t);
        if(lot.cargo!=null&&bay==null)return;
        BlockPos handoff=base.at(0,1,4),store=bay==null?base.at(lot.job==1?-3:3,1,0):bay.pos();
        BlockPos target=transfer?handoff:store;
        // The inner corners of the market stalls are fenced. A new crew
        // approaches the handoff from the open road, not from inside a stall.
        var u=at(t,lot.job+1,type,transfer?base.at(0,1,8):handoff,true);
        if(u==null||u.hiding()||!Watch.loaded(w,target,1)||f.watch.court.response.unsafe(target))return;
        if(lot.cargo!=null&&lot.replant!=0){
            if(Fields.plant(f,u,BlockPos.of(lot.replant),lot.cargo))lot.planted++;
            lot.replant=0;f.changed();
            if(lot.aboard()==0){lot.state=LocalLoad.State.RECEIVED;t.hauls++;u.assignment=null;}
            return;
        }
        boolean waiting=lot.state==LocalLoad.State.FULL;
        u.equip(!transfer&&!waiting);
        if(!transfer&&lot.cargo!=null){
            for(int i:Warehouse.BAYS)if(lot.cargo[i]>0){
                u.setItemSlot(EquipmentSlot.MAINHAND,new net.minecraft.world.item.ItemStack(Granary.item(i)));
                u.setDropChance(EquipmentSlot.MAINHAND,0);break;
            }
        }
        u.work(target,t.name+(transfer?" · 到场交接":waiting?" · 仓满暂存":" · 运回仓库"),false);
        // Hiring a replacement is not a receipt. Return on the assigned job
        // before acknowledging it, even if the worker spawned near the target.
        if(u.assignment!=lot){
            u.assignment=lot;
            if(lot.cargo!=null){lot.carrier=u.getUUID();f.changed();}
            return;
        }
        if(transfer){
            if(target.distToCenterSqr(u.position())<6&&Watch.clear(w,target)&&f.sim.handover(t,lot,u.house())){
                f.changed();u.equip(true);
            }
        }else if(Provision.arrived(w,u,target)){
            int previous=lot.signed;
            if(f.sim.deposit(t,lot,u.house(),bay==null?null:bay.bay())){
                w.sendParticles(ParticleTypes.HAPPY_VILLAGER,u.getX(),u.getY()+1.6,u.getZ(),3,.22,.22,.22,.01);
                u.assignment=null;u.equip(false);f.changed();
            }else if((!waiting||previous!=lot.signed)&&lot.state==LocalLoad.State.FULL){
                u.equip(false);f.changed();
            }
        }
    }
    private final Map<Integer,BlockPos> assigned=new HashMap<>();
    private final Map<Integer,Long> since=new HashMap<>();
    private final Map<Long,Long> skip=new HashMap<>();
    private BlockPos resource(Town t,Site base,Charter plan,int job){
        var tasks=job==2?plan.logs:plan.quarry;
        for(var task:tasks){
            var p=base.at(task.x(),task.y(),task.z());
            if(!Watch.loaded(w,p,1)||w.getBlockState(p)!=task.state()||skip.getOrDefault(p.asLong(),0L)>w.getGameTime()||
               t.held(p.getX()-t.x,p.getZ()-t.z)||f.ledger.claims.at(w,p))continue;
            return p;
        }
        return null;
    }
    private boolean cut(Town t,Site base,Charter plan,int job,BlockPos pos,Human u,int[] goods){
        if(t.held(pos.getX()-t.x,pos.getZ()-t.z)||f.ledger.claims.at(w,pos))return false;
        var fields=f.ledger.harvest.fields;
        if(job==1){
            var bed=fields.get(pos);
            return bed!=null&&fields.harvest(f,bed,u,goods);
        }
        var tasks=job==2?plan.logs:plan.quarry;
        var state=w.getBlockState(pos);
        if(tasks.stream().noneMatch(task->state==task.state()&&base.at(task.x(),task.y(),task.z()).equals(pos))||
           !net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(w,u)||!state.canEntityDestroy(w,pos,u)||
           !net.minecraftforge.event.ForgeEventFactory.onEntityDestroyBlock(u,pos,state))return false;
        var drops=Block.getDrops(state,w,pos,null,u,u.getMainHandItem());
        int site=Justice.FRONTIER+t.id;
        int yield=drops.stream().filter(drop->!drop.hasTag()).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
        if(yield>Harvest.room(f,site,job)||drops.isEmpty()||w.getBlockState(pos)!=state||!w.setBlock(pos,Blocks.AIR.defaultBlockState(),3))return false;
        for(var drop:drops){
            if(drop.hasTag()||drop.getCount()>64-goods[job])Block.popResource(w,pos,drop);
            else goods[job]+=drop.getCount();
        }
        Harvest.produced(f,site,job,goods[job]);
        u.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        w.levelEvent(2001,pos,Block.getId(state));return goods[job]>0;
    }
    boolean carrying(Town t){
        for(var lot:t.loads)if(lot.pending()){
            var actor=gang.get(gangKey(t.id,lot.job+1));
            if(actor!=null&&actor.isAlive()&&!actor.isRemoved()&&actor.assignment==lot)return true;
        }
        return false;
    }
    void collect(Town t,Charter plan){
        if(w.isNight()||!f.sim.canCollect(t))return;
        Site base=Charter.base(t);
        var fields=f.ledger.harvest.fields;
        fields.charter(f,t);
        for(int j=1;j<=(t.made>=3?3:1);j++){
            int type=j==1?Human.FARMHAND:j==2?Human.LOGGER:Human.MINER;
            var lot=t.loads[j-1];
            if(lot.pending()){carry(t,base,lot,type);continue;}
            int site=Justice.FRONTIER+t.id;
            if(!Harvest.mayProduce(f,site)||j>1&&Harvest.room(f,site,j)<1||Provision.border(f,t)==null)continue;
            int seat=gangKey(t.id,j+1);
            var u=at(t,j+1,type,base.at(j==1?-2:j==2?4:13,1,j==3?18:8),true);
            if(u==null||u.hiding())continue;
            var pos=assigned.get(seat);
            if(pos==null){
                if(j==1){
                    var target=fields.assign(f,Justice.FRONTIER+t.id,j,u);
                    pos=target==null?null:target.at;
                }else pos=resource(t,base,plan,j);
                if(pos==null){u.work(base.at(0,1,4),j==1?"等待成熟":"料场已空",false);continue;}
                assigned.put(seat,pos);since.put(seat,w.getGameTime());
            }
            if(!Watch.loaded(w,pos,1)||f.watch.court.response.unsafe(pos)||w.getGameTime()-since.get(seat)>300){
                assigned.remove(seat);skip.put(pos.asLong(),w.getGameTime()+160);continue;
            }
            u.equip(false);
            var aim=j==1?pos:pos.atY(t.base+1);
            u.work(aim,t.name+(j==1?" · 收割":j==2?" · 采木":" · 采石"),false);
            if(pos.distToCenterSqr(u.getEyePosition())>7||!Granary.visible(w,u,pos))continue;
            int[] goods=new int[Warehouse.GOODS];
            if(cut(t,base,plan,j,pos,u,goods)){
                u.assignment=f.sim.load(t,j,goods,u.getUUID(),j==1?pos.asLong():0);
                f.changed();
            }else{
                var bed=fields.get(pos);if(bed!=null)fields.release(bed,w.getGameTime()+160);
                skip.put(pos.asLong(),w.getGameTime()+160);
            }
            assigned.remove(seat);
        }
    }
}
