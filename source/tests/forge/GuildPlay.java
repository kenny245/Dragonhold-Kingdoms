package realm.kingdoms;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.TradeStatus.*;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.ForgeCheck.say;

/** One licensed adult, a real workstation and one bag of iron. Advance
 * the registered duties on a controlled watch clock without issuing chunks. */
final class GuildPlay {
    static TradeView.Request trade(TradeView page,String id,int lots){
        for(int i=0;i<page.rows().size();i++)if(page.rows().get(i).id().equals(id))
            return new TradeView.Request(page.session(),page.token(),i,lots);
        throw new AssertionError("Missing "+id);
    }
    static void run(Scenario s)throws Exception{
        var x=new FrontierWorld(s);x.prepare(X,Z,4);x.base();x.terrain();
        var p=s.hero;var w=s.w;var c=s.c;
        c.recognize(p);
        c.map.sites.put(0,new Justice.Place(0,0,X,Z,"龙冠堡"));
        c.map.sites.put(21,new Justice.Place(21,7,X+650,Z,"邻镇"));
        c.map.established.add(0);c.map.radii.put(0,70);
        s.ok(x.f.allowed(p)&&p.getUUID().equals(c.book.ruler),"royal authority");
        p.moveTo(X-14+.5,Y,Z+.5,0,0);
        var at=new BlockPos(X-14,Y,Z+1);
        s.ok(Provision.register(w,0,at),"treasury window");
        var a=Granary.at(x.f,at);
        var desk=new BlockPos(X-11,Y,Z);
        w.setBlock(desk,Blocks.SMITHING_TABLE.defaultBlockState(),3);
        var smith=s.add(Kingdoms.HUMAN.get(),1,1);
        smith.moveTo(X-12+.5,Y,Z+.5,0,0);
        smith.setVillagerData(smith.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
        var id=smith.getUUID();
        var resident=s.watch.book.people.register(id,"child/"+id,0,c.time());
        resident.first=new UUID(0,313);resident.second=new UUID(0,314);
        resident.station=desk.asLong();resident.adult=c.time()-1;
        s.ok(Life.join(s.watch,smith)&&s.c.map.residence(smith)==0,"new adult");
        var m=Commerce.market(w);
        var book=m.book;var stock=book.stock;
        var pool=stock.grants.get(0);
        long prior=pool.cash;
        p.getInventory().setItem(2,new ItemStack(Items.RAW_IRON,4));
        var counter=Counters.personal(c,smith);
        var start=m.openResident(p,smith.blockPosition(),counter).view();
        var shop=stock.traders.get(id);
        s.ok(start!=null&&shop.established&&shop.cash==120&&pool.cash==prior-120&&
            shop.count("iron_pickaxe")==1&&shop.count("iron_shovel")==1,"new household opening");
        var buyOre=trade(start,"sell_raw_iron",1);
        var sale=m.act(p,buyOre,counter);
        s.ok(sale.status()==SOLD&&new Tray(p).total()==20&&shop.cash==100&&
            p.getInventory().countItem(Items.RAW_IRON)==0&&shop.count("raw_iron")==4,"one sale to a real smith");
        s.ok(m.act(p,buyOre,counter).status()==EXPIRED&&pool.cash==prior-120,"old purchase not replayed");
        m.close(p.getUUID());
        w.removeBlock(desk,false);
        s.ok(!MarketSupply.work(s.watch,smith)&&shop.count("raw_iron")==4,"no smithing without bench");
        w.setBlock(desk,Blocks.SMITHING_TABLE.defaultBlockState(),3);
        s.ok(MarketSupply.work(s.watch,smith)&&shop.work!=null&&shop.count("raw_iron")==1,"reserved 3 iron");
        w.removeBlock(desk,false);
        var reply=Life.work(smith,p,c,true);
        s.ok((reply.contains("工台")||reply.contains("bench"))&&shop.work!=null&&shop.count("raw_iron")==1,
            "keeper explains the missing workbench without collecting more iron");
        w.setBlock(desk,Blocks.SMITHING_TABLE.defaultBlockState(),3);
        s.ok(book.saveOrders(),"save unfinished work");
        var read=new TradeBook(w);var ongoing=read.stock.traders.get(id);
        s.ok(!read.failed&&ongoing.work.equals(shop.work)&&ongoing.count("iron_pickaxe")==1,"work persisted");
        for(int i=0;i<24&&shop.work!=null;i++){
            s.tableTime(c.time()+20);MarketSupply.work(s.watch,smith);
        }
        s.ok(shop.work==null&&shop.count("iron_pickaxe")==2&&shop.count("raw_iron")==1&&
            resident.skill>0,"13 smithing shifts make one pickaxe");
        p.getInventory().setItem(3,new ItemStack(Mint.SILVER.get(),2));
        var page=m.openResident(p,smith.blockPosition(),counter).view();
        var deal=m.act(p,trade(page,"buy_iron_pickaxe",2),counter);
        s.ok(deal.status()==BOUGHT&&p.getInventory().countItem(Items.IRON_PICKAXE)==2&&
            shop.count("iron_pickaxe")==0,"real purchase including new product");
        var sender=stock.grants.get(7);
        int initial=sender.count("iron_pickaxe");
        long net=shop.cash+sender.cash;
        int loaded=w.getChunkSource().getLoadedChunksCount();
        MarketSupply.step(c,book);
        var cargo=shop.crate;
        s.ok(cargo!=null&&cargo.supplier()==7&&cargo.item().equals("iron_pickaxe")&&cargo.tax()>0&&
            shop.cash+sender.cash+cargo.paid()==net&&sender.count(cargo.item())==initial-cargo.units(),"paid shipment");
        var fresh=m.openResident(p,smith.blockPosition(),counter).view();
        var data=new FriendlyByteBuf(Unpooled.buffer());
        try{
            fresh.write(data);
            s.ok(TradeView.read(data).equals(fresh)&&fresh.freight().stream().anyMatch(e->e.reason().equals("coming")&&
                    e.source()==7&&e.units()==cargo.units()),"honest carrier notice");
        }finally{data.release();}
        m.close(p.getUUID());
        s.ok(new TradeBook(w).stock.traders.get(id).crate.equals(cargo),"in transit after reopen");
        var alarm=new Response.Scene();alarm.local=alarm.bell=true;alarm.gate=21;alarm.ends=c.time()+240;
        c.response.alarms.add(alarm);
        x.m.turn++;MarketSupply.step(c,book);
        s.ok(shop.crate.waiting()==1&&shop.crate.remaining()==cargo.remaining()&&shop.count(cargo.item())==0,"road shut");
        c.response.alarms.clear();
        for(int i=0;i<cargo.remaining();i++){
            x.m.turn++;MarketSupply.step(c,book);
        }
        s.ok(shop.crate!=null&&shop.crate.depot()==at.asLong()&&shop.count(cargo.item())==0&&
            stock.duties[0]==0,"local arrival waits for a real keeper");
        var parked=new TradeBook(w);
        s.ok(parked.stock.traders.get(id).crate.equals(shop.crate),"paid order still held after reopen");
        smith.moveTo(X-5+.5,Y,Z+.5,0,0);
        MarketSupply.work(s.watch,smith);
        s.ok(shop.count(cargo.item())==0,"not in reach of the wagon");
        smith.moveTo(X-12+.5,Y,Z+.5,0,0);
        s.ok(MarketSupply.work(s.watch,smith),"keeper took delivery at the door");
        long escrow=shop.crate==null?0:shop.crate.paid();
        s.ok(shop.count(cargo.item())==cargo.units()&&sender.cash+shop.cash+escrow+cargo.tax()==net&&
            stock.duties[0]==cargo.tax(),"signed delivery, tax collected by guild");
        x.m.turn++;MarketSupply.step(c,book);
        var b=Coffer.balance(w);
        s.ok(b.moving()==cargo.tax()&&b.cash()==0,"duty unavailable before deposit");
        x.m.turn++;MarketSupply.step(c,book);
        b=Coffer.balance(w);
        s.ok(b.cash()==cargo.tax()&&b.source()==7&&b.received()==cargo.tax()&&
                w.getChunkSource().getLoadedChunksCount()==loaded,"cash reached capital, no new chunks");
        say("P5.1 adult toolsmith: 120 stake, bought 4 ore, made 1 pick, sold 2, delivered "+cargo+" PASS");
        // Settle any second cart before a separate low-cash experiment.
        for(int i=0;i<6;i++){x.m.turn++;MarketSupply.step(c,book);MarketSupply.work(s.watch,smith);}
        s.ok(shop.crate==null,"first orders settled");
        long transferred=shop.cash-16;
        pool.cash+=transferred;shop.cash-=transferred;
        p.getInventory().setItem(7,new ItemStack(Items.OAK_LOG,8));
        page=m.openResident(p,smith.blockPosition(),counter).view();
        deal=m.act(p,trade(page,"sell_oak_log",1),counter);
        s.ok(deal.status()==SOLD&&shop.cash==0&&shop.count("oak_log")==8,"bought last stack");
        long room=pool.cash;
        x.m.turn++;MarketSupply.step(c,book);
        s.ok(shop.crate!=null&&shop.crate.backhaul()&&shop.cash==0&&pool.cash==room-12&&
            shop.count("oak_log")==0&&pool.count("oak_log")==0,"eight logs in transit, 12 copper in escrow");
        x.m.turn++;MarketSupply.step(c,book);
        s.ok(shop.crate==null&&shop.cash==12&&pool.count("oak_log")==8&&pool.cash+shop.cash==room,
            "guild paid after receipt");
        say("P5.1 empty till after 8 oak for 16, sale back to guild for 12, tender conserved PASS");
        purse(s,m,a,Coffer.balance(w).cash());
        // The royal smiths congregate on an empty floor tile. Only the
        // separate surveyed bench can supply a real workplace.
        x.prepare(-119,-22,3);put(s.watch,"marked",true);
        var meeting=new BlockPos(-119,71,-22);var publicDesk=new BlockPos(-118,71,-25);
        w.setBlock(meeting,Blocks.AIR.defaultBlockState(),2);
        w.setBlock(publicDesk,Blocks.SMITHING_TABLE.defaultBlockState(),2);
        var craft=s.add(Kingdoms.HUMAN.get(),0,3);
        craft.moveTo(-119.5,71,-24.5,0,0);
        craft.setVillagerData(craft.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
        var guild=s.watch.book.people.register(craft.getUUID(),"district/forge/3",0,c.time());
        guild.station=meeting.asLong();
        s.ok(Life.join(s.watch,craft)&&Streets.address(craft,false).equals(meeting)&&
            publicDesk.equals(Households.bench(s.watch,craft)),"real royal workshop is independent of the walking anchor");
        w.removeBlock(publicDesk,false);
        s.ok(Households.bench(s.watch,craft)==null,"no work on missing fixture");
        say("Royal forge: meeting point, real bench and removed bench confirmed");
    }
    private static void purse(Scenario s,CounterMarket m,Granary.Address at,long taxes){
        var p=s.hero;
        var start=Coffer.begin(at,p);
        s.ok(start!=null&&start.cash()==taxes&&start.wallet()>=11,"eligible vault, balance");
        var data=new FriendlyByteBuf(Unpooled.buffer());
        var deposit=new Coffer.Order(start.nonce(),11);
        try{
            start.write(data);
            s.ok(Coffer.Page.read(data).equals(start),"vault wire");
            deposit.write(data);
            s.ok(Coffer.Order.read(data).equals(deposit),"transfer wire");
        }finally{data.release();}
        var paid=Coffer.act(m,p,deposit);
        s.ok(paid.status()==OK&&paid.wallet()==start.wallet()-11&&paid.cash()==taxes+11,"deposit with change");
        s.ok(Coffer.act(m,p,deposit)==null&&new Tray(p).total()==paid.wallet(),"duplicate transfer ignored");
        var past=p.saveWithoutId(new CompoundTag()).copy();
        var paidOut=Coffer.act(m,p,new Coffer.Order(paid.nonce(),-6));
        s.ok(paidOut.status()==OK&&paidOut.wallet()==start.wallet()-5&&paidOut.cash()==taxes+5,"real withdrawal");
        var old=Coffer.act(m,p,new Coffer.Order(paidOut.nonce(),-200));
        s.ok(old.status()==MONEY&&old.cash()==paidOut.cash()&&old.wallet()==paidOut.wallet(),"withdrawal limit");
        s.c.book.ruler=UUID.randomUUID();
        var denied=Coffer.act(m,p,new Coffer.Order(old.nonce(),-1));
        s.ok(denied.status()==CLOSED&&denied.nonce()==0&&Coffer.begin(at,p)==null,"lost mandate");
        s.c.book.ruler=p.getUUID();
        var fresh=Coffer.begin(at,p);
        s.pos(0,0);
        s.ok(Coffer.act(m,p,new Coffer.Order(fresh.nonce(),-1)).status()==CLOSED,"no distant transfer");
        p.load(past);
        var reopened=new TradeBook(s.w);
        s.ok(new Tray(p).total()==paid.wallet()&&reopened.recover(p,s.c)==OK&&
            new Tray(p).total()==paidOut.wallet()&&reopened.stock.guild.offices[0].cash==paidOut.cash(),
            "only missing player side replayed");
        reopened=new TradeBook(s.w);
        s.ok(reopened.recover(p,s.c)==OK&&new Tray(p).total()==paidOut.wallet()&&
            reopened.stock.guild.offices[0].cash==paidOut.cash(),"same player and coffer after two recoveries");
        say("P5.4 royal coffer: original "+taxes+", deposit 11, withdraw 6, old seal, missing player file, replay PASS "+s.checks);
    }
}
