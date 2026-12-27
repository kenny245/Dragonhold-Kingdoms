package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import static realm.kingdoms.ForgeCheck.ok;

/** Only the headless GameTestServer changes roles. Production data and receipt paths are real. */
final class AuthorityChecks {
    static void run(ServerLevel w)throws Exception{
        var host=new FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(45,781),"CourtGuest"));
        ok(BookIO.integratedHost(host)&&Court.owner(host),"integrated fixture");
        try{
            System.setProperty("check.dedicated","true");
            dedicated(w);
        }finally{
            System.clearProperty("check.dedicated");
            Accession.clear();
            set(null,"live",null);
        }
    }
    private static void dedicated(ServerLevel w)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var f=watch.frontier;var c=watch.court;var book=Commerce.market(w).book;
        var pos=new BlockPos(4,64,4);w.getChunkAt(pos);
        c.map.sites.put(0,new Justice.Place(0,0,4,4,"Town"));c.map.radii.put(0,100);c.map.established.add(0);
        var r=f.sim.realms[0];var b=r.warehouse.add(0,pos.asLong());
        w.setBlock(pos,Mint.GRANARY.get().defaultBlockState(),2);
        var a=Granary.at(f,pos);
        var p=hero(w,45);var guest=hero(w,46);
        var choice=new Expanse.Founding(0,0,0,0,1,1);
        NbtIo.writeCompressed(Accession.encode(w.getSeed(),new UUID(100,600),p.getUUID(),choice),
                BookIO.directory(w).resolve("dragonkingdoms_accession.dat").toFile());
        Accession.clear();
        ok(w.getServer().isDedicatedServer()&&Court.owner(p)&&!Court.owner(guest)&&!w.getServer().isSingleplayerOwner(p.getGameProfile()),"fixture role");
        ok(!BookIO.integratedHost(p)&&!BookIO.integratedHost(guest),"both use playerdata");
        for(var x:List.of(p,guest)){
            ok(f.deposits.recover(x),"joint ready");
            x.getInventory().setItem(9,new ItemStack(Items.IRON_INGOT,x==p?9:6));
            var menu=new Granary.Menu(1,x.getInventory(),a);
            ok(menu.stillValid(x),"reachable public depot");
            menu.clicked(54,0,ClickType.QUICK_MOVE,x);menu.removed(x);
            ok(x.getInventory().countItem(Items.IRON_INGOT)==0,"not deposited");
            x.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),1));
            save(x);
        }
        f.changed();w.getDataStorage().save();
        var root=w.getServer().getWorldPath(LevelResource.ROOT);
        var level=root.resolve("level.dat");
        if(Files.notExists(level))NbtIo.writeCompressed(new CompoundTag(),level.toFile());
        ok(!NbtIo.readCompressed(level.toFile()).getCompound("Data").getCompound("Player").hasUUID("UUID"),"dedicated level.dat");
        ok(NbtIo.readCompressed(file(p).toFile()).getUUID("UUID").equals(p.getUUID()),"disk actor");
        f.deposits.saved(p);f.deposits.saved(guest);
        ok(a.count(19)==15&&a.store().available(r,b,19)==15&&f.deposits.outstanding()==0,"both receipts released");
        var privateId=new UUID(15,2);
        var handover=new CompoundTag();handover.putUUID("World",privateId);handover.putLong("Id",37);
        var saved=NbtIo.readCompressed(file(p).toFile());
        saved.getCompound("ForgeData").getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
            .put(PrivateTrade.MARK,handover);
        NbtIo.writeCompressed(saved,file(p).toFile());
        var probe=new HandoverCheckpoint.Probe(p.getUUID(),37,HandoverCheckpoint.Kind.PLAYER,null);
        ok(HandoverCheckpoint.verify(root,privateId,List.of(probe)).equals(Map.of(p.getUUID(),37L)),"private marker");
        ok(BookIO.savedPlayer(root,p.getUUID(),true)==null,"no fallback to stale authority");
        var keeper=new UUID(10,7);
        ok(book.admit(keeper,"exchange/0/1",0,1,0,Goods.EXCHANGE),"exchange counter");
        for(int i=0;i<128;i++){
            var status=swap(p,book,c,keeper);
            ok(status==TradeStatus.OK,"exchange failed at "+i+" "+status);
            if((i+1)%16==0){save(p);book.saved(p,c);f.deposits.saved(p);}
        }
        save(guest);book.saved(guest,c);
        ok(book.pending.isEmpty()&&book.marker(p)==128,"eight durable checkpoints");
        ok(swap(p,book,c,keeper)==TradeStatus.OK&&swap(guest,book,c,keeper)==TradeStatus.OK,"no cross-player blockage");
        for(var actor:List.of(p,guest)){
            save(actor);book.saved(actor,c);
            book.leave(actor.getUUID());actor.load(NbtIo.readCompressed(file(actor).toFile()));
            ok(book.recover(actor,c)==TradeStatus.OK&&new Tray(actor).total()==100,"restart purse");
            w.removePlayerImmediately(actor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
        ok(book.pending.isEmpty()&&f.deposits.outstanding()==0&&a.count(19)==15,"no duplicate");
        System.out.println("CHECK dedicated sovereign and guest: 130 exchanges, private marker, 15 iron released, clean reload");
    }
    static void set(Object obj,String name,Object value)throws Exception{
        var f=Watch.class.getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
    }
    static FakePlayer hero(ServerLevel w,int n){
        var p=new FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(150,n),"Probe"+n));
        p.moveTo(4.5,64,6.5,0,0);w.addNewPlayer(p);return p;
    }
    static Path file(ServerPlayer p){return p.getServer().getWorldPath(LevelResource.ROOT).resolve("playerdata").resolve(p.getUUID()+".dat");}
    static void save(ServerPlayer p)throws Exception{
        Files.createDirectories(file(p).getParent());
        NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),file(p).toFile());
    }
    static TradeStatus swap(ServerPlayer p,TradeBook book,Court c,UUID keeper){
        var line=Goods.get(0,p.getInventory().countItem(Mint.coin(Wallet.SILVER))==1?"split_silver":"mint_silver");
        var offer=book.stock.quote(0,1,keeper,0,line,0,false,0);
        var tray=new Tray(p);
        ok(tray.exchange(line,1)==TradeStatus.OK,"coin plan");
        int before=offer.bin().left();
        var receipt=new TradeBook.Receipt(book.next(),0,0,1,0,0,line.id(),1,line.units(1),0,0,before,before);
        return book.exchange(p,c,tray,book.ticket(p,tray,receipt,offer,null,null,null),()->TradeStatus.OK);
    }
}
