package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import static realm.kingdoms.Army.*;
import static realm.kingdoms.Army.State.*;
import static realm.kingdoms.MilitaryWire.*;

/** A short-lived signature fixes the displayed roster and the actor.
 * Each mutation consumes that signature. An exact network retry returns
 * its original receipt without issuing a second order. */
final class MilitaryDesk {
    private final Frontier f;
    private final Army army;
    private final Map<UUID,Session> visits=new HashMap<>();
    private static final class Session {
        ServerPlayer owner;
        Page page;
        Request last;
        int revision,reads;
        long issued,tick;
        boolean nearby;
        LivingEntity person;
        int seat;long seal;
    }
    final MarchDesk marches;
    MilitaryDesk(Frontier f){this.f=f;army=f.sim.army;marches=new MarchDesk(f);}
    void remove(UUID viewer){visits.remove(viewer);marches.remove(viewer);}
    private static long token(){
        long salt=UUID.randomUUID().getLeastSignificantBits();
        return salt==0?1:salt;
    }
    private Page empty(Request q,State why){
        var s=new Squad(0,0,0,0,0,false,false);
        return new Page(q.id(),token(),0,0,1,Strength.EMPTY,0,-1,false,List.of(),Collections.nCopies(GROUPS,s),why,0,0,0,"");
    }
    private LivingEntity meeting(ServerPlayer p,int id){
        if(id<=0||!(f.world.getEntity(id) instanceof LivingEntity e)||!e.isAlive()||!Court.sees(p,e,6))return null;
        if(e instanceof Human r&&r.guard()&&r.slot>=0)return r.house()==0?r:null;
        if(!(e instanceof Human v)||!v.resident()||!Life.managed(v)||v.person.site<0)return null;
        var home=f.watch.court.map.home(v);
        return home!=null&&home.house()==0?e:null;
    }
    Page request(ServerPlayer player,Request q){
        UUID who=player.getUUID();
        if(!f.field.allowed(player)){remove(who);return empty(q,DENIED);}
        var s=visits.computeIfAbsent(who,key->new Session());
        if(s.owner!=player){s.owner=player;s.page=null;s.last=null;s.person=null;}
        if(q.action()==Action.CLOSE){
            if(s.page!=null&&s.page.id()==q.id())remove(who);
            return null;
        }
        long now=f.world.getGameTime();
        if(now!=s.tick){s.reads=0;s.tick=now;}
        if(++s.reads>8)return null;
        if(q.action()==Action.VIEW){
            s.last=null;s.nearby=q.nearby();s.person=meeting(player,q.target());
            var home=s.person==null?null:f.watch.court.map.home(s.person);
            s.seat=home==null?-1:home.key();s.seal=Parley.seal(f.watch.court,s.seat);
            return display(s,q,null);
        }
        if(s.page==null||s.page.id()!=q.id()||s.nearby!=q.nearby())return empty(q,STALE);
        if(q.equals(s.last))return s.page;
        if(q.token()!=s.page.token()||now-s.issued>500||s.revision!=army.revision)
            return display(s,q,new FieldCommand.Receipt(0,0,0,STALE,""));
        s.last=q;
        var result=act(s,q);
        return display(s,q,result);
    }
    private FieldCommand.Receipt act(Session s,Request q){
        var p=s.owner;
        var g=army.roll.get(q.post());
        boolean shown=g!=null&&s.page.members().stream().anyMatch(m->m.post()==q.post());
        boolean ok=false;
        State state=INVALID;
        switch(q.action()){
            case FIELD->{
                if(q.value()>=Task.values().length||q.post()>=0&&!shown)break;
                var choice=new ArrayList<Guard>();
                for(var member:army.roll.values()){
                    if(q.post()>=0?member==g:member.group>0&&(q.groups()&(1<<(member.group-1)))!=0)choice.add(member);
                }
                if(choice.isEmpty())break;
                return f.field.issue(p,choice,Task.values()[q.value()],q.mark(),q.target(),q.radius(),q.facing());
            }
            case GROUP,PROMOTE->{
                if(!shown)break;
                state=f.field.eligibility(p,g,false,false);
                if(state!=READY)break;
                ok=army.arrange(g,q.value(),q.action()==Action.PROMOTE);
                if(!ok)state=BUSY;
            }
            case RALLY,BASE->{
                if(q.value()<1||q.value()>GROUPS||!f.field.safeMark(p,q.mark()))break;
                var c=army.companies[q.value()-1];
                if(q.action()==Action.RALLY){c.assembly=q.mark().asLong();c.hasAssembly=true;}
                else{c.defence=q.mark().asLong();c.hasDefence=true;}
                army.revision++;ok=true;
            }
            case DRAFT,DISMISS->{
                if(!s.page.draft()||s.person==null||s.person!=meeting(p,s.person.getId()))break;
                var reply=Parley.duty(f.watch.court,p,s.person,s.seat,s.seal,q.action()==Action.DRAFT,true);
                ok=reply==ParleyWire.Reply.ENLISTED||reply==ParleyWire.Reply.DISMISSED;
                state=reply==ParleyWire.Reply.NO_AUTHORITY?DENIED:BUSY;
                if(ok)army.revision++;
            }
            default->{}
        }
        if(ok)f.changed();
        return new FieldCommand.Receipt(0,0,0,ok?READY:state,"");
    }
    static boolean available(Army army,Guard g,State eligibility){
        return eligibility==READY&&!g.detached()&&!army.pending.containsKey(g.person);
    }
    /** Directions, not a draft. Only the command wheel can issue an order. */
    List<CivicWire.Escort> escorts(ServerPlayer p){
        if(!f.allowed(p)||!p.getUUID().equals(f.watch.court.book.ruler)||!Court.actual(p)||!Parley.orders(f.watch.court,p))return List.of();
        var result=new ArrayList<CivicWire.Escort>();
        for(var g:army.roll.values()){
            var h=f.field.live(g);
            if(h==null||!h.guard()||h.resident()||h.crew()||h.house()!=0||h.sortie||h.slot!=g.post||
                h.freight!=0||h.person==null||!h.person.current(h.ticket)||h.isInvisibleTo(p)||
                h.distanceToSqr(p)>RANGE*RANGE||!Court.sees(p,h,RANGE))continue;
            var here=f.field.eligibility(p,g,true,false);
            if(here==CHANGED||here==OUTSIDE||here==REMOTE)continue;
            var ready=f.field.eligibility(p,g,false,false);
            State status=escortStatus(g,ready,here,FieldCommand.body(h),WarAlarm.defending(h));
            String name=g.name.isBlank()?Life.name(h):g.name;
            if(name==null||name.isBlank())continue;
            if(name.length()>64)name=name.substring(0,Character.isHighSurrogate(name.charAt(63))?63:64);
            result.add(new CivicWire.Escort(name,h.blockPosition(),(int)Math.ceil(Math.sqrt(h.distanceToSqr(p))),status));
        }
        return result.stream().sorted(Comparator.comparing((CivicWire.Escort e)->e.status()!=READY)
            .thenComparingInt(CivicWire.Escort::distance).thenComparing(CivicWire.Escort::name)).limit(3).toList();
    }
    private State escortStatus(Guard g,State ready,State here,State body,boolean defending){
        if(defending)return RESERVE;
        var mission=army.mission(g.mission);
        if(g.state==RETURNING||g.order!=null&&g.order.task==Task.RELEASE||
            mission!=null&&mission.stage==Expedition.Stage.HOMEBOUND)return RETURNING;
        if(body!=READY)return body;
        if(g.state==BLOCKED)return BLOCKED;
        if(g.order!=null&&g.order.task==Task.HOLD||mission!=null&&mission.stage==Expedition.Stage.STATION)return RESERVE;
        if(ready!=READY)return ready;
        if(here!=READY)return here;
        return available(army,g,ready)?READY:BUSY;
    }
    BlockPos barracks(ServerPlayer p){
        var best=BlockPos.ZERO;double limit=Double.MAX_VALUE;
        for(var o:f.buildings.book.orders)if(o.kind==Works.Kind.BARRACKS&&o.phase==Works.Phase.OPEN&&
            f.buildings.authority(o)&&f.buildings.plots.usable(o)){
            var at=o.plan().stand;double d=at.distToCenterSqr(p.position());
            if(d<limit){best=at;limit=d;}
        }
        return best;
    }
    Strength strength(ServerPlayer actor){
        int free=0,holding=0,returning=0,other=0;
        for(var g:army.roll.values()){
            if(!g.detached()){
                if(available(army,g,f.field.eligibility(actor,g,false,false)))free++;
            }else if(g.mission!=0){
                var expedition=army.mission(g.mission);
                if(expedition!=null&&expedition.stage==Expedition.Stage.HOMEBOUND)returning++;
                else if(expedition!=null&&expedition.stage==Expedition.Stage.STATION)holding++;
                else other++;
            }else if(g.state==RETURNING||g.order!=null&&g.order.task==Task.RELEASE)returning++;
            else if(g.order!=null&&g.order.task==Task.HOLD&&g.state==ARRIVED)holding++;
            else other++;
        }
        return new Strength(f.sim.realms[0].men,army.roll.size(),free,holding,returning,other);
    }
    private Page display(Session s,Request q,FieldCommand.Receipt feedback){
        var p=s.owner;
        f.field.remember();
        var members=new ArrayList<Member>();
        var groups=new ArrayList<Squad>();
        int[] sizes=new int[GROUPS],can=new int[GROUPS],near=new int[GROUPS];
        int focus=-1,selectedPage=-1;
        for(var g:army.roll.values()){
            var r=f.field.live(g);
            State here=f.field.eligibility(p,g,true,false),ready=f.field.eligibility(p,g,false,false);
            if(g.group>0){
                int i=g.group-1;sizes[i]++;
                if(available(army,g,ready))can[i]++;
                if(here==READY)near[i]++;
            }
            if(q.nearby()&&(r==null||r.distanceToSqr(p)>RANGE*RANGE))continue;
            if(s.person!=null&&r==s.person){focus=g.post;selectedPage=members.size()/ROWS;}
            String name=g.name.isBlank()?"#"+g.post:g.name;
            var eligibility=q.nearby()?here:ready;
            State status=eligibility!=READY?eligibility:g.state;
            members.add(new Member(g.post,r==null?-1:r.getId(),name,g.role,g.group,g.leader,(int)Math.ceil(g.health),
                g.arrows,g.x,g.z,g.order==null?null:g.order.task,status,eligibility,g.receipt,g.mission,
                g.training,f.field.resolve(g,p),g.rallied,g.refusal==null?READY:g.refusal.reason,g.refusal==null?0:g.refusal.resolve));
        }
        for(int i=0;i<GROUPS;i++){
            var c=army.companies[i];
            groups.add(new Squad(sizes[i],can[i],near[i],c.assembly,c.defence,c.hasAssembly,c.hasDefence));
        }
        int pages=q.nearby()?1:Math.max(1,(members.size()+ROWS-1)/ROWS);
        int page=Math.min(pages-1,Math.max(0,selectedPage>=0?selectedPage:q.page()));
        int from=page*ROWS,to=q.nearby()?members.size():Math.min(members.size(),from+ROWS);
        s.issued=f.world.getGameTime();s.revision=army.revision;
        var note=feedback==null?new FieldCommand.Receipt(0,0,0,READY,""):feedback;
        s.page=new Page(q.id(),token(),f.sim.turn,page,pages,strength(p),f.sim.realms[0].grain,
            focus,s.person!=null&&Parley.watchable(s.person),List.copyOf(members.subList(from,to)),List.copyOf(groups),
            note.reason(),note.number(),note.requested(),note.heard(),note.name());
        return s.page;
    }
}
