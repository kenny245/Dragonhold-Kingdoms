package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import static realm.kingdoms.Expedition.*;
import static realm.kingdoms.MarchWire.*;

/** The viewer may select known locations, never propose a flag, travel
 * time, cost, person or war state. All are resolved again on signature. */
final class MarchDesk {
    private final Frontier f;
    private final Expanse m;
    private final Army army;
    private final Map<UUID,Visit> visits=new HashMap<>();
    private static final class Visit {
        ServerPlayer viewer;
        Page page;
        Plan plan;
        Diplomacy.Declaration declaration;
        Request retry;
        int reads,sequence;
        long now,issued;
        Visit(ServerPlayer viewer){this.viewer=viewer;}
    }
    private record Location(Point point,Place place){}
    private record Quote(Plan plan,Options options,List<Location> places,List<Integer> groups,List<Army.Guard> selected,
                         int free,int stock,int risk,Diplomacy.Declaration declaration){}
    MarchDesk(Frontier f){this.f=f;m=f.sim;army=m.army;}
    void remove(UUID viewer){visits.remove(viewer);}
    private static long token(){long n=UUID.randomUUID().getLeastSignificantBits();return n==0?1:n;}
    private static void add(List<Location> out,int id,Point point,int known,boolean supply){
        out.add(new Location(point,new Place(id,point.kind,point.owner,point.x,point.z,point.name,known,supply)));
    }
    private List<Location> markers(){
        var out=new ArrayList<Location>();
        for(var s:f.watch.chart.sites){
            boolean home=s.key()==m.capital(0)&&m.ownerOf(s.key())==0;
            if(!home&&(f.watch.book.visited()&(1L<<s.key()))==0)continue;
            if(home){
                var gate=s.waypoint();
                var point=new Point(Kind.CAPITAL,s.key(),0,m.realms[0].sovereigntyRevision,gate.getX(),gate.getY(),gate.getZ(),s.label());
                add(out,s.key(),point,m.turn,f.watch.marked||m.founding!=null);
            }else if(s.house()==Crown.WOLVES){
                if(army.cleared.contains(s.key()))continue;
                var position=s.waypoint();
                add(out,s.key(),new Point(Kind.CAMP,s.key(),s.house(),0,position.getX(),position.getY(),
                    position.getZ(),s.label()),-1,false);
            }else if(s.type()==Site.CAPITAL&&s.house()<8&&m.controlsHome(m.original(s.house()))){
                var gate=s.waypoint();
                int holder=m.original(s.house());
                add(out,s.key(),new Point(Kind.CAPITAL,s.key(),holder,m.realms[holder].sovereigntyRevision,gate.getX(),gate.getY(),gate.getZ(),s.label()),-1,false);
            }else if(m.continent&&Expanse.permanent(s.key())){
                var at=f.sieges.at(s.key());
                if(at==null)at=s.waypoint();
                add(out,s.key(),new Point(Kind.STANDARD,s.key(),m.ownerOf(s.key()),m.titleSeals[s.key()],
                    at.getX(),at.getY(),at.getZ(),s.label()),-1,false);
            }else{
                var gate=s.waypoint();
                add(out,s.key(),new Point(Kind.ROAD,s.key(),0,0,gate.getX(),gate.getY(),gate.getZ(),s.label()),-1,false);
            }
        }
        for(var t:m.towns){
            if(t.occupier<0||t.occupier>=8||t.fallen()||t.stage<1||t.awaitingSite()||
                t.occupier!=0&&m.realms[t.occupier].capitalLost==0&&t.firstVisit<0&&t.made==0&&t.lastNear<=0)continue;
            int y=t.surveyed?t.base+1:t.y+1;
            var gate=new Site(t.builder,0,t.x,y,t.z,t.azimuth).at(0,0,t.made>=5?24:t.made>0?14:0);
            add(out,128+t.id,new Point(Kind.TOWN,t.id,t.occupier,t.seal,gate.getX(),gate.getY(),gate.getZ(),t.name),
                t.occupier==0?m.turn:t.firstVisit,t.occupier==0&&t.made>0);
        }
        for(int i=0;i<army.companies.length;i++){
            var c=army.companies[i];
            if(!c.hasAssembly)continue;
            var pos=BlockPos.of(c.assembly);
            add(out,64+i,new Point(Kind.RALLY,i+1,0,0,pos.getX(),pos.getY(),pos.getZ(),"#"+(i+1)),m.turn,false);
        }
        int index=0;
        for(var pos:Works.facilities(f.world,0,Works.Kind.BARRACKS)){
            if(index==32)break;
            add(out,80+index,new Point(Kind.BARRACKS,index+1,0,0,pos.getX(),pos.getY(),pos.getZ(),"#"+(index+1)),m.turn,false);
            index++;
        }
        for(var e:army.marches)if(!e.counter()&&e.stage!=Stage.CLOSED&&e.stage!=Stage.HOMEBOUND){
            add(out,SUPPLY_BASE+e.id,new Point(Kind.SUPPLY,e.id,0,e.sequence,e.x,e.y,e.z,"#"+e.id),e.last,false);
        }
        return out;
    }
    private static Location find(List<Location> options,int id){
        for(var place:options)if(place.place.id()==id)return place;
        return null;
    }
    private static Place shown(List<Location> options,int id){
        var row=find(options,id);return row==null?null:row.place;
    }
    private Quote prepare(ServerPlayer actor,Options options){
        f.field.remember();
        var points=markers();
        Location source=find(points,options.source()),target=find(points,options.target()),via=find(points,options.via());
        if(options.source()==-1){
            int best=Integer.MAX_VALUE;
            for(var place:points)if(place.place.supply()){
                int distance=place.point.distance(actor.getBlockX(),actor.getBlockY(),actor.getBlockZ());
                if(distance<best){source=place;best=distance;}
            }
        }
        var people=new ArrayList<Army.Guard>();
        var groups=new ArrayList<>(Collections.nCopies(Army.GROUPS,0));
        int free=0,risk=0;
        if(source!=null&&source.place.supply()){
            int origin=source.point.district();
            for(var g:army.roll.values())if(g.town()==origin&&!g.detached()&&!army.pending.containsKey(g.person)&&
                f.field.eligibility(actor,g,false,false)==Army.State.READY){
                free++;
                if(g.group==0)continue;
                int i=g.group-1;groups.set(i,groups.get(i)+1);
                if((options.groups()&(1<<i))!=0)people.add(g);
            }
        }
        for(var t:m.towns)if(t.occupier==0&&t.facilities()>=2&&!t.blockedCamp())risk++;
        int page=Math.min(options.page(),Math.max(0,(points.size()-1)/MARKS));
        var current=new Options(source==null?options.source():source.place.id(),options.target(),options.via(),
            options.mission(),options.groups(),options.leader(),options.duty(),options.radius(),options.retreat(),
            options.payload(),options.flags(),page);
        var plan=new Plan();
        plan.result=Result.UNSEEN;
        Diplomacy.Declaration declaration=null;
        int stock=0;
        if(source!=null&&source.place.supply())stock=source.point.available(m);
        if(target!=null&&source!=null&&source.place.supply()&&(via!=null||options.via()<0)){
            int strength=0;
            if(target.point.kind==Kind.CAPITAL&&target.point.owner>0){
                strength=f.capitals.strength(target.point.owner);
            }else if(target.point.kind==Kind.CAMP||target.point.kind==Kind.STANDARD){
                for(var site:f.watch.chart.sites)if(site.key()==target.point.key&&site.house()!=0&&
                    (target.point.kind==Kind.CAMP||m.original(site.house())==target.point.owner)){
                    int slots=Blueprint.forSite(site).posts.size();
                    for(int i=0;i<slots;i++)if(!f.watch.book.depleted(site.key()*20+i,f.world.getGameTime()))strength++;
                }
            }
            plan=Expedition.quote(m,actor.getUUID(),options.duty(),source.point,target.point,via==null?null:via.point,people,
                options.leader(),options.has(PERSONAL),options.has(STATION),options.has(ENGAGE),
                options.radius(),options.retreat(),options.payload(),strength);
            if(plan.result==Result.DECLARE){
                declaration=m.diplomacy.preview(m,target.point.owner);
                if(m.diplomacy.canDeclare(m,declaration)!=Diplomacy.Result.OK)plan.result=Result.RIGHTS;
            }
            if(!f.watch.wildEnabled())plan.result=Result.PEACE;
        }else if(target!=null&&(source==null||!source.place.supply())){
            plan.result=Result.NO_TROOPS;
            if((target.point.kind==Kind.CAPITAL||target.point.kind==Kind.STANDARD||target.point.kind==Kind.TOWN&&m.besiegeable(m.town(target.point.key)))&&
                target.point.owner>0&&options.duty()==Duty.SIEGE&&f.watch.wildEnabled()){
                declaration=m.diplomacy.preview(m,target.point.owner);
                if(m.diplomacy.canDeclare(m,declaration)==Diplomacy.Result.OK){
                    plan.to=target.point;plan.result=Result.DECLARE;
                }
            }
        }
        return new Quote(plan,current,points,List.copyOf(groups),people,free,stock,risk,declaration);
    }
    private Expedition report(int id){
        var e=army.mission(id);
        if(e==null)for(var old:army.reports)if(old.id==id)e=old;
        return e!=null&&!e.counter()?e:null;
    }
    private Page display(Visit visit,long id,Options selection,Result feedback){
        var q=prepare(visit.viewer,selection);var plan=q.plan;
        List<Place> options=q.places.stream().skip((long)q.options.page()*MARKS).limit(MARKS).map(Location::place).toList();
        var missions=new ArrayList<Integer>();
        for(var e:army.marches)if(!e.counter())missions.add(e.id);
        for(int i=army.reports.size()-1;i>=0;i--)if(!army.reports.get(i).counter())missions.add(army.reports.get(i).id);
        var detail=report(q.options.mission());
        var people=new ArrayList<Soldier>();
        Report record=null;
        if(detail!=null){
            var e=detail;
            record=new Report(e.id,e.battle,e.duty,e.stage,e.result,e.goal.name,e.turn,e.last,e.x,e.z,
                e.initial,e.held,e.spent,e.lost,e.handed,e.received,e.returned,e.supply(),e.personal,f.field.present(e,visit.viewer),
                e.sent,e.due,e.order,e.relieved||e.relayed);
            for(int i=0;i<e.members.size();i++){
                var row=e.members.get(i);
                people.add(new Soldier(row.post,row.name,row.role,row.group,(int)Math.ceil(row.health),row.arrows,
                    i==e.leader,row.injured,row.fate,row.confirmed));
            }
            visit.sequence=e.sequence;
        }else{
            for(var g:q.selected.stream().limit(SIZE).toList())
                people.add(new Soldier(g.post,g.name,g.role,g.group,(int)Math.ceil(g.health),g.arrows,
                    g.person.equals(plan.leader),!Army.fit(g.role,g.health),Fate.SERVING,0));
            visit.sequence=-1;
        }
        visit.plan=plan;visit.issued=f.world.getGameTime();visit.declaration=q.declaration;
        var to=shown(q.places,q.options.target());
        int relation=to==null||to.owner()==0?-1:m.relation(0,to.owner()).ordinal();
        int pages=Math.max(1,(q.places.size()+MARKS-1)/MARKS);
        visit.page=new Page(id,token(),m.turn,q.options,plan.result,feedback,shown(q.places,q.options.source()),
            to,shown(q.places,q.options.via()),pages,options,q.groups,q.free,q.selected.size(),plan.food,q.stock,
            plan.watches,q.free-q.selected.size(),q.risk,relation,List.copyOf(missions),record,List.copyOf(people));
        return visit.page;
    }

    private static Options withMission(Options o,int id){
        return new Options(o.source(),o.target(),o.via(),id,o.groups(),o.leader(),o.duty(),o.radius(),
            o.retreat(),o.payload(),o.flags(),o.page());
    }
    Page request(ServerPlayer p,Request req){
        var owner=p.getUUID();
        if(!f.field.allowed(p)){
            remove(owner);
            return new Page(req.id(),token(),0,Options.initial(-1,0),Result.RIGHTS,Result.RIGHTS,
                null,null,null,1,List.of(),Collections.nCopies(Army.GROUPS,0),0,0,0,0,0,0,0,-1,List.of(),null,List.of());
        }
        var v=visits.computeIfAbsent(owner,key->new Visit(p));
        if(v.viewer!=p){v=new Visit(p);visits.put(owner,v);}
        if(req.action()==Action.CLOSE){
            if(v.page!=null&&req.id()==v.page.id())remove(owner);
            return null;
        }
        long now=f.world.getGameTime();
        if(now!=v.now){v.now=now;v.reads=0;}
        if(++v.reads>6)return null;
        if(req.action()==Action.PREVIEW){v.retry=null;return display(v,req.id(),req.options(),Result.READY);}
        if(v.page==null||req.id()!=v.page.id())return null;
        if(req.equals(v.retry))return v.page;
        var options=v.page.options();
        if(req.token()!=v.page.token()||!options.equals(req.options())||now-v.issued>=600)
            return display(v,req.id(),options,Result.STALE);
        v.retry=req;
        var check=prepare(p,options);
        Result verdict=Result.STALE;
        if(req.action()==Action.DECLARE&&v.page.report()==null&&v.plan.result==Result.DECLARE&&
            check.plan.result==Result.DECLARE&&v.plan.to.matches(check.plan.to)&&
            Objects.equals(v.declaration,check.declaration)&&check.risk==v.page.risk()&&
            m.diplomacy.declare(m,v.declaration)==Diplomacy.Result.OK){
            verdict=Result.GRANTED;f.muster.recall();f.changed();f.send(p);
            if(check.plan.to.kind==Kind.CAPITAL)f.capitals.guide(p,v.declaration.other());
            else if(check.plan.to.kind==Kind.STANDARD||check.plan.to.kind==Kind.TOWN)
                f.capitals.guideFlag(p,check.plan.to.kind==Kind.TOWN?Justice.FRONTIER+check.plan.to.key:check.plan.to.key);
        }else if(req.action()==Action.ISSUE&&v.page.report()==null&&v.plan.result==Result.READY&&v.plan.matches(check.plan)){
            var e=Expedition.launch(m,check.plan);
            if(e!=null){
                if(army.capital==null){
                    var home=find(check.places,m.capital(0));if(home!=null&&home.point.kind==Kind.CAPITAL)army.capital=home.point;
                }
                army.refresh(m);verdict=Result.GRANTED;options=withMission(options,e.id);f.changed();
            }
        }else if(v.page.report()!=null){
            var e=report(options.mission());
            var signal=switch(req.action()){
                case LEAD->Signal.LEAD;
                case DELEGATE->Signal.DELEGATE;
                case RECALL->Signal.RECALL;
                case DIVERT->Signal.DIVERT;
                default->null;
            };
            if(e!=null&&e.actor.equals(owner)&&v.sequence==e.sequence&&v.page.report().stage()==e.stage&&
                signal!=null&&e.signal(m,signal,check.plan.via,f.field.present(e,p))){
                verdict=Result.GRANTED;f.changed();
            }
        }
        return display(v,req.id(),options,verdict);
    }
}
