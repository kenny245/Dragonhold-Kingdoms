package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;

@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class Compass {
    static KeyMapping key;
    private static final String[] DIRECTIONS={"南","西南","西","西北","北","东北","东","东南"};
    public static int target=-1;
    static int last=-1;
    static final int GOLD=0xfff4cc79,IVORY=0xfff5e7c8;
    @Mod.EventBusSubscriber(value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD,modid=Kingdoms.ID)
    public static final class Setup {
        @SubscribeEvent public static void ready(FMLClientSetupEvent event){
            event.enqueueWork(()->{
                key=new KeyMapping("key.dragonkingdoms.atlas",GLFW.GLFW_KEY_J,"key.categories.dragonkingdoms");
                ClientRegistry.registerKeyBinding(key);
            });
        }
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggedOutEvent event){
        target=-1;last=-1;Gazette.client=null;Reputation.currentBook=null;Chronicle.current=null;Chronicle.owner=false;FrontierBook.reset();
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||key==null)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        while(key.consumeClick()){
            if(mc.screen!=null)continue;
            if(Gazette.client==null){
                mc.player.displayClientMessage(new TextComponent("图志尚未送达。请回到主世界稍候，或查看账本提示。"),true);
                return;
            }
            turn();
            if(Gazette.client.chart().isEmpty()){
                mc.setScreen(new net.minecraft.client.gui.screens.AlertScreen(()->mc.setScreen(null),
                    new TextComponent("龙冠诸国 · 拓境未启用"),new TextComponent(Gazette.client.restriction())));
            }else mc.setScreen(new Almanac(Gazette.client));
        }
        if(mc.level.dimension()==Level.OVERWORLD&&target>=0&&Gazette.client!=null){
            var s=selected();
            if(s==null){target=-1;return;}
            // A remote flag can move during the first ground inspection.
            // Keep following its id until the workers confirm the site.
            if(target>=128&&!Chronicle.current.town(target-128).surveyed)return;
            if(distance(s)<13&&Math.abs(mc.player.getY()-s.y())<28){
                mc.player.displayClientMessage(new TextComponent("§6◆ §f已抵达  "+destinationName(s)),true);
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME,1.15f,.55f));
                target=-1;
            }
        }
    }
    public static Site outpost(Expanse.Town t){
        // The position follows an expedition if unsuitable ground requires a new charter.
        var a=new Site(t.builder,0,t.x,t.base<0?t.y+1:t.base,t.z,t.azimuth);
        var p=a.at(0,0,t.made>=5?24:1);
        return new Site(0,0,p.getX(),p.getY(),p.getZ(),0);
    }
    private static Site selected(){
        if(target<128)return Gazette.client.find(target);
        var report=Chronicle.current;
        if(report==null)return null;
        var t=report.town(target-128);
        return t==null?null:outpost(t);
    }
    private static String destinationName(Site s){
        if(target>=128&&Chronicle.current!=null){
            var t=Chronicle.current.town(target-128);if(t!=null)return t.name;
        }
        return s.label();
    }
    static void turn(){
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN,1.18f,.55f));
    }
    static int distance(Site s){
        var p=Minecraft.getInstance().player;
        var q=s.waypoint();
        return p==null?0:(int)Math.round(Math.hypot(q.getX()+.5-p.getX(),q.getZ()+.5-p.getZ()));
    }
    static double angle(Site s){
        var p=Minecraft.getInstance().player;var q=s.waypoint();
        return p==null?0:Math.toDegrees(Math.atan2(p.getX()-q.getX()-.5,q.getZ()+.5-p.getZ()));
    }
    static String direction(Site s){
        return DIRECTIONS[Math.floorMod((int)Math.round(angle(s)/45),8)];
    }
    @SubscribeEvent public static void ribbon(RenderGameOverlayEvent.Post event){
        if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL||target<0||Gazette.client==null)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.screen!=null||mc.options.hideGui||mc.options.renderDebug||mc.level.dimension()!=Level.OVERWORLD)return;
        var pin=selected();
        if(pin==null)return;
        PoseStack g=event.getMatrixStack();
        int x=mc.getWindow().getGuiScaledWidth()/2,y=9;
        double diff=Mth.wrapDegrees(angle(pin)-mc.player.getYRot());
        String caption=destinationName(pin)+"   "+direction(pin)+"   "+distance(pin)+" 格";
        int w=Math.max(60,mc.font.width(caption)/2+9);
        GuiComponent.fill(g,x-w-1,y-3,x+w+1,y+15,0xae171718);
        GuiComponent.fill(g,x-w,y+11,x+w,y+12,0xff8d7650);
        for(int k=-4;k<=4;k++)GuiComponent.fill(g,x+k*13,y+11,x+k*13+1,y+(k==0?15:13),IVORY);
        int bearing=(int)(x+Mth.clamp(diff/90,-1,1)*(w-4));
        for(int j=-2;j<=2;j++)GuiComponent.fill(g,bearing-2+Math.abs(j),y+j+11,bearing+3-Math.abs(j),y+j+12,GOLD);
        GuiComponent.drawCenteredString(g,mc.font,caption,x,y,IVORY);
        if(Math.abs(diff)>91)mc.font.drawShadow(g,diff>0?">":"<",x+(diff>0?w-6:-w+2),y,GOLD);
    }
}
