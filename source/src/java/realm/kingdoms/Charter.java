package realm.kingdoms;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Six additive districts. The cursor unit is one terrain column, then one block in height order. */
final class Charter {
    record Entry(int rank,Blueprint.Bed home){}
    record Post(int rank,Blueprint.Post station){}
    record Task(int x,int y,int z,BlockState state,boolean ground){}
    final List<Entry> homes=new ArrayList<>();
    final List<Post> posts=new ArrayList<>();
    final List<List<Task>> phases=new ArrayList<>();
    final List<Task> emblems=new ArrayList<>(),crops=new ArrayList<>(),logs=new ArrayList<>(),quarry=new ArrayList<>();
    final List<Task> surfaces=new ArrayList<>(),standards=new ArrayList<>(),tracery=new ArrayList<>();
    private final Set<Integer> claimed=new HashSet<>();
    private static final Map<Integer,Charter> cache=new ConcurrentHashMap<>();
    static Charter plan(Expanse.Town t){
        return cache.computeIfAbsent(t.builder*4+t.azimuth,k->new Charter(t.builder,t.azimuth));
    }
    /** The cursor is the next unwritten task. A completed phase always stores zero. */
    static boolean validCursor(Expanse.Town t){
        if(t.cursor==0)return true;
        return t.cursor>0&&t.made>=0&&t.made<6&&t.stage>t.made&&
                t.cursor<plan(t).phases.get(t.made+1).size();
    }
    boolean includes(int x,int z){return claimed.contains(x*256+z);}
    static Site base(Expanse.Town t){return new Site(t.builder,0,t.x,t.base,t.z,t.azimuth);}
    private Charter(int builder,int turn){
        String file="border/"+builder+".dkf";
        for(int i=0;i<=6;i++)phases.add(new ArrayList<>());
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(Charter.class.getResourceAsStream(file),file)))){
            if(in.readInt()!=0x444B4632)throw new IOException(file);
            for(int i=in.readUnsignedByte();i>0;i--)posts.add(new Post(in.readByte(),new Blueprint.Post(in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte())));
            for(int i=in.readUnsignedByte();i>0;i--){
                String job=in.readUTF();
                homes.add(new Entry(in.readByte(),new Blueprint.Bed(job,in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte())));
            }
            BlockState[] palette=new BlockState[in.readUnsignedShort()];
            Rotation r=Rotation.values()[turn];
            for(int i=0;i<palette.length;i++)palette[i]=Blueprint.parse(in.readUTF(),r);
            for(int i=in.readUnsignedShort();i>0;i--){
                int x=in.readByte(),z=in.readByte(),rank=in.readUnsignedByte(),n=in.readUnsignedByte();
                if(Math.abs(x)>28||Math.abs(z)>28||rank<1||rank>6)throw new IOException("Invalid plot coordinates");
                BlockState floor=null;
                for(int j=0;j<n;j++){
                    int tier=in.readUnsignedByte(),y=in.readUnsignedByte();
                    BlockState state=palette[in.readUnsignedShort()];
                    if(y==0&&state.getFluidState().isEmpty()){floor=state;continue;}
                    Task task=new Task(x,y,z,state,false);
                    phases.get(tier).add(task);
                    var b=state.getBlock();
                    if(b instanceof net.minecraft.world.level.block.AbstractBannerBlock||b instanceof net.minecraft.world.level.block.SignBlock)emblems.add(task);
                    if(y>=14&&state.is(net.minecraft.tags.BlockTags.WOOL))standards.add(task);
                    if(x%4==0&&z%3==0&&y>1&&y<9&&tracery.size()<32&&
                        (state.is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)||state.is(net.minecraft.world.level.block.Blocks.SMOOTH_SANDSTONE)||
                         state.is(net.minecraft.world.level.block.Blocks.CALCITE)||state.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS)||
                         state.is(net.minecraft.world.level.block.Blocks.MOSSY_STONE_BRICKS)||state.is(net.minecraft.world.level.block.Blocks.SANDSTONE)))tracery.add(task);
                    if(b instanceof net.minecraft.world.level.block.CropBlock&&x<0&&z>=6)crops.add(task);
                    if(x==5&&z>=7&&z<=16&&y==3&&state.is(net.minecraft.tags.BlockTags.LOGS))logs.add(task);
                    if(z==17&&x>11&&x<=15&&y==1)quarry.add(task);
                }
                if(floor==null)floor=(builder==5||builder==6?net.minecraft.world.level.block.Blocks.SANDSTONE:net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState();
                Task task=new Task(x,0,z,floor,true);
                phases.get(rank).add(task);surfaces.add(task);claimed.add(x*256+z);
            }
            if(in.read()!=-1)throw new IOException("Trailing bytes");
        }catch(IOException e){throw new UncheckedIOException(e);}
        // Neighbouring beds and doors stay together. A ground parcel never follows its roof.
        for(List<Task> tasks:phases)tasks.sort(Comparator.<Task>comparingInt(t->t.ground?-1:t.y)
             .thenComparingInt(t->(t.x>>3)*32+(t.z>>3)).thenComparingInt(Task::z).thenComparingInt(Task::x));
    }
}
