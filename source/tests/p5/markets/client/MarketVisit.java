package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.client.TradeScreen;

/** Only loaded from the private test JAR. No OS input, personal profile or player save. */
@Mod.EventBusSubscriber(modid=Kingdoms.ID,value=Dist.CLIENT)
public final class MarketVisit {
    private static final Minecraft MC=Minecraft.getInstance();
    private static final Path DIR=Path.of(System.getProperty("dk.sandbox"));
    private static int phase,ticks,frames,ready;
    private static volatile int trader;
    private static MarketGoods.Product order;
    private static long expected;
    private static volatile Site town;
    private static volatile BlockPos depot;
    private static int inserted;
    private static volatile int stackLimit,openingStock;
    private static boolean ended,checkedStarter;
    private static final boolean FOUND=Boolean.getBoolean("dk.founding"),ICE=Boolean.getBoolean("dk.ice");
    private static long ticket;
    private static int pageTick;
    private static boolean again;
    private static void checkCrown(ServerPlayer p){
        var w=Watch.running(p.serverLevel());
        ok(w!=null&&w.frontier!=null,"running court");
        var sim=w.frontier.sim;
        var crown=sim.founding;
        ok(crown!=null&&crown.house==3&&crown.government==1&&crown.wealth==2&&crown.population==2,"selected terms");
        var palace=w.chart.sites.stream().filter(s->s.key()==9).findFirst().orElseThrow();
        ok(palace.style()==(ICE?1:0)&&crown.style==palace.style(),"personal palette persists");
        ok(palace.d2(p.getX(),p.getZ())<310*310&&p.isAlive()&&!p.isInWall(),"safe landing");
        ok(w.court.map.sites.get(9).house()==0&&w.court.map.sites.get(10).house()==0&&w.court.map.sites.get(0).house()==3,"origin and holder");
        ok(sim.realms[0].government==Expanse.Government.MERCHANT_REPUBLIC&&w.frontier.allowed(p),"ruling office");
        ok(p.getInventory().countItem(Items.BREAD)==12&&p.getInventory().countItem(Items.OAK_LOG)==12,"unique supplies");
        ok(crown.egg==(ICE?2:0)&&(!ICE||p.getInventory().countItem(Accession.egg(2))==1),"only one seed egg");
        if(again)ok(!sim.army.roll.isEmpty(),"royal guard command roster");
        info("founding house=3 at="+p.blockPosition()+" registered="+sim.army.roll.size()+" egg="+crown.egg+
             " site="+palace+" treasury="+sim.realms[0].treasury+" replay/reload="+again);
    }
    private static final boolean CONTROL=Boolean.getBoolean("dk.dominion");
    private static volatile int attempt,camp;
    private static volatile boolean finished;
    private static final int[][] LOCATIONS={{412,0},{-409,0},{0,418},{0,-408},{420,243},{-427,-259},{-333,419},{428,-403}};
    private static void approachCamp(ServerPlayer p){
        var f=Watch.border(p.serverLevel());
        var seat=f.watch.chart.sites.stream().filter(site->site.key()==f.sim.capital(0)).findFirst().orElseThrow();
        ok(f.sim.founding!=null&&f.sim.founding.house==0&&f.sim.founding.government==3,"wilderness pioneer");
        int x=seat.x()+LOCATIONS[attempt][0],z=seat.z()+LOCATIONS[attempt][1];
        go(p,new BlockPos(x,119,z),180,70,true);
        info("scouting "+x+" "+z);
    }
    private static void commission(ServerPlayer p){
        var f=Watch.border(p.serverLevel());var m=f.sim;
        int x=p.getBlockX(),z=p.getBlockZ();
        var proposal=new Works.Draft(Works.Kind.FORT,x,80,z,0,1,48,0);
        var desk=f.buildings.desk;
        var finder=desk.handle(p,new BuildingWire.Query(110+attempt,0,BuildingWire.Action.FIND,0,0,0,proposal));
        var pick=finder!=null&&finder.result()==Works.Reason.OK?finder.draft():null;
        if(pick==null){
            info("plot unavailable "+(finder==null?"absent":finder.result())+" area="+f.buildings.plots.campGround(x,z)+" protected="+f.ledger.reserved(LandGrid.tile(x,z)));
            ok(++attempt<LOCATIONS.length,"no camps offered");approachCamp(p);return;
        }
        ok(f.dominion.covers(0,pick.x()-32,pick.z()-32,pick.x()+31,pick.z()+31),"core grant");
        var prep=new BuildingWire.Query(230,0,BuildingWire.Action.PREVIEW,0,0,0,pick);
        var preview=desk.handle(p,prep);
        ok(preview!=null&&preview.result()==Works.Reason.OK,"camp preview "+(preview==null?"absent":preview.result()));
        int before=m.towns.size();
        var ask=new BuildingWire.Query(231,0,BuildingWire.Action.SIGN,0,0,0,pick);
        var terms=desk.handle(p,ask);
        ok(terms!=null&&terms.proof()!=0,"camp quote");
        var order=ask.signed(terms.proof());
        var signed=desk.handle(p,order);
        ok(signed!=null&&signed.signed(),"camp signed "+(signed==null?"absent":signed.result()));
        ok(desk.handle(p,order).equals(signed)&&m.towns.size()==before+1,"camp signing replay");
        var out=m.towns.get(before);
        ok(out.builder==0&&out.pinned&&out.x==pick.x()&&out.z==pick.z(),"exact pin");
        camp=out.id;
        go(p,new BlockPos(pick.x(),pick.y()+29,pick.z()+9),180,68,true);
        info("camp sealed "+pick+" turn="+m.turn);
    }
    private static void inspectCamp(ServerPlayer p){
        var f=Watch.border(p.serverLevel());var m=f.sim;
        var t=m.town(camp);
        if(t.stage<1)m.remainder=Expanse.PERIOD-1; // compress travel time only
        if(t.frozen||t.made>=1||t.hold!=0)info("camp "+t.stage+"/"+t.made+" hold="+t.hold+" reason="+t.reason);
        ok(!t.frozen,"camp materialization "+t.reason);
        if(t.made>=1){
            ok(f.dominion.covers(0,t.x-96,t.z-96,t.x+95,t.z+95),"completed area");
            ok(Dominion.areas(m,f.watch.chart.sites).stream().anyMatch(a->a.site()==Justice.FRONTIER+t.id&&a.owner()==0),"visible post");
            finished=true;
        }
    }
    private static boolean inspectLand()throws Exception{
        if(!CONTROL)return false;
        if(phase==1&&ticks>180&&MC.screen==null&&Gazette.client!=null&&Chronicle.current!=null){
            MC.setScreen(new realm.kingdoms.client.FrontierBook());next(71);
        }else if(phase==71&&ticks>20){
            shot("11-claims");key(78);next(72);
        }else if(phase==72&&ticks>12){
            shot("11-claims-hidden");MC.setScreen(new realm.kingdoms.client.Almanac(Gazette.client));next(73);
        }else if(phase==73&&ticks>20){
            shot("12-atlas");MC.setScreen(null);server(MarketVisit::approachCamp);next(74);
        }else if(phase==74&&ticks>200&&MC.screen==null){
            server(MarketVisit::commission);next(75);
        }else if(phase==75&&ticks>8){
            if(camp==0)next(74);
            else{KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(74));next(76);}
        }else if(phase==76&&ticks>10&&MC.screen instanceof realm.kingdoms.client.Regency){
            key(51);next(77);
        }else if(phase==77&&ticks>16&&MC.screen instanceof realm.kingdoms.client.Planner){
            key(70);next(78);
        }else if(phase==78&&ticks>20){
            shot("13-plot");MC.screen.onClose();MC.setScreen(null);next(79);
        }else if(phase==79&&finished){
            MC.options.hideGui=true;next(80);
        }else if(phase==79&&ticks%40==0){
            server(MarketVisit::inspectCamp);
        }else if(phase==80&&ticks>65){
            shot("14-new-camp");finish(true);
        }
        return true;
    }
    private static boolean coronation()throws Exception{
        if(MC.screen instanceof realm.kingdoms.client.FoundingScreen){
            ok(!again&&System.getProperty("dk.starter")==null,"a returning player must never be reprompted");
            if(++pageTick==12){
                for(int i=0;i<4;i++){
                    var key="dragonkingdoms.rule."+i;
                    ok(net.minecraft.client.resources.language.I18n.exists(key)&&!net.minecraft.client.resources.language.I18n.get(key).contains("dragonkingdoms."),"government translation "+i);
                }
                ticket=Accession.invitation.ticket();ok(ticket!=0&&Accession.invitation.ice()==ICE,"egg selector visibility");
                shot("00-a-crowns");
                server(p->{ok(Watch.running(p.serverLevel())==null,"no royal tick before signature");
                    float before=p.getHealth();p.hurt(p.damageSources().magic(),3f);
                    ok(p.getHealth()==before,"protected");});
                key(FOUND?52:49);key(262);
            }else if(pageTick==28){
                if(FOUND){key(50);if(ICE)key(73);}else if(CONTROL)key(52);
            }else if(pageTick==35&&FOUND&&ICE){
                var c=MC.screen;double x=c.width/2.0+240,y=c.height/2.0-58;
                c.mouseClicked(x,y,0);c.mouseReleased(x,y,0);
            }else if(pageTick==42){shot("00-b-terms");key(262);}
            else if(pageTick==60){shot("00-c-confirm");key(257);}
            else if(pageTick>1200)throw new AssertionError("stalled at confirmation "+Accession.problem());
            return true;
        }
        if(!FOUND)return false;
        if(phase==1&&MC.screen==null&&Gazette.client!=null&&ticks>100){
            ok(pageTick>=60,"new world was not offered a charter");
            server(MarketVisit::checkCrown);
            Accession.choose(ticket,1,0,3,0,2,2);
            next(61);
        }else if(phase==61&&ticks>240&&MC.screen==null){
            shot("00-d-capital");server(MarketVisit::checkCrown);next(62);
        }else if(phase==62&&ticks>10){
            MC.level.disconnect();MC.clearLevel();again=true;
            MC.setScreen(new TitleScreen());next(63);
        }else if(phase==63&&MC.screen instanceof TitleScreen&&ticks>30){
            next(64);MC.createWorldOpenFlows().loadLevel(MC.screen,"Markets");
        }else if(phase==64&&MC.screen==null&&MC.level!=null&&MC.player!=null&&Gazette.client!=null&&ticks>120){
            server(MarketVisit::checkCrown);next(65);
        }else if(phase==65&&ticks>10)finish(true);
        return true;
    }
    private static CompletableFuture<Void> task;
    private static final long[] samples=new long[400];
    private static long started,first;
    private static volatile int count=-1;
    private static void info(String s){System.out.println("DK140 "+s);System.out.flush();}
    private static void ok(boolean b,String message){if(!b)throw new AssertionError(message);}
    private static void next(int n){phase=n;ticks=0;ready=frames+4;info("stage "+n);}
    private static void shot(String label)throws Exception{
        try(var img=Screenshot.takeScreenshot(MC.getMainRenderTarget())){img.writeToFile(DIR.resolve(label+".png"));}
    }
    private static void server(java.util.function.Consumer<ServerPlayer> action){
        var s=MC.getSingleplayerServer();
        task=s.submit(()->{action.accept(s.getPlayerList().getPlayers().get(0));return null;});
    }
    private static void finish(boolean success){
        ended=true;
        if(MC.level!=null){MC.level.disconnect();MC.clearLevel();}
        info(success?"PASS":"FAIL");MC.stop();
    }
    private static void key(int code){
        var s=MC.screen;s.keyPressed(code,0,0);s.keyReleased(code,0,0);
    }
    private static void go(ServerPlayer p,BlockPos spot,float yaw,float pitch,boolean fly){
        var a=p.getAbilities();a.mayfly=true;a.flying=fly;p.onUpdateAbilities();
        p.fallDistance=0;
        p.teleportTo(p.serverLevel(),spot.getX()+.5,spot.getY()+.02,spot.getZ()+.5,yaw,pitch);
    }
    // Visit the actual, rotated settlements on a freshly surveyed continent.
    // Collect every result before failing so one bad approach does not hide another.
    private static final boolean TOUR=Boolean.getBoolean("dk.tour");
    private static volatile List<Site> route;
    private static int stop;
    private static final List<Integer> incomplete=new ArrayList<>();
    private static void approach(ServerPlayer p){
        var w=Watch.running(p.serverLevel());
        if(route==null){
            route=w.chart.sites.stream().filter(MarketLife::borough).sorted(Comparator.comparingInt(Site::key)).toList();
            ok(route.size()==14&&route.stream().map(Site::key).distinct().count()==14,"seven villages and seven keeps");
        }
        town=route.get(stop);
        p.serverLevel().setDayTime(3400);
        info("arriving "+town);
        go(p,town.at(0,24,16),180+90*town.turn(),41,true);
    }
    private static void survey(ServerPlayer p){
        var w=Watch.running(p.serverLevel());
        var status=w.landmarks.inspect(town);
        var plan=CityPlan.of(town);
        var open=new HashSet<UUID>();
        int desks=0;
        for(var point:plan.shops)if(MarketLife.outdoor(point)){
            var shop=Counters.findResident(w,point.block(town));
            if(shop==null)continue;
            desks++;
            if(shop.merchant() instanceof Human h&&h.isAlive()&&!h.guard())open.add(h.getUUID());
        }
        long population=w.book.people.at(town.key()).stream().filter(x->x.present).count();
        int expected=town.type()==Site.VILLAGE?4:3;
        info("survey "+town.key()+" "+town.label()+" turn="+town.turn()+" "+status+
             " population="+population+" desks="+desks+" staffed="+open.size());
        if(!status.valid()||status.partial()||status.houses()!=plan.homes.size()||status.posts()!=plan.posts.size()||
            desks!=expected||open.size()<2||population>w.markets.cap(town.key()))incomplete.add(town.key());
    }
    private static String district(){
        return "h"+town.house()+(town.type()==Site.VILLAGE?"-village":"-keep");
    }
    private static void find(ServerPlayer p){
        var w=Watch.running(p.serverLevel());var s=town;
        ok(w!=null&&w.court!=null&&w.frontier!=null&&w.chart.continent,"active new continent");
        var plan=CityPlan.of(s);
        int staff=0;
        Human seller=null;BlockPos front=null;
        for(var mark:plan.shops){
            var desk=mark.block(s);var feet=mark.feet(s);
            var counter=Counters.findResident(w,desk);
            if(counter==null||!(counter.merchant() instanceof Human h))continue;
            staff++;
            if(mark.id().equals("stall_supper")){seller=h;front=desk.offset(desk.subtract(feet));}
        }
        var status=w.landmarks.inspect(s);
        info("real district="+s.label()+" homes="+status.houses()+" live residents="+w.book.people.at(s.key()).stream().filter(person->person.present).count()+
            " stalls="+staff+" guards="+w.active.size()+" paths="+w.streets.paths);
        ok(status.valid()&&staff>=3&&seller!=null,"staffed food counter");
        trader=seller.getId();
        double dx=seller.getX()-front.getX()-.5,dz=seller.getZ()-front.getZ()-.5;
        go(p,front,(float)Math.toDegrees(Math.atan2(-dx,dz)),3,false);
        p.getInventory().setItem(10,new ItemStack(Mint.coin(Wallet.SILVER),5));
        info("counter seller="+seller.getUUID()+" at "+seller.position()+" customer="+p.position());
    }
    // Real client/server chest synchronisation. Four full bowl stacks are a
    // separate test input, never a change to the shop or the purchased lot.
    private static void approachDepot(ServerPlayer p){
        var w=p.serverLevel();var f=Watch.border(w);
        var store=f.sim.realms[town.house()].warehouse;
        for(var bay:store.bays)if(bay.site==town.key()&&!bay.broken){
            var at=BlockPos.of(bay.at);var a=Granary.at(f,at);
            if(a==null||!a.open())continue;
            for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL){
                var pos=at.relative(side);
                if(!Streets.floor(w,pos)||!Granary.visible(w,p,new net.minecraft.world.phys.Vec3(
                    pos.getX()+.5,pos.getY()+1.64,pos.getZ()+.5),at))continue;
                int kind=Granary.kind(new ItemStack(bowl()));
                stackLimit=new ItemStack(bowl()).getMaxStackSize();
                openingStock=a.onHand(kind,p.getUUID());
                if(a.room(kind)<4*stackLimit)continue;
                info("bowl stack limit="+stackLimit+" prior stock="+openingStock);
                go(p,pos,side.getOpposite().toYRot(),35,false);
                for(int i=14;i<18;i++){
                    ok(p.getInventory().getItem(i).isEmpty(),"empty test slot");
                    p.getInventory().setItem(i,new ItemStack(bowl(),stackLimit));
                }
                depot=at;return;
            }
        }
        throw new AssertionError("no reachable signed public depot");
    }
    private static net.minecraft.world.item.Item bowl(){
        return Delight.item(order)==Items.BEETROOT_SOUP?Items.RABBIT_STEW:Items.BEETROOT_SOUP;
    }
    private static void countPending(ServerPlayer p,int n){
        var a=Granary.at(Watch.border(p.serverLevel()),depot);
        int kind=Granary.kind(new ItemStack(bowl()));
        ok(a!=null&&a.store().waiting(a.bay(),kind,p.getUUID())==n*stackLimit&&
            a.onHand(kind,p.getUUID())==openingStock+n*stackLimit&&p.getInventory().countItem(bowl())==(4-n)*stackLimit&&
            p.getInventory().countItem(Delight.item(order))==order.lot()&&new Tray(p).total()==expected,"pending "+n);
        info("public chest pending="+(n*stackLimit)+" inventory="+((4-n)*stackLimit)+" paid goods and wallet unchanged");
    }
    @SubscribeEvent public static void rendered(TickEvent.RenderTickEvent e){
        if(e.phase==TickEvent.Phase.END)frames++;
    }
    @SubscribeEvent public static void serverTime(TickEvent.ServerTickEvent e){
        if(count<0||count>=samples.length)return;
        if(e.phase==TickEvent.Phase.START){started=System.nanoTime();if(count==0)first=started;return;}
        if(started==0)return;
        samples[count++]=System.nanoTime()-started;
        if(count==samples.length){
            long span=started-first;Arrays.sort(samples);
            info(String.format(Locale.ROOT,"sample ticks=%d TPS=%.2f p50=%.3fms p95=%.3fms max=%.3fms",
                count,(count-1)*1e9/span,samples[200]/1e6,samples[380]/1e6,samples[399]/1e6));
        }
        started=0;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||ended)return;
        try{
            ok(MC.gameDirectory.toPath().toAbsolutePath().normalize().equals(DIR)&&
                DIR.getParent().getFileName().toString().equals("market-visits")&&
                Files.isRegularFile(DIR.resolve("sandbox")),"private test fixture only");
            if(frames<ready)return;
            ++ticks;
            if(ticks%360==0)info("waiting stage="+phase+" ticks="+ticks+" screen="+MC.screen+" overlay="+MC.getOverlay());
            if(ticks>(phase==1||phase==64||phase==79?5800:phase==2?2100:phase==5||phase==10?160:950)){
                shot("blocked");throw new IllegalStateException("timeout "+phase+" "+MC.screen);
            }
            if(MC.getOverlay()!=null)return;
            if(task!=null){if(!task.isDone())return;task.join();task=null;}
            if(phase==0&&MC.screen instanceof TitleScreen&&ticks>14){
                ok(Delight.loaded()==Boolean.getBoolean("dk.delight"),"optional environment");
                String starter=System.getProperty("dk.starter");
                if(starter!=null){
                    ok(Files.isRegularFile(DIR.resolve("saves").resolve(starter).resolve("level.dat")),"pack starter");
                    info("opening "+starter);
                    next(1);
                    MC.createWorldOpenFlows().loadLevel(MC.screen,starter);
                    return;
                }
                var rules=new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false,null);
                rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false,null);
                var settings=new LevelSettings("Markets",GameType.SURVIVAL,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT);
                next(1);
                MC.createWorldOpenFlows().createFreshLevel("Markets",settings,new WorldOptions(Crown.NORTHWIND,true,false),
                    WorldPresets::createNormalWorldDimensions);
                return;
            }
            if(phase==63||phase==64){coronation();return;}
            if(MC.player==null||MC.level==null)return;
            if(coronation()||inspectLand())return;
            if(!checkedStarter&&System.getProperty("dk.starter")!=null&&phase==1&&ticks>80&&MC.screen==null&&Gazette.client!=null){
                shot("00-castle");
                server(p->{
                    var w=Watch.running(p.serverLevel());
                    ok(w.chart.sites.stream().filter(MarketLife::borough).count()==14,"starter markets");
                    p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,null);
                    info("starter has 14 new markets, spawn "+p.position());
                });
                checkedStarter=true;
                return;
            }
            if(TOUR){
                if(phase==1&&ticks>80&&MC.screen==null&&Gazette.client!=null){
                    MC.options.hideGui=true;server(MarketVisit::approach);next(30);
                }else if(phase==30&&ticks>325&&MC.screen==null){
                    server(p->go(p,town.at(-20,37,44),204+90*town.turn(),37,true));next(31);
                }else if(phase==31&&ticks>65){
                    shot(district()+"-town");
                    server(p->go(p,town.at(8,7,12),145+90*town.turn(),19,true));next(32);
                }else if(phase==32&&ticks>115){
                    shot(district()+"-square");server(MarketVisit::survey);next(33);
                }else if(phase==33&&ticks>5){
                    if(++stop<route.size()){server(MarketVisit::approach);next(30);}
                    else{ok(incomplete.isEmpty(),"incomplete districts "+incomplete);finish(true);}
                }
                return;
            }
            if(phase==1&&ticks>80&&MC.screen==null&&Gazette.client!=null){
                MC.options.hideGui=true;
                server(p->{
                    var watch=Watch.running(p.serverLevel());
                    town=watch.chart.sites.stream().filter(s->s.house()==3&&s.type()==1).findFirst().orElseThrow();
                    ok(town.variant()==2&&town.districts(),"new village variant B");
                    p.serverLevel().setDayTime(3400);
                    info("new world "+town+" FD="+Delight.loaded());
                    go(p,town.at(0,34,36),180+90*town.turn(),38,true);
                });next(2);
            }else if(phase==2&&MC.screen==null&&ticks>350){
                server(p->go(p,town.at(-23,43,49),205+90*town.turn(),37,true));next(20);
            }else if(phase==20&&ticks>50){
                shot("01-town");
                server(p->go(p,town.at(-10,9,14),215+90*town.turn(),23,true));next(3);
            }else if(phase==3&&ticks>100){
                shot("02-square");count=0;next(4);
            }else if(phase==4&&count>=samples.length){
                MC.options.hideGui=false;server(MarketVisit::find);next(5);
            }else if(phase==5&&ticks>40&&MC.screen==null){
                var h=MC.level.getEntity(trader);
                if(h==null||MC.player.distanceToSqr(h)>36)return;
                if(ticks==41)info("aim distance="+MC.player.distanceTo(h)+" target="+MC.hitResult);
                if(!(MC.hitResult instanceof EntityHitResult hit)||hit.getEntity()!=h)return;
                shot("03-stall");MC.gameMode.interact(MC.player,h,InteractionHand.MAIN_HAND);next(6);
            }else if(phase==6&&ticks>10&&MC.screen instanceof TradeScreen){
                var field=TradeScreen.class.getDeclaredField("report");field.setAccessible(true);
                var view=(TradeView)field.get(MC.screen);
                long optional=view.rows().stream().filter(r->r.id().startsWith("ask_fd_")).count();
                var stocked=view.rows().stream().filter(r->r.id().startsWith("ask_fd_")&&r.left()>0).count();
                long available=view.rows().stream().filter(r->r.id().startsWith("ask_")&&r.left()>0).count();
                info("trade rows="+view.rows().size()+" FD="+optional+" stocked FD="+stocked+" stocked total="+available+" industry="+view.industry());
                ok(available>=5&&(!Delight.loaded()||stocked>0),"usable first-day stock");
                ok(view.industry()==MarketGoods.Industry.AGRICULTURE&&optional==(Delight.loaded()?16:0),"food catalogue");
                shot("04-trade");
                int index=0;
                for(var row:view.rows()){
                    var line=Goods.get(view.origin(),row.id());
                    if(line.kind()!=Goods.Kind.BUY)continue;
                    var product=MarketGoods.product(line);
                    if(product!=null&&row.reason()==TradeStatus.OK&&(Delight.loaded()?product.role().equals("meal"):
                        product.group()==MarketGoods.Group.FOOD)){
                        order=product;expected=view.wallet()-row.unit();break;
                    }
                    index++;
                }
                ok(order!=null,"a prepared food must be in stock");
                for(int k=0;k<index;k++)key(264);
                next(21);
            }else if(phase==21&&ticks>12&&MC.screen instanceof TradeScreen){
                shot("04b-cuisine");key(257);key(257);next(22);
            }else if(phase==22&&ticks>16&&MC.screen instanceof TradeScreen){
                var field=TradeScreen.class.getDeclaredField("report");field.setAccessible(true);
                var view=(TradeView)field.get(MC.screen);
                if(view.status()==TradeStatus.OK)return;
                ok(view.status()==TradeStatus.BOUGHT&&view.wallet()==expected,"food receipt "+view.status());
                info("purchase "+order.item()+" amount="+order.lot()+" cash after="+expected);
                server(p->ok(p.getInventory().countItem(Delight.item(order))==order.lot()&&
                    new Tray(p).total()==expected,"server-side player inventory and money"));
                shot("04c-paid");key(84);next(7);
            }else if(phase==7&&ticks>10&&talk()){
                shot("05-conversation");key(51);next(8);
            }else if(phase==8&&ticks>9&&talk()){
                key(50);next(9);
            }else if(phase==9&&ticks>24&&talk()){
                shot("06-greeting");
                server(p->{
                    var h=(Human)p.serverLevel().getEntity(trader);
                    ok(h!=null&&h.person.memory.find(p.getUUID())!=null,"server greeting remembered");
                    info("greeting at "+h.person.id+" remembered");
                });
                MC.screen.onClose();next(10);
            }else if(phase==10&&ticks>14&&MC.screen==null){
                if(!(MC.hitResult instanceof EntityHitResult hit)||hit.getEntity().getId()!=trader)return;
                KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(75));next(11);
            }else if(phase==11&&ticks>15&&talk()){
                shot("07-inspect");info("direct K conversation passed");MC.screen.onClose();next(12);
            }else if(phase==12&&ticks>10){
                MC.options.hideGui=true;
                server(p->{p.serverLevel().setDayTime(5900);go(p,town.at(9,6,11),141+90*town.turn(),19,true);});next(13);
            }else if(phase==13&&ticks>290){
                shot("08-noon");
                server(p->{
                    var watch=Watch.running(p.serverLevel());
                    var people=watch.book.people.at(town.key());
                    long near=people.stream().filter(x->p.serverLevel().getEntity(x.id) instanceof Human h&&
                        town.at(0,1,0).distToCenterSqr(h.position())<13*13).count();
                    info("noon at market="+near+"/"+people.stream().filter(x->x.present).count());ok(near>=7,"active square");
                });next(14);
            }else if(phase==14&&ticks>15){
                MC.options.hideGui=false;server(MarketVisit::approachDepot);next(15);
            }else if(phase==15&&ticks>18){
                server(p->ok(Granary.open(p.serverLevel(),p,depot),"real public menu"));next(16);
            }else if(phase==16&&ticks>12&&MC.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen){
                var chest=MC.player.containerMenu;
                ok(chest.slots.size()==90,"public menu rows");
                if(inserted>0)ok(chest.getSlot(58+inserted).getItem().isEmpty(),"source slot acknowledged");
                if(inserted<4){
                    int n=59+inserted;
                    ok(chest.getSlot(n).getItem().is(bowl()),"known source bowl");
                    MC.gameMode.handleInventoryMouseClick(chest.containerId,n,0,ClickType.QUICK_MOVE,MC.player);
                    inserted++;next(16);
                }else{
                    int seen=0;
                    for(int i=0;i<54;i++)if(chest.getSlot(i).getItem().is(bowl())){
                        ok(chest.getSlot(i).getItem().getCount()==stackLimit,"legal bowl stack");
                        seen++;
                    }
                    ok(seen==3&&MC.player.getInventory().countItem(bowl())==0,"three-slot view of four stacks");
                    var tab=chest.getSlot(44).getItem().getTagElement("display");
                    int total=openingStock+4*stackLimit;
                    info("depot title="+MC.screen.getTitle().getString()+" expected="+total+" tab="+tab);
                    ok(tab!=null&&tab.getList("Lore",8).toString().contains("× "+total),"real stock confirmed by the tab tooltip");
                    var translated=net.minecraft.client.resources.language.I18n.get("dragonkingdoms.atlas.place."+town.key());
                    ok(MC.screen.getTitle().getString().contains(translated),"localized depot title");
                    shot("09-public-depot");server(p->countPending(p,4));next(17);
                }
            }else if(phase==17&&ticks>10){
                var chest=MC.player.containerMenu;
                int first=-1;
                for(int i=0;i<54&&first<0;i++)if(chest.getSlot(i).getItem().is(bowl()))first=i;
                ok(first>=0,"public bowl slot");
                MC.gameMode.handleInventoryMouseClick(chest.containerId,first,0,ClickType.QUICK_MOVE,MC.player);
                next(18);
            }else if(phase==18&&ticks>14){
                ok(MC.player.getInventory().countItem(bowl())==stackLimit,"one complete stack returned");
                server(p->countPending(p,3));shot("10-private-return");
                MC.screen.onClose();next(19);
            }else if(phase==19&&ticks>12)finish(true);
        }catch(Throwable error){
            error.printStackTrace();
            info("error "+phase+" "+error);
            try{shot("failure");}catch(Exception ignored){}
            finish(false);
        }
    }
    static boolean talk(){return MC.screen!=null&&MC.screen.getClass().getSimpleName().equals("Conversation");}
}
