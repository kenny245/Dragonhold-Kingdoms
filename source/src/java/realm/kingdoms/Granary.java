package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
    Granary(){super(Properties.copy(Blocks.BARREL).noLootTable().pushReaction(PushReaction.BLOCK));}
    static Item item(int kind){
        return switch(kind){
            case BREAD->Items.BREAD;case WOOD->Items.OAK_LOG;case ROCK->Items.COBBLESTONE;
            case WHEAT->Items.WHEAT;case SEED->Items.WHEAT_SEEDS;case CARROT->Items.CARROT;
            case POTATO->Items.POTATO;case BEET->Items.BEETROOT;case BEET_SEED->Items.BEETROOT_SEEDS;
            case MELON->Items.MELON_SLICE;case PUMPKIN->Items.PUMPKIN;case CANE->Items.SUGAR_CANE;
            case BERRY->Items.SWEET_BERRIES;
            default->Delight.item(MarketGoods.BY_SLOT.get(kind));
        };
    }
    static boolean known(int kind){
        return kind>0&&kind<GOODS&&kind!=4||MarketGoods.BY_SLOT.containsKey(kind);
    }
    static int kind(ItemStack stack){
        if(stack.isEmpty()||stack.hasTag()||!ItemStack.isSameItemSameTags(stack,new ItemStack(stack.getItem())))return 0;
        for(int i:BAYS)if(stack.is(item(i)))return i;
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if(id==null)return 0;
        var p=MarketGoods.BY_ITEM.get(id.getNamespace().equals("minecraft")?id.getPath():id.toString());
        return p!=null&&stack.is(item(p.slot()))?p.slot():0;
    }
    record Address(Frontier f,Expanse.Stores owner,Bay bay,int house){
        Warehouse store(){return owner.warehouse;}
        int count(int item){return onHand(item,null);}
        int onHand(int item,java.util.UUID viewer){
            return bay.closed()?0:store().at(owner,bay,item)+store().waiting(bay,item,viewer);
        }
        int room(int item){return store().room(owner,bay,item);}
        BlockPos pos(){return BlockPos.of(bay.at);}
        boolean open(){
            return !bay.closed()&&Watch.loaded(f.world,pos(),0)&&f.world.getBlockState(pos()).is(Mint.GRANARY.get());
        }
        boolean reachable(ServerPlayer user){
            return user.level()==f.world&&user.isAlive()&&!user.isRemoved()&&!user.isSpectator()&&
                pos().distToCenterSqr(user.position())<=36&&open()&&
                visible(f.world,user,pos())&&
                f.watch.court.law.grade(user.getUUID(),house,bay.site,f.world.getGameTime())<Justice.EXPEL;
        }
        boolean authorised(ServerPlayer user){return !bay.closed()&&house==0&&f.allowed(user);}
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
            if(b==null||b.closed())continue;
            // Edition 28 introduced titles, but receipts still used held()
            // alone. The title check and physical seals first shipped in 29.
            if(f.ledger.oldDepots>0&&f.ledger.oldDepots<29)
                return new Address(f,r,b,f.sim.held(b.site)?0:r.id);
            int ruler=r.stewardId();
            if(f.sim.ownerOf(b.site)==ruler)return new Address(f,r,b,ruler);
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
            p.displayClientMessage(Component.translatable("dragonkingdoms.depot.sealed"),false);return false;
        }
        var a=at(f,pos);
        if(a==null||!a.reachable(p)){
            p.displayClientMessage(Component.translatable("dragonkingdoms.depot.closed"),true);
            return false;
        }
        var status=a.f.deposits.available(a)?a.f.deposits.status(p):TradeStatus.FROZEN;
        if(status!=TradeStatus.OK){
            p.displayClientMessage(Commerce.recoveryMessage(p,status),false);return false;
        }
        var site=a.f.watch.court.map.sites.get(a.bay.site);
        Component place=site==null?Component.translatable("dragonkingdoms.atlas.realm."+a.house):
            site.key()<Justice.FRONTIER?Component.translatable("dragonkingdoms.atlas.place."+site.key()):
                Component.literal(site.label());
        var title=Component.translatable("dragonkingdoms.depot.title",place,a.store().bays.indexOf(a.bay)+1);
        var viewer=p.getUUID();
        p.displayClientMessage(Component.translatable("dragonkingdoms.depot.stock",a.onHand(BREAD,viewer),a.onHand(WHEAT,viewer),
            a.onHand(WOOD,viewer),a.onHand(ROCK,viewer),a.owner.held(1),a.owner.held(2),a.owner.held(3)),false);
        if(a.store().inherited){
            var note=a.store().estateNote(a.owner);
            p.displayClientMessage(Component.literal(note.render(!p.getLanguage().startsWith("zh"))),false);
        }else if(a.house()==0){
            int[] net=Warehouse.kingdomTotals(a.f.sim);
            p.displayClientMessage(Component.translatable("dragonkingdoms.depot.network",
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
                p.displayClientMessage(net.minecraft.network.chat.Component.literal(line),false);
                int k=a.bay.site;
                var capacity=LocalEconomy.capacity(a.f,k,a.owner,k<Justice.FRONTIER?null:a.f.sim.town(k-Justice.FRONTIER));
                String counts=capacity.farms()+"/"+capacity.mills()+"/"+capacity.forests()+"/"+capacity.quarries();
                String output=market.baked+"/"+market.logged+"/"+market.mined;
                var state=zh?"在产设施（农/磨/林/矿） "+counts+" · 今日合作社产出（粮/木/石） "+output+
                    " · 实交面包累计分拨 "+market.transferred:
                    "Sites (farm/mill/grove/mine) "+counts+" · co-op today (bread/wood/stone) "+output+
                    " · loaves redistributed "+market.transferred;
                p.displayClientMessage(net.minecraft.network.chat.Component.literal(state),false);
            }
            var receipts=a.owner.history();
            for(int i=Math.max(0,receipts.size()-5);i<receipts.size();i++)
                p.displayClientMessage(net.minecraft.network.chat.Component.literal(receipts.get(i)),false);
            if(p.getMainHandItem().isEmpty())Coffer.open(a,p);
            return true;
        }
        p.displayClientMessage(Component.translatable(a.authorised(p)?"dragonkingdoms.depot.hint":"dragonkingdoms.depot.theft"),false);
        return p.openMenu(new SimpleMenuProvider((id,inventory,player)->new Menu(id,inventory,a),title)).isPresent();
    }
    @Override public InteractionResult use(BlockState state,Level world,BlockPos pos,Player who,InteractionHand hand,BlockHitResult hit){
        if(world instanceof ServerLevel w&&who instanceof ServerPlayer user)open(w,user,pos);
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override public void onRemove(BlockState old,Level world,BlockPos pos,BlockState now,boolean moving){
        if(world instanceof ServerLevel w&&!now.is(this)){
            var a=at(Watch.border(w),pos);
            if(a!=null&&!a.f.deposits.held(a.bay.at)){
                int[] cargo=a.store().destroy(a.owner,a.bay);
                for(int i=1;i<cargo.length;i++)if(cargo[i]>0){
                    var stack=new ItemStack(item(i));
                    if(stack.isEmpty())continue;
                    int size=stack.getMaxStackSize();
                    for(int count=cargo[i];count>0;count-=size)
                        popResource(w,pos,new ItemStack(item(i),Math.min(size,count)));
                }
                a.f.changed();
            }
        }
        super.onRemove(old,world,pos,now,moving);
    }
    /**
     * A click executes solely on the server thread. The vanilla inventory,
     * cursor, quick craft and hotbar handlers operate against a private view.
     * Commit its net item movement only, then re-read the authoritative bins.
     * A quote or another player's open chest never owns an independent balance.
     */
    static final int TRAVEL_TARGET=6;
    record Supplies(BlockPos depot,StatusNote note){
        static final Supplies EMPTY=new Supplies(BlockPos.ZERO,StatusNote.EMPTY);
        int grant(){return note.code()==StatusNote.Code.SUPPLY_OFFER?note.a():0;}
    }
    private static boolean stocked(Frontier f,Bay b,int capital){
        if(b.site!=capital||b.closed()||b.custody!=null||f.deposits.held(b.at))return false;
        var at=BlockPos.of(b.at);
        return !f.watch.court.response.unsafe(at)&&(!Watch.loaded(f.world,at,0)||
            f.world.getBlockState(at).is(Mint.GRANARY.get()));
    }
    // Survey a single named bay or pick the nearest with a real surplus for J.
    // Remote readings only guide travel. Issuance checks the open menu in person.
    static Supplies supplyPreview(Frontier f,ServerPlayer p,Address at){
        var m=f.sim;var r=m.realms[0];var stock=r.warehouse;int capital=m.capital(0);
        var closed=new Supplies(BlockPos.ZERO,StatusNote.of(StatusNote.Code.SUPPLY_CLOSED));
        var book=Commerce.existing(f.world);
        if(!f.allowed(p)||!p.getUUID().equals(f.watch.court.book.ruler)||!m.controlsHome(0)||
            p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL||p.isSleeping()||
            stock.inherited||WarAlarm.closed(f.watch,capital)||f.watch.court.response.sealed(capital)||
            !f.deposits.ready(p)||book!=null&&!book.current(p)||at!=null&&!Provision.royalBay(at,p))return closed;
        var hand=p.getOffhandItem();
        int have=hand.is(Items.BREAD)&&kind(hand)==BREAD?hand.getCount():0,room=0;
        for(var stack:p.getInventory().items){
            if(stack.isEmpty())room+=Items.BREAD.getMaxStackSize();
            else if(stack.is(Items.BREAD)&&kind(stack)==BREAD){
                have+=stack.getCount();room+=Math.max(0,stack.getMaxStackSize()-stack.getCount());
            }
        }
        int total=0,available=0;double best=Double.MAX_VALUE;
        Bay target=null;boolean canCollect=false;
        for(var b:stock.bays)if(stocked(f,b,capital)){
            int n=stock.available(r,b,BREAD);
            total+=n;
            if(at!=null&&at.bay()!=b)continue;
            var pos=BlockPos.of(b.at);
            double score=pos.distToCenterSqr(p.position());
            boolean eligible=n>0&&stock.waiting(b,BREAD,p.getUUID())==0;
            if(eligible&&!canCollect||eligible==canCollect&&score<best){
                target=b;best=score;available=n;canCollect=eligible;
            }
        }
        if(target==null)return closed;
        var pos=BlockPos.of(target.at);
        if(stock.waiting(target,BREAD,p.getUUID())>0)return new Supplies(pos,StatusNote.of(StatusNote.Code.SUPPLY_RETURN));
        if(have>=TRAVEL_TARGET)return new Supplies(pos,StatusNote.of(StatusNote.Code.SUPPLY_PACKED));
        if(room==0)return new Supplies(pos,StatusNote.of(StatusNote.Code.SUPPLY_FULL));
        if(available==0)return new Supplies(pos,StatusNote.of(StatusNote.Code.SUPPLY_EMPTY));
        int diners=0;long now=f.world.getGameTime();
        for(var person:f.watch.book.people.at(capital))if(Cooperative.diner(person,now))diners++;
        // An unbound pledge is protected by the national free balance,
        // not by any one bay. Cap the sum before reserving residents' meals.
        int spare=Math.min(Math.min(total,r.grain)-PublicDock.servings(diners),r.fiscal.stressed()?0:r.fiscal.free(m,r,BREAD));
        int grant=Math.min(Math.min(TRAVEL_TARGET-have,room),Math.min(available,spare));
        return new Supplies(pos,grant>0?StatusNote.of(StatusNote.Code.SUPPLY_OFFER,grant,have):
            StatusNote.of(StatusNote.Code.SUPPLY_RESERVE));
    }
    static final class Menu extends AbstractContainerMenu {
        private final Address address;
        private final java.util.UUID viewer;
        private final SimpleContainer shelves=new SimpleContainer(54);
        private long revision=-1;
        static final Item[] TABS={Items.BREAD,Items.RAW_IRON,Items.SPRUCE_LOG,Items.BRICKS,Items.COOKED_SALMON,Items.BOWL};
        private final int[][] layout=new int[TABS.length][54];
        private final int[] shown=new int[SLOTS];
        private final ItemStack[] buttons=new ItemStack[TABS.length];
        private long nonce,supplyNonce;
        private Supplies offer=Supplies.EMPTY;
        boolean serves(Address at){return at==address;}
        private int trip;
        private int page;
        private int product(int slot){return layout[page][slot];}
        private void pages(Inventory inventory){
            // Six navigation buttons occupy only the right edge. The first
            // five staples retain their original six-stack columns.
            for(int row=0;row<6;row++)for(int col=0;col<8;col++)
                layout[0][row*9+col]=BAYS[col<5||row<3?col:col+3];
            int[] next=new int[TABS.length];
            for(var p:MarketGoods.CONFIG.products()){
                int tab=p.group().ordinal();
                if(p.slot()==CANE||p.slot()==BERRY)tab=MarketGoods.Group.FOOD.ordinal();
                if(tab==0||Delight.item(p)==Items.AIR)continue;
                int n=next[tab]++;
                if(n>=16)throw new IllegalStateException("Too many depot products in "+p.group());
                for(int j=0;j<3;j++)layout[tab][n%8+9*(n/8*3+j)]=p.slot();
            }
            boolean en=!(inventory.player instanceof ServerPlayer sp)||!sp.getLanguage().startsWith("zh");
            for(int i=0;i<TABS.length;i++){
                var code=StatusNote.Code.valueOf("DEPOT_"+MarketGoods.Group.values()[i].name());
                buttons[i]=i>0&&next[i]==0?ItemStack.EMPTY:new ItemStack(TABS[i])
                    .setHoverName(Component.literal(StatusNote.of(code).render(en)));
            }
        }
        Menu(int id,Inventory inventory,Address a){
            super(MenuType.GENERIC_9x6,id);
            address=a;viewer=inventory.player.getUUID();pages(inventory);
            if(inventory.player instanceof ServerPlayer user&&Provision.royalBay(a,user)){
                showSupply(user);
                nonce=ParleyWire.token();
                trip=Provision.signable(a,user);
                if(trip>0){
                    showCart(user);
                    user.displayClientMessage(Component.translatable("dragonkingdoms.depot.receive_help"),false);
                }
            }
            for(int n=0;n<54;n++){
                int slot=n;
                addSlot(new Slot(shelves,n,8+n%9*18,18+n/9*18){
                    @Override public boolean mayPickup(Player who){return product(slot)>0;}
                    @Override public boolean mayPlace(ItemStack stack){return product(slot)>0&&kind(stack)==product(slot);}
                    @Override public int getMaxStackSize(){
                        int k=product(slot);
                        if(k==0)return 0;
                        int room=a.room(k)+shown[k]-total(k);
                        return Math.max(0,Math.min(new ItemStack(item(k)).getMaxStackSize(),room+getItem().getCount()));
                    }
                });
            }
            for(int row=0;row<3;row++)for(int x=0;x<9;x++)
                addSlot(new Slot(inventory,9+row*9+x,8+x*18,140+row*18));
            for(int x=0;x<9;x++)addSlot(new Slot(inventory,x,8+x*18,198));
            read();
        }
        private void showCart(ServerPlayer user){
            var farm=address.f().sim.realms[0].outfarm;
            var freight=StatusNote.of(StatusNote.Code.FARM_WAIT,trip,farm.foodAboard,farm.woodAboard,farm.rockAboard);
            var from=Component.translatable("dragonkingdoms.atlas.place."+farm.district);
            action(1,CivicWire.DepotAct.RECEIVE,from.append(" · ").append(freight.render(!user.getLanguage().startsWith("zh"))),
                "dragonkingdoms.depot.accept");
        }
        private void showSupply(ServerPlayer user){
            offer=supplyPreview(address.f(),user,address);
            supplyNonce=offer.grant()>0?ParleyWire.token():0;
            var label=Component.literal(offer.note().render(!user.getLanguage().startsWith("zh")));
            if(supplyNonce!=0)action(0,CivicWire.DepotAct.SUPPLY,label,"dragonkingdoms.depot.supply");
            else buttons[0].setHoverName(Component.translatable("dragonkingdoms.depot.food_status",label));
        }
        private void action(int tab,CivicWire.DepotAct act,Component label,String instruction){
            var stack=buttons[tab];
            if(stack.isEmpty())return;
            stack.setHoverName(Component.empty().append(label).withStyle(net.minecraft.ChatFormatting.GREEN));
            stack.getOrCreateTag().putLong("DragonholdOrder",act==CivicWire.DepotAct.SUPPLY?supplyNonce:nonce);
            stack.getOrCreateTag().putInt("DragonholdAction",act.ordinal());
            var lore=new net.minecraft.nbt.ListTag();
            lore.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.translatable(instruction))));
            stack.getOrCreateTagElement("display").put("Lore",lore);
        }
        void authorize(ServerPlayer player,CivicWire.DepotRequest q){
            boolean supply=q.action()==CivicWire.DepotAct.SUPPLY;
            if(q.menu()!=containerId||q.token()==0||q.token()!=(supply?supplyNonce:nonce)||
                player.containerMenu!=this||!viewer.equals(player.getUUID())||!stillValid(player)||
                !getCarried().isEmpty()||!Provision.royalBay(address,player))return;
            resetQuickCraft();
            StatusNote result;
            if(supply){
                supplyNonce=0;
                result=address.f().deposits.commitProtectedSupply(address,player,offer)?
                    StatusNote.of(StatusNote.Code.SUPPLY_DONE,offer.grant(),offer.note().b()+offer.grant()):
                    StatusNote.of(StatusNote.Code.SUPPLY_CHANGED);
            }else{
                nonce=0;
                result=Provision.signOutfarm(address,player,trip)?
                    StatusNote.of(StatusNote.Code.FARM_RECEIVED,trip):StatusNote.of(StatusNote.Code.FARM_CHANGED);
            }
            player.displayClientMessage(Component.literal(result.render(!player.getLanguage().startsWith("zh"))),false);
            pages(player.getInventory());
            if(Provision.royalBay(address,player)){
                showSupply(player);
                if(nonce!=0&&trip>0&&Provision.signable(address,player)==trip)showCart(player);
            }
            read();broadcastFullState();
        }
        private int total(int kind){
            int n=0;
            for(int i=0;i<54;i++)if(product(i)==kind)n+=shelves.getItem(i).getCount();
            return n;
        }
        private void read(){
            java.util.Arrays.fill(shown,0);
            for(int i=0;i<54;i++){
                int k=product(i);
                if(k==0){
                    shelves.setItem(i,i%9==8?buttons[i/9].copy():ItemStack.EMPTY);
                    continue;
                }
                var stack=new ItemStack(item(k));
                int n=Math.min(address.onHand(k,viewer)-shown[k],stack.getMaxStackSize());
                stack.setCount(n);shelves.setItem(i,n==0?ItemStack.EMPTY:stack);
                shown[k]+=n;
            }
            // Put overflow totals on the tab, never on a withdrawable
            // item: renaming even one bowl would change its stack identity.
            var overflow=new net.minecraft.nbt.ListTag();
            for(int k=1;k<SLOTS;k++)if(shown[k]>0){
                int n=address.onHand(k,viewer);
                if(n<=shown[k])continue;
                var line=Component.empty().append(new ItemStack(item(k)).getHoverName()).append(" × "+n);
                overflow.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(line)));
            }
            if(!overflow.isEmpty()){
                var display=shelves.getItem(page*9+8).getOrCreateTagElement("display");
                var lines=display.getList("Lore",net.minecraft.nbt.Tag.TAG_STRING);
                lines.addAll(overflow);display.put("Lore",lines);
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
            if(index>=0&&index<54&&product(index)==0){
                if(index%9==8&&mode==ClickType.PICKUP&&!buttons[index/9].isEmpty()){
                    resetQuickCraft();page=index/9;read();
                }
                broadcastFullState();return;
            }
            // Drop from the player's inventory, never from an independently saved public stack.
            if(mode==ClickType.THROW&&index>=0&&index<54)return;
            var user=(ServerPlayer)who;
            var journal=address.f.deposits;
            var cursor=getCarried().copy();
            int[] before=DepotJournal.snapshot(user,cursor);
            // The column is a window onto the bin. A fourth bowl or a
            // fourth stack of eggs must fit even when no display slot is free.
            boolean shift=index>=54&&index<90&&mode==ClickType.QUICK_MOVE;
            boolean hand=index>=0&&index<54&&mode==ClickType.PICKUP&&!cursor.isEmpty()&&
                product(index)==kind(cursor)&&getSlot(index).getItem().getCount()>=cursor.getMaxStackSize();
            if(shift||hand){
                var stack=shift?getSlot(index).getItem():getCarried();
                int kind=kind(stack);
                if(kind==0||stack.getCount()>stack.getMaxStackSize())return;
                int tab=tab(kind);
                if(tab<0)return;
                resetQuickCraft();page=tab;
                int n=Math.min(hand&&button==1?1:stack.getCount(),address.room(kind));
                if(n>0){
                    stack.shrink(n);
                    int[] after=DepotJournal.snapshot(user,getCarried());
                    if(!journal.commit(address,user,kind,n,before,after)){
                        DepotJournal.restore(user,after,before);setCarried(cursor);
                        user.displayClientMessage(Component.translatable("dragonkingdoms.depot.hold"),false);
                    }else if(shift)getSlot(index).setChanged();
                }
                read();broadcastFullState();return;
            }
            super.clicked(index,button,mode,who);
            for(int i=1;i<SLOTS;i++){
                int delta=total(i)-shown[i];
                if(delta==0)continue;
                int[] after=DepotJournal.snapshot(user,getCarried());
                if(!journal.commit(address,user,i,delta,before,after)){
                    DepotJournal.restore(user,after,before);setCarried(cursor);
                    resetQuickCraft();read();broadcastFullState();
                    user.displayClientMessage(Component.translatable("dragonkingdoms.depot.hold"),false);
                    return;
                }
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
            int pending=0;
            for(var lot:address.store().inbox)if(lot.bay()==address.bay.at&&viewer.equals(lot.sender()))pending+=lot.count();
            if(pending>0)user.displayClientMessage(Component.literal(StatusNote.of(StatusNote.Code.DEPOT_PENDING,pending)
                .render(!user.getLanguage().startsWith("zh"))),true);
            Provision.route(address.f,user);
        }
        private int tab(int kind){
            for(int i=0;i<layout.length;i++)for(int k:layout[i])if(k==kind)return i;
            return -1;
        }
        @Override public ItemStack quickMoveStack(Player who,int index){
            if(index<0||index>=54||product(index)==0)return ItemStack.EMPTY;
            var from=getSlot(index);var stack=from.getItem();
            if(stack.isEmpty())return ItemStack.EMPTY;
            var original=stack.copy();
            if(!moveItemStackTo(stack,54,90,true))return ItemStack.EMPTY;
            if(stack.isEmpty())from.set(ItemStack.EMPTY);else from.setChanged();
            return original;
        }
    }
}
