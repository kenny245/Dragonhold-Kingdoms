package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.Expanse.*;

/** Three real, sequential game processes, sharing only an isolated save. */
final class ColdFrontier {
    private static Path expected(){
        return Path.of(System.getProperty("check.sandbox"),"identities.txt");
    }
    static void previous(Scenario a)throws Exception{
        var x=new FrontierWorld(a);x.prepare(X,Z,5);BeforeFrontier.begin(x);
        var t=x.town;var m=x.m;
        t.stage=6;
        var plan=Charter.plan(t);var site=Charter.base(t);
        for(int k=1;k<=6;k++){
            for(var item:plan.phases.get(k))
                if(x.f.works.place(t,item,site.at(item.x(),item.y(),item.z()))<0)throw new AssertionError("1.2.0 build");
            t.made=k;
        }
        x.populationPulse(5);
        var survivors=new ArrayList<String>();int n=0;
        for(var entity:x.w.getAllEntities())if(entity instanceof Villager v&&v.isAlive()){
            n++;
            int ix=v.getPersistentData().getInt("DragonholdSettler");
            if(ix>=522){x.kill(v);v.discard();}
            else{
                v.setVillagerXp(20+ix-520);v.getOffers().get(0).increaseUses();
                if(ix==520)v.moveTo(X+43,Y,Z,0,0);
                survivors.add(ix+" "+v.getUUID());
            }
        }
        x.expect(n==6&&survivors.size()==2,"1.2.0 six occupants and two survivors");
        Files.write(expected(),survivors);
        t.stageAtFall=6;t.fallenAt=19;t.residents=10;m.recovered=1;
        var b=x.war();b.gone=2;b.foes=1;b.start=45;b.arrival=48;b.finish=55;
        var flags=(int[])b.getClass().getField("field").get(b);flags[0]=15;flags[1]=7;
        var j=new Journey();j.house=1;j.role=2;j.base=1;j.amount=20;j.start=45;j.arrival=49;j.finish=57;
        j.fromX=X;j.fromZ=Z;j.toX=X;j.toZ=Z+44;m.journeys.add(j);
        var stuck=new Town();stuck.id=2;stuck.builder=stuck.occupier=3;stuck.x=1120;stuck.z=Z;
        stuck.y=Y-1;stuck.base=Y;stuck.name="旧营";stuck.made=0;stuck.stage=1;stuck.surveyed=true;
        stuck.frozen=true;stuck.reason="玩家施工";stuck.residents=4;
        var cell=Charter.plan(stuck).phases.get(1).get(0);
        stuck.protect(cell.x(),cell.z());m.towns.add(stuck);x.f.ledger.occupied.set(stuck.tile());
        var pioneers=new Town();pioneers.id=3;pioneers.builder=pioneers.occupier=3;
        pioneers.name="迁徙中";pioneers.x=1440;pioneers.z=Z;pioneers.y=Y-1;pioneers.ax=1376;pioneers.az=Z;
        pioneers.stage=0;pioneers.turns=49;pioneers.due=53;pioneers.residents=4;m.towns.add(pioneers);
        m.validate();x.f.changed();x.w.getDataStorage().save();
        say("old 1.2.0 save: 2 living, 4 missing; 1 stuck camp; siege 2/7 lost; journey inbound");
    }
    private static void travellers(FrontierWorld x)throws Exception{
        var list=Files.readAllLines(expected());
        for(String line:list){
            var fields=line.split(" ");var id=UUID.fromString(fields[1]);
            var v=(Villager)x.w.getEntity(id);
            x.expect(v!=null&&v.isAlive(),"surviving identity "+fields[0]);
            x.expect(v.getVillagerXp()==20+Integer.parseInt(fields[0])-520&&v.getOffers().get(0).getUses()==1,
                "trades survived restart");
        }
    }
    static void awaitResidents(FrontierWorld x,int count)throws Exception{
        // Manually driving the fixture also requires integrating asynchronous chunk entities.
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==net.minecraft.world.level.entity.PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(net.minecraft.world.level.entity.PersistentEntitySectionManager<?>)field.get(x.w);
            // This fixture never runs a dedicated server's ticking loop. Mark the
            // already loaded test parcels as entity-ticking and let vanilla integrate its own NBT.
            for(int dx=-3;dx<=3;dx++)for(int z=-3;z<=3;z++)
                manager.updateChunkStatus(new net.minecraft.world.level.ChunkPos((X>>4)+dx,(Z>>4)+z),net.minecraft.world.level.entity.Visibility.TICKING);
            long deadline=System.nanoTime()+9_000_000_000L;
            x.a.server.managedBlock(()->{
                manager.tick();
                return x.residents(false).size()>=count||System.nanoTime()>=deadline;
            });
            x.expect(x.residents(false).size()==count,"vanilla entity NBT integrated before first census");
        }
    }
    static void load(Scenario a,boolean resume)throws Exception{
        var x=new FrontierWorld(a);x.prepare(X,Z,5);
        a.join();x.watch=a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
        x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();var m=x.m;
        // GameTest resets the world's mob rule on every initServer(), including
        // reopens. Restore the same normal-difficulty scenario used for departure.
        say("initial world policy "+x.w.getDifficulty()+" spawn="+x.w.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING));
        a.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        x.w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(true,a.server);
        a.tableTime(resume?25340:15400);x.hero.moveTo(X-30,Y,Z,0,0);
        awaitResidents(x,resume?6:2);
        var c=x.watch.book;
        c.index.check(x.w,c);
        var fld=ResidentIndex.class.getDeclaredField("pending");fld.setAccessible(true);
        var pending=(FutureTask<?>)fld.get(c.index);
        if(pending!=null){pending.get(45,TimeUnit.SECONDS);c.index.check(x.w,c);}
        say("index "+c.occupied(1)+" active "+x.residents(false).size()+" expected "+(resume?6:2));
        x.expect(!c.unknown()&&!c.unverified,"legacy resident index");
        x.expect(x.town!=null&&m.towns.size()==3&&x.town.made==6,"old structures retained");
        var migrants=m.town(3);
        x.expect(migrants.stage==0&&migrants.residents==4&&migrants.escortLosses==0,"legacy journey predates escort masks");
        var atlas=x.visible();
        x.expect(Arrays.stream(atlas.realms).allMatch(r->r.delivery!=null),"old treasuries can open the battle report");
        travellers(x);
        if(!resume){
            x.expect(c.occupied(1)==2,"dead slots reopened only");
            var b=m.battle(9);
            x.expect(b!=null&&b.remaining(0)==5&&b.remaining(1)==2&&b.line(0,true)!=0,"appearance flags are not deaths");
            m.standDown("停战");
            x.expect(m.realms[2].loss==2&&m.realms[1].loss==1,"legacy loss accounting");
            x.populationPulse(6);x.people(6);travellers(x);
            var j=m.journeys.get(0);
            x.expect(j.id!=0&&j.load==20,"old journey adopted");
            x.f.workers.caravan(j);
            var courier=new ArrayList<Pioneer>();
            for(var e:x.w.getAllEntities())if(e instanceof Pioneer u&&u.journey==j.id&&u.isAlive())courier.add(u);
            x.expect(courier.size()==2,"upgraded cargo has two carriers: "+courier.size()+" @"+Frontier.ground(x.w,X,Z+39));
            x.kill(courier.get(0));x.expect(j.survivors()==1,"lost a carrier");
            courier.get(1).setHealth(8);
            var current=x.war();current.id=10;m.nextWar=11;current.start=47;current.arrival=50;current.local=8;
            x.hero.moveTo(X-20,Y+1,Z+18,0,0);x.deploy(current);
            var front=x.unit(0);
            x.expect(front.size()==4,"live siege before crossing process boundary");
            var officer=front.get(0);officer.setHealth(6);x.kill(front.get(1));x.f.checkMarches();
            x.expect(current.gone==1&&m.realms[2].loss==3,"one further actual loss");
            Files.writeString(expected().resolveSibling("survivors.txt"),officer.getUUID()+" "+courier.get(1).getUUID());
            var stuck=m.town(2);x.prepare(stuck.x,Z,3);
            x.hero.moveTo(stuck.x-13,Y,Z,0,0);
            for(int dx=-10;dx<=10;dx++)for(int dz=-10;dz<=10;dz++)
                x.w.setBlock(new BlockPos(stuck.x+dx,Y-1,Z+dz),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            x.f.buildNext(x.w.getGameTime());
            x.expect(!stuck.frozen&&stuck.cursor>0,"old camp physically resumes");
            say("upgrade: 2 survivors with offers, 4 replaced, work resumed, 1 carrier lost");
        }else{
            var saved=Files.readString(expected().resolveSibling("survivors.txt")).split(" ");
            var current=m.battle(10);
            x.expect(m.wars.size()==1&&current!=null&&m.withdrawn==1&&m.realms[2].loss==3,"exact charge on process restart");
            x.hero.moveTo(X-20,Y+1,Z+18,0,0);x.deploy(current);
            var group=x.unit(0);
            x.expect(group.size()==4&&current.gone==1&&current.remaining(0)==6&&group.stream().noneMatch(u->u.member==1),
                "exactly one dead slot and one existing reserve called forward");
            x.expect(group.get(0).getUUID().toString().equals(saved[0])&&group.get(0).getHealth()==6,"real siege identity and injury survived process exit");
            m.standDown("停战");x.f.muster.recall();
            x.expect(m.wars.isEmpty()&&m.realms[2].loss==3&&m.withdrawn==2,"withdrawal does not charge again");
            say("cold restart: living officer HP=6, previous death absent, original rear filled one vacancy");
            x.expect(!m.town(2).frozen&&m.town(2).cursor>0,"repaired camp remains repaired");
            x.populationPulse(4);x.people(6);travellers(x);
            var j=m.journeys.get(0);x.expect(j.survivors()==1&&j.carrying()==10,"one carrier after process restart");
            x.f.workers.caravan(j);var carriers=new ArrayList<Pioneer>();
            for(var u:x.w.getAllEntities())if(u instanceof Pioneer p&&p.journey==j.id&&p.isAlive())carriers.add(p);
            x.expect(carriers.size()==1&&carriers.get(0).getUUID().toString().equals(saved[1])&&carriers.get(0).getHealth()==8,"one original injured carrier survived exit");
            int end=j.finish;var geo=OldWorld.geo();
            while(m.turn<=end+2)m.advance(geo,q->false,false);
            x.expect(m.realms[1].received==10&&m.journeys.isEmpty(),"exactly one half shipment after real exit");
            say("restart: 6 distinct residents, old offers intact, surviving carrier HP=8, exact 10 units once, no repeated casualty");
        }
        x.f.changed();x.w.getDataStorage().save();
    }
}
