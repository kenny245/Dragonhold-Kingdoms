package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.*;

/** Transient, per-settlement state. Evidence comes from a live military sample or
 * an actual hit in this settlement, never from a declaration of war alone. */
final class WarAlarm {
    private static final int CALM=120;
    private final Frontier f;
    private final Map<Integer,Alert> live=new HashMap<>();
    private final Map<Integer,LivingDamageEvent> combat=new HashMap<>();
    static final class Alert {
        final int site,defender;
        BlockPos flag,gate;
        long until;
        Alert(int key,int nation,BlockPos center,BlockPos entry){
            site=key;defender=nation;flag=center.immutable();gate=entry.immutable();
        }
    }
    WarAlarm(Frontier frontier){f=frontier;}
    static void bind(IEventBus bus){
        bus.addListener(EventPriority.LOWEST,false,LivingDamageEvent.class,WarAlarm::struck);
    }
    static boolean closed(Watch w,int key){return w!=null&&w.frontier!=null&&w.frontier.alarms.active(key);}
    boolean active(int site){return live.containsKey(site);}
    static Component closed(){return Component.translatable("dragonkingdoms.war_alarm.closed");}

    private static void struck(LivingDamageEvent event){
        var victim=event.getEntity();
        if(!(victim.level() instanceof ServerLevel world)||!positive(event))return;
        var front=Watch.border(world);
        if(front==null||!front.sim.continent)return;
        var source=event.getSource().getEntity();
        var player=Court.attacker(event.getSource());
        // Exclude a harvest, a hunt for passive animals, fall damage and unowned projectiles.
        boolean attacked=Court.citizen(victim)||victim instanceof ServerPlayer p&&Court.actual(p);
        boolean attacker=player!=null||Human.guard(source)||Human.hostileMob(source);
        if(!attacker||!attacked&&!(Human.hostileMob(victim)&&(player!=null||Human.guard(source))))return;
        if(player==victim||source==victim)return;
        var place=front.watch.court.map.at(victim.getBlockX(),victim.getBlockZ());
        if(place==null||place.house()>=8)return;
        // Other LOWEST subscribers can still cancel a hit. Check again at the next sample.
        var prior=front.alarms.combat.get(place.key());
        if(prior==null||!positive(prior))front.alarms.combat.put(place.key(),event);
    }
    private static boolean positive(LivingDamageEvent event){
        return !event.isCanceled()&&event.getAmount()>0&&Float.isFinite(event.getAmount());
    }
    void sample(int site,int defender,boolean threat,BlockPos flag,BlockPos gate,long now){
        var hit=combat.remove(site);
        var state=live.get(site);
        if(state!=null&&state.defender!=defender){restored(site);state=null;}
        if(!threat&&(hit==null||!positive(hit))){
            if(state!=null&&now>=state.until)restored(site);
            return;
        }
        if(state==null){
            state=new Alert(site,defender,flag,gate==null?flag:gate);
            live.put(site,state);
            notify(state,true);
        }else{
            // The final flag footing may be located one sample after first contact.
            state.flag=flag.immutable();
            state.gate=gate==null?state.flag:gate.immutable();
        }
        state.until=now+CALM;
    }
    // No observer remains to notify. A retained hit must not fire a
    // second alarm when a different player logs in hours later.
    void idle(){combat.clear();live.clear();}
    void expire(long now){
        combat.clear();
        if(live.isEmpty())return;
        for(var it=live.values().iterator();it.hasNext();){
            var state=it.next();
            if(now<state.until)continue;
            it.remove();notify(state,false);
        }
    }
    void restored(int site){
        combat.remove(site);
        var state=live.remove(site);
        if(state!=null)notify(state,false);
    }
    private void notify(Alert state,boolean raised){
        var place=f.watch.court.map.sites.get(state.site);
        var town=state.site<Justice.FRONTIER?Component.translatable("dragonkingdoms.atlas.place."+state.site):
            Component.literal(place!=null?place.label():state.flag.toShortString());
        var code=raised?StatusNote.Code.ALARM_RAISED:StatusNote.Code.ALARM_CLEAR;
        var message=Component.translatable(code==StatusNote.Code.ALARM_RAISED?"dragonkingdoms.war_alarm.raised":"dragonkingdoms.war_alarm.clear",town);
        var bell=raised?ring(state):null;
        for(var p:f.world.players()){
            boolean linked=p.getServer().getPlayerList().getPlayer(p.getUUID())==p;
            if(raised){
                Commerce.interrupt(p,state.site,linked);
                Parley.interrupt(p,state.site,linked);
            }
            if(!linked)continue;
            boolean local=state.flag.distToCenterSqr(p.position())<=300*300||
                state.gate.distToCenterSqr(p.position())<=300*300;
            if(!local&&state.defender!=Crown.HOME)continue;
            p.displayClientMessage(message,false);
            // A capital may span several hundred blocks. Relay the same peal to its far districts.
            if(raised&&local&&(bell==null||bell.distToCenterSqr(p.position())>32*32))
                p.playNotifySound(SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.85f,.87f);
        }
    }
    private BlockPos ring(Alert state){
        // Look up existing bells only on the rising edge. A damaged town, like an
        // unloaded one, must not acquire a block, chunk ticket or POI on our behalf.
        for(var center:List.of(state.flag,state.gate)){
            int x=center.getX()>>4,z=center.getZ()>>4;
            for(int a=x-2;a<=x+2;a++)for(int b=z-2;b<=z+2;b++){
                var chunk=f.world.getChunkSource().getChunkNow(a,b);
                if(chunk==null)continue;
                for(var entity:chunk.getBlockEntities().values())if(entity instanceof BellBlockEntity bell&&!bell.isRemoved()){
                    var pos=bell.getBlockPos();
                    if(pos.distSqr(center)>32*32||!Watch.loaded(f.world,pos,2))continue;
                    if(bell.getBlockState().getBlock() instanceof BellBlock block&&
                        block.attemptToRing(f.world,pos,Direction.NORTH))return pos;
                }
            }
        }
        return null;
    }

    private Alert nearby(Human h){
        for(var state:live.values()){
            var p=f.watch.court.map.sites.get(state.site);
            if(f.watch.court.map.contains(p,h.getBlockX(),h.getBlockZ()))return state;
        }
        return null;
    }
    static boolean limited(Court c,LivingEntity who){
        var f=c.watch.frontier;
        if(f==null||f.alarms.live.isEmpty()||!(who instanceof Human h))return false;
        if(h.resident()&&h.person!=null)return f.alarms.active(h.person.site);
        return f.alarms.nearby(h)!=null;
    }
    // Residents keep their actual job and cargo. Only a still-empty harvest intention
    // may be handed back. Coarse residents reach this method on waking, not every tick.
    boolean shelter(Human h,long now){
        var d=h.day;
        var alert=live.get(h.person.site);
        if(alert==null){
            if(d.warning!=null){d.leaveAlarm(f.watch,h);d.set(f.watch,h,Temper.Act.WALK,now);}
            return false;
        }
        if(alert!=d.warning){
            if(d.meeting!=null)d.meeting.cancel(now);
            d.leaveAlarm(f.watch,h);
            d.warning=alert;d.visitor=null;
            f.ledger.harvest.releaseGather(f,h);
            d.set(f.watch,h,Temper.Act.COVER,now);
            h.person.memory.note(f.watch.book.people.next(),now,Memories.Kind.ALARM,null,false);
            h.person.body.alert(now+1,350);
            f.watch.book.setDirty();
        }
        if(h.isSleeping()||now<d.next)return true;
        d.next=now+12+Math.floorMod(h.getId(),9);
        if(d.refuge==null||!safe(h,d.refuge,now))d.refuge=refuge(h,alert,now);
        if(d.refuge!=null){
            if(reach(h,d.refuge,now,h.isBaby()?1.22:1.12)&&h.person.body.hungry&&now>=d.askAfter)
                d.dine(f.watch,h,now);
        }else if(now>=d.routeAt){
            if(MarketLife.door(f.watch,h.blockPosition()))f.watch.streets.yieldDoor(f.watch,h,now);
            d.routeAt=now+60;
        }
        return true;
    }
    void crew(Human h,long now){
        if(live.isEmpty()||h.tickCount%20!=Math.floorMod(h.getId(),20))return;
        var alert=nearby(h);if(alert==null)return;
        h.day.visitor=null;
        var dest=depot(h,alert,now);
        if(dest!=null)h.hide(dest,30);
    }
    private boolean safe(Human h,BlockPos pos,long now){
        return Streets.floor(f.world,pos)&&!MarketLife.door(f.watch,pos)&&!f.watch.court.response.unsafe(pos)&&
            f.watch.streets.free(h,pos,now);
    }
    private BlockPos standing(Human h,BlockPos around,long now,int radius){
        if(around==null||!Watch.loaded(f.world,around,1))return null;
        int first=Math.floorMod(h.getUUID().hashCode()+h.day.trip,8);
        for(int i=0;i<8;i++){
            var off=AROUND[(first+i)&7];
            var pos=around.offset(off[0]*radius,0,off[1]*radius);
            if(!safe(h,pos,now)){
                if(h.guard()&&safe(h,pos.above(),now))pos=pos.above();
                else if(h.guard()&&safe(h,pos.below(),now))pos=pos.below();
                else continue;
            }
            if(f.world.getEntitiesOfClass(Human.class,new AABB(pos).inflate(.15),v->v!=h&&v.isAlive()).isEmpty())return pos;
        }
        return null;
    }
    private static final int[][] AROUND={{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1},{0,-1},{1,-1}};
    private BlockPos depot(Human h,Alert alert,long now){
        var store=Provision.owner(f,alert.site);if(store==null)return null;
        BlockPos best=null;double nearest=Double.MAX_VALUE;
        for(var b:store.warehouse.bays)if(b.site==alert.site&&!b.broken){
            var at=BlockPos.of(b.at);
            double d=at.distToCenterSqr(h.position());
            if(d<nearest&&Watch.loaded(f.world,at,1)&&f.world.getBlockState(at).is(Mint.GRANARY.get())){
                best=at;nearest=d;
            }
        }
        return standing(h,best,now,1);
    }
    private BlockPos refuge(Human h,Alert alert,long now){
        var bed=Streets.address(h,true);
        if(bed!=null&&Watch.loaded(f.world,bed,1)&&f.world.getBlockState(bed).getBlock() instanceof BedBlock){
            var room=standing(h,bed,now,1);
            if(room!=null)return room;
        }
        return depot(h,alert,now);
    }
    private boolean reach(Human h,BlockPos dest,long now,double speed){
        var d=h.day;
        double distance=dest.distToCenterSqr(h.position());
        if(distance<1.15&&!MarketLife.door(f.watch,h.blockPosition())&&f.watch.streets.reserve(h,dest,now)){
            h.getNavigation().stop();d.retries=0;return true;
        }
        if(now<d.routeAt)return false;
        if(!dest.equals(d.lastAim)||distance<d.distance-1){
            d.lastAim=dest;d.retries=0;
        }else if(++d.retries>=3){
            d.stop(f.watch,h);d.lastAim=d.refuge=null;d.retries=0;
            if(MarketLife.door(f.watch,h.blockPosition()))f.watch.streets.yieldDoor(f.watch,h,now);
            d.routeAt=now+45+Math.floorMod(h.getId(),17);return false;
        }
        d.distance=distance;
        if(!h.getNavigation().isDone()){d.routeAt=now+30;return false;}
        if(!f.watch.streets.walk(f.watch,h,dest,speed,0))d.routeAt=now+23+Math.floorMod(h.getId(),13);
        return false;
    }

    // A posted guard can defend a gate away from his normal patrol. No field order,
    // expedition, migrating escort or criminal pursuit is replaced by this fallback.
    private static Alert post(Human r){
        if(!r.guard()||r.sortie||r.campaign!=0||r.convoy!=0||!(r.level() instanceof ServerLevel world))return null;
        var f=Watch.border(world);
        if(f==null||f.alarms.live.isEmpty()||f.field.detached(r.slot))return null;
        int town=Army.postTown(r.slot);
        int id=r.resident()&&r.person!=null?r.person.site:town>0?Justice.FRONTIER+town:
            r.slot>=0&&r.slot<480?r.slot/20:-1;
        var active=f.alarms.live.get(id);
        return active!=null&&active.defender==r.house()?active:null;
    }
    static boolean defending(Human r){return post(r)!=null;}
    static boolean holds(Human r,BlockPos at,int reach){
        var state=post(r);
        return state!=null&&Math.min(state.flag.distSqr(at),state.gate.distSqr(at))<=(double)reach*reach;
    }
    static boolean muster(Human r){
        var state=post(r);
        var d=r.day;
        if(state==null&&d.warning==null)return false;
        var f=Watch.border((ServerLevel)r.level());if(f==null)return false;
        if(state!=d.warning){
            d.leaveAlarm(f.watch,r);d.warning=state;r.idle=0;
        }
        if(state==null)return false;
        long now=f.world.getGameTime();
        if(now<d.musterAt)return true;
        d.musterAt=now+10+Math.floorMod(r.getId(),7);
        if(d.refuge==null||!f.alarms.safe(r,d.refuge,now)){
            var point=(r.slot&1)==0?state.flag:state.gate;
            d.refuge=f.alarms.standing(r,point,now,3);
            if(d.refuge==null)d.refuge=f.alarms.standing(r,point,now,2);
        }
        if(d.refuge!=null&&!WarMounts.rally(r,d.refuge))f.alarms.reach(r,d.refuge,now,1.06);
        return true;
    }
}
