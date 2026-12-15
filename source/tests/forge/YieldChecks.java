package realm.kingdoms;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.ForgeCheck.say;

/** Reproduce the three-block step at the fourth-district foundation. East
 * looks clear from above, but the only walkable exit is the level trench. */
final class YieldChecks {
    static void run(Scenario a)throws Exception{
        var x=new FrontierWorld(a);
        x.prepare(X,Z,4);x.base();x.terrain();
        var t=x.town;
        t.builder=t.occupier=0;t.made=3;t.stage=t.advanceTo=4;t.cursor=410;t.azimuth=3;t.base=66;
        var plan=Charter.plan(t);var job=plan.phases.get(4).get(410);
        var at=Charter.base(t).at(job.x(),job.y(),job.z());
        x.expect(job.ground()&&job.x()==13&&job.z()==0,"same foundation");
        int low=t.base-2;
        for(int x1=-6;x1<=6;x1++)for(int z=-6;z<=6;z++){
            if(x1==0&&z<=0)continue;
            for(int y=low;y<=t.base;y++)x.w.setBlock(at.offset(x1,y-t.base,z),Blocks.STONE.defaultBlockState(),2);
        }
        a.tableTime(10500);
        x.hero.moveTo(at.getX()+.5,low,at.getZ()+.5,0,0);
        x.f.works.advance(t,plan);
        x.expect(t.cursor==410&&t.hold==Expanse.OBSTRUCTED&&x.w.isEmptyBlock(at)&&x.hero.getY()==low,"player waits, no forced displacement");
        x.hero.moveTo(X-18,Y,Z,0,0);
        var pet=a.add(EntityType.WOLF,1,1);pet.setTame(true);
        pet.moveTo(at.getX()+.5,low,at.getZ()+.5,0,0);pet.setOnGround(true);
        x.f.works.advance(t,plan);
        x.expect(t.cursor==410&&pet.getNavigation().getPath()==null&&x.w.isEmptyBlock(at),"pet remains protected");
        pet.discard();
        var sheep=a.add(EntityType.SHEEP,1,1);
        sheep.moveTo(at.getX()+.55,low,at.getZ()+.55,0,0);sheep.setOnGround(true);
        var edge=Frontier.ground(x.w,at.getX()+4,at.getZ());
        var first=sheep.getNavigation().createPath(edge,0);
        x.expect(edge.getY()==low+3&&(first==null||!first.canReach()),"first clear square is unreachable");
        int chunks=x.w.getChunkSource().getLoadedChunksCount();
        x.f.works.advance(t,plan);
        var chosen=sheep.getNavigation().getPath();
        say("P3 CP8 foundation 410, east="+edge+", chosen="+(chosen==null?"none":chosen.getTarget()+" reachable="+chosen.canReach()));
        x.expect(t.cursor==410&&x.w.isEmptyBlock(at)&&chosen!=null&&chosen.canReach()&&chosen.getTarget().getY()==low,"reachable exit while work waits");
        int ticks=0;
        while(ticks++<120&&t.cursor==410){
            x.pass(1);x.w.tickNonPassenger(sheep);x.f.works.advance(t,plan);
        }
        x.expect(t.cursor>410&&!x.w.isEmptyBlock(at)&&sheep.isAlive()&&sheep.getHealth()==sheep.getMaxHealth(),"real walk, then fill");
        x.expect(x.w.getChunkSource().getLoadedChunksCount()==chunks,"no extra terrain");
        say("P3 CP8 protected player and pet, walking sheep, resumed in "+ticks+" ticks on loaded land");
    }
}
