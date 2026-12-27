package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;
import static realm.kingdoms.ForgeCheck.ok;

final class StandardChecks {
    private static void state(){
        var meter=new BannerSiege.Contest();
        var sim=new Expanse();sim.continent=true;
        sim.diplomacy.pair(1,2).relation=Diplomacy.Relation.HOSTILE;
        sim.diplomacy.pair(1,3).relation=Diplomacy.Relation.HOSTILE;
        int[] sides=new int[8];sides[2]=1;
        ok(BannerSiege.leading(sim,1,sides)<0,"one raider");
        sides[2]=2;sides[1]=2;
        ok(BannerSiege.leading(sim,1,sides)<0,"defender tie");
        sides[2]=3;sides[3]=3;
        ok(BannerSiege.leading(sim,1,sides)<0,"third party cannot pool pressure");
        sides[3]=2;
        ok(BannerSiege.leading(sim,1,sides)==2,"sole majority");
        for(int i=0;i<450;i++)ok(!meter.count(i,1,2),"no early crown");
        ok(meter.lift()==45&&meter.colors()==2,"lower and switch at halfway");
        ok(!meter.count(449,1,2)&&meter.ticks==450,"once per tick");
        ok(!meter.count(453,1,2)&&meter.ticks==1,"no offline credit");
        meter.count(454,1,3);
        ok(meter.ticks==1,"new contender");
        meter.count(455,1,-1);
        ok(meter.ticks==0,"clear on tie or withdrawal");
        for(int tick=456;tick<1355;tick++)ok(!meter.count(tick,1,2),"strict duration");
        ok(meter.count(1355,1,2),"victory at 900");
        var t=new Expanse.Town(1,true);
        t.id=1;t.x=1100;t.z=1300;t.made=t.stage=3;t.surveyed=true;t.name="Gate";t.residents=13;
        t.local.grain=29;t.local.wood=17;t.local.stone=30;
        sim.towns.add(t);
        int key=Justice.FRONTIER+1;
        long funds=Arrays.stream(sim.realms).mapToLong(r->r.treasury).sum();
        int taken=sim.taken;
        var winner=sim.realms[2];int grain=winner.grain,wood=winner.wood,stone=winner.stone;
        ok(!sim.militaryTitle(key,1,0),"unauthorised seizure");
        ok(sim.militaryTitle(key,1,2)&&!sim.militaryTitle(key,1,2),"settle once");
        ok(t.occupier==2&&t.everTaken&&sim.taken==taken+1&&t.local.empty()&&
            winner.grain==grain+29&&winner.wood==wood+17&&winner.stone==stone+30&&t.residents==13&&Arrays.stream(sim.realms).mapToLong(r->r.treasury).sum()==funds,"custody does not mint spoils");
        ok(sim.militaryTitle(key,2,1)&&t.occupier==1,"retake");
        sim.diplomacy.pair(1,2).relation=Diplomacy.Relation.TRUCE;
        ok(!sim.militaryTitle(key,1,2)&&t.occupier==1,"truce resets the contest");
    }
    static void run(ServerLevel w)throws Exception{
        state();
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var field=Watch.class.getDeclaredField("live");field.setAccessible(true);
        Object prior=field.get(null);
        var watch=ctor.newInstance(w);
        var old=watch.chart.sites;
        var court=watch.court;
        var site=new Site(1,1,-170,64,181,0,2,true);
        var p=new FakePlayer(w,new GameProfile(new UUID(150,31),"Witness"));
        var initial=w.getDifficulty();var spawning=w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        boolean earlier=spawning.get();
        try{
            w.getServer().setDifficulty(Difficulty.NORMAL,true);spawning.set(true,w.getServer());
            watch.chart.sites=List.of(new Site(0,0,3000,64,3000,0),new Site(1,0,-1500,64,180,0),site,new Site(2,0,6700,64,180,0));
            var data=new Ledger();data.sim.continent=true;
            var f=watch.frontier=new Frontier(watch,w,data);
            field.set(null,watch);
            court.map.sites.clear();court.map.registerSites();
            f.sim.diplomacy.pair(1,2).relation=Diplomacy.Relation.HOSTILE;
            var pos=f.sieges.at(site.key());
            w.getChunkAt(pos);w.getChunkAt(pos.east(2));
            for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++)
                w.setBlock(pos.offset(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            var anchors=watch.landmarks.anchors(site);
            for(var a:anchors){
                w.getChunkAt(a.at());
                if(w.getBlockState(a.at()).is(a.block()))w.setBlock(a.at(),Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
            }
            ok(!watch.landmarks.inspect(site).valid(),"no structure or beds in the legacy fixture");
            p.moveTo(pos.getX()+5,65,pos.getZ()+4,0,0);w.addNewPlayer(p);
            ok(watch.wildEnabled(),"military exercise");
            for(int i=0;i<2;i++){
                var start=pos.east(i+1);
                ok(watch.spawn(2,1,11000+i,start,start,true),"registered combatants");
            }
            var post=pos.west(2);
            ok(watch.spawn(1,1,site.key()*20,post,post,false),"resident guard");
            long now=90;
            f.sieges.tick(now);
            ok(!f.sim.atStandard(site.key())&&!f.alarms.active(site.key()),"empty old ground has no garrison or standard");
            w.setBlock(pos.below(),Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
            for(var a:anchors.stream().filter(row->row.at().distSqr(pos)>36).limit(4).toList()){
                w.setBlock(a.at(),a.block().defaultBlockState(),Masonry.FLAGS);
            }
            ok(watch.landmarks.inspect(site).valid(),"physical district recognised");
            now+=10;
            p.moveTo(pos.getX()+150.5,65,pos.getZ()+.5,0,0);
            f.sieges.tick(now);
            ok(!f.sim.atStandard(site.key())&&f.alarms.active(site.key()),"a distant witness hears the alarm but cannot lock the verdict");
            for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++)
                w.setBlock(pos.offset(x,7,z),Blocks.GLASS.defaultBlockState(),Masonry.FLAGS);
            p.moveTo(pos.getX()+5,65,pos.getZ()+4,0,0);now+=10;
            f.sieges.tick(now++);
            ok(f.sim.atStandard(site.key()),"in-person occupation started");
            ok(f.alarms.active(site.key()),"alarm when opposing troops approach");
            var box=new AABB(pos).inflate(8);
            var flags=w.getEntitiesOfClass(Display.class,box);
            ok(flags.size()==2&&flags.stream().noneMatch(Entity::shouldBeSaved)&&
                flags.stream().allMatch(e->e.getY()<pos.getY()+2),"compact transient standard under roof");
            int loaded=w.getChunkSource().getLoadedChunksCount();
            for(int i=0;i<203;i++)f.sieges.tick(now++);
            var unit=watch.active.get(11001);
            unit.setPos(pos.getX()+12.5,65,pos.getZ()+.5);
            f.sieges.tick(now++);
            unit.setPos(pos.getX()+2.5,65,pos.getZ()+.5);
            while(now%10!=0)f.sieges.tick(now++);
            for(int i=0;i<899;i++){
                if(i==120)w.setBlock(pos.above(7),Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
                if(i==200){
                    var raised=w.getEntitiesOfClass(Display.class,box);
                    ok(raised.size()==2&&raised.stream().anyMatch(e->e.getY()>pos.getY()+4),"clearance rechecked");
                    raised.forEach(Entity::discard);
                }
                if(i==300)w.setBlock(pos.above(7),Blocks.GLASS.defaultBlockState(),Masonry.FLAGS);
                f.sieges.tick(now++);
                ok(f.sim.atStandard(site.key()),"no offline takeover between displays "+i);
            }
            ok(f.sim.ownerOf(site.key())==1,"no instant capture after interruption");
            f.sieges.tick(now++);
            ok(f.sim.ownerOf(site.key())==2&&court.map.sites.get(site.key()).house()==2&&f.dominion.owns(2,site.x(),site.z()),"political, physical and civil ownership");
            ok(!f.alarms.active(site.key())&&f.sim.taken==1,"all clear and single outcome");
            ok(w.getBlockState(pos.below()).is(Blocks.STONE_BRICKS)&&w.getBlockState(pos).isAir(),"banner does not mutate terrain");
            for(int i=0;i<40;i++)f.sieges.tick(now++);
            ok(!watch.active.containsKey(site.key()*20)&&!f.alarms.active(site.key()),"retired post cannot sound the alarm");
            ok(f.sim.taken==1&&w.getChunkSource().getLoadedChunksCount()==loaded,"no duplicate or ticket");
            ok(watch.spawn(1,1,11002,post,post,true),"new hostile relief");
            while(now%10!=0)f.sieges.tick(now++);
            f.sieges.tick(now);
            ok(f.alarms.active(site.key()),"a real counterattack must still sound the alarm");
            var hit=new net.minecraftforge.event.entity.living.LivingDamageEvent(watch.active.get(11000),
                w.damageSources().mobAttack(watch.active.get(11002)),3);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(hit);
            var combat=WarAlarm.class.getDeclaredField("combat");combat.setAccessible(true);
            ok(((Map<?,?>)combat.get(f.alarms)).containsValue(hit),"held until cancellation is settled");
            f.sieges.idle();f.sieges.idle();
            ok(!f.alarms.active(site.key())&&((Map<?,?>)combat.get(f.alarms)).isEmpty()&&
                f.sim.observedSquares.isEmpty(),"empty server clears combat and display");
            f.alarms.sample(site.key(),2,false,pos,pos,now+2);
            ok(!f.alarms.active(site.key()),"no stale hit on re-entry");
            var seat=f.sieges.at(0);
            w.getChunkAt(seat);
            w.setBlock(seat.below(),Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
            w.setBlock(seat.above(20),Blocks.STONE_BRICKS.defaultBlockState(),Masonry.FLAGS);
            p.moveTo(seat.getX()+.5,seat.getY(),seat.getZ()+2.5,0,0);
            f.sieges.tick(now+10);
            ok(f.sim.atStandard(0)&&f.sieges.at(0).equals(seat),"a high roof cannot move the wilderness objective");
            System.out.println("CHECK real soldiers, low and high roofs, display removal, 899/900, title, map and empty-server cleanup");
        }finally{
            w.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
            watch.active.values().forEach(Entity::discard);
            watch.frontier.sieges.tick(4000);
            watch.chart.sites=old;field.set(null,prior);
            w.getServer().setDifficulty(initial,true);spawning.set(earlier,w.getServer());
        }
    }
}
