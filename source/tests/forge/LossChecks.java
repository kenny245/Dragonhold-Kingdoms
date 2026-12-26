package realm.kingdoms;

import java.util.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.ForgeCheck.say;

/** Compare identical game events before/after the checkpoint. Each reset has
 * a fresh census so one trial cannot inherit another post's relief timer. */
final class LossChecks {
    private final FrontierWorld x;
    private static final int POST=2008;
    private final DamageSource OUT;
    private Expanse.Battle battle;
    private Human post,attacker;
    private int checks;
    LossChecks(Scenario s){x=new FrontierWorld(s);OUT=x.w.damageSources().fellOutOfWorld();}
    private void ok(boolean b,String context){checks++;x.expect(b,context);}
    private void setup(int survivors,int defenders,boolean arrived,boolean ordered)throws Exception{
        x.w.getDataStorage().set("dragonkingdoms",new Census());
        x.base();x.town.made=x.town.stage=2;x.cRefresh();
        battle=x.war();battle.force=10;battle.local=defenders;
        if(arrived){battle.start=47;battle.arrival=50;battle.finish=53;}
        for(int i=survivors;i<10;i++)ok(x.m.casualty(battle,0,i),"prior casualty");
        ok(x.watch.spawn(1,1,POST,x.at(-6,0,7),x.at(-6,0,10),false),"real fixed post");
        post=x.watch.active.get(POST);
        x.deploy(battle);attacker=x.unit(0).get(0);
        ok(battle.remaining(0)==survivors&&x.unit(0).size()==survivors,"actual attacking line");
        if(arrived)ok(battle.posts==1&&battle.foes==0,"enrolled municipal watch");
        // The unordered input is used for the CP1 comparison. A second set of
        // trials forces every processing order under CP2, independently of VM hashes.
        if(ordered)put(x.watch.court,"deaths",new LinkedHashMap<>());
    }
    private void fatal(LivingEntity victim,DamageSource source){
        victim.invulnerableTime=0;
        ok(victim.hurt(source,200)&&victim.isDeadOrDying(),"actual fatal event");
    }
    private Map<?,?> pending()throws Exception{
        var f=Court.class.getDeclaredField("deaths");f.setAccessible(true);
        return (Map<?,?>)f.get(x.watch.court);
    }
    private void notifyAgain(LivingEntity actor){
        MinecraftForge.EVENT_BUS.post(new LivingDeathEvent(actor,OUT));
    }
    private void exact(int lost,long stamp){
        var invader=x.m.realms[2];var home=x.m.realms[1];
        ok(battle.gone==10&&battle.chargedA==10&&battle.remaining(0)==0,"all ten, once");
        ok(battle.foes==lost&&battle.chargedD==lost&&battle.remaining(1)==battle.local-lost,"fixed and mobile casualties");
        ok(invader.loss==10&&home.loss==lost&&invader.men==8&&home.men==16-lost,"both armies debited once");
        ok(x.watch.book.depleted(POST,stamp+11999)&&!x.watch.book.depleted(POST,stamp+12000),"original relief deadline");
    }
    private String finish(int lost,long stamp){
        x.m.advance(x.f.geo,k->false,true);x.f.muster.recall();
        exact(lost,stamp);
        String charges="攻损 10 守损 "+lost+" ";
        ok(x.m.wars.isEmpty()&&x.town.occupier==1&&x.m.lastCost.startsWith(charges),"correct outcome and report");
        ok(x.m.log.stream().filter(l->l.text.startsWith(charges)).count()==1,"one history result");
        var view=x.visible();
        ok(view.wars.isEmpty()&&view.lastCost.equals(x.m.lastCost)&&view.realms[1].loss==lost,"same atlas");
        return x.m.lastBattle+" / "+x.m.lastCost;
    }
    private void natural(boolean prior)throws Exception{
        int first=0,missed=0,all=64;
        for(int i=0;i<all;i++){
            setup(1,5,true,false);
            fatal(attacker,OUT);fatal(post,OUT);
            var events=pending();
            ok(events.size()==2&&events.containsKey(attacker)&&events.containsKey(post),"both facts in one tick");
            boolean attackerFirst=events.keySet().iterator().next()==attacker;
            if(attackerFirst)first++;
            x.pass(1);long stamp=x.w.getGameTime();
            int actual=battle.foes;
            if(actual==0)missed++;
            ok(x.watch.book.depleted(POST,stamp),"relief always recorded");
            ok(actual==(prior&&attackerFirst?0:1),"result follows expected control or correction");
            finish(actual,stamp);
        }
        say("CP2 natural map prior="+prior+" total="+all+" attackerFirst="+first+" missed="+missed);
    }
    private void permutations()throws Exception{
        int n=0;Set<String> reports=new HashSet<>();
        for(int i=0;i<4;i++)for(int j=0;j<4;j++)for(int k=0;k<4;k++){
            if(i==j||i==k||j==k)continue;
            int l=6-i-j-k;
            setup(2,5,true,true);
            Human[] bodies={attacker,x.unit(0).get(1),post,x.unit(1).get(0)};
            for(int v:new int[]{i,j,k,l})fatal(bodies[v],OUT);
            ok(new ArrayList<>(pending().keySet()).equals(List.of(bodies[i],bodies[j],bodies[k],bodies[l])),"forced the intended order");
            x.pass(1);long stamp=x.w.getGameTime();
            exact(2,stamp);
            for(var unit:bodies)notifyAgain(unit);
            x.pass(50);exact(2,stamp);
            if(n==0){
                x.saveCensus();battle=x.m.battle(9);exact(2,stamp);
            }
            reports.add(finish(2,stamp));n++;
        }
        ok(n==24&&reports.size()==1,"all permutations agree");
        say("CP2 all "+n+" four-death permutations agree, duplicates and NBT pass: "+reports.iterator().next());
    }
    private void controls()throws Exception{
        for(int n=0;n<2;n++){
            setup(1,5,true,true);
            fatal(n==0?attacker:post,OUT);fatal(n==0?post:attacker,OUT);
            x.pass(1);long stamp=x.w.getGameTime();
            exact(1,stamp);finish(1,stamp);
        }
        setup(1,5,true,true);
        // The original event was valid. A later, cancelled repeat must not
        // erase the first fact or replace its cause.
        fatal(post,OUT);fatal(attacker,OUT);
        var echo=new LivingDeathEvent(post,OUT);
        MinecraftForge.EVENT_BUS.post(echo);echo.setCanceled(true);
        notifyAgain(attacker);
        x.pass(1);
        ok(battle.foes==1&&battle.gone==10,"cancelled duplicate erased original");
        exact(1,x.w.getGameTime());
        setup(1,5,true,true);
        post.setHealth(0);
        var cancelled=new LivingDeathEvent(post,OUT);
        MinecraftForge.EVENT_BUS.post(cancelled);
        cancelled.setCanceled(true); // later cancellation, even if health is still zero
        x.pass(1);x.dispatch();
        ok(battle.foes==0&&!x.watch.book.depleted(POST,x.w.getGameTime()),"cancelled death did not start relief");
        setup(1,5,true,true);
        var firstAttempt=new LivingDeathEvent(post,OUT);
        MinecraftForge.EVENT_BUS.post(firstAttempt);firstAttempt.setCanceled(true);
        fatal(post,OUT);x.pass(1);
        ok(battle.foes==1&&x.watch.book.depleted(POST,x.w.getGameTime()),"valid later death must supersede cancellation");
        setup(1,5,true,true);
        post.setHealth(0);notifyAgain(post);post.setHealth(7);
        attacker.setHealth(0);notifyAgain(attacker);attacker.setHealth(6);
        x.pass(1);x.f.checkMarches();x.dispatch();
        ok(battle.foes==0&&battle.gone==9&&!x.watch.book.depleted(POST,x.w.getGameTime()),"revived before commit");
        x.kill(post);
        ok(battle.foes==1,"later real death after rescue counted");
        setup(1,5,true,true);
        var absent=post;
        absent.discard();attacker.discard();x.dispatch();
        absent.setHealth(0);notifyAgain(absent);x.pass(1);
        ok(battle.foes==0&&battle.gone==9&&!x.watch.book.depleted(POST,x.w.getGameTime()),"normal removal and stale notification");
        setup(1,5,false,true);
        x.kill(post);
        ok(battle.foes==0&&x.m.realms[1].loss==0&&x.watch.book.depleted(POST,x.w.getGameTime()),"before campaign arrival");
        setup(1,5,true,true);
        x.m.standDown("停战");x.f.muster.recall();x.kill(post);
        ok(battle.foes==0&&x.m.realms[1].loss==0&&x.watch.book.depleted(POST,x.w.getGameTime()),"after withdrawal");
        setup(1,5,true,true);
        x.kill(attacker);x.kill(post);
        ok(battle.foes==0&&x.m.realms[1].loss==0&&x.watch.book.depleted(POST,x.w.getGameTime()),"subsequent tick after rout");
        say("CP2 both orders, cancellation, rescue, removal, pre-arrival, withdrawal and later ticks pass");
    }
    private void changeFlag()throws Exception{
        setup(1,5,true,true);
        x.m.standDown("停战");x.f.muster.recall();
        ok(x.watch.active.get(POST)==post&&post.isAlive(),"a withdrawal keeps the town watch");
        x.m.occupy(x.town,2);
        // Frontier recalls the outgoing force in this turn, before the
        // next one-second dispatch. Let a late death cross the handover.
        x.f.muster.recall();
        boolean gone=!x.watch.active.containsKey(POST)&&post.isRemoved();
        if(gone){post.setHealth(0);notifyAgain(post);}else fatal(post,OUT);
        x.pass(1);
        boolean depleted=x.watch.book.depleted(POST,x.w.getGameTime());
        say("GOV-02 fixed post change of flag retired="+gone+" depleted="+depleted);
        ok(gone&&!depleted,"outgoing post must not close the incoming watch");
        ok(x.watch.spawn(2,1,POST,x.at(-6,0,7),x.at(-6,0,10),false),"incoming watch");
        var next=x.watch.active.get(POST);
        notifyAgain(post);x.pass(1);
        ok(x.watch.active.get(POST)==next&&next.house()==2&&next.isAlive()&&
            !x.watch.book.depleted(POST,x.w.getGameTime()),"ignore a duplicate from the old banner");
    }
    private void evidence(int witnesses)throws Exception{
        setup(1,1,true,true);
        var citizen=EntityType.VILLAGER.create(x.w);
        citizen.getPersistentData().putInt("DragonholdSettler",520);
        citizen.moveTo(X-6.5,Y,Z+8.5,0,0);
        ok(x.w.addFreshEntity(citizen),"civilian");
        x.watch.book.adopt(citizen);
        for(int i=0;i<witnesses;i++)
            ok(x.watch.spawn(1,1,10100+i,x.at(-9+i,0,4),x.at(-6,0,7),true),"witness");
        x.hero.moveTo(X-9.5,Y,Z+7,0,0);
        var cause=x.hero.damageSources().playerAttack(x.hero);
        fatal(attacker,OUT);fatal(post,cause);fatal(citizen,cause);
        x.pass(1);long stamp=x.w.getGameTime();
        exact(1,stamp);
        var law=x.watch.court.law.peek(x.hero.getUUID(),1);
        int deaths=law==null?0:law.dead;
        ok(deaths==(witnesses==0?0:2),"only proven charges, got "+deaths);
        ok(battle.civilians==1&&x.town.residents==9&&x.watch.book.occupied(1)==0,"one civilian vacancy");
        notifyAgain(post);notifyAgain(citizen);x.pass(100);
        ok(battle.civilians==1&&x.town.residents==9,"no duplicate civilian loss");
        var report=finish(1,stamp);
        ok(report.contains("民 10→9"),"civilian history");
        say("CP2 witnesses="+witnesses+" criminalDeaths="+deaths+" report="+report);
    }
    /** Shut down between the physical debits and the strategic verdict, then
     * shut down a second time after the verdict. Neither load is a new death. */
    static void restart(Scenario a,String phase)throws Exception{
        var q=new LossChecks(a);var x=q.x;
        x.prepare(X,Z,4);
        long stamp=10501;
        if(phase.equals("debit")){
            x.terrain();q.setup(1,5,true,true);
            q.fatal(q.attacker,q.OUT);q.fatal(q.post,q.OUT);x.pass(1);
            q.ok(x.w.getGameTime()==stamp,"fixture clock");
            q.exact(1,stamp);
            q.ok(x.m.wars.size()==1&&x.m.lastCost.isEmpty(),"save before verdict");
        }else{
            a.join();x.watch=a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
            x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();
            a.tableTime(stamp+60);
            a.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
            x.w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(true,a.server);
            if(phase.equals("verdict")){
                q.battle=x.m.battle(9);
                q.ok(q.battle!=null,"pending battle restored");
                q.exact(1,stamp);x.f.checkMarches();
                q.finish(1,stamp);
            }else{
                q.ok(x.m.wars.isEmpty(),"settled campaign remains closed");
                x.m.advance(x.f.geo,k->false,true);
                q.ok(x.m.realms[1].loss==1&&x.m.realms[2].loss==10,"no debit on reread");
                q.ok(x.m.log.stream().filter(l->l.text.startsWith("攻损 10 守损 1 ")).count()==1,"one final report");
                q.ok(x.watch.book.depleted(POST,stamp+11999)&&!x.watch.book.depleted(POST,stamp+12000),"unchanged relief after two restarts");
            }
        }
        x.f.changed();x.w.getDataStorage().save();
        say("CP2 process "+phase+" loss="+x.m.realms[2].loss+"/"+x.m.realms[1].loss+" campaigns="+x.m.wars.size()+" reports="+
            x.m.log.stream().filter(l->l.text.startsWith("攻损 10 守损 1 ")).count());
    }
    static void run(Scenario a,boolean prior)throws Exception{
        var q=new LossChecks(a);
        q.x.prepare(X,Z,4);q.x.terrain();
        q.natural(prior);
        if(!prior){
            q.permutations();
            q.controls();q.changeFlag();
            q.evidence(0);q.evidence(3);
        }
        say("CP2 "+(prior?"controlled predecessor":"candidate")+" PASS checks="+q.checks);
    }
}
