package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Outworks.*;

/** Actual reserved plots in the selected terrain, across three processes.
 * A private chest blocks the first job. The second is allowed to proceed. */
final class YardChecks {
    private static BlockPos at(Yard y){return new BlockPos(y.x,y.y,y.z);}
    private static BlockPos block(Site s,CityPlan.Addition t){
        var p=t.at();return s.at(p.getX(),p.getY(),p.getZ());
    }
    private static void work(WorldChecks x,Yard y,int goal){
        for(int i=0;i<900&&y.cursor<goal;i++){
            x.f.yards.step(i*20L);
        }
        say("Yard "+y.house+"/"+y.number+" cursor="+y.cursor+"/"+y.total+" "+y.hold+" at "+
            y.blockedX+" "+y.blockedY+" "+y.blockedZ+" turn="+x.f.sim.turn+" seen="+y.seen+" paid="+y.paid+" done="+y.done);
    }
    private static void verifyPlan(WorldChecks x,Site city,Yard y){
        var items=CityPlan.of(city).additions.get(y.number-1);
        x.verify(y.open()&&y.cursor==items.size()&&y.hold==Hold.CLEAR,"finished once at "+at(y));
        for(var t:items){
            var p=block(city,t);
            var state=x.w.getBlockState(p);
            x.verify(state.is(t.state().getBlock()),"kept "+t+" at "+p+" vs "+state);
        }
        int when=y.done;
        x.f.yards.step(0);
        x.verify(when==y.done,"stable completion time");
    }
    private static ChestBlockEntity chest(WorldChecks x,BlockPos p){
        x.verify(x.w.getBlockEntity(p) instanceof ChestBlockEntity,"missing chest at "+p+" "+x.w.getBlockState(p));
        return (ChestBlockEntity)x.w.getBlockEntity(p);
    }
    static void explore(WorldChecks x,Site p,boolean again){
        var pt=CityPlan.of(p).points.stream().filter(a->a.kind().equals("loot")&&a.phase()==0).findFirst().orElseThrow();
        var pos=pt.block(p);
        CityChecks.load(x,pt.feet(p),1);
        var box=chest(x,pos);
        if(again){
            x.verify(box.getItem(0).is(Items.DIAMOND)&&box.getItem(0).getCount()==4,"same personal chest at "+pos);
            x.verify(!box.getPersistentData().contains("DragonholdDiscovery")&&!box.saveWithFullMetadata().contains("LootTable"),"no new rewards");
        }else{
            x.verify(box.getPersistentData().getString("DragonholdDiscovery").equals(pt.key(p)),"table owner "+pt.key(p));
            x.verify(box.saveWithFullMetadata().getString("LootTable").equals("dragonkingdoms:discovery/"+p.house()+"/"+pt.profile()),"actual loot table");
            box.unpackLootTable(x.host);
            int taken=0;
            for(int i=0;i<box.getContainerSize();i++)taken+=box.removeItem(i,64).getCount();
            box.unpackLootTable(x.host);
            x.verify(taken>0&&!box.saveWithFullMetadata().contains("LootTable")&&box.isEmpty(),"one opening and no reroll");
            x.w.removeBlock(pos,false);
            x.w.setBlock(pos,Blocks.CHEST.defaultBlockState(),Masonry.FLAGS);
            chest(x,pos).setItem(0,new ItemStack(Items.DIAMOND,4));
            chest(x,pos).setChanged();
        }
        say("LOOT-01 "+p.label()+" "+pt.key(p)+" "+pos.toShortString()+" private="+again);
    }
    static void run(WorldChecks x,String phase)throws Exception{
        int h=Character.digit(phase.charAt(phase.length()-1),10);
        var sim=x.f.sim;
        var p=x.watch.chart.sites.stream().filter(s->s.house()==h&&s.type()==0).findFirst().orElseThrow();
        var first=sim.outworks.get(h,1);
        var second=sim.outworks.get(h,2);
        x.verify(first!=null&&second!=null&&first.total>50&&second.total>50,"two distinct plots");
        var tasks=CityPlan.of(p).additions.get(0);
        var obstacle=block(p,tasks.get(tasks.size()/2));
        if(h==3){
            Set<BlockPos> intended=new HashSet<>();
            for(var t:tasks)intended.add(block(p,t));
            obstacle=tasks.stream().map(t->block(p,t)).filter(top->top.getY()>=first.y+3)
                .map(top->top.atY(first.y)).filter(spot->!intended.contains(spot)&&!intended.contains(spot.above()))
                .findFirst().orElseThrow();
            x.verify(!intended.contains(obstacle),"player storage only under a future roof");
        }
        say("Capital "+p+" industry="+at(first)+" service="+at(second)+" private="+obstacle);
        if(phase.startsWith("worldYardStart")){
            explore(x,p,false);
            CityChecks.load(x,at(first),2);
            x.verify(x.w.getBlockState(obstacle).isAir(),"vacant "+obstacle);
            x.verify(first.paid<0&&second.paid<0&&first.seen<0,"no funding before discovery");
            x.watch.book.discover(p);
            x.verify(sim.outworks.visit(h,sim.turn),"visit");
            x.verify(!sim.outworks.visit(h,sim.turn+1),"duplicate entry");
            Frontier.touched(x.w,obstacle,x.w.getBlockState(obstacle),false);
            x.w.setBlock(obstacle,Blocks.CHEST.defaultBlockState(),Masonry.FLAGS);
            var box=chest(x,obstacle);box.setItem(0,new ItemStack(Items.EMERALD,13));box.setChanged();
            x.f.ledger.claims.finish(x.w);
            x.host.moveTo(0,90,0,0,0);
            int chunks=x.w.getChunkSource().getLoadedChunksCount();
            x.settle(14);
            x.verify(x.w.getChunkSource().getLoadedChunksCount()==chunks,"no remote load");
            x.verify(first.ready(sim.turn)&&first.cursor==0&&second.paid<0,"paid but no remote building");
            var r=sim.realms[h];int wood=r.wood,stone=r.stone;
            sim.outworks.step(sim);sim.outworks.step(sim);
            x.verify(r.wood==wood&&r.stone==stone,"no double debit");
            x.host.moveTo(first.x+.5,first.y,first.z+.5,0,0);
            for(int i=1;i<200&&first.hold==Hold.CLEAR;i++)x.f.yards.step(i);
            x.verify(first.hold==Hold.OCCUPIED&&first.cursor==0&&first.blockedX==obstacle.getX()&&
                first.blockedY==obstacle.getY()&&first.blockedZ==obstacle.getZ(),"blocked before first write "+first.hold);
            x.verify(box.getItem(0).getCount()==13,"private chest untouched");
            x.settle(22);
            x.verify(second.ready(sim.turn)&&second.cursor==0,"other plot unblocked");
            CityChecks.load(x,at(second),2);work(x,second,1);
            x.verify(second.cursor>0&&second.cursor<second.total,"save in progress");
        }else if(phase.startsWith("worldYardResume")){
            x.verify(second.cursor>0&&!second.open()&&first.hold==Hold.OCCUPIED,"partial save loaded");
            CityChecks.load(x,at(second),2);work(x,second,second.total);
            verifyPlan(x,p,second);
            CityChecks.load(x,at(first),2);
            x.verify(chest(x,obstacle).getItem(0).getCount()==13&&x.f.ledger.claims.at(x.w,obstacle),"saved protection");
            var before=x.w.getBlockState(obstacle);
            Frontier.touched(x.w,obstacle,before,true);
            chest(x,obstacle).clearContent();x.w.removeBlock(obstacle,false);x.f.ledger.claims.finish(x.w);
            work(x,first,first.total);verifyPlan(x,p,first);
            x.verify(Chronicle.decode(Chronicle.view(sim)).outworks.finished(h,1),"published progress");
        }else if(phase.startsWith("worldYardBack")){
            for(var y:List.of(first,second)){
                CityChecks.load(x,at(y),2);verifyPlan(x,p,y);
            }
            explore(x,p,true);
            x.verify(!sim.outworks.visit(h,sim.turn),"completion stable");
            var stalls=new TownTrade(x);
            if(java.nio.file.Files.isRegularFile(stalls.inventory))stalls.restore();
            stalls.select(h,"market");
            x.host.getInventory().clearContent();
            x.verify((stalls.counter.services()&Commerce.WORKSHOP)!=0,"new stall at market");
            x.host.getInventory().items.set(0,new ItemStack(Mint.SILVER.get(),2));
            stalls.act("sample",1,TradeStatus.BOUGHT);
            stalls.select(h,"inn");
            x.verify((stalls.counter.services()&Commerce.EXCHANGE)!=0,"new inn exchange");
            stalls.act("split_silver",1,TradeStatus.EXCHANGED);
            stalls.save();
        }else throw new AssertionError(phase);
        var visible=Chronicle.decode(Chronicle.view(sim)).outworks;
        for(var y:List.of(first,second)){
            var published=visible.get(h,y.number);
            x.verify(published.cursor==y.cursor&&published.signature==0&&published.hold==y.hold,"published progress, hidden plan");
        }
        x.f.changed();
        say("SIM-03 "+phase+" PASS "+x.checked+" signatures="+first.signature+","+second.signature);
    }
}
