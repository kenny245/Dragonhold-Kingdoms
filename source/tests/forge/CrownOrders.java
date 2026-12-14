package realm.kingdoms;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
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
    private Pioneer lord(){
        var court=new ArrayList<Pioneer>();
        for(var e:x.w.getAllEntities())if(e instanceof Pioneer p&&p.peer!=0&&!p.isRemoved()&&p.project==1)court.add(p);
        x.expect(court.size()==1&&court.get(0).peer==x.town.lord,"one resident governor "+court.size());
        return court.get(0);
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
