package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

/** One real survey and departure. Stop once inside each phase, then reopen the finished town. */
final class BorderChecks {
    private final WorldChecks x;
    private final Expanse.Town t;
    private final Charter plan;
    private final Site site;
    private final TownTrade trade;
    private final Map<UUID,Villager> observed=new HashMap<>();
    private final Path checkpoint=Path.of(System.getProperty("check.sandbox"),"border.txt");

    private static void depart(WorldChecks x,int h){
        var f=x.f;var m=f.sim;
        x.verify(m.continent&&m.towns.isEmpty()&&Expanse.Town.latest(h)==1,"fresh continental sample");
        if(f.geo.scouting)x.sample(100000);
        int loaded=x.w.getChunkSource().getLoadedChunksCount();
        // Isolate this launch and supply the public treasury. Ordinary progression still pays each phase.
        var r=m.realms[h];r.next=0;r.grain=r.wood=r.stone=300;
        x.verify(m.send(f.geo,r,f.ledger::reserved),"real departure "+h);
        for(var q:m.realms)q.next=q.nextMission=1000;
        var town=m.town(1);
        for(int i=0;i<100&&town.stage<6;i++){
            x.clock(Expanse.PERIOD);m.advance(f.geo,f.ledger::reserved,false);
        }
        x.verify(town.layout==1&&town.stage==6&&town.virgin()&&town.residents>=6&&m.completed==1&&
                x.w.getChunkSource().getLoadedChunksCount()==loaded,"funded remotely, nothing built");
        f.reserve();x.watch.court.map.refresh();
        for(int attempt=0;attempt<8&&!town.surveyed;attempt++){
            int key=town.tile();
            x.visit(town);x.finishDecoration();
            for(int i=0;i<160&&key==town.tile()&&!town.surveyed&&!town.frozen;i++){
                x.clock(1);f.buildNext(x.w.getGameTime());
            }
        }
        x.verify(town.surveyed&&town.layout==1&&r.launches==1,"survey and any reroutes keep the charter");
    }
    private BorderChecks(WorldChecks x,int h,int step)throws Exception{
        this.x=x;
        if(step==1)depart(x,h);
        t=x.f.sim.town(1);site=Charter.base(t);plan=Charter.plan(t);
        x.verify(t.builder==h&&t.layout==1&&t.stage==6&&!t.invalidWork(),"same issued layout");
        trade=new TownTrade(x);
        if(step>1){
            x.verify(Files.readString(checkpoint).equals(snapshot()),"exact disk cursor, flag and roster "+snapshot());
            x.visit(t);x.finishDecoration();
            // The holding straddles a world chunk corner. Rotating the asymmetric
            // [-2,1] chunk offsets like local blocks loses the negative edge.
            var center=new BlockPos(t.x,t.base+1,t.z);
            for(int a=-2;a<2;a++)for(int b=-2;b<2;b++)CityChecks.restore(x,center.offset(16*a,0,16*b),null);
            if(Files.isRegularFile(trade.inventory))trade.restore();
        }
        x.w.setDayTime(2000);
    }
    private String snapshot(){
        String s=t.id+" "+t.x+" "+t.z+" "+t.azimuth+" "+t.base+" "+t.made+" "+t.cursor+" "+
            t.spent+" "+t.seal+" "+t.occupier+" "+t.frozen+" "+t.hold;
        for(int i=0;i<6;i++)s+=" "+x.watch.book.household(t.id,i);
        return s;
    }
    private BlockPos at(Charter.Task task){return site.at(task.x(),task.y(),task.z());}
    private void tick(){
        x.clock(1);x.f.buildNext(x.w.getGameTime());
        if(t.hold==Expanse.OBSTRUCTED||x.w.getGameTime()%4==0)x.moveWorkers(t);
        if(x.w.getGameTime()%20==0)x.f.workers.clear();
    }
    private void build(int phase,boolean halfway){
        var tasks=plan.phases.get(phase);
        int goal=halfway?tasks.size()/2:tasks.size();
        for(int i=0;i<3200&&t.made<phase&&t.cursor<goal;i++)tick();
        say("Border "+t.name+" phase="+phase+" at="+t.x+","+t.base+","+t.z+" cursor="+
            t.cursor+"/"+tasks.size()+" made="+t.made+" hold="+t.hold+" "+t.reason);
        x.verify(!t.frozen&&(halfway?t.made==phase-1&&t.cursor>=goal&&t.cursor<tasks.size():
            t.made==phase&&t.cursor==0),"phase "+phase+" "+t.delayReason());
        x.verify(t.facilities()==t.made,"only finished districts serve visitors");
    }
    private ChestBlockEntity chest(BlockPos pos){
        if(x.w.getBlockEntity(pos) instanceof ChestBlockEntity box)return box;
        throw new AssertionError("Missing real chest "+pos);
    }
    private void putBox(BlockPos pos,BlockState state,int gems){
        x.verify(x.w.isEmptyBlock(pos),"free space for a private chest "+pos);
        Frontier.touched(x.w,pos,x.w.getBlockState(pos),false);
        x.verify(x.w.setBlock(pos,state,Masonry.FLAGS),"placed chest "+pos);
        chest(pos).setItem(0,new ItemStack(Items.EMERALD,gems));chest(pos).setChanged();
        x.f.ledger.claims.finish(x.w);
    }
    private void verifyBox(BlockPos pos,int slots,int gems){
        var state=x.w.getBlockState(pos);
        var menu=ChestBlock.getContainer((ChestBlock)state.getBlock(),state,x.w,pos,false);
        x.verify(x.f.ledger.claims.at(x.w,pos)&&menu!=null&&menu.getContainerSize()==slots&&
            menu.countItem(Items.EMERALD)==gems,"private chest remains openable at "+pos);
    }
    private void removeBox(BlockPos pos){
        Frontier.touched(x.w,pos,x.w.getBlockState(pos),true);
        chest(pos).clearContent();x.w.removeBlock(pos,false);x.f.ledger.claims.finish(x.w);
        x.verify(!x.f.ledger.claims.at(x.w,pos),"released chest site "+pos);
    }
    /** In the Stag charter, phase six supports a stair one block above a
     * private chest. A top slab on the same route still permits opening. */
    private void lids(boolean resume){
        var pos=site.at(-8,1,-3);var underSlab=site.at(-6,1,-20);
        var tasks=plan.phases.get(6);
        var beam=tasks.stream().filter(a->at(a).equals(pos.above())&&a.state().is(Blocks.OAK_LOG)).findFirst().orElseThrow();
        int cursor=tasks.indexOf(beam);
        if(!resume){
            x.verify(t.made==5&&t.cursor==0,"sixth stage has not started");
            putBox(pos,Blocks.CHEST.defaultBlockState().rotate(site.rotation()),13);
            putBox(underSlab,Blocks.TRAPPED_CHEST.defaultBlockState(),4);
            for(int i=0;i<3200&&!t.frozen&&t.made==5&&t.cursor<=cursor;i++)tick();
        }
        x.verify(t.frozen&&t.hold==Expanse.PRIVATE&&t.made==5&&t.cursor==cursor&&x.w.isEmptyBlock(pos.above()),
            "hold at stair support "+pos.above()+" actual="+t.cursor+" expected="+cursor);
        x.verify(x.w.getBlockState(underSlab.above()).is(Blocks.STONE_BRICK_SLAB),"nonblocking slab built");
        verifyBox(underSlab,27,4);verifyBox(pos,27,13);
        if(!resume)return;
        int spent=t.spent;
        var other=site.at(-9,1,-3);
        var single=x.w.getBlockState(pos);
        x.w.setBlock(pos,single.setValue(ChestBlock.TYPE,ChestType.RIGHT),Masonry.FLAGS);
        putBox(other,single.setValue(ChestBlock.TYPE,ChestType.LEFT),5);
        for(int i=0;i<45;i++)tick();
        x.verify(t.frozen&&t.cursor==cursor&&t.spent==spent,"retry left the double chest alone");
        verifyBox(other,54,18);verifyBox(pos,54,18);
        removeBox(other);removeBox(pos);
        putBox(pos,Blocks.TRAPPED_CHEST.defaultBlockState(),13);
        for(int i=0;i<45;i++)tick();
        x.verify(t.frozen&&t.cursor==cursor&&t.spent==spent,"retry left the trapped chest alone");
        verifyBox(pos,27,13);removeBox(pos);removeBox(underSlab);
        for(int i=0;i<120&&t.cursor==cursor;i++)tick();
        x.verify(!t.frozen&&t.cursor>cursor&&x.w.getBlockState(pos.above())==beam.state(),"same stair support resumed");
        say("Border Stag chest clearance and restart PASS at "+pos+" cursor="+cursor);
    }
    private void obstruction(boolean resume){
        var next=plan.phases.get(5).get(t.cursor);
        var pos=at(next);
        var claims=x.f.ledger.claims;
        if(!resume){
            x.verify(!next.ground()&&x.w.isEmptyBlock(pos),"empty future work cell");
            Frontier.touched(x.w,pos,x.w.getBlockState(pos),false);
            x.w.setBlock(pos,Blocks.CHEST.defaultBlockState(),Masonry.FLAGS);
            chest(pos).setItem(0,new ItemStack(Items.EMERALD,13));chest(pos).setChanged();
            claims.finish(x.w);
            int cursor=t.cursor;
            tick();
            x.verify(t.cursor==cursor&&t.frozen&&t.made==4,"stopped at the exact occupied cell");
        }else{
            x.verify(t.frozen&&claims.at(x.w,pos)&&chest(pos).getItem(0).getCount()==13,"protected contents survived");
            Frontier.touched(x.w,pos,x.w.getBlockState(pos),true);
            chest(pos).clearContent();x.w.removeBlock(pos,false);claims.finish(x.w);
            x.verify(!claims.at(x.w,pos),"player cleared the same job");
        }
    }
    private void rewards(boolean newlyBuilt){
        for(var mark:plan.loot.values()){
            if(mark.phase()>t.made)continue;
            var pos=mark.block(site);var box=chest(pos);
            if(newlyBuilt&&mark.phase()==t.made){
                var data=box.saveWithFullMetadata();
                x.verify(box.getTileData().getString("DragonholdDiscovery").endsWith("/"+mark.district()+"/"+mark.id())&&
                    data.getString("LootTable").equals("dragonkingdoms:discovery/"+t.builder+"/"+mark.profile()),"marked chest "+mark.id());
                box.unpackLootTable(x.host);
                int taken=0;
                for(int i=0;i<box.getContainerSize();i++)taken+=box.removeItem(i,64).getCount();
                box.unpackLootTable(x.host);
                x.verify(taken>0&&box.isEmpty()&&!box.saveWithFullMetadata().contains("LootTable"),"single draw");
                var state=x.w.getBlockState(pos);
                x.w.removeBlock(pos,false);
                Frontier.touched(x.w,pos,x.w.getBlockState(pos),false);
                x.w.setBlock(pos,state,Masonry.FLAGS);
                box=chest(pos);box.setItem(0,new ItemStack(Items.DIAMOND,4));box.setChanged();
                x.f.ledger.claims.finish(x.w);
            }
            x.verify(!box.getTileData().contains("DragonholdDiscovery")&&!box.saveWithFullMetadata().contains("LootTable")&&
                box.getItem(0).is(Items.DIAMOND)&&box.getItem(0).getCount()==4,"private replacement "+pos);
        }
        for(int n=1;n<=t.made;n++)for(var task:plan.phases.get(n))if(task.state().is(Blocks.CHEST)&&!plan.loot.containsKey(task)){
            var box=chest(at(task));
            x.verify(!box.getTileData().contains("DragonholdDiscovery")&&!box.saveWithFullMetadata().contains("LootTable"),
                "no discovery or vanilla roll on an unmarked prop");
        }
    }
    private void services()throws Exception{
        var report=Chronicle.decode(Chronicle.view(x.f.sim));
        var gazette=new Gazette(false,x.watch.chart.sites,0,0,0,"","",false);
        for(int i=0;i<plan.homes.size();i++){
            var entry=plan.homes.get(i);
            UUID id=x.watch.book.household(t.id,i);
            if(entry.rank()>t.made){x.verify(id==null,"unbuilt home");continue;}
            x.verify(id!=null&&Landmarks.house(x.w,site,entry.home()),"real bed and job "+i);
            if(x.w.getEntity(id)==null){
                // The synchronous fixture ticks moving villagers between server callbacks.
                // Request visibility at the current chunk and pump the entity manager, as on arrival.
                var prior=observed.get(id);
                x.verify(prior!=null&&prior.isAlive(),"resident present on arrival "+id);
                var at=prior.blockPosition();
                say("Recheck household "+i+" at "+at+" id="+id+" hp="+prior.getHealth());
                x.verify(Watch.loaded(x.w,at,0),"restore only in the visited area");
                CityChecks.restore(x,at,id);
            }
            var resident=(Villager)x.w.getEntity(id);
            x.verify(resident!=null&&resident.isAlive()&&ResidentIndex.slot(resident)==512+t.id*8+i,"living original "+id);
            observed.put(id,resident);
        }
        for(var shop:plan.shops){
            var mark=shop.point();var pos=mark.block(site);
            var counter=Counters.find(x.host,pos);
            int hint=Counters.identify(gazette,report,pos,x.w.getBlockState(pos));
            if(mark.phase()>t.made){
                x.verify(counter==null&&hint==0,"no early trading "+mark.id());
                continue;
            }
            var bed=plan.homes.get(shop.slot()).home();
            var desk=Counters.find(x.host,site.at(bed.jobX(),bed.floor()+1,bed.jobZ()));
            var keeper=x.w.getEntity(x.watch.book.household(t.id,shop.slot()));
            x.verify(keeper!=null&&counter!=null&&counter.merchant()==keeper&&counter.stall()==shop.slot()&&
                counter.origin()==t.builder&&counter.owner()==t.occupier&&counter.revision()==t.seal&&
                hint==Counters.service(mark.profile())&&(counter.services()&hint)!=0,"bound stall "+mark.id()+" "+counter);
            x.verify(desk!=null&&desk.stall()==counter.stall()&&desk.site()==counter.site()&&desk.merchant()==keeper,
                "one stock key for two approaches");
            x.verify(((counter.services()&Goods.WORKSHOP)!=0)==(t.made==6||hint==Goods.WORKSHOP),"late local goods");
        }
    }
    /** Reproduce the gap between terrain visibility and entity tracking while the town is held. */
    private void visibility()throws Exception{
        var shop=plan.shops.stream().filter(s->s.point().phase()==4).findFirst().orElseThrow();
        var id=x.watch.book.household(t.id,shop.slot());
        var keeper=observed.get(id);
        for(var field:ServerLevel.class.getDeclaredFields())if(field.getType()==PersistentEntitySectionManager.class){
            field.setAccessible(true);
            var manager=(PersistentEntitySectionManager<?>)field.get(x.w);
            manager.updateChunkStatus(new ChunkPos(keeper.blockPosition()),Visibility.HIDDEN);
            x.verify(keeper.isAlive()&&x.w.getEntity(id)==null,"live but no longer tracked");
            var pos=shop.point().block(site);var feet=shop.point().feet(site);
            x.host.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
            var closed=Counters.find(x.host,pos);
            x.verify(closed!=null&&closed.stall()==shop.slot()&&closed.merchant()==null&&
                trade.market.open(x.host,pos,closed).status()==CLOSED,"no substitute seller");
            var bed=plan.homes.get(shop.slot()).home();
            x.verify(!x.watch.book.repopulate(x.w,t,site,bed,shop.slot()),"unseen household has no vacancy");
            services();
            x.verify(x.w.getEntity(id)==keeper,"original shopkeeper visible again");
            say("Border counter closed and restored for the same merchant "+id);
            return;
        }
        throw new AssertionError("Entity manager not found");
    }
    private void market(boolean first,boolean finished)throws Exception{
        var shop=plan.shops.stream().filter(s->s.point().phase()==4).findFirst().orElseThrow();
        var feet=shop.point().feet(site);var pos=shop.point().block(site);
        x.host.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        trade.pos=pos;trade.counter=Counters.find(x.host,pos);
        var line=Goods.lines(t.builder).stream().filter(l->l.kind()==Goods.Kind.BUY&&l.standing()==0&&
            (l.services()&Counters.service(shop.point().profile()))!=0).findFirst().orElseThrow();
        var market=trade.market;
        if(first){
            x.host.getInventory().clearContent();
            x.host.getInventory().items.set(0,new ItemStack(Mint.SILVER.get(),2));
            trade.act(line.id(),1,BOUGHT);
            var view=market.open(x.host,pos,trade.counter).view();
            int n=0;while(!view.rows().get(n).id().equals(line.id()))n++;
            var stale=new TradeView.Request(view.session(),view.token(),n,1);
            var seller=(Villager)trade.counter.merchant();
            var brain=seller.getBrain();
            var job=brain.getMemory(MemoryModuleType.JOB_SITE).orElseThrow();
            var wallet=new Tray(x.host);
            brain.setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(job.dimension(),job.pos().east()));
            x.verify(market.act(x.host,stale,Counters.find(x.host,pos)).status()==CLOSED&&
                Counters.find(x.host,job.pos()).merchant()==null&&market.book.sequence==1&&wallet.matches(x.host),
                "a new workstation closes the old stall and rejects the previous quote");
            brain.setMemory(MemoryModuleType.JOB_SITE,job);
            trade.counter=Counters.find(x.host,pos);
            x.verify(trade.counter.merchant()==seller,"original seller resumes at the original desk");
            view=market.open(x.host,pos,trade.counter).view();
            stale=new TradeView.Request(view.session(),view.token(),n,1);
            x.f.sim.occupy(t,t.builder==3?7:3);x.watch.court.map.refresh();
            x.f.works.recolor(t,plan);
            x.verify(Charter.plan(t)==plan&&market.act(x.host,stale,Counters.find(x.host,pos)).status()==CHANGED&&
                market.book.sequence==1,"old quote rejected after change of flag");
            trade.counter=Counters.find(x.host,pos);
            var state=x.w.getBlockState(pos);
            x.w.setBlock(pos,Blocks.CHEST.defaultBlockState(),Masonry.FLAGS);
            var gazette=new Gazette(false,x.watch.chart.sites,0,0,0,"","",false);
            x.verify(Counters.find(x.host,pos)==null&&Counters.identify(gazette,Chronicle.decode(Chronicle.view(x.f.sim)),
                pos,x.w.getBlockState(pos))==0,"a personal box is not the counter");
            x.w.setBlock(pos,state,Masonry.FLAGS);
        }
        var stock=market.book.stock.entries().get(new Stockroom.Key(Justice.FRONTIER+t.id,Stockroom.PERSONAL,line.id(),trade.counter.merchant().getUUID()));
        x.verify(t.builder!=t.occupier&&stock!=null&&stock.left()==line.limit()-1&&stock.origin()==t.builder,
            "original stall stock after occupation and reload");
        if(finished)trade.act("sample",1,BOUGHT);
        if(t.made==6)x.verify(market.book.sequence==2&&new Tray(x.host).amount(
            new ItemStack(Mint.decoration(t.builder,0)))==1,"one local decoration after completion");
        if(first||finished)trade.save();
    }
    private void production(){
        var stores=x.f.sim.stores(t);
        stores.grain=stores.wood=stores.stone=80;
        int receipts=t.hauls;
        for(int i=0;i<3600&&(stores.grain==80||stores.wood==80||stores.stone==80);i++){
            x.clock(1);x.moveWorkers(t);
            if(i%20==0){x.f.workers.clear();x.f.workers.collect(t,plan);}
        }
        int units=stores.grain+stores.wood+stores.stone-240;
        say("Border receipts "+(t.hauls-receipts)+" pack="+stores.balance());
        x.verify(stores.grain>80&&stores.wood>80&&stores.stone>80&&units==2*(t.hauls-receipts),
            "physical delivery of all three goods, once per receipt");
    }
    /** A keeper can trade at the original workstation before walking back
     * to the public stall. Only the villager brain and town pulse move them. */
    private void commute()throws Exception{
        if(t.builder!=2&&t.builder!=4&&t.builder!=5)return;
        var shop=plan.shops.stream().filter(s->s.slot()==1).findFirst().orElseThrow();
        var home=plan.homes.get(shop.slot()).home();
        var mark=shop.point();var desk=mark.block(site);var feet=mark.feet(site);
        var id=x.watch.book.household(t.id,shop.slot());
        var seller=(Villager)x.w.getEntity(id);
        var market=trade.market;
        var key=mark.profile().equals("royal")?"sample":"buy_bread";
        var item=new ItemStack(key.equals("sample")?Mint.decoration(t.builder,0):Items.BREAD);
        x.host.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        x.w.setDayTime(3000);x.w.updateSkyBrightness();
        for(var side:new int[][]{{-1,0},{0,-1},{1,0}}){
            var start=site.at(home.jobX()+side[0],home.floor()+1,home.jobZ()+side[1]);
            x.verify(Watch.clear(x.w,start),"open side of workstation "+start);
            seller.moveTo(start.getX()+.5,start.getY(),start.getZ()+.5,0,0);
            CityChecks.restore(x,start,id);
            var before=new Tray(x.host);long sequence=market.book.sequence;
            var initial=Counters.find(x.host,desk);
            double distance=desk.distToCenterSqr(seller.position());
            x.verify(initial!=null&&initial.merchant()==seller&&distance>144&&
                market.openResident(x.host,desk,initial).status()==DISTANCE,"no remote sale at "+start+" distance²="+distance);
            x.host.moveTo(start.getX()+.75,start.getY(),start.getZ()+.5,0,0);
            x.verify(market.openResident(x.host,desk,initial).status()==OK,"trade in town before commute "+start);
            market.close(x.host.getUUID());
            x.host.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
            int stable=0,steps=0;
            while(stable<20&&steps<240){
                x.clock(1);x.w.setDayTime(x.w.getDayTime()+1);
                var prior=seller.position();
                if(steps++%20==0)x.f.pulse();
                x.w.tickNonPassenger(seller);
                x.verify(prior.distanceToSqr(seller.position())<2.25,"merchant must walk to the shop");
                stable=desk.distToCenterSqr(seller.position())<=144?stable+1:0;
            }
            var counter=Counters.find(x.host,desk);
            x.verify(stable==20&&x.w.getEntity(id)==seller&&counter!=null&&counter.merchant()==seller&&
                counter.owner()==t.occupier&&counter.stall()==shop.slot()&&before.matches(x.host)&&market.book.sequence==sequence,
                "waiting for original merchant "+mark.id()+" start="+start+" now="+seller.position()+" desk="+desk);
            var opened=market.open(x.host,desk,counter);
            x.verify(opened.status()==OK&&opened.view()!=null,"reopened after real commute "+mark.id());
            var view=opened.view();
            var row=view.rows().stream().filter(r->r.id().equals(key)).findFirst().orElseThrow();
            var request=new TradeView.Request(view.session(),view.token(),view.rows().indexOf(row),1);
            var reply=market.act(x.host,request,Counters.find(x.host,desk));
            var after=new Tray(x.host);
            var stock=market.book.stock.entries().get(new Stockroom.Key(Justice.FRONTIER+t.id,Stockroom.PERSONAL,key,id));
            x.verify(reply.status()==BOUGHT&&market.book.sequence==sequence+1&&stock!=null&&stock.left()==row.left()-1&&
                before.total()-after.total()==row.unit()&&after.amount(item)-before.amount(item)==Goods.get(t.builder,key).count(),
                "one actual sale after return to "+mark.id()+" "+reply.status());
            say("Border workday "+mark.id()+" start="+start+" seller="+id+" arrival="+steps+" price="+row.unit());
        }
        trade.save();
    }
    private void advance(int step)throws Exception{
        rewards(false);
        services();
        if(step==6){visibility();obstruction(true);}
        if(step==7&&t.builder==4)lids(true);
        if(step>1&&step<=7){
            int finished=step-1;
            x.verify(t.made==finished-1&&t.cursor>0,"reopened during phase "+finished);
            build(finished,false);
            x.finishDecoration();x.watch.court.map.refresh();
            x.watch.settleBudget=6;x.f.pulse();
            rewards(true);
            services();
            if(t.made>=4)market(t.made==4,t.made==6);
        }
        if(step<=6){
            if(step==6&&t.builder==4)lids(false);
            else build(step,true);
            if(step==1)CharterChecks.run(x);
            if(step==5)obstruction(false);
            services();
        }else if(step==8){
            x.verify(t.made==6&&t.cursor==0&&t.households==6,"completed town reopened");
            market(false,false);production();commute();
        }
        String before=snapshot();
        x.host.moveTo(.5,96,.5,0,0);
        for(int i=0;i<16;i++)tick();
        x.verify(snapshot().equals(before),"no building or restart after withdrawal");
        Files.writeString(checkpoint,before);
        x.f.changed();x.watch.book.setDirty();
        say("SIM-03 LOOT-01 ECO-03 border "+t.builder+" step "+step+" PASS checks="+x.checked+" "+before);
    }
    static void run(WorldChecks x,String phase)throws Exception{
        int h=Character.digit(phase.charAt("worldBorder".length()),10);
        int step=Character.digit(phase.charAt(phase.length()-1),10);
        new BorderChecks(x,h,step).advance(step);
    }
}
