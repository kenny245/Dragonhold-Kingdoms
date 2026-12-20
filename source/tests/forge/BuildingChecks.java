package realm.kingdoms;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import static realm.kingdoms.Works.*;
import realm.kingdoms.ParleyWire.Act;
import realm.kingdoms.ParleyWire.Reply;
import static realm.kingdoms.ParleyChecks.step;
import static realm.kingdoms.Works.Reason.*;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.ForgeCheck.say;

/** Controlled arrivals use a real enrolled worker, depot, slots and Forge
 * events. This fixture tests the arrival gate, not pathfinding speed. */
final class BuildingChecks {
    final Scenario s;
    final FrontierWorld x;
    final Villager worker;
    final BlockPos depot=new BlockPos(X-12,Y,Z-9);
    Works b;
    Expanse.Realm r;
    BuildingChecks(Scenario s)throws Exception{
        this.s=s;x=new FrontierWorld(s);x.prepare(X,Z,4);x.base();x.terrain();
        x.m.towns.clear();setup();
        worker=ParleyChecks.resident(s,1,1,9);arrive(depot.north());
        s.ok(Provision.register(s.w,0,depot),"public depot");
        s.ok(r.issue(0,28,13,"fixture 48/32"),"initial stock");
    }
    void setup(){
        b=x.f.buildings;r=x.m.realms[0];
        s.watch.chart.sites=List.of(new Site(0,0,X,Y,Z,0));
        for(int key:new int[]{0,3}){
            s.c.map.sites.put(key,new Justice.Place(key,0,X,Z,"Fixture"));
            s.c.map.radii.put(key,96);s.c.map.established.add(key);
        }
        s.ok(Parley.orders(s.c,s.hero),"integrated owner and mandate");
    }
    void arrive(BlockPos p){worker.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);}
    void run(int ticks){
        long now=s.w.getGameTime();
        for(int i=1;i<=ticks;i++){s.tableTime(now+i);b.step(now+i);}
    }
    Draft plan(Kind k,int dx,int dz,int facing){return new Draft(k,X+dx,Y,Z+dz,facing,1,100,0);}
    Order sign(Draft d){
        var why=b.validate(s.hero,d);
        s.ok(why.ok(),"legal "+d+" approval "+why);
        int id=b.book.next;var result=b.sign(s.hero,d);
        s.ok(result==OK,"order "+id+" signed, got "+result);
        return b.book.find(id);
    }
    void reports(){
        var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        int number=0;
        try{
            for(var book:CivicWire.Book.values()){
                var q=new CivicWire.Query(++number,book,-1,0,0);
                q.write(wire);
                s.ok(wire.readableBytes()==14&&CivicWire.Query.read(wire).equals(q),"bounded roll query");
                var report=CivicWire.read(s.hero,q);
                s.ok(report!=null&&report.allowed(),"owner in civic report");
                report.write(wire);
                s.ok(wire.readableBytes()<=5120&&CivicWire.Page.read(wire).equals(report),"bounded roll reply");
                if(book==CivicWire.Book.PEOPLE)s.ok(report.rows().stream().anyMatch(r->r.entity()==worker.getId()),"worker on the roll");
                if(book==CivicWire.Book.STORES)s.ok(report.rows().stream().anyMatch(r->r.where().equals(depot)),"actual depot on the roll");
                if(book==CivicWire.Book.RECEIPTS)s.ok(report.total()>0&&report.rows().size()<=CivicWire.SIZE,"actual flow entries");
            }
            var old=s.c.book.ruler;
            try{
                s.c.book.ruler=UUID.randomUUID();
                var q=new CivicWire.Query(89,CivicWire.Book.STORES,-1,0,0);
                var page=CivicWire.read(s.hero,q);
                s.ok(!page.allowed()&&page.rows().isEmpty()&&page.active()==0,"outgoing ruler has no private ledger");
            }finally{s.c.book.ruler=old;}
        }finally{wire.release();}
    }
    void districts(){
        s.tableTime(s.w.getGameTime()+2);
        var d=new Draft(Kind.GRANARY,X,Y,Z,0,1,24,0);
        int flags=1|(1<<(Kind.GRANARY.ordinal()+2));
        s.ok(DistrictPermit.check(b,d,1|(1<<(Kind.BARRACKS.ordinal()+2)))==DENIED,"no barracks under limited rule");
        s.ok(DistrictPermit.check(b,new Draft(Kind.HOME,X,Y,Z,0,1,23,0),flags)==BUDGET,"insufficient council funds");
        s.ok(DistrictPermit.check(b,d,63<<2)==OK,"all six kinds available to a full council");
        var q=new BuildingWire.Query(11,0,BuildingWire.Action.DISTRICT,0,0,flags,d);
        var proposal=b.desk.handle(s.hero,q);
        s.ok(proposal.proof()!=0&&r.wood==48&&b.book.district(0)==null,"an unsigned grant cannot build");
        var signed=q.signed(proposal.proof());
        var accepted=b.desk.handle(s.hero,signed);
        var area=b.book.district(0);
        s.ok(accepted.signed()&&accepted.policy()==flags&&area!=null&&b.desk.handle(s.hero,signed).equals(accepted),
            "grant replay is a receipt");
        var prior=b.book.next;
        var save=new CompoundTag();b.book.save(save);
        s.ok(Register.read(save).district(0).mask==2,"local authority survives a save");
        s.w.setBlock(d.anchor(),Blocks.CHEST.defaultBlockState(),2);
        var ruler=s.c.book.ruler;
        s.c.book.ruler=UUID.randomUUID();DistrictPermit.step(b,40);
        s.ok(b.book.next==prior&&area.hold==DENIED,"unrelated successor cannot start work");
        s.c.book.ruler=ruler;DistrictPermit.step(b,80);
        s.ok(area.hold==PRIVATE&&r.wood==48&&b.book.next==prior,"private chest, zero issued");
        DistrictPermit.step(b,120);
        var order=b.book.find(prior);
        s.ok(order!=null&&order.kind==Kind.GRANARY&&order.x==X+10&&order.z==Z&&area.mask==0&&area.balance==0&&
            r.wood==32&&r.stone==24&&s.w.getBlockState(d.anchor()).is(Blocks.CHEST),"one alternative in approved area "+area.hold);
        DistrictPermit.step(b,160);
        s.ok(b.book.next==prior+1&&b.cancel(order)==OK&&r.wood==48&&r.stone==32,"no issue twice, ordinary cancellation");
        s.w.setBlock(d.anchor(),Blocks.AIR.defaultBlockState(),2);
        var stop=new BuildingWire.Query(12,0,BuildingWire.Action.DISTRICT,0,0,2,d);
        var review=b.desk.handle(s.hero,stop);
        s.ok(b.desk.handle(s.hero,stop.signed(review.proof())).signed()&&b.book.district(0)==null,"return to direct rule");
        say("District: no unsigned spending, term boundary, whitelist, private plot, real reservation, revoke and reload PASS");
    }
    void signatures(){
        var d=plan(Kind.GRANARY,0,0,0);
        var q=new BuildingWire.Query(3,0,BuildingWire.Action.SIGN,0,0,0,d);
        var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            q.write(wire);s.ok(wire.readableBytes()==44&&BuildingWire.Query.read(wire).equals(q),"signed draft wire");
            var view=b.desk.handle(s.hero,q);
            s.ok(view.proof()!=0&&r.wood==48&&r.held(2)==0,"quote without stock mutation");
            view.write(wire);s.ok(wire.readableBytes()<=128&&BuildingWire.Page.read(wire).equals(view),"bounded building report");
            r.issue(0,1,0,"another order");
            s.ok(b.desk.handle(s.hero,q.signed(view.proof())).result()==STALE,"stale stock revision blocked");
            r.accept(2,1,"return");
            view=b.desk.handle(s.hero,q);
            var forged=new BuildingWire.Query(3,view.proof(),BuildingWire.Action.SIGN,0,0,0,plan(Kind.MILL,0,0,3));
            s.ok(b.desk.handle(s.hero,forged).result()==EXPIRED&&b.book.orders.isEmpty(),"proof binds kind and orientation");
            s.tableTime(s.w.getGameTime()+1);
            view=b.desk.handle(s.hero,q);var signed=q.signed(view.proof());
            var receipt=b.desk.handle(s.hero,signed);
            s.ok(receipt.signed()&&receipt.order()>0&&receipt.equals(b.desk.handle(s.hero,signed))&&
                r.wood==32&&r.stone==24&&b.book.orders.size()==1,"one order and replayable receipt");
            s.ok(b.cancel(b.book.find(receipt.order()))==OK&&r.wood==48&&r.stone==32,"unspent issue cancelled");
            view=b.desk.handle(s.hero,q);
            b.desk.handle(s.hero,new BuildingWire.Query(3,0,BuildingWire.Action.CLOSE,0,0,0,d));
            s.ok(b.desk.handle(s.hero,q.signed(view.proof())).result()==EXPIRED,"closed quote no longer signable");
            q.write(wire);wire.writeByte(0);
            try{BuildingWire.Query.read(wire);throw new AssertionError("overlong draft");}catch(IllegalArgumentException expected){}
        }finally{wire.release();}
        say("BLD-04/UI-08 44-byte draft, no remote grant, stale revision, swapped plan, close, single receipt");
    }
    void placement()throws Exception{
        for(var k:Kind.values())if(!k.town())for(int face=0;face<4;face++){
            var plan=new Building(k,new BlockPos(-16,65,-31),face,false);
            var locations=new HashSet<BlockPos>();
            for(var p:plan.parts)s.ok(plan.includes(p.pos())&&locations.add(p.pos()),"no duplicate at "+p.pos());
            s.ok(plan.includes(plan.entry)&&plan.includes(plan.facility)&&!plan.includes(plan.stand),"rotated footprint");
        }
        var d=plan(Kind.GRANARY,0,0,0);var at=d.anchor();
        var beforePreview=BookIO.JSON.toJson(b.book);
        s.ok(b.validate(s.hero,d).ok()&&beforePreview.equals(BookIO.JSON.toJson(b.book))&&r.wood==48&&r.stone==32,
            "free preview keeps all prior receipts");
        for(var block:List.of(Blocks.CHEST,Blocks.FARMLAND,Blocks.WATER,Blocks.DIRT_PATH,Blocks.OAK_LOG)){
            s.w.setBlock(at,block.defaultBlockState(),2);
            s.ok(!b.validate(s.hero,d).ok()&&s.w.getBlockState(at).is(block),"protected "+block);
        }
        s.w.setBlock(at,Blocks.AIR.defaultBlockState(),2);
        Consumer<BlockEvent.EntityPlaceEvent> protect=e->{if(e.getEntity()==worker)e.setCanceled(true);};
        MinecraftForge.EVENT_BUS.addListener(protect);
        try{s.ok(b.sign(s.hero,d)==PROTECTED&&r.wood==48&&r.stone==32,"mod veto before debit");}
        finally{MinecraftForge.EVENT_BUS.unregister(protect);}
        var o=sign(d);
        s.ok(r.wood==32&&r.stone==24&&r.physical(2)==48&&r.physical(3)==32,"reserved in depot");
        s.ok(b.sign(s.hero,d)==OCCUPIED&&b.sign(s.hero,plan(Kind.HOME,13,0,1))==LABOUR,"plot and worker exclusive");
        s.ok(b.cancel(o)==OK&&r.wood==48&&r.stone==32&&b.cancel(o)==STALE,"unopened order restores stock once");
        o=sign(d);arrive(at.east(9));run(60);
        s.ok(o.phase==Phase.RESERVED&&r.physical(2)==48,"no remote loading");
        arrive(depot.north());run(60);
        s.ok(o.phase==Phase.LOADED&&r.physical(2)==32&&o.wood==16,"at depot, no remote construction "+o.phase+"/"+o.why);
        arrive(o.plan().stand);run(45);
        s.ok(o.phase==Phase.WORKING,"arrived");
        var next=o.plan().parts.get(o.cursor).pos();int cursor=o.cursor;
        s.w.setBlock(next,Blocks.CHEST.defaultBlockState(),2);run(55);
        s.ok(o.cursor==cursor&&o.why==PRIVATE&&s.w.getBlockState(next).is(Blocks.CHEST),"late chest preserved");
        int serial=o.id;
        x.saveAndReturn();setup();o=b.book.find(serial);
        s.ok(o.cursor==cursor&&o.why==PRIVATE&&o.draft().equals(d)&&r.wood==32,"saved site and cursor");
        s.w.setBlock(next,Blocks.AIR.defaultBlockState(),2);
        var cow=EntityType.COW.create(s.w);cow.moveTo(next.getX()+.5,next.getY(),next.getZ()+.5,0,0);
        s.ok(s.w.addFreshEntity(cow),"cow");run(55);
        s.ok(o.cursor==cursor&&o.why==ANIMAL,"living obstruction");cow.discard();
        int safety=0;
        while(o.wood>6&&safety++<200)run(5);
        s.ok(o.wood==6&&o.stone==3&&o.cursor>cursor,"10/5 consumed, got "+o.wood+"/"+o.stone+" "+o.why);
        s.ok(b.cancel(o)==OK&&r.wood==32&&r.stone==24,"no refund before return");
        run(10);arrive(depot.north());run(60);
        s.ok(o.phase==Phase.CANCELLED&&r.wood==38&&r.stone==27,"partial refund "+o.phase+" "+r.balance());
        say("BLD-01/02/03/04 footprint, protected plot, worker and cargo, loaded site, animal, withdrawal 48/32 -> 38/27");
    }
    void facilities(){
        var kinds=List.of(Kind.GRANARY,Kind.HOME,Kind.MILL,Kind.MARKET,Kind.BARRACKS,Kind.SMITH,Kind.ROAD);
        r.accept(2,150,"fixture timber");r.accept(3,100,"fixture rock");
        int i=0;
        for(var k:kinds){
            var d=plan(k,-20+13*(i%4),i<4?16:-19,i%4);i++;
            arrive(depot.north());var o=sign(d);run(10);
            s.ok(o.phase==Phase.LOADED,"physical withdrawal "+k+" "+o.why);
            arrive(o.plan().stand);run(60);int cursor=o.cursor;
            s.ok(b.pause(o,true)==OK,"pause");run(100);
            s.ok(o.cursor==cursor&&b.pause(o,false)==OK,"paused cursor");
            run(1500);
            s.ok(o.phase==Phase.OPEN&&Works.facilities(s.w,0,k).size()==1,"commissioned "+k+" "+o.why+" "+o.cursor+" "+BlockPos.of(o.block));
            var facility=o.plan().facility;
            if(k==Kind.GRANARY){
                var slot=Granary.at(x.f,facility);
                s.ok(slot!=null&&slot.count(Warehouse.WHEAT)==0,"empty real store");
                s.ok(slot.store().put(r,slot.bay(),Warehouse.WHEAT,4,"test delivery")==4&&slot.count(Warehouse.WHEAT)==4,"branch delivery");
                s.ok(b.plots.removable(o).reason()==IN_USE,"cannot dismantle stocked depot");
            }
            if(k==Kind.MILL)s.ok(r.warehouse.mills.contains(facility.asLong()),"mill active");
            if(k==Kind.HOME){
                s.ok(s.w.getBlockState(facility).is(Blocks.ORANGE_BED),"placed bed");
                var expansion=new Draft(k,d.x(),d.y(),d.z(),d.turn(),1,100,o.id);
                arrive(depot.north());var second=sign(expansion);run(10);arrive(second.plan().stand);run(360);
                s.ok(second.phase==Phase.OPEN&&Works.facilities(s.w,0,k).size()==2,"second bed accepted");
                s.ok(b.remove(o)==UPGRADE,"base protected while extension active");
                s.ok(b.remove(second)==OK,"empty extension can be dismantled");
                int stock=r.wood;run(300);
                s.ok(second.phase==Phase.REMOVED&&r.wood==stock&&Works.facilities(s.w,0,k).size()==1,"one intact bed and no spurious refund");
            }
            if(k==Kind.SMITH){
                var part=o.plan().parts.get(10);
                x.take(part.pos());x.place(part.pos(),part.state());
                s.ok(o.tampered&&b.remove(o)==CHANGED,"replacement not owned");
            }
        }
        say("BLD-05 six real structures and road, deposit 4 wheat, verified bed, mill and protected replacement");
    }
    void walk(){
        var human=(Human)worker;
        s.w.setDayTime(3600);
        arrive(depot.west(8)); // place the worker once at the start
        // Settle the elapsed time from the controlled earlier steps. Fix
        // only this scenario's initial hunger (household UUIDs otherwise
        // vary). Nutrition must come from the real pantry and eating action.
        s.w.tickNonPassenger(worker);
        human.person.body.energy=300;human.person.body.wants();
        s.ok(human.person.body.hungry,"worker starts hungry");
        var food=Granary.at(x.f,depot);
        s.hero.moveTo(depot.getX()+.5,Y,depot.getZ()-.5,0,0);
        s.ok(food.reachable(s.hero),"owner at supply shelf");
        int stock=r.grain,energy=human.person.body.energy;
        int packed=food.store().take(r,food.bay(),Warehouse.BREAD,2,"test lunch",false);
        s.ok(packed==2&&r.grain==stock-packed,"two real rations issued before controlled travel");
        s.hero.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD,packed));
        s.hero.moveTo(worker.getX()-1.2,Y,worker.getZ(),0,0);
        var start=Parley.begin(s.c,s.hero,worker,0);
        var gift=new ParleyWire.Intent(Act.GIFT,start.session(),start.token(),start.entity(),start.person(),0,packed);
        var accepted=Parley.respond(s.hero,gift);
        s.ok(accepted.reply()==Reply.GIFT,"lunch accepted");
        var receipt=step(s,accepted,Act.CONFIRM,Reply.GIVEN);
        Parley.respond(s.hero,ParleyChecks.ask(receipt,Act.CLOSE));
        s.ok(worker.getInventory().countItem(net.minecraft.world.item.Items.BREAD)==packed&&
            s.hero.getInventory().countItem(net.minecraft.world.item.Items.BREAD)==0&&human.person.body.energy==energy,
            "actual private rations, no energy before eating");
        int[] actions=new int[Temper.Act.values().length];
        var d=plan(Kind.GRANARY,14,-3,0);
        var o=sign(d);
        int picked=-1,reached=-1,finished=-1,blocked=0;
        BlockPos obstruction=null;
        for(int time=1;time<=2400;time++){
            long now=s.w.getGameTime()+1;
            s.tableTime(now);s.w.tickNonPassenger(worker);b.step(now);
            actions[human.day.action.ordinal()]++;
            if(o.phase==Phase.LOADED&&picked<0){
                picked=time;
                s.ok(Provision.arrived(s.w,human,BlockPos.of(o.from)),"carrier physically reached a visible store");
            }
            if(o.phase==Phase.WORKING&&reached<0){
                reached=time;
                s.ok(o.plan().stand.distToCenterSqr(worker.position())<=10,"carrier walked to site");
                obstruction=o.plan().parts.get(0).pos();
                s.w.setBlock(obstruction,Blocks.CHEST.defaultBlockState(),2);
            }
            if(obstruction!=null&&o.why==PRIVATE){
                s.ok(o.cursor==0&&s.w.getBlockState(obstruction).is(Blocks.CHEST),"private chest pauses the real worker");
                if(++blocked==65){s.w.setBlock(obstruction,Blocks.AIR.defaultBlockState(),2);obstruction=null;}
            }
            if(o.phase==Phase.OPEN){finished=time;break;}
        }
        say("Worker energy="+energy+"->"+human.person.body.energy+" personal bread="+
            worker.getInventory().countItem(net.minecraft.world.item.Items.BREAD)+" meal ticks="+actions[Temper.Act.EAT.ordinal()]+
            " rest ticks="+actions[Temper.Act.REST.ordinal()]+" duty ticks="+actions[Temper.Act.BUILD.ordinal()]);
        say("Live worker pickup="+picked+" arrival="+reached+" blocked="+blocked+" finish="+finished+
            " work="+o.cursor+" state="+o.phase+"/"+o.why+" position="+worker.blockPosition()+" action="+human.day.action);
        s.ok(picked>0&&reached>picked&&blocked==65&&finished>reached,"natural pickup, delivery, obstruction and completion");
        s.ok(actions[Temper.Act.EAT.ordinal()]>0&&human.person.body.energy>energy&&!human.person.body.hungry&&
            worker.getInventory().countItem(net.minecraft.world.item.Items.BREAD)==packed-1,
            "actual meal uses one private bread and restores energy, one left for later");
        var oldSeal=x.m.realms[0].peers.line.seal;
        x.m.realms[0].peers.line.seal++;
        var list=new BuildingWire.Query(1001,0,BuildingWire.Action.LIST,o.id,o.site,0,d);
        var query=new BuildingWire.Query(1002,0,BuildingWire.Action.ADOPT,o.id,o.site,0,d);
        s.ok(b.desk.handle(s.hero,list).hold()==DENIED,"old seal invalid for commissioned building");
        var preview=b.desk.handle(s.hero,query);
        s.ok(preview.proof()!=0&&b.desk.handle(s.hero,query.signed(preview.proof())).signed()&&o.seal!=oldSeal,
            "new mandate can take over a commissioned building");
    }
    void threshold(){
        // Three blocks from the shelf, two from the gate: the old build
        // approach could stop here without meeting the depot's reach test.
        var gate=b.plots.gate(depot);
        var offset=gate.subtract(depot);
        arrive(depot.offset(offset.getX()*3,0,offset.getZ()*3));
        s.ok(gate.distToCenterSqr(worker.position())<=5&&!Provision.arrived(s.w,worker,depot),"outside depot reach but close to gate");
        var o=sign(plan(Kind.ROAD,-24,1,0));
        s.tableTime((s.w.getGameTime()/5+1)*5);
        b.step(s.w.getGameTime());
        int n=0;
        while(o.phase==Phase.RESERVED&&n++<320){
            long now=s.w.getGameTime()+1;
            s.tableTime(now);s.w.tickNonPassenger(worker);b.step(now);
        }
        say("Three-block depot boundary ticks="+n+" phase="+o.phase+" hold="+o.why+" position="+worker.position()+
            " target="+BlockPos.of(((Human)worker).person.assigned));
        s.ok(o.phase==Phase.LOADED&&Provision.arrived(s.w,worker,depot),"continued to the visible shelf before pickup");
        var h=(Human)worker;var who=h.person;var id=h.getUUID();
        s.hero.moveTo(h.getX()-1.2,h.getY(),h.getZ(),0,0);
        var page=Parley.begin(s.c,s.hero,h,0);
        s.ok(page!=null&&page.has(ParleyWire.ORDERS),"face the actual commissioned worker");
        page=step(s,page,Act.ENLIST,Reply.DECLINED);
        var board=x.f.military;
        var blocked=board.request(s.hero,MilitaryWire.Request.view(7100,false,0,h.getId()));
        s.ok(blocked.draft()&&board.request(s.hero,draftGuard(blocked,h)).result()==Army.State.BUSY&&!h.guard(),
            "military desk also respects a live cargo assignment");
        s.ok(b.cancel(o)==OK,"recall a just-loaded carrier");
        run(20);
        s.ok(o.phase==Phase.CANCELLED&&o.crew.isEmpty()&&who.sentUntil==0,"hand back cargo before enlistment");
        page=step(s,page,Act.ENLIST,Reply.ENLIST);
        var obsolete=board.request(s.hero,MilitaryWire.Request.view(7101,false,0,h.getId()));
        x.m.realms[0].peers.line.seal++;
        s.ok(board.request(s.hero,draftGuard(obsolete,h)).result()==Army.State.DENIED&&!h.guard(),
            "military desk rejects the former term too");
        page=step(s,page,Act.CONFIRM,Reply.NO_AUTHORITY);
        s.ok(!h.guard()&&who.dutyUntil==0,"stale command cannot confer a post");
        page=step(s,page,Act.ENLIST,Reply.ENLIST);
        page=step(s,page,Act.CONFIRM,Reply.ENLISTED);
        s.ok(h.guard()&&h.resident()&&h.person==who&&h.getUUID().equals(id)&&who.dutyUntil==s.w.getGameTime()+12000,
            "same worker accepts a half-day post");
        page=step(s,page,Act.DISMISS,Reply.DISMISS);
        page=step(s,page,Act.CONFIRM,Reply.DISMISSED);
        s.ok(!h.guard()&&h.resident()&&h.person==who&&h.getUUID().equals(id)&&who.dutyUntil==0&&h.getMainHandItem().isEmpty(),
            "stand down with no duplicate uniform or person");
        s.hero.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(Mint.COPPER.get(),3));
        page=step(s,page,Act.REWARD,Reply.REWARD);
        page=step(s,page,Act.CONFIRM,Reply.REWARDED);
        s.ok(page.receipt()>0&&new Tray(s.hero).total()==2&&h.getInventory().countItem(Mint.COPPER.get())==1,
            "reward transfers one private coin and survives a duplicate confirmation");
        say("TALK-06/GOV-02 assigned carrier declined, revoked seal denied, same worker enlisted, dismissed and received one coin");
    }
    private MilitaryWire.Request draftGuard(MilitaryWire.Page p,Human h){
        return new MilitaryWire.Request(p.id(),p.token(),MilitaryWire.Action.DRAFT,false,0,h.getId(),-1,0,0,
            s.hero.blockPosition(),0,Army.WATCH_RADIUS);
    }
    private void fillVacancies(){
        for(int i=0;i<b.book.orders.size()*2;i++){
            s.tableTime(s.w.getGameTime()+20);
            Households.place(s.watch);
        }
    }
    void newOccupant(){
        var home=b.book.orders.stream().filter(o->o.phase==Phase.OPEN&&o.kind==Kind.HOME).findFirst().orElseThrow();
        var market=b.book.orders.stream().filter(o->o.phase==Phase.OPEN&&o.kind==Kind.MARKET).findFirst().orElseThrow();
        var at=home.plan().stand;
        var tenant=Human.create(s.w);
        tenant.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        tenant.setVillagerData(tenant.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
        s.ok(s.w.addFreshEntity(tenant),"new household joined");
        s.watch.book.people.register(tenant.getUUID(),"district/field/0",home.site,s.w.getGameTime());
        s.ok(Life.managed(tenant),"confirmed applicant");
        for(int i=0;i<5;i++){
            s.tableTime(s.w.getGameTime()+1);s.w.tickNonPassenger(tenant);
        }
        var destination=home.plan().origin.at(0,1,0);
        var path=tenant.getNavigation().createPath(destination,0);
        say("Household bed="+home.plan().facility+" tickets="+s.w.getPoiManager().getFreeTickets(home.plan().facility)+
            " from="+tenant.blockPosition()+" route="+(path==null?"missing":path.canReach())+
            " site="+home.site+"/"+tenant.person.site+" available="+Life.fit(tenant)+
            " near="+s.watch.nearby(home.plan().facility,70)+" usable="+b.plots.usable(home)+
            " loaded="+Watch.loaded(s.w,tenant.blockPosition(),40));
        var far=at.east(1536);
        var brain=tenant.getBrain();
        brain.setMemory(MemoryModuleType.HOME,GlobalPos.of(s.w.dimension(),far));
        brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(s.w.dimension(),far.south()));
        fillVacancies();
        s.ok(far.equals(Streets.address(tenant,true))&&far.south().equals(Streets.address(tenant,false))&&
            !Watch.loaded(s.w,far,1),"unknown facilities are not lost or loaded");
        var old=at.above(8);
        s.ok(s.w.isEmptyBlock(old)&&s.w.isEmptyBlock(old.south()),"former facilities absent");
        brain.setMemory(MemoryModuleType.HOME,GlobalPos.of(s.w.dimension(),old));
        brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(s.w.dimension(),old.south()));
        fillVacancies();
        s.ok(home.plan().facility.equals(Streets.address(tenant,true)),"new bed is claimed by a real resident");
        s.ok(b.plots.removable(home).reason()==IN_USE,"cannot remove occupied room");
        s.ok(tenant.person.workplace==market.id&&market.plan().facility.equals(Streets.address(tenant,false)),"workplace assigned");
        var counter=Counters.find(s.hero,market.plan().facility);
        s.ok(counter!=null&&counter.merchant()==tenant,"constructed stall names its keeper");
        s.ok((Counters.personal(s.c,tenant).services()&Goods.FARM)!=0,"public service follows keeper");
        say("House and market: unseen claims retained, demolished sites replaced, actual POI claim, occupied room protected, enrolled seller and counter PASS");
    }
    static void run(Scenario s)throws Exception{
        var x=new BuildingChecks(s);x.signatures();x.districts();x.placement();x.facilities();x.reports();x.walk();x.threshold();x.newOccupant();
        var tag=x.b.f.ledger.save(new CompoundTag());
        var n=Register.read(tag);s.ok(n.orders.size()==x.b.book.orders.size(),"retained orders");
        var raw=tag.getByteArray("Construction");raw[0]=0;tag.putByteArray("Construction",raw);
        try{Register.read(tag);throw new AssertionError("damaged projects accepted");}catch(RuntimeException expected){}
        say("P5 crownWorks PASS checks="+s.checks);
    }
}
