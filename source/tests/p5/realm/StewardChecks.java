package realm.kingdoms;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.*;
import static realm.kingdoms.Stewardship.*;
import static realm.kingdoms.Works.*;

final class StewardChecks {
    private static final UUID KING=new UUID(45,781);
    static void budget(){
        int good=0,lost=0;
        for(int h=0;h<8;h++)for(int g=0;g<4;g++)for(int wealth=0;wealth<3;wealth++)for(var t:Task.values()){
            var m=new Expanse();m.found(new Expanse.Founding(h,0,g,0,1,wealth));
            var s=m.steward;var r=m.realms[0];var k=Steward.kindFor(t);
            ok(Steward.taskFor(k)==t,"distinct facility maps");
            ok(s.configure(KING,true,0,ALWAYS,BOTH,ALL,48,CIVIL)&&s.tick(KING,true,true),"commission");
            var before=r.fiscal.assess(m,r,2,k.wood,k.stone);int old=r.wood;
            ok(r.fiscal.canStart(m,r)==before.canStartBefore(),"forecast before");
            if(before.canStartBefore())good++;
            if(before.conflict())lost++;
            if(h==5&&g==1&&wealth==1&&t==Task.CROFT)
                ok(before.conflict()&&before.after().equals(new Fiscal.Need(0,4,0)),"Jadeport needs four timber");
            ok(s.fund(m,t,true,k.wood,k.stone,1,13,16)&&!s.fund(m,t,true,k.wood,k.stone,1,13,16),"one debit");
            ok(r.fiscal.canStart(m,r)==before.canStartAfter()&&r.wood==old-k.wood&&s.used==k.wood+k.stone,
                "quote agrees with charge");
        }
        ok(good==576&&lost==244,"all 768 opening decisions: "+good+"/"+lost);
        var m=new Expanse();m.found(new Expanse.Founding(5,0,1,0,1,1));
        var s=m.steward;var r=m.realms[0];
        m.turn=1;
        ok(s.configure(KING,true,0,ALWAYS,BOTH,ALL,48,EXPAND)&&s.tick(KING,true,true),"policy");
        s.review(m,15);
        ok(!s.softHoldActive(m)&&!m.charter,"goal alone is not a charter");
        m.permit(true);
        s.review(m,15);
        ok(s.softHoldActive(m)&&s.check(m,Task.CROFT,true,12,5)==SAVING&&r.held(2)==0&&r.wood==76,"soft only");
        ok(r.reserve("direct",0,12,5)&&r.release("direct"),"manual takes priority");
        m.turn=20;
        s.review(m,15);
        ok(s.softHoldActive(m),"20th turn still protected");
        m.turn=21;s.review(m,15);
        ok(!s.softHoldActive(m)&&s.check(m,Task.CROFT,true,12,5)==WAIT,"release at one day");
        m.turn++;s.review(m,15);
        ok(!s.softHoldActive(m),"no perpetual renewal");
        r.accept(2,1,"new timber");s.review(m,15);
        ok(s.softHoldActive(m),"new material permits review");
        ok(s.configure(KING,true,s.revision,OFF,BOTH,ALL,48,EXPAND)&&
            s.configure(KING,true,s.revision,ALWAYS,BOTH,ALL,48,EXPAND)&&s.tick(KING,true,true),"same-day toggle");
        s.review(m,15);ok(!s.softHoldActive(m),"no cooldown bypass");
        m.turn+=20;s.review(m,16);ok(s.softHoldActive(m),"new survey");
        var pending=new Expanse.Town();pending.id=1;pending.stage=-1;m.towns.add(pending);
        ok(!s.softHoldActive(m),"no second reserve for a departing party");
        m.towns.clear();m.permit(false);
        ok(!s.softHoldActive(m)&&!s.tick(null,false,false),"invalid authority");
        info("768 choices: 576 funded, 244 conflicts; held stock, expiry, earlier orders and cooldown");
    }
    static void district(ForgeCheck t)throws Exception{
        var f=t.f;var b=f.buildings;var r=f.sim.realms[0];var s=f.sim.steward;
        var at=t.dock.east(32);t.warm(at,24);
        for(int x=-19;x<=19;x++)for(int z=-19;z<=19;z++)
            t.w.setBlock(at.offset(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
        var d=new Draft(Kind.GRANARY,at.getX(),at.getY(),at.getZ(),0,1,96,0);
        ok(Parley.orders(t.watch.court,t.king)&&DistrictPermit.check(b,d,63<<2)==Reason.OK,"valid private mandate");
        int only=1<<Task.GRANARY.ordinal();
        ok(s.configure(KING,true,s.revision,ALWAYS,BOTH,only,48,CIVIL)&&s.tick(KING,true,true),"local manager");
        DistrictPermit.issue(b,t.king,d,63<<2);
        var area=b.book.district(0);
        area.mask=1<<Kind.BARRACKS.ordinal();
        int n=b.book.next,wood=r.wood;
        ok(!f.manager.handles(0,Kind.BARRACKS)&&f.manager.handles(0,Kind.GRANARY),"no overlapping masks");
        DistrictPermit.step(b,40);
        var barracks=b.book.find(n);
        ok(barracks!=null&&barracks.kind==Kind.BARRACKS&&area.balance==56&&s.spentToday(f.sim.turn)==0,
            "barracks must not starve "+area.hold);
        ok(b.cancel(barracks)==Reason.OK&&r.wood==wood,"ordinary receipt");
        f.sim.turn++;
        area.mask=1<<Kind.GRANARY.ordinal();n=b.book.next;
        DistrictPermit.step(b,80);
        ok(b.book.next==n&&r.wood==wood,"steward owns only this kind");
        var select=Steward.class.getDeclaredMethod("select",long.class);select.setAccessible(true);
        var search=Steward.class.getDeclaredMethod("search",net.minecraft.server.level.ServerPlayer.class,long.class);
        search.setAccessible(true);
        select.invoke(f.manager,200L);search.invoke(f.manager,t.king,205L);
        var o=b.book.find(n);
        ok(o!=null&&o.delegated&&o.kind==Kind.GRANARY&&s.spentToday(f.sim.turn)==24&&area.balance==32&&
            area.mask==0&&wood-r.wood==16,"one authorised delegated order "+s.status);
        DistrictPermit.step(b,240);
        ok(b.book.next==n+1&&wood-r.wood==16,"no second charge");
        f.manager.stop();ok(!f.manager.owns(o),"released work lease");
        o.phase=Phase.CANCELLED;o.wood=o.stone=0;r.accept(2,16,"returned");r.accept(3,8,"returned");
        ok(f.manager.rebuildable(o),"explicit rebuild after retirement");
        int rev=s.revision;
        ok(!f.manager.approve(t.king,rev-1,o,o.seal)&&f.manager.approve(t.king,rev,o,o.seal)&&
            !f.manager.approve(t.king,rev,o,o.seal),"rebuild requires a current sovereign revision");
        ok(!f.manager.rebuildable(o)&&Ledger.read(f.ledger.save(new CompoundTag())).sim.steward.rebuild.contains(new Rebuild(o.id,o.seal)),
            "one persisted permit");
        // An old completed granary does not fulfil a newly issued permit on
        // another lot. Old cancellations, however, still require consent.
        var previous=o.signer;long seal=o.seal;
        r.peers.line.seal++;
        ok(f.manager.rebuildable(o)&&!f.manager.approved(o)&&!f.manager.approve(t.king,s.revision,o,seal),"no stale seal after succession");
        ok(f.manager.approve(t.king,s.revision,o,f.sim.authoritySeal(o.site))&&f.manager.approved(o)&&o.seal==seal&&o.signer.equals(previous),
            "new approval preserves the retired seal");
        r.peers.line.seal--;
        o.signer=UUID.randomUUID();
        ok(!f.manager.approved(o)&&f.manager.rebuildable(o)&&f.manager.approve(t.king,s.revision,o,f.sim.authoritySeal(o.site)),
            "a new sovereign may approve a predecessor's closed order");
        var renewed=Ledger.read(f.ledger.save(new CompoundTag()));
        ok(renewed.sim.steward.rebuild.contains(new Rebuild(o.id,f.sim.authoritySeal(0)))&&
            renewed.construction.find(o.id).signer.equals(o.signer),"a fresh permit keeps the previous signer's record");
        o.signer=previous;
        var permit=new Draft(Kind.GRANARY,d.x()+11,d.y(),d.z(),d.turn(),1,24,0);
        o.phase=Phase.OPEN;o.cursor=o.plan().parts.size();
        f.sim.turn++;s.tick(KING,true,true);
        DistrictPermit.issue(b,t.king,permit,1|(1<<(Kind.GRANARY.ordinal()+2)));
        area=b.book.district(0);
        ok(!f.manager.handles(0,Kind.GRANARY),"existing building leaves new area to approved district");
        int order=b.book.next;
        DistrictPermit.step(b,320);
        var added=b.book.find(order);
        ok(added!=null&&!added.delegated&&area.balance==0&&area.mask==0&&r.wood==wood-16,
            "one extra store in second approved district "+area.hold);
        ok(b.cancel(added)==Reason.OK&&r.wood==wood,"undo second plot");
        o.phase=Phase.CANCELLED;o.cursor=0;
        ok(f.manager.handles(0,Kind.GRANARY)&&!f.manager.approved(o),"no revival of a cancelled order");
        info("new reign requires fresh consent and a second district grant funds exactly one additional facility");
        int already=b.book.orders.size();
        while(b.book.orders.size()<256){
            var history=new Order(d,0,KING,Parley.seal(t.watch.court,0),b.book.next++);
            history.phase=Phase.REMOVED;b.book.orders.add(history);
        }
        var oldMask=area.mask;
        s.tick(KING,true,true);select.invoke(f.manager,400L);
        ok(s.status==FULL&&b.book.orders.size()==256&&area.mask==oldMask,"no automatic deletion for space");
        b.book.orders.subList(already,b.book.orders.size()).clear();
        ok(!s.tick(UUID.randomUUID(),true,false)&&!s.running,"wrong sovereign");
        ok(!s.tick(KING,false,false)&&!s.running,"rebellion or revoked authority");
        info("district barracks survived steward, covered granary paid once, stopped lease, full register and explicit rebuild");

        var court=t.watch.court;
        var open=Justice.class.getDeclaredMethod("open",UUID.class,int.class);
        open.setAccessible(true);
        var mandate=(Justice.File)open.invoke(court.law,KING,0);
        int loyalty=mandate.loyalty;mandate.loyalty=12;
        int prior=s.revision;
        long authority=Parley.seal(court,0);
        f.manager.configure(t.king,prior,ALWAYS,BOTH,ALL,144,CIVIL,0,authority);
        ok(!f.sim.accepts()&&s.revision==prior&&s.mode==ALWAYS,"no expansion of a suspended mandate");
        f.manager.configure(t.king,prior,OFF,CAPITAL,0,24,CIVIL,o.id,authority);
        ok(s.revision==prior&&!f.manager.approved(o),"rebuild request still checks the ruler's mandate");
        f.manager.configure(t.king,prior,OFF,BOTH,only,48,CIVIL,0,authority);
        ok(s.mode==OFF&&s.issuer==null&&s.revision==prior+1,"a ruler can withdraw during unrest");
        mandate.loyalty=loyalty;f.govern();
        ok(!s.tick(KING,true,false),"no silent reactivation after unrest");

        f.sim.turn++;
        ok(s.configure(KING,true,s.revision,ALWAYS,BOTH,ALL,24,CIVIL)&&s.tick(KING,true,false),"strict mandate");
        var mill=new Draft(Kind.MILL,d.x()+11,d.y(),d.z(),d.turn(),1,48,0);
        DistrictPermit.issue(b,t.king,mill,1|(1<<(Kind.MILL.ordinal()+2)));
        var low=b.book.district(0);
        int priorSpend=s.spentToday(f.sim.turn);
        DistrictPermit.step(b,440);
        ok(low.hold==Reason.BUDGET&&low.balance==48&&s.spentToday(f.sim.turn)==priorSpend,
            "incompatible budgets are explicit "+low.hold+" balance="+low.balance+" previous="+priorSpend);
        low.mask=1<<Kind.GRANARY.ordinal();
        DistrictPermit.step(b,480);
        ok(low.hold==Reason.REBUILDABLE&&low.balance==48,"old cancellation still needs separate approval");
        ok(s.configure(KING,true,s.revision,ALWAYS,BOTH,ALL,48,CIVIL)&&s.tick(KING,true,false),"full mandate");
        var edge=LandGrid.tile(16383,16383);
        s.holdParcel=edge+1;
        ok(LandGrid.valid(edge)&&s.valid(f.sim.turn),"rightmost survey cell survives save");
        s.holdParcel=0;
        info("unrest withdrawal, shared limits, reapproval and survey boundary PASS");
        returnAtTown(t);
    }
    private static void returnAtTown(ForgeCheck t)throws Exception{
        var f=t.f;var b=f.buildings;var m=f.sim;var r=m.realms[0];var s=m.steward;
        m.turn+=Expanse.DAY;
        var center=t.dock.south(380);int key=Justice.FRONTIER+1;
        var town=new Expanse.Town(0,true);
        town.id=1;town.name="South";town.x=center.getX();town.z=center.getZ();
        town.y=center.getY()-1;town.base=town.y;town.stage=town.made=2;town.residents=7;town.surveyed=true;
        m.towns.add(town);t.watch.court.map.refresh();
        var work=center.east(54);
        t.warm(center.east(27),48);
        for(int x=-2;x<61;x++)for(int z=-4;z<=8;z++)
            t.w.setBlock(center.offset(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
        var d=new Draft(Kind.HOME,work.getX(),work.getY(),work.getZ(),0,1,48,0);
        ok(t.watch.court.player(t.watch.court.book.ruler)==t.king,"a present ruler asks for a depot");
        ok(b.plots.owner(d)==key&&Provision.depot(t.w,0,d)==null,"direct settlement beyond capital supply range");
        t.w.setBlock(center,Mint.GRANARY.get().defaultBlockState(),2);
        var local=town.local;var bay=local.warehouse.add(key,center.asLong());
        ok(Granary.at(f,center).owner()==local&&f.manager.handles(key,Kind.HOME),"town warehouse and authority");
        f.alarms.sample(key,0,true,center,center.east(),t.w.getGameTime());
        ok(!f.manager.handles(key,Kind.HOME),"a local alarm blocks new autonomous work");
        f.alarms.restored(key);
        var o=new Order(d,key,KING,Parley.seal(t.watch.court,key),b.book.next++);
        int wood=r.wood,stone=r.stone;
        ok(s.fund(m,Task.HOME,false,d.wood(),d.stone(),o.id,d.x(),d.z()),"signed materials");
        o.delegated=true;o.wood=d.wood();o.stone=d.stone();
        b.book.orders.add(o);b.phase(o,Phase.WORKING);
        var part=o.plan().parts.get(0);
        ok(b.plots.place(o,part,t.king)==Reason.OK,"one real foundation block");
        b.recordPart(o,part);
        int remainingWood=o.wood,remainingStone=o.stone;
        ok(b.cancel(o)==Reason.OK&&o.phase==Phase.RETURNING&&o.from==0,"on-site return first");
        var hand=t.clerk;var stand=o.plan().stand;
        t.tickEntities(stand);t.tickEntities(center.north());
        hand.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        ok(Life.managed(hand),"named carrier");
        long next=(t.w.getGameTime()/40+2)*40;
        f.alarms.sample(key,0,true,center,center.east(),t.w.getGameTime());
        b.step(next);
        ok(o.why==Reason.DANGER&&o.from==0&&o.wood==remainingWood&&local.wood==0,"no work during alarm");
        f.alarms.restored(key);
        next+=40;b.step(next);
        ok(o.from==bay.at&&o.phase==Phase.RETURNING&&o.crew.contains(hand.getUUID())&&local.wood==0,
            "pickup only at a remote delegated job "+o.why+" cargo "+o.from);
        // The original receiver is demolished after the worker has taken
        // custody. Do not reissue cargo or send it to the former address.
        t.w.setBlock(center,Blocks.AIR.defaultBlockState(),2);
        var alternate=center.south(5);t.tickEntities(alternate.north());
        t.w.setBlock(alternate,Mint.GRANARY.get().defaultBlockState(),2);
        var replacement=local.warehouse.add(key,alternate.asLong());
        ok(bay.broken&&replacement!=null,"lost receiver and real replacement");
        next+=40;b.step(next);
        ok(o.from==replacement.at&&o.crew.get(0).equals(hand.getUUID())&&o.wood==remainingWood&&
            o.stone==remainingStone&&local.wood+local.stone==0,"return redirected in flight "+o.why);
        // A new fief seal never authorizes itself. After explicit adoption
        // the original royal store can receive the same carried surplus.
        var royal=center.east(4);
        ok(Provision.register(t.w,0,key,royal),"a registered royal branch near the fief");
        for(int title:new int[]{1,0}){
            town.lord=title;town.seal++;
            next+=40;b.step(next);
            ok(o.why==Reason.DENIED&&o.wood==remainingWood&&o.stone==remainingStone,"no return under stale authority");
            var query=new BuildingWire.Query(900+title,0,BuildingWire.Action.ADOPT,o.id,key,0,o.draft());
            var terms=b.desk.handle(t.king,query);
            ok(terms!=null&&terms.proof()!=0&&b.desk.handle(t.king,query.signed(terms.proof())).signed(),
                "explicit adoption under the current seal");
            if(title==0)t.w.setBlock(royal,Blocks.AIR.defaultBlockState(),2);
            next+=40;b.step(next);
            ok(o.from==(title==0?replacement.at:royal.asLong())&&o.crew.get(0).equals(hand.getUUID())&&
                o.wood==remainingWood&&o.stone==remainingStone,"authorized address only, same goods and carrier "+o.why);
        }
        hand.moveTo(alternate.getX()+.5,alternate.getY(),alternate.getZ()-.5,0,0);
        int fill=local.room(Warehouse.WOOD);
        ok(local.accept(Warehouse.WOOD,fill,"other shipment")==fill,"local wood bay fills on the way");
        b.step(next+40);
        ok(o.phase==Phase.RETURNING&&o.why==Reason.SHORT&&o.wood==remainingWood&&o.stone==0&&
            local.stone==remainingStone&&local.wood==fill&&local.issue(0,fill,0,"consumed while waiting"),"partial physical refund");
        b.step(next+80);b.step(next+120);
        ok(o.phase==Phase.CANCELLED&&o.crew.isEmpty()&&o.wood+o.stone==0&&local.wood==remainingWood&&
            local.stone==remainingStone&&wood-r.wood==d.wood()&&stone-r.stone==d.stone()&&b.cancel(o)==Reason.STALE,
            "one physical return of unspent materials "+o.why);
        info("outlying job, local alarm, one stone footing, one worker and one real refund PASS");
        ShopPermitChecks.outlyingShop(t,key,work.south(16));
        m.towns.clear();t.watch.court.map.refresh();
        ShopPermitChecks.independentShops(t);
    }

}
