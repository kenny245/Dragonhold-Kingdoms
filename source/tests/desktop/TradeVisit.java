package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.client.TradeScreen;

/** Injected by tests/market_gui.py into an isolated test copy only. */
@Mod.EventBusSubscriber(modid=Kingdoms.ID,value=Dist.CLIENT)
public final class TradeVisit {
    private static final Minecraft mc=Minecraft.getInstance();
    private static final Path folder=Path.of(System.getProperty("check.desktop"));
    private static final String profile=System.getProperty("check.mode");
    private static int step,rest,elapsed;
    private static long frames,afterFrame;
    private static int visibleTab=-1;
    private static long visibleWallet=-1;
    static volatile int mode;
    private static boolean resized;
    static volatile BlockPos pos;
    static volatile Villager vendor,iron;
    static volatile long wallet=-1;
    static volatile int grain,lamps;
    static void log(String text){System.out.println("VISIT "+step+" "+text);System.out.flush();}
    static void check(boolean yes,String text){if(!yes)throw new AssertionError(text);}
    private static void guard(){
        check(mc.gameDirectory.toPath().toAbsolutePath().normalize().equals(folder.toAbsolutePath().normalize())&&
            folder.getFileName().toString().startsWith("screen-")&&folder.getParent().getFileName().toString().equals("market-ui"),
            "isolated market fixture");
    }
    private static void next(String text){log(text);step++;rest=10;elapsed=0;afterFrame=frames+2;}
    // A slow GPU can run several client ticks before presenting a frame.
    // Capture the *displayed* receipt after the reply has been accepted.
    @SubscribeEvent public static void painted(TickEvent.RenderTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        frames++;visibleTab=-1;visibleWallet=-1;
        if(mc.screen instanceof TradeScreen screen)try{
            var tab=TradeScreen.class.getDeclaredField("tab");tab.setAccessible(true);
            var report=TradeScreen.class.getDeclaredField("report");report.setAccessible(true);
            visibleTab=tab.getInt(screen);visibleWallet=((TradeView)report.get(screen)).wallet();
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static void shot(String name)throws Exception{
        try(var png=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            log("shot "+name+" "+png.getWidth()+"x"+png.getHeight()+" GUI "+mc.getWindow().getGuiScale());
            check(png.getWidth()==Integer.getInteger("check.width")&&png.getHeight()==Integer.getInteger("check.height"),"dimensions");
            check(mc.getWindow().getGuiScale()==Integer.getInteger("check.scale"),"scale");
            png.writeToFile(folder.resolve(name+".png"));
        }
    }
    private static void key(int k){
        var screen=mc.screen;check(screen instanceof TradeScreen,"screen "+screen);
        check(screen.keyPressed(k,0,0),"key "+k);screen.keyReleased(k,0,0);
    }
    private static void click(int x,int y){
        var screen=mc.screen;check(screen instanceof TradeScreen,"screen "+screen);
        double pixel=mc.getWindow().getGuiScale();
        float fit=Math.min((screen.width-6f)/514,(screen.height-6f)/294);
        float scale=(float)Math.min(fit,Math.max(1,Math.floor(fit*pixel))/pixel);
        int ox=Math.round((screen.width-514*scale)/2),oy=Math.round((screen.height-294*scale)/2);
        log("logical "+x+","+y+" actual GUI "+Math.round(ox+scale*x)+","+Math.round(oy+scale*y));
        check(screen.mouseClicked(ox+scale*x,oy+scale*y,0),"shop click");
    }
    private static boolean visit(int profile){
        var clerk=profile==3?vendor:iron;
        var target=mc.level.getEntity(clerk.getId());
        if(!(target instanceof Villager)||!target.getUUID().equals(clerk.getUUID()))return false;
        mode=profile;
        mc.gameMode.interact(mc.player,target,InteractionHand.MAIN_HAND);
        log("keeper "+target.getUUID()+" at "+pos+" profile "+mode);
        return true;
    }
    private static Villager clerk(ServerLevel w,BlockPos feet,int house){
        int key=house*3;
        var court=Watch.court(w);
        var clerk=EntityType.VILLAGER.create(w);
        clerk.moveTo(feet,180,0);clerk.setNoAi(true);
        clerk.getPersistentData().putInt("DragonholdSite",key);
        clerk.getPersistentData().putInt("DragonholdHome",key*ResidentIndex.STRIDE);
        check(w.addFreshEntity(clerk),"clerk");
        court.watch.book.adopt(clerk);
        court.map.sites.put(key,new Justice.Place(key,house,feet.getX(),feet.getZ(),Crown.of(house).places()[0]));
        court.map.radii.put(key,8);
        return clerk;
    }
    @SubscribeEvent public static void server(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||step<1||step>=90)return;
        var server=ServerLifecycleHooks.getCurrentServer();
        if(server==null||server.getPlayerList().getPlayers().isEmpty())return;
        var w=server.overworld();var p=w.players().get(0);
        if(Watch.court(w)==null)return;
        guard();
        if(profile.equals("reload")){
            var book=Commerce.market(w).book;
            check(book.recover(p,Watch.court(w))==TradeStatus.OK,"reopen recovery");
            check(book.recent.size()==4&&book.pending.isEmpty(),"four durable receipts without replay");
            var tray=new Tray(p);
            check(tray.total()==105&&tray.amount(new ItemStack(Items.WHEAT))==0&&tray.amount(new ItemStack(Mint.decoration(7,0)))==1,
                "reopen items");
            wallet=tray.total();return;
        }
        if(vendor==null){
            var feet=p.blockPosition().above(8);
            if(!Watch.loaded(w,feet,5))return;
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
                w.setBlock(feet.offset(x,-1,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
                for(int h=0;h<3;h++)w.setBlock(feet.offset(x,h,z),Blocks.AIR.defaultBlockState(),3);
            }
            pos=feet.offset(0,0,2);
            w.setBlock(pos,Blocks.SMOOTH_STONE.defaultBlockState(),3);
            p.teleportTo(w,feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,8);
            p.getInventory().clearContent();p.getInventory().items.set(1,new ItemStack(Mint.SILVER.get()));
            p.getInventory().selected=0;p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
            iron=clerk(w,feet.offset(1,0,3),7);
            vendor=clerk(w,feet.offset(-1,0,3),3);
            log("survival fixture "+feet+" desk "+pos);
        }
        var tray=new Tray(p);
        wallet=tray.total();grain=tray.amount(new ItemStack(Items.WHEAT));lamps=tray.amount(new ItemStack(Mint.decoration(7,0)));
    }
    @SubscribeEvent public static void draw(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||step>92)return;
        try{
            guard();
            if(++elapsed%200==0)log("waiting "+mc.screen+" wallet "+wallet+" grain "+grain);
            if(elapsed>1600)throw new AssertionError("server or screen timeout");
            if(mc.getOverlay()!=null||rest-->0||frames<afterFrame)return;
            if(mc.screen instanceof ConfirmScreen dialog&&dialog.getTitle().toString().contains("backupQuestion.experimental")){
                var choices=dialog.children().stream().filter(b->b instanceof Button).map(b->(Button)b).toList();
                if(!choices.isEmpty()&&choices.get(0).active)choices.get(0).onPress();return;
            }
            switch(step){
                case 0->{
                    if(!(mc.screen instanceof TitleScreen))return;
                    // Windows can trim the requested height by the title
                    // bar. Resize this hidden test window, never the display
                    // or the captured image. Check the actual framebuffer.
                    var window=mc.getWindow();
                    int width=Integer.getInteger("check.width"),height=Integer.getInteger("check.height");
                    if(!resized&&(window.getWidth()!=width||window.getHeight()!=height)){
                        resized=true;
                        log("request borderless framebuffer "+width+"x"+height);
                        GLFW.glfwSetWindowAttrib(window.getWindow(),GLFW.GLFW_DECORATED,GLFW.GLFW_FALSE);
                        GLFW.glfwSetWindowPos(window.getWindow(),0,0);
                        GLFW.glfwSetWindowSize(window.getWindow(),width,height);
                        rest=20;return;
                    }
                    check(window.getWidth()==width&&window.getHeight()==height,"actual framebuffer "+
                        window.getWidth()+"x"+window.getHeight());
                    mc.loadLevel("Realm");next("load "+profile);
                }
                case 1->{
                    if(profile.equals("reload")){
                        if(mc.player==null||mc.level==null||wallet!=105||mc.screen!=null)return;
                        check(TradeView.incoming==null,"no stale UI packet");
                        next("reopened saved wallet 105 lamp 1 wheat 0 and four receipts");step=90;return;
                    }
                    if(mc.player==null||mc.level==null||vendor==null||wallet!=100||mc.screen!=null||pos.distToCenterSqr(mc.player.position())>16)return;
                    check(!mc.player.isCreative(),"survival");if(visit(3))next("farm");
                }
                case 2->{
                    if(!(mc.screen instanceof TradeScreen))return;
                    key(GLFW.GLFW_KEY_DOWN);key(GLFW.GLFW_KEY_END);key(GLFW.GLFW_KEY_ENTER);next("10 lots confirm");
                }
                case 3->{shot("01-grain");key(GLFW.GLFW_KEY_ENTER);next("buy via keyboard");}
                case 4->{
                    if(wallet!=20||grain!=160||visibleWallet!=20)return;
                    shot("02-bought");click(450,58);next("routes");
                }
                case 5->{if(visibleTab!=3)return;shot("03-routes");key(GLFW.GLFW_KEY_H);next("help");}
                case 6->{shot("04-help");key(GLFW.GLFW_KEY_H);key(GLFW.GLFW_KEY_ESCAPE);next("close farm");}
                case 7->{if(visit(7))next("Ironridge guild");}
                case 8->{
                    if(!(mc.screen instanceof TradeScreen))return;
                    key(GLFW.GLFW_KEY_DOWN);for(int i=0;i<5;i++)key(GLFW.GLFW_KEY_RIGHT);
                    key(GLFW.GLFW_KEY_ENTER);next("6 lots confirm");
                }
                case 9->{shot("05-deliver");key(GLFW.GLFW_KEY_ENTER);next("deliver 6");}
                case 10->{
                    if(wallet!=98||grain!=64||visibleWallet!=98)return;
                    key(GLFW.GLFW_KEY_END);key(GLFW.GLFW_KEY_ENTER);key(GLFW.GLFW_KEY_ENTER);next("deliver 4");
                }
                case 11->{if(wallet!=150||grain!=0||visibleWallet!=150)return;shot("06-filled");key(GLFW.GLFW_KEY_ESCAPE);next("150 copper");}
                case 12->{if(visit(8))next("workshop");}
                case 13->{if(!(mc.screen instanceof TradeScreen))return;click(72,88);click(429,213);next("lamp confirmation");}
                case 14->{shot("07-lamp");click(429,213);next("buy via mouse");}
                case 15->{
                    check(wallet==150||wallet==105,"unexpected purchase price "+wallet);
                    if(wallet!=105||lamps!=1||visibleWallet!=105)return;
                    shot("08-receipt");key(GLFW.GLFW_KEY_ESCAPE);
                    next("one chandelier and 105 copper");step=90;
                }
                case 90->{mc.level.disconnect();mc.clearLevel(new TitleScreen());next("save and quit");}
                case 91->{if(mc.getSingleplayerServer()==null)next("server stopped");}
                case 92->{next("PASS "+profile+" wallet 105 lamp 1");mc.stop();}
            }
        }catch(Throwable e){log("FAILED "+e);e.printStackTrace();step=200;mc.stop();}
    }
    // Only this test's smooth-stone stand has a synthetic address.
    static Commerce.Counter stall(ServerPlayer p,BlockPos at){
        int visit=mode;var clerk=visit==3?vendor:iron;
        if(!at.equals(pos)||clerk==null||clerk.level!=p.level||!p.level.getBlockState(at).is(Blocks.SMOOTH_STONE))return null;
        guard();
        int house=visit==3?3:7;
        int services=switch(visit){case 3->Goods.FARM;case 7->Goods.GUILD;case 8->Goods.WORKSHOP;default->0;};
        return services==0?null:new Commerce.Counter(house*3,visit,house,house,services,clerk,null,null,visit);
    }
}
