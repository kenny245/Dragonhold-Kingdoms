package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import static realm.kingdoms.ForgeCheck.say;

/** Exercise the actual household limits and the first leg toward an unseen bed. */
final class HouseholdChecks {
    private static final int SITE=4;
    private static Human adult(Scenario s,int slot,int x,int z){
        var h=s.add(Kingdoms.HUMAN.get(),x,z);
        h.getPersistentData().putInt("DragonholdSite",SITE);
        h.getPersistentData().putInt("DragonholdHome",SITE*ResidentIndex.STRIDE+slot);
        s.watch.book.adopt(h);
        s.ok(Life.managed(h)&&!h.isBaby(),"registered adult "+slot);
        h.getInventory().addItem(new ItemStack(Items.BREAD,2));
        return h;
    }
    private static void remember(Scenario s,Human h,BlockPos bed){
        h.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(s.w.dimension(),bed));
    }
    private static BlockPos house(Scenario s,Human resident){
        var at=resident.blockPosition().south(3);
        var bed=Blocks.BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH);
        s.w.setBlock(at.south(),bed.setValue(BedBlock.PART,BedPart.FOOT),2);
        s.w.setBlock(at,bed.setValue(BedBlock.PART,BedPart.HEAD),2);
        remember(s,resident,at);
        return at;
    }
    private static Human born(Scenario s,Human a,Human b){
        s.ok(Households.birth(s.watch,a,b),"eligible family shares its own room");
        s.ok(a.getInventory().countItem(Items.BREAD)==0&&b.getInventory().countItem(Items.BREAD)==0,
            "only a successful birth spends four loaves");
        var record=s.watch.book.people.at(SITE).stream().filter(p->a.getUUID().equals(p.first)&&
            b.getUUID().equals(p.second)&&p.adult>s.w.getGameTime()).findFirst().orElseThrow();
        var child=(Human)s.w.getEntity(record.id);
        s.ok(child!=null&&child.isBaby()&&record.current(child.ticket),"one living infant");
        s.made.add(child);
        return child;
    }
    static void run(Scenario s)throws Exception{
        s.reset();
        var a=adult(s,0,8,6);var b=adult(s,1,9,6);
        var c=adult(s,2,15,6);var d=adult(s,3,16,6);
        var e=adult(s,4,22,6);var f=adult(s,5,23,6);
        var firstRoom=house(s,a);var secondRoom=house(s,c);
        var first=born(s,a,b);
        s.ok(!Households.birth(s.watch,c,d),"six adults allow one minor");
        long adultAt=first.person.adult;
        first.discard(); // streaming is not death
        s.tableTime(adultAt-1);
        s.ok(!Households.birth(s.watch,c,d)&&first.person.living(),"unloaded infant still counts before birthday");
        s.tableTime(adultAt);
        var next=born(s,c,d);
        s.ok(first.person.home==firstRoom.asLong()&&next.person.home==secondRoom.asLong(),
            "grown child in first home does not occupy the second nursery");
        var g=adult(s,6,29,6);var h=adult(s,7,30,6);
        var j=adult(s,8,36,6);var k=adult(s,9,37,6);
        remember(s,e,secondRoom);
        s.ok(!Households.birth(s.watch,e,f)&&e.getInventory().countItem(Items.BREAD)==2,
            "one infant per bed despite another village opening");
        house(s,e);born(s,e,f);
        remember(s,g,secondRoom);
        next.setAge(0); // a present person's real age takes priority
        var second=born(s,g,h);
        second.setAge(0);
        remember(s,j,secondRoom);
        s.ok(!Households.birth(s.watch,j,k),"two grown dependants exhaust only their original room");
        house(s,j);born(s,j,k);
        say("P5 household: six adults, unloaded age boundary, one infant per bed, grown dependants, other homes PASS");

        var walker=adult(s,10,1,-6);
        walker.getInventory().clearContent();
        walker.setOnGround(true);
        var far=walker.blockPosition().east(1536);
        remember(s,walker,far);
        s.ok(!Watch.loaded(s.w,far,1),"home starts unloaded");
        s.w.setDayTime(16000);s.w.updateSkyBrightness();
        walker.day.next=0;
        walker.day.step(s.watch,walker,s.w.getGameTime());
        var leg=walker.getNavigation().getTargetPos();
        s.ok(walker.day.action==Temper.Act.SLEEP&&!walker.isSleeping()&&leg!=null&&leg.getX()>walker.getBlockX()&&
            leg.distSqr(walker.blockPosition())<25*25&&!Watch.loaded(s.w,far,1),
            "local first leg toward unloaded home without loading it "+leg);
        s.w.setDayTime(6000);s.w.updateSkyBrightness();
        say("P5 household: local path toward unloaded home "+leg+" without premature sleep PASS");
    }
}
