package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** First state before a player edit, indexed by column. Never stores container
 * contents. A reversible edit only reserves the interval it actually changed. */
final class Claims {
    private final Ledger owner;
    private final Map<Long,Map<Integer,BlockState>> columns=new HashMap<>();
    private final Map<Integer,Integer> tiles=new HashMap<>();
    private final LinkedHashSet<Long> pending=new LinkedHashSet<>();
    private final BitSet full=new BitSet();
    private int size;
    Claims(Ledger owner){this.owner=owner;}
    private static long column(BlockPos p){return BlockPos.asLong(p.getX(),0,p.getZ());}
    private static int tile(BlockPos p){return Survey.tile(p.getX(),p.getZ());}
    boolean full(int tile){return full.get(tile);}
    boolean any(int tile){return full(tile)||tiles.containsKey(tile);}
    private void add(BlockPos p,BlockState old){
        if(columns.computeIfAbsent(column(p),k->new HashMap<>()).putIfAbsent(p.getY(),old)==null){
            tiles.merge(tile(p),1,Integer::sum);size++;
        }
    }
    void note(BlockPos p,BlockState old,boolean breaking){
        int key=tile(p);
        if(key<0||key>=128*128||p.getY()<32||full(key))return;
        var col=columns.get(column(p));
        boolean known=col!=null&&col.containsKey(p.getY());
        // Removing an above-ground obstruction from an older save frees its space.
        // An actual excavation in solid terrain remains protected.
        if(!known&&breaking&&!Masonry.filler(old))return;
        if(!known&&size>=65536){full.set(key);owner.setDirty();return;}
        add(p,old);pending.add(p.asLong());owner.setDirty();
    }
    private static boolean back(BlockState old,BlockState now){
        if(now.hasBlockEntity())return false;
        return old==now||now.isAir()&&(old.isAir()||old.is(Blocks.SNOW)||old.is(Blocks.GRASS)||old.is(Blocks.FERN)||old.is(Blocks.TALL_GRASS));
    }
    private void release(BlockPos p,Map<Integer,BlockState> col){
        if(col.remove(p.getY())==null)return;
        size--;
        if(col.isEmpty())columns.remove(column(p));
        tiles.computeIfPresent(tile(p),(k,n)->n<=1?null:n-1);
        owner.setDirty();
    }
    void finish(ServerLevel w){
        int count=0;
        for(var it=pending.iterator();it.hasNext()&&count++<256;){
            BlockPos p=BlockPos.of(it.next());it.remove();
            var col=columns.get(column(p));if(col==null)continue;
            var old=col.get(p.getY());
            if(old!=null&&Watch.loaded(w,p,0)&&back(old,w.getBlockState(p)))release(p,col);
        }
    }
    boolean obstructs(ServerLevel w,BlockPos p,int lower,int upper){
        if(full(tile(p)))return true;
        var col=columns.get(column(p));
        if(col==null)return false;
        if(!Watch.loaded(w,p,0))return true;
        // Only query the exact proposed write corridor, not the rest of the parcel.
        for(int y=lower;y<=upper;y++){
            var old=col.get(y);if(old==null)continue;
            var at=p.atY(y);
            if(!back(old,w.getBlockState(at)))return true;
            release(at,col);
        }
        return false;
    }
    boolean at(ServerLevel w,BlockPos p){return obstructs(w,p,p.getY(),p.getY());}
    void save(CompoundTag root){
        var palette=new ListTag();var ids=new IdentityHashMap<BlockState,Integer>();
        long[] coordinates=new long[size];int[] states=new int[size];int index=0;
        for(var c:columns.entrySet()){
            BlockPos xz=BlockPos.of(c.getKey());
            for(var e:c.getValue().entrySet()){
                coordinates[index]=xz.atY(e.getKey()).asLong();
                states[index++]=ids.computeIfAbsent(e.getValue(),b->{palette.add(NbtUtils.writeBlockState(b));return palette.size()-1;});
            }
        }
        root.put("EditsPalette",palette);root.putLongArray("EditsXYZ",coordinates);
        root.putIntArray("EditsState",states);root.putLongArray("EditsFull",full.toLongArray());
    }
    void read(CompoundTag root){
        // Pre-1.2.1 had no fine-grained section. A partial section must never
        // silently discard the player's protected columns.
        if(!root.contains("EditsPalette")&&!root.contains("EditsXYZ")&&!root.contains("EditsState")&&!root.contains("EditsFull"))return;
        BookIO.require(root,Tag.TAG_LONG_ARRAY,"EditsXYZ","EditsFull");
        BookIO.require(root,Tag.TAG_INT_ARRAY,"EditsState");
        var palette=BookIO.list(root,"EditsPalette",Tag.TAG_COMPOUND);
        var coordinates=root.getLongArray("EditsXYZ");var states=root.getIntArray("EditsState");
        full.or(BitSet.valueOf(root.getLongArray("EditsFull")));
        if(full.length()>128*128||coordinates.length>65536||coordinates.length!=states.length)throw new IllegalStateException("Invalid protected edits");
        var values=new ArrayList<BlockState>();
        for(int i=0;i<palette.size();i++){
            var entry=palette.getCompound(i);
            BookIO.require(entry,Tag.TAG_STRING,"Name");
            values.add(NbtUtils.readBlockState(entry));
        }
        for(int i=0;i<states.length;i++){
            BlockPos pos=BlockPos.of(coordinates[i]);
            if(states[i]<0||states[i]>=values.size()||tile(pos)<0||tile(pos)>=128*128)
                throw new IllegalStateException("Invalid protected coordinate");
            add(pos,values.get(states[i]));
        }
        if(size!=states.length)throw new IllegalStateException("Duplicate protected coordinate");
    }
}
