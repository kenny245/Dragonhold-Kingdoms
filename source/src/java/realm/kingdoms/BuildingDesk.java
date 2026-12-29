package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import static realm.kingdoms.BuildingWire.*;
import static realm.kingdoms.Works.*;
import static realm.kingdoms.Works.Reason.*;

/** Short-lived server quote. A displayed plan is never a reservation.
 * Each successful signed decision consumes exactly one proof, and a
 * replay can only return that decision's receipt. */
final class BuildingDesk {
    private record Terms(Query query,long expires,long authority,long stock,int revision,int stage,long token,long footings){}
    private static final class Visit {
        Terms terms;Query signed;Page receipt;long tick;int reads;long searchAfter;
    }
    private final Map<ServerPlayer,Visit> visits=new WeakHashMap<>();
    private final Works works;
    private final Frontier f;
    BuildingDesk(Works works){this.works=works;f=works.f;}
    private long pads(Draft d){
        if(d.kind().town()||d.parent()!=0||!Watch.loaded(f.world,d.anchor(),9))return 0;
        return works.plots.footings(d.plan());
    }
    private static boolean policy(Query q){return q.action()==Action.POLICY||q.action()==Action.APPROVE;}
    private static boolean local(Query q){
        return switch(q.action()){case PAUSE,RESUME,PRIORITY,CANCEL,REMOVE,ADOPT,RETIRE->true;default->false;};
    }
    private int scope(Query q,Order o){
        if(policy(q))return q.site();
        if(o!=null)return o.site;
        return q.draft().kind().town()?0:works.plots.owner(q.draft());
    }
    private Reason permit(Query q,Order o){
        if(q.action()==Action.DISTRICT)return DistrictPermit.check(works,q.draft(),q.value());
        if(policy(q)){
            var t=f.sim.town(q.site()-Justice.FRONTIER);
            if(t==null||t.occupier!=0||t.fallen()||t.stage<1)return DENIED;
            if(q.action()==Action.POLICY)return (q.value()&~31)==0&&(q.value()&3)<=2?OK:DENIED;
            if(t.stage>=6||q.value()!=t.stage+1||t.commission==t.stage+1)return STALE;
            if(t.nextBill()>q.draft().budget())return BUDGET;
            return f.sim.contest(t.id)==null?OK:CONTEST;
        }
        if(local(q)){
            if(o==null||o.closed()||!o.draft().equals(q.draft()))return STALE;
            if(o.site!=works.plots.owner(o.draft())&&!o.kind.town())return DENIED;
            if(q.action()!=Action.ADOPT&&q.action()!=Action.CANCEL&&
                (!o.signer.equals(f.watch.court.book.ruler)||o.seal!=Parley.seal(f.watch.court,o.site)))return DENIED;
            return switch(q.action()){
                case PAUSE->o.active()&&!o.paused?OK:STALE;
                case RESUME->o.active()&&o.paused?OK:STALE;
                case PRIORITY->o.active()&&q.value()<=2?OK:STALE;
                case CANCEL->o.phase==Phase.OPEN||o.phase==Phase.REMOVING||o.phase==Phase.RETURNING?STALE:OK;
                case RETIRE->works.plots.vacant(o);
                case REMOVE->o.phase==Phase.OPEN?works.plots.removable(o).reason():STALE;
                case ADOPT->o.active()||o.phase==Phase.OPEN?OK:STALE;
                default->STALE;
            };
        }
        if(q.action()==Action.FILE){
            if(q.draft().kind().town())return works.plots.campArea(q.draft().x(),q.draft().z());
            return scope(q,null)<0?OUTSIDE:OK;
        }
        return OK;
    }
    private Reason submit(ServerPlayer p,Query q,Order o){
        if(q.action()==Action.DISTRICT){
            DistrictPermit.issue(works,p,q.draft(),q.value());return OK;
        }
        if(policy(q)){
            var t=f.sim.town(q.site()-Justice.FRONTIER);
            if(q.action()==Action.POLICY){
                t.autonomy=q.value()&3;t.permittedRanks=q.value()&28;t.allowance=q.draft().budget();t.commission=0;
            }else t.commission=q.value();
            f.changed();return OK;
        }
        return switch(q.action()){
            case SIGN->works.sign(p,q.draft());
            case FILE->works.draft(p,q.draft());
            case PAUSE,RESUME->works.pause(o,q.action()==Action.PAUSE);
            case RETIRE->works.retire(o);
            case REMOVE->works.remove(o);
            case CANCEL->works.cancel(o);
            case PRIORITY->{o.priority=q.value();o.revision++;f.changed();yield OK;}
            case ADOPT->{
                o.seal=Parley.seal(f.watch.court,o.site);o.signer=p.getUUID();o.paused=false;o.revision++;f.changed();yield OK;
            }
            default->STALE;
        };
    }
    Page handle(ServerPlayer p,Query q){
        var c=f.watch.court;
        if(c.player(p.getUUID())!=p||!p.isAlive()||p.level()!=f.world||p.isRemoved())return null;
        var visit=visits.computeIfAbsent(p,key->new Visit());
        if(q.action()==Action.CLOSE){
            if(visit.terms!=null&&visit.terms.query.id()==q.id())visit.terms=null;
            return null;
        }
        if(visit.tick!=c.time()){visit.reads=0;visit.tick=c.time();}
        if(++visit.reads>8)return null;
        if(!f.allowed(p)||!p.getUUID().equals(c.book.ruler)||p.isSleeping()||p.containerMenu!=p.inventoryMenu){
            visit.terms=null;return answer(q,null,DENIED,q.draft().anchor(),false,0,false);
        }
        if(q.equals(visit.signed))return visit.receipt;
        var terms=visit.terms;visit.terms=null;
        var o=local(q)||q.action()==Action.LIST?works.book.find(q.order()):null;
        int site=scope(q,o);var at=q.draft().anchor();
        if(q.action()==Action.LIST)return answer(q,o,OK,at,false,0,true);
        if(q.action()==Action.AREA)return answer(q,null,site<0?OUTSIDE:OK,at,false,0,true);
        if(!Parley.orders(c,p)||!Court.actual(p))return answer(q,o,DENIED,at,false,0,true);
        if(q.action()==Action.FIND){
            var d=q.draft();
            if(q.proof()!=0||d.parent()!=0||Math.abs(d.x())>29999880||
                Math.abs(d.z())>29999880||Math.abs(d.y())>2000||c.time()<visit.searchAfter)
                return answer(q,null,STALE,at,false,0,true);
            visit.searchAfter=c.time()+20;
            Draft chosen;
            var search=new Works.Search();
            if(d.kind().town())chosen=works.findCamp(d,search);
            else{
                var pick=PlotSearch.find(d.x(),d.y(),d.z(),d.turn(),(x,y,z,r)->{
                    var test=new Draft(d.kind(),x,y,z,r,d.hands(),d.budget(),0);
                    var probe=Watch.loaded(f.world,test.anchor(),9)?works.plots.inspect(test,null):new Check(UNSEEN,test.anchor());
                    if(!probe.ok())search.skip(probe);
                    return probe.ok();
                });
                chosen=pick==null?null:new Draft(d.kind(),pick.x(),pick.y(),pick.z(),pick.facing(),d.hands(),d.budget(),0);
            }
            if(chosen==null){
                var why=search.rejected==null?new Check(NO_SITE,at):search.rejected;
                return answer(q,null,why.reason(),why.pos(),false,0,true);
            }
            var found=new Query(q.id(),0,Action.FIND,0,0,0,chosen);
            var check=works.validate(p,chosen);
            return answer(found,null,check.reason(),check.pos(),false,0,true);
        }
        var t=policy(q)?f.sim.town(site-Justice.FRONTIER):null;
        // Progress alone cannot make a pause or queue change impossible
        // to sign. Destructive actions still bind the exact displayed cursor.
        int revision=o==null||q.action()==Action.PAUSE||q.action()==Action.PRIORITY?0:o.revision;
        int stage=t==null?0:t.stage;
        if(q.action()==Action.DISTRICT){
            var old=works.book.district(site);
            revision=old==null?-1:Objects.hash(old.site,old.center(),old.mode,old.mask,old.balance,old.turn);
            stage=site;
        }
        long seal=Parley.seal(c,site),stock=works.realm.revision();
        Reason reason=permit(q,o);
        if(reason==OK&&(q.action()==Action.SIGN||q.action()==Action.PREVIEW)){
            var check=works.validate(p,q.draft());reason=check.reason();at=check.pos();
        }
        if(q.proof()==0){
            long proof=0;
            if(reason==OK&&q.action()!=Action.PREVIEW){
                proof=ParleyWire.token();
                visit.terms=new Terms(q,c.time()+600,seal,stock,revision,stage,proof,q.action()==Action.SIGN?pads(q.draft()):0);
            }
            return answer(q,o,reason,at,false,proof,true);
        }
        if(terms==null||!terms.query.equals(q.signed(0))||terms.token!=q.proof()||terms.expires<=c.time())reason=EXPIRED;
        else if(terms.authority!=seal||terms.revision!=revision||terms.stage!=stage||
            reason==OK&&q.action()==Action.SIGN&&terms.footings!=pads(q.draft())||
            (q.action()==Action.SIGN||q.action()==Action.DISTRICT)&&terms.stock!=stock)reason=STALE;
        if(reason==OK){
            reason=submit(p,q,o);
            if(reason==OK&&(q.action()==Action.FILE||q.action()==Action.SIGN&&!q.draft().kind().town()))
                o=works.book.find(works.book.next-1);
        }
        var page=answer(q,o,reason,at,reason==OK,0,true);
        if(reason==OK){visit.signed=q;visit.receipt=page;}
        return page;
    }
    private Page answer(Query q,Order selected,Reason result,BlockPos problem,boolean signed,long token,boolean allowed){
        var orders=allowed?works.book.orders.stream().filter(o->!o.closed()||o.delegated).toList():List.<Order>of();
        int conflict=0;
        if(allowed&&result==OCCUPIED&&!q.draft().kind().town()){
            var other=works.plots.collision(q.draft(),null,q.draft().plan());
            if(other!=null)conflict=other.id;
        }
        int count=orders.size(),active=0,blocked=0,previous=0,next=0;
        for(var o:orders)if(o.active()){
            active++;if(o.why!=OK||o.paused)blocked++;
        }
        if(selected==null&&count>0&&q.action()==Action.LIST)selected=orders.get(count-1);
        if(count>0){
            int index=orders.indexOf(selected);
            previous=orders.get(Math.floorMod(index-1,count)).id;next=orders.get((index+1)%count).id;
        }
        var o=selected;var d=o==null?q.draft():o.draft();
        var r=works.realm;
        var depot=allowed&&!d.kind().town()&&Math.abs((long)d.x())<16_384&&Math.abs((long)d.z())<16_384?
            Provision.depot(f.world,0,d.anchor()):null;
        if(o!=null&&result==OK&&o.why!=OK)problem=BlockPos.of(o.block);
        Reason hold=o==null?OK:o.why;
        if(o!=null&&(o.active()||o.phase==Phase.OPEN)&&
            (!o.signer.equals(f.watch.court.book.ruler)||o.seal!=Parley.seal(f.watch.court,o.site)))hold=DENIED;
        if(allowed&&o!=null&&o.closed()&&o.delegated){
            if(f.manager.rebuildable(o))hold=REBUILDABLE;
            else if(f.sim.steward.rebuild.contains(o.id))hold=REBUILD_ALLOWED;
        }
        var area=allowed?works.book.district(scope(q,o)):null;
        return new Page(q.id(),token,q.action(),result,problem,signed,d,o==null?conflict:o.id,allowed?Math.max(0,scope(q,o)):0,previous,next,
            count,o==null?Phase.DRAFT:o.phase,hold,o!=null&&o.paused,o==null?0:o.priority,o==null?0:o.cursor,
            d.kind().town()?0:(o==null?d.plan():o.plan()).parts.size(),o==null?0:o.crew.size(),o==null?0:o.wood,o==null?0:o.stone,
            allowed?r.grain:0,allowed?r.wood:0,allowed?r.stone:0,allowed?r.held(2):0,allowed?r.held(3):0,active,blocked,
            o!=null&&o.from!=0?BlockPos.of(o.from):depot==null?BlockPos.ZERO:depot,
            area==null?2:area.mode|(area.mask<<2),area==null?0:area.balance,
            area==null?BlockPos.ZERO:area.center(),area==null?OK:area.hold,
            o!=null?o.footings:allowed&&result==OK&&(q.action()==Action.PREVIEW||q.action()==Action.SIGN||q.action()==Action.FIND)?pads(d):0);
    }
}
