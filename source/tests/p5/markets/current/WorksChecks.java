package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.*;
import static realm.kingdoms.Warehouse.*;

/** Independent chunk and frontier cuts. Only exact paid work may be retried. */
final class WorksChecks {
    static void run(ServerLevel w,String phase)throws Exception{
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);set(null,"live",watch);set(watch,"marked",true);
        if(watch.frontier==null)set(watch,"frontier",new Frontier(watch,w));
        var f=watch.frontier;
        var place=new Site(3,1,144,64,144,1,2,true);
        int key=place.key();
        var realm=f.sim.realms[3];var depot=realm.warehouse;
        if(phase.equals("worksStage")){
            BoroughChecks.build(watch,w,place);
            var install=Provision.class.getDeclaredMethod("city",Frontier.class,Site.class);
            install.setAccessible(true);install.invoke(null,f,place);
            var bay=depot.bays.stream().filter(b->b.site==key).findFirst().orElseThrow();
            depot.put(realm,bay,26,30,"wool");depot.put(realm,bay,19,20,"iron");
            realm.wood=96;realm.grain=130;
            f.changed();w.getDataStorage().save();
            System.out.println("CHECK staged original street and complete material account");
            return;
        }
        watch.chart.sites=List.of(place);
        watch.court.map.sites.put(key,new Justice.Place(key,3,place.x(),place.z(),place.label()));
        watch.court.map.radii.put(key,48);watch.court.map.established.add(key);
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)w.getChunk(9+x,9+z);
        var bay=depot.bays.stream().filter(b->b.site==key).findFirst().orElseThrow();
        var job=CityPlan.of(place).upgrades.get(1);
        boolean paid=(f.ledger.improved.getOrDefault(key,0)&job.mask())!=0;
        boolean building=phase.equals("worksPay")||phase.equals("worksOldTerrain");
        ok(paid==(!phase.equals("worksPay")&&!phase.equals("worksOldLedger")),"selected ledger");
        ok(bay.raw(26)==(paid?20:30),"wool checkpoint");
        for(var change:job.changes()){
            var p=change.at();
            ok(w.getBlockState(place.at(p.getX(),p.getY(),p.getZ()))==(building?change.before():change.after()),"selected terrain");
        }
        boolean applied=MarketWorks.improve(f,place,key,6,List.of(job));
        ok(applied==(building||!paid),"repair missing side "+phase);
        ok(!MarketWorks.improve(f,place,key,6,List.of(job)),"idempotent repair");
        for(var change:job.changes()){
            var p=change.at();
            ok(w.getBlockState(place.at(p.getX(),p.getY(),p.getZ()))==change.after(),"finished cell");
        }
        ok((f.ledger.improved.get(key)&job.mask())!=0&&bay.raw(26)==20&&bay.raw(19)==19&&realm.wood==95&&realm.grain==129,
            "exactly one debit");
        if(!phase.equals("worksPay")){
            for(var change:job.changes()){
                var p=change.at();
                w.setBlock(place.at(p.getX(),p.getY(),p.getZ()),change.before(),Masonry.FLAGS);
            }
            ok(!MarketWorks.improve(f,place,key,6,List.of(job))&&bay.raw(26)==20,"player removed roof is final");
            var p=job.changes().get(0).at();
            ok(w.getBlockState(place.at(p.getX(),p.getY(),p.getZ()))==job.changes().get(0).before(),"no free reconstruction");
        }
        w.getDataStorage().save();
        System.out.println("CHECK "+phase+" "+job.changes().size()+" cells, one roof payment, 20 wool / 19 iron / 95 wood / 129 bread");
    }
    static void network(Frontier f,Expanse.Town town){
        var w=f.world;var site=Charter.base(town);
        int key=Justice.FRONTIER+town.id;
        var capital=f.sim.realms[0];
        town.occupier=0;town.paint=0;
        f.watch.court.map.sites.put(key,new Justice.Place(key,0,town.x,town.z,town.name));
        var dock=Provision.border(f,town);
        ok(dock!=null&&dock.open()&&dock.house()==0,"working crown depot");
        town.local.grain=100;town.local.stone=100;town.local.wood=100;
        for(int i=1;i<=12;i++){
            var at=new BlockPos(4,64,4+i);
            w.getChunkAt(at);w.setBlock(at,Mint.GRANARY.get().defaultBlockState(),2);
            ok(capital.warehouse.add(0,at.asLong())!=null,"real remote bay");
        }
        var batches=Charter.plan(town).upgrades;
        var roof=batches.get(1);
        dock.store().put(town.local,dock.bay(),26,10,"wool");
        dock.store().put(town.local,dock.bay(),19,2,"iron");
        dock.store().put(town.local,dock.bay(),45,8,"stone bricks");
        dock.store().put(town.local,dock.bay(),15,3,"coal");
        Provision.route(f);
        ok(dock.count(26)<10&&dock.count(45)<8,"fixture split by real Crown route");
        int before=town.local.grain+capital.grain;
        ok(MarketWorks.improve(f,site,key,6,List.of(roof)),"warehouse network gathers a roof bill");
        ok(!MarketWorks.improve(f,site,key,6,List.of(roof)),"no second roof charge");
        ok(town.local.grain+capital.grain==before-1,"actual meal for roof");
        Provision.route(f);
        ok(MarketWorks.improve(f,site,key,6,List.of(batches.get(5))),"second distributed bill");
        for(int i:new int[]{19,26,45,15}){
            int n=capital.warehouse.bays.stream().mapToInt(b->b.raw(i)).sum()+dock.count(i);
            ok(n==(i==15?3:0),"real paid quantities "+i+" left "+n);
        }
        System.out.println("CHECK distributed construction, 14 depots, one awning and masonry upgrade, no extra debit");
    }
}
