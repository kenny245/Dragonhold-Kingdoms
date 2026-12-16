package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
            (counter.services()&Counters.service(service))!=0,"actual duty at "+pos+" "+counter);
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

    void run(String phase)throws Exception{
        var player=x.host;
        if(phase.equals("worldGrain")){
            select(3,"market");
            player.getInventory().clearContent();
            player.getInventory().items.set(0,new ItemStack(Mint.SILVER.get()));
            x.verify(coins()==100&&wheat()==0,"one silver");
            act("buy_wheat",10,BOUGHT);
            x.verify(wheat()==160&&coins()==20,"grain purchase");
            var v=open();x.verify(v.rows().get(row(v,"buy_wheat")).left()==0,"last lot");
            save();
        }else if(phase.equals("worldIron")){
            restore();
            x.verify(coins()==20&&wheat()==160&&market.book.sequence==1,"real wheat after restart");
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
