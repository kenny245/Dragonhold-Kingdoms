package realm.kingdoms;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Test-only companion. The English client runs offline on its own desktop.
 * Only the initial position, job and two loaves are fixture inputs. */
@Mod.EventBusSubscriber(modid=Kingdoms.ID,value=Dist.CLIENT)
public final class EnglishVisit {
    static final Minecraft mc=Minecraft.getInstance();
    static final Path folder=Path.of(System.getProperty("check.desktop"));
    static int stage,ticks,frames,ready;
    static CompletableFuture<Void> task;
    static volatile int keeper;
    static void require(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    static void next(int n){stage=n;ticks=0;ready=frames+5;}
    static boolean screen(String name){return mc.screen!=null&&mc.screen.getClass().getSimpleName().equals(name);}
    static void shot(String name)throws Exception{
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            image.writeToFile(folder.resolve(name+".png"));
            System.out.println("VISIT "+name+" "+image.getWidth()+"x"+image.getHeight());
        }
    }
    static void key(int n){var s=mc.screen;s.keyPressed(n,0,0);s.keyReleased(n,0,0);}
    static void click(int x,int y){
        var s=mc.screen;double pixel=mc.getWindow().getGuiScale();
        float fit=Math.min((s.width-6f)/540,(s.height-6f)/300);
        float scale=(float)Math.min(fit,Math.max(1,Math.floor(fit*pixel))/pixel);
        int ox=Math.round((s.width-540*scale)/2),oy=Math.round((s.height-300*scale)/2);
        require(s.mouseClicked(ox+scale*x,oy+scale*y,0),"inactive action "+x+","+y);
    }
    static void server(java.util.function.Consumer<ServerPlayer> op){
        var s=mc.getSingleplayerServer();
        task=s.submit(()->{op.accept(s.getPlayerList().getPlayers().get(0));return null;});
    }
    static void place(ServerPlayer p){
        var w=p.getLevel();
        var c=Watch.court(w);
        var human=Human.create(w);
        var at=p.blockPosition();
        for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
            var point=at.relative(d,2);
            if(!Watch.loaded(w,point,3)||!Watch.clear(w,point))continue;
            human.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);
            p.teleportTo(w,p.getX(),p.getY(),p.getZ(),d.toYRot(),0);
            break;
        }
        if(p.distanceToSqr(human)>16)human.moveTo(p.getX()+.2,p.getY(),p.getZ(),0,0);
        human.setVillagerData(human.getVillagerData().setProfession(VillagerProfession.FARMER));
        human.setVillagerXp(8);
        human.setCustomName(new net.minecraft.network.chat.TextComponent("Mara of the Mill"));
        human.setPersistenceRequired();
        require(w.addFreshEntity(human),"cannot add consenting farmer");
        c.watch.book.people.register(human.getUUID(),"district/test/0",0,w.getGameTime());
        require(Life.managed(human),"lease");
        p.getInventory().setItem(0,new ItemStack(Items.BREAD,2));p.inventoryMenu.broadcastChanges();
        keeper=human.getId();
    }
    @SubscribeEvent public static void draw(TickEvent.RenderTickEvent e){if(e.phase==TickEvent.Phase.END)frames++;}
    @SubscribeEvent public static void test(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||stage==99)return;
        try{
            require(mc.gameDirectory.toPath().toAbsolutePath().normalize().equals(folder)&&
                folder.getFileName().toString().startsWith("screen-")&&folder.getParent().getFileName().toString().equals("p5-ui"),"sandbox");
            if(mc.getOverlay()!=null||frames<ready)return;
            if(++ticks>(stage<2?1600:200)){shot("blocked");throw new AssertionError(stage+" "+mc.screen);}
            if(task!=null){if(!task.isDone())return;task.join();task=null;}
            if(ticks<13)return;
            if(mc.screen instanceof ConfirmScreen dialog&&dialog.getTitle().toString().contains("backupQuestion.experimental")){
                var choices=dialog.children().stream().filter(x->x instanceof Button).map(x->(Button)x).toList();
                if(!choices.isEmpty()&&choices.get(0).active)choices.get(0).onPress();
                return;
            }
            switch(stage){
                case 0->{if(mc.screen instanceof TitleScreen){mc.loadLevel("Realm");next(1);}}
                case 1->{
                    if(mc.player==null||mc.level==null||mc.screen!=null||Gazette.client==null||Chronicle.current==null)return;
                    require(Chronicle.owner,"integrated sovereign");
                    var known=new HashSet<String>();
                    for(var k:mc.options.keyMappings)if(k.getName().startsWith("key.dragonkingdoms."))require(known.add(k.getName()),"collision");
                    require(known.size()==4,"missing key");
                    KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(74));next(2);
                }
                case 2->{if(screen("Regency")){shot("overview");key(50);next(3);}}
                case 3->{if(screen("Almanac")){shot("atlas");mc.screen.onClose();next(4);}}
                case 4->{if(screen("Regency")){key(51);next(5);}}
                case 5->{if(screen("Planner")){shot("survey");mc.screen.onClose();next(6);}}
                case 6->{if(screen("Regency")){key(54);next(7);}}
                case 7->{if(screen("WarRoom")){shot("army");mc.screen.onClose();next(8);}}
                case 8->{if(screen("Regency")){key(55);next(9);}}
                case 9->{if(mc.screen!=null&&!screen("Regency")){shot("diplomacy");key(256);next(10);}}
                case 10->{if(screen("Regency")){key(56);next(11);}}
                case 11->{if(mc.screen!=null&&!screen("Regency")){shot("throne");key(256);next(12);}}
                case 12->{if(mc.screen!=null)mc.screen.onClose();else{server(EnglishVisit::place);next(13);}}
                case 13->{
                    var h=mc.level.getEntity(keeper);
                    if(h==null||mc.player.distanceToSqr(h)>25)return;
                    mc.gameMode.interact(mc.player,h,InteractionHand.MAIN_HAND);next(14);
                }
                case 14->{if(screen("TradeScreen")){shot("keeper");key(84);next(15);}}
                case 15->{if(screen("Conversation")){shot("greeting");click(455,189);next(16);}}
                case 16->{if(screen("Conversation")){click(351,216);next(17);}}
                case 17->{if(screen("Conversation")){shot("proposal");click(351,169);next(18);}}
                case 18->{if(screen("Conversation")){
                    shot("receipt");mc.screen.onClose();
                    server(p->{
                        var seller=(Human)p.getLevel().getEntity(keeper);
                        require(p.getInventory().countItem(Items.BREAD)==1&&seller.getInventory().countItem(Items.BREAD)==1&&
                            seller.person.handover>0,"real handover");
                    });next(19);
                }}
                case 19->{mc.level.disconnect();mc.clearLevel(new TitleScreen());next(20);}
                case 20->{if(mc.getSingleplayerServer()==null){stage=99;System.out.println("VISIT PASS en: atlas, planner, army, treaties, throne, trade and personal gift");mc.stop();}}
            }
        }catch(Throwable problem){
            problem.printStackTrace();System.out.println("VISIT FAILED "+stage+" "+problem);stage=99;mc.stop();
        }
    }
}
