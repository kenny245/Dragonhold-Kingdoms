package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

final class MigrationChecks extends Migrants {
    MigrationChecks(Scenario a)throws Exception{super(a);}
    private void ok(boolean v,String why){x.expect(v,why);}
    private void away()throws Exception{
        x.hero.moveTo(.5,Y,.5,0,0);x.dispatch();
        counts(0,0);
        x.hero.moveTo(X-14,Y,Z+6,0,0);show();
    }
    private void arrive()throws Exception{
        var t=x.town;
        ok(t.stage==0&&x.m.turn+1==t.due,"still on the road");
        x.m.remainder=0;x.m.advance(x.f.geo,k->false,false);x.f.workers.recall();
        landed();
        x.saveAndReturn();show();landed();
    }
    private void landed(){
        var t=x.town;
        counts(0,0);
        ok(t.stage==1&&t.founded==t.due&&x.m.claimed==1&&t.households==0,"four economic households, no invented physical homes");
        ok(Arrays.stream(t.migrantIds).allMatch(Objects::isNull),"only the casualty record remains");
        ok(x.m.log.stream().filter(l->l.text.contains("4 户落户")&&(t.marchLosses()==0||l.text.contains(t.toll()))).count()==1,
            "one arrival and final field toll");
        ok(!x.m.migrantDeaths(t,63),"no late deaths after camp");
    }
    private static LivingDeathEvent report(LivingEntity v){
        var ev=new LivingDeathEvent(v,DamageSource.OUT_OF_WORLD);
        MinecraftForge.EVENT_BUS.post(ev);return ev;
    }
    private String survivors(){
        var t=x.town;
        var ids=new HashSet<UUID>();var view=x.visible().town(1);
        int[] jobs={Pioneer.PORTER,Pioneer.CARPENTER,Pioneer.FARMHAND};
        for(var p:delegates()){
            int seat=-1;
            for(int i=0;i<3;i++)if(p.role()==jobs[i])seat=i;
            ok(seat>=0&&t.matches(seat,p.getUUID())&&ids.add(p.getUUID())&&t.migrantHealth[seat]==p.getHealth(),"live representative");
        }
        for(var r:guards()){
            int seat=3+r.duty();
            ok(t.matches(seat,r.getUUID())&&ids.add(r.getUUID())&&t.migrantHealth[seat]==r.getHealth(),"live guard");
            ok(Arrays.stream(r.party).filter(Objects::nonNull).filter(LivingEntity::isAlive).count()==t.representatives(),"escort sees only survivors");
        }
        counts(t.representatives(),t.escorts());
        ok(view.company().equals(t.company())&&view.toll().equals(t.toll())&&view.residents==4,"visible numbers agree");
        return x.m.turn+"/"+x.m.remainder+" "+t.company()+" "+Arrays.toString(t.migrantIds)+Arrays.toString(t.migrantHealth);
    }
    private void injured(){
        var group=guards();group.get(0).setHealth(7);group.get(2).setHealth(9);
        x.f.checkMarches();
    }
    private void lost(){
        ok(x.town.representativeLosses==7&&x.town.escortLosses==2,"three representatives and one guard lost");
        ok(x.m.log.stream().filter(l->l.text.contains("移民途中累计")&&l.text.contains(x.town.toll())).count()==1,
            "one grouped report with totals");
        ok(x.m.realms[1].loss==0,"no debit to campaign soldiers");counts(0,2);
    }
    private void equivalence()throws Exception{
        String record=null;
        for(int mode=0;mode<3;mode++){
            start();march();injured();
            var dead=new ArrayList<LivingEntity>(delegates());dead.add(guards().get(1));
            if(mode==1)Collections.reverse(dead);
            if(mode==2)Collections.rotate(dead,2);
            for(var v:dead){fatal(v);report(v);}
            x.pass(1);lost();
            String signature=survivors();
            int cycle=x.m.cycle;
            for(var v:dead)report(v);
            x.pass(1);
            ok(x.m.cycle==cycle,"repeated notifications ignored");
            if(mode==1)away();
            if(mode==2){x.saveAndReturn();show();}
            lost();ok(signature.equals(survivors()),"same time, identity and wounds");
            for(int i=0;i<70;i++){x.f.workers.clear();show();}
            ok(signature.equals(survivors()),"ordinary job cooldown cannot revive travellers");
            String current=x.m.log.get(x.m.log.size()-1).text;
            if(record==null)record=current;else ok(record.equals(current),"identical report across order and reload");
            arrive();
        }
        say("CP4 continuous / stream / NBT, 3 death orders: 0/2, same 7 and 9 HP, four households arrived");
    }
    private void mixed()throws Exception{
        for(int i=0;i<3;i++){
            start();march();var reps=delegates();var troops=guards();
            for(int j=0;j<3;j++){reps.get(j).setHealth(6+j);troops.get(j).setHealth(11+j);}
            x.f.checkMarches();fatal(reps.get(i));fatal(troops.get(2-i));x.pass(1);
            ok(x.town.representativeLosses==(1<<i)&&x.town.escortLosses==(1<<(2-i)),"distinct seats");
            String before=survivors();away();ok(before.equals(survivors()),"partial party returns");
            x.saveAndReturn();show();ok(before.equals(survivors()),"same individuals after partial save");
            x.f.recordDeaths(Set.of(reps.get((i+1)%3),troops.get((3-i)%3)));
            ok(before.equals(survivors()),"stale proxies with matching IDs are ignored");
            arrive();
        }
        say("CP4 all three pairings: identity, wounds, repeated leave, stale callbacks, separate slots PASS");
    }
    private void exclusions()throws Exception{
        start();show();
        Pioneer scout=null;
        for(var e:x.w.getAllEntities())if(e instanceof Pioneer p&&p.role()==Pioneer.SCOUT&&!p.isRemoved())scout=p;
        ok(scout!=null,"visible scout");x.kill(scout);x.f.workers.clear();
        ok(x.town.marchLosses()==0,"scout outside the migration");march();
        var p=delegates().get(0);var r=guards().get(0);
        p.setHealth(0);report(p).setCanceled(true);
        r.setHealth(0);report(r).setCanceled(true);x.pass(1);
        p.setHealth(9);r.setHealth(11);
        var guest=delegates().get(2);guest.setHealth(0);report(guest);guest.setHealth(5);
        var soldier=guards().get(1);soldier.setHealth(0);report(soldier);soldier.setHealth(8);
        x.pass(1);x.f.checkMarches();
        ok(x.town.marchLosses()==0,"cancelled deaths and rescues");
        String original=survivors();away();ok(original.equals(survivors()),"leaving is not a death");
        var actor=delegates().get(1);
        var impostor=Kingdoms.PIONEER.get().create(x.w);
        impostor.hire(actor.house(),actor.role(),actor.project,actor.blockPosition());impostor.setUUID(actor.getUUID());
        impostor.setHealth(0);report(impostor);x.pass(1);
        ok(original.equals(survivors()),"same identity outside the roster");
        x.kill(delegates().get(0));x.kill(guards().get(0));x.saveAndReturn();show();counts(2,2);
        ok(x.town.marchLosses()==9,"later real deaths of rescued actors");
        arrive();
        say("CP4 scout, cancellation, rescue, leave, false proxy, later death and arrival PASS");
    }
    private void neighbours()throws Exception{
        start();march();
        var other=new Expanse.Town();
        other.id=2;other.builder=other.occupier=2;other.residents=4;other.name="邻队";
        other.x=X+64;other.z=Z+64;other.ax=X+12;other.az=Z+12;
        other.stage=0;other.turns=x.m.turn;other.due=x.m.turn+2;
        x.m.towns.add(other);x.watch.postBudget=3;x.f.workers.road(other);
        var first=delegates().get(2);
        var escort=x.watch.active.values().stream().filter(r->r.convoy==2&&r.duty()==0).findFirst().orElseThrow();
        var saved=other.migrantIds[2];
        ok(saved!=null&&x.watch.active.size()==6,"two live convoys");
        fatal(first);fatal(escort);x.pass(1);
        ok(x.town.marchLosses()==4&&other.marchLosses()==8,"same-tick casualties across two charters");
        x.saveAndReturn();show();counts(2,3);
        other=x.m.town(2);x.watch.postBudget=3;x.f.workers.road(other);
        ok(other.matches(2,saved)&&other.marchLosses()==8&&other.residents==4&&
            x.watch.active.values().stream().filter(r->r.convoy==2).count()==2,"independent recovery");
        say("CP4 two nearby expeditions, independent casualty assignment and recovery PASS");
    }
    private void bounds()throws Exception{
        start();march();
        // Stress the 32-charter cap with previously seen but now distant parties.
        // No tickets, server ticks or entity simulation are used for these 31.
        for(int i=2;i<=Expanse.LIMIT;i++){
            var t=new Expanse.Town();t.id=i;t.stage=0;t.residents=4;t.name="远方"+i;
            t.x=1056+(i-2)%8*192;t.z=992+(i-2)/8*192;t.ax=t.x-16;t.az=t.z;
            t.builder=t.occupier=i%8;t.turns=x.m.turn;t.due=x.m.turn+3;
            for(int k=0;k<6;k++){t.migrantIds[k]=new UUID(i,k+1);t.migrantHealth[k]=8+k;}
            x.m.towns.add(t);
        }
        x.m.validate();var view=x.visible();
        ok(view.towns.size()==Expanse.LIMIT,"full map");
        var before=survivors();int chunks=x.w.getChunkSource().getLoadedChunksCount();
        x.f.ledger.setDirty(false);
        for(var t:x.m.towns)if(t.id>1)x.f.workers.road(t);
        long start=System.nanoTime();
        for(int i=0;i<20000;i++)x.f.checkMarches();
        long elapsed=System.nanoTime()-start;
        ok(!x.f.ledger.isDirty()&&before.equals(survivors()),"no idle save churn");
        ok(x.watch.active.size()==3&&x.w.getChunkSource().getLoadedChunksCount()==chunks,"no remote loading");
        delegates().get(1).setHealth(11.5f);x.f.checkMarches();
        ok(x.f.ledger.isDirty()&&x.town.migrantHealth[1]==11.5f,"real change recorded");
        x.saveAndReturn();show();
        ok(delegates().get(1).getHealth()==11.5f&&x.m.town(32).migrantHealth[5]==13,"local and remote wounds preserved");
        say("CP4 stress 32 charters, 20000 roster checks "+elapsed/1000000+" ms, no idle writes or extra chunks");
    }
    private void empty()throws Exception{
        start();march();wipe();for(var r:guards())fatal(r);
        x.pass(1);x.saveAndReturn();show();counts(0,0);
        ok(x.town.marchLosses()==63&&x.town.residents==4,"all six visible actors gone");
        arrive();say("CP4 zero survivors still settled four households");
    }
    static void run(Scenario a)throws Exception{
        var q=new MigrationChecks(a);
        q.equivalence();q.mixed();q.exclusions();q.neighbours();q.empty();q.bounds();
    }
    private void load()throws Exception{
        var a=x.a;
        a.join();x.watch=a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
        x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();
        x.hero.moveTo(X-14,Y,Z+6,0,0);a.tableTime(10501);
        x.w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(true,a.server);
        show();
    }
    static void restart(Scenario a,String phase)throws Exception{
        var q=new MigrationChecks(a);var x=q.x;
        Path expected=Path.of(System.getProperty("check.sandbox")).resolve("crew.expected");
        if(phase.equals("departed")){
            q.start();q.march();q.injured();q.wipe();q.lost();
            Files.writeString(expected,q.survivors(),StandardOpenOption.CREATE_NEW);
        }else{
            q.load();
            if(phase.equals("crewRead")){
                q.counts(3,2);q.survivors();
                q.ok(x.m.edition==Expanse.EDITION&&x.town.escortLosses==2,"known guard loss from CP3");
                var t=x.m.town(2);var l=t.loads[0];
                q.ok(l.needsTransfer(2)&&l.owner==1&&l.amount==2&&t.hauls==0,"CP3 pending goods");
                int amount=x.m.realms[2].grain;
                q.ok(x.m.handover(t,l,2)&&x.m.deposit(t,l,2)&&!x.m.deposit(t,l,2)&&
                    x.m.realms[2].grain==amount+2&&t.hauls==1,"CP3 handover completes once");
                say("CP4 previous CP3 load: 3/2, four households, pending cargo credited once");
            }else if(phase.equals("arrived"))q.landed();
            else{
                q.lost();q.ok(Files.readString(expected).equals(q.survivors()),"same clock, survivors and wounds across process");
                if(phase.equals("arrive"))q.arrive();
            }
        }
        x.f.changed();x.w.getDataStorage().save();
        say("CP4 process "+phase+" stage="+x.town.stage+" field="+q.delegates().size()+"/"+q.guards().size()+
            " masks="+x.town.representativeLosses+"/"+x.town.escortLosses+" households="+x.town.residents);
    }
}
