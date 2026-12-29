package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import static realm.kingdoms.Works.*;
import static realm.kingdoms.Stewardship.*;

/** One expedited job per kingdom. Tickets are transient, have their own
 * expiry and never use a synchronous chunk request to find a work site. */
final class Steward {
    private static final TicketType<ChunkPos> LEASE=TicketType.create("dragonhold_steward",
            Comparator.comparingLong((ChunkPos pos)->pos.toLong()),100);
    private final Frontier f;
    private final Map<Integer,Long> retry=new HashMap<>();
    private final Map<Integer,Integer> plots=new HashMap<>();
    private ChunkPos chunk;
    private BlockPos center;
    private int radius,site,next,attempt,rank,previousRank;
    private long expiry,nextTry;
    private Order job;
    private Task task;
    private DistrictPermit district;
    private boolean preferRank=true;
    Steward(Frontier f){this.f=f;}
    private Stewardship state(){return f.sim.steward;}
    private int reviewed=-1,orderTurn=-1;
    private boolean reviewedReady;
    private final Set<Integer> funded=new HashSet<>();
    private boolean stopped(){
        return f.deposits.stopped()||f.sim.realms[0].warehouse.inherited||unsafe(f.sim.capital(0))||
            !f.sim.controlsHome(0);
    }
    private boolean unsafe(int district){
        return WarAlarm.closed(f.watch,district)||f.watch.court.response.sealed(district);
    }
    void configure(ServerPlayer p,int expected,int mode,int scope,int mask,int budget,int goal,int rebuild,long seal){
        if(!f.allowed(p))return;
        var court=f.watch.court;
        court.recognize(p);f.govern();
        var s=state();
        if(!p.getUUID().equals(court.book.ruler))return;
        // Revocation remains available to the reigning issuer during unrest.
        boolean eligible=Court.actual(p)&&Parley.orders(court,p);
        if(rebuild!=0){
            var o=f.buildings.book.find(rebuild);
            if(approve(p,expected,o,seal))f.changed();
        }else if(seal==Parley.seal(court,0)&&s.configure(p.getUUID(),eligible,expected,mode,scope,mask,budget,goal)){
            stop();retry.clear();reviewed=-1;f.changed();
        }
        f.send(p);
    }
    boolean approve(ServerPlayer p,int expected,Order o,long seal){
        var s=state();
        if(expected!=s.revision||s.revision==Integer.MAX_VALUE||!p.getUUID().equals(s.issuer)||
           !Court.actual(p)||!Parley.orders(f.watch.court,p)||o==null||seal!=Parley.seal(f.watch.court,o.site)||!rebuildable(o))return false;
        s.rebuild.removeIf(grant->grant.order()==o.id);
        s.rebuild.add(new Rebuild(o.id,seal));
        s.revision++;nextTry=0;retry.remove(o.site);return true;
    }
    private boolean currentDistrict(Order o){
        var c=f.watch.court;
        return state().issuer!=null&&state().issuer.equals(c.book.ruler)&&f.sim.accepts()&&!c.rebellion()&&
            !stopped()&&local(o.site)&&o.site==f.buildings.plots.owner(o.draft());
    }
    boolean approved(Order o){
        return currentDistrict(o)&&state().rebuild.contains(new Rebuild(o.id,Parley.seal(f.watch.court,o.site)));
    }
    boolean rebuildable(Order o){
        if(!o.closed()||!o.delegated||!currentDistrict(o)||approved(o))return false;
        for(var other:f.buildings.book.orders)if(other.site==o.site&&other.kind==o.kind&&
            (!other.closed()||other.delegated&&other.id>o.id))return false;
        return true;
    }
    private boolean suppressed(Order retired){
        if(!retired.closed())return true;
        if(!retired.delegated)return false;
        for(var grant:state().rebuild){
            var permit=f.buildings.book.find(grant.order());
            if(permit!=null&&permit.id>=retired.id&&permit.site==retired.site&&permit.kind==retired.kind&&
                grant.seal()==Parley.seal(f.watch.court,retired.site)&&currentDistrict(permit))return false;
        }
        return true;
    }
    void review(){
        var s=state();
        if(!s.running)return;
        boolean ready=s.readyToSave(f.sim);
        if(reviewed==f.sim.turn&&reviewedReady==ready)return;
        reviewed=f.sim.turn;reviewedReady=ready;
        int parcel=0;
        if(ready){
            var target=f.geo.seek(f.sim,0,0,f.ledger::reserved);
            if(target!=null)parcel=target.cell().key()+1;
            else if(f.geo.scouting)parcel=SURVEYING;
        }
        if(s.review(f.sim,parcel))f.changed();
    }
    private void budgetTurn(){
        if(f.sim.turn!=orderTurn){orderTurn=f.sim.turn;funded.clear();}
    }
    boolean commissioned(int id){budgetTurn();return funded.contains(id);}
    void commissioned(int id,Kind kind){
        budgetTurn();funded.add(id);
        state().rebuild.removeIf(k->{
            var o=f.buildings.book.find(k.order());
            return o!=null&&o.site==id&&o.kind==kind;
        });
    }
    private boolean home(ServerPlayer p){
        if(!f.world.players().contains(p))return false;
        var map=f.watch.court.map;
        int x=p.getBlockX(),z=p.getBlockZ();
        for(var place:map.sites.values())if(place.house()==0&&map.contains(place,x,z))return true;
        // The meeting place of a generated world is deliberately not a
        // residence. Use its construction boundary only for the travel test.
        var seat=seat();
        return seat!=null&&Math.max(Math.abs((long)x-seat.x()),Math.abs((long)z-seat.z()))<=seat.envelope();
    }
    private Site seat(){
        for(var a:f.watch.chart.sites)if(a.key()==f.sim.capital(0))return a;
        return null;
    }
    private void lease(BlockPos at,int radius,long now){
        this.center=at;this.radius=radius;chunk=new ChunkPos(at);
        expiry=now+400;attempt=0;refresh();
    }
    private void refresh(){f.world.getChunkSource().addRegionTicket(LEASE,chunk,radius,chunk);}
    private void release(){
        if(chunk!=null)f.world.getChunkSource().removeRegionTicket(LEASE,chunk,radius,chunk);
        chunk=null;center=null;rank=0;job=null;task=null;district=null;
    }
    void stop(){release();state().reset();nextTry=0;}
    private void finish(long now,int reason,int cooldown){
        if(cooldown>0)retry.put(site,now+cooldown);
        release();nextTry=now+40;state().status=reason;
    }
    boolean owns(Order o){return job==o&&state().running;}
    boolean working(Expanse.Town t){return rank!=0&&rank==t.id&&state().running;}
    void tick(long now){
        var s=state();
        if(s.mode==OFF){if(chunk!=null)stop();return;}
        if(stopped()){
            if(chunk!=null)release();
            s.reset();s.status=SAFE;return;
        }
        var p=f.world.getServer().getPlayerList().getPlayer(s.issuer);
        boolean eligible=p!=null&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isCreative()&&Court.owner(p)&&
            s.issuer.equals(f.watch.court.book.ruler)&&!f.watch.court.rebellion()&&f.sim.accepts();
        if(!s.tick(p==null?null:p.getUUID(),eligible,eligible&&s.mode==AWAY&&home(p))){
            if(chunk!=null)release();
            s.status=eligible?WAIT:SAFE;return;
        }
        if(reviewed!=f.sim.turn)review();
        if(chunk==null){
            if(now>=nextTry&&now%20==0)select(now);
            return;
        }
        if(rank!=0){
            var t=f.sim.town(rank);
            if(t!=null&&t.made>previousRank&&t.occupier==0&&t.lord==0){
                s.ranks+=t.made-previousRank;f.changed();finish(now,DONE,0);return;
            }
            if(!paidRank(f.sim,t)||unsafe(site)||t.x!=center.getX()||t.z!=center.getZ()||f.watch.court.stopped(t)){
                finish(now,SAFE,600);return;
            }
        }
        if(now>=expiry){finish(now,BLOCKED,600);return;}
        if(now%40==0)refresh();
        if(rank!=0||now%f.sim.realms[0].stewardInterval()!=0)return;
        if(!Watch.loaded(f.world,center,9))return;
        if(job!=null)advance(p,now);
        else search(p,now);
    }
    private boolean chooseRank(long now){
        if(!state().covers(false))return false;
        for(var t:f.sim.towns){
            int id=Justice.FRONTIER+t.id;
            if(now<retry.getOrDefault(id,0L)||!paidRank(f.sim,t)||unsafe(id)||f.watch.court.stopped(t))continue;
            var at=new BlockPos(t.x,t.y,t.z);
            if(f.near(at,81)||!f.world.getWorldBorder().isWithinBounds(at))continue;
            site=id;rank=t.id;previousRank=t.made;lease(at,3,now);
            state().status=BUSY;preferRank=false;return true;
        }
        return false;
    }
    private boolean local(int id){
        if(id==0)return seat()!=null;
        var t=f.sim.town(id-Justice.FRONTIER);
        return autonomous(f.sim,t)&&!unsafe(id)&&!f.watch.court.stopped(t);
    }
    boolean handles(int id,Kind kind){
        if(!state().running||!state().covers(id==0)||!local(id)||!state().permits(taskFor(kind)))return false;
        // The steward supplies a missing facility. A new, bounded district
        // permit can request an additional one when an old one is already open.
        for(var o:f.buildings.book.orders)if(o.site==id&&o.kind==kind&&o.phase==Phase.OPEN)return false;
        return true;
    }
    Reason districtHold(int id,Kind kind){
        if(kind.wood+kind.stone>state().budget)return Reason.BUDGET;
        for(var o:f.buildings.book.orders)if(o.site==id&&o.kind==kind&&o.closed()&&suppressed(o))
            return Reason.REBUILDABLE;
        return Reason.WAIT;
    }
    private boolean signed(Order o){
        if(o.paused||o.tampered||o.parent!=0||o.phase!=Phase.WORKING&&o.phase!=Phase.RESERVED||
           !state().covers(o.site==0)||!state().permits(taskFor(o.kind))||
           !o.signer.equals(state().issuer)||!f.buildings.authority(o))return false;
        if(o.site!=0){
            var t=f.sim.town(o.site-Justice.FRONTIER);
            if(t==null||t.lord!=0||t.occupier!=0||t.fallen()||t.invalidWork()||f.sim.contest(t.id)!=null||
               unsafe(o.site)||f.watch.court.stopped(t))return false;
        }
        return o.delegated||!f.near(o.draft().anchor(),81);
    }
    private void select(long now){
        review();
        var s=state();var book=f.buildings.book;
        if(preferRank&&chooseRank(now))return;
        preferRank=true;
        // A reserved batch or a delivered batch can change hands. Material
        // actually carried by an entity stays on its original dispatch.
        for(var o:book.orders){
            if(now<retry.getOrDefault(o.site,0L)||!signed(o))continue;
            site=o.site;task=taskFor(o.kind);job=o;lease(o.draft().anchor(),1,now);s.status=BUSY;return;
        }
        if(chooseRank(now))return;
        nextTry=now+100;
        if(f.watch.court.response.sealed(f.sim.capital(0))){s.status=SAFE;return;}
        if(book.orders.size()>=256||book.next>1_000_000){s.status=FULL;return;}
        int reason=DONE,count=f.sim.towns.size()+1;
        for(int i=0;i<Math.min(12,count);i++){
            int n=Math.floorMod(next++,count),id=n==0?0:Justice.FRONTIER+n;
            if(!s.covers(id==0)||!local(id)||commissioned(id))continue;
            if(now<retry.getOrDefault(id,0L)){reason=BLOCKED;continue;}
            var area=book.district(id);
            if(area!=null&&(!area.ruler.equals(s.issuer)||area.seal!=Parley.seal(f.watch.court,id))){reason=SAFE;continue;}
            int present=0;boolean busy=false;
            for(var o:book.orders)if(o.site==id){
                var kind=taskFor(o.kind);
                // Remember even a cancelled or removed entrusted project.
                if(kind!=null&&(area==null||o.phase!=Phase.DRAFT)&&suppressed(o))present|=1<<kind.ordinal();
                if(o.active())busy=true;
            }
            if(busy){reason=BLOCKED;continue;}
            if(area!=null&&area.mask!=0)reason=LIMITED;
            var choices=area==null&&s.goal!=LEGACY?needs(id):List.of(Task.values());
            boolean shopMissing=s.permits(Task.MARKET)&&(present&(1<<Task.MARKET.ordinal()))==0||
                s.permits(Task.SMITH)&&(present&(1<<Task.SMITH.ordinal()))==0;
            if(area==null&&s.goal!=LEGACY&&shopMissing&&!choices.contains(Task.MARKET)&&reason==DONE)reason=ATTENDANT;
            for(var type:choices){
                if(!s.permits(type)||(present&(1<<type.ordinal()))!=0)continue;
                Kind k=kindFor(type);
                if(area!=null&&((area.mask&(1<<k.ordinal()))==0||area.balance<k.wood+k.stone))continue;
                int check=s.check(f.sim,type,id==0,k.wood,k.stone);
                if(check!=WAIT){reason=check;continue;}
                BlockPos at=location(id,area);
                if(at==null||!f.world.getWorldBorder().isWithinBounds(at)){reason=BLOCKED;continue;}
                site=id;task=type;district=area;lease(at,1,now);s.status=SEARCH;return;
            }
        }
        s.status=reason;
    }
    static Task taskFor(Kind kind){
        return switch(kind){
            case CROFT->Task.CROFT;case WOODLOT->Task.WOODLOT;case QUARRY->Task.QUARRY;
            case GRANARY->Task.GRANARY;case MILL->Task.MILL;case HOME->Task.HOME;
            case MARKET->Task.MARKET;case SMITH->Task.SMITH;
            case ROAD,BARRACKS,FARM,FOREST,FORT->null;
        };
    }
    static Kind kindFor(Task task){return Kind.valueOf(task.name());}
    // An occupation is not a demand. Check the district's real processing
    // capacity and whether a new shop can actually be staffed.
    List<Task> needs(int id){return needs(id,true);}
    List<Task> needs(int id,boolean survey){
        var m=f.sim;var r=m.realms[0];
        int area=id==0?m.capital(0):id;
        var town=id==0?null:m.town(id-Justice.FRONTIER);
        var store=Provision.owner(f,area);
        if(store==null)return List.of();
        var cap=LocalEconomy.capacity(f,area,store,town,survey);
        var tasks=new ArrayList<Task>();
        boolean depot=false;int wheat=0;
        for(var b:store.warehouse.bays)if(b.site==area&&!b.closed()){
            depot=true;
            wheat+=store.warehouse.available(store,b,Warehouse.WHEAT);
        }
        if(!depot)tasks.add(Task.GRANARY);
        if(cap.mills()==0&&wheat>=3)tasks.add(Task.MILL);
        if(cap.farms()==0||r.grain<r.fiscal.food+12)tasks.add(Task.CROFT);
        if(r.wood<r.stone||cap.forests()==0)tasks.add(Task.WOODLOT);
        var economy=f.watch.book.people.markets.get(area);
        if(economy==null||economy.mineRights<=cap.quarries()||economy.ore>0)tasks.add(Task.QUARRY);
        if(!tasks.contains(Task.WOODLOT))tasks.add(Task.WOODLOT);
        boolean free=false,homeless=false;
        for(var person:f.watch.book.people.at(area))if(person.living()&&!person.source.startsWith("outfarm/")){
            if(person.home==0)homeless=true;
            if(person.workplace==0&&person.adult<=f.world.getGameTime()&&person.dutyUntil<=f.world.getGameTime())free=true;
        }
        if(homeless)tasks.add(Task.HOME);
        if(free){tasks.add(Task.MARKET);tasks.add(Task.SMITH);}
        return tasks;
    }
    private BlockPos location(int id,DistrictPermit area){
        int index=plots.merge(id,1,Integer::sum)-1;
        if(area!=null){
            var offset=DistrictPermit.offset(index);
            return area.center().offset(offset[0],0,offset[1]);
        }
        // Bounded rings within the capital estate or the town's civilian belt.
        int x,z;
        if(id==0){
            Site capital=seat();
            if(capital==null)return null;
            x=capital.x();z=capital.z();
        }else{
            var t=f.sim.town(id-Justice.FRONTIER);x=t.x;z=t.z;
        }
        double angle=Math.floorMod(index,32)*13*Math.PI/16;
        int r=id==0?64+32*Math.floorMod(index/32+index,6):58;
        return new BlockPos(x+(int)Math.round(r*Math.cos(angle)),64,z+(int)Math.round(r*Math.sin(angle)));
    }
    private void search(ServerPlayer p,long now){
        var w=f.buildings;var book=w.book;var s=state();
        if(!local(site)||f.watch.court.response.sealed(f.sim.capital(0))||book.district(site)!=district||book.orders.size()>=256||book.next>1_000_000||
           district!=null&&(district.seal!=Parley.seal(f.watch.court,site)||!w.plots.district(district.x,district.z))){finish(now,SAFE,100);return;}
        Kind k=kindFor(task);
        if(commissioned(site)){finish(now,BUSY,40);return;}
        for(var o:book.orders)if(o.site==site&&(o.active()||o.kind==k&&(district==null||o.phase!=Phase.DRAFT)&&suppressed(o))){
            finish(now,BLOCKED,100);return;
        }
        if(district!=null&&((district.mask&(1<<k.ordinal()))==0||district.balance<k.wood+k.stone)){
            finish(now,FUNDS,100);return;
        }
        review();
        int reason=s.check(f.sim,task,site==0,k.wood,k.stone);
        if(reason!=WAIT){finish(now,reason,0);return;}
        // Two read-only probes per slice. Do not sign on top of house roofs.
        for(int probe=0;probe<2;probe++){
            int index=attempt++;
            if(index>=(district==null?50:1)){finish(now,BLOCKED,district==null?80:40);return;}
            int x=center.getX(),z=center.getZ(),y=center.getY(),turn;
            if(district==null){
                int j=(index/2+12)%25;
                x+=(j%5-2)*2;z+=(j/5-2)*2;turn=(j+plots.get(site))&3;
                var column=f.world.getChunkSource().getChunkNow(x>>4,z>>4);
                if(column==null)continue;
                y=column.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)+1-(index&1);
                var support=f.world.getBlockState(new BlockPos(x,y-1,z));
                if(!support.is(Blocks.GRASS_BLOCK)&&!support.is(Blocks.DIRT)&&!support.is(Blocks.COARSE_DIRT)&&
                   !support.is(Blocks.PODZOL)&&!support.is(Blocks.STONE)&&!support.is(Blocks.SAND))continue;
            }else turn=district.turn;
            if(Math.abs((long)x)>29_999_900||Math.abs((long)z)>29_999_900||y< -2048||y>2048)continue;
            var d=new Draft(k,x,y,z,turn,1,s.remaining(f.sim.turn),0);
            if(w.plots.owner(d)!=site||!w.plots.inspect(d,null).ok())continue;
            var o=new Order(d,site,s.issuer,Parley.seal(f.watch.court,site),book.next);
            boolean overlap=false;
            for(var old:book.orders)if(old.phase==Phase.DRAFT&&!old.kind.town()&&old.plan().intersects(o.plan())){overlap=true;break;}
            if(overlap||!w.plots.permitted(o.plan().parts.get(0),p))continue;
            o.footings=w.plots.footings(o.plan());
            if(!s.fund(f.sim,task,site==0,d.wood(),d.stone(),o.id,x,z)){finish(now,STOCK,100);return;}
            if(district!=null){district.balance-=d.cost();district.mask&=~(1<<k.ordinal());}
            commissioned(site,k);
            o.delegated=true;o.wood=d.wood();o.stone=d.stone();
            book.next++;book.orders.add(o);w.phase(o,Phase.WORKING);
            f.sim.note(0,-1,1,null,"托管营建 #"+o.id+" "+d.anchor().toShortString());
            job=o;s.status=BUSY;expiry=now+1800;return;
        }
    }
    private void advance(ServerPlayer p,long now){
        var w=f.buildings;var o=job;var at=o.draft().anchor();
        if(!signed(o)||!Watch.loaded(f.world,at,9)||f.watch.court.response.unsafe(at)||
           Watch.nearDragon(f.world,at,16)){finish(now,SAFE,200);return;}
        var plan=o.plan();
        if(!Watch.loaded(f.world,plan.entry,10)){finish(now,BLOCKED,100);return;}
        if(o.phase==Phase.RESERVED){
            var check=w.plots.inspect(o.draft(),o);
            if(!check.ok()){w.change(o,check.reason(),check.pos());finish(now,BLOCKED,600);return;}
            if(!w.plots.permitted(plan.parts.get(0),p)){w.change(o,Reason.PROTECTED,at);finish(now,SAFE,600);return;}
            var d=o.draft();
            if(f.deposits.held(o.from)||f.watch.court.response.sealed(f.sim.capital(0))||f.watch.court.response.unsafe(BlockPos.of(o.from))||
               !w.realm.collectBuilding(o.ticket(),o.from,d.wood(),d.stone())){
                w.change(o,Reason.HELD,at);finish(now,SAFE,600);return;
            }
            o.wood=d.wood();o.stone=d.stone();o.from=0;w.phase(o,Phase.WORKING);
        }
        if(!o.crew.isEmpty())w.release(o,false);
        if(o.cursor<plan.parts.size()){
            var part=plan.parts.get(o.cursor);
            var why=w.plots.place(o,part,p);
            if(why!=Reason.OK){w.change(o,why,part.pos());finish(now,BLOCKED,600);return;}
            w.recordPart(o,part);expiry=now+400;
        }
        if(o.cursor==plan.parts.size()){
            if(!w.plots.usable(o)){w.change(o,Reason.SERVICE,plan.facility);finish(now,BLOCKED,600);return;}
            w.open(o);finish(now,DONE,0);
        }
    }
}
