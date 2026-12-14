package realm.kingdoms;

import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Keep this fixture linkable against the CP3 comparison artifact. */
class Migrants {
    final FrontierWorld x;
    Migrants(Scenario a)throws Exception{
        x=new FrontierWorld(a);
        x.prepare(X,Z,4);
    }
    void start()throws Exception{
        x.base();x.terrain();
        var t=x.town;t.stage=-1;t.residents=0;t.surveyed=false;t.claimed=false;
        t.ax=X-16;t.az=Z;t.turns=x.m.turn;t.due=x.m.turn+1;
        x.hero.moveTo(X-14,Y,Z+6,0,0);x.cRefresh();
    }
    void march(){
        var t=x.town;
        x.m.advance(x.f.geo,k->false,false);
        x.expect(t.stage==0&&t.residents==4&&t.due==x.m.turn+1,"four households departed");
        x.m.remainder=346;show();counts(3,3);
    }
    void show(){
        x.watch.postBudget=3;x.f.workers.road(x.town);x.f.checkMarches();
    }
    List<Pioneer> delegates(){
        var group=new ArrayList<Pioneer>();
        for(var actor:x.w.getAllEntities())if(actor instanceof Pioneer p&&p.project==1&&p.journey==0&&
            p.isAlive()&&!p.isRemoved()&&p.role()!=Pioneer.SCOUT)group.add(p);
        group.sort(Comparator.comparingInt(Pioneer::role));
        return group;
    }
    List<Retainer> guards(){
        return x.watch.active.values().stream().filter(u->u.convoy==1&&u.isAlive()&&!u.isRemoved())
            .sorted(Comparator.comparingInt(u->u.slot)).toList();
    }
    void counts(int reps,int escorts){
        int r=delegates().size(),e=guards().size();
        x.expect(r==reps&&e==escorts,"expected "+reps+"/"+escorts+" got "+r+"/"+e);
        x.expect(x.town.residents==4,"four migrant households");
    }
    void fatal(LivingEntity body){
        body.invulnerableTime=0;
        x.expect(body.hurt(DamageSource.OUT_OF_WORLD,200)&&body.isDeadOrDying(),"real fatal hit");
    }
    void wipe(){
        for(var p:delegates())fatal(p);
        fatal(guards().get(1));x.pass(1);
        counts(0,2);x.expect(x.town.escortLosses==2,"middle guard lost");
    }
    static void previous(Scenario a)throws Exception{
        var f=new Migrants(a);f.start();f.march();var x=f.x;
        x.kill(f.guards().get(1));f.counts(3,2);
        var t=new Expanse.Town();t.id=2;t.x=X+192;t.z=Z;t.y=Y;t.name="旧农庄";
        t.builder=t.occupier=1;t.stage=t.made=2;t.residents=5;t.surveyed=true;t.base=Y-1;
        x.m.towns.add(t);x.m.harvested(t,1);x.m.occupy(t,2);
        x.f.changed();x.w.getDataStorage().save();
        say("CP4 CP3 fixture: 3/2 on the road, four households, separate load awaits handover");
    }
    static void compare(Scenario a)throws Exception{
        var f=new Migrants(a);f.start();f.march();f.wipe();
        f.x.saveAndReturn();f.show();f.counts(3,2);
        say("CP4 control reproduced: four households, 0/2 before save, 3/2 on immediate CP3 reload");
    }
}
