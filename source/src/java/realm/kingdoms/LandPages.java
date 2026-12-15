package realm.kingdoms;

import java.util.*;
import net.minecraft.nbt.*;
import static realm.kingdoms.LandGrid.*;

/** Untouched outer pages consume no space. A missing bit never grants permission. */
final class LandPages {
    private final Map<Integer,BitSet> fresh=new TreeMap<>();
    void record(BitSet centre,int key){
        if(key<0)return;
        if(key<CHUNKS)centre.set(key);
        else fresh.computeIfAbsent((key-CHUNKS)>>14,k->new BitSet()).set(key&16383);
    }
    boolean known(BitSet centre,int cx,int cz){
        int key=chunk(cx,cz);
        if(key<CHUNKS)return key>=0&&centre.get(key);
        var page=fresh.get((key-CHUNKS)>>14);
        return page!=null&&page.get(key&16383);
    }
    void save(CompoundTag root){
        var pages=new ListTag();
        for(var p:fresh.entrySet()){
            var e=new CompoundTag();
            e.putInt("At",p.getKey());
            e.putLongArray("Chunks",p.getValue().toLongArray());
            pages.add(e);
        }
        root.put("FirstPages",pages);
    }
    void read(CompoundTag root){
        var pages=BookIO.list(root,"FirstPages",Tag.TAG_COMPOUND);
        if(pages.size()>PAGES)throw new IllegalStateException("Too many land pages");
        for(int i=0;i<pages.size();i++){
            var e=pages.getCompound(i);
            BookIO.require(e,Tag.TAG_INT,"At");
            BookIO.require(e,Tag.TAG_LONG_ARRAY,"Chunks");
            int page=e.getInt("At");
            var bits=BitSet.valueOf(e.getLongArray("Chunks"));
            if(page<0||page>=PAGES||!valid(TILES+(page<<10))||bits.length()>16384||fresh.put(page,bits)!=null)
                throw new IllegalStateException("Invalid first-growth page "+page);
        }
    }
}
