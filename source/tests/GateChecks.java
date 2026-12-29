package realm.kingdoms.client;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import realm.kingdoms.Site;
import realm.kingdoms.StreetGuide.Stop;
import static realm.kingdoms.client.GateSurvey.State.*;
import static realm.kingdoms.client.StreetChecks.check;

final class GateChecks {
    static final class Lane implements BlockGetter {
        final Map<BlockPos,Block> blocks=new HashMap<>();
        public BlockEntity getBlockEntity(BlockPos at){return null;}
        public FluidState getFluidState(BlockPos at){return getBlockState(at).getFluidState();}
        public BlockState getBlockState(BlockPos at){
            check(Math.abs(at.getX())+Math.abs(at.getZ())<=16,"local check within 16");
            return blocks.getOrDefault(at,at.getY()<0?Blocks.STONE:Blocks.AIR).defaultBlockState();
        }
        public int getHeight(){return 384;}
        public int getMinBuildHeight(){return -64;}
    }
    static void walking(){
        var lane=new Lane();var path=new NearRoad();
        var p=BlockPos.ZERO;var goal=p.east(6);
        for(var block:List.of(Blocks.SANDSTONE,Blocks.SPRUCE_SLAB,Blocks.OAK_STAIRS)){
            lane.blocks.put(p.east(),block);path.clear();
            check(path.aim(lane,p,goal,0).equals(goal)&&!path.blocked,"one step up or down "+block);
        }
        lane.blocks.put(p.east().above(2),Blocks.OAK_LEAVES);
        var first=path.aim(lane,p,goal,5);
        check(first.getZ()!=0&&!path.blocked,"overhang requires shoulder");
        check(path.aim(lane,p,goal.west(),6).equals(first),"retain passable detour on a new corner");
        lane.blocks.put(first,Blocks.BRICKS);
        lane.blocks.put(first.above(),Blocks.BRICKS);
        check(path.aim(lane,p,goal,7).getZ()==-first.getZ(),"wall invalidates held step");
        lane.blocks.clear();path.clear();
        // Jadeport workshop, approaching the turn from z=6930. The street
        // continues west on z=6929. Never project west through the facade.
        for(int x=1;x<=9;x++)for(int y=0;y<3;y++)lane.blocks.put(p.west(x).above(y),Blocks.SMOOTH_SANDSTONE);
        var turn=p.north().west(10);
        check(path.aim(lane,p,turn,8).equals(p.north())&&!path.blocked,"return to the street before turning");
        var lead=p.north();
        for(int i=0;i<4;i++){
            var next=path.aim(lane,lead,turn,9+i);
            check(next.getZ()==-1&&next.getX()<lead.getX()&&!path.blocked,"follow the workshop facade");
            lead=next;
        }
        lane.blocks.clear();path.clear();
        lane.blocks.put(p.east(4),Blocks.OBSIDIAN);lane.blocks.put(p.east(4).above(),Blocks.OBSIDIAN);
        check(!path.aim(lane,p,p.east(18),8).equals(p)&&!path.blocked,"bypass a blocked fourth tile");
        path.clear();
        for(int z=-16;z<=16;z++)for(int y=0;y<=2;y++)lane.blocks.put(new BlockPos(1,y,z),Blocks.BRICKS);
        check(path.aim(lane,p,goal,8).equals(p)&&path.blocked,"no bearing through a sealed gate");
        var reborn=new NearRoad();
        check(reborn.aim(lane,p,goal,12000).equals(p)&&reborn.blocked,"blocked before respawn");
        lane.blocks.clear();
        check(reborn.aim(lane,p,goal,1).equals(goal)&&!reborn.blocked,"a new player clock cannot freeze the old route");
        check(path.aim(lane,p,goal,13).equals(goal)&&!path.blocked,"resume on removal");
        lane.blocks.clear();path.clear();
        for(int x=0;x<=3;x++)for(int y=0;y<3;y++)lane.blocks.put(new BlockPos(x,y,1),Blocks.BRICKS);
        var diagonal=path.aim(lane,p,p.offset(8,0,2),20);
        lane.blocks.clear();path.clear();
        for(int y=0;y<3;y++)lane.blocks.put(new BlockPos(1,y,0),Blocks.BRICKS);
        for(int x=2;x<=7;x++)for(int z=-7;z<=7;z++)for(int y=0;y<Math.min(x-1,2);y++)
            lane.blocks.put(new BlockPos(x,y,z),Blocks.STONE);
        var hill=path.aim(lane,p,p.offset(9,2,0),21);
        System.out.println("GEO-01 diagonal "+diagonal+" hill "+hill+" blocked="+path.blocked);
        check(!path.blocked&&hill.getZ()!=0&&diagonal.equals(p.east(4)),"climbing detour or diagonal through wall");
    }
    static void run(String path)throws Exception{
        walking();
        var maps=new LinkedHashMap<String,StreetMap>();
        var reports=new HashMap<StreetMap,Map<Stop,GateSurvey.Reading>>();
        for(var line:Files.readAllLines(Path.of(path))){
            if(line.startsWith("#"))continue;
            var f=line.split(",");
            var map=maps.computeIfAbsent(f[0],s->StreetMap.open(new Site(Integer.parseInt(f[1])/3,0,0,64,0,
                Integer.parseInt(f[2]),Integer.parseInt(f[3]),true)));
            var gate=map.stops.stream().filter(p->p.id().equals(f[4])&&p.entrance()).findFirst().orElseThrow();
            var points=new HashMap<BlockPos,GateSurvey.State>();
            for(int i=5;i<f.length;i++){
                var cols=f[i].split(":");
                int x=Integer.parseInt(cols[0]),z=Integer.parseInt(cols[1]),u=Integer.parseInt(cols[2]),v=Integer.parseInt(cols[3]);
                int k=0;
                for(int t:new int[]{8,20,40})for(int side:new int[]{0,-4,4})
                    points.put(new BlockPos(x+t*u-side*v,0,z+t*v+side*u),cols[4].charAt(k++)=='W'?WATER_FRONT:DRY_CONFIRMED);
            }
            var report=map.exits.assess(gate,p->Objects.requireNonNull(points.get(p.atY(0)),line+" "+p));
            reports.computeIfAbsent(map,k->new HashMap<>()).put(gate,report);
            int[] n={0};
            var unknown=map.exits.assess(gate,p->++n[0]==9?UNCONFIRMED:DRY_CONFIRMED);
            check(unknown.front()==UNCONFIRMED&&!unknown.dry(),"partially loaded edge");
            n[0]=0;
            var bank=map.exits.assess(gate,p->++n[0]<=3?WATER_FRONT:UNCONFIRMED);
            check(bank.front()==WATER_FRONT&&!bank.dry(),"near water remains observed when the horizon is missing");
        }
        check(maps.size()==5,"shore samples");
        for(var e:maps.entrySet()){
            var map=e.getValue();
            var first=map.stops.get(0);
            var pos=first.feet();
            check(map.bestLandGate(pos,first)==first,"unknown gate retains preference");
            map.exits.update(map.stops,reports.get(map)::get);
            var pick=map.bestLandGate(pos,first);
            var expected=switch(e.getKey()){
                case "054","100"->"west";
                case "000","120"->"east_bank";
                case "032"->"south";
                default->throw new AssertionError();
            };
            check(map.exits.get(first).front()==WATER_FRONT,"main gate water in sample "+e.getKey());
            check(pick.id().equals(expected)&&map.exits.get(pick).dry(),e.getKey()+" land exit "+pick);
            var pathToGate=map.new Route(pick).from(pos);
            check(pathToGate.corners().get(pathToGate.corners().size()-1).equals(pick.feet()),"dkr land exit");
            for(var stop:map.stops)if(stop.id().equals("water_west"))
                check(map.new Route(stop).from(pos).steps()>0,"manual water exit");
            check(map.site.waypoint().equals(pos),"unmodified convoy endpoint");
            System.out.println("GEO-01 "+e.getKey()+" "+pick.id()+" "+pathToGate.steps()+" street steps");
        }
    }
}
