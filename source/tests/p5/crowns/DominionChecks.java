package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import static realm.kingdoms.ForgeCheck.ok;

final class DominionChecks {
    private static Expanse.Town town(int id,int h,int x,int z){
        var t=new Expanse.Town(h,true);
        t.x=x;t.z=z;t.id=id;t.made=t.stage=1;t.surveyed=true;
        return t;
    }
    static void run(ServerLevel w)throws Exception{
        var s=List.of(new Site(0,0,-11,65,17,0),new Site(1,0,5307,68,-800,2),
            new Site(1,1,5950,68,-240,2),new Site(2,0,-5814,81,-403,1));
        var m=new Expanse();
        var empty=new Dominion(m,s);
        ok(empty.owner(0,0)==-1,"non-continental legacy world");
        m.continent=true;
        var d=new Dominion(m,s);
        ok(d.claims(0,1989,17)&&!d.claims(0,1989,18)&&d.claims(0,1189,-1583)&&
           !d.claims(0,Integer.MAX_VALUE,-1),"round 2,000 claim");
        int area=0;
        for(int z=-484;z<=518;z++)for(int x=-512;x<=490;x++){
            boolean core=d.owns(0,x,z);
            if(core)area++;
            if(core!=(x>=-511&&x<489&&z>=-483&&z<517))throw new AssertionError("edge "+x+" "+z);
        }
        ok(area==1_000_000&&d.covers(0,-511,-483,488,516)&&!d.covers(0,-511,-483,489,516),"exact 1000 square");
        ok(d.covers(-1,-9300,-120,-8900,575)&&d.permitted(0,-550,-500,550,550)&&
            !d.permitted(1,-550,-500,550,550),"ownership includes seams and holes");
        var t=town(1,0,563,7);
        m.towns.add(t);d.update(t);
        ok(d.owns(0,658,7)&&d.owner(659,7)<0&&d.covers(0,405,-30,600,42),"joined grant");
        var foreign=town(2,1,-399,42);
        m.towns.add(foreign);d.update(foreign);
        ok(d.owns(0,-399,42),"no free grant outside border");
        foreign.builder=2;d.update(foreign);
        ok(d.owns(1,-399,42)&&!d.covers(0,-511,-483,488,516),"enclave beats corners");
        foreign.occupier=-1;d.update(foreign);
        ok(d.owns(0,-399,42),"restored previous underlying area");
        t.occupier=1;d.update(t);
        ok(d.owns(1,484,2)&&!d.owns(0,484,2),"occupation transfer");
        t.z=-154;d.update(t);
        ok(d.owns(0,484,2)&&d.owner(578,3)<0&&d.owns(1,610,-150),"relocation");
        var dry=town(3,0,918,918);dry.pinned=true;dry.made=0;m.towns.add(dry);d.update(dry);
        ok(d.owner(918,918)==-1,"a pin does not authorize itself");
        ok(m.transfer(4,1,0)&&!m.transfer(4,1,0),"fixed site transfer only once");d.refresh();
        ok(d.owns(0,5950,-240)&&d.claims(1,5950,-240)&&!d.claims(0,5950,-240),"claim and control are separate");
        var display=Dominion.areas(m,s);
        for(int x=-998;x<6400;x+=7)for(int z=-1350;z<=1100;z+=17)
            if(d.owner(x,z)!=Dominion.ownerAt(display,x,z))throw new AssertionError("server/map disagreement "+x+" "+z);
        var ledger=new Ledger();
        ledger.sim.transfer(4,1,2);
        var stored=Ledger.read(ledger.save(new CompoundTag()));
        ok(stored.sim.ownerOf(4)==2,"territorial title survived NBT");
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var saved=Watch.class.getDeclaredField("live");saved.setAccessible(true);
        Object before=saved.get(null);
        try{
            var watch=ctor.newInstance(w);
            if(watch.frontier==null)watch.frontier=new Frontier(watch,w);
            var idx=Frontier.class.getDeclaredField("dominion");idx.setAccessible(true);idx.set(watch.frontier,d);
            saved.set(null,watch);
            BlockPos pos=new BlockPos(0,68,0);
            for(var kind:MobSpawnType.values()){
                var ev=new MobSpawnEvent.SpawnPlacementCheck(EntityType.ZOMBIE,w,kind,pos,w.random,true);
                MinecraftForge.EVENT_BUS.post(ev);
                ok((ev.getResult()==Event.Result.DENY)==(kind==MobSpawnType.NATURAL),"spawn allowlist "+kind);
            }
            var outside=new MobSpawnEvent.SpawnPlacementCheck(EntityType.ZOMBIE,w,MobSpawnType.NATURAL,
                new BlockPos(1455,68,0),w.random,true);
            MinecraftForge.EVENT_BUS.post(outside);
            ok(outside.getResult()!=Event.Result.DENY,"claimed but uncontrolled");
            for(Mob mob:List.of(EntityType.ZOMBIE.create(w),EntityType.COW.create(w))){
                var event=new MobSpawnEvent.FinalizeSpawn(mob,w,.5,68,.5,w.getCurrentDifficultyAt(pos),MobSpawnType.NATURAL,null,null,null);
                MinecraftForge.EVENT_BUS.post(event);
                ok(event.isSpawnCancelled()==(mob.getType()==EntityType.ZOMBIE),"only natural hostiles");
            }
        }finally{saved.set(null,before);}
        System.out.println("CHECK dominance: 1,000,000 cells, negative seams, holes, recapture, transfer, NBT, actual Forge spawn events");
    }
}
