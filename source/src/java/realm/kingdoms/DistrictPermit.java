package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import static realm.kingdoms.Works.*;
import static realm.kingdoms.Works.Reason.*;

/** One explicitly drawn district per settlement. The grant sets an upper
 * limit on new projects. Actual jobs use exactly the ordinary work queue. */
final class DistrictPermit {
    // Nine candidate entrances fit inside the marked 33 by 33 neighbourhood.
    private static final int[][] PLOTS={{0,0},{10,0},{-10,0},{0,10},{0,-10},{10,10},{-10,10},{10,-10},{-10,-10}};
    static int[] offset(int index){return PLOTS[Math.floorMod(index,PLOTS.length)];}
    private static final Kind[] TASKS={Kind.GRANARY,Kind.HOME,Kind.MILL,Kind.MARKET,Kind.SMITH,Kind.BARRACKS};
    UUID ruler;
    int site,mode,mask,balance,turn,cursor,x,y,z;
    long seal;
    Reason hold=OK;
    BlockPos center(){return new BlockPos(x,y,z);}
    private static boolean permitted(int mode,int mask){
        return mode>=0&&mode<2&&mask>=0&&mask<64&&(mode==0||(mask&(1<<Kind.BARRACKS.ordinal()))==0);
    }
    boolean valid(){
        return ruler!=null&&hold!=null&&permitted(mode,mask)&&balance>=0&&balance<=1024&&
            (site==0||site>Justice.FRONTIER&&site<=Justice.LAST_SITE)&&
            cursor>=0&&cursor<PLOTS.length*TASKS.length&&turn>=0&&turn<4&&
            Math.abs((long)x)<29_999_950&&Math.abs((long)z)<29_999_950&&y>=-2048&&y<=2048;
    }
    static Reason check(Works works,Draft d,int bits){
        int site=works.plots.owner(d),mode=bits&3,mask=bits>>>2;
        if(site<0||d.kind().town()||d.parent()!=0||Math.abs((long)d.x())>=29_999_950||Math.abs((long)d.z())>=29_999_950)
            return OUTSIDE;
        if(mode==2)return mask==0?OK:DENIED;
        if(!works.plots.district(d.x(),d.z()))return OUTSIDE;
        if(!permitted(mode,mask)||mask==0||mode==0&&mask!=63)return DENIED;
        if(!Watch.loaded(works.world,d.anchor(),1))return UNSEEN;
        var t=site==0?null:works.f.sim.town(site-Justice.FRONTIER);
        if(t!=null&&t.autonomy>mode)return DENIED;
        for(var k:TASKS)if((mask&(1<<k.ordinal()))!=0&&k.wood+k.stone<=d.budget())return OK;
        return BUDGET;
    }
    static void issue(Works works,ServerPlayer player,Draft d,int bits){
        int site=works.plots.owner(d);
        var list=works.book.districts;
        list.removeIf(a->a.site==site);
        if((bits&3)!=2){
            var area=new DistrictPermit();
            area.site=site;area.ruler=player.getUUID();area.seal=Parley.seal(works.f.watch.court,site);
            area.mode=bits&3;area.mask=bits>>>2;area.balance=d.budget();area.turn=d.turn();
            area.x=d.x();area.y=d.y();area.z=d.z();list.add(area);
        }
        works.f.changed();
    }
    private Reason fund(Works works,ServerPlayer player){
        var f=works.f;
        if(player==null||!Court.actual(player)||!Parley.orders(f.watch.court,player)||
            seal!=Parley.seal(f.watch.court,site))return DENIED;
        if(!works.plots.district(x,z))return OUTSIDE;
        var town=site==0?null:f.sim.town(site-Justice.FRONTIER);
        if(site!=0&&(town==null||town.occupier!=0||town.fallen()||town.autonomy>mode))return DENIED;
        if(f.manager.commissioned(site))return WAIT;
        for(var o:works.book.orders)if(o.site==site&&o.active())return WAIT;
        int funds=town!=null&&town.autonomy==1?Math.min(balance,town.allowance):balance;
        f.manager.review();
        Reason holdReason=BUDGET;
        for(int attempt=0;attempt<TASKS.length;attempt++){
            int index=cursor;cursor=(cursor+1)%(PLOTS.length*TASKS.length);
            var kind=TASKS[index%TASKS.length];
            int bit=1<<kind.ordinal();
            if((mask&bit)==0||kind.wood+kind.stone>funds)continue;
            if(f.manager.handles(site,kind)){holdReason=f.manager.districtHold(site,kind);continue;}
            if(f.sim.steward.protects(f.sim,0,kind.wood,kind.stone)){holdReason=SAVING;continue;}
            int[] offset=PLOTS[index/TASKS.length];
            var d=new Draft(kind,x+offset[0],y,z+offset[1],turn,1,funds,0);
            if(works.plots.owner(d)!=site)return OUTSIDE;
            if(!Watch.loaded(works.world,d.anchor(),9))return UNSEEN;
            var plan=d.plan();
            for(var o:works.book.orders)if(o.phase==Phase.DRAFT&&!o.kind.town()&&o.plan().intersects(plan))return OCCUPIED;
            var result=works.sign(player,d,true);
            if(result==OK){
                balance-=d.cost();mask&=~bit;
                if(town!=null&&town.autonomy==1)town.allowance-=d.cost();
                f.changed();
            }
            return result;
        }
        return holdReason;
    }
    static void step(Works works,long now){
        var list=works.book.districts;
        if(list.isEmpty()||now%40!=0)return;
        var permit=list.get(Math.floorMod(now/40,list.size()));
        if(permit.mask==0)return;
        var result=permit.fund(works,works.f.watch.court.player(permit.ruler));
        if(result!=permit.hold){permit.hold=result;works.f.ledger.setDirty();}
    }
}
