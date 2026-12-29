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
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.PathFinder;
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
        crew("forge",new BlockPos(-120,70,-25),Blocks.SPRUCE_PLANKS,-119,71,-22,WEAPONSMITH,ARMORER,MASON,TOOLSMITH);
        crew("quay",new BlockPos(0,70,103),Blocks.CHISELED_STONE_BRICKS,6,71,140,FISHERMAN,FISHERMAN,CARTOGRAPHER);
        var desk=Scriptorium.desk();
        if(desk!=Blocks.LECTERN)crew("scriptorium",new BlockPos(-136,71,-132),desk,-135,71,-132,Scriptorium.profession("scribe",desk));
    }
    // These public fixtures are separate from the crew's walking anchors.
    // They convey no POI title and do not replace an existing job-site memory.
    private static final Map<String,BlockPos> BENCHES=Map.of(
        "district/forge/0",new BlockPos(-122,71,-25), "district/forge/3",new BlockPos(-118,71,-25),
        "district/mill/0",new BlockPos(-197,71,144), "district/mill/1",new BlockPos(-197,71,148),
        "district/barn/1",new BlockPos(-233,71,158), "district/scriptorium/0",new BlockPos(-136,71,-132),
        "district/quay/0",new BlockPos(27,65,173), "district/quay/1",new BlockPos(25,65,176));
    static BlockPos bench(Watch w,Human h){
        var who=h.person;
        var brain=h.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null);
        BlockPos at;
        if(brain!=null&&brain.dimension()==w.world.dimension())at=brain.pos();
        else if(who.source.startsWith("district/")){
            at=w.marked&&who.site==0?BENCHES.get(who.source):null;
            if(at==null||w.frontier!=null&&w.frontier.ledger.claims.protectedAt(at))return null;
        }else at=Streets.address(h,false);
        if(at==null||!Watch.loaded(w.world,at,1)||!HomeCounter.workplace(h,w.world.getBlockState(at)))return null;
        return at;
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
        long scan=w.world.getGameTime()/20;
        var o=orders.get(Math.floorMod(scan,orders.size()));
        if(o.phase!=Works.Phase.OPEN||o.tampered)return;
        boolean home=o.kind==Works.Kind.HOME;
        if(!home&&o.kind!=Works.Kind.MARKET&&o.kind!=Works.Kind.SMITH&&o.kind!=Works.Kind.MILL&&
            o.kind!=Works.Kind.CROFT&&o.kind!=Works.Kind.WOODLOT&&o.kind!=Works.Kind.QUARRY)return;
        var at=o.plan().facility;
        if(!Watch.loaded(w.world,at,10)||!w.nearby(at,70)||!works.plots.usable(o)||
            works.plots.owner(o.draft())!=o.site||w.world.getPoiManager().getFreeTickets(at)<=0)return;
        var profession=switch(o.kind){
            case MARKET,CROFT->FARMER;
            case WOODLOT->FLETCHER;
            case QUARRY->MASON;
            case MILL->BUTCHER;
            default->TOOLSMITH;
        };
        var memory=home?MemoryModuleType.HOME:MemoryModuleType.JOB_SITE;
        int district=o.district(w.frontier.sim);
        var applicants=w.world.getEntitiesOfClass(Human.class,new AABB(at).inflate(38,6,38),
            h->h.person!=null&&h.person.site==district&&h.resident()&&!h.guard()&&Life.fit(h)&&
                h.person.sentUntil<=w.world.getGameTime()&&(home||h.getVillagerData().getProfession()==profession)&&
                Watch.loaded(w.world,h.blockPosition(),40)&&canMove(w.world,h,home));
        applicants.sort(Comparator.comparingDouble(a->at.distToCenterSqr(a.position())));
        if(applicants.isEmpty())return;
        // The same order recurs once each full pass. Rotate on that pass
        // so a blocked first applicant cannot starve the next one.
        var worker=applicants.get(Math.floorMod(scan/orders.size(),applicants.size()));
        if(!reachable(w.world,worker,o.plan().origin.at(0,1,0)))return;
        var manager=w.world.getPoiManager();
        java.util.function.Predicate<net.minecraft.core.Holder<PoiType>> type=home?poi->poi.is(PoiTypes.HOME):profession.heldJobSite();
        if(manager.take(type,(poi,point)->at.equals(point),at,1).isEmpty())return;
        worker.getBrain().setMemory(memory,GlobalPos.of(w.world.dimension(),at));
        if(home)worker.person.home=0;
        else{worker.person.station=at.asLong();worker.person.workplace=o.id;}
        w.book.setDirty();
    }
    // A navigation preview changes the mob's cached target and can reuse
    // an active route to an unrelated building. Use the same walk rules in
    // the already verified 40-block neighbourhood, with room for detours.
    private static boolean reachable(ServerLevel world,Human worker,BlockPos goal){
        if(!worker.onGround()&&!worker.isInWater())return false;
        var pos=worker.blockPosition();
        var region=new PathNavigationRegion(world,pos.offset(-40,-40,-40),pos.offset(40,40,40));
        var walk=new MarketLife.Walker();var rules=worker.getNavigation().getNodeEvaluator();
        walk.setCanOpenDoors(rules.canOpenDoors());walk.setCanPassDoors(rules.canPassDoors());
        walk.setCanFloat(rules.canFloat());
        var path=new PathFinder(walk,512).findPath(region,worker,Set.of(goal),64,0,1);
        return path!=null&&path.canReach();
    }
    // A demolished bed or counter must not reserve a household forever.
    // Preserve an unseen claim until the old site can actually be checked.
    private static boolean canMove(ServerLevel world,Human h,boolean bed){
        var old=h.getBrain().getMemory(bed?MemoryModuleType.HOME:MemoryModuleType.JOB_SITE).orElse(null);
        if(old==null)return true;
        if(old.dimension()!=world.dimension()||!Watch.loaded(world,old.pos(),1))return false;
        return bed?room(world,h)==null:!HomeCounter.workplace(h,world.getBlockState(old.pos()));
    }
    /** Meet only real kin in sight. At work a child may watch an adult, never take their job or goods. */
    static boolean visit(Watch w,Human h,long now,boolean shift,boolean evening){
        var who=h.person;
        if(!h.isBaby()&&(!evening||who.partner==null)||now<h.day.familyAfter||!h.getNavigation().isDone())return false;
        h.day.familyAfter=now+100+Math.floorMod(h.getId(),50);
        Human best=null;
        double score=Double.NEGATIVE_INFINITY;
        boolean learn=h.isBaby()&&shift&&who.lessons<8&&now>=who.studyAfter;
        for(var other:w.world.getEntitiesOfClass(Human.class,h.getBoundingBox().inflate(22,5,22),
                o->o!=h&&o.person!=null&&o.person.current(o.ticket)&&o.person.site==who.site&&o.resident()&&
                    !o.guard()&&o.day.safeAfter<=now&&!o.isSleeping()&&!o.person.body.startled&&o.isAlive())){
            boolean kin=who.family(other.person);
            boolean lesson=learn&&teaching(w,other)&&(who.lessons==0||other.getVillagerData().getProfession()==h.getVillagerData().getProfession());
            if(!kin&&!lesson||!Court.sees(h,other,22))continue;
            double value=(lesson?900:0)+(kin?400:0)+(other.isBaby()?200:0)-
                h.distanceToSqr(other)+(other.getUUID().equals(who.teacher)?350:0);
            if(value>score){score=value;best=other;}
        }
        if(best==null)return false;
        if(h.distanceToSqr(best)>12)
            return w.streets.walk(w,h,best.blockPosition(),h.isBaby()?.96:.76,2);
        h.getLookControl().setLookAt(best,30,30);
        if(learn&&teaching(w,best)){
            var job=best.getVillagerData().getProfession();
            if(who.lessons>0&&h.getVillagerData().getProfession()!=job)return false;
            var station=bench(w,best);
            if(who.lessons==0){
                // Career is settled while underage, before the first shop account can exist.
                h.setVillagerData(h.getVillagerData().setProfession(job));
                who.station=station==null?0:station.asLong();
            }
            who.lessons++;who.teacher=best.getUUID();who.studyAfter=now+2400;
            who.skill=Math.max(who.skill,who.lessons*3);
            long id=w.book.people.next();
            who.memory.note(id,now,Memories.Kind.LESSON,who.teacher,true);
            if(Court.sees(best,h,4))best.person.memory.note(id,now,Memories.Kind.TEACH,who.id,true);
            h.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            w.book.setDirty();return true;
        }
        return false;
    }
    private static boolean teaching(Watch w,Human h){
        var job=h.getVillagerData().getProfession();
        if(h.isBaby()||job==NONE||job==NITWIT||h.day.action!=Temper.Act.WORK||h.day.visitor!=null)return false;
        var station=bench(w,h);
        return h.swinging||station!=null&&Provision.arrived(w.world,h,station);
    }
    static String family(Watch w,Human h,boolean zh){
        var who=h.person;
        var index=w.book.people;
        var names=new LinkedHashSet<String>();
        for(UUID id:new UUID[]{who.first,who.second,who.partner}){
            var p=index.get(id);
            if(p!=null&&!p.name.isBlank())names.add(p.name);
        }
        for(var p:index.at(who.site))if(who.parentOf(p)&&names.size()<5)names.add(p.name);
        String line=names.isEmpty()?"":(zh?"我和":"My family includes ")+String.join(zh?"、":", ",names)+(zh?"是一家人。":". ");
        var teacher=index.get(who.teacher);
        if(teacher!=null)line+=zh?"我的手艺是跟"+teacher.name+"学的。":"I learned my trade from "+teacher.name+". ";
        if(!line.isEmpty())return line;
        var bonds=who.memory.friends;
        for(int i=bonds.size()-1;i>=0;i--){
            var b=bonds.get(i);var friend=index.get(b.id);
            if(friend!=null&&who.memory.trusts(b.id))
                return zh?"和"+friend.name+"打过几回交道，信得过。":"I know "+friend.name+". I trust them.";
        }
        return zh?"家里的事，咱们再熟些再聊吧。":"Let's get to know each other before we talk about family.";
    }
    static boolean eligible(Human h,long now){
        return h.resident()&&!h.guard()&&h.isAlive()&&!h.isBaby()&&!h.isSleeping()&&h.person!=null&&
            h.person.current(h.ticket)&&h.person.nextFamily<=now&&h.person.sentUntil<=now&&
            !h.person.body.hungry&&h.person.body.energy>350&&h.person.body.pain<200&&h.person.body.shock<250&&
            h.getHealth()>=h.getMaxHealth()*.7f;
    }
    private static BlockPos room(ServerLevel w,Human h){
        var home=h.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        if(home==null||home.dimension()!=w.dimension()||!Watch.loaded(w,home.pos(),1))return null;
        var bed=w.getBlockState(home.pos());
        if(!(bed.getBlock() instanceof BedBlock)||bed.getValue(BedBlock.PART)!=BedPart.HEAD)return null;
        var facing=bed.getValue(BedBlock.FACING);
        var foot=w.getBlockState(home.pos().relative(facing.getOpposite()));
        return foot.is(bed.getBlock())&&foot.getValue(BedBlock.PART)==BedPart.FOOT&&
            foot.getValue(BedBlock.FACING)==facing?home.pos():null;
    }
    private static boolean young(ServerLevel world,People.Person p,long now){
        if(p.present&&world.getEntity(p.id) instanceof Human h&&h.person==p&&p.current(h.ticket))return h.isBaby();
        return now<p.adult;
    }
    /** One minor may share a room. Two grown dependants still at that
     * address exhaust its space, not another household's nursery.
     * The two neighbours must actually meet and consent before this operation. */
    static boolean birth(Watch w,Human a,Human b){
        var world=w.world;
        var index=w.book.people;
        long now=world.getGameTime();
        if(a==b||!eligible(a,now)||!eligible(b,now)||a.person.site!=b.person.site||!Court.sees(a,b,4)||
            index.closeKin(a.person,b.person)||!index.together(a.person,b.person)||!index.together(b.person,a.person)||
            w.court.response.unsafe(a.blockPosition()))return false;
        var address=room(world,a);
        if(address==null)return false;
        int site=a.person.site;
        if(!w.markets.room(site))return false;
        int children=0,adults=0,sharing=0;
        for(var person:index.at(site)){
            if(person.source.startsWith("outfarm/"))continue;
            boolean minor=young(world,person,now);
            if(minor)children++;else adults++;
            if(person.first!=null&&person.home==address.asLong()&&(minor||++sharing>=2))return false;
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
        who.home=address.asLong();
        a.person.partner=b.getUUID();b.person.partner=a.getUUID();
        var post=bench(w,mentor);
        if(post!=null)who.station=post.asLong();
        a.person.nextFamily=b.person.nextFamily=now+CHILDHOOD+24000;
        Life.join(w,baby);
        world.broadcastEntityEvent(baby,(byte)12);
        w.book.setDirty();
        return true;
    }
}
