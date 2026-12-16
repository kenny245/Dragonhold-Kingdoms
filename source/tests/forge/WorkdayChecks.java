package realm.kingdoms;

import net.minecraft.core.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import static realm.kingdoms.ForgeCheck.say;

/** Follow an existing villager across an ordinary night and shift. Advance
 * the clock and tick the real brain, without setting targets or moving it. */
final class WorkdayChecks {
    private static int follow(WorldChecks x,Site site,Villager v,BlockPos target,boolean sleep) {
        var w=x.w;
        w.setDayTime(sleep?15000:27000);w.updateSkyBrightness();
        int step=0;
        while(step<1200){
            x.clock(1);w.setDayTime(w.getDayTime()+1);
            if(step++%20==0)Counters.duty(x.watch,site);
            w.tickNonPassenger(v);
            if(sleep?v.getSleepingPos().filter(target::equals).isPresent():
                    !v.isSleeping()&&target.distToCenterSqr(v.position())<=2.5*2.5)return step;
        }
        throw new AssertionError(site.label()+" "+(sleep?"bed":"work")+" unreachable "+target+
            " from "+v.position()+" speed="+v.getSpeed()+" pathDone="+v.getNavigation().isDone()+
            " brain="+v.getBrain().getActiveActivities()+" sleeping="+v.getSleepingPos());
    }
    static void run(WorldChecks x,String phase)throws Exception{
        int h=Character.digit(phase.charAt(phase.length()-1),10);
        var site=x.watch.chart.sites.stream().filter(s->s.house()==h&&s.type()==0).findFirst().orElseThrow();
        var t=new TownTrade(x);
        if(java.nio.file.Files.isRegularFile(t.inventory))t.restore();
        t.select(h,"market");
        var v=(Villager)t.counter.merchant();
        var home=v.getBrain().getMemory(MemoryModuleType.HOME).orElseThrow().pos();
        var desk=v.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElseThrow().pos();
        CityChecks.restore(x,home,null);CityChecks.restore(x,desk,null);
        var id=v.getUUID();
        say("BLD-02 "+site.label()+" trader="+id+" initial="+v.blockPosition()+" bed="+home+" workplace="+desk);
        int night=follow(x,site,v,home,true);
        var resting=t.market.open(x.host,t.pos,Counters.find(x.host,t.pos)).status();
        x.verify(resting==TradeStatus.RESTING||resting==TradeStatus.CLOSED,"cannot buy from a sleeping trader");
        int morning=follow(x,site,v,desk,false);
        x.verify(v.isAlive()&&x.w.getEntity(id)==v,"original resident returned to work");
        x.verify(t.market.open(x.host,t.pos,Counters.find(x.host,t.pos)).status()==TradeStatus.OK,"counter reopened");
        say("BLD-02 "+phase+" PASS trader="+id+" sleepTicks="+night+" workTicks="+morning+" at="+v.blockPosition());
    }
}
