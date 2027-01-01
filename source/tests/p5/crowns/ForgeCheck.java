package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraftforge.server.loading.ServerModLoader;

public final class ForgeCheck {
    static void ok(boolean condition,String why){if(!condition)throw new AssertionError(why);}
    public static void run(){
        try{
            ok(Boolean.getBoolean("java.awt.headless")&&Path.of("").toAbsolutePath()
                .equals(Path.of(System.getProperty("check.where"))),"server test fixture");
            SharedConstants.tryDetectVersion();Bootstrap.bootStrap();Bootstrap.validate();ServerModLoader.load();
            var arena=Path.of(System.getProperty("check.sandbox"));
            var access=LevelStorageSource.createDefault(arena).createAccess("court");
            var packs=ServerPacksSource.createPackRepository(access);
            var batch=List.of(new GameTestBatch("regression",List.of(new TestFunction("regression","markets","empty",1200,0L,true,h->h.succeed())),null,null));
            var server=GameTestServer.create(Thread.currentThread(),access,packs,batch,new BlockPos(0,6,0));
            ok(server.initServer(),"GameTestServer init");
            if("crownAuthority".equals(System.getProperty("check.phase")))AuthorityChecks.run(server.overworld(),access.createPlayerStorage());
            else if("crownRider".equals(System.getProperty("check.phase")))AerieChecks.run(server.overworld(),true);
            else test(server.overworld(),Boolean.getBoolean("check.ice"));
            server.stopServer();
            System.out.println("CHECK FINISHED");
            System.exit(0);
        }catch(Throwable e){e.printStackTrace();System.exit(4);}
    }
    private static void test(ServerLevel w,boolean ice) throws Exception{
        ok(Accession.eggs()==ice,"soft dependency visibility");
        for(int k=1;k<=3;k++)ok((Accession.egg(k)!=Items.AIR)==ice,"egg registry "+k);
        ok(Accession.egg(-1)==Items.AIR&&Accession.egg(4)==Items.AIR,"unknown eggs");
        ok(!Accession.approved(w)&&!Accession.waiting(w),"no fabricated prompt in legacy lobby");
        var id=UUID.randomUUID();var who=UUID.randomUUID();
        var state=Accession.decode(Accession.encode(45,id,null,null),45);
        state.player=who;state.ticket=33;
        for(int h=0;h<8;h++)for(int g=0;g<4;g++){
            var c=new Expanse.Founding(h,ice?3:0,g,5,2,0);
            var q=new Accession.Choice(33,h,c.egg,g,c.style,2,0);
            ok(Accession.accepts(state,who,q,255,ice),"legitimate selection");
            ok(!Accession.accepts(state,who,q,255^(1<<h),ice)&&!Accession.accepts(state,id,q,255,ice),"mask and sender");
            var accepted=Accession.decode(Accession.encode(45,id,who,c),45);
            ok(accepted.choice.same(c)&&!Accession.accepts(accepted,who,q,255,ice),"one signature per world");
            var m=new Expanse();
            m.found(c);
            ok(m.realms[0].government==Expanse.Government.values()[g]&&m.realms[0].home==40&&m.realms[0].treasury==22,"tiers");
            ok(m.original(0)==h&&m.capital(0)==h*3&&m.ownerOf(h*3)==0&&m.ownerOf(0)==h,"capital ownership");
            for(int i=0;i<8;i++)ok(m.original(m.original(i))==i,"proper permutation");
            for(int i=0;i<8;i++)for(int j=i+1;j<8;j++)
                ok(m.foes(i,j)==Crown.foes(m.original(i),m.original(j)),"initial relations");
            int farm=h==0?3:h;
            var hubs=List.of(new Survey.Hub(farm,2500,10,303,0),new Survey.Hub(farm,3200,10,39,1));
            Outfarm.appoint(m,id,hubs);
            var village=m.realms[m.original(farm)];
            for(int t=1;t<=8;t++){
                m.turn=t;village.outfarm.step(village,t,x->false);
            }
            ok(village.outfarm.last==8&&village.outfarm.logs>0&&village.outfarm.blocks>0,"selected country's delivery");
            ok(village.outfarm.initialTrees==(farm==1||farm==4?1408:1152)&&
               village.outfarm.initialStone==(farm==2||farm==7?1344:1024),"village resources remain regional");
            if(h!=0){
                for(int kind=0;kind<3;kind++){
                    Site site=new Site(h,kind,50,65,50,0,kind==0?1:2,true);
                    var posts=Blueprint.forSite(site).posts;
                    for(int i=0;i<posts.size();i++){
                        int slot=20*site.key()+i;
                        ok(Army.address(slot)&&m.homePost(slot),"home slot "+slot);
                        m.army.enlist(UUID.randomUUID(),slot,posts.get(i).role(),50+i,65,50,20);
                    }
                }
                ok(m.army.roll.size()==17,"full ruling garrison "+m.army.roll.size());
            }
            m.validate();
            var ledger=new Ledger();ledger.sim=m;
            var restored=Ledger.read(ledger.save(new net.minecraft.nbt.CompoundTag())).sim;
            ok(restored.founding.same(c)&&restored.realms[0].government==m.realms[0].government,"round trip");
        }
        for(var q:List.of(new Accession.Choice(32,0,0,0,0,0,0),new Accession.Choice(33,8,0,1,1,1,1),
            new Accession.Choice(33,0,4,0,0,0,0),new Accession.Choice(33,0,0,4,0,0,0),
            new Accession.Choice(33,2,0,0,8,0,0),new Accession.Choice(33,2,0,0,0,-1,0),
            new Accession.Choice(33,2,0,0,0,0,255))){
            ok(!Accession.accepts(state,who,q,255,ice),"untrusted settings");
        }
        ok(!Accession.accepts(state,who,new Accession.Choice(33,2,1,0,0,0,0),255,false),"reject egg without IAF");
        DominionChecks.run(w);
        CampChecks.run(w);
        TerritoryChecks.run(w);
        StandardChecks.run(w);
        CustodyChecks.run(w);
        MountChecks.run(w,ice);
        AerieChecks.run(w,ice);
        AlarmChecks.run(w);
        FirstDaysChecks.run(w,ice);
        System.out.println("CHECK signed charters, 8 origins x 4 governments, replay, tiers, ledger and egg registry ice="+ice);
    }
}
