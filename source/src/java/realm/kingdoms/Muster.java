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
    private Battle siege(Town t){
        Battle b=f.sim.contest(t.id);
        if(b==null||b.defender!=t.occupier||f.sim.turn<b.arrival||b.remaining(0)==0)return null;
        if(b.posts<0){
            int n=0;
            if(t.made>0)for(var p:Charter.plan(t).posts)if(p.rank()<=t.made)n++;
            b.posts=Math.min(n,b.local);
            f.changed();
        }
        return b;
    }
    boolean usable(Town t,int i){
        Battle b=siege(t);
        return b==null||i<b.posts&&b.alive(1,i);
    }
    private Battle post(Retainer r){
        if(r.slot<2000||r.slot>=2500||r.sortie)return null;
        var t=f.sim.town((r.slot-2000)/8);
        if(t==null||t.occupier!=r.house())return null;
        Battle b=siege(t);
        return b!=null&&(r.slot-2000)%8<b.posts?b:null;
    }
    void restorePost(Retainer r){
        Battle b=post(r);if(b==null)return;
        restore(b,r,1,(r.slot-2000)%8);
    }
    private void restore(Battle b,Retainer r,int side,int who){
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
        for(var body:confirmed)if(body instanceof Retainer r){
            var loss=identify(r);
            if(loss!=null)losses.add(loss);
        }
        boolean changed=false;
        for(var loss:losses)changed|=f.sim.casualty(loss.battle,loss.side,loss.member);
        if(changed)f.changed();
    }
    private Loss identify(Retainer r){
        boolean field=r.campaign!=0;
        Battle b=field?f.sim.battle(r.campaign):post(r);
        if(b==null||b.remaining(0)==0)return null;
        int side=field?r.company:1,member=field?r.member:(r.slot-2000)%8;
        if(side<0||side>1||!b.alive(side,member)||(side==0?b.attacker:b.defender)!=r.house())return null;
        if(field&&r.slot!=b.code(side,member))return null;
        if(side==1&&f.sim.turn<b.arrival)return null;
        UUID expected=b.people==null?null:b.people[b.seat(side,member)];
        if(expected!=null&&!expected.equals(r.getUUID()))return null;
        return new Loss(b,side,member);
    }
    void remember(Retainer r){
        if(!r.isAlive()||r.isRemoved())return;
        Battle b=r.campaign!=0?f.sim.battle(r.campaign):post(r);
        if(b==null)return;
        int side=r.campaign!=0?r.company:1,member=r.campaign!=0?r.member:(r.slot-2000)%8;
        if(!b.alive(side,member))return;
        int k=b.seat(side,member);
        if(b.people==null)b.people=new UUID[32];
        if(b.lastAt==null)b.lastAt=new long[32];
        long pos=r.blockPosition().asLong();
        if(b.vitality[k]!=r.getHealth()||b.lastAt[k]!=pos||b.people[k]==null){
            b.people[k]=r.getUUID();b.vitality[k]=r.getHealth();b.lastAt[k]=pos;f.ledger.setDirty();
        }
    }
    void remember(){
        if(f.sim.wars.isEmpty())return;
        for(var u:watch.active.values())if(u.campaign!=0||u.slot>=2000&&u.slot<2500)remember(u);
    }
    boolean ended(Retainer u){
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
            Retainer r=it.next();
            if(r.campaign==0||!ended(r))continue;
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
        Retainer old=watch.active.get(slot);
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
        })){
            watch.postBudget--;
            if(gate&&side==0&&i>=b.columns(0)&&!b.reserveCalled){
                b.reserveCalled=true;
                f.sim.note(b.attacker,b.defender,3,f.sim.town(b.destination),Expanse.flag(owner)+"从出征名册调后队补位");
            }
            f.changed();
        }
    }
    void deploy(Battle b){
        Town t=f.sim.town(b.destination);
        if(t==null||t.occupier!=b.defender||t.blockedCamp()||!watch.wildEnabled()||b.remaining(0)==0)return;
        boolean gate=f.sim.turn>=b.arrival;
        if(gate)siege(t);
        double part=Math.min(1,(f.sim.turn-b.start+f.sim.remainder/(double)PERIOD)/Math.max(1,b.arrival-b.start));
        int x=(int)Math.round(b.x+(t.x-b.x)*part),z=(int)Math.round(b.z+(t.z-b.z)*part);
        if(Math.max(Math.abs(x),Math.abs(z))<520)return;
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
                    place(b,side,i,a,end,true);break;
                }
            }
        }
    }
}
