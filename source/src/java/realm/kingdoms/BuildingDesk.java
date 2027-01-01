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
    private record Terms(Query query,long expires,long authority,long stock,int revision,int stage,long token,long footings,int site,Fiscal.Impact impact){}
    private static final class Visit {
        Terms terms;Query signed;Page receipt;long tick;int reads;long searchAfter;
    }
    private final Map<ServerPlayer,Visit> visits=new WeakHashMap<>();
    private final Works works;
    private final Frontier f;
    BuildingDesk(Works works){this.works=works;f=works.f;}
    void leave(UUID actor){visits.keySet().removeIf(p->p.getUUID().equals(actor));}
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
            if(!works.ownsPlot(o))return DENIED;
            if(q.action()!=Action.ADOPT&&q.action()!=Action.CANCEL&&!works.stamped(o))return DENIED;
            return switch(q.action()){
                case PAUSE->o.phase.schedulable()&&!o.paused?OK:STALE;
                case RESUME->o.phase.schedulable()&&o.paused?OK:STALE;
                case PRIORITY->o.phase.schedulable()&&q.value()<=2?OK:STALE;
                case CANCEL->o.phase.cancellable()?OK:STALE;
                case RETIRE->works.plots.vacant(o);
                case REMOVE->o.phase==Phase.OPEN?works.plots.removable(o).reason():STALE;
                case ADOPT->o.phase.adoptable()&&!works.stamped(o)?OK:STALE;
                default->STALE;
            };
        }
        if(q.action()==Action.FILE){
            if(q.draft().kind().town())return works.plots.campArea(q.draft().x(),q.draft().z());
            return scope(q,null)<0?OUTSIDE:OK;
        }
        return OK;
    }
    private void stamp(ServerPlayer p,Order o){
        o.seal=Parley.seal(f.watch.court,o.site);
        o.signer=p.getUUID();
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
            case CANCEL->{
                var result=works.cancel(o);
                // The current ruler just authorized the return. The old
                // signer's seal must not block that trip after succession.
                if(result==OK&&o.phase==Phase.RETURNING)stamp(p,o);
                yield result;
            }
            case PRIORITY->{o.priority=q.value();o.revision++;f.changed();yield OK;}
            case ADOPT->{
                stamp(p,o);o.paused=false;
                if(o.why==DENIED||o.why==PAUSED)works.change(o,OK,o.draft().anchor());
                else o.revision++;
                f.changed();yield OK;
            }
            default->STALE;
        };
    }
    private Fiscal.Impact impact(Draft d){
        var r=works.realm;
        return d.kind().town()?Fiscal.Impact.EMPTY:r.fiscal.assess(f.sim,r,0,d.wood(),d.stone());
    }
    private Terms terms(Query q,int site,int revision,int stage){
        var c=f.watch.court;
        boolean build=q.action()==Action.SIGN;
        var amount=build?impact(q.draft()):Fiscal.Impact.EMPTY;
        if(build&&!q.draft().kind().town())q=Query.build(q.id(),0,q.draft(),amount.conflict());
        return new Terms(q,c.time()+600,Parley.seal(c,site),works.realm.revision(),revision,stage,
            ParleyWire.token(),build?pads(q.draft()):0,site,amount);
    }
    private List<Spot> options(Draft d,Works.Search search){
        var picks=new ArrayList<Spot>(4);
        var rank=Comparator.comparing((Spot s)->!d.anchor().equals(s.at()))
            .thenComparingInt(s->-s.access()).thenComparingInt(Spot::pads)
            .thenComparingDouble(s->s.at().distSqr(d.anchor())).thenComparingInt(Spot::roads)
            .thenComparing(s->s.turn()!=d.turn());
        PlotSearch.find(d.x(),d.y(),d.z(),d.turn(),(x,y,z,r)->{
            var test=new Draft(d.kind(),x,y,z,r,d.hands(),d.budget(),0);
            var probe=works.plots.inspect(test,null);
            if(!probe.ok()){search.skip(probe);return false;}
            var score=works.plots.score(test);
            // Keep the best rotation at a given footprint, not three copies.
            for(var old:picks)if(old.at().getX()==x&&old.at().getZ()==z&&rank.compare(old,score)<=0)return false;
            picks.removeIf(s->s.at().getX()==x&&s.at().getZ()==z);
            picks.add(score);picks.sort(rank);
            if(picks.size()>3)picks.remove(3);
            return picks.size()==3&&picks.stream().allMatch(s->s.access()==3&&s.pads()==0&&s.roads()==0&&
                s.at().distSqr(d.anchor())<=9&&s.turn()==d.turn());
        });
        return picks;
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
        var o=local(q)||q.action()==Action.LIST?works.book.find(q.order()):null;
        int site=scope(q,o);var at=q.draft().anchor();
        if(q.action()==Action.LIST)return answer(q,o,Parley.orders(c,p)&&Court.actual(p)?OK:DENIED,at,false,0,true);
        if(q.action()==Action.AREA)return answer(q,null,site<0?OUTSIDE:OK,at,false,0,true);
        var terms=visit.terms;visit.terms=null;
        if(!Parley.orders(c,p)||!Court.actual(p))return answer(q,o,DENIED,at,false,0,true);
        if(q.action()==Action.FIND){
            var d=q.draft();
            if(q.proof()!=0||d.parent()!=0||Math.abs(d.x())>29999880||
                Math.abs(d.z())>29999880||Math.abs(d.y())>2000||c.time()<visit.searchAfter)
                return answer(q,null,STALE,at,false,0,true);
            visit.searchAfter=c.time()+20;
            Draft chosen;
            var search=new Works.Search();
            List<Spot> picks=List.of();
            if(d.kind().town())chosen=works.findCamp(d,search);
            else{
                picks=options(d,search);
                if(picks.isEmpty())return answer(q,null,NO_SITE,at,false,0,true);
                var pick=picks.get(0);var pos=pick.at();
                chosen=new Draft(d.kind(),pos.getX(),pos.getY(),pos.getZ(),pick.turn(),d.hands(),d.budget(),0);
            }
            if(chosen==null){
                var why=search.rejected==null?new Check(NO_SITE,at):search.rejected;
                return answer(q,null,why.reason(),why.pos(),false,0,true);
            }
            var found=new Query(q.id(),0,Action.FIND,0,0,0,chosen);
            var check=chosen.kind().town()?works.validate(p,chosen):works.quoteLocal(chosen);
            if(check.ok()&&!chosen.kind().town())
                visit.terms=terms(Query.build(q.id(),0,chosen,false),scope(found,null),0,0);
            return answer(found,null,check.reason(),check.pos(),false,visit.terms==null?0:visit.terms.token,true,picks);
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
            if(reason==OK&&(q.action()!=Action.PREVIEW||!q.draft().kind().town())){
                var sign=q.action()==Action.PREVIEW?Query.build(q.id(),0,q.draft(),false):q;
                visit.terms=terms(sign,site,revision,stage);
                proof=visit.terms.token;
            }
            return answer(q,o,reason,at,false,proof,true);
        }
        if(terms==null||!terms.query.equals(q.signed(0))||terms.token!=q.proof()||terms.expires<=c.time())reason=EXPIRED;
        else if(terms.authority!=seal||terms.site!=site||terms.revision!=revision||terms.stage!=stage||
            q.action()==Action.SIGN&&reason!=DANGER&&reason!=CONTEST&&
                (reason!=OK||terms.footings!=pads(q.draft())||!terms.impact.equals(impact(q.draft())))||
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
        return answer(q,selected,result,problem,signed,token,allowed,List.of());
    }
    private Page answer(Query q,Order selected,Reason result,BlockPos problem,boolean signed,long token,boolean allowed,List<Spot> picks){
        var orders=allowed?works.book.orders.stream().filter(o->!o.closed()||o.delegated).toList():List.<Order>of();
        int conflict=0;
        if(allowed&&result==OCCUPIED&&!q.draft().kind().town()){
            var other=works.plots.collision(q.draft(),null,q.draft().plan());
            if(other!=null)conflict=other.id;
        }
        int count=orders.size(),active=0,blocked=0,previous=0,next=0;
        for(var o:orders)if(o.active()){
            active++;if(o.blocked(f.world.getGameTime()))blocked++;
        }
        if(selected==null&&count>0&&q.action()==Action.LIST)selected=orders.get(count-1);
        if(count>0){
            int index=orders.indexOf(selected);
            previous=orders.get(Math.floorMod(index-1,count)).id;next=orders.get((index+1)%count).id;
        }
        var o=selected;var d=o==null?q.draft():o.draft();
        var r=works.realm;
        var depot=allowed&&(o==null||o.from==0)&&!d.kind().town()&&Math.abs((long)d.x())<16_384&&Math.abs((long)d.z())<16_384?
            Provision.depot(f.world,0,d.anchor()):null;
        if(o!=null&&result==OK&&o.why!=OK)problem=BlockPos.of(o.block);
        Reason hold=o==null?OK:o.report(f.world.getGameTime());
        // A readable order can still be outside the ruler's authority.
        // Only an actionable list entry with a stale seal offers adoption.
        if(o!=null&&!o.closed()){
            boolean succession=o.phase.adoptable()&&!works.stamped(o);
            if(succession)hold=DENIED;
            // Authority may have returned before the next work slice.
            // A prior denial cannot revoke the current ruler's controls.
            else if(hold==DENIED&&result==OK&&works.authority(o))hold=o.paused?PAUSED:OK;
            if(q.action()==Action.LIST){
                if(result==OK&&!works.ownsPlot(o))result=OUTSIDE;
                if(result!=OK)problem=d.anchor();
            }
        }
        if(allowed&&o!=null&&o.closed()&&o.delegated){
            if(f.manager.rebuildable(o))hold=REBUILDABLE;
            else if(f.manager.approved(o))hold=REBUILD_ALLOWED;
        }
        var area=allowed?works.book.district(scope(q,o)):null;
        return new Page(q.id(),token,q.action(),result,problem,signed,d,o==null?conflict:o.id,allowed?Math.max(0,scope(q,o)):0,previous,next,
            count,o==null?Phase.DRAFT:o.phase,hold,o!=null&&o.paused,o==null?0:o.priority,o==null?0:o.cursor,
            d.kind().town()?0:(o==null?d.plan():o.plan()).parts.size(),o==null?0:o.crew.size(),o==null?0:o.wood,o==null?0:o.stone,
            allowed?r.grain:0,allowed?r.wood:0,allowed?r.stone:0,allowed?r.held(2):0,allowed?r.held(3):0,active,blocked,
            o!=null&&o.from!=0?BlockPos.of(o.from):depot==null?BlockPos.ZERO:depot,
            area==null?2:area.mode|(area.mask<<2),area==null?0:area.balance,
            area==null?BlockPos.ZERO:area.center(),area==null?OK:area.hold,
            o!=null?o.footings:allowed&&result==OK&&(q.action()==Action.PREVIEW||q.action()==Action.SIGN||q.action()==Action.FIND)?pads(d):0,
            allowed&&!signed&&o==null?impact(d):Fiscal.Impact.EMPTY,picks);
    }
}
