package realm.kingdoms;

import com.google.gson.Gson;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** The old census and expansion ledger are left intact. No world tickets. */
final class CourtBook extends SavedData {
    private static final Gson JSON=new Gson();
    Justice law=new Justice();
    UUID ruler;
    final Set<UUID> welcome=new HashSet<>();
    final long[] lost=new long[Justice.FLAGS];
    final int[] missing=new int[Justice.FLAGS];
    String bulletin="";
    long bulletinAt;
    static CourtBook get(ServerLevel w){
        return w.getDataStorage().computeIfAbsent(CourtBook::load,CourtBook::new,"dragonkingdoms_justice");
    }
    static CourtBook load(CompoundTag tag){
        var file=new CourtBook();
        file.law=decode(tag.getByteArray("Cases"));
        if(tag.hasUUID("Ruler"))file.ruler=tag.getUUID("Ruler");
        for(var token:tag.getList("Welcome",net.minecraft.nbt.Tag.TAG_INT_ARRAY))file.welcome.add(net.minecraft.nbt.NbtUtils.loadUUID(token));
        long[] times=tag.getLongArray("Lost");
        int[] counts=tag.getIntArray("Missing");
        System.arraycopy(times,0,file.lost,0,Math.min(file.lost.length,times.length));
        System.arraycopy(counts,0,file.missing,0,Math.min(file.missing.length,counts.length));
        file.bulletin=tag.getString("News");file.bulletinAt=tag.getLong("NewsAt");
        return file;
    }
    static byte[] encode(Justice law){return JSON.toJson(law).getBytes(StandardCharsets.UTF_8);}
    static Justice decode(byte[] payload){
        var law=JSON.fromJson(new String(payload,StandardCharsets.UTF_8),Justice.class);
        if(law==null)throw new IllegalStateException("Unreadable court register");
        law.validate();return law;
    }
    @Override public CompoundTag save(CompoundTag tag){
        tag.putByteArray("Cases",encode(law));
        if(ruler!=null)tag.putUUID("Ruler",ruler);
        var ids=new net.minecraft.nbt.ListTag();
        welcome.forEach(id->ids.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
        tag.put("Welcome",ids);
        tag.putLongArray("Lost",lost);tag.putIntArray("Missing",missing);
        tag.putString("News",bulletin);tag.putLong("NewsAt",bulletinAt);
        return tag;
    }
    void missing(int h,long now){
        if(!Justice.realm(h))return;
        if(missing[h]++==0)lost[h]=now+1800;
        setDirty();
    }
    void review(long now){
        for(int h=0;h<lost.length;h++)if(missing[h]>0&&now>=lost[h]){
            bulletin=Crown.of(h).badge()+"有 "+missing[h]+" 人失联，未查明缘由。";
            bulletinAt=now;missing[h]=0;lost[h]=0;setDirty();
        }
    }
}
