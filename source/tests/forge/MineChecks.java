package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;

/** One controller plus Minecraft's real navigation and collision physics.
 * The stand is under an unbroken roof. No target teleportation is permitted. */
final class MineChecks {
    static void run(Scenario s)throws Exception{
        s.reset();
        var x=new FrontierWorld(s);x.prepare(-160,-27,4);
        var w=s.w;w.setDayTime(1000);w.updateSkyBrightness();
        var f=new Frontier(s.watch,w);FrontierWorld.put(s.watch,"frontier",f);
        s.c.map.sites.put(0,new Justice.Place(0,0,-160,-27,"矿道"));
        var store=f.sim.realms[0];int initial=store.stone;
        var depot=new BlockPos(-169,13,-29);
        var face=new BlockPos(-178,14,-27);
        for(int u=-180;u<=-140;u++)for(int z=-30;z<=-24;z++)for(int y=12;y<=18;y++){
            var block=u< -178||u> -142?Blocks.STONE:
                y<13||y>=16||z==-30||z==-24||u==-178||u==-142?Blocks.STONE_BRICKS:Blocks.AIR;
            w.setBlock(new BlockPos(u,y,z),block.defaultBlockState(),2);
        }
        w.setBlock(new BlockPos(-176,16,-27),Blocks.SHROOMLIGHT.defaultBlockState(),2);
        s.ok(Provision.register(w,0,depot),"shaft store");
        var miner=new Villager(EntityType.VILLAGER,w){
            @Override protected void customServerAiStep(){} // same single-controller boundary as a managed human
        };
        miner.setVillagerData(miner.getVillagerData().setProfession(VillagerProfession.MASON));
        miner.moveTo(-171.5,13,-26.5,0,0);w.addFreshEntity(miner);s.made.add(miner);
        s.hero.moveTo(-166.5,13,-26.5,0,0);
        var production=f.ledger.harvest;
        production.fields.add(0,face,Warehouse.ROCK);production.fields.survey(f,32);
        int cut=0,stamp=0;
        for(int i=1;i<=450;i++){
            s.tableTime(w.getGameTime()+1);
            if(i%15==1){production.fields.survey(f,32);production.work(f,miner,0);}
            w.tickNonPassenger(miner);
            if(i<=61&&i%15==1){
                var nav=miner.getNavigation();
                var walk=new BlockPos(-177,13,-27);
                int range=(int)miner.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE)+8;
                var path=nav.getPath();
                say("mine t="+i+" xyz="+miner.position()+" ground="+miner.isOnGround()+" path="+path+
                    " target="+(path==null?"-":path.getTarget())+" ready="+Watch.loaded(w,miner.blockPosition(),range)+
                    " range="+range+" standing="+Watch.clear(w,walk)+" safe="+Granary.visible(w,miner,
                        net.minecraft.world.phys.Vec3.atBottomCenterOf(walk).add(0,miner.getEyeHeight(),0),face)+
                    " speed="+miner.getSpeed()+" assignment="+Provision.status(miner));
            }
            s.ok(miner.getY()<15,"must stay inside the mine");
            if(cut==0&&!production.quarried.isEmpty())cut=i;
            if(store.stone>initial){stamp=i;break;}
        }
        s.ok(cut>0&&stamp>cut&&store.stone==initial+1,"mine shipment, cut="+cut+" delivery="+stamp+
            " pos="+miner.position()+" state="+Provision.status(miner)+" path="+miner.getNavigation().getPath());
        s.ok(w.getBlockState(face).is(Blocks.STONE_BRICKS),"lining not destroyed");
        s.ok(Granary.at(f,depot).count(Warehouse.ROCK)==initial+1,"actual stack changed");
        say("P5 mine actual underground movement: cut="+cut+" signed="+stamp+" stock="+store.stone);
        for(int z=-29;z<=-25;z++)for(int y=13;y<=15;y++)
            w.setBlock(new BlockPos(-174,y,z),Blocks.STONE_BRICKS.defaultBlockState(),2);
        int locked=store.stone;
        for(int i=1;i<=300;i++){
            s.tableTime(w.getGameTime()+1);
            if(i%15==1){production.fields.survey(f,32);production.work(f,miner,0);}
            w.tickNonPassenger(miner);
        }
        s.ok(store.stone==locked,"blocked route did not earn stone");
        for(int y=13;y<=15;y++)w.removeBlock(new BlockPos(-174,y,-27),false);
        for(int i=1;i<=500&&store.stone==locked;i++){
            s.tableTime(w.getGameTime()+1);
            if(i%15==1){production.fields.survey(f,32);production.work(f,miner,0);}
            w.tickNonPassenger(miner);
        }
        s.ok(store.stone==locked+1,"resumption after opening passage");
        say("P5 mine blocked, reopened, signed once PASS "+s.checks);
    }
}
