package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import static realm.kingdoms.Works.Reason.*;

/** Signed works and reservations live in the same overworld ledger. Work is
 * sliced over already loaded sites. Workers only account for steps actually
 * performed at the depot or on site. A paused order never moves its anchor. */
public final class Works {
    static final int WORK_REACH_SQR=10;
    public enum Kind {
        HOME(14,8),GRANARY(16,8),MILL(18,10),BARRACKS(24,16),MARKET(12,6),SMITH(18,14),ROAD(0,6),
        CROFT(12,5),WOODLOT(10,8),QUARRY(16,12),
        FARM(20,7),FOREST(20,7),FORT(20,7);
        public final int wood,stone;
        Kind(int wood,int stone){this.wood=wood;this.stone=stone;}
        public boolean town(){return ordinal()>=FARM.ordinal();}
        public int purpose(){return town()?ordinal()-FARM.ordinal()+1:0;}
    }
    public enum Phase {
        DRAFT,RESERVED,LOADED,WORKING,OPEN,RETURNING,CANCELLED,LOST,REMOVING,REMOVED;
        public boolean cancellable(){return this==DRAFT||this==RESERVED||this==LOADED||this==WORKING||this==LOST;}
        public boolean schedulable(){return this==RESERVED||this==LOADED||this==WORKING||this==RETURNING||this==REMOVING;}
        public boolean adoptable(){return schedulable()||this==OPEN;}
    }
    public enum Reason {
        OK,DENIED,STALE,UNSEEN,OUTSIDE,CONTEST,PROTECTED,PRIVATE,GROUND,WATER,SLOPE,ROAD,CROP,ANIMAL,
        DANGER,OCCUPIED,BUDGET,STOCK,DEPOT,LABOUR,ROUTE,DELIVERY,CHANGED,IN_USE,PAUSED,SURVEY,WITHDRAWN,
        SHORT,SERVICE,EXPIRED,CAPACITY,UPGRADE,SUPPLIES,PEOPLE,WAIT,PREVIOUS,NO_SITE,HELD,IN_TRANSIT,
        CAMP_SLOPE,CAMP_WATER,CAMP_ALTITUDE,SURVEY_LIMIT,NO_SUPPLY_LINE,TOO_CLOSE,RIVAL_SEAT,UNMAPPED,PARCEL_TAKEN,REBUILDABLE,REBUILD_ALLOWED,SAVING,FETCHING
    }
    record Check(Reason reason,BlockPos pos){
        boolean ok(){return reason==OK;}
    }
    public record Draft(Kind kind,int x,int y,int z,int turn,int hands,int budget,int parent){
        public Draft {
            if(kind==null||Math.abs((long)x)>29_999_900||Math.abs((long)z)>29_999_900||y< -2048||y>2048||
                turn<0||turn>3||hands<1||hands>4||budget<0||budget>1024||parent<0||parent>1_000_000||
                parent!=0&&(kind.town()||kind==Kind.ROAD))throw new IllegalArgumentException("Invalid building draft");
        }
        public BlockPos anchor(){return new BlockPos(x,y,z);}
        public Building plan(){return new Building(kind,anchor(),turn,parent!=0);}
        public int wood(){return parent==0?kind.wood:Math.max(1,kind.wood/3);}
        public int stone(){return parent==0?kind.stone:Math.max(1,kind.stone/3);}
        public int cost(){return wood()+stone();}
    }
    static final class Order {
        int id,edition=Building.EDITION,site,turn,x,y,z,hands,budget,parent,revision,cursor,priority,wood,stone,work;
        UUID signer;
        List<UUID> crew=new ArrayList<>();
        Kind kind;
        long seal,from,block,at,footings;
        boolean paused,tampered,delegated;
        Phase phase=Phase.DRAFT;
        Reason why=OK;
        transient Building building;
        transient BlockPos lastStep;
        transient long walkingUntil;
        Reason report(long now){
            if(why!=ROUTE||now>=walkingUntil||paused)return why;
            return phase==Phase.RESERVED?FETCHING:IN_TRANSIT;
        }
        boolean blocked(long now){return paused||why!=OK&&report(now)==why;}
        Order(){}
        Order(Draft d,int site,UUID actor,long seal,int id){
            this.id=id;this.site=site;signer=actor;this.seal=seal;
            kind=d.kind;turn=d.turn;x=d.x;y=d.y;z=d.z;hands=d.hands;budget=d.budget;parent=d.parent;
        }
        // Site 0 denotes the royal works district. Census, trade and
        // warehouse addresses use the capital's actual geographic site key.
        int district(Expanse sim){return site==0?sim.capital(0):site;}
        Draft draft(){return new Draft(kind,x,y,z,turn,hands,budget,parent);}
        Building plan(){if(building==null)building=draft().plan();return building;}
        boolean active(){return phase.schedulable()||phase==Phase.LOST;}
        boolean carrying(){return phase==Phase.LOADED||phase==Phase.RETURNING&&from!=0;}
        boolean closed(){return phase==Phase.CANCELLED||phase==Phase.REMOVED;}
        String ticket(){return "build/"+id;}
        boolean valid(){
            var d=draft();
            if(delegated&&(parent!=0||kind==Kind.BARRACKS||kind==Kind.ROAD||kind.town()))return false;
            if(Long.bitCount(footings)>8||edition!=Building.EDITION||signer==null||id<=0||id>1_000_000||site<0||site>Justice.LAST_SITE||revision<0||
                parent>=id||kind.town()&&phase!=Phase.DRAFT&&phase!=Phase.CANCELLED||phase==null||why==null||crew==null||crew.size()>hands||priority<0||priority>2||
                crew.contains(null)||crew.size()!=new HashSet<>(crew).size()||cursor<0||cursor>(kind.town()?0:plan().parts.size())||
                work<0||wood<0||wood>d.wood()||stone<0||stone>d.stone())return false;
            if((phase==Phase.DRAFT||phase==Phase.RESERVED||phase==Phase.CANCELLED||phase==Phase.REMOVED||
                phase==Phase.OPEN||phase==Phase.LOST)&&(wood!=0||stone!=0))return false;
            if(phase==Phase.OPEN&&cursor!=plan().parts.size()||phase==Phase.RESERVED&&cursor!=0)return false;
            // Older readers accepted a return without a recorded courier.
            // Preserve the save. progress() holds that batch rather than
            // inventing a replacement owner for cargo already in transit.
            return !active()?crew.isEmpty():phase!=Phase.LOADED||!crew.isEmpty();
        }
    }
    static final class Register {
        int edition=1,next=1;
        List<Order> orders=new ArrayList<>();
        List<DistrictPermit> districts=new ArrayList<>();
        DistrictPermit district(int site){for(var area:districts)if(area.site==site)return area;return null;}
        Order find(int id){for(var o:orders)if(o.id==id)return o;return null;}
        static Register read(CompoundTag root){
            BookIO.require(root,Tag.TAG_BYTE_ARRAY,"Construction");
            var bytes=root.getByteArray("Construction");
            if(bytes.length>1_048_576)throw new IllegalStateException("Oversized building register");
            var raw=BookIO.json(bytes,1,"next","orders");
            if(raw.getAsJsonArray("orders").size()>256)throw new IllegalStateException("Too many building orders");
            for(var o:raw.getAsJsonArray("orders"))BookIO.object(o,"id","edition","site","kind","signer","crew","seal",
                "turn","x","y","z","hands","budget","parent","revision","cursor","priority","wood","stone","work",
                "from","block","at","paused","tampered","phase","why");
            var result=BookIO.JSON.fromJson(raw,Register.class);
            var sites=new HashSet<Integer>();
            for(var a:result.districts)if(!a.valid()||!sites.add(a.site))throw new IllegalStateException("Invalid building district");
            int last=0;var people=new HashSet<UUID>();
            for(var o:result.orders){
                if(o.id<=last||!o.valid()||o.parent!=0&&result.find(o.parent)==null)
                    throw new IllegalStateException("Bad building order "+o.id);
                for(var id:o.crew)if(!people.add(id))throw new IllegalStateException("Two building assignments");
                last=o.id;
            }
            if(result.next<=last||result.next>1_000_001)throw new IllegalStateException("Bad building sequence");
            return result;
        }
        void save(CompoundTag root){
            if(next!=1||!districts.isEmpty())root.putByteArray("Construction",BookIO.JSON.toJson(this).getBytes(StandardCharsets.UTF_8));
        }
    }
    final Frontier f;
    final Register book;
    final ServerLevel world;
    final Plots plots;
    final Expanse.Realm realm;
    final BuildingDesk desk;
    private int cycle;
    Works(Frontier front){
        f=front;world=f.world;book=f.ledger.construction;realm=f.sim.realms[0];plots=new Plots(this);desk=new BuildingDesk(this);
    }
    public static List<BlockPos> facilities(ServerLevel world,int house,Kind kind){
        var f=Watch.border(world);if(f==null||house!=0)return List.of();
        var b=f.buildings;var result=new ArrayList<BlockPos>();
        for(var o:b.book.orders)if(o.phase==Phase.OPEN&&o.kind==kind&&!o.tampered&&b.plots.owner(o.draft())==o.site){
            var plan=o.plan();
            if(!Watch.loaded(world,plan.entry,8)||!b.plots.usable(o))continue;
            result.add(kind==Kind.BARRACKS?plan.origin.at(o.parent==0?1:-1,1,1):plan.facility);
        }
        return List.copyOf(result);
    }
    boolean edited(BlockPos pos){
        if(pos.equals(plots.removing))return true;
        for(var o:book.orders)if(!o.closed()&&!o.tampered&&o.cursor!=0&&o.plan().includes(pos)){
            for(int i=0;i<o.cursor;i++)if(o.plan().parts.get(i).pos().equals(pos)){
                o.tampered=true;change(o,CHANGED,pos);break;
            }
        }
        return false;
    }
    void change(Order o,Reason why,BlockPos at){
        if(why!=ROUTE){o.lastStep=null;o.walkingUntil=0;}
        if(o.why!=why||o.block!=at.asLong()){o.why=why;o.block=at.asLong();o.revision++;}
        f.ledger.setDirty();
    }
    void phase(Order o,Phase phase){
        o.phase=phase;o.revision++;o.at=world.getGameTime();
        change(o,OK,o.draft().anchor());f.changed();
    }
    boolean occupied(UUID worker){
        for(var o:book.orders)if(o.crew.contains(worker))return true;
        return false;
    }
    private LivingEntity worker(UUID id){return world.getEntity(id) instanceof LivingEntity v&&v.isAlive()&&Life.managed(v)?v:null;}
    private boolean available(LivingEntity v){
        if(!v.isAlive()||!Parley.civilian(v)||!Life.managed(v)||v.isSleeping()||v.getHealth()<v.getMaxHealth()*.6f||
            v instanceof Mob m&&m.getTarget()!=null)return false;
        var home=f.watch.court.map.home(v);
        return home!=null&&home.house()==0;
    }
    List<LivingEntity> candidates(Draft d){
        var point=d.anchor();
        var people=new ArrayList<LivingEntity>(world.getEntitiesOfClass(Human.class,new AABB(point).inflate(110,36,110),
            v->available(v)&&!occupied(v.getUUID())));
        people.sort(Comparator.comparingDouble((LivingEntity v)->point.distToCenterSqr(v.position())).thenComparing(Entity::getUUID));
        return people;
    }
    void release(Order o,boolean carrier){
        int keep=carrier?1:0;
        while(o.crew.size()>keep){
            var v=worker(o.crew.remove(o.crew.size()-1));
            if(v!=null)Life.release(v);
        }
        f.ledger.setDirty();
    }
    // Until pickup the materials are still on site. A worker trying to
    // sleep can yield this trip, but cargo in transit belongs to its carrier.
    private static boolean restingBeforePickup(Order o,LivingEntity worker){
        return o.phase==Phase.RETURNING&&o.from==0&&worker instanceof Human h&&h.person.body.sleepy;
    }
    private int hire(Order o,List<LivingEntity> candidates){
        int needed=o.phase==Phase.RETURNING?1:o.hands;
        for(var v:candidates){
            if(o.crew.size()>=needed)break;
            if(occupied(v.getUUID())||!available(v)||restingBeforePickup(o,v))continue;
            if(Life.assign(v,o.plan().stand,140))o.crew.add(v.getUUID());
        }
        return o.crew.size();
    }
    private static Reason refusal(Survey.Refusal why){
        return switch(why){
            case NONE->OK;
            case EDGE->OUTSIDE;
            case PROTECTED->PRIVATE;
            case SLOPE->CAMP_SLOPE;
            case OVERLAP->PARCEL_TAKEN;
            case UNSURVEYED->UNMAPPED;
            case FAR->NO_SUPPLY_LINE;
            case NEAR->TOO_CLOSE;
            case RIVAL->RIVAL_SEAT;
        };
    }
    // PlotSearch visits the anchor first. Prefer a specific failure from
    // surveyed land over an unloaded candidate at the search boundary.
    static final class Search {
        Check rejected;
        int skip(Check problem){
            if(rejected==null||problem.reason==SURVEY_LIMIT&&rejected.reason!=SURVEY_LIMIT||
                (rejected.reason==OUTSIDE||rejected.reason==UNSEEN)&&problem.reason!=OUTSIDE&&problem.reason!=UNSEEN)
                rejected=problem;
            return Integer.MIN_VALUE;
        }
    }
    Draft findCamp(Draft d){return findCamp(d,new Search());}
    Draft findCamp(Draft d,Search search){
        if(!d.kind.town()||!f.sim.continent)return null;
        var survey=f.works.new CampSurvey();
        var pick=PlotSearch.camp(d.x,d.z,d.turn,(x,z)->{
            var at=new BlockPos(x,d.y,z);
            var area=f.dominion.owns(0,x,z)?plots.campGround(x,z):OUTSIDE;
            if(area!=OK)return search.skip(new Check(area,at));
            var sample=Terrain.sample(f.works,x,z);
            if(sample.issue()!=null)return search.skip(sample.issue());
            var cell=sample.cell();
            var result=f.geo.inspect(f.sim,x,z,f.ledger::reserved,cell);
            if(result.site()==null)return search.skip(new Check(refusal(result.failure()),at));
            var foundation=survey.inspect(cell,d);
            if(!foundation.ok())return search.skip(foundation);
            at=at.atY(cell.y()+1);
            if(f.watch.court.response.unsafe(at)||Watch.nearDragon(world,at,34))return search.skip(new Check(DANGER,at));
            return at.getY();
        });
        return pick==null?null:new Draft(d.kind,pick.x(),pick.y(),pick.z(),pick.facing(),d.hands,d.budget,0);
    }
    private Check camp(ServerPlayer player,Draft d,boolean sign){
        var at=d.anchor();
        var land=plots.campGround(d.x,d.z);
        if(land!=OK)return new Check(land,at);
        Survey.Cell sample=null;
        if(f.sim.continent&&f.dominion.owns(0,d.x,d.z)){
            var probe=Terrain.sample(f.works,d.x,d.z);
            if(probe.issue()!=null)return probe.issue();
            sample=probe.cell();
            var foundation=f.works.new CampSurvey().inspect(sample,d);
            if(!foundation.ok())return foundation;
            at=at.atY(sample.y()+1);
            if(f.watch.court.response.unsafe(at)||Watch.nearDragon(world,at,34))return new Check(DANGER,at);
            if(sign&&!plots.permittedCamp(player,sample))return new Check(PROTECTED,at);
        }
        var status=f.sim.pin(f.geo,f.ledger::reserved,d.x,d.z,d.kind.purpose(),d.turn,sign,sample);
        return new Check(switch(status){
            case READY->OK;case SUPPLIES->SUPPLIES;case PEOPLE->PEOPLE;
            case WAIT->WAIT;case PREVIOUS->PREVIOUS;case NO_SITE->{
                var rejection=f.geo.inspect(f.sim,d.x,d.z,f.ledger::reserved,sample).failure();
                yield rejection==Survey.Refusal.NONE?NO_SITE:refusal(rejection);
            }
            default->DENIED;
        },at);
    }
    Reason draft(ServerPlayer p,Draft d){
        int site=d.kind.town()?0:plots.owner(d);
        if(site<0)return OUTSIDE;
        if(d.kind.town()){
            var reason=plots.campArea(d.x,d.z);
            if(reason!=OK)return reason;
        }
        if(book.next>1_000_000||book.orders.size()>=256)return CAPACITY;
        book.orders.removeIf(o->o.phase==Phase.DRAFT&&o.signer.equals(p.getUUID()));
        var draft=new Order(d,site,p.getUUID(),Parley.seal(f.watch.court,site),book.next++);
        if(!Watch.loaded(world,d.anchor(),d.kind.town()?36:9))draft.why=UNSEEN;
        book.orders.add(draft);
        f.ledger.setDirty();return OK;
    }
    Check validate(ServerPlayer p,Draft d){
        if(!Parley.orders(f.watch.court,p)||!Court.actual(p))return new Check(DENIED,d.anchor());
        int bill=d.kind.town()?realm.costAt(1,2)+realm.costAt(1,3):d.cost();
        if(bill>d.budget)return new Check(BUDGET,d.anchor());
        if(d.kind.town())return camp(p,d,false);
        var check=plots.inspect(d,null);
        if(!check.ok())return check;
        return quoteLocal(d);
    }
    // FIND has already inspected this identical draft in the current handler.
    Check quoteLocal(Draft d){
        if(d.kind.town()||d.cost()>d.budget)return new Check(BUDGET,d.anchor());
        int area=plots.owner(d);if(area<0)return new Check(OUTSIDE,d.anchor());
        if(f.deposits.stopped()||realm.warehouse.inherited)return new Check(HELD,d.anchor());
        if(area==0)area=f.sim.capital(0);
        if(WarAlarm.closed(f.watch,area)||f.watch.court.response.sealed(area))return new Check(DANGER,d.anchor());
        if(book.next>1_000_000||book.orders.size()>=256)return new Check(CAPACITY,d.anchor());
        if(realm.wood<d.wood()||realm.stone<d.stone())return new Check(STOCK,d.anchor());
        if(Provision.depot(world,0,d)==null)return new Check(DEPOT,d.anchor());
        return new Check(candidates(d).size()<d.hands?LABOUR:OK,d.anchor());
    }
    Reason sign(ServerPlayer p,Draft d){return sign(p,d,false);}
    Reason sign(ServerPlayer p,Draft d,boolean local){
        var check=validate(p,d);if(!check.ok())return check.reason;
        if(d.kind.town()){
            var issued=camp(p,d,true);if(!issued.ok())return issued.reason;
            book.orders.removeIf(old->old.phase==Phase.DRAFT&&old.signer.equals(p.getUUID()));
            f.reserve();f.changed();return OK;
        }
        int site=plots.owner(d);
        var o=new Order(d,site,p.getUUID(),Parley.seal(f.watch.court,site),book.next);
        if(d.parent()==0)o.footings=plots.footings(o.plan());
        if(hire(o,candidates(d))<o.hands){release(o,false);return LABOUR;}
        var foreman=worker(o.crew.get(0));
        if(foreman==null||!plots.permitted(o.plan().parts.get(0),foreman)){release(o,false);return PROTECTED;}
        if(!realm.reserve(o.ticket(),0,d.wood(),d.stone())){release(o,false);return STOCK;}
        var depot=Provision.depot(world,0,d,o.ticket(),foreman);
        if(depot==null){realm.release(o.ticket());release(o,false);return DEPOT;}
        o.from=depot.asLong();book.next++;
        if(local)f.manager.commissioned(site,d.kind());
        if(!local)book.orders.removeIf(old->old.phase==Phase.DRAFT&&old.signer.equals(p.getUUID()));
        book.orders.add(o);phase(o,Phase.RESERVED);
        f.sim.note(0,-1,1,null,"营建令 #"+o.id+"  "+d.anchor().toShortString());
        return OK;
    }
    boolean ownsPlot(Order o){return o.kind.town()||o.site==plots.owner(o.draft());}
    boolean stamped(Order o){
        return o.signer.equals(f.watch.court.book.ruler)&&o.seal==Parley.seal(f.watch.court,o.site);
    }
    boolean authority(Order o){
        return f.sim.accepts()&&!f.watch.court.rebellion()&&stamped(o)&&ownsPlot(o);
    }
    Reason cancel(Order o){
        if(o==null||!o.phase.cancellable())return STALE;
        if(o.phase==Phase.RESERVED)realm.release(o.ticket());
        o.paused=false;
        if(o.wood!=0||o.stone!=0){
            release(o,true);phase(o,Phase.RETURNING);
        }else{release(o,false);phase(o,Phase.CANCELLED);}
        return OK;
    }
    // A loaded carrier retains custody even when asleep, injured or waiting
    // for a site to reload. Leave a healthy, active dispatch alone.
    private void keepCarrier(Order o){
        if(!o.carrying()||o.crew.isEmpty()||!(worker(o.crew.get(0)) instanceof Human h))return;
        if(o.paused||h.person.sentUntil<=world.getGameTime()+40)Life.keepCargo(h,140,o.paused);
    }
    Reason pause(Order o,boolean value){
        if(!o.phase.schedulable())return STALE;
        o.paused=value;o.revision++;
        if(value){
            release(o,o.carrying());
            keepCarrier(o);
        }
        change(o,value?PAUSED:OK,o.draft().anchor());return OK;
    }
    Reason retire(Order o){
        var reason=plots.vacant(o);
        if(reason!=OK)return reason;
        if(o.kind==Kind.MILL)realm.warehouse.mills.remove(o.plan().facility.asLong());
        release(o,false);o.cursor=0;o.tampered=false;phase(o,Phase.REMOVED);
        f.sim.note(0,-1,1,null,"注销废址 #"+o.id+"，未拆方块，未退料");
        return OK;
    }
    Reason remove(Order o){
        if(o==null||o.phase!=Phase.OPEN)return STALE;
        var ready=plots.removable(o);
        if(!ready.ok())return ready.reason();
        if(hire(o,candidates(o.draft()))==0)return LABOUR;
        phase(o,Phase.REMOVING);return OK;
    }
    void death(LivingEntity v){
        for(var o:book.orders)if(o.crew.contains(v.getUUID())){
            boolean cargo=v.getUUID().equals(o.crew.get(0))&&o.carrying();
            o.crew.remove(v.getUUID());o.revision++;
            if(cargo){
                if(o.wood>0)v.spawnAtLocation(new ItemStack(Items.OAK_LOG,o.wood));
                if(o.stone>0)v.spawnAtLocation(new ItemStack(Items.COBBLESTONE,o.stone));
                o.wood=o.stone=0;release(o,false);phase(o,Phase.LOST);
            }
            change(o,cargo?DELIVERY:LABOUR,v.blockPosition());
        }
    }
    void step(long tick){
        DistrictPermit.step(this,tick);
        if(tick%5!=0||book.orders.isEmpty())return;
        if(tick%40==0)for(var o:book.orders)keepCarrier(o);
        if(tick%40==0)for(var o:book.orders)if(o.phase==Phase.DRAFT&&o.why==UNSEEN){
            var d=o.draft();
            if(!Watch.loaded(world,d.anchor(),d.kind.town()?36:9))continue;
            var owner=f.watch.court.player(o.signer);
            if(owner!=null&&authority(o)){
                var result=validate(owner,d);
                change(o,result.reason(),result.pos());
                if(result.reason()!=UNSEEN)o.revision++;
            }
            break;
        }
        int size=book.orders.size(),start=Math.floorMod(cycle++,size);
        // Bounded, rotating slices. A blocked priority job cannot starve
        // other districts, nor scan their workers every tick.
        int available=2;
        // Every fourth slice follows the unweighted queue.
        boolean ordinary=cycle%4==0;
        for(int priority=ordinary?0:2;priority>=0&&available>0;priority--)for(int i=0;i<size&&available>0;i++){
            var o=book.orders.get((start+i)%size);
            if(f.manager.owns(o))continue;
            if(!ordinary&&o.priority!=priority||!o.phase.schedulable()||o.paused)continue;
            if(o.why!=OK&&tick-o.at<40)continue;
            if(!authority(o)){change(o,DENIED,o.draft().anchor());continue;}
            var site=o.draft().anchor();
            if(!Watch.loaded(world,site,9)){change(o,UNSEEN,site);continue;}
            if(tick%20==0)world.sendParticles(ParticleTypes.WAX_ON,site.getX()+.5,site.getY()+1,site.getZ()+.5,4,.5,.5,.5,0);
            available--;o.at=tick;
            int district=o.district(f.sim);
            if(f.watch.court.response.unsafe(site)||Watch.nearDragon(world,site,16)||
                o.delegated&&(WarAlarm.closed(f.watch,district)||f.watch.court.response.sealed(district))){
                change(o,DANGER,site);continue;
            }
            progress(o,tick);
        }
    }
    private static boolean near(LivingEntity v,BlockPos where){
        return where.distToCenterSqr(v.position())<=WORK_REACH_SQR;
    }
    private boolean arrive(Order o,LivingEntity v,BlockPos destination){
        if(v==null||!available(v)||!Life.assign(v,destination,140)){change(o,LABOUR,destination);return false;}
        if(!near(v,destination)){
            // A 40-tick route check also runs during a healthy journey.
            // Count measured movement, not an outstanding path request.
            var pos=v.blockPosition();
            if(o.lastStep!=null&&(pos.getX()!=o.lastStep.getX()||pos.getZ()!=o.lastStep.getZ()))
                o.walkingUntil=world.getGameTime()+80;
            o.lastStep=pos;
            change(o,ROUTE,destination);return false;
        }
        return true;
    }
    private void returned(Order o,BlockPos at,int before){
        // Two partial deliveries can have the same address and SHORT
        // reason. A changed balance still invalidates the previous receipt.
        if(o.wood+o.stone!=before){o.revision++;f.changed();}
        if(o.wood+o.stone>0){change(o,SHORT,at);return;}
        release(o,false);phase(o,Phase.CANCELLED);
    }
    private boolean blockedDoor(long at,LivingEntity carrier){
        return Provision.gate(world,carrier,BlockPos.of(at))==null;
    }
    private void missingDepot(Order o,BlockPos site){
        var old=BlockPos.of(o.from);
        var why=o.from==0?DEPOT:f.deposits.held(o.from)||realm.blocked(o.ticket())?HELD:
            !Watch.loaded(world,old,2)?UNSEEN:DEPOT;
        change(o,why,o.from==0?site:old);
    }
    private void refund(Order o,LivingEntity worker){
        var site=o.draft().anchor();
        if(f.deposits.stopped()){change(o,HELD,site);return;}
        var t=o.delegated&&o.site>Justice.FRONTIER?f.sim.town(o.site-Justice.FRONTIER):null;
        var local=t!=null&&t.occupier==0&&t.lord==0&&!t.fallen()&&!f.watch.court.stopped(t)?t.local:null;
        if(o.from==0&&!arrive(o,worker,o.plan().stand))return;
        int before=o.wood+o.stone;
        // A carried batch belongs to its carrier. A lost, locked or
        // inaccessible receiving bay can change the address, never the batch.
        var old=BlockPos.of(o.from);
        var a=o.from==0?null:Granary.at(f,old);
        if(a==null||a.house()!=0||a.owner()!=realm&&(a.owner()!=local||a.bay().site!=o.site)||
            f.deposits.held(o.from)||!a.open()||blockedDoor(o.from,worker)||f.watch.court.response.unsafe(old)){
            a=Provision.closest(f,realm,site,0,false,pos->blockedDoor(pos,worker));
            if(a==null&&local!=null)a=Provision.closest(f,local,site,0,false,pos->blockedDoor(pos,worker));
            if(a==null){
                if(local!=null&&local.warehouse.bays.isEmpty()&&o.from==0){
                    // Before the town's first depot, accept only a physical
                    // handover at the signed worksite into its founding stores.
                    o.wood-=local.accept(2,o.wood,o.ticket()+" 退料");
                    o.stone-=local.accept(3,o.stone,o.ticket()+" 退料");
                    returned(o,o.plan().stand,before);return;
                }
                missingDepot(o,site);return;
            }
            if(a.house()!=0||a.owner()!=realm&&a.bay().site!=o.site){change(o,DEPOT,site);return;}
            o.from=a.bay().at;f.changed();
        }
        var at=a.pos();
        if(!arrive(o,worker,at))return;
        if(!(worker instanceof Mob mob)||!Provision.arrived(world,mob,at)){change(o,ROUTE,at);return;}
        o.wood-=a.store().put(a.owner(),a.bay(),2,o.wood,o.ticket()+" 退料");
        o.stone-=a.store().put(a.owner(),a.bay(),3,o.stone,o.ticket()+" 退料");
        returned(o,at,before);
    }
    private void progress(Order o,long tick){
        var d=o.draft();var plan=o.plan();var site=d.anchor();
        boolean carrying=o.carrying();
        if(carrying&&o.crew.isEmpty()){change(o,HELD,site);return;}
        if(o.phase==Phase.RETURNING&&o.crew.size()>1)release(o,true);
        o.crew.removeIf(id->!(carrying&&id.equals(o.crew.get(0)))&&worker(id)==null);
        if(!o.crew.isEmpty()&&restingBeforePickup(o,worker(o.crew.get(0))))release(o,false);
        if(o.crew.isEmpty()||o.phase!=Phase.RETURNING&&o.crew.size()<o.hands&&tick%100==0)hire(o,candidates(d));
        if(o.crew.isEmpty()){change(o,LABOUR,site);return;}
        var first=worker(o.crew.get(0));
        if(o.phase!=Phase.WORKING)for(int i=1;i<o.crew.size();i++){
            var helper=worker(o.crew.get(i));
            if(helper!=null&&available(helper))Life.assign(helper,plan.stand,140);
        }
        if((o.phase==Phase.RESERVED||o.phase==Phase.RETURNING)&&
            (first==null||!available(first)||!Life.fit(first))){
            change(o,LABOUR,site);return;
        }
        if(o.phase==Phase.RETURNING){
            refund(o,first);return;
        }
        if(o.phase==Phase.RESERVED){
            var check=plots.inspect(d,o);
            if(!check.ok()){change(o,check.reason,check.pos);return;}
            var at=Provision.depot(world,0,d,o.ticket(),first);
            if(at==null){missingDepot(o,site);return;}
            o.from=at.asLong();
            if(!arrive(o,first,at))return;
            if(!(first instanceof Mob mob)||!Provision.arrived(world,mob,at)){change(o,ROUTE,at);return;}
            if(!realm.collect(o.ticket(),"领料")){change(o,HELD,at);return;}
            o.wood=d.wood();o.stone=d.stone();phase(o,Phase.LOADED);return;
        }
        if(o.phase==Phase.LOADED){
            if(!arrive(o,first,plan.stand))return;
            o.from=0;phase(o,Phase.WORKING);return;
        }
        if(o.phase==Phase.REMOVING){
            if(!arrive(o,first,plan.stand))return;
            var check=plots.remove(o);
            if(!check.ok()){change(o,check.reason,check.pos);return;}
            if(o.cursor==0){release(o,false);phase(o,Phase.REMOVED);}
            return;
        }
        if(o.phase!=Phase.WORKING)return;
        int previous=o.cursor;
        // Renew everyone before a single obstructed block can end this slice.
        var builders=new ArrayList<LivingEntity>(o.crew.size());
        for(var id:o.crew){
            var v=worker(id);
            if(v!=null&&available(v)&&Life.assign(v,plan.stand,140)&&near(v,plan.stand))builders.add(v);
        }
        for(var v:builders){
            if(o.cursor<plan.parts.size()){
                var part=plan.parts.get(o.cursor);
                var why=plots.place(o,part,v);
                if(why!=OK){
                    // A worker can be within delivery reach while their hitbox
                    // clips the next front step. Keep the veto and clear the cell.
                    if(why==ANIMAL){
                        var cell=new net.minecraft.world.phys.AABB(part.pos());
                        if(part.pos().getY()==o.y&&(o.footings&plan.bit(part.pos()))!=0)
                            cell=cell.expandTowards(0,-1,0);
                        for(var member:o.crew)if(worker(member) instanceof Human h&&
                            h.getBoundingBox().intersects(cell)&&h.person.assigned==plan.stand.asLong()&&
                            h.getNavigation().isDone()&&h.day.canAdjust(h,world.getGameTime()))
                            f.watch.streets.clearStep(f.watch,h,plan,cell);
                    }
                    change(o,why,part.pos());return;
                }
                v.swing(InteractionHand.MAIN_HAND,true);recordPart(o,part);
            }
            if(o.cursor==plan.parts.size()){
                if(!plots.usable(o)){change(o,SERVICE,plan.facility);return;}
                open(o);return;
            }
        }
        if(previous==o.cursor)change(o,ROUTE,plan.stand);
    }
    void recordPart(Order o,Building.Part part){
        var d=o.draft();int total=o.plan().parts.size();
        o.cursor++;o.work++;o.revision++;
        o.wood=d.wood()-spent(d.wood(),o.cursor,total);
        o.stone=d.stone()-spent(d.stone(),o.cursor,total);
        change(o,OK,part.pos());
    }
    void open(Order o){
        release(o,false);phase(o,Phase.OPEN);
        if(o.delegated)f.sim.steward.completed++;
        f.sim.note(0,-1,1,null,(o.delegated?"托管营建 #":"营建令 #")+o.id+" 验收启用 "+o.draft().anchor().toShortString());
    }
    static int spent(int cost,int cursor,int total){return cursor==0?0:(cost*cursor+total-1)/total;}
}
