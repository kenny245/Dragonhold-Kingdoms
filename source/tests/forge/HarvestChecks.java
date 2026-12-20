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
    private void batch(int removed){
        var w=s.w;
        w.removeBlock(depot,false);s.hero.getInventory().clearContent();
        f.ledger.harvest=new Harvest();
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
        for(int n=0;n<40&&r.grain<expected;n++)step();
        if(expected==0)for(int n=0;n<10;n++)step();
        s.ok(r.grain==expected&&a.count(WHEAT)==0,"3 wheat per bread expected "+expected+" actual "+r.grain);
        s.ok(Provision.hasMeal(w,worker)==(expected>0)&&Provision.takeMeal(w,worker)==(expected>0),"real meal");
        s.ok(r.grain==Math.max(0,expected-1),"meal consumed once");
        say("P5 PRD-01 12 mature wheat natural drops, first cut "+cut+" ticks, all replanted, remaining seed "+a.count(SEED)+
            ", player withdrew "+removed+", baked "+expected+", after one meal "+r.grain);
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
        for(int take:new int[]{0,3,12})fixture.batch(take);
        fixture.protect();
    }
}
