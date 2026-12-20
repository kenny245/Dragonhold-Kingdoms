package realm.kingdoms;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

final class LivingChecks {
    static void run(Scenario s)throws Exception{
        s.reset();
        var r=s.guard(1,1,21,1,0);
        var person=s.add(EntityType.VILLAGER,0,2);
        var farm=s.add(EntityType.COW,1,1);
        var wolf=s.add(EntityType.WOLF,1,2);
        s.ok(!r.opponent(person)&&!r.opponent(s.hero)&&!r.opponent(farm)&&!r.opponent(wolf),"peaceful crowd");
        var creeper=s.add(EntityType.CREEPER,9,-3);
        var archer=s.guard(1,Human.RANGER,22,1,-3);
        s.ok(!r.opponent(creeper)&&archer.opponent(creeper),"keep melee away from a live fuse");
        float hp=creeper.getHealth();
        for(int i=0;i<120&&creeper.getHealth()==hp;i++){
            s.after(1);s.w.tickNonPassenger(archer);
            for(var arrow:s.w.getEntitiesOfClass(Human.WatchArrow.class,archer.getBoundingBox().inflate(20)))
                s.w.tickNonPassenger(arrow);
        }
        s.ok(creeper.getHealth()<hp&&archer.arrows<32,"bowman really hit the unprovoked creeper");
        creeper.discard();archer.discard();s.watch.active.remove(22);
        var witch=s.add(EntityType.WITCH,9,0);
        hp=witch.getHealth();
        for(int i=0;i<120&&witch.getHealth()==hp;i++){s.after(1);s.w.tickNonPassenger(r);}
        s.ok(witch.getHealth()<hp,"unprovoked guard closed and struck a witch");
        witch.discard();
        r.setTarget(null);
        person.hurt(DamageSource.mobAttack(wolf),2);s.after(1);
        s.ok(r.opponent(wolf),"animal hurt a civilian");
        for(int i=0;i<16&&r.getTarget()==null;i++){s.after(1);s.w.tickNonPassenger(r);}
        s.ok(r.getTarget()==wolf,"attacker acquired even after releasing the victim");
        s.after(605);
        s.ok(!r.opponent(wolf),"expired danger");
        r.hurt(DamageSource.mobAttack(wolf),4);s.after(1);
        s.ok(r.opponent(wolf),"animal hurt a guard");
        say("Living watch: actual first strike on creeper, witch, civilian rescue, expiry, retaliation, bystanders PASS");
        s.reset();
        var a=s.add(Kingdoms.HUMAN.get(),2,0);
        var b=s.add(Kingdoms.HUMAN.get(),2,1);
        var mason=s.add(Kingdoms.HUMAN.get(),2,-1);
        mason.setVillagerData(mason.getVillagerData().setProfession(VillagerProfession.MASON));
        int slot=36;
        for(var v:java.util.List.of(a,b,mason)){
            v.getPersistentData().putInt("DragonholdSite",3);
            v.getPersistentData().putInt("DragonholdHome",slot++);
            s.watch.book.adopt(v);
        }
        var unit=s.guard(1,1,25,5,1);
        var scout=s.scout(6,2,1);
        s.ok(a.getType()==unit.getType()&&scout.getType()==a.getType()&&
            a.resident()&&unit.guard()&&scout.crew()&&!Human.guard(a),"single entity, distinct capabilities");
        s.ok(Life.managed(a)&&Life.managed(unit)&&Life.managed(scout)&&!Life.managed(person),"confirmed owners only");
        unit.setHealth(11);unit.getInventory().addItem(new ItemStack(Items.APPLE,2));
        var old=unit.getUUID();long lease=unit.ticket;
        unit.discard();s.watch.active.remove(25);
        var back=s.guard(1,1,25,5,1);
        s.ok(Life.managed(back)&&back.getUUID().equals(old)&&back.getHealth()==11&&
            back.getInventory().countItem(Items.APPLE)==2&&back.ticket>lease&&!back.person.current(lease),
            "post remembers health, possessions and authority");
        var loaded=Census.read(s.watch.book.save(new net.minecraft.nbt.CompoundTag()));
        s.ok(loaded.people.get(old).health==11&&loaded.people.at(3).size()==1,"rebuild census");
        say("HUM: resident, guard, scout share one type. Post restored wound, UUID and possessions PASS");
        var p=s.hero;var shop=Commerce.market(s.w);
        s.ok(Counters.personal(s.c,mason).services()==Goods.MASON,"mason goods");
        s.ok(Counters.personal(s.c,a).services()==Goods.FARMER,"farmer goods");
        p.getInventory().items.set(1,new ItemStack(Items.CARROT,16));
        var first=shop.openResident(p,a.blockPosition(),Counters.personal(s.c,a));
        s.ok(first.status()==OK,"face to face");
        var v=first.view();
        int index=-1;
        for(int i=0;i<v.rows().size();i++)if(v.rows().get(i).id().equals("sell_carrot"))index=i;
        s.ok(index>=0,"carrot bid");
        int previous=v.rows().get(index).left();
        s.pos(34,0);a.moveTo(35.5,Scenario.Y,.5,0,0);
        var request=new TradeView.Request(v.session(),v.token(),index,1);
        var sale=shop.act(p,request,Counters.personal(s.c,a));
        s.ok(sale.status()==SOLD&&sale.view().rows().get(index).left()==previous-1&&
             p.getInventory().countItem(Items.CARROT)==8,"real sale outside territory");
        s.ok(shop.act(p,request,Counters.personal(s.c,a)).status()==EXPIRED&&
             p.getInventory().countItem(Items.CARROT)==8,"one settlement");
        s.pos(0,0);
        var other=shop.openResident(p,b.blockPosition(),Counters.personal(s.c,b));
        s.ok(other.status()==OK&&other.view().rows().get(index).left()==previous,"independent bids");
        say("Living market: independent farmers, mason, missing workstation, actual sale outside, token replay PASS");
        shop.close(p.getUUID());
        var id=a.getUUID();
        a.setHealth(15);
        s.ok(Life.enlist(a,300)&&a.guard()&&a.resident()&&Counters.personal(s.c,a)==null,"temporary guard takes leave of stall");
        s.ok(!Life.assign(a,a.blockPosition(),90),"no double duty");
        s.ok(Life.enlist(a,0)&&!a.guard()&&id.equals(a.getUUID())&&a.getHealth()==15,"same wounded merchant returns");
        s.ok(Counters.personal(s.c,a).services()==Goods.FARMER,"old trade restored");
        a.day.visitor=null;
        a.person.body.energy=300;a.person.body.wants();
        a.getInventory().addItem(new ItemStack(Items.BREAD,1));
        s.w.setDayTime(10600);
        var from=a.position();double far=0;
        for(int i=0;i<450;i++){
            s.after(1);s.w.tickNonPassenger(a);
            far=Math.max(far,a.position().distanceTo(from));
        }
        s.ok(a.getInventory().countItem(Items.BREAD)==0&&a.person.body.energy>540,"physical meal consumed once");
        s.ok(far>=3,"citizen walked into the street "+far);
        say("Living routine: enlist -> return -> eat -> walk "+far+" blocks, E="+a.person.body.energy);
        a.invulnerableTime=0;float hpBefore=a.getHealth();
        a.hurt(DamageSource.GENERIC,3);s.after(1);
        s.ok(a.getHealth()<hpBefore&&Life.pain(a)>0,"pain tracks real damage");
        var c=s.c;var watch=s.watch;
        s.ok(Life.managed(b)&&Life.managed(mason),"two actual residents");
        var home=new net.minecraft.core.BlockPos(3,Scenario.Y,1);
        var head=net.minecraft.world.level.block.Blocks.BLUE_BED.defaultBlockState().setValue(
            net.minecraft.world.level.block.BedBlock.PART,net.minecraft.world.level.block.state.properties.BedPart.HEAD);
        b.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME,
                net.minecraft.core.GlobalPos.of(s.w.dimension(),home));
        b.getInventory().addItem(new ItemStack(Items.BREAD,2));
        s.ok(!Households.birth(watch,b,mason),"no home, no birth");
        s.w.setBlock(home.south(),head.setValue(net.minecraft.world.level.block.BedBlock.PART,
            net.minecraft.world.level.block.state.properties.BedPart.FOOT),2);
        s.w.setBlock(home,head,2);
        s.ok(!Households.birth(watch,b,mason),"no provisions, no birth");
        mason.getInventory().addItem(new ItemStack(Items.BREAD,2));
        s.ok(Households.birth(watch,b,mason),"two fed adults with housing");
        s.ok(!Households.birth(watch,b,mason)&&mason.getInventory().isEmpty()&&b.getInventory().isEmpty(),"one birth and one charge");
        var child=watch.book.people.at(3).stream().filter(e->e.first!=null).findFirst().orElseThrow();
        var baby=(Human)s.w.getEntity(child.id);
        s.ok(baby.isBaby()&&child.related(mason.person)&&Counters.personal(c,baby)==null&&!Life.enlist(baby,600),
            "child follows family, does not enlist or trade");
        s.ok(b.person.partner.equals(mason.getUUID())&&mason.person.partner.equals(b.getUUID()),"confirmed parents form one household");
        s.ok(Households.family(watch,baby,true).contains(mason.person.name),"public family comes from the actual household");
        var student=baby.person;
        baby.moveTo(2.5,Scenario.Y,.5,0,0);
        var beforeLesson=student.skill;
        var bench=mason.blockPosition().north();
        s.w.setBlock(bench,net.minecraft.world.level.block.Blocks.STONECUTTER.defaultBlockState(),3);
        mason.person.station=bench.asLong();
        mason.day.action=Temper.Act.WALK;
        long classTime=s.w.getGameTime();
        Households.visit(watch,baby,classTime,true,false);
        s.ok(student.skill==beforeLesson,"a profession alone cannot teach");
        mason.day.action=Temper.Act.WORK;baby.day.familyAfter=0;
        Households.visit(watch,baby,classTime,true,false);baby.day.familyAfter=0;
        Households.visit(watch,baby,classTime,true,false);
        s.ok(student.lessons==1&&student.skill==3&&mason.getUUID().equals(student.teacher)&&
            baby.getVillagerData().getProfession()==VillagerProfession.MASON&&Counters.personal(c,baby)==null,
            "one visible lesson, no shop or double learning");
        mason.day.action=Temper.Act.WALK;
        var original=baby.getUUID();baby.setAge(-1);
        s.after(1);s.w.tickNonPassenger(baby);
        s.ok(original.equals(baby.getUUID())&&!baby.isBaby()&&Counters.personal(c,baby)!=null,"adult apprentice keeps own identity");
        say("Families: no room/no provisions/paid birth/kinship/no child work/age boundary PASS");
        s.ok(mason.person.memory.find(p.getUUID())==null,"no shared relationship");
        Life.gift(b,p);
        s.ok(Life.story(b,p).contains("remember")||Life.story(b,p).contains("帮过"),"recipient recognises donor");
        s.ok(!Life.story(mason,p).contains("remember")&&!Life.story(mason,p).contains("帮过"),"stranger knows nothing");
        b.person.body.hungry=true;b.person.body.energy=290;
        mason.getInventory().addItem(new ItemStack(Items.BREAD,1));
        baby.day.greetAt=Long.MAX_VALUE;
        b.day.greetAt=mason.day.greetAt=0;
        long date=s.w.getGameTime();
        s.ok(Meeting.invite(watch,b,date)&&b.day.meeting==mason.day.meeting,"one shared reservation");
        s.ok(!Meeting.invite(watch,mason,date),"no second invitation");
        var meeting=b.day.meeting;
        meeting.step(watch,b,date);meeting.step(watch,mason,date);
        s.after(46);meeting.step(watch,b,s.w.getGameTime());
        s.ok(b.getInventory().countItem(Items.BREAD)==1&&mason.getInventory().isEmpty()&&
            b.person.body.energy==290&&b.day.meeting==null&&mason.day.meeting==null,"neighbour helps, no instant nutrition");
        say("MEM: remembered donor, stranger, reciprocal invitation, gift distinct from eating PASS");
        // Keep the existing inn's night shift independently of housing or appetite.
        s.w.setDayTime(16000);s.w.updateSkyBrightness();
        mason.person.body.fatigue=900;mason.person.body.wants();
        mason.day.inn=mason.blockPosition();mason.day.next=0;
        s.after(1);s.w.tickNonPassenger(mason);
        s.ok(!mason.isSleeping()&&mason.day.action==Temper.Act.WORK,"night desk covers sleeping hours");
        mason.day.inn=null;mason.day.next=0;
        s.after(1);s.w.tickNonPassenger(mason);
        s.ok(mason.day.action==Temper.Act.REST,"unassigned resident without a bed can rest");
        s.w.setDayTime(6000);s.w.updateSkyBrightness();
        say("Evening: designated innkeeper takes night shift, off-duty resident rests PASS");
        ObserverChecks.run(s);
        sentries(s);
        HouseholdChecks.run(s);
        FrontierPostChecks.run(s);
    }
    private static void sentries(Scenario s)throws Exception{
        s.reset();
        var archer=s.guard(1,Human.RANGER,26,2,2);
        s.ok(Life.managed(archer)&&archer.arrows==32,"first quiver");
        var id=archer.getUUID();
        FieldCommand.shot(archer);
        archer.discard();s.watch.active.remove(26);
        s.watch.book.people=Census.read(s.watch.book.save(new net.minecraft.nbt.CompoundTag())).people;
        var back=s.guard(1,Human.RANGER,26,2,2);
        boolean kept=Life.managed(back)&&id.equals(back.getUUID())&&back.arrows==31;
        say("Foreign post after a shot and census roundtrip: "+back.arrows);
        for(int i=0;i<32;i++)FieldCommand.shot(back);
        back.discard();s.watch.active.remove(26);
        var empty=s.guard(1,Human.RANGER,26,2,2);
        boolean dry=Life.managed(empty)&&id.equals(empty.getUUID())&&!empty.ranged();
        say("Empty quiver after re-entry: "+empty.arrows);

        s.reset();
        var sentry=s.guard(1,Human.GUARD,27,2,2);
        var sky=s.add(EntityType.PHANTOM,2,2);
        sky.moveTo(2.5,Scenario.Y+7,2.5,0,0);
        for(int i=0;i<25;i++){s.after(1);s.w.tickNonPassenger(sentry);}
        s.ok(sentry.getTarget()==sky&&sentry.hasLineOfSight(sky),"sentry initially watching visible flying enemy");
        var civilian=s.add(EntityType.VILLAGER,6,2);
        var assailant=s.add(EntityType.WOLF,6,3);
        var witness=s.add(EntityType.WOLF,5,3);
        civilian.hurt(DamageSource.mobAttack(assailant),3);
        for(int i=0;i<45&&assailant.getHealth()==assailant.getMaxHealth();i++){
            s.after(1);s.w.tickNonPassenger(sentry);
        }
        boolean rescue=assailant.getHealth()<assailant.getMaxHealth()&&witness.getHealth()==witness.getMaxHealth();
        say("Rescue while tracking an unreachable target: "+rescue);
        s.reset();
        sentry=s.guard(1,Human.GUARD,28,2,2);
        sky=s.add(EntityType.PHANTOM,2,2);sky.moveTo(2.5,Scenario.Y+6,2.5,0,0);
        var intruder=s.add(EntityType.HUSK,13,2);
        for(int i=0;i<25;i++){s.after(1);s.w.tickNonPassenger(sentry);}
        s.ok(sentry.getTarget()==sky,"closer airborne target acquired");
        for(int i=0;i<195&&intruder.getHealth()==intruder.getMaxHealth();i++){
            s.after(1);s.w.tickNonPassenger(sentry);
        }
        boolean advance=intruder.getHealth()<intruder.getMaxHealth();
        say("Reachable ground enemy struck after failed pursuit: "+advance);
        s.ok(kept&&dry,"foreign post cannot refill arrows on reload");
        s.ok(rescue,"nearby assailant takes precedence over idle hostile");
        s.ok(advance,"visible unreachable target does not monopolize a sentry");
    }
}
