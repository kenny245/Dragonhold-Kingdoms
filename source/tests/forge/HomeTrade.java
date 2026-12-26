package realm.kingdoms;

import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.decoration.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.entity.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

/** A displaced, unbuilt meeting point. The second desk is exactly on its
 * corner. Only the fixture places blocks or assigns workplace memories. */
final class HomeTrade {
    private static final Site SEAT=new Site(0,0,-300,Scenario.Y,-300,0);
    private static final BlockPos FIRST=new BlockPos(1,Scenario.Y,1),SECOND=new BlockPos(3,Scenario.Y,3);
    private static final GlobalPos BED=GlobalPos.of(Level.OVERWORLD,new BlockPos(0,Scenario.Y,3));
    private final Path save=Path.of(System.getProperty("check.sandbox"),"shopper.nbt");
    private final Scenario s;
    private final Scenario.Traveller p;
    private final ServerLevel w;
    private final CounterMarket market;
    private HomeTrade(Scenario s)throws Exception{
        this.s=s;s.reset();w=s.w;p=s.hero;market=Commerce.market(w);
        s.watch.chart.sites=List.of(SEAT);
        s.c.map.sites.clear();
        s.c.map.sites.put(0,new Justice.Place(0,0,SEAT.x(),SEAT.z(),SEAT.label()));
        s.pos(1,0);
    }
    static void run(Scenario s,String phase)throws Exception{
        var scene=new HomeTrade(s);
        if(phase.equals("homeTradeBack"))scene.reopen();else scene.visit();
        say("HOME "+phase+" PASS checks="+s.checks+" wallet="+scene.wallet()+" receipts="+scene.market.book.sequence);
    }
    private long wallet(){return new Tray(p).total();}
    private int count(Item item){return new Tray(p).amount(new ItemStack(item));}
    private void claim(BlockPos pos){
        s.ok(w.getPoiManager().take(t->t.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.CARTOGRAPHER),(t,point)->pos.equals(point),pos,1).isPresent(),"claim table "+pos);
    }
    private Villager worker(BlockPos pos){
        var v=s.add(EntityType.VILLAGER,pos.getX()-1,pos.getZ());
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.CARTOGRAPHER));
        v.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,pos));
        v.setVillagerXp(23);s.deal(v).increaseUses();
        return v;
    }
    private ItemFrame frame(BlockPos pos,Direction side,boolean glow){
        var frame=glow?new GlowItemFrame(w,pos.relative(side),side):new ItemFrame(w,pos.relative(side),side);
        s.ok(frame.survives()&&w.addFreshEntity(frame),"vanilla frame placement at "+pos);
        return frame;
    }
    private static boolean click(ServerPlayer p,BlockPos at){
        var hit=new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false);
        var event=new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,at,hit);
        MinecraftForge.EVENT_BUS.post(event);
        if(!event.isCanceled())p.serverLevel().getBlockState(at).use(p.serverLevel(),p,InteractionHand.MAIN_HAND,hit);
        return event.isCanceled();
    }
    private boolean click(BlockPos at,boolean sneak){
        p.setShiftKeyDown(sneak);
        boolean handled=click(p,at);
        if(!handled){
            s.ok(p.containerMenu instanceof CartographyTableMenu,"vanilla table menu");
            p.closeContainer();
        }
        p.setShiftKeyDown(false);
        return handled;
    }
    static void privateChest(ServerLevel w,BlockPos at){
        w.setBlock(at,Blocks.CHEST.defaultBlockState(),Masonry.FLAGS);
        var chest=(ChestBlockEntity)w.getBlockEntity(at);
        chest.setItem(2,new ItemStack(Items.EMERALD,13));chest.setChanged();
    }
    static int hint(Watch watch,BlockPos at){
        var atlas=new Gazette(false,watch.chart.sites,0,0,0,"","",false);
        return Counters.identify(atlas,watch.frontier==null?null:watch.frontier.sim,at,watch.world.getBlockState(at));
    }
    static boolean opensChest(ServerPlayer p,BlockPos at){
        p.setShiftKeyDown(false);
        if(click(p,at)||!(p.containerMenu instanceof ChestMenu menu))return false;
        var stack=menu.getSlot(2).getItem();
        p.closeContainer();
        var chest=(ChestBlockEntity)p.serverLevel().getBlockEntity(at);
        return stack.is(Items.EMERALD)&&stack.getCount()==13&&chest.countItem(Items.EMERALD)==13&&
            !chest.getPersistentData().contains("DragonholdDiscovery")&&Counters.find(p,at)==null;
    }
    private void unstaffed(Site site,Blueprint.Bed bed,Block station){
        var at=site.at(bed.jobX(),bed.floor()+1,bed.jobZ());
        s.ok(Watch.loaded(w,at,1),"fixture desk in arena");
        s.pos(at.getX(),at.getZ()+1);
        w.setBlock(at,station.defaultBlockState(),Masonry.FLAGS);
        var counter=Counters.find(p,at);
        s.ok(hint(s.watch,at)==Goods.profession(bed.job())&&counter!=null&&counter.merchant()==null&&
            market.open(p,at,counter).status()==CLOSED&&click(p,at),
            "original unstaffed desk stays closed "+at);
        privateChest(w,at);
        s.ok(opensChest(p,at)&&market.session(p)==null&&hint(s.watch,at)==0,"private chest takes ordinary click "+at);
    }
    private void legacyDesks()throws Exception{
        // Index just the two occupied fixture chunks, without generating either settlement.
        var fort=new Site(1,0,0,Scenario.Y-1,0,0);
        var port=new Site(9,0,0,Scenario.Y-1,0,0);
        var librarian=Blueprint.forSite(fort).beds.get(0);
        var cartographer=Blueprint.forSite(port).beds.get(0);
        var atlas=s.watch.chart;
        var field=Site.Atlas.class.getDeclaredField("byChunk");field.setAccessible(true);
        @SuppressWarnings("unchecked") var index=(Map<Long,Site>)field.get(atlas);
        long a=ChunkPos.asLong(librarian.jobX()>>4,librarian.jobZ()>>4);
        long b=ChunkPos.asLong(cartographer.jobX()>>4,cartographer.jobZ()>>4);
        s.ok(a!=b&&!index.containsKey(a)&&!index.containsKey(b),"unused fixture chunks");
        var saved=atlas.sites;atlas.sites=List.of(fort,port);
        index.put(a,fort);index.put(b,port);
        unstaffed(fort,librarian,Blocks.LECTERN);
        unstaffed(port,cartographer,Blocks.CARTOGRAPHY_TABLE);
        index.remove(a);index.remove(b);atlas.sites=saved;
        var town=new Expanse.Town();
        town.id=1;town.builder=town.occupier=1;town.base=Scenario.Y-1;town.surveyed=true;town.stage=town.made=2;
        var prior=s.watch.frontier;boolean recording=atlas.recording;
        s.watch.frontier=new Frontier(s.watch,w,new Ledger());
        s.watch.frontier.sim.towns.add(town);
        unstaffed(Charter.base(town),Charter.plan(town).homes.get(0).home(),Blocks.COMPOSTER);
        s.watch.frontier=prior;atlas.recording=recording;s.pos(1,0);
        say("HOME legacy capital, independent site and border household: CLOSED desk, vanilla chest with 13 emeralds");
    }
    private void plain(BlockPos at){
        s.ok(!HomeCounter.marked(w,SEAT,at)&&Counters.find(p,at)==null&&!click(at,false),"unmarked table "+at);
    }
    private TradeView open(BlockPos at){
        var counter=Counters.find(p,at);
        s.ok(counter!=null&&counter.site()==0&&counter.stall()==0&&counter.origin()==0&&counter.owner()==0&&
            counter.services()==Goods.CARTOGRAPHER,"posted map shop "+counter);
        var result=market.open(p,at,counter);
        s.ok(result.status()==OK&&result.view()!=null,"open at "+at+" "+result.status());
        return result.view();
    }
    private static int index(TradeView v,String id){
        for(int i=0;i<v.rows().size();i++)if(v.rows().get(i).id().equals(id))return i;
        throw new AssertionError("Missing item "+id);
    }
    private void trade(BlockPos at,String id,int lots,TradeStatus expected,Runnable before){
        var quote=open(at);
        var request=new TradeView.Request(quote.session(),quote.token(),index(quote,id),lots);
        var tray=new Tray(p);long sequence=market.book.sequence;
        var stock=Map.copyOf(market.book.stock.entries());
        before.run();
        var result=market.act(p,request,Counters.find(p,at));
        s.ok(result.status()==expected,"expected "+expected+" got "+result.status()+" for "+id);
        boolean paid=expected==SOLD||expected==BOUGHT||expected==EXCHANGED;
        if(!paid)s.ok(tray.matches(p)&&stock.equals(market.book.stock.entries()),"no failed transfer");
        market.act(p,request,Counters.find(p,at));
        s.ok(market.book.sequence==sequence+(paid?1:0),"receipt after duplicate "+id);
    }
    private void reject(TradeStatus status,Runnable before){trade(FIRST,"sell_paper",1,status,before);}
    private void original(Villager v){
        var brain=v.getBrain();
        s.ok(v.getVillagerXp()==23&&v.getOffers().size()==1&&v.getOffers().get(0).getUses()==1&&
            v.getVillagerData().getProfession()==VillagerProfession.CARTOGRAPHER&&
            brain.getMemory(MemoryModuleType.HOME).orElseThrow().equals(BED)&&
            brain.getMemory(MemoryModuleType.JOB_SITE).orElseThrow().equals(GlobalPos.of(Level.OVERWORLD,FIRST))&&
            v.getPersistentData().isEmpty(),"unchanged villager records and memories");
    }
    // Use the actual workstation lookup and server quote, with no chart or player save.
    private Set<String> originalMenu(VillagerProfession job,Block station){
        w.setBlock(FIRST,station.defaultBlockState(),3);
        var v=worker(FIRST);
        v.setVillagerData(v.getVillagerData().setProfession(job));
        s.c.map.homeShops.put(FIRST,v.getUUID());
        try{
            var c=Counters.find(p,FIRST);
            s.ok(c!=null&&c.merchant()==v&&c.posting()==null,"original keeper at "+station);
            var result=market.open(p,FIRST,c);
            s.ok(result.status()==OK&&result.view().keeper().equals(v.getName().getString()),"keeper header");
            var ids=new HashSet<String>();
            for(var row:result.view().rows())ids.add(row.id());
            return ids;
        }finally{
            market.close(p.getUUID());
            s.c.map.homeShops.remove(FIRST);v.discard();
        }
    }
    private void visit()throws Exception{
        legacyDesks();
        var farm=originalMenu(VillagerProfession.FARMER,Blocks.COMPOSTER);
        var butcher=originalMenu(VillagerProfession.BUTCHER,Blocks.SMOKER);
        s.ok(farm.contains("sell_carrot")&&farm.contains("buy_bread")&&!farm.contains("sell_beef")&&
            butcher.contains("sell_beef")&&butcher.contains("buy_cooked_beef")&&!butcher.contains("sell_carrot"),
            "different professions use different catalogues at the same address");
        BlockPos outside=SECOND.south();
        for(var pos:List.of(FIRST,SECOND,outside))w.setBlock(pos,Blocks.CARTOGRAPHY_TABLE.defaultBlockState(),3);
        plain(FIRST);
        var chart=new ItemStack(Mint.CHART.get());
        var far=frame(outside,Direction.UP,false);far.setItem(chart);plain(outside);
        w.setBlock(FIRST.south(2),Blocks.STONE.defaultBlockState(),3);
        var nearby=frame(FIRST.south(2),Direction.NORTH,false);nearby.setItem(chart);plain(FIRST);nearby.discard();
        var sign=frame(FIRST,Direction.SOUTH,false);plain(FIRST);
        sign.setItem(new ItemStack(Items.PAPER).setHoverName(Component.literal("商路图")));plain(FIRST);
        sign.setItem(chart);
        s.watch.chart.sites=List.of();
        s.ok(Counters.find(p,FIRST)==null&&!HomeCounter.marked(w,null,FIRST)&&!click(FIRST,false),"no meeting point");
        s.watch.chart.sites=List.of(SEAT);
        s.ok(HomeCounter.marked(w,SEAT,FIRST)&&click(FIRST,false)&&market.session(p)==null,"marked, unstaffed");
        var vendor=worker(FIRST);var brain=vendor.getBrain();
        var bed=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH);
        w.setBlock(BED.pos().north(),bed.setValue(BedBlock.PART,BedPart.FOOT),2);
        w.setBlock(BED.pos(),bed.setValue(BedBlock.PART,BedPart.HEAD),2);
        s.ok(w.getPoiManager().take(t->t.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME),(t,point)->BED.pos().equals(point),BED.pos(),1).isPresent(),"claimed bed");
        brain.setMemory(MemoryModuleType.HOME,BED);
        s.ok(Counters.find(p,FIRST).merchant()==null,"memory alone cannot claim a free table");
        claim(FIRST);
        var offer=vendor.getOffers().get(0).createTag();
        s.ok(!click(FIRST,true),"sneaking keeps table menu");
        s.ok(!s.interact(vendor).isCanceled(),"villager interaction untouched");
        vendor.setTradingPlayer(p);vendor.openTradingScreen(p,vendor.getDisplayName(),1);
        s.ok(p.containerMenu instanceof MerchantMenu&&Counters.find(p,FIRST).merchant()==null,"vanilla trade takes priority");
        p.closeContainer();
        say("HOME plain, empty, forgery, wrong support, missing seat, outside, original menus PASS");
        var inv=p.getInventory();
        for(int i=0;i<4;i++)inv.items.set(i,new ItemStack(Items.PAPER,64));
        inv.items.set(4,new ItemStack(Items.PAPER,56));inv.items.set(5,new ItemStack(Items.FEATHER,64));
        reject(CLOSED,()->sign.setItem(ItemStack.EMPTY));plain(FIRST);sign.setItem(chart);
        reject(CHANGED,()->{sign.setItem(ItemStack.EMPTY);sign.setItem(chart);});
        reject(CHANGED,()->{sign.discard();frame(FIRST,Direction.WEST,true).setItem(chart);});
        reject(CLOSED,()->w.setBlock(FIRST,Blocks.OAK_PLANKS.defaultBlockState(),3));
        w.setBlock(FIRST,Blocks.CARTOGRAPHY_TABLE.defaultBlockState(),3);claim(FIRST);
        reject(CHANGED,()->{
            w.setBlock(FIRST,Blocks.OAK_PLANKS.defaultBlockState(),3);
            w.setBlock(FIRST,Blocks.CARTOGRAPHY_TABLE.defaultBlockState(),3);claim(FIRST);
        });
        reject(CLOSED,()->brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,SECOND)));
        brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,FIRST));
        reject(CLOSED,()->brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.NETHER,FIRST)));
        brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,FIRST));
        brain.setMemory(MemoryModuleType.HOME,GlobalPos.of(Level.OVERWORLD,outside));
        vendor.moveTo(-17.5,Scenario.Y,1.5,0,0);
        open(FIRST);
        s.ok(market.session(p).counter().merchant()==vendor,"distant keeper with an out-of-town bed");
        brain.eraseMemory(MemoryModuleType.HOME);
        open(FIRST);
        vendor.moveTo(.5,Scenario.Y,1.5,0,0);
        brain.setMemory(MemoryModuleType.HOME,BED);
        reject(RESTING,()->vendor.startSleeping(BED.pos()));vendor.stopSleeping();
        var alarm=new Response.Scene();alarm.local=alarm.bell=true;alarm.gate=0;alarm.ends=s.c.time()+50;
        reject(ALARM,()->s.c.response.alarms.add(alarm));s.c.response.alarms.clear();
        reject(ADULT,()->vendor.setAge(-100));vendor.setAge(0);
        reject(CLOSED,()->vendor.moveTo(4.5,Scenario.Y,1.5,0,0));vendor.moveTo(.5,Scenario.Y,1.5,0,0);
        reject(DISTANCE,()->s.pos(9,0));s.pos(1,0);
        // Crossing the age boundary rebuilds the villager brain.
        var next=worker(SECOND);
        reject(CLOSED,()->next.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,FIRST)));
        next.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,SECOND));
        reject(CHANGED,()->{
            vendor.getBrain().eraseMemory(MemoryModuleType.JOB_SITE);
            next.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,FIRST));
        });
        next.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,SECOND));
        vendor.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(Level.OVERWORLD,FIRST));
        s.ok(wallet()==0&&count(Items.PAPER)==312&&market.book.recent.isEmpty(),"all denials preserve stock and wallet");
        s.ok(market.book.stock.destination(vendor.getUUID()).equals(vendor.getUUID())&&
            !market.book.stock.traders.containsKey(next.getUUID()),"a rejected click never transfers the shop to the temporary claimant");
        say("HOME detach, repost, replace frame/table/worker, age, seat boundary, bed-independent job PASS");
        trade(FIRST,"sell_paper",12,SOLD,()->{});
        trade(FIRST,"sell_feather",8,SOLD,()->{});
        s.ok(wallet()==104&&count(Items.PAPER)==24&&count(Items.FEATHER)==0,"zero to 104 copper");
        trade(FIRST,"mint_silver",1,EXCHANGED,()->{});
        s.ok(count(Mint.SILVER.get())==1&&wallet()==104,"denomination exchange");
        trade(FIRST,"chart",1,BOUGHT,()->{});
        s.ok(wallet()==88&&count(Mint.CHART.get())==1,"bought route chart");
        claim(SECOND);
        var frame=frame(SECOND,Direction.UP,false);
        inv.selected=inv.findSlotMatchingItem(chart);
        s.ok(frame.interact(p,InteractionHand.MAIN_HAND).consumesAction()&&count(Mint.CHART.get())==0,"display purchased chart");
        stock();original(vendor);
        s.ok(offer.equals(vendor.getOffers().get(0).createTag()),"original offer unchanged");
        var player=p.saveWithoutId(new CompoundTag());
        player.putUUID("Vendor",vendor.getUUID());player.putUUID("Second",next.getUUID());
        NbtIo.writeCompressed(player,save.toFile());
    }
    private void stock(){
        var first=open(FIRST);
        s.ok(first.rows().get(index(first,"sell_paper")).left()==0&&first.rows().get(index(first,"chart")).left()==5,
            "first keeper retains used allowance and stock");
        trade(FIRST,"sell_paper",1,STOCK,()->{});
        var view=open(SECOND);
        s.ok(view.rows().get(index(view,"sell_paper")).left()==12&&view.rows().get(index(view,"chart")).left()==6,
            "second cartographer has independent supplies and purchasing limits");
        s.ok(market.book.recent.size()==4&&market.book.recent.stream().allMatch(r->r.site()==0&&r.stall()==0&&
            r.origin()==0&&r.owner()==0&&!r.relief())&&wallet()==88&&count(Items.PAPER)==24,"accounting");
        say("HOME 312 paper + 64 feathers: wallet 0 -> 104 -> 1 silver 4 copper -> 88, chart stock 5, bids 0");
    }
    private void reopen()throws Exception{
        var player=NbtIo.readCompressed(save.toFile());
        p.load(player);
        UUID first=player.getUUID("Vendor"),second=player.getUUID("Second");
        // The synchronous GameTest arena loads terrain without dispatching
        // its saved entity sections. Both desks belong to this same chunk.
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(PersistentEntitySectionManager<?>)field.get(w);
            manager.updateChunkStatus(new ChunkPos(FIRST),Visibility.TICKING);
            long limit=System.nanoTime()+9_000_000_000L;
            s.server.managedBlock(()->{
                manager.tick();
                return w.getEntity(first)!=null&&w.getEntity(second)!=null||System.nanoTime()>limit;
            });
        }
        s.ok(w.getEntity(first) instanceof Villager&&w.getEntity(second) instanceof Villager,"original villagers restored");
        s.ok(market.book.recover(p,s.c)==OK&&market.book.pending.isEmpty(),"settlement read once");
        original((Villager)w.getEntity(first));
        var desk=Counters.find(p,FIRST);var other=Counters.find(p,SECOND);
        s.ok(desk!=null&&desk.merchant()==w.getEntity(first)&&other!=null&&other.merchant()==w.getEntity(second),
            "both tables, frames and POIs restored "+desk+" / "+other);
        stock();
    }
}
