package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.Warehouse.*;

final class ProvisionChecks {
    static void run(Scenario s)throws Exception{
        var x=new FrontierWorld(s);x.prepare(X,Z,4);x.base();x.terrain();
        var w=x.w;var p=x.hero;var r=x.m.realms[0];
        var pos=new BlockPos(X-14,Y,Z+1);
        p.moveTo(X-14+.5,Y,Z+.5,0,0);
        s.ok(Provision.register(w,0,pos),"register public store");
        var a=Granary.at(x.f,pos);
        s.ok(a!=null&&a.reachable(p),"confirmed store access");
        s.ok(a.store().put(r,a.bay(),WHEAT,12,"shipment")==12,"12 physical wheat");
        var privateChest=pos.east();
        w.setBlock(privateChest,Blocks.CHEST.defaultBlockState(),3);
        s.ok(!Provision.register(w,0,privateChest)&&Granary.at(x.f,privateChest)==null,"private chest excluded");
        s.ok(w.getBlockEntity(pos)==null,"no parallel inventory or hopper access");
        var menu=new Granary.Menu(1,p.getInventory(),a);
        s.ok(menu.getSlot(3).getItem().getCount()==12&&menu.getSlot(3).getItem().is(Items.WHEAT),"see raw wheat");
        var start=x.f.ledger.save(new net.minecraft.nbt.CompoundTag()).copy();
        var oldPlayer=p.getPersistentData().copy();
        r.record("other bay accepted a delivery");menu.broadcastChanges();
        menu.clicked(3,0,ClickType.QUICK_MOVE,p);
        s.ok(a.count(WHEAT)==0&&p.getInventory().countItem(Items.WHEAT)==12,"withdraw with shift");
        s.ok(r.grain==80,"wheat never counted as bread");
        int index=-1;
        for(int i=54;i<90;i++)if(menu.getSlot(i).getItem().is(Items.WHEAT))index=i;
        s.ok(index>=54,"player received actual wheat");
        // Crash on either side of the same transfer. The other side may already be durable.
        var late=new Frontier(x.watch,w,Ledger.read(start));
        s.ok(Granary.at(late,pos).count(WHEAT)==0&&late.ledger.transferred==1&&!late.deposits.blocked(),
            "older ledger applies exactly one withdrawal");
        var twice=new Frontier(x.watch,w,Ledger.read(late.ledger.save(new net.minecraft.nbt.CompoundTag())));
        s.ok(Granary.at(twice,pos).count(WHEAT)==0&&twice.ledger.transferred==1,"second ledger replay ignored");
        int bagSlot=menu.getSlot(index).getSlotIndex();
        var mark=net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG;
        p.getPersistentData().put(mark,oldPlayer.getCompound(mark).copy());
        p.getInventory().setItem(bagSlot,ItemStack.EMPTY);
        s.ok(twice.deposits.recover(p)&&twice.deposits.recover(p)&&p.getInventory().countItem(Items.WHEAT)==12,
            "older player receives precisely the missing slot once");
        var paid=p.getPersistentData().getCompound(mark).copy();
        p.getPersistentData().put(mark,oldPlayer.getCompound(mark).copy());
        p.getInventory().setItem(bagSlot,new ItemStack(Items.DIAMOND));
        s.ok(!twice.deposits.recover(p)&&p.getInventory().getItem(bagSlot).is(Items.DIAMOND)&&
            p.getInventory().countItem(Items.WHEAT)==0,"conflicting slot is preserved and quarantined");
        p.getPersistentData().put(mark,paid);
        p.getInventory().setItem(bagSlot,new ItemStack(Items.WHEAT,12));
        menu.clicked(index,0,ClickType.QUICK_MOVE,p);
        s.ok(a.count(WHEAT)==12&&p.getInventory().countItem(Items.WHEAT)==0,"donate with shift");
        menu.clicked(3,0,ClickType.SWAP,p);
        s.ok(a.count(WHEAT)==0&&p.getInventory().getItem(0).is(Items.WHEAT),"hotbar transfer");
        menu.clicked(3,0,ClickType.SWAP,p);
        s.ok(a.count(WHEAT)==12&&p.getInventory().getItem(0).isEmpty(),"hotbar deposit");
        menu.clicked(3,1,ClickType.PICKUP,p);
        s.ok(menu.getCarried().getCount()==6&&a.count(WHEAT)==6,"split real stack");
        var partial=p.getPersistentData().getCompound(mark).copy();
        var half=new Frontier(x.watch,w,Ledger.read(x.f.ledger.save(new net.minecraft.nbt.CompoundTag())));
        s.ok(half.deposits.recover(p)&&half.deposits.recover(p)&&p.getInventory().countItem(Items.WHEAT)==6,
            "interrupted cursor reaches the inventory exactly once");
        p.getInventory().clearContent();p.getPersistentData().put(mark,partial);
        menu.clicked(3,0,ClickType.PICKUP,p);
        s.ok(menu.getCarried().isEmpty()&&a.count(WHEAT)==12,"return half");
        var previous=p.getPersistentData().getCompound(mark).copy();
        p.getInventory().setItem(9,new ItemStack(Items.WHEAT,12));
        menu.clicked(54,0,ClickType.PICKUP,p);
        menu.clicked(3,0,ClickType.PICKUP,p);
        s.ok(a.count(WHEAT)==24&&p.getInventory().getItem(9).isEmpty(),"ordinary left-click deposit");
        var donated=new Frontier(x.watch,w,Ledger.read(x.f.ledger.save(new net.minecraft.nbt.CompoundTag())));
        p.getPersistentData().put(mark,previous);
        p.getInventory().setItem(9,new ItemStack(Items.WHEAT,12));
        s.ok(donated.deposits.recover(p)&&donated.deposits.recover(p)&&p.getInventory().getItem(9).isEmpty()&&
            Granary.at(donated,pos).count(WHEAT)==24,"rewind before touching the cursor, one donation");
        previous=p.getPersistentData().getCompound(mark).copy();
        menu.clicked(3,1,ClickType.PICKUP,p);menu.clicked(54,0,ClickType.PICKUP,p);
        menu.clicked(3,0,ClickType.PICKUP,p);menu.clicked(55,0,ClickType.PICKUP,p);
        s.ok(a.count(WHEAT)==0&&p.getInventory().countItem(Items.WHEAT)==24,"two withdrawals");
        var both=new Frontier(x.watch,w,Ledger.read(x.f.ledger.save(new net.minecraft.nbt.CompoundTag())));
        p.getInventory().clearContent();p.getPersistentData().put(mark,previous);
        s.ok(both.deposits.recover(p)&&both.deposits.recover(p)&&p.getInventory().countItem(Items.WHEAT)==24&&
            p.getInventory().getItem(9).getCount()>=12,"older by two receipts with an intervening cursor placement");
        // Return these same 24 units. The first placement in the backpack
        // occurs in another menu than the next receipt.
        menu.removed(p);menu=new Granary.Menu(2,p.getInventory(),a);
        for(int i=54;i<90;i++)if(menu.getSlot(i).getItem().is(Items.WHEAT))menu.clicked(i,0,ClickType.QUICK_MOVE,p);
        s.ok(a.count(WHEAT)==24&&p.getInventory().countItem(Items.WHEAT)==0,"same units deposited");
        previous=p.getPersistentData().getCompound(mark).copy();
        menu.clicked(3,1,ClickType.PICKUP,p);menu.clicked(54,0,ClickType.PICKUP,p);menu.removed(p);
        menu=new Granary.Menu(3,p.getInventory(),a);
        menu.clicked(3,0,ClickType.PICKUP,p);menu.clicked(55,0,ClickType.PICKUP,p);menu.removed(p);
        s.ok(a.count(WHEAT)==0&&p.getInventory().countItem(Items.WHEAT)==24,"two menus, two receipts");
        x.f.deposits.leave(p.getUUID());
        var across=new Frontier(x.watch,w,Ledger.read(x.f.ledger.save(new net.minecraft.nbt.CompoundTag())));
        p.getInventory().clearContent();p.getPersistentData().put(mark,previous);
        s.ok(across.deposits.recover(p)&&across.deposits.recover(p)&&p.getInventory().countItem(Items.WHEAT)==24&&
            p.getInventory().getItem(9).getCount()>=12&&Granary.at(across,pos).count(WHEAT)==0,
            "cross-menu placement survives a two-receipt gap and logout");
        menu=new Granary.Menu(4,p.getInventory(),a);
        int give=0;
        for(int i=0;i<36&&give<12;i++){
            var stack=p.getInventory().getItem(i);if(stack.is(Items.WHEAT))give+=stack.split(12-give).getCount();
        }
        s.ok(give==12&&a.store().put(r,a.bay(),WHEAT,give,"test shipment")==12,"return half of the two stacks");
        say("P5 warehouse ordinary left-click deposit, two successive withdrawals and independent ledger revision PASS");
        r.reserve("order",70,0,0);menu.broadcastChanges();
        menu.clicked(0,0,ClickType.QUICK_MOVE,p);
        s.ok(r.physical(BREAD)==16&&r.grain==16&&!r.collect("order","stale"),"withdraw invalidates reservation");
        s.ok(p.getInventory().countItem(Items.BREAD)==64,"bread 80-64=16");
        s.ok(r.issue(16,0,0,"army"),"dispatch last 16");
        menu.clicked(0,0,ClickType.QUICK_MOVE,p);
        s.ok(p.getInventory().countItem(Items.BREAD)==64&&menu.getSlot(0).getItem().isEmpty(),"stale chest cannot collect twice");
        p.moveTo(X+10,Y+1,Z,0,0);
        menu.clicked(3,0,ClickType.QUICK_MOVE,p);
        s.ok(!menu.stillValid(p)&&a.count(WHEAT)==12,"cannot spend remotely");
        w.removeBlock(pos,false);
        int drops=w.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(3)).stream()
            .filter(it->it.getItem().is(Items.WHEAT)).mapToInt(it->it.getItem().getCount()).sum();
        s.ok(drops==12&&a.bay().broken&&a.count(WHEAT)==0,"one physical drop on removal");
        s.ok(!Provision.register(w,0,pos)&&w.getBlockState(privateChest).is(Blocks.CHEST),"replacement cannot restore goods");
        var lost=pos.west(8);var healthy=pos.west(12);
        s.ok(Provision.register(w,0,lost)&&Provision.register(w,0,healthy),"separate evidence and working stores");
        var damaged=Granary.at(x.f,lost);
        s.ok(damaged.store().put(r,damaged.bay(),WHEAT,12,"before checkpoint")==12,"old count");
        var older=x.f.ledger.save(new net.minecraft.nbt.CompoundTag()).copy();
        s.ok(damaged.store().put(r,damaged.bay(),WHEAT,1,"later delivery")==1,"later count");
        p.moveTo(lost.getX()+.5,Y,lost.getZ()-.5,0,0);p.getInventory().clearContent();
        menu=new Granary.Menu(5,p.getInventory(),damaged);menu.clicked(3,0,ClickType.QUICK_MOVE,p);
        s.ok(p.getInventory().countItem(Items.WHEAT)==13&&damaged.count(WHEAT)==0,"player file ahead");
        var disputed=new Frontier(x.watch,w,Ledger.read(older));
        var again=new Frontier(x.watch,w,Ledger.read(disputed.ledger.save(new net.minecraft.nbt.CompoundTag())));
        put(x.watch,"frontier",again);
        var store=again.sim.realms[0];
        var sealed=store.warehouse.find(lost.asLong());var good=store.warehouse.find(healthy.asLong());
        s.ok(again.deposits.heldReceipt(lost)==again.ledger.transferred&&!again.deposits.recover(p)&&sealed.custody[WHEAT]==12&&
            store.warehouse.take(store,sealed,WHEAT,12,"mill",false)==0&&Granary.at(again,lost)==null,"isolate once");
        s.ok(store.warehouse.put(store,good,WHEAT,3,"healthy")==3&&
            store.warehouse.take(store,good,WHEAT,3,"healthy",false)==3,"other depot remains usable");
        w.removeBlock(lost,false);
        s.ok(w.getEntitiesOfClass(ItemEntity.class,new AABB(lost).inflate(3)).stream().noneMatch(it->it.getItem().is(Items.WHEAT))&&
            p.getInventory().countItem(Items.WHEAT)==13&&sealed.custody[WHEAT]==12,"no second harvest by breaking sealed stock");
        say("P5 public warehouse: two menus, two receipts, old player, late warehouse, sealed goods and independent branch PASS");
        say("P5 warehouse: missing frontier, older bag, split stack, conflicting item, second reopen PASS");
        say("P5 WH-01..03 Forge physical stacks, nearby only, split, hotbar, shift, reservation, no double spend and destruction PASS "+s.checks);
    }
}
