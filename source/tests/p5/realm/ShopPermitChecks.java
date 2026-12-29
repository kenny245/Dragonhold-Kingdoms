package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.*;
import static realm.kingdoms.Works.*;

final class ShopPermitChecks {
    static void independentShops(ForgeCheck t)throws Exception{
        var p=t.king;var w=t.watch;var pos=p.position();var book=Commerce.market(t.w).book;
        for(int h:new int[]{Crown.MARKET,Crown.CHAPEL}){
            var site=new Site(h,0,4200,64,h*100,0);
            var plan=Blueprint.forSite(site);
            var bed=plan.beds.get(0);var desk=Counters.job(site,bed);
            t.warm(desk,4);t.tickEntities(desk);
            var column=plan.column(bed.jobX(),bed.jobZ());
            for(int i=0;i<column.heights.length;i++)if(column.heights[i]==bed.floor()+1)
                t.w.setBlock(desk,plan.palette[column.states[i]],2);
            t.w.setBlock(desk.north().below(),Blocks.STONE.defaultBlockState(),2);
            var approach=site.at(bed.x(),bed.floor()+1,bed.z());
            t.w.setBlock(approach.below(),Blocks.STONE.defaultBlockState(),2);
            w.court.map.sites.put(site.key(),new Justice.Place(site.key(),h,site.x(),site.z(),"Independent"));
            w.court.map.radii.put(site.key(),site.radius());
            var keeper=Human.create(t.w);
            keeper.setVillagerData(keeper.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
            keeper.moveTo(desk.getX()+.5,desk.getY(),desk.getZ()-.5,0,0);
            keeper.getPersistentData().putInt("DragonholdSite",site.key());
            keeper.getPersistentData().putInt("DragonholdHome",site.key()*ResidentIndex.STRIDE);
            var id=keeper.getUUID();var post="district/neutral/"+h;
            ok(w.book.people.register(id,post,site.key(),t.w.getGameTime())!=null&&t.w.addFreshEntity(keeper)&&Life.managed(keeper),"independent resident");
            w.book.adopt(keeper);p.moveTo(keeper.getX(),keeper.getY(),keeper.getZ()-1,0,0);
            var actual=Counters.fixed(w,site,desk);
            ok(actual!=null&&actual.merchant()==keeper,"original retail counter");
            var market=Commerce.market(t.w);
            var opened=market.open(p,desk,actual);
            ok(opened.view()!=null&&opened.view().rows().stream().anyMatch(line->line.id().equals("buy_bread")),
                "independent seller offers ordinary bread "+opened.status());
            market.close(p.getUUID());
            var shop=book.stock.traders.get(id);
            ok(shop.count("bread")>=3,"real opening stock, no synthetic guide inventory");
            long revision=book.stock.revision();
            var guide=ShopGuide.nearby(w,site,p,desk,false);
            var entry=guide==null?null:guide.at(desk);
            ok(entry!=null&&entry.stand().equals(approach)&&entry.stock().offers(ShopGuide.Category.FOOD)&&book.stock.revision()==revision&&
                !book.network.towns.containsKey(site.key()),"independent shop without forced market enrolment "+h+" "+entry);
            keeper.discard();
        }
        p.moveTo(pos.x,pos.y,pos.z,0,0);
        info("independent counters: abbey and market use confirmed retail stock without creating a crown ledger PASS");
    }
    static void outlyingShop(ForgeCheck t,int key,BlockPos at)throws Exception{
        var f=t.f;var b=f.buildings;var court=t.watch.court;
        var d=new Draft(Kind.MARKET,at.getX(),at.getY(),at.getZ(),0,1,48,0);
        var o=new Order(d,key,t.king.getUUID(),Parley.seal(court,key),b.book.next++);
        t.warm(at,20);t.tickEntities(at);
        for(int x=-5;x<=5;x++)for(int z=-5;z<=7;z++)t.w.setBlock(at.offset(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
        var plan=o.plan();var desk=plan.facility;
        for(var part:plan.parts)t.w.setBlock(part.pos(),part.state(),2);
        o.phase=Phase.OPEN;o.cursor=plan.parts.size();b.book.orders.add(o);
        ok(b.plots.owner(d)==key&&b.plots.usable(o)&&court.map.at(at.getX(),at.getZ())==null,
            "market in the civilian belt outside the guards' jurisdiction");
        var owner=Human.create(t.w);
        owner.moveTo(at.getX()+.5,at.getY()+1,at.getZ()+.5,0,0);
        owner.setVillagerData(owner.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
        var who=t.watch.book.people.register(owner.getUUID(),"district/owner",key,t.w.getGameTime());
        ok(who!=null&&t.w.addFreshEntity(owner)&&Life.managed(owner),"registered project keeper");
        who.workplace=o.id;who.station=desk.asLong();
        owner.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE,
            net.minecraft.core.GlobalPos.of(t.w.dimension(),desk));
        var p=t.king;var pos=p.position();p.moveTo(at.getX()+.5,at.getY()+1,at.getZ()+1.5,0,0);
        var counter=Counters.find(p,desk);
        var guide=ShopGuide.frontier(t.watch,key,p,desk,true);
        ok(counter!=null&&counter.merchant()==owner&&guide!=null&&guide.at(desk)!=null,"registered storefront");
        ok(guide.at(desk).state()==ShopGuide.State.OPEN&&desk.equals(guide.follow()),"open remote shop "+guide.at(desk).state());
        var polled=ShopGuide.outlying(t.watch,p,desk);
        ok(polled!=null&&polled.site()==key&&polled.at(desk).available(),"guide persists beyond the legal radius");
        var market=Commerce.market(t.w);
        var bag=p.getInventory();
        bag.setItem(7,new net.minecraft.world.item.ItemStack(Mint.coin(Wallet.SILVER),4));
        var offer=market.open(p,desk,counter);
        ok(offer.status()==TradeStatus.OK&&offer.view()!=null,"actual counter access "+offer.status());
        var view=offer.view();
        var line=view.rows().stream().filter(l->l.id().equals("ask_bread")).findFirst().orElseThrow();
        var sku=net.minecraft.world.item.Items.BREAD;int got=bag.countItem(sku);
        var order=new TradeView.Request(view.session(),view.token(),view.rows().indexOf(line),1);
        int stock=market.book.stock.count(key,owner.getUUID(),"bread");
        var result=market.act(p,order,Counters.find(p,desk));
        int amount=bag.countItem(sku)-got;
        ok(result.status()==TradeStatus.BOUGHT&&amount>0&&market.book.stock.count(key,owner.getUUID(),"bread")==stock-amount&&
            new Tray(p).total()==view.wallet()-line.unit(),"one physical purchase at a staffed outlying counter "+result.status());
        ok(market.act(p,order,Counters.find(p,desk)).status()!=TradeStatus.BOUGHT&&bag.countItem(sku)==got+amount&&
            new Tray(p).total()==view.wallet()-line.unit(),"the same counter token cannot spend twice");
        market.close(p.getUUID());
        ok(court.map.localResident(owner)<0,"trade does not grant judicial jurisdiction");
        who.station=desk.west().asLong();
        var stale=ShopGuide.project(t.watch,p,o);
        ok(stale==null||!stale.available(),"a stale shop address cannot guide");
        who.station=desk.asLong();owner.moveTo(at.getX()+28,at.getY()+1,at.getZ(),0,0);
        var away=ShopGuide.project(t.watch,p,o);
        ok(away==null||!away.available(),"out of town, out of service");
        owner.discard();p.moveTo(pos.x,pos.y,pos.z,0,0);
        info("frontier sale and replay outside town, no jurisdiction or remote proprietor leak PASS");
    }
}
