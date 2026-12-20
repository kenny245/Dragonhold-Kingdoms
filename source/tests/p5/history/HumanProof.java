package realm.kingdoms;

import net.minecraft.world.entity.npc.Villager;

/** Linked only into the P5 read-back suite. */
final class HumanProof {
    static void verify(Watch w,Villager resident){
        ForgeCheck.check(resident instanceof Human,"unified type");
        var h=(Human)resident;
        ForgeCheck.check(h.resident()&&!h.guard()&&!h.crew()&&Life.managed(h),"resident owns its body");
        var person=w.book.people.get(h.getUUID());
        ForgeCheck.check(person!=null&&person==h.person&&person.living()&&person.current(h.ticket)&&person.site==10&&
            person.health==13&&w.book.people.at(10).size()==1&&w.book.people.get(Household.ID)==null,
            "one live file, health, site and unrelated civilian");
        ForgeCheck.check(Life.managed(h)&&w.book.people.get(h.getUUID())==person&&w.book.people.at(10).size()==1,
            "repeated inspection cannot create another file");
        var desk=Counters.assigned(w,10,h);
        var keeper=Counters.personal(w.court,h);
        ForgeCheck.check(keeper!=null&&desk!=null&&keeper.merchant()==h,"farmer still licensed");
        var buyer=w.world.players().get(0);
        var market=Commerce.market(w.world);
        var line=Goods.get(3,"buy_bread");
        for(int replay=0;replay<2;replay++){
            var menu=market.openResident(buyer,desk,keeper);
            ForgeCheck.check(menu.status()==TradeStatus.OK,"old person can reopen market "+menu.status());
            var bread=menu.view().rows().stream().filter(row->row.id().equals("buy_bread")).findFirst().orElseThrow();
            ForgeCheck.check(bread.left()==10&&market.book.stock.count(10,h.getUUID(),line.item())==30&&
                market.book.sequence==1,"old stock retained without minting another batch");
            market.close(buyer.getUUID());
        }
        ForgeCheck.say("P5 MARKETS old personal quote restored twice lots=10 bread=30 receipts=1");
        ForgeCheck.say("P5 FILE "+person.id+" epoch="+person.epoch+" health="+person.health+" site="+person.site);
    }
}
