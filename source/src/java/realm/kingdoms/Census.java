package realm.kingdoms;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;

/** Slot and occupant identities persist independently of chunk visibility. Villager identities, trades and brains remain vanilla. */
final class Census extends SavedData {
    static final String KEY="dragonkingdoms";
    private final BitSet settled=new BitSet();
    private final Map<Integer,UUID> homes=new HashMap<>();
    private final Map<Integer,Long> empty=new HashMap<>();
    private final Map<Integer,Integer> generations=new HashMap<>();
    final ResidentIndex index=new ResidentIndex();
    boolean unverified;
    // Absence from a loaded area is NEVER a vacancy. A death must refer to the
    // current registered occupant. A replacement gets its own identity and trades.
    void adopt(Villager v){
        int slot=ResidentIndex.slot(v);
        if(slot<0||slot>=776||!v.isAlive())return;
        UUID old=homes.get(slot);
        if(old!=null&&!old.equals(v.getUUID()))return;
        if(old==null||empty.containsKey(slot)){
            settled.set(slot);homes.put(slot,v.getUUID());empty.remove(slot);setDirty();
        }
    }
    boolean death(Villager v,long now){
        int k=ResidentIndex.slot(v);
        if(k<0||k>=776||!settled.get(k)||empty.containsKey(k)||!v.isDeadOrDying())return false;
        var previous=homes.get(k);
        if(previous!=null&&!previous.equals(v.getUUID()))return false;
        homes.remove(k);empty.put(k,now);setDirty();
        return true;
    }
    boolean unknown(){
        for(int s=settled.nextSetBit(520);s>=0;s=settled.nextSetBit(s+1))
            if(ResidentIndex.border(s)&&!homes.containsKey(s)&&!empty.containsKey(s))return true;
        return false;
    }
    void completeIndex(Map<Integer,UUID> living){
        for(int k=settled.nextSetBit(520);k>=0;k=settled.nextSetBit(k+1)){
            if(!ResidentIndex.border(k)||homes.containsKey(k)||empty.containsKey(k))continue;
            if(living.containsKey(k))homes.put(k,living.get(k));
            else empty.put(k,0L);
            setDirty();
        }
    }
    private void loadResidents(CompoundTag root){
        if(!root.contains("Residents"))return;
        var list=BookIO.list(root,"Residents",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){
            var tag=list.getCompound(i);
            BookIO.require(tag,Tag.TAG_INT,"Slot");
            int k=tag.getInt("Slot");
            if(k<0||k>=776||!settled.get(k)||homes.containsKey(k)||empty.containsKey(k)||
                    tag.hasUUID("Resident")==tag.contains("Vacant",Tag.TAG_LONG))
                throw new IllegalStateException("Invalid resident slot "+k);
            if(tag.hasUUID("Resident"))homes.put(k,tag.getUUID("Resident"));
            else if(tag.contains("Vacant"))empty.put(k,tag.getLong("Vacant"));
            if(tag.contains("Generation"))generations.put(k,tag.getInt("Generation"));
        }
    }
    private void saveResidents(CompoundTag root){
        var list=new ListTag();
        for(int k=settled.nextSetBit(0);k>=0;k=settled.nextSetBit(k+1)){
            var tag=new CompoundTag();tag.putInt("Slot",k);
            if(homes.containsKey(k))tag.putUUID("Resident",homes.get(k));
            else if(empty.containsKey(k))tag.putLong("Vacant",empty.get(k));
            else continue;
            if(generations.containsKey(k))tag.putInt("Generation",generations.get(k));
            list.add(tag);
        }
        root.put("Residents",list);
    }
    String condition(int town){
        for(int i=0;i<6;i++){
            int k=512+town*8+i;
            if(settled.get(k)&&!homes.containsKey(k)&&!empty.containsKey(k))return unverified?"户籍待查，暂缓迁入":"正在核对旧户籍";
            if(empty.containsKey(k))return "空缺待补，需可用床位与工位";
        }
        return "";
    }
    int occupied(int town){
        int n=0;
        for(int i=0;i<6;i++){int k=512+town*8+i;if(settled.get(k)&&!empty.containsKey(k))n++;}
        return n;
    }
    boolean repopulate(ServerLevel w,Expanse.Town t,Site p,Blueprint.Bed b,int index){
        int slot=512+t.id*8+index;
        if(t.fallen()||t.frozen||t.residents<=occupied(t.id)||t.order<25)return false;
        boolean vacancy=empty.containsKey(slot);
        if(!vacancy&&settled.get(slot))return false;
        long now=w.getGameTime();
        if(vacancy){
            if(now<t.nextFamily)return false;
            int generation=generations.getOrDefault(slot,0);
            if(t.revival<=generation&&now-empty.get(slot)<2400)return false;
        }
        if(!moveIn(w,p,b,slot,t.name,vacancy))return false;
        generations.put(slot,t.revival);
        if(vacancy)t.nextFamily=now+60;
        return true;
    }
    private final BitSet seen=new BitSet();
    private final Map<Integer,Long> relief=new HashMap<>();
    private final Set<UUID> welcomed=new HashSet<>();
    private int clashes;
    private String news="";
    private long when;
    static Census get(ServerLevel w){
        return BookIO.open(w,KEY,Census::read,Census::new);
    }
    static Census read(CompoundTag tag){
        BookIO.require(tag,Tag.TAG_LONG_ARRAY,"Beds","Roads");
        BookIO.require(tag,Tag.TAG_INT,"Battles");
        BookIO.require(tag,Tag.TAG_LONG,"When");
        BookIO.require(tag,Tag.TAG_STRING,"News");
        Census d=new Census();d.settled.or(BitSet.valueOf(tag.getLongArray("Beds")));
        d.seen.or(BitSet.valueOf(tag.getLongArray("Roads")));
        d.clashes=tag.getInt("Battles");d.news=tag.getString("News");d.when=tag.getLong("When");
        if(d.settled.length()>776||d.seen.length()>64)throw new IllegalStateException("Unsupported census");
        var records=BookIO.list(tag,"Relief",Tag.TAG_COMPOUND);
        for(int i=0;i<records.size();i++){
            var t=records.getCompound(i);
            BookIO.require(t,Tag.TAG_INT,"Post");BookIO.require(t,Tag.TAG_LONG,"Until");
            if(d.relief.put(t.getInt("Post"),t.getLong("Until"))!=null)throw new IllegalStateException("Duplicate post");
        }
        var roster=BookIO.list(tag,"Readers",Tag.TAG_COMPOUND);
        for(int i=0;i<roster.size();i++)d.welcomed.add(roster.getCompound(i).getUUID("Id"));
        d.loadResidents(tag);return d;
    }
    @Override public CompoundTag save(CompoundTag tag){
        tag.putLongArray("Beds",settled.toLongArray());tag.putLongArray("Roads",seen.toLongArray());
        tag.putInt("Battles",clashes);tag.putString("News",news);tag.putLong("When",when);
        ListTag records=new ListTag();
        relief.forEach((k,v)->{CompoundTag item=new CompoundTag();item.putInt("Post",k);item.putLong("Until",v);records.add(item);});
        tag.put("Relief",records);
        ListTag roster=new ListTag();
        for(UUID uuid:welcomed){var reader=new CompoundTag();reader.putUUID("Id",uuid);roster.add(reader);}
        tag.put("Readers",roster);saveResidents(tag);
        return tag;
    }
    long visited(){return seen.isEmpty()?0L:seen.toLongArray()[0];}
    boolean greeted(ServerPlayer p){
        if(!welcomed.add(p.getUUID()))return true;
        setDirty();return false;
    }
    boolean discover(Site s){
        if(seen.get(s.key()))return false;
        seen.set(s.key());setDirty();return true;
    }
    void loss(int key,long now){
        if(depleted(key,now))return;
        relief.put(key,now+12000);setDirty();
    }
    boolean depleted(int key,long now){return now<relief.getOrDefault(key,0L);}
    void clash(String message,long tick){clashes++;news=message;when=tick;setDirty();}
    String bulletin(){return news;}
    int count(){return clashes;}
    long time(){return when;}
    boolean present(int slot){return settled.get(slot);}
    private static final String[] FIRST={"诺","塞","米","莱","科","亚","罗","梅","赫","卡","薇","戴","塔","维","安","迦","艾","乔","马","路","露","雷","希","海","伊","佐","菲","凯","霍","莉","加"};
    private static final String[] LAST={"恩","莉","斯","安","恩娜","尔","缇","勒","米尔","娜","瑟","兰","德","尔莎","昂","文","奥","洛","蕾","伊","尔曼","拉","因","维尔","塔","雅","森","恩达","迪","莉娅","雅娜"};
    boolean house(ServerLevel w,Site p,Blueprint.Bed b,int i){
        if(p.house()==0)return false;
        int slot=p.key()*12+i;
        boolean replacement=empty.containsKey(slot)&&w.getGameTime()-empty.get(slot)>=12000;
        return moveIn(w,p,b,slot,Crown.of(p.house()).badge(),replacement);
    }
    boolean home(ServerLevel w,Site p,Blueprint.Bed b,int slot,String badge){
        return moveIn(w,p,b,slot,badge,false);
    }
    private boolean moveIn(ServerLevel w,Site p,Blueprint.Bed b,int slot,String badge,boolean replacement){
        if(settled.get(slot)&&(!replacement||!empty.containsKey(slot)))return false;
        var pos=p.at(b.x(),b.floor()+1,b.z());
        var home=p.at(b.bedX(),b.floor()+1,b.bedZ());
        var job=p.at(b.jobX(),b.floor()+1,b.jobZ());
        if(!Watch.loaded(w,pos,6)||!Watch.clear(w,pos)||!Watch.loaded(w,job,3)||!Watch.loaded(w,home,3))return false;
        if(!Landmarks.house(w,p,b))return false;
        var role=Scriptorium.profession(b.job(),w.getBlockState(job).getBlock());
        var station=role.getJobPoiType();
        // Never override player changes or an existing claim.
        if(PoiType.forState(w.getBlockState(home)).orElse(null)!=PoiType.HOME||
           PoiType.forState(w.getBlockState(job)).orElse(null)!=station)return false;
        var poi=w.getPoiManager();
        if(!poi.existsAtPosition(PoiType.HOME,home)||!poi.existsAtPosition(station,job))return false;
        var v=EntityType.VILLAGER.create(w);
        if(v==null)return false;
        v.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.turn()*90,0);
        v.setVillagerData(new VillagerData(VillagerType.byBiome(w.getBiome(pos)),role,1));
        v.setVillagerXp(1);
        String who=FIRST[(slot*7+11)%FIRST.length]+LAST[(slot/7+slot*11)%LAST.length];
        v.setCustomName(new TextComponent(who+" · "+badge));
        v.setPersistenceRequired();
        if(slot>=512)v.getPersistentData().putInt("DragonholdSettler",slot);
        else {
            v.getPersistentData().putInt("DragonholdSite",p.key());
            v.getPersistentData().putInt("DragonholdHome",slot);
        }
        if(poi.take(a->a==PoiType.HOME,home::equals,home,1).isEmpty())return false;
        if(poi.take(a->a==station,job::equals,job,1).isEmpty()){poi.release(home);return false;}
        v.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(Level.OVERWORLD,home));
        v.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,job));
        v.refreshBrain(w);
        if(!w.addFreshEntity(v)){poi.release(home);poi.release(job);return false;}
        settled.set(slot);homes.put(slot,v.getUUID());empty.remove(slot);setDirty();return true;
    }
    /** Only re-offer a released original station to a colonist signed in this ledger.
     * Never evict another villager, restore a destroyed block or replace a new profession. */
    void reconcile(ServerLevel w,Expanse.Town t,Charter plan){
        Site site=Charter.base(t);
        int block=512+t.id*8;
        var citizens=w.getEntitiesOfClass(Villager.class,new net.minecraft.world.phys.AABB(site.at(0,0,0)).inflate(37));
        for(var v:citizens){
            if(!v.isAlive()||v.isBaby()||v.isTrading())continue;
            int slot=v.getPersistentData().getInt("DragonholdSettler");
            if(slot<block||slot>=block+plan.homes.size()||!settled.get(slot))continue;
            var b=plan.homes.get(slot-block).home();
            var home=site.at(b.bedX(),b.floor()+1,b.bedZ());
            var work=site.at(b.jobX(),b.floor()+1,b.jobZ());
            var poi=w.getPoiManager();
            var brain=v.getBrain();
            if(!brain.hasMemoryValue(MemoryModuleType.HOME)&&!t.held(home.getX()-t.x,home.getZ()-t.z)
              &&poi.existsAtPosition(PoiType.HOME,home)&&poi.take(a->a==PoiType.HOME,home::equals,home,1).isPresent())
                brain.setMemory(MemoryModuleType.HOME,GlobalPos.of(Level.OVERWORLD,home));
            if(brain.hasMemoryValue(MemoryModuleType.JOB_SITE)||brain.hasMemoryValue(MemoryModuleType.POTENTIAL_JOB_SITE)
              ||t.held(work.getX()-t.x,work.getZ()-t.z))continue;
            var role=Scriptorium.profession(b.job(),w.getBlockState(work).getBlock());
            var station=role.getJobPoiType();
            if(v.getVillagerData().getProfession()==role&&PoiType.forState(w.getBlockState(work)).orElse(null)==station
              &&poi.existsAtPosition(station,work)&&poi.take(a->a==station,work::equals,work,1).isPresent())
                brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,work));
        }
    }
}
