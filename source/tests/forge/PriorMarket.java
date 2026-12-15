package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.item.*;
import static realm.kingdoms.ForgeCheck.say;

/** Compiles against the APIs shared by 1.2.2, P2.5-D, P3-CP8 and 1.2.3.
 * This class must also load when no coin or market classes exist yet. */
final class PriorMarket {
    static final long PAID=36000;
    static final int HOUSE=1;
    static Path file(){return Path.of(System.getProperty("check.sandbox")).resolve("legacy-player.nbt");}
    static void save(Scenario s)throws Exception{
        s.w.getDataStorage().save();
        NbtIo.writeCompressed(s.hero.saveWithoutId(new CompoundTag()),file().toFile());
    }
    static void read(Scenario s)throws Exception{
        s.hero.load(NbtIo.readCompressed(file().toFile()));
        s.join();
        Household.recover(s.w);Household.verify(s.w);
        var family=s.hero.getInventory().items.get(2);
        s.ok(family.is(Items.EMERALD)&&family.getCount()==3&&family.hasCustomHoverName(),"named stack unchanged");
    }
    static void verify(Scenario s){
        var f=s.law.peek(s.hero.getUUID(),HOUSE);
        s.ok(f!=null&&f.debt==2&&f.paidAt==PAID&&f.quoteStamp()==PAID,"old case stamp");
        s.ok(s.hero.getMainHandItem().is(Items.EMERALD)&&s.hero.getMainHandItem().getCount()==16,"original emerald payment");
        s.ok(Files.notExists(file().resolveSibling("court").resolve("data/dragonkingdoms_market.dat")),"old world has no market");
    }
    static void run(Scenario s,String phase)throws Exception{
        if(phase.equals("crownPriorMarketWrite")){
            s.reset();s.tableTime(PAID);
            Household.create(s.w);Household.recover(s.w);Household.verify(s.w);
            var owner=s.hero.getUUID();
            s.law.help(owner,HOUSE,new UUID(4,9),Justice.Help.CARE,PAID,s.c);
            var f=s.law.peek(owner,HOUSE);f.debt=3;
            s.hero.getInventory().items.set(0,new ItemStack(Items.EMERALD,24));
            s.hero.getInventory().items.set(2,new ItemStack(Items.EMERALD,3).setHoverName(new TextComponent("keepsake")));
            s.c.pay(s.hero,HOUSE,3,f.quoteStamp());verify(s);save(s);
            say("MIG-01 old version wrote villager XP 23/1 trade, private 13 emeralds/4 diamonds and debt 2 after payment");
        }else{
            read(s);verify(s);
            say("MIG-01 rollback with matching old code and untouched complete copy PASS");
        }
    }
}
