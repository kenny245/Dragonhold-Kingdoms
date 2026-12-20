package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.eventbus.api.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Warehouse.*;

/** Three independent server processes. Real blocks and a real registered
 * worker first; next, a disconnected store and paused shipment; finally
 * read back, deliver, bake, project and withdraw through a public menu. */
final class FarmReturn {
    static final UUID WORKER=new UUID(771,42);
    static final BlockPos BASE=new BlockPos(1056,74,-496);
    static final BlockPos DEPOT=at(21,5),SPARE=at(27,8),BENCH=at(23,5),YOUNG=at(4,6),PRIVATE=at(2,9);
    static BlockPos at(int x,int z){return BASE.offset(x,0,z);}
    final Scenario s;
    final Frontier f;
    final Expanse.Realm realm;
    final List<BlockPos> beds=new ArrayList<>();
    FarmReturn(Scenario arena)throws Exception{
        s=arena;s.reset();
        f=new Frontier(s.watch,s.w);FrontierWorld.put(s.watch,"frontier",f);
        realm=f.sim.realms[1];
        s.w.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,s.server);
        s.w.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(3,s.server);
        s.w.setDayTime(3000);s.w.updateSkyBrightness();
        for(int x=2;x<=5;x++)for(int z=3;z<=5;z++)beds.add(at(x,z));
        mark();
    }
    void mark(){
        for(var p:beds)f.ledger.harvest.fields.add(3,p,WHEAT);
        f.ledger.harvest.fields.add(3,YOUNG,WHEAT);
    }
    void plant(BlockPos p,int age){
        s.w.setBlock(p.below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7),2);
        s.w.setBlock(p,((CropBlock)Blocks.WHEAT).getStateForAge(age),2);
    }
    void start()throws Exception{
        var w=s.w;
        for(int x=1;x<=30;x++)for(int z=1;z<=12;z++){
            var p=at(x,z);
            w.setBlock(p.below(),Blocks.STONE.defaultBlockState(),2);
            w.setBlock(p,x==10&&z!=5&&z!=11?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
        }
        for(var p:beds)plant(p,7);
        plant(YOUNG,2);plant(PRIVATE,7);
        w.setBlock(BENCH,Blocks.CRAFTING_TABLE.defaultBlockState(),2);
        s.ok(Provision.register(w,1,DEPOT)&&Provision.register(w,1,SPARE)&&Provision.mill(w,1,BENCH),"farm fixtures");
        s.ok(realm.issue(realm.grain,0,0,"isolate"),"no opening loaf");
        var h=Human.create(w);
        h.setUUID(WORKER);h.setVillagerData(h.getVillagerData().setProfession(VillagerProfession.FARMER));
        h.moveTo(BASE.getX()+6.5,BASE.getY(),BASE.getZ()+5.5,0,0);
        h.setPersistenceRequired();
        var p=s.watch.book.people.register(WORKER,"district/fixture",3,w.getGameTime());
        p.body.energy=p.body.stamina=1000;p.body.fatigue=0;
        s.ok(w.addFreshEntity(h)&&Life.join(s.watch,h),"real worker");
        Life.capture(s.watch,h);
        s.ok(f.ledger.harvest.land.hands.get(WORKER)==BREAD,"occupational evidence");
        s.server.saveEverything(true,true,false);
        var land=f.ledger.harvest.land;
        s.ok(land.pages.size()>=2,"real save hooks "+land.pages.size());
        var page=page();
        s.ok(page.age.length==13,"twelve ripe and one immature, no private plot: "+page.age.length);
        say("P5 field loaded worker="+p.id+" signed="+page.age.length+" dry store=0");
    }
    Cropland.Page page(){
        return f.ledger.harvest.land.pages.get(Long.toString(new ChunkPos(BASE).toLong()));
    }
    void advance(){
        f.sim.turn++;s.tableTime(10500L+f.sim.turn*Expanse.PERIOD);
        f.ledger.harvest.land.step(f);f.ledger.setDirty();
    }
    int amount(int item){
        var store=realm.warehouse;
        return store.at(realm,store.find(DEPOT.asLong()),item);
    }
    void travel(){
        s.ok(!Watch.loaded(s.w,BASE,0)&&!Watch.loaded(s.w,DEPOT,0),"truly unloaded");
        var person=s.watch.book.people.get(WORKER);
        var orders=f.ledger.harvest;
        s.ok(person!=null&&!person.present&&page()!=null&&orders.land.hands.containsKey(person.id),"roster and field recovered");
        FarmSeason.run(this);
        var road=new HashMap<Long,Cropland.Page>();
        for(var page:orders.land.pages.values())road.put(page.key(),page);
        var bay=realm.warehouse.find(DEPOT.asLong());
        var spot=at(6,5);
        int direct=new FarmRoute(bay,road).from(spot);
        var page=page();
        page.road[1]&=~(1L<<26);
        int alternate=new FarmRoute(bay,road).from(spot);
        page.road[2]&=~(1L<<58);
        int blocked=new FarmRoute(bay,road).from(spot);
        s.ok(direct==15&&alternate==27&&blocked==-1,"two-route road "+direct+" "+alternate+" "+blocked);
        int chunks=s.w.getChunkSource().getLoadedChunksCount();
        advance();
        s.ok(orders.carriers.isEmpty()&&person.skill==0,"no route, no harvest");
        // Restore the recorded bridge for the following isolated inputs.
        page.road[1]|=1L<<26;page.road[2]|=1L<<58;
        var raw=f.ledger.save(new CompoundTag()).getByteArray("Production");
        f.ledger.harvest=orders=Harvest.read(raw);mark();
        person.dutyUntil=20000;
        advance();s.ok(orders.carriers.isEmpty()&&person.skill==0,"no labour while enlisted");
        person.dutyUntil=0;
        advance();
        var l=orders.carriers.get(WORKER);
        s.ok(l!=null&&l.goods[WHEAT]==12&&l.step==Harvest.UNLOAD&&l.cuts==12&&person.skill==12,
             "one real working shift: "+(l==null?"no assignment":l.goods[WHEAT]+" cuts="+l.cuts));
        s.ok(amount(WHEAT)==0&&amount(BREAD)==0,"carried does not count as delivered");
        orders.land.step(f);
        s.ok(l.goods[WHEAT]==12&&amount(WHEAT)==0,"no replay within the same watch");
        s.ok(chunks==s.w.getChunkSource().getLoadedChunksCount(),"no tickets");
        s.w.getChunk(DEPOT.getX()>>4,DEPOT.getZ()>>4);
        advance();
        s.ok(amount(WHEAT)==0&&l.goods[WHEAT]==12&&orders.carriers.get(WORKER)==l,"open warehouse holds unload");
        say("P5 field route="+direct+"/"+alternate+"/"+blocked+" no labour/blocked=0 in transit="+l.goods[WHEAT]+
            " open store="+amount(WHEAT)+" ticket="+l.ticket+" chunks="+chunks);
    }
    void finish(){
        var orders=f.ledger.harvest;
        var person=s.watch.book.people.get(WORKER);
        var l=orders.carriers.get(WORKER);
        s.ok(l!=null&&l.goods[WHEAT]==12&&amount(WHEAT)==0,"same outstanding shipment");
        int count=s.w.getChunkSource().getLoadedChunksCount();
        advance();
        s.ok(amount(WHEAT)==12&&!orders.carriers.containsKey(WORKER),"signed exactly once "+amount(WHEAT));
        advance();
        l=orders.carriers.get(WORKER);
        s.ok(amount(BREAD)==0&&amount(WHEAT)==0&&l!=null&&l.goods[BREAD]==4&&l.baked==4,"twelve for four");
        advance();
        s.ok(amount(BREAD)==4&&!orders.carriers.containsKey(WORKER)&&person.skill==16,"real meal stock, no second hand");
        s.ok(count==s.w.getChunkSource().getLoadedChunksCount(),"still no loads");
        var snapshot=f.ledger.save(new CompoundTag()).getByteArray("Production");
        var conflict=beds.get(0);
        var listener=new Object(){
            @SubscribeEvent(priority=EventPriority.HIGHEST) public void preserve(ChunkEvent.Load e){
                if(e.getChunk() instanceof LevelChunk c&&c.getPos().equals(new ChunkPos(BASE)))
                    c.setBlockState(conflict,Blocks.IRON_BLOCK.defaultBlockState(),false);
            }
        };
        MinecraftForge.EVENT_BUS.register(listener);
        LevelChunk c;
        try{c=s.w.getChunk(BASE.getX()>>4,BASE.getZ()>>4);}
        finally{MinecraftForge.EVENT_BUS.unregister(listener);}
        var row=page();
        s.ok(row.live,"real load callback");
        s.ok(c.getBlockState(conflict).is(Blocks.IRON_BLOCK),"third-party marker preserved");
        s.ok(c.getBlockState(PRIVATE).getValue(CropBlock.AGE)==7,"private bed unchanged");
        s.ok(c.getBlockState(YOUNG).getValue(CropBlock.AGE)==7,"unsupervised growth independent from cutting");
        int planted=0;
        for(int i=1;i<beds.size();i++){
            var b=c.getBlockState(beds.get(i));
            s.ok(b.isAir()||b.is(Blocks.WHEAT)&&b.getValue(CropBlock.AGE)==4,"remote cut reflected "+b);
            if(b.is(Blocks.WHEAT))planted++;
        }
        var old=Harvest.read(snapshot);
        old.land.apply(f,c);
        s.ok(amount(BREAD)==4&&amount(WHEAT)==0&&c.getBlockState(conflict).is(Blocks.IRON_BLOCK),"replayed field, no new cargo");
        s.hero.moveTo(DEPOT.getX()+.5,DEPOT.getY(),DEPOT.getZ()+1.5,0,0);
        s.w.getChunk(DEPOT.getX()>>4,DEPOT.getZ()>>4);
        var address=Granary.at(f,DEPOT);
        var menu=new Granary.Menu(1,s.hero.getInventory(),address);
        menu.clicked(0,0,ClickType.QUICK_MOVE,s.hero);
        s.ok(amount(BREAD)==0&&s.hero.getInventory().countItem(Items.BREAD)==4,"withdraw all four actual loaves");
        say("P5 field returned worker="+person.id+" earned skill="+person.skill+" wheat=12 bread=4"+
            " protected=1 replanted="+planted+" pending="+(11-planted)+" store=0 player=4 PASS");
    }
    static void run(Scenario s,String phase)throws Exception{
        var game=new FarmReturn(s);
        switch(phase){
            case "crownFieldStart" -> game.start();
            case "crownFieldTravel" -> game.travel();
            case "crownFieldFinish" -> game.finish();
        }
        game.f.ledger.setDirty();s.w.getDataStorage().save();
    }
}
