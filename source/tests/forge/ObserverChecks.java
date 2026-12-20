package realm.kingdoms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import static realm.kingdoms.ForgeCheck.say;

final class ObserverChecks {
    static void run(Scenario s)throws Exception{
        s.reset();
        var outsider=s.add(EntityType.VILLAGER,1,1);
        var data=outsider.getPersistentData();
        data.putInt("DragonholdSite",15);
        data.putInt("DragonholdHome",15*ResidentIndex.STRIDE);
        MinecraftForge.EVENT_BUS.post(new EntityJoinWorldEvent(outsider,s.w,true));
        s.ok(s.c.map.residence(outsider)<0&&Counters.personal(s.c,outsider)==null,"unverified tags cannot enrol an operator");
        s.ok(s.c.map.home(outsider).house()==1&&!s.watch.book.present(15*ResidentIndex.STRIDE),"visitor remains under local jurisdiction");
        var guard=s.guard(1,Human.GUARD,23,3,0);
        var hostile=s.add(EntityType.ZOMBIE,5,0);
        s.wall(true);
        float before=hostile.getHealth();
        s.ok(!guard.doHurtTarget(hostile)&&hostile.getHealth()==before,"no melee through wall");
        s.wall(false);
        s.ok(guard.doHurtTarget(hostile)&&hostile.getHealth()<before,"hostile still vulnerable in view");
        var cow=s.add(EntityType.COW,2,2);
        var calf=s.add(EntityType.COW,2,3);
        s.ok(!guard.opponent(cow),"quiet animal");
        outsider.hurt(DamageSource.mobAttack(cow),3);s.after(1);
        s.ok(guard.opponent(cow)&&!guard.opponent(calf)&&!guard.opponent(s.hero),"protect the victim without blaming another animal or player");
        var arrow=new Human.WatchArrow(s.w,guard);
        before=calf.getHealth();
        arrow.onHitEntity(new EntityHitResult(calf));
        s.ok(calf.getHealth()==before&&arrow.isRemoved(),"arrow discarded on passing bystander");
        s.after(601);
        s.ok(!guard.opponent(cow),"neutral incident expired");
        say("P5 observer loaded fake tag, local court, walled melee, hostile, neutral retaliation, passing bystander PASS");
        s.reset();
        var v=s.add(Kingdoms.HUMAN.get(),2,0);
        v.getPersistentData().putInt("DragonholdSite",3);v.getPersistentData().putInt("DragonholdHome",41);
        v.setCustomName(new TextComponent("Iris"));
        s.watch.book.adopt(v);
        s.ok(Life.managed(v),"real resident");
        s.pos(51,1);v.moveTo(52.5,Scenario.Y,1.5,0,0);
        var trader=Counters.personal(s.c,v);
        var shop=Commerce.market(s.w);var p=s.hero;
        p.getInventory().setItem(1,new ItemStack(Items.CARROT,16));
        var view=shop.openResident(p,v.blockPosition(),trader).view();
        s.ok(view!=null&&s.c.map.localResident(v)<0,"away from home and no workstation");
        int k=0;while(!view.rows().get(k).id().equals("sell_carrot"))k++;
        var request=new TradeView.Request(view.session(),view.token(),k,1);
        s.ok(Life.enlist(v,300)&&v.guard()&&shop.session(p)==null,"on duty invalidates the pre-duty quote");
        v.order.assign(v,GuardOrder.Job.COVER,v.blockPosition(),s.c.time()+40);
        s.ok(Counters.personal(s.c,v)==null&&shop.openResident(p,v.blockPosition(),trader).view()==null,"on-duty booth cannot reopen");
        var tag=v.saveWithoutId(new CompoundTag());
        s.ok(tag.getString("CustomName").contains("Iris"),"temporary title must not enter permanent name");
        s.ok(Life.enlist(v,0)&&v.getName().getString().equals("Iris"),"original name after watch");
        s.ok(shop.act(p,request,Counters.personal(s.c,v)).status()==TradeStatus.MENU&&p.getInventory().countItem(Items.CARROT)==16,
            "stale pre-watch request rejected even after release");
        view=shop.openResident(p,v.blockPosition(),Counters.personal(s.c,v)).view();
        var sale=shop.act(p,new TradeView.Request(view.session(),view.token(),k,1),Counters.personal(s.c,v));
        s.ok(sale.status()==TradeStatus.SOLD&&p.getInventory().countItem(Items.CARROT)==8,"fresh sale outside home");
        say("P5 observer distant seller, interrupted quote, identity, rechecking and resumed sale PASS");
    }
}
