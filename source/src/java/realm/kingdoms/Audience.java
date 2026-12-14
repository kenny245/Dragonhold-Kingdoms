package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/** A courtier appears only at their current seat, on loaded ground. They have
 * no villager bed, trade, worker slot or garrison post to replace on departure. */
final class Audience {
    private final Frontier f;
    private final Map<Integer,Pioneer> present=new HashMap<>();

    Audience(Frontier f){this.f=f;}

    void remember(){
        for(var u:present.values()){
            var n=f.sim.realms[u.house()].peers.find(u.peer);
            if(n!=null&&u.isAlive()&&!u.isRemoved()&&u.getHealth()!=n.health){
                n.health=u.getHealth();
                f.ledger.setDirty();
            }
        }
    }
    boolean current(Pioneer u){return present.get(u.peer)==u;}
    void aided(Pioneer u){
        if(!current(u))return;
        var n=f.sim.realms[u.house()].peers.find(u.peer);
        if(n!=null){n.remember(f.sim.turn,Peerage.Deed.AID,0);f.changed();}
    }
    void deaths(Set<LivingEntity> confirmed){
        for(var e:confirmed)if(e instanceof Pioneer u&&current(u)){
            present.remove(u.peer);
            var n=f.sim.realms[u.house()].peers.find(u.peer);
            if(n!=null&&f.sim.died(n))f.changed();
        }
    }
    void speak(ServerPlayer viewer,Pioneer u){
        if(!current(u)||!u.isAlive())return;
        var n=f.sim.realms[u.house()].peers.find(u.peer);
        if(n==null)return;
        f.watch.court.chat(viewer,Crown.of(n.house()).name()+" · "+f.sim.office(n)+" "+n.name()+
            "。"+Crown.of(n.house()).motto()+"  "+n.recall()+"。J → Tab → 4 查王廷。");
    }
    void pulse(){
        for(var it=present.values().iterator();it.hasNext();){
            var u=it.next();
            var n=f.sim.realms[u.house()].peers.find(u.peer);
            var t=f.sim.fief(u.peer);
            if(u.isRemoved()||!u.isAlive()||n==null||u.project!=(t==null?0:t.id)||
                    (u.role()==Pioneer.KING)!=(f.sim.realms[u.house()].peers.ruler==u.peer)||
                    !f.near(u.blockPosition(),104)){
                if(u.isAlive())u.discard();
                it.remove();
            }
        }
        for(var site:f.watch.chart.sites){
            int h=site.house();
            if(h>=8||site.type()!=Site.CAPITAL)continue;
            if(!f.near(site.at(0,0,0),112)||h!=0&&!f.watch.landmarks.status(site).valid())continue;
            int i=0;
            for(var n:f.sim.realms[h].peers.members)if(f.sim.fief(n.id)==null){
                // The public Northwind starter has open terrain at the royal seat.
                var p=site.at((i%3-1)*3,1,(h==0?0:site.approach()-9)+i/3*3);
                invite(n,0,p,h==0);i++;
            }
        }
        for(var t:f.sim.towns)if(t.lord!=0&&t.made>0&&t.surveyed){
            var gate=Charter.base(t).at(0,1,7);
            if(f.near(gate,82))invite(f.sim.realms[t.occupier].peers.find(t.lord),t.id,gate,false);
        }
    }
    private void invite(Peerage.Noble n,int town,BlockPos seat,boolean surface){
        var u=present.get(n.id);
        if(u!=null){
            u.work(surface?u.blockPosition():seat,"接见来客",false);
            return;
        }
        if(present.size()>=8||!Watch.loaded(f.world,seat,8)||Watch.nearDragon(f.world,seat,18)||
           f.watch.court.response.unsafe(seat))return;
        for(int i=0;i<24;i++){
            int dx=(int)Math.round(Math.cos(i*2.4)*i/5),dz=(int)Math.round(Math.sin(i*2.4)*i/5);
            var p=surface?f.watch.surface(seat.getX()+dx,seat.getZ()+dz):seat.offset(dx,0,dz);
            if(p==null||!Watch.clear(f.world,p)||!f.world.getEntitiesOfClass(LivingEntity.class,new AABB(p).inflate(.1)).isEmpty())continue;
            u=Kingdoms.PIONEER.get().create(f.world);
            if(u==null)return;
            boolean king=f.sim.realms[n.house()].peers.ruler==n.id;
            u.hire(n.house(),king?Pioneer.KING:Pioneer.NOBLE,town,p);
            u.peer=n.id;u.setUUID(n.identity());u.setHealth(n.health);
            u.setCustomName(new TextComponent((king?"§6":"§e")+Expanse.flag(n.house())+" · "+f.sim.office(n)+" "+n.name()));
            u.setCustomNameVisible(true);
            u.work(p,"接见来客",false);
            if(f.world.addFreshEntity(u))present.put(n.id,u);
            return;
        }
    }
}
