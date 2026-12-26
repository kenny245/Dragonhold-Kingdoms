package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.Warehouse.*;

/** Small, paid improvements to new market districts. Work groups are fixed
 * at authoring time. An edit, missing block or unloaded corner cancels the
 * entire attempt before any goods are consumed. */
final class MarketWorks {
    private MarketWorks(){}
    record Change(BlockPos at,BlockState before,BlockState after){}
    record Batch(int id,int phase,List<Change> changes){
        int mask(){return 1<<id;}
        Map<Integer,Integer> bill(){
            return switch(id){
                case 0->Map.of(ROCK,changes.size(),slot("coal"),3,BREAD,2);
                case 5->Map.of(slot("stone_bricks"),changes.size(),slot("iron_ingot"),1,BREAD,2);
                default->Map.of(WOOD,1,slot("white_wool"),10,slot("iron_ingot"),1,BREAD,1);
            };
        }
    }
    private static int slot(String item){return MarketGoods.BY_ITEM.get(item).slot();}
    static List<Batch> plan(List<CityPlan.Point> points,Rotation rotation){
        var batches=new TreeMap<Integer,Batch>();
        for(var p:points)if(p.kind().equals("upgrade")){
            int id=Integer.parseInt(p.district().substring("batch_".length()));
            var batch=batches.computeIfAbsent(id,i->new Batch(i,p.phase(),new ArrayList<>()));
            if(id<0||id>5||batch.phase()!=p.phase()||batch.changes.size()>=32)
                throw new IllegalArgumentException("Invalid improvement "+p.id());
            String[] states=p.profile().split(">");
            var before=Blueprint.parse(states[0],rotation);
            var after=Blueprint.parse(states[1],rotation);
            if(before.hasBlockEntity()||after.hasBlockEntity()||before==after)
                throw new IllegalArgumentException("Unsafe improvement "+p.id());
            batch.changes.add(new Change(p.at(),before,after));
        }
        return List.copyOf(batches.values());
    }
    private static boolean commercial(Site s){
        return s.districts()&&s.house()>0&&s.house()<=7&&s.type()!=0&&s.variant()==2;
    }
    static void step(Frontier f,long stamp){
        if(stamp%120!=0||f.deposits.stopped())return;
        for(var s:f.watch.chart.sites)if(commercial(s)&&f.near(s.at(0,1,0),100)&&!f.sim.held(s.key())&&
                f.watch.landmarks.status(s).valid()&&improve(f,s,s.key(),6,CityPlan.of(s).upgrades))return;
        for(var t:f.sim.towns)if(t.layout==2&&t.surveyed&&t.made>=4&&!t.fallen()&&!t.frozen&&
                !t.invalidWork()&&f.near(new BlockPos(t.x,t.base,t.z),100)&&f.sim.contest(t.id)==null&&
                !f.watch.court.stopped(t)&&improve(f,Charter.base(t),Justice.FRONTIER+t.id,t.made,Charter.plan(t).upgrades))return;
    }
    static boolean improve(Frontier f,Site s,int key,int phase,List<Batch> plan){
        var owner=Provision.owner(f,key);
        if(owner==null||f.deposits.stopped()||f.watch.court.response.sealed(key))return false;
        int mask=f.ledger.improved.getOrDefault(key,0);
        if(plan.stream().allMatch(b->(b.mask()&mask)!=0))return false;
        var center=s.at(0,1,0);
        if(!Watch.loaded(f.world,center,1)||Watch.nearDragon(f.world,center,38)||f.watch.court.response.unsafe(center))return false;
        for(var bay:owner.warehouse.bays){
            if(bay.site!=key||bay.broken||f.deposits.held(bay.at))continue;
            var dock=Granary.at(f,BlockPos.of(bay.at));
            if(dock==null||!dock.open()||dock.owner()!=owner)continue;
            for(var batch:plan){
                if((mask&batch.mask())!=0||phase<batch.phase())continue;
                var bill=batch.bill();
                if(!funded(owner,bay,bill)||!execute(f,s,batch))continue;
                for(var e:bill.entrySet()){
                    int n=owner.warehouse.take(owner,bay,e.getKey(),e.getValue(),"#"+key+"/"+batch.id(),false);
                    if(n!=e.getValue())throw new IllegalStateException("Workshop balance changed during construction");
                }
                f.ledger.improved.put(key,mask|batch.mask());f.changed();return true;
            }
        }
        return false;
    }
    private static boolean funded(Expanse.Stores s,Bay b,Map<Integer,Integer> bill){
        for(var e:bill.entrySet()){
            int reserve=e.getKey()==BREAD?Expanse.SURVIVAL_GRAIN:0;
            if(s.warehouse.available(s,b,e.getKey())<e.getValue()+reserve)return false;
        }
        return true;
    }
    private static boolean execute(Frontier f,Site site,Batch batch){
        var w=f.world;
        var positions=new ArrayList<BlockPos>();
        for(var change:batch.changes){
            var p=change.at;
            var at=site.at(p.getX(),p.getY(),p.getZ());
            if(!Watch.loaded(w,at,1)||w.getBlockState(at)!=change.before||
                f.ledger.claims.protectedAt(at)||f.watch.court.response.unsafe(at)||
                !w.getEntities(null,new AABB(at)).isEmpty())return false;
            if(change.before.isAir()){
                var floor=at.atY(site.y());
                if(w.getBlockState(floor).isAir()||f.ledger.claims.obstructs(w,at,site.y(),at.getY())||
                    w.getBlockState(at.below()).hasBlockEntity())return false;
            }
            positions.add(at);
        }
        // All writes replace only ordinary, unowned terrain or plain roof blocks.
        for(int i=0;i<positions.size();i++){
            if(w.setBlock(positions.get(i),batch.changes.get(i).after,Masonry.FLAGS))continue;
            for(int j=i-1;j>=0;j--)w.setBlock(positions.get(j),batch.changes.get(j).before,Masonry.FLAGS);
            return false;
        }
        return true;
    }
}
