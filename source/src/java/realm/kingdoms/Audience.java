package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** A courtier appears only at their current seat, on loaded ground. They have
 * no villager bed, trade, worker slot or garrison post to replace on departure. */
final class Audience {
    private final Frontier f;
    private final Map<Integer,Human> present=new HashMap<>();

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
    boolean current(Human u){return present.get(u.peer)==u;}
    void aided(Human u){
        if(!current(u))return;
        var n=f.sim.realms[u.house()].peers.find(u.peer);
        if(n!=null){n.remember(f.sim,Peerage.Deed.AID,0,Peerage.Source.PERSONAL);f.changed();}
    }
    boolean donate(ServerPlayer p,Human u){
        if(!current(u)||!f.allowed(p)||!Court.actual(p)||!p.isShiftKeyDown()||!u.isAlive()||
            p.distanceToSqr(u)>36||!p.hasLineOfSight(u)||u.house()!=0)return false;
        var t=f.sim.town(u.project);var wheat=p.getMainHandItem();
        if(t==null||t.lord!=u.peer||!wheat.is(Items.WHEAT)&&!wheat.is(Items.BREAD)||wheat.hasTag())return false;
        var bay=Provision.border(f,t);
        if(bay==null){f.watch.court.chat(p,"「公仓尚未核实，劳您先保管这批物资。」");return true;}
        int kind=wheat.is(Items.WHEAT)?Warehouse.WHEAT:Warehouse.BREAD;
        int reserve=t.provision();
        boolean request=t.writ!=null&&t.writ.state==Writ.State.PETITION&&t.writ.action==Decree.Action.DEMAND;
        boolean need=request||Petition.current(f.sim,t)!=Petition.NONE;
        if(request)reserve+=t.writ.amount;
        int requested=Math.max(0,reserve-t.local.grain);
        if(kind==Warehouse.WHEAT)requested=Math.max(0,requested*3-bay.count(kind));
        int units=bay.store().put(t.local,bay.bay(),kind,Math.min(wheat.getCount(),requested),"亲赈 "+p.getScoreboardName());
        if(units<=0){f.watch.court.chat(p,"「谢陛下美意！城里口粮眼下够吃，小麦您先收着吧。」");return true;}
        wheat.shrink(units);t.seal++;
        if(kind==Warehouse.BREAD)t.grainDebt=Math.max(0,t.grainDebt-units/5);
        if(need&&t.local.grain>=reserve){
            aided(u);t.order=Math.min(100,t.order+6);
        }
        Petition.helped(f.sim,t);
        String text=t.name+"亲赈，交付"+Warehouse.LABEL[kind]+" "+units+"，现存口粮 "+t.local.grain;
        f.sim.note(0,-1,2,t,text);f.watch.court.chat(p,text);f.changed();return true;
    }
    void deaths(Set<LivingEntity> confirmed){
        var lost=new ArrayList<Peerage.Noble>();
        for(var e:confirmed)if(e instanceof Human u&&u.crew()&&current(u)){
            present.remove(u.peer);
            var n=f.sim.realms[u.house()].peers.find(u.peer);
            if(n!=null)lost.add(n);
        }
        if(!lost.isEmpty()&&Succession.deaths(f.sim,lost))f.changed();
    }
    void speak(ServerPlayer viewer,Human u){
        if(!current(u)||!u.isAlive())return;
        var n=f.sim.realms[u.house()].peers.find(u.peer);
        if(n==null)return;
        String memo=n.memories.isEmpty()?"":"（"+n.recall()+"）";
        f.watch.court.chat(viewer,Crown.of(f.sim.original(n.house())).name()+"王廷 · "+f.sim.office(n)+" "+n.name()+
            "：「"+Crown.of(f.sim.original(n.house())).motto()+"」"+memo);
        var t=f.sim.fief(n.id);
        if(t!=null&&t.occupier==0&&f.allowed(viewer)){
            var plea=Petition.current(f.sim,t);
            String extra=plea==Petition.NONE
                ? "城里眼下存粮 "+t.local.grain+"（保底 "+t.provision()+"），一切安稳。"
                : "眼下"+plea.text+"，正盼陛下定夺！";
            f.watch.court.chat(viewer,t.name+" · "+extra+"（按住 Shift 拿小麦右键可直接送粮）");
        }
    }
    void pulse(){
        for(var it=present.values().iterator();it.hasNext();){
            var u=it.next();
            var n=f.sim.realms[u.house()].peers.find(u.peer);
            var t=f.sim.fief(u.peer);
            if(u.isRemoved()||!u.isAlive()||n==null||u.project==0&&!f.sim.controlsHome(u.house())||u.project!=(t==null?f.sim.realms[u.house()].exile:t.id)||
                    (u.role()==Human.KING)!=(f.sim.realms[u.house()].peers.ruler==u.peer)||
                    !f.near(u.blockPosition(),104)){
                if(u.isAlive())u.discard();
                it.remove();
            }
        }
        for(var site:f.watch.chart.sites){
            int h=f.sim.original(site.house());
            if(h>=8||site.type()!=Site.CAPITAL)continue;
            if(!f.sim.controlsHome(h)){
                var seat=f.sim.town(f.sim.realms[h].exile);
                if(seat!=null&&seat.occupier==h&&seat.made>0&&seat.surveyed){
                    var gate=Charter.base(seat).at(0,1,7);
                    if(f.near(gate,82))for(var n:f.sim.realms[h].peers.members)
                        if(f.sim.fief(n.id)==null)invite(n,seat.id,gate,false);
                }
                continue;
            }
            var court=site.districts()?CityPlan.of(site).first("court").feet(site):site.at(0,0,0);
            if(!f.near(court,112)||site.house()!=0&&!f.watch.landmarks.status(site).valid())continue;
            int i=0;
            for(var n:f.sim.realms[h].peers.members)if(f.sim.fief(n.id)==null){
                // The public Northwind starter has open terrain at the royal seat.
                var p=site.districts()?court.offset(site.dx((i%3-1)*3,i/3*3),0,site.dz((i%3-1)*3,i/3*3)):
                    site.at((i%3-1)*3,1,(site.house()==0?0:site.approach()-9)+i/3*3);
                invite(n,0,p,site.house()==0);i++;
            }
        }
        for(var t:f.sim.towns)if(t.lord!=0&&t.made>0&&t.surveyed){
            var gate=Charter.base(t).at(0,1,7);
            if(f.near(gate,82))invite(f.sim.realms[t.occupier].peers.find(t.lord),t.id,gate,false);
        }
    }
    private void invite(Peerage.Noble n,int town,BlockPos seat,boolean surface){
        var u=present.get(n.id);
        boolean king=f.sim.realms[n.house()].peers.ruler==n.id;
        // Reserve distant labels for office holders. A crowded doorway
        // should still let the player read the name of the sovereign.
        boolean officer=king||town!=0||f.sim.realms[n.house()].peers.line.regent==n.id;
        String title=(king?"§6":"§e")+f.sim.banner(n.house())+" · "+f.sim.office(n)+" "+n.name();
        if(u!=null){
            if(!u.getName().getString().equals(title))u.setCustomName(Component.literal(title));
            u.setCustomNameVisible(officer||f.near(u.blockPosition(),5));
            u.work(surface?u.blockPosition():seat,"接见来客",false);
            return;
        }
        if(present.size()>=8||!Watch.loaded(f.world,seat,8)||Watch.nearDragon(f.world,seat,18)||
           f.watch.court.response.unsafe(seat))return;
        for(int i=0;i<24;i++){
            int dx=(int)Math.round(Math.cos(i*2.4)*i/5),dz=(int)Math.round(Math.sin(i*2.4)*i/5);
            var p=surface?f.watch.surface(seat.getX()+dx,seat.getZ()+dz):seat.offset(dx,0,dz);
            if(p==null||!Watch.clear(f.world,p)||!f.world.getEntitiesOfClass(LivingEntity.class,new AABB(p).inflate(.1)).isEmpty())continue;
            u=Human.create(f.world);
            if(u==null)return;
            u.hire(n.house(),king?Human.KING:Human.NOBLE,town,p);
            u.peer=n.id;u.setUUID(n.identity());u.setHealth(n.health);
            u.setCustomName(Component.literal(title));
            u.setCustomNameVisible(officer||f.near(p,5));
            u.work(p,"接见来客",false);
            if(f.world.addFreshEntity(u))present.put(n.id,u);
            return;
        }
    }
}
