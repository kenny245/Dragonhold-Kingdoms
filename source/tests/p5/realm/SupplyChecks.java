package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import static realm.kingdoms.ForgeCheck.*;
import static realm.kingdoms.Warehouse.*;
import static realm.kingdoms.StatusNote.Code.*;

final class SupplyChecks {
    static final String TICKET="meal/works";
    static void stock(Expanse.Realm r,int target){
        if(r.grain>target)ok(r.issue(r.grain-target,0,0,"fixture meals"),"issue meals");
        else if(target>r.grain)r.accept(BREAD,target-r.grain,"fixture bread");
        ok(r.grain==target,"controlled balance");
    }
    static int preview(Frontier f,ServerPlayer hero,Granary.Address a){return Granary.supplyPreview(f,hero,a).grant();}
    static long token(Granary.Menu m){return m.getSlot(8).getItem().getOrCreateTag().getLong("DragonholdOrder");}
    static CivicWire.DepotRequest claim(Granary.Menu menu){
        return new CivicWire.DepotRequest(menu.containerId,token(menu),CivicWire.DepotAct.SUPPLY);
    }
    static void run(ForgeCheck t)throws Exception{
        t.newRealm();
        var f=t.f;var r=f.sim.realms[0];var w=t.w;var p=t.king;var inv=p.getInventory();
        p.containerMenu=p.inventoryMenu;p.moveTo(t.stand.getX()+.5,t.stand.getY(),t.stand.getZ()+.5,0,0);
        var home=r.warehouse.add(t.seat.key(),t.dock.asLong());
        var a=Granary.at(f,t.dock);var other=t.dock.east(3);
        ok(w.getBlockState(t.dock).is(Mint.GRANARY.get())&&a!=null&&a.bay()==home,"existing capital building");
        w.setBlock(other,Mint.GRANARY.get().defaultBlockState(),2);
        var extra=r.warehouse.add(t.seat.key(),other.asLong());
        stock(r,70);
        ok(f.deposits.recover(p)&&Provision.royalBay(a,p),"royal access");
        inv.clearContent();
        for(int n:new int[]{0,2,6,9}){
            inv.setItem(3,n==0?ItemStack.EMPTY:new ItemStack(Items.BREAD,n));
            var offer=Granary.supplyPreview(f,p,a);
            ok(offer.grant()==Math.max(0,6-n),"backpack "+n+" "+offer+" "+p.gameMode.getGameModeForPlayer());
        }
        for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.COBBLESTONE,64));
        ok(Granary.supplyPreview(f,p,a).note().code()==SUPPLY_FULL,"ordinary slots full");
        var special=new ItemStack(Items.BREAD,3);special.getOrCreateTag().putString("owner","bakery");
        inv.setItem(5,special);
        ok(preview(f,p,a)==0,"named bread never merged");
        inv.setItem(3,new ItemStack(Items.BREAD,2));
        inv.setItem(40,new ItemStack(Items.BREAD,5));
        inv.setItem(39,new ItemStack(Items.IRON_HELMET));
        ok(preview(f,p,a)==0,"ordinary bread in the off hand counts toward the travel target");
        var carried=new ItemStack(Items.BREAD,5);carried.getOrCreateTag().putString("owner","traveller");
        inv.setItem(40,carried);
        ok(preview(f,p,a)==4,"only existing stack available");
        stock(r,42);extra.bins[BREAD]=21;
        ok(r.reserve("march/71",18,0,0)&&r.grain==24&&r.held(BREAD)==18,"unassigned march pledge");
        ok(preview(f,p,a)==0&&r.release("march/71"),"one pooled pledge counts once across two public bays");
        stock(r,70);extra.bins[BREAD]=0;
        home.seized=true;ok(preview(f,p,a)==0,"seized");home.seized=false;
        r.warehouse.inherited=true;ok(preview(f,p,a)==0,"estate");r.warehouse.inherited=false;
        f.alarms.sample(t.seat.key(),0,true,t.dock,t.stand,w.getGameTime());
        ok(preview(f,p,a)==0,"alarm");f.alarms.restored(t.seat.key());
        var ruler=t.watch.court.book.ruler;t.watch.court.book.ruler=UUID.randomUUID();
        ok(preview(f,p,a)==0,"guest");t.watch.court.book.ruler=ruler;
        r.warehouse.stage(r,home,ruler,11,BREAD,3);
        ok(Granary.supplyPreview(f,p,a).note().code()==SUPPLY_RETURN,"pending bread first");
        r.warehouse.stage(r,home,ruler,12,BREAD,-3);
        r.fiscal.state=Fiscal.State.TIGHT;ok(preview(f,p,a)==0,"stress");r.fiscal.state=Fiscal.State.STABLE;
        stock(r,25);extra.bins[BREAD]=15;
        ok(a.count(BREAD)==10&&preview(f,p,a)==1,"one available above 24 despite ten on hand");
        extra.seized=true;ok(preview(f,p,a)==0,"closed branch not counted");extra.seized=false;
        stock(r,70);extra.bins[BREAD]=0;
        ok(r.reserve(TICKET,12,3,2)&&r.bind(TICKET,home),"bound real job");
        int food=r.grain;int money=r.treasury;
        var menu=new Granary.Menu(21,inv,a);p.containerMenu=menu;
        var request=claim(menu);
        ok(request.token()!=0&&menu.stillValid(p),"visible travel action");
        menu.authorize(p,new CivicWire.DepotRequest(22,request.token(),request.action()));
        menu.authorize(p,new CivicWire.DepotRequest(21,request.token(),CivicWire.DepotAct.RECEIVE));
        ok(r.grain==food&&inv.getItem(3).getCount()==2,"wrong menu and swapped token");
        inv.setItem(3,new ItemStack(Items.BREAD,3));menu.authorize(p,request);
        ok(r.grain==food&&f.deposits.outstanding()==0,"inventory changed");
        inv.setItem(3,new ItemStack(Items.BREAD,2));
        menu=new Granary.Menu(22,inv,a);p.containerMenu=menu;request=claim(menu);
        var old=f.ledger.save(new CompoundTag());
        var before=p.saveWithoutId(new CompoundTag());
        menu.authorize(p,request);menu.authorize(p,request);
        ok(r.grain==food-4&&inv.getItem(3).getCount()==6&&r.held(BREAD)==12&&
            r.bound(home.at,BREAD)==12&&f.deposits.outstanding()==1&&r.treasury==money,"exact protected withdrawal");
        ok(inv.getItem(40)==carried&&carried.getCount()==5&&inv.getItem(39).is(Items.IRON_HELMET)&&inv.getItem(5)==special,
            "armour, off hand and tagged bread untouched");
        var otherMenu=new Granary.Menu(23,inv,Granary.at(f,other));p.containerMenu=otherMenu;
        otherMenu.authorize(p,request);ok(token(otherMenu)==0&&r.grain==food-4,"no second withdrawal on moving");
        p.containerMenu=p.inventoryMenu;
        var saved=f.ledger.save(new CompoundTag());var after=p.saveWithoutId(new CompoundTag());
        var dir=BookIO.directory(w);var file=dir.resolve("dragonkingdoms_depot.dat");
        var journal=NbtIo.readCompressed(file.toFile());
        var receipt=journal.getList("Slips",Tag.TAG_COMPOUND).getCompound(0);
        ok(journal.getInt("Edition")==3&&receipt.getBoolean("Protected")&&receipt.getInt("Return")==0&&
            receipt.getInt("Delta")==-4,"protected signed receipt");
        info("FOOD-01 inventory 0/2/6/9, full, tagged, alarm, guest, pending goods, 25/24, reserved, moved and duplicate");
        for(boolean host:new boolean[]{true,false}){
            var root=dir.resolve(host?"host":"server");
            Files.createDirectories(root.resolve("playerdata"));
            for(int cut=0;cut<4;cut++){
                var actor=(cut==1||cut==3)?after:before;
                var world=Ledger.read((cut>=2?saved:old).copy());
                if(cut<2)world.sim.realms[0].fiscal.state=Fiscal.State.CRISIS;
                // Put the opposite checkpoint in the other file. Verify which
                // record the real player reader treats as authoritative.
                var hostFile=new CompoundTag();var data=new CompoundTag();
                data.put("Player",host?actor:actor==before?after:before);
                hostFile.put("Data",data);
                NbtIo.writeCompressed(hostFile,root.resolve("level.dat").toFile());
                NbtIo.writeCompressed(host?(actor==before?after:before):actor,
                    root.resolve("playerdata").resolve(ruler+".dat").toFile());
                var loaded=BookIO.savedPlayer(root,ruler,host);
                ok(actor.equals(loaded),"correct owner file");
                p.getPersistentData().remove(Player.PERSISTED_NBT_TAG);p.load(loaded);
                var recovered=t.watch.frontier=new Frontier(t.watch,w,world);
                var realm=recovered.sim.realms[0];
                ok(recovered.deposits.recover(p)&&recovered.deposits.recover(p)&&inv.getItem(3).getCount()==6&&
                    realm.grain==food-4&&realm.held(BREAD)==12&&realm.bound(home.at,BREAD)==12&&
                    !recovered.deposits.blocked(),"cut "+cut+" host="+host+" food="+realm.grain+" bag="+inv.getItem(3));
            }
        }
        p.getPersistentData().remove(Player.PERSISTED_NBT_TAG);p.load(before.copy());
        inv.setItem(3,new ItemStack(Items.DIAMOND,2));
        var conflict=t.watch.frontier=new Frontier(t.watch,w,Ledger.read(old.copy()));
        ok(!conflict.deposits.recover(p)&&conflict.deposits.held(home.at)&&inv.getItem(3).is(Items.DIAMOND)&&
            conflict.sim.realms[0].bound(home.at,BREAD)==12&&conflict.deposits.outstanding()==1,"drift preserves evidence");
        var frozen=conflict.sim.realms[0];var locked=frozen.warehouse.find(home.at);
        int physical=frozen.physical(BREAD);
        ok(locked.closed()&&!locked.broken&&frozen.valid()&&locked.raw(BREAD)==physical&&
            Granary.at(conflict,t.dock)==null&&!frozen.issue(1,0,0,"unrelated issue")&&
            !frozen.collect(TICKET,"blocked")&&frozen.bound(home.at,BREAD)==12,"no indirect spend of disputed physical stock");
        var event=new net.minecraftforge.event.level.BlockEvent.BreakEvent(w,t.dock,w.getBlockState(t.dock),p);
        Provision.protect(event);
        ok(event.isCanceled()&&frozen.physical(BREAD)==physical&&frozen.warehouse.destroy(frozen,locked)[BREAD]==0&&
            !locked.broken&&frozen.pendingAt(home.at),"no disputed drops or forced revocation");
        var checkpoint=conflict.ledger.save(new CompoundTag());
        for(var fault:List.of("tag","duplicate","counter","missing","format")){
            var bad=checkpoint.copy();long id=bad.getLongArray("DepotHolds")[0];
            switch(fault){
                case "tag"->bad.putIntArray("DepotHolds",new int[]{1});
                case "duplicate"->bad.putLongArray("DepotHolds",new long[]{id,id});
                case "counter"->bad.remove("Transferred");
                case "missing"->bad.remove("DepotHolds");
                case "format"->bad.remove("SupplyFormat");
            }
            try{Ledger.read(bad);throw new AssertionError("invalid disputed checkpoint accepted "+fault);}
            catch(IllegalStateException expected){}
        }
        var reopened=t.watch.frontier=new Frontier(t.watch,w,Ledger.read(checkpoint));
        var retained=reopened.sim.realms[0];
        Warehouse.custody(reopened.sim);
        ok(!reopened.deposits.stopped()&&reopened.deposits.held(home.at)&&retained.warehouse.find(home.at).closed()&&
            retained.physical(BREAD)==physical&&retained.bound(home.at,BREAD)==12&&retained.valid(),
            "disputed address survives normal custody refresh and restart");
        info("protected receipt seals physical stock, never releases the prior order");
        receipt.remove("Protected");
        NbtIo.writeCompressed(journal,file.toFile());
        ok(new Frontier(t.watch,w,Ledger.read(old.copy())).deposits.stopped(),"v3 without withdrawal policy fails closed");
        info("FOOD-02 2 player files x 4 save cuts, next-day crisis, repeated recovery, drift and missing flag");
    }
}
