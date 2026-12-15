package realm.kingdoms;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static realm.kingdoms.ForgeCheck.say;

/** Real continental plans, height probes and land reservations. The long run
 * advances the two strategic ledgers without visiting any of the towns. */
final class ContinentalCampaigns {
    static void run(WorldChecks x){
        var f=x.f;
        x.verify(f!=null&&f.sim.continent&&f.geo.continent&&f.allowed(x.host),"new continental government");
        int loaded=x.w.getChunkSource().getLoadedChunksCount();
        x.sample(100000);
        x.verify(!f.geo.scouting&&!f.geo.cells.isEmpty(),"real survey completed");
        x.settle(16);
        x.verify(f.sim.towns.stream().map(t->t.builder).distinct().count()==7,"seven departures before signature");
        f.toggle(x.host,true);
        var data=Ledger.read(f.ledger.save(new CompoundTag()));
        int far=0,longest=0,reads=0;
        while(f.sim.turn<20000){
            f.sim.advance(f.geo,f.ledger::reserved,true);
            data.sim.advance(f.geo,data::reserved,true);
            for(var b:f.sim.wars)if(b.start==f.sim.turn){
                var t=f.sim.town(b.destination);
                int distance=Survey.dist(b.x,b.z,t.x,t.z);
                x.verify(distance<=Expanse.CONTINENT_REACH&&b.finish-b.start<=Expanse.DAY&&
                    b.defender!=0&&b.attacker!=0&&t.builder!=0&&f.sim.foes(b.defender,b.attacker),"eligible continental campaign");
                if(distance>1470)far++;
                longest=Math.max(longest,distance);
            }
            if(f.sim.turn%500==0){
                data=Ledger.read(data.save(new CompoundTag()));reads++;
                x.verify(BookIO.JSON.toJson(data.sim).equals(BookIO.JSON.toJson(f.sim)),"restart disagreement at "+f.sim.turn);
            }
        }
        var m=f.sim;
        say("Continental watches="+m.turn+" seed="+x.w.getSeed()+" towns="+m.towns.size()+
            " far="+far+" maximum="+longest+" fought="+m.fought+" flags="+m.taken+
            " deserted="+m.deserted+" rebuilt="+m.recovered+" withdrawn="+m.withdrawn+
            " reads="+reads+" view="+Chronicle.view(m).length+" loaded="+loaded+" -> "+x.w.getChunkSource().getLoadedChunksCount());
        x.verify(loaded==x.w.getChunkSource().getLoadedChunksCount(),"no remote chunk loads");
        x.verify(m.towns.size()==32&&m.towns.stream().noneMatch(t->t.builder==0&&t.occupier>0),"Orange charters protected");
        x.verify(far>0&&m.taken>0&&m.recovered>0,"representative seeds have real campaigns, reflags and revivals");
    }
}
