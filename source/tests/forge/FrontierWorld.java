package realm.kingdoms;

import java.util.*;
import java.io.*;
import java.lang.reflect.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Unit;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Expanse.*;

final class FrontierWorld {
    static final int X=864,Z=800,Y=64;
    final Scenario a;
    final ServerLevel w;
    final ServerPlayer hero;
    Watch watch;
    Frontier f;
    Expanse m;
    Town town;
    int cases;
    FrontierWorld(Scenario a){this.a=a;w=a.w;hero=a.hero;}
    void expect(boolean ok,String name){a.ok(ok,name);}
    static void put(Object who,String name,Object value)throws Exception{
        var field=who.getClass().getDeclaredField(name);field.setAccessible(true);field.set(who,value);
    }
    void prepare(int x,int z,int range){
        var cp=new ChunkPos(new BlockPos(x,Y,z));
        w.getChunkSource().addRegionTicket(TicketType.START,cp,range,Unit.INSTANCE);
        for(int dx=-range;dx<=range;dx++)for(int dz=-range;dz<=range;dz++)w.getChunk(cp.x+dx,cp.z+dz);
    }
    void base()throws Exception{
        for(var e:w.getAllEntities())if(Court.citizen(e))a.made.add(e);
        a.reset();watch=a.watch;
        var ledger=Ledger.get(w);ledger.sim=new Expanse();
        ledger.wild.set(0,512*512);ledger.occupied.clear();
        f=new Frontier(watch,w);put(watch,"frontier",f);
        expect(Watch.border(w)==f,"fixture border");
        m=f.sim;
        w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,a.server);
        town=new Town();
        town.id=1;town.x=X;town.z=Z;town.y=Y-1;town.base=Y;town.surveyed=true;
        town.name="试验边镇";town.stage=1;town.occupier=town.builder=1;
        town.residents=10;town.peace=300;town.claimed=true;
        m.turn=50;m.clock=w.getGameTime();m.towns.add(town);
        for(var r:m.realms){r.next=1000;r.nextMission=1000;}
        hero.moveTo(X-14+.5,Y+1,Z+.5,0,0);
        watch.postBudget=3;watch.settleBudget=2;
        expect(Watch.loaded(w,new BlockPos(X,Y,Z),36),"fixture arena");
        f.watch.court.map.refresh();
    }
    void pass(int ticks){a.after(ticks);}
    void place(BlockPos at,BlockState next){
        var previous=BlockSnapshot.create(w.dimension(),w,at);
        w.setBlock(at,next,Masonry.FLAGS);
        MinecraftForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(previous,w.getBlockState(at.below()),hero));
        f.ledger.claims.finish(w);
    }
    void take(BlockPos at){
        MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(w,at,w.getBlockState(at),hero));
        w.setBlock(at,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        f.ledger.claims.finish(w);
    }
    BlockPos at(int x,int y,int z){return new BlockPos(X+x,Y+y,Z+z);}
    void terrain(){
        for(int x=-33;x<=34;x++)for(int z=-33;z<=44;z++){
            w.setBlock(at(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            for(int h=0;h<=2;h++)w.setBlock(at(x,h,z),Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        }
    }
    void saveAndReturn()throws Exception{
        var buffer=new ByteArrayOutputStream();
        NbtIo.writeCompressed(f.ledger.save(new CompoundTag()),buffer);
        for(var e:w.getAllEntities())if(Human.crew(e)||Human.guard(e))a.made.add(e);
        for(var e:a.made)if((Human.crew(e)||Human.guard(e))&&!e.isRemoved())e.discard();
        var loaded=Ledger.read(NbtIo.readCompressed(new ByteArrayInputStream(buffer.toByteArray())));
        w.getDataStorage().set("dragonkingdoms_frontier",loaded);
        a.join();watch=a.watch;
        f=new Frontier(watch,w);put(watch,"frontier",f);m=f.sim;town=m.town(1);watch.postBudget=3;
        cRefresh();
    }
    void cRefresh(){watch.court.map.refresh();}
    void construction()throws Exception{
        base();terrain();
        var plan=Charter.plan(town);var first=plan.phases.get(1).get(0);
        var step=Charter.base(town).at(first.x(),first.y(),first.z());
        place(step,Blocks.TORCH.defaultBlockState());
        expect(f.ledger.claims.at(w,step),"real placement event");
        f.buildNext(w.getGameTime());
        expect(town.frozen&&town.cursor==0,"do not replace torch");
        saveAndReturn();
        expect(town.frozen&&f.ledger.claims.at(w,step),"claim persists");
        take(step);pass(90);
        expect(!f.ledger.claims.at(w,step),"removal releases claim");
        var deep=step.below(13);w.setBlock(deep,Blocks.STONE.defaultBlockState(),Masonry.FLAGS);
        take(deep);expect(f.ledger.claims.at(w,deep),"lower edit recorded separately");
        f.buildNext(w.getGameTime());
        expect(!town.frozen&&town.cursor>0&&w.isEmptyBlock(deep),"safe resume over the mine");
        base();terrain();
        town.frozen=true;town.reason="玩家施工";town.protect(first.x(),first.z());f.ledger.occupied.set(town.tile());
        f.buildNext(w.getGameTime());
        expect(!town.frozen&&town.cursor>0,"1.2 legacy column revalidation");
        base();terrain();
        place(step,Blocks.CHEST.defaultBlockState());var chest=(ChestBlockEntity)w.getBlockEntity(step);
        chest.setItem(7,new ItemStack(Items.EMERALD,13));
        f.buildNext(w.getGameTime());pass(120);f.buildNext(w.getGameTime());
        expect(town.frozen&&town.cursor==0&&w.getBlockEntity(step)==chest&&chest.getItem(7).getCount()==13,"preserve full chest");
        chest.clearContent();take(step);place(step,Blocks.OAK_LOG.defaultBlockState());
        pass(80);f.buildNext(w.getGameTime());
        expect(town.frozen&&w.getBlockState(step).is(Blocks.OAK_LOG),"player wood protected even if natural-looking");
        take(step);pass(80);
        hero.moveTo(step.getX()+.5,step.getY(),step.getZ()+.5,0,0);
        f.buildNext(w.getGameTime());
        expect(!town.frozen&&town.hold==OBSTRUCTED&&town.blockedAt==0&&town.cursor==0,"body temporarily blocking");
        hero.moveTo(X-10,Y,Z,0,0);pass(1);f.buildNext(w.getGameTime());
        expect(town.hold==OPEN&&town.blockedAt==-1&&town.cursor>0,"released when body moves");
        if(Boolean.getBoolean("check.ice")){
            base();terrain();
            var kind=ForgeRegistries.ENTITIES.getValue(ResourceLocation.tryParse("iceandfire:fire_dragon"));
            var dragon=(Mob)kind.create(w);dragon.setNoAi(true);dragon.moveTo(X+11,Y,Z,0,0);
            expect(w.addFreshEntity(dragon),"dragon in real construction area");
            f.buildNext(w.getGameTime());
            expect(town.hold==DRAGON&&town.blockedAt==-2&&town.cursor==0,"dragon hazard");
            dragon.discard();pass(20);f.buildNext(w.getGameTime());
            expect(town.hold==OPEN&&town.cursor>0,"dragon leaves");
        }
        say("construction: real edits, NBT, frozen legacy, torch, mine, chest, timber, occupants and recovery passed");
    }
    void roads()throws Exception{
        base();terrain();
        town.stage=town.made=5;
        var corner=at(27,0,6);
        place(corner,Blocks.BARREL.defaultBlockState());
        f.ledger.occupied.set(town.tile());town.culdesac=true;
        f.causeway.build(town);
        expect(town.lane==28&&!town.culdesac&&w.getBlockState(corner).is(Blocks.BARREL),"corner and stale culdesac do not close lane");
        var stop=at(0,0,29);
        place(stop,Blocks.CHEST.defaultBlockState());
        var ch=(ChestBlockEntity)w.getBlockEntity(stop);
        ch.setItem(4,new ItemStack(Items.DIAMOND,4));
        f.causeway.build(town);
        expect(town.lane==28&&town.roadHold==PRIVATE&&ch.getItem(4).getCount()==4,"obstruction on actual road retained");
        ch.clearContent();take(stop);pass(81);f.causeway.build(town);
        expect(town.lane==29&&town.roadHold==OPEN,"resume after repair");
        take(corner);say("access roads: distant corner, chest, old halted road and repair passed");
    }
    void kill(LivingEntity target){
        target.invulnerableTime=0;
        expect(target.hurt(DamageSource.OUT_OF_WORLD,200),"real mortality");
        pass(1);expect(target.isDeadOrDying(),"actual death");
    }
    Battle war(){
        var b=new Battle();b.id=9;b.attacker=2;b.defender=1;b.destination=1;b.x=X-9;b.z=Z;
        b.start=50;b.arrival=53;b.finish=56;b.force=7;b.local=3;
        m.wars.add(b);m.nextWar=10;m.realms[2].men=18;m.realms[1].men=16;
        return b;
    }
    void deploy(Battle b){
        for(int i=0;i<5;i++){watch.postBudget=3;f.muster.deploy(b);f.checkMarches();}
        expect(watch.active.size()<=Watch.MAX,"keep active budget");
    }
    List<Human> unit(int side){
        return watch.active.values().stream().filter(r->r.campaign>0&&r.company==side&&r.isAlive()&&!r.isRemoved())
            .sorted(Comparator.comparingInt(r->r.member)).toList();
    }
    void dispatch()throws Exception{
        var invoke=Watch.class.getDeclaredMethod("dispatch");invoke.setAccessible(true);invoke.invoke(watch);
    }
    void marching()throws Exception{
        base();terrain();
        var b=war();deploy(b);
        expect(unit(0).size()==3,"vanguard of three");
        var victim=unit(0).get(0);var surv=unit(0).get(1);
        surv.setHealth(7);f.checkMarches();
        var uid=surv.getUUID();kill(victim);
        MinecraftForge.EVENT_BUS.post(new LivingDeathEvent(victim,DamageSource.OUT_OF_WORLD));pass(1);
        expect(b.gone==1&&m.realms[2].loss==1,"one loss, not two");
        for(int i=0;i<4;i++)deploy(b);
        expect(unit(0).size()==2&&!b.alive(0,0),"no road refill");
        saveAndReturn();b=m.battle(9);deploy(b);
        expect(unit(0).size()==2&&unit(0).get(0).getUUID().equals(uid)&&unit(0).get(0).getHealth()==7,"identity and wounds on load");
        for(var r:unit(0))kill(r);
        deploy(b);expect(unit(0).isEmpty()&&b.gone==3,"dead vanguard stays dead");
        m.turn=b.arrival;deploy(b);
        expect(unit(0).size()==4&&unit(1).size()==3&&b.reserveCalled,"remaining four named reserves and three defenders");
        var front=unit(0).get(0);uid=front.getUUID();front.setHealth(5);front.tickCount=5600;
        f.checkMarches();dispatch();
        expect(front.isAlive()&&front.getHealth()==5,"old deployment cannot expire while watched");
        hero.moveTo(X-165,Y,Z,0,0);dispatch();
        expect(unit(0).isEmpty()&&b.gone==3&&b.foes==0,"stream out is not a casualty");
        hero.moveTo(X-14,Y,Z,0,0);deploy(b);
        expect(unit(0).size()==4&&unit(0).get(0).getUUID().equals(uid)&&unit(0).get(0).getHealth()==5,"stream in living ranks");
        saveAndReturn();b=m.battle(9);deploy(b);
        expect(unit(0).size()==4&&unit(0).get(0).getUUID().equals(uid)&&unit(0).get(0).getHealth()==5,"gate survives NBT");
        kill(unit(1).get(0));for(var r:unit(0))kill(r);
        deploy(b);expect(b.gone==7&&b.foes==1&&unit(0).isEmpty(),"no attacks after total loss");
        int paid=m.realms[2].loss;
        m.advance(f.geo,k->false,true);f.muster.recall();
        expect(m.realms[2].loss==7&&paid==7&&m.wars.isEmpty()&&town.occupier==1&&unit(1).isEmpty(),"routed army and no extra payment");
        say("vanguard, gate, elapsed 5600 ticks, stream, NBT and total defeat pass");
    }
    void standDown()throws Exception{
        base();terrain();var b=war();deploy(b);
        kill(unit(0).get(1));
        int food=m.realms[2].grain,coffers=m.realms[2].treasury;
        w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,a.server);
        f.checkMarches();
        expect(m.wars.isEmpty()&&m.withdrawn==1&&unit(0).isEmpty(),"rule change withdraws real units between rounds");
        expect(food==m.realms[2].grain&&coffers==m.realms[2].treasury&&m.realms[2].loss==1,"no refund or double charge");
        w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,a.server);
        saveAndReturn();
        expect(m.withdrawn==1&&m.lastCost.contains("归队 6")&&m.realms[2].loss==1,"terms kept after reload");
        b=war();deploy(b);
        a.server.setDifficulty(Difficulty.PEACEFUL,true);
        f.checkMarches();
        expect(m.wars.isEmpty()&&m.withdrawn==2&&unit(0).isEmpty()&&m.lastBattle.contains("和平"),"peaceful immediate stand down");
        a.server.setDifficulty(Difficulty.NORMAL,true);
        say("peace & doMobSpawning both withdraw without recharging pass");
    }
    Journey mission(){
        var j=new Journey();j.id=4;j.house=1;j.base=1;j.role=2;j.amount=20;j.load=20;
        j.fromX=X;j.fromZ=Z;j.toX=X+12;j.toZ=Z;j.start=48;j.arrival=50;j.finish=52;
        m.nextJourney=5;m.journeys.add(j);town.stage=4;
        return j;
    }
    List<Human> travellers(){
        List<Human> out=new ArrayList<>();
        for(var e:w.getAllEntities())if(e instanceof Human p&&p.crew()&&p.journey==4&&p.isAlive()&&!p.isRemoved())out.add(p);
        out.sort(Comparator.comparingInt(p->p.traveller));return out;
    }
    void shipment()throws Exception{
        for(int kind=0;kind<4;kind++){
            base();terrain();var j=mission();f.workers.caravan(j);
            expect(travellers().size()==2,"two travellers");
            var survivor=travellers().get(1);survivor.setHealth(6);f.checkMarches();
            if(kind!=0)kill(travellers().get(0));
            if(kind==2)kill(survivor);
            saveAndReturn();j=m.journey(4);
            if(kind==2)expect(j==null&&travellers().isEmpty(),"wiped-out caravan stays gone");
            else{
                f.workers.caravan(j);var crew=travellers();
                expect(crew.size()==(kind==0?2:1),"only live travellers return");
                var back=crew.get(crew.size()-1);
                expect(survivor.getUUID().equals(back.getUUID())&&back.getHealth()==6,"crew identity and health restored");
                if(kind==3){
                    hero.moveTo(back.getX()+1,Y,back.getZ(),0,0);hero.setShiftKeyDown(true);
                    expect(f.workers.recover(hero,back)&&j.salvaged!=0,"recover at casualty point");
                    expect(!f.workers.recover(hero,back),"no duplicate salvage");
                    hero.setShiftKeyDown(false);
                }
            }
            int expected=kind==2?0:kind==1?10:20;
            int start=m.realms[1].wood;
            for(int i=0;i<2;i++){m.advance(f.geo,k->false,false);start+=m.realms[1].woodNet;}
            expect(m.realms[1].received==expected&&m.realms[1].wood==start+expected,"correct physical delivery value");
            saveAndReturn();m.advance(f.geo,k->false,false);
            expect(m.realms[1].received==expected&&m.journeys.isEmpty(),"never paid twice");
            say("shipment "+kind+" verified "+expected+" : "+m.lastDelivery);
        }
    }
    void escort()throws Exception{
        base();terrain();town.stage=0;town.turns=50;town.due=53;town.ax=X-16;town.az=Z;
        hero.moveTo(X-14,Y,Z+6,0,0);
        f.workers.road(town);
        var group=watch.active.values().stream().filter(x->x.convoy==1).toList();
        expect(group.size()==3&&group.get(0).party[0]!=null,"migrant escort spawned");
        var r=group.stream().filter(q->q.duty()==1).findFirst().orElseThrow();
        var guest=r.party[0];
        var z=a.add(EntityType.ZOMBIE,7,4);z.moveTo(guest.getX()+1,Y,guest.getZ()+2,0,0);z.setTarget(guest);
        expect(r.opponent(z)&&r.canAttack(z),"visible migrant threatened");
        r.seek=0;w.tickNonPassenger(r);
        expect(r.getTarget()==z,"actual escort engages");
        z.moveTo(X+29,Y,Z+17,0,0);pass(1);w.tickNonPassenger(r);
        expect(!r.opponent(z)&&r.getTarget()==null,"no distant lure");
        r.idle=0;w.tickNonPassenger(r);expect(r.getTarget()==null&&r.convoy==1,"route preserved");
        kill(r);watch.active.remove(r.slot);watch.postBudget=3;f.workers.road(town);
        expect(!watch.active.containsKey(r.slot),"no phantom escort refill");
        say("escort contact, disengagement and convoy strength pass");
    }
    Expanse visible(){
        byte[] packet=Chronicle.view(m);
        expect(packet.length<=AtlasFrames.MAX,"frontier report fits snapshot budget");
        String json=new String(packet,java.nio.charset.StandardCharsets.UTF_8);
        expect(!json.contains("\"people\":")&&!json.contains("\"lastAt\":")&&!json.contains("\"vitality\":"),"no internal positions, UUIDs or health sent");
        expect(!json.contains("\"migrantIds\":")&&!json.contains("\"migrantHealth\":"),"no migrant identity or health on atlas");
        // CP1 predates the live mandate and the protocol 2 decoder.
        if("priorLoss".equals(System.getProperty("check.phase")))return new com.google.gson.Gson().fromJson(json,Expanse.class);
        return Chronicle.decode(packet);
    }
    void reports()throws Exception{
        base();
        var b=war();
        b.people=new UUID[32];b.people[2]=UUID.randomUUID();
        m.casualty(b,0,1);m.casualty(b,0,0);
        f.hold(town,DRAGON);
        var view=visible();
        expect(view.town(1).blockedAt==-2&&view.town(1).delayReason().equals("避龙"),"dragon transmitted");
        expect(view.battle(9).remaining(0)==5&&Integer.bitCount(view.battle(9).line(0,false))==1,"march and reserves transmitted");
        town.cursor=66;f.hold(town,OBSTRUCTED);view=visible();
        expect(view.town(1).blockedAt==66&&view.town(1).delayReason().contains("让路"),"occupant transmitted");
        f.hold(town,OPEN);town.roadHold=TERRAIN;view=visible();
        expect(view.town(1).blockedAt==-1&&view.town(1).delayReason().isEmpty()&&view.town(1).roadStatus().contains("地形"),"working vs road block");
        m.standDown("和平");view=visible();expect(view.lastBattle.contains("和平")&&view.lastCost.contains("归队"),"published result of interrupted battle");
        var j=mission();j.loss(0,50,0,0,0,500);view=visible();
        expect(view.journey(4).survivors()==1&&view.journey(4).carrying()==10,"partial load on atlas");
        say("actual J/Tab network view: hazards, force counts, occupation loss and freight pass");
    }
    List<Human> residents(boolean fixed){
        var list=new ArrayList<Human>();
        for(var e:w.getAllEntities())if(e instanceof Human v&&v.resident()&&v.isAlive()&&!v.isRemoved()){
            int k=ResidentIndex.slot(v);
            if(fixed?k>=36&&k<48:k>=520&&k<=525)list.add(v);
        }
        list.sort(Comparator.comparingInt(ResidentIndex::slot));return list;
    }
    void people(int count){
        var list=residents(false);
        expect(list.size()==count&&watch.book.occupied(1)==count,"census / visible count "+list.size()+" wanted "+count+" slots="+watch.book.occupied(1));
        var uuids=new HashSet<UUID>();var keys=new HashSet<Integer>();
        for(var v:list){
            expect(uuids.add(v.getUUID())&&keys.add(ResidentIndex.slot(v)),"unique identity and home");
            var brain=v.getBrain();
            expect(brain.hasMemoryValue(MemoryModuleType.HOME)&&brain.hasMemoryValue(MemoryModuleType.JOB_SITE),"bed & job");
            expect(Scriptorium.trade(v.getVillagerData().getProfession())!=0,"workstation has a kingdom trade");
        }
    }
    void populationPulse(int n){
        for(int j=0;j<n;j++){watch.postBudget=0;watch.settleBudget=2;pass(65);f.pulse();}
    }
    void establish()throws Exception{establish(1);}
    void establish(int h)throws Exception{
        base();terrain();
        town.builder=town.occupier=h;
        hero.moveTo(X-31.5,Y,Z+1.5,0,0);
        town.stage=6;town.made=0;
        // Stamp the exact six production lists with the real placement restrictions.
        var bp=Charter.plan(town);var site=Charter.base(town);
        for(int stage=1;stage<=6;stage++){
            for(var item:bp.phases.get(stage)){
                var target=site.at(item.x(),item.y(),item.z());
                int cost=f.works.place(town,item,target);
                if(cost<0)throw new AssertionError("construction "+stage+" "+target+" "+town.reason+" code="+cost);
            }
            town.made=stage;
        }
        for(var b:bp.homes)expect(Landmarks.house(w,site,b.home()),"actual bed/workplace "+b.home().job());
        cRefresh();populationPulse(4);
        people(6);
    }
    void revive(int survivors)throws Exception{
        town.residents=0;town.order=0;
        var geo=OldWorld.geo();
        m.advance(geo,k->false,false);
        expect(town.fallen()&&town.fallenAt>0,"deserted");
        populationPulse(2);people(survivors);
        for(int i=0;i<35&&town.fallen();i++)m.advance(geo,k->false,false);
        expect(!town.fallen()&&town.residents==4&&town.revival>0,"paid migration to revived town");
        cRefresh();populationPulse(1);
        expect(residents(false).size()==Math.min(4,survivors+1),"gradual settlement");
        populationPulse(4);people(4);
        for(int i=0;i<14&&town.residents<6;i++){m.realms[town.occupier].grain=155;m.advance(geo,k->false,false);}
        expect(town.residents>=6,"adequate immigration source");populationPulse(4);people(6);
    }
    void saveCensus()throws Exception{
        var stream=new ByteArrayOutputStream();
        NbtIo.writeCompressed(watch.book.save(new CompoundTag()),stream);
        var saved=Census.read(NbtIo.readCompressed(new ByteArrayInputStream(stream.toByteArray())));
        w.getDataStorage().set("dragonkingdoms",saved);saveAndReturn();
    }
    void residents()throws Exception{
        establish();
        var old=residents(false);var ids=old.stream().map(Entity::getUUID).toList();
        for(var v:old)kill(v);
        people(0);
        saveCensus();revive(0);
        expect(residents(false).stream().noneMatch(v->ids.contains(v.getUUID())),"no resurrection of original identities");
        var keep=residents(false).get(0);
        keep.setVillagerXp(21);keep.getInventory().setItem(6,new ItemStack(Items.EMERALD,3));
        var uuid=keep.getUUID();var job=keep.getVillagerData().getProfession();
        var home=keep.getBrain().getMemory(MemoryModuleType.HOME).orElseThrow().pos();
        keep.startSleeping(home);expect(keep.isSleeping(),"bed usable");keep.stopSleeping();
        keep.moveTo(X+42,Y,Z+1,0,0);saveCensus();populationPulse(5);people(6);
        for(var v:residents(false))if(ResidentIndex.slot(v)>=522)kill(v);
        people(2);
        saveCensus();revive(2);saveCensus();populationPulse(3);people(6);
        expect(keep.isAlive()&&keep.getUUID().equals(uuid)&&keep.getVillagerData().getProfession()==job
                &&keep.getVillagerXp()==21&&keep.getInventory().getItem(6).getCount()==3,"away survivor, XP and personal goods intact");
        say("confirmed vacancies, 0 -> 4 -> 6; partial survival 2 -> 4 -> 6 with professions, sleep & trades pass");
        // Emulate unidentified legacy settlers, including a traveller stored in another entity region.
        var legacy=watch.book.save(new CompoundTag());legacy.remove("Residents");
        var oldBook=Census.read(legacy);
        expect(oldBook.unknown(),"legacy records require an index");
        var temp=java.nio.file.Path.of(System.getProperty("check.sandbox")).resolve("legacy-entities");
        java.nio.file.Files.createDirectories(temp);
        var batch=new ListTag();var villager=new CompoundTag();keep.save(villager);batch.add(villager);
        var root=new CompoundTag();root.put("Entities",batch);
        try(var file=new net.minecraft.world.level.chunk.storage.RegionFile(temp.resolve("r.2.2.mca"),temp,true);
            var data=file.getChunkDataOutputStream(new ChunkPos(65,67))){NbtIo.write(root,data);}
        var found=ResidentIndex.scan(List.of(temp)).settlers;
        expect(uuid.equals(found.get(520)),"read actual saved villager UUID without loading chunk");
        oldBook.completeIndex(found);expect(!oldBook.unknown()&&oldBook.occupied(1)==1,"old orphaned slots recovered, traveller reserved");
        say("read-only legacy entity index pass");
    }
    void fixedSites()throws Exception{
        base();
        Site fort=new Site(1,0,-1692,67,-932,3);
        prepare(fort.x(),fort.z(),5);
        put(watch.chart,"sites",List.of(fort));
        var bp=Blueprint.forSite(fort);
        var center=fort.at(0,-1,0);
        expect(center.equals(new BlockPos(-1692,66,-932)),"correct Cold Bough foundation");
        expect(!watch.landmarks.inspect(fort).valid(),"no garrison over a nonexistent site");
        // A rotated, fully furnished real static blueprint rather than a marker-only mock.
        for(int x=-fort.radius();x<=fort.radius();x++)for(int z=-fort.radius();z<=fort.radius();z++){
            var col=bp.column(x,z);
            if(col==null||col.margin!=0)continue;
            for(int k=0;k<col.states.length;k++)w.setBlock(fort.at(x,col.heights[k],z),bp.palette[col.states[k]],Masonry.FLAGS);
        }
        w.setBlock(center,Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(),Masonry.FLAGS);
        var initial=watch.landmarks.inspect(fort);
        say("initial capital "+initial+" signatures="+watch.landmarks.anchors(fort).size());
        expect(initial.valid()&&initial.houses()==bp.beds.size()&&initial.posts()==bp.posts.size(),"full structure healthy");
        w.setBlock(center,Blocks.SMOOTH_STONE.defaultBlockState(),Masonry.FLAGS);
        hero.moveTo(fort.x()+1.5,fort.y()+1,fort.z()+2.5,0,0);
        a.hero.messages.clear();
        for(int k=0;k<6;k++){pass(20);dispatch();}
        expect(watch.landmarks.status(fort).valid()&&watch.court.map.real(new Justice.Place(3,1,fort.x(),fort.z(),fort.label())),"renovated site still recognized");
        expect(a.hero.messages.stream().anyMatch(s->s.contains(fort.label())),"arrival message");
        expect(residents(true).size()==bp.beds.size(),"full capital population");
        int before=watch.active.size();
        expect(before==bp.posts.size(),"all posts active "+before);
        var ids=residents(true).stream().map(Entity::getUUID).toList();
        var post=bp.posts.get(0);
        var floor=fort.at(post.x(),post.floor(),post.z());
        var saved=w.getBlockState(floor);
        var reduced=watch.active.get(fort.key()*20);reduced.discard();
        w.setBlock(floor,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);pass(20);dispatch();
        expect(watch.active.size()==before-1&&watch.landmarks.status(fort).damagedPosts()==1,"only the broken post is disabled");
        expect(a.hero.messages.stream().anyMatch(s->s.contains("哨位受阻")),"actual warning about post damage");
        w.setBlock(floor,saved,Masonry.FLAGS);pass(20);dispatch();
        expect(watch.active.size()==before&&watch.landmarks.status(fort).damagedPosts()==0,"post repairs acknowledged");
        expect(a.hero.messages.stream().anyMatch(s->s.contains("设施已恢复")),"actual recovery message");
        var b=bp.beds.get(0);
        var head=fort.at(b.bedX(),b.floor()+1,b.bedZ());
        var foot=head.relative(w.getBlockState(head).getValue(BedBlock.FACING).getOpposite());
        var bed=w.getBlockState(foot);
        w.setBlock(foot,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);pass(20);dispatch();
        expect(watch.landmarks.status(fort).damagedHomes()==1&&!Landmarks.house(w,fort,b),"missing bed foot");
        expect(a.hero.messages.stream().anyMatch(s->s.contains("缺床或工位")),"bed change announced");
        w.setBlock(foot,bed,Masonry.FLAGS);pass(20);dispatch();
        expect(watch.landmarks.status(fort).damagedHomes()==0&&Landmarks.house(w,fort,b),"complete bed again");
        var job=fort.at(b.jobX(),b.floor()+1,b.jobZ());var old=w.getBlockState(job);
        w.setBlock(job,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);pass(20);dispatch();
        expect(watch.landmarks.status(fort).damagedHomes()==1,"one unavailable workstation");
        w.setBlock(job,old,Masonry.FLAGS);pass(20);dispatch();
        expect(watch.landmarks.status(fort).damagedHomes()==0,"workstation restored");
        hero.moveTo(X,Y,Z,0,0);pass(20);dispatch();expect(watch.active.isEmpty(),"post stream out");
        saveCensus();hero.moveTo(fort.x()+1.5,fort.y()+1,fort.z()+2.5,0,0);
        for(int k=0;k<5;k++){pass(20);dispatch();}
        expect(watch.active.size()==before,"post reactivation after reload");
        w.setBlock(center,Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(),Masonry.FLAGS);
        for(int k=0;k<4;k++){pass(20);dispatch();}
        expect(watch.active.size()==before&&ids.equals(residents(true).stream().map(Entity::getUUID).toList()),"no duplicate home or post on marker restore");
        say("Cold Bough: (-1692,66,-932) replaced, visit, damaged post, workstation, repairs and reload pass");
    }
    void garrison()throws Exception{
        // Carry forward the completed physical town and six residents from the recovery case.
        expect(town.made==6,"need furnished site");m.wars.clear();m.journeys.clear();
        // Recovery has advanced the calendar and may have written treaty history.
        town.occupier=1;town.frozen=false;
        hero.moveTo(X-23,Y+1,Z+19,0,0);
        var b=war();b.start=m.turn-3;b.arrival=m.turn;b.local=8;b.finish=m.turn+5;cRefresh();
        for(int n=0;n<7;n++){pass(20);dispatch();f.checkMarches();}
        int first=2000+town.id*8;
        int fixed=0;
        for(int k=0;k<5;k++)if(watch.active.containsKey(first+k))fixed++;
        expect(b.posts==5&&fixed==5&&unit(1).size()==3,"finite city watch and mobile ranks "+b.posts+"/"+fixed+"/"+unit(1).size());
        var member=watch.active.get(first+1);var uid=member.getUUID();
        member.setHealth(7);f.checkMarches();
        var lost=watch.active.get(first);kill(lost);
        MinecraftForge.EVENT_BUS.post(new LivingDeathEvent(lost,DamageSource.OUT_OF_WORLD));pass(1);
        expect(b.foes==1&&m.realms[1].loss==1&&watch.book.depleted(first,w.getGameTime()),"casualty and relief posted once before autosave");
        saveCensus();b=m.battle(9);
        for(int n=0;n<6;n++){pass(20);dispatch();f.checkMarches();}
        member=watch.active.get(first+1);
        expect(!watch.active.containsKey(first)&&member!=null&&member.getUUID().equals(uid)&&member.getHealth()==7,"only live defenders return");
        expect(unit(1).size()==3&&b.remaining(1)==7,"reserve has not doubled a post");
        m.standDown("停战");f.muster.recall();saveCensus();
        expect(m.realms[1].loss==1&&watch.book.depleted(first,w.getGameTime()),"no repeat loss or fresh garrison at withdrawal");
        say("garrison: five posts and three field ranks, one death, relief, identity and withdrawal pass at turn "+m.turn);
    }
    void templates()throws Exception{
        int tested=0,least=16;
        try(var lines=Crown.resource("northwind.tsv")){
            for(String line;(line=lines.readLine())!=null;){
                if(line.isBlank()||line.startsWith("#"))continue;
                int[] v=Arrays.stream(line.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                if(v[0]==0)continue;
                var town=new Site(v[0],v[1],v[2],v[3],v[4],v[5]);
                var samples=watch.landmarks.anchors(town);
                expect(samples.size()>=3&&samples.stream().allMatch(x->x.at().getY()>town.y()),"distributed buildings "+town.label());
                tested++;least=Math.min(least,samples.size());
            }
        }
        expect(tested==24,"all non-player plans");say("architectural samples on 24 sites, minimum "+least);
    }
    void observation()throws Exception{
        base();terrain();
        var b=war();b.start=47;b.arrival=50;b.finish=53;
        b.foes=b.local;b.normalize();deploy(b);
        var ranks=unit(0);
        expect(ranks.size()==4,"live siege before age test");
        var ids=ranks.stream().map(Entity::getUUID).toList();
        for(int k=1;k<=2660;k++){
            pass(1);
            for(var r:ranks)if(r.isAlive())w.tickNonPassenger(r);
            f.checkMarches();
            if(++m.remainder==PERIOD){m.remainder=0;m.advance(f.geo,g->false,true);}
            if(k%20==0)dispatch();
        }
        expect(m.turn==52&&m.wars.size()==1&&b.gone==0,"siege is still in progress");
        expect(ids.equals(unit(0).stream().map(Entity::getUUID).toList())&&ranks.stream().allMatch(r->r.tickCount>=2660),"same soldiers after 2660 real entity ticks");
        say("observed siege: four same UUIDs after 2660 real entity ticks and 133 watch pulses");
    }
    void trial(String task,Scenario.Suite run){
        try{run.proceed();cases++;}catch(Throwable problem){say("Failed "+task+" "+problem);a.failures++;problem.printStackTrace();}
    }
    void run()throws Exception{
        prepare(X,Z,4);
        trial("work",this::construction);
        trial("causeway",this::roads);
        trial("marching",this::marching);
        trial("observation",this::observation);
        trial("standDown",this::standDown);
        trial("shipment",this::shipment);
        trial("escort",this::escort);
        trial("reports",this::reports);
        trial("residents",this::residents);
        trial("garrison",this::garrison);
        trial("templates",this::templates);
        trial("fixedSites",this::fixedSites);
        expect(a.failures==0,"failed tasks "+a.failures);
        say("frontier world PASS groups="+cases+" assertions="+a.checks);
    }
}
