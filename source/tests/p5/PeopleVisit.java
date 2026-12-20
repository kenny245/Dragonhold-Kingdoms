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

/** Disposable client check. Only hidden.py adds these classes to its own copy of the mod. */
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
            case 5 -> {if(page("Regency")){shot("04-storage");key(51);next(6);}}
            case 6 -> {if(page("Planner")){shot("05-build");key(82);key(70);next(7);}}
            case 7 -> {if(page("Planner")){shot("06-outline");mc.screen.onClose();next(8);}}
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
            case 17 -> {if(page("Conversation")){shot("12-answer");click(450,187,false);next(18);}}
            case 18 -> {if(page("Conversation")){shot("13-exchange");mc.screen.onClose();next(19);}}
            case 19 -> {
                if(mc.screen!=null){mc.screen.onClose();return;}
                server(p->{count(p,"end of visit");});
                next(20);
            }
            case 20 -> finish(true);
        }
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
            if(mode.equals("supply")){supply();return;}
            if(mode.equals("film")||mode.equals("evening")){film();return;}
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
