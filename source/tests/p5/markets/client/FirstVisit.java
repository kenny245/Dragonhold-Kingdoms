package realm.kingdoms.client;

import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.*;

/** Private desktop only. Navigate by the displayed bearing, with real collision,
 * door, line-of-sight, survival and trade rules. No teleport or inventory edits. */
@Mod.EventBusSubscriber(modid=Kingdoms.ID,value=Dist.CLIENT)
public final class FirstVisit {
    private static final Minecraft mc=Minecraft.getInstance();
    private static final Path DIR=Path.of(System.getProperty("dk.sandbox"));
    private static final boolean COPY=Boolean.getBoolean("dk.copy");
    private static final boolean HATCH=Boolean.getBoolean("dk.placeEgg");
    private static final int SEAT=Integer.getInteger("dk.seat",5);
    private static final boolean MEASURE=Boolean.getBoolean("dk.measure");
    private static final String LAND=System.getProperty("dk.walkTo","");
    private static final boolean TOUR=Boolean.getBoolean("dk.court");
    private static volatile int section;
    private static final boolean STEADY=Boolean.getBoolean("dk.steady");
    private static volatile int steadyTicks,loadedChunks;
    private static long loadedStart;
    private static volatile long purchaseStart;
    private static final boolean TIMINGS=Boolean.getBoolean("dk.timings");
    private static final long[][] samples=MEASURE?new long[16000][8]:null;
    private static long previousMillis;
    private static int rows,lastTick,lastSection;
    private static net.minecraft.server.MinecraftServer measured;
    private static Object member(Class<?> type,Object instance,String name)throws ReflectiveOperationException{
        var f=type.getDeclaredField(name);f.setAccessible(true);return f.get(instance);
    }
    // Observe the completed vanilla tick, not the sleep between two events.
    // Cross the integrated-server restart only by beginning a fresh sample group.
    private static void sample(TickEvent.ServerTickEvent event)throws Exception{
        var server=event.getServer();
        int tick=server.getTickCount();
        if(STEADY){
            var chunks=server.overworld().getChunkSource().getLoadedChunksCount();
            steadyTicks=measured==server&&chunks==loadedChunks?steadyTicks+1:0;
            loadedChunks=chunks;
        }
        if(measured==server&&lastTick+1==tick&&lastSection!=0){
            if(rows>=samples.length)throw new AssertionError("tick sample capacity");
            long[] r=samples[rows++];
            var world=server.overworld();
            r[0]=lastSection;r[1]=lastTick;r[2]=server.tickTimes[lastTick%server.tickTimes.length];
            r[3]=world.getChunkSource().getLoadedChunksCount();
            r[4]=world.getForcedChunks().size();
            var sessions=(java.util.Map<?,?>)member(Accession.class,null,"SESSIONS");
            var arrival=sessions.get(world);
            var watch=member(Watch.class,null,"live");
            var realm=watch==null?null:field(watch,"frontier");
            r[5]=arrival!=null&&field(arrival,"lease")!=null?1:0;
            r[6]=realm!=null&&field(field(realm,"manager"),"chunk")!=null?1:0;
            r[7]=previousMillis;
        }
        if(TIMINGS)previousMillis=java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();
        measured=server;lastTick=tick;lastSection=section;
    }
    private static void writeSamples()throws java.io.IOException{
        var result=new StringBuilder("section,tick,ns,loaded,forced,arrival,steward,uptime_ms\n");
        for(int i=0;i<rows;i++){
            var r=samples[i];
            result.append(switch((int)r[0]){case 1->"opening";case 2->"court";case 3->"walking";default->"landing";});
            for(int k=1;k<r.length;k++)result.append(',').append(r[k]);
            result.append('\n');
        }
        Files.writeString(DIR.resolve("ticks.csv"),result);
        info("recorded ticks="+rows);
    }
    private static int phase,ticks,ready,frames,submitted,stuck;
    private static long ticket;
    private static volatile long started,serverLast,longest;
    private static boolean ended,confirmed,reloaded,interrupted,resumed;
    private static MilitaryWire.Strength overview;
    private static int overviewTurn;
    private static final boolean INTERRUPT=Boolean.getBoolean("dk.interrupt");
    private static Vec3 last,progress;
    private static int stalled;
    private static double walked;
    private static int price,units,initial;
    private static long wallet;
    private static Item item;
    private static BlockPos aim;
    private static void require(boolean condition,String msg){if(!condition)throw new AssertionError(msg);}
    private static void info(String msg){System.out.println("DK151 "+msg);System.out.flush();}
    private static void shot(String name)throws Exception{
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())){img.writeToFile(DIR.resolve(name+".png"));}
    }
    private static void next(int n){phase=n;ticks=0;ready=frames+4;info("stage="+n);}
    private static void key(int code){
        var s=mc.screen;s.keyPressed(code,0,0);s.keyReleased(code,0,0);
    }
    private static void keys(boolean restore){
        if(!Boolean.getBoolean("dk.keys"))return;
        int found=0;
        for(var mapping:mc.options.keyMappings){
            int code=switch(mapping.getName()){
                case "key.dragonkingdoms.atlas"->org.lwjgl.glfw.GLFW.GLFW_KEY_F7;
                case "key.dragonkingdoms.inspect"->org.lwjgl.glfw.GLFW.GLFW_KEY_F8;
                case "key.dragonkingdoms.orders"->org.lwjgl.glfw.GLFW.GLFW_KEY_F9;
                default->0;
            };
            if(code==0)continue;
            var value=restore?mapping.getDefaultKey():com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(code);
            mapping.setKey(value);found++;
        }
        KeyMapping.resetMapping();
        if(!restore){
            require(found==3,"all three configurable keys");
            info("bindings "+Compass.key.getTranslatedKeyMessage().getString()+" "+
                Compass.inspect.getTranslatedKeyMessage().getString()+" "+FieldWheel.binding());
        }
    }
    private static void finish(boolean pass){
        ended=true;move(false,false);keys(true);
        if(mc.level!=null){mc.level.disconnect();mc.clearLevel();}
        if(MEASURE)try{writeSamples();}catch(Exception error){error.printStackTrace();pass=false;}
        info(pass?"PASS":"FAIL");mc.stop();
    }
    @SubscribeEvent public static void monitor(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        if(monitoring)try{observeWork(e);}catch(Exception failure){throw new IllegalStateException(failure);}
        if(MEASURE)try{sample(e);}catch(Exception failure){throw new IllegalStateException(failure);}
        if(started==0)return;
        long now=System.nanoTime();
        if(serverLast!=0)longest=Math.max(longest,now-serverLast);
        serverLast=now;
    }
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e){
        if(e.phase==TickEvent.Phase.END)frames++;
    }
    private static int count(Item i){return mc.player.getInventory().countItem(i);}
    private static int coins(){
        int sum=0,multiplier=1;
        for(String n:new String[]{"copper","silver","gold"}){
            var coin=BuiltInRegistries.ITEM.get(ResourceLocation.tryParse("dragonkingdoms:"+n+"_coin"));
            require(coin!=Items.AIR,"unregistered currency");sum+=count(coin)*multiplier;multiplier*=100;
        }
        return sum;
    }
    private static void checkGrant(){
        var c=Chronicle.current.founding;
        require(c!=null&&c.house==SEAT&&c.egg==2&&c.government==1&&c.population==1&&c.wealth==1&&c.style==0,"signed terms");
        require(count(Items.BREAD)==9&&count(Items.OAK_LOG)==8&&coins()==200&&count(Accession.egg(2))==1,"duplicated/missing grant");
        require(mc.player.isAlive()&&!mc.player.isInWall(),"landing");
        var place=Gazette.client.find(SEAT*3);
        require(place!=null&&place.d2(mc.player.getX(),mc.player.getZ())<310*310,"wrong seat");
        info("grant bread=9 logs=8 money=200 egg=1 at="+mc.player.blockPosition()+" reload="+reloaded);
    }
    private static void press(int x,int y){
        var paper=(PaperScreen)mc.screen;
        double u=paper.width/2.0+(x-270)*paper.scale,v=paper.height/2.0+(y-150)*paper.scale;
        require(paper.mouseClicked(u,v,0),"no button at "+x+" "+y);paper.mouseReleased(u,v,0);
    }
    private static Object field(Object o,String key)throws Exception{
        var f=o.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(o);
    }
    private static void placeEgg()throws Exception{
        var p=mc.player;
        if(ticks==10){
            int slot=p.getInventory().findSlotMatchingItem(new ItemStack(Accession.egg(2)));
            require(slot>=0&&slot<9,"first egg not on hotbar");
            p.getInventory().selected=slot;
            p.setXRot(80);
        }
        if(ticks==18){
            require(mc.hitResult instanceof BlockHitResult target&&target.getType()==HitResult.Type.BLOCK,"no ground");
            var action=mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,(BlockHitResult)mc.hitResult);
            require(action.consumesAction(),"could not put down test egg");
        }
        if(ticks==45){
            var server=mc.getSingleplayerServer();
            // The fixture is a fresh single-player game. Never place an
            // egg in the imported snapshot, even when the flag was mistyped.
            boolean learned=server.submit(()->{
                var host=server.getPlayerList().getPlayers().get(0);
                return host.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                    .getBoolean("DragonholdEggTipICE");
            }).get(10,java.util.concurrent.TimeUnit.SECONDS);
            require(learned&&count(Accession.egg(2))==0,"owner did not receive ice egg instructions");
            shot("ice-egg");info("ice egg placed, one owner instruction");finish(true);
        }
    }
    private static void inspect()throws Exception{
        if(mc.screen instanceof Regency desk&&ticks>16&&field(desk,"page") instanceof CivicWire.Page page){
            require(page.allowed()&&page.flow().verified(),"owner's balance unavailable");
            var flow=page.flow();
            if(phase==30){
                info("accounts turn="+flow.turn()+" cash="+flow.cash()+" budget="+flow.budget()+" "+flow.strength());
                overview=flow.strength();overviewTurn=flow.turn();
                require(overview.total()>0&&overview.strategic()==Chronicle.current.realms[0].men,"national strength");
                shot("court");key(53);next(31);return;
            }
            if(phase==31){press(241,59);next(32);return;}
            if(phase==32){
                require((Boolean)field(desk,"till"),"coffer did not open");
                shot("accounts");press(150,171);next(33);return;
            }
            if(phase==33){
                require(field(desk,"book")==CivicWire.Book.PAYMENTS,"missing settlement detail");
                shot("payments");key(54);next(34);return;
            }
        }
        if(phase==34&&ticks>18&&mc.screen instanceof WarRoom room&&field(room,"page") instanceof MilitaryWire.Page page){
            info("military turn="+page.turn()+" "+page.strength());shot("strength");
            require(page.turn()==overviewTurn&&page.strength().equals(overview),"civic and military totals disagree");
            require(COPY||page.groups().stream().mapToInt(MilitaryWire.Squad::available).sum()==page.strength().available(),
                "ready squads in fixture");
            if(HATCH&&!COPY){mc.setScreen(null);next(35);}
            else if(TOUR){mc.setScreen(new Regency(Gazette.client,Gazette.client.find(SEAT*3)));next(41);}
            else finish(true);
        }
    }
    private static int mandate,category=-1;
    private static boolean charter;
    private static void court()throws Exception{
        if(ticks<14)return;
        var m=Chronicle.current;
        if(phase==56){
            require(mc.screen==null&&ShopTrail.desk()!=null&&Compass.bearing()!=null,"category should navigate without trading");
            var current=ShopTrail.current();
            var entry=current==null?null:current.at(ShopTrail.desk());
            require(entry!=null&&entry.available(),"stocked seller no longer present");
            var stock=field(entry,"stock");
            require(((int)field(stock,"mask")&(1<<category))!=0,"category guide lacks a lot");
            info("verified category="+category+" "+stock+" keeper="+entry.name());
            shot("stock-guidance");Compass.clear();mc.setScreen(new Regency(Gazette.client,Gazette.client.find(SEAT*3)));next(43);return;
        }
        if(mc.screen instanceof Regency d&&field(d,"page") instanceof CivicWire.Page page){
            require(page.allowed(),"royal visit");
            int tab=(int)field(d,"tab");
            switch(phase){
                case 41->{
                    require(tab==0,"overview entry");
                    var report=field(page,"summary");var a=field(report,"accounts");
                    require((long)field(a,"purse")==coins(),"private currency");
                    info("overview purse="+coins()+" coffer="+page.flow().cash()+" budget="+page.flow().budget()+
                        " receipts="+((java.util.List<?>)field(report,"recent")).size());
                    shot("overview");press(414,144);next(42);
                }
                case 42->{
                    require(tab==10,"travel");shot("departure");
                    if(SEAT==5&&!COPY){
                        var offers=ShopTrail.current();
                        if(offers!=null)for(var e:offers.shops())if(e.available()){
                            int mask=(int)field(field(e,"stock"),"mask");
                            if(mask!=0){category=Integer.numberOfTrailingZeros(mask);break;}
                        }
                        if(category>=0){press(55+91*category,177);next(56);return;}
                    }
                    press(145,244);next(43);
                }
                case 43->{require(tab==0,"back");press(408,247);next(44);}
                case 44->{require(tab==9,"directory");shot("directory");press(90,249);next(45);}
                case 45->{
                    mandate=m.steward.revision;charter=m.charter;
                    press(415,112);next(46);
                }
                case 46->{
                    require(tab==8,"steward");shot("presets");press(161,104);next(47);
                }
                case 47->{
                    require(m.steward.revision==mandate&&m.charter==charter,"preset self-authorized");
                    press(206,193);next(48);
                }
                case 48->{
                    require((boolean)field(d,"advanced"),"detailed terms");shot("advanced");
                    press(75,246);next(49);
                }
                case 49->{
                    if(COPY){press(62,248);next(52);return;}
                    press(225,247);next(50);
                }
                case 50->{
                    if(m.steward.revision==mandate)return;
                    require(m.steward.mode==1&&m.steward.scope==1&&m.charter==charter,"away scope or charter changed");
                    shot("authorized");mandate=m.steward.revision;press(425,120);next(51);
                }
                case 51->{
                    require(m.steward.revision==mandate,"pause without confirmation");
                    shot("pause");press(407,120);next(55);
                }
                case 55->{
                    if(m.steward.revision==mandate)return;
                    require(m.steward.mode==0&&m.charter==charter,"independent stop");
                    info("away and stop verified without changing charter");press(62,248);next(52);
                }
                case 52->{require(tab==0,"return from steward");press(420,81);next(53);}
            }
        }else if(mc.screen instanceof Planner planner&&field(planner,"page") instanceof BuildingWire.Page page){
            if(phase==53){
                require(!page.draft().kind().town()&&page.action()==BuildingWire.Action.PREVIEW,"civil preview");
                shot("preview");key(71);next(54);
            }else if(phase==54){
                require(page.action()==BuildingWire.Action.FIND&&!page.signed(),"no automatic signature");
                info("court planner "+page.result()+" choices="+((java.util.List<?>)field(page,"choices")).size());
                shot("plots");finish(true);
            }
        }
    }
    private static void move(boolean walk,boolean jump){
        mc.options.keyUp.setDown(walk);mc.options.keyJump.setDown(jump);
    }
    private static void look(Vec3 target){
        var delta=target.subtract(mc.player.getEyePosition());
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        mc.player.setXRot(Mth.clamp((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())),-70,70));
    }
    private static int mark,actions;
    private static volatile boolean monitoring;
    private static volatile String workStage;
    private static void observeWork(TickEvent.ServerTickEvent event)throws Exception{
        var now=event.getServer().getTickCount();
        if(now%100!=0)return;
        var watch=member(Watch.class,null,"live");
        var world=event.getServer().overworld();
        var frontier=field(watch,"frontier");
        var jobs=(java.util.List<?>)field(field(field(frontier,"buildings"),"book"),"orders");
        if(jobs.isEmpty())return;
        var job=jobs.get(jobs.size()-1);
        var crew=(java.util.List<?>)field(job,"crew");
        workStage=field(job,"phase").toString();
        var worker=crew.isEmpty()?null:world.getEntity((java.util.UUID)crew.get(0));
        String message="task tick="+now+" "+workStage+"/"+field(job,"why")+" n="+field(job,"cursor")+
            " store="+BlockPos.of((long)field(job,"from"))+" hold="+BlockPos.of((long)field(job,"block"));
        if(worker instanceof Human h){
            var route=h.getNavigation().getPath();
            var day=field(h,"day");var human=field(h,"person");
            message+=" worker="+h.position()+" bodyTicks="+h.tickCount+" action="+field(day,"action")+" coarse="+field(day,"coarse")+
                " target="+(human==null?"none":BlockPos.of((long)field(human,"assigned")))+
                " path="+(route==null?"none":route.getTarget()+" end="+route.getEndNode()+" done="+h.getNavigation().isDone());
        }
        info(message);
    }
    private static BlockPos[] route;
    private static Works.Draft proposed;
    private static void approach()throws Exception{
        var player=mc.player;
        require(player!=null&&!player.getAbilities().flying&&player.isAlive()&&!player.isCreative()&&!player.isSpectator()&&
            !player.isPassenger()&&!COPY,"only a new survival test");
        if(phase==68){
            look(Vec3.atBottomCenterOf(proposed.anchor()).add(0,2,0));
            if(ticks>30){shot("lot-built");finish(true);}
            return;
        }
        if(phase==60){
            if(route==null)route=java.util.Arrays.stream(LAND.split(";")).map(s->{
                var v=s.split(",");return new BlockPos(Integer.parseInt(v[0]),Integer.parseInt(v[1]),Integer.parseInt(v[2]));
            }).toArray(BlockPos[]::new);
            if(last!=null)require(last.distanceTo(player.position())<2.5,"unexpected displacement to plot");
            last=player.position();
            if(ticks%80==1)info("survey on foot "+player.blockPosition()+" next "+route[mark]);
            var pin=Vec3.atBottomCenterOf(route[mark]);
            if(pin.subtract(last).horizontalDistance()<.32){
                if(++mark==route.length-1){
                    move(false,false);next(61);return;
                }
                pin=Vec3.atBottomCenterOf(route[mark]);
            }
            // Correct a lateral offset before crossing a narrow doorway.
            var delta=pin.subtract(last);
            if(Math.abs(delta.x)>4&&Math.abs(delta.z)<1)pin=new Vec3(last.x+Math.signum(delta.x)*3,last.y,pin.z);
            if(Math.abs(delta.z)>4&&Math.abs(delta.x)<1)pin=new Vec3(pin.x,last.y,last.z+Math.signum(delta.z)*3);
            if(progress==null||progress.subtract(last).horizontalDistance()>1.6){progress=last;stalled=0;}
            if(++stalled>140){shot("walk-obstruction");throw new AssertionError("no progress on test path "+last);}
            look(pin.add(0,1.4,0));
            move(true,player.horizontalCollision);
            return;
        }
        if(phase==61){
            look(Vec3.atBottomCenterOf(route[mark]).add(0,-.03,0));
            if(ticks>=18){
                shot("lot");mc.setScreen(new Regency(Gazette.client,Gazette.client.find(SEAT*3)));next(62);
            }
            return;
        }
        if(ticks<16)return;
        if(phase==62&&mc.screen instanceof Regency desk&&field(desk,"page") instanceof CivicWire.Page page){
            require(page.allowed(),"authority");actions++;press(420,85);next(63);return;
        }
        if(phase==67&&ticks%200==0)info("order screen="+mc.screen+" progress="+workStage);
        if(!(mc.screen instanceof Planner planner)||!(field(planner,"page") instanceof BuildingWire.Page page))return;
        if(phase==63||phase==64){
            info("lot "+page.result()+" "+page.draft()+" check="+page.problem()+" proof="+(page.proof()!=0));
            shot(phase==63?"lot-preview":"lot-options");
            if(phase==63&&page.result()!=Works.Reason.OK){actions++;key(71);next(64);return;}
            require(page.result()==Works.Reason.OK&&page.proof()!=0,"no ordinary lot for construction");
            proposed=page.draft();actions++;press(450,262);next(65);return;
        }
        if(phase==65&&!page.signed()&&(boolean)field(planner,"deciding")){
            shot("lot-choice");info("priority "+field(page,"impact"));actions++;press(265,169);next(66);return;
        }
        if(phase==65||phase==66){
            if((boolean)field(planner,"submitting"))return;
            info("field receipt "+page.result()+" signed="+page.signed()+" order="+page.order()+" in "+actions+" actions");
            shot("lot-signed");
            require(actions<=4&&page.signed()&&page.order()>0&&page.draft().equals(proposed),"signed once in up to four choices");
            monitoring=true;next(67);return;
        }
        if(phase==67&&(ticks%60==35||page.phase()==Works.Phase.OPEN)){
            info("order check "+page.order()+" "+page.phase()+" "+page.cursor()+"/"+page.total()+" "+page.hold());
            if(page.phase()==Works.Phase.OPEN){
                require(page.cursor()==page.total()&&page.total()>0,"all construction parts accepted");
                shot("lot-finished");mc.setScreen(null);next(68);
            }
        }
    }
    private static void beginTrade(){
        purchaseStart=System.nanoTime();
        require(Almanac.openNearby(null),"local map unavailable");next(4);
    }
    private static void walk()throws Exception{
        var p=mc.player;
        require(p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&!p.getAbilities().flying&&!p.isPassenger(),"survival only");
        if(last!=null){
            double shift=p.position().distanceTo(last);
            require(shift<2.5,"unexpected displacement "+shift);
            walked+=shift;
            stuck=shift<.012?stuck+1:0;
        }
        last=p.position();
        if(progress==null||progress.distanceTo(last)>1.25){progress=last;stalled=0;}
        if(++stalled>160)throw new IllegalStateException("no net walking progress at "+last+" toward "+aim);
        aim=Compass.bearing();
        if(ticks%50==0||ticks==1)info("step="+ticks+" at="+p.blockPosition()+" bearing="+aim+" travel="+(int)walked);
        require(aim!=null,"lost guidance");
        if(ticks==10||ticks==300||ticks==550)shot("walk-"+ticks);
        var local=ShopTrail.current();
        var sign=local==null||ShopTrail.desk()==null?null:local.at(ShopTrail.desk());
        Entity keeper=sign==null||sign.entity()<0?null:mc.level.getEntity(sign.entity());
        if(keeper!=null&&p.distanceToSqr(keeper)<8&&p.hasLineOfSight(keeper)){
            move(false,false);
            look(keeper.position().add(0,keeper.getBbHeight()*.64,0));
            if(mc.hitResult instanceof EntityHitResult hit&&hit.getEntity()==keeper){
                require(sign.available(),"unavailable");
                shot("proprietor");
                info("interact "+sign.name()+" walked="+walked+" distance="+p.distanceTo(keeper));
                section=0;
                mc.gameMode.interact(p,keeper,InteractionHand.MAIN_HAND);next(6);
            }
            return;
        }
        var dest=Vec3.atBottomCenterOf(aim).add(0,1.35,0);
        look(dest);
        if(mc.hitResult instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK){
            var state=mc.level.getBlockState(hit.getBlockPos());
            if(state.getBlock() instanceof DoorBlock&&!state.getValue(DoorBlock.OPEN))
                mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit);
        }
        move(true,p.horizontalCollision||aim.getY()>p.getY()+.56&&dest.subtract(p.position()).horizontalDistance()<2);
        if(stuck>80)throw new IllegalStateException("no walking progress toward "+aim);
    }
    private static TradeView report()throws Exception{
        return (TradeView)field(mc.screen,"report");
    }
    private static void chooseGoods(TradeView v){
        int index=0;
        for(var row:v.rows()){
            var line=Goods.get(v.origin(),row.id());
            if(line.kind()!=Goods.Kind.BUY)continue;
            var sku=BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(line.item()));
            if(sku!=Items.AIR&&row.reason()==TradeStatus.OK&&row.unit()>0&&row.unit()<=v.wallet()&&row.left()>0){
                item=sku;initial=count(item);wallet=v.wallet();price=row.unit();units=line.count();
                require(coins()==wallet,"wallet mismatch");
                for(int k=0;k<index;k++)key(264);
                info("select "+line.item()+" amount="+units+" wallet="+wallet+" price="+price);
                return;
            }
            index++;
        }
        throw new AssertionError("no affordable lot");
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||ended||frames<ready)return;
        try{
            require(mc.gameDirectory.toPath().toAbsolutePath().normalize().equals(DIR)&&
                DIR.getParent().getFileName().toString().equals("market-visits")&&Files.isRegularFile(DIR.resolve("sandbox")),"sandbox");
            if(++ticks>(phase==1||phase==3||phase==9?5600:phase==39?5800:phase==5?4600:phase==60?2400:phase==67?7200:520))throw new AssertionError("timeout "+phase+" "+mc.screen);
            if(mc.getOverlay()!=null)return;
            if(phase==0&&ticks>12&&mc.screen instanceof TitleScreen){
                keys(false);section=1;next(1);
                if(COPY)mc.createWorldOpenFlows().loadLevel(mc.screen,"Lab");
                else{
                    var opt=new LevelSettings("Lab",GameType.SURVIVAL,false,Difficulty.NORMAL,false,new GameRules(),WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("Lab",opt,new WorldOptions(Long.getLong("dk.seed"),true,false),
                        WorldPresets::createNormalWorldDimensions);
                }
                return;
            }
            if(phase==12&&ticks>24&&mc.screen instanceof TitleScreen){
                next(1);mc.createWorldOpenFlows().loadLevel(mc.screen,"Lab");return;
            }
            if(phase==35){placeEgg();return;}
            if(phase==39){
                if(ticks%200==0)info("wait ticks="+ticks+" loaded="+loadedChunks+" settled="+steadyTicks);
                if(ticks>=200&&steadyTicks>=200&&mc.screen==null&&mc.level!=null&&Gazette.client!=null){
                    info("settled in "+(System.nanoTime()-loadedStart)/1_000_000+" ms loaded="+loadedChunks+
                        " ticks="+steadyTicks);
                    mc.setScreen(new Regency(Gazette.client,Gazette.client.find(SEAT*3)));next(40);
                }
                return;
            }
            if(phase==40){
                if(ticks==30){shot("overview-before");section=2;}
                if(ticks>=(MEASURE?430:45)&&mc.screen instanceof Regency d&&field(d,"page") instanceof CivicWire.Page){
                    section=0;
                    if(SEAT!=5){if(TOUR)next(41);else finish(true);return;}
                    beginTrade();
                }
                return;
            }
            if(phase>=60){approach();return;}
            if(phase>=41){court();return;}
            if(phase>=30){inspect();return;}
            if(phase==2&&ticks>24&&mc.screen instanceof TitleScreen){
                reloaded=true;next(3);mc.createWorldOpenFlows().loadLevel(mc.screen,"Lab");return;
            }
            if(phase==8&&ticks>24&&mc.screen instanceof TitleScreen){
                next(9);mc.createWorldOpenFlows().loadLevel(mc.screen,"Lab");return;
            }
            if(mc.player==null||mc.level==null)return;
            if(mc.screen instanceof FoundingScreen s){
                require(!COPY&&!reloaded&&phase==1,"duplicate coronation");
                if(++submitted==185){
                    ticket=Accession.invitation.ticket();key(49+SEAT);key(262);
                }else if(submitted==203){
                    press(170,108);
                    key(73);key(262);
                }else if(submitted==219){
                    shot("terms");section=4;started=System.nanoTime();key(257);
                }else if(submitted>219){
                    if(INTERRUPT&&!interrupted&&Accession.invitation!=null&&Accession.invitation.locked()){
                        require(coins()==0&&count(Accession.egg(2))==0,"interrupt before any supplies");
                        info("leaving after signature, before landing");
                        interrupted=true;started=0;serverLast=0;longest=0;submitted=219;
                        mc.level.disconnect();mc.clearLevel();mc.setScreen(new TitleScreen());next(12);return;
                    }
                    if(interrupted&&started==0){
                        require(Accession.invitation!=null&&Accession.invitation.locked(),"unsigned replay after leaving");
                        var offer=Accession.invitation;
                        require(offer.signed().house==SEAT&&offer.signed().egg==2&&offer.signed().government==1,"reloaded terms");
                        ticket=offer.ticket();Accession.check(ticket);resumed=true;
                        started=System.nanoTime();
                    }
                    if(submitted==241)shot("arrival");
                    if(submitted==244)Accession.check(ticket);
                    require(!(Boolean)field(s,"retry"),"false retry during server work");
                    require(submitted<1019,"arrival did not finish");
                }
                return;
            }
            if(phase==1&&!COPY&&(started>0||interrupted)&&Accession.invitation==null&&mc.screen==null&&Chronicle.current!=null){
                require(!INTERRUPT||interrupted&&resumed,"no verified signed resume");
                info("arrival ms="+(System.nanoTime()-started)/1_000_000+" largest gap between server ticks ms="+longest/1_000_000);
                require(longest>0&&longest<2_000_000_000L,"blocking coronation");
                started=0;
                confirmed=true;section=0;next(10);return;
            }
            if(mc.screen==null&&Chronicle.current!=null&&Gazette.client!=null){
                if(phase==10&&ticks>100){
                    checkGrant();shot("palace");
                    Accession.choose(ticket,1,0,0,0,0,0);next(11);return;
                }
                if(phase==11&&ticks>60){
                    checkGrant();mc.level.disconnect();mc.clearLevel();mc.setScreen(new TitleScreen());next(2);return;
                }
                if((phase==1&&COPY||phase==3)&&ticks>110&&(SEAT!=5||ShopTrail.current()!=null)){
                    if(!COPY){require(confirmed,"missed arrival");checkGrant();}
                    else info("snapshot at "+mc.player.blockPosition()+" money="+coins());
                    info("view="+mc.options.renderDistance().get()+" simulation="+mc.options.simulationDistance().get());
                    require(mc.options.renderDistance().get()==Integer.getInteger("dk.radius"),"view distance");
                    require(mc.options.simulationDistance().get()==6,"simulation distance");
                    var list=mc.getSingleplayerServer().getPlayerList();
                    info("effective="+mc.options.getEffectiveRenderDistance()+" server view="+list.getViewDistance()+
                        " server simulation="+list.getSimulationDistance());
                    if(STEADY){loadedStart=System.nanoTime();next(39);return;}
                    if(!LAND.isEmpty()){next(60);return;}
                    if(MEASURE||SEAT!=5){
                        mc.setScreen(new Regency(Gazette.client,Gazette.client.find(SEAT*3)));next(40);return;
                    }
                    beginTrade();return;
                }
                if(phase==9&&ticks>130){
                    require(count(item)==initial+units&&coins()==wallet-price,"purchase not durable");
                    if(!COPY)require(count(Accession.egg(2))==1,"duplicate egg after purchase");
                    info("reopened purchase and purse match");
                    mc.setScreen(new Regency(Gazette.client,Gazette.client.find(SEAT*3)));next(30);return;
                }
            }
            if(phase==4&&ticks==13)key(67);
            if(phase==4&&ticks==27){
                if(!Boolean.getBoolean("dk.reference")){
                    var map=field(mc.screen,"streets");
                    var reports=(java.util.Map<?,?>)field(field(map,"exits"),"reports");int absent=0;
                    for(var entry:reports.entrySet()){
                        var pos=((StreetGuide.Stop)entry.getKey()).feet();
                        if(mc.level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null){
                            absent++;
                            require(field(entry.getValue(),"front").toString().equals("UNCONFIRMED"),"unloaded gate shown blocked");
                        }
                    }
                    info("gate reports="+reports.size()+" unloaded="+absent+" image="+reports.values());
                    if(Integer.getInteger("dk.radius")==6&&!COPY)require(absent>0,"expected distant gates");
                }
                shot("nearest");info("guide "+Compass.destination()+" desk="+ShopTrail.desk());
                mc.screen.onClose();next(5);return;
            }
            if(phase==5&&mc.screen==null){section=3;walk();return;}
            if(phase==6&&ticks>15&&mc.screen instanceof TradeScreen){
                var v=report();
                require(v.opening()&&v.site()==SEAT*3&&walked>2,"wrong keeper or no walking");
                shot("shop");chooseGoods(v);next(7);return;
            }
            if(phase==7&&ticks==12){key(257);key(257);}
            if(phase==7&&ticks>28&&mc.screen instanceof TradeScreen){
                var v=report();
                if(v.status()==TradeStatus.OK)return;
                require(v.status()==TradeStatus.BOUGHT&&v.wallet()==wallet-price&&coins()==wallet-price&&count(item)==initial+units,
                    "incorrect exchange "+v.status());
                info("first-purchase-ms="+(System.nanoTime()-purchaseStart)/1_000_000);
                info("paid "+price+" copper, balance="+coins()+" delivered="+units);shot("paid");
                key(84);next(20);return;
            }
            if(phase==20&&ticks>12&&mc.screen instanceof Conversation){key(51);next(21);return;}
            if(phase==21&&ticks>10&&mc.screen instanceof Conversation){key(50);next(22);return;}
            if(phase==22&&ticks>18&&mc.screen instanceof Conversation conversation){
                var page=(ParleyWire.Page)field(conversation,"page");
                require(page.reply()==ParleyWire.Reply.CHAT&&!page.story().isBlank(),"chat must use a resident's own story");
                require(!((String)field(conversation,"tradeReceipt")).isBlank(),"lost confirmed receipt on T");
                shot("chat");info("T -> chat with real speaker and current receipt");
                mc.screen.onClose();mc.level.disconnect();mc.clearLevel();mc.setScreen(new TitleScreen());next(8);
            }
        }catch(Throwable e){
            e.printStackTrace();try{shot("blocked");}catch(Throwable ignored){}finish(false);
        }
    }
}
