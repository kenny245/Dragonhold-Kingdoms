package realm.kingdoms;

import java.util.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Expanse.Launch;
import static realm.kingdoms.FrontierWorld.*;

/** Requests from a synthetic owner in a disposable GameTest world. Production
 * ownership checks, both messages, and both server actions are unmodified. */
final class OwnerOrders {
    final Scenario a;
    final FrontierWorld x;
    final Justice.File file;
    OwnerOrders(Scenario s)throws Exception{
        a=s;x=new FrontierWorld(a);x.prepare(X,Z,4);x.base();
        x.expect(Court.owner(a.hero)&&a.hero.getUUID().equals(a.c.book.ruler),"synthetic integrated owner");
        x.m.towns.clear();put(x.f,"geo",OldWorld.geo());x.f.reserve();x.cRefresh();
        a.law.help(a.hero.getUUID(),0,new UUID(5,8),Justice.Help.CARE,a.c.time(),a.c);
        file=a.law.peek(a.hero.getUUID(),0);
    }
    private void report(Mandate gate,boolean signed,Launch status){
        x.f.govern();
        var before=BookIO.JSON.toJson(x.m);
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            var report=Chronicle.report(a.hero,x.f);
            var frames=new AtlasFrames();
            byte[] bytes=null;
            for(int pos=0;pos<report.data().length;pos+=AtlasFrames.FRAME){
                Chronicle.Report.frame(report.grant(),report.launch(),report.data(),pos).write(buf);
                var data=Chronicle.Report.read(buf);
                bytes=frames.accept(data.size(),data.offset(),data.data());
                x.expect(data.grant()&&data.launch()==status&&buf.readableBytes()==0,"report frame");
            }
            var m=Chronicle.decode(bytes);
            x.expect(report.grant()&&m.mandate()==gate&&m.charter==signed&&report.launch()==status&&buf.readableBytes()==0,
                "live order report "+m.mandate()+"/"+m.charter+"/"+report.launch());
        }finally{buf.release();}
        x.expect(before.equals(BookIO.JSON.toJson(x.m)),"preview never sends, pays, or changes a cooldown");
    }
    private void orders(){
        var r=x.m.realms[0];
        file.loyalty=30;report(Mandate.ELIGIBLE,false,Launch.UNSIGNED);
        file.loyalty=29;x.f.toggle(a.hero,true);
        report(Mandate.LOW_MORALE,false,Launch.UNSIGNED);
        x.expect(r.launches==0,"changed authority blocked");
        file.loyalty=30;r.grain=0;x.f.toggle(a.hero,true);
        report(Mandate.ELIGIBLE,true,Launch.SUPPLIES);
        x.expect(r.launches==0&&a.hero.messages.stream().anyMatch(v->v.contains("物资不足")),"signed, supply shortfall visible");
        r.grain=80;report(Mandate.ELIGIBLE,true,Launch.READY);
        var ledger=x.f.ledger;
        var old=(BitSet)ledger.occupied.clone();
        var map=x.f.geo;
        for(var c:map.cells)if(Math.max(Math.abs(c.x()),Math.abs(c.z()))<3328)ledger.occupied.set(c.key());
        map.scouting=true;
        report(Mandate.ELIGIBLE,true,Launch.SCOUTING);
        x.expect(!x.f.exhausted(),"incomplete survey");
        map.scouting=false;
        report(Mandate.ELIGIBLE,true,Launch.NO_SITE);
        x.expect(x.f.exhausted(),"unreachable land is not a usable fallback");
        int remote=Survey.tile(-1440,-96);
        ledger.occupied.clear(remote);
        report(Mandate.ELIGIBLE,true,Launch.READY);
        ledger.claims.note(new net.minecraft.core.BlockPos(-1440,65,-96),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),false);
        report(Mandate.ELIGIBLE,true,Launch.NO_SITE);
        x.expect(x.f.exhausted(),"a player claim blocks the only reachable plot");
        ledger.occupied.clear();ledger.occupied.or(old);
        file.loyalty=29;report(Mandate.LOW_MORALE,true,Launch.BLOCKED);
        x.f.toggle(a.hero,false);report(Mandate.LOW_MORALE,false,Launch.UNSIGNED);
        file.loyalty=99;file.revolt=true;x.f.toggle(a.hero,true);
        report(Mandate.REVOLT,false,Launch.UNSIGNED);
        x.expect(a.hero.messages.stream().anyMatch(v->v.contains("叛乱")),"specific rebellion reason");
        file.revolt=false;file.loyalty=31;r.grain=80;x.f.toggle(a.hero,true);x.f.toggle(a.hero,true);
        x.expect(x.m.charter&&r.launches==1&&x.m.towns.size()==1,"one new party after duplicate request");
        file.revolt=true;report(Mandate.REVOLT,true,Launch.BLOCKED);
        x.f.toggle(a.hero,false);report(Mandate.REVOLT,false,Launch.UNSIGNED);
        file.revolt=false;
        for(int i=0;i<12;i++){x.f.govern();x.m.advance(x.f.geo,k->false,false);}
        x.expect(x.m.town(1).stage>0&&r.launches==1,"old party continues without another signature");
        say("CP8 simulated owner: live report, revocation, shortage, duplicate signing, pause and one party PASS");
    }
    private Reputation.Row quote(){
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{Reputation.make(a.c,a.hero).write(b);return Reputation.read(b).rows().get(0);}
        finally{b.release();}
    }
    private void pay(Reputation.Row q){a.c.pay(a.hero,0,q.debt(),q.stamp());}
    private void payments(){
        file.loyalty=31;file.debt=0;
        var stack=new ItemStack(Items.EMERALD,24);a.hero.setItemInHand(InteractionHand.MAIN_HAND,stack);
        // Signing left the owner by an unbuilt camp. Payment requires a
        // peaceful, established delivery office even for the sovereign.
        a.pos(320,320);
        x.expect(!quote().pay()&&stack.getCount()==24,"unsettled land cannot take payment");
        a.pos(0,0);
        var q=quote();x.expect(q.pay(),"owner eligible at a settled office "+q.recovery());
        stack.setCount(7);pay(q);
        x.expect(!quote().pay()&&stack.getCount()==7&&file.loyalty==31,"cash changed after quote");
        stack.setCount(24);file.debt=1;pay(q);
        x.expect(stack.getCount()==24&&file.debt==1,"changed debt did not collect");
        file.debt=0;q=quote();pay(q);pay(q);
        x.expect(stack.getCount()==16&&file.loyalty==49&&!quote().pay(),"one instalment and cooldown");
        a.tableTime(a.c.time()+Justice.MINUTE);var next=quote();
        x.expect(next.pay()&&next.stamp()!=q.stamp(),"new offer after cooldown");
        pay(q);x.expect(stack.getCount()==16&&file.loyalty==49,"old confirmation expired");
        pay(next);x.expect(stack.getCount()==8&&file.loyalty==67,"only new confirmation debited");
        say("CP8 simulated owner: changed cash/debt, double payment and expired quote across cooldown PASS");
    }
    private void care()throws Exception{
        a.pos(0,0);
        put(x.watch.chart,"sites",List.of(new Site(0,0,0,Scenario.Y-1,0,0)));
        a.c.map.sites.put(0,new Justice.Place(0,0,0,0,"橙旗王都"));
        x.f.audience.pulse();
        Human visitor=null;
        for(var e:a.w.getAllEntities())if(e instanceof Human p&&p.crew()&&p.peer!=0){visitor=p;break;}
        x.expect(visitor!=null,"orange candidate on open ground, no imported castle");
        var n=x.m.realms[0].peers.find(visitor.peer);
        int trust=n.trust;
        a.hero.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BREAD,2));
        a.hero.setShiftKeyDown(true);visitor.setHealth(5);
        for(int i=0;i<2;i++)
            MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(a.hero,InteractionHand.MAIN_HAND,visitor));
        a.hero.setShiftKeyDown(false);
        x.expect(visitor.getHealth()==17&&n.trust>trust&&n.memories.size()==1,"only credited care changes trust");
        x.f.checkMarches();x.saveAndReturn();
        var back=x.visible().realms[0].peers.find(n.id);
        x.expect(back.trust==n.trust&&back.recall().contains("亲受救济"),"care persisted to atlas");
        x.expect(x.m.realms[0].peers.members.stream().filter(v->!v.memories.isEmpty()).count()==1,"no remote hearsay");
        say("P3 CP2 two bread treatments, one memory after NBT reload. Trust "+trust+" -> "+back.trust);
    }
    private void nomination(){
        var r=x.m.realms[0];var line=r.peers.line;
        var request=Decree.designate(x.m,0,8);
        x.f.order(x.hero,request);
        x.expect(line.heir==8,"player nomination");
        r.peers.find(8).loyalty=29;
        x.m.advance(x.f.geo,k->true,false);x.f.changed();x.f.order(x.hero,request);
        x.expect(line.heir==0&&x.a.hero.messages.stream().anyMatch(s->s.contains("不再具备继承资格")&&s.contains("忠诚")),"disqualification notice");
        say("P3 CP6 player nomination and disqualification at 29, stale seal rejected");
    }
    static void run(Scenario s)throws Exception{
        var test=new OwnerOrders(s);test.orders();test.payments();test.care();test.nomination();
    }
}
