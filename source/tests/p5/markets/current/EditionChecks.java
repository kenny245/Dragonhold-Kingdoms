package realm.kingdoms;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.storage.DimensionDataStorage;
import static realm.kingdoms.ForgeCheck.ok;

/** Compare all financial and identity records, not just the version number. */
final class EditionChecks {
    private static JsonObject history(CompoundTag n){
        return JsonParser.parseString(new String(n.getByteArray("History"),StandardCharsets.UTF_8)).getAsJsonObject();
    }
    private static void equal(CompoundTag expected,Ledger value){
        var actual=value.save(new CompoundTag());
        var before=history(expected);var after=history(actual);
        ok(before.get("edition").getAsInt()==31&&after.get("edition").getAsInt()==32,"writer versions");
        var policy=after.getAsJsonObject("steward");
        ok(policy.get("goal").getAsInt()==0&&policy.get("rebuild").getAsJsonArray().isEmpty(),"no new authority");
        for(String newKey:List.of("goal","holdTurn","holdCooldown","holdWood","holdStone","holdParcel","rebuild"))
            policy.remove(newKey);
        after.addProperty("edition",31);
        ok(before.equals(after),"existing ledger fields changed");
        actual.putByteArray("History",expected.getByteArray("History"));
        ok(expected.equals(actual),"non-strategic NBT changed");
    }
    private static void damaged(Path dir,Ledger loaded)throws Exception{
        var broken=loaded.save(new CompoundTag());
        var bad=history(broken);bad.getAsJsonObject("steward").remove("goal");
        broken.putByteArray("History",bad.toString().getBytes(StandardCharsets.UTF_8));
        var target=Files.createTempDirectory(dir,"broken32-");
        var file=target.resolve(Ledger.KEY+".dat");
        var root=new CompoundTag();root.put("data",broken);root.putInt("DataVersion",3465);
        NbtIo.writeCompressed(root,file.toFile());
        var original=Files.readAllBytes(file);
        var storage=new DimensionDataStorage(target.toFile(),DataFixers.getDataFixer());
        Ledger result=BookIO.open(storage,target,Ledger.KEY,Ledger::read,Ledger::new);
        ok(result==null,"incomplete current record not adopted");
        storage.save();
        ok(Arrays.equals(original,Files.readAllBytes(file)),"refused ledger remains untouched");
    }
    static void verify(ServerLevel w,String phase)throws Exception{
        var dir=BookIO.directory(w);boolean again=phase.endsWith("again");
        var file=dir.resolve(Ledger.KEY+".dat");
        var bytes=Files.readAllBytes(file);
        var onDisk=Ledger.get(w);
        ok(onDisk!=null&&onDisk.oldDepots==0,"skip completed handover");
        if(!again){
            try(var copies=Files.list(dir.resolve("dragonkingdoms-recovery"))){
                var saved=copies.filter(x->x.toString().endsWith(".dat.original")).toList();
                ok(saved.size()==1&&Arrays.equals(bytes,Files.readAllBytes(saved.get(0))),"retain exact input");
            }
            damaged(dir,onDisk);
        }
        for(int i=0;i<5;i++){
            var expected=NbtIo.readCompressed(dir.resolve("edition31-"+i+".nbt").toFile());
            var trial=dir.resolve("updated-"+i+".nbt").toFile();
            var value=Ledger.read(again?NbtIo.readCompressed(trial):expected);
            ok(value.oldDepots==0,"migration gate");
            equal(expected,value);
            if(i==3&&!again){
                var constructor=Watch.class.getDeclaredConstructor(ServerLevel.class);
                constructor.setAccessible(true);
                var f=new Frontier(constructor.newInstance(w),w,value);
                ok(f.deposits.stopped()&&Files.notExists(dir.resolve("dragonkingdoms_depot.dat")),
                    "missing receipt log cannot authorize or initialise an empty depot");
            }
            NbtIo.writeCompressed(value.save(new CompoundTag()),trial);
            equal(expected,Ledger.read(NbtIo.readCompressed(trial)));
        }
        var shop=Commerce.market(w).book.stock.traders.get(ForgeCheck.KEEPER);
        ok(shop!=null&&shop.cash==157&&shop.count("bread")==13,"merchant untouched");
        onDisk.setDirty();w.getDataStorage().save();
        System.out.println("CHECK "+phase+" retained five edition-31 asset sets, identities, private deposits, orders and cash");
    }
}
