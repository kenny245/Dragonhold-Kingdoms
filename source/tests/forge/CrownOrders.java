package realm.kingdoms;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Exercise the wire request and production command gate on a disposable owner world. */
final class CrownOrders extends Farm {
    CrownOrders(Scenario a)throws Exception{super(a);}
    private Chronicle.Order appointment(int who){
        return new Chronicle.Order(x.town.id,who,x.town.seal,x.m.turn);
    }
    private void send(Chronicle.Order order){
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            order.write(buf);
            var request=Chronicle.Order.read(buf);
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
