package realm.kingdoms.client;

import realm.kingdoms.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A client-side label for a known desk. Opening hours and every price
 * remain the server's responsibility. */
@Mod.EventBusSubscriber(modid=Kingdoms.ID,value=Dist.CLIENT)
public final class CounterHint {
    @SubscribeEvent public static void draw(RenderGameOverlayEvent.Post event){
        if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL||Gazette.client==null)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.screen!=null||mc.options.hideGui||mc.options.renderDebug||
           mc.level.dimension()!=Level.OVERWORLD||mc.player.isSpectator()||
           !(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        BlockPos pos=hit.getBlockPos();
        var chunk=mc.level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return;
        int service=Counters.identify(Gazette.client,Chronicle.current,pos,chunk.getBlockState(pos));
        if(service==0&&!HomeCounter.marked(mc.level,Gazette.client.find(0),pos))return;
        String message=I18n.get(service==0?"dragonkingdoms.market.home_desk":"dragonkingdoms.market.desk",
            I18n.get(service==0?"dragonkingdoms.market.home":"dragonkingdoms.market.service"+service),
            mc.options.keyUse.getTranslatedKeyMessage().getString(),
            mc.options.keyShift.getTranslatedKeyMessage().getString());
        var g=event.getMatrixStack();
        int x=mc.getWindow().getGuiScaledWidth()/2,y=mc.getWindow().getGuiScaledHeight()/2+24;
        var lines=mc.font.split(new TextComponent(message),Math.max(1,x*2-16));
        int width=0;
        for(var line:lines)width=Math.max(width,mc.font.width(line)/2+6);
        GuiComponent.fill(g,x-width,y-3,x+width,y+1+11*lines.size(),0xcf172029);
        for(var line:lines){
            mc.font.drawShadow(g,line,x-mc.font.width(line)/2,y,0xfff3d49b);
            y+=11;
        }
    }
}
