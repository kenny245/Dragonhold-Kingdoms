package realm.kingdoms;

import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.*;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.util.FakePlayer;
import static realm.kingdoms.ForgeCheck.say;

/** Admission is exercised across processes. The same house can be written by
 * an earlier fixed-site build or by a separate fixture without Dragonhold. */
final class ExistingWorld {
    final WorldChecks test;
    final Watch watch;
    final ServerLevel w;
    final ServerPlayer host;
    final Path root=Path.of(System.getProperty("check.sandbox"));
    final Path fixed=root.resolve("fixed.txt"),expected=root.resolve("history.json");
    ExistingWorld(WorldChecks test){
        this.test=test;watch=test.watch;w=test.w;host=test.host;
    }
    private void check(boolean ok,String why){test.verify(ok,why);}
    private Site loadFort(){
        var fort=watch.chart.sites.stream().filter(s->s.house()==1&&s.type()==0).findFirst().orElseThrow();
        var cp=new ChunkPos(fort.at(0,0,0));
        w.getChunkSource().addRegionTicket(TicketType.START,cp,5,Unit.INSTANCE);
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)w.getChunk(cp.x+x,cp.z+z);
        var beds=Blueprint.forSite(fort).beds;
        int before=countBeds(fort);
        test.finishDecoration();
        say("Registered beds before/after server queue "+before+"/"+countBeds(fort)+" of "+beds.size());
        check(watch.landmarks.inspect(fort).valid(),"fixed fort");
        return fort;
    }
    private int countBeds(Site fort){
        int n=0;
        for(var b:Blueprint.forSite(fort).beds)
            if(w.getPoiManager().getType(fort.at(b.bedX(),b.floor()+1,b.bedZ())).isPresent())n++;
        return n;
    }
    private List<String> trades(Site fort,boolean prepare){
        var people=new ArrayList<String>();
        for(var e:w.getAllEntities())if(e instanceof Villager v&&v.isAlive()&&v.getPersistentData().getInt("DragonholdSite")==fort.key()){
            if(prepare){v.setVillagerXp(19);v.getOffers().get(0).increaseUses();}
            people.add(v.getUUID()+" "+v.getVillagerData().getProfession()+" "+v.getVillagerXp()+" "+v.getOffers().get(0).getUses());
        }
        Collections.sort(people);
        return people;
    }
    private void writeFixed()throws Exception{
        check(watch.frontier==null&&watch.chart.sites.size()==24,"historical fixed-site scope");
        if(w.getGameTime()!=87654L){
            Household.create(w);
            ((ServerLevelData)w.getLevelData()).setGameTime(87654L);
        }
        Household.recover(w);Household.verify(w);
        var fort=loadFort();
        await(fort,0);
        int i=0,admitted=0;
        var poi=w.getPoiManager();
        for(var b:Blueprint.forSite(fort).beds){
            if(watch.book.house(w,fort,b,i++))admitted++;
            else say("Old house "+i+" bed="+poi.getType(fort.at(b.bedX(),b.floor()+1,b.bedZ()))+
                 " station="+poi.getType(fort.at(b.jobX(),b.floor()+1,b.jobZ())));
        }
        say("Registered fixed households "+admitted+" buildings="+watch.landmarks.inspect(fort));
        watch.book.discover(fort);watch.book.clash("旧档边境见闻",w.getGameTime());
        await(fort,admitted);
        var people=trades(fort,true);
        check(!people.isEmpty()&&people.size()==admitted,"old residents enrolled");
        Files.write(fixed,people);
        say("Prior fixed-site save at "+fort+" residents="+people.size());
    }
    private void await(Site fort,int n)throws Exception{
        var cp=new ChunkPos(fort.at(0,0,0));
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(PersistentEntitySectionManager<?>)field.get(w);
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)
                manager.updateChunkStatus(new ChunkPos(cp.x+x,cp.z+z),Visibility.TICKING);
            long until=System.nanoTime()+9_000_000_000L;
            w.getServer().managedBlock(()->{manager.tick();return trades(fort,false).size()>=n||System.nanoTime()>until;});
        }
    }
    private void verifyFixed()throws Exception{
        var fort=loadFort();
        var old=Files.readAllLines(fixed);
        await(fort,old.size());
        check(old.equals(trades(fort,false)),"same fixed residents and trades");
        check((watch.book.visited()&(1L<<fort.key()))!=0&&watch.book.count()==1&&watch.book.bulletin().equals("旧档边境见闻"),"atlas progress");
        say("Fixed residents and trades preserved "+old.size());
    }
    private void protect(){
        var nativeResident=Household.verify(w);
        check(watch.court.map.home(nativeResident)==null,"unaffiliated resident");
        check(w.getGameTime()==87654L&&w.getSeed()==Long.getLong("check.seed",42L),"same world time and seed");
    }
    private void start(){
        var f=watch.frontier;
        check(f!=null&&f.sim.turn==0&&!f.sim.charter&&f.sim.towns.isEmpty(),"fresh, unsigned ledger");
        check(f.ledger.occupied.get(Survey.tile(Household.HOUSE.getX(),Household.HOUSE.getZ())),"skip old plot");
        var q=f.ledger.terrain;
        while(f.geo.scouting&&q.cursor<2050){
            if(q.reading!=null)q.reading.join();
            q.tick(w,f.geo,f.ledger);
        }
        var old=(BitSet)f.ledger.occupied.clone();
        f.ledger.occupied.set(0,128*128);
        boolean searching=f.geo.scouting;
        f.geo.scouting=false;
        check(f.exhausted()&&Frontier.NO_LAND.contains("另建")&&
              f.geo.seek(f.sim,0,0,f.ledger::reserved)==null,"exhausted old atlas and next choice");
        f.toggle(host,true);
        check(Chronicle.report(host,f).launch()==Expanse.Launch.NO_SITE&&
            test.host.messages.stream().anyMatch(s->s.contains(Frontier.NO_LAND)),"site limit shown at signature and in report");
        f.toggle(host,false);
        f.ledger.occupied.clear();f.ledger.occupied.or(old);
        f.geo.scouting=searching;
        var m=f.sim;
        for(int i=0;i<16;i++)m.advance(f.geo,f.ledger::reserved,true);
        f.toggle(host,true);f.toggle(host,true);
        check(m.realms[0].launches==1,"one charter");
        for(var t:m.towns)check(!f.ledger.occupied.get(t.tile()),"never approve explored land");
        var town=m.towns.stream().filter(t->t.stage>0).findFirst().orElseThrow();
        var peers=m.realms[town.occupier].peers;
        var n=peers.members.stream().filter(p->p.id!=peers.ruler).findFirst().orElseThrow();
        // An assigned lord in this fixture checks that replay does not restore
        // the founding roster. P3 appointment gameplay has its own test suite.
        town.lord=n.id;n.remember(m.turn,Peerage.Deed.AID,0);
        f.changed();
    }
    /** The old house is real. Occupancy bits stand in for the rest of the
     * explored square, without generating thousands of chunks for the test. */
    private void remote(boolean returning)throws Exception{
        if(!returning){
            check(watch.opening==Opening.ASK&&watch.frontier==null,"host opt-in required");
            Watch.accept(host);
        }
        var f=watch.frontier;
        var m=f.sim;
        var orange=m.realms[0];
        if(!returning){
            for(int x=-1376;x<1408;x+=64)for(int z=-1376;z<1408;z+=64)
                f.ledger.occupied.set(Survey.tile(x,z));
            var q=f.ledger.terrain;
            while(f.geo.scouting){
                if(q.reading!=null)q.reading.join();
                q.tick(w,f.geo,f.ledger);
            }
            f.toggle(host,true);
            say("Existing first dispatch, "+test.host.messages.get(test.host.messages.size()-1));
        }
        String before=BookIO.JSON.toJson(m);
        if(returning)check(Files.readString(expected).equals(before),"same charter, supplies and parties on disk");
        Watch.accept(host);f.toggle(host,true);
        check(watch.frontier==f&&before.equals(BookIO.JSON.toJson(m)),"repeat admission and signature are free");
        for(int i=0;i<(returning?100:1000);i++)m.advance(f.geo,f.ledger::reserved,true);
        f.reserve();f.changed();
        say("Explored ±1408 seed="+w.getSeed()+" turn="+m.turn+" orange="+orange.launches+
            " towns="+m.towns.size()+" exhausted="+f.exhausted());
        check(m.towns.stream().noneMatch(t->f.ledger.occupied.get(t.tile())),"avoid every old plot");
        if(!returning){Files.writeString(expected,BookIO.JSON.toJson(m));return;}
        check(orange.launches>0,"first orange expedition after crossing the old centre");
        var t=m.towns.stream().filter(a->a.builder==0).findFirst().orElseThrow();
        int count=orange.launches,grain=orange.grain,wood=orange.wood,stone=orange.stone,home=orange.home;
        for(int i=0;i<6&&!t.surveyed;i++){
            check(!f.ledger.occupied.get(t.tile())&&!t.awaitingSite(),"new ground for inspection");
            test.visit(t);
            int key=t.tile();
            for(int n=0;n<100&&key==t.tile()&&!t.surveyed;n++)f.buildNext(w.getGameTime()+n);
            if(t.tile()!=key)check(m.rejected.contains(key),"site rejected once");
        }
        check(t.surveyed&&f.ledger.newPlot(t),"approved a fresh site outside the old centre");
        check(count==orange.launches&&home==orange.home&&grain==orange.grain&&wood==orange.wood&&stone==orange.stone,
            "inspection and reroutes do not debit a second expedition");
        protect();
        say("Existing inspected "+t.x+","+t.z+" reroutes="+t.reroutes+" old home and trade intact");
    }
    void run(String phase)throws Exception{
        if(phase.equals("worldExistingBuild")){
            check(watch.frontier==null,"fixed sites only");
            Household.recover(w);Household.verify(w);
            var fort=loadFort();await(fort,0);
            var plan=Blueprint.forSite(fort);
            int poi=0;
            for(var bed:plan.beds)if(w.getPoiManager().getType(fort.at(bed.bedX(),bed.floor()+1,bed.bedZ())).isPresent())poi++;
            say("First visit "+fort+" fixed beds="+plan.beds.size()+" POI="+poi);
            return;
        }
        if(phase.equals("worldExistingWriter")){writeFixed();return;}
        Household.recover(w);protect();
        if(Files.exists(fixed))verifyFixed();
        check(!watch.chart.fresh,"pre-existing world");
        if(phase.equals("worldExistingRemote")||phase.equals("worldExistingReturn")){
            remote(phase.equals("worldExistingReturn"));return;
        }
        if(phase.equals("worldExistingOriginal")){
            check(w.getSeed()==26751987L&&watch.opening==Opening.ORIGINAL&&watch.chart.sites.isEmpty(),"reserved original world");
            Watch.accept(host);
            check(!Opening.recorded(w)&&watch.frontier==null,"original protection cannot be bypassed");
            protect();say("Reserved seed, existing settlements unchanged and no automatic frontier");
            return;
        }
        boolean restored=phase.equals("worldExistingResume")||phase.equals("worldExistingCheck");
        if(!restored){
            check(watch.frontier==null&&watch.opening==Opening.ASK&&!Opening.recorded(w),"no passive opt-in");
            var other=new FakePlayer(w,new GameProfile(new UUID(99,3),"Visitor"));
            Watch.accept(other);
            check(!Opening.recorded(w)&&watch.frontier==null,"visitor cannot approve");
            test.host.viewing=true;
            try{Watch.accept(host);}finally{test.host.viewing=false;}
            check(!Opening.recorded(w)&&watch.frontier==null,"spectator cannot approve");
            check(watch.chart.growing.isEmpty(),"no pre-admission growth");
            if(phase.equals("worldExistingWait")){
                var data=(ServerLevelData)w.getLevelData();
                data.setInitialized(false);
                Opening.spawn(new net.minecraftforge.event.world.WorldEvent.CreateSpawnPosition(w,data));
                data.setInitialized(true);
                check(!watch.chart.fresh,"an explored world with a reset spawn remains protected");
                var path=BookIO.directory(w).resolve(Ledger.KEY+".dat");
                Files.createDirectory(path);
                try{
                    Watch.accept(host);
                    check(watch.frontier==null&&Files.isDirectory(path),"never replace a blocked ledger");
                }finally{Files.delete(path);}
                say("Preview, deferral and interrupted write preserved the existing world and no ledger");
                return;
            }
            if(phase.equals("worldExistingCut")){
                Enrollment.commit(w,watch.chart);
                check(watch.frontier==null&&Opening.recorded(w),"interrupted after durable commit, before runtime attachment");
                say("Interrupted after committing the new ledger");
                return;
            }
            check(phase.equals("worldExistingAccept"),"expected admission phase");
            var book=watch.court.book;
            var broken=BookIO.directory(w).resolveSibling("region").resolve("r.4.2.mca");
            byte[] stub={1,2,3,4};
            Files.write(broken,stub,StandardOpenOption.CREATE_NEW);
            try{
                Watch.accept(host);
                check(watch.frontier!=null&&watch.court.book==book&&watch.chart.sites.size()==25,"existing court retained");
                check(watch.frontier.ledger.occupied.get(Survey.tile(2080,1056))&&Arrays.equals(Files.readAllBytes(broken),stub),
                    "unreadable region isolated and unchanged");
            }finally{Files.delete(broken);}
        }
        var f=watch.frontier;
        check(f!=null&&Opening.recorded(w)&&f.allowed(host)&&watch.court.book.ruler.equals(host.getUUID()),"active owner after restore");
        if(!phase.equals("worldExistingCheck")){
            start();
            Files.writeString(expected,BookIO.JSON.toJson(f.sim));
        }
        Watch.accept(host);Watch.accept(host);
        check(f==watch.frontier&&Files.readString(expected).equals(BookIO.JSON.toJson(f.sim)),"unmodified identities, lord, memory and stocks");
        check(f.sim.towns.stream().anyMatch(t->t.lord!=0&&f.sim.fief(t.lord)==t),"no ownership reset");
        protect();
        if(Files.exists(fixed))verifyFixed();
        say(phase+" PASS "+test.checked+" old plots="+f.ledger.occupied.cardinality()+" towns="+f.sim.towns.size()+
            " orange grain="+f.sim.realms[0].grain+" named farmer XP 23, one trade, private stock 13+4");
    }
}
