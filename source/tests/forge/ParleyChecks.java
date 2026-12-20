package realm.kingdoms;

import java.nio.file.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import java.util.function.Consumer;
import static realm.kingdoms.ParleyWire.*;
import static realm.kingdoms.ForgeCheck.say;

/** Real world, player and container callbacks. Exercise packet round trips
 * without constructing any graphics objects on the headless server. */
final class ParleyChecks {
    static Villager resident(Scenario s,int x,int z,int slot){
        var v=s.add(Kingdoms.HUMAN.get(),x,z);
        var data=v.getPersistentData();
        data.putInt("DragonholdSite",3);
        data.putInt("DragonholdHome",3*ResidentIndex.STRIDE+slot);
        s.watch.book.adopt(v);
        return v;
    }
    static Intent ask(Page p,Act act){return new Intent(act,p.session(),p.token(),p.entity(),p.person(),0,1);}
    static Page step(Scenario s,Page p,Act act,Reply expected){
        var intent=ask(p,act);
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{
            intent.write(b);
            s.ok(b.readableBytes()==39&&Intent.read(b).equals(intent),"intent boundary");
            var response=Parley.respond(s.hero,intent);
            s.ok(response!=null&&response.reply()==expected,"reply to "+act+" expected "+expected+" got "+response);
            response.write(b);
            s.ok(b.readableBytes()<=1200&&Page.read(b).equals(response),"bounded public page");
            s.ok(Parley.respond(s.hero,intent)==null,"duplicate "+act);
            return response;
        }finally{b.release();}
    }
    static void run(Scenario s)throws Exception{
        s.reset();var p=s.hero;
        var wild=s.add(EntityType.VILLAGER,1,1);
        s.ok(!Parley.near(s.c,p,wild),"wild villager excluded");
        var v=resident(s,2,0,11);var bag=v.getInventory();bag.clearContent();
        var page=Parley.begin(s.c,p,v,0);
        s.ok(page!=null&&page.has(CIVIL)&&!page.has(ORDERS),"managed resident without royal authority");
        page=step(s,page,Act.FAMILY,Reply.FAMILY);
        s.ok(!page.story().isBlank()&&!page.story().contains(v.getUUID().toString()),"family question reveals no ids");
        page=step(s,page,Act.HELP,Reply.HELP);
        page=step(s,page,Act.ENLIST,Reply.NO_AUTHORITY);
        page=step(s,page,Act.COMFORT,Reply.COMFORT);
        page=step(s,page,Act.PRAISE,Reply.WAIT);
        p.getInventory().setItem(0,new ItemStack(Items.BREAD,3));
        page=step(s,page,Act.GIFT,Reply.GIFT);
        s.ok(bag.isEmpty()&&p.getInventory().countItem(Items.BREAD)==3,"no transfer on preview");
        p.getInventory().setItem(0,new ItemStack(Items.APPLE,3));
        page=step(s,page,Act.CONFIRM,Reply.CHANGED);
        s.ok(bag.isEmpty()&&PrivateTrade.remembered(v,p)==0,"no memory on failed gift");
        p.getInventory().setItem(0,new ItemStack(Items.BREAD,3));
        page=step(s,page,Act.GIFT,Reply.GIFT);
        page=step(s,page,Act.CONFIRM,Reply.GIVEN);
        s.ok(bag.countItem(Items.BREAD)==1&&p.getInventory().countItem(Items.BREAD)==2&&
            page.receipt()==PrivateTrade.remembered(v,p)&&page.receipt()>0,"one physical gift and one receipt");
        var path=BookIO.directory(s.w).resolve("dragonkingdoms_handovers.dat");
        var data=v.getPersistentData();var full=data.getCompound("DragonholdHandover").copy();
        bag.clearContent();data.remove("DragonholdHandover");
        var who=((Human)v).person;
        int thanks=who.memory.find(p.getUUID()).thanks;
        var reload=new PrivateTrade.Journal(path);
        s.ok(reload.recover(p)&&reload.recover(v)&&reload.recover(v)&&bag.countItem(Items.BREAD)==1&&
            full.equals(data.getCompound("DragonholdHandover")),"restart with recipient not yet saved, one repair");
        s.ok(who.memory.find(p.getUUID()).thanks==thanks,"missing bag replay does not duplicate gratitude");
        var playerData=p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        playerData.remove("DragonholdHandover");p.getInventory().setItem(0,new ItemStack(Items.BREAD,3));
        reload=new PrivateTrade.Journal(path);
        s.ok(reload.recover(v)&&reload.recover(p)&&reload.recover(p)&&p.getInventory().countItem(Items.BREAD)==2,
            "restart with player not yet saved, one repair");
        say("TALK-03 gift declined on stale inventory, physically delivered once, missing side restored in both directions");
        bag.setItem(1,new ItemStack(Items.APPLE,2));
        page=step(s,page,Act.SWAP,Reply.SWAP);
        bag.getItem(1).shrink(1);
        page=step(s,page,Act.CONFIRM,Reply.CHANGED);
        s.ok(bag.countItem(Items.BREAD)==1&&p.getInventory().countItem(Items.BREAD)==2,"other side changed");
        bag.getItem(1).grow(1);
        for(int i=1;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        page=step(s,page,Act.SWAP,Reply.FULL);
        p.getInventory().setItem(1,ItemStack.EMPTY);
        page=step(s,page,Act.SWAP,Reply.SWAP);
        page=step(s,page,Act.CONFIRM,Reply.EXCHANGED);
        s.ok(p.getInventory().countItem(Items.APPLE)==1&&p.getInventory().countItem(Items.BREAD)==1&&
            bag.countItem(Items.APPLE)==1&&bag.countItem(Items.BREAD)==2,"private exchange conserves both goods");
        say("TALK-04 changed offer, full player bag, exact two-sided exchange and replay");
        v.setHealth(8);
        page=step(s,page,Act.HEAL,Reply.NO_MEDICINE);
        p.getInventory().setItem(0,new ItemStack(Items.GOLDEN_APPLE,2));
        page=step(s,page,Act.HEAL,Reply.HEAL);
        Consumer<LivingHealEvent> cancel=e->{if(e.getEntity()==v)e.setCanceled(true);};
        MinecraftForge.EVENT_BUS.addListener(cancel);
        try{page=step(s,page,Act.CONFIRM,Reply.DECLINED);}finally{MinecraftForge.EVENT_BUS.unregister(cancel);}
        s.ok(v.getHealth()==8&&p.getInventory().countItem(Items.GOLDEN_APPLE)==2,"cancelled heal leaves medicine");
        page=step(s,page,Act.HEAL,Reply.HEAL);
        page=step(s,page,Act.CONFIRM,Reply.HEALED);
        s.ok(v.getHealth()==14&&p.getInventory().countItem(Items.GOLDEN_APPLE)==1,"medicine used once");
        page=step(s,page,Act.GIFT,Reply.GIFT);
        s.wall(true);s.pos(6,0);
        step(s,page,Act.CONFIRM,Reply.AWAY);
        s.ok(p.getInventory().countItem(Items.GOLDEN_APPLE)==1,"line of sight revalidated");
        s.wall(false);s.pos(0,0);s.tableTime(10600);v.setBaby(true);
        page=Parley.begin(s.c,p,v,0);
        s.ok(page!=null&&!page.has(CIVIL)&&!page.has(ORDERS),"children protected");
        s.tableTime(11201);
        step(s,page,Act.GIFT,Reply.EXPIRED);
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{
            page.write(b);b.writeByte(1);
            try{Page.read(b);throw new AssertionError("accepted trailing byte");}catch(IllegalArgumentException expected){}
            b.clear();ask(page,Act.CONFIRM).write(b);b.writeByte(1);
            try{Intent.read(b);throw new AssertionError("accepted trailing byte");}catch(IllegalArgumentException expected){}
        }finally{b.release();}
        var guard=s.guard(1,1,25,2,1);
        s.ok(Life.managed(guard),"registered post for handover");
        guard.getInventory().setItem(5,new ItemStack(Items.APPLE,2));
        p.getInventory().setItem(0,new ItemStack(Items.BREAD,1));
        var swap=PrivateTrade.offer(p,guard,Act.SWAP,0,1);
        s.ok(swap.plan()!=null&&PrivateTrade.commit(p,guard,swap.plan())>0,"personal swap with a posted guard");
        var id=guard.getUUID();
        var receipt=guard.getPersistentData().getCompound(PrivateTrade.MARK).copy();
        guard.discard();s.watch.active.remove(25);
        var returned=s.guard(1,1,25,2,1);
        s.ok(Life.managed(returned)&&returned.getUUID().equals(id)&&
            returned.getInventory().getItem(5).is(Items.APPLE)&&returned.getInventory().countItem(Items.APPLE)==1&&
            returned.getInventory().countItem(Items.BREAD)==1&&returned.getPersistentData().getCompound(PrivateTrade.MARK).equals(receipt)&&
            PrivateTrade.recover(returned),"posted worker preserves exact slots and receipt across replacement body");
        var raw=Files.readAllBytes(path);raw[22]^=1;Files.write(path,raw);
        s.ok(!new PrivateTrade.Journal(path).recover(p)&&java.util.Arrays.equals(raw,Files.readAllBytes(path)),
            "damaged private book quarantined and preserved");
        say("TALK / UI-08 PASS checks="+s.checks+" receipt="+PrivateTrade.remembered(v,p));
    }
}
