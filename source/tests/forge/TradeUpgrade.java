package realm.kingdoms;

import net.minecraft.world.item.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.PriorMarket.*;

final class TradeUpgrade {
    static void run(Scenario s,String phase)throws Exception{
        read(s);
        var player=s.hero;
        var f=s.law.peek(player.getUUID(),HOUSE);
        if(phase.equals("crownTradeUpgrade")){
            verify(s);
            player.getInventory().items.set(4,new ItemStack(Mint.SILVER.get(),12));
            s.tableTime(PAID+Justice.AFTER_PAYMENT-1);
            s.c.pay(player,HOUSE,2,PAID,true);
            s.ok(f.debt==2&&new Tray(player).total()==1200,"old cooldown preserved");
            s.tableTime(PAID+Justice.AFTER_PAYMENT);
            s.c.pay(player,HOUSE,2,PAID,true);
            s.c.pay(player,HOUSE,2,PAID,false);
            s.ok(f.debt==1&&new Tray(player).total()==0&&new Tray(player).emeralds()==16,"one new coin relief");
            save(s);
            say("MIG-01 new version read old case, kept cooldown and charged exactly 1200 copper");
        }else{
            var book=Commerce.market(s.w).book;
            s.ok(book.recover(player,s.c)==TradeStatus.OK&&book.recent.size()==1&&book.pending.isEmpty(),"one payment survives restart");
            s.ok(f.debt==1&&new Tray(player).total()==0&&new Tray(player).emeralds()==16,"no replay");
            s.tableTime(PAID+2*Justice.AFTER_PAYMENT);
            s.c.pay(player,HOUSE,2,PAID,false);
            s.ok(f.debt==1&&new Tray(player).emeralds()==16,"stale original confirmation");
            s.c.pay(player,HOUSE,1,f.quoteStamp(),false);
            s.ok(f.debt==0&&new Tray(player).emeralds()==8&&book.recent.size()==2,"last payment uses 8 plain emeralds");
            save(s);say("MIG-01 reopen, villager XP/uses and private goods intact, last debt paid in emeralds PASS");
        }
    }
}
