package realm.kingdoms;

import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

final class TradeWorld {
    private final Scenario s;
    private final Scenario.Traveller p;
    private final Path dir=Path.of(System.getProperty("check.sandbox"));
    private TradeWorld(Scenario s)throws Exception{s.reset();this.s=s;p=s.hero;}
    private void expect(boolean ok,String text){s.ok(ok,text);}
    private void put(int n,ItemStack item){p.getInventory().items.set(n,item);}
    private ItemStack at(int n){return p.getInventory().items.get(n);}
    private void clear(){p.getInventory().clearContent();}
    static void run(Scenario s,String phase)throws Exception{
        if(phase.startsWith("crownTradeUpgrade")){TradeUpgrade.run(s,phase);return;}
        if(phase.equals("crownTradePair")){new CounterChecks(s).pair();return;}
        if(phase.startsWith("crownTradeWalk")){CounterChecks.run(s);return;}
        if(phase.startsWith("crownTradeHorse")||phase.startsWith("crownTradeRoom")){new CounterChecks(s).serviceCut(phase);return;}
        var check=new TradeWorld(s);
        if(phase.equals("crownTrade")||phase.equals("crownTradeice")){
            check.mint();check.tray();check.recovery();check.archives();check.scale();
        }else check.cut(phase);
    }
    private void mint(){
        for(int m=0;m<3;m++){
            var coin=new ItemStack(Mint.coin(m));
            expect(coin.getMaxStackSize()==64&&Mint.standard(coin)&&Mint.metal(coin)==m,"registered coin");
            expect(coin.getTags().findAny().isEmpty(),"no material tag on minted coin");
            for(var recipe:s.w.getRecipeManager().getRecipes()){
                expect(!recipe.getResultItem(s.w.registryAccess()).is(coin.getItem()),"no recipe mints a coin");
                for(var ingredient:recipe.getIngredients())expect(!ingredient.test(coin),"no ingredient accepts a coin");
            }
            coin.setHoverName(Component.literal("seal"));
            expect(!Mint.standard(coin),"renamed coins are not currency");
        }
        expect(!Mint.standard(new ItemStack(Items.COPPER_INGOT).setHoverName(Component.literal("铜币"))),"renamed ingot");
        var samples=new HashSet<Item>();
        var pos=new BlockPos(3,Scenario.Y,3);
        for(int h=1;h<=7;h++)for(int style=0;style<=1;style++){
            var item=Mint.decoration(h,style);
            expect(samples.add(item)&&item instanceof BlockItem,"unique regional block");
            var block=((BlockItem)item).getBlock();
            s.w.setBlock(pos,block.defaultBlockState(),3);
            var state=s.w.getBlockState(pos);
            expect(state.is(block)&&!state.getCollisionShape(s.w,pos).isEmpty(),"solid placed sample");
            var drops=Block.getDrops(state,s.w,pos,null,p,ItemStack.EMPTY);
            expect(drops.size()==1&&drops.get(0).is(item)&&drops.get(0).getCount()==1,"drop "+item+" / "+drops);
            if(h==7&&style==0)expect(state.getLightEmission()==14,"chandelier emits");
            s.w.removeBlock(pos,false);
        }
        say("ECO-01 Forge 3 registrations, recipes "+s.w.getRecipeManager().getRecipes().size()+", 14 real block placements and loot tables");
    }
    private void tray(){
        int yes=0,no=0;
        for(int m=1;m<=2;m++)for(int space=0;space<=6;space++){
            clear();put(0,new ItemStack(Mint.coin(m)));
            for(int j=space+1;j<36;j++)put(j,new ItemStack(Items.STONE,64));
            p.getInventory().offhand.set(0,new ItemStack(Mint.GOLD.get(),63));
            p.getInventory().armor.set(0,new ItemStack(Mint.GOLD.get(),63));
            p.inventoryMenu.setCarried(new ItemStack(Mint.GOLD.get(),63));
            var test=new Tray(p);
            long initial=Wallet.value(m);
            expect(test.total()==initial,"main slots only");
            var result=test.buy(new ItemStack(Items.WHEAT),160,80);
            if(space<(m==1?3:5)){
                no++;expect(result==SPACE&&test.matches(p)&&new Tray(p).total()==initial,"atomic space rejection");
            }else{
                yes++;expect(result==OK,"purchase");
                test.commit(p);test=new Tray(p);
                expect(test.total()==initial-80&&test.amount(new ItemStack(Items.WHEAT))==160,"delivery");
                if(m==2)expect(at(1).getCount()==64&&at(2).getCount()==35,"99 silver split");
            }
            expect(p.getInventory().offhand.get(0).getCount()==63&&p.getInventory().armor.get(0).getCount()==63&&
                p.inventoryMenu.getCarried().getCount()==63,"offhand, armour & cursor");
        }
        clear();p.inventoryMenu.setCarried(ItemStack.EMPTY);
        var pick=new ItemStack(Items.IRON_PICKAXE).setHoverName(Component.literal("Forge"));
        pick.setDamageValue(43);pick.enchant(Enchantments.BLOCK_EFFICIENCY,2);
        pick.getOrCreateTag().putInt("TenderTest",37);
        var pristine=pick.copy();pristine.setDamageValue(0);
        put(0,pick);put(1,new ItemStack(Mint.SILVER.get()));p.getInventory().selected=0;
        var repair=new Tray(p);
        expect(repair.repair().fee()==10&&repair.mend(10)==OK,"repair charge by damage");
        repair.commit(p);
        expect(ItemStack.matches(pristine,at(0))&&new Tray(p).total()==90,"enchantment name and custom data kept");
        expect(new Tray(p).repair().status()==UNDAMAGED,"reject pristine repair");
        expect(new Tray(p).take(new ItemStack(Items.IRON_PICKAXE),1)==GOODS,"named tool not accepted in plain order");
        clear();put(0,new ItemStack(Mint.GOLD.get()).setHoverName(Component.literal("Coin")));
        expect(new Tray(p).pay(1)==ODD&&new Tray(p).total()==0,"excluded marked coins");
        clear();put(0,new ItemStack(Mint.COPPER.get(),64));put(1,new ItemStack(Mint.COPPER.get(),36));
        var purse=new Tray(p);
        expect(purse.exchange(Goods.get(1,"mint_silver"),1)==OK,"100 copper to one silver");
        purse.commit(p);expect(at(0).is(Mint.SILVER.get())&&at(1).isEmpty(),"registered silver returned");
        purse=new Tray(p);expect(purse.exchange(Goods.get(1,"split_silver"),1)==OK,"one silver to 100 copper");
        purse.commit(p);expect(at(0).getCount()==64&&at(1).getCount()==36,"split 64+36");
        say("ECO-01 Forge wallet "+yes+" successful, "+no+" full-bag refusals, repair and exchange PASS");
    }
    private static void halt(String phase){
        say("EXPECTED CUT "+phase);System.out.flush();Runtime.getRuntime().halt(86);
    }
    private void writePlayer()throws Exception{
        NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),dir.resolve("customer.nbt").toFile());
    }
    private void readPlayer()throws Exception{
        // Loading NBT into a reused fake entity differs from constructing
        // a fresh player if the old save predates ForgeData.
        p.getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        p.load(NbtIo.readCompressed(dir.resolve("customer.nbt").toFile()));
    }
    private TradeStatus buy(TradeBook book,String cut){
        long turn=book.turn(s.w);
        var wheat=Goods.get(3,"buy_wheat");
        var shelf=book.stock.quote(9,1,new UUID(0,1),3,wheat,turn,false,0);
        var tray=new Tray(p);
        expect(tray.buy(new ItemStack(Items.WHEAT),160,80)==OK,"trial buy");
        var receipt=new TradeBook.Receipt(book.next(),turn,9,1,3,3,wheat.id(),10,160,80,0,10,0);
        var ticket=book.ticket(p,tray,receipt,shelf,null,null,null);
        return book.exchange(p,s.c,tray,ticket,()->{
            if(cut.equals("crownTradePrep"))halt(cut);
            return OK;
        });
    }
    private void result(TradeBook b,boolean committed){
        expect(!b.failed&&b.prepared==null&&b.recent.size()==(committed?1:0),"receipt once");
        expect(new Tray(p).total()==(committed?20:100)&&new Tray(p).amount(new ItemStack(Items.WHEAT))==(committed?160:0),"player restored once "+new Tray(p).total()+" wheat "+new Tray(p).amount(new ItemStack(Items.WHEAT)));
        expect(b.stock.quote(9,1,new UUID(0,1),3,Goods.get(3,"buy_wheat"),b.clock,false,0).bin().left()==(committed?0:10),"stock restored once");
        var holder=b.stock.traders.get(new UUID(0,1));
        expect(holder!=null&&holder.count("wheat")==(committed?0:160)&&
                holder.cash==Stockroom.STAKE+(committed?80:0),"specific keeper recovered physical wheat and copper once");
    }
    private void recovery()throws Exception{
        var file=dir.resolve("market-test.dat");
        clear();put(0,new ItemStack(Mint.SILVER.get()));writePlayer();
        var b=new TradeBook(file);
        expect(buy(b,"")==OK,"committed");result(b,true);
        var original=Files.readAllBytes(file);
        readPlayer();b=new TradeBook(file);
        expect(b.recover(p,s.c)==OK&&b.recover(p,s.c)==OK,"restore missing player only");result(b,true);
        b=new TradeBook(file);
        expect(b.recover(p,s.c)==OK&&b.pending.isEmpty(),"acknowledged after reopen");result(b,true);
        Files.write(file,original);readPlayer();put(0,new ItemStack(Items.IRON_INGOT));
        b=new TradeBook(file);
        expect(b.recover(p,s.c)==FROZEN&&at(0).is(Items.IRON_INGOT),"ambiguous evidence quarantined");
        b=new TradeBook(file);
        expect(b.recover(p,s.c)==FROZEN&&b.pending.size()==1,"evidence persists");
        say("ECO-04 missing player recovered; ambiguous player frozen across restart");
    }
    private void archives()throws Exception{
        var file=dir.resolve("market-test.dat");var raw=Files.readAllBytes(file);
        for(int i:new int[]{1,5,raw.length-2,raw.length+3}){
            var bad=Arrays.copyOf(raw,i);
            Files.write(file,bad);
            var b=new TradeBook(file);
            expect(b.failed&&!b.flush()&&Arrays.equals(bad,Files.readAllBytes(file)),"short or trailing data preserved");
        }
        raw[7]=(byte)(TradeBook.EDITION+1);Files.write(file,raw);
        var future=new TradeBook(file);
        expect(future.failed&&!future.flush()&&Arrays.equals(raw,Files.readAllBytes(file)),"future archive preserved");
        say("MIG-02 trade archive malformed and unknown version fail closed. Total "+s.checks+" checks");
    }
    private void scale()throws Exception{
        var file=dir.resolve("turns.dat");
        clear();put(0,new ItemStack(Mint.SILVER.get()));
        p.getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        var book=new TradeBook(file);
        int transactions=0;
        var periods=Set.of(0,100,1000,5000,10000,20000);
        long settledSize=0;
        for(int round=0;round<=20000;round++){
            book.clock=round;
            if(round%20==0)for(int h=1;h<=7;h++)for(var product:Goods.lines(h))if(product.limited()){
                var shelf=book.stock.quote(h*3,1,new UUID(0,h),h,product,round,false,7200);
                if(shelf.bin().left()>0)book.stock.store(shelf.take(1));
            }
            if(round>0&&round%125==0){
                var line=Goods.get(9,transactions%2==0?"split_silver":"mint_silver");
                var shelf=book.stock.quote(27,0,new UUID(0,9),9,line,round,false,0);
                var tray=new Tray(p);
                expect(tray.exchange(line,1)==OK,"exchange trial");
                var receipt=new TradeBook.Receipt(book.next(),round,27,0,9,9,line.id(),1,line.units(1),0,0,line.limit(),line.limit());
                var ticket=book.ticket(p,tray,receipt,shelf,null,null,null);
                if(transactions==TradeBook.TAIL){
                    expect(book.exchange(p,s.c,tray,ticket,()->OK)==CHECKPOINT&&book.pending.size()==128&&tray.matches(p),
                        "no unbounded or untracked trades");
                    expect(book.flush(),"checkpoint clock");writePlayer();readPlayer();book=new TradeBook(file);
                    expect(book.recover(p,s.c)==OK&&book.pending.isEmpty(),"checkpoint releases pending capacity");
                }
                var result=book.exchange(p,s.c,tray,ticket,()->OK);
                expect(result==OK&&new Tray(p).total()==100,"exchange commit "+round+" "+result);
                transactions++;
            }
            if(periods.contains(round)){
                expect(book.flush(),"archive sample");
                var reloaded=new TradeBook(file);
                expect(!reloaded.failed&&book.stock.entries().equals(reloaded.stock.entries())&&
                    List.copyOf(book.recent).equals(List.copyOf(reloaded.recent))&&book.pending.equals(reloaded.pending),"fixed data reload");
                long bytes=Files.size(file);
                say("ECO-04 scale turn="+round+" rows="+book.stock.entries().size()+" bytes="+bytes+
                    " recent="+book.recent.size()+" pending="+book.pending.size());
                if(round==10000)settledSize=bytes;
                if(round==20000)expect(bytes<=settledSize,"old confirmed changes pruned");
            }
        }
        expect(book.recent.size()==TradeBook.RECEIPTS&&book.pending.size()==32&&transactions==160,"bounded receipts");
    }
    private void cut(String phase)throws Exception{
        var b=new TradeBook(s.w);
        if(phase.endsWith("Back")||phase.endsWith("Again")){
            readPlayer();
            expect(b.recover(p,s.c)==OK,"restart step");
            result(b,!phase.startsWith("crownTradePrep"));writePlayer();
            say("ECO-04 "+phase+" wallet "+new Tray(p).total()+" wheat "+new Tray(p).amount(new ItemStack(Items.WHEAT))+" receipts "+b.recent.size());
            return;
        }
        clear();put(0,new ItemStack(Mint.SILVER.get()));writePlayer();
        expect(buy(b,phase)==OK,"cut purchase");
        if(phase.equals("crownTradeReceipt"))halt(phase);
        throw new AssertionError("Missed cut "+phase);
    }
}
