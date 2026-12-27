package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.Justice.*;

/** Stable site ids match the atlas. A new border town belongs to its current occupier. */
final class Territory {
    final Watch watch;
    final Map<Integer,Place> sites=new LinkedHashMap<>();
    final Map<Integer,Integer> radii=new HashMap<>();
    final Set<UUID> royals=new HashSet<>();
    final Map<BlockPos,UUID> homeShops=new HashMap<>();
    final Set<Integer> established=new HashSet<>();
    Territory(Watch watch){
        this.watch=watch;
        try(var r=Crown.resource("people.txt")){
            for(String line;(line=r.readLine())!=null;)if(!line.isBlank()){
                var fields=line.split(" ",6);
                var id=UUID.fromString(fields[0]);
                royals.add(id);
                if(watch.marked)homeShops.put(new BlockPos(Integer.parseInt(fields[2]),
                    Integer.parseInt(fields[3]),Integer.parseInt(fields[4])),id);
            }
        }catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
        registerSites();
    }
    void registerSites(){
        for(var a:watch.chart.sites){
            if(a.house()==0&&!watch.marked&&watch.frontier==null||!realm(a.house())||sites.containsKey(a.key()))continue;
            sites.put(a.key(),new Place(a.key(),a.house(),a.x(),a.z(),a.label()));
            radii.put(a.key(),(a.districts()?a.envelope():a.radius())+9);
            if(a.house()==0)established.add(a.key());
        }
        refresh();
    }
    boolean refresh(){
        if(watch.frontier==null)return false;
        boolean changed=false;
        for(var site:watch.chart.sites){
            int k=site.key();
            var p=sites.get(k);
            int owner=watch.frontier.sim.ownerOf(k);
            if(p!=null&&p.house()!=owner){
                sites.put(k,new Place(k,owner,p.x(),p.z(),p.label()));changed=true;
            }
        }
        for(var t:watch.frontier.sim.towns){
            int id=FRONTIER+t.id;
            if(t.fallen()||t.stage<1||t.frozen&&!t.surveyed){
                changed|=sites.remove(id)!=null;radii.remove(id);established.remove(id);continue;
            }
            Place p=sites.get(id);
            if(p==null||p.x()!=t.x||p.z()!=t.z||p.house()!=t.occupier||!p.label().equals(t.name)){
                sites.put(id,new Place(id,t.occupier,t.x,t.z,t.name));
                changed=true;
            }
            radii.put(id,42);
            if(t.surveyed&&t.made>=1)established.add(id);
        }
        if(changed){
            watch.frontier.dominion.refresh();
            MarketSupply.titles(this,Commerce.existing(watch.world));
        }
        return changed;
    }
    void discover(Site a){established.add(a.key());}
    Place nearest(int h,int x,int z){return Justice.nearest(sites.values(),h,x,z);}
    boolean contains(Place p,int x,int z){
        // An unbuilt seat is a meeting point. Do not enlist a nearby native village.
        if(p==null||p.key()==0&&!watch.marked)return false;
        long dx=x-p.x(),dz=z-p.z(),r=radii.getOrDefault(p.key(),0);
        return p.key()==0?Math.max(Math.abs(dx),Math.abs(dz))<=r:dx*dx+dz*dz<=r*r;
    }
    /** Neither a local bed nor walking through the gates makes a visitor a resident. */
    int residence(LivingEntity v){
        if(v instanceof Human h){
            if(!h.resident()||h.guard()||!h.isAlive()||h.isRemoved())return -1;
            var owner=h.person!=null?h.person:watch.book.people.get(h.getUUID());
            if(owner!=null&&(!owner.living()||owner.dutyUntil>watch.world.getGameTime()))return -1;
            if(h.person!=null)return h.person.current(h.ticket)&&h.person.id.equals(h.getUUID())?h.person.site:-1;
            if(owner!=null&&owner.present)return -1;
        }else if(!(v instanceof Villager))return -1;
        return watch.marked&&royals.contains(v.getUUID())?0:watch.book.residence(v);
    }
    int localResident(LivingEntity v){
        int key=residence(v);
        return key>=0&&inSettlement(key,v)?key:-1;
    }
    boolean inSettlement(int key,LivingEntity v){
        // The outlaw camp has households but no court or legal jurisdiction.
        if(key/3==Crown.WOLVES){
            for(var camp:watch.chart.sites)if(camp.key()==key){
                int r=camp.radius()+9;
                return camp.d2(v.getX(),v.getZ())<=r*r;
            }
        }
        return contains(sites.get(key),v.getBlockX(),v.getBlockZ());
    }
    Place at(int x,int z){
        for(var a:sites.values())if(contains(a,x,z)&&real(a))return a;
        return null;
    }
    boolean real(Place p){
        if(p.key()==0||p.key()>=FRONTIER)return established.contains(p.key());
        for(var s:watch.chart.sites)if(s.key()==p.key())return watch.landmarks.status(s).valid();
        return established.contains(p.key());
    }
    /** Outdoors a unit carries its own colours; a villager does not swap flags just by walking. */
    Place home(LivingEntity who){
        int x=who.getBlockX(),z=who.getBlockZ();
        if(who instanceof Human h&&h.resident()&&h.person!=null&&h.person.site>=0)
            return sites.get(h.person.site);
        if(who instanceof Human r&&r.guard()){
            if(!realm(r.house()))return null;
            int n=r.slot;
            if(Army.postTown(n)>0)return owned(FRONTIER+Army.postTown(n),r.house(),x,z);
            if(!r.sortie&&n>=0&&n<1000)return owned(n/20,r.house(),x,z);
            return nearest(r.house(),x,z);
        }
        if(who instanceof Human p&&p.crew()){
            if(p.peer!=0&&p.project==0)return sites.get(watch.frontier==null?p.house()*3:watch.frontier.sim.capital(p.house()));
            var t=sites.get(FRONTIER+p.project);
            if(t!=null&&t.house()==p.house()&&real(t))return t;
            return nearest(p.house(),x,z);
        }
        if(!Court.citizen(who))return null;
        if(who instanceof Human||who instanceof Villager){
            // Tags identify a possible record, never a court. An unverified
            // visitor remains under the ordinary local jurisdiction.
            int registered=residence(who);
            if(registered>=0)return sites.get(registered);
            var bed=who.getBrain().getMemory(MemoryModuleType.HOME);
            if(bed.isPresent()&&bed.get().dimension()==Level.OVERWORLD){
                var a=bed.get().pos();
                var site=at(a.getX(),a.getZ());
                if(site!=null)return site;
            }
        }
        return at(x,z);
    }
    Place owned(int k,int h,int x,int z){
        var p=sites.get(k);
        return p!=null&&p.house()==h?p:nearest(h,x,z);
    }
}
