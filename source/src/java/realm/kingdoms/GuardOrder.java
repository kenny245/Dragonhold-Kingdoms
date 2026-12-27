package realm.kingdoms;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;

/** All pursuit destinations are immutable observations. Never store a homing entity here. */
final class GuardOrder {
    enum Job {
        POST(""), INQUIRE("查访"), RELAY("报信"), COVER("护民"), FOLLOW("观察"), STOP("拦截"),
        HUNT("追缉"), SEARCH("搜寻"), WITHDRAW("归队"), DISSENT("抗命"), INSURGENT("反叛");
        final String title;
        Job(String title){this.title=title;}
    }
    Job job=Job.POST;
    UUID target;
    BlockPos aim;
    long ends,seen;
    int limit,delay;
    boolean troop,postedOnly,wartime;
    boolean hunting(){return job==Job.HUNT||job==Job.STOP||job==Job.INSURGENT;}
    boolean enforcing(Player p){return target!=null&&target.equals(p.getUUID())&&
            (hunting()||job==Job.SEARCH||job==Job.COVER);}
    boolean permitted(Human r,Player p){
        if(wartime&&(!(p instanceof ServerPlayer ruler)||!FieldCommand.wartimeEnemy(r,ruler)))return false;
        if(!hunting()||!enforcing(p)||!(p instanceof ServerPlayer sp)||!Court.actual(sp)||
                r.level().getGameTime()>ends||!inside(r,p.blockPosition(),limit)||r.distanceToSqr(p)>34*34)return false;
        return Court.sees(r,p,34);
    }
    static boolean inside(Human r,BlockPos at,int limit){
        double d=limit*limit;
        return r.start.distSqr(at)<=d||r.end.distSqr(at)<=d||WarAlarm.holds(r,at,limit);
    }
    void mark(Human r,Job next){
        if(job==next)return;
        job=next;delay=0;
        var crown=Crown.of(Watch.banner(r.level(),r.house()));
        String name=crown.regiment()+(troop?"讨伐队":"")+" · "+Human.RANK[r.duty()]+(next==Job.POST?"":" · "+next.title);
        r.setCustomName(Component.literal(name).withStyle(s->s.withColor(TextColor.fromRgb(crown.contrast()))));
    }
    void assign(Human r,Job next,BlockPos pos,long until){
        if(hunting())return;
        if(job!=next&&r.getTarget()==null)r.getNavigation().stop();
        aim=pos.immutable();target=null;ends=until;
        mark(r,next);
    }
    void pursue(Human r,ServerPlayer p,long now,int leash,boolean cover,boolean rebel,boolean war){
        if(!inside(r,p.blockPosition(),leash)||!Court.sees(r,p,34))return;
        boolean changed=!hunting()||!p.getUUID().equals(target);
        wartime=war;target=p.getUUID();seen=now;ends=now+17;limit=leash;postedOnly=cover;
        aim=p.blockPosition().immutable();
        mark(r,rebel?Job.INSURGENT:leash>32?Job.HUNT:Job.STOP);
        if(changed||r.getTarget()!=p){r.getNavigation().stop();r.setTarget(p);}
    }
    void lost(Human r,long now){
        if(!hunting())return;
        if(r.getTarget() instanceof Player)r.setTarget(null);
        r.stopUsingItem();r.getNavigation().stop();
        ends=Math.min(seen+170+Math.floorMod(r.slot,6)*13,now+210);
        mark(r,Job.SEARCH);
    }
    void standDown(Human r,long now){
        if(job==Job.POST)return;
        if(r.getTarget() instanceof Player)r.setTarget(null);
        if(r.getTarget()==null){r.stopUsingItem();r.getNavigation().stop();}
        aim=r.start;target=null;ends=now+360;
        mark(r,Job.WITHDRAW);
    }
    void clear(Human r){
        target=null;aim=null;ends=0;mark(r,Job.POST);r.idle=5;
    }
    boolean move(Human r){
        if(job==Job.POST)return WarAlarm.muster(r);
        if(hunting()||aim==null)return false;
        long now=r.level().getGameTime();
        if(now>ends){
            if(job==Job.WITHDRAW)clear(r);else standDown(r,now);
            return true;
        }
        if(job==Job.WITHDRAW&&r.start.distToCenterSqr(r.position())<5){clear(r);return true;}
        if(--delay>0)return true;
        delay=14+Math.floorMod(r.getId(),7);
        BlockPos dest=aim;
        var w=(net.minecraft.server.level.ServerLevel)r.level();
        if(job==Job.SEARCH&&now-seen>48){
            // Search the last sighting in a short spiral, even if the culprit is now offline.
            double a=(now-seen)/27.0+1.7*r.slot;
            int len=postedOnly?2:5;
            var q=aim.offset((int)Math.round(Math.cos(a)*len),0,(int)Math.round(Math.sin(a)*len));
            if(Watch.loaded(w,q,2)&&Watch.clear(w,q))dest=q;
        }
        double d=dest.distToCenterSqr(r.position());
        if(d<22*22)r.getLookControl().setLookAt(dest.getX()+.5,dest.getY()+1.25,dest.getZ()+.5,38,28);
        if(d<(job==Job.FOLLOW?22:job==Job.COVER?9:3)){
            if(!r.getNavigation().isDone())r.getNavigation().stop();
            return true;
        }
        double f=Math.min(1,13/Math.max(1,Math.sqrt(d)));
        var leg=BlockPos.containing(r.getX()+(dest.getX()+.5-r.getX())*f,dest.getY(),r.getZ()+(dest.getZ()+.5-r.getZ())*f);
        if(!Watch.loaded(w,leg,10))return true;
        if(!Watch.clear(w,leg)){
            var q=Frontier.ground(w,leg.getX(),leg.getZ());
            if(q!=null&&Math.abs(q.getY()-r.getY())<6)leg=q;
        }
        r.getNavigation().moveTo(leg.getX()+.5,leg.getY(),leg.getZ()+.5,job==Job.FOLLOW?.72:job==Job.WITHDRAW?.97:1.07);
        return true;
    }
}
