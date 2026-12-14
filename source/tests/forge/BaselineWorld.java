package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** The first process runs against the SHA-pinned v1.2.1 release. Reopen
 * twice under the candidate; never reuse the legacy JVM or a real save. */
final class BaselineWorld {
    static void run(Scenario a,String phase)throws Exception{
        var x=new FrontierWorld(a);x.prepare(X,Z,5);
        var info=Path.of(System.getProperty("check.sandbox"),"cp121.txt");
        boolean initial=phase.equals("base121"),finish=phase.equals("continue121");
        if(initial){
            x.establish();
            var resident=x.residents(false).get(0);
            resident.setVillagerXp(29);resident.getOffers().get(0).increaseUses();
            var t=new Expanse.Town();
            t.id=2;t.x=X+256;t.z=Z;t.y=Y-1;t.base=Y;t.surveyed=true;t.stage=1;
            t.builder=t.occupier=2;t.name="旧营";t.residents=4;
            x.m.towns.add(t);x.prepare(t.x,t.z,4);
            for(int k=-10;k<=10;k++)for(int l=-10;l<=10;l++)
                x.w.setBlock(new net.minecraft.core.BlockPos(t.x+k,Y-1,t.z+l),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            var plan=Charter.plan(t);var site=Charter.base(t);
            for(int k=0;k<11;k++){
                var cell=plan.phases.get(1).get(k);
                x.expect(x.f.works.place(t,cell,site.at(cell.x(),cell.y(),cell.z()))>=0,"legitimate earlier job");
                t.cursor++;
            }
            var b=x.war();b.x=X;b.z=Z+39;b.force=10;b.local=8;
            x.hero.moveTo(X-13,Y,Z+31,0,0);x.deploy(b);
            var front=x.unit(0);x.expect(front.size()==3,"vanguard");
            front.get(1).setHealth(7);x.kill(front.get(0));
            var j=x.mission();x.town.stage=6;
            j.fromX=X+10;j.toX=X+20;j.fromZ=j.toZ=Z+36;
            x.f.workers.caravan(j);var crew=x.travellers();
            x.expect(crew.size()==2,"carriers");
            crew.get(1).setHealth(8);x.kill(crew.get(0));x.f.checkMarches();
            var who=a.hero.getUUID();
            var c=x.watch.court;c.book.ruler=who;
            var direct=new Justice.Testimony(who,Scenario.capital,0,4,"商人",x.w.getGameTime()).add(true,true,false,true);
            direct.tell(new UUID(9L,6L),true);
            c.law.report(direct,Scenario.capital,true,List.of(Scenario.capital,Scenario.village),e->{});
            var witness=new Justice.Testimony(who,Scenario.port,900,750,"斥候",x.w.getGameTime()).add(false,true,false,true);
            witness.tell(new UUID(14L,21L),false);
            c.law.report(witness,Scenario.port,false,List.of(Scenario.port),e->{});c.dirty();
            Files.write(info,List.of(resident.getUUID().toString(),front.get(1).getUUID().toString(),crew.get(1).getUUID().toString()));
            say("CP1 v1.2.1 wrote 6 homes, partial works, wounded army and caravan, warrant and testimony");
        }else{
            a.join();x.watch=a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
            x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();
            a.server.setDifficulty(Difficulty.NORMAL,true);
            x.w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,a.server);
            a.tableTime(10800);x.hero.moveTo(X-13,Y,Z+31,0,0);
            ColdFrontier.awaitResidents(x,6);
            var ids=Files.readAllLines(info);
            x.people(6);var resident=x.residents(false).get(0);
            x.expect(resident.getUUID().toString().equals(ids.get(0))&&resident.getVillagerXp()==29&&resident.getOffers().get(0).getUses()==1,"resident identity and trades");
            var b=x.m.battle(9);var j=x.m.journey(4);var t=x.m.town(2);
            x.expect(b!=null&&b.gone==1&&b.chargedA==1&&x.m.realms[2].loss==1&&b.remaining(0)==9,"march roster");
            x.expect(t.cursor==11&&t.made==0&&t.stage==1&&t.hold==0,"valid cursor retained");
            x.deploy(b);var troops=x.unit(0);
            x.expect(troops.size()==2&&troops.get(0).getUUID().toString().equals(ids.get(1))&&troops.get(0).getHealth()==7,"marching injuries");
            x.expect(j.survivors()==1&&j.carrying()==10,"surviving freight");
            x.f.workers.caravan(j);var crew=x.travellers();
            x.expect(crew.size()==1&&crew.get(0).getUUID().toString().equals(ids.get(2))&&crew.get(0).getHealth()==8,"carrier identity");
            var c=x.watch.court;var who=a.hero.getUUID();
            x.expect(c.law.grade(who,1,3,10800)==Justice.WANTED&&c.law.waiting(who,5)==1&&c.law.knownCourier(new UUID(14L,21L)),"court register");
            if(finish){
                x.prepare(t.x,t.z,4);x.hero.moveTo(t.x-14,Y,Z,0,0);
                x.f.buildNext(x.w.getGameTime());
                x.expect(t.cursor>11&&!t.frozen,"advance original construction");
                c.law.advance(60000,c.map.sites.values(),e->{});
                x.expect(c.law.waiting(who,5)==0&&c.law.peek(who,5)!=null&&c.law.grade(who,1,4,60000)==Justice.WANTED,"warrant and testimony continue");
                x.m.standDown("停战");
                for(int i=0;i<4;i++)x.m.advance(x.f.geo,key->false,false);
                x.expect(x.m.realms[1].received==10&&x.m.realms[2].loss==1&&x.m.journeys.isEmpty(),"one deposit and one loss");
            }
            say("CP1 1.2.1 upgrade "+phase+" PASS same residents, works, soldiers, freight, reports");
        }
        x.f.changed();x.w.getDataStorage().save();
    }
}
