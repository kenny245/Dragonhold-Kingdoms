package realm.kingdoms;
import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.core.*;
import net.minecraftforge.server.loading.ServerModLoader;

public final class ForgeCheck {
    static void say(String s){System.out.println("CHECK "+s);}
    public static void run(){
        try{
            if(!Boolean.getBoolean("java.awt.headless")||
                  !Path.of("").toAbsolutePath().equals(Path.of(System.getProperty("check.where"))))
                throw new IllegalStateException("Fixture guard");
            say("Server-only Forge test target entered");
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            Bootstrap.validate();
            ServerModLoader.load();
            String phase=System.getProperty("check.phase","full");
            say("Registry "+Crown.of(1).name()+" actual pricing interface "+Quote.class.isAssignableFrom(net.minecraft.world.item.trading.MerchantOffer.class));
            var tests=List.of(new GameTestBatch("town",List.of(new TestFunction("town","line","empty",1200,0L,true,h->h.succeed())),null,null));
            var access=LevelStorageSource.createDefault(Path.of(System.getProperty("check.sandbox"))).createAccess("court");
            var packs=new PackRepository(PackType.SERVER_DATA,new ServerPacksSource());
            var server=phase.startsWith("world")?WorldChecks.server(access,packs,tests,phase):
                GameTestServer.create(Thread.currentThread(),access,packs,tests,new BlockPos(0,6,0));
            long begin=System.nanoTime();
            if(!server.initServer())throw new AssertionError("server game test init");
            if(phase.startsWith("world"))say("Initial server load ms="+(System.nanoTime()-begin)/1000000);
            ServerLevel w=server.overworld();say("Test world loaded at "+w.getSeed());
            if(phase.startsWith("crownPriorMarket"))PriorMarket.run(new Scenario(server,w),phase);
            else if(phase.startsWith("crownTrade"))TradeWorld.run(new Scenario(server,w),phase);
            else switch(phase){
                case "crownGathering" -> StreetGathering.run(new Scenario(server,w));
                case "crownWinter" -> LeanSeason.run(new Scenario(server,w));
                case "crownSharing" -> OneWarehouse.run(new Scenario(server,w));
                case "living" -> LivingChecks.run(new Scenario(server,w));
                case "crownMine" -> MineChecks.run(new Scenario(server,w));
                case "crownHarvest" -> HarvestChecks.run(new Scenario(server,w));
                case "crownGuild" -> GuildPlay.run(new Scenario(server,w));
                case "crownFieldStart","crownFieldTravel","crownFieldFinish" -> FarmReturn.run(new Scenario(server,w),phase);
                case "crownInspect" -> InspectorChecks.run(new Scenario(server,w));
                case "crownStores" -> ProvisionChecks.run(new Scenario(server,w));
                case "crownWorks" -> BuildingChecks.run(new Scenario(server,w));
                case "crownTalk" -> ParleyChecks.run(new Scenario(server,w));
                case "crownFrontierShift" -> new KeeperShift(new Scenario(server,w)).border();
                case "discoveries" -> DiscoveryChecks.run(w);
                case "homeTrade","homeTradeice","homeTradeBack" -> HomeTrade.run(new Scenario(server,w),phase);
                case "cityAssets" -> CityChecks.assets();
                case "royals","royalsice" -> new RoyalChecks(new Scenario(server,w)).check();
                case "crownDesk" -> RoyalDeskChecks.run(new Scenario(server,w));
                case "crownPact","crownTruce","crownPeace" -> DiplomaticWorld.run(new Scenario(server,w),phase);
                case "crownLand","crownLandice" -> new CrownOrders(new Scenario(server,w)).land();
                case "crownTax","crownTaxice" -> new CrownOrders(new Scenario(server,w)).accounts();
                case "crownWrits","crownWritsice" -> new CrownOrders(new Scenario(server,w)).writs();
                case "crownReview","crownReviewice" -> new CrownOrders(new Scenario(server,w)).review();
                case "crownService","crownServiceice" -> new CrownOrders(new Scenario(server,w)).service();
                case "crownArmy","crownArmyice" -> new ArmyWorld(new Scenario(server,w)).field();
                case "crownMarch","crownMarchice" -> new ArmyWorld(new Scenario(server,w)).march();
                case "crownPosts" -> new ArmyWorld(new Scenario(server,w)).posts();
                case "crownDepart","crownReturning","crownHome" -> new ArmyWorld(new Scenario(server,w)).restart(phase);
                case "crownVacancy","crownDeputy","crownAccession","crownReopen" -> ThroneWorld.run(new Scenario(server,w),phase);
                case "regicide","regicideice" -> new RegicideWorld(new Scenario(server,w)).cases();
                case "crownPlayer","crownPlayerice" -> RegicideWorld.player(new Scenario(server,w));
                case "scale","scaleice" -> RealmScale.run(new Scenario(server,w));
                case "atlas","atlasice" -> FullAtlas.run(new Scenario(server,w));
                case "yielding","yieldingice" -> YieldChecks.run(new Scenario(server,w));
                case "capitalFresh","capitalBeds" ->
                    CapitalChecks.run(new Scenario(server,w),phase);
                case "capitalTravel","capitalTravelice" -> CapitalTravel.run(new Scenario(server,w));
                case "towns","townsice" -> TownChecks.run(new Scenario(server,w),phase);
                case "obstruct","resumeTown","completedTown" -> TownChecks.run(new Scenario(server,w),phase);
                case "claims","claimsice" -> ClaimChecks.run(new Scenario(server,w),phase);
                case "claimsLight","claimsUndo","claimsFree","claimsClosed" -> ClaimChecks.run(new Scenario(server,w),phase);
                case "notices","noticesice" -> Notices.run(new Scenario(server,w));
                case "ownerOrders","ownerOrdersice" -> OwnerOrders.run(new Scenario(server,w));
                case "netherBorder","netherBorderice" -> LossAndWork.run(new Scenario(server,w),phase);
                case "vacancyStart","vacancyDue","vacancyClosed" -> LossAndWork.run(new Scenario(server,w),phase);
                case "auditSites","auditSitesice" -> SitesAndEdits.run(new Scenario(server,w),phase);
                case "editsBefore","editsAfter","editsClosed" -> SitesAndEdits.run(new Scenario(server,w),phase);
                case "walls","wallsice" -> Walls.run(new Scenario(server,w));
                case "cargo","cargoice" -> CargoChecks.run(new Scenario(server,w));
                case "cut","sign","deliver","receipt" -> CargoChecks.restart(new Scenario(server,w),phase);
                case "routes","routesice" -> CargoRoutes.run(new Scenario(server,w));
                case "crew","crewice" -> MigrationChecks.run(new Scenario(server,w));
                case "departed","returned","arrive","arrived" -> MigrationChecks.restart(new Scenario(server,w),phase);
                case "types","guard0","guard1","guard2","all0","noBackup0","sites0","sites1","sites2" -> BookChecks.verify(new Scenario(server,w),phase);
                case "debit","verdict","closed" -> LossChecks.restart(new Scenario(server,w),phase);
                case "loss","lossice" -> LossChecks.run(new Scenario(server,w),false);
                case "full" -> runSuite(server,w);
                case "border","borderice" -> new FrontierWorld(new Scenario(server,w)).run();
                default -> {
                    if(!phase.startsWith("world"))throw new IllegalArgumentException(phase);
                    new WorldChecks(server,w).run(phase);
                }
            }
            server.stopServer();
            say("FINISHED");System.exit(0);
        }catch(Throwable e){e.printStackTrace();say("FAILED "+e);System.exit(4);}
    }
    static void runSuite(GameTestServer server,ServerLevel w)throws Exception{new Scenario(server,w).checkAll();}
}
