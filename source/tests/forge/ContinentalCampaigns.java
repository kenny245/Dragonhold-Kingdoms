package realm.kingdoms;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static realm.kingdoms.ForgeCheck.say;

/** Real continental plans, height probes and land reservations. The long run
 * advances the two strategic ledgers without visiting any of the towns. */
final class ContinentalCampaigns {
    private static void sample(WorldChecks x)throws java.io.IOException{
        var f=x.f;
        var tag=f.ledger.save(new CompoundTag());
        var archive=new java.io.ByteArrayOutputStream();
        net.minecraft.nbt.NbtIo.writeCompressed(tag,archive);
        var encoded=Chronicle.view(f.sim);
        var restored=Chronicle.decode(encoded);
        var market=Commerce.market(x.w);
        var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            var chart=market.chart(x.host).view();
            chart.write(wire);
            int bytes=wire.readableBytes();
            x.verify(encoded.length<140000&&restored.towns.size()==f.sim.towns.size()&&
                restored.outworks.plans.size()==f.sim.outworks.plans.size()&&restored.convoys.lanes.size()==7,"map capacity");
            x.verify(chart.equals(TradeView.read(wire))&&chart.routes().size()==7&&bytes<=TradeView.MAX_BYTES,"seven offers");
            say("UI-01 turn="+f.sim.turn+" towns="+f.sim.towns.size()+" history="+tag.getByteArray("History").length+
                " archive="+archive.size()+" pages="+tag.getList("FirstPages",10).size()+" atlas="+encoded.length+
                " work="+restored.outworks.plans.size()+" offers="+bytes+" marketFile="+java.nio.file.Files.size(market.book.file));
        }finally{wire.release();}
    }
    static void run(WorldChecks x)throws Exception{
        var f=x.f;
        x.verify(f!=null&&f.sim.continent&&f.geo.continent&&f.allowed(x.host),"new continental government");
        int loaded=x.w.getChunkSource().getLoadedChunksCount();
        sample(x);x.sample(100000);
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
            switch(f.sim.turn){
                case 100,1000,5000,10000,20000->sample(x);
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
