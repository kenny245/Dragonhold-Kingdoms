package realm.kingdoms;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static realm.kingdoms.TradeStatus.*;

/** Temporary main inventory and hotbar. The cursor, armour, off-hand and
 * nested contents are never candidates for payment, delivery or change. */
final class Tray {
    private final ItemStack[] before,after;
    private final int selected;
    private int missing;
    int missing(){return missing;}
    ItemStack slot(int i){return after[i];}
    void slot(int i,ItemStack value){after[i]=value;}
    record Edit(int slot,CompoundTag before,CompoundTag after) {
        Edit {
            if(slot<0||slot>=Wallet.SIZE||before.equals(after))throw new IllegalArgumentException("Invalid slot change");
        }
    }
    record Repair(TradeStatus status,int item,int damage,int maximum,int fee){}

    Tray(ServerPlayer player){
        var inventory=player.getInventory();
        if(inventory.items.size()!=Wallet.SIZE)throw new IllegalArgumentException("Unexpected main inventory size");
        before=inventory.items.stream().map(ItemStack::copy).toArray(ItemStack[]::new);
        after=Arrays.stream(before).map(ItemStack::copy).toArray(ItemStack[]::new);
        selected=inventory.selected;
    }
    boolean matches(ServerPlayer player){
        var inventory=player.getInventory();
        if(selected!=inventory.selected||inventory.items.size()!=before.length)return false;
        for(int i=0;i<before.length;i++)if(!ItemStack.matches(before[i],inventory.items.get(i)))return false;
        return true;
    }
    int amount(ItemStack sample){
        int n=0;
        for(var stack:after)if(plain(stack,sample))n+=stack.getCount();
        return n;
    }
    private static boolean plain(ItemStack stack,ItemStack sample){
        return !stack.isEmpty()&&stack.getCount()<=stack.getMaxStackSize()&&ItemStack.isSameItemSameTags(stack,sample);
    }
    int excluded(){
        int n=0;
        for(var stack:after)if(Mint.metal(stack)>=0&&!Mint.standard(stack))n++;
        return n;
    }
    private int[] cells(){
        int[] cells=new int[Wallet.SIZE];
        for(int i=0;i<cells.length;i++){
            var stack=after[i];
            cells[i]=stack.isEmpty()?Wallet.EMPTY:Mint.standard(stack)?
                Wallet.cell(Mint.metal(stack),stack.getCount()):Wallet.LOCKED;
        }
        return cells;
    }
    long total(){return Wallet.total(cells());}
    private void coins(int[] slots){
        for(int i=0;i<slots.length;i++){
            int v=slots[i];
            if(v!=Wallet.LOCKED)after[i]=v==Wallet.EMPTY?ItemStack.EMPTY:
                new ItemStack(Mint.coin(Wallet.metal(v)),Wallet.count(v));
        }
    }
    TradeStatus exchange(Goods.Line line,int lots){
        int source=line.from(),target=line.to();
        int[] plan=Wallet.exchange(cells(),source,target,lots);
        if(plan==null){
            int wanted=lots*(source<target?100:1);
            if(amount(new ItemStack(Mint.coin(source)))<wanted)return excluded()>0?ODD:COINS;
            missing=Wallet.exchangeSpace(cells(),source,target,lots);
            return SPACE;
        }
        coins(plan);return OK;
    }

    /** Keep the established restitution order (hotbar first), including
     * the exact old rule for an ordinary, untagged emerald. */
    int emeralds(){
        int n=0;
        for(var item:after)if(emerald(item))n+=item.getCount();
        return n;
    }
    private static boolean emerald(ItemStack item){
        return item.is(net.minecraft.world.item.Items.EMERALD)&&!item.hasTag()&&item.getCount()<=64;
    }
    TradeStatus takeEmeralds(){return takeEmeralds(Justice.COST);}
    TradeStatus takeEmeralds(int due){
        if(due<=0||emeralds()<due)return GOODS;
        for(var stack:after)if(emerald(stack)){
            int n=Math.min(due,stack.getCount());stack.shrink(n);due-=n;
            if(due==0)break;
        }
        return OK;
    }

    /** Consume smaller input stacks first, freeing the most slots. */
    TradeStatus take(ItemStack sample,int units){
        if(units<1||units>Wallet.SIZE*64)return LOTS;
        if(amount(sample)<units)return GOODS;
        while(units>0){
            int first=-1;
            for(int i=0;i<after.length;i++)if(plain(after[i],sample)&&(first<0||after[i].getCount()<after[first].getCount()))first=i;
            int n=Math.min(units,after[first].getCount());
            after[first].shrink(n);units-=n;
            if(after[first].isEmpty())after[first]=ItemStack.EMPTY;
        }
        return OK;
    }
    TradeStatus pay(int debit){return buy(ItemStack.EMPTY,0,debit);}
    TradeStatus buy(ItemStack sample,int units,int debit){
        if(units<0||units>64*Goods.MAX_LOTS||sample.isEmpty()!=(units==0)||debit==0)return LOTS;
        int[] cells=cells();
        if(debit>Wallet.total(cells))return excluded()>0?ODD:MONEY;
        int stackSize=sample.isEmpty()?1:Math.min(64,sample.getMaxStackSize());
        // Merge authorised output only into fully matching normal stacks.
        if(units>0)for(ItemStack stack:after)if(plain(stack,sample)){
            int n=Math.min(units,stackSize-stack.getCount());
            if(n>0){stack.grow(n);units-=n;}
            if(units==0)break;
        }
        int reserve=(units+stackSize-1)/stackSize;
        int[] plan=Wallet.settle(cells,debit,reserve);
        if(plan==null){missing=Wallet.missing(cells,debit,reserve);return SPACE;}
        coins(plan);
        for(int i=0;i<after.length&&units>0;i++)if(after[i].isEmpty()){
            int n=Math.min(units,stackSize);
            after[i]=sample.copy();after[i].setCount(n);units-=n;
        }
        if(units!=0)throw new IllegalStateException("Incorrect delivery capacity");
        return OK;
    }

    Repair repair(){
        var item=before[selected];
        if(item.isEmpty())return new Repair(REPAIR_ITEM,0,0,0,0);
        if(!BuiltInRegistries.ITEM.getKey(item.getItem()).getNamespace().equals("minecraft")||
            !item.isDamageableItem()||!item.getItem().isRepairable(item)||item.getCount()!=1)
            return new Repair(UNSUPPORTED,0,0,0,0);
        int missing=item.getDamageValue(),maximum=item.getMaxDamage();
        int type=BuiltInRegistries.ITEM.getId(item.getItem());
        if(missing<=0)return new Repair(UNDAMAGED,type,0,maximum,0);
        if(missing>maximum||maximum>100_000)return new Repair(UNSUPPORTED,0,0,0,0);
        return new Repair(OK,type,missing,maximum,2+(missing+5)/6);
    }
    TradeStatus mend(int debit){
        var quote=repair();
        if(quote.status!=OK)return quote.status;
        var result=pay(debit);
        if(result==OK)after[selected].setDamageValue(0);
        return result;
    }
    private static CompoundTag data(ItemStack stack){return stack.save(new CompoundTag());}
    List<Edit> changes(){
        var edits=new ArrayList<Edit>();
        for(int i=0;i<before.length;i++)if(!ItemStack.matches(before[i],after[i]))edits.add(new Edit(i,data(before[i]),data(after[i])));
        return List.copyOf(edits);
    }
    /** Reconstruct only a missing side. Reject unknown mod data or any
     * intervening edit. Multiple receipts can be checked on one copy. */
    boolean matchesBefore(List<Edit> edits){
        for(var edit:edits)if(!data(after[edit.slot]).equals(edit.before))return false;
        return true;
    }
    // Farmer's Delight can turn vanilla bowl foods into stacks of 16.
    // Preserve a genuine historical layout until all receipt comparisons
    // have finished. Only legal current sizes may leave the private tray.
    static boolean recordedSize(ItemStack stack,int units){
        return units<=stack.getMaxStackSize()||units<=16&&!stack.hasTag()&&
            stack.getItem() instanceof net.minecraft.world.item.BowlFoodItem;
    }
    boolean fit(ItemStack sample,int units){
        int limit=sample.getMaxStackSize();
        for(int pass=0;pass<2&&units>0;pass++)for(int i=0;i<after.length&&units>0;i++){
            var slot=after[i];
            if(pass==0?!plain(slot,sample):!slot.isEmpty())continue;
            int n=Math.min(units,limit-slot.getCount());
            if(n<=0)continue;
            var stack=sample.copy();stack.setCount(slot.getCount()+n);after[i]=stack;
            units-=n;
        }
        return units==0;
    }
    boolean splitDeliveries(){
        for(int i=0;i<after.length;i++){
            var stack=after[i];
            int extra=stack.getCount()-stack.getMaxStackSize();
            if(extra<=0||ItemStack.matches(before[i],stack))continue;
            stack.shrink(extra);
            if(!fit(stack,extra))return false;
        }
        return true;
    }
    boolean replay(List<Edit> edits){
        for(var edit:edits){
            int i=edit.slot;
            if(!data(after[i]).equals(edit.before))return false;
            ItemStack next=ItemStack.of(edit.after.copy());
            if(!data(next).equals(edit.after)||!recordedSize(next,next.getCount()))return false;
            after[i]=next;
        }
        return true;
    }
    void commit(ServerPlayer player){
        if(!matches(player))throw new IllegalStateException("Inventory snapshot changed");
        var inventory=player.getInventory();
        for(int i=0;i<after.length;i++)if(!ItemStack.matches(before[i],after[i])){
            var old=inventory.items.get(i);
            if(!old.isEmpty()&&(after[i].isEmpty()||ItemStack.isSameItemSameTags(old,after[i])))old.setCount(after[i].getCount());
            if(after[i].isEmpty()||!ItemStack.matches(old,after[i]))inventory.items.set(i,after[i].copy());
        }
        inventory.setChanged();player.inventoryMenu.broadcastChanges();
    }
}
