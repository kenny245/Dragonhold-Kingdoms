package realm.kingdoms;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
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
    final Human worker;
    final net.minecraft.world.level.entity.PersistentEntitySectionManager<?> sections;
    final BlockPos depot=new BlockPos(X-12,Y,Z-9);
    Works b;
    Expanse.Realm r;
    BuildingChecks(Scenario s)throws Exception{
        this.s=s;x=new FrontierWorld(s);x.prepare(X,Z,4);x.base();x.terrain();
        var field=Arrays.stream(net.minecraft.server.level.ServerLevel.class.getDeclaredFields()).filter(a->
            a.getType()==net.minecraft.world.level.entity.PersistentEntitySectionManager.class).findFirst().orElseThrow();
        field.setAccessible(true);
        sections=(net.minecraft.world.level.entity.PersistentEntitySectionManager<?>)field.get(s.w);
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
                s.ok(wire.readableBytes()==16&&CivicWire.Query.read(wire).equals(q),"bounded roll query");
                var report=CivicWire.read(s.hero,q);
                s.ok(report!=null&&report.allowed(),"owner in civic report");
                report.write(wire);
                s.ok(wire.readableBytes()<=5120&&CivicWire.Page.read(wire).equals(report),"bounded roll reply");
                if(book==CivicWire.Book.OVERVIEW)s.ok(report.summary().recent().size()<=3&&
                    !report.summary().recent().isEmpty()&&report.summary().recent().stream().noneMatch(v->v.trading())&&
                    report.flow().turn()==x.m.turn&&report.summary().accounts().wood()==r.wood,"verified completions, no imaginary trader");
                if(book==CivicWire.Book.PEOPLE)s.ok(report.rows().stream().anyMatch(r->r.entity()==worker.getId()),"worker on the roll");
                if(book==CivicWire.Book.STORES)s.ok(report.rows().stream().anyMatch(r->r.where().equals(depot)),"actual depot on the roll");
                if(book==CivicWire.Book.RECEIPTS)s.ok(report.total()>0&&report.rows().size()<=CivicWire.SIZE,"actual flow entries");
            }
            var old=s.c.book.ruler;
            try{
                s.c.book.ruler=UUID.randomUUID();
                var q=new CivicWire.Query(89,CivicWire.Book.STORES,-1,0,0);
                var page=CivicWire.read(s.hero,q);
                s.ok(!page.allowed()&&page.rows().isEmpty()&&page.active()==0&&CivicWire.Flow.EMPTY.equals(page.flow())&&
                    CivicWire.Summary.EMPTY.equals(page.summary()),"outgoing ruler has no private ledger");
            }finally{s.c.book.ruler=old;}
        }finally{wire.release();}
    }
    void preview(){
        var d=plan(Kind.GRANARY,0,0,0);
        var query=new BuildingWire.Query(601,0,BuildingWire.Action.PREVIEW,0,0,0,d);
        var find=new BuildingWire.Query(602,0,BuildingWire.Action.FIND,0,0,0,d);
        s.tableTime(s.w.getGameTime()+1);
        int old=b.book.next;
        var first=b.desk.handle(s.hero,find);
        s.ok(first.proof()!=0&&d.equals(first.draft())&&first.choices().size()==3,"original and two nearby plots");
        s.ok(first.choices().stream().map(BuildingWire.Spot::at).distinct().count()==3,"distinct lots");
        var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            first.write(wire);s.ok(wire.readableBytes()<=192&&first.equals(BuildingWire.Page.read(wire)),"bounded scored choices");
        }finally{wire.release();}
        s.ok(b.desk.handle(s.hero,find).result()==STALE,"twenty-tick search quota");
        var page=b.desk.handle(s.hero,query);
        var sign=BuildingWire.Query.build(query.id(),page.proof(),d,false);
        s.ok(!page.impact().conflict()&&page.proof()!=0,"normal preview creates proof");
        for(var action:List.of(BuildingWire.Action.LIST,BuildingWire.Action.AREA))
            s.ok(b.desk.handle(s.hero,new BuildingWire.Query(603,0,action,0,0,0,d)).result()==OK,"preserve quote on "+action);
        var receipt=b.desk.handle(s.hero,sign);
        s.ok(receipt.signed()&&receipt.equals(b.desk.handle(s.hero,sign))&&b.book.next==old+1&&r.wood==32&&
            b.cancel(b.book.find(old))==OK,"one-click preview and replay");
        s.tableTime(s.w.getGameTime()+1);
        for(var forged:List.of(plan(d.kind(),1,0,0),plan(d.kind(),0,0,1))){
            page=b.desk.handle(s.hero,query);
            s.ok(b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),forged,false)).result()==EXPIRED,
                "preview binds rotation and coordinates");
        }
        page=b.desk.handle(s.hero,query);
        s.w.setBlock(d.anchor(),Blocks.CHEST.defaultBlockState(),2);
        s.ok(b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),d,false)).result()==STALE&&
            s.w.getBlockState(d.anchor()).is(Blocks.CHEST),"a later chest invalidates the quote");
        s.w.setBlock(d.anchor(),Blocks.AIR.defaultBlockState(),2);
        page=b.desk.handle(s.hero,query);
        s.tableTime(s.w.getGameTime()+600);
        s.ok(b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),d,false)).result()==EXPIRED,"600 tick limit");
        page=b.desk.handle(s.hero,query);
        r.peers.line.seal++;
        s.ok(b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),d,false)).result()==STALE,"new authority");
        r.peers.line.seal--;
        page=b.desk.handle(s.hero,query);
        b.f.remove(s.hero.getUUID());
        s.ok(b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),d,false)).result()==EXPIRED,
            "changing dimension or respawning clears quotes");
        s.tableTime(s.w.getGameTime()+1);
        page=b.desk.handle(s.hero,query);
        x.f.alarms.sample(x.m.capital(0),1,true,d.anchor(),d.plan().stand,s.w.getGameTime());
        s.ok(b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),d,false)).result()==DANGER,
            "a war alarm overrides a current proof");
        x.f.alarms.restored(x.m.capital(0));
        var gap=r.fiscal.assess(x.m,r,0,0,0).before();
        r.accept(1,gap.grain(),"fixture");r.accept(2,gap.wood(),"fixture");r.accept(3,gap.stone(),"fixture");
        page=b.desk.handle(s.hero,query);
        s.ok(page.impact().conflict(),"funding the next party competes with this granary");
        s.ok(b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),d,false)).result()==EXPIRED,
            "cannot omit the priority decision");
        page=b.desk.handle(s.hero,query);
        receipt=b.desk.handle(s.hero,BuildingWire.Query.build(query.id(),page.proof(),d,true));
        s.ok(receipt.signed()&&b.cancel(b.book.find(receipt.order()))==OK,"explicit priority");
        s.ok(r.issue(gap.grain(),gap.wood(),gap.stone(),"restore")&&r.wood==48&&r.stone==32,"balanced after all checks");
        say("BUILD-01 and BUILD-02 preview proof, read-only polls, alternatives, invalidation, explicit fiscal conflict PASS");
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
            q.write(wire);s.ok(wire.readableBytes()==47&&BuildingWire.Query.read(wire).equals(q),"signed draft wire");
            var view=b.desk.handle(s.hero,q);
            s.ok(view.proof()!=0&&r.wood==48&&r.held(2)==0,"quote without stock mutation");
            view.write(wire);s.ok(wire.readableBytes()<=192&&BuildingWire.Page.read(wire).equals(view),"bounded building report");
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
        say("BLD-04/UI-08 47-byte draft, no remote grant, stale revision, swapped plan, close, single receipt");
    }
    void cancelAfterSuccession(Order o){
        o.signer=new UUID(0,o.id);o.seal^=1;
        s.ok(!b.authority(o)&&o.wood+o.stone>0,"former seal with remaining cargo");
        var cancel=new BuildingWire.Query(2200+o.id,0,BuildingWire.Action.CANCEL,o.id,o.site,0,o.draft());
        var quote=b.desk.handle(s.hero,cancel);
        s.ok(quote.result()==OK&&quote.proof()!=0,"successor can authorize a refund");
        var signed=cancel.signed(quote.proof());
        var result=b.desk.handle(s.hero,signed);
        s.ok(result.signed()&&o.phase==Phase.RETURNING&&b.authority(o)&&b.desk.handle(s.hero,signed)==result,
            "one authorized cancellation also permits the return trip");
    }
    void successionStatus(Order o){
        int site=o.site;
        for(var prior:List.of(PAUSED,DENIED)){
            s.tableTime(s.w.getGameTime()+1);
            if(prior==PAUSED)s.ok(b.pause(o,true)==OK,"pause before handover");
            else b.change(o,DENIED,o.draft().anchor());
            o.seal^=1;
            var list=new BuildingWire.Query(3100+prior.ordinal(),0,BuildingWire.Action.LIST,o.id,site,0,o.draft());
            var adopt=new BuildingWire.Query(3200+prior.ordinal(),0,BuildingWire.Action.ADOPT,o.id,site,0,o.draft());
            try{
                o.site=3;
                s.ok(b.desk.handle(s.hero,list).result()==OUTSIDE&&b.desk.handle(s.hero,adopt).proof()==0,
                    "foreign plot cannot offer a new seal");
                o.site=site;x.m.govern(72,true);
                s.ok(b.desk.handle(s.hero,list).result()==DENIED&&b.desk.handle(s.hero,adopt).proof()==0,
                    "read-only orders during rebellion");
            }finally{o.site=site;x.m.govern(72,false);}
            var page=b.desk.handle(s.hero,list);
            s.ok(page.result()==OK&&page.hold()==DENIED,"eligible owner can replace the former seal");
            var preview=b.desk.handle(s.hero,adopt);
            s.ok(preview.proof()!=0&&o.why==prior,"preview must preserve the original hold");
            var receipt=b.desk.handle(s.hero,adopt.signed(preview.proof()));
            s.ok(receipt.signed()&&receipt.hold()==OK&&!receipt.paused()&&b.authority(o)&&
                b.desk.handle(s.hero,list).hold()==OK,"adoption clears only the stale hold immediately");
            s.tableTime(s.w.getGameTime()+1);
            x.m.govern(72,true);
            try{
                b.change(o,DENIED,o.draft().anchor());
                s.ok(b.desk.handle(s.hero,list).result()==DENIED,"the current seal does not bypass a revolt");
            }finally{x.m.govern(72,false);}
            var restored=b.desk.handle(s.hero,list);
            s.ok(restored.result()==OK&&restored.hold()==OK&&b.desk.handle(s.hero,adopt).proof()==0&&
                o.why==DENIED,"recover controls before the next work slice without mutating the order");
            b.change(o,OK,o.draft().anchor());
        }
        say("Succession: read-only foreign/rebel orders, immediate PAUSED and DENIED clearance PASS");
    }
    void sleepingGate(Order job,boolean open){
        var bed=depot.south(4);var foot=bed.south();
        s.ok(s.w.isEmptyBlock(bed)&&s.w.isEmptyBlock(foot),"clear bed for gate check");
        var pillow=Blocks.ORANGE_BED.defaultBlockState();
        try{
            s.w.setBlock(foot,pillow,Masonry.FLAGS);
            s.w.setBlock(bed,pillow.setValue(net.minecraft.world.level.block.BedBlock.PART,
                net.minecraft.world.level.block.state.properties.BedPart.HEAD),Masonry.FLAGS);
            long original=job.from;
            worker.startSleeping(bed);
            run(80);
            boolean visible=Provision.gate(s.w,worker,depot)!=null;
            say("Sleeping gate eye="+worker.getEyeHeight()+" expected="+open+" actual="+visible+
                " sourceChanged="+(job.from!=original)+" reason="+job.why);
            s.ok(worker.isSleeping()&&visible==open&&job.from==original&&job.phase==Phase.RESERVED&&
                job.why==LABOUR&&r.held(3)==6,"sleep cannot redirect a batch or change standing visibility");
        }finally{
            if(worker.isSleeping())worker.stopSleeping();
            s.w.setBlock(bed,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            s.w.setBlock(foot,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        }
    }
    void coveredReturn(Order o,boolean corridor){
        var lid=depot.above();
        var other=depot.east(8);
        s.ok(s.w.isEmptyBlock(lid)&&s.w.isEmptyBlock(other),"clear depot test cells");
        s.ok(Provision.register(s.w,0,other),"alternate receiving depot");
        var bay=r.warehouse.find(other.asLong());
        var screens=new ArrayList<BlockPos>();
        try{
            s.w.setBlock(lid,Blocks.STONE.defaultBlockState(),2);
            s.ok(!Granary.visible(s.w,worker,depot),"the embedded counter is screened from above");
            if(corridor){
                s.ok(Granary.visible(s.w,worker,net.minecraft.world.phys.Vec3.atBottomCenterOf(depot.north(2))
                    .add(0,worker.getEyeHeight(),0),depot),"visible shelf from the second row");
                var second=Provision.gate(s.w,worker,depot);
                say("Level lid eye="+worker.getEyeHeight()+" first visible stand="+second);
                s.ok(second!=null&&second.distSqr(depot)==4,"allow an unobstructed second row");
                for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL)for(int h=0;h<=2;h++){
                    var wall=depot.relative(side,2).above(h);
                    s.ok(s.w.isEmptyBlock(wall),"unused test corridor cell");
                    screens.add(wall);s.w.setBlock(wall,Blocks.STONE.defaultBlockState(),2);
                }
            }
            cancelAfterSuccession(o);run(60);
            say("Covered return "+o.phase+"/"+o.why+" destination="+BlockPos.of(o.from)+" alternate="+other);
            s.ok(o.phase==Phase.RETURNING&&o.from==other.asLong()&&o.stone==6&&
                o.crew.equals(List.of(worker.getUUID()))&&Provision.gate(s.w,worker,depot)==null,"redirect the same physical batch");
            arrive(other.north());run(60);
            s.ok(o.phase==Phase.CANCELLED&&o.stone==0&&r.warehouse.at(r,bay,3)==6,
                "refund once at the second depot");
            if(corridor){
                s.w.setBlock(lid,Blocks.AIR.defaultBlockState(),2);
                var next=sign(o.draft());
                s.ok(next.from==depot.asLong()&&r.held(3)==6,"reserve six at the nearer warehouse");
                s.w.setBlock(lid,Blocks.STONE.defaultBlockState(),2);
                sleepingGate(next,false);
                arrive(other.north());run(60);
                s.ok(next.phase==Phase.LOADED&&next.from==other.asLong()&&next.stone==6&&r.held(3)==0&&
                    r.warehouse.at(r,bay,3)==0,"pickup changes depots before collection without a second pledge");
                s.ok(b.cancel(next)==OK,"return the second batch");run(60);
                s.ok(next.phase==Phase.CANCELLED&&r.warehouse.at(r,bay,3)==6,"the same six returned once");

                // Leave exactly one order's worth in the original store.
                s.w.setBlock(lid,Blocks.AIR.defaultBlockState(),2);
                int away=r.stone-6;
                s.ok(r.warehouse.take(r,bay,3,6,"empty alternate",false)==6&&
                    r.issue(0,0,away-6,"hold spare fixture materials")&&r.physical(3)==6,"no free stone");
                var last=sign(o.draft());
                s.ok(last.from==depot.asLong()&&r.stone==0&&r.held(3)==6,"last six bound before closure");
                s.w.setBlock(lid,Blocks.STONE.defaultBlockState(),2);run(60);
                say("Exact stock reroute "+last.phase+"/"+last.why+" free="+r.stone+" held="+r.held(3)+" cargo="+last.stone);
                s.ok(last.phase==Phase.LOADED&&last.from==other.asLong()&&last.stone==6&&r.physical(3)==0&&r.valid(),
                    "last six follow their own order");
                s.ok(b.cancel(last)==OK,"bring back the last six");run(60);
                s.ok(last.phase==Phase.CANCELLED&&r.stone==6&&r.held(3)==0&&r.accept(3,away,"restore spare fixture materials")==away,
                    "all fixture stone restored after one return");
            }
        }finally{
            for(var wall:screens)s.w.setBlock(wall,Blocks.AIR.defaultBlockState(),2);
            s.w.setBlock(lid,Blocks.AIR.defaultBlockState(),2);
            int received=r.warehouse.at(r,bay,3);
            if(received>0){
                int taken=r.warehouse.take(r,bay,3,received,"move fixture stone",false);
                s.ok(taken==received&&r.warehouse.put(r,r.warehouse.primary(),3,taken,"restore fixture stone")==taken,
                    "restore the same stone");
            }
            s.ok(Provision.retire(s.w,0,other,true),"retire empty alternate depot");
            s.w.removeBlock(other,false);
        }
    }
    void depotLevels(){
        var old=new HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL)for(int y=-2;y<=2;y++){
            var p=depot.relative(side).above(y);
            s.ok(s.w.getBlockEntity(p)==null,"plain terrain around the test depot");
            old.put(p,s.w.getBlockState(p));
        }
        int timber=r.wood,rock=r.stone;
        try{
            // A nearer empty bay is a fallback, not the quoted pickup when
            // a stocked depot already meets the same accessibility checks.
            var empty=depot.west(8);
            s.ok(s.w.isEmptyBlock(empty)&&Provision.register(s.w,0,empty),"near empty store");
            try{
                // Start a new visit tick; the district tests used the previous read budget.
                s.tableTime(s.w.getGameTime()+1);
                var d=plan(Kind.ROAD,-24,1,0);
                s.ok(d.anchor().distSqr(empty)<d.anchor().distSqr(depot),"second bay is closer");
                var query=new BuildingWire.Query(4400,0,BuildingWire.Action.PREVIEW,0,0,0,d);
                long revision=r.revision();
                var quote=b.desk.handle(s.hero,query);
                s.ok(quote.proof()!=0&&r.revision()==revision,"read-only stock quote");
                var signed=sign(d);
                say("Pickup preview="+quote.depot()+" bound="+BlockPos.of(signed.from)+" empty="+empty);
                s.ok(quote.depot().equals(depot)&&signed.from==quote.depot().asLong(),"quote the actual stocked depot");
                s.ok(b.cancel(signed)==OK&&r.stone==rock,"release once");
                var source=r.warehouse.primary();
                var closer=r.warehouse.find(empty.asLong());
                s.ok(r.warehouse.take(r,source,3,6,"move to near store",false)==6&&
                    r.warehouse.put(r,closer,3,6,"supply near store")==6,"two stocked stores");
                var fresh=b.desk.handle(s.hero,query);
                s.ok(fresh.depot().equals(empty)&&fresh.proof()!=0,"prefer the nearer of two stocked stores");
                // Split the last six unclaimed stone across both stores.
                s.ok(r.warehouse.take(r,closer,3,3,"split fixture stone",false)==3&&
                    r.warehouse.put(r,source,3,3,"split fixture stone")==3&&
                    r.reserve("other-order",0,0,rock-6)&&r.bind("other-order",source),"three free in each store");
                var before=BookIO.JSON.toJson(r);
                var split=b.desk.handle(s.hero,query);
                s.ok(split.depot().equals(empty)&&split.proof()!=0&&before.equals(BookIO.JSON.toJson(r)),
                    "a gathering preview moves no goods");
                var request=BuildingWire.Query.build(query.id(),split.proof(),d,split.impact().conflict());
                s.tableTime(s.w.getGameTime()+1);
                var accepted=b.desk.handle(s.hero,request);
                s.ok(accepted!=null,"confirmation produced a server response");
                say("Split quote: conflict="+split.impact().conflict()+" result="+accepted.result()+
                    " other="+r.bound(source.at,3)+" here="+r.warehouse.at(r,closer,3));
                s.ok(accepted.signed()&&accepted.depot().equals(empty)&&r.warehouse.at(r,closer,3)==6&&
                    r.bound(source.at,3)==rock-6,"confirmation gathers only this order's six");
                s.ok(b.cancel(b.book.find(accepted.order()))==OK&&r.release("other-order"),"release split claims");
                s.ok(r.warehouse.take(r,closer,3,6,"return fixture stock",false)==6&&
                    r.warehouse.put(r,source,3,6,"restore main store")==6,"restore the same stock");
                s.ok(Provision.retire(s.w,0,empty,true),"retire preview depot");
            }finally{
                if(r.warehouse.find(empty.asLong())==null)s.w.removeBlock(empty,false);
            }
            for(var surface:List.of(Blocks.DIRT_PATH,Blocks.FARMLAND,Blocks.STONE,Blocks.COBBLESTONE)){
                int height=surface==Blocks.STONE?-1:surface==Blocks.COBBLESTONE?1:0;
                for(var p:old.keySet()){
                    int dy=p.getY()-depot.getY()-height;
                    var block=dy< -1?Blocks.STONE:dy==-1?surface:Blocks.AIR;
                    s.w.setBlock(p,block.defaultBlockState(),2);
                }
                var stand=depot.north().above(height);
                worker.moveTo(stand.getX()+.5,net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel(s.w,stand),
                    stand.getZ()+.5,0,0);worker.setOnGround(true);
                s.ok(Provision.arrived(s.w,worker,depot),"visible depot on "+surface);
                var o=sign(plan(Kind.ROAD,-24,1,0));
                if(height==1){sleepingGate(o,true);arrive(stand);run(60);}
                else run(10);
                say("Gate on "+surface+" height="+height+" pickup="+o.phase+"/"+o.why);
                s.ok(o.phase==Phase.LOADED&&o.stone==6&&r.stone==rock-6,"physical collection on "+surface);
                if(surface==Blocks.DIRT_PATH){successionStatus(o);s.tableTime(s.w.getGameTime()+1);}
                if(height==1||surface==Blocks.DIRT_PATH)coveredReturn(o,height==0);
                else{cancelAfterSuccession(o);run(20);}
                s.ok(o.phase==Phase.CANCELLED&&r.wood==timber&&r.stone==rock&&r.held(3)==0,
                    "complete return on "+surface);
            }
            for(var p:old.keySet())s.w.setBlock(p,Blocks.STONE.defaultBlockState(),2);
            s.ok(Provision.gate(s.w,worker,depot)==null,"no access through a solid wall");
            var draft=plan(Kind.ROAD,-24,1,0);
            var quote=new BuildingWire.Query(4401,0,BuildingWire.Action.PREVIEW,0,0,0,draft);
            long revision=r.revision();
            var refused=b.desk.handle(s.hero,quote);
            s.ok(refused.result()==DEPOT&&refused.proof()==0&&b.sign(s.hero,draft)==DEPOT&&r.revision()==revision,
                "a sealed store gives no signing proof and no phantom reservation");
            var remote=depot.above(25);
            var base=remote.below();
            var step=base.north();
            s.ok(s.w.isEmptyBlock(remote)&&s.w.isEmptyBlock(base)&&s.w.isEmptyBlock(step),"clear legacy platform");
            try{
                s.w.setBlock(base,Blocks.STONE.defaultBlockState(),2);
                s.w.setBlock(step,Blocks.STONE.defaultBlockState(),2);
                s.ok(Provision.register(s.w,0,remote)&&Provision.gate(s.w,worker,remote)!=null,"visible legacy shelf");
                var high=r.warehouse.find(remote.asLong());
                var main=r.warehouse.primary();
                s.ok(r.warehouse.take(r,main,3,6,"establish legacy depot",false)==6&&
                    r.warehouse.put(r,high,3,6,"establish legacy depot")==6,"stock the remote bay");
                s.ok(Provision.depot(s.w,0,draft)==null,"no new pickup 25 blocks higher");
                String legacy="build/legacy";
                s.ok(r.reserve(legacy,0,0,6)&&r.bind(legacy,high)&&
                    remote.equals(Provision.depot(s.w,0,draft,legacy,worker))&&r.release(legacy),"retain a pre-existing distant pickup");
                s.ok(r.warehouse.take(r,high,3,6,"restore legacy depot",false)==6&&
                    r.warehouse.put(r,main,3,6,"restore legacy depot")==6&&Provision.retire(s.w,0,remote,true),
                    "retire emptied legacy bay");
                say("Read-only split quote, six reserved in one bay, preserved out-of-range binding PASS");
            }finally{
                for(var pos:List.of(remote,base,step))s.w.removeBlock(pos,false);
            }
        }finally{
            old.forEach((p,state)->s.w.setBlock(p,state,2));
            arrive(depot.north());
        }
    }
    void blockedCrew(){
        var d=new Draft(Kind.GRANARY,X,Y,Z,0,2,100,0);
        int wood=r.wood,stone=r.stone;
        var helper=ParleyChecks.resident(s,2,1,10);
        var cow=EntityType.COW.create(s.w);
        try{
            helper.moveTo(depot.getX()-2.5,Y,depot.getZ()+.5,0,0);
            s.ok(Life.managed(helper)&&s.w.getEntity(helper.getUUID())==helper,"tracked second resident");
            arrive(depot.north());var o=sign(d);
            s.ok(o.crew.equals(List.of(worker.getUUID(),helper.getUUID())),"dispatch two named workers");
            run(10);s.ok(o.phase==Phase.LOADED,"single carrier");
            var spot=o.plan().stand;arrive(spot);
            helper.moveTo(spot.getX()+1.5,Y,spot.getZ()+.5,0,0);
            var block=o.plan().parts.get(0).pos();
            cow.moveTo(block.getX()+.5,Y,block.getZ()+.5,0,0);
            s.ok(s.w.addFreshEntity(cow),"block first part");
            run(320);
            long now=s.w.getGameTime();
            s.ok(o.why==ANIMAL&&o.cursor==0&&o.crew.size()==2&&worker.person.sentUntil>now&&
                helper.person.sentUntil>now&&helper.person.assigned==spot.asLong(),"both leases survive a blocked first worker");
            // The same order can still list a helper who failed renewal.
            // Do not pull that resident out of a new job or a conversation.
            cow.moveTo(block.getX()+6.5,Y,block.getZ()+.5,0,0);
            helper.moveTo(block.getX()+.5,block.getY(),block.getZ()+.5,0,0);
            helper.setOnGround(true);
            helper.day.set(s.watch,helper,Temper.Act.WORK,now);
            helper.setHealth(helper.getMaxHealth()*.4f);
            helper.person.sentUntil=now;
            int paths=s.watch.streets.paths;
            run(45);
            say("Expired helper "+helper.day.action+" order="+o.why+" paths="+(s.watch.streets.paths-paths));
            s.ok(o.cursor==0&&o.why==ANIMAL&&helper.person.sentUntil<=s.w.getGameTime()&&
                helper.day.action==Temper.Act.WORK&&helper.day.spot==null&&s.watch.streets.paths==paths,
                "a stale work address cannot order a new sidestep");
            helper.setHealth(helper.getMaxHealth());
            helper.day.visitor=s.hero.getUUID();helper.day.visitUntil=s.w.getGameTime()+140;
            run(45);
            s.ok(helper.person.sentUntil>s.w.getGameTime()&&helper.day.action==Temper.Act.WORK&&helper.day.spot==null,
                "a renewed dispatch still respects conversation");
            helper.day.visitor=null;helper.day.safeAfter=s.w.getGameTime()+80;
            run(45);
            s.ok(helper.day.action==Temper.Act.WORK&&helper.day.spot==null&&s.watch.streets.paths==paths,
                "an alarm takes precedence over a new sidestep");
            helper.day.safeAfter=0;
            helper.moveTo(spot.getX()+1.5,Y,spot.getZ()+.5,0,0);
            cancelAfterSuccession(o);
            s.ok(o.crew.equals(List.of(worker.getUUID())),"release assistant only");
            // An older order could have recruited an assistant on its return.
            o.crew.add(helper.getUUID());
            s.ok(Life.assign(helper,spot,140),"old multi-worker return");
            // Fill the shared ledger while the batch is outside. Free space
            // for only three stone and verify the exact unreturned tail.
            r.accept(2,r.room(2),"fixture timber");r.accept(3,r.room(3)-3,"fixture stone");
            run(20);arrive(depot.north());run(320);
            s.ok(o.phase==Phase.RETURNING&&o.why==SHORT&&o.wood==16&&o.stone==5&&
                r.room(2)==0&&r.room(3)==0&&o.crew.equals(List.of(worker.getUUID()))&&
                helper.person.sentUntil<=s.w.getGameTime(),"one carrier, partial return, repeated attempts do not duplicate");
            int revision=o.revision;
            s.ok(r.issue(0,0,2,"partial space"),"partial capacity restored");run(80);
            s.ok(o.why==SHORT&&o.stone==3&&o.revision>revision,"second partial return refreshes the receipt");
            revision=o.revision;run(80);
            s.ok(o.stone==3&&o.revision==revision,"unchanged retries do not churn revisions");
            var courier=o.crew.remove(0);
            s.ok(o.valid(),"readable legacy order lacking a return identity");
            run(80);
            s.ok(o.why==HELD&&o.crew.isEmpty()&&o.wood==16&&o.stone==3,"do not transfer an orphaned batch");
            o.crew.add(courier);
            s.ok(b.pause(o,true)==OK,"suspend the loaded return");run(240);
            s.ok(worker.person.sentUntil>s.w.getGameTime()&&o.wood==16&&o.stone==3&&b.pause(o,false)==OK,"keep return in custody");
            s.ok(r.issue(0,16,3,"make room"),"legitimate consumption");run(80);
            s.ok(o.phase==Phase.CANCELLED&&o.wood+o.stone==0&&r.room(2)==0&&r.room(3)==0&&
                b.cancel(o)==STALE,"one final refund");
            s.ok(r.issue(0,r.wood-wood,r.stone-stone,"remove fixture stock")&&r.held(2)+r.held(3)==0,
                "starting ledger restored");
            long oldSeal=o.seal;
            o.phase=Phase.LOST;o.why=DELIVERY;
            try{
                for(var action:List.of(BuildingWire.Action.PAUSE,BuildingWire.Action.RESUME,
                        BuildingWire.Action.PRIORITY,BuildingWire.Action.ADOPT)){
                    o.paused=action==BuildingWire.Action.RESUME;
                    var query=new BuildingWire.Query(950+action.ordinal(),0,action,o.id,o.site,0,o.draft());
                    var preview=b.desk.handle(s.hero,query);
                    s.ok(preview.result()==STALE&&preview.proof()==0&&b.pause(o,!o.paused)==STALE,
                        "lost batch forbids "+action);
                }
                o.seal^=1;
                var cancel=new BuildingWire.Query(990,0,BuildingWire.Action.CANCEL,o.id,o.site,0,o.draft());
                var quote=b.desk.handle(s.hero,cancel);
                s.ok(quote.hold()==DELIVERY&&quote.proof()!=0&&b.desk.handle(s.hero,cancel.signed(quote.proof())).signed()
                    &&o.phase==Phase.CANCELLED&&r.wood==wood&&r.stone==stone,"cancel a lost batch after a seal change without refund");
            }finally{o.seal=oldSeal;o.phase=Phase.CANCELLED;o.paused=false;}
            say("Two-worker lease, paused return and capacity-limited refund PASS");
        }finally{cow.discard();helper.discard();}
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
        var carrier=worker.getUUID();var stop=worker.position();
        var target=o.plan().stand;
        s.ok(Life.assign(worker,target,140),"active carrier heading to site");
        var route=new HaulPath(s.w,worker.blockPosition(),target);
        worker.day.haul=route;
        long due=(s.w.getGameTime()/40+1)*40;
        s.tableTime(due);worker.person.sentUntil=due+10;
        b.step(due);
        s.ok(worker.person.sentUntil>due+40&&worker.person.assigned==target.asLong()&&worker.day.haul==route,
            "renew live cargo without resetting the active leg");
        worker.day.set(s.watch,worker,Temper.Act.BUILD,s.w.getGameTime());
        worker.setOnGround(true);
        var nav=worker.getNavigation();
        var leg=nav.createPath(target,0);
        s.ok(leg!=null&&leg.canReach()&&nav.moveTo(leg,.76),"active route before the pause");
        // Simulate two rapid block updates. Vanilla defers the second
        // recalculation until after the order has already been paused.
        nav.recomputePath();nav.recomputePath();
        s.ok(!nav.isDone()&&b.pause(o,true)==OK&&nav.isDone(),"pause dispatch");
        for(int i=0;i<320;i++){
            long now=s.w.getGameTime()+1;s.tableTime(now);s.w.tickNonPassenger(worker);b.step(now);
            s.ok(nav.isDone(),"paused route revived at "+(i+1)+" target="+nav.getTargetPos());
        }
        say("Pending recomputation cancelled: 320 ticks with no route revival");
        s.ok(o.paused&&o.phase==Phase.LOADED&&o.crew.equals(List.of(carrier))&&o.wood==16&&o.stone==8&&
            worker.person.sentUntil>s.w.getGameTime()&&worker.position().distanceToSqr(stop)<1&&
            worker.getNavigation().isDone(),"pause keeps the carrier and the batch at rest beyond the original lease");
        // Advance the order clock through a renewal during an unrelated
        // higher-priority activity. The lease must not reset that activity.
        worker.day.set(s.watch,worker,Temper.Act.EAT,s.w.getGameTime());
        arrive(depot.north(2));
        var mealPath=worker.getNavigation().createPath(depot.north(4),0);
        s.ok(mealPath!=null&&mealPath.canReach()&&worker.getNavigation().moveTo(mealPath,.76),"walk for food");
        run(40);
        s.ok(worker.getNavigation().getPath()==mealPath&&!worker.getNavigation().isDone(),"renewal leaves meal route intact");
        worker.getNavigation().stop();worker.day.eating=3;arrive(depot.north(3));run(40);
        s.ok(worker.day.eating==3&&o.wood==16&&o.stone==8,"renewal does not interrupt a bite or move cargo");
        s.ok(b.pause(o,false)==OK,"resume while having a meal");
        run(45);
        s.ok(worker.day.eating==3&&worker.person.assigned==target.asLong(),"changing the destination preserves an active meal");
        s.ok(b.pause(o,true)==OK,"rest after the meal");
        var bed=depot.north(5);var foot=bed.south();
        s.ok(s.w.isEmptyBlock(bed)&&s.w.isEmptyBlock(foot),"empty fixture bed space");
        var pillow=Blocks.ORANGE_BED.defaultBlockState();
        var health=worker.getHealth();
        try{
            s.w.setBlock(foot,pillow,Masonry.FLAGS);
            s.w.setBlock(bed,pillow.setValue(net.minecraft.world.level.block.BedBlock.PART,
                net.minecraft.world.level.block.state.properties.BedPart.HEAD),Masonry.FLAGS);
            worker.day.set(s.watch,worker,Temper.Act.SLEEP,s.w.getGameTime());
            worker.startSleeping(bed);run(240);
            s.ok(worker.isSleeping()&&!Life.fit(worker)&&worker.person.sentUntil>s.w.getGameTime(),
                "sleep keeps custody beyond the dispatch interval");
            s.ok(b.pause(o,false)==OK,"resume while the original carrier sleeps");
            run(240);
            s.ok(worker.isSleeping()&&worker.person.sentUntil>s.w.getGameTime()&&o.why==LABOUR,
                "active consignment retains a sleeping carrier without waking them");
            worker.stopSleeping();worker.setHealth(worker.getMaxHealth()*.5f);run(240);
            s.ok(worker.person.sentUntil>s.w.getGameTime()&&o.crew.equals(List.of(carrier))&&o.phase==Phase.LOADED&&
                o.wood==16&&o.stone==8&&o.why==LABOUR,"active carrier in recovery cannot take another job");
            s.ok(b.pause(o,true)==OK,"pause the order during recovery");
            worker.setHealth(worker.getMaxHealth()*.4f);run(240);
            s.ok(!Life.fit(worker)&&worker.person.sentUntil>s.w.getGameTime()&&o.crew.equals(List.of(carrier))&&
                o.wood==16&&o.stone==8,"recovering carrier retains the batch without working");
        }finally{
            if(worker.isSleeping())worker.stopSleeping();
            worker.setHealth(health);
            s.w.setBlock(bed,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            s.w.setBlock(foot,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        }
        worker.day.set(s.watch,worker,Temper.Act.BUILD,s.w.getGameTime());
        s.ok(b.pause(o,false)==OK,"resume dispatch");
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
    // Re-enter the same tracked chunk before the entity is saved and
    // reconstructed. The real worker keeps the original identity and cargo.
    void resumeCrew(Order o){
        var chunk=worker.chunkPosition();var record=worker.person;
        var id=worker.getUUID();long ticket=worker.ticket;
        int work=o.cursor,wood=o.wood,stone=o.stone,stock=r.wood;
        s.ok(o.crew.isEmpty()&&Life.managed(worker),"paused worker released");
        sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.HIDDEN);
        run(200);
        s.ok(s.w.getEntity(id)==null&&!Life.managed(worker)&&o.cursor==work&&o.wood==wood&&o.stone==stone&&
            r.wood==stock&&o.why==LABOUR,"no phantom worker, refund or build while hidden");
        sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.TICKING);
        s.ok(s.w.getEntity(id)==worker&&Life.managed(worker)&&worker.person==record&&worker.ticket==ticket+1&&
            record.current(worker.ticket)&&!record.current(ticket),"same visible worker resumes exactly one census lease");
        s.ok(Life.managed(worker)&&worker.ticket==ticket+1&&o.wood==wood&&o.stone==stone&&r.wood==stock,
            "repeat lookup never reissues cargo");
    }
    void clearOwnApproach(Order o){
        // A worker can be in the street yet overlap the last stair by 0.2 block.
        for(int i=0;i<40&&o.cursor<27;i++)run(5);
        if(o.cursor!=27)say("Step setup failed at "+o.cursor+" "+o.phase+"/"+o.why+" "+BlockPos.of(o.block)+
            " crew="+o.crew.size()+" pos="+worker.position()+" available="+Life.fit(worker)+" active="+
            s.w.getEntities((Entity)null,new net.minecraft.world.phys.AABB(BlockPos.of(o.block))).stream()
                .map(v->v.getType()+" "+v.position()).toList());
        s.ok(o.cursor==27,"reach first step");
        var stair=o.plan().parts.get(o.cursor).pos();
        worker.getNavigation().stop();
        worker.moveTo(stair.getX()+.5,stair.getY(),stair.getZ()+1.1,0,0);
        run(15);
        s.ok(o.why==ANIMAL&&o.cursor==27&&s.w.isEmptyBlock(stair),"no placing through a worker");
        for(int i=0;i<240&&o.cursor==27;i++){
            long now=s.w.getGameTime()+1;s.tableTime(now);s.w.tickNonPassenger(worker);b.step(now);
        }
        say("Step occupancy "+stair+" worker="+worker.position()+" after walking "+o.why+" cursor="+o.cursor);
        s.ok(o.cursor>27&&s.w.getBlockState(stair).is(Blocks.COBBLESTONE_STAIRS),"worker vacates own stair");
        for(int i=0;i<10&&o.cursor<30;i++)run(5);
        var center=o.plan().parts.get(30).pos();var stand=o.plan().stand;
        s.ok(o.cursor==30&&center.equals(stand.north()),"reach central step");
        var spectator=EntityType.COW.create(s.w);
        spectator.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        var stationary=spectator.position();
        worker.getNavigation().stop();worker.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        arrive(center);
        s.ok(s.w.addFreshEntity(spectator),"occupied work stand");
        var neighbour=EntityType.COW.create(s.w);
        neighbour.moveTo(stand.getX()+1.5,stand.getY(),stand.getZ()+.5,0,0);
        s.ok(s.w.addFreshEntity(neighbour),"second stand occupied");
        run(15);
        s.ok(o.why==ANIMAL&&o.cursor==30&&s.w.isEmptyBlock(center),"keep the central step clear");
        boolean wide=false;
        for(int i=0;i<240&&o.cursor<34;i++){
            long now=s.w.getGameTime()+1;s.tableTime(now);s.w.tickNonPassenger(worker);b.step(now);
            if(o.cursor==33&&stand.distToCenterSqr(worker.position())>5)wide=true;
            var path=worker.getNavigation().getPath();
            if(wide&&o.cursor==33)s.ok(path==null||path.isDone()||!path.getTarget().equals(stand),
                "do not recall a worker from a legal outside stand before placement");
            s.ok(!worker.getBoundingBox().inflate(.2,0,.2).intersects(spectator.getBoundingBox()),
                "the approach must not push the bystander");
        }
        s.ok(wide&&o.cursor>=34&&s.w.getBlockState(center).is(Blocks.COBBLESTONE_STAIRS)&&
            spectator.isAlive()&&spectator.position().equals(stationary)&&worker.person.assigned==stand.asLong()&&
            !stand.equals(worker.day.spot),"worker sidesteps an occupied stand without reassigning the job");
        spectator.discard();neighbour.discard();
    }
    void controlledArrival(Order o){
        var at=o.plan().stand;
        var dest=new net.minecraft.world.level.ChunkPos(at);
        s.ok(Watch.loaded(s.w,at,1),"loaded fixture terrain");
        // GameTest's synchronous order clock does not tick the world's
        // entity loader. Set tracking explicitly, as in the real shore replay.
        if(o.kind==Kind.BARRACKS){
            int timber=o.wood,stone=o.stone;
            var carrier=worker.getUUID();
            sections.updateChunkStatus(dest,net.minecraft.world.level.entity.Visibility.HIDDEN);
            arrive(at);run(60);
            s.ok(Watch.loaded(s.w,at,1)&&s.w.getEntity(carrier)==null&&o.phase==Phase.LOADED&&
                o.cursor==0&&o.why==LABOUR&&o.crew.equals(List.of(carrier))&&o.wood==timber&&o.stone==stone,
                "hidden carrier keeps the whole consignment");
        }
        sections.updateChunkStatus(dest,net.minecraft.world.level.entity.Visibility.TICKING);
        if(o.kind!=Kind.BARRACKS)arrive(at);
        s.ok(s.w.getEntity(worker.getUUID())==worker&&sections.canPositionTick(at),
            "tracked physical worker at "+at);
    }
    void facilities(){
        var kinds=List.of(Kind.GRANARY,Kind.HOME,Kind.MILL,Kind.MARKET,Kind.BARRACKS,Kind.SMITH,Kind.ROAD);
        r.accept(2,150,"fixture timber");r.accept(3,100,"fixture rock");
        int i=0;
        for(var k:kinds){
            var d=plan(k,-20+13*(i%4),i<4?16:-19,i%4);i++;
            // The right-hand stair needs one legal dirt footing. A visitor
            // will occupy the usual stand after the left stair is in place.
            var pad=d.plan().origin.at(1,-1,5);
            if(k==Kind.GRANARY){
                s.w.setBlock(pad.below(),Blocks.DIRT.defaultBlockState(),2);
                s.w.setBlock(pad,Blocks.AIR.defaultBlockState(),2);
            }
            arrive(depot.north());var o=sign(d);run(10);
            s.ok(o.phase==Phase.LOADED,"physical withdrawal "+k+" "+o.why);
            controlledArrival(o);run(60);int cursor=o.cursor;
            s.ok(b.pause(o,true)==OK,"pause");run(100);
            s.ok(o.cursor==cursor&&b.pause(o,false)==OK,"paused cursor");
            if(k==Kind.GRANARY){
                s.ok((o.footings&o.plan().bit(pad.above()))!=0,"validated shallow footing");
                resumeCrew(o);clearOwnApproach(o);
                s.ok(s.w.getBlockState(pad).is(Blocks.DIRT),"right stair gained its footing only after the worker stepped clear");
            }
            run(1500);
            s.ok(o.phase==Phase.OPEN&&Works.facilities(s.w,0,k).size()==1,"commissioned "+k+" "+o.phase+"/"+o.why+" "+
                o.cursor+" "+BlockPos.of(o.block)+" visible="+(s.w.getEntity(worker.getUUID())==worker)+
                " tracked="+sections.canPositionTick(worker.blockPosition())+" crew="+o.crew.size());
            var facility=o.plan().facility;
            if(k==Kind.GRANARY){
                var slot=Granary.at(x.f,facility);
                s.ok(slot!=null&&slot.count(Warehouse.WHEAT)==0,"empty real store");
                s.ok(slot.store().put(r,slot.bay(),Warehouse.WHEAT,4,"test delivery")==4&&slot.count(Warehouse.WHEAT)==4,"branch delivery");
                s.ok(b.plots.removable(o).reason()==ANIMAL,"the outer work position is still inside the demolition perimeter");
                arrive(o.plan().stand);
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
        if(finished<0){
            var pos=BlockPos.of(o.block);
            say("Last obstruction "+pos+" stand="+o.plan().stand+" worker="+worker.position()+" cell occupants="+
                s.w.getEntities((Entity)null,new net.minecraft.world.phys.AABB(pos)).stream()
                    .map(v->v.getType()+" "+v.position()+" worker="+(v==worker)).toList());
        }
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
        var gate=Provision.gate(s.w,worker,depot);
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
        cancelAfterSuccession(o);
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
    void newOccupant()throws Exception{
        var home=b.book.orders.stream().filter(o->o.phase==Phase.OPEN&&o.kind==Kind.HOME).findFirst().orElseThrow();
        var market=b.book.orders.stream().filter(o->o.phase==Phase.OPEN&&o.kind==Kind.MARKET).findFirst().orElseThrow();
        var at=home.plan().stand;
        sections.updateChunkStatus(new net.minecraft.world.level.ChunkPos(at),net.minecraft.world.level.entity.Visibility.TICKING);
        var tenant=Human.create(s.w);
        tenant.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        tenant.setVillagerData(tenant.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
        s.ok(s.w.addFreshEntity(tenant),"new household joined");
        s.watch.book.people.register(tenant.getUUID(),"district/field/0",home.site,s.w.getGameTime());
        s.ok(Life.managed(tenant),"confirmed applicant");
        for(int i=0;i<5;i++){
            s.tableTime(s.w.getGameTime()+1);s.w.tickNonPassenger(tenant);
        }
        var nav=tenant.getNavigation();
        var unrelated=home.plan().origin.at(0,1,0);
        nav.stop();
        var path=nav.createPath(unrelated,0);
        s.ok(path!=null&&path.canReach()&&nav.moveTo(path,.7),"an active route to a different building");
        var current=nav.getPath();
        int chunks=s.w.getChunkSource().getLoadedChunksCount();
        // The finished shop and POI remain intact, but a new wall blocks
        // the entire approach. The old path must not serve as proof of entry.
        var wall=new ArrayList<BlockPos>();
        for(int i=-7;i<=7;i++)for(int j=-7;j<=7;j++)if(Math.max(Math.abs(i),Math.abs(j))==7)
            for(int y=0;y<=4;y++){
                var pos=market.plan().origin.at(i,y,j);
                s.ok(s.w.isEmptyBlock(pos),"clear test perimeter "+pos);
                s.w.setBlock(pos,Blocks.OBSIDIAN.defaultBlockState(),2);wall.add(pos);
            }
        s.ok(b.plots.usable(market),"the street alone is blocked");
        for(int pass=0;pass<2;pass++){
            for(int i=0;i<b.book.orders.size()*2;i++){
                s.tableTime(s.w.getGameTime()+20);
                Households.place(s.watch);
            }
            if(pass==0){
                s.ok(tenant.person.workplace==0&&Streets.address(tenant,false)==null&&
                    s.w.getPoiManager().getFreeTickets(market.plan().facility)==1,
                    "an unrelated path must never licence an unreachable shop");
                for(var pos:wall)s.w.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            }
            s.ok(nav.getPath()==current&&unrelated.equals(nav.getTargetPos()),"checks preserve the live navigation target");
        }
        s.ok(s.w.getChunkSource().getLoadedChunksCount()<=chunks,"no terrain loaded to allocate a workplace");
        s.ok(home.plan().facility.equals(Streets.address(tenant,true)),"new bed is claimed by a real resident");
        s.ok(b.plots.removable(home).reason()==IN_USE,"cannot remove occupied room");
        say("Workplace #"+tenant.person.workplace+" expected "+market.id+" memory="+Streets.address(tenant,false)+
            " remaining tickets="+s.w.getPoiManager().getFreeTickets(market.plan().facility));
        s.ok(tenant.person.workplace==market.id&&market.plan().facility.equals(Streets.address(tenant,false)),"workplace assigned");
        var counter=Counters.find(s.hero,market.plan().facility);
        s.ok(counter!=null&&counter.merchant()==tenant,"constructed stall names its keeper");
        s.ok((Counters.personal(s.c,tenant).services()&Goods.FARM)!=0,"public service follows keeper");
        s.ok(s.w.getPoiManager().getFreeTickets(market.plan().facility)==0,"single workplace title");
        var heading=s.hero.position();
        s.hero.moveTo(X+54.5,Y,Z+15.5,0,0);
        var nearby=ShopGuide.nearby(s.watch,s.watch.chart.sites.get(0),s.hero,null,false);
        s.ok(nearby!=null&&nearby.at(market.plan().facility)!=null&&nearby.at(market.plan().facility).available(),
            "wilderness seat serves signed projects beyond the 28-block banner");
        var update=Watch.class.getDeclaredMethod("notify",net.minecraft.server.level.ServerPlayer.class,long.class);
        update.setAccessible(true);
        long time=s.w.getGameTime();
        update.invoke(s.watch,s.hero,time);
        var visitors=Watch.class.getDeclaredField("players");visitors.setAccessible(true);
        var visitor=((Map<?,?>)visitors.get(s.watch)).get(s.hero.getUUID());
        var refresh=visitor.getClass().getDeclaredField("shopUpdate");refresh.setAccessible(true);
        s.ok(refresh.getLong(visitor)==time+40,"wilderness seat continues stock refresh outside the welcome banner");
        s.hero.moveTo(heading.x,heading.y,heading.z,0,0);
        var retired=tenant.person;
        Life.depart(tenant);
        long successor=retired.arrive();
        s.ok(successor>tenant.ticket&&!Life.managed(tenant)&&retired.leave(successor)&&!Life.managed(tenant),
            "obsolete entity cannot recover a newer or subsequently released lease");
        say("House and market: active unrelated path, blocked/reopened street, single POI, unchanged navigation and zero chunk growth PASS");
    }
    void waypoints(){
        var start=new BlockPos((X>>4)*16-24,Y,Z/16*16+8);
        var end=start.east(64);
        int before=s.w.getChunkSource().getLoadedChunksCount();
        // A dry ridge above the water separates two lower endpoints.
        for(int x=0;x<=64;x+=8)for(int z=-32;z<=32;z+=8)
            s.w.setBlock(start.offset(x,30,z),Blocks.STONE.defaultBlockState(),2);
        for(int x=10;x<=27;x++)s.w.setBlock(start.offset(x,31,0),Blocks.WATER.defaultBlockState(),2);
        var point=new HaulPath(s.w,start,end).next(start);
        s.ok(!point.equals(end)&&point.getY()==Y+31&&s.w.getBlockState(point.below()).is(Blocks.STONE)&&
            s.w.getChunkSource().getLoadedChunksCount()<=before,"loaded dry waypoint uses local ground "+point);
    }
    void stairHints(){
        var old=s.watch.chart.sites;
        int chunks=s.w.getChunkSource().getLoadedChunksCount();
        var city=new Site(5,0,0,0,0,1,1,true);
        var marker=CityPlan.of(city).points.stream().filter(p->p.kind().equals("door")&&p.phase()==0)
            .findFirst().orElseThrow();
        var door=new BlockPos(X,Y+14,Z);
        var offset=door.subtract(marker.feet(city));
        var lot=new Site(5,0,offset.getX(),offset.getY(),offset.getZ(),1,1,true);
        s.watch.chart.sites=List.of(lot);
        var landing=door.above(6).north(5);var start=landing.east(6);var depot=door.east(56);
        var before=new HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(var p:List.of(door,door.below(),landing.below(),landing.south().below(),landing.south(2).below(2),
            start.below(),start.south().below(),start.south(2).below(2)))
            before.put(p,s.w.getBlockState(p));
        try{
            var stone=Blocks.STONE.defaultBlockState();
            var stair=Blocks.OAK_STAIRS.defaultBlockState();
            s.w.setBlock(door.below(),stone,2);s.w.setBlock(landing.below(),stone,2);
            s.w.setBlock(landing.south().below(),stair,2);
            s.ok(door.equals(new HaulPath(s.w,start,depot).descent(s.watch,start,32)),"an isolated stair is not a flight");
            s.w.setBlock(landing.south(2).below(2),stair,2);
            var trip=new HaulPath(s.w,start,depot);
            s.ok(door.equals(trip.descent(s.watch,start,64))&&landing.equals(trip.descent(s.watch,start,32))&&
                door.equals(trip.descent(s.watch,landing,32)),"shorter view uses the landing, then the street");
            s.ok(trip.descent(s.watch,door,32)==null,"no detour from street level");
            s.ok(door.equals(new HaulPath(s.w,start,depot.above(5)).descent(s.watch,start,64)),
                "a high depot can still require a lower exit");
            s.w.setBlock(door,stone,2);
            s.ok(trip.descent(s.watch,start,64)==null&&s.w.getChunkSource().getLoadedChunksCount()<=chunks,
                "a newly blocked exit is not a shortcut and the survey loads no terrain");
            var blocked=new HaulPath(s.w,start,depot);
            s.ok(blocked.descent(s.watch,start,64)==null,"door closed on first search");
            s.w.setBlock(door,Blocks.AIR.defaultBlockState(),2);
            s.tableTime(s.w.getGameTime()+160);
            s.ok(door.equals(blocked.descent(s.watch,start,64)),"the same trip recovers after a door reopens");
            var rotated=new HaulPath(s.w,start,depot);
            s.ok(landing.equals(rotated.descent(s.watch,start,32)),"landing initially selected");
            rotated.busyExit();
            s.ok(door.equals(rotated.descent(s.watch,start,32)),"busy landing rotates behind door");
            rotated.triedExit(false);
            s.ok(landing.equals(rotated.descent(s.watch,start,32)),"try released landing");
            rotated.triedExit(true);
            s.ok(rotated.pendingExit&&door.equals(rotated.descent(s.watch,landing,32)),
                "lower door is tried from the formerly occupied landing without a rescan");
            var distant=door.above(6).south(20);
            var far=new HaulPath(s.w,distant,depot);
            s.ok(landing.equals(far.descent(s.watch,distant,32))&&distant.distSqr(landing)>24*24,"long approach to a landing");
            far.triedExit(true);
            s.w.setBlock(start.below(),stone,2);
            s.w.setBlock(start.south().below(),stair,2);s.w.setBlock(start.south(2).below(2),stair,2);
            s.ok(door.equals(far.descent(s.watch,landing,32)),"keep the lower door across a 25-block first leg");
        }finally{
            before.forEach((p,state)->s.w.setBlock(p,state,2));
            s.watch.chart.sites=old;
        }
    }
    void neighbouringDoors(){
        var prior=s.watch.chart.sites;
        var city=new Site(5,0,0,0,0,0,1,true);
        var marks=CityPlan.of(city).points;
        var first=marks.stream().filter(p->p.id().equals("inlayer")&&p.kind().equals("door")).findFirst().orElseThrow();
        var second=marks.stream().filter(p->p.id().equals("weavers")&&p.kind().equals("door")).findFirst().orElseThrow();
        var door=new BlockPos(X,Y+22,Z);var move=door.subtract(first.feet(city));
        var site=new Site(5,0,move.getX(),move.getY(),move.getZ(),0,1,true);
        var other=second.feet(site);var start=door.above(6).east(5);
        var a=door.above(6).south(5);var b=a.west(4);var c=other.above(6).south(5);
        var before=new HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        s.watch.chart.sites=List.of(site);
        try{
            for(var at:List.of(door,other,a,a.east(),b,c)){
                before.putIfAbsent(at.below(),s.w.getBlockState(at.below()));
                s.w.setBlock(at.below(),Blocks.STONE.defaultBlockState(),2);
                if(at.equals(door)||at.equals(other))continue;
                for(int n=1;n<=2;n++){
                    var stair=at.south(n).below(n);
                    before.putIfAbsent(stair,s.w.getBlockState(stair));
                    s.w.setBlock(stair,Blocks.OAK_STAIRS.defaultBlockState(),2);
                }
            }
            var trip=new HaulPath(s.w,start,start.east(60));
            s.ok(a.east().equals(trip.descent(s.watch,start,32)),"nearest side of the wide stair");
            trip.busyExit();
            s.ok(b.equals(trip.descent(s.watch,start,32)),"a wide stair cannot crowd out a different stair");
            trip.triedExit(false);
            s.ok(door.equals(trip.descent(s.watch,start,32)),"try the nearest door");
            trip.triedExit(false);
            s.ok(c.equals(trip.descent(s.watch,start,32)),"search around the other entrance too");
            trip.triedExit(true);
            s.ok(other.equals(trip.descent(s.watch,c,32)),"descend from the second landing");
            trip.triedExit(false);
            s.ok(trip.descent(s.watch,c,32)==null,"no stale rotated landing remains after a successful leg");
            // Reaching an upper landing does not prove that its lower door is accessible.
            var alternate=new HaulPath(s.w,start,start.east(60));
            var reached=alternate.descent(s.watch,start,32);
            alternate.triedExit(true);
            s.ok(alternate.pendingExit&&door.equals(alternate.descent(s.watch,reached,32)),"take the second leg first");
            alternate.triedExit(false);
            s.ok(c.equals(alternate.descent(s.watch,reached,32)),"another house still gets its own stair survey");
            // The same untried platform can fall inside both survey windows.
            var shared=door.above(6).east(11).south(3);
            for(int n=0;n<=2;n++){
                var p=n==0?shared.below():shared.south(n).below(n);
                before.putIfAbsent(p,s.w.getBlockState(p));
                s.w.setBlock(p,n==0?Blocks.STONE.defaultBlockState():Blocks.OAK_STAIRS.defaultBlockState(),2);
            }
            var survey=new HaulPath(s.w,start,start.east(60));
            s.ok(reached.equals(survey.descent(s.watch,start,32)),"same near landing in both surveys");
            survey.triedExit(false);
            s.ok(shared.equals(survey.descent(s.watch,start,32)),"the first door also proposed the shared landing");
            var overlap=new HaulPath(s.w,start,start.east(60));
            s.ok(reached.equals(overlap.descent(s.watch,start,32)),"first landing by the near door");
            overlap.triedExit(true);
            s.ok(door.equals(overlap.descent(s.watch,reached,32)),"attempt the lower door first");
            overlap.triedExit(false);
            s.ok(shared.equals(overlap.descent(s.watch,reached,32)),"untried landing remains available to the next door");
            // Across a dividing wall, failure to reach one top must not
            // rule out the other entrance's distinct flight two cells away.
            var twin=shared.east(2);
            for(var p:List.of(shared.east(),shared.east().above(),twin.below(),twin.south().below(),twin.south(2).below(2))){
                before.putIfAbsent(p,s.w.getBlockState(p));
                s.w.setBlock(p,(p.getZ()==twin.getZ()?Blocks.STONE:Blocks.OAK_STAIRS).defaultBlockState(),2);
            }
            var divided=new HaulPath(s.w,start,start.east(60));
            for(var missed:List.of(reached,shared,door)){
                s.ok(missed.equals(divided.descent(s.watch,start,32)),"try both near tops before the second entrance");
                divided.triedExit(false);
            }
            var beside=divided.descent(s.watch,start,32);
            say("Dividing wall expected="+twin+" chosen="+beside);
            s.ok(twin.equals(beside),"the other entrance keeps the stair across a wall");
            // Two wide flights in the first house must not use up both
            // slots again when probing its neighbour.
            before.forEach((p,state)->s.w.setBlock(p,state,2));before.clear();
            var one=start.east(3);var two=one.south(4);
            for(var at:List.of(door,other,one,one.east(),one.east(2),two,two.east(),c)){
                for(int i=0;i<=(at.equals(door)||at.equals(other)?0:2);i++){
                    var p=i==0?at.below():at.south(i).below(i);
                    before.putIfAbsent(p,s.w.getBlockState(p));
                    s.w.setBlock(p,(i==0?Blocks.STONE:Blocks.OAK_STAIRS).defaultBlockState(),2);
                }
            }
            var wide=new HaulPath(s.w,start,start.east(60));
            for(var missed:List.of(one,two,door)){
                s.ok(missed.equals(wide.descent(s.watch,start,32)),"one attempt per wide flight");
                wide.triedExit(false);
            }
            var chosen=wide.descent(s.watch,start,32);
            say("Two wide flights: expected="+c+" next="+chosen);
            s.ok(c.equals(chosen),"the second house keeps a slot for its own stairs");
            // Divide the first flight. Both sides are now candidates for
            // the same door, even though their centres are two cells apart.
            for(var p:List.of(one.east(),one.east().above())){
                before.putIfAbsent(p,s.w.getBlockState(p));
                s.w.setBlock(p,Blocks.STONE.defaultBlockState(),2);
            }
            var near=start.north(2);
            var split=new HaulPath(s.w,near,near.east(60));
            s.ok(one.equals(split.descent(s.watch,near,32)),"nearest flight beside the wall");
            split.triedExit(false);
            s.ok(one.east(2).equals(split.descent(s.watch,near,32)),"same entrance keeps both sides of a wall");
        }finally{
            before.forEach((p,state)->s.w.setBlock(p,state,2));
            s.watch.chart.sites=prior;
        }
    }
    void pathDoor(){
        var at=new BlockPos(X,Y+38,Z);
        var h=Human.create(s.w);
        var tiles=new ArrayList<BlockPos>();
        try{
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
                var p=at.offset(x,-1,z);
                s.ok(s.w.isEmptyBlock(p),"clear door test floor");
                s.w.setBlock(p,Blocks.DIRT_PATH.defaultBlockState(),2);tiles.add(p);
            }
            h.moveTo(at.getX()+.5,at.getY()-.0625,at.getZ()+.5,0,0);h.setOnGround(true);
            s.tableTime(s.w.getGameTime()+1);
            s.ok(at.equals(Streets.streetCell(s.watch,h)),"the road surface is above the recessed path");
            s.watch.streets.yieldDoor(s.watch,h,s.w.getGameTime());
            say("Road doorway at "+h.position()+" chosen="+h.day.spot);
            s.ok(h.day.spot!=null&&h.day.spot.getY()==at.getY()&&!h.getNavigation().isDone(),
                "leave a flat path doorway at the walking height");
            var torch=at.above();
            s.ok(s.w.isEmptyBlock(torch)&&s.w.isEmptyBlock(torch.south()),"space for path decoration");
            tiles.add(torch);tiles.add(torch.south());
            s.w.setBlock(torch.south(),Blocks.STONE.defaultBlockState(),2);
            s.w.setBlock(torch,Blocks.WALL_TORCH.defaultBlockState(),2);
            s.ok(s.w.getBlockState(torch).is(Blocks.WALL_TORCH)&&Streets.floor(s.w,at),"allow a wall light over a path");
            s.w.setBlock(at.below(),Blocks.OAK_FENCE.defaultBlockState(),2);
            h.moveTo(at.getX()+.5,at.getY()+.5,at.getZ()+.5,0,0);h.setOnGround(true);
            s.ok(at.equals(Streets.streetCell(s.watch,h)),"a tall rail does not shift the upper stair survey");
        }finally{
            s.watch.streets.release(h);h.discard();
            for(var p:tiles)s.w.setBlock(p,Blocks.AIR.defaultBlockState(),2);
        }
    }
    void pathStep(){
        var p=new Building(Kind.GRANARY,new BlockPos(X,Y+24,Z),0,false);
        var at=p.stand.north();
        var up=p.stand.above();
        var pit=at.west().below(3);
        var actor=Human.create(s.w);
        var nav=actor.getNavigation();
        var streets=s.watch.streets;
        var blocks=List.of(at.below(),up.below(),pit);
        for(var b:blocks)s.ok(s.w.isEmptyBlock(b),"open path test cells");
        try{
            s.w.setBlock(at.below(),Blocks.DIRT_PATH.defaultBlockState(),2);
            s.w.setBlock(up.below(),Blocks.STONE.defaultBlockState(),2);
            s.w.setBlock(pit,Blocks.STONE.defaultBlockState(),2);
            actor.moveTo(at.getX()+.5,net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel(s.w,at),at.getZ()+.5,0,0);
            actor.setOnGround(true);
            var direct=nav.createPath(up,0,32);
            s.ok(actor.blockPosition().equals(at.below())&&direct!=null&&direct.canReach()&&direct.getNodeCount()==2,
                "one directly reachable upper step from a 15/16 road");
            var cell=new net.minecraft.world.phys.AABB(at);
            nav.stop();s.tableTime(s.w.getGameTime()+1);
            streets.clearStep(s.watch,actor,p,cell);
            say("Path sidestep from "+actor.position()+" expected="+up+" chosen="+actor.day.spot);
            s.ok(up.equals(actor.day.spot)&&!nav.isDone(),"a road worker can step up one block");
            streets.release(actor);nav.stop();actor.day.routeAt=0;
            s.w.setBlock(up.below(),Blocks.AIR.defaultBlockState(),2);
            int budget=streets.paths;
            streets.clearStep(s.watch,actor,p,cell);
            s.ok(streets.paths==budget&&nav.isDone(),"a two-cell drop is not a sidestep");
        }finally{
            streets.release(actor);actor.discard();
            for(var b:blocks)s.w.setBlock(b,Blocks.AIR.defaultBlockState(),2);
        }
    }
    void elevatedStreet(){
        var previous=s.watch.chart.sites;
        var city=new Site(5,0,0,0,0,1,1,true);
        var mark=CityPlan.of(city).points.stream().filter(p->p.kind().equals("door")&&p.phase()==0)
            .findFirst().orElseThrow();
        var door=new BlockPos(X,Y+45,Z);var delta=door.subtract(mark.feet(city));
        var top=door.above(6).north(7);var start=top.east(6);var target=start.east(80);
        var probe=Human.create(s.w);
        var placed=new ArrayList<BlockPos>();
        int changed=0;
        s.watch.chart.sites=List.of(new Site(5,0,delta.getX(),delta.getY(),delta.getZ(),1,1,true));
        try{
            placed.add(door.below());
            for(int i=0;i<6;i++)placed.add(door.north(i+1).above(i));
            for(int i=0;i<=86;i++)placed.add(top.east(i).below());
            for(int i=0;i<placed.size();i++){
                var p=placed.get(i);
                s.ok(s.w.isEmptyBlock(p),"clear elevated test road");
                var block=i>0&&i<=6?Blocks.OAK_STAIRS:Blocks.STONE;
                s.ok(s.w.setBlock(p,block.defaultBlockState(),2),"place elevated test block");changed++;
            }
            probe.moveTo(start.getX()+.5,start.getY(),start.getZ()+.5,0,0);probe.setOnGround(true);
            var nav=probe.getNavigation();
            s.tableTime(s.w.getGameTime()+1);
            int calls=s.watch.streets.paths;
            probe.setOnGround(false);
            var pending=probe.day.haul=new HaulPath(s.w,start,target);
            pending.pendingExit=true;
            s.ok(!s.watch.streets.haul(s.watch,probe,target,.76,false)&&
                !s.watch.streets.walk(s.watch,probe,start.east(3),.76,0)&&probe.day.routeAt==0&&
                pending.pendingExit&&s.watch.streets.paths==calls,"wait for ground without charging or dropping a leg");
            probe.setOnGround(true);probe.day.haul=null;
            s.ok(!s.watch.streets.walk(s.watch,probe,start.above(8),.76,0)&&s.watch.streets.paths==calls,
                "reject an unsupported street point without spending a search");
            probe.day.routeAt=0;
            long now=s.w.getGameTime();
            for(int i=0;i<MarketLife.RULES.pathBudget();i++)s.ok(s.watch.streets.permit(now),"full budget available");
            int denied=s.watch.streets.denied;
            s.ok(!s.watch.streets.walk(s.watch,probe,start.east(3),.76,0)&&
                !s.watch.streets.haul(s.watch,probe,start.east(3),.76,true)&&probe.day.routeAt==0&&
                s.watch.streets.denied==denied+2,"budget contention delays both searches without a long cooldown");
            s.tableTime(now+1);
            int range=Watch.loaded(s.w,start,72)?64:32;
            s.ok(Watch.loaded(s.w,start,40),"loaded test street");
            var down=nav.createPath(door,0,range);
            var ahead=nav.createPath(target,1,range);
            s.ok(down!=null&&down.canReach()&&ahead!=null&&!ahead.canReach()&&
                ahead.getEndNode().x>start.getX()+12,"a reachable low door beside an open upper road");
            nav.stop();s.tableTime(s.w.getGameTime()+1);
            s.ok(s.watch.streets.haul(s.watch,probe,target,.76,false),"start elevated leg");
            var path=nav.getPath();
            say("Elevated road range="+range+" direct="+ahead.getEndNode()+" chosen="+path.getEndNode());
            s.ok(path.getEndNode().asBlockPos().equals(ahead.getEndNode().asBlockPos()),
                "a useful upper leg must not detour via the lower street");
        }finally{
            probe.discard();s.watch.chart.sites=previous;
            for(int i=0;i<changed;i++)s.w.setBlock(placed.get(i),Blocks.AIR.defaultBlockState(),2);
        }
    }
    void earlyDeath(){
        var h=worker;
        s.ok(Life.managed(h),"resident before loss of tracking");
        var record=h.person;
        Life.depart(h);
        s.ok(!record.present&&s.w.getEntity(h.getUUID())==h,"visible again, before its first AI tick");
        s.act(h,1000);
        s.ok(!record.living()&&!record.present&&!Life.managed(h),"confirmed death before the first AI tick retires one lease");
        long ticket=record.epoch;
        Life.died(s.watch,h,s.w.getGameTime()+1);
        s.ok(record.epoch==ticket,"death replay does not allocate another lease");
        say("Visibility handoff, early death, obsolete lease and elevated dry waypoints PASS");
    }
    static void run(Scenario s)throws Exception{
        var x=new BuildingChecks(s);x.signatures();x.preview();x.districts();x.depotLevels();x.blockedCrew();x.placement();x.facilities();x.reports();x.walk();x.threshold();x.newOccupant();
        var tag=x.b.f.ledger.save(new CompoundTag());
        var n=Register.read(tag);s.ok(n.orders.size()==x.b.book.orders.size(),"retained orders");
        var raw=tag.getByteArray("Construction");raw[0]=0;tag.putByteArray("Construction",raw);
        try{Register.read(tag);throw new AssertionError("damaged projects accepted");}catch(RuntimeException expected){}
        x.waypoints();x.stairHints();x.neighbouringDoors();x.elevatedStreet();x.pathStep();x.pathDoor();x.earlyDeath();
        say("P5 crownWorks PASS checks="+s.checks);
    }
}
