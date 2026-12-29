package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import static realm.kingdoms.ForgeCheck.*;

final class DeliveryChecks {
    static void run(ForgeCheck t)throws Exception{
        var f=t.f;var m=f.sim;var king=t.king;var h=t.clerk;var r=m.realms[0];var farm=r.outfarm;
        var bins=List.copyOf(r.warehouse.bays);r.warehouse.bays.clear();
        Provision.gates(f);
        ok(!farm.loaded&&!farm.unsafe&&farm.receivingBay==0,"a loaded survey centre is not a depot");
        r.warehouse.bays.addAll(bins);
        var village=new Warehouse.Bay(farm.district,t.dock.east(24).asLong());
        r.warehouse.bays.add(0,village);Provision.gates(f);
        ok(farm.receivingBay==t.dock.asLong()&&farm.loaded&&!farm.unsafe,"a village-first ledger still receives at the capital");
        r.warehouse.bays.remove(village);Provision.gates(f);
        int delivered=r.harvest;
        for(int i=0;i<6;i++){
            m.turn++;Provision.gates(f);farm.step(r,m.turn,k->false);
        }
        ok(farm.awaitingLive(r,m.turn)&&r.harvest==delivered,"visible cart waits without an actor");
        int trip=farm.journey;
        var copy=Ledger.read(f.ledger.save(new CompoundTag()));
        var load=copy.sim.realms[0].outfarm;
        ok(load.journey==trip&&load.woodAboard==farm.woodAboard&&load.claimedBy==null,"durable load, transient claim");
        var before=Commerce.existing(t.w);int chunks=t.w.getChunkSource().getLoadedChunksCount();
        long serial=r.revision();int next=f.buildings.book.next;
        var q=new CivicWire.Query(500,CivicWire.Book.OVERVIEW,-1,0,0);
        var view=CivicWire.read(king,q);
        ok(view!=null&&view.allowed()&&view.flow().turn()==m.turn,"one authoritative court turn");
        var report=view.summary();var cash=report.accounts();
        ok(report.waiting().number()==trip&&report.waiting().village()==farm.district&&report.waiting().wood()==farm.woodAboard&&report.delivery().number()>0&&
            load.receipt!=null&&report.delivery().number()==load.receipt.trip()&&report.delivery().number()!=trip&&
            report.delivery().stone()==load.receipt.stone()&&report.delivery().bay().equals(t.dock),"pending vs actual receipt");
        ok(report.suggested().size()<=3&&report.suggested().stream().noneMatch(Works.Kind::town)&&
            cash.wood()==r.wood&&cash.stone()==r.stone&&cash.grain()==r.grain&&
            cash.impact().equals(r.fiscal.assess(m,r,0,0,0))&&view.flow().budget()==r.treasury,"one court balance");
        ok(CivicWire.read(king,q).equals(view)&&before==Commerce.existing(t.w)&&serial==r.revision()&&
            next==f.buildings.book.next&&chunks==t.w.getChunkSource().getLoadedChunksCount()&&farm.claimedBy==null,
            "repeat court view does not touch stock, markets, claims, work or chunks");
        info("UI-01 one turn, current cart vs prior receipt, read-only accounts");
        var addr=Granary.at(f,t.dock);
        var guest=new net.minecraftforge.common.util.FakePlayer(t.w,new com.mojang.authlib.GameProfile(new UUID(89,76),"Visitor"));
        guest.moveTo(king.getX(),king.getY(),king.getZ(),0,0);
        ok(!Provision.signOutfarm(addr,guest,trip),"guest cannot sign");
        long now=t.w.getGameTime();
        ok(farm.claim(h.getUUID(),now)&&!farm.claim(guest.getUUID(),now)&&!Provision.signOutfarm(addr,king,trip),"clerk owns the appointment");
        var chunk=t.w.getChunkAt(t.dock);
        Provision.snapshot(new net.minecraftforge.event.level.ChunkDataEvent.Save(chunk,t.w,new CompoundTag()));
        ok(farm.loaded&&farm.receivingBay==t.dock.asLong()&&h.getUUID().equals(farm.claimedBy),"save preserves the live clerk");
        Provision.service(f,now+201);
        ok(farm.claimedBy==null,"timeout releases");
        farm.claim(h.getUUID(),now);
        h.day.alarm(h,t.dock,now+45);
        ok(farm.claimedBy==null,"alarm releases");
        h.day.safeAfter=now;h.person.body.startled=false;
        farm.claim(h.getUUID(),now);
        f.ledger.harvest.died(f,h);
        ok(farm.claimedBy==null&&r.harvest==delivered,"worker casualty leaves cargo aboard");
        f.alarms.sample(15,0,true,t.dock,t.stand,now);
        ok(!Provision.signOutfarm(addr,king,trip),"war alarm suspends receiving");
        f.alarms.restored(15);
        m.titles.put(16,3);
        ok(!Provision.signOutfarm(addr,king,trip),"village changed hands");
        m.titles.remove(16);
        m.titles.put(15,3);
        ok(!Provision.signOutfarm(addr,king,trip),"capital lost");
        m.titles.remove(15);
        var lock=DepotJournal.class.getDeclaredField("heldBays");lock.setAccessible(true);
        @SuppressWarnings("unchecked") var holds=(Map<Long,Long>)lock.get(f.deposits);
        holds.put(t.dock.asLong(),17L);
        ok(!Provision.signOutfarm(addr,king,trip),"unresolved depot receipt");
        holds.clear();
        ok(farm.journey==trip&&r.harvest==delivered,"all vetoes conserve cargo");
        var inventory=DepotJournal.snapshot(king,ItemStack.EMPTY);
        var menu=new Granary.Menu(21,king.getInventory(),addr);king.containerMenu=menu;
        long token=menu.getSlot(17).getItem().getOrCreateTag().getLong("DragonholdOrder");
        ok(token!=0,"ready royal order");
        var request=new CivicWire.DepotRequest(21,token,CivicWire.DepotAct.RECEIVE);
        menu.authorize(king,request);
        int received=r.harvest;
        ok(received>delivered&&farm.arrival==0&&Arrays.equals(inventory,DepotJournal.snapshot(king,ItemStack.EMPTY)),
           "royal receipt goes to stores");
        menu.authorize(king,request);ok(r.harvest==received,"duplicate");
        king.containerMenu=king.inventoryMenu;
        for(int i=0;i<6;i++){m.turn++;Provision.gates(f);farm.step(r,m.turn,k->false);}
        ok(!Provision.signOutfarm(addr,king,trip),"wrong batch");
        long held=farm.receivingBay;
        farm.claim(h.getUUID(),now);
        Provision.suspend(new net.minecraftforge.event.level.ChunkEvent.Unload(chunk));
        ok(farm.claimedBy==null&&farm.arrival>0&&held!=0,"release on unload");
        int tail=farm.woodAboard+farm.rockAboard+farm.foodAboard;
        farm.step(r,++m.turn,k->true);
        ok(r.harvest==received,"both roads blocked");
        farm.step(r,++m.turn,k->false);
        ok(r.harvest==received+tail&&farm.valid(5,m.turn),"resume and settle once");
        // A full timber bin must not send every available clerk to an
        // impossible job, or stop stone and food from travelling next watch.
        for(int i=0;i<8&&(farm.arrival==0||farm.arrival>m.turn);i++){
            Provision.gates(f);farm.step(r,++m.turn,k->false);
        }
        int fill=r.room(Warehouse.WOOD);
        ok(farm.woodAboard>0&&farm.rockAboard>0&&fill>0&&r.accept(Warehouse.WOOD,fill,"full bay")==fill,
            "mixed load at a full timber bay");
        int wood=farm.woodAboard,shipment=farm.journey;int arrived=farm.arrival;
        ok(Provision.signOutfarm(addr,king,shipment)&&farm.woodAboard==wood&&farm.rockAboard==0,
            "partial unloading leaves the real timber aboard");
        ok(CivicWire.read(king,q).summary().waiting().number()==0&&
            !Provision.receiveOutfarm(f,h,now)&&farm.claimedBy==null,"no action or path to a full bay");
        farm.step(r,++m.turn,k->false);
        ok(farm.journey==shipment&&farm.arrival>arrived&&farm.arrival>m.turn&&farm.woodAboard==wood&&farm.rockAboard>0&&
            farm.valid(5,m.turn)&&!Provision.signOutfarm(addr,king,shipment),"new goods travel before unloading");
        ok(r.issue(0,fill,0,"capacity restored"),"release space");
        int scheduled=farm.arrival;
        while(m.turn<scheduled)farm.step(r,++m.turn,k->false);
        ok(Provision.signOutfarm(addr,king,shipment)&&farm.arrival==0&&farm.receipt.wood()==wood&&
            !Provision.signOutfarm(addr,king,shipment)&&farm.valid(5,m.turn),"partial cart recovers exactly once");
        info("visible claims, save vs unload, saturated mixed cart, guest, alarm, death, road and replay");
    }
}
