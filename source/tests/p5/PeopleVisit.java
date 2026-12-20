package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.client.TradeScreen;

/** Disposable client check. Only visit.py adds these classes to its own copy of the mod. */
@Mod.EventBusSubscriber(modid=Kingdoms.ID,value=Dist.CLIENT)
public final class PeopleVisit {
    static final Minecraft mc=Minecraft.getInstance();
    static final Path dir=Path.of(System.getProperty("dk.sandbox"));
    static final String mode=System.getProperty("dk.stage");
    static int step,ticks,frames,ready;
    static volatile int keeper;
    static boolean finished;
    static CompletableFuture<Void> job;
    static void log(String message){System.out.println("DKP5 "+message);System.out.flush();}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void next(int value){ticks=0;step=value;ready=frames+3;}
    static void shot(String name)throws Exception{
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){image.writeToFile(dir.resolve(name+".png"));}
    }
    static void key(int key){var screen=mc.screen;screen.keyPressed(key,0,0);screen.keyReleased(key,0,0);}
    static void finish(boolean ok){
        finished=true;
        try{cut();}catch(Exception ex){ex.printStackTrace();ok=false;}
        if(mc.level!=null){mc.level.disconnect();mc.clearLevel();}
        log((ok?"PASS ":"FAIL ")+mode);mc.stop();
    }
    static void server(java.util.function.Consumer<ServerPlayer> task){
        var s=mc.getSingleplayerServer();
        job=s.submit(()->{task.accept(s.getPlayerList().getPlayers().get(0));return null;});
    }
    static TradeView report()throws Exception{
        var field=TradeScreen.class.getDeclaredField("report");
        field.setAccessible(true);
        return (TradeView)field.get(mc.screen);
    }
    private static EvidenceEncoder camera;
    private static long nextFrame,beginTick;
    private static final List<Long> samples=new ArrayList<>();
    private static int taken;
    @SubscribeEvent public static void measure(TickEvent.ServerTickEvent e){
        if(e.phase==TickEvent.Phase.START)beginTick=System.nanoTime();
        else if(beginTick!=0&&samples.size()<30000)samples.add(System.nanoTime()-beginTick);
    }
    @SubscribeEvent public static void paint(TickEvent.RenderTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        frames++;
        if(camera!=null&&System.nanoTime()>=nextFrame){
            try{
                camera.write(mc.getMainRenderTarget());
                nextFrame=Math.max(nextFrame+50000000L,System.nanoTime()-50000000L);
            }catch(Exception ex){throw new IllegalStateException(ex);}
        }
    }
    static void record(String name)throws Exception{
        if(mode.equals("evening"))return;
        if(camera!=null)throw new IllegalStateException("capture already active");
        camera=new EvidenceEncoder(mc.getMainRenderTarget(),name,20);
        nextFrame=System.nanoTime();
    }
    static void cut()throws Exception{
        var prior=camera;camera=null;if(prior!=null)prior.close();
    }
    static void survey(ServerPlayer p){
        var c=Watch.court(p.serverLevel());var f=c.watch.frontier;
        var locals=c.watch.book.people.at(0);
        long babies=locals.stream().filter(h->h.first!=null).count();
        long friendships=locals.stream().filter(h->h.memory.friends.stream().anyMatch(b->b.trust>=2)).count();
        var arrivals=locals.stream().filter(h->h.source.startsWith("district/")).count();
        log("town t="+c.time()+" original/staff="+(locals.size()-babies-arrivals)+"/"+arrivals+
            " children="+babies+" trusted="+friendships+" routes="+c.watch.streets.paths+" deferred="+c.watch.streets.denied+
            " food="+f.sim.realms[0].grain);
    }
    private static void film()throws Exception{
        var bin=new BlockPos(-111,71,101);
        if(step==1&&mc.screen==null&&ticks>100&&Gazette.client!=null){
            mc.options.hideGui=true;mc.player.getInventory().selected=8;
            server(p->{
                var f=Watch.border(p.serverLevel());
                check(f!=null&&f.sim.realms[0].stone>=54&&f.sim.realms[0].grain>=88,"saved deliveries not restored");
                survey(p);
                go(p,-168.5,13,-26.5,90);
            });next(2);
        }else if(step==2&&ticks>75){record("mine");next(3);}
        else if(step==3&&ticks>196){
            cut();server(p->{trace(p,"mine after reopening");go(p,-111.5,71,99.5,128);});next(4);
        }else if(step==4&&ticks>72){record("field");next(5);}
        else if(step==5&&ticks>315){
            cut();server(p->{trace(p,"harvest");p.teleportTo(p.serverLevel(),-108.5,71,101.5,90,27);});next(6);
        }else if(step==6&&ticks>41){record("store");next(7);}
        else if(step==7&&ticks>30){
            mc.options.hideGui=false;
            var point=net.minecraft.world.phys.Vec3.atCenterOf(bin).add(.5,0,0);
            mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(point,Direction.EAST,bin,false));
            next(8);
        }else if(step==8&&ticks>42&&mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>){
            var menu=mc.player.containerMenu;
            shot("store-open");int found=-1;
            for(int j=0;j<54;j++)if(menu.getSlot(j).getItem().is(Items.WHEAT)){found=j;break;}
            check(found>=0,"no wheat present at this branch");
            taken=menu.getSlot(found).getItem().getCount();
            mc.gameMode.handleInventoryMouseClick(menu.containerId,found,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,mc.player);
            next(9);
        }else if(step==9&&ticks>38){
            var menu=mc.player.containerMenu;
            int slot=-1;
            for(int j=54;j<90;j++)if(menu.getSlot(j).getItem().is(Items.WHEAT)){slot=j;break;}
            check(slot>=0&&menu.getSlot(slot).getItem().getCount()==taken,"client inventory transfer");
            shot("wheat-withdrawn");log("Owner removed "+taken+" wheat from real container");
            server(p->{
                var store=Granary.at(Watch.border(p.serverLevel()),bin);
                log("server withdrew: pack="+p.getInventory().countItem(Items.WHEAT)+" shelf="+store.count(Warehouse.WHEAT));
                check(p.getInventory().countItem(Items.WHEAT)==taken,"server inventory transfer");
            });next(10);
        }else if(step==10&&ticks>20){
            var menu=mc.player.containerMenu;
            for(int j=54;j<90;j++)if(menu.getSlot(j).getItem().is(Items.WHEAT)){
                mc.gameMode.handleInventoryMouseClick(menu.containerId,j,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,mc.player);break;
            }
            next(11);
        }else if(step==11&&ticks>35){
            shot("wheat-returned");cut();mc.player.closeContainer();
            server(p->{check(p.getInventory().countItem(Items.WHEAT)==0,"returned only once");
                trace(p,"after real chest");go(p,-12.5,71,9.5,-4);});next(12);
        }else if(step==12&&ticks>85){mc.options.hideGui=true;record("plaza");next(13);}
        else if(step==13&&ticks>230){cut();mc.options.hideGui=false;server(PeopleVisit::survey);next(14);}
        else if(step==14&&ticks>25){
            desk();next(15);
        }else if(step==15&&ticks>24&&page("Regency")){
            shot("overview");key(52);next(16);
        }else if(step==16&&ticks>24&&page("Regency")){
            shot("roll");key(51);next(17);
        }else if(step==17&&ticks>25&&page("Planner")){
            shot("new-plan");mc.screen.onClose();next(18);
        }else if(step==18&&ticks>12){
            if(mc.screen!=null){mc.screen.onClose();return;}
            server(p->{survey(p);samples.clear();});next(19);
        }else if(step==19){
            if(ticks%600==0)server(PeopleVisit::survey);
            if(ticks==3500){
                shot("social");
                server(p->{
                    survey(p);
                    var sorted=samples.stream().sorted().toList();
                    int size=sorted.size();
                    if(size>0)log("measured "+size+" server ticks us p50="+sorted.get(size/2)/1000+" p95="+sorted.get(size*95/100)/1000+
                        " p99="+sorted.get(size*99/100)/1000+" peak="+sorted.get(size-1)/1000+" over50ms="+sorted.stream().filter(v->v>50000000).count());
                    try{Files.write(dir.resolve("server-tick-ns.txt"),samples.stream().map(Object::toString).toList());}
                    catch(Exception e){throw new IllegalStateException(e);}
                });next(20);
            }
        }else if(step==20&&ticks>15){
            if(mode.equals("evening")){
                server(p->{
                    var list=Watch.court(p.serverLevel()).watch.book.people.at(0);
                    for(var person:list)if(person.first!=null){
                        log("new family "+person.name+" id="+person.id+" parents="+person.first+"/"+person.second+
                            " source="+person.source+" adult="+person.adult);
                        if(p.serverLevel().getEntity(person.id) instanceof Human h){
                            var pos=h.blockPosition();
                            for(var side:Direction.Plane.HORIZONTAL){
                                var stand=pos.relative(side,3);
                                if(Watch.loaded(p.serverLevel(),stand,2)&&Watch.clear(p.serverLevel(),stand)){
                                    p.teleportTo(p.serverLevel(),stand.getX()+.5,stand.getY(),stand.getZ()+.5,side.getOpposite().toYRot(),14);
                                    return;
                                }
                            }
                        }
                    }
                });next(21);
            }else finish(true);
        }else if(step==21&&ticks>30){shot("next-generation");server(PeopleVisit::survey);next(22);}
        else if(step==22&&ticks>10)finish(true);
        if(step>=7&&step<=18&&step!=13&&ticks>220){shot("film-issue");throw new AssertionError("film step "+step+" "+mc.screen);}
    }

    private static final Map<UUID,BlockPos> start=new HashMap<>();
    private static int walked;
    private static long lastReceipt;
    private static int wheat,stone,baked;
    private static void trace(ServerPlayer p,String where){
        count(p,where);
        var c=Watch.court(p.serverLevel());
        var r=c.watch.frontier.sim.realms[0];
        int stored=0;
        for(var bay:r.warehouse.bays)if(BlockPos.of(bay.at).getY()<32)
            stored+=bay.bins[Warehouse.ROCK];
        stone=Math.max(stone,stored);
        log("physical food="+r.grain+" stone="+r.stone+" mined at branch="+stored);
        for(var line:r.history()){
            var n=Long.parseLong(line.split(" ",2)[0]);
            if(n<=lastReceipt)continue;
            if(line.contains("小麦 +"))wheat++;
            if(line.contains("烘焙"))baked++;
            // Count stone in the mine's own bay, never a label or forecast.
            log("receipt "+line);
            lastReceipt=n;
        }
        for(var h:c.watch.book.people.at(0)){
            if(!(h.source.startsWith("district/arable")||h.source.startsWith("district/mine/13/-")||
                    h.source.startsWith("district/barn")||h.source.startsWith("district/harvest")))continue;
            if(p.serverLevel().getEntity(h.id) instanceof Human u&&u.distanceToSqr(p)<65*65){
                var l=c.watch.frontier.ledger.harvest.carriers.get(h.id);
                if(l!=null)log(h.source+" "+h.name+" "+u.blockPosition().toShortString()+" "+Provision.status(u)+
                    " #"+l.ticket+" cargo="+l.amount()+" goal="+BlockPos.of(l.target).toShortString());
            }
        }
    }
    private static void supply()throws Exception{
        if(step==1&&mc.screen==null&&ticks>65&&Gazette.client!=null){
            server(p->go(p,-168.5,13,-26.5,90));next(2);
        }else if(step==2){
            if(ticks%150==0){shot("mine-"+ticks);server(p->trace(p,"mine"));return;}
            if(ticks>480){server(p->go(p,-111.5,71,99.5,127));next(3);}
        }else if(step==3){
            if(ticks%300==0){shot("grain-"+ticks);server(p->trace(p,"inner"));return;}
            if(ticks>2105){server(p->go(p,-265.5,71,96.5,120));next(4);}
        }else if(step==4){
            if(ticks%300==0){shot("barn-"+ticks);server(p->trace(p,"polder"));return;}
            if(ticks>1805){
                server(p->{trace(p,"before-save");log("DELIVERIES stone="+stone+" wheat="+wheat+" baked="+baked);
                    check(stone>0&&wheat>0&&baked>0,"expected actual stone, wheat, bread");
                    go(p,12.5,71,13.5,0);});next(5);
            }
        }else if(step==5&&ticks>50)finish(true);
    }
    private static UUID followed;
    static void count(ServerPlayer p,String place){
        var w=p.serverLevel();
        var c=Watch.court(w);
        check(c!=null&&c.watch.marked&&c.watch.frontier!=null,"active royal map");
        var f=c.watch.frontier;
        var capital=f.sim.realms[0];
        int guards=0,locals=0,natives=0,arrivals=0,jobs=0,walk=0,moved=0;
        var stock=new TreeMap<String,Integer>();
        var present=new HashSet<UUID>();
        for(var x:w.getAllEntities())if(x instanceof Human u&&u.isAlive()){
            check(present.add(u.getUUID()),"duplicate in view");
            if(u.guard())guards++;
            if(!u.resident()||u.person==null||u.person.site!=0)continue;
            locals++;
            if(c.map.royals.contains(u.getUUID()))natives++;
            else arrivals++;
            if(Counters.personal(c,u)!=null)jobs++;
            start.putIfAbsent(u.getUUID(),u.blockPosition());
            if(start.get(u.getUUID()).distSqr(u.blockPosition())>=16)moved++;
            if(!u.getNavigation().isDone())walk++;
            String work=Provision.status(u);
            stock.merge(u.day.action+(work.isBlank()?"":"-"+work),1,Integer::sum);
        }
        walked=Math.max(walked,moved);
        log(place+" t="+w.getGameTime()+" day="+w.getDayTime()+" named="+c.watch.book.people.at(0).size()+
            " locals="+locals+" original="+natives+" staff="+arrivals+" moving="+walk+" moved4="+moved+
            " retail="+jobs+" guard="+guards+" depots="+capital.warehouse.bays.size()+" food="+capital.grain+
            " loads="+f.ledger.harvest.carriers.size()+" activity="+stock);
        check(locals>0&&jobs>0,"no actual resident");
    }
    static void market(ServerPlayer p){
        var w=p.serverLevel();
        var c=Watch.court(w);
        Human chosen=null;
        for(var e:w.getAllEntities())if(e instanceof Human h&&h.resident()&&!h.guard()&&h.person!=null&&
                c.map.royals.contains(h.getUUID())&&!h.isSleeping()&&Counters.personal(c,h)!=null){
            if(chosen==null||h.distanceToSqr(p)<chosen.distanceToSqr(p))chosen=h;
        }
        check(chosen!=null,"no original keeper");
        followed=chosen.getUUID();keeper=chosen.getId();
        p.teleportTo(chosen.getX()+.15,chosen.getY(),chosen.getZ());
        log("Opening "+chosen.getName().getString()+" "+followed+" at "+chosen.blockPosition());
    }
    static void go(ServerPlayer p,double x,double y,double z,float angle){
        p.teleportTo(p.serverLevel(),x,y,z,angle,10f);
    }
    static void click(int x,int y,boolean atlas){
        var screen=mc.screen;
        int w=atlas?518:540,h=atlas?292:300;
        float scale=atlas?Math.min(2.65f,Math.min((screen.width-8f)/w,(screen.height-8f)/h)):
            Math.min((screen.width-6f)/w,(screen.height-6f)/h);
        double pixel=mc.getWindow().getGuiScale();
        if(!atlas)scale=(float)Math.min(scale,Math.max(1,Math.floor(scale*pixel))/pixel);
        int ox=Math.round((screen.width-w*scale)/2),oy=Math.round((screen.height-h*scale)/2);
        boolean hit=screen.mouseClicked(ox+scale*x,oy+scale*y,0);
        screen.mouseReleased(ox+scale*x,oy+scale*y,0);
        check(hit,"missing button "+x+" "+y+" on "+screen.getClass().getSimpleName());
    }
    static boolean page(String name){
        return mc.screen!=null&&mc.screen.getClass().getSimpleName().equals(name);
    }
    static void desk(){
        var bindings=new HashSet<String>();
        for(var binding:mc.options.keyMappings)if(binding.getName().startsWith("key.dragonkingdoms.")){
            log("map "+binding.getName()+" key="+binding.saveString()+" title="+binding.getTranslatedKeyMessage().getString());
            check(bindings.add(binding.getName()),"duplicate kingdom key");
        }
        check(bindings.size()==4,"all four key mappings");
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),74,38,1,0);
    }
    static long purse,cash;
    private static final BlockPos HOME_STORE=new BlockPos(-111,71,101);
    static void ui()throws Exception{
        if(ticks>195){shot("blocked-ui-"+step);throw new AssertionError("waiting at step "+step+" got "+mc.screen);}
        if(ticks==2&&step==3)mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),74,38,0,0);
        if(ticks<14)return;
        if(ticks==15)log("UI step "+step+" "+(mc.screen==null?"no screen":mc.screen.getClass().getSimpleName()));
        switch(step){
            case 2 -> {
                if(ticks<135||mc.screen!=null)return;
                log("J press at active="+mc.isWindowActive()+" owner="+Chronicle.owner);
                check(Chronicle.owner,"integrated player ruler");
                shot("01-plaza");server(p->count(p,"before J"));desk();next(3);
            }
            case 3 -> {if(page("Regency")){shot("02-regency");click(234,18,false);next(4);}}
            case 4 -> {if(page("Regency")){shot("03-people");key(53);next(5);}}
            case 5 -> {if(page("Regency")){shot("04-storage");click(240,59,false);next(21);}}
            case 21 -> {if(page("Regency")){shot("04b-treasury");key(51);next(6);}}
            case 6 -> {if(page("Planner")){shot("05-build");key(82);key(70);next(7);}}
            case 7 -> {if(page("Planner")){shot("06-outline");click(408,18,false);next(22);}}
            case 22 -> {if(page("Planner")){shot("06b-district");mc.screen.onClose();next(8);}}
            case 8 -> {if(page("Regency")){key(54);next(9);}}
            case 9 -> {if(page("WarRoom")){shot("07-war-room");click(376,227,true);next(10);}}
            case 10 -> {if(page("SandTable")){shot("08-campaign");mc.screen.onClose();next(11);}}
            case 11 -> {if(page("WarRoom")){click(345,208,true);next(12);}}
            case 12 -> {if(page("FieldWheel")){shot("09-wheel");mc.screen.onClose();next(13);}}
            case 13 -> {
                if(mc.screen!=null)mc.screen.onClose();
                else{server(p->{count(p,"before actual shop");market(p);});next(14);}
            }
            case 14 -> {
                var actor=mc.level.getEntity(keeper);
                if(actor==null||mc.player.distanceToSqr(actor)>25)return;
                mc.gameMode.interact(mc.player,actor,InteractionHand.MAIN_HAND);next(15);
            }
            case 15 -> {if(page("TradeScreen")){shot("10-trade");log("keeper="+report().keeper());key(84);next(16);}}
            case 16 -> {if(page("Conversation")){shot("11-talk");click(346,168,false);next(17);}}
            case 17 -> {if(page("Conversation")){shot("12-answer");click(356,188,false);next(23);}}
            case 23 -> {if(page("Conversation")){shot("12b-topic");click(356,216,false);next(24);}}
            case 24 -> {if(page("Conversation")){shot("12c-family");click(450,187,false);next(18);}}
            case 18 -> {if(page("Conversation")){shot("13-exchange");mc.screen.onClose();next(19);}}
            case 19 -> {
                if(mc.screen!=null){mc.screen.onClose();return;}
                mc.player.getInventory().selected=8;
                server(p->{
                    count(p,"before public chest");
                    p.teleportTo(p.serverLevel(),-108.5,71,101.5,90,27);
                    p.getInventory().setItem(8,ItemStack.EMPTY);
                    p.getInventory().setItem(40,ItemStack.EMPTY);
                    p.getInventory().setItem(10,new ItemStack(Mint.COPPER.get(),11));
                    p.inventoryMenu.broadcastChanges();
                });next(25);
            }
            case 25 -> {
                if(ticks<85)return;
                server(p->{
                    var store=Granary.at(Watch.border(p.serverLevel()),HOME_STORE);
                    check(store!=null&&store.reachable(p)&&store.authorised(p),"reachable royal store");
                    purse=new Tray(p).total();
                    cash=Coffer.balance(p.serverLevel()).cash();
                    check(purse>=11,"initial controlled wallet");
                    log("Opening royal chest: purse="+purse+" coffer="+cash);
                });
                mc.options.keyShift.setDown(true);next(26);
            }
            case 26 -> {
                var hit=net.minecraft.world.phys.Vec3.atCenterOf(HOME_STORE).add(.5,0,0);
                mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(hit,Direction.EAST,HOME_STORE,false));next(27);
            }
            case 27 -> {
                mc.options.keyShift.setDown(false);
                if(page("CoinDesk")){shot("14-coffer");click(455,120,false);next(28);}
            }
            case 28 -> {if(page("CoinDesk")){click(453,147,false);next(29);}}
            case 29 -> {if(page("CoinDesk")){
                shot("15-review");
                server(p->check(new Tray(p).total()==purse&&Coffer.balance(p.serverLevel()).cash()==cash,"no prepayment"));
                click(453,147,false);next(30);
            }}
            case 30 -> {if(page("CoinDesk")){
                shot("16-deposited");
                server(p->check(new Tray(p).total()==purse-11&&Coffer.balance(p.serverLevel()).cash()==cash+11,"deposit 11 coins"));
                click(453,68,false);next(31);
            }}
            case 31 -> {if(page("CoinDesk")){click(453,147,false);next(32);}}
            case 32 -> {if(page("CoinDesk")){click(453,147,false);next(33);}}
            case 33 -> {if(page("CoinDesk")){
                shot("17-withdrawn");mc.screen.onClose();
                server(p->{
                    long wallet=new Tray(p).total(),box=Coffer.balance(p.serverLevel()).cash();
                    check(wallet==purse-10&&box==cash+10,"withdraw 1 coin");
                    log("Coffer: real menu deposit 11 and withdraw 1. wallet="+wallet+" coffer="+box);
                    go(p,-119.5,71,-22.5,145);
                });next(34);
            }}
            case 34 -> {
                if(ticks<130)return;
                shot("18-forge");
                server(p->{
                    var w=p.serverLevel();var watch=Watch.court(w).watch;
                    var profile=watch.book.people.posted("district/forge/3");
                    check(profile!=null&&w.getEntity(profile.id) instanceof Human,"actual smith walks the guild");
                    var smith=(Human)w.getEntity(profile.id);
                    var actual=Households.bench(watch,smith);
                    var title=smith.getName().getString();
                    log("Forge: "+title+" role="+smith.getVillagerData().getProfession()+" walk="+
                        Streets.address(smith,false)+" work="+actual+" desk="+w.getBlockState(new BlockPos(-118,71,-25)));
                    check(new BlockPos(-118,71,-25).equals(actual),"working smithy separate from crew location");
                    check(Mint.standard(p.getInventory().getItem(10))||new Tray(p).total()==purse-10,"wallet after trip");
                });next(20);
            }
            case 20 -> finish(true);
        }
    }
    /** Visit the two measured fields again, then use both empty-hand gestures
     * on one actual noble. The ordinary audience is predicted locally. A
     * crouching visit must leave room for the server's conversation reply. */
    private static void audience()throws Exception{
        if(ticks>340){shot("audience-stop-"+step);throw new AssertionError("audience step "+step+" "+mc.screen);}
        if(step==1&&ticks>100&&mc.screen==null&&Chronicle.current!=null){
            server(p->go(p,-250.5,71,124.5,119));next(2);
        }else if(step==2&&ticks>150){
            shot("01-outer");server(p->go(p,-112.5,71,93.5,90));next(3);
        }else if(step==3&&ticks>150){
            shot("02-inner");server(p->go(p,9.5,71,9.5,0));next(4);
        }else if(step==4&&ticks>95){
            mc.player.getInventory().selected=8;
            server(p->{
                var w=p.serverLevel();
                var noble=w.getEntitiesOfClass(Human.class,p.getBoundingBox().inflate(96),
                    h->h.house()==0&&h.role()==Human.NOBLE&&h.peer!=0&&Life.managed(h)).stream()
                    .min(Comparator.comparingDouble(h->h.distanceToSqr(p))).orElseThrow();
                followed=noble.getUUID();keeper=noble.getId();
                log("Meeting "+noble.getName().getString()+" at "+noble.blockPosition());
                go(p,noble.getX()+.35,noble.getY(),noble.getZ(),90);
            });next(5);
        }else if((step==5||step==7)&&ticks>=16){
            boolean crouch=step==7;
            var person=mc.level.getEntity(keeper);
            if(person==null||!person.getUUID().equals(followed)||mc.player.distanceToSqr(person)>20||
                    mc.player.isShiftKeyDown()!=crouch)return;
            check(mc.screen==null&&mc.player.getMainHandItem().isEmpty(),"empty hand and no existing screen");
            mc.gameMode.interact(mc.player,person,InteractionHand.MAIN_HAND);
            log("Noble interaction crouch="+crouch+" immediate="+(mc.screen==null?"none":mc.screen.getClass().getSimpleName()));
            next(step+1);
        }else if(step==6&&ticks>=15&&page("NobleDrawer")){
            shot("03-noble");key(256);mc.options.keyShift.setDown(true);next(7);
        }else if(step==8&&ticks>=20&&(page("NobleDrawer")||page("Conversation"))){
            shot("04-crouch");mc.options.keyShift.setDown(false);
            check(page("Conversation"),"crouch intercepted by "+mc.screen.getClass().getSimpleName());
            key(256);next(9);
        }else if(step==9&&ticks>=15&&mc.screen==null)finish(true);
    }
    private static volatile int district=-1, enemy, rationBefore, held, attempt;
    private static volatile boolean sighted;
    private static final Set<Integer> checkedSites=new HashSet<>();
    private static MarchWire.Page table()throws Exception{
        var property=mc.screen.getClass().getDeclaredField("view");
        property.setAccessible(true);
        return (MarchWire.Page)property.get(mc.screen);
    }
    // On a fresh COPY of a measurement run, find a naturally founded
    // frontier settlement. Only the test observer is moved. The UI must obtain
    // its own visibility, seal, troops, grain and report from the normal channels.
    private static void lookForTown(ServerPlayer p){
        var f=Watch.border(p.serverLevel());var m=f.sim;
        var town=m.towns.stream().filter(t->t.occupier>0&&t.occupier<8&&t.facilities()>=2&&!t.blockedCamp()&&
            m.contest(t.id)==null&&!checkedSites.contains(t.id)&&
            m.diplomacy.canDeclare(m,m.diplomacy.preview(m,t.occupier))==Diplomacy.Result.OK)
            .min(Comparator.comparingDouble(t->Math.hypot(t.x,t.z))).orElseThrow(()->new AssertionError("No eligible natural town"));
        district=town.id;enemy=town.occupier;checkedSites.add(district);
        log("Visit actual neutral settlement #"+district+" "+town.name+" "+town.x+","+town.y+","+town.z+" rank="+town.stage);
        p.getAbilities().mayfly=true;p.getAbilities().flying=true;p.onUpdateAbilities();
        p.teleportTo(p.serverLevel(),town.x+5.5,town.y+22,town.z+12.5,160f,56f);
    }
    private static void campaign()throws Exception{
        if(step!=2&&ticks>600){shot("failed-war-"+step);throw new AssertionError("stalled campaign step "+step+" "+mc.screen);}
        if(step==1){
            if(mc.screen!=null||ticks<100||Gazette.client==null)return;
            server(PeopleVisit::lookForTown);next(2);return;
        }
        if(step==2){
            if(ticks<180||ticks%15!=0)return;
            if(!sighted){
                boolean retry=ticks>=990;
                server(p->{
                    var f=Watch.border(p.serverLevel());var t=f.sim.town(district);
                    // The virtual rank of a virgin town stops counting as soon as its site is surveyed.
                    sighted=t!=null&&!t.fallen()&&!t.awaitingSite()&&t.occupier==enemy&&
                        t.made>=2&&!t.blockedCamp();
                    if(retry||sighted)log("Constructed="+t.made+" hold="+t.hold+" "+t.delayReason());
                    if(sighted)log("Firsthand arrival #"+district+" turn="+f.sim.turn+" reported="+t.firstVisit+" lastNear="+t.lastNear);
                    else if(retry)lookForTown(p);
                });
                if(retry&&!sighted)ticks=0;
                return;
            }
            shot("01-scout");
            server(p->{go(p,9.5,71,9.5,0);p.getAbilities().mayfly=p.getAbilities().flying=false;p.onUpdateAbilities();});
            next(3);return;
        }
        if(step==3&&ticks>=160&&mc.screen==null){desk();next(4);return;}
        if(step==4&&ticks==2)mc.keyboardHandler.keyPress(mc.getWindow().getWindow(),74,38,0,0);
        if(ticks<12)return;
        if(step==4&&page("Regency")){key(54);next(5);return;}
        if(step==5&&page("WarRoom")){shot("02-company");click(376,227,true);next(6);return;}
        if(!page("SandTable"))return;
        var view=table();if(view==null)return;
        switch(step){
            case 6->{
                for(int i=0;i<view.places().size();i++)if(view.places().get(i).id()==128+district){
                    click(65+(i%2)*122,151+i/2*19,true);next(7);return;
                }
                if(view.options().page()+1<view.pages()){click(206,248,true);next(6);return;}
                throw new AssertionError("Witnessed town missing from map");
            }
            case 7->{
                shot("03-known-target");check(view.check()==Expedition.Result.DECLARE,"declaration expected "+view.check());
                log("Known town "+view.to()+" free="+view.free()+" selected="+view.count()+" quote="+view.reserved()+" stock="+view.stock());
                server(p->{
                    var m=Watch.border(p.serverLevel()).sim;
                    check(!m.foes(0,enemy)&&m.army.marches.isEmpty(),"preview started war");
                    rationBefore=m.realms[0].held(1);
                });
                click(356,240,true);next(8);
            }
            case 8->{
                shot("04-declaration");server(p->check(!Watch.border(p.serverLevel()).sim.foes(0,enemy),"prompt started war"));
                click(377,217,true);next(9);
            }
            case 9->{
                shot("05-war-only");
                check(view.feedback()==Expedition.Result.GRANTED&&view.check()==Expedition.Result.READY,
                    "separate war decision "+view.feedback()+" plan="+view.check()+" buttons="+view.count());
                server(p->{
                    var m=Watch.border(p.serverLevel()).sim;
                    check(m.foes(0,enemy)&&m.diplomacy.declared(enemy)&&m.army.marches.isEmpty()&&m.realms[0].held(1)==rationBefore,
                        "declaration moved troops or food");
                });
                click(354,240,true);next(10);
            }
            case 10->{shot("06-muster");click(379,217,true);next(11);}
            case 11->{
                if(view.feedback()==Expedition.Result.STALE&&attempt++<2){log("Observed stock change, confirming updated quote");click(353,240,true);next(10);return;}
                var report=view.report();
                check(report!=null&&report.stage()==Expedition.Stage.ASSEMBLY&&report.held()>0&&view.people().size()>0,
                    "live muster failed "+view.feedback()+" "+report);
                held=report.held();
                log("signed march #"+report.id()+" members="+view.people().size()+" held="+held+" troops="+
                    view.people().stream().map(a->a.post()+" "+a.name()).toList());
                shot("07-mustered");click(360,224,true);next(12);
            }
            case 12->{shot("08-recall");click(379,217,true);next(13);}
            case 13->{
                var report=view.report();
                check(report!=null&&report.stage()==Expedition.Stage.CLOSED&&report.left()==0&&report.returned()==held&&
                    report.eaten()==0&&view.people().stream().allMatch(a->a.fate()==Expedition.Fate.RETURNED),"recall report "+report);
                log("assembly recall "+report.result()+" returned="+report.returned()+" named="+view.people().size());
                shot("09-return");
                server(p->{
                    var m=Watch.border(p.serverLevel()).sim;
                    check(m.foes(0,enemy)&&m.realms[0].held(1)==rationBefore,"recall incorrectly ended war or kept rations");
                });
                next(14);
            }
            case 14->finish(true);
        }
    }
    // Visit an ordinary, generated outpost. Only the observer and stimuli
    // are scripted. No unit is summoned, assigned a target or told to move.
    static Site keep;
    static int arrowsAfter;
    static volatile boolean posted;
    static boolean readyAtGate(int wait){
        if(posted){posted=false;return true;}
        if(ticks>wait&&ticks%23==0)server(p->{
            var c=Watch.court(p.serverLevel());
            var post=c.watch.landmarks.inspect(keep);
            posted=post.valid()&&!post.partial()&&c.watch.active.values().stream().anyMatch(g->
                g.slot/20==keep.key()&&g.duty()==Human.RANGER&&g.person!=null&&g.isAlive())
                &&p.serverLevel().getEntitiesOfClass(Human.class,p.getBoundingBox().inflate(46),
                    h->h.resident()&&h.person!=null&&h.person.site==keep.key()).size()>=1;
        });
        return false;
    }
    static UUID bowman;
    static void approach(ServerPlayer p){
        var at=keep.at(-1,1,23);
        go(p,at.getX()+.5,at.getY(),at.getZ()+.5,180+90*keep.turn());
    }
    static Human bow(ServerPlayer p){
        var c=Watch.court(p.serverLevel());
        var watch=c.watch;
        var at=watch.landmarks.inspect(keep);
        log("Post "+keep.label()+" "+keep.waypoint()+" "+at+" guards="+watch.active.values().stream()
            .filter(g->g.house()==keep.house()).map(g->g.slot+"/"+g.getName().getString()+" at "+g.blockPosition()).toList());
        return watch.active.values().stream().filter(g->g.slot/20==keep.key()&&g.duty()==Human.RANGER).findFirst().orElseThrow();
    }
    static BlockPos openSpot(ServerLevel w,int x,int z){
        for(int d:new int[]{0,1,-1,2,-2,3,-3}){
            var q=keep.at(x,1,z+d);
            if(Streets.floor(w,q)&&w.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(q)).isEmpty())return q;
        }
        throw new AssertionError("blocked test position "+x+" "+z);
    }
    static void outpost()throws Exception{
        if(step==20){
            mc.options.hideGui=true;
            server(p->{
                var c=Watch.court(p.serverLevel());
                keep=c.watch.chart.sites.stream().filter(a->a.house()==1&&a.type()==Site.KEEP).findFirst().orElseThrow();
                log("Travel to "+keep);approach(p);
            });next(21);
        }else if(step==21&&mc.screen==null&&readyAtGate(160)){
            shot("14-outpost");
            server(p->{
                sentry=bow(p);bowman=sentry.getUUID();
                var w=p.serverLevel();
                var spot=openSpot(w,0,25);
                raider=placeMob(w,EntityType.CREEPER,spot);
                log("Ranger "+bowman+" arrows="+sentry.arrows+" visible target="+sentry.hasLineOfSight(raider)+" at "+spot);
                check(raider.getTarget()==null&&sentry.opponent(raider),"unprovoked threat");
            });next(22);
        }else if(step==22&&ticks>168){
            server(p->{
                check(foeHit&&raider.getHealth()<raider.getMaxHealth(),"no actual defence hit");
                if(raider.isAlive())raider.discard();
                var w=p.serverLevel();
                var at=keep.at(0,1,14);
                go(p,at.getX()+.5,at.getY(),at.getZ()+.5,180+90*keep.turn());
                attacker=placeMob(w,EntityType.COW,openSpot(w,0,7));
                passer=placeMob(w,EntityType.COW,openSpot(w,0,4));
            });next(23);
        }else if(step==23&&ticks>42){
            shot("15-quiet");
            server(p->{
                var w=p.serverLevel();
                var victim=w.getEntitiesOfClass(Human.class,p.getBoundingBox().inflate(46),
                    h->h.resident()&&!h.guard()&&h.isAlive()&&h.person!=null&&h.person.site==keep.key())
                    .stream().min(Comparator.comparingDouble(h->h.distanceToSqr(attacker))).orElseThrow();
                check(attacker.getHealth()==attacker.getMaxHealth()&&passer.getHealth()==passer.getMaxHealth(),"animals initially safe");
                log("Controlled injury to resident "+victim.getName().getString()+" "+victim.blockPosition()+" by "+attacker.blockPosition());
                check(victim.hurt(w.damageSources().mobAttack(attacker),2),"registered injury");
            });next(24);
        }else if(step==24&&ticks>140){
            shot("16-rescue");
            server(p->{
                log("Rescue hit="+animalHit+" bystander HP="+passer.getHealth()+" archer arrows="+sentry.arrows);
                check(animalHit&&attacker.getHealth()<attacker.getMaxHealth()&&passer.isAlive()&&passer.getHealth()==passer.getMaxHealth(),"only assailant hit");
                // The bowman patrols the opposite gate. Place a second
                // threat within his actual arc, well away from the first test.
                var w=p.serverLevel();
                var a=sentry.start;var b=sentry.end;
                var dest=a.distSqr(sentry.blockPosition())>b.distSqr(sentry.blockPosition())?a:b;
                var direction=Direction.getNearest(dest.getX()-sentry.getBlockX(),0,dest.getZ()-sentry.getBlockZ());
                BlockPos spot=null;
                for(int n=8;n>=4;n--){
                    var along=sentry.blockPosition().relative(direction,n);
                    if(Streets.floor(w,along)&&w.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(along)).isEmpty()){
                        spot=along;break;
                    }
                }
                check(spot!=null,"clear patrol lane");
                foeHit=false;
                raider=placeMob(w,EntityType.CREEPER,spot);
                log("Second gate "+sentry.blockPosition()+" -> "+spot+" distance="+sentry.distanceTo(raider)+
                    " seen="+sentry.hasLineOfSight(raider)+" enemy="+sentry.opponent(raider));
                var eye=sentry.blockPosition().relative(direction,2).relative(direction.getClockWise(),4);
                if(Streets.floor(w,eye))go(p,eye.getX()+.5,eye.getY(),eye.getZ()+.5,direction.getCounterClockWise().toYRot());
            });next(28);
        }else if(step==28&&ticks>195){
            shot("17-after-combat");
            server(p->{
                arrowsAfter=sentry.arrows;
                log("Archer test fired="+(32-arrowsAfter)+" HP="+raider.getHealth()+" hit="+foeHit+" target="+sentry.getTarget());
                check(arrowsAfter<32&&foeHit&&raider.getHealth()<raider.getMaxHealth(),"outpost archer actually fired");
                if(raider.isAlive())raider.discard();
                go(p,9.5,71,9.5,0);
            });next(25);
        }else if(step==25&&ticks>135){
            server(p->{check(sentry.isRemoved(),"left active radius");approach(p);});next(26);
        }else if(step==26&&mc.screen==null&&readyAtGate(100)){
            server(p->{
                var again=bow(p);
                log("Returned "+again.getUUID()+" quiver="+again.arrows+" expected="+arrowsAfter);
                check(again!=sentry&&bowman.equals(again.getUUID())&&arrowsAfter==again.arrows,"identity and arrows across streaming");
            });next(27);
        }else if(step==27&&ticks>10)finish(true);
    }
    // Controlled threats on the archive's unmodified streets. Never steer guards.
    private static Mob raider,attacker,passer;
    private static Human sentry;
    private static boolean foeHit,animalHit;
    static Mob placeMob(ServerLevel w,EntityType<? extends Mob> type,int x,int z){
        return placeMob(w,type,new BlockPos(x,71,z));
    }
    static Mob placeMob(ServerLevel w,EntityType<? extends Mob> type,BlockPos spot){
        var v=type.create(w);
        v.setNoAi(true);v.setPersistenceRequired();
        v.moveTo(spot.getX()+.5,spot.getY(),spot.getZ()+.5,40,0);
        check(w.addFreshEntity(v),"test mob added");
        return v;
    }
    @SubscribeEvent public static void damaged(net.minecraftforge.event.entity.living.LivingDamageEvent e){
        if(!(mode.equals("watch")||mode.equals("outpost"))||e.getAmount()<=0)return;
        var source=e.getSource().getEntity();
        if(!(source instanceof Human h)||!h.guard()){
            if(e.getEntity()==raider||e.getEntity()==attacker||e.getEntity()==passer)
                log("Third party hit "+e.getEntity().getName().getString()+" from "+source+" amount="+e.getAmount());
            return;
        }
        if(e.getEntity()==raider)foeHit=true;
        if(e.getEntity()==attacker)animalHit=true;
        log("Actual watch strike "+h.getName().getString()+" -> "+e.getEntity().getName().getString()+" amount="+e.getAmount());
    }
    static void watch()throws Exception{
        if(step==1&&mc.screen==null&&ticks>80&&Gazette.client!=null){
            mc.options.hideGui=true;
            server(p->p.teleportTo(p.serverLevel(),23.5,71,7.5,162,7));next(2);
        }else if(step==2&&ticks>90){
            server(p->{
                var w=p.serverLevel();var c=Watch.court(w);
                sentry=c.watch.active.get(3);
                check(sentry!=null&&sentry.guard()&&sentry.isAlive()&&sentry.getTarget()==null,"east post on watch");
                log("Guard at "+sentry.blockPosition()+" original HP="+sentry.getHealth());
            });next(3);
        }else if(step==3&&ticks>12){record("sentries");next(4);}
        else if(step==4&&ticks>25){
            server(p->{
                var w=p.serverLevel();
                int x=sentry.getBlockX()<=20?24:17;
                // Use a melee target. Bowmen handle creepers at the outpost.
                raider=placeMob(w,EntityType.HUSK,x,0);
                check(raider.getTarget()==null&&sentry.opponent(raider),"passive hostile recognised");
                log("Unprovoked husk "+raider.blockPosition()+" at "+sentry.distanceTo(raider)+" blocks");
            });next(5);
        }else if(step==5&&ticks>0&&ticks<=115&&ticks%20==0){
            server(p->log("Sentry at "+sentry.blockPosition()+" target="+(sentry.getTarget()==raider)+
                " enemyHP="+raider.getHealth()+" visible="+sentry.hasLineOfSight(raider)+
                " alive="+raider.isAlive()+" attack="+sentry.canAttack(raider)));
        }else if(step==5&&ticks>115){
            server(p->{
                check(foeHit&&raider.getHealth()<raider.getMaxHealth(),"hostile was struck");
                if(raider.isAlive())raider.discard();
                var w=p.serverLevel();
                int x=sentry.getBlockX()<=20?23:18;
                attacker=placeMob(w,EntityType.COW,x,1);
                passer=placeMob(w,EntityType.COW,x+2,-1);
                check(!sentry.opponent(attacker)&&!sentry.opponent(passer),"innocent animals");
            });next(6);
        }else if(step==6&&ticks>35){
            server(p->{
                var w=p.serverLevel();
                check(attacker.getHealth()==attacker.getMaxHealth()&&passer.getHealth()==passer.getMaxHealth(),"both untouched before incident");
                var victim=w.getEntitiesOfClass(Human.class,sentry.getBoundingBox().inflate(15),u->u.resident()&&!u.guard()&&u.isAlive())
                    .stream().findFirst().orElse(sentry);
                log("Test animal hurt "+victim.getName().getString()+" at "+victim.blockPosition());
                check(victim.hurt(w.damageSources().mobAttack(attacker),3),"real damage event");
            });next(7);
        }else if(step==7&&ticks>126){
            cut();
            server(p->{
                check(animalHit&&attacker.getHealth()<attacker.getMaxHealth(),"actual defence strike");
                check(passer.isAlive()&&passer.getHealth()==passer.getMaxHealth()&&
                    !sentry.opponent(passer)&&!sentry.opponent(p),"bystanders safe");
                log("First strike="+foeHit+" retaliation="+animalHit+" bystander="+passer.getHealth());
            });next(8);
        }else if(step==8&&ticks>10)finish(true);
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||finished)return;
        try{
            check(mc.gameDirectory.toPath().toAbsolutePath().normalize().equals(dir)&&
                  dir.getParent().getFileName().toString().equals("visits")&&
                  Files.isRegularFile(dir.resolve("saves/Northwind_Seven_1201/.dragonhold-p5-migration.json")),
                  "disposable prepared world required");
            if(mc.getOverlay()!=null||frames<ready)return;
            ticks++;
            if((mode.equals("film")||mode.equals("evening"))?ticks>3900:mode.equals("supply")?ticks>2900:ticks>1100||!mode.equals("ui")&&step==4&&ticks>120){
                shot("blocked");throw new IllegalStateException("timeout "+step+" "+mc.screen);
            }
            if(job!=null){if(!job.isDone())return;job.join();job=null;}
            if(step==0&&mc.screen instanceof TitleScreen&&ticks>8){
                next(1);mc.createWorldOpenFlows().loadLevel(mc.screen,"Northwind_Seven_1201");return;
            }
            if(mc.player==null||mc.level==null)return;
            if(mode.equals("audience")){audience();return;}
            if(mode.equals("campaign")){campaign();return;}
            if(mode.equals("watch")){watch();return;}
            if(mode.equals("supply")){supply();return;}
            if(mode.equals("film")||mode.equals("evening")){film();return;}
            if(mode.equals("outpost")){
                if(step==1&&mc.screen==null&&ticks>95&&Gazette.client!=null)next(20);
                if(step>=20)outpost();
                return;
            }
            if(mode.equals("ui")&&step>=2){ui();return;}
            if(step==1&&mc.screen==null&&ticks>70&&Gazette.client!=null){
                server(p->{go(p,9.5,71,9.5,0);});next(2);
            }else if(step==2&&ticks>=155&&mc.screen==null){
                shot("01-square");
                server(p->{count(p,"square");market(p);});next(3);
            }else if(step==3&&ticks>=9){
                var actor=mc.level.getEntity(keeper);
                if(actor==null||mc.player.distanceToSqr(actor)>25)return;
                mc.gameMode.interact(mc.player,actor,InteractionHand.MAIN_HAND);next(4);
            }else if(step==4&&ticks>10&&mc.screen instanceof TradeScreen){
                var view=report();check(!view.rows().isEmpty(),"empty shop");
                log("real right-click: "+view.keeper()+" catalog="+view.services()+" rows="+view.rows().size());
                shot("02-trade");mc.screen.onClose();next(5);
            }else if(step==5&&ticks>7){
                server(p->{count(p,"post-trade");go(p,-112.5,71,93.5,90);});next(6);
            }else if(step==6&&ticks>155){
                shot("03-inner");server(p->count(p,"inner"));next(7);
            }else if(step==7&&ticks>250){
                shot("04-fields");server(p->{count(p,"inner harvest");go(p,-250.5,71,124.5,119);});next(8);
            }else if(step==8&&ticks>150){
                shot("05-polder");server(p->count(p,"polder"));next(9);
            }else if(step==9&&ticks>500){
                shot("06-farm");server(p->{count(p,"polder harvest");go(p,-170.5,13,-26.5,90);});next(10);
            }else if(step==10&&ticks>165){
                shot("07-mine");server(p->{count(p,"mine");go(p,10.5,71,10.5,0);});next(11);
            }else if(step==11&&ticks>140){
                shot("08-return");server(p->{count(p,"return");check(walked>=3,"too little movement");
                   var who=Watch.court(p.serverLevel()).watch.book.people.get(followed);
                   check(who!=null&&who.living(),"keeper lost");});next(12);
            }else if(step==12&&ticks>8)finish(true);
        }catch(Throwable error){error.printStackTrace();log("ERROR step "+step+" "+error);finish(false);}
    }
}
