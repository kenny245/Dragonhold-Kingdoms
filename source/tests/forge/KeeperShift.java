package realm.kingdoms;

import io.netty.buffer.Unpooled;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.ParleyWire.*;

/** One generated city, one six-stage charter. No client shortcut bypasses
 * the original entity interaction, keeper check or payment handler. */
final class KeeperShift extends Farm {
    KeeperShift(Scenario scenario)throws Exception{super(scenario);}
    private static Human resident(Villager v){
        if(!(v instanceof Human h&&h.resident()&&!h.guard()&&Life.managed(h)))
            throw new AssertionError("Expected one managed resident "+v.getUUID());
        return h;
    }
    private static String job(ServerPlayer p,Human h,int group){
        for(int n=0;n<128;n++){
            var reply=CivicWire.read(p,new CivicWire.Query(571+n,CivicWire.Book.PEOPLE,-1,group,n));
            if(reply==null)break;
            var buf=new FriendlyByteBuf(Unpooled.buffer());
            try{
                reply.write(buf);
                if(!CivicWire.Page.read(buf).equals(reply))throw new AssertionError("civic role changed on wire");
            }finally{buf.release();}
            for(var row:reply.rows())if(row.entity()==h.getId()){
                if(row.group()!=group||row.first()!=h.person.site||!row.where().equals(h.blockPosition())||
                    !row.job().equals(group==3?"dragonkingdoms.talk.guard."+h.duty():
                        "entity.minecraft.villager."+Registry.VILLAGER_PROFESSION.getKey(h.getVillagerData().getProfession()).getPath()))
                    throw new AssertionError("wrong public role "+row);
                return row.job();
            }
            if((n+1)*CivicWire.SIZE>=reply.total())break;
        }
        throw new AssertionError("unreachable person row "+h.getUUID()+" group="+group);
    }
    static void foreignAudience(WorldChecks x,Villager v){
        var h=resident(v);
        var page=Parley.current(x.host);
        x.verify(page!=null&&page.person().equals(h.getUUID())&&page.has(TRADE)&&page.has(CIVIL)&&
            !page.has(ORDERS),"real sneak audience, no Orange authority over foreign grain keeper "+page);
        var reply=Parley.respond(x.host,ParleyChecks.ask(page,Act.ENLIST));
        x.verify(reply!=null&&reply.reply()==Reply.NO_AUTHORITY&&!h.guard(),"foreign recruitment refused");
        Parley.respond(x.host,ParleyChecks.ask(reply,Act.CLOSE));
    }
    static void capital(WorldChecks x,Villager v,BlockPos desk){
        var h=resident(v);var id=h.getUUID();var who=h.person;
        var market=Commerce.market(x.w);
        var page=market.session(x.host).view();
        var initial=job(x.host,h,1);
        int n=0;while(!page.rows().get(n).id().equals("buy_wheat"))n++;
        var request=new TradeView.Request(page.session(),page.token(),n,1);
        var before=new Tray(x.host);var till=market.book.stock.holder(who.site,id);
        int food=till.count("wheat");
        x.verify(food==160&&who.site==9&&Counters.personal(x.watch.court,h)!=null,"real grain stock");
        // The simulation's own authorized duty transition, after the player
        // was denied above. No desk/house ownership is reassigned.
        x.verify(Life.enlist(h,40)&&h.guard()&&h.slot==-1&&h.resident()&&h.house()==3,"temporary local watch");
        var guard=job(x.host,h,3);
        Commerce.handle(x.host,request);
        x.verify(market.session(x.host)==null&&Counters.personal(x.watch.court,h)==null&&
            before.matches(x.host)&&market.book.sequence==0&&till.count("wheat")==food,
            "same-day obsolete quote refused and stock preserved");
        var closed=Counters.find(x.host,desk);
        x.verify(closed!=null&&closed.merchant()==null,"public desk closes during military leave "+closed);
        x.clock(41);
        x.verify(Life.tick(x.watch,h)&&!h.guard()&&h.person==who&&h.getUUID().equals(id)&&
            x.w.getEntity(id)==h&&job(x.host,h,1).equals(initial),"expiry restores person and role");
        x.verify(Counters.find(x.host,desk).merchant()==h&&market.book.stock.holder(who.site,id)==till&&
            till.count("wheat")==food,"same operator and stock after service");
        say("P5 city "+id+" role="+initial+" -> "+guard+" -> "+initial+
            " foreign order rejected, temporary shift expired, stale quote unpaid, stock="+food);
    }
    private boolean click(Human h){
        var ev=new PlayerInteractEvent.EntityInteract(x.hero,InteractionHand.MAIN_HAND,h);
        return MinecraftForge.EVENT_BUS.post(ev);
    }
    private int bread(TradeView menu){
        for(int i=0;i<menu.rows().size();i++)if(menu.rows().get(i).id().equals("buy_bread"))return i;
        throw new AssertionError("missing farmer bread");
    }
    private Page order(Page page,Act act,Reply answer){
        var request=ParleyChecks.ask(page,act);
        var reply=Parley.respond(x.hero,request);
        x.expect(reply!=null&&reply.reply()==answer,"order "+act+" expected "+answer+" got "+reply);
        x.expect(Parley.respond(x.hero,request)==null,"duplicate parley");
        return reply;
    }
    void border()throws Exception{
        x.establish(0);
        x.watch.court.recognize(x.hero);x.f.govern();
        var homes=x.residents(false);
        x.expect(homes.size()==6&&homes.stream().allMatch(v->v instanceof Human h&&Life.managed(h)&&h.resident()),"six charter residents");
        var h=homes.stream().map(KeeperShift::resident).filter(v->{
            var shop=Counters.personal(x.watch.court,v);
            return shop!=null&&Goods.offered(Goods.get(shop.origin(),"buy_bread"),shop.services(),shop.site(),shop.origin());
        }).findFirst().orElseThrow();
        var who=h.person;var id=h.getUUID();int slot=ResidentIndex.slot(h);
        var p=x.hero;p.moveTo(h.getX()+.25,h.getY(),h.getZ(),0,0);
        p.getInventory().items.set(0,new ItemStack(Mint.SILVER.get()));
        var initial=job(p,h,1);
        var market=Commerce.market(x.w);
        var desk=Counters.assigned(x.watch,who.site,h);
        x.expect(desk!=null&&Counters.find(p,desk).merchant()==h,"staffed border counter");
        x.expect(click(h)&&market.session(p)!=null&&market.session(p).direct(),"original direct interaction");
        var view=market.session(p).view();
        var buy=new TradeView.Request(view.session(),view.token(),bread(view),1);
        int cost=view.rows().get(bread(view)).unit();
        int stored=market.book.stock.count(who.site,id,"bread");
        Commerce.handle(p,buy);Commerce.handle(p,buy);
        x.expect(new Tray(p).amount(new ItemStack(Items.BREAD))==3&&new Tray(p).total()==100-cost&&
            market.book.sequence==1&&market.book.stock.count(who.site,id,"bread")==stored-3,"one bread delivery and receipt");
        view=market.session(p).view();
        Commerce.handle(p,new TradeView.Request(view.session(),view.token(),TradeView.TALK,0));
        var page=Parley.current(p);
        x.expect(page!=null&&page.person().equals(id)&&page.has(ORDERS)&&page.has(TRADE),"shop-to-person royal entry "+page);
        page=order(page,Act.ENLIST,Reply.ENLIST);
        x.expect(!h.guard()&&Counters.personal(x.watch.court,h)!=null,"preview leaves shop open");
        page=order(page,Act.CONFIRM,Reply.ENLISTED);
        var guard=job(p,h,3);
        x.expect(h.guard()&&h.slot==-1&&page.has(GUARD)&&!page.has(TRADE)&&
            Counters.personal(x.watch.court,h)==null&&x.watch.book.occupied(x.town.id)==6,"one guard no second household");
        x.expect(Counters.find(p,desk).merchant()==null,"border counter also closes");
        page=order(page,Act.DISMISS,Reply.DISMISS);
        page=order(page,Act.CONFIRM,Reply.DISMISSED);
        x.expect(!h.guard()&&h.person==who&&h.getUUID().equals(id)&&ResidentIndex.slot(h)==slot&&
            page.has(TRADE)&&job(p,h,1).equals(initial)&&Counters.find(p,desk).merchant()==h,
            "original job, household and licence on dismissal");
        x.expect(Parley.respond(p,ParleyChecks.ask(page,Act.SHOP))==null&&market.session(p)!=null&&
            market.session(p).counter().merchant()==h&&market.book.stock.count(who.site,id,"bread")==stored-3&&
            market.book.sequence==1,"same shelf on new authorized session");
        say("P5 frontier "+x.town.name+" residents=6 uuid="+id+" slot="+slot+" role="+initial+" -> "+guard+
            " -> "+initial+" delivered=3 bread "+stored+" -> "+(stored-3)+" price="+cost+" receipt=1 PASS");
    }
}
