package realm.kingdoms;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import static realm.kingdoms.Decree.Action.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Exercise the wire request and production command gate on a disposable owner world. */
final class CrownOrders extends Farm {
    CrownOrders(Scenario a)throws Exception{super(a);}
    private Decree appointment(int who){
        return Decree.request(x.m,x.town,Decree.Action.APPOINT,who,0);
    }
    private void send(Decree order){
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            Chronicle.write(order,buf);
            var request=Chronicle.read(buf);
            x.expect(buf.readableBytes()==0&&order.equals(request),"wire");
            x.f.order(x.hero,request);
        }finally{buf.release();}
    }
    private Human lord(){
        var court=new ArrayList<Human>();
        for(var e:x.w.getAllEntities())if(e instanceof Human p&&p.crew()&&p.peer!=0&&!p.isRemoved()&&p.project==1)court.add(p);
        x.expect(court.size()==1&&court.get(0).peer==x.town.lord,"one resident governor "+court.size());
        return court.get(0);
    }
    private boolean interact(Entity target){
        return MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(x.hero,InteractionHand.MAIN_HAND,target));
    }
    private void reply(){
        x.m.turn++;x.town.writ.step(x.m,x.town);
    }
    private void firstFief()throws Exception{
        x.base();
        x.m.turn=0;
        var t=x.town;t.occupier=t.builder=0;t.stage=t.made=6;t.residents=15;t.order=60;
        send(appointment(8));
        x.expect(t.lord==8&&t.local.grain==30&&t.provision()==80,"new fief");
    }
    private void appeal()throws Exception{
        firstFief();
        x.town.local.grain=100;
        send(Decree.request(x.m,x.town,DEMAND,0,50));reply();
        send(Decree.request(x.m,x.town,INSIST,0,0));
        x.m.turn+=2;x.town.accounts.step(x.m,x.town);
        x.saveAndReturn();
        var t=x.town;
        x.expect(t.writ.completed==50&&t.accounts.owed==0&&Petition.current(x.m,t)==Petition.APPEAL,"paid, rations short");
        send(Decree.request(x.m,t,FOCUS,Development.FARM.ordinal(),0));
        x.saveAndReturn();t=x.town;
        var view=x.visible();
        x.expect(t.writ.action==FOCUS&&t.local.grain==50&&Petition.current(x.m,t)==Petition.APPEAL&&
            Petition.current(view,view.town(1))==Petition.APPEAL,"appeal survives unrelated order and reload");
        var verdict=Decree.request(x.m,t,GRANT,Petition.APPEAL.ordinal(),0);
        int grain=x.m.realms[0].grain;
        send(verdict);send(verdict);
        x.saveAndReturn();t=x.town;
        x.expect(x.m.realms[0].grain==grain-20&&t.accounts.supplying()&&!t.rationAppeal,"one ruling on reload");
        say("Appeal after farming order at 50/80, one relief decision");
    }
    private void cancel(){
        send(Decree.request(x.m,x.town,AID,1,10));
        send(Decree.request(x.m,x.town,RECALL,0,0));
    }
    private void recalls()throws Exception{
        firstFief();cancel();send(appointment(24));
        x.m.turn++;x.town.accounts.step(x.m,x.town);cancel();
        x.expect(!new String(Chronicle.view(x.m),java.nio.charset.StandardCharsets.UTF_8).contains("brokenPromises"),
            "unheard reports stay on the server");
        for(int now=2;now<=4;now++){
            x.saveAndReturn();x.m.turn=now;
            x.town.accounts.step(x.m,x.town);
            var report=x.visible().realms[0];
            x.expect(report.grain==50&&report.peers.find(8).trust==16&&report.peers.find(24).trust==(now==2?52:26),
                "one recall per former or current beneficiary, watch "+now);
        }
        say("Recall news at watches 2/3, former trust 16, new trust 26, treasury 50");
    }
    private void defer()throws Exception{
        firstFief();
        send(Decree.request(x.m,x.town,WAIVE,0,0));
        var order=Decree.request(x.m,x.town,DEFER,0,0);
        send(order);send(order);
        x.saveAndReturn();
        var m=x.visible();var t=m.town(1);var a=t.accounts;
        x.expect(a.exempt==20&&a.next==41&&a.owed==0&&t.local.grain==30&&m.realms[0].grain==50&&
            Petition.current(m,t)==Petition.NONE,"deferred future assessment, no debt or appeal on reload");
        x.m.turn=41;x.town.accounts.step(x.m,x.town);
        send(Decree.request(x.m,x.town,DEFER,0,0));
        x.saveAndReturn();
        x.expect(x.town.accounts.owed==10&&x.town.accounts.next==81&&Petition.current(x.m,x.town)==Petition.APPEAL,
            "real debt retained after its due date");
        say("Exemption 20, collection 21 -> 41, owed 0, no appeal until the real assessment");
    }
    void review()throws Exception{
        appeal();recalls();defer();
    }
    void writs()throws Exception{
        x.establish(0);send(appointment(8));
        var t=x.town;t.residents=15;t.local.grain=100;t.order=60;
        send(Decree.request(x.m,t,DEMAND,0,50));reply();
        x.expect(x.visible().town(1).writ.proposed==20&&t.local.grain==100,"counter-offer, no debit");
        var stale=Decree.request(x.m,t,ALLOW,0,0);
        x.saveCensus();t=x.town;x.f.audience.pulse();
        var peer=lord();var player=x.hero;
        var stack=new ItemStack(Items.WHEAT,48);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        player.setShiftKeyDown(true);
        x.expect(!interact(peer)&&stack.getCount()==48,"no long-distance donation");
        player.moveTo(peer.getX()+.7,peer.getY(),peer.getZ(),0,0);
        player.setShiftKeyDown(false);x.expect(!interact(peer)&&stack.getCount()==48,"no implicit payment");
        player.setShiftKeyDown(true);
        x.expect(interact(peer)&&stack.getCount()==18&&t.local.grain==130,"30 hand delivered");
        interact(peer);send(stale);
        x.expect(stack.getCount()==18&&t.writ.state==Writ.State.CLOSED&&!t.accounts.collecting()&&t.accounts.owed==0,"no stale collection");
        t.local.grain=100;t.order=60;
        send(Decree.request(x.m,t,DEMAND,0,50));reply();
        send(Decree.request(x.m,t,INSIST,0,0));
        x.expect(t.local.grain==50&&t.order==50&&t.accounts.tax.remaining()==50,"pressure and shortfall");
        var villager=x.residents(false).get(0);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        player.moveTo(villager.getX()+.7,villager.getY(),villager.getZ(),0,0);
        x.expect(interact(villager)&&x.a.hero.messages.stream().anyMatch(s->s.contains("居民申诉")),"real registered appellant");
        var judgement=Decree.request(x.m,t,GRANT,Petition.APPEAL.ordinal(),0);
        int reserve=x.m.realms[0].grain;
        send(judgement);send(judgement);
        x.expect(t.order==54&&x.m.realms[0].grain==reserve-20&&t.accounts.supplying(),"one relief decision");
        x.saveCensus();t=x.town;x.m.turn+=2;t.accounts.step(x.m,t);
        x.expect(t.writ.completed==50&&t.local.grain==70&&x.m.realms[0].grain==reserve+30,"aid and tribute accounted independently");
        say("P3 CP5 hand wheat 48 -> 18, stale order rejected, second demand 50, real villager appeal paid 20 once");
    }
    void service()throws Exception{
        x.establish(0);
        put(x.watch.chart,"sites",List.of(new Site(0,0,0,Scenario.Y-1,0,0)));
        var t=x.town;
        x.watch.postBudget=5;x.f.pulse();
        x.expect(x.watch.active.size()==5,"five original posts "+x.watch.active.size());
        int defence=t.standing();
        var roster=new HashMap<Integer,UUID>();
        for(var unit:x.watch.active.values()){
            unit.setHealth(13);roster.put(unit.slot,unit.getUUID());
            if(unit.duty()==Human.RANGER)unit.arrows=17;
        }
        x.f.field.remember();
        send(Decree.request(x.m,t,CALL,0,0));reply();x.f.muster.levies();
        x.expect(t.detached()&&t.standing()==defence-1&&x.watch.active.size()==4,"one less guard");
        int vacated=2008+t.service.post;
        var uuid=roster.get(vacated);
        x.expect(uuid.equals(t.service.person)&&!new String(Chronicle.view(x.m),java.nio.charset.StandardCharsets.UTF_8)
            .contains(uuid.toString()),"service identity and private record");
        for(int i=0;i<4;i++){x.watch.postBudget=5;x.f.pulse();x.expect(!x.watch.active.containsKey(vacated),"not refilled");}
        x.a.pos(0,0);x.dispatch();
        var field=x.watch.active.get(3001);
        x.expect(field!=null&&field.getUUID().equals(uuid)&&field.getHealth()==13,"same person at capital");
        boolean bow=field.duty()==Human.RANGER;
        if(bow){x.expect(field.arrows==17,"levy keeps issued quiver");FieldCommand.shot(field);}
        field.setHealth(7);x.f.checkMarches();x.saveAndReturn();t=x.town;
        x.dispatch();field=x.watch.active.get(3001);
        x.expect(field!=null&&field.getUUID().equals(uuid)&&field.getHealth()==7&&(!bow||field.arrows==16),"injured and reloaded");
        x.m.turn=t.service.until;t.service.step(x.m,t);
        x.hero.moveTo(X-30,Y,Z,0,0);x.dispatch();x.dispatch();
        var returned=x.watch.active.get(vacated);
        x.expect(!x.watch.active.containsKey(3001)&&returned!=null&&returned.getUUID().equals(uuid)&&returned.getHealth()==7&&
            t.service==null&&t.standing()==defence&&(!bow||returned.arrows==16),"original slot restored");
        say("P5.5 summoned guard role "+returned.duty()+" remaining arrows "+returned.arrows);
        send(appointment(8));send(Decree.request(x.m,t,CALL,0,0));reply();x.f.muster.levies();
        x.expect(t.detached(),"lord accepts levy");
        vacated=2008+t.service.post;
        x.a.pos(0,0);x.dispatch();x.kill(x.watch.active.get(3001));
        x.expect(t.service.lost&&x.watch.book.depleted(vacated,x.w.getGameTime()),"death charged against original post");
        x.hero.moveTo(X-30,Y,Z,0,0);x.dispatch();x.dispatch();
        x.expect(!x.watch.active.containsKey(vacated)&&!x.watch.active.containsKey(3001),"no double post on death");
        say("P3 CP5 actual posts 5 -> 4 -> 5, 13 -> 7 HP same UUID at capital and home; second levy died, post waits");
    }
    void accounts()throws Exception{
        x.base();x.terrain();
        var h=x.town;h.builder=h.occupier=0;h.stage=h.made=6;h.base=Y-1;
        var s=new Expanse.Town();s.id=2;s.x=X+384;s.z=Z;s.name="山城";s.residents=6;s.stage=4;
        x.m.towns.add(s);
        var r=x.m.realms[0];r.wood=120;
        var at=x.at(15,0,-19);x.place(at,Blocks.CHEST.defaultBlockState());
        var chest=(ChestBlockEntity)x.w.getBlockEntity(at);
        chest.setItem(5,new ItemStack(Items.WHEAT,37));
        x.hero.getInventory().items.set(1,new ItemStack(Items.WHEAT,58));
        send(appointment(8));send(Decree.request(x.m,s,APPOINT,16,0));
        x.expect(r.grain==20&&h.local.grain==30&&s.local.grain==30,"last 20 left");
        var first=Decree.request(x.m,h,AID,1,20);var late=Decree.request(x.m,s,AID,1,20);
        send(first);send(late);send(first);
        x.expect(r.grain==0&&h.accounts.supplying()&&!s.accounts.supplying()&&h.local.grain==30,"serialized shared treasury");
        x.saveAndReturn();h=x.town;r=x.m.realms[0];
        x.m.turn++;h.accounts.step(x.m,h);
        x.expect(x.visible().town(1).accounts.aid.remaining()==20&&h.local.grain==30,"visible in transit");
        x.saveAndReturn();h=x.town;r=x.m.realms[0];
        x.m.turn++;h.accounts.step(x.m,h);
        x.expect(h.local.grain==50&&h.accounts.aid.received==20&&r.grain==0,"relief delivered");
        send(Decree.request(x.m,h,RATE,0,50));
        h.local.grain=100;h.residents=15;h.order=60;x.m.turn=h.accounts.next;h.accounts.step(x.m,h);
        x.expect(h.accounts.tax.remaining()==20&&h.accounts.owed==30&&r.grain==0&&h.local.grain==80,"book one consignment and debt");
        send(Decree.request(x.m,h,DEFER,0,0));x.saveAndReturn();
        h=x.town;r=x.m.realms[0];x.m.turn+=2;h.accounts.step(x.m,h);
        x.expect(h.accounts.owed==30&&r.grain==20&&h.accounts.tax.received==20,"tribute and arrears");
        send(Decree.request(x.m,h,WAIVE,0,0));
        x.expect(h.accounts.owed==0&&h.local.grain==80&&r.grain==20,"remainder waived");
        send(Decree.request(x.m,h,AID,1,20));send(Decree.request(x.m,h,RECALL,0,0));
        x.saveAndReturn();h=x.town;x.m.turn+=3;h.accounts.step(x.m,h);
        x.expect(h.accounts.aid.returned==20&&x.m.realms[0].grain==20&&h.local.grain==80,"interrupted return");
        x.expect(x.w.getBlockEntity(at)==chest&&chest.getItem(5).getCount()==37&&x.hero.getInventory().items.get(1).getCount()==58,"private property untouched");
        say("P3 CP4 one claimant, treasury 20 -> 0 -> 20, town 100 -> 80, 30 waived. Recall 20, private wheat 37/58");
    }
    void land()throws Exception{
        x.establish(0);
        var residents=x.residents(false).stream().map(Entity::getUUID).toList();
        var t=x.town;var r=x.m.realms[0];
        x.expect(t.lord==0&&x.m.stores(t)==r&&x.f.allowed(x.hero),"royal start");
        var old=appointment(8);
        send(appointment(17));x.expect(t.lord==0,"foreign applicant");
        int grain=r.grain;
        send(old);send(old);
        x.expect(t.lord==8&&t.seal==1&&r.grain==grain-30&&t.local.grain==30,"one endowment");
        var office=lord();var original=office.getUUID();office.setHealth(12);
        x.f.checkMarches();
        x.a.pos(0,0);x.f.audience.pulse();
        x.expect(office.isRemoved()&&t.lord==8,"out of sight");
        x.saveCensus();x.hero.moveTo(X-30,Y,Z,0,0);x.f.audience.pulse();
        t=x.town;r=x.m.realms[0];
        x.expect(lord().getUUID().equals(original)&&lord().getHealth()==12,"living office after reload");
        // The staffed farm can already have cut grain during the four settlement pulses.
        var lot=t.loads[0].pending()?t.loads[0]:x.m.harvested(t,1);
        x.expect(lot!=null&&lot.pending()&&lot.owner==0,"existing orange crop ready for delivery");
        int before=t.order;
        send(appointment(16));send(old);
        x.expect(t.lord==16&&t.order==before-12&&x.m.fief(8)==null&&lord().peer==16,"popular incumbent replaced");
        x.expect(t.occupier==0&&!lot.needsTransfer(0)&&x.m.deposit(t,lot,0)&&!x.m.deposit(t,lot,0)&&
            t.local.grain==32&&r.grain==grain-30,"same flag local delivery once");
        send(appointment(0));
        x.expect(t.lord==0&&r.grain==grain+2&&t.local.grain==0&&x.visible().town(1).lord==0,"direct administration");
        send(appointment(24));var doomed=lord();
        x.kill(doomed);x.pass(1);
        x.expect(t.lord==0&&r.peers.find(24)==null&&r.grain==grain+2,"local death, no second charge");
        x.saveCensus();x.people(6);
        x.expect(residents.equals(x.residents(false).stream().map(Entity::getUUID).toList()),"all original residents");
        say("P3 CP3 direct -> grant -> leave/reload -> replace -> revoke -> death. 6 unchanged households; grain "+grain+" -> "+x.m.realms[0].grain);
    }
}
