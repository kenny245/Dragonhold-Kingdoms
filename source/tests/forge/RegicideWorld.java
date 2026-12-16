package realm.kingdoms;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import static realm.kingdoms.Justice.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Expanse.*;

final class RegicideWorld extends ThroneWorld {
    private long directRoute;
    RegicideWorld(Scenario a){super(a);}

    // The raised test floor controls lines of sight separately from the
    // valid houses and guard posts below. No witness is inserted in the law.
    private void trial(int mode)throws Exception{
        for(var e:x.w.getAllEntities())if(e instanceof Pioneer||e instanceof Retainer)x.a.made.add(e);
        x.a.reset();x.watch=x.a.watch;near();
        Ledger.get(x.w).sim=new Expanse();bind();
        var m=x.m;var p=x.hero;var id=p.getUUID();
        var t=new Town();t.id=1;t.name="雪谷";t.x=864;t.z=800;t.stage=6;t.occupier=t.builder=1;t.residents=12;
        m.towns.add(t);x.cRefresh();
        x.expect(Manors.appoint(m,1,t,17),"foreign fief");
        x.expect(Decree.designate(m,1,41).apply(m,1).isEmpty(),"named heir");
        var king=person(peers().ruler);var point=fort.at(0,46,0);
        king.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);
        p.moveTo(king.getX()-2,king.getY(),king.getZ(),0,0);
        LivingEntity witness=null;
        if(mode==1)witness=x.a.guard(1,0,60,0,0);
        else if(mode==4||mode==5)witness=person(mode==4?25:41);
        else if(mode>=2){
            witness=x.a.add(EntityType.VILLAGER,0,0);
            witness.getPersistentData().putInt("DragonholdSite",3);
        }
        if(witness!=null)witness.moveTo(king.getX()+1,king.getY(),king.getZ()+1,0,0);
        x.a.act(king,200);
        x.expect(peers().ruler==41&&t.occupier==1&&t.lord==17&&t.residents==12&&m.taken==0,"succession independent of evidence");
        x.expect(m.log.stream().filter(l->l.text.contains("即位")).count()==1,"one accession");
        var law=x.a.law;var now=x.a.c.time();
        if(mode==0){
            x.a.after(2000);
            x.expect(law.peek(id,1)==null&&law.waiting(id,1)==0&&m.log.stream().noneMatch(l->l.text.contains("弑君")),"unidentified");
            say("P3 CP7 no witnesses, successor 41, no attribution");return;
        }
        if(mode>=2){
            x.expect(law.waiting(id,1)==1&&law.grade(id,1,3,now)==CLEAR&&law.knownCourier(witness.getUUID()),"courier alone");
            if(mode==4)x.expect(peers().find(25).recall().contains("目击")&&peers().find(17).recall().contains("悼念"),
                "only a direct witness knows the cause before the report");
            if(mode==5)x.expect(peers().find(41).memories.stream().anyMatch(n->
                n.deed==Peerage.Deed.WITNESS&&n.office==Peerage.Office.CANDIDATE&&n.source==Peerage.Source.PERSONAL),
                "new sovereign witnessed the attack as a candidate");
            long due=law.firstReport(id,1);
            if(mode==3){
                x.kill(witness);x.a.after(4000);
                x.expect(law.waiting(id,1)==0&&law.peek(id,1)==null,"dead witness carries nothing");
                say("P3 CP7 sole witness died en route, no charge");return;
            }
            var book=CourtBook.load(x.a.c.book.save(new CompoundTag()));
            x.w.getDataStorage().set(CourtBook.KEY,book);x.saveAndReturn();
            // The generic arena restores a (0,0) courthouse. Keep the actual
            // capital coordinates identical in both letter-timing controls.
            bind();m=x.m;law=x.a.law;
            x.a.tableTime(due-1);x.a.c.step();
            x.expect(law.peek(id,1)==null&&law.firstReport(id,1)==due,"before arrival after reload");
            x.a.tableTime(due+Math.floorMod(-due,5));x.a.c.step();now=x.a.c.time();
        }
        x.expect(law.grade(id,1,3,now)==WANTED&&law.peek(id,1).cause.contains("弑君"),"charge even after king replaced");
        var ruler=peers().find(17);long deadline=law.nextNews(id,1,FRONTIER+1);
        if(mode==1)directRoute=deadline-now;
        x.expect(deadline>now&&deadline<Long.MAX_VALUE&&deadline-now==directRoute&&
            law.grade(id,1,FRONTIER+1,now)==CLEAR&&ruler.recall().contains("悼念"),"unaware fief, same route and voice count");
        x.a.tableTime(deadline+Math.floorMod(-deadline,5));x.a.c.step();
        x.expect(law.grade(id,1,FRONTIER+1,x.a.c.time())==WANTED&&ruler.recall().contains("伸冤")&&
            law.peek(id,1).debt==1&&law.peek(id,5)==null&&peers().ruler==41&&m.taken==0,"one sentence, one realm");
        x.expect(m.log.stream().filter(l->l.text.contains("弑君")).count()==1&&
            !new String(Chronicle.view(m),java.nio.charset.StandardCharsets.UTF_8).contains(id.toString()),"no culprit id on atlas");
        say("P3 CP7 "+(mode==1?"direct":mode==4?"peer witness":mode==5?"heir witness":"courier and saved testimony")+" identified at "+now+", frontier letter at "+deadline+", debt 1");
    }
    void cases()throws Exception{
        build();
        var floor=fort.at(0,45,0);
        for(int i=-6;i<=6;i++)for(int j=-6;j<=6;j++){
            x.w.setBlock(floor.offset(i,0,j),Blocks.STONE.defaultBlockState(),2);
            for(int y=1;y<=3;y++)x.w.setBlock(floor.offset(i,y,j),Blocks.AIR.defaultBlockState(),2);
        }
        for(int i=0;i<6;i++)trial(i);
    }
    static void player(Scenario a)throws Exception{
        var x=new FrontierWorld(a);x.prepare(FrontierWorld.X,FrontierWorld.Z,4);x.base();
        var t=x.town;t.builder=t.occupier=0;t.made=t.stage=4;t.base=63;
        var p=a.hero;var id=p.getUUID();
        x.f.order(p,Decree.designate(x.m,0,8));
        x.f.order(p,Decree.request(x.m,t,Decree.Action.APPOINT,8,0));
        x.f.order(p,Decree.request(x.m,t,Decree.Action.AID,1,20));
        var testimony=new Testimony(id,Scenario.capital,0,0,"居民",a.c.time()).add(true,true,false,true);
        testimony.tell(new UUID(1,2),true);a.law.report(testimony,Scenario.capital,true,a.c.map.sites.values(),a.c);
        String history=BookIO.JSON.toJson(x.m);
        x.expect(t.lord==8&&t.accounts.supplying()&&x.m.realms[0].grain==30,"live obligation");
        p.hurt(DamageSource.OUT_OF_WORLD,200);a.after(1);
        x.expect(!p.isAlive()&&!x.f.allowed(p)&&id.equals(a.c.book.ruler),"dead owner not deposed");
        a.w.removePlayerImmediately(p,Entity.RemovalReason.KILLED);
        var respawn=a.new Traveller();respawn.restoreFrom(p,false);a.w.addRespawnedPlayer(respawn);
        a.c.recognize(respawn);a.after(1);
        x.expect(x.f.allowed(respawn)&&id.equals(a.c.book.ruler)&&a.law.peek(id,1).debt==1,"same crown, same crime");
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(respawn));
        a.w.removePlayerImmediately(respawn,Entity.RemovalReason.DISCARDED);
        var saved=CourtBook.load(a.c.book.save(new CompoundTag()));
        var back=Ledger.read(x.f.ledger.save(new CompoundTag())).sim;
        x.expect(id.equals(saved.ruler)&&saved.law.peek(id,1).debt==1&&history.equals(BookIO.JSON.toJson(back)),"no refund or succession");
        var rejoin=a.new Traveller();a.w.addNewPlayer(rejoin);a.c.recognize(rejoin);
        x.expect(x.f.allowed(rejoin)&&back.realms[0].peers.line.heir==8&&back.town(1).lord==8,"rejoined with original authority");
        say("P3 CP7 synthetic owner death, respawn, logout, stored records and return: one heir, debt 1, grain 30, aid in transit");
    }
}
