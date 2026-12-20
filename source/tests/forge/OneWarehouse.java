package realm.kingdoms;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.Warehouse.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** One actual depot, baker, construction crew, customer and named guard.
 * Start with three loaves and a player consignment of twelve wheat.
 * All later inputs must come from these seven meal equivalents. */
final class OneWarehouse {
    static void run(Scenario s)throws Exception{
        var arena=new BuildingChecks(s);
        var f=arena.x.f;
        var economy=f.sim;
        var owner=arena.r;
        var pos=arena.depot;
        var shelf=Granary.at(f,pos);
        var player=s.hero;
        var world=s.w;
        world.setDayTime(2800);
        s.ok(owner.issue(owner.grain-3,0,0,"prepare three meals"),"opening balance");
        s.ok(shelf.count(BREAD)==3,"only three physical meals");
        var inventory=player.getInventory();
        inventory.clearContent();
        inventory.setItem(0,new ItemStack(Items.WHEAT,12));
        player.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+1.5,0,0);
        var menu=new Granary.Menu(7,inventory,shelf);
        menu.clicked(81,0,ClickType.QUICK_MOVE,player);
        s.ok(shelf.count(WHEAT)==12&&inventory.countItem(Items.WHEAT)==0,"twelve real wheat delivered");
        var building=arena.sign(arena.plan(Works.Kind.GRANARY,0,0,0));
        s.ok(owner.wood==32&&owner.stone==24&&owner.physical(WOOD)==48&&owner.physical(ROCK)==32,"sealed building");
        var point=pos.west(4);
        s.ok(s.watch.spawn(0,Human.GUARD,1,point,point,false),"on-duty guard");
        var guard=s.watch.active.get(1);
        s.ok(Life.managed(guard),"a single human");
        var home=new Expedition.Point(Expedition.Kind.CAPITAL,0,0,0,X,Y,Z,"Capital");
        var road=new Expedition.Point(Expedition.Kind.ROAD,1,0,0,X+Expanse.DAY*Expedition.SPEED,Y,Z,"Waystation");
        var quote=Expedition.quote(economy,player.getUUID(),Expedition.Duty.MARCH,home,road,null,
            List.of(economy.army.roll.get(1)),1,false,false,true,12,25,0,0);
        s.ok(quote.food==3&&quote.result==Expedition.Result.READY,"three rations");
        var column=Expedition.launch(economy,quote);
        s.ok(column!=null&&owner.grain==0&&shelf.count(BREAD)==3,"reserved rations remain on shelf");
        s.ok(!Provision.takeMeal(world,arena.worker)&&shelf.count(BREAD)==3,"no meal from earmarked loaves");
        arena.run(10);
        s.ok(building.phase==Works.Phase.LOADED&&shelf.count(WOOD)==32&&shelf.count(ROCK)==24,
            "same store hands wood and rock to the builder");
        var farmer=Human.create(world);
        farmer.moveTo(pos.getX()-.5,pos.getY(),pos.getZ()+.5,0,0);
        farmer.setVillagerData(farmer.getVillagerData().setProfession(VillagerProfession.FARMER));
        farmer.setVillagerXp(5);
        s.ok(world.addFreshEntity(farmer),"live baker");
        s.watch.book.people.register(farmer.getUUID(),"district/loaf/1",0,world.getGameTime());
        s.ok(Life.managed(farmer),"registered farmer");
        var bench=pos.west(2);
        world.setBlock(bench,Blocks.CRAFTING_TABLE.defaultBlockState(),3);
        s.ok(Provision.mill(world,0,bench),"real processing point");
        var market=Commerce.market(world);
        var id=farmer.getUUID();
        s.ok(market.book.admit(id,Life.shop(farmer),0,0,0,Goods.FARMER),"actual operator");
        var till=market.book.stock.traders.get(id);
        till.goods.put("bread",0); // sole branch condition: no bread on sale initially
        for(int i=0;i<32&&f.ledger.harvest.stalls.isEmpty();i++){
            s.tableTime(world.getGameTime()+20);
            f.ledger.harvest.tick(f);Provision.work(world,farmer);
        }
        s.ok(shelf.count(WHEAT)==0&&shelf.count(BREAD)==4&&owner.grain==1&&
            f.ledger.harvest.stalls.size()==1&&f.ledger.harvest.stalls.get(0).units==3,"three in transit, three held, one free");
        s.ok(till.count("bread")==0,"no pre-arrival sale");
        f.ledger.save(BookIO.directory(world).resolve("parcel-test.dat").toFile());
        s.tableTime((world.getGameTime()/20+1)*20);
        f.ledger.harvest.tick(f);
        s.ok(till.count("bread")==3&&f.ledger.harvest.stalls.isEmpty(),"three actually delivered");
        s.ok(Provision.takeMeal(world,arena.worker)&&!Provision.takeMeal(world,arena.worker),"worker takes the only free meal");
        arena.worker.getInventory().addItem(new ItemStack(Items.BREAD));
        s.ok(column.depart(economy)&&!column.depart(economy)&&column.supply()==3,"collect campaign supply once");
        inventory.setItem(0,new ItemStack(Mint.SILVER.get()));
        var offer=Counters.personal(s.c,farmer);
        var page=market.openResident(player,farmer.blockPosition(),offer).view();
        int n=0;while(n<page.rows().size()&&!page.rows().get(n).id().equals("buy_bread"))n++;
        s.ok(n<page.rows().size(),"bread on offer");
        var request=new TradeView.Request(page.session(),page.token(),n,1);
        s.ok(market.act(player,request,offer).status()==TradeStatus.BOUGHT,"paid customer");
        market.act(player,request,offer);
        int builder=arena.worker.getInventory().countItem(Items.BREAD),sold=inventory.countItem(Items.BREAD);
        s.ok(sold==3&&builder==1&&owner.grain==0&&shelf.count(BREAD)==0&&till.count("bread")==0&&
            column.supply()+builder+sold==7&&market.book.sequence==1,"each loaf has exactly one owner");
        s.ok(Expedition.launch(economy,quote)==null&&column.person(guard.getUUID())!=null,"no second force or duplicate receipt");
        say("LINK-02: physical depot +12 wheat, 3 opening loaves, 4 baked. Guard 3, builder 1, customer 3, depot 0, shop 0. Timber -16 stone -8.");
    }
}
