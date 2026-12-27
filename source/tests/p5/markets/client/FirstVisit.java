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
    private static int phase,ticks,ready,frames,submitted,stuck;
    private static long ticket;
    private static volatile long started,serverLast,longest;
    private static boolean ended,confirmed,reloaded,interrupted,resumed;
    private static MilitaryWire.Strength overview;
    private static int overviewTurn;
    private static final boolean INTERRUPT=Boolean.getBoolean("dk.interrupt");
    private static Vec3 last;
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
    private static void finish(boolean pass){
        ended=true;move(false,false);
        if(mc.level!=null){mc.level.disconnect();mc.clearLevel();}
        info(pass?"PASS":"FAIL");mc.stop();
    }
    @SubscribeEvent public static void monitor(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||started==0)return;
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
        require(c!=null&&c.house==5&&c.egg==2&&c.government==1&&c.population==1&&c.wealth==1&&c.style==0,"signed terms");
        require(count(Items.BREAD)==9&&count(Items.OAK_LOG)==8&&coins()==200&&count(Accession.egg(2))==1,"duplicated/missing grant");
        require(mc.player.isAlive()&&!mc.player.isInWall(),"landing");
        var place=Gazette.client.find(15);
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
            if(HATCH&&!COPY){mc.setScreen(null);next(35);}else finish(true);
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
            if(++ticks>(phase==1||phase==3||phase==9?5600:phase==5?4600:520))throw new AssertionError("timeout "+phase+" "+mc.screen);
            if(mc.getOverlay()!=null)return;
            if(phase==0&&ticks>12&&mc.screen instanceof TitleScreen){
                next(1);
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
                    ticket=Accession.invitation.ticket();key(54);key(262);
                }else if(submitted==203){
                    press(170,108);
                    key(73);key(262);
                }else if(submitted==219){
                    shot("terms");started=System.nanoTime();key(257);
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
                        require(offer.signed().house==5&&offer.signed().egg==2&&offer.signed().government==1,"reloaded terms");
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
                confirmed=true;next(10);return;
            }
            if(mc.screen==null&&Chronicle.current!=null&&Gazette.client!=null){
                if(phase==10&&ticks>100){
                    checkGrant();shot("palace");
                    Accession.choose(ticket,1,0,0,0,0,0);next(11);return;
                }
                if(phase==11&&ticks>60){
                    checkGrant();mc.level.disconnect();mc.clearLevel();mc.setScreen(new TitleScreen());next(2);return;
                }
                if((phase==1&&COPY||phase==3)&&ticks>110&&ShopTrail.current()!=null){
                    if(!COPY){require(confirmed,"missed arrival");checkGrant();}
                    else info("snapshot at "+mc.player.blockPosition()+" money="+coins());
                    info("view="+mc.options.renderDistance().get()+" simulation="+mc.options.simulationDistance().get());
                    require(mc.options.renderDistance().get()==Integer.getInteger("dk.radius"),"view distance");
                    require(Almanac.openNearby(null),"local map unavailable");next(4);return;
                }
                if(phase==9&&ticks>130){
                    require(count(item)==initial+units&&coins()==wallet-price,"purchase not durable");
                    if(!COPY)require(count(Accession.egg(2))==1,"duplicate egg after purchase");
                    info("reopened purchase and purse match");
                    mc.setScreen(new Regency(Gazette.client,Gazette.client.find(15)));next(30);return;
                }
            }
            if(phase==4&&ticks==13)key(67);
            if(phase==4&&ticks==27){
                shot("nearest");info("guide "+Compass.destination()+" desk="+ShopTrail.desk());
                mc.screen.onClose();next(5);return;
            }
            if(phase==5&&mc.screen==null){walk();return;}
            if(phase==6&&ticks>15&&mc.screen instanceof TradeScreen){
                var v=report();
                require(v.opening()&&v.site()==15&&walked>2,"wrong keeper or no walking");
                shot("shop");chooseGoods(v);next(7);return;
            }
            if(phase==7&&ticks==12){key(257);key(257);}
            if(phase==7&&ticks>28&&mc.screen instanceof TradeScreen){
                var v=report();
                if(v.status()==TradeStatus.OK)return;
                require(v.status()==TradeStatus.BOUGHT&&v.wallet()==wallet-price&&coins()==wallet-price&&count(item)==initial+units,
                    "incorrect exchange "+v.status());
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
