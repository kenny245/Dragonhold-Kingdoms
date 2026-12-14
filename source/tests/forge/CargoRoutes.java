package realm.kingdoms;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

final class CargoRoutes extends Farm {
    CargoRoutes(Scenario a)throws Exception{super(a);}
    private final List<BlockPos> stamped=new ArrayList<>();
    private void cycles(int realm,int turn){
        var town=x.town;
        var site=Charter.base(town);
        for(var task:Charter.plan(town).crops){
            var crop=(net.minecraft.world.level.block.CropBlock)task.state().getBlock();
            x.w.setBlock(site.at(task.x(),task.y(),task.z()),crop.getStateForAge(crop.getMaxAge()),Masonry.FLAGS);
        }
        collect();
        var workers=new Pioneer[]{worker(),worker(Pioneer.LOGGER),worker(Pioneer.MINER)};
        int[] trips=new int[3];
        var closed=new Expanse.LocalLoad[3];
        for(int i=1;i<=4800;i++){
            x.pass(1);
            for(var u:workers)x.w.tickNonPassenger(u);
            if(i%20!=0)continue;
            x.f.workers.clear();collect();
            for(int j=0;j<3;j++){
                var lot=town.loads[j];
                if(lot!=closed[j]&&lot.state==Expanse.LocalLoad.State.RECEIVED){
                    trips[j]++;closed[j]=lot;
                }
            }
            if(trips[0]>=2&&trips[1]>=2&&trips[2]>=2)break;
        }
        String detail="cycles "+realm+"/"+turn+" "+Arrays.toString(trips);
        for(int j=0;j<3;j++)if(trips[j]<2)detail+=" "+workers[j].blockPosition()+" "+town.loads[j].state;
        say("CP3 "+detail);
        x.expect(trips[0]>=2&&trips[1]>=2&&trips[2]>=2&&town.hauls==Arrays.stream(trips).sum()&&
            x.m.realms[realm].harvest==town.hauls*2,detail);
    }
    int exercise(int realm,int turn,int rank,boolean captured,boolean repeat)throws Exception{
        x.base();
        for(var p:stamped)x.w.setBlock(p,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        stamped.clear();x.terrain();x.w.setDayTime(1000);
        var t=x.town;t.stage=rank;t.builder=t.occupier=realm;t.azimuth=turn;
        x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);
        var plan=Charter.plan(t);var site=Charter.base(t);
        for(int stage=1;stage<=rank;stage++){
            for(var item:plan.phases.get(stage)){
                var p=site.at(item.x(),item.y(),item.z());
                x.expect(x.f.works.place(t,item,p)>=0,"cannot construct "+realm+" "+p+" "+t.reason);
                stamped.add(p);
            }
            t.made=stage;
        }
        x.cRefresh();
        if(repeat){cycles(realm,turn);return 0;}
        // Start each lot with its normal worker already at the work area.
        // Seed the ledger if the physical crop is not ready yet. The other
        // fixtures exercise cutting. From here, all movement uses the real AI.
        collect();
        int[] roles={Pioneer.FARMHAND,Pioneer.LOGGER,Pioneer.MINER};
        String starts="";
        for(int j=0;j<3;j++){
            var u=worker(roles[j]);
            starts+=j+":"+(u.getBlockX()-X)+","+(u.getBlockZ()-Z)+" ";
            if(!t.loads[j].pending())x.expect(x.m.harvested(t,j+1)!=null,"lot");
        }
        if(captured){x.m.occupy(t,(realm+1)%8);x.cRefresh();}
        collect();
        var workers=new Pioneer[]{worker(roles[0]),worker(roles[1]),worker(roles[2])};
        int[] finish={0,0,0};
        for(int i=1;i<=1500;i++){
            x.pass(1);
            for(var u:workers)if(u.isAlive()&&!u.isRemoved())x.w.tickNonPassenger(u);
            if(i%20==0){
                x.f.workers.clear();collect();
                for(int j=0;j<3;j++)if(finish[j]==0&&t.loads[j].state==Expanse.LocalLoad.State.RECEIVED)finish[j]=i;
                if(finish[0]>0&&finish[1]>0&&finish[2]>0)break;
            }
        }
        int missing=0;
        String why="";
        for(int j=0;j<3;j++)if(finish[j]==0){
            missing++;var u=worker(roles[j]);
            why+=" STALL job="+j+" xyz="+(u.getBlockX()-X)+","+(u.getBlockY()-Y)+","+(u.getBlockZ()-Z)+" "+t.loads[j].report(t.occupier);
        }
        if(missing>0)say("CP3 route "+realm+" rotation="+turn+" tier="+rank+" capture="+captured+" starts="+starts+" ticks="+Arrays.toString(finish)+why);
        return missing;
    }
    static void run(Scenario a)throws Exception{
        var q=new CargoRoutes(a);
        int failed=0;
        for(boolean transfer:new boolean[]{false,true})for(int turn=0;turn<4;turn++){
            int stalled=0;
            for(int k=7;k>=0;k--)stalled+=q.exercise(k,turn,6,transfer,false);
            failed+=stalled;
            say("CP3 turn="+turn+" transfer="+transfer+" missing="+stalled);
        }
        say("CP3 advanced cargo routes reached="+(192-failed)+" missing="+failed);
        q.x.expect(failed==0,"late-stage physical warehouse");
        for(int k=7;k>=0;k--)q.exercise(k,k%4,6,false,true);
        say("CP3 all three trades completed multiple unassisted cycles across eight charters");
    }
}
