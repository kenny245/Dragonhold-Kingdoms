package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Common farm fixture. Only APIs available in the comparison JAR are used. */
class Farm {
    final FrontierWorld x;
    Farm(Scenario a)throws Exception{
        x=new FrontierWorld(a);
        x.prepare(X,Z,4);
    }
    void start()throws Exception{
        x.base();x.terrain();
        x.town.made=x.town.stage=2;x.town.base=Y-1;x.cRefresh();
        x.m.realms[1].grain=x.m.realms[2].grain=80;
        x.w.setDayTime(1000L);
    }
    BlockPos crop(){
        var task=Charter.plan(x.town).crops.get(0);
        return Charter.base(x.town).at(task.x(),task.y(),task.z());
    }
    int age(){return x.w.getBlockState(crop()).getValue(CropBlock.AGE);}
    void collect(){x.f.workers.collect(x.town,Charter.plan(x.town));}
    Human worker(){return worker(Human.FARMHAND);}
    Human worker(int role){
        for(var e:x.w.getAllEntities())if(e instanceof Human p&&p.crew()&&p.isAlive()&&!p.isRemoved()&&
             p.house()==x.town.occupier&&p.project==x.town.id&&p.role()==role&&p.journey==0)return p;
        throw new AssertionError("Missing farm worker");
    }
    void move(int dx,int dz){
        var pos=Charter.base(x.town).at(dx,1,dz);
        worker().moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
    }
    void reap(){
        BlockPos pos=crop();
        var plant=(CropBlock)Charter.plan(x.town).crops.get(0).state().getBlock();
        x.w.setBlock(pos.below(),Blocks.FARMLAND.defaultBlockState(),Masonry.FLAGS);
        x.w.setBlock(pos,plant.getStateForAge(plant.getMaxAge()),Masonry.FLAGS);
        collect();
        worker().moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        x.f.workers.clear();collect();
        x.expect(age()==1&&x.town.hauls==0,"crop harvested before delivery");
    }
    void balances(int old,int current,int trips){
        x.expect(x.m.realms[1].grain==old&&x.m.realms[2].grain==current&&x.town.hauls==trips,
            "grain "+x.m.realms[1].grain+"/"+x.m.realms[2].grain+" trips "+x.town.hauls);
    }
    static void compare(Scenario a)throws Exception{
        var f=new Farm(a);
        for(int mode=0;mode<3;mode++){
            f.start();f.reap();f.balances(80,80,0);
            if(mode==1)f.x.saveAndReturn();
            if(mode==2)f.x.town.occupier=2;
            f.collect();f.move(-3,0);f.collect();
            f.balances(mode==0?82:80,mode==2?82:80,mode==1?0:1);
            f.x.expect(f.age()==1,"changed crop persists");
        }
        say("CP3 control reproduced: normal 82/80, ledger reload 80/80, reflag without handover 80/82");
    }
}
