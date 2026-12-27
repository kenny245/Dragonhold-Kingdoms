package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Real control is measured on the server. The client never submits a
 * position, a score, an elapsed duration or a new owner. */
final class BannerSiege {
    static final int WARNING=272, RADIUS=10, DURATION=900;
    private static final int HALF=DURATION/2;
    private final Frontier f;
    private final Expanse model;
    private final Map<Integer,Square> squares=new HashMap<>();
    private final Map<Long,List<Square>> nearby=new HashMap<>();
    private final Set<Square> visible=new LinkedHashSet<>();
    private final Set<Square> seen=new LinkedHashSet<>();

    static final class Contest {
        int attacker=-1,defender=-1,ticks;
        long sampled=-1;
        void clear(){attacker=defender=-1;ticks=0;sampled=-1;}
        int lift(){return Math.min(45,Math.min(ticks,DURATION-ticks)/10);}
        int colors(){return ticks>=HALF?attacker:defender;}
        boolean count(long now,int owner,int invader){
            if(sampled==now)return false;
            if(invader<0||owner==invader){clear();return false;}
            if(attacker!=invader||defender!=owner||now!=sampled+1){
                attacker=invader;defender=owner;ticks=0;
            }
            sampled=now;
            return ++ticks>=DURATION;
        }
    }

    static final class Square {
        final int key,rank;
        final Site site;
        final BlockPos gate;
        final Contest contest=new Contest();
        final int[] force=new int[8];
        BlockPos anchor,flag;
        BattleFlag standard;
        long nextVisual;
        Square(int key,Site site,int rank){
            this.key=key;this.site=site;this.rank=rank;
            gate=rank>0?site.at(0,1,rank>=5?25:15):site.waypoint();
        }
        BlockPos anchor(){
            if(anchor!=null)return anchor;
            if(rank>0)return anchor=site.at(3,1,rank>=4?-3:2);
            if(site.house()==0)return anchor=site.at(0,1,0);
            if(site.districts()&&site.type()==0){
                var plan=CityPlan.of(site);
                for(var p:plan.shops)if(p.profile().equals("market")){
                    var pos=p.feet(site);
                    int dx=Integer.signum(pos.getX()-site.x()),dz=Integer.signum(pos.getZ()-site.z());
                    return anchor=pos.offset(-2*dx,0,-2*dz);
                }
            }
            // Leave the well, crossing, stalls and the market visitors clear.
            return anchor=site.at(3,1,3);
        }
        BlockPos target(){return flag==null?anchor():flag;}
        void hide(){
            if(standard!=null){standard.remove();standard=null;}
            flag=null;nextVisual=0;contest.clear();
        }
    }
    BannerSiege(Frontier frontier){f=frontier;model=f.sim;}
    private static long bucket(int x,int z){return ChunkPos.asLong(x>>9,z>>9);}
    void refresh(){
        if(!model.continent)return;
        // All permanent sites already have stable geography IDs. A frontier
        // outpost is added when it has a physical floor, not at survey time.
        for(var s:f.watch.chart.sites)if(s.house()<8&&!squares.containsKey(s.key()))put(s.key(),s,0);
        for(var t:model.towns)update(t);
    }
    void update(Expanse.Town t){
        if(!model.continent)return;
        int key=Justice.FRONTIER+t.id;
        var old=squares.get(key);
        boolean real=t.surveyed&&t.made>0&&!t.fallen()&&!t.invalidWork();
        if(old!=null){
            if(real&&old.rank==t.made&&old.site.x()==t.x&&old.site.z()==t.z)return;
            old.hide();squares.remove(key);
            nearby.get(bucket(old.site.x(),old.site.z())).remove(old);
            visible.remove(old);model.observedSquares.remove(key);
        }
        if(real)put(key,Charter.base(t),t.made);
    }
    private void put(int key,Site site,int phase){
        var square=new Square(key,site,phase);
        squares.put(key,square);
        nearby.computeIfAbsent(bucket(site.x(),site.z()),n->new ArrayList<>()).add(square);
    }
    BlockPos at(int key){
        var s=squares.get(key);
        return s==null?null:s.target();
    }
    private static boolean close(BlockPos center,LivingEntity e,int radius){
        double dx=e.getX()-center.getX()-.5,dz=e.getZ()-center.getZ()-.5;
        return dx*dx+dz*dz<=radius*radius;
    }
    private boolean watched(Square s,LivingEntity e){
        return close(s.target(),e,WARNING)||close(s.gate,e,WARNING)||
            s.site.d2(e.getX(),e.getZ())<=(long)WARNING*WARNING;
    }
    private void collect(){
        seen.clear();
        for(var p:f.world.players()){
            int i=p.getBlockX()>>9,j=p.getBlockZ()>>9;
            for(int x=i-1;x<=i+1;x++)for(int z=j-1;z<=j+1;z++){
                var list=nearby.get(ChunkPos.asLong(x,z));
                if(list==null)continue;
                for(var s:list)if(watched(s,p))seen.add(s);
            }
        }
        for(var s:visible)if(!seen.contains(s))s.hide();
        visible.clear();visible.addAll(seen);
    }
    private boolean highEnough(BlockPos p){
        if(!Watch.loaded(f.world,p,0)||!Watch.clear(f.world,p))return false;
        for(int i=2;i<=7;i++){
            var q=p.above(i);var state=f.world.getBlockState(q);
            if(!state.getFluidState().isEmpty()||!state.getCollisionShape(f.world,q).isEmpty())return false;
        }
        return true;
    }
    // Only the display moves. The occupation circle stays at the surveyed
    // objective even if every possible footing is blocked or displays are vetoed.
    private BlockPos footing(BlockPos origin){
        for(int r=0;r<=4;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var at=origin.offset(x,0,z);
            if(Watch.loaded(f.world,at,0)&&Watch.clear(f.world,at))return at;
        }
        return null;
    }
    private void project(Square s,int owner,long now){
        var old=s.standard;
        if(old!=null&&(!old.valid()||!Watch.loaded(f.world,old.at,0))){
            old.remove();s.standard=old=null;
        }
        if(now<s.nextVisual)return;
        s.nextVisual=now+40;
        var at=old!=null&&Watch.clear(f.world,old.at)?old.at:footing(s.flag);
        boolean compact=at!=null&&!highEnough(at);
        if(old!=null){
            if(old.at.equals(at)&&old.compact==compact)return;
            old.remove();s.standard=null;
        }
        if(at!=null){
            var next=new BattleFlag(f.world,at,model.original(owner),compact);
            if(next.valid())s.standard=next;
        }
        if(s.standard==null)s.nextVisual=now+100;
    }
    private static boolean soldier(Human h){
        return h!=null&&h.guard()&&h.isAlive()&&!h.isRemoved()&&h.isAddedToWorld()&&h.house()<8;
    }
    private boolean engaged(Square s,int defender){
        for(var h:f.watch.active.values())
            if(soldier(h)&&model.combatants(h.house(),defender)&&watched(s,h))return true;
        return false;
    }
    private static boolean standing(BlockPos p,LivingEntity unit){
        return Math.abs(unit.getY()-p.getY())<=4&&close(p,unit,RADIUS);
    }
    static int leading(Expanse m,int owner,int[] force){
        int high=force[owner],best=-1;
        for(int h=0;h<8;h++){
            if(force[h]<2||!m.combatants(h,owner))continue;
            if(force[h]>high){best=h;high=force[h];}
            else if(force[h]==high)best=-1;
        }
        return best;
    }
    private int control(Square s,int defender){
        Arrays.fill(s.force,0);
        for(var h:f.watch.active.values())if(soldier(h)&&standing(s.flag,h))s.force[h.house()]++;
        // One ruler may reinforce an actual squad. A lone visitor or
        // spectator, a commercial caravan and abandoned mounts never count.
        if(defender==0||s.force[0]>0)for(var p:f.world.players()){
            if(Court.actual(p)&&f.allowed(p)&&!p.isSleeping()&&standing(s.flag,p)){s.force[0]++;break;}
        }
        return leading(model,defender,s.force);
    }
    private int holder(int key){
        if(key<Justice.FRONTIER)return model.ownerOf(key);
        var t=model.town(key-Justice.FRONTIER);
        return t==null?-1:t.occupier;
    }
    private Component label(Square s){
        if(s.rank==0)return Component.translatable("dragonkingdoms.atlas.place."+s.key);
        var t=model.town(s.key-Justice.FRONTIER);
        return Component.literal(t==null?"":t.name);
    }
    static StatusNote.Code stage(int ticks){
        return ticks>=DURATION?StatusNote.Code.BANNER_CAPTURED:ticks>=HALF?StatusNote.Code.BANNER_RAISE:StatusNote.Code.BANNER_LOWER;
    }
    private Component label(int country){return Component.translatable("dragonkingdoms.atlas.realm."+model.original(country));}
    private void signal(Square s,int from,int to){
        var p=s.target();
        f.world.playSound(null,p,SoundEvents.RAID_HORN.value(),SoundSource.NEUTRAL,4f,1f);
        var line=Accession.message(stage(DURATION)).copy().append(" · ").append(Component.translatable("dragonkingdoms.siege.taken",label(s),label(from),label(to)));
        for(var player:f.world.getServer().getPlayerList().getPlayers()){
            if(player.level()==f.world&&close(p,player,75))player.displayClientMessage(Component.empty(),true);
            player.displayClientMessage(line,false);
        }
        // A changed owner invalidates every quote which was issued under the
        // old court. The stock itself, item handovers and crew are not copied.
        f.watch.court.map.refresh();f.dominion.refresh();
        // Retire only the previous local watch, before the next alarm
        // sample. A detached column or relief force can still counterattack.
        for(var it=f.watch.active.values().iterator();it.hasNext();){
            var unit=it.next();
            if(!unit.guard()||unit.house()!=from||unit.sortie||unit.campaign!=0||f.field.detached(unit.slot))continue;
            int town=Army.postTown(unit.slot);
            int post=town>0?Justice.FRONTIER+town:unit.slot>=0&&unit.slot<480?unit.slot/20:-1;
            if(post!=s.key)continue;
            unit.setTarget(null);unit.discard();it.remove();
        }
        f.alarms.restored(s.key);
        f.muster.recall();f.workers.recall();
        f.changed();f.capitals.report();
        for(var player:f.world.players())if(f.world.getServer().getPlayerList().getPlayer(player.getUUID())==player)f.send(player);
    }
    private void measure(Square s,long now){
        int owner=holder(s.key);
        // A geographic pin in pre-existing terrain is not proof of a town.
        // Reuse the same cached survey that admits homes and watch posts.
        if(owner<0||s.rank==0&&s.site.house()!=0&&!f.watch.landmarks.status(s.site).valid()){
            s.hide();model.observedSquares.remove(s.key);return;
        }
        boolean fighting=f.watch.wildEnabled()&&engaged(s,owner);
        if(now%10==0)f.alarms.sample(s.key,owner,fighting,s.target(),s.gate,now);
        var anchor=s.anchor();
        if(s.flag==null&&f.near(anchor,104)&&Watch.loaded(f.world,anchor,0))
            s.flag=s.key==0?f.world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,anchor):anchor;
        if(s.flag==null||!Watch.loaded(f.world,s.flag,0)||!f.near(s.flag,104)){
            s.hide();model.observedSquares.remove(s.key);return;
        }
        project(s,owner,now);
        model.observedSquares.add(s.key);
        int attacker=fighting?control(s,owner):-1;
        var meter=s.contest;
        if(meter.count(now,owner,attacker)){
            if(model.militaryTitle(s.key,owner,attacker)){
                int successor=holder(s.key);
                signal(s,owner,successor);owner=successor;
            }
            meter.clear();
        }
        if(s.standard!=null)s.standard.set(model.original(meter.ticks>0?meter.colors():owner),meter.lift());
        if(meter.ticks>0&&(meter.ticks==1||meter.ticks%20==0)){
            var line=Accession.message(stage(meter.ticks)).copy().append(" · ").append(Component.translatable("dragonkingdoms.siege.progress",label(s),label(attacker),
                s.force[attacker],s.force[owner],(DURATION-meter.ticks+19)/20));
            for(var p:f.world.players())if(close(s.flag,p,75))p.displayClientMessage(line,true);
        }
    }
    void idle(){
        f.alarms.idle();
        for(var s:visible)s.hide();
        visible.clear();seen.clear();model.observedSquares.clear();
    }
    void tick(long now){
        if(!model.continent)return;
        if(now%10==0){
            collect();
            model.observedSquares.clear();
        }
        for(var s:visible)if(now%10==0||s.contest.ticks!=0)measure(s,now);
        if(now%10==0)f.alarms.expire(now);
        else for(var s:visible)if(s.flag!=null&&(!Watch.loaded(f.world,s.flag,0)||!f.near(s.flag,104))){
            s.hide();model.observedSquares.remove(s.key);
        }
    }
}
