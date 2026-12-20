package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.entity.npc.VillagerProfession.*;

/** Settle the built parts of the marked royal map once. There is no per-player
 * spawn list and no replacement on unload. Later births belong to real homes. */
final class Households {
    static final int CHILDHOOD=48000;
    private record Place(String key,BlockPos marker,Block block,BlockPos feet,VillagerProfession job){}
    private static final List<Place> WORKERS=new ArrayList<>();
    private static void crew(String district,BlockPos marker,Block block,int x,int y,int z,VillagerProfession... jobs){
        for(int i=0;i<jobs.length;i++)
            WORKERS.add(new Place("district/"+district+"/"+i,marker,block,new BlockPos(x,y,z),jobs[i]));
    }
    static {
        var barn=new BlockPos(-229,71,154);
        crew("harvest",barn,Blocks.CRAFTING_TABLE,-274,71,95,FARMER,FARMER,FARMER,FARMER);
        crew("garden",barn,Blocks.CRAFTING_TABLE,-245,71,124,FARMER,FARMER,FARMER);
        crew("south",barn,Blocks.CRAFTING_TABLE,-268,71,154,FARMER,FARMER,FARMER);
        crew("mill",new BlockPos(-197,71,144),Blocks.SMOKER,-202,71,145,BUTCHER,BUTCHER);
        crew("barn",barn,Blocks.CRAFTING_TABLE,-232,71,145,BUTCHER,FARMER);
        crew("arable",new BlockPos(-114,70,97),Blocks.FARMLAND,-111,71,94,FARMER,FARMER,FARMER,BUTCHER);
        crew("windmill",new BlockPos(-114,70,97),Blocks.FARMLAND,-97,71,116,FARMER,FARMER,BUTCHER);
        crew("pasture",new BlockPos(83,71,86),Blocks.OAK_FENCE,103,71,104,SHEPHERD,LEATHERWORKER,BUTCHER,SHEPHERD);
        for(int y:new int[]{13,-19,-51})for(int side:new int[]{-1,1})
            crew("mine/"+y+"/"+side,new BlockPos(-160+16*side,y+3,-27),Blocks.SHROOMLIGHT,
                -160+11*side,y,-27,MASON,TOOLSMITH);
        crew("woodland",new BlockPos(-264,69,27),Blocks.OAK_LOG,-267,70,27,FLETCHER);
        crew("forest",new BlockPos(-232,71,-34),Blocks.SPRUCE_LOG,-230,71,-32,FLETCHER);
        var fountain=new BlockPos(0,71,23);
        crew("east",fountain,Blocks.QUARTZ_PILLAR,14,71,32,CARTOGRAPHER,CLERIC,LIBRARIAN,LEATHERWORKER);
        crew("west",fountain,Blocks.QUARTZ_PILLAR,-14,71,32,FLETCHER,SHEPHERD,TOOLSMITH,ARMORER);
        crew("forge",new BlockPos(-120,70,-25),Blocks.SPRUCE_PLANKS,-119,71,-22,WEAPONSMITH,ARMORER,MASON);
        crew("quay",new BlockPos(0,70,103),Blocks.CHISELED_STONE_BRICKS,6,71,140,FISHERMAN,FISHERMAN,CARTOGRAPHER);
    }
    private static BlockPos free(ServerLevel world,BlockPos anchor,int index){
        for(int i=0;i<22;i++){
            double a=(i+index*5)*2.4;
            int r=1+(index+i)%5;
            var at=anchor.offset((int)Math.round(Math.cos(a)*r),0,(int)Math.round(Math.sin(a)*r));
            if(Streets.floor(world,at)&&world.getEntitiesOfClass(LivingEntity.class,new AABB(at).inflate(.15)).isEmpty())return at;
        }
        return null;
    }
    private static Human make(ServerLevel world,BlockPos at,VillagerProfession work){
        var h=Human.create(world);
        if(h==null)return null;
        h.setVillagerData(new VillagerData(VillagerType.byBiome(world.getBiome(at)),work,1));
        h.setVillagerXp(1);
        h.setCustomName(Component.literal(Census.freshName(h.getUUID())));
        h.setPersistenceRequired();
        h.moveTo(at.getX()+.5,at.getY()+.02,at.getZ()+.5,Math.floorMod(h.getUUID().hashCode(),360),0);
        return h;
    }
    static void settle(Watch w){
        if(!w.marked)return;
        var world=w.world;
        var index=w.book.people;
        int seats=3;
        long now=world.getGameTime();
        for(int i=0;i<WORKERS.size();i++){
            var lot=WORKERS.get(i);
            if(!index.vacant(lot.key,now)||!w.nearby(lot.feet,86)||!Watch.loaded(world,lot.marker,0)
                    ||!world.getBlockState(lot.marker).is(lot.block)||!Watch.loaded(world,lot.feet,7)
                    ||w.court.response.unsafe(lot.feet)||Watch.nearDragon(world,lot.feet,18))continue;
            var at=free(world,lot.feet,i);
            if(at==null)continue;
            var person=make(world,at,lot.job);
            if(person==null||!world.addFreshEntity(person))continue;
            var who=index.register(person.getUUID(),lot.key,0,now);
            who.station=lot.feet.asLong();
            who.home=at.asLong();
            Life.join(w,person);
            if(--seats==0)break;
        }
    }
    /** Inspect one completed building at a time. A citizen must have a
     * matching trade, no existing claim and a real route into the building. */
    static void place(Watch w){
        var works=w.frontier.buildings;
        var orders=works.book.orders;
        if(orders.isEmpty())return;
        var o=orders.get(Math.floorMod(w.world.getGameTime()/20,orders.size()));
        if(o.phase!=Works.Phase.OPEN||o.tampered)return;
        boolean home=o.kind==Works.Kind.HOME;
        if(!home&&o.kind!=Works.Kind.MARKET&&o.kind!=Works.Kind.SMITH)return;
        var at=o.plan().facility;
        if(!Watch.loaded(w.world,at,10)||!w.nearby(at,70)||!works.plots.usable(o)||
            works.plots.owner(o.draft())!=o.site||w.world.getPoiManager().getFreeTickets(at)<=0)return;
        var profession=o.kind==Works.Kind.MARKET?FARMER:TOOLSMITH;
        var memory=home?MemoryModuleType.HOME:MemoryModuleType.JOB_SITE;
        var applicants=w.world.getEntitiesOfClass(Human.class,new AABB(at).inflate(38,6,38),
            h->h.person!=null&&h.person.site==o.site&&h.resident()&&!h.guard()&&Life.fit(h)&&
                h.person.sentUntil<=w.world.getGameTime()&&!h.getBrain().hasMemoryValue(memory)&&
                (home||h.getVillagerData().getProfession()==profession)&&Watch.loaded(w.world,h.blockPosition(),40));
        applicants.sort(Comparator.comparingDouble(a->at.distToCenterSqr(a.position())));
        if(applicants.isEmpty())return;
        var worker=applicants.get(Math.floorMod(w.world.getGameTime()/20,Math.min(applicants.size(),3)));
        var path=worker.getNavigation().createPath(o.plan().origin.at(0,1,0),0);
        if(path==null||!path.canReach())return;
        var manager=w.world.getPoiManager();
        java.util.function.Predicate<net.minecraft.core.Holder<PoiType>> type=home?poi->poi.is(PoiTypes.HOME):profession.heldJobSite();
        if(manager.take(type,(poi,point)->at.equals(point),at,1).isEmpty())return;
        worker.getBrain().setMemory(memory,GlobalPos.of(w.world.dimension(),at));
        if(home)worker.person.home=0;
        else{worker.person.station=at.asLong();worker.person.workplace=o.id;}
        w.book.setDirty();
    }
    static boolean eligible(Human h,long now){
        return h.resident()&&!h.guard()&&h.isAlive()&&!h.isBaby()&&!h.isSleeping()&&h.person!=null&&
            h.person.current(h.ticket)&&h.person.nextFamily<=now&&h.person.sentUntil<=now&&
            !h.person.body.hungry&&h.person.body.energy>350&&h.person.body.pain<200&&h.person.body.shock<250&&
            h.getHealth()>=h.getMaxHealth()*.7f;
    }
    private static boolean room(ServerLevel w,Human h){
        var home=h.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        if(home==null||home.dimension()!=w.dimension()||!Watch.loaded(w,home.pos(),1))return false;
        var bed=w.getBlockState(home.pos());
        return bed.getBlock() instanceof BedBlock&&bed.getValue(BedBlock.PART)==BedPart.HEAD;
    }
    /** One dependent per household shares a room, without claiming a guest or player bed.
     * The two neighbours must actually meet and consent before this operation. */
    static boolean birth(Watch w,Human a,Human b){
        var world=w.world;
        var index=w.book.people;
        long now=world.getGameTime();
        if(a==b||!eligible(a,now)||!eligible(b,now)||a.person.site!=b.person.site||!Court.sees(a,b,4)||
            a.person.related(b.person)||w.court.response.unsafe(a.blockPosition())||!room(world,a))return false;
        int site=a.person.site;
        var local=index.at(site);
        int children=0,adults=0;
        for(var person:local){
            // A grown child with a separate accepted lease no longer needs a place in this room.
            if(person.first!=null&&(now<person.adult||person.home!=0))children++;else adults++;
        }
        if(children>=Math.min(site==0?20:8,Math.max(1,adults/5)))return false;
        boolean personal=a.getInventory().countItem(Items.BREAD)>=2&&b.getInventory().countItem(Items.BREAD)>=2;
        if(!personal&&!Provision.canFeedFamily(world,a,4))return false;
        var at=free(world,a.blockPosition(),0);
        if(at==null||at.distSqr(a.blockPosition())>9)return false;
        var mentor=a.person.traits().duty>=b.person.traits().duty?a:b;
        var baby=make(world,at,mentor.getVillagerData().getProfession());
        if(baby==null)return false;
        baby.setAge(-CHILDHOOD);
        if(!world.addFreshEntity(baby))return false;
        if(personal){
            a.getInventory().removeItemType(Items.BREAD,2);b.getInventory().removeItemType(Items.BREAD,2);
        }else if(!Provision.household(world,a,4)){
            baby.discard();return false;
        }
        var who=index.register(baby.getUUID(),"child/"+baby.getUUID(),site,now);
        who.first=a.getUUID();who.second=b.getUUID();who.adult=now+CHILDHOOD;
        who.home=Streets.address(a,true).asLong();
        var post=Streets.address(mentor,false);
        if(post!=null)who.station=post.asLong();
        a.person.nextFamily=b.person.nextFamily=now+CHILDHOOD+24000;
        Life.join(w,baby);
        world.broadcastEntityEvent(baby,(byte)12);
        w.book.setDirty();
        return true;
    }
}
