package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** A rotated, furnished Cold Bough. The writer uses the actual 1.2.0 JAR. */
class Capital {
    final FrontierWorld x;
    final Site fort=new Site(1,0,-1692,67,-932,3);
    final Blueprint bp=Blueprint.forSite(fort);
    final Path ids=Path.of(System.getProperty("check.sandbox"),"capital.txt");
    Capital(Scenario a){
        x=new FrontierWorld(a);x.prepare(fort.x(),fort.z(),5);
    }
    void near()throws Exception{
        put(x.watch.chart,"sites",List.of(fort));
        x.hero.moveTo(fort.x()+1.5,fort.y()+1,fort.z()+2.5,0,0);
    }
    void build()throws Exception{
        x.a.reset();x.watch=x.a.watch;near();
        for(int i=-fort.radius();i<=fort.radius();i++)for(int j=-fort.radius();j<=fort.radius();j++){
            var col=bp.column(i,j);
            if(col==null||col.margin!=0)continue;
            for(int k=0;k<col.states.length;k++)
                x.w.setBlock(fort.at(i,col.heights[k],j),bp.palette[col.states[k]],Masonry.FLAGS);
        }
        x.w.setBlock(fort.at(0,-1,0),Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(),Masonry.FLAGS);
        for(int i=0;i<bp.beds.size();i++)x.expect(x.watch.book.house(x.w,fort,bp.beds.get(i),i),"actual house "+i);
        x.expect(people().size()==8,"eight initial residents");
    }
    List<LivingEntity> people(){
        var result=new ArrayList<LivingEntity>();
        for(var e:x.w.getAllEntities())if(e instanceof LivingEntity v&&Scriptorium.profile(v)!=null&&v.isAlive()&&!v.isRemoved()&&
            v.getPersistentData().getInt("DragonholdSite")==fort.key())result.add(v);
        result.sort(Comparator.comparing(LivingEntity::getUUID));
        return result;
    }
    // Legacy sellers have native offers. New citizens keep the stock in
    // the kingdom ledger, so use a discrete personal slot as the save probe.
    static String trades(LivingEntity person,int xp){
        if(person instanceof Villager v){
            if(xp>0){v.setVillagerXp(xp);v.getOffers().get(0).increaseUses();}
            return v.getUUID()+" "+v.getVillagerData().getProfession()+" "+v.getVillagerXp()+" "+v.getOffers().get(0).getUses();
        }
        var h=(Human)person;
        if(xp>0){
            h.setVillagerXp(xp);
            h.getInventory().setItem(6,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD,3));
        }
        return h.getUUID()+" "+h.getVillagerData().getProfession()+" "+h.getVillagerXp()+" "+h.getInventory().getItem(6);
    }
    String trades(LivingEntity v){return trades(v,0);}
    void record()throws Exception{
        var list=people();
        for(int i=0;i<8;i++)trades(list.get(i),12+i);
        Files.write(ids,list.stream().map(this::trades).toList());
    }
    void unchanged()throws Exception{
        for(String line:Files.readAllLines(ids).subList(1,8))
            x.expect(people().stream().anyMatch(v->trades(v).equals(line)),"survivor UUID, profession, XP and goods");
    }
    void await(int n)throws Exception{
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(PersistentEntitySectionManager<?>)field.get(x.w);
            for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++)
                manager.updateChunkStatus(new ChunkPos((fort.x()>>4)+i,(fort.z()>>4)+j),Visibility.TICKING);
            long until=System.nanoTime()+9_000_000_000L;
            x.a.server.managedBlock(()->{manager.tick();return people().size()>=n||System.nanoTime()>=until;});
            x.expect(people().size()==n,"actual saved capital "+people().size()+"/"+n);
        }
    }
    void load(int n,long stamp)throws Exception{
        x.a.join();x.watch=x.a.watch;near();x.a.tableTime(stamp);
        await(n);
        x.dispatch();
        var index=x.watch.book.index;
        var field=ResidentIndex.class.getDeclaredField("pending");field.setAccessible(true);
        var task=(FutureTask<?>)field.get(index);
        if(task!=null){task.get(45,TimeUnit.SECONDS);index.check(x.w,x.watch.book);}
        x.dispatch();
    }
    void killFirst()throws Exception{
        var victim=people().get(0);
        x.kill(victim);victim.discard();
        x.expect(people().size()==7,"one real death");unchanged();
    }
    void pulse(long now)throws Exception{x.a.tableTime(now);x.dispatch();}
    void save(){x.watch.book.setDirty();x.w.getDataStorage().save();}
    static void write(Scenario a,String phase)throws Exception{
        var test=new Capital(a);test.build();test.record();
        var sample=test.people().get(0);
        var n=new CompoundTag();sample.save(n);
        test.x.expect(!sample.getPersistentData().contains("DragonholdHome"),"real 1.2.0 site-only marker");
        say("CP5 legacy writer 8 residents, ForgeData="+n.getCompound("ForgeData").getAllKeys()+" home="+
            n.getCompound("Brain").getCompound("memories").getCompound("minecraft:home"));
        if(phase.equals("empty120"))test.killFirst();
        if(phase.equals("unclear120")){
            sample.getBrain().eraseMemory(MemoryModuleType.HOME);
            sample.getBrain().eraseMemory(MemoryModuleType.JOB_SITE);
        }
        test.save();
    }
    static void prior(Scenario a)throws Exception{
        var test=new Capital(a);test.load(8,23000);
        test.killFirst();long death=test.x.w.getGameTime();
        test.pulse(death+11999);test.pulse(death+12000);test.pulse(death+14000);
        test.x.expect(test.people().size()==7,"old vacancy stuck");test.unchanged();
        say("CP5 control reproduced: upgraded capital still 7/8 after 14000 ticks");
    }
}
