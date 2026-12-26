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
        // Straddle a region boundary, so the driver can keep just one of
        // the two post-build chunk files while restoring the old ledger.
        var model=new Site(3,1,0,64,0,1,2,true);
        int min=CityPlan.of(model).upgrades.get(1).changes().stream()
            .mapToInt(ch->model.dx(ch.at().getX(),ch.at().getZ())).min().orElseThrow();
        var place=new Site(3,1,511-min,64,144,1,2,true);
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
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)w.getChunk((place.x()>>4)+x,(place.z()>>4)+z);
        var bay=depot.bays.stream().filter(b->b.site==key).findFirst().orElseThrow();
        var job=CityPlan.of(place).upgrades.get(1);
        boolean paid=(f.ledger.improved.getOrDefault(key,0)&job.mask())!=0;
        boolean building=phase.equals("worksPay")||phase.equals("worksOldTerrain");
        boolean partial=phase.equals("worksPartial");
        boolean drift=partial||phase.equals("worksOldLedger");
        ok(paid==(!phase.equals("worksPay")&&!drift),"selected ledger");
        if(drift)ok(depot.take(realm,bay,BREAD,1,"resident meal before survey",false)==1,"unrelated meal");
        int loaves=drift||phase.equals("worksPartialBack")?128:129;
        int existing=0;
        ok(bay.raw(26)==(paid?20:30),"wool checkpoint");
        for(var change:job.changes()){
            var p=change.at();
            var cell=place.at(p.getX(),p.getY(),p.getZ());
            boolean old=building||partial&&cell.getX()>=512;
            if(!old)existing++;
            ok(w.getBlockState(cell)==(old?change.before():change.after()),"selected terrain");
        }
        if(partial)ok(existing>0&&existing<job.changes().size(),"actual partial write");
        boolean applied=MarketWorks.improve(f,place,key,6,List.of(job));
        ok(applied==(building||!paid),"repair missing side "+phase);
        ok(!MarketWorks.improve(f,place,key,6,List.of(job)),"idempotent repair");
        for(var change:job.changes()){
            var p=change.at();
            ok(w.getBlockState(place.at(p.getX(),p.getY(),p.getZ()))==change.after(),"finished cell");
        }
        ok((f.ledger.improved.get(key)&job.mask())!=0&&bay.raw(26)==20&&bay.raw(19)==19&&realm.wood==95&&realm.grain==loaves,
            "exactly one debit");
        if(!phase.equals("worksPay")&&!partial){
            for(var change:job.changes()){
                var p=change.at();
                w.setBlock(place.at(p.getX(),p.getY(),p.getZ()),change.before(),Masonry.FLAGS);
            }
            ok(!MarketWorks.improve(f,place,key,6,List.of(job))&&bay.raw(26)==20,"player removed roof is final");
            var p=job.changes().get(0).at();
            ok(w.getBlockState(place.at(p.getX(),p.getY(),p.getZ()))==job.changes().get(0).before(),"no free reconstruction");
        }
        w.getDataStorage().save();
        System.out.println("CHECK "+phase+" "+existing+" -> "+job.changes().size()+
            " cells, one roof payment, 20 wool / 19 iron / 95 wood / "+loaves+" bread");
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
