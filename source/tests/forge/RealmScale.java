package realm.kingdoms;

import java.nio.file.Files;
import net.minecraft.nbt.NbtIo;
import static realm.kingdoms.ForgeCheck.say;

/** Deliberately restricted to the public 1.2.2 API for like-for-like disk measurements. */
final class RealmScale {
    static void run(Scenario a)throws Exception{
        var geo=OldWorld.geo();
        var ledger=Ledger.get(a.w);var m=ledger.sim;
        m.permit(true);m.send(geo,m.realms[0],key->false);
        var file=BookIO.directory(a.w).resolve(Ledger.KEY+".dat");
        int chunks=a.w.getChunkSource().getLoadedChunksCount();
        for(int n=0;n<=20000;n++){
            if(n>0)m.advance(geo,k->false,true);
            if(n!=0&&n!=100&&n!=1000&&n!=5000&&n!=10000&&n!=20000)continue;
            ledger.setDirty();a.w.getDataStorage().save();
            var payload=NbtIo.readCompressed(file.toFile()).getCompound("data");
            var loaded=Ledger.read(payload);
            a.ok(BookIO.JSON.toJson(m).equals(BookIO.JSON.toJson(loaded.sim)),"same ledger on disk "+n);
            var bytes=Chronicle.view(m);
            a.ok(bytes.length<140000&&Chronicle.decode(bytes).towns.size()==m.towns.size(),"report budget "+n);
            say("SCALE watch="+n+" towns="+m.towns.size()+" history="+payload.getByteArray("History").length+
                " disk="+Files.size(file)+" view="+bytes.length);
        }
        a.ok(chunks==a.w.getChunkSource().getLoadedChunksCount(),"no extra terrain on distant watches");
        say("SCALE 20000 remote watches, no hidden terrain tickets; chunks="+chunks);
    }
}
