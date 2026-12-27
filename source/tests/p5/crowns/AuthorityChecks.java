package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraftforge.common.util.FakePlayer;
import static realm.kingdoms.ForgeCheck.ok;

/** Only the headless GameTestServer changes roles. Production data and receipt paths are real. */
final class AuthorityChecks {
    static void run(ServerLevel w,PlayerDataStorage players)throws Exception{
        var host=new FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(45,781),"CourtGuest"));
        ok(BookIO.integratedHost(host)&&Court.owner(host),"integrated fixture");
        try{
            jurisdiction(w,host);
            System.setProperty("check.dedicated","true");
            dedicated(w,players);
            System.clearProperty("check.dedicated");
            lan(w,players,host.getGameProfile());
        }finally{
            System.clearProperty("check.dedicated");
            Accession.clear();
            set(null,"live",null);
        }
    }
    private static void jurisdiction(ServerLevel w,FakePlayer player)throws Exception{
        var difficulty=w.getDifficulty();var rule=w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING);
        boolean before=rule.get();
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);
        var old=watch.chart.sites;
        try{
            w.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);rule.set(true,w.getServer());
            var pos=new BlockPos(902,65,100);
            for(int dx=-24;dx<=24;dx+=16)for(int dz=-24;dz<=24;dz+=16)w.getChunkAt(pos.offset(dx,0,dz));
            var manager=Arrays.stream(ServerLevel.class.getDeclaredFields()).filter(field->
                field.getType()==net.minecraft.world.level.entity.PersistentEntitySectionManager.class).findFirst().orElseThrow();
            manager.setAccessible(true);
            ((net.minecraft.world.level.entity.PersistentEntitySectionManager<?>)manager.get(w))
                .updateChunkStatus(new net.minecraft.world.level.ChunkPos(pos),net.minecraft.world.level.entity.Visibility.TICKING);
            for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++)w.setBlock(pos.offset(x,-1,z),Blocks.STONE.defaultBlockState(),Masonry.FLAGS);
            player.moveTo(907.5,65,100.5,0,0);w.addNewPlayer(player);
            watch.chart.sites=List.of(new Site(3,0,3600,64,200,0,2,true),new Site(2,0,1600,64,100,0,2,true));
            var data=new Ledger();var m=data.sim;m.continent=true;m.found(new Expanse.Founding(3,0,0,0,1,1));
            watch.frontier=new Frontier(watch,w,data);
            var c=watch.court;c.book.ruler=player.getUUID();
            c.map.sites.clear();c.map.registerSites();
            var settle=Court.class.getDeclaredMethod("settle");settle.setAccessible(true);
            for(int h:new int[]{4,2}){
                int key=h*3,slot=key*20;
                c.map.sites.put(key,new Justice.Place(key,h,902,100,"Town"+h));c.map.radii.put(key,64);c.map.established.add(key);
                var guard=Human.create(w);guard.muster(h,Human.GUARD,slot,pos,pos.east(1),false);
                var witness=Human.create(w);witness.muster(h,Human.GUARD,slot+1,pos.north(3),pos.north(3),false);
                ok(w.addFreshEntity(guard)&&w.addFreshEntity(witness),"two posts");
                watch.active.put(slot,guard);watch.active.put(slot+1,witness);
                ok(Court.sees(witness,player,34)&&Court.sees(witness,guard,27)&&
                    w.getEntitiesOfClass(Human.class,guard.getBoundingBox().inflate(15)).contains(witness),"witness loaded");
                c.response.assign(c.time());
                ok(watch.patrolEnemy(0,902,100,0)==Crown.WOLVES,"no undeclared patrol encounter");
                ok(m.foes(0,h)&&!m.diplomacy.declared(h)&&guard.getTarget()!=player&&
                    !guard.opponent(player)&&!guard.order.enforcing(player),"diplomatic rival does not attack");
                if(h==2){
                    ok(m.diplomacy.declare(m,m.diplomacy.preview(m,h))==Diplomacy.Result.OK,"formal war");
                    c.response.assign(c.time());
                    ok(guard.getTarget()==player&&guard.opponent(player)&&FieldCommand.combatant(guard,player),"wartime intercept");
                    ok(watch.patrolEnemy(0,902,100,0)==h,"declared patrol encounter");
                }
                ok(guard.hurt(w.damageSources().playerAttack(player),100f)&&guard.isDeadOrDying(),"witnessed fatal hit");
                settle.invoke(c);
                int grade=c.law.grade(player.getUUID(),h,key,c.time());
                ok(grade==(h==2?Justice.CLEAR:Justice.WANTED),"warrant only for unprovoked peacetime killing "+h+"/"+grade);
                guard.discard();witness.discard();watch.active.remove(slot);watch.active.remove(slot+1);
            }
            System.out.println("CHECK exchanged crown: no first strike before declaration, personal warrant and wartime immunity");
        }finally{
            watch.chart.sites=old;set(null,"live",null);
            w.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            w.getServer().setDifficulty(difficulty,true);rule.set(before,w.getServer());
        }
    }
    private static void dedicated(ServerLevel w,PlayerDataStorage players)throws Exception{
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
            // Save an in-progress, balanced inventory rearrangement through the
            // real Forge player writer. SaveToFile must pin both players' layouts.
            x.getInventory().setItem(12,new ItemStack(Items.PUMPKIN,5));
            var before=DepotJournal.snapshot(x,ItemStack.EMPTY);
            x.getInventory().setItem(11,x.getInventory().removeItemNoUpdate(12));
            f.deposits.moved(x,before,ItemStack.EMPTY);
            ok(f.deposits.link(x).getList("Moves",Tag.TAG_INT_ARRAY).size()==1,"pending layout");
            players.save(x);
            var layouts=f.deposits.link(x).getList("Moves",Tag.TAG_INT_ARRAY);
            ok(layouts.size()==2&&Arrays.equals(layouts.getIntArray(1),DepotJournal.snapshot(x,ItemStack.EMPTY)),"saved layout");
        }
        f.changed();w.getDataStorage().save();
        var root=w.getServer().getWorldPath(LevelResource.ROOT);
        var level=root.resolve("level.dat");
        if(Files.notExists(level))NbtIo.writeCompressed(new CompoundTag(),level.toFile());
        ok(!NbtIo.readCompressed(level.toFile()).getCompound("Data").getCompound("Player").hasUUID("UUID"),"dedicated level.dat");
        ok(NbtIo.readCompressed(file(p).toFile()).getUUID("UUID").equals(p.getUUID()),"disk actor");
        ok(w.getServer().getPlayerList().getPlayer(p.getUUID())==null,"actors not in online player list");
        f.deposits.savedOffline(book);f.deposits.savedOffline(book);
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
        var page=new HandoverCheckpoint();var confirmed=new HashMap<UUID,Long>();
        page.schedule(w,privateId,Map.of(p.getUUID(),37L),confirmed,Set.of(p.getUUID()));
        long end=System.nanoTime()+5_000_000_000L;
        while(confirmed.isEmpty()&&System.nanoTime()<end){page.collect(confirmed);Thread.sleep(5);}
        ok(confirmed.equals(Map.of(p.getUUID(),37L)),"offline private marker");
        var keeper=new UUID(10,7);
        ok(book.admit(keeper,"exchange/0/1",0,1,0,Goods.EXCHANGE),"exchange counter");
        for(int i=0;i<128;i++){
            var status=swap(p,book,c,keeper);
            ok(status==TradeStatus.OK,"exchange failed at "+i+" "+status);
            if((i+1)%16==0){
                players.save(p);
                ok(book.pending.isEmpty(),"SaveToFile prunes without a manual checkpoint");
            }
        }
        players.save(guest);
        ok(book.pending.isEmpty()&&book.marker(p)==128,"eight durable checkpoints");
        ok(swap(p,book,c,keeper)==TradeStatus.OK&&swap(guest,book,c,keeper)==TradeStatus.OK,"no cross-player blockage");
        for(var actor:List.of(p,guest)){
            book.leave(actor.getUUID()); // Forge may log out before writing playerdata.
            players.save(actor);actor.load(NbtIo.readCompressed(file(actor).toFile()));
            ok(book.recover(actor,c)==TradeStatus.OK&&new Tray(actor).total()==100,"restart purse");
        }
        ok(book.pending.isEmpty()&&f.deposits.outstanding()==0&&a.count(19)==15,"no duplicate");
        // A former server process left a full shared tail. The player's
        // old file cannot release a newer head. Restore only the correct file.
        for(int i=0;i<TradeBook.TAIL;i++)ok(swap(p,book,c,keeper)==TradeStatus.OK,"offline receipt "+i);
        var latest=p.saveWithoutId(new CompoundTag());
        book.leave(p.getUUID());w.removePlayerImmediately(p,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        ok(book.pending.size()==128&&swap(guest,book,c,keeper)==TradeStatus.CHECKPOINT,"stale file retains the full tail");
        NbtIo.writeCompressed(latest,file(p).toFile());
        var time=(net.minecraft.world.level.storage.ServerLevelData)w.getLevelData();
        time.setGameTime(w.getGameTime()+1);
        ok(swap(guest,book,c,keeper)==TradeStatus.OK&&book.pending.size()==1,"offline actor releases verified receipts");
        players.save(guest);
        ok(book.pending.isEmpty()&&new Tray(guest).total()==100&&new TradeBook(w).pending.isEmpty(),"durable after restart");
        w.removePlayerImmediately(guest,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        System.out.println("CHECK offline 128-ticket tail: stale refused, verified head permits next guest, private and depot checkpoints");
        System.out.println("CHECK dedicated sovereign and guest: 130 exchanges, SaveToFile layouts, private marker, 15 iron released, clean reload");
    }
    private static void lan(ServerLevel w,PlayerDataStorage players,com.mojang.authlib.GameProfile profile)throws Exception{
        var server=w.getServer();var prior=server.getSingleplayerProfile();server.setSingleplayerProfile(profile);
        var guest=hero(w,201);var host=new FakePlayer(w,profile);w.addNewPlayer(host);
        var book=Commerce.market(w).book;var c=Watch.court(w);var keeper=new UUID(10,7);
        try{
            ok(!server.isDedicatedServer()&&BookIO.integratedHost(host)&&!BookIO.integratedHost(guest)&&
                !BookIO.separateFile(server,host.getUUID())&&BookIO.separateFile(server,guest.getUUID()),"LAN roles");
            for(var p:List.of(guest,host))p.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),1));
            ok(swap(guest,book,c,keeper)==TradeStatus.OK,"LAN transaction");
            book.leave(guest.getUUID());players.save(guest);
            ok(book.pending.isEmpty(),"SaveToFile after LAN logout");
            for(int i=0;i<128;i++)ok(swap(guest,book,c,keeper)==TradeStatus.OK,"LAN receipt "+i);
            var latest=guest.saveWithoutId(new CompoundTag());
            book.leave(guest.getUUID());w.removePlayerImmediately(guest,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            NbtIo.writeCompressed(latest,file(guest).toFile());
            var clock=(net.minecraft.world.level.storage.ServerLevelData)w.getLevelData();clock.setGameTime(w.getGameTime()+1);
            ok(swap(host,book,c,keeper)==TradeStatus.OK&&book.pending.size()==1,"host unblocked by guest file");
            for(int i=1;i<TradeBook.TAIL;i++)ok(swap(host,book,c,keeper)==TradeStatus.OK,"host receipt "+i);
            players.save(host);
            // A host returning in another dimension has not entered the
            // overworld market. Neither a connection nor playerdata proves durability.
            book.leave(host.getUUID());book.saved(host,c);
            ok(book.pending.size()==TradeBook.TAIL,"host playerdata is not authoritative");
            var level=server.getWorldPath(LevelResource.ROOT).resolve("level.dat").toFile();
            var n=NbtIo.readCompressed(level);var data=n.getCompound("Data");n.put("Data",data);
            var actor=host.saveWithoutId(new CompoundTag());data.put("Player",actor);
            // GameTestServer doesn't connect FakePlayers. Populate its normal UUID lookup
            // for the lifetime of this case so checkout itself has to make room.
            var list=server.getPlayerList();
            var field=Arrays.stream(net.minecraft.server.players.PlayerList.class.getDeclaredFields())
                .filter(f->f.getType()==Map.class&&f.getGenericType() instanceof java.lang.reflect.ParameterizedType type&&
                    Arrays.equals(type.getActualTypeArguments(),new Class<?>[]{UUID.class,ServerPlayer.class})).findFirst().orElseThrow();
            field.setAccessible(true);
            @SuppressWarnings("unchecked") var online=(Map<UUID,ServerPlayer>)field.get(list);
            var buyer=hero(w,202);
            var remote=new FakePlayer(Objects.requireNonNull(server.getLevel(net.minecraft.world.level.Level.NETHER)),profile);
            remote.load(actor.copy());
            ok(online.putIfAbsent(host.getUUID(),remote)==null,"empty role fixture");
            try{
                ok(list.getPlayer(host.getUUID())==remote&&remote.serverLevel()!=w,"host online in another dimension");
                buyer.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),1));
                actor.putUUID("UUID",buyer.getUUID());NbtIo.writeCompressed(n,level);
                clock.setGameTime(w.getGameTime()+1);
                ok(swap(buyer,book,c,keeper)==TradeStatus.CHECKPOINT&&book.pending.size()==TradeBook.TAIL,
                    "a matching trade number from another player cannot release the queue");
                actor.putUUID("UUID",host.getUUID());NbtIo.writeCompressed(n,level);
                var stamp=remote.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                    .getCompound("DragonholdTrade");
                long last=book.marker(host);stamp.putLong("Trade",last-1);
                clock.setGameTime(w.getGameTime()+1);
                ok(swap(buyer,book,c,keeper)==TradeStatus.CHECKPOINT&&book.pending.size()==TradeBook.TAIL,
                    "disk ahead of online host");
                stamp.putLong("Trade",last);
                clock.setGameTime(w.getGameTime()+1);
                ok(swap(buyer,book,c,keeper)==TradeStatus.OK&&book.pending.size()==1&&new Tray(buyer).total()==100,
                    "guest checkout verifies online host against level.dat without a market visit");
                players.save(buyer);ok(book.pending.isEmpty(),"LAN checkout after verified host save");
            }finally{
                online.remove(host.getUUID(),remote);
                w.removePlayerImmediately(buyer,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
            System.out.println("CHECK LAN checkout guest->128 host receipts, wrong UUID refused, stale live marker refused, Nether host matched");
            System.out.println("CHECK LAN guest SaveToFile, offline 128 receipts, unchecked host 128 receipts via level.dat only");
        }finally{
            server.setSingleplayerProfile(prior);
            if(!guest.isRemoved())w.removePlayerImmediately(guest,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            w.removePlayerImmediately(host,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }
    static void set(Object obj,String name,Object value)throws Exception{
        var f=Watch.class.getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
    }
    static FakePlayer hero(ServerLevel w,int n){
        var p=new FakePlayer(w,new com.mojang.authlib.GameProfile(new UUID(150,n),"Probe"+n));
        p.moveTo(4.5,64,6.5,0,0);w.addNewPlayer(p);return p;
    }
    static Path file(ServerPlayer p){return p.getServer().getWorldPath(LevelResource.ROOT).resolve("playerdata").resolve(p.getUUID()+".dat");}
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
