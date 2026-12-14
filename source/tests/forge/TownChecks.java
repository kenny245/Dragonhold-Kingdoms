package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

final class TownChecks extends BlockedTown {
    TownChecks(Scenario a)throws Exception{super(a);}
    private void facilities()throws Exception{
        protectedSite();
        int grain=x.m.realms[1].grain;
        reap();move(-3,0);collect();
        x.expect(x.m.realms[1].grain==grain+2&&x.town.hauls==1,"working farm and depot");
        x.f.causeway.build(x.town);
        x.expect(x.town.lane==28,"independent road corridor");
        x.populationPulse(4);
        var plan=Charter.plan(x.town);
        int homes=(int)plan.homes.stream().filter(h->h.rank()<=5).count();
        x.expect(homes>0&&x.watch.book.occupied(1)==homes,"usable homes occupied");
        int posts=(int)plan.posts.stream().filter(p->p.rank()<=5).count();
        for(int i=0;i<3;i++){x.watch.postBudget=3;x.f.pulse();}
        x.expect(posts>0&&x.watch.active.values().stream().filter(r->r.slot>=2008&&r.slot<2016).count()==posts,
            "posts in finished districts");
        protectedSite();
        say("CP6 operating sites while held: +2 grain, "+homes+" homes, "+posts+" posts and road progress");
    }
    private void release(){
        var t=x.town;var start=next();
        var chest=(ChestBlockEntity)x.w.getBlockEntity(start);
        chest.clearContent();x.take(start);x.pass(81);
        var paid=x.m.realms[1];int grain=paid.grain,wood=paid.wood,stone=paid.stone,completed=x.m.completed;
        x.f.buildNext(x.w.getGameTime());
        x.expect(!t.frozen&&t.cursor>0&&t.made==5&&!x.w.isEmptyBlock(start),"same project resumed");
        x.expect(t.x==X&&t.z==Z&&t.base==Y&&t.reroutes==0,"no move");
        x.expect(paid.grain==grain&&paid.wood==wood&&paid.stone==stone&&x.m.completed==completed,"no second charge");
        x.expect(x.m.log.stream().filter(l->l.text.contains("已复核现场")).count()==1,"one resumption");
    }
    private void simulate()throws Exception{
        build();block();
        var control=BookIO.JSON.fromJson(BookIO.JSON.toJson(x.m),Expanse.class);
        var other=control.town(1);other.frozen=false;
        for(int i=1;i<=6;i++){
            x.m.advance(x.f.geo,k->false,false);control.advance(x.f.geo,k->false,false);
            if(i==3){
                x.hero.moveTo(0,Y,0,0,0);x.f.pulse();x.saveAndReturn();
                x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);
            }
            x.pass(80);x.f.buildNext(x.w.getGameTime());protectedSite();
            var t=x.town;
            x.expect(t.age==i&&t.trauma==0&&t.order==other.order&&t.residents==other.residents&&t.facilities()==5,
                "settled town updated at watch "+i);
            x.expect(BookIO.JSON.toJson(x.m.realms).equals(BookIO.JSON.toJson(control.realms)),"same economics");
        }
        var view=x.visible().town(1);
        x.expect(view.frozen&&view.facilities()==5&&view.stage==6&&view.order==66&&view.residents==11,"held upgrade on atlas");
        facilities();release();
        say("CP6 full blueprint controls age=6 trauma=0 morale=66 residents=11, phase 6 resumed at same site");
    }
    private void open()throws Exception{
        x.a.join();x.watch=x.a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
        x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();x.a.tableTime(11300);
        x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);
    }
    private void finish(){
        var t=x.town;var r=x.m.realms[1];String resources=BookIO.JSON.toJson(r);
        // A second obstacle is encountered after some blocks in a slice.
        var plan=Charter.plan(t);int offset=t.cursor+5;
        var task=plan.phases.get(6).get(offset);
        var stop=Charter.base(t).at(task.x(),task.y(),task.z());
        var previous=x.w.getBlockState(stop);
        x.expect(previous.isAir(),"clear test surface");
        x.place(stop,Blocks.CHEST.defaultBlockState());
        int spent=t.spent;
        for(int i=0;i<30&&!t.frozen;i++){x.pass(10);x.f.buildNext(x.w.getGameTime());}
        x.expect(t.frozen&&t.cursor==offset&&t.spent>spent&&t.stepPct==t.cursor*100/plan.phases.get(6).size(),
            "partial slice retained "+t.cursor+" at "+offset);
        x.take(stop);x.pass(81);
        for(int i=0;i<300&&t.made==5;i++){
            x.pass(10);x.f.buildNext(x.w.getGameTime());
            x.hero.moveTo(0,Y,0,0,0);x.f.workers.clear();
            x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);
        }
        x.expect(t.made==6&&t.cursor==0&&!t.frozen&&t.reroutes==0&&t.x==X&&t.z==Z,
            "completed phase 6 at original site "+t.made+" "+t.cursor+" "+t.reason);
        x.expect(resources.equals(BookIO.JSON.toJson(r)),"resume did not consume twice");
        x.expect(x.m.log.stream().filter(l->l.text.contains("城堡完工")).count()==1,"one completion");
    }
    static void run(Scenario a,String phase)throws Exception{
        var q=new TownChecks(a);var x=q.x;
        if(phase.startsWith("towns")){q.simulate();return;}
        if(phase.equals("obstruct")){
            q.build();q.block();
            for(int i=0;i<3;i++)x.m.advance(x.f.geo,k->false,false);
            q.protectedSite();
        }else{
            q.open();
            if(phase.equals("resumeTown")){
                q.protectedSite();x.expect(x.town.age==3&&x.town.trauma==0,"first half saved");
                for(int i=0;i<3;i++)x.m.advance(x.f.geo,k->false,false);
                q.protectedSite();q.release();q.finish();
            }else{
                x.expect(x.town.age==6&&x.town.order==66&&x.town.trauma==0&&x.town.made==6&&
                    x.town.stage==6&&!x.town.frozen&&x.town.cursor==0,"completed town still intact");
                x.expect(x.m.log.stream().filter(l->l.text.contains("城堡完工")).count()==1,"no repeated completion");
            }
        }
        x.f.changed();x.w.getDataStorage().save();
        say("CP6 process "+phase+" rank="+x.town.facilities()+" age="+x.town.age+" shock="+x.town.trauma);
    }
}
