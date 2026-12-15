package realm.kingdoms;

import java.nio.file.*;
import net.minecraft.nbt.NbtIo;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Decree.Action.*;

/** A real branch writes the world. Only the copy is opened by the new code. */
final class BranchWorld {
    private static String record(Expanse m,Expanse.Town t){
        var r=m.realms[0];var n=r.peers.find(t.lord);
        return m.turn+" "+m.charter+" "+r.launches+" "+r.grain+" "+r.wood+" "+r.stone+" "+r.treasury+
            " "+t.id+" "+t.x+" "+t.z+" "+t.lord+" "+n.identity()+" "+n.trust+" "+BookIO.JSON.toJson(n.memories);
    }
    static void run(WorldChecks test,String phase)throws Exception{
        var root=Path.of(System.getProperty("check.sandbox"));
        var before=root.resolve("branch.txt");var survey=root.resolve("observations.nbt");
        var f=test.f;var m=f.sim;
        boolean generated=test.w.getSeed()==42;
        if(phase.equals("worldBranchWrite")){
            test.verify(m.edition==(generated?7:12)&&m.turn==0,"expected source version");
            if(generated){
                test.sample(4800);
                test.verify(f.geo.scouting,"partly surveyed world");
                NbtIo.writeCompressed(f.ledger.terrain.save(),survey.toFile());
            }
            test.settle(16);
            f.toggle(test.host,true);test.settle(144);
            var t=m.towns.stream().filter(a->a.builder==0).findFirst().orElseThrow();
            test.verify(t.stage>0&&t.occupier==0,"protected town founded");
            if(generated){
                // The CP2 peerage has ownership and memory, but no appointment UI.
                t.lord=8;
            }else{
                f.order(test.host,Decree.request(m,t,APPOINT,8,0));
                f.order(test.host,Decree.request(m,t,AID,1,20));
                test.verify(t.accounts.supplying(),"CP8 royal relief in transit");
            }
            m.realms[0].peers.find(8).remember(m.turn,Peerage.Deed.KEPT,0);
            Files.writeString(before,record(m,t));f.changed();
            say("Branch writer edition="+m.edition+" "+record(m,t));
            return;
        }
        var t=m.fief(8);
        test.verify(m.edition==Expanse.EDITION&&t!=null&&t.occupier==0,"upgraded fief");
        if(phase.equals("worldBranchRead")){
            test.verify(Files.readString(before).equals(record(m,t)),"same Crown, coordinates, stores, identity and memory");
            if(generated){
                var q=f.ledger.terrain;
                test.verify(NbtIo.readCompressed(survey.toFile()).equals(q.save()),"exact survey and meeting point");
                int cursor=q.cursor;
                test.sample(80);
                test.verify(q.cursor>cursor,"continue unfinished survey");
                say("Restored cursor="+cursor+" advanced="+q.cursor);
                f.order(test.host,Decree.request(m,t,AID,1,20));
            }
            test.settle(1);
            test.verify(t.accounts.aid.remaining()==20&&t.accounts.aid.received==0,"not arrived a watch early");
        }else{
            if(phase.equals("worldBranchDeliver")){
                int count=t.relief;test.settle(1);
                test.verify(t.relief==count+1,"one delivery");
                Files.writeString(before,record(m,t));
            }else{
                test.verify(Files.readString(before).equals(record(m,t)),"same receipt and balance on disk");
                String balance=t.local.balance();
                t.accounts.step(m,t);
                test.verify(balance.equals(t.local.balance()),"no second credit");
            }
            test.verify(t.accounts.aid.received==20&&!t.accounts.supplying()&&m.turn==162,"full receipt");
        }
        say(phase+" seed="+test.w.getSeed()+" edition="+m.edition+" received="+t.accounts.aid.received+" "+record(m,t));
    }
}
