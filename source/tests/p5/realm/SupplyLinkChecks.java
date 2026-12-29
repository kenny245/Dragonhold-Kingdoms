package realm.kingdoms;

import java.nio.file.Files;
import java.util.Arrays;
import net.minecraft.nbt.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.npc.VillagerProfession;
import static realm.kingdoms.ForgeCheck.*;
import static realm.kingdoms.Warehouse.*;

/** One buyer, one shop, two depot withdrawals. The restart reads both
 * durable chains, including the market edits preceding the first ration. */
final class SupplyLinkChecks {
    private static void damaged(ForgeCheck t,CompoundTag funded)throws Exception{
        var dir=BookIO.directory(t.w);var journal=dir.resolve("dragonkingdoms_depot.dat");
        var original=Files.readAllBytes(journal);
        var file=dir.resolve("check-interrupted.dat");
        NbtIo.writeCompressed(funded,file.toFile());
        var baseline=Files.readAllBytes(file);
        try{
            for(String fault:new String[]{"truncated","trade","orphan","number"}){
                var bad=NbtIo.readCompressed(journal.toFile());var slips=bad.getList("Slips",Tag.TAG_COMPOUND);
                var last=slips.getCompound(1);
                switch(fault){
                    case "truncated"->slips.remove(1);
                    case "trade"->last.remove("Trade");
                    case "orphan"->{last.remove("Trade");last.remove("Return");last.remove("Market");}
                    case "number"->last.putDouble("Delta",last.getInt("Delta"));
                }
                NbtIo.writeCompressed(bad,journal.toFile());
                var ledger=Ledger.read(funded.copy());
                var r=ledger.sim.realms[0];long version=r.revision();int food=r.grain,wood=r.wood;
                var trial=new Frontier(t.watch,t.w,ledger);
                info("incomplete depot "+fault+" stopped="+trial.deposits.stopped()+" cursor="+ledger.transferred+
                    " bread="+food+"->"+r.grain+" wood="+wood+"->"+r.wood);
                ok(trial.deposits.stopped()&&ledger.transferred==0&&r.grain==food&&r.wood==wood&&
                    r.revision()==version&&ledger.depotHolds.isEmpty(),"whole journal preflight "+fault);
                ledger.setDirty();ledger.save(file.toFile());
                ok(Arrays.equals(baseline,Files.readAllBytes(file)),"no partial ledger overwrite "+fault);
                Files.write(journal,original);
            }
        }finally{Files.write(journal,original);}
    }
    // Another player takes back exactly their unconfirmed donation while
    // the Crown's claim to public stock at the same address is disputed.
    private static void privateReturn(ForgeCheck t,CompoundTag low)throws Exception{
        var dir=BookIO.directory(t.w);var journal=dir.resolve("dragonkingdoms_depot.dat");
        var original=Files.readAllBytes(journal);
        try{
            var data=NbtIo.readCompressed(journal.toFile());
            var slips=data.getList("Slips",Tag.TAG_COMPOUND);
            var protectedClaim=slips.getCompound(0).copy();
            var offer=protectedClaim.copy();
            var donor=new java.util.UUID(81,93);int[] with=new int[38],empty=new int[38];with[2]=BREAD*128+20;
            offer.putUUID("Actor",donor);offer.putString("Name","Visitor");offer.putBoolean("Protected",false);
            offer.putLong("Trade",0);offer.remove("Market");offer.remove("Moves");
            offer.putInt("Stock",1);offer.putInt("Free",1);offer.putInt("Delta",20);
            offer.putIntArray("Before",with);offer.putIntArray("After",empty);
            protectedClaim.putLong("Id",2);
            var back=offer.copy();back.putInt("Delta",-20);back.putInt("Return",20);back.putInt("Stock",21);
            back.putLong("Id",3);back.putLong("Prior",1);back.putIntArray("Before",empty);back.putIntArray("After",with);
            slips.clear();slips.add(offer);slips.add(protectedClaim);slips.add(back);
            data.putLong("Next",3);NbtIo.writeCompressed(data,journal.toFile());
            var checkpoint=low.copy();
            for(int i=0;i<2;i++){
                var ledger=Ledger.read(checkpoint);
                var watch=new Frontier(t.watch,t.w,ledger);
                var royal=ledger.sim.realms[0];var bay=royal.warehouse.find(t.dock.asLong());
                ok(!watch.deposits.stopped()&&ledger.transferred==3&&ledger.depotHolds.equals(java.util.Set.of(2L))&&
                    bay.locked()&&royal.physical(BREAD)==1&&royal.warehouse.inbox.isEmpty(),
                    "independent private return reconciled once, still holding public dispute "+i);
                checkpoint=ledger.save(new CompoundTag());
            }
            info("private return across public dispute, sealed public stock, repeated reopen PASS");
        }finally{Files.write(journal,original);}
    }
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
        damaged(t,funded);
        privateReturn(t,low);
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
