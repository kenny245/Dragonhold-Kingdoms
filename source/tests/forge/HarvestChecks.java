package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Warehouse.*;

final class HarvestChecks {
    private final Scenario s;
    private final Villager worker;
    private final Frontier f;
    private final int y=Scenario.Y;
    private final BlockPos depot=new BlockPos(2,y,0),mill=new BlockPos(-2,y,0),young=new BlockPos(1,y,-1);
    private long tick;
    private HarvestChecks(Scenario s)throws Exception{
        this.s=s;
        s.reset();
        var w=s.w;
        w.setDayTime(1000);
        f=new Frontier(s.watch,w);FrontierWorld.put(s.watch,"frontier",f);
        worker=s.add(EntityType.VILLAGER,0,0);
        worker.getPersistentData().putInt("DragonholdSite",3);
        worker.getPersistentData().putInt("DragonholdHome",3*ResidentIndex.STRIDE);
        s.watch.book.adopt(worker);
        s.ok(s.c.map.localResident(worker)==3,"real registered farmer");
        s.pos(3,0);
        w.setBlock(mill,Blocks.CRAFTING_TABLE.defaultBlockState(),3);
        tick=w.getGameTime();
    }
    private void step(){
        s.tableTime(tick+=20);
        f.ledger.harvest.tick(f);Provision.work(s.w,worker);
    }
    private void plant(BlockPos pos,int age){
        s.w.setBlock(pos.below(),Blocks.FARMLAND.defaultBlockState(),3);
        s.w.setBlock(pos,((CropBlock)Blocks.WHEAT).getStateForAge(age),3);
        f.ledger.harvest.fields.add(3,pos,WHEAT);
    }
    private void batch(int removed,boolean shopTest){
        var market=Commerce.market(s.w);
        s.ok(market.book.admit(worker.getUUID(),Life.shop(worker),3,0,1,Goods.FARMER),"registered seller");
        var shelf=market.book.stock.traders.get(worker.getUUID());
        shelf.goods.put("bread",shopTest?0:36);
        var w=s.w;
        w.removeBlock(depot,false);s.hero.getInventory().clearContent();
        // A second controlled supply branch shares the live market archive.
        // Preserve its monotonic parcel sequence while clearing field inputs.
        long sequence=f.ledger.harvest.next;
        f.ledger.harvest=new Harvest();f.ledger.harvest.next=sequence;
        var r=f.sim.realms[1]=new Expanse.Realm(1);
        s.ok(r.issue(r.grain,0,0,"isolate fixture"),"no starting meals");
        s.ok(Provision.register(w,1,depot)&&Provision.mill(w,1,mill),"workstations");
        var a=Granary.at(f,depot);
        var beds=new java.util.ArrayList<BlockPos>();
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            var at=new BlockPos(x,y,z);
            if((x*x+z*z)>5||at.equals(mill)||at.equals(depot)||at.equals(young)||(x==0&&z==0)||beds.size()==12)continue;
            plant(at,7);beds.add(at);
        }
        plant(young,2);
        s.ok(beds.size()==12&&a.store().put(r,a.bay(),SEED,12,"seed lot")==12,"seed and farmland");
        long begin=tick;
        step();
        var bag=f.ledger.harvest.carriers.get(worker.getUUID());
        s.ok(bag!=null&&bag.target!=0,"work accepted");
        bag.goods[SEED]+=a.store().take(r,a.bay(),SEED,12,"hand out seed",false);
        var first=BlockPos.of(bag.target);
        step();
        s.ok(w.getBlockState(first).isAir()&&bag.goods[WHEAT]==1&&a.count(WHEAT)==0,"one real cut before replant or receipt");
        long cut=tick-begin;
        s.ok(cut<=100,"first cut within work budget");
        step();
        s.ok(w.getBlockState(first).is(Blocks.WHEAT)&&w.getBlockState(first).getValue(CropBlock.AGE)==0,"genuine seed charged");
        for(int n=0;n<72&&a.count(WHEAT)<12;n++)step();
        s.ok(a.count(WHEAT)==12&&r.grain==0,"raw wheat count "+a.count(WHEAT)+" remaining "+bag.amount()+" "+Provision.status(worker)+" "+r.history());
        s.ok(w.getBlockState(young).getValue(CropBlock.AGE)==2,"immature crop untouched");
        for(var pos:beds)s.ok(w.getBlockState(pos).is(Blocks.WHEAT)&&w.getBlockState(pos).getValue(CropBlock.AGE)==0,"replanted "+pos);
        var menu=new Granary.Menu(1,s.hero.getInventory(),a);
        if(removed>0){
            menu.clicked(3,0,ClickType.PICKUP,s.hero);
            for(int n=0;n<12-removed;n++)menu.clicked(3,1,ClickType.PICKUP,s.hero);
            menu.clicked(54,0,ClickType.PICKUP,s.hero);
        }
        s.ok(s.hero.getInventory().countItem(Items.WHEAT)==removed&&a.count(WHEAT)==12-removed,"player withdrawal");
        int expected=(12-removed)/3;
        for(int n=0;n<40&&r.grain+(shopTest?f.ledger.harvest.stalls.stream().mapToInt(t->t.units).sum():0)<expected;n++)step();
        if(expected==0)for(int n=0;n<10;n++)step();
        if(shopTest){
            int forSale=Math.max(0,expected-1);
            s.ok(r.grain==Math.min(1,expected)&&a.count(WHEAT)==0&&shelf.count("bread")==0,"in transit not for sale");
            var file=BookIO.directory(w).resolve("handoff.dat");
            f.ledger.save(file.toFile());
            var evidence=f.ledger.save(new net.minecraft.nbt.CompoundTag()).getByteArray("Production");
            s.tableTime(tick+=20);f.ledger.harvest.tick(f);
            s.ok(shelf.count("bread")==forSale,"physical handoff "+shelf.count("bread")+" "+forSale);
            f.ledger.harvest=Harvest.read(evidence);f.ledger.harvest.tick(f);
            s.ok(shelf.count("bread")==forSale,"replayed handoff");
            var back=new TradeBook(w);
            s.ok(!back.failed&&back.stock.count(3,worker.getUUID(),"bread")==forSale,"independent archive");
            s.ok(Provision.takeMeal(w,worker)==(expected>0)&&r.grain==0,"household meal");
            s.hero.getInventory().clearContent();s.hero.getInventory().setItem(0,new ItemStack(Mint.SILVER.get()));
            var counter=new Commerce.Counter(3,0,1,1,Goods.FARMER,worker,null,null,0);
            var menuView=market.open(s.hero,depot,counter).view();
            int slot=-1;for(int i=0;i<menuView.rows().size();i++)if(menuView.rows().get(i).id().equals("buy_bread"))slot=i;
            s.ok(slot>=0&&menuView.rows().get(slot).left()==forSale/3,"real lots");
            var request=new TradeView.Request(menuView.session(),menuView.token(),slot,1);
            long old=shelf.cash,oldTax=market.book.stock.duties[1];
            var result=market.act(s.hero,request,counter);
            s.ok(result.status()==(forSale==3?TradeStatus.BOUGHT:TradeStatus.STOCK),"retail result "+result.status());
            long gain=100-new Tray(s.hero).total();
            s.ok((gain>0)==(forSale==3)&&gain==shelf.cash-old+market.book.stock.duties[1]-oldTax,"physical money conservation");
            s.ok(s.hero.getInventory().countItem(Items.BREAD)==(forSale==3?3:0),"buyer received exact batch");
            market.act(s.hero,request,counter);
            s.ok(gain==100-new Tray(s.hero).total(),"stale purchase did not charge twice");
            say("P5 PRD-01 shop withdrew "+removed+" baked "+expected+" sold "+(forSale==3?3:0)+" copper "+gain+" replay PASS");
            return;
        }
        s.ok(r.grain==expected&&a.count(WHEAT)==0,"3 wheat per bread expected "+expected+" actual "+r.grain);
        s.ok(Provision.hasMeal(w,worker)==(expected>0)&&Provision.takeMeal(w,worker)==(expected>0),"real meal");
        s.ok(r.grain==Math.max(0,expected-1),"meal consumed once");
        say("P5 PRD-01 12 mature wheat natural drops, first cut "+cut+" ticks, all replanted, remaining seed "+a.count(SEED)+
            ", player withdrew "+removed+", baked "+expected+", after one meal "+r.grain);
    }
    private void relay(){
        var sender=(Human)ParleyChecks.resident(s,0,0,1);
        var peer=(Human)ParleyChecks.resident(s,1,0,2);
        peer.setVillagerData(peer.getVillagerData().setProfession(VillagerProfession.LIBRARIAN));
        s.ok(Life.managed(sender)&&Life.managed(peer),"two real adults");
        peer.person.memory.note(901,tick,Memories.Kind.GIFT,sender.getUUID(),true);
        var book=f.ledger.harvest;var original=new Harvest.Load();
        original.ticket=book.next++;original.site=3;original.house=1;
        original.goods[WHEAT]=7;original.step=Harvest.UNLOAD;original.target=depot.asLong();
        book.carriers.put(sender.getUUID(),original);
        var store=Granary.at(f,depot);int before=store.count(WHEAT);
        s.tableTime(++tick);
        var page=Parley.begin(s.c,s.hero,sender,0);
        peer.day.action=Temper.Act.WORK;
        page=ParleyChecks.step(s,page,ParleyWire.Act.HELP,ParleyWire.Reply.HELP);
        s.ok(book.carriers.get(sender.getUUID())==original&&store.count(WHEAT)==before,"busy neighbour leaves original load alone");
        peer.day.action=Temper.Act.WALK;
        page=ParleyChecks.step(s,page,ParleyWire.Act.HELP,ParleyWire.Reply.RELAY);
        s.ok(!book.carriers.containsKey(sender.getUUID())&&book.carriers.get(peer.getUUID())==original&&
            store.count(WHEAT)==before&&page.story().contains(peer.person.name),"a single ticket moves, no early delivery");
        var raw=BookIO.JSON.toJson(book).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        f.ledger.harvest=Harvest.read(raw);
        s.tableTime(++tick);s.ok(Provision.work(s.w,peer)&&store.count(WHEAT)==before+7,"the volunteer delivers after reload");
        s.tableTime(++tick);s.ok(!Provision.work(s.w,peer)&&store.count(WHEAT)==before+7,"no cloning or permanent job change");
        s.ok(store.store().take(store.owner(),store.bay(),WHEAT,7,"relay sample",false)==7&&store.count(WHEAT)==before,
            "return the fixture to zero wheat so the next farmer needs a crop, not an oven");
        say("P5 relay: busy refusal, actual transfer, seven wheat through reload to one public receipt PASS");
    }
    private void reseed(){
        var w=s.w;var p=new BlockPos(0,y,1);
        w.removeBlock(depot,false);s.hero.getInventory().clearContent();
        var r=f.sim.realms[1]=new Expanse.Realm(1);
        s.ok(Provision.register(w,1,depot),"restored seed store");
        f.ledger.harvest=new Harvest();
        plant(p,7);
        w.setBlock(p.below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7),2);
        step();step();
        var l=f.ledger.harvest.carriers.get(worker.getUUID());
        s.ok(l.goods[WHEAT]==1&&w.getBlockState(p).isAir(),"one cut before interrupted replant");
        // The frontier ledger was written but the chunk still has the ripe
        // preimage. Restore only the block, never manufacture a second sack.
        var saved=f.ledger.save(new net.minecraft.nbt.CompoundTag()).getByteArray("Production");
        w.setBlock(p,((CropBlock)Blocks.WHEAT).getStateForAge(7),2);
        var h=f.ledger.harvest=Harvest.read(saved);
        h.fields.add(3,p,WHEAT);
        h.land.apply(f,w.getChunk(p.getX()>>4,p.getZ()>>4));
        l=h.carriers.get(worker.getUUID());
        s.ok(w.getBlockState(p).isAir()&&l.goods[WHEAT]==1,"ledger ahead of old crop recovered");
        // Isolate the missing-seed path whether or not the normal harvest
        // dropped extra seed. The controlled handoff goes to the test player.
        int seed=l.goods[SEED];
        if(seed>0){
            s.hero.getInventory().setItem(10,new ItemStack(Items.WHEAT_SEEDS,seed));
            l.goods[SEED]=0;
        }
        for(int i=0;i<8;i++)step();
        var a=Granary.at(f,depot);
        s.ok(w.getBlockState(p).isAir()&&a.count(WHEAT)==1&&a.count(SEED)==0,"no free sowing or duplicate wheat");
        s.hero.getInventory().setItem(9,new ItemStack(Items.WHEAT_SEEDS));
        new Granary.Menu(1,s.hero.getInventory(),a).clicked(54,0,ClickType.QUICK_MOVE,s.hero);
        s.ok(a.count(SEED)==1&&s.hero.getInventory().countItem(Items.WHEAT_SEEDS)==seed,"one donated seed");
        for(int i=0;i<8&&w.getBlockState(p).isAir();i++)step();
        s.ok(w.getBlockState(p).is(Blocks.WHEAT)&&w.getBlockState(p).getValue(CropBlock.AGE)==0&&
            a.count(SEED)==0&&a.count(WHEAT)==1&&h.empty.isEmpty(),"same gap takes one real seed");
        say("P5 AGR-04 ledger ahead of chunk, no seed, donation, resumed sowing with one loaf input still real PASS");
        // Field trip: the last recorded ripe plant (7) and the seedling
        // actually left at the gate (0) must both be legitimate disk states.
        var chunk=w.getChunk(p.getX()>>4,p.getZ()>>4);
        h.land.capture(f,chunk);
        var key=Long.toString(chunk.getPos().toLong());
        var page=h.land.pages.get(key);
        int i=java.util.Arrays.binarySearch(page.squares,(p.getX()&15)|((p.getZ()&15)<<4));
        s.ok(i>=0&&page.before[i]==7&&page.age[i]==0,"ripe saved predecessor and freshly sown seedling");
        page.age[i]=2; // two growth periods, no goods issued
        byte[] pending=BookIO.JSON.toJson(h).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        for(int actual:new int[]{0,7,2,1}){
            w.setBlock(p,((CropBlock)Blocks.WHEAT).getStateForAge(actual),2);
            var replay=f.ledger.harvest=Harvest.read(pending);replay.fields.add(3,p,WHEAT);
            replay.land.apply(f,chunk);
            s.ok(w.getBlockState(p).getValue(CropBlock.AGE)==(actual==1?1:2)&&a.count(WHEAT)==1,
                "only old, departed or already-applied generation at "+actual);
            replay.land.capture(f,chunk);
            s.ok((replay.land.pages.get(key).squares.length>0)==(actual!=1),
                "an unrelated age stays out of the new farm snapshot");
        }
        var matured=f.ledger.harvest=Harvest.read(pending);
        matured.fields.add(3,p,WHEAT);
        var ripe=matured.land.pages.get(key);ripe.age[i]=7;
        w.setBlock(p,((CropBlock)Blocks.WHEAT).getStateForAge(0),2);
        matured.land.capture(f,chunk);
        s.ok(!ripe.live&&matured.land.pages.get(key)==ripe&&w.getBlockState(p).getValue(CropBlock.AGE)==0,
            "late save cannot activate, overwrite or collect a distant row");
        matured.land.apply(f,chunk);
        s.ok(w.getBlockState(p).getValue(CropBlock.AGE)==7&&a.count(WHEAT)==1,
            "full remote growth can end at the earlier ripe age without paying twice");
        say("P5 field return: save 7, left 0, grew to 2 or 7, late save ignored, external age 1 protected and still only one wheat PASS");
    }
    private void protect(){
        var w=s.w;var point=new BlockPos(0,y,-1);
        f.ledger.harvest=new Harvest();plant(point,7);
        var listener=new Object(){
            @net.minecraftforge.eventbus.api.SubscribeEvent public void block(LivingDestroyBlockEvent e){
                if(e.getPos().equals(point))e.setCanceled(true);
            }
        };
        MinecraftForge.EVENT_BUS.register(listener);
        try{step();step();}finally{MinecraftForge.EVENT_BUS.unregister(listener);}
        s.ok(w.getBlockState(point).getValue(CropBlock.AGE)==7&&
            f.ledger.harvest.carriers.get(worker.getUUID()).amount()==0,"protection cancelled cut");
        say("P5 AGR-02 Forge cancellation, no goods or crop change PASS "+s.checks);
    }
    static void run(Scenario s)throws Exception{
        var fixture=new HarvestChecks(s);
        for(int take:new int[]{0,3,12})fixture.batch(take,false);
        for(int take:new int[]{0,3})fixture.batch(take,true);
        fixture.relay();
        fixture.reseed();
        fixture.protect();
    }
}
