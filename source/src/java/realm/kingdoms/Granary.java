package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import static realm.kingdoms.Warehouse.*;

/** A public store has no block entity or item capability. Opening it grants a
 * local view of the same bounded, typed stacks the logistics ledger uses. */
final class Granary extends Block {
    Granary(){super(Properties.copy(Blocks.BARREL).noDrops());}
    @Override public PushReaction getPistonPushReaction(BlockState state){return PushReaction.BLOCK;}
    static Item item(int kind){
        return switch(kind){
            case BREAD->Items.BREAD;case WOOD->Items.OAK_LOG;case ROCK->Items.COBBLESTONE;
            case WHEAT->Items.WHEAT;case SEED->Items.WHEAT_SEEDS;case CARROT->Items.CARROT;
            case POTATO->Items.POTATO;case BEET->Items.BEETROOT;case BEET_SEED->Items.BEETROOT_SEEDS;
            case MELON->Items.MELON_SLICE;case PUMPKIN->Items.PUMPKIN;case CANE->Items.SUGAR_CANE;
            case BERRY->Items.SWEET_BERRIES;
            default->throw new IllegalArgumentException("Unknown produce "+kind);
        };
    }
    static int kind(ItemStack stack){
        if(!stack.isEmpty()&&!stack.hasTag())for(int i:BAYS)if(stack.is(item(i))&&
            ItemStack.isSameItemSameTags(stack,new ItemStack(item(i))))return i;
        return 0;
    }
    record Address(Frontier f,Expanse.Stores owner,Bay bay,int house){
        Warehouse store(){return owner.warehouse;}
        int count(int item){return store().at(owner,bay,item);}
        int room(int item){return store().room(owner,bay,item);}
        BlockPos pos(){return BlockPos.of(bay.at);}
        boolean open(){
            return !bay.broken&&Watch.loaded(f.world,pos(),0)&&f.world.getBlockState(pos()).is(Mint.GRANARY.get());
        }
        boolean reachable(ServerPlayer user){
            return user.level==f.world&&user.isAlive()&&!user.isRemoved()&&!user.isSpectator()&&
                pos().distToCenterSqr(user.position())<=36&&open()&&
                visible(f.world,user,pos())&&
                f.watch.court.law.grade(user.getUUID(),house,bay.site,f.world.getGameTime())<Justice.EXPEL;
        }
        boolean authorised(ServerPlayer user){return house==0&&f.allowed(user);}
        void report(ServerPlayer who,int amount){
            if(amount<1||authorised(who)||!Court.actual(who))return;
            var court=f.watch.court;
            var site=court.map.sites.get(bay.site);
            if(site==null||site.house()!=house)return;
            var theft=new Justice.Testimony(who.getUUID(),site,pos().getX(),pos().getZ(),"公仓",court.time());
            theft.theft=true;
            theft.add(false,false,false,amount>=8);
            for(var witness:f.world.getEntitiesOfClass(LivingEntity.class,new AABB(pos()).inflate(18,8,18),Court::citizen)){
                if(!witness.isAlive()||witness.isSleeping()||!Court.sees(witness,who,20)||!visible(f.world,witness,pos()))continue;
                var home=court.map.home(witness);
                if(home!=null&&home.house()==house)theft.tell(witness.getUUID(),Human.guard(witness));
            }
            if(theft.voices()==0)return;
            court.law.report(theft,site,true,court.map.sites.values(),court);
            court.dirty();
        }
    }
    static Address at(Frontier f,BlockPos pos){
        if(f==null)return null;
        for(var r:f.sim.realms){
            var b=r.warehouse.find(pos.asLong());
            if(b!=null&&!b.broken)return new Address(f,r,b,f.sim.held(b.site)?0:r.id);
        }
        for(var t:f.sim.towns)if(!t.fallen()){
            var b=t.local.warehouse.find(pos.asLong());
            if(b!=null&&!b.broken)return new Address(f,t.local,b,t.occupier);
        }
        return null;
    }
    static boolean visible(ServerLevel world,LivingEntity who,BlockPos point){
        return visible(world,who,who.getEyePosition(),point);
    }
    static boolean visible(ServerLevel world,LivingEntity who,Vec3 eye,BlockPos point){
        var hit=world.clip(new ClipContext(eye,Vec3.atCenterOf(point),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,who));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(point);
    }
    static boolean open(ServerLevel world,ServerPlayer p,BlockPos pos){
        var f=Watch.border(world);
        if(f!=null&&f.deposits.heldReceipt(pos)!=0){
            p.displayClientMessage(new TranslatableComponent("dragonkingdoms.depot.sealed"),false);return false;
        }
        var a=at(f,pos);
        if(a==null||!a.reachable(p)){
            p.displayClientMessage(new TranslatableComponent("dragonkingdoms.depot.closed"),true);
            return false;
        }
        if(!a.f.deposits.available(a)||!a.f.deposits.recover(p)){
            p.displayClientMessage(new TranslatableComponent("dragonkingdoms.depot.hold"),false);return false;
        }
        var site=a.f.watch.court.map.sites.get(a.bay.site);
        String place=site==null?Expanse.flag(a.house):site.label();
        var title=new TranslatableComponent("dragonkingdoms.depot.title",place,a.store().bays.indexOf(a.bay)+1);
        p.displayClientMessage(new TranslatableComponent("dragonkingdoms.depot.stock",a.count(BREAD),a.count(WHEAT),
            a.count(WOOD),a.count(ROCK),a.owner.held(1),a.owner.held(2),a.owner.held(3)),false);
        if(a.house()==0){
            int[] net=Warehouse.kingdomTotals(a.f.sim);
            p.displayClientMessage(new TranslatableComponent("dragonkingdoms.depot.network",
                net[0],net[1],net[2],net[3],net[4]),false);
        }
        if(p.isShiftKeyDown()&&a.authorised(p)){
            var market=a.f.watch.book.people.markets.get(a.bay.site);
            if(market!=null){
                boolean zh=p.getLanguage().startsWith("zh");
                var line=zh?"合作社 · 余粮 "+market.bread+" · 每份 "+market.price+" 铜 · 累计工资 "+market.payroll+
                    " · 本地累计交仓（粮/木/石） "+market.intake[1]+"/"+market.intake[2]+"/"+market.intake[3]:
                    "Co-op · meals "+market.bread+" · copper/meal "+market.price+" · payroll "+market.payroll+
                    " · total local deliveries (food/wood/stone) "+market.intake[1]+"/"+market.intake[2]+"/"+market.intake[3];
                line+=zh?" · 林木 "+market.timber+" · 矿藏 "+market.ore:
                    " · timber "+market.timber+" · ore "+market.ore;
                p.displayClientMessage(new net.minecraft.network.chat.TextComponent(line),false);
                int k=a.bay.site;
                var capacity=LocalEconomy.capacity(a.f,k,a.owner,k<Justice.FRONTIER?null:a.f.sim.town(k-Justice.FRONTIER));
                String counts=capacity.farms()+"/"+capacity.mills()+"/"+capacity.forests()+"/"+capacity.quarries();
                String output=market.baked+"/"+market.logged+"/"+market.mined;
                var state=zh?"在产设施（农/磨/林/矿） "+counts+" · 今日合作社产出（粮/木/石） "+output+
                    " · 实交面包累计分拨 "+market.transferred:
                    "Sites (farm/mill/grove/mine) "+counts+" · co-op today (bread/wood/stone) "+output+
                    " · loaves redistributed "+market.transferred;
                p.displayClientMessage(new net.minecraft.network.chat.TextComponent(state),false);
            }
            var receipts=a.owner.history();
            for(int i=Math.max(0,receipts.size()-5);i<receipts.size();i++)
                p.displayClientMessage(new net.minecraft.network.chat.TextComponent(receipts.get(i)),false);
            if(p.getMainHandItem().isEmpty())Coffer.open(a,p);
            return true;
        }
        p.displayClientMessage(new TranslatableComponent(a.authorised(p)?"dragonkingdoms.depot.hint":"dragonkingdoms.depot.theft"),false);
        return p.openMenu(new SimpleMenuProvider((id,inventory,player)->new Menu(id,inventory,a),title)).isPresent();
    }
    @Override public InteractionResult use(BlockState state,Level world,BlockPos pos,Player who,InteractionHand hand,BlockHitResult hit){
        if(world instanceof ServerLevel w&&who instanceof ServerPlayer user)open(w,user,pos);
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override public void onRemove(BlockState old,Level world,BlockPos pos,BlockState now,boolean moving){
        if(world instanceof ServerLevel w&&!now.is(this)){
            var a=at(Watch.border(w),pos);
            if(a!=null){
                int[] cargo=a.store().destroy(a.owner,a.bay);
                for(int i:BAYS)for(int count=cargo[i];count>0;count-=64)
                    popResource(w,pos,new ItemStack(item(i),Math.min(64,count)));
                a.f.changed();
            }
        }
        super.onRemove(old,world,pos,now,moving);
    }
    // Five six-stack columns, then four columns split into two three-stack shelves.
    private static int product(int index){
        int column=index%9;
        return BAYS[column<5||index<27?column:column+4];
    }
    /**
     * A click executes solely on the server thread. The vanilla inventory,
     * cursor, quick craft and hotbar handlers operate against a private view.
     * Commit its net item movement only, then re-read the authoritative bins.
     * A quote or another player's open chest never owns an independent balance.
     */
    static final class Menu extends AbstractContainerMenu {
        private final Address address;
        private final SimpleContainer shelves=new SimpleContainer(54);
        private long revision=-1;
        Menu(int id,Inventory inventory,Address a){
            super(MenuType.GENERIC_9x6,id);
            address=a;
            for(int n=0;n<54;n++){
                int kind=product(n);
                addSlot(new Slot(shelves,n,8+n%9*18,18+n/9*18){
                    @Override public boolean mayPlace(ItemStack stack){return kind(stack)==kind;}
                    @Override public int getMaxStackSize(){
                        int limit=a.count(kind)+a.room(kind);
                        return Math.max(0,Math.min(64,limit-total(kind)+getItem().getCount()));
                    }
                });
            }
            for(int row=0;row<3;row++)for(int x=0;x<9;x++)
                addSlot(new Slot(inventory,9+row*9+x,8+x*18,140+row*18));
            for(int x=0;x<9;x++)addSlot(new Slot(inventory,x,8+x*18,198));
            read();
        }
        private int total(int kind){
            int n=0;
            for(int i=0;i<54;i++)if(product(i)==kind)n+=shelves.getItem(i).getCount();
            return n;
        }
        private void read(){
            int[] count=new int[GOODS];
            for(int i:BAYS)count[i]=address.count(i);
            for(int i=0;i<54;i++){
                int kind=product(i),n=Math.min(count[kind],64);
                shelves.setItem(i,n==0?ItemStack.EMPTY:new ItemStack(item(kind),n));
                count[kind]-=n;
            }
            revision=address.owner.revision();
        }
        @Override public void broadcastChanges(){
            if(revision!=address.owner.revision())read();
            super.broadcastChanges();
        }
        @Override public boolean stillValid(Player p){
            if(!(p instanceof ServerPlayer player)||!address.reachable(player)||!address.f.deposits.available(address)||!address.f.deposits.ready(player))return false;
            var actual=at(address.f,address.pos());
            return actual!=null&&actual.bay==address.bay&&actual.house==address.house;
        }
        @Override public void clicked(int index,int button,ClickType mode,Player who){
            if(!stillValid(who)||mode==ClickType.CLONE||
                mode==ClickType.QUICK_CRAFT&&getQuickcraftType(button)==QUICKCRAFT_TYPE_CLONE)return;
            if(revision!=address.owner.revision()){
                resetQuickCraft();read();broadcastFullState();return;
            }
            // Drop from the player's inventory, never from an independently saved public stack.
            if(mode==ClickType.THROW&&index>=0&&index<54)return;
            var user=(ServerPlayer)who;
            var journal=address.f.deposits;
            var cursor=getCarried().copy();
            int[] before=DepotJournal.snapshot(user,cursor);
            super.clicked(index,button,mode,who);
            for(int i:BAYS){
                int delta=total(i)-address.count(i);
                if(delta==0)continue;
                int[] after=DepotJournal.snapshot(user,getCarried());
                if(!journal.commit(address,user,i,delta,before,after)){
                    DepotJournal.restore(user,after,before);setCarried(cursor);
                    resetQuickCraft();read();broadcastFullState();
                    user.displayClientMessage(new TranslatableComponent("dragonkingdoms.depot.hold"),false);
                    return;
                }
                if(delta<0)address.report(user,-delta);
                read();return; // Each column accepts one item; one click moves only that type.
            }
            journal.moved(user,before,getCarried());
            read();
        }
        @Override public void removed(Player who){
            // Vanilla returns an outstanding cursor to the backpack upon closing.
            if(!(who instanceof ServerPlayer user)){super.removed(who);return;}
            int[] before=DepotJournal.snapshot(user,getCarried());
            super.removed(who);
            address.f.deposits.moved(user,before,ItemStack.EMPTY);
            Provision.route(address.f,user);
        }
        @Override public ItemStack quickMoveStack(Player who,int index){
            var from=getSlot(index);var stack=from.getItem();
            if(stack.isEmpty())return ItemStack.EMPTY;
            var original=stack.copy();
            if(index<54){
                if(!moveItemStackTo(stack,54,90,true))return ItemStack.EMPTY;
            }else{
                int kind=kind(stack);
                if(kind==0)return ItemStack.EMPTY;
                for(int i=0;i<54&&!stack.isEmpty();i++)if(product(i)==kind){
                    var target=getSlot(i);
                    int n=Math.min(stack.getCount(),target.getMaxStackSize()-target.getItem().getCount());
                    if(n<=0)continue;
                    var merged=stack.copy();merged.setCount(target.getItem().getCount()+n);
                    stack.shrink(n);target.set(merged);
                }
                if(stack.getCount()==original.getCount())return ItemStack.EMPTY;
            }
            if(stack.isEmpty())from.set(ItemStack.EMPTY);else from.setChanged();
            return original;
        }
    }
}
