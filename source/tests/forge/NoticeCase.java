package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.*;
import com.google.gson.Gson;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Justice.*;

/** A controlled 36-point local mark with no further events. */
class NoticeCase {
    final Scenario a;
    final long start;
    final UUID id;
    final Justice.File file;
    final Mark mark;
    NoticeCase(Scenario s)throws Exception{
        a=s;a.reset();start=a.c.time();id=a.hero.getUUID();
        a.law.help(id,1,new UUID(70,12),Help.CARE,start,a.c);
        file=a.law.peek(id,1);file.loss=36;file.esteem=0;file.last=start;
        mark=new Mark();mark.points=36;mark.since=start;mark.hot=start+750;
        file.seals.put(3,mark);
    }
    Reputation.Entry at(int tick){
        a.tableTime(start+tick);
        return Reputation.make(a.c,a.hero).rows().get(1).towns().stream().filter(e->e.key()==3).findFirst().orElseThrow();
    }
    static void prior(Scenario s)throws Exception{
        var q=new NoticeCase(s);
        var early=q.at(0);var middle=q.at(4200);var late=q.at(12600);
        s.ok(early.grade()==EXPEL&&early.detail().contains("630")&&middle.grade()==REFUSE&&late.grade()==OBSERVE,"CP7 time drift");
        var shop=s.add(EntityType.VILLAGER,2,0);var offer=s.deal(shop);
        s.ok(!s.interact(shop).isCanceled(),"reopened");
        shop.setTradingPlayer(s.hero);shop.openTradingScreen(s.hero,shop.getDisplayName(),1);
        var menu=(MerchantMenu)s.hero.containerMenu;
        menu.getSlot(0).set(new ItemStack(Items.EMERALD,offer.getCostA().getCount()));
        s.ok(menu.getSlot(2).hasItem(),"result staged");
        q.mark.points=36;q.mark.since=s.c.time();
        s.ok(q.file.grade(3,s.c.time())==EXPEL,"access changed before click");
        menu.clicked(2,0,ClickType.QUICK_MOVE,s.hero);
        s.ok(offer.getUses()==1,"prior menu used an expired quote before its next periodic check");
        s.hero.closeContainer();
        var m=new Expanse();m.govern(29,false);
        var decoded=new Gson().fromJson(new String(Chronicle.view(m),StandardCharsets.UTF_8),Expanse.class);
        s.ok(!m.accepts()&&decoded.accepts(),"CP7 grant drift");
        m.govern(90,true);decoded=new Gson().fromJson(new String(Chronicle.view(m),StandardCharsets.UTF_8),Expanse.class);
        s.ok(!m.accepts()&&decoded.accepts(),"CP7 revolt drift");
        say("CP8 control "+early.detail()+"; actual 4200=REFUSE, 12600=OBSERVE, report granted at 29 and in revolt, stale trade completed");
    }
}
