package realm.kingdoms;

import static realm.kingdoms.ForgeCheck.check;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Linked only into the P5 read-back suite. */
final class HumanProof {
    static void verify(Watch w,LivingEntity resident){
        check(resident instanceof Human,"unified type");
        var h=(Human)resident;
        check(w.book.residence(h)==10&&w.court.map.localResident(h)==10,"known occupant");
        check(h.getVillagerXp()==37,"experience survived the change of base");
        check(h.resident()&&!h.guard()&&!h.crew()&&Life.managed(h),"resident owns its body");
        var person=w.book.people.get(h.getUUID());
        check(person!=null&&person==h.person&&person.living()&&person.current(h.ticket)&&person.site==10&&
            person.health==13&&w.book.people.at(10).size()==1&&w.book.people.get(Household.ID)==null,
            "one live file, health, site and unrelated civilian");
        check(Life.managed(h)&&w.book.people.get(h.getUUID())==person&&w.book.people.at(10).size()==1,
            "repeated inspection cannot create another file");
        var desk=Counters.assigned(w,10,h);
        var keeper=Counters.personal(w.court,h);
        check(keeper!=null&&desk!=null&&keeper.merchant()==h,"farmer still licensed");
        var buyer=w.world.players().get(0);
        var market=Commerce.market(w.world);
        var line=Goods.get(3,"buy_bread");
        market.close(buyer.getUUID());
        h.day.visitor=null;
        long before=h.day.visitUntil;
        market.book.frozen.add(buyer.getUUID());
        try{
            var rejected=market.openResident(buyer,desk,keeper);
            check(rejected.status()==TradeStatus.FROZEN&&market.session(buyer)==null&&
                h.day.visitor==null&&h.day.visitUntil==before,"failed opening left a phantom customer");
        }finally{market.book.frozen.remove(buyer.getUUID());}
        for(int replay=0;replay<2;replay++){
            var menu=market.openResident(buyer,desk,keeper);
            check(menu.status()==TradeStatus.OK,"old person can reopen market "+menu.status());
            check(buyer.getUUID().equals(h.day.visitor),"successful visit missing");
            h.playAmbientSound();
            var bread=menu.view().rows().stream().filter(row->row.id().equals("buy_bread")).findFirst().orElseThrow();
            check(bread.left()==10&&market.book.stock.count(10,h.getUUID(),line.item())==30&&
                market.book.sequence==1,"old stock retained without minting another batch");
            market.close(buyer.getUUID());
            check(h.day.visitor==null,"closed visit left a phantom customer");
        }
        check(!h.canBreed()&&h.getInventory().getContainerSize()==8,"one household controller, original bag size");
        if("archiveP5Entity".equals(System.getProperty("check.phase"))){
            // These two stacks must neither merge nor move across a process restart.
            h.getInventory().setItem(4,new ItemStack(Items.POPPY,2));
            h.getInventory().setItem(7,new ItemStack(Items.POPPY,3));
        }else if("archiveP5EntityAgain".equals(System.getProperty("check.phase"))){
            check(h.getInventory().getItem(2).isEmpty()&&h.getInventory().getItem(4).getCount()==2&&
                h.getSlot(307).get().getCount()==3&&h.getInventory().countItem(Items.POPPY)==5,"exact sparse slots");
            h.getInventory().setItem(4,ItemStack.EMPTY);h.getInventory().setItem(7,ItemStack.EMPTY);
        }
        ForgeCheck.say("P5 MARKETS old personal quote restored twice lots=10 bread=30 receipts=1");
        ForgeCheck.say("P5 FILE "+person.id+" epoch="+person.epoch+" health="+person.health+" site="+person.site);
    }
    private static void target(Watch w,Human h){
        var zombie=EntityType.ZOMBIE.create(w.world);
        zombie.moveTo(h.getX()+1,h.getY(),h.getZ(),0,0);
        check(w.world.addFreshEntity(zombie),"local zombie");
        var goals=zombie.targetSelector.getAvailableGoals().stream().map(g->g.getGoal())
            .filter(CitizenTarget.class::isInstance).toList();
        check(goals.size()==1,"one hunter goal on joining the level");
        int size=zombie.targetSelector.getAvailableGoals().size();
        CitizenTarget.attach(zombie);
        check(zombie.targetSelector.getAvailableGoals().size()==size,"no second goal on reattachment");
        var goal=goals.get(0);
        for(int i=0;i<200&&zombie.getTarget()==null;i++)if(goal.canUse())goal.start();
        check(zombie.getTarget()==h,"hunter acquires the independent resident");
        zombie.discard();
        ForgeCheck.say("P5 HUNTER zombie acquired citizen, slots 4/7 survived restart");
    }
}
