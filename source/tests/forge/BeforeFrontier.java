package realm.kingdoms;

import java.util.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.world.BlockEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.Expanse.*;

/** Runs only using the released 1.2.0 JAR. No production code is rebuilt for this comparison. */
final class BeforeFrontier {
    static void begin(FrontierWorld x)throws Exception{
        x.base();x.terrain();x.hero.moveTo(X-31,Y,Z,0,0);
    }
    static void edit(FrontierWorld s,BlockPos at,boolean undo){
        var snap=BlockSnapshot.create(s.w.dimension(),s.w,at);
        s.w.setBlock(at,Blocks.TORCH.defaultBlockState(),2);
        MinecraftForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(snap,s.w.getBlockState(at.below()),s.hero));
        if(undo){
            MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(s.w,at,s.w.getBlockState(at),s.hero));
            s.w.setBlock(at,Blocks.AIR.defaultBlockState(),2);
        }
    }
    static long people(FrontierWorld s,Class<?> cl){
        long live=0;for(var u:s.w.getAllEntities())if(cl.isInstance(u)&&u.isAlive())live++;return live;
    }
    static void form(FrontierWorld s,Battle b)throws Exception{
        var old=Frontier.class.getDeclaredMethod("frontLine",Battle.class);old.setAccessible(true);
        for(int i=0;i<4;i++){s.watch.postBudget=3;old.invoke(s.f,b);}
    }
    static void run(Scenario test)throws Exception{
        var s=new FrontierWorld(test);
        s.prepare(X,Z,4);
        begin(s);
        var task=Charter.plan(s.town).phases.get(1).get(0);
        BlockPos pos=Charter.base(s.town).at(task.x(),0,task.z());
        edit(s,pos,true);s.f.buildNext(s.w.getGameTime());
        say("1.2.0 torch removed frozen="+s.town.frozen+" cursor="+s.town.cursor);
        s.expect(s.town.frozen,"legacy torch");
        begin(s);
        var mine=pos.below(13);s.w.setBlock(mine,Blocks.STONE.defaultBlockState(),2);
        MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(s.w,mine,s.w.getBlockState(mine),s.hero));
        s.w.setBlock(mine,Blocks.AIR.defaultBlockState(),2);s.f.buildNext(s.w.getGameTime());
        say("1.2.0 underground edit frozen="+s.town.frozen);
        s.expect(s.town.frozen,"legacy column");
        begin(s);
        s.town.stage=s.town.made=5;
        edit(s,s.at(27,0,6),false);s.f.causeway.build(s.town);
        say("1.2.0 road stopped="+s.town.culdesac+" cursor="+s.town.lane);
        s.expect(s.town.culdesac&&s.town.lane==27,"legacy road");
        begin(s);
        var b=s.war();form(s,b);
        for(int i=0;i<7;i++){
            var u=s.watch.active.values().stream().filter(r->r.campaign==9&&r.isAlive()).findFirst().orElseThrow();
            s.kill(u);u.discard();s.watch.active.remove(u.slot);
            form(s,b);
        }
        long road=s.watch.active.values().stream().filter(r->r.campaign==9&&r.isAlive()).count();
        s.m.turn=b.arrival;form(s,b);
        long active=s.watch.active.values().stream().filter(r->r.campaign==9&&!r.route&&r.house()==2&&r.isAlive()).count();
        say("1.2.0 loss="+b.gone+"/"+b.force+" road="+road+" additional attackers at gate="+active);
        s.expect(b.gone>=b.force&&active>0,"legacy phantom");
        begin(s);b=s.war();s.m.turn=b.arrival;form(s,b);
        long before=s.watch.active.values().stream().filter(u->u.campaign==9).count();
        for(var r:s.watch.active.values())r.tickCount=5600;
        s.dispatch();
        long remaining=s.watch.active.values().stream().filter(u->u.campaign==9).count();
        s.saveAndReturn();b=s.m.wars.get(0);form(s,b);
        say("1.2.0 siege before="+before+" aged="+remaining+" after reload="+s.watch.active.size()+" losses="+(b.gone+b.foes));
        s.expect(before>0&&remaining==0&&s.watch.active.isEmpty()&&b.gone+b.foes==0,"legacy expired units");
        begin(s);
        Journey j=new Journey();j.base=1;j.role=2;j.house=1;j.fromX=X;j.toX=X+12;j.fromZ=j.toZ=Z;j.amount=20;j.start=48;j.arrival=50;j.finish=52;
        s.town.stage=4;s.m.journeys.add(j);s.f.workers.caravan(j);
        int n=0;
        for(var actor:s.w.getAllEntities())if(actor instanceof Pioneer p&&p.isAlive()){s.kill(p);n++;}
        int balance=s.m.realms[1].wood;
        for(int i=0;i<2;i++){s.m.advance(s.f.geo,q->false,false);balance+=s.m.realms[1].woodNet;}
        int amount=s.m.realms[1].wood-balance;
        say("1.2.0 caravan dead="+n+" delivered="+amount);
        s.expect(n==2&&amount==20,"legacy phantom cargo");
        begin(s);
        s.town.stage=0;s.town.turns=50;s.town.due=53;s.town.ax=X-16;s.town.az=Z;s.f.workers.road(s.town);
        var guard=s.watch.active.values().stream().findFirst().orElseThrow();
        var zombie=EntityType.ZOMBIE.create(s.w);zombie.moveTo(X-16,Y,Z+1,0,0);s.w.addFreshEntity(zombie);
        for(var actor:s.w.getAllEntities())if(actor instanceof Pioneer p&&p.isAlive())zombie.setTarget(p);
        say("1.2.0 escort able to challenge zombie="+guard.opponent(zombie));
        s.expect(!guard.opponent(zombie),"legacy escort");zombie.discard();
        begin(s);var plan=Charter.plan(s.town);var site=Charter.base(s.town);s.town.stage=6;
        for(int k=1;k<=6;k++){
            for(var item:plan.phases.get(k))if(s.f.works.place(s.town,item,site.at(item.x(),item.y(),item.z()))<0)throw new AssertionError("old placement");
            s.town.made=k;
        }
        s.populationPulse(4);
        long oldHomes=people(s,Villager.class);
        for(var u:s.w.getAllEntities())if(u instanceof Villager v&&v.isAlive())s.kill(v);
        s.town.order=0;s.town.residents=0;
        var geo=OldWorld.geo();s.m.advance(geo,q->false,false);
        for(int i=0;i<50&&s.town.fallen();i++)s.m.advance(geo,q->false,false);
        s.town.residents=10;s.populationPulse(15);
        say("1.2.0 residents before="+oldHomes+" recovered="+s.m.recovered+" actual="+people(s,Villager.class));
        s.expect(oldHomes==6&&s.m.recovered>0&&people(s,Villager.class)==0,"legacy households");
        begin(s);var fort=new Site(1,0,-1692,67,-932,3);
        s.prepare(fort.x(),fort.z(),5);put(s.watch.chart,"sites",List.of(fort));
        var bp=Blueprint.forSite(fort);
        for(int x=-60;x<=60;x++)for(int z=-60;z<=60;z++){
            var col=bp.column(x,z);if(col==null||col.margin!=0)continue;
            for(int k=0;k<col.states.length;k++)s.w.setBlock(fort.at(x,col.heights[k],z),bp.palette[col.states[k]],Masonry.FLAGS);
        }
        var key=fort.at(0,-1,0);
        s.hero.moveTo(fort.x()+1.5,fort.y()+1,fort.z()+2.5,0,0);
        s.w.setBlock(key,Blocks.SMOOTH_STONE.defaultBlockState(),2);
        for(int i=0;i<5;i++){s.pass(20);s.dispatch();}
        int empty=s.watch.active.size();long vacant=people(s,Villager.class);
        s.w.setBlock(key,Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(),2);
        for(int i=0;i<5;i++){s.pass(20);s.dispatch();}
        say("1.2.0 changed foundation guards="+empty+" homes="+vacant+" restored="+s.watch.active.size()+"/"+people(s,Villager.class));
        s.expect(empty==0&&vacant==0&&s.watch.active.size()>0&&people(s,Villager.class)>0,"legacy marker");
    }
}