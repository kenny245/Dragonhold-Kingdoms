package realm.kingdoms;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.worldselection.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.client.*;
@Mod.EventBusSubscriber(modid=Kingdoms.ID,value=Dist.CLIENT)
public final class Tour {
 static final Path dir=Path.of(System.getProperty("check.desktop"));
 static final String mode=System.getProperty("check.mode");
 static final boolean resume=Boolean.getBoolean("check.reload");
 static final int view=Integer.getInteger("p4.view");
 static final long seed=Long.getLong("p4.seed");
 static Minecraft mc;
 static Queue<String> commands;
 static String[] cmd;
 static String name;
 static Site site;
 static int step,idle,delay,age,steady;
 static Vec3 goal;
 static float yaw,pitch;
 static volatile boolean ready;
 static volatile String error;
 static long began,frame,serverStart;
 // Optional diagnostic replay only. Sampling can itself lengthen a tick.
 static final boolean traceTicks=Boolean.parseBoolean(System.getenv("P4_TRACE_TICKS"));
 static volatile long activeTick;
 static long lastSample;
 static Thread serverThread;
 // One monotonic clock across a walk and its following purchase. Keep
 // observations on the client thread and flush outside the sampled step.
 static final long origin=System.nanoTime();
 static final List<String> access=new ArrayList<>();
 static boolean morning,entryClear,atCounter;
 static void mark(String event){
    long stamp=event.equals("start")?began:System.nanoTime();
    access.add(name+"\t"+event+"\t"+(stamp-origin)/1000L);
 }
 static int frames;
 static boolean openingAnother;
 static long secondSeed;
 static Walk walk;
 static Gather gather;
 static KelpRun kelp;
 static Shopping buying;
 static boolean failed;
 static boolean campaign(){return mode.startsWith("road");}
 static BlockPos service(Site city,String which,boolean block){
    if(city.districts()){
        var m=CityPlan.of(city).shops.stream().filter(v->v.profile().equals(which)&&v.phase()==0).findFirst().orElseThrow();
        return block?m.block(city):m.feet(city);
    }
    var home=Blueprint.forSite(city).beds.get(Integer.parseInt(which));
    return block?city.at(home.jobX(),home.floor()+1,home.jobZ()):city.at(home.x(),home.floor()+1,home.z());
 }
 static void halt(String reason)throws Exception{
    log("LEG FAILED "+reason+" "+Shopping.bag(mc));
    shot("stopped-"+name);
    failed=true;commands.clear();next(4);
 }

 static LampRun lamp;
 static ReadAtlas atlas;
 static Ride ride;
 static BlockPos ledge;
 static Block surface;
 static SurvivalWalk travel;
 static final List<Long> frameTimes=new ArrayList<>();
 static final java.util.concurrent.ConcurrentLinkedQueue<Long> ticks=new java.util.concurrent.ConcurrentLinkedQueue<>();
 static void log(String s){System.out.println("VISIT "+mode+" "+step+" "+s);System.out.flush();}
 static void expect(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static void next(int n){step=n;delay=5;age=0;steady=0;}
 static void shot(String n)throws Exception{
    try(var png=Screenshot.takeScreenshot(mc.getMainRenderTarget())){png.writeToFile(dir.resolve(n+".png"));}
    log("shot "+n+" "+mc.player.blockPosition().toShortString()+" "+mc.levelRenderer.getChunkStatistics());
 }
 static void click(String key){
   for(var c:mc.screen.children())if(c instanceof Button b&&b.active&&b.visible&&
      b.getMessage() instanceof TranslatableComponent tr&&tr.getKey().equals(key)){b.onPress();return;}
   throw new AssertionError("missing "+key);
 }
 @SubscribeEvent public static void server(TickEvent.ServerTickEvent e){
    if(e.phase==TickEvent.Phase.START){
        serverStart=System.nanoTime();
        if(traceTicks){serverThread=Thread.currentThread();activeTick=serverStart;}
    }else if(serverStart!=0){
        long elapsed=(System.nanoTime()-serverStart)/1000L;
        if(traceTicks){
            activeTick=0;
            if(elapsed>=150000)log("long tick "+serverStart+" "+name+" us="+elapsed);
        }
        ticks.add(elapsed);
    }
 }
 static void sampleTick(long now){
    long stamp=activeTick;
    if(stamp==0||now-stamp<150000000L||now-lastSample<50000000L)return;
    lastSample=now;
    var frames=serverThread.getStackTrace();
    if(activeTick!=stamp)return;
    var stack=new StringJoiner(" <- ");
    for(var call:frames)stack.add(call.getClassName()+"."+call.getMethodName()+":"+call.getLineNumber());
    log("tick sample "+stamp+" "+name+" us="+(now-stamp)/1000L+" "+stack);
 }
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e){
    if(e.phase!=TickEvent.Phase.END)return;
    long now=System.nanoTime();if(frame!=0)frameTimes.add((now-frame)/1000L);
    frame=now;frames++;
    if(traceTicks)sampleTick(now);
 }
 static void report()throws Exception{
    if(name==null)return;
    var current=new ArrayList<Long>();
    for(Long p;(p=ticks.poll())!=null;)current.add(p);
    append("server",current);append("frame",frameTimes);frameTimes.clear();
    log("finish "+name+" ms="+(System.nanoTime()-began)/1000000+" player="+mc.player.position());
    if(!access.isEmpty()){
        Files.write(dir.resolve("access.tsv"),access,StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        access.clear();
    }
    name=null;
 }
 static void append(String kind,List<Long> data)throws Exception{
    if(data.isEmpty())return;
    try(var out=Files.newBufferedWriter(dir.resolve(kind+".tsv"),StandardOpenOption.CREATE,StandardOpenOption.APPEND)){
        out.write(name);
        for(long v:data)out.write("\t"+v);
        out.newLine();
    }
    data.sort(null);
    int size=data.size();
    log(kind+" "+name+" n="+size+" med="+data.get(size/2)+" p95="+data.get(95*size/100)+" p99="+data.get(99*size/100)+" max="+data.get(size-1)+" us");
 }
 static void inspectFirst(){
    var chart=Gazette.client.chart();
    log("world seed="+mc.getSingleplayerServer().overworld().getSeed()+" locations="+chart);
    expect(mc.getSingleplayerServer().overworld().getSeed()==(openingAnother?secondSeed:seed),"seed");
 }
 static Site site(int h,int t){
    return Gazette.client.chart().stream().filter(s->s.type()==t&&s.house()==h).findFirst().orElseThrow();
 }
 static int n(int i){return Integer.parseInt(cmd[i]);}
 static void position(BlockPos at,float direction,float look,int hour,boolean observer){
    mc.player.setDeltaMovement(Vec3.ZERO);
    ready=false;goal=Vec3.atBottomCenterOf(at);yaw=direction;pitch=look;
    var server=Objects.requireNonNull(mc.getSingleplayerServer());
    UUID id=mc.player.getUUID();
    server.execute(()->{
        try{
            var w=server.overworld();var player=Objects.requireNonNull(server.getPlayerList().getPlayer(id));
            var rules=w.getGameRules();
            if(hour>=0){
                w.setDayTime(hour);
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false,server);
                w.setWeatherParameters(60000,0,false,false);
            }
            player.setGameMode(observer?GameType.SPECTATOR:GameType.SURVIVAL);
            player.setDeltaMovement(Vec3.ZERO);
            player.teleportTo(w,goal.x,goal.y,goal.z,direction,look);
            ready=true;
        }catch(Throwable e){error=e.toString();e.printStackTrace();}
    });
 }
 static boolean settled(){
    if(!ready||mc.player.position().distanceToSqr(goal)>6)return false;
    mc.player.setYRot(yaw);mc.player.setXRot(pitch);
    var centre=mc.player.chunkPosition();
    int r=Math.max(2,view-2),loaded=0,needed=0;
    for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
        if(x*x+z*z>r*r)continue;
        needed++;
        if(mc.level.getChunkSource().getChunkNow(x+centre.x,z+centre.z)!=null)loaded++;
    }
    if(loaded!=needed||mc.levelRenderer.countRenderedChunks()==0||!mc.levelRenderer.hasRenderedAllChunks()){
        steady=0;
        if(age%200==0)log("stream "+name+" "+loaded+"/"+needed+" "+mc.levelRenderer.getChunkStatistics());
        return false;
    }
    return ++steady>=18;
 }
 static void begin()throws Exception{
    report();
    if(commands.isEmpty()){next(90);return;}
    cmd=commands.remove().split(" +");name=cmd[1];began=System.nanoTime();
    ticks.clear();frameTimes.clear();
    morning=cmd[0].equals("walk")&&cmd[4].equals("morning");
    entryClear=atCounter=false;
    if(morning||cmd[0].equals("trade")||cmd[0].equals("serve")||cmd[0].equals("reach"))mark("start");
    log("begin "+String.join(" ",cmd));
    site=site(n(2),n(3));
    if(campaign()&&!Set.of("start","kelp","harvest","travel","reach","trade","guide","sod","rock","lamp","foot","hop").contains(cmd[0]))
        throw new IllegalStateException("No staging in campaign "+cmd[0]);
    switch(cmd[0]){
        case "start" -> {
            expect(mc.gameMode.getPlayerMode()==GameType.SURVIVAL&&!mc.player.getAbilities().flying,"survival");
            if(!resume)expect(mc.player.getInventory().isEmpty(),"empty inventory");
            log("campaign "+mode+" "+Shopping.bag(mc)+" difficulty="+mc.level.getDifficulty()+" position="+mc.player.position()+
                " time="+mc.level.getDayTime());
            shot(name);next(4);
        }
        case "lamp" -> {lamp=new LampRun(mc,name,site);next(23);}
        case "guide","desk" -> {atlas=new ReadAtlas(mc,cmd);next(24);}
        case "stage_ui" -> {
            // Only disposable non-campaign profiles may stage a position.
            // Discovery and the actual shop menu still go through game events.
            expect(mc.screen==null&&site.districts(),"expected a built district");
            mc.options.hideGui=false;
            BlockPos at=cmd.length==4?site.waypoint():service(site,cmd[4],false);
            position(at,180+90*site.turn(),10,5150,false);
            next(40);
        }
        case "trade" -> {buying=new Shopping(mc,cmd,site);next(20);}
        case "kelp" -> {kelp=new KelpRun(mc,dir,name,n(4));next(22);}
        case "harvest" -> {
            if(!mc.mouseHandler.isMouseGrabbed())mc.mouseHandler.grabMouse();
            gather=new Gather(dir.resolve(name+".csv"),p->Chronicle.current!=null&&
                Chronicle.current.towns.stream().noneMatch(t->Math.abs(t.x-p.getX())<72&&Math.abs(t.z-p.getZ())<72));
            for(var point:Gazette.client.chart())gather.exclude(point.at(0,0,0),point.envelope());
            log("begin harvest "+Shopping.bag(mc)+" captured="+mc.mouseHandler.isMouseGrabbed());
            next(21);
        }
        case "reach" -> {
            travel=new SurvivalWalk(dir.resolve(name+".csv"));
            var target=service(site,cmd[4],false);
            Shopping.freeHand(mc);
            travel.start(name,target,0,1);
            log("reach "+cmd[4]+" "+target);next(8);
        }
        case "sod", "rock" -> {
            // Aim and hold the normal survival key at one named natural
            // obstruction outside settlements, only in a disposable trip.
            ledge=new BlockPos(n(4),n(5),n(6));
            surface=mc.level.getBlockState(ledge).getBlock();
            boolean bank=cmd[0].equals("sod")?surface==Blocks.GRASS_BLOCK:surface==Blocks.STONE||surface==Blocks.DIORITE;
            expect(campaign()&&mc.gameMode.getPlayerMode()==GameType.SURVIVAL&&bank,"natural bank");
            for(var point:Gazette.client.chart())expect(Math.abs(point.x()-ledge.getX())>point.envelope()||
                Math.abs(point.z()-ledge.getZ())>point.envelope(),"outside every settlement");
            expect(Chronicle.current!=null&&Chronicle.current.towns.stream().noneMatch(t->
                Math.abs(t.x-ledge.getX())<=72&&Math.abs(t.z-ledge.getZ())<=72),"outside every town");
            Shopping.freeHand(mc);
            expect(mc.player.getMainHandItem().isEmpty(),"empty hand");
            next(38);
        }
        case "hop" -> {
            // A single player-directed jump, e.g. around a raised corner.
            // The rolling search deliberately rejects diagonal ascents.
            goal=Vec3.atBottomCenterOf(new BlockPos(n(4),n(5),n(6)));
            expect(campaign()&&mc.gameMode.getPlayerMode()==GameType.SURVIVAL,"on-foot trip");
            next(41);
        }
        case "foot" -> {
            travel=new SurvivalWalk(dir.resolve(name+".csv"));
            travel.start(name,new BlockPos(n(4),n(5),n(6)),n(7),n(8));next(8);
        }
        case "splash" -> {
            mc.options.hideGui=false;
            position(site.at(n(4),n(5),n(6)),n(7)+90*site.turn(),0,n(8),false);
            next(39);
        }
        case "boat","horse" -> {
            mc.options.hideGui=false;
            boolean boat=cmd[0].equals("boat");
            ride=new Ride(mc,site,boat,n(4),n(5),n(6),n(7));
            position(boat?site.at(7,1,292):ride.where,ride.yaw,0,n(8),false);
            next(36);
        }
        case "yard" -> {
            mc.options.hideGui=true;
            var mark=CityPlan.of(site).points.stream().filter(m->m.kind().equals("extension")&&
                m.profile().equals(cmd[4])).findFirst().orElseThrow();
            int dx=site.dx(n(5),n(6)),dz=site.dz(n(5),n(6));
            var camera=mark.feet(site).offset(dx,14,dz);
            position(camera,(float)Math.toDegrees(Math.atan2(dx,-dz)),26,n(7),true);
            next(5);
        }
        case "camera" -> {
            mc.options.hideGui=true;
            position(new BlockPos(n(4),n(5),n(6)),n(7),n(8),n(9),true);
            next(5);
        }
        case "profile" -> {
            mc.options.hideGui=true;next(31);
        }
        case "observe" -> {
            Observations.snapshot(mc,name,view+2,cmd.length>4&&cmd[4].equals("gc"));next(32);
        }
        case "different" -> {
            secondSeed=Long.parseLong(cmd[4]);
            mc.level.disconnect();mc.clearLevel(new TitleScreen());next(33);
        }
        case "fund" -> {
            Observations.fund(mc);next(34);
        }
        case "serve" -> {
            mc.options.hideGui=false;
            var feet=service(site,cmd[4],false);
            position(feet,180+90*site.turn(),10,5150,false);
            next(35);
        }
        case "look" -> {
            mc.options.hideGui=true;
            position(site.at(n(4),n(5),n(6)),n(7)+90*site.turn(),n(8),n(9),true);
            next(5);
        }
        case "walk" -> {
            mc.options.hideGui=false;
            String file=site.house()+"_"+(site.type()==0?"capital":site.type()==1?"village":"keep")+"_"+(char)(64+site.variant())+"_"+cmd[4]+".tsv";
            walk=new Walk(dir.getParent().resolve("routes").resolve(file),dir.resolve(name+".tsv"),site.at(0,0,0),site.turn());
            position(walk.start(),180+90*site.turn(),0,n(5),false);
            next(6);
        }
        case "travel" -> {
            mc.options.hideGui=false;
            travel=new SurvivalWalk(dir.resolve(name+".csv"));
            if(cmd.length==4)travel.start(name,site.waypoint(),2,2);
            else travel.start(name,site.at(n(4),n(5),n(6)),n(7),cmd.length>8?n(8):1);
            next(8);
        }
        default -> throw new IllegalArgumentException(cmd[0]);
    }
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
    if(e.phase!=TickEvent.Phase.END||step>=100)return;
    mc=Minecraft.getInstance();
    try{
        expect(error==null,error);
        expect(mc.gameDirectory.toPath().toAbsolutePath().normalize().equals(dir.toAbsolutePath().normalize()),"isolated instance");
        if(++idle%500==0)log("status "+(mc.player==null?mc.screen:mc.player.position())+" "+name+" "+(walk==null?"":walk.status()));
        if(step==6&&morning&&ready&&!entryClear&&walk.clearThrough(mc.level,2)){
            mark("clear");entryClear=true;
        }
        if(step==35&&ready&&!atCounter){
            var delta=mc.player.position().subtract(goal);
            var pos=mc.player.chunkPosition();
            if(Math.abs(delta.x)<.5&&Math.abs(delta.z)<.5&&Math.abs(delta.y)<=1.5&&
               mc.level.getChunkSource().getChunkNow(pos.x,pos.z)!=null){
                mark("counter");atCounter=true;
            }
        }
        if(mc.getOverlay()!=null||delay-->0)return;
        if(++age>6000&&step!=7&&step!=8&&step!=20&&step!=21&&step!=22&&step!=31)throw new AssertionError("timeout "+step+" "+name+" "+mc.screen);
        if(mc.screen instanceof ConfirmScreen q&&q.getTitle().toString().contains("backupQuestion.experimental")){
            var choices=q.children().stream().filter(v->v instanceof Button).map(v->(Button)v).toList();
            if(!choices.isEmpty()&&choices.get(0).active)choices.get(0).onPress();return;
        }
        switch(step){
        case 0 -> {
            if(mc.screen instanceof TitleScreen&&Integer.getInteger("check.width")==1920&&
                    (mc.getWindow().getHeight()!=1080||mc.getWindow().getWidth()!=1920)){
                long window=mc.getWindow().getWindow();
                org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(window,org.lwjgl.glfw.GLFW.GLFW_DECORATED,0);
                org.lwjgl.glfw.GLFW.glfwSetWindowPos(window,0,0);
                org.lwjgl.glfw.GLFW.glfwSetWindowSize(window,1920,1080);
                delay=20;return;
            }
            if(!(mc.screen instanceof TitleScreen))return;
            commands=new ArrayDeque<>();
            for(var s:Files.readAllLines(dir.resolve("sequence.txt")))if(!s.isBlank()&&!s.startsWith("#"))commands.add(s.strip());
            if(resume){mc.loadLevel("Realm");next(2);}
            else {mc.setScreen(CreateWorldScreen.createFresh(mc.screen));next(1);}
        }
        case 1 -> {
            if(Boolean.getBoolean("check.quiet")){
                for(var child:mc.screen.children())if(child instanceof CycleButton<?> item && item.getValue() instanceof Difficulty){
                    for(int i=0;i<4&&item.getValue()!=Difficulty.PEACEFUL;i++)item.onPress();
                    expect(item.getValue()==Difficulty.PEACEFUL,"difficulty setting");
                }
            }
            for(var child:mc.screen.children())if(child instanceof EditBox box&&box.getMessage() instanceof TranslatableComponent tr&&
              tr.getKey().equals("selectWorld.enterSeed")){box.setValue(Long.toString(openingAnother?secondSeed:seed));break;}
            click("selectWorld.create");next(2);
        }
        case 2 -> {
            if(mc.player==null||mc.level==null||mc.screen!=null||Gazette.client==null)return;
            inspectFirst();next(4);
        }
        case 4 -> begin();
        case 5 -> {if(settled()){shot(name);next(4);}}
        case 6 -> {
            if(ready&&age>80&&mc.player.position().distanceToSqr(goal)>1.0){
                log("reset staging position before route");age=0;steady=0;position(walk.start(),yaw,0,n(5),false);return;
            }
            if(settled()){
                if(morning)mark("steady");
                log("walk starting "+walk.start()+" goal="+walk.goal()+" steps="+walk.steps());next(7);
            }
        }
        case 7 -> {
            int before=walk.lastVia();
            boolean finished=walk.tick(mc);
            // morning.py exports the outside start, south gate, inside and desk.
            if(morning&&walk.lastVia()!=before){
                switch(walk.lastVia()){
                    case 0 -> mark("outside");
                    case 1 -> mark("gate");
                    case 2 -> mark("inside");
                    case 3 -> mark("counter");
                }
            }
            if(finished){
                log("walk end "+name+" "+walk.status()+" done="+walk.success()+" distance="+walk.distance()+" ticks="+walk.ticks());
                if(!walk.success())failed=true;
                shot(name);walk=null;next(4);
            }
        }
        case 8 -> {
            var state=travel.tick(mc);
            if(state!=SurvivalWalk.State.WALKING){
                log("travel "+state+" reason="+travel.reason()+" distance="+travel.distance()+" ticks="+travel.ticks()+" water="+travel.waterTicks());
                if(state!=SurvivalWalk.State.ARRIVED){halt(travel.reason());travel=null;return;}
                if(cmd[0].equals("reach"))mark("counter");
                shot(name);travel=null;next(4);
            }
        }
        case 23 -> {
            if(lamp.tick()){
                if(!lamp.success){halt(lamp.reason);return;}
                lamp=null;next(4);
            }
        }
        case 24 -> {if(atlas.tick()){atlas=null;next(4);}}
        case 40 -> {
            if(!settled()||Gazette.client==null||!Gazette.client.known(site))return;
            log("staged visit discovered "+site.label()+" at "+mc.player.blockPosition());
            shot(name);next(4);
        }
        case 22 -> {
            if(kelp.tick()){
                if(!kelp.success){halt(kelp.reason);return;}
                shot(name);next(4);kelp=null;
            }
        }
        case 20 -> {
            if(buying.tick()){
                if(!buying.success){halt(buying.status);return;}
                buying=null;next(4);
            }
        }
        case 21 -> {
            if(age%400==0)log("harvest "+gather.status()+" "+Shopping.bag(mc));
            if(gather.tick(mc)){
                log("harvest "+gather.status()+" "+Shopping.bag(mc));
                shot(name);
                if(!gather.success()&&cmd.length<5){halt(gather.status());return;}
                gather=null;next(4);
            }
        }
        case 31 -> {
            if(age==1){yaw=mc.player.getYRot();ticks.clear();frameTimes.clear();began=System.nanoTime();}
            if(cmd.length>5)mc.player.setYRot(yaw+n(5)*(float)age/20);
            if((System.nanoTime()-began)/1000000>=n(4)*1000){shot(name);next(4);}
        }
        case 32 -> {if(Observations.complete)next(4);}
        case 33 -> {
            if(mc.getSingleplayerServer()!=null||!(mc.screen instanceof TitleScreen))return;
            expect(Gazette.client==null&&Chronicle.current==null,"stale world chart");
            if(!Observations.legacy()){
                expect(CityPlan.cached()==0,"old district columns after title");
                ReadAtlas.checkCleared();
                // Allow queued report callbacks to run before joining another world.
                if(++steady<20)return;
            }
            log("cleared chart, new seed="+secondSeed);
            openingAnother=true;mc.setScreen(CreateWorldScreen.createFresh(mc.screen));next(1);
        }
        case 34 -> {
            if(Shopping.coins(mc)==10000){log("trial budget "+Shopping.bag(mc));next(4);}
        }
        case 35 -> {if(settled()){mark("steady");buying=new Shopping(mc,cmd,site);next(20);}}
        case 36 -> {if(settled()){ride.place();next(37);}}
        case 37 -> {if(ride.tick()){
            if(!ride.passed){halt("vehicle blocked");return;}
            ride=null;next(4);delay=20;
        }}
        case 39 -> {
            if(ready&&mc.player.isInWater()&&mc.player.position().distanceToSqr(goal)<16){
                log("swimmer entered water "+mc.player.position());
                shot(name);next(4);
            }else if(age>160)halt("dry landing");
        }
        case 38 -> {
            var found=mc.level.getBlockState(ledge);
            if(!found.is(surface)){
                mc.options.keyAttack.setDown(false);
                if(!found.isAir()){halt("unexpected bank");return;}
                log("dug one "+surface+" at "+ledge+" using empty hand");
                shot(name);next(4);
            }else if(age>240||!mc.player.getMainHandItem().isEmpty()||!Shopping.aim(mc,ledge,.45)){
                mc.options.keyAttack.setDown(false);halt("bank not in reach");
            }else{
                mc.options.keyAttack.setDown(age>4&&mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit&&
                    hit.getBlockPos().equals(ledge));
            }
        }
        case 41 -> {
            var p=mc.player;
            var delta=goal.subtract(p.position());
            boolean end=age>24||age>4&&p.isOnGround();
            log("hop "+age+" "+p.position()+" landed="+p.isOnGround());
            mc.options.keyUp.setDown(!end&&delta.horizontalDistance()>.33);
            mc.options.keySprint.setDown(!end);
            mc.options.keyJump.setDown(age==2||age==3);
            if(end){
                if(p.isOnGround()&&delta.y<=.1&&delta.lengthSqr()<2.25){shot(name);next(4);}
                else halt("missed ledge");
            }else p.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        }
        case 90 -> {mc.options.hideGui=false;mc.setScreen(null);mc.level.disconnect();mc.clearLevel(new TitleScreen());next(91);}
        case 91 -> {if(mc.getSingleplayerServer()!=null)return;step=100;log((failed?"STOPPED ":"PASS ")+mode);mc.stop();}
        }
    }catch(Throwable failure){
        log("FAILED "+failure);failure.printStackTrace();
        try{if(mc.player!=null)shot("failure");}catch(Throwable ignored){}
        step=101;mc.stop();
    }
 }
}
