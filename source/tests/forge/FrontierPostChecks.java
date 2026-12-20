package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBannerBlock;

/** Only the two chunks across a southern gate are present. The far wall
 * must stay unloaded through each dispatch, including the failed ones. */
final class FrontierPostChecks {
    static void run(Scenario s)throws Exception{
        s.reset();
        var w=s.w;
        int x=2080,z=2080,y=64;
        for(int cx:new int[]{(x-1)>>4,x>>4})w.getChunk(cx,(z+24)>>4);
        var ledger=Ledger.get(w);
        ledger.sim=new Expanse();
        var f=new Frontier(s.watch,w,ledger);
        FrontierWorld.put(s.watch,"frontier",f);
        s.hero.moveTo(x+.5,y+1,z+21.5,0,0);
        var back=new BlockPos(x,y,z-24);
        s.ok(!Watch.loaded(w,back,0),"far wall deliberately absent");
        for(int h=0;h<=7;h++){
            var town=new Expanse.Town(h,h!=0);
            town.id=1;town.name="Gate";town.x=x;town.z=z;town.y=y-1;town.base=y;
            town.claimed=town.surveyed=true;town.paint=h;town.stage=town.made=5;
            f.sim.towns.clear();f.sim.towns.add(town);
            s.watch.court.map.refresh();
            var plan=Charter.plan(town);
            var site=Charter.base(town);
            var route=plan.posts.get(3).station();
            var start=site.at(route.x(),route.floor()+1,route.z());
            var end=site.at(route.toX(),route.floor()+1,route.toZ());
            var flag=plan.emblems.stream().filter(t->t.x()==route.x()&&t.z()==route.z()+1&&
                t.state().getBlock() instanceof WallBannerBlock).findFirst().orElseThrow();
            var banner=site.at(flag.x(),flag.y(),flag.z());
            s.ok(!f.works.safeCell(town)&&Watch.loaded(w,start,6)&&Watch.loaded(w,end,1)&&
                Watch.loaded(w,banner,0),"only the local patrol is loaded");
            for(var floor:plan.surfaces)if(floor.x()==route.x()&&(floor.z()==route.z()||floor.z()==route.toZ()))
                w.setBlock(site.at(floor.x(),0,floor.z()),floor.state(),Masonry.FLAGS);
            w.setBlock(banner.north(),Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
            w.setBlock(banner,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            var ground=w.getBlockState(start.below());
            int loaded=w.getChunkSource().getLoadedChunksCount();
            int slot=2000+8*town.id+3;
            s.watch.postBudget=1;
            f.pulse();s.ok(!s.watch.active.containsKey(slot),"missing charter flag");
            w.setBlock(banner,flag.state(),Masonry.FLAGS);
            w.setBlock(start.below(),Blocks.OBSIDIAN.defaultBlockState(),Masonry.FLAGS);
            f.pulse();s.ok(!s.watch.active.containsKey(slot),"foreign floor despite safe footing");
            w.setBlock(start.below(),ground,Masonry.FLAGS);
            town.protect(route.x(),route.z());
            f.pulse();s.ok(!s.watch.active.containsKey(slot),"protected column");
            town.preserve=new long[0];
            town.made=4;f.pulse();s.ok(!s.watch.active.containsKey(slot),"gate not yet built");
            town.made=5;town.occupier=-1;f.pulse();s.ok(!s.watch.active.containsKey(slot),"abandoned gate");
            town.occupier=(h+1)%8;f.pulse();s.ok(!s.watch.active.containsKey(slot),"flag handover pending");
            town.paint=town.occupier;f.pulse();s.ok(!s.watch.active.containsKey(slot),"old banner does not confirm transfer");
            town.paint=town.occupier=h;
            f.pulse();var guard=s.watch.active.get(slot);
            s.ok(guard!=null&&guard.house()==h&&guard.guard()&&guard.duty()==route.role(),
                "ordinary post active under banner "+h);
            s.watch.postBudget=1;f.pulse();
            s.ok(s.watch.active.get(slot)==guard&&!Watch.loaded(w,back,0)&&!f.works.safeCell(town)&&
                w.getChunkSource().getLoadedChunksCount()==loaded,"same guard, no off-screen loads");
            s.watch.active.remove(slot);guard.discard();
        }
        ForgeCheck.say("P5 partial gate, Orange and seven realms, ownership, damage, no extra loads PASS "+s.checks);
    }
}
