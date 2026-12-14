package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;

/** Validate migration on a static site, including worlds without a frontier ledger. */
final class CapitalChecks extends Capital {
    CapitalChecks(Scenario a){super(a);}
    private void check(int n)throws Exception{
        var all=people();
        x.expect(all.size()==n,"fixed residents "+all.size()+"/"+n+" "+x.watch.book.fixedStatus(fort,x.w.getGameTime()));
        var slots=new HashSet<Integer>();
        for(var v:all){
            int k=ResidentIndex.slot(v);
            x.expect(k>=36&&k<44&&slots.add(k),"one UUID per Cold Bough home, got "+k+" "+x.watch.book.fixedStatus(fort,x.w.getGameTime()));
        }
        unchanged();
    }
    private void replaced()throws Exception{
        check(8);var old=Files.readAllLines(ids);
        x.expect(people().stream().noneMatch(v->trades(v).equals(old.get(0))),"dead identity retired");
        long newIds=people().stream().filter(v->old.stream().noneMatch(s->s.startsWith(v.getUUID().toString()))).count();
        x.expect(newIds==1&&!x.watch.book.unknown(),"one confirmed replacement only");
        x.expect(x.watch.book.fixedStatus(fort,x.w.getGameTime()).isEmpty(),"vacancy closed");
        for(int i=0;i<6;i++)x.dispatch();
        check(8);
    }
    private void duringIndex()throws Exception{
        x.a.join();x.watch=x.a.watch;near();x.a.tableTime(23000);await(8);
        x.dispatch(); // index started but its results have not been applied
        killFirst();
        var index=x.watch.book.index;
        var f=ResidentIndex.class.getDeclaredField("pending");f.setAccessible(true);
        var task=(java.util.concurrent.FutureTask<?>)f.get(index);
        x.expect(task!=null,"reading the legacy entities");
        task.get(45,java.util.concurrent.TimeUnit.SECONDS);
        index.check(x.w,x.watch.book);
        pulse(35000);check(7);pulse(35001);replaced();
        say("CP5 death before index completion superseded old living UUID");
    }
    private void fresh()throws Exception{
        build();record();check(8);
        killFirst();long death=x.w.getGameTime();
        pulse(death+11999);check(7);pulse(death+12000);replaced();
        say("CP5 new capital 11999=7, 12000=8; original seven and their trades intact");
    }
    private void facilities()throws Exception{
        build();record();
        var victim=people().get(0);
        var bed=victim.getBrain().getMemory(MemoryModuleType.HOME).orElseThrow().pos();
        var post=victim.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElseThrow().pos();
        var head=x.w.getBlockState(bed);var station=x.w.getBlockState(post);
        killFirst();long due=x.w.getGameTime()+12000;
        x.w.setBlock(bed,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        pulse(due);check(7);
        x.w.setBlock(bed,head,Masonry.FLAGS);x.w.setBlock(post,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        pulse(due+20);check(7);
        x.w.setBlock(post,station,Masonry.FLAGS);pulse(due+40);replaced();
        say("CP5 failed bed and workstation checks hold exactly one vacancy until repair");
    }
    static void run(Scenario a,String phase)throws Exception{
        var c=new CapitalChecks(a);
        switch(phase){
            case "capitalRace" -> c.duringIndex();
            case "capitalFresh" -> c.fresh();
            case "capitalBeds" -> c.facilities();
            case "capitalRead" -> {
                c.load(8,23000);c.check(8);
                c.killFirst();c.pulse(35000);c.check(7);
                c.x.expect(c.x.watch.book.fixedStatus(c.fort,35000).contains("等候"),"expiry is exclusive");
            }
            case "capitalWait" -> {
                c.load(7,35000);c.check(7);
                c.pulse(35001);c.replaced();
            }
            case "capitalAgain" -> {
                c.load(8,60000);c.replaced();
            }
            case "capitalEmpty" -> {
                c.load(7,23000);c.check(7);c.pulse(34999);c.check(7);c.pulse(35000);c.replaced();
            }
            case "capitalUnclear" -> {
                c.load(8,23000);
                c.pulse(60000);
                c.x.expect(c.people().size()==8&&c.x.watch.book.unknown()&&
                    c.x.watch.book.fixedStatus(c.fort,60000).contains("身份"),"uncertain resident reserved");
                c.x.expect(c.x.a.hero.messages.stream().anyMatch(s->s.contains("身份")&&s.contains("保留")),"player sees unresolved identity");
                c.unchanged();
            }
            default -> throw new IllegalArgumentException(phase);
        }
        c.save();
        say("CP5 process "+phase+" residents="+c.people().size()+" time="+c.x.w.getGameTime());
    }
}
