package realm.kingdoms;

import java.util.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Justice.*;

/** Test the actual transmitted rows and live server decisions. */
final class Notices extends NoticeCase {
    Notices(Scenario a)throws Exception{super(a);}
    private void ok(boolean v,String what){a.ok(v,what);}
    private void rejected(FriendlyByteBuf packet,String what){
        try{Reputation.read(packet);throw new AssertionError("Accepted "+what);}
        catch(IllegalArgumentException expected){ok(true,what);}
    }
    private void invalidReports(){
        var packet=new FriendlyByteBuf(Unpooled.buffer());
        try{
            Reputation.make(a.c,a.hero).write(packet);
            packet.writeByte(0);
            rejected(packet,"trailing court data");
            packet.clear();Reputation.make(a.c,a.hero).write(packet);
            packet.setByte(0,11);
            rejected(packet,"unknown current banner");
            packet.clear();packet.writeZero(Reputation.MAX_BYTES+1);
            rejected(packet,"oversized court packet");
        }finally{packet.release();}
    }
    private Reputation.Entry entry(int tick,int expected){
        var current=at(tick);
        var packet=new FriendlyByteBuf(Unpooled.buffer());
        try{
            Reputation.make(a.c,a.hero).write(packet);
            ok(packet.readableBytes()<=Reputation.MAX_BYTES,"bounded court packet");
            var row=Reputation.read(packet).rows().get(1);
            ok(row.towns().contains(current)&&!packet.isReadable(),"court packet");
        }finally{packet.release();}
        ok(current.grade()==expected&&file.grade(3,a.c.time())==expected,"real grade "+tick+" "+current.detail());
        return current;
    }
    private void clock(){
        invalidReports();
        var shop=a.add(EntityType.VILLAGER,2,0);var offer=a.deal(shop);
        var firstEntry=entry(0,EXPEL);
        ok(firstEntry.notice()==Reputation.Notice.EXILE&&firstEntry.seconds()==210&&firstEntry.tradeSeconds()==630,
            "localized exile and trade deadlines");
        String first=firstEntry.detail();
        ok(first.contains("210 秒后可返回")&&first.contains("630 秒后可交易"),"two deadlines "+first);
        ok(entry(4199,EXPEL).detail().contains("1 秒后可返回"),"ceiling near return");
        ok(a.interact(shop).isCanceled(),"trade still barred in exile");
        a.c.lastDelivery.put(id,start+4199);a.tableTime(start+4200);a.c.step();
        ok(a.c.lastDelivery.get(id)==start+4200,"exile deadline bypassed normal refresh delay");
        var refused=entry(4200,REFUSE);
        ok(refused.notice()==Reputation.Notice.REFUSAL&&refused.seconds()==420,"localized refusal deadline");
        String middle=refused.detail();
        ok(middle.contains("可返回")&&middle.contains("420 秒"),"remaining refusal");
        ok(entry(12599,REFUSE).detail().contains("1 秒"),"ceiling near reopening");
        ok(a.interact(shop).isCanceled(),"last refused tick");
        a.c.lastDelivery.put(id,start+12599);a.tableTime(start+12600);a.c.step();
        ok(a.c.lastDelivery.get(id)==start+12600,"refusal deadline bypassed normal refresh delay");
        ok(entry(12600,OBSERVE).detail().contains("报价提高")&&file.trade(3,a.c.time())>0,"trade resumes with surcharge");
        ok(!a.interact(shop).isCanceled(),"actual reopening at 12600");
        shop.setTradingPlayer(a.hero);shop.openTradingScreen(a.hero,shop.getDisplayName(),1);
        ok(offer.getCostA().getCount()>Scenario.RATE&&a.hero.received.get(0).getCostA().getCount()==offer.getCostA().getCount(),
            "reopening quote matches client packet");
        a.hero.closeContainer();
        mark.hot=start+15700;
        ok(entry(12600,EXPEL).detail().contains("155 秒后可返回"),"active resistance extends time");
        mark.hot=0;mark.writ=1;file.debt=1;
        ok(entry(12600,WANTED).detail().contains("通缉"),"warrants do not expire on the ordinary clock");
        say("CP8 notice "+first+" / "+middle+" / 12600 OBSERVE, exact boundaries and wire PASS");
    }
    private void orders()throws Exception{
        var x=new FrontierWorld(a);x.prepare(FrontierWorld.X,FrontierWorld.Z,4);x.base();
        a.c.book.ruler=id;
        a.law.help(id,0,new UUID(1,2),Help.CARE,a.c.time(),a.c);
        var f=a.law.peek(id,0);var m=x.m;
        for(boolean signed:new boolean[]{false,true})for(boolean revolt:new boolean[]{false,true})for(int morale:new int[]{29,30,31,99}){
            m.govern(72,false);m.permit(signed);
            f.revolt=revolt;f.loyalty=morale;
            x.f.govern();
            var view=x.visible();boolean grant=!revolt&&morale>=30;
            ok(view.charter==signed&&view.accepts()==grant&&view.departures(0)==(signed&&grant),"eligibility on atlas");
            ok(view.mandate()==m.mandate()&&view.mandate()==Mandate.assess(morale,revolt),"one decision");
            var packet=Chronicle.view(m);
            var raw=com.google.gson.JsonParser.parseString(new String(packet,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            // Only a named peer may carry this field. The player's personal
            // morale is deliberately private, even in a nested report.
            for(var entry:raw.getAsJsonArray("realms")){
                var realm=entry.getAsJsonObject();
                var peers=m.realms[realm.get("id").getAsInt()].peers;
                for(var item:realm.getAsJsonObject("peers").getAsJsonArray("members")){
                    var row=item.getAsJsonObject();
                    var n=peers.find(row.get("id").getAsInt());
                    ok(row.remove("loyalty").getAsInt()==n.loyalty,"published loyalty belongs to that peer");
                }
            }
            ok(!raw.toString().contains("\"loyalty\":")&&!BookIO.JSON.toJson(m).contains("\"mandate\":"),
                "no personal ledger duplication");
            f.loyalty=morale<30?0:81;x.f.govern();
            ok(Arrays.equals(packet,Chronicle.view(m)),"same eligibility, different personal score, identical packet");
            f.loyalty=morale;x.f.govern();
            if(signed){m.permit(false);ok(!m.charter,"pause allowed");}
        }
        f.revolt=false;f.loyalty=90;x.f.govern();
        x.f.toggle(a.hero,true);
        ok(!m.charter,"GameTest visitor has no owner authority");
        f.loyalty=29;x.f.govern();m.permit(true);
        ok(!m.charter&&!m.departures(0),"changed eligibility rechecked");
        say("CP8 wire 29/30/31/99 x signature x revolt, visitor denial, owner pause rule PASS");
    }
    private int count(Item item){
        int total=0;
        for(var s:a.hero.getInventory().items)if(s.is(item))total+=s.getCount();
        if(a.hero.containerMenu.getCarried().is(item))total+=a.hero.containerMenu.getCarried().getCount();
        return total;
    }
    private void market()throws Exception{
        for(String change:List.of("normal","refuse","bell","price","beforeOpen","delayedOpen","pickup","unrelated")){
            a.reset();var vendor=a.add(EntityType.VILLAGER,2,0);var offer=a.deal(vendor);
            a.law.help(id,1,new UUID(13,5),Help.CARE,a.c.time(),a.c);
            var f=a.law.peek(id,1);f.esteem=0;
            int startUses=offer.getUses();int cost=offer.getCostA().getCount();
            var mark=new Mark();mark.since=a.c.time();mark.points=20;
            if(!change.equals("unrelated"))ok(!a.interact(vendor).isCanceled(),"initial permission");
            boolean before=change.equals("beforeOpen")||change.equals("delayedOpen");
            if(change.equals("delayedOpen"))a.tableTime(a.c.time()+1);
            if(before)f.seals.put(3,mark);
            vendor.setTradingPlayer(a.hero);vendor.openTradingScreen(a.hero,vendor.getDisplayName(),1);
            if(before){
                ok(a.hero.containerMenu==a.hero.inventoryMenu&&vendor.getTradingPlayer()==null,"stale during opening");
                continue;
            }
            ok(a.hero.containerMenu instanceof MerchantMenu,"real server menu");
            var menu=(MerchantMenu)a.hero.containerMenu;
            menu.getSlot(0).set(new ItemStack(Items.EMERALD,cost));
            ok(menu.getSlot(2).hasItem(),"result prepared");
            switch(change){
                case "refuse","pickup" -> f.seals.put(3,mark);
                case "price" -> f.esteem=50;
                case "bell" -> {
                    var scene=new Response.Scene();scene.local=scene.bell=true;scene.gate=3;scene.house=1;
                    scene.ends=a.c.time()+200;scene.noise=vendor.blockPosition();a.c.response.alarms.add(scene);
                    ok(Reputation.make(a.c,a.hero).rows().get(1).towns().stream().anyMatch(t->t.detail().contains("暂停交易")),"closure visible");
                }
            }
            // No intervening server tick. Both click modes must use current permission.
            menu.clicked(2,0,change.equals("pickup")?ClickType.PICKUP:ClickType.QUICK_MOVE,a.hero);
            if(change.equals("normal")||change.equals("unrelated")){
                ok(count(Items.BREAD)==2&&offer.getUses()==startUses+1&&count(Items.EMERALD)==0,"valid purchase "+change);
                a.hero.closeContainer();
            }else{
                ok(a.hero.containerMenu==a.hero.inventoryMenu&&offer.getUses()==startUses&&count(Items.BREAD)==0&&
                    count(Items.EMERALD)==cost,"revoked transaction "+change+" emeralds="+count(Items.EMERALD));
            }
            ok(offer.getCostA().getCount()==cost,"quote cleared "+change);
        }
        say("CP8 real merchant menu clicks: normal, unmanaged, revoked, alarm, repriced, pickup/quick-move PASS");
    }
    private void relief()throws Exception{
        a.reset();a.law.help(id,0,new UUID(17,5),Help.CARE,a.c.time(),a.c);
        var f=a.law.peek(id,0);f.loyalty=31;
        a.hero.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EMERALD,COST*2));
        ok(a.c.payment(a.hero,0).allowed(),"eligible to pay after authority check");
        long stamp=f.quoteStamp();
        a.c.pay(a.hero,0,0,stamp);
        ok(count(Items.EMERALD)==COST*2,"unauthorized player denied");
        ok(!f.matches(1,stamp)&&!f.matches(0,stamp+1),"wrong instalment/deadline rejected");
        a.hero.getMainHandItem().shrink(COST+1);
        ok(!a.c.payment(a.hero,0).allowed(),"insufficient ordinary funds");
        a.c.relief(a.hero,0);
        ok(count(Items.EMERALD)==COST-1&&f.loyalty==31,"funds changed before confirmation");
        a.hero.getMainHandItem().grow(COST+1);
        a.c.relief(a.hero,0);
        ok(f.loyalty==49&&count(Items.EMERALD)==COST&&!f.matches(0,stamp),"single debit and revised receipt");
        a.c.relief(a.hero,0);
        ok(count(Items.EMERALD)==COST,"immediate duplicate");
        a.tableTime(a.c.time()+MINUTE);
        ok(a.law.canPay(id,0,a.c.time())&&!f.matches(0,stamp),"old zero-debt offer expired even after cooldown");
        say("CP8 relief quote, changed funds, authority and duplicate after cooldown PASS");
    }
    static void run(Scenario a)throws Exception{
        var test=new Notices(a);
        test.clock();test.orders();test.relief();test.market();
    }
}
