package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.*;

@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class Northwind {
    private static final String SEED=Long.toString(Crown.NORTHWIND);
    private static final java.util.Map<CreateWorldScreen,String> previous=new java.util.WeakHashMap<>();
    private Northwind(){}
    @SubscribeEvent public static void add(ScreenEvent.Init.Post event){
        if(event.getScreen() instanceof CreateWorldScreen page)event.addListener(new Choice(page));
    }
    private static Component label(String key){return Component.translatable("dragonkingdoms.start."+key);}
    // The seed lives in the vanilla world creation state, even when the World tab is hidden.
    private static final class Choice extends Button {
        private final CreateWorldScreen page;
        private boolean selected;
        Choice(CreateWorldScreen page){
            super(0,0,92,18,label("choose"),b->((Choice)b).toggle(),DEFAULT_NARRATION);
            this.page=page;
            setTooltip(Tooltip.create(label("notice").copy().append("\n").append(label("mode"))
                .append("\n").append(label("features")).append("\n").append(label("orders"))));
            update();
        }
        private void update(){
            int room=page.width/2-162;
            int width=room>=92?92:Math.max(18,Math.min(room,42));
            setWidth(width);
            setPosition(page.width-width-3,room>=18?page.height-24:27);
            selected=SEED.equals(page.getUiState().getSeed().trim());
            setMessage(width>=92?label(selected?"selected":"choose"):Component.literal(selected?"✓":"♛"));
        }
        private void toggle(){
            var state=page.getUiState();
            if(SEED.equals(state.getSeed().trim())){
                var old=previous.remove(page);
                state.setSeed(old==null?"":old);
            }else{
                previous.put(page,state.getSeed());
                state.setSeed(SEED);
            }
            update();
        }
        @Override protected void renderWidget(GuiGraphics g,int x,int y,float partial){
            if(selected!=SEED.equals(page.getUiState().getSeed().trim())||getX()+getWidth()+3!=page.width)update();
            super.renderWidget(g,x,y,partial);
        }
    }
}
