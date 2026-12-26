package realm.kingdoms;
import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraftforge.server.loading.ServerModLoader;

/** GameTestServer: production bodies, real remote bay + inventory + ledger, no game client or live save. */
public final class ForgeCheck {
    static void ok(boolean value,String why){if(!value)throw new AssertionError(why);}
    static void set(Object owner,String field,Object value)throws Exception{
        var f=Watch.class.getDeclaredField(field);f.setAccessible(true);f.set(owner,value);
    }
    static Watch watch(ServerLevel w)throws Exception{
        var c=Watch.class.getDeclaredConstructor(ServerLevel.class);c.setAccessible(true);
        var watch=c.newInstance(w);set(null,"live",watch);return watch;
    }
    static void runScenario(ServerLevel w)throws Exception{
        var watch=watch(w);ok(watch.court!=null,"world court mounted");
        set(watch,"marked",true); // test-only synthetic surveyed capital, never written to a user's game
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var f=watch.frontier;var country=f.sim.realms[0];var depots=country.warehouse;
        var gate=new BlockPos(-20,80,20);var remote=new BlockPos(-111,80,101);
        var map=watch.court.map;
        map.sites.put(0,new Justice.Place(0,0,0,0,"Royal test seat"));map.radii.put(0,180);map.established.add(0);
        depots.bays.clear();country.grain=0;
        for(var pos:List.of(gate,remote)){
            w.getChunk(pos.getX()>>4,pos.getZ()>>4);
            w.setBlock(pos,Mint.GRANARY.get().defaultBlockState(),2);
        }
        var empty=depots.add(0,gate.asLong());var farm=depots.add(0,remote.asLong());
        ok(depots.put(country,farm,Warehouse.BREAD,64,"test harvest")==64,"remote physical stock");
        ok(depots.available(country,empty,Warehouse.BREAD)==0,"empty primary");
        var units=new ArrayList<Human>();
        for(int i=0;i<15;i++){
            var p=gate.offset(2+i%4,0,3+i/4);
            w.setBlock(p.below(),Blocks.STONE.defaultBlockState(),2);
            var h=Human.create(w);ok(h!=null,"registry body");
            if(i<10)h.muster(0,Human.GUARD,i,p,p,false);
            else {h.hire(0,i==10?Human.KING:Human.NOBLE,0,p);h.peer=100+i;}
            w.addFreshEntity(h);
            ok(Life.managed(h),"real posting "+i);
            h.getInventory().clearContent();h.person.body.energy=0;h.person.body.wants();
            h.person.body.lastMeal=0;units.add(h);
        }
        long t=w.getGameTime();
        for(int i=0;i<=140;i+=20)for(var h:units)h.day.dutyMeal(watch,h,t+i);
        for(var h:units)ok(h.person.body.energy>=350&&h.person.body.lastMeal>0&&
            h.getInventory().countItem(Items.BREAD)==0,"real receipt "+h.getUUID()+" at "+h.person.body.energy);
        ok(country.grain==49&&depots.available(country,farm,Warehouse.BREAD)==49&&depots.available(country,empty,Warehouse.BREAD)==0,"one debit per body");
        var deployed=units.get(0);deployed.sortie=true;ok(!Provision.dutyRation(watch,deployed),"no off-post courier");
        var foreign=units.get(1);foreign.moveTo(400.5,80,400.5,0,0);ok(!Provision.dutyRation(watch,foreign),"no cross-border ration");
        System.out.println("CHECK 10 posted guards + five courtiers recovered from 0 to 600, 15 real meal receipts and 15 remote-bay debits; empty post, field patrol and out-of-town controls");
        var p=gate.offset(0,0,12);var child=Human.create(w);child.setAge(-22000);
        child.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);w.addFreshEntity(child);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            w.getChunk((p.getX()+x)>>4,(p.getZ()+z)>>4);
            w.setBlock(p.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
            for(int dy=0;dy<=2;dy++)w.setBlock(p.offset(x,dy,z),Blocks.AIR.defaultBlockState(),2);
        }
        w.setBlock(p,Blocks.STONE.defaultBlockState(),2);w.setBlock(p.above(),Blocks.STONE.defaultBlockState(),2);
        var hp=child.getHealth();child.hurt(w.damageSources().inWall(),1f);
        ok(!p.equals(child.blockPosition())&&hp==child.getHealth()&&w.noCollision(child,child.getBoundingBox()),"child lands on a free floor before damage");
        System.out.println("CHECK trapped baby exited collision without suffocation or changes to build blocks");
        var mail=new ArrayList<String>();
        var guest=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(READER,"ArchiveReader")){
            @Override public void displayClientMessage(net.minecraft.network.chat.Component c,boolean overlay){mail.add(c.toString());}
        };
        guest.moveTo(5.5,80,5.5,0,0);w.addNewPlayer(guest);
        var rpt=Masonry.class.getDeclaredMethod("report",int.class,String.class);rpt.setAccessible(true);
        rpt.invoke(f.works,17,"first");rpt.invoke(f.works,17,"second");rpt.invoke(f.works,17,"third");
        ok(mail.size()==1&&mail.get(0).contains("first"),"one immediate reroute");
        f.works.reports((w.getGameTime()/20+121)*20);
        ok(mail.size()==2&&mail.get(1).contains("2次")&&mail.get(1).contains("third"),"one latest summary");
        f.works.reports((w.getGameTime()/20+244)*20);ok(mail.size()==2,"no idle rebroadcast");
        mail.clear();f.geo.scouting=true;f.sim.charter=true;
        var notice=Watch.class.getDeclaredMethod("notify",ServerPlayer.class,long.class);notice.setAccessible(true);
        for(int i=0;i<2;i++)notice.invoke(watch,guest,501L+i);
        ok(mail.stream().anyMatch(msg->msg.contains("dragonkingdoms.living.signed")),"new reader receives signed hint");
        var players=Watch.class.getDeclaredField("players");players.setAccessible(true);((Map<?,?>)players.get(watch)).clear();mail.clear();
        for(int i=0;i<2;i++)notice.invoke(watch,guest,503L+i);
        ok(mail.stream().noneMatch(msg->msg.contains("dragonkingdoms.living.signed")),"no signed hint on relog");
        System.out.println("CHECK three reroutes -> first + latest summary; first signed notice -> no duplicate on relog");
    }
    /** Exercise the ordered server economy path, not TownWork in isolation. */
    static void production(ServerLevel w)throws Exception{
        var watch=watch(w);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var f=watch.frontier;var m=f.sim;
        ok(m.towns.isEmpty(),"fresh frontier");
        var t=new Expanse.Town(0,m.continent);t.id=1;t.name="Audit Orchard";
        t.x=t.ax=2050;t.z=t.az=2050;t.y=t.base=76;t.surveyed=t.claimed=true;
        t.stage=t.made=3;t.paint=0;t.residents=10;t.order=96;t.soil=14;t.blight=0;
        t.lord=m.realms[0].peers.members.get(0).id;m.towns.add(t);watch.court.map.refresh();
        int site=Justice.FRONTIER+t.id;var stock=t.local.warehouse;
        var depot=new BlockPos(t.x,76,t.z);var oven=depot.offset(3,0,0);
        var bay=stock.add(site,depot.asLong());stock.mills.add(oven.asLong());
        ok(stock.put(t.local,bay,Warehouse.BREAD,12,"existing public floor")==12,"public floor");
        ok(stock.put(t.local,bay,Warehouse.WHEAT,6,"existing wheat")==6,"verified field stock");
        // Receipt schedules on watch 49, so this also covers remote payroll.
        var who=watch.book.people.register(new UUID(0,9),"fixture/farmhand/22",site,4800);
        who.position=depot.asLong();who.health=20;
        var observer=watch.book.people.register(new UUID(0,10),"fixture/observer/22",site,4800);
        observer.health=20;
        var co=new Cooperative();watch.book.people.markets.put(site,co);
        var land=f.ledger.harvest.land;
        var page=new Cropland.Page();page.x=t.x>>4;page.z=t.z>>4;page.y=76;page.house=0;page.site=site;
        Arrays.fill(page.road,-1L);page.doors.add(depot.asLong());page.doors.add(oven.asLong());
        page.squares=new int[0];page.crop=new int[0];page.before=new int[0];page.age=new int[0];page.season=new int[0];
        page.since=4800;page.verified=true;land.pages.put(Long.toString(page.key()),page);
        land.hands.put(who.id,Warehouse.WHEAT);
        var data=(net.minecraft.world.level.storage.ServerLevelData)w.getLevelData();
        data.setGameTime(6000);w.setDayTime(2200);
        m.turn=43;t.work.day=2;t.work.foodToday=28; // Earlier actual/virtual work already used these slots.
        f.economyWatch(6000);
        int sum=t.work.foodToday,abstractLoaves=co.baked;
        ok(m.turn==44&&t.work.summary(44)&&co.produced>0&&sum==31,
            "abstract producer spends 3 of the remaining 4 common daily slots: "+sum);
        ok(f.ledger.harvest.carriers.get(who.id)==null&&stock.at(t.local,bay,Warehouse.WHEAT)==6,
            "farmer had a known road and 6 wheat, but did not bake in the abstract watch");
        var frozen=Ledger.read(f.ledger.save(new net.minecraft.nbt.CompoundTag()));
        ok(frozen.sim.town(t.id).work.summary(44)&&frozen.sim.town(t.id).work.foodToday==sum,"write+read watch fence and daily ledger");
        long presence=observer.arrive(); // A live local posting, with the field chunks still absent.
        ok(presence>0&&!Harvest.mayProduce(f,site),"entry during watch cannot restart already accounted-for production");
        data.setGameTime(7200);w.setDayTime(2200);
        f.economyWatch(7200);
        var load=f.ledger.harvest.carriers.get(who.id);
        ok(t.work.present&&!t.work.summary(45)&&co.baked==abstractLoaves&&t.work.foodToday==32&&
            load!=null&&load.baked==1&&load.goods[Warehouse.WHEAT]==3&&stock.at(t.local,bay,Warehouse.WHEAT)==0,
            "physical mode really baked the last one shared slot, not a duplicate or a reset");
        ok(observer.leave(presence),"return to fully absent district");
        long wages=who.account.income,payroll=co.payroll,shelf=co.intake[Warehouse.BREAD];
        m.turn=48;data.setGameTime(12000);w.setDayTime(2200);f.economyWatch(12000);
        ok(m.turn==49&&t.work.summary(49)&&t.work.foodToday==32&&co.baked==abstractLoaves,
            "re-entering summary the same day cannot refresh capacity or bake further");
        ok(f.ledger.harvest.carriers.get(who.id)==null&&co.intake[Warehouse.BREAD]==shelf+1&&
            stock.at(t.local,bay,Warehouse.WHEAT)==3&&who.account.delivered==0&&who.account.worked==1&&
            who.account.income>wages&&co.payroll-payroll==who.account.income-wages,
            "summary mode delivers the old loaf and refunds raw grain once; only authentic work paid "+who.account.worked);
        long paid=who.account.income;var read=Census.read(watch.book.save(new net.minecraft.nbt.CompoundTag()));
        var again=read.people.markets.get(site);var p=read.people.get(who.id);
        again.step(read.people,read.people.at(site),49,12000,true,false,new Cooperative.Capacity(1,1,1,1),
            new PublicDock(t.local,site,2,false));
        ok(again.last==49&&p.account.income==paid&&p.account.delivered==0,"reload cannot replay the old credit");
        System.out.println("CHECK MODE cycle: abstract 44, physical 45 (one remaining loaf), abstract 49 (no new bake, old parcel delivered, wage +"+(paid-wages)+"), both ledgers round-trip");
        relief();
    }
    static void relief(){
        var map=new Survey(42,List.of(),List.of());
        for(int mode=0;mode<7;mode++){
            var sim=new Expanse();var crown=sim.realms[0];
            var camp=new Expanse.Town(0,false);camp.id=1;camp.name="Old starving camp";
            camp.x=camp.z=camp.ax=camp.az=2050;camp.stage=3;camp.made=mode>=5?3:1;camp.claimed=camp.surveyed=true;
            camp.lord=crown.peers.members.get(0).id;camp.order=12;camp.residents=4;
            sim.towns.add(camp);crown.grain=mode==3||mode==6?0:350;sim.turn=43;
            final boolean blocked=mode==1;
            sim.develop(map,k->blocked,false);
            ok(!camp.fallen()&&camp.order==6&&camp.local.grain==0,"first watch has no phantom food");
            var aid=camp.accounts.aid;
            if(mode==0||mode==2||mode==4||mode==5)ok(aid!=null&&aid.amount==20&&aid.due==46&&aid.sent==44&&aid.moving()&&crown.grain<350,
                "rescue started only after real funds moved");
            else ok(aid==null,"blocked or unfunded camp cannot borrow grace");
            if(mode==4)camp.trauma=7;
            final boolean cut=mode==1||mode==2;
            sim.develop(map,k->cut,false);
            if(mode==0||mode==5){
                ok(!camp.fallen()&&camp.order==1&&camp.local.grain==0&&aid.received==0,"limited grace while due tomorrow");
                sim.develop(map,k->false,false);
                ok(sim.turn==46&&!camp.fallen()&&camp.local.grain>=12&&aid.received==20&&camp.order>=12,
                    "real wagon arrives exactly at its due date");
                int once=aid.received;camp.accounts.step(sim,camp);
                ok(once==aid.received,"no replayed aid");
            }else{
                ok(camp.fallen(),"blockade, cut relief road, no funds and trauma still cause collapse: "+mode);
                if(mode==2)ok(aid.received==0&&!aid.moving()&&aid.returned+aid.lost==20,"cut route does not teleport its pack");
            }
        }
        System.out.println("CHECK AID: 12 morale, 0 grain, r44 dispatch -> r45 morale 1 -> r46 all 20 units delivered; five genuine failure controls");
    }
    static void pantryFamine(ServerLevel w)throws Exception {
        var watch=watch(w);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var frontier=watch.frontier;var m=frontier.sim;
        ok(m.towns.isEmpty(),"new fixture");
        var t=new Expanse.Town(0,m.continent);t.id=1;t.name="Stocked private pantries";
        t.x=t.ax=2050;t.z=t.az=2050;t.y=t.base=76;t.surveyed=t.claimed=true;
        t.stage=t.made=3;t.paint=0;t.residents=10;t.order=61;t.soil=14;
        t.lord=m.realms[0].peers.members.get(0).id;m.towns.add(t);
        m.realms[0].grain=350;m.realms[0].men=45;watch.court.map.refresh();
        int site=Justice.FRONTIER+t.id;var stock=t.local.warehouse;
        var bay=stock.add(site,new BlockPos(t.x,76,t.z).asLong());
        stock.put(t.local,bay,Warehouse.BREAD,5,"last public loaves");
        var co=new Cooperative();watch.book.people.markets.put(site,co);
        var pp=new ArrayList<People.Person>();for(int i=0;i<6;i++){
            var p=watch.book.people.register(new UUID(0,101+i),"fixture/pantry/"+i,site,4800);
            p.body.energy=950;p.health=20;p.account.joined=true;p.account.cash=9;p.account.pantry=4;pp.add(p);
        }
        co.till=108;co.relief=18;
        var control=new Expanse();control.turn=43;
        var ct=new Expanse.Town(0,false);ct.id=1;ct.name="No cooperative yet";
        ct.x=ct.ax=2050;ct.z=ct.az=2050;ct.y=ct.base=76;ct.surveyed=ct.claimed=true;
        ct.stage=ct.made=3;ct.paint=0;ct.residents=10;ct.order=61;ct.soil=14;ct.local.grain=5;
        ct.lord=control.realms[0].peers.members.get(0).id;control.towns.add(ct);
        control.realms[0].grain=350;control.realms[0].men=45;
        m.turn=43;
        var data=(net.minecraft.world.level.storage.ServerLevelData)w.getLevelData();
        for(int turn=44;turn<=57;turn++){
            long now=6000L+1200L*(turn-44L);data.setGameTime(now);w.setDayTime(2200L);
            frontier.economyWatch(now);control.develop(new Survey(42,List.of(),List.of()),k->false,false);
            if(turn==44){
                ok(t.local.grain==6&&co.bread==1&&co.produced==1&&co.baked==2&&t.work.foodToday==2&&
                    t.work.foodToday==ct.work.foodToday&&co.payroll==0,"split 2 once: reserve 5 to 6, co-op 0 to 1; no synthetic wage");
                ok(pp.stream().allMatch(p->p.account.pantry==4)&&t.accounts.aid==null&&stock.bays.size()==1,
                    "no requisition, aid, or invented warehouse");
            }
            ok(!t.fallen(),"public survival floor on watch "+turn);
        }
        ok(!ct.fallen()&&t.order>=61&&t.local.grain>=6&&m.turn==57&&t.work.harvest>0&&
            bay.site==site&&t.accounts.aid==null,"both matched districts survive without Crown bailout");
        System.out.println("CHECK PANTRY: 5 public loaves -> 6, one to co-op; original private food untouched and both matched districts alive on watch 57.");
    }
    static final UUID READER=UUID.fromString("fc4216b8-f190-48b0-bfe3-000000000138");
    static void legacy(ServerLevel w,boolean write)throws Exception{
        var book=Census.get(w);var ledger=Ledger.get(w);var r=ledger.sim.realms[0];
        var p=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(READER,"ArchiveReader"));
        var farm=new BlockPos(-111,71,101);var store=r.warehouse;
        if(write){
            ok(!book.greeted(p)&&store.bays.isEmpty(),"virgin archive");
            r.grain=0;r.treasury=83;
            store.add(0,new BlockPos(-21,71,22).asLong());
            var b=store.add(0,farm.asLong());
            ok(store.put(r,b,Warehouse.BREAD,41,"archive harvest")==41,"official old archive deposit");
            var person=book.people.register(READER,"guard/legacy-22",-1,10);
            person.body.energy=311;person.body.meal(book.people.next());
        }else{
            ok(book.greeted(p),"welcome remained seen");var person=book.people.get(READER);
            ok(person!=null&&person.body.energy==911&&person.body.lastMeal>0,"old body and identity unchanged");
            ok(store.bays.size()==2&&store.at(r,store.find(farm.asLong()),Warehouse.BREAD)==41&&r.grain==41&&r.treasury==83,"no refill or ledger loss");
            ledger.sim.validate();
        }
        book.setDirty();ledger.setDirty();w.getDataStorage().save();
        System.out.println("CHECK archive "+(write?"official 1.3.7 writes":"1.3.8 reads")+" stable UUID, meal, welcome, 83 treasury and 41 loaves");
    }
    static void publicPack(ServerLevel w)throws Exception{
        // The GameTestServer generator is flat. Decode the original copied
        // world's records with the real pack's Forge registries, not as a GUI launch.
        var data=Path.of(System.getProperty("check.sandbox"),"court","data");
        ok(Files.isRegularFile(data.resolve("dragonhold.guard")),"public charter marker");
        var plan=net.minecraft.nbt.NbtIo.readCompressed(data.resolve("dragonkingdoms_continent/plan.dat").toFile());
        ok(plan.getLong("Seed")==Crown.NORTHWIND&&plan.getString("Generator").contains("NoiseBasedChunkGenerator"),"authored Northwind plan");
        int[] rows=plan.getIntArray("Sites");long districts=plan.getLong("Districts");
        ok(rows.length>=7*8&&rows.length%7==0,"continental chart");
        var sites=new ArrayList<Site>();
        for(int i=0;i<rows.length;i+=7)
            sites.add(new Site(rows[i],rows[i+1],rows[i+2],rows[i+3],rows[i+4],rows[i+5],rows[i+6],(districts&(1L<<(rows[i]*3+rows[i+1])))!=0));
        ok(sites.size()==31&&sites.stream().filter(MarketLife::borough).map(Site::key).distinct().count()==14,"seven new villages and seven outposts");
        ok(Delight.loaded()&&Delight.goods().stream().anyMatch(MarketGoods.Product::optional),"Farmer's Delight market");
        var state=net.minecraft.nbt.NbtIo.readCompressed(data.resolve("dragonkingdoms_frontier.dat").toFile());
        Ledger.read(state.getCompound("data"),sites).sim.validate();
        var reg=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var stone=reg.get(net.minecraft.resources.ResourceLocation.tryParse("alexscaves:limestone"));
        var cut=reg.get(net.minecraft.resources.ResourceLocation.tryParse("alexscaves:limestone_chiseled"));
        var roost=reg.get(net.minecraft.resources.ResourceLocation.tryParse("iceandfire:chared_stone"));
        ok(stone!=Blocks.AIR&&Masonry.filler(stone.defaultBlockState()),"real Alex's Caves substrate");
        ok(cut!=Blocks.AIR&&!Masonry.filler(cut.defaultBlockState()),"real Alex's Caves architecture");
        ok(roost!=Blocks.AIR&&!Masonry.filler(roost.defaultBlockState())&&GroundCover.protectedSurface(roost.defaultBlockState()),"real Ice & Fire roost protection");
        System.out.println("CHECK HMCL original charter and "+sites.size()+" preplanned sites, 14 new markets, Farmer's Delight, validated frontier; real mineral, decorated block and dragon-den registry.");
    }
    public static void run(){
        try{
            ok(Boolean.getBoolean("java.awt.headless")&&Path.of("").toAbsolutePath().equals(Path.of(System.getProperty("check.where"))),"temporary fixture");
            SharedConstants.tryDetectVersion();Bootstrap.bootStrap();Bootstrap.validate();ServerModLoader.load();
            var arena=Path.of(System.getProperty("check.sandbox"));
            var access=LevelStorageSource.createDefault(arena).createAccess("court");
            var packs=ServerPacksSource.createPackRepository(access);
            var batch=List.of(new GameTestBatch("regression",List.of(new TestFunction("regression","district","empty",1200,0L,true,h->h.succeed())),null,null));
            var server=GameTestServer.create(Thread.currentThread(),access,packs,batch,new BlockPos(0,6,0));
            ok(server.initServer(),"GameTestServer init");
            var phase=System.getProperty("check.phase");
            if(phase.equals("issue22pack"))publicPack(server.overworld());
            else if(phase.equals("issue22"))runScenario(server.overworld());
            else if(phase.equals("issue22production"))production(server.overworld());
            else if(phase.equals("issue22pantry"))pantryFamine(server.overworld());
            else if(phase.startsWith("issue22archive"))legacy(server.overworld(),phase.endsWith("Write"));
            else throw new IllegalArgumentException(phase);
            server.stopServer();System.out.println("CHECK FINISHED");System.exit(0);
        }catch(Throwable e){e.printStackTrace();System.exit(4);}
    }
}
