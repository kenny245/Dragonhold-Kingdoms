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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Slot and occupant identities persist independently of chunk visibility. */
final class Census extends SavedData {
    static final String KEY="dragonkingdoms";
    private final BitSet settled=new BitSet();
    private final Map<Integer,UUID> homes=new HashMap<>();
    private final Map<Integer,Long> empty=new HashMap<>();
    private final Map<Integer,Integer> generations=new HashMap<>();
    final ResidentIndex index=new ResidentIndex();
    final ShopSites shops=new ShopSites();
    People people=new People();
    // A district address is independent of numeric legacy and migrant slots.
    private record Lease(UUID person,long lost){}
    private final Map<String,Lease> leases=new TreeMap<>();
    UUID tenant(Site p,int i){
        if(!p.districts())return homes.get(p.key()*ResidentIndex.STRIDE+i);
        var entry=leases.get(CityPlan.of(p).lots.get(i).key(p));
        return entry==null?null:entry.person;
    }
    // Discovery is two-dimensional and can precede every lease. An unissued
    // household contributes one abstract worker until the census takes over.
    // A recorded vacancy contributes none, even during replacement cooldown.
    int marketHands(Site site,long now){
        int n=0;
        for(var lot:CityPlan.of(site).lots){
            var lease=leases.get(lot.key(site));
            if(lease==null||lease.person!=null&&people.get(lease.person)==null)n++;
        }
        for(var p:people.at(site.key()))if(p.living()&&p.adult<=now&&p.dutyUntil<=now&&
            p.sentUntil<=now&&!p.source.startsWith("outfarm/"))n++;
        return n;
    }
    private static boolean validAddress(String key){
        return key.matches("1/([3-9]|1[0-9]|2[0-3])/[a-zA-Z0-9_]{1,48}/[a-zA-Z0-9_]{1,32}");
    }
    boolean unverified;
    // Absence from a loaded area is NEVER a vacancy. A death must refer to the
    // current registered occupant. A replacement gets its own identity and trades.
    private static final long REPLACEMENT_WAIT=12000L;
    private int registered(int key,UUID id){
        if(key<3||key>511/ResidentIndex.STRIDE)return -1;
        int start=key*ResidentIndex.STRIDE;
        for(int k=start;k<start+ResidentIndex.STRIDE;k++)if(id.equals(homes.get(k)))return k;
        return -1;
    }
    private int identify(LivingEntity v){
        int slot=ResidentIndex.slot(v);
        if(slot>=0)return slot;
        var data=v.getPersistentData();
        if(data.contains("DragonholdHome")||data.contains("DragonholdSettler"))return -1;
        int known=registered(ResidentIndex.site(data),v.getUUID());
        if(known>=0)data.putInt("DragonholdHome",known);
        return known;
    }
    /** A tag locates the record. Only the current occupant's UUID proves membership. */
    int residence(LivingEntity v){
        var data=v.getPersistentData();
        if(data.contains("DragonholdLot")){
            String lot=data.getString("DragonholdLot");
            int key=ResidentIndex.site(data);
            var lease=leases.get(lot);
            return lease!=null&&v.getUUID().equals(lease.person)&&lot.startsWith("1/"+key+"/")?key:-1;
        }
        int slot=identify(v);
        if(slot<0||!v.getUUID().equals(homes.get(slot)))return -1;
        return slot>=512?Justice.FRONTIER+(slot-512)/8:slot/ResidentIndex.STRIDE;
    }
    private boolean unknown(int k){
        return settled.get(k)&&!homes.containsKey(k)&&!empty.containsKey(k);
    }
    /** A missing identity at one site must not release a neighbour's place.
     * A verified legacy vacancy has no recorded death time. Start its wait
     * at the first complete observation and persist it just like a new loss. */
    void completeSite(Site site,ResidentIndex.Snapshot snapshot,long now){
        if(site.districts())return;
        int key=site.key(),start=key*ResidentIndex.STRIDE;
        int slot=settled.nextSetBit(start);
        if(slot<0||slot>=start+ResidentIndex.STRIDE||snapshot.disputed.contains(key))return;
        var beds=Blueprint.forSite(site).beds;
        var found=new HashMap<Integer,UUID>();
        boolean certain=true;
        for(var e:snapshot.fixed.entrySet()){
            var hint=e.getValue();if(hint.key()!=key)continue;
            UUID id=e.getKey();
            // A partial live set (for instance a dimension still loading)
            // can establish presence, but cannot establish a vacancy.
            if(!snapshot.archived.contains(id)){certain=false;continue;}
            int k=registered(key,id);
            if(k<0)k=hint.resolve(site,beds);
            if(k<0||!settled.get(k)||empty.containsKey(k)||homes.containsKey(k)&&!id.equals(homes.get(k))){
                certain=false;continue;
            }
            if(found.put(k,id)!=null)return; // two people claim the same home
        }
        // Older unlabelled sites and unavailable records cannot prove absence.
        if(found.isEmpty())return;
        for(int k=start;k<start+beds.size();k++)if(unknown(k)){
            UUID id=found.get(k);
            Long death=id==null?null:index.deathTime(id);
            if(death!=null)empty.put(k,death);
            else if(id!=null)homes.put(k,id);
            else if(certain)empty.put(k,now);
            else continue;
            setDirty();
        }
    }
    String fixedStatus(Site site,long now){
        if(site.districts()){
            for(var lot:CityPlan.of(site).lots){
                var lease=leases.get(lot.key(site));
                if(lease!=null&&lease.person==null)return now-lease.lost<REPLACEMENT_WAIT?"街区空户等候迁入":"空户待补，需可用床位与工位";
            }
            return "";
        }
        int start=site.key()*ResidentIndex.STRIDE;
        String status="";
        for(int k=start;k<start+ResidentIndex.STRIDE;k++){
            if(unknown(k))return index.checking()?"正在核对旧户籍":unverified?
                "旧户籍读取未完成，保留原户位":"身份或床位未能核实，保留原户位";
            if(empty.containsKey(k))status=now-empty.get(k)<REPLACEMENT_WAIT?"住户空缺，等候迁入":"空户待补，需空闲床位与工位";
        }
        return status;
    }
    void adopt(LivingEntity v){
        if(v.getPersistentData().contains("DragonholdLot")){
            String lot=v.getPersistentData().getString("DragonholdLot");
            if(v.isAlive()&&validAddress(lot)&&lot.startsWith("1/"+ResidentIndex.site(v.getPersistentData())+"/")&&
                    leases.putIfAbsent(lot,new Lease(v.getUUID(),0))==null)setDirty();
            return;
        }
        int slot=identify(v);
        if(slot<0||slot>=ResidentIndex.SLOT_END||!v.isAlive())return;
        UUID old=homes.get(slot);
        if(old!=null&&!old.equals(v.getUUID()))return;
        if(old==null||empty.containsKey(slot)){
            settled.set(slot);homes.put(slot,v.getUUID());empty.remove(slot);setDirty();
        }
    }
    boolean death(LivingEntity v,long now){
        if(!v.isDeadOrDying())return false;
        if(v.getPersistentData().contains("DragonholdLot")){
            String lot=v.getPersistentData().getString("DragonholdLot");
            var lease=leases.get(lot);
            if(lease==null||!v.getUUID().equals(lease.person))return false;
            leases.put(lot,new Lease(null,now));setDirty();return true;
        }
        int k=identify(v);
        if(k<0){
            if(ResidentIndex.site(v.getPersistentData())>=3)index.death(v.getUUID(),now);
            return false;
        }
        if(k>=ResidentIndex.SLOT_END||!settled.get(k)||empty.containsKey(k))return false;
        var previous=homes.get(k);
        if(previous==null?ResidentIndex.fixed(k):!previous.equals(v.getUUID()))return false;
        homes.remove(k);empty.put(k,now);setDirty();
        return true;
    }
    int unverifiedAt(int site){
        int count=0;
        for(int k=settled.nextSetBit(0);k>=0;k=settled.nextSetBit(k+1)){
            int at=ResidentIndex.fixed(k)?k/ResidentIndex.STRIDE:ResidentIndex.border(k)?Justice.FRONTIER+(k-512)/8:-1;
            if(at==site&&unknown(k))count++;
        }
        return count;
    }
    boolean unknown(){
        for(int s=settled.nextSetBit(0);s>=0;s=settled.nextSetBit(s+1))
            if((ResidentIndex.fixed(s)||ResidentIndex.border(s))&&unknown(s))return true;
        return false;
    }
    void completeIndex(Map<Integer,UUID> living){completeIndex(living,Set.of());}
    void completeIndex(Map<Integer,UUID> living,Set<Integer> unresolved){
        for(int k=settled.nextSetBit(520);k>=0;k=settled.nextSetBit(k+1)){
            if(unresolved.contains(k)){unverified=true;continue;}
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
            if(k<0||k>=ResidentIndex.SLOT_END||!settled.get(k)||homes.containsKey(k)||empty.containsKey(k)||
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
    UUID household(int town,int index){return homes.get(512+town*8+index);}
    int occupied(int town){
        int n=0;
        for(int i=0;i<6;i++){int k=512+town*8+i;if(settled.get(k)&&!empty.containsKey(k))n++;}
        return n;
    }
    boolean repopulate(ServerLevel w,Expanse.Town t,Site p,Blueprint.Bed b,int index){
        int slot=512+t.id*8+index;
        if(t.fallen()||t.made<1||t.residents<=occupied(t.id)||t.order<25)return false;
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
        d.shops.read(tag.getCompound("ShopSites"));
        d.seen.or(BitSet.valueOf(tag.getLongArray("Roads")));
        d.clashes=tag.getInt("Battles");d.news=tag.getString("News");d.when=tag.getLong("When");
        if(d.settled.length()>ResidentIndex.SLOT_END||d.seen.length()>64)throw new IllegalStateException("Unsupported census");
        var records=BookIO.list(tag,"Relief",Tag.TAG_COMPOUND);
        for(int i=0;i<records.size();i++){
            var t=records.getCompound(i);
            BookIO.require(t,Tag.TAG_INT,"Post");BookIO.require(t,Tag.TAG_LONG,"Until");
            if(d.relief.put(t.getInt("Post"),t.getLong("Until"))!=null)throw new IllegalStateException("Duplicate post");
        }
        var roster=BookIO.list(tag,"Readers",Tag.TAG_COMPOUND);
        for(int i=0;i<roster.size();i++)d.welcomed.add(roster.getCompound(i).getUUID("Id"));
        d.loadResidents(tag);
        if(tag.contains("People")){
            BookIO.require(tag,Tag.TAG_BYTE_ARRAY,"People");
            var data=BookIO.json(tag.getByteArray("People"),1,"records","sequence");
            for(var entry:data.getAsJsonArray("records")){
                var p=BookIO.object(entry,"id","source","site","epoch","last","died","health","body","memory");
                BookIO.object(p.get("body"),"energy","stamina","fatigue","pain","shock","stress","reward","lonely");
                BookIO.object(p.get("memory"),"friends","recent");
            }
            d.people=BookIO.JSON.fromJson(data,People.class);
            d.people.rebuild();
        }
        if(tag.contains("DistrictEdition")||tag.contains("Lots")){
            BookIO.require(tag,Tag.TAG_INT,"DistrictEdition");
            var lots=BookIO.list(tag,"Lots",Tag.TAG_COMPOUND);
            if(tag.getInt("DistrictEdition")!=1||lots.size()>1024)throw new IllegalStateException("Unknown district census");
            Set<UUID> people=new HashSet<>(d.homes.values());
            for(int i=0;i<lots.size();i++){
                var entry=lots.getCompound(i);
                String key=entry.getString("Address");
                if(!validAddress(key)||d.leases.containsKey(key)||entry.hasUUID("Resident")==entry.contains("Vacant",Tag.TAG_LONG))
                    throw new IllegalStateException("Invalid district home "+key);
                if(entry.hasUUID("Resident")){
                    UUID id=entry.getUUID("Resident");
                    if(!people.add(id))throw new IllegalStateException("Resident assigned twice");
                    d.leases.put(key,new Lease(id,0));
                }else d.leases.put(key,new Lease(null,entry.getLong("Vacant")));
            }
        }
        return d;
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
        var lots=new ListTag();
        leases.forEach((key,lease)->{
            var e=new CompoundTag();e.putString("Address",key);
            if(lease.person!=null)e.putUUID("Resident",lease.person);
            else e.putLong("Vacant",lease.lost);
            lots.add(e);
        });
        tag.putInt("DistrictEdition",1);
        tag.put("Lots",lots);
        shops.write(tag);
        tag.putByteArray("People",BookIO.JSON.toJson(people).getBytes(java.nio.charset.StandardCharsets.UTF_8));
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
    // Only confirmed, fixed wolf sentries can permanently vacate a camp.
    void retireCampPost(int key){
        if(key>=600&&key<660){relief.put(key,Long.MAX_VALUE);setDirty();}
    }
    boolean depleted(int key,long now){return now<relief.getOrDefault(key,0L);}
    void clash(String message,long tick){clashes++;news=message;when=tick;setDirty();}
    String bulletin(){return news;}
    int count(){return clashes;}
    long time(){return when;}
    boolean present(int slot){return settled.get(slot);}
    private static final String[] FIRST={"诺","塞","米","莱","科","亚","罗","梅","赫","卡","薇","戴","塔","维","安","迦","艾","乔","马","路","露","雷","希","海","伊","佐","菲","凯","霍","莉","加"};
    private static final String[] LAST={"恩","莉","斯","安","恩娜","尔","缇","勒","米尔","娜","瑟","兰","德","尔莎","昂","文","奥","洛","蕾","伊","尔曼","拉","因","维尔","塔","雅","森","恩达","迪","莉娅","雅娜"};
    static String freshName(UUID id){
        return FIRST[Math.floorMod(id.hashCode(),FIRST.length)]+LAST[Math.floorMod(id.hashCode()/FIRST.length,LAST.length)];
    }
    boolean house(ServerLevel w,Site p,Blueprint.Bed b,int i){
        if(p.house()==0)return false;
        if(p.districts()){
            var city=CityPlan.of(p);
            String key=city.lots.get(i).key(p);
            var lease=leases.get(key);
            if(lease!=null&&(lease.person!=null||w.getGameTime()-lease.lost<REPLACEMENT_WAIT))return false;
            if(lease==null&&p.type()==Site.CAPITAL){
                var frontier=Watch.border(w);
                if(frontier!=null&&!city.arrived(p,i,frontier.sim))return false;
            }
            return settle(w,p,b,Math.floorMod(key.hashCode(),65536),Crown.of(p.house()).badge(),key);
        }
        int slot=p.key()*ResidentIndex.STRIDE+i;
        boolean replacement=empty.containsKey(slot)&&w.getGameTime()-empty.get(slot)>=REPLACEMENT_WAIT;
        return moveIn(w,p,b,slot,Crown.of(p.house()).badge(),replacement);
    }
    boolean home(ServerLevel w,Site p,Blueprint.Bed b,int slot,String badge){
        return moveIn(w,p,b,slot,badge,false);
    }
    private boolean moveIn(ServerLevel w,Site p,Blueprint.Bed b,int slot,String badge,boolean replacement){
        if(settled.get(slot)&&(!replacement||!empty.containsKey(slot)))return false;
        return settle(w,p,b,slot,badge,null);
    }
    private boolean settle(ServerLevel w,Site p,Blueprint.Bed b,int slot,String badge,String lot){
        var pos=p.at(b.x(),b.floor()+1,b.z());
        var home=p.at(b.bedX(),b.floor()+1,b.bedZ());
        var job=p.at(b.jobX(),b.floor()+1,b.jobZ());
        if(!Watch.loaded(w,pos,6)||!Watch.clear(w,pos)||!Watch.loaded(w,job,3)||!Watch.loaded(w,home,3))return false;
        if(!Landmarks.house(w,p,b))return false;
        var role=Scriptorium.profession(b.job(),w.getBlockState(job).getBlock());
        var station=role.heldJobSite();
        // Never override player changes or an existing claim.
        if(PoiTypes.forState(w.getBlockState(home)).filter(a->a.is(PoiTypes.HOME)).isEmpty()||
           PoiTypes.forState(w.getBlockState(job)).filter(station).isEmpty())return false;
        var poi=w.getPoiManager();
        if(!poi.existsAtPosition(PoiTypes.HOME,home)||!poi.exists(job,station))return false;
        var v=Human.create(w);
        if(v==null)return false;
        v.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.turn()*90,0);
        v.setVillagerData(new VillagerData(VillagerType.byBiome(w.getBiome(pos)),role,1));
        v.setVillagerXp(1);
        String who=FIRST[(slot*7+11)%FIRST.length]+LAST[(slot/7+slot*11)%LAST.length];
        v.setCustomName(Component.literal(who+" · "+badge));
        v.setPersistenceRequired();
        if(lot!=null){
            v.getPersistentData().putInt("DragonholdSite",p.key());
            v.getPersistentData().putString("DragonholdLot",lot);
        }else if(slot>=512)v.getPersistentData().putInt("DragonholdSettler",slot);
        else {
            v.getPersistentData().putInt("DragonholdSite",p.key());
            v.getPersistentData().putInt("DragonholdHome",slot);
        }
        if(poi.take(a->a.is(PoiTypes.HOME),(a,at)->home.equals(at),home,1).isEmpty())return false;
        if(poi.take(station,(a,at)->job.equals(at),job,1).isEmpty()){poi.release(home);return false;}
        v.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(Level.OVERWORLD,home));
        v.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,job));
        if(!w.addFreshEntity(v)){poi.release(home);poi.release(job);return false;}
        if(lot!=null)leases.put(lot,new Lease(v.getUUID(),0));
        else{settled.set(slot);homes.put(slot,v.getUUID());empty.remove(slot);}
        setDirty();return true;
    }
    /** Only re-offer a released original station to a colonist signed in this ledger.
     * Never evict another villager, restore a destroyed block or replace a new profession. */
    void reconcile(ServerLevel w,Expanse.Town t,Charter plan){
        Site site=Charter.base(t);
        int block=512+t.id*8;
        var citizens=w.getEntitiesOfClass(AgeableMob.class,new net.minecraft.world.phys.AABB(site.at(0,0,0)).inflate(37),
            e->Scriptorium.profile(e)!=null);
        for(var v:citizens){
            if(!v.isAlive()||v.isBaby()||v instanceof Villager trader&&trader.isTrading())continue;
            int slot=v.getPersistentData().getInt("DragonholdSettler");
            if(slot<block||slot>=block+plan.homes.size()||!settled.get(slot))continue;
            var b=plan.homes.get(slot-block).home();
            var home=site.at(b.bedX(),b.floor()+1,b.bedZ());
            var work=site.at(b.jobX(),b.floor()+1,b.jobZ());
            var poi=w.getPoiManager();
            var brain=v.getBrain();
            if(!brain.hasMemoryValue(MemoryModuleType.HOME)&&!t.held(home.getX()-t.x,home.getZ()-t.z)
              &&poi.existsAtPosition(PoiTypes.HOME,home)&&poi.take(a->a.is(PoiTypes.HOME),(a,at)->home.equals(at),home,1).isPresent())
                brain.setMemory(MemoryModuleType.HOME,GlobalPos.of(Level.OVERWORLD,home));
            if(brain.hasMemoryValue(MemoryModuleType.JOB_SITE)||brain.hasMemoryValue(MemoryModuleType.POTENTIAL_JOB_SITE)
              ||t.held(work.getX()-t.x,work.getZ()-t.z))continue;
            var role=Scriptorium.profession(b.job(),w.getBlockState(work).getBlock());
            var station=role.heldJobSite();
            if(Scriptorium.profile(v).getProfession()==role&&PoiTypes.forState(w.getBlockState(work)).filter(station).isPresent()
              &&poi.exists(work,station)&&poi.take(station,(a,at)->work.equals(at),work,1).isPresent())
                brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,work));
        }
    }
}
