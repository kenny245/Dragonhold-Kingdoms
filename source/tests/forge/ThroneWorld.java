package realm.kingdoms;

import java.util.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import static realm.kingdoms.FrontierWorld.put;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Expanse.*;

/** The original eight capital households and one temporary court across real processes. */
class ThroneWorld extends Capital {
    ThroneWorld(Scenario a){super(a);}
    Peerage peers(){return x.m.realms[1].peers;}
    List<Pioneer> court(){
        var result=new ArrayList<Pioneer>();
        for(Entity e:x.w.getAllEntities())if(e instanceof Pioneer p&&p.peer!=0&&p.isAlive()&&!p.isRemoved())result.add(p);
        return result;
    }
    Pioneer person(int id){
        return court().stream().filter(n->n.peer==id).findFirst().orElseThrow(()->new AssertionError("unseated "+id));
    }
    void bind()throws Exception{
        x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);x.m=x.f.sim;
        x.a.c.map.sites.put(3,new Justice.Place(3,1,fort.x(),fort.z(),fort.label()));
        x.a.c.map.radii.put(3,fort.radius()+9);x.a.c.map.discover(fort);
        x.cRefresh();x.f.audience.pulse();
    }
    private void initial()throws Exception{
        build();record();bind();
        var m=x.m;
        var home=Decree.designate(m,0,8);
        x.f.order(x.hero,home);x.f.order(x.hero,home);
        x.expect(x.visible().realms[0].peers.line.heir==8,"owner can name a player heir before founding any border town");
        var t=new Town();t.id=1;t.x=864;t.z=800;t.name="寒谷";t.builder=t.occupier=1;t.stage=6;t.residents=10;
        m.towns.add(t);
        x.expect(Manors.appoint(m,1,t,17),"old estate");t.local.grain=145;m.turn=t.accounts.next;
        t.accounts.step(m,t);x.expect(t.accounts.collecting(),"tribute debited");
        x.expect(Manors.appoint(m,1,t,0),"royal administration");
        t.accounts.supply(m,t,1,20);
        var king=person(peers().ruler);var heir=court().stream().filter(n->n!=king).findFirst().orElseThrow();
        x.expect(Decree.designate(m,1,heir.peer).apply(m,1).isEmpty(),"foreign heir");
        var cancelled=new LivingDeathEvent(king,DamageSource.OUT_OF_WORLD);
        king.setHealth(0);MinecraftForge.EVENT_BUS.post(cancelled);cancelled.setCanceled(true);x.pass(1);king.setHealth(15);
        x.expect(peers().ruler==king.peer,"cancelled death cannot grant a crown");
        x.expect(heir.hurt(DamageSource.OUT_OF_WORLD,200)&&king.hurt(DamageSource.OUT_OF_WORLD,200),"same tick");
        x.pass(1);
        MinecraftForge.EVENT_BUS.post(new LivingDeathEvent(king,DamageSource.OUT_OF_WORLD));x.pass(1);
        x.expect(peers().ruler==0&&peers().line.heir==0&&peers().line.until==23&&peers().line.regent!=0,"interregnum");
        x.expect(m.log.stream().filter(l->l.text.contains("君主")&&l.text.contains("身故")).count()==1,"one confirmed vacancy");
        say("P3 CP6 both died at 20. One regency until 23; tax and aid on the road");
    }
    private void resume(String phase)throws Exception{
        load(8,16000);unchanged();bind();
        var m=x.m;var t=m.town(1);
        boolean fromOld=java.nio.file.Files.exists(ids.resolveSibling("before-dynasties"));
        if(fromOld){
            var book=m.annals[1];
            x.expect(book.legacy,"legacy court must say earlier history is unknown");
            if(!phase.equals("crownReopen"))x.expect(book.reigns.isEmpty(),"no invented king during old regency");
            else x.expect(book.reigns.size()==1&&book.latest().who==peers().ruler&&book.latest().at==23,"first known reign at 23");
            say("GOV-01 migrated old regency, phase="+phase+" prior unknown="+book.legacy+" reigns="+book.reigns.size());
        }
        x.expect(m.realms[0].peers.line.heir==8&&t.occupier==1,"separate player crown, original town");
        if(phase.equals("crownDeputy")){
            x.expect(peers().line.until==23&&m.turn==20&&t.accounts.supplying()&&t.accounts.collecting(),"resume regency");
            m.advance(OldWorld.geo(),k->true,false);
            int old=peers().line.regent;
            x.kill(person(old));
            x.expect(peers().line.until==23&&peers().line.regent!=old&&t.age==1,"regent changed without restarting deadline");
            say("P3 CP6 second loss at 21, deadline 23 unchanged");
        }else{
            if(phase.equals("crownAccession")){
                m.advance(OldWorld.geo(),k->true,false);
                x.expect(peers().ruler==0&&t.accounts.aid.received==20&&t.accounts.tax.received==10,"administration delivers at 22");
                m.advance(OldWorld.geo(),k->true,false);x.f.audience.pulse();
            }
            x.expect(peers().ruler!=0&&peers().line.until==0&&m.turn==23&&t.age==3,"one successor, no lost watch");
            x.expect(person(peers().ruler).role()==Pioneer.KING&&court().stream().filter(p->p.role()==Pioneer.KING).count()==1,"only one body");
            x.expect(m.log.stream().filter(l->l.text.contains("即位")).count()==1,"one accession after reload");
            x.expect(t.accounts.tax.received==10&&t.accounts.aid.received==20&&t.relief==1,"one delivery each");
            say("P3 CP6 "+phase+" sole monarch "+peers().ruler+", tax 10, relief 20, age 3, 8 residents");
        }
    }
    static void run(Scenario a,String phase)throws Exception{
        var v=new ThroneWorld(a);
        if(phase.equals("crownVacancy"))v.initial();else v.resume(phase);
        v.x.f.changed();v.save();
    }
}
