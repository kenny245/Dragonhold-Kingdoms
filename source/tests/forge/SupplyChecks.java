package realm.kingdoms;

import java.util.*;
import java.nio.file.Files;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

/** Both settlements and the independent houses must have a counter and a
 * distinct discovery. Restore merchant identities and patron data on return. */
final class SupplyChecks {
    private static void stop(WorldChecks x,TownTrade shop,Site p,boolean back)throws Exception{
        int h=p.house();
        BlockPos centre=p.at(0,1,0);
        CityChecks.load(x,centre,3);
        int side=h==8?-5:h==9?10:8,depth=h==8?25:h==9?19:23;
        var box=p.at(side,1,depth);
        x.verify(x.w.getBlockEntity(box) instanceof ChestBlockEntity,"supply "+box);
        var chest=(ChestBlockEntity)x.w.getBlockEntity(box);
        if(back){
            x.verify(chest.getItem(2).is(Items.EMERALD)&&chest.getItem(2).getCount()==13,"private supplies");
            x.verify(!chest.getPersistentData().contains("DragonholdDiscovery"),"never recapture a chest");
        }else{
            x.verify(chest.getPersistentData().getString("DragonholdDiscovery").equals("1/"+p.key()+"/meeting/supplies"),"supply provenance");
            chest.unpackLootTable(x.host);
            x.verify(!chest.isEmpty(),"supply contents");
            chest.clearContent();chest.unpackLootTable(x.host);
            x.verify(chest.isEmpty(),"no second draw");
            x.w.removeBlock(box,false);
            x.w.setBlock(box,Blocks.CHEST.defaultBlockState(),Masonry.FLAGS);
            var personal=(ChestBlockEntity)x.w.getBlockEntity(box);
            personal.setItem(2,new ItemStack(Items.EMERALD,13));personal.setChanged();
        }
        if(h==Crown.MARKET)x.verify(x.w.getBlockEntity(p.at(2,1,32)) instanceof SignBlockEntity sign&&
            !sign.getFrontText().getMessage(1,false).getString().isEmpty(),"currency board");
        var b=Blueprint.forSite(p).beds.get(0);
        var feet=p.at(b.x(),b.floor()+1,b.z());
        shop.pos=p.at(b.jobX(),b.floor()+1,b.jobZ());
        if(back)x.verify(x.watch.book.tenant(p,0)!=null,"independent roster");
        x.host.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        shop.staff(p,0,feet,"market");
        say("LOOT-01 "+p.label()+" supply="+box+" private="+back);
    }
    static void run(WorldChecks x,String phase)throws Exception{
        boolean back=phase.startsWith("worldSupplyBack");
        boolean wayside=phase.endsWith("Stops");
        int house=wayside?-1:Integer.parseInt(phase.replace("worldSupply","").replace("Back",""));
        var trader=new TownTrade(x);
        if(Files.isRegularFile(trader.inventory))trader.restore();
        var who=x.host.getInventory();
        var sites=x.watch.chart.sites.stream().filter(p->wayside?p.house()>=8&&p.type()!=0:
            p.house()==house&&(house>=8?p.type()==0:p.type()!=0)).toList();
        x.verify(sites.size()==(wayside?6:house>=8?1:2),"outlying sites");
        if(!back)who.clearContent();
        for(var p:sites){
            int h=p.house();
            if(h>=8)stop(x,trader,p,back);
            else{
                YardChecks.explore(x,p,back);
                var plan=CityPlan.of(p);
                var shop=plan.shops.get(0);
                if(back)x.verify(x.watch.book.tenant(p,plan.trader(shop))!=null,"saved merchant");
                trader.select(p,shop.profile());
            }
            var report=trader.market.open(x.host,trader.pos,trader.counter).view();
            var key=report.rows().stream().map(TradeView.Row::id)
                .filter(id->Goods.get(h,id).kind()==Goods.Kind.SELL).findFirst().orElseThrow();
            var row=report.rows().stream().filter(r->r.id().equals(key)).findFirst().orElseThrow();
            x.verify(row.left()==Goods.get(h,key).limit()-(back?1:0),"same procurement window "+p+" "+row);
            if(!back){
                var bid=Goods.get(h,key);
                var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(bid.item()));
                who.items.set(10,new ItemStack(Objects.requireNonNull(item),bid.count()));
                trader.act(key,1,SOLD);
            }
            else x.verify(report.wallet()>0,"kept money");
        }
        x.verify(trader.market.book.sequence==sites.size(),"one payment per stand");
        trader.save();
        say("BLD-02 LOOT-01 "+phase+" PASS "+x.checked+" receipts="+trader.market.book.sequence+" wallet="+new Tray(x.host).total());
    }
}
