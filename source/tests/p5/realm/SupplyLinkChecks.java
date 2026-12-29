package realm.kingdoms;

import net.minecraft.nbt.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.npc.VillagerProfession;
import static realm.kingdoms.ForgeCheck.*;
import static realm.kingdoms.Warehouse.*;

/** One buyer, one shop, two depot withdrawals. The restart reads both
 * durable chains, including the market edits preceding the first ration. */
final class SupplyLinkChecks {
    static void run(ForgeCheck t)throws Exception{
        var f=t.f;var w=t.w;var p=t.king;var c=f.watch.court;var inv=p.getInventory();
        var a=Granary.at(f,t.dock);var r=f.sim.realms[0];
        ok(Provision.royalBay(a,p)&&f.deposits.recover(p),"live royal depot");
        inv.setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
        var baker=Human.create(w);
        baker.moveTo(p.getX()+1.4,p.getY(),p.getZ(),0,0);
        baker.setVillagerData(baker.getVillagerData().setProfession(VillagerProfession.FARMER));
        ok(f.watch.book.people.register(baker.getUUID(),"district/test/baker",t.seat.key(),w.getGameTime())!=null,"baker");
        ok(w.addFreshEntity(baker)&&Life.managed(baker),"enrolled baker");
        var counter=Counters.personal(c,baker);var market=Commerce.market(w);
        ok(counter!=null,"real shop");
        var before=p.saveWithoutId(new CompoundTag());
        var start=market.openResident(p,baker.blockPosition(),counter);
        ok(start.view()!=null,"open "+start.status());var shop=start.view();
        var line=shop.rows().stream().filter(l->l.id().equals("ask_bread")).findFirst().orElseThrow();
        var request=new TradeView.Request(shop.session(),shop.token(),shop.rows().indexOf(line),1);
        var bought=market.act(p,request,counter);
        int purchased=inv.countItem(Items.BREAD);
        ok(bought.status()==TradeStatus.BOUGHT&&purchased>0&&purchased<6,"one retail lot "+bought.status());
        market.close(p.getUUID());long cash=new Tray(p).total();
        SupplyChecks.stock(r,1);
        var low=f.ledger.save(new CompoundTag());
        SupplyChecks.stock(r,60);
        var funded=f.ledger.save(new CompoundTag());
        var menu=new Granary.Menu(17,inv,a);p.containerMenu=menu;
        menu.authorize(p,SupplyChecks.claim(menu));
        ok(inv.countItem(Items.BREAD)==6&&r.grain==60-(6-purchased)&&f.deposits.outstanding()==1,"trade then travel rations");
        int wood=r.wood;
        menu.clicked(1,0,ClickType.QUICK_MOVE,p);
        int taken=inv.countItem(Items.OAK_LOG);
        ok(taken>0&&r.wood==wood-taken&&f.deposits.outstanding()==2,"second is an ordinary public debit");
        p.containerMenu=p.inventoryMenu;
        var current=p.saveWithoutId(new CompoundTag());
        var older=t.watch.frontier=new Frontier(t.watch,w,Ledger.read(low.copy()));
        var disputed=older.sim.realms[0].warehouse.find(t.dock.asLong());
        boolean isolated=older.deposits.held(t.dock.asLong())&&disputed.closed()&&disputed.custody!=null&&
            disputed.custody[WOOD]==wood&&older.ledger.depotHolds.size()==2&&inv.countItem(Items.OAK_LOG)==taken;
        info("mixed withdrawal after stale warehouse closed="+disputed.closed()+" holds="+older.ledger.depotHolds.size()+
            " logged wood="+wood+" private wood="+taken);
        p.getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        p.load(before.copy());
        var recovered=t.watch.frontier=new Frontier(t.watch,w,Ledger.read(funded.copy()));
        var book=new TradeBook(w);
        var result=book.recover(p,c,recovered.deposits);
        info("purchase plus protected ration recovered="+result+" bought="+purchased+" saved=0 now="+inv.countItem(Items.BREAD));
        ok(isolated,"first protected dispute cannot mask a later public withdrawal");
        ok(result==TradeStatus.OK&&book.recover(p,c,recovered.deposits)==TradeStatus.OK&&
            inv.countItem(Items.BREAD)==6&&inv.countItem(Items.OAK_LOG)==taken&&new Tray(p).total()==cash&&
            recovered.sim.realms[0].grain==r.grain&&recovered.sim.realms[0].wood==r.wood,"same tray, one debit each");
        ok(current.getList("Inventory",Tag.TAG_COMPOUND).equals(
            p.saveWithoutId(new CompoundTag()).getList("Inventory",Tag.TAG_COMPOUND)),"all paid slots recovered");
        info("FOOD-02 receipt order, retail tray, repeated login and mixed withdrawal isolation PASS");
    }
}
