package realm.kingdoms;

import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.ForgeCheck.say;

/** Build all six phases. Only the completion of each phase changes its bonus. */
final class Walls {
    static void run(Scenario a)throws Exception{
        var x=new FrontierWorld(a);x.prepare(X,Z,4);x.base();x.terrain();
        x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);
        var t=x.town;t.stage=t.advanceTo=6;
        var plan=Charter.plan(t);var site=Charter.base(t);
        for(int step=1;step<=2;step++){
            for(var item:plan.phases.get(step)){
                var where=site.at(item.x(),item.y(),item.z());
                x.expect(x.f.works.place(t,item,where)>=0,"early district");
            }
            t.made=step;
        }
        int trained=t.standing(),zone=t.zone();
        t.stage=3;
        x.expect(t.standing()==trained&&t.zone()==zone&&t.development().contains("计划工坊"),"planning adds no defence");
        t.stage=6;
        var task=plan.phases.get(3).get(0);
        var block=site.at(task.x(),task.y(),task.z());
        x.expect(x.w.isEmptyBlock(block),"unbuilt third district");
        x.place(block,Blocks.CHEST.defaultBlockState());
        x.f.buildNext(x.w.getGameTime());
        x.expect(t.frozen&&t.made==2,"next work stopped");
        x.hero.moveTo(0,Y,0,0,0);x.f.pulse();x.saveAndReturn();t=x.town;
        var view=x.visible().town(1);
        x.expect(t.standing()==trained&&t.zone()==zone&&view.standing()==trained&&
            view.development().contains("已建农庄")&&view.development().contains("计划城堡"),"saved atlas distinguishes plan");
        var model=BookIO.JSON.fromJson(BookIO.JSON.toJson(x.m),Expanse.class);
        var b=new Expanse.Battle();b.id=8;b.attacker=2;b.defender=1;b.destination=1;b.force=14;b.local=15;
        b.start=model.turn-2;b.arrival=model.turn;b.finish=model.turn+1;model.wars.add(b);
        model.advance(x.f.geo,k->false,true);
        x.expect(model.lastBattle.contains(view.development())&&model.log.stream().anyMatch(l->l.text.contains(view.development())),
            "siege snapshot uses pre-verdict facilities");
        x.take(block);x.pass(90);
        int completions=0;
        for(int i=0;i<900&&t.made<6;i++){
            int was=t.made;int before=t.standing();
            x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);x.pass(10);x.f.buildNext(x.w.getGameTime());
            x.hero.moveTo(0,Y,0,0,0);x.f.workers.clear();
            x.expect(t.made>=was&&t.made<=was+1&&t.standing()==before+t.made-was,"gain on completion only");
            if(t.made!=was){
                completions++;x.saveAndReturn();t=x.town;
                x.expect(t.standing()==trained+t.made-2,"no repeat benefit on reload");
            }
        }
        x.expect(completions==4&&t.made==6&&t.standing()==trained+4&&x.visible().town(1).development().equals("已建城堡"),
            "all paid phases actually built, made="+t.made+" cursor="+t.cursor+" "+t.reason);
        say("Fix3 physical tiers 2 through 6, held farm "+trained+" -> completed castle "+t.standing()+", four reloads and siege log PASS");
    }
}
