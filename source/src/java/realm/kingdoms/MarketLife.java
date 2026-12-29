package realm.kingdoms;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.Temper.Act.*;

/** One physical resident per lease. A stall adds a schedule to that lease,
 * not a second entity, employment record or inventory. */
final class MarketLife {
    record Config(int fullRadius,int sleepRadius,int distanceTicks,int summaryTicks,int pathBudget,
                  int village,int keep,int[] frontier,int activeCaravans,int open,int close,int[] noon,int[] evening,
                  int[] morningWork,int[] afternoonWork){}
    static final Config RULES=load();
    private static Config load(){
        try(var r=new InputStreamReader(Objects.requireNonNull(MarketLife.class.getResourceAsStream(
                "/data/dragonkingdoms/market/life.json")),StandardCharsets.UTF_8)){
            var c=new Gson().fromJson(r,Config.class);
            if(c.fullRadius<80||c.sleepRadius>112||c.sleepRadius<=c.fullRadius||
                c.distanceTicks<1||c.distanceTicks>40||c.summaryTicks<c.distanceTicks||c.summaryTicks>200||
                c.village<16||c.keep<14||c.frontier.length!=7||c.activeCaravans<1||c.activeCaravans>8||
                c.pathBudget<1||c.pathBudget>12||c.open>=c.close||c.noon.length!=2||c.evening.length!=2||
                !shifts(c.morningWork,c.open,c.noon[0])||!shifts(c.afternoonWork,c.noon[1],c.close))
                throw new IllegalArgumentException("Invalid market schedule");
            return c;
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static boolean shifts(int[] times,int from,int until){
        return times!=null&&times.length==3&&from<=times[0]&&times[0]<times[1]&&times[1]<times[2]&&times[2]<=until;
    }
    private final Watch w;
    MarketLife(Watch w){this.w=w;}
    private final Map<Integer,Square> squares=new HashMap<>();
    record Stall(int slot,BlockPos desk,BlockPos feet,String type){}
    record Square(Site site,int rank,List<Stall> stalls,List<BlockPos> visits,List<BlockPos> inn){}
    // Vanilla sees a low counter as a step. A trip through it can pin the
    // vendor outside interaction range. Capture the local plan once per path.
    static final class Walker extends WalkNodeEvaluator {
        private Square square;
        private Stall own;
        @Override public void prepare(PathNavigationRegion region,Mob mob){
            super.prepare(region,mob);
            square=null;own=null;
            if(!(mob instanceof Human h)||h.person==null||!h.resident()||h.guard())return;
            var court=Watch.court(h.level());
            if(court==null||!hours(court.watch)||WarAlarm.closed(court.watch,h.person.site)||
                court.response.sealed(h.person.site))return;
            var market=court.watch.markets;
            square=market.square(h.person.site);
            if(square!=null)own=market.post(square,h);
        }
        @Override public void done(){
            square=null;own=null;super.done();
        }
        @Override public BlockPathTypes getBlockPathType(BlockGetter area,int x,int y,int z,Mob mob){
            if(square!=null)for(int i=0;i<square.stalls.size();i++){
                var stall=square.stalls.get(i);
                if(y<stall.feet.getY()||y>stall.feet.getY()+1)continue;
                if((column(stall.desk,x,z)||stall!=own&&column(stall.feet,x,z))&&
                    !area.getBlockState(stall.desk).isAir())return BlockPathTypes.BLOCKED;
            }
            return super.getBlockPathType(area,x,y,z,mob);
        }
        private static boolean column(BlockPos p,int x,int z){return x==p.getX()&&z==p.getZ();}
    }
    static boolean outdoor(CityPlan.Point point){return point.id().startsWith("stall_")&&point.district().equals("square");}
    static boolean hours(Watch w){
        int time=Math.floorMod(w.world.getDayTime(),24000);
        return time>=RULES.open&&time<RULES.close;
    }
    static boolean trading(Watch w,CityPlan.Point point,BlockPos feet,net.minecraft.world.entity.LivingEntity seller){
        if(seller instanceof Human keeper&&keeper.person!=null&&WarAlarm.closed(w,keeper.person.site))return false;
        if(!outdoor(point))return true;
        return hours(w)&&seller instanceof Human h&&h.resident()&&!h.guard()&&!h.isSleeping()&&!h.isBaby()&&
            !h.day.coarse&&feet.distToCenterSqr(h.position())<=6.25&&h.day.safeAfter<=w.world.getGameTime()&&
            h.person!=null&&h.person.current(h.ticket)&&h.person.sentUntil<=w.world.getGameTime();
    }
    static boolean borough(Site s){
        return s.house()>=1&&s.house()<=7&&s.type()>0&&s.districts()&&s.variant()==2;
    }
    private Square square(int key){
        if(key>=Justice.FRONTIER){
            var t=w.frontier==null?null:w.frontier.sim.town(key-Justice.FRONTIER);
            if(t==null||t.fallen()||!t.surveyed||t.layout!=2||t.made<4||t.frozen)return null;
            var known=squares.get(key);
            if(known!=null&&known.site.x()==t.x&&known.site.z()==t.z&&known.site.y()==t.base&&
                known.site.turn()==t.azimuth&&known.rank==t.made)return known;
            var place=Charter.base(t);
            var booths=new ArrayList<Stall>();
            for(var entry:Charter.plan(t).shops)if(entry.point().phase()<=t.made&&outdoor(entry.point()))
                booths.add(stall(place,entry.point(),entry.slot()));
            var built=build(place,t.made,booths);
            squares.put(key,built);return built;
        }
        if(key<3||key>23||key%3==0)return null;
        var known=squares.get(key);if(known!=null)return known;
        for(var s:w.chart.sites)if(s.key()==key&&borough(s)){
            var plan=CityPlan.of(s);
            var booths=new ArrayList<Stall>();
            for(var point:plan.shops)if(outdoor(point))booths.add(stall(s,point,plan.trader(point)));
            var built=build(s,0,booths);
            squares.put(key,built);return built;
        }
        return null;
    }
    private static Stall stall(Site s,CityPlan.Point p,int i){
        return new Stall(i,p.block(s),p.feet(s),p.profile());
    }
    private static Square build(Site s,int rank,List<Stall> booths){
        var visits=new ArrayList<BlockPos>();
        for(var b:booths){
            var d=b.desk.subtract(b.feet);
            for(int i=-1;i<=1;i++)
                visits.add(b.desk.offset(2*d.getX()-i*d.getZ(),0,2*d.getZ()+i*d.getX()));
        }
        int well=rank>0?-5:0;
        for(int k:new int[]{-1,1}){
            visits.add(s.at(3*k,1,well));visits.add(s.at(3*k,1,well+k));
            visits.add(s.at(6*k,1,-1));visits.add(s.at(6*k,1,1));
        }
        // Keep a clear path through the inn door and through the middle of the square.
        return new Square(s,rank,List.copyOf(booths),List.copyOf(visits),inn(s));
    }
    static List<BlockPos> inn(Site s){
        return List.of(s.at(6,1,-17),s.at(6,1,-18),s.at(7,1,-15),s.at(4,1,-11),s.at(8,1,-11));
    }
    int cap(int site){
        if(site>=Justice.FRONTIER){
            var t=w.frontier==null?null:w.frontier.sim.town(site-Justice.FRONTIER);
            if(t!=null&&t.layout==2)return RULES.frontier[Math.max(0,Math.min(6,t.made))];
        }
        var sq=square(site);
        return sq==null?Integer.MAX_VALUE:sq.site.type()==Site.VILLAGE?RULES.village:RULES.keep;
    }
    boolean room(int site){
        int cap=cap(site);
        if(cap==Integer.MAX_VALUE)return true;
        // New household leases are acquired before Life.join can run.
        // Count them even if two residents arrive during the same dispatch.
        int n=0;
        var sq=square(site);
        int slots=site>=Justice.FRONTIER?6:CityPlan.of(sq.site).homes.size();
        for(int i=0;i<slots;i++){
            UUID id=site>=Justice.FRONTIER?w.book.household(site-Justice.FRONTIER,i):w.book.tenant(sq.site,i);
            if(id!=null&&w.book.people.get(id)==null)n++;
        }
        for(var person:w.book.people.at(site))if(person.living()&&!person.source.startsWith("outfarm/")&&++n>=cap)return false;
        return n<cap;
    }
    private Stall post(Square sq,Human h){
        for(var b:sq.stalls){
            UUID id=sq.rank==0?w.book.tenant(sq.site,b.slot):w.book.household(h.person.site-Justice.FRONTIER,b.slot);
            if(h.getUUID().equals(id))return b;
        }
        return null;
    }
    boolean stallAt(Human h,BlockPos point){
        var square=h.person==null?null:square(h.person.site);
        if(square!=null)for(var stall:square.stalls)if(stall.feet.equals(point))return true;
        return false;
    }
    boolean onDuty(Human h){
        if(h.person==null||!hours(w)||WarAlarm.closed(w,h.person.site))return false;
        var sq=square(h.person.site);return sq!=null&&post(sq,h)!=null;
    }
    boolean cityKeeper(Human h){
        if(h.person.workplace>0)return true;
        for(var site:w.chart.sites)if(site.key()==h.person.site&&site.districts()&&site.type()==0){
            var plan=CityPlan.of(site);
            for(var p:plan.shops)if(p.phase()==0&&h.getUUID().equals(w.book.tenant(site,plan.trader(p))))return true;
        }
        return false;
    }
    boolean selling(Human h){
        if(h.person==null||!hours(w)||WarAlarm.closed(w,h.person.site))return false;
        var sq=square(h.person.site);var stall=sq==null?null:post(sq,h);
        return stall!=null&&stall.feet.distToCenterSqr(h.position())<=6.25;
    }
    private static boolean window(int t,int[] interval){return t>=interval[0]&&t<interval[1];}
    // Permanent shops keep alternating work shifts. A public counter is a
    // destination for its real tenant, never a prerequisite for personal trade.
    private boolean cityShift(Human h,long now){
        int key=h.person.site;
        if(key<3||key>=24||key%3!=0||h.isBaby()||h.guard()||h.person.workplace>0||
           !h.person.current(h.ticket)||h.day.safeAfter>now||h.day.meeting!=null)return false;
        int time=Math.floorMod(w.world.getDayTime(),24000);
        boolean opening=time<1800||time>=5700&&time<7100;
        if(time>=11500)return false;
        for(var site:w.chart.sites)if(site.key()==key&&site.districts()){
            var plan=CityPlan.of(site);
            for(var point:plan.shops){
                if(point.phase()!=0)continue;
                int i=plan.trader(point);
                if(!h.getUUID().equals(w.book.tenant(site,i)))continue;
                if(!opening&&(i&1)!=(time<5700?0:1))return false;
                var desk=point.block(site);
                if(!w.nearby(desk,88)||!Watch.loaded(w.world,desk,2)||w.court.response.unsafe(desk)||
                   !Counters.counterBlock(Blueprint.forSite(site),point,w.world.getBlockState(desk)))return false;
                var target=Counters.servicePoint(w,site,point);
                if(target==null||!w.streets.free(h,target,now))return false;
                h.day.set(w,h,WORK,now);
                if(target.distToCenterSqr(h.position())<=1.45){
                    h.getNavigation().stop();
                    w.streets.reserve(h,target,now);
                    h.getLookControl().setLookAt(desk.getX()+.5,desk.getY()+1,desk.getZ()+.5);
                }else approach(h,target,now,true);
                return true;
            }
            break;
        }
        return false;
    }
    boolean schedule(Human h,long now){
        var person=h.person;
        if(WarAlarm.closed(w,person.site))return false;
        var day=h.day;var body=person.body;
        if(person.sentUntil>now||body.sleepy||body.tired||body.pain>=500||
            day.eating>0||body.hungry&&now>=day.askAfter||w.court.response.sealed(person.site))return false;
        int time=Math.floorMod(w.world.getDayTime(),24000);
        var sq=square(person.site);
        if(sq==null)return cityShift(h,now);
        int salt=h.getUUID().hashCode();
        var post=post(sq,h);
        if(post!=null&&hours(w)&&!h.isBaby()&&Streets.floor(w.world,post.feet)&&
            Watch.loaded(w.world,post.desk,1)&&!w.world.isEmptyBlock(post.desk)&&!w.court.response.unsafe(post.feet)){
            day.set(w,h,WORK,now);
            // Keep the opening and lunch rush staffed. Alternate the two
            // halves of the street for morning and afternoon production.
            int team=sq.stalls.indexOf(post)&1;
            boolean shift=time>=RULES.morningWork[team]&&time<RULES.morningWork[team+1]||
                time>=RULES.afternoonWork[1-team]&&time<RULES.afternoonWork[2-team];
            var book=Commerce.existing(w.world);
            var shop=book==null?null:book.stock.traders.get(h.getUUID());
            boolean pickup=shop!=null&&shop.crate!=null&&shop.crate.depot()!=0;
            if(w.frontier!=null&&(!shift||pickup))w.frontier.ledger.harvest.releaseGather(w.frontier,h);
            if(shift||pickup){
                if(post.feet.equals(day.spot))day.stop(w,h);
                if(MarketSupply.work(w,h)||shift&&Provision.work(w.world,h))return true;
            }
            if(post.feet.distToCenterSqr(h.position())<=.65){
                h.getNavigation().stop();day.retries=0;
                w.streets.reserve(h,post.feet,now);
                h.getLookControl().setLookAt(post.desk.getX()+.5,post.desk.getY()+1.45,post.desk.getZ()+.5);
            }else approach(h,post.feet,now,true);
            return true;
        }
        int local=Math.floorMod(time+Math.floorMod(salt,241)-120,24000);
        boolean evening=window(local,RULES.evening);
        if(!evening&&!window(local,RULES.noon)){day.gather=null;return false;}
        day.set(w,h,WALK,now);
        long period=(w.world.getDayTime()+Math.floorMod(salt,360))/440;
        var choices=evening&&Math.floorMod(salt+period,3)==0?sq.inn:sq.visits;
        if(day.outing!=period||day.gather==null){
            day.outing=period;day.gather=null;
            for(int i=0;i<choices.size();i++){
                var at=choices.get(Math.floorMod(salt+period*7+i,choices.size()));
                if(!Streets.floor(w.world,at)||w.court.response.unsafe(at)||door(w,at)||
                    !w.streets.free(h,at,now)||!w.world.getEntitiesOfClass(Human.class,new AABB(at).inflate(.18),
                        other->other!=h&&other.isAlive()).isEmpty())continue;
                day.gather=at;break;
            }
        }
        var at=day.gather;
        if(at==null){day.routeAt=now+60;return true;}
        if(at.distToCenterSqr(h.position())<=2.7){
            if(!w.streets.reserve(h,at,now)){day.gather=null;return true;}
            h.getNavigation().stop();day.retries=0;
            if(!Meeting.invite(w,h,now)){
                var near=sq.stalls.stream().min(Comparator.comparingDouble(s->s.desk.distSqr(at))).orElse(null);
                if(near!=null)h.getLookControl().setLookAt(near.desk.getX()+.5,near.desk.getY()+1.5,near.desk.getZ()+.5);
            }
        }else approach(h,at,now,false);
        return true;
    }
    static boolean door(Watch w,BlockPos at){
        if(!Watch.loaded(w.world,at,1))return true;
        if(w.world.getBlockState(at).getBlock() instanceof DoorBlock)return true;
        for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL)
            if(w.world.getBlockState(at.relative(dir)).getBlock() instanceof DoorBlock)return true;
        return false;
    }
    private void approach(Human h,BlockPos at,long now,boolean keeper){
        var d=h.day;
        if(now<d.routeAt)return;
        double dist=at.distToCenterSqr(h.position());
        if(d.lastAim==null||!at.equals(d.lastAim)||dist<d.distance-1){
            d.lastAim=at;d.retries=0;
        }else if(++d.retries>=3){
            // Give another customer a turn. A blocked doorway never causes a
            // teleport, endless path creation or a permanently reserved space.
            d.stop(w,h);d.gather=null;d.lastAim=null;
            d.routeAt=now+80+Math.floorMod(h.getId(),41);
            if(door(w,h.blockPosition()))w.streets.yieldDoor(w,h,now);
            return;
        }
        d.distance=dist;
        if(!h.getNavigation().isDone()){d.routeAt=now+40;return;}
        if(!w.streets.walk(w,h,at,keeper?.82:.74,keeper?0:1)){
            if(!keeper)d.gather=null;
            d.routeAt=now+45+Math.floorMod(h.getId(),29);
        }
    }
}
