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
    }
}
