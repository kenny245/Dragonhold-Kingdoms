package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import static realm.kingdoms.ForgeCheck.say;

final class RouteChecks {
    static void run(WorldChecks x,String mode)throws Exception{
        var f=x.f;
        var m=f.sim;
        var lanes=m.convoys;
        var lane=lanes.route(3);
        x.verify(lanes.lanes.size()==7&&lane!=null&&lane.relay&&lane.to==7,"capital to capital");
        var gate=x.watch.chart.sites.stream().filter(p->p.key()==9).findFirst().orElseThrow().waypoint();
        long id;
        if(mode.equals("worldRoute")){
            x.settle(6);
            x.verify(lane.moving()&&lane.sent==6&&lane.departures==1,"dispatched once");
            CityChecks.load(x,gate,2);
            String before=BookIO.JSON.toJson(m.realms);
            id=lane.id();
            UUID body=new UUID(0x6361726176616E31L,id);
            int beforeMove=x.w.getChunkSource().getLoadedChunksCount();
            // A player movement into a cold chunk requests it by itself. Move
            // just this player out and back once, without calling any courier code.
            x.host.moveTo(gate.getX()+184.5,gate.getY(),gate.getZ()+.5,0,0);
            int away=x.w.getChunkSource().getLoadedChunksCount();
            x.host.moveTo(gate.getX()+6.5,gate.getY(),gate.getZ()+.5,0,0);
            int loading=x.w.getChunkSource().getLoadedChunksCount();
            say("Host movement control "+beforeMove+" -> "+away+" -> "+loading);
            x.awaitEntity("gate ticket",()->x.w.isPositionEntityTicking(gate));
            int initial=x.w.getChunkSource().getLoadedChunksCount();
            say("Gate ticket "+loading+" to active "+initial);
            for(int i=0;i<50;i++){
                x.host.moveTo(gate.getX()+6.5,gate.getY(),gate.getZ()+.5,0,0);
                x.verify(x.w.getChunkSource().getLoadedChunksCount()==initial,"before courier "+i);
                f.workers.mail(lane);
                x.verify(x.w.getChunkSource().getLoadedChunksCount()==initial,"courier requested a chunk at "+i);
                x.verify(x.w.getEntity(body)!=null,"on-site courier present on "+i);
                var u=(Pioneer)x.w.getEntity(body);
                x.verify(u!=null&&u.carriage==id&&u.getHealth()==(i==0?20:12),"same live courier");
                if(i==0)u.setHealth(12);
                f.workers.remember();
                f.workers.mail(lane);
                x.host.moveTo(gate.getX()+184.5,gate.getY(),gate.getZ()+.5,0,0);
                x.verify(x.w.getChunkSource().getLoadedChunksCount()==initial,"only player moved at "+i);
                f.workers.clear();
                x.verify(x.w.getChunkSource().getLoadedChunksCount()==initial,"removal at "+i);
                x.verify(u.isRemoved()&&lane.delivered==0&&lane.departures==1&&lane.health==12,"no false arrival");
            }
            x.verify(before.equals(BookIO.JSON.toJson(m.realms)),"no store side effect");
            x.verify(initial==x.w.getChunkSource().getLoadedChunksCount(),"no chunk requested through courier");
            var tag=f.ledger.save(new CompoundTag());
            var copy=Ledger.read(tag);
            x.verify(copy.sim.convoys.route(3).id()==id&&copy.sim.convoys.route(3).health==12,"same mission after read");
            say("SIM-02 50 windows, courier="+body+" saved 12 HP, turn "+m.turn+" due "+lane.due);
        }else if(mode.equals("worldRouteDue")){
            x.verify(lane.moving()&&lane.health==12&&lane.departures==1,"same travelling identity");
            int original=lane.due;
            x.settle(original-m.turn-1);
            x.verify(lane.delivered==0&&lane.moving(),"not a turn early");
            x.settle(1);
            x.verify(lane.delivered==1&&lane.received==original,"one receipt on time");
            say("SIM-01 due "+original+" distance "+lane.distance+" delivered "+lane.delivered);
        }else{
            x.verify(lane.delivered==1&&lane.received==m.turn,"exact receipt on disk");
            lanes.step(m);
            x.verify(lane.delivered==1,"same pulse");
            var count=x.w.getChunkSource().getLoadedChunksCount();
            var a=Ledger.read(f.ledger.save(new CompoundTag()));
            var b=Ledger.read(f.ledger.save(new CompoundTag()));
            for(int i=1;i<=20000;i++){
                a.sim.advance(f.geo,a::reserved,true);
                b.sim.advance(f.geo,b::reserved,true);
                if(i%137==0)b=Ledger.read(b.save(new CompoundTag()));
            }
            x.verify(BookIO.JSON.toJson(a.sim).equals(BookIO.JSON.toJson(b.sim)),"continuous and reloaded realms");
            x.verify(x.w.getChunkSource().getLoadedChunksCount()==count,"no tickets");
            say("SIM-01 20000 watches across 145 reloads, stable "+count+" chunks, report "+
                    Chronicle.view(b.sim).length+" bytes");
        }
        f.changed();
    }
}
