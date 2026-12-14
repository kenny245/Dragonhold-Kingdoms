package realm.kingdoms;

import com.google.gson.Gson;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Separate from the original village census, so the 1.0 identity and POI table never needs migration. */
final class Ledger extends SavedData {
    private static final Gson JSON=new Gson();
    final BitSet wild=new BitSet(512*512);
    final BitSet occupied=new BitSet(128*128);
    final Claims claims=new Claims(this);
    Expanse sim=new Expanse();
    static Ledger get(ServerLevel w){
        return w.getDataStorage().computeIfAbsent(Ledger::read,Ledger::new,"dragonkingdoms_frontier");
    }
    static Ledger read(CompoundTag n){
        var data=new Ledger();
        data.sim=JSON.fromJson(new String(n.getByteArray("History"),StandardCharsets.UTF_8),Expanse.class);
        data.sim.validate();
        data.wild.or(BitSet.valueOf(n.getLongArray("FirstGrowth")));
        data.occupied.or(BitSet.valueOf(n.getLongArray("Private")));
        data.claims.read(n);
        return data;
    }
    @Override public CompoundTag save(CompoundTag n){
        n.putByteArray("History",JSON.toJson(sim).getBytes(StandardCharsets.UTF_8));
        n.putLongArray("FirstGrowth",wild.toLongArray());
        n.putLongArray("Private",occupied.toLongArray());
        claims.save(n);
        return n;
    }
    static int chunk(int x,int z){return (x+256)+512*(z+256);}
    boolean reserved(int key){return occupied.get(key)||claims.any(key);}
    boolean newPlot(Expanse.Town t){
        if(occupied.get(t.tile()))return false;
        for(int i=-2;i<2;i++)for(int j=-2;j<2;j++)if(!wild.get(chunk((t.x>>4)+i,(t.z>>4)+j)))return false;
        return true;
    }
}
