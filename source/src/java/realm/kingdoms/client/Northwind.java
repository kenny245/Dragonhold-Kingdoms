package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.*;

/** Keep the vanilla seed box authoritative, including when the user edits it
 * in More World Options. No private-field access or template copying. */
@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class Northwind {
    private static final String SEED=Long.toString(Crown.NORTHWIND);
    // Vanilla replaces the widgets on resize. Keep the exact previous text
    // for this screen only, without retaining closed world creation screens.
    private static final java.util.Map<CreateWorldScreen,String> previous=new java.util.WeakHashMap<>();
    private Northwind(){}
    @SubscribeEvent public static void add(ScreenEvent.InitScreenEvent.Post event){
        if(!(event.getScreen() instanceof CreateWorldScreen page))return;
        for(var child:event.getListenersList()){
            if(child instanceof EditBox box&&box.getMessage() instanceof TranslatableComponent key&&
               "selectWorld.enterSeed".equals(key.getKey())){
                event.addListener(new Choice(page,box));
                return;
            }
        }
    }
    @SubscribeEvent public static void notice(ScreenEvent.DrawScreenEvent.Post event){
        if(event.getScreen() instanceof CreateWorldScreen)
            Minecraft.getInstance().font.drawShadow(event.getPoseStack(),label("notice"),7,10,0xfff4cc79);
    }
    private static TranslatableComponent label(String key){return new TranslatableComponent("dragonkingdoms.start."+key);}
    private static final class Choice extends Button {
        private final EditBox seed;
        private final CreateWorldScreen page;
        private boolean selected;
        Choice(CreateWorldScreen page,EditBox box){
            super(page.width-98,5,92,18,label("choose"),b->((Choice)b).toggle(),
                (b,g,x,y)->page.renderComponentTooltip(g,List.of(label("mode"),label("features"),label("orders")),x,y));
            seed=box;this.page=page;
            refresh();
        }
        private void refresh(){
            boolean next=SEED.equals(seed.getValue().trim());
            if(selected!=next){selected=next;setMessage(label(selected?"selected":"choose"));}
        }
        private void toggle(){
            if(SEED.equals(seed.getValue().trim())){
                var old=previous.remove(page);
                seed.setValue(old==null?"":old);
            }else {previous.put(page,seed.getValue());seed.setValue(SEED);}
            refresh();
        }
        @Override public void renderButton(PoseStack pose,int x,int y,float partial){
            refresh();
            super.renderButton(pose,x,y,partial);
        }
    }
}
