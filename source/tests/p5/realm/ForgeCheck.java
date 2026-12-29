package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.server.loading.ServerModLoader;

public final class ForgeCheck {
    static void ok(boolean condition,String why){if(!condition)throw new AssertionError(why);}
    static void info(String text){System.out.println("CHECK "+text);}
    public static void run(){
        try{
            ok(Boolean.getBoolean("java.awt.headless")&&Path.of("").toAbsolutePath()
                .equals(Path.of(System.getProperty("check.where"))),"isolated Forge server");
            SharedConstants.tryDetectVersion();Bootstrap.bootStrap();Bootstrap.validate();ServerModLoader.load();
            var tests=List.of(new GameTestBatch("deliver",List.of(new TestFunction("deliver","store","empty",1200,0L,true,h->h.succeed())),null,null));
            var access=LevelStorageSource.createDefault(Path.of(System.getProperty("check.sandbox"))).createAccess("court");
            var packs=ServerPacksSource.createPackRepository(access);
            boolean live="crownVillageLive".equals(System.getProperty("check.phase"));
            var original=Path.of(System.getProperty("check.sandbox"),"historical");
            boolean starter="crownChart".equals(System.getProperty("check.phase"));
            long seed=starter?ChartChecks.seed(original):Long.getLong("check.seed");
            var server=live||starter?NoiseWorld.open(access,packs,tests,seed):
                GameTestServer.create(Thread.currentThread(),access,packs,tests,new BlockPos(0,6,0));
            ok(server.initServer(),"Forge world");
            if(starter)ChartChecks.check(server.overworld(),original);
            else new ForgeCheck(server.overworld(),live).check();
            server.stopServer();
            info("FINISHED");System.exit(0);
        }catch(Throwable e){
            info("failure "+e);e.printStackTrace();System.exit(4);
        }
    }
    final ServerLevel w;
    final Watch watch;
    final boolean live;
    final Site seat;
    final FakePlayer king;
    final java.lang.reflect.Field clock;
    Frontier f;
    BlockPos dock,stand;
    Human clerk;
    ForgeCheck(ServerLevel world,boolean generated)throws Exception{
        w=world;live=generated;
        clock=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");clock.setAccessible(true);
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        watch=ctor.newInstance(w);
        var field=Watch.class.getDeclaredField("live");field.setAccessible(true);field.set(null,watch);
        if(!live){
            watch.chart.sites=List.of(new Site(0,0,0,64,0,0),new Site(5,0,5304,64,520,0,1,true),
                new Site(5,1,6200,64,520,0,2,true));
            watch.chart.continent=true;
        }
        seat=watch.chart.sites.stream().filter(s->s.key()==15).findFirst().orElseThrow();
        king=new FakePlayer(w,new GameProfile(new UUID(45,781),"CourtGuest"));
        w.addNewPlayer(king);
        watch.court.book.ruler=king.getUUID();
        ok(Court.owner(king),"test owner");
        w.setDayTime(2000);
    }
    void warm(BlockPos center,int n){
        for(int x=(center.getX()-n)>>4;x<=(center.getX()+n)>>4;x++)
            for(int z=(center.getZ()-n)>>4;z<=(center.getZ()+n)>>4;z++)w.getChunk(x,z);
        var done=new java.util.concurrent.atomic.AtomicBoolean();var s=w.getServer();
        s.tell(new net.minecraft.server.TickTask(s.getTickCount(),()->done.set(true)));s.managedBlock(done::get);
    }
    void newRealm(){
        var l=new Ledger();
        l.sim.found(new Expanse.Founding(5,0,1,0,1,1),w.getSeed());l.sim.continent=true;
        l.terrain=Terrain.start(w,watch.chart);
        var hubs=watch.chart.sites.stream().map(s->new Survey.Hub(s.house(),s.x(),s.z(),s.envelope(),s.type())).toList();
        ok(Outfarm.appoint(l.sim,l.workforce,hubs),"village roster");
        f=watch.frontier=new Frontier(watch,w,l);
        watch.court.map.sites.clear();watch.court.map.registerSites();
        var s=l.sim.steward;var id=king.getUUID();
        ok(s.configure(id,true,0,2,3,31,48)&&s.tick(id,true,true)&&
            s.fund(l.sim,Stewardship.Task.CROFT,true,12,5,1,11,8),"opening supplies");
    }
    void install()throws Exception{
        if(live){
            warm(seat.waypoint(),14);
            for(var k:CityPlan.of(seat).points)if(k.kind().equals("delivery")&&k.phase()==0)warm(k.feet(seat),6);
            ok(watch.landmarks.inspect(seat).valid(),"generated city");
            var register=Provision.class.getDeclaredMethod("city",Frontier.class,Site.class);
            register.setAccessible(true);register.invoke(null,f,seat);
            dock=BlockPos.of(f.sim.realms[0].warehouse.primary().at);
        }else{
            dock=seat.at(0,1,0);warm(dock,24);
            for(int i=-8;i<=8;i++)for(int j=-8;j<=8;j++)w.setBlock(dock.offset(i,-1,j),Blocks.STONE.defaultBlockState(),2);
            ok(Provision.register(w,0,seat.key(),dock),"test granary");
        }
        warm(dock,16);
        var warehouse=f.sim.realms[0].warehouse;
        ok(w.getBlockState(dock).is(Mint.GRANARY.get())&&warehouse.primary()!=null,"physical bay");
        for(var direction:Direction.Plane.HORIZONTAL)if(Watch.clear(w,dock.relative(direction))){
            stand=dock.relative(direction);break;
        }
        ok(stand!=null,"adjacent standing place");
        king.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        info("seed "+w.getSeed()+" city "+seat+" bays="+warehouse.bays.size()+" receiving="+dock);
    }
    void tickEntities(BlockPos pos)throws Exception{
        var manager=Arrays.stream(ServerLevel.class.getDeclaredFields()).filter(a->
            a.getType()==net.minecraft.world.level.entity.PersistentEntitySectionManager.class).findFirst().orElseThrow();
        manager.setAccessible(true);
        ((net.minecraft.world.level.entity.PersistentEntitySectionManager<?>)manager.get(w)).updateChunkStatus(
            new ChunkPos(pos),net.minecraft.world.level.entity.Visibility.TICKING);
    }
    void addClerk()throws Exception{
        tickEntities(stand);
        clerk=Human.create(w);clerk.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        ok(w.addFreshEntity(clerk),"local worker");
        var person=watch.book.people.register(clerk.getUUID(),"test/clerk",seat.key(),w.getGameTime());
        ok(person!=null&&Life.join(watch,clerk),"registered citizen");
        ok(Provision.arrived(w,clerk,dock),"registered depot approach");
        // Start the worker beyond reach on an actual continuous street. The
        // first receipt must be earned by a real Routine.step and navigation.
        warm(dock,34);
        for(var dir:Direction.Plane.HORIZONTAL){
            boolean clear=true;
            for(int i=1;i<=5;i++)if(!Watch.clear(w,stand.relative(dir,i)))clear=false;
            var pos=stand.relative(dir,5);
            if(!clear||pos.distSqr(dock)<16)continue;
            clerk.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            clerk.setOnGround(true);
            ok(!Provision.arrived(w,clerk,dock),"worker must walk");
            info("clerk began at "+pos);
            return;
        }
        throw new AssertionError("missing approach at "+dock);
    }
    void check()throws Exception{
        if("crownBuilderRoute".equals(System.getProperty("check.phase"))){
            JobRoute.run(this,Path.of(System.getProperty("check.sandbox"),"route"));return;
        }
        newRealm();
        if("crownSupplyLink".equals(System.getProperty("check.phase"))){
            install();SupplyLinkChecks.run(this);return;
        }
        var remote=receipts(false);
        newRealm();install();addClerk();
        var onsite=receipts(true);
        ok(Arrays.equals(remote,onsite),"equal deliveries and cargo");
        if(!live){
            realm.kingdoms.client.ShoreChecks.run(w,dock);
            DeliveryChecks.run(this);
            StewardChecks.budget();
            StewardChecks.district(this);
            EscortChecks.run(this);
            SupplyChecks.run(this);
        }
    }
    int[] receipts(boolean present)throws Exception{
        var m=f.sim;var r=m.realms[0];var a=r.outfarm;
        int first=0;
        for(int n=1;n<=60;n++){
            m.turn=n;
            Provision.gates(f);ok(a.loaded==present&&!a.unsafe,"loaded and safe "+n);
            a.step(r,n,k->false);
            int cargo=a.foodAboard+a.woodAboard+a.rockAboard;
            if(present&&a.arrival>0&&a.arrival<=n){
                int before=r.harvest;
                if(first==0){
                    int ticks=0;
                    while(ticks++<200&&r.harvest==before){
                        var level=(net.minecraft.world.level.storage.ServerLevelData)w.getLevelData();
                        level.setGameTime(w.getGameTime()+1);clock.setInt(w.getServer(),(int)w.getGameTime());
                        w.tickNonPassenger(clerk);
                        Provision.service(f,w.getGameTime());
                    }
                    ok(Provision.arrived(w,clerk,dock)&&r.harvest>before,"actual arrival at "+clerk.position()+
                        " day="+clerk.day.action+" person="+clerk.person.site+" claim="+a.claimedBy);
                    info("walked to "+clerk.position()+" in "+ticks+" ticks");
                }else ok(Provision.receiveOutfarm(f,clerk,w.getGameTime()),"receive #"+a.journey);
                ok(cargo==r.harvest-before&&!Provision.receiveOutfarm(f,clerk,w.getGameTime()),"one handoff");
            }
            r.fiscal.plan(m,r);r.fiscal.close(n);
            ok(a.valid(5,n),"resource loss "+n);
            if(a.logs>0&&first==0){first=n;ok(a.logs==4&&a.blocks==4,"first cart");}
        }
        ok(first>=3&&first<=4,"first delivery date "+first);
        info((present?"staffed":"remote")+" first="+first+" n=60 delivered="+a.received+"/"+a.logs+"/"+a.blocks);
        return new int[]{first,a.received,a.logs,a.blocks,a.journey,r.grain,r.wood,r.stone};
    }
}
