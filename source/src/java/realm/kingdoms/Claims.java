package realm.kingdoms;

import java.util.*;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** First state before a player edit, indexed by column. Never stores container
 * contents. A reversible edit only reserves the interval it actually changed. */
final class Claims {
    private final Ledger owner;
    // A missing optional registry entry is opaque, never air. Preserve its
    // entire exact state so reinstalling the mod can resume normal checks.
    private record Original(BlockState state,CompoundTag absent){
        CompoundTag save(){return state==null?absent.copy():NbtUtils.writeBlockState(state);}
        static Original read(CompoundTag tag){
            BookIO.require(tag,Tag.TAG_STRING,"Name");
            var name=tag.getString("Name");
            var key=net.minecraft.resources.ResourceLocation.tryParse(name);
            if(key==null||!key.toString().equals(name)||key.getPath().isEmpty())
                throw new IllegalStateException("Invalid protected block name");
            var blocks=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
            if(!key.getNamespace().equals("minecraft")&&!key.getNamespace().equals(Kingdoms.ID)&&
                !net.minecraftforge.fml.ModList.get().isLoaded(key.getNamespace())&&
                (!blocks.containsKey(key)||blocks.get(key)==Blocks.AIR)){
                if(tag.contains("Properties")){
                    BookIO.require(tag,Tag.TAG_COMPOUND,"Properties");
                    var props=tag.getCompound("Properties");
                    if(props.isEmpty())throw new IllegalStateException("Empty protected block properties");
                    for(var prop:props.getAllKeys()){
                        BookIO.require(props,Tag.TAG_STRING,prop);
                        if(prop.isEmpty()||props.getString(prop).isEmpty())throw new IllegalStateException("Invalid protected property");
                    }
                }
                if(tag.size()!=(tag.contains("Properties")?2:1))throw new IllegalStateException("Invalid protected state");
                return new Original(null,tag.copy());
            }
            var state=NbtUtils.readBlockState(blocks.asLookup(),tag);
            if(!NbtUtils.writeBlockState(state).equals(tag))throw new IllegalStateException("Unrecognized protected state");
            return new Original(state,null);
        }
    }
    private final Map<Long,Map<Integer,Original>> columns=new HashMap<>();
    private final Map<Integer,Integer> tiles=new HashMap<>();
    // The normal table keeps its original bound. Additional edits in the
    // same 16^3 section share one bit per cell for each original state.
    // Limit payload to 1 MiB plus maps, and at most 16 tests per lookup.
    static final int LIMIT=65536, GROUPS=2048, PER_SECTION=16;
    private final Map<Long,Map<Original,BitSet>> packed=new HashMap<>();
    private int groups;
    // If the original state cannot be retained, guard just that column.
    // Old full-tile flags have no finer evidence and remain authoritative.
    private final Map<Integer,BitSet> unknown=new HashMap<>();
    // One queued ID per ordinary edit. Overflow cells share a work mask
    // per existing section, bounded by the same spatial groups as the data.
    private final LongLinkedOpenHashSet pending=new LongLinkedOpenHashSet();
    private final Long2ObjectLinkedOpenHashMap<BitSet> queued=new Long2ObjectLinkedOpenHashMap<>();
    private final BitSet full=new BitSet();
    private int size;
    private long retryAt;
    Claims(Ledger owner){this.owner=owner;}
    private static long column(BlockPos p){return BlockPos.asLong(p.getX(),0,p.getZ());}
    private static int tile(BlockPos p){return Survey.tile(p.getX(),p.getZ());}
    private static int local(BlockPos p){return (p.getX()&63)|((p.getZ()&63)<<6);}
    private static long section(BlockPos p){return BlockPos.asLong(p.getX()&~15,p.getY()&~15,p.getZ()&~15);}
    private static int offset(BlockPos p){return (p.getX()&15)|((p.getZ()&15)<<4)|((p.getY()&15)<<8);}
    boolean full(int tile){return tile<0||full.get(tile);}
    boolean any(int tile){return full(tile)||unknown.containsKey(tile)||tiles.containsKey(tile);}
    boolean uncertain(BlockPos p){
        int key=tile(p);var columns=unknown.get(key);
        return full(key)||columns!=null&&columns.get(local(p));
    }
    private Original original(BlockPos p){
        var col=columns.get(column(p));
        var saved=col==null?null:col.get(p.getY());
        if(saved!=null||groups==0)return saved;
        var page=packed.get(section(p));
        if(page!=null)for(var item:page.entrySet())if(item.getValue().get(offset(p)))return item.getKey();
        return null;
    }
    private void add(BlockPos p,Original old){
        columns.computeIfAbsent(column(p),k->new HashMap<>()).put(p.getY(),old);
        tiles.merge(tile(p),1,Integer::sum);size++;
    }
    private boolean pack(BlockPos p,Original old){
        long id=section(p);
        var page=packed.get(id);
        BitSet used=page==null?null:page.get(old);
        if(used==null){
            if(groups==GROUPS||page!=null&&page.size()==PER_SECTION)return false;
            used=new BitSet();
            packed.computeIfAbsent(id,k->new HashMap<>()).put(old,used);groups++;
        }
        used.set(offset(p));tiles.merge(tile(p),1,Integer::sum);
        return true;
    }
    void note(BlockPos p,BlockState old,boolean breaking){
        int key=tile(p);
        if(key<0||p.getY()<32||p.getY()>319||!owner.sim.continent&&key>=LandGrid.TILES||uncertain(p))return;
        boolean known=original(p)!=null;
        if(!known&&breaking&&!Masonry.filler(old))return;
        if(!known){
            var entry=new Original(old,null);
            if(size<LIMIT)add(p,entry);
            else if(!pack(p,entry)){
                unknown.computeIfAbsent(key,k->new BitSet()).set(local(p));
                owner.setDirty();return;
            }
        }
        // A second event can be a removal. Check it ahead of the backlog
        // once Forge has committed the actual block state.
        var col=columns.get(column(p));
        if(col!=null&&col.containsKey(p.getY())){
            if(known)pending.addAndMoveToFirst(p.asLong());else pending.add(p.asLong());
        }else{
            long id=section(p);var bits=known?queued.getAndMoveToFirst(id):queued.get(id);
            if(bits==null){bits=new BitSet();queued.put(id,bits);}
            bits.set(offset(p));
        }
        retryAt=0;
        owner.setDirty();
    }
    private static boolean back(Original original,BlockState now){
        var old=original.state;
        if(old==null||now.hasBlockEntity())return false;
        return old==now||now.isAir()&&(old.isAir()||old.is(Blocks.SNOW)||old.is(Blocks.GRASS)||old.is(Blocks.FERN)||old.is(Blocks.TALL_GRASS));
    }
    private void release(BlockPos p,Original old){
        var col=columns.get(column(p));
        if(col!=null&&col.remove(p.getY())!=null){
            size--;if(col.isEmpty())columns.remove(column(p));
        }else{
            long key=section(p);var page=packed.get(key);
            var bits=page.get(old);bits.clear(offset(p));
            var todo=queued.get(key);
            if(todo!=null){todo.clear(offset(p));if(todo.isEmpty())queued.remove(key);}
            if(bits.isEmpty()){page.remove(old);groups--;}
            if(page.isEmpty())packed.remove(key);
        }
        tiles.computeIfPresent(tile(p),(k,n)->n<=1?null:n-1);
        pending.remove(p.asLong());owner.setDirty();
    }
    private void verify(ServerLevel w,BlockPos p){
        var old=original(p);
        if(old!=null&&back(old,w.getBlockState(p)))release(p,old);
    }
    void finish(ServerLevel w){
        if(pending.isEmpty()&&queued.isEmpty()||w.getGameTime()<retryAt)return;
        // At most 256 checks. Reserve time for both queues even if one
        // consists entirely of unloaded chunks. A miss never forces a load.
        int count=Math.min(pending.size(),queued.isEmpty()?256:128);
        boolean observed=false;
        for(int n=0;n<count;n++){
            long id=pending.removeFirstLong();var p=BlockPos.of(id);
            if(!Watch.loaded(w,p,0)){pending.add(id);continue;}
            observed=true;verify(w,p);
        }
        int budget=256-count;
        for(int n=queued.size();n>0&&budget>0;n--){
            long id=queued.firstLongKey();var bits=queued.removeFirst();var base=BlockPos.of(id);
            if(Watch.loaded(w,base,0)){
                observed=true;
                for(int bit=bits.nextSetBit(0);bit>=0&&budget>0;bit=bits.nextSetBit(bit+1)){
                    bits.clear(bit);budget--;
                    verify(w,base.offset(bit&15,bit>>8,(bit>>4)&15));
                }
            }else budget--;
            if(!bits.isEmpty())queued.put(id,bits);
        }
        if(!observed)retryAt=w.getGameTime()+20;
    }
    BlockPos obstruction(ServerLevel w,BlockPos p,int lower,int upper){
        if(uncertain(p))return p;
        if(!tiles.containsKey(tile(p)))return null;
        for(int y=lower;y<=upper;y++){
            var at=p.atY(y);var old=original(at);if(old==null)continue;
            if(!Watch.loaded(w,p,0)||!back(old,w.getBlockState(at)))return at;
            release(at,old);
        }
        return null;
    }
    boolean obstructs(ServerLevel w,BlockPos p,int lower,int upper){
        return obstruction(w,p,lower,upper)!=null;
    }
    boolean at(ServerLevel w,BlockPos p){return obstructs(w,p,p.getY(),p.getY());}
    // Chunk callbacks must not query the level or clear a pending player edit.
    boolean protectedAt(BlockPos p){return uncertain(p)||original(p)!=null;}
    private static int stateId(Original state,Map<Original,Integer> ids,ListTag palette){
        return ids.computeIfAbsent(state,b->{palette.add(b.save());return palette.size()-1;});
    }
    void save(CompoundTag root){
        var palette=new ListTag();var ids=new HashMap<Original,Integer>();
        long[] coordinates=new long[size];int[] states=new int[size];int index=0;
        for(var c:columns.entrySet()){
            BlockPos xz=BlockPos.of(c.getKey());
            for(var e:c.getValue().entrySet()){
                coordinates[index]=xz.atY(e.getKey()).asLong();
                states[index++]=stateId(e.getValue(),ids,palette);
            }
        }
        var pages=new ListTag();var holds=new ListTag();
        for(var page:packed.entrySet())for(var item:page.getValue().entrySet()){
            var entry=new CompoundTag();entry.putLong("Section",page.getKey());
            entry.putInt("State",stateId(item.getKey(),ids,palette));
            entry.putLongArray("Cells",item.getValue().toLongArray());pages.add(entry);
        }
        for(var tile:unknown.entrySet()){
            var entry=new CompoundTag();entry.putInt("Tile",tile.getKey());
            entry.putLongArray("Columns",tile.getValue().toLongArray());holds.add(entry);
        }
        root.put("EditsPalette",palette);root.putLongArray("EditsXYZ",coordinates);
        root.putIntArray("EditsState",states);root.putLongArray("EditsFull",full.toLongArray());
        root.put("EditsPacked",pages);root.put("EditsUnknown",holds);
        root.putLongArray("EditsPending",pending.toLongArray());
    }
    private static BitSet mask(CompoundTag entry,String field){
        BookIO.require(entry,Tag.TAG_LONG_ARRAY,field);
        var bits=BitSet.valueOf(entry.getLongArray(field));
        if(bits.isEmpty()||bits.length()>4096)throw new IllegalStateException("Invalid "+field);
        return bits;
    }
    private boolean permitted(BlockPos p){
        int id=tile(p);
        return id>=0&&(owner.sim.continent||id<LandGrid.TILES)&&p.getY()>=32&&p.getY()<=319;
    }
    private void readPacked(CompoundTag root,List<Original> values){
        var pages=BookIO.list(root,"EditsPacked",Tag.TAG_COMPOUND);
        var holds=BookIO.list(root,"EditsUnknown",Tag.TAG_COMPOUND);
        if(pages.size()>GROUPS||holds.size()>128*128)throw new IllegalStateException("Invalid edit capacity");
        for(int i=0;i<pages.size();i++){
            var entry=pages.getCompound(i);
            BookIO.require(entry,Tag.TAG_LONG,"Section");BookIO.require(entry,Tag.TAG_INT,"State");
            var p=BlockPos.of(entry.getLong("Section"));int id=entry.getInt("State");
            if(offset(p)!=0||p.getY()<32||!permitted(p)||id<0||id>=values.size())
                throw new IllegalStateException("Invalid edit section");
            var bits=mask(entry,"Cells");
            var page=packed.computeIfAbsent(section(p),k->new HashMap<>());
            if(page.size()>=PER_SECTION||page.containsKey(values.get(id))||page.values().stream().anyMatch(bits::intersects))
                throw new IllegalStateException("Overlapping protected edits");
            page.put(values.get(id),bits);groups++;
            queued.computeIfAbsent(section(p),k->new BitSet()).or(bits);
            tiles.merge(tile(p),bits.cardinality(),Integer::sum);
        }
        for(int i=0;i<holds.size();i++){
            var entry=holds.getCompound(i);BookIO.require(entry,Tag.TAG_INT,"Tile");
            int key=entry.getInt("Tile");
            if(!LandGrid.valid(key)||!owner.sim.continent&&key>=LandGrid.TILES||unknown.put(key,mask(entry,"Columns"))!=null)
                throw new IllegalStateException("Invalid protected columns");
        }
    }
    void read(CompoundTag root,boolean extended){
        if(extended)BookIO.require(root,Tag.TAG_LONG_ARRAY,"EditsPending");
        else if(root.contains("EditsPacked")||root.contains("EditsUnknown")||root.contains("EditsPending"))
            throw new IllegalStateException("Unexpected protection data on legacy ledger");
        // Pre-1.2.1 had no fine-grained section. A partial section must never
        // silently discard the player's protected columns.
        if(!extended&&!root.contains("EditsPalette")&&!root.contains("EditsXYZ")&&!root.contains("EditsState")&&!root.contains("EditsFull"))return;
        BookIO.require(root,Tag.TAG_LONG_ARRAY,"EditsXYZ","EditsFull");
        BookIO.require(root,Tag.TAG_INT_ARRAY,"EditsState");
        var palette=BookIO.list(root,"EditsPalette",Tag.TAG_COMPOUND);
        var coordinates=root.getLongArray("EditsXYZ");var states=root.getIntArray("EditsState");
        full.or(BitSet.valueOf(root.getLongArray("EditsFull")));
        if(full.length()>128*128||coordinates.length>LIMIT||coordinates.length!=states.length)throw new IllegalStateException("Invalid protected edits");
        var values=new ArrayList<Original>();
        for(int i=0;i<palette.size();i++)values.add(Original.read(palette.getCompound(i)));
        if(extended)readPacked(root,values);
        for(int i=0;i<states.length;i++){
            BlockPos pos=BlockPos.of(coordinates[i]);
            if(states[i]<0||states[i]>=values.size()||!permitted(pos))
                throw new IllegalStateException("Invalid protected coordinate");
            if(original(pos)!=null)throw new IllegalStateException("Duplicate protected coordinate");
            add(pos,values.get(states[i]));
        }
        if(extended){
            long[] changed=root.getLongArray("EditsPending");
            if(changed.length>LIMIT)throw new IllegalStateException("Change backlog too long");
            for(long pos:changed)if(original(BlockPos.of(pos))==null||!pending.add(pos))
                throw new IllegalStateException("Invalid edit pending verification");
        }
        // CP8 could drop any ID from a full backlog, even leaving an empty
        // queue after draining it. Rebuild once from the authoritative records.
        // Only a verified restoration may remove an edit.
        pending.clear();
        for(long pos:coordinates)pending.add(pos);
    }
}
