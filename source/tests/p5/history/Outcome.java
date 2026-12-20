package realm.kingdoms;

import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import static realm.kingdoms.ForgeCheck.*;

/** A branch of the twice-opened historical world. Neither the legacy
 * input nor the checked rollback copy participates in the death trial. */
final class Outcome {
    private static final Site SITE=new Site(3,1,-896,131,44,0);
    private static final BlockPos WINDOW=new BlockPos(-917,132,34);
    private static Frontier frontier(Watch w)throws Exception{
        if(w.frontier==null){
            // The flat GameTest arena has no natural frontier. Use the same
            // integration hook as ProvisionChecks, with the actual Ledger.
            w.frontier=new Frontier(w,w.world);
        }
        return w.frontier;
    }
    private static void store(Watch w,ServerPlayer p,Path buyer,boolean back)throws Exception{
        var f=frontier(w);
        if(!back)check(Provision.register(w.world,3,WINDOW),"new granary in the checked village");
        var a=Granary.at(f,WINDOW);
        check(a!=null&&a.reachable(p)&&f.deposits.recover(p),"nearby granary, valid receipt");
        if(!back){
            check(a.store().put(a.owner(),a.bay(),Warehouse.WHEAT,17,"historical fixture")==17,"known 17 wheat delivery");
            var menu=new Granary.Menu(7,p.getInventory(),a);
            check(menu.stillValid(p)&&menu.getSlot(3).getItem().getCount()==17,"shown in the wheat column");
            p.moveTo(-930.5,132,34.5,0,0);
            menu.clicked(3,0,ClickType.QUICK_MOVE,p);
            check(!menu.stillValid(p)&&a.count(Warehouse.WHEAT)==17&&p.getInventory().countItem(Items.WHEAT)==0,"no distant withdrawal");
            p.moveTo(-919.5,132,33.5,0,0);
            check(menu.stillValid(p),"back at the same window");
            menu.clicked(3,0,ClickType.QUICK_MOVE,p);menu.removed(p);
            NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),buyer.toFile());
        }
        check(f.deposits.recover(p)&&a.count(Warehouse.WHEAT)==0&&p.getInventory().countItem(Items.WHEAT)==17&&
                f.ledger.transferred==1&&!f.ledger.depotHolds.contains(1L),"one actual withdrawal, committed on both sides");
        say("P5 DEPOT near=17 distant=0 stock=0 transfer=1 readback="+back);
    }
    // Reintroduce the same old record after its disk instance has gone.
    // Removing only NoAI tests a normal tick and a hit before the first tick.
    private static Human again(Watch w,CompoundTag raw){
        var h=Human.create(w.world);h.load(raw.copy());
        check(h.isAlive()&&!h.isNoAi()&&h.getInventory().countItem(Items.POTATO)==11,
            "live copy of the same pre-death inventory");
        check(w.world.addFreshEntity(h),"isolated late callback must actually run");
        return h;
    }
    static void inspect(Watch w,ServerPlayer p,Path buyer,boolean back)throws Exception{
        var book=Commerce.market(w.world).book;
        check(book.stock.traders.size()==1,"one inherited shop");
        var id=book.stock.traders.keySet().iterator().next();
        var person=w.book.people.get(id);
        check(person!=null&&person.site==10&&book.stock.count(10,id,"bread")==30,"keeper and 30 loaves");
        store(w,p,buyer,back);
        if(!back){
            check(id.equals(w.book.tenant(SITE,0))&&w.world.getEntity(id) instanceof Human,"original body and registration");
            var h=(Human)w.world.getEntity(id);
            check(Life.managed(h)&&h.person==person&&person.living(),"active identity");
            check(h.hurt(net.minecraft.world.damagesource.DamageSource.OUT_OF_WORLD,100f)&&h.isDeadOrDying(),"lethal damage");
            w.court.step();
            long died=person.died;
            check(died>=0&&person.health==0&&w.book.tenant(SITE,0)==null,"vacancy follows real death");
            for(int t=0;t<25&&!h.isRemoved();t++)h.tick();
            w.court.step();
            check(h.isRemoved()&&person.died==died,"one confirmed death");
            w.world.getDataStorage().save();
        }
        check(!person.living()&&w.book.tenant(SITE,0)==null&&w.book.people.at(10).stream().noneMatch(v->v.id.equals(id)),
            "dead record not restored to the live register");
        if(System.getProperty("check.phase").equals("archiveOutcomeLate")){
            var area=new net.minecraft.world.phys.AABB(WINDOW).inflate(12);
            var drops=net.minecraft.world.entity.item.ItemEntity.class;
            var before=w.world.getEntitiesOfClass(drops,area).stream().map(v->v.getUUID()).toList();
            check(w.world.getEntity(id) instanceof Human,"controlled stale body loaded");
            var stale=(Human)w.world.getEntity(id);
            check(stale.isNoAi(),"controlled non-thinking duplicate");
            var image=stale.saveWithoutId(new CompoundTag());
            int ticks=0;
            while(ticks<30&&!stale.isRemoved()){stale.tick();ticks++;}
            say("P5 LATE alive="+stale.isAlive()+" removed="+stale.isRemoved()+" managed="+Life.managed(stale)+
                " counter="+(Counters.personal(w.court,stale)!=null)+" potato="+stale.getInventory().countItem(Items.POTATO));
            check(w.world.getEntity(id)==null&&ticks==1,"old body absent");
            image.remove("NoAI");
            var ordinary=again(w,image);ordinary.tick();
            check(id.equals(ordinary.getUUID())&&ordinary.isRemoved()&&w.world.getEntity(id)==null,"early normal tick");
            var struck=again(w,image);
            check(!struck.hurt(net.minecraft.world.damagesource.DamageSource.OUT_OF_WORLD,100f)&&struck.isRemoved()&&w.world.getEntity(id)==null,
                "damage cannot run before old-body protection");
            w.court.step();
            say("P5 LATE NoAI=1 ordinary=1 damageBeforeTick=blocked");
            check(w.world.getEntitiesOfClass(drops,area).stream().map(v->v.getUUID()).toList().equals(before),
                "removal spawned duplicate loot");
            check(!person.living()&&person.died>=0&&w.book.tenant(SITE,0)==null,"late entity cannot occupy a slot");
            say("P5 LATE no duplicate drops, vacancy preserved");
        }
        check(w.world.getEntity(id)==null,"old body absent");
        say("P5 DEATH "+id+" died="+person.died+" vacancy=120 bread=30 readback="+back);
    }
}
