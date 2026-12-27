package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.Expanse.*;

/** A campaign has a fixed serial number and a fixed roll. A tracked entity is
 * only the local appearance of one member of that roll. Hiding it costs no lives. */
final class Muster {
    final Frontier f;
    final Watch watch;
    final ServerLevel w;
    Muster(Frontier f){this.f=f;watch=f.watch;w=f.world;}
    private static int home(Town t,int post){return Army.townPost(t.id,post);}
    private static int temporary(Town t){return Army.servicePost(t.id);}
    private Town onDuty(Human r){
        var t=f.sim.town(Army.serviceTown(r.slot));
        return t!=null&&t.detached()&&!t.service.lost&&t.service.person.equals(r.getUUID())?t:null;
    }
    boolean released(Human r){return Army.serviceTown(r.slot)>0&&onDuty(r)==null;}
    int lossPost(Human r){
        var t=onDuty(r);
        if(t==null)return released(r)?-1:r.slot;
        t.service.lost=true;
        f.sim.note(t.occupier,-1,4,t,t.name+"应召者阵亡，原岗待补");f.changed();
        return home(t,t.service.post);
    }
    private void summon(Town t){
        if(t.service!=null||!f.sim.controlsHome(t.occupier)||f.sim.contest(t.id)!=null||watch.court.stopped(t))return;
        for(int post=Charter.plan(t).posts.size()-1;post>=0;post--){
            var r=watch.active.get(home(t,post));
            if(r==null||r.house()!=t.occupier||!r.isAlive()||r.isRemoved()||r.getTarget()!=null||
                r.order.job!=GuardOrder.Job.POST||f.field.detached(r.slot))continue;
            var g=f.sim.army.roll.get(r.slot);
            if(g!=null&&(!g.ready()||g.restUntil>0))continue;
            t.service=new Service(post,r.duty(),f.sim.turn+8,r.getUUID(),r.getHealth());
            watch.active.remove(r.slot);r.discard();
            t.writ.completed=t.writ.proposed=1;t.writ.amount=1;
            t.writ.close(f.sim,t,"一人出发，赴王都执勤 8 轮");f.changed();return;
        }
    }
    void levies(){
        for(var t:f.sim.towns){
            if(t.writ!=null&&t.writ.state==Writ.State.MUSTER)summon(t);
            var s=t.service;
            if(s==null||!s.away||s.lost||!f.sim.controlsHome(t.occupier)||watch.active.containsKey(temporary(t))||watch.postBudget<=0)continue;
            for(var city:watch.chart.sites)if(city.key()==f.sim.capital(t.occupier)&&city.type()==Site.CAPITAL){
                var gate=city.waypoint();
                if(!f.near(gate,87)||!Watch.loaded(w,gate,9))break;
                if(city.house()!=0&&!watch.landmarks.status(city).valid())break;
                for(int j=0;j<8;j++){
                    var a=city.districts()?city.waypoint().offset(city.dx(j%3-1,-3-j),0,city.dz(j%3-1,-3-j)):
                            city.at(j%3-1,1,city.approach()-3-j);
                    if(city.house()==0)a=watch.surface(a.getX(),a.getZ());
                    if(a==null||!empty(a)||Watch.nearDragon(w,a,12))continue;
                    if(watch.spawn(t.occupier,s.role,temporary(t),a,a,false,r->{
                        r.setUUID(s.person);r.setHealth(s.health);
                        var g=f.sim.army.roll.get(home(t,s.post));
                        if(g!=null&&g.person.equals(s.person))r.arrows=g.arrows;
                        r.setCustomName(net.minecraft.network.chat.Component.literal(t.name+" · 应召卫士"));
                    }))watch.postBudget--;
                    break;
                }
                break;
            }
        }
    }
    // A detached post must not occupy a second seat in a subsequent siege.
    private static int seat(Town t,int post){
        if(!t.detached()||post<t.service.post)return post;
        return post==t.service.post?-1:post-1;
    }
    private Battle siege(Town t){
        Battle b=f.sim.contest(t.id);
        if(b==null||b.defender!=t.occupier||f.sim.turn<b.arrival||b.remaining(0)==0)return null;
        if(b.posts<0){
            int n=0;
            if(t.made>0)for(var p:Charter.plan(t).posts)if(p.rank()<=t.made)n++;
            b.posts=Math.min(Math.max(0,n-(t.detached()?1:0)),b.local);
            f.changed();
        }
        return b;
    }
    boolean usable(Town t,int i){
        if(f.sim.army.captured.contains(t.id))return false;
        Battle b=siege(t);
        if(b!=null&&b.defender==0&&b.marchId!=0){
            int number=orangeSeat(b,home(t,i));
            return number>=0&&b.alive(1,number);
        }
        i=seat(t,i);
        if(i<0)return false;
        return b==null||i<b.posts&&b.alive(1,i);
    }
    private int orangeSeat(Battle b,int slot){
        var guard=f.sim.army.roll.get(slot);
        if(guard==null||b.people==null)return -1;
        for(int i=0;i<b.posts;i++)if(guard.person.equals(b.people[b.seat(1,i)]))return i;
        return -1;
    }
    private Battle post(Human r){
        if(Army.postTown(r.slot)==0||r.sortie)return null;
        var t=f.sim.town(Army.postTown(r.slot));
        if(t==null||t.occupier!=r.house())return null;
        Battle b=siege(t);
        if(b!=null&&b.defender==0&&b.marchId!=0)return orangeSeat(b,r.slot)>=0?b:null;
        int index=seat(t,r.slot%8);
        return b!=null&&index>=0&&index<b.posts?b:null;
    }
    private int postSeat(Human r){
        var t=f.sim.town(Army.postTown(r.slot));
        var b=f.sim.contest(t.id);
        if(b!=null&&b.defender==0&&b.marchId!=0)return orangeSeat(b,r.slot);
        return seat(t,r.slot%8);
    }
    void restorePost(Human r){
        if(Army.postTown(r.slot)==0)return;
        var t=f.sim.town(Army.postTown(r.slot));
        if(t!=null&&t.service!=null&&!t.detached()&&r.slot==home(t,t.service.post)){
            r.setUUID(t.service.person);r.setHealth(t.service.health);
        }
        Battle b=post(r);if(b==null)return;
        restore(b,r,1,postSeat(r));
    }
    void returned(Human r){
        if(Army.postTown(r.slot)==0)return;
        var t=f.sim.town(Army.postTown(r.slot));
        if(t!=null&&t.service!=null&&!t.detached()&&r.slot==home(t,t.service.post)){
            t.service=null;f.changed();
        }
    }
    private void restore(Battle b,Human r,int side,int who){
        int k=b.seat(side,who);
        if(b.people==null)b.people=new UUID[32];
        if(b.people[k]!=null)r.setUUID(b.people[k]);else b.people[k]=r.getUUID();
        if(b.vitality[k]>0)r.setHealth(Math.min(r.getMaxHealth(),b.vitality[k]));
        f.ledger.setDirty();
    }
    private record Loss(Battle battle,int side,int member){}
    /** The siege may end when the last attacker falls. Identify ALL seats
     * against the same pre-debit roster, including the standing town watch. */
    void recordDeaths(Set<LivingEntity> confirmed){
        if(f.sim.wars.isEmpty())return;
        var losses=new ArrayList<Loss>();
        for(var body:confirmed)if(body instanceof Human r&&r.guard()){
            var loss=identify(r);
            if(loss!=null)losses.add(loss);
        }
        boolean changed=false;
        for(var loss:losses)changed|=f.sim.casualty(loss.battle,loss.side,loss.member);
        if(changed)f.changed();
    }
    private Loss identify(Human r){
        boolean field=r.campaign!=0;
        Battle b=field?f.sim.battle(r.campaign):post(r);
        if(b==null||b.remaining(0)==0)return null;
        int side=field?r.company:1,member=field?r.member:postSeat(r);
        if(side<0||side>1||!b.alive(side,member)||(side==0?b.attacker:b.defender)!=r.house())return null;
        if(field&&r.slot!=b.code(side,member))return null;
        if(side==1&&f.sim.turn<b.arrival)return null;
        UUID expected=b.people==null?null:b.people[b.seat(side,member)];
        if(expected!=null&&!expected.equals(r.getUUID()))return null;
        return new Loss(b,side,member);
    }
    void remember(Human r){
        if(!r.isAlive()||r.isRemoved())return;
        Battle b=r.campaign!=0?f.sim.battle(r.campaign):post(r);
        if(b==null)return;
        int side=r.campaign!=0?r.company:1,member=r.campaign!=0?r.member:postSeat(r);
        if(!b.alive(side,member))return;
        if(b.marchId>0)b.lastWitness=f.sim.turn+1;
        int k=b.seat(side,member);
        if(b.people==null)b.people=new UUID[32];
        if(b.lastAt==null)b.lastAt=new long[32];
        long pos=r.blockPosition().asLong();
        if(b.vitality[k]!=r.getHealth()||b.lastAt[k]!=pos||b.people[k]==null){
            b.people[k]=r.getUUID();b.vitality[k]=r.getHealth();b.lastAt[k]=pos;f.ledger.setDirty();
        }
    }
    void remember(){
        for(var u:watch.active.values()){
            if(!f.sim.wars.isEmpty()&&(u.campaign!=0||Army.postTown(u.slot)>0))remember(u);
            if(Army.serviceTown(u.slot)>0&&u.isAlive()&&!u.isRemoved()){
                var t=onDuty(u);
                if(t==null)continue;
                if(t.service.health!=u.getHealth()){t.service.health=u.getHealth();f.ledger.setDirty();}
                var g=f.sim.army.roll.get(home(t,t.service.post));
                if(g!=null&&g.person.equals(u.getUUID())&&(g.health!=u.getHealth()||g.arrows!=u.arrows)){
                    g.health=u.getHealth();g.arrows=u.arrows;f.ledger.setDirty();
                }
            }
        }
    }
    // A municipal guard loses his post in the very turn the banner
    // changes. A later death of that body cannot deplete its successor.
    boolean ended(Human u){
        if(u.campaign==0){
            if(f.field.stationEnded(u))return true;
            if(f.field.away(u))return false;
            if(Army.postTown(u.slot)==0)return false;
            var town=f.sim.town(Army.postTown(u.slot));
            return town==null||town.occupier!=u.house();
        }
        var b=f.sim.battle(u.campaign);
        if(b==null||!b.alive(u.company,u.member)||(u.company==0?b.attacker:b.defender)!=u.house())return true;
        // A distant observer may still see a former road segment when the column
        // has already passed it. Retire only that appearance, never its roll entry.
        if(!u.route||w.getGameTime()<=u.orderExpiry||u.getTarget()!=null)return false;
        Town t=f.sim.town(b.destination);
        if(t==null)return true;
        double stage=Math.min(1,(f.sim.turn-b.start+f.sim.remainder/(double)PERIOD)/Math.max(1,b.arrival-b.start));
        return Math.hypot(u.getX()-b.x-(t.x-b.x)*stage,u.getZ()-b.z-(t.z-b.z)*stage)>56;
    }
    void recall(){
        for(var it=watch.active.values().iterator();it.hasNext();){
            Human r=it.next();
            r.reviewOpponent();
            if(!r.dismissedPatrol()&&!ended(r))continue;
            if(r.isAlive()){r.setTarget(null);r.discard();}it.remove();
        }
    }
    private boolean empty(BlockPos p){
        return Watch.loaded(w,p,1)&&Watch.clear(w,p)&&
            w.getEntitiesOfClass(LivingEntity.class,new AABB(p).inflate(.12),e->!e.isSpectator()&&e.isAlive()).isEmpty();
    }
    private BlockPos walkway(BlockPos pos,Town t){
        if(!Watch.loaded(w,pos,2))return null;
        if(t.made>0&&Watch.clear(w,pos.atY(t.base+1)))return pos.atY(t.base+1);
        var floor=Frontier.ground(w,pos.getX(),pos.getZ());
        return floor!=null&&Math.abs(floor.getY()-(t.surveyed?t.base:t.y))<=7?floor:null;
    }
    private void place(Battle b,int side,int i,BlockPos start,BlockPos end,boolean gate){
        int slot=b.code(side,i);
        Human old=watch.active.get(slot);
        if(old!=null){
            if(old.campaign!=b.id||!old.isAlive()||old.isRemoved())return;
            if(old.route&&old.getTarget()==null&&old.blockPosition().distSqr(start)>56*56){
                remember(old);old.discard();watch.active.remove(slot);
            }else if(old.route){
                old.start=start;old.end=end;old.arrived=false;old.route=!gate;
                old.orderExpiry=w.getGameTime()+65;
                return;
            }else return;
        }
        if(watch.postBudget<=0||watch.active.size()>=Watch.MAX)return;
        int seat=b.seat(side,i);
        if(b.lastAt!=null&&b.lastAt[seat]!=0){
            var saved=BlockPos.of(b.lastAt[seat]);
            if(start.distSqr(saved)<=16*16&&empty(saved))start=saved;
        }
        if(!empty(start))return;
        int owner=side==0?b.attacker:b.defender;
        if(watch.spawn(owner,i==0?0:1+(i-1)%2,slot,start,end,true,r->{
            r.campaign=b.id;r.company=side;r.member=i;r.route=!gate;r.orderExpiry=w.getGameTime()+65;
            restore(b,r,side,i);
            if(side==0&&b.marchId>0){
                var e=f.sim.army.mission(b.marchId);
                if(e!=null)r.arrows=e.members.get(i).arrows;
            }
        })){
            watch.postBudget--;
            if(gate&&side==0&&i>=b.columns(0)&&!b.reserveCalled){
                b.reserveCalled=true;
                f.sim.note(b.attacker,b.defender,3,f.sim.town(b.destination),f.sim.banner(owner)+"从出征名册调后队补位");
            }
            f.changed();
        }
    }
    void deploy(Battle b){
        Town t=f.sim.town(b.destination);
        if(t==null||t.occupier!=b.defender||t.blockedCamp()||!watch.wildEnabled()||b.remaining(0)==0||
           !f.sim.foes(b.attacker,b.defender)||f.sim.battle(b.id)!=b)return;
        boolean gate=f.sim.turn>=b.arrival;
        if(gate)siege(t);
        double part=Math.min(1,(f.sim.turn-b.start+f.sim.remainder/(double)PERIOD)/Math.max(1,b.arrival-b.start));
        int x=(int)Math.round(b.x+(t.x-b.x)*part),z=(int)Math.round(b.z+(t.z-b.z)*part);
        if(!f.sim.continent&&Math.max(Math.abs(x),Math.abs(z))<520)return;
        BlockPos origin=gate&&t.made>=1?Charter.base(t).at(0,1,t.made>=5?25:16):Frontier.ground(w,x,z);
        if(origin==null||!f.near(origin,85)||!Watch.loaded(w,origin,23)||Watch.nearDragon(w,origin,27))return;
        if(!gate){
            double distance=Math.max(1,Math.hypot(t.x-x,t.z-z));
            int vx=(int)Math.round((t.x-x)*10/distance),vz=(int)Math.round((t.z-z)*10/distance);
            int mask=b.line(0,false);
            for(int i=0;i<3;i++)if((mask&(1<<i))!=0){
                int off=(i-1)*3,px=x+off*vz/10,pz=z-off*vx/10;
                var a=Frontier.ground(w,px,pz);var end=Frontier.ground(w,px+vx,pz+vz);
                if(a!=null&&end!=null)place(b,0,i,a,end,false);
            }
            return;
        }
        Site anchor=new Site(t.builder,0,origin.getX(),origin.getY(),origin.getZ(),t.azimuth);
        for(int side=0;side<2;side++){
            // Orange's attacking bodies remain attached to their home posts
            // and order IDs. Never project a second attacker at a siege slot.
            if(side==0&&b.attacker==0&&b.marchId>0)continue;
            int mask=b.line(side,true),direction=side==0?1:-1;
            for(int m=mask;m!=0;m&=m-1){
                int i=Integer.numberOfTrailingZeros(m);
                var already=watch.active.get(b.code(side,i));
                if(already!=null&&!already.route)continue;
                if(already==null&&(watch.postBudget<=0||watch.active.size()>=Watch.MAX))continue;
                for(int n=0;n<12;n++){
                    int lane=((i+n)%3-1)*(n<3?2:1),depth=5+(i+n)%6;
                    var a=walkway(anchor.at(lane,0,depth*direction),t);
                    var end=walkway(anchor.at(0,0,-5*direction),t);
                    if(a==null||end==null||Math.abs(a.getY()-end.getY())>6||already==null&&!empty(a))continue;
                    if(side==0){
                        var flag=f.sieges.at(Justice.FRONTIER+t.id);
                        if(flag!=null)end=flag;
                    }
                    place(b,side,i,a,end,true);break;
                }
            }
        }
    }
}
