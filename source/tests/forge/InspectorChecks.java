package realm.kingdoms;

import java.util.UUID;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;

/** Run the real Brigadier command tree with a low-privilege and an
 * administrative source. The changes between snapshots are fixture inputs. */
final class InspectorChecks implements CommandSource {
    private String message;
    private final Scenario s;
    private final CommandDispatcher<CommandSourceStack> dispatcher;
    private final CommandSourceStack admin;
    private InspectorChecks(Scenario s){
        this.s=s;
        admin=s.server.createCommandSourceStack().withSource(this).withPermission(2);
        dispatcher=s.server.getCommands().getDispatcher();
    }
    @Override public void sendMessage(Component value,UUID sender){message=value.getString();}
    @Override public boolean acceptsSuccess(){return true;}
    @Override public boolean acceptsFailure(){return true;}
    @Override public boolean shouldInformAdmins(){return false;}
    private void ask(String cmd,String expected)throws Exception{
        message=null;
        int n=dispatcher.execute("dragonhold "+cmd,admin);
        s.ok(n==1&&message!=null&&message.contains(expected)&&message.contains("loaded chunk delta=0"),cmd+" -> "+message);
        s.ok(!message.contains("ForgeCaps")&&!message.contains("Inventory:")&&!message.contains("token="),"bounded public diagnostics");
    }
    private void verify()throws Exception{
        var root=dispatcher.getRoot().getChild("dragonhold");
        var visitor=admin.withPermission(0);
        s.ok(Inspector.ENABLED&&root!=null&&root.canUse(admin)&&!root.canUse(visitor),"only an enabled operator");
        try{
            dispatcher.execute("dragonhold migration report",visitor);
            throw new AssertionError("visitor obtained private report");
        }catch(CommandSyntaxException expected){s.ok(message==null,"no private response");}
        var fixture=new BuildingChecks(s);
        var h=(Human)fixture.worker;
        var f=fixture.x.f;var r=fixture.r;
        var site=fixture.depot;
        s.ok(Life.managed(h),"registered owner");
        var human=h.getUUID();long generation=h.person.epoch;
        var at=site.east(3);
        s.w.setBlock(at.below(),Blocks.FARMLAND.defaultBlockState(),2);
        s.w.setBlock(at,((net.minecraft.world.level.block.CropBlock)Blocks.WHEAT).getStateForAge(7),2);
        f.ledger.harvest.fields.add(0,at,Warehouse.WHEAT);
        var d=fixture.plan(Works.Kind.GRANARY,0,0,0);
        s.ok(f.buildings.draft(s.hero,d)==Works.Reason.OK,"file a real draft");
        var row=f.sim.army.enlist(new UUID(540L,17L),2,2,0,70,0,24);
        var load=new Harvest.Load();
        load.ticket=f.ledger.harvest.next++;load.site=0;load.target=site.asLong();
        load.step=Harvest.UNLOAD;load.goods[Warehouse.WHEAT]=7;
        f.ledger.harvest.carriers.put(human,load);
        var far=new BlockPos(112000,70,-180000);
        int loaded=s.w.getChunkSource().getLoadedChunksCount();
        var ledger=BookIO.JSON.toJson(f.sim);
        var people=BookIO.JSON.toJson(s.watch.book.people);
        var harvest=BookIO.JSON.toJson(f.ledger.harvest);
        var orders=BookIO.JSON.toJson(f.buildings.book);
        var trade=Commerce.existing(s.w);
        long next=trade==null?-1:trade.sequence;
        ask("person inspect "+h.getId(),"bodies=1");
        ask("person inspect "+human,"epoch="+generation);
        ask("person trace "+human,"load=#"+load.ticket);
        ask("person why "+human,"next=");
        ask("interaction why "+human,"privateReceipt=0");
        ask("town audit 3","living=1");
        ask("field inspect "+at.toShortString().replace(",",""),"ready=true");
        ask("stock trace "+site.toShortString().replace(",",""),"cargo=");
        ask("stock ticket "+load.ticket,"carrier=");
        ask("stock trace 112000 70 -180000","No registered intact store");
        ask("field inspect 112000 70 -180000","loaded=false");
        ask("build inspect 1","DRAFT");
        ask("order trace "+row.post,"soldier=");
        ask("campaign audit 8","No retained expedition");
        ask("simulation profile start","sample 0/200");
        ask("treasury explain","opening");
        ask("migration report","production v");
        s.ok(ledger.equals(BookIO.JSON.toJson(f.sim))&&people.equals(BookIO.JSON.toJson(s.watch.book.people))&&
            harvest.equals(BookIO.JSON.toJson(f.ledger.harvest))&&orders.equals(BookIO.JSON.toJson(f.buildings.book))&&
            trade==Commerce.existing(s.w)&&(trade==null||trade.sequence==next),"all four ledgers and shop state remain untouched");
        s.ok(h.person.current(h.ticket)&&h.person.epoch==generation&&row.order==null&&!Watch.loaded(s.w,far,0)&&
            loaded==s.w.getChunkSource().getLoadedChunksCount(),"no acquired authority or extra chunks");
        s.ok(r.issue(1,0,0,"one ration for the road"),"explicit fixture debit");
        s.w.setDayTime(2500);s.w.updateSkyBrightness();
        h.day.next=0;
        h.day.step(s.watch,h,s.w.getGameTime());
        Observation.finish(s.watch);
        ask("person why "+human,"potential scores");
        ask("treasury explain "+f.sim.turn+" "+f.sim.turn,"one ration for the road");
        s.hero.moveTo(h.getX()+1,h.getY(),h.getZ(),0,0);
        var page=Parley.begin(s.c,s.hero,h,0);
        s.ok(page!=null,"observed a real conversation");
        ask("interaction why "+human,page.reply().name());
        var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            page.write(buffer);
            ask("simulation profile","replies bytes="+buffer.readableBytes());
            ask("simulation profile","decisions=1");
        }finally{buffer.release();}
        say("Inspector enabled: privilege boundary, public fields, six rolls, treasury evidence, live choice and zero new chunks PASS "+s.checks);
    }
    static void run(Scenario s)throws Exception{new InspectorChecks(s).verify();}
}
