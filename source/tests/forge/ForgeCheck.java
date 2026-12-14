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
            if(!phase.equals("legacy"))say("Registry "+Crown.of(1).name()+" actual pricing interface "+Quote.class.isAssignableFrom(net.minecraft.world.item.trading.MerchantOffer.class));
            var tests=List.of(new GameTestBatch("town",List.of(new TestFunction("town","line","empty",1200,0L,true,h->h.succeed())),null,null));
            var access=LevelStorageSource.createDefault(Path.of(System.getProperty("check.sandbox"))).createAccess("court");
            var packs=new PackRepository(PackType.SERVER_DATA,new ServerPacksSource());
            var server=GameTestServer.create(Thread.currentThread(),access,packs,tests,new BlockPos(0,6,0));
            if(!server.initServer())throw new AssertionError("server game test init");
            ServerLevel w=server.overworld();say("Test world loaded at "+w.getSeed());
            switch(phase){
                case "capital120","empty120","unclear120" -> Capital.write(new Scenario(server,w),phase);
                case "capitalRace","capitalFresh","capitalBeds","capitalRead","capitalWait","capitalAgain","capitalEmpty","capitalUnclear" ->
                    CapitalChecks.run(new Scenario(server,w),phase);
                case "capitalOld" -> Capital.prior(new Scenario(server,w));
                case "capitalTravel","capitalTravelice" -> CapitalTravel.run(new Scenario(server,w));
                case "priorTown" -> BlockedTown.prior(new Scenario(server,w));
                case "towns","townsice" -> TownChecks.run(new Scenario(server,w),phase);
                case "obstruct","resumeTown","completedTown" -> TownChecks.run(new Scenario(server,w),phase);
                case "priorClaims" -> ClaimFixture.old(new Scenario(server,w),phase);
                case "claims","claimsice" -> ClaimChecks.run(new Scenario(server,w),phase);
                case "claimsOld" -> ClaimFixture.old(new Scenario(server,w),phase);
                case "claimsRead" -> ClaimChecks.run(new Scenario(server,w),phase);
                case "claimsLight","claimsUndo","claimsFree","claimsClosed" -> ClaimChecks.run(new Scenario(server,w),phase);
                case "priorNotice" -> NoticeCase.prior(new Scenario(server,w));
                case "notices","noticesice" -> Notices.run(new Scenario(server,w));
                case "ownerOrders","ownerOrdersice" -> OwnerOrders.run(new Scenario(server,w));
                case "priorAudit1" -> LossAndWork.run(new Scenario(server,w),phase);
                case "netherBorder","netherBorderice" -> LossAndWork.run(new Scenario(server,w),phase);
                case "vacancyStart","vacancyDue","vacancyClosed" -> LossAndWork.run(new Scenario(server,w),phase);
                case "priorAudit2" -> SitesAndEdits.run(new Scenario(server,w),phase);
                case "auditSites","auditSitesice" -> SitesAndEdits.run(new Scenario(server,w),phase);
                case "editsBefore","editsAfter","editsClosed" -> SitesAndEdits.run(new Scenario(server,w),phase);
                case "oldOrphan","orphanAfter" -> SitesAndEdits.run(new Scenario(server,w),phase);
                case "walls","wallsice" -> Walls.run(new Scenario(server,w));
                case "cargo","cargoice" -> CargoChecks.run(new Scenario(server,w));
                case "cut","sign","deliver","receipt" -> CargoChecks.restart(new Scenario(server,w),phase);
                case "routes","routesice" -> CargoRoutes.run(new Scenario(server,w));
                case "priorCrew" -> Migrants.compare(new Scenario(server,w));
                case "crewBefore" -> Migrants.previous(new Scenario(server,w));
                case "crew","crewice" -> MigrationChecks.run(new Scenario(server,w));
                case "crewRead","departed","returned","arrive","arrived" -> MigrationChecks.restart(new Scenario(server,w),phase);
                case "priorCargo" -> Farm.compare(new Scenario(server,w));
                case "priorTypes","types","guard0","guard1","guard2","all0","noBackup0","sites0","sites1","sites2" -> BookChecks.verify(new Scenario(server,w),phase);
                case "base121","read121","continue121" -> BaselineWorld.run(new Scenario(server,w),phase);
                case "debit","verdict","closed" -> LossChecks.restart(new Scenario(server,w),phase);
                case "priorLoss","loss","lossice" -> LossChecks.run(new Scenario(server,w),phase.equals("priorLoss"));
                case "legacy" -> OldWorld.write(w);
                case "upgrade","resume" -> Restart.verify(w,phase.equals("resume"));
                case "full" -> runSuite(server,w);
                case "before" -> BeforeFrontier.run(new Scenario(server,w));
                case "previous" -> ColdFrontier.previous(new Scenario(server,w));
                case "modern","reread" -> ColdFrontier.load(new Scenario(server,w),phase.equals("reread"));
                case "border","borderice" -> new FrontierWorld(new Scenario(server,w)).run();
                default -> throw new IllegalArgumentException(phase);
            }
            server.stopServer();
            say("FINISHED");System.exit(0);
        }catch(Throwable e){e.printStackTrace();say("FAILED "+e);System.exit(4);}
    }
    static void runSuite(GameTestServer server,ServerLevel w)throws Exception{new Scenario(server,w).checkAll();}
}
