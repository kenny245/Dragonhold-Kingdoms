package realm.kingdoms;

import java.util.*;
import java.nio.file.Files;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.FrontierWorld.*;

/** Same server, real Nether level, saved identities, real Forge death events. */
final class LossAndWork extends Capital {
    LossAndWork(Scenario a){super(a);}
    private LivingEntity away(LivingEntity v)throws Exception{
        var other=x.a.server.getLevel(Level.NETHER);
        other.getChunk(0,0);
        for(var field:net.minecraft.server.level.ServerLevel.class.getDeclaredFields())
            if(field.getType()==net.minecraft.world.level.entity.PersistentEntitySectionManager.class){
                field.setAccessible(true);
                var manager=(net.minecraft.world.level.entity.PersistentEntitySectionManager<?>)field.get(other);
                manager.updateChunkStatus(new ChunkPos(0,0),net.minecraft.world.level.entity.Visibility.TICKING);
                manager.tick();
            }
        var n=new CompoundTag();v.save(n);v.discard();
        var visitor=(LivingEntity)v.getType().create(other);visitor.load(n);visitor.moveTo(3,70,3,0,0);
        x.expect(other.addFreshEntity(visitor)&&other.getEntity(v.getUUID())==visitor,"same resident in Nether");
        return visitor;
    }
    private CompoundTag row(int id){
        var list=x.watch.book.save(new CompoundTag()).getList("Residents",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++)if(list.getCompound(i).getInt("Slot")==id)return list.getCompound(i);
        throw new AssertionError("missing home "+id);
    }
    private void post(LivingEntity v,boolean cancel){
        var ev=new LivingDeathEvent(v,DamageSource.OUT_OF_WORLD);
        MinecraftForge.EVENT_BUS.post(ev);if(cancel)ev.setCanceled(true);
    }
    private void fixed(boolean prior)throws Exception{
        build();record();
        x.a.tableTime(50);var v=away(people().get(0));int slot=ResidentIndex.slot(v);
        pulse(150);x.expect(people().size()==7&&row(slot).getUUID("Resident").equals(v.getUUID()),"no replacement for travel");
        v.setHealth(0);post(v,true);x.pass(1);v.setHealth(12);
        v.setHealth(0);post(v,false);v.setHealth(11);x.pass(1);
        x.expect(row(slot).hasUUID("Resident"),"cancellation and rescue");
        x.a.tableTime(199);x.kill(v);
        var state=row(slot);
        if(prior){
            x.expect(state.hasUUID("Resident")&&!state.contains("Vacant"),"old UUID retained");
            say("Fix1 control CP8 Nether death at 200 retained the original occupant");return;
        }
        x.expect(state.getLong("Vacant")==200&&!state.hasUUID("Resident"),"confirmed vacancy at tick 200");
        post(v,false);x.pass(1);v.discard();
        x.expect(row(slot).getLong("Vacant")==200,"no reset on duplicate");
        pulse(12199);x.expect(people().size()==7,"11999 not due");unchanged();save();
        say("Fix1 true Nether loss recorded once at 200, seven at 12199");
    }
    private void border()throws Exception{
        x.prepare(X,Z,4);x.establish();
        var v=away(x.residents(false).get(0));var unit=x.war();unit.arrival=x.m.turn;
        int n=x.town.residents,order=x.town.order;int slot=ResidentIndex.slot(v);
        x.kill(v);long stamp=x.w.getGameTime();post(v,false);x.pass(1);
        x.expect(x.town.residents==n-1&&x.town.order==order-2&&x.watch.book.occupied(1)==5&&
            unit.civilians==0&&row(slot).getLong("Vacant")==stamp,"one resident, no remote siege casualty");
        v.discard();x.m.standDown("停战");x.saveCensus();
        x.expect(x.watch.book.occupied(1)==5&&x.town.residents==n-1,"one border loss after reload");
        say("Fix1 border death outside overworld counted once, unrelated siege untouched");
    }
    private static void work(boolean prior)throws Exception{
        var geo=OldWorld.geo();
        for(int why:new int[]{PRIVATE,OBSTRUCTED,DRAGON,ALARM}){
            var m=new Expanse();m.turn=13;var t=new Town();
            t.id=1;t.builder=t.occupier=2;t.name="农庄";t.surveyed=true;t.x=992;t.z=800;t.base=64;
            t.residents=6;t.made=2;t.stage=3;t.progress=39;t.cursor=2;t.hold=why;t.frozen=why==PRIVATE;
            m.towns.add(t);
            for(var r:m.realms)r.next=r.nextMission=1000;
            var r=m.realms[2];r.home=40;r.men=13;r.grain=160;r.wood=145;r.stone=145;
            boolean early=prior&&why!=PRIVATE;
            m.advance(geo,k->false,false);
            String stock=r.grain+"/"+r.wood+"/"+r.stone;
            if(!stock.equals(early?"145/112/125":"159/148/149")||t.stage!=(early?4:3))throw new AssertionError("first debit "+why+" "+stock+" "+t.stage);
            for(int i=1;i<28;i++){m.advance(geo,k->false,false);if(i==9){m=BookIO.JSON.fromJson(BookIO.JSON.toJson(m),Expanse.class);m.validate();t=m.town(1);}}
            if(t.stage!=(early?6:3)||t.made!=2||t.age!=28||t.cursor!=2||!early&&t.progress!=39)
                throw new AssertionError("after 28 watches "+why+" "+t.stage);
            say("Fix1 hold="+why+" first="+stock+" paid after 28="+t.stage+" prior="+prior);
        }
    }
    static void run(Scenario a,String phase)throws Exception{
        var q=new LossAndWork(a);
        if(phase.equals("vacancyDue")||phase.equals("vacancyClosed")){
            boolean due=phase.equals("vacancyDue");
            q.load(due?7:8,due?12199:26000);
            if(due){q.x.expect(q.people().size()==7,"still waiting after restart");q.pulse(12200);}
            var dead=Files.readAllLines(q.ids).get(0).split(" ")[0];
            q.unchanged();q.x.expect(q.people().size()==8&&q.people().stream().noneMatch(v->v.getUUID().toString().equals(dead)),"one new resident");
            q.save();say("Fix1 "+phase+" eight households, seven original identities and trades");return;
        }
        if(phase.startsWith("netherBorder")){q.border();return;}
        boolean prior=phase.equals("priorAudit1");
        work(prior);q.fixed(prior);
    }
}
