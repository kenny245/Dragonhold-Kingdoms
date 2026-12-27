package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.Warehouse.*;

/** Small, paid improvements to new market districts. Work groups are fixed
 * at authoring time. An edit, missing block or unloaded corner cancels the
 * entire attempt before any goods are consumed. */
final class MarketWorks {
    private MarketWorks(){}
    // Forge serialises each chunk separately from SavedData. Keep an identical
    // receipt on every changed chunk and in the ledger. The weak index owns
    // neither a chunk ticket nor a server reference. Loading never queries the level.
    private static final String RECEIPTS="dragonkingdoms:market_works";
    private static final Map<ChunkAccess,Tag> built=Collections.synchronizedMap(new WeakHashMap<>());
    static void load(ChunkAccess chunk,CompoundTag data){
        if(data.contains(RECEIPTS))built.put(chunk,data.get(RECEIPTS).copy());
    }
    static void save(ChunkAccess chunk,CompoundTag data){
        var tag=built.get(chunk);
        if(tag!=null)data.put(RECEIPTS,tag.copy());
    }
    private static void stamp(LevelChunk chunk,String key,CompoundTag bill){
        var old=built.get(chunk);
        var copy=old==null?new CompoundTag():(CompoundTag)old.copy();
        copy.put(key,bill.copy());built.put(chunk,copy);chunk.setUnsaved(true);
    }
    record Change(BlockPos at,BlockState before,BlockState after){}
    record Batch(int id,int phase,List<Change> changes){
        int mask(){return 1<<id;}
        Map<Integer,Integer> bill(){
            return switch(id){
                case 0->Map.of(ROCK,changes.size(),slot("coal"),3,BREAD,2);
                case 5->Map.of(slot("stone_bricks"),changes.size(),slot("iron_ingot"),1,BREAD,2);
                default->Map.of(WOOD,1,slot("white_wool"),10,slot("iron_ingot"),1,BREAD,1);
            };
        }
    }
    private static int slot(String item){return MarketGoods.BY_ITEM.get(item).slot();}
    static List<Batch> plan(List<CityPlan.Point> points,Rotation rotation,Architecture style){
        var batches=new TreeMap<Integer,Batch>();
        for(var p:points)if(p.kind().equals("upgrade")){
            int id=Integer.parseInt(p.district().substring("batch_".length()));
            var batch=batches.computeIfAbsent(id,i->new Batch(i,p.phase(),new ArrayList<>()));
            if(id<0||id>5||batch.phase()!=p.phase()||batch.changes.size()>=32)
                throw new IllegalArgumentException("Invalid improvement "+p.id());
            String[] states=p.profile().split(">");
            var before=style.apply(Blueprint.parse(states[0],rotation));
            var after=style.apply(Blueprint.parse(states[1],rotation));
            if(before.hasBlockEntity()||after.hasBlockEntity()||before==after)
                throw new IllegalArgumentException("Unsafe improvement "+p.id());
            batch.changes.add(new Change(p.at(),before,after));
        }
        return List.copyOf(batches.values());
    }
    private static boolean commercial(Site s){
        return s.districts()&&s.house()>0&&s.house()<=7&&s.type()!=0&&s.variant()==2;
    }
    static void step(Frontier f,long stamp){
        if(stamp%120!=0||f.deposits.stopped())return;
        for(var s:f.watch.chart.sites)if(commercial(s)&&f.near(s.at(0,1,0),100)&&
                f.watch.landmarks.status(s).valid()&&improve(f,s,s.key(),6,CityPlan.of(s).upgrades))return;
        for(var t:f.sim.towns)if(t.layout==2&&t.surveyed&&t.made>=4&&!t.fallen()&&!t.frozen&&
                !t.invalidWork()&&f.near(new BlockPos(t.x,t.base,t.z),100)&&f.sim.contest(t.id)==null&&
                !f.watch.court.stopped(t)&&improve(f,Charter.base(t),Justice.FRONTIER+t.id,t.made,Charter.plan(t).upgrades))return;
    }
    record Debit(Expanse.Stores store,Bay bay,int item,int units,int before,boolean reserve){}
    // Collect a complete bill from real free stock, local first. Automatic
    // routing may have split one shipment across many Crown depots. No part
    // moves until the worksite and the whole bill have passed inspection.
    private static List<Debit> supply(Frontier f,Granary.Address local,Batch batch){
        var owner=local.owner();var sources=new ArrayList<Expanse.Stores>();
        sources.add(owner);
        if(local.house()==0&&local.bay().site>=Justice.FRONTIER){
            var nodes=kingdomNodes(f.sim);
            if(nodes.contains(owner))for(var node:nodes)if(node!=owner)sources.add(node);
        }
        var result=new ArrayList<Debit>();
        for(var row:new TreeMap<>(batch.bill()).entrySet()){
            int left=row.getValue();
            for(int item:row.getKey()==slot("coal")?new int[]{slot("coal"),slot("charcoal")}:new int[]{row.getKey()}){
                for(var source:sources){
                    if(source!=owner&&item==BREAD)continue;
                    var warehouse=source.warehouse;
                    // An unbound pledge may span several bays. The aggregate
                    // debit must fit as well as each individual allocation.
                    int free=item<=ROCK?source.amount(item):left;
                    for(var bay:warehouse.bays){
                        if(bay.closed()||source==owner&&bay.site!=local.bay().site||f.deposits.held(bay.at)||
                            f.watch.court.response.sealed(bay.site))continue;
                        int stock=warehouse.available(source,bay,item);
                        int n=Math.min(Math.min(free,left),stock-(item==BREAD?Expanse.SURVIVAL_GRAIN:0));
                        if(n<=0)continue;
                        result.add(new Debit(source,bay,item,n,stock,false));
                        left-=n;free-=n;
                        if(left==0||free==0)break;
                    }
                    if(left>0&&source==owner&&warehouse.inherited&&item<=ROCK){
                        int reserve=Math.min(free,warehouse.civil(owner,item));
                        int units=Math.min(left,reserve-(item==BREAD?Expanse.SURVIVAL_GRAIN:0));
                        if(units>0){
                            result.add(new Debit(owner,local.bay(),item,units,reserve,true));
                            left-=units;
                        }
                    }
                    if(left==0)break;
                }
                if(left==0)break;
            }
            if(left>0)return null;
        }
        return result;
    }
    private static CompoundTag receipt(Frontier f,Site s,int key,Batch batch,Granary.Address local,List<Debit> payment){
        var tag=new CompoundTag();
        tag.putUUID("World",f.ledger.workforce);tag.putInt("Site",key);tag.putInt("Batch",batch.id);
        tag.putLong("Center",s.at(0,0,0).asLong());tag.putInt("Turn",s.turn());
        tag.putLong("Depot",local.bay().at);tag.putInt("House",local.house());
        long[] lines=new long[payment.size()*4];int i=0;
        for(var d:payment){
            lines[i++]=d.bay.at;lines[i++]=d.item;lines[i++]=d.units;lines[i++]=d.before;
        }
        tag.putLongArray("Debit",lines);
        var work=new ListTag();
        for(var ch:batch.changes){
            var cell=new CompoundTag();cell.putLong("Cell",ch.at.asLong());
            cell.put("Before",NbtUtils.writeBlockState(ch.before));cell.put("After",NbtUtils.writeBlockState(ch.after));
            work.add(cell);
        }
        tag.put("Cells",work);return tag;
    }
    // The structure and recipe identify the work. Before-counts and the
    // distribution of the debit are evidence, never a lock on future stock.
    private static boolean matches(CompoundTag proof,CompoundTag expected,Batch batch){
        var lines=proof.getLongArray("Debit");
        var due=new HashMap<>(batch.bill());
        if(lines.length==0||lines.length%4!=0||lines.length>4*due.values().stream().mapToInt(Integer::intValue).sum())return false;
        for(int i=0;i<lines.length;i+=4){
            int item=(int)lines[i+1];
            if(item!=lines[i+1]||item<=0||item>=SLOTS||lines[i+3]>capacity(item))return false;
            int kind=item==slot("charcoal")?slot("coal"):item;
            int need=due.getOrDefault(kind,0);
            long n=lines[i+2];
            if(n<1||n>need||n>lines[i+3])return false;
            if(n==need)due.remove(kind);else due.put(kind,need-(int)n);
        }
        if(!due.isEmpty())return false;
        var copy=proof.copy();copy.putLongArray("Debit",expected.getLongArray("Debit"));
        return copy.equals(expected);
    }
    static boolean improve(Frontier f,Site s,int key,int phase,List<Batch> plan){
        var owner=Provision.owner(f,key);
        if(owner==null||f.deposits.stopped()||f.watch.court.response.sealed(key))return false;
        int mask=f.ledger.improved.getOrDefault(key,0);
        int checked=f.ledger.checkedWorks.getOrDefault(key,0);
        if(plan.stream().allMatch(b->phase<b.phase()||(checked&b.mask())!=0))return false;
        var center=s.at(0,1,0);
        if(!Watch.loaded(f.world,center,1)||Watch.nearDragon(f.world,center,38)||f.watch.court.response.unsafe(center))return false;
        for(var batch:plan){
            if(phase<batch.phase()||(checked&batch.mask())!=0)continue;
            String label=key+"/"+batch.id;
            boolean paid=(mask&batch.mask())!=0;
            var proof=f.ledger.workReceipts.getCompound(label);
            // Legacy completions have no independent terrain proof. Do not
            // infer either a charge or permission to rebuild a player's edit.
            if(paid&&proof.isEmpty()||!paid&&!proof.isEmpty())continue;
            for(var bay:owner.warehouse.bays){
                if(bay.site!=key||bay.broken||f.deposits.held(bay.at))continue;
                var local=Granary.at(f,BlockPos.of(bay.at));
                if(local==null||!local.open()||local.owner()!=owner)continue;
                var bill=paid?List.<Debit>of():supply(f,local,batch);
                if(bill==null)continue;
                if(paid&&(proof.getLong("Depot")!=bay.at||proof.getInt("House")!=local.house()))continue;
                if(!execute(f,s,key,batch,label,local,bill,paid?proof:null))continue;
                f.ledger.improved.put(key,mask|batch.mask());
                f.ledger.checkedWorks.merge(key,batch.mask(),(a,b)->a|b);
                f.changed();return true;
            }
        }
        return false;
    }
    private static boolean execute(Frontier f,Site site,int key,Batch batch,String label,Granary.Address local,
                                   List<Debit> bill,CompoundTag paid){
        var w=f.world;
        var chunks=new LinkedHashMap<LevelChunk,CompoundTag>();
        var writes=new ArrayList<Change>();
        for(var change:batch.changes){
            var p=change.at;var at=site.at(p.getX(),p.getY(),p.getZ());
            if(!Watch.loaded(w,at,1))return false;
            var chunk=w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(chunk==null)return false;
            if(!chunks.containsKey(chunk)){
                var tag=built.get(chunk);
                if(tag!=null&&!(tag instanceof CompoundTag))return false;
                var row=tag==null?null:((CompoundTag)tag).get(label);
                if(row!=null&&!(row instanceof CompoundTag))return false;
                chunks.put(chunk,(CompoundTag)row);
            }
            boolean done=chunks.get(chunk)!=null;
            // A stamped cell reverted by the player is final. Only an
            // unstamped chunk with the precise original state is repairable.
            if(done&&paid!=null){
                if(w.getBlockState(at)!=change.after||f.ledger.claims.protectedAt(at))return false;
                continue;
            }
            if(w.getBlockState(at)!=(done?change.after:change.before)||f.ledger.claims.protectedAt(at)||
                f.watch.court.response.unsafe(at))return false;
            if(done)continue;
            if(!w.getEntities(null,new AABB(at)).isEmpty())return false;
            if(change.before.isAir()){
                var floor=at.atY(site.y());
                if(w.getBlockState(floor).isAir()||f.ledger.claims.obstructs(w,at,site.y(),at.getY())||
                    w.getBlockState(at.below()).hasBlockEntity())return false;
            }
            writes.add(new Change(at,change.before,change.after));
        }
        var expected=receipt(f,site,key,batch,local,bill);
        if(paid!=null){
            if(!matches(paid,expected,batch))return false;
            expected=paid;
        }
        for(var proof:chunks.values())if(proof!=null&&!matches(proof,expected,batch))return false;
        if(paid!=null&&writes.isEmpty()){
            f.ledger.checkedWorks.merge(key,batch.mask(),(a,b)->a|b);
            return false;
        }
        for(int i=0;i<writes.size();i++){
            var change=writes.get(i);
            if(w.setBlock(change.at,change.after,Masonry.FLAGS))continue;
            for(int j=i-1;j>=0;j--)w.setBlock(writes.get(j).at,writes.get(j).before,Masonry.FLAGS);
            return false;
        }
        for(var d:bill){
            String reason="#"+label+" @"+d.bay.at;
            int n=d.reserve?d.store.warehouse.administer(d.store,d.item,d.units,reason):
                d.store.warehouse.take(d.store,d.bay,d.item,d.units,reason,false);
            if(n!=d.units)throw new IllegalStateException("Changed workshop balance");
        }
        // Re-stamp every participating chunk after rebilling, including
        // survivors of a partial write that still carry the old allocation.
        for(var e:chunks.entrySet())if(!expected.equals(e.getValue()))stamp(e.getKey(),label,expected);
        f.ledger.workReceipts.put(label,expected);
        return true;
    }
}
