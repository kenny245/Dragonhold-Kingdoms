package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import static net.minecraft.world.level.block.Blocks.*;
import static realm.kingdoms.Works.Kind;

/** One immutable blueprint drives the map, field ghost, commissioning and
 * owned-block cursor. Local +z is the entrance. y=0 is the raised floor.
 * Every plan has a short approach, no excavation and bounded shallow footings. */
public final class Building {
    public static final int EDITION=1;
    public record Part(BlockPos pos,BlockState state,boolean depot){}
    public final Kind kind;
    public final Site origin;
    public final BlockPos entry,stand,facility;
    public final List<Part> parts;
    public final BlockPos min,max;
    public final boolean upgrade;
    private final List<Part> cells=new ArrayList<>();
    public Building(Kind kind,BlockPos at,int facing,boolean upgrade){
        if(facing<0||facing>3||kind.town()||upgrade&&kind==Kind.ROAD)throw new IllegalArgumentException("Unknown building");
        this.kind=kind;this.upgrade=upgrade;
        origin=new Site(0,0,at.getX(),at.getY(),at.getZ(),facing);
        entry=origin.at(0,1,kind==Kind.ROAD?3:2);
        stand=origin.at(0,0,kind==Kind.ROAD?4:6);
        var a=origin.at(kind==Kind.ROAD?-1:-3,0,-3);
        var b=origin.at(kind==Kind.ROAD?1:3,kind==Kind.ROAD?2:6,kind==Kind.ROAD?3:5);
        min=new BlockPos(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ()));
        max=new BlockPos(Math.max(a.getX(),b.getX()),b.getY(),Math.max(a.getZ(),b.getZ()));
        int side=upgrade?-1:1;
        facility=kind==Kind.ROAD?entry:origin.at(side,1,kind==Kind.HOME?-1:0);
        if(kind==Kind.ROAD){
            for(int i=-3;i<=3;i++)for(int x=-1;x<=1;x++)add(x,0,i,x==0?STONE_BRICKS:COBBLESTONE);
        }else{
            if(!upgrade)shell();
            else{
                // Fit a second bay within the signed perimeter, leaving
                // the first bed, shop counter and occupied depot in place.
                for(int x=-2;x<=2;x++)add(x,3,3,x==0?ORANGE_WOOL:OAK_SLAB);
                add(-2,0,3,STONE_BRICKS);add(-2,1,3,OAK_FENCE);add(-2,2,3,OAK_FENCE);
                add(2,0,3,STONE_BRICKS);add(2,1,3,OAK_FENCE);add(2,2,3,OAK_FENCE);
            }
            switch(kind){
                case HOME->{
                    var bed=ORANGE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH);
                    put(side,1,0,bed.setValue(BedBlock.PART,BedPart.FOOT),false);
                    put(side,1,-1,bed.setValue(BedBlock.PART,BedPart.HEAD),false);
                }
                case GRANARY->put(side,1,0,BARREL.defaultBlockState(),true);
                case MILL->add(side,1,0,SMOKER);
                case CROFT->{
                    add(side,1,-1,HAY_BLOCK);
                    add(side,1,0,COMPOSTER);
                }
                case WOODLOT->{
                    add(side,1,-1,SPRUCE_LOG);
                    add(side,1,0,FLETCHING_TABLE);
                }
                case QUARRY->{
                    add(side,1,-1,ANDESITE);
                    add(side,1,0,STONECUTTER);
                }
                case MARKET->add(side,1,0,COMPOSTER);
                case SMITH->add(side,1,0,SMITHING_TABLE);
                case BARRACKS->add(side,1,0,TARGET);
                default->throw new IllegalArgumentException("No facility");
            }
        }
        parts=List.copyOf(cells);
        for(var part:parts)if(part.pos().getY()==min.getY())foundation|=bit(part.pos());
    }
    public int width(){return max.getX()-min.getX()+1;}
    public int depth(){return max.getZ()-min.getZ()+1;}
    private long foundation;
    public long bit(BlockPos p){
        return PlotSearch.bit(p.getX()-min.getX(),p.getZ()-min.getZ(),depth());
    }
    boolean grounded(BlockPos p){return (foundation&bit(p))!=0;}
    public boolean intersects(Building b){
        return PlotSearch.overlap(min.getY(),max.getY(),b.min.getY(),b.max.getY())&&min.getX()<=b.max.getX()&&max.getX()>=b.min.getX()&&min.getZ()<=b.max.getZ()&&max.getZ()>=b.min.getZ();
    }
    public boolean includes(BlockPos p){
        return p.getX()>=min.getX()&&p.getX()<=max.getX()&&p.getZ()>=min.getZ()&&p.getZ()<=max.getZ()
            &&p.getY()>=min.getY()&&p.getY()<=max.getY();
    }
    private void add(int x,int y,int z,Block block){put(x,y,z,block.defaultBlockState(),false);}
    private void put(int x,int y,int z,BlockState state,boolean depot){
        cells.add(new Part(origin.at(x,y,z),state.rotate(origin.rotation()),depot));
    }
    private void shell(){
        for(int z=-2;z<=2;z++)for(int x=-2;x<=2;x++)add(x,0,z,Math.max(Math.abs(x),Math.abs(z))==2?STONE_BRICKS:OAK_PLANKS);
        for(int x=-1;x<=1;x++)for(int z=3;z<=5;z++)
            if(z==5)put(x,0,z,COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH),false);
            else add(x,0,z,COBBLESTONE);
        boolean stall=kind==Kind.MARKET;
        for(int y=1;y<=3;y++)for(int z=-2;z<=2;z++)for(int x=-2;x<=2;x++){
            if(Math.max(Math.abs(x),Math.abs(z))<2||x==0&&z==2&&y<=2)continue;
            if(Math.abs(x)==2&&Math.abs(z)==2)add(x,y,z,SPRUCE_LOG);
            else if(stall&&y<3){
                if(y==1)add(x,y,z,OAK_SLAB);
            }else if(y==2&&(x==0||z==0))add(x,y,z,GLASS);
            else add(x,y,z,y==3?SPRUCE_PLANKS:kind==Kind.BARRACKS||kind==Kind.SMITH?STONE_BRICKS:OAK_PLANKS);
        }
        // Gable ends and contrasting ridgeline. No door or low beam
        // obstructs the two-block clearance from the apron to the bay.
        for(int z:new int[]{-2,2}){
            for(int x=-2;x<=2;x++)add(x,4,z,x==0?ORANGE_WOOL:OAK_PLANKS);
            for(int x=-1;x<=1;x++)add(x,5,z,SPRUCE_PLANKS);
        }
        for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++){
            int y=6-Math.max(0,Math.abs(x)-1);
            if(x==0)add(x,y,z,SPRUCE_SLAB);
            else if(stall)add(x,y,z,(z&1)==0?WHITE_WOOL:ORANGE_WOOL);
            else put(x,y,z,SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,x<0?Direction.EAST:Direction.WEST),false);
        }
    }
}
