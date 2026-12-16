package realm.kingdoms;

import static realm.kingdoms.BookIO.JSON;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** The old census and expansion ledger are left intact. No world tickets. */
final class CourtBook extends SavedData {
    static final String KEY="dragonkingdoms_justice";
    Justice law=new Justice();
    UUID ruler;
    final Set<UUID> welcome=new HashSet<>();
    final long[] lost=new long[Justice.FLAGS];
    final int[] missing=new int[Justice.FLAGS];
    String bulletin="";
    long bulletinAt;
    static CourtBook get(ServerLevel w){
        return BookIO.open(w,KEY,CourtBook::load,CourtBook::new);
    }
    static CourtBook load(CompoundTag tag){
        var file=new CourtBook();
        BookIO.require(tag,Tag.TAG_BYTE_ARRAY,"Cases");
        BookIO.require(tag,Tag.TAG_LONG_ARRAY,"Lost");
        BookIO.require(tag,Tag.TAG_INT_ARRAY,"Missing");
        BookIO.require(tag,Tag.TAG_STRING,"News");
        BookIO.require(tag,Tag.TAG_LONG,"NewsAt");
        if(tag.contains("Ruler")&&!tag.hasUUID("Ruler"))throw new IllegalStateException("Invalid ruler");
        file.law=decode(tag.getByteArray("Cases"));
        if(tag.hasUUID("Ruler"))file.ruler=tag.getUUID("Ruler");
        for(var token:BookIO.list(tag,"Welcome",Tag.TAG_INT_ARRAY))file.welcome.add(net.minecraft.nbt.NbtUtils.loadUUID(token));
        long[] times=tag.getLongArray("Lost");
        int[] counts=tag.getIntArray("Missing");
        if(times.length!=file.lost.length||counts.length!=file.missing.length)
            throw new IllegalStateException("Unknown missing-person register");
        System.arraycopy(times,0,file.lost,0,times.length);
        System.arraycopy(counts,0,file.missing,0,counts.length);
        file.bulletin=tag.getString("News");file.bulletinAt=tag.getLong("NewsAt");
        return file;
    }
    static byte[] encode(Justice law){return JSON.toJson(law).getBytes(StandardCharsets.UTF_8);}
    static Justice decode(byte[] payload){
        var raw=BookIO.json(payload,1,Justice.EDITION,"sequence","people","runners","letters");
        for(var account:raw.getAsJsonObject("people").entrySet()){
            var houses=BookIO.object(account.getValue(),"houses").getAsJsonObject("houses");
            for(var row:houses.entrySet()){
                var file=BookIO.object(row.getValue(),"loyalty","revolt","debt","loss","last","paidAt","serial","seals","history","helped");
                for(var seal:file.getAsJsonObject("seals").entrySet())
                    BookIO.object(seal.getValue(),"points","since","writ","hot");
            }
        }
        for(var r:raw.getAsJsonArray("runners"))BookIO.object(r,"id","offender","at","house","gate","hits","eyes");
        for(var d:raw.getAsJsonArray("letters"))BookIO.object(d,"player","house","key","seal","due");
        if(raw.get("edition").getAsInt()>=2){
            for(var r:raw.getAsJsonArray("runners"))BookIO.object(r,"monarch","defending");
            for(var d:raw.getAsJsonArray("letters"))BookIO.object(d,"monarch","defending");
        }
        var law=JSON.fromJson(raw,Justice.class);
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
