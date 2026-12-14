package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Common fixture for the CP5 control and the candidate. */
class BlockedTown extends Farm {
    BlockedTown(Scenario a)throws Exception{super(a);}
    void build()throws Exception{
        x.base();x.terrain();
        x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);x.w.setDayTime(1000L);
        var t=x.town;t.stage=6;t.made=0;t.advanceTo=6;
        var plan=Charter.plan(t);var site=Charter.base(t);
        for(int step=1;step<=5;step++){
            for(var item:plan.phases.get(step)){
                var dest=site.at(item.x(),item.y(),item.z());
                x.expect(x.f.works.place(t,item,dest)>=0,"physical phase "+step+" "+dest);
            }
            t.made=step;
        }
        x.m.realms[1].grain=100;t.residents=10;t.order=90;t.age=0;
        x.cRefresh();
    }
    BlockPos next(){
        var t=x.town;var task=Charter.plan(t).phases.get(6).get(t.cursor);
        return Charter.base(t).at(task.x(),task.y(),task.z());
    }
    void block(){
        var at=next();
        x.expect(x.w.isEmptyBlock(at),"unbuilt space for chest "+at);
        x.place(at,Blocks.CHEST.defaultBlockState());
        var chest=(ChestBlockEntity)x.w.getBlockEntity(at);
        chest.setItem(7,new ItemStack(Items.EMERALD,13));
        x.f.buildNext(x.w.getGameTime());
        x.m.danger(x.town,"龙袭",36);
        x.expect(x.town.trauma==36,"shock before first watch");
        protectedSite();
    }
    void protectedSite(){
        var t=x.town;
        x.expect(t.x==X&&t.z==Z&&t.base==Y&&t.frozen&&t.cursor==0&&t.made==5&&t.stage==6,"same held work order");
        x.expect(x.w.getBlockEntity(next()) instanceof ChestBlockEntity c&&c.getItem(7).is(Items.EMERALD)&&c.getItem(7).getCount()==13,"chest and inventory");
        x.expect(x.f.ledger.claims.at(x.w,next()),"player claim still held");
    }
    static void prior(Scenario a)throws Exception{
        var q=new BlockedTown(a);var x=q.x;
        q.build();q.block();
        var plain=BookIO.JSON.fromJson(BookIO.JSON.toJson(x.m),Expanse.class);
        plain.town(1).frozen=false;
        for(int i=0;i<6;i++){
            x.m.advance(x.f.geo,k->false,false);plain.advance(x.f.geo,k->false,false);
        }
        q.protectedSite();
        x.expect(x.town.age==0&&x.town.trauma==36&&plain.town(1).age==6&&plain.town(1).trauma==0,"prior blanket freeze");
        say("CP6 control reproduced: held 0/36, clear 6/0, same initial town, chest preserved");
    }
}
