package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

/** Use real city jobs and desks. The initial silver and the separate service
 * budget are controlled inputs, never a change to production starting items. */
final class TownTrade {
    final WorldChecks x;
    final CounterMarket market;
    final Path inventory=Path.of(System.getProperty("check.sandbox"),"host.dat");
    BlockPos pos;
    Commerce.Counter counter;
    TownTrade(WorldChecks x){
        this.x=x;market=Commerce.market(x.w);
    }
    private long coins(){return new Tray(x.host).total();}
    private int wheat(){return new Tray(x.host).amount(new ItemStack(Items.WHEAT));}
    void select(int h,String service)throws Exception{
        var p=x.watch.chart.sites.stream().filter(s->s.house()==h&&s.type()==0).findFirst().orElseThrow();
        select(p,service);
    }
    void select(Site p,String service)throws Exception{
        var plan=CityPlan.of(p);
        var m=plan.shops.stream().filter(s->s.profile().equals(service)&&s.phase()==0).findFirst().orElseThrow();
        var feet=m.feet(p);
        pos=m.block(p);
        CityChecks.load(x,feet,2);
        staff(p,plan.trader(m),feet,service);
    }
    private boolean inSight(){
        var eye=x.host.getEyePosition();
        for(double y:new double[]{.6,.32,.85}){
            var aim=new Vec3(pos.getX()+.5,pos.getY()+y,pos.getZ()+.5);
            var end=eye.add(aim.subtract(eye).normalize().scale(4.5));
            var result=x.w.clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,x.host));
            if(result.getType()==HitResult.Type.BLOCK&&result.getBlockPos().equals(pos))return true;
        }
        return false;
    }
    void staff(Site p,int i,BlockPos feet,String service)throws Exception{
        if(p.districts())x.verify(inSight(),"counter obscured from "+feet+" to "+pos+" "+service);
        int h=p.house();
        var home=Blueprint.forSite(p).beds.get(i);
        var house=p.at(home.x(),home.floor()+1,home.z());
        UUID old=x.watch.book.tenant(p,i);
        CityChecks.restore(x,house,old);
        if(old==null){
            x.verify(x.watch.book.house(x.w,p,home,i),"merchant home "+p+" "+home+" "+x.w.getBlockState(house));
            old=x.watch.book.tenant(p,i);
        }
        final UUID id=old;
        x.awaitEntity("merchant",()->x.w.getEntity(id)!=null);
        x.watch.landmarks.inspect(p);x.watch.court.map.discover(p);
        counter=Counters.find(x.host,pos);
        x.verify(counter!=null&&counter.merchant()==x.w.getEntity(id)&&counter.origin()==h&&
            (counter.services()&(p.districts()?Counters.service(service):Scriptorium.trade(((Villager)counter.merchant()).getVillagerData().getProfession())))!=0,"actual duty at "+pos+" "+counter);
        say("Shop "+service+" site="+p.label()+" stand="+feet.toShortString()+" stock="+counter.stall()+" seller="+id);
    }
    private TradeView open(){
        var result=market.open(x.host,pos,counter);
        x.verify(result.status()==OK&&result.view()!=null,"front desk "+counter.site()+" "+result.status());
        return result.view();
    }
    private int row(TradeView v,String key){
        for(int i=0;i<v.rows().size();i++)if(v.rows().get(i).id().equals(key))return i;
        throw new AssertionError("missing "+key);
    }
    void act(String key,int lots,TradeStatus expected){
        var v=open();
        int index=row(v,key);
        var line=v.rows().get(index);
        var command=new TradeView.Request(v.session(),v.token(),index,lots);
        var reply=market.act(x.host,command,Counters.find(x.host,pos));
        x.verify(reply.status()==expected,key+" expected "+expected+" found "+reply.status()+" "+line);
        long after=market.book.sequence;
        market.act(x.host,command,Counters.find(x.host,pos));
        x.verify(after==market.book.sequence,"rejected repeat");
        say("Real counter "+key+" x"+lots+" at "+line.unit()+" wallet="+coins()+" wheat="+wheat()+" sequence="+after);
    }
    void save()throws Exception{
        var file=x.host.saveWithoutId(new CompoundTag());
        NbtIo.writeCompressed(file,inventory.toFile());
        x.f.changed();x.watch.book.setDirty();
    }
    void restore()throws Exception{
        x.host.load(NbtIo.readCompressed(inventory.toFile()));
        x.verify(market.book.recover(x.host,x.watch.court)==OK,"recovered purchase");
    }
    private void changeKeeper()throws Exception{
        var shop=counter;
        var old=(net.minecraft.world.entity.npc.Villager)shop.merchant();
        var site=x.watch.chart.sites.stream().filter(s->s.key()==shop.site()).findFirst().orElseThrow();
        var plan=CityPlan.of(site);
        var mark=plan.shops.stream().filter(a->a.block(site).equals(pos)).findFirst().orElseThrow();
        int i=plan.trader(mark);long sequence=market.book.sequence;
        old.setHealth(0);old.die(net.minecraft.world.damagesource.DamageSource.GENERIC);
        x.watch.book.death(old,x.w.getGameTime());
        x.verify(x.watch.book.tenant(site,i)==null,"vacancy confirmed");
        x.clock(11999);
        x.verify(!x.watch.book.house(x.w,site,plan.homes.get(i),i),"replacement too early");
        x.clock(1);
        select(site,"guild");
        x.verify(counter.stall()==shop.stall()&&counter.merchant()!=old,"new merchant, same desk");
        var v=open();
        x.verify(v.rows().get(row(v,"order_wheat")).left()==0&&market.book.sequence==sequence&&coins()==150,
            "seller replacement does not refill the order or pay twice");
        say("ECO-03 new keeper "+counter.merchant().getUUID()+" same desk "+counter.stall()+" receipts="+sequence);
    }

    private boolean click(LivingEntity target,InteractionHand hand){
        var event=new PlayerInteractEvent.EntityInteract(x.host,hand,target);
        return MinecraftForge.EVENT_BUS.post(event)&&event.getCancellationResult()==InteractionResult.SUCCESS;
    }
    /** Exercise the actual Forge interaction and packet handler before the
     * normal grainRoad restart checks, without opening a shop via test helpers. */
    private void buyFromKeeper(boolean checkShift)throws Exception{
        var p=x.host;var keeper=(Villager)counter.merchant();
        var site=x.watch.chart.sites.stream().filter(s->s.key()==counter.site()).findFirst().orElseThrow();
        var plan=CityPlan.of(site);
        var mark=plan.shops.stream().filter(m->m.block(site).equals(pos)).findFirst().orElseThrow();
        var home=plan.homes.get(plan.trader(mark));
        var head=site.at(home.bedX(),home.floor()+1,home.bedZ());
        var bed=x.w.getBlockState(head);
        x.verify(Landmarks.house(x.w,site,home),"merchant initially housed");
        x.w.setBlock(head,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        x.verify(!Landmarks.house(x.w,site,home),"broken bed still counts as housing damage");
        var start=keeper.position();
        var street=pos.offset(pos.getX()<site.x()?18:-18,0,0);
        CityChecks.restore(x,street,null);
        var here=Vec3.atBottomCenterOf(x.w.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,street));
        keeper.moveTo(here.x,here.y,here.z,0,0);
        var distant=Counters.find(p,pos);
        x.verify(pos.distToCenterSqr(here)>144&&counter.equals(distant),
            "same shop away from desk without bed "+distant+" present="+(x.w.getEntity(keeper.getUUID())==keeper));
        var hand=InteractionHand.MAIN_HAND;
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var desk=new PlayerInteractEvent.RightClickBlock(p,hand,pos,hit);
        int messages=p.messages.size();
        x.verify(MinecraftForge.EVENT_BUS.post(desk)&&market.session(p)==null&&p.messages.size()>messages&&
            !p.messages.get(p.messages.size()-1).equals(CLOSED.message().getString()),"desk locates distant keeper");
        p.setShiftKeyDown(true);
        x.verify(!MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p,hand,pos,hit)),"sneak to use block");
        var origin=p.position();
        p.moveTo(here.x+.25,here.y,here.z,0,0);
        x.verify(click(keeper,hand)&&market.session(p)==null,"sneak cannot start emerald trade");
        if(checkShift)KeeperShift.foreignAudience(x,keeper);
        p.setShiftKeyDown(false);
        x.verify(click(keeper,InteractionHand.OFF_HAND)&&market.session(p)==null,"no off-hand bypass");
        var visitor=EntityType.VILLAGER.create(x.w);
        visitor.moveTo(here.x,here.y,here.z,0,0);
        x.verify(!MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p,hand,visitor)),"ordinary visitor in town");
        visitor.getPersistentData().merge(keeper.getPersistentData());
        x.verify(!MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p,hand,visitor)),"copied tags, different UUID");
        var wandering=EntityType.WANDERING_TRADER.create(x.w);
        wandering.moveTo(here.x,here.y,here.z,0,0);
        x.verify(!MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(p,hand,wandering)),"wandering trader in town");
        x.verify(click(keeper,hand)&&market.session(p)!=null,"resident shop "+p.messages);
        var first=market.session(p);
        x.verify(first.direct()&&first.counter().equals(counter)&&first.pos().equals(keeper.blockPosition())&&
            Counters.assigned(x.watch,site.key(),keeper).equals(pos),"meeting follows the keeper, household retains the desk");
        if(checkShift){
            KeeperShift.capital(x,keeper,pos);
            x.verify(click(keeper,hand)&&market.session(p)!=null,"same keeper reopens on release");
            first=market.session(p);
        }
        var view=first.view();var choice=row(view,"buy_wheat");
        var stale=new TradeView.Request(view.session(),view.token(),choice,10);
        p.moveTo(here.x+8,here.y,here.z,0,0);
        Commerce.handle(p,stale);
        x.verify(market.session(p)==null&&coins()==100&&wheat()==0,"cannot buy after walking away");
        p.moveTo(here.x+.25,here.y,here.z,0,0);
        x.verify(click(keeper,hand)&&market.session(p)!=null,"keeper reopens");
        // The current policy binds the encounter to the licensed person.
        // Changing the geographical boundary alone cannot cancel that licence.
        var radii=x.watch.court.map.radii;
        var radius=radii.put(site.key(),0);
        try{
            view=market.session(p).view();
            x.verify(x.watch.court.map.localResident(keeper)<0,"outside the temporarily narrowed boundary");
            Commerce.handle(p,new TradeView.Request(view.session(),view.token(),TradeView.REFRESH,0));
            x.verify(market.session(p)!=null&&market.session(p).counter().merchant()==keeper&&coins()==100&&
                wheat()==0,"same registered seller outside home town, refresh spends nothing");
            market.close(p.getUUID());
        }finally{radii.put(site.key(),radius);}
        x.verify(click(keeper,hand)&&market.session(p)!=null,"keeper back in town");
        view=market.session(p).view();
        var buy=new TradeView.Request(view.session(),view.token(),row(view,"buy_wheat"),10);
        Commerce.handle(p,buy);
        x.verify(market.session(p)!=null&&market.session(p).view().status()==BOUGHT,"buy via keeper");
        Commerce.handle(p,buy);
        x.verify(market.book.sequence==1&&coins()==20&&wheat()==160,"single receipt");
        market.close(p.getUUID());
        keeper.moveTo(start.x,start.y,start.z,0,0);
        x.w.setBlock(head,bed,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        x.verify(Landmarks.house(x.w,site,home),"restore home before restart");
        p.moveTo(origin.x,origin.y,origin.z,0,0);
        say("Resident shop PASS desk distance²="+pos.distToCenterSqr(here)+" seller="+keeper.getUUID());
    }
    // The seller and buyer spend a restart together on the other side of town.
    // The original desk should remain unloaded until both return to the market.
    private void acrossTown(boolean returnVisit,boolean beyond)throws Exception{
        var site=x.watch.chart.sites.stream().filter(s->s.house()==3&&s.type()==0).findFirst().orElseThrow();
        var plan=CityPlan.of(site);
        var mark=plan.shops.stream().filter(m->m.profile().equals("market")&&m.phase()==0).findFirst().orElseThrow();
        var desk=mark.block(site);
        var id=x.watch.book.tenant(site,plan.trader(mark));
        var away=new BlockPos(site.x()+(desk.getX()<site.x()?216:-216),site.y(),site.z());
        CityChecks.load(x,away,1);
        CityChecks.restore(x,away,returnVisit?id:null);
        var keeper=(Villager)x.w.getEntity(id);
        var player=x.host;
        if(!returnVisit){
            market.close(player.getUUID());
            var at=x.w.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,away);
            keeper.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
            player.moveTo(keeper.getX()+.25,keeper.getY(),keeper.getZ(),0,0);
            x.verify(x.watch.court.map.localResident(keeper)==site.key(),"keeper is still a local");
            return;
        }
        player.moveTo(keeper.getX()+.25,keeper.getY(),keeper.getZ(),0,0);
        x.verify(!Watch.loaded(x.w,desk,0)&&Counters.find(player,desk)==null,"distant desk not loaded");
        x.verify(click(keeper,InteractionHand.MAIN_HAND)&&market.session(player)!=null,"merchant across town "+player.messages);
        var view=market.session(player).view();
        Commerce.handle(player,new TradeView.Request(view.session(),view.token(),TradeView.REFRESH,0));
        x.verify(market.session(player)!=null&&!Watch.loaded(x.w,desk,0)&&market.book.sequence==1&&
            market.session(player).counter().merchant()==keeper,"refresh without loading distant desk");
        market.close(player.getUUID());
        say("Resident shop across restart PASS distance="+(int)Math.sqrt(desk.distToCenterSqr(keeper.position()))+" desk unloaded");
        if(beyond){
            int sign=desk.getX()<site.x()?1:-1;
            var remote=new BlockPos(site.x()+sign*(site.envelope()+64),site.y(),site.z());
            CityChecks.load(x,remote,1);CityChecks.restore(x,remote,null);
            var at=x.w.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,remote);
            keeper.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
            player.moveTo(keeper.getX()+.25,keeper.getY(),keeper.getZ(),0,0);
            x.verify(x.watch.court.map.localResident(keeper)<0&&x.watch.court.map.residence(keeper)==site.key()&&
                !Watch.loaded(x.w,desk,0),"keeper physically outside the city, licence and unloaded desk unchanged");
            x.verify(click(keeper,InteractionHand.MAIN_HAND)&&market.session(player)!=null,"field trade with the actual seller");
            view=market.session(player).view();
            int choice=row(view,"buy_bread");int cost=view.rows().get(choice).unit();
            var buy=new TradeView.Request(view.session(),view.token(),choice,1);
            Commerce.handle(player,buy);Commerce.handle(player,buy);
            x.verify(market.book.sequence==2&&coins()==20-cost&&wheat()==160&&
                new Tray(player).amount(new ItemStack(Items.BREAD))==3&&!Watch.loaded(x.w,desk,0),
                "one outdoor payment, no forced market chunk");
            market.close(player.getUUID());
            say("P5 field purchase distance="+(int)Math.sqrt(desk.distToCenterSqr(keeper.position()))+
                " bread=3 price="+cost+" previous wheat="+wheat()+" receipts="+market.book.sequence+" desk unloaded PASS");
        }
        var feet=mark.feet(site);
        CityChecks.load(x,feet,2);
        CityChecks.restore(x,feet,null);
        keeper.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        var work=Counters.job(site,plan.homes.get(plan.trader(mark)));
        var previous=x.w.getBlockState(work);
        x.w.setBlock(work,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        var broken=Counters.findResident(player,desk);
        x.verify(broken==null||broken.merchant()==null,"broken job overrides cached shop");
        x.w.setBlock(work,previous,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    void run(String phase)throws Exception{
        var player=x.host;
        if(phase.equals("worldGrain")||phase.equals("worldGrainShift")){
            select(3,"market");
            player.getInventory().clearContent();
            player.getInventory().items.set(0,new ItemStack(Mint.SILVER.get()));
            x.verify(coins()==100&&wheat()==0,"one silver");
            buyFromKeeper(phase.equals("worldGrainShift"));
            x.verify(wheat()==160&&coins()==20,"grain purchase");
            var v=open();x.verify(v.rows().get(row(v,"buy_wheat")).left()==0,"last lot");
            acrossTown(false,false);
            save();
        }else if(phase.equals("worldGrainShiftBack")){
            restore();
            x.verify(coins()==20&&wheat()==160&&market.book.sequence==1,"no second debit or delivery after restart");
            acrossTown(true,true);
        }else if(phase.equals("worldIron")){
            restore();
            x.verify(coins()==20&&wheat()==160&&market.book.sequence==1,"real wheat after restart");
            acrossTown(true,false);
            select(3,"market");
            var v=open();x.verify(v.rows().get(row(v,"buy_wheat")).left()==0,"store not refreshed");
            select(7,"guild");act("order_wheat",6,SOLD);
            x.verify(coins()==98&&wheat()==64,"partial delivery");
            act("order_wheat",4,SOLD);
            x.verify(coins()==150&&wheat()==0,"delivered only once");
            changeKeeper();
            save();
        }else if(phase.equals("worldLamp")){
            restore();select(7,"guild");
            var v=open();x.verify(v.rows().get(row(v,"order_wheat")).left()==0,"order not replenished");
            select(7,"royal");
            act("sample",1,BOUGHT);
            x.verify(coins()==105&&new Tray(player).amount(new ItemStack(Mint.decoration(7,0)))==1,"one light");
            var at=x.w.getSharedSpawnPos().atY(150);
            x.verify(x.w.getBlockState(at).isAir(),"empty test pad");
            var item=(BlockItem)Mint.decoration(7,0);
            x.w.setBlock(at,item.getBlock().defaultBlockState(),3);
            var drops=Block.getDrops(x.w.getBlockState(at),x.w,at,null,player,ItemStack.EMPTY);
            x.verify(drops.size()==1&&drops.get(0).is(item)&&drops.get(0).getCount()==1,"recoverable lamp sample");
            x.w.removeBlock(at,false);
            save();
        }else throw new AssertionError(phase);
        say("ECO-03 actual market "+phase+" PASS checks="+x.checked);
    }
}
