package realm.kingdoms;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Six additive districts. The cursor unit is one terrain column, then one block in height order. */
final class Charter {
    record Entry(int rank,Blueprint.Bed home){}
    record Post(int rank,Blueprint.Post station){}
    record Task(int x,int y,int z,BlockState state,boolean ground){}
    record Shop(CityPlan.Point point,int slot,BlockState state){}
    final List<Shop> shops=new ArrayList<>();
    final List<MarketWorks.Batch> upgrades;
    final Map<Task,CityPlan.Point> loot=new HashMap<>();
    final List<Entry> homes=new ArrayList<>();
    final List<Post> posts=new ArrayList<>();
    final List<List<Task>> phases=new ArrayList<>();
    final List<Task> emblems=new ArrayList<>(),crops=new ArrayList<>(),logs=new ArrayList<>(),quarry=new ArrayList<>();
    final List<Task> surfaces=new ArrayList<>(),standards=new ArrayList<>(),tracery=new ArrayList<>();
    private final Set<Integer> claimed=new HashSet<>();
    private static final Map<Integer,Charter> cache=new ConcurrentHashMap<>();
    static Charter plan(Expanse.Town t){
        var branch=t.layout==2?RegionalMarkets.industry(t):MarketGoods.Industry.AGRICULTURE;
        int style=t.layout==2?t.style:0;
        boolean assigned=t.layout==2&&t.paletteAssigned&&style!=t.builder;
        int key=(((t.layout*8+t.builder)*4+t.azimuth)*8+branch.ordinal())*16+style+(assigned?8:0);
        return cache.computeIfAbsent(key,k->new Charter(t.builder,t.azimuth,t.layout,branch,style,assigned));
    }
    /** The cursor is the next unwritten task. A completed phase always stores zero. */
    static boolean validCursor(Expanse.Town t){
        if(t.cursor==0)return true;
        return t.cursor>0&&t.made>=0&&t.made<6&&t.stage>t.made&&
                t.cursor<plan(t).phases.get(t.made+1).size();
    }
    boolean includes(int x,int z){return claimed.contains(x*256+z);}
    Shop shop(Site site,BlockPos pos,int made){
        for(var shop:shops)if(shop.point.phase()<=made&&shop.point.block(site).equals(pos))return shop;
        return null;
    }
    static Site base(Expanse.Town t){return new Site(t.builder,0,t.x,t.base,t.z,t.azimuth);}
    private Charter(int builder,int turn,int layout,MarketGoods.Industry branch,int design,boolean assigned){
        var style=Architecture.of(builder,design,false,assigned);
        String file="border/"+builder+(layout==0?"":"-"+layout)+".dkf";
        for(int i=0;i<=6;i++)phases.add(new ArrayList<>());
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(Charter.class.getResourceAsStream(file),file)))){
            if(in.readInt()!=(layout==0?0x444B4632:0x444B4633))throw new IOException(file);
            for(int i=in.readUnsignedByte();i>0;i--)posts.add(new Post(in.readByte(),new Blueprint.Post(in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte())));
            for(int i=in.readUnsignedByte();i>0;i--){
                String job=in.readUTF();
                homes.add(new Entry(in.readByte(),new Blueprint.Bed(job,in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte())));
            }
            BlockState[] palette=new BlockState[in.readUnsignedShort()];
            BlockState[] stone=new BlockState[palette.length];
            var natural=new IdentityHashMap<Task,BlockState>();
            Rotation r=Rotation.values()[turn];
            for(int i=0;i<palette.length;i++){
                String state=in.readUTF();
                if(!state.equals("dk_specialty")){
                    var raw=Blueprint.parse(state,r);
                    palette[i]=style.apply(raw);
                    if(raw!=palette[i]&&(raw.is(Blocks.SANDSTONE)||raw.is(Blocks.COBBLESTONE)))stone[i]=raw;
                    continue;
                }
                // Trade samples reflect the actual production branch.
                state=switch(branch){
                    case MINING->"raw_iron_block";
                    case TIMBER_MASONRY->MarketGoods.CONFIG.wood()[builder][0]+"_log axis=x";
                    case AGRICULTURE->"dk_carrot_crate";
                    case FISHERY_RIVER->"barrel facing=south";
                    case FRONTIER_GARRISON->"target";
                };
                palette[i]=Blueprint.parse(state,r);
            }
            for(int i=in.readUnsignedShort();i>0;i--){
                int x=in.readByte(),z=in.readByte(),rank=in.readUnsignedByte(),n=in.readUnsignedByte();
                if(Math.abs(x)>28||Math.abs(z)>28||rank<1||rank>6)throw new IOException("Invalid plot coordinates");
                BlockState floor=null;
                for(int j=0;j<n;j++){
                    int tier=in.readUnsignedByte(),y=in.readUnsignedByte();
                    if(tier<rank||tier>6||y>=52)throw new IOException("Invalid border phase or height");
                    int index=in.readUnsignedShort();
                    BlockState state=palette[index];
                    if(y==0&&state.getFluidState().isEmpty()){floor=state;continue;}
                    Task task=new Task(x,y,z,state,false);
                    phases.get(tier).add(task);
                    if(stone[index]!=null)natural.put(task,stone[index]);
                    var b=state.getBlock();
                    if(b instanceof net.minecraft.world.level.block.AbstractBannerBlock||b instanceof net.minecraft.world.level.block.SignBlock)emblems.add(task);
                    // Layout 2 uses wall banners. Its high wool is a windmill blade.
                    if(layout<2&&y>=14&&state.is(BlockTags.WOOL))standards.add(task);
                    if(x%4==0&&z%3==0&&y>1&&y<9&&tracery.size()<32&&
                        (state.is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)||state.is(net.minecraft.world.level.block.Blocks.SMOOTH_SANDSTONE)||
                         state.is(net.minecraft.world.level.block.Blocks.CALCITE)||state.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS)||
                         state.is(net.minecraft.world.level.block.Blocks.MOSSY_STONE_BRICKS)||state.is(net.minecraft.world.level.block.Blocks.SANDSTONE)))tracery.add(task);
                    if(layout==0){
                        if(b instanceof CropBlock&&x<0&&z>=6)crops.add(task);
                        if(x==5&&z>=7&&z<=16&&y==3&&state.is(BlockTags.LOGS))logs.add(task);
                        if(z==17&&x>11&&x<=15&&y==1)quarry.add(task);
                    }
                }
                if(floor==null)floor=(builder==5||builder==6?net.minecraft.world.level.block.Blocks.SANDSTONE:net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState();
                Task task=new Task(x,0,z,floor,true);
                phases.get(rank).add(task);surfaces.add(task);claimed.add(x*256+z);
            }
            var points=layout==0?List.<CityPlan.Point>of():CityPlan.readPoints(in);
            if(layout>0)link(points,natural);
            upgrades=MarketWorks.plan(points,r,style);
            if(in.read()!=-1)throw new IOException("Trailing bytes");
        }catch(IOException e){throw new UncheckedIOException(e);}
        // Neighbouring beds and doors stay together. A ground parcel never follows its roof.
        for(List<Task> tasks:phases)tasks.sort(Comparator.<Task>comparingInt(t->t.ground?-1:t.y)
             .thenComparingInt(t->(t.x>>3)*32+(t.z>>3)).thenComparingInt(Task::z).thenComparingInt(Task::x));
    }
    /** Bind once to the task in the specified phase. Decorations outside the
     * marker list never become stock, harvestable blocks or discovery chests. */
    private void link(List<CityPlan.Point> points,Map<Task,BlockState> natural)throws IOException{
        Set<String> ids=new HashSet<>();
        Set<BlockPos> targets=new HashSet<>();
        for(var p:points){
            var at=p.at();
            if(p.phase()<1||p.phase()>6||!ids.add(p.id())||!targets.add(at))throw new IOException("Invalid border point "+p);
            if(p.kind().equals("upgrade"))continue;
            Task task=phases.get(p.phase()).stream().filter(t->!t.ground&&t.x==at.getX()&&t.y==at.getY()&&t.z==at.getZ())
                .findFirst().orElseThrow(()->new IOException("Missing phased block "+p));
            // A sandstone wall can change style. A signed quarry using
            // the same palette entry must retain its actual extractable rock.
            if(p.kind().equals("work")&&p.profile().equals("quarry")&&natural.containsKey(task)){
                var list=phases.get(p.phase());int slot=list.indexOf(task);
                task=new Task(task.x,task.y,task.z,natural.get(task),false);
                list.set(slot,task);
            }
            var state=task.state;
            switch(p.kind()){
                case "shop" -> shops.add(new Shop(p,trader(p),state));
                case "loot" -> {
                    if(!state.is(Blocks.CHEST))throw new IOException("Missing chest "+p);
                    loot.put(task,p);
                }
                case "work" -> {
                    if(!at.equals(p.stand()))throw new IOException("Ambiguous work target "+p);
                    if(p.profile().equals("crop")&&p.phase()==2&&state.getBlock() instanceof CropBlock)crops.add(task);
                    else if(p.profile().equals("log")&&p.phase()==3&&state.is(BlockTags.LOGS))logs.add(task);
                    else if(p.profile().equals("quarry")&&p.phase()==3&&(state.is(Blocks.COBBLESTONE)||state.is(Blocks.SANDSTONE)))quarry.add(task);
                    else throw new IOException("Invalid work target "+p);
                }
                default -> throw new IOException("Unknown border point "+p);
            }
        }
        if(homes.size()!=6||posts.size()!=5||shops.isEmpty()||loot.isEmpty()||crops.isEmpty()||logs.isEmpty()||quarry.isEmpty())
            throw new IOException("Incomplete border charter");
    }
    /** Keep the same household even during a vacancy or after a closer house opens. */
    private int trader(CityPlan.Point shop)throws IOException{
        int selected=-1;
        double nearest=101;
        for(int i=0;i<homes.size();i++){
            var entry=homes.get(i);
            if(entry.rank>shop.phase())continue;
            var b=entry.home;
            double d=shop.at().distSqr(new BlockPos(b.x(),b.floor()+1,b.z()));
            if(d<nearest){nearest=d;selected=i;}
        }
        if(selected<0)throw new IOException("Missing shop household "+shop);
        return selected;
    }
}
